import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The Rule E seam (issue #373, S4 of the #308 rebuild — issue #374):
 * the generics-as-qualifiers verification {@code BindingScanner
 * .emitBinding} calls before attributing a binding. Spring 5.3 resolves
 * injection points against the FULL parameterized type — generic
 * arguments act as autowiring qualifiers, matched INVARIANTLY for
 * concrete arguments, with wildcard bounds enforced on the injection
 * point, type variables substituted through nested arguments, and a
 * factory-method bean's generic identity read from its DECLARED return
 * type (PR2). The erased type-match cannot see any of this, so
 * compatibility must be ESTABLISHED before a binding row is emitted;
 * any shape whose compatibility cannot be established (raw
 * instantiations, unresolved type variables, mixed forms) abstains —
 * the conservative rule, the safe direction (the F3 restriction). The
 * capture rule is deliberately stricter than Spring's autowiring in
 * one place: the autowiring path may still inject a raw/unresolved
 * bean where isTypeMatch rejects (PR #315 round-6 probes), and capture
 * abstains rather than guess which behavior applies.
 *
 * <p>PR1 (this body) delivers the matcher CORE: the runtime-class
 * resolution of the bound bean's generic instantiation and the
 * argument comparison (bounds, substitution, arrays, invariance).
 * PR2 adds the producer generic-identity branch, IMPORTING
 * {@code CandidateScanner.factoryMethodGenericReturnType} and the
 * {@code AMBIGUOUS_FACTORY_RETURN} marker — never a second
 * factory-return resolver.
 *
 * <p>Member-shape division of labor (corpus gating): the matcher
 * verifies PARAMETERIZED members only; raw/erased {@link Class} members
 * pass (nothing to verify) and bare type-variable members pass here and
 * abstain through the member-shape rule in {@code BindingScanner
 * .emitBinding} — that rule is S3-owned and stays regardless of this
 * body; h90 discriminates it.
 *
 * <p>Reflection-only and Java-8 compatible: compiles against the
 * TARGET application's toolchain with no Spring classes on the compile
 * classpath. Any reflective failure inside the matcher abstains — it
 * must never fail the whole capture.
 */
final class GenericQualifierMatcher {

  private GenericQualifierMatcher() {}

  /**
   * True when the bound bean's generic instantiation of the declared
   * member type is compatible. Corpus gating (PR #315's emitBinding
   * consulted the matcher ONLY for parameterized members): raw/erased
   * {@link Class} members and bare type-variable members pass here —
   * the latter is then abstained by the member-shape rule in
   * {@code BindingScanner.emitBinding}, which this body must not be
   * able to drop (h90 discriminates it). PR1 body: parameterized
   * members resolve the bound bean's instantiation through its generic
   * supertype closure (non-initializing {@code getType(bound, false)})
   * and compare arguments. PR2 RESERVED: {@code boundMergedDefinition}
   * is consumed by the producer generic-identity branch (the declared
   * factory return reads the MERGED definition); the PR1 runtime-class
   * path uses only {@code factory} and {@code bound}, exactly like the
   * corpus's fall-through arm. Do not remove the parameter — the seam
   * signature is frozen (issue #373).
   */
  static boolean compatible(Object factory, String bound,
      Object boundMergedDefinition, Type declaredGenericType) {
    if (!(declaredGenericType instanceof ParameterizedType)) {
      return true;
    }
    try {
      ParameterizedType declared = (ParameterizedType) declaredGenericType;

      // PR2 — the producer generic-identity branch (CodeRabbit thread
      // 5011872505, lifted): a factory-method bean's generic identity is
      // the DECLARED return type Spring's candidate check applies — the
      // runtime product class is never proof (a CONCRETE product can be
      // more specific than a declared wildcard return). The resolver is
      // CandidateScanner.factoryMethodGenericReturnType BY IMPORT (the
      // S3 seam contract — never a second factory-return resolver).
      // AMBIGUOUS overloads abstain (h43c/h46); a same-raw return
      // compares arguments directly (h40/h40b, h43/h43b); an
      // assignable-raw return seeds its variables and resolves through
      // its hierarchy (h45/h45b), raw/unresolvable REJECTING — the
      // false-binding direction; unrelated parameterized returns and
      // type-variable returns ABSTAIN (OCR PR2 round — the runtime class
      // is never proof for a producer); null and Class returns fall
      // through to the runtime-class path below exactly as the corpus's
      // fall-through arm (the corpus's CodeRabbit round-3 finding 6).
      String producerFactoryMethod = boundMergedDefinition == null ? null
          : ContainerSurface.text(ContainerSurface.invoke(
              boundMergedDefinition, "getFactoryMethodName"));
      if (producerFactoryMethod != null) {
        Type returnType = CandidateScanner.factoryMethodGenericReturnType(
            factory, boundMergedDefinition);
        if (returnType == CandidateScanner.AMBIGUOUS_FACTORY_RETURN) {
          // Which overload produced the bean is unobservable — abstain.
          return false;
        }
        if (returnType != null && !(returnType instanceof ParameterizedType)
            && !(returnType instanceof Class)) {
          // OCR PR2 round: a TYPE VARIABLE (or wildcard / generic-array)
          // declared return declares no class — the sibling resolver
          // CandidateScanner.producerIdentityType receipts the same rule
          // for candidate rows; the runtime product class must never
          // replace the declared identity. Abstain (h40f).
          return false;
        }
        if (returnType instanceof ParameterizedType) {
          ParameterizedType returnParameterized = (ParameterizedType) returnType;
          Class<?> declaredRaw = (Class<?>) declared.getRawType();
          Class<?> returnRaw = (Class<?>) returnParameterized.getRawType();
          if (returnRaw == declaredRaw) {
            Map<TypeVariable<?>, Type> empty = new LinkedHashMap<>();
            // CodeRabbit thread 5019427479: the TOP-LEVEL owner compares
            // before the (possibly EMPTY) argument loop — an
            // owner-qualified member and return carry their variables in
            // the owner, so an arguments-only compare accepts any owner
            // (h40g covers owners NESTED inside an argument; h40h/h40i
            // cover the top level).
            if (!ownerCompatible(declared.getOwnerType(),
                returnParameterized.getOwnerType(), empty)) {
              return false;
            }
            Type[] beanArguments = returnParameterized.getActualTypeArguments();
            Type[] declaredArguments = declared.getActualTypeArguments();
            if (beanArguments.length != declaredArguments.length) {
              // Unreachable through reflection; the defensive direction
              // abstains (the arity-family receipt).
              return false;
            }
            for (int i = 0; i < beanArguments.length; i++) {
              if (!argumentCompatible(declaredArguments[i], beanArguments[i],
                  empty)) {
                return false;
              }
            }
            return true;
          }
          if (declaredRaw.isAssignableFrom(returnRaw)) {
            // CodeRabbit thread 5019427502: the hierarchy walk does not
            // carry the resolved target OWNER (Base has no own
            // arguments; the owner carries the variable), so an
            // owner-qualified member or return cannot be ESTABLISHED on
            // this path — abstain (the conservative direction; carrying
            // owners through the walk is the receipted heavy-lift
            // alternative). h40j.
            if (declared.getOwnerType() != null
                || returnParameterized.getOwnerType() != null) {
              return false;
            }
            // The declared return realizes the declared raw through its
            // own hierarchy — seed the resolution with the return type's
            // arguments and resolve (h45/h45b).
            Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>();
            TypeVariable<?>[] variables = returnRaw.getTypeParameters();
            Type[] returnArguments = returnParameterized.getActualTypeArguments();
            for (Type returnArgument : returnArguments) {
              // CodeRabbit thread 5019427494 (follow-up): a type
              // variable ANYWHERE in the return'"'"'s arguments is the
              // DECLARING CONTEXT'"'"'s unresolved variable (the instance
              // factory bean'"'"'s instantiation governs it, unobservable
              // here) — a bare one seeds a cross-variable chain
              // (A -> B -> String, h40k) and a NESTED one resolves
              // through the seed at comparison time (A -> List<B> with
              // B -> String, h40l). The identity is unestablishable —
              // the whole comparison abstains (the producer-side mirror
              // of the h65c rule).
              if (containsTypeVariable(returnArgument)) {
                return false;
              }
            }
            for (int i = 0; i < variables.length && i < returnArguments.length; i++) {
              seed.put(variables[i], returnArguments[i]);
            }
            Object[] resolution = genericArgumentsOf(declaredRaw, returnRaw, seed);
            if (resolution == null) {
              // Raw or unresolvable instantiation: capture cannot
              // ESTABLISH generic compatibility — abstain, the
              // conservative rule.
              return false;
            }
            return compareResolvedArguments(declared, resolution);
          }
          // OCR PR2 round: an UNRELATED parameterized declared return is
          // READABLE and provably incompatible with the member — the
          // runtime product class is never proof for a producer (the
          // 5011872505 receipt). The corpus fell through here (never
          // probed); the conservative rule abstains (h40e). Class and
          // null returns keep the corpus fall-through (h40c/h40d).
          return false;
        }
      }
      // Non-initializing lookup (h41b): the one-arg getType can
      // initialize a lazy SmartFactoryBean and let the capture observe
      // a factory its own lookup created.
      Class<?> boundType = (Class<?>) ContainerSurface.invoke(
          factory, "getType", bound, Boolean.FALSE);
      if (boundType == null) {
        // Unreadable without initialization: abstain.
        return false;
      }
      Object[] resolution = genericArgumentsOf(
          (Class<?>) declared.getRawType(), boundType, null);
      if (resolution == null) {
        // Raw or unresolvable instantiation: capture cannot ESTABLISH
        // generic compatibility (PR #315 round-6: isTypeMatch rejects
        // it while the autowiring path may still inject it — the two
        // disagree) — abstain, the conservative rule.
        return false;
      }
      return compareResolvedArguments(declared, resolution);
    } catch (Throwable matcherFailure) {
      // The matcher must never abort the capture — an unreadable shape
      // abstains.
      return false;
    }
  }

  /** Compares the declared arguments against a resolved instantiation. */
  private static boolean compareResolvedArguments(ParameterizedType declared,
      Object[] resolution) {
    @SuppressWarnings("unchecked")
    Type[] beanArguments = (Type[]) resolution[0];
    @SuppressWarnings("unchecked")
    Map<TypeVariable<?>, Type> substitution =
        (Map<TypeVariable<?>, Type>) resolution[1];
    Type[] declaredArguments = declared.getActualTypeArguments();
    if (beanArguments.length != declaredArguments.length) {
      // Unreachable through reflection (a raw type fixes its arity),
      // but the defensive direction abstains: the class contract says
      // a shape whose compatibility cannot be ESTABLISHED rejects
      // (OCR finding; the corpus's accept was an unreachable quirk).
      return false;
    }
    for (int i = 0; i < beanArguments.length; i++) {
      if (!argumentCompatible(declaredArguments[i], beanArguments[i],
          substitution)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The actual type arguments under which {@code beanType} (or a
   * supertype in its closure, with type variables substituted through
   * the accumulated instantiation, seeded from a declared factory
   * return type's arguments when given) realizes {@code target}, plus
   * the active substitution map; null when the target is realized RAW
   * or not found — both REJECTED against a parameterized member
   * (probed against Spring 5.3.31's isTypeMatch).
   */
  private static Object[] genericArgumentsOf(Class<?> target, Class<?> beanType,
      Map<TypeVariable<?>, Type> seed) {
    List<Object[]> frontier = new ArrayList<>();
    Map<TypeVariable<?>, Type> empty = new LinkedHashMap<>();
    Map<TypeVariable<?>, Type> initial = seed == null ? empty : seed;
    frontier.add(new Object[] {beanType, initial});
    // Identity dedup (OCR finding): two distinct classes can share a
    // fully-qualified name across loaders; the corpus keyed by name,
    // which conflates them. Single-loader behavior is identical (a
    // name maps to one Class per loader) — lanes pin that.
    Set<Class<?>> seen = new LinkedHashSet<>();
    while (!frontier.isEmpty()) {
      Object[] entry = frontier.remove(frontier.size() - 1);
      Class<?> current = (Class<?>) entry[0];
      @SuppressWarnings("unchecked")
      Map<TypeVariable<?>, Type> substitution =
          (Map<TypeVariable<?>, Type>) entry[1];
      if (current == null || !seen.add(current)) {
        continue;
      }
      List<Type> supertypes = new ArrayList<>(
          Arrays.asList(current.getGenericInterfaces()));
      if (current.getGenericSuperclass() != null) {
        supertypes.add(current.getGenericSuperclass());
      }
      for (Type supertype : supertypes) {
        if (supertype instanceof ParameterizedType) {
          ParameterizedType parameterized = (ParameterizedType) supertype;
          Class<?> raw = (Class<?>) parameterized.getRawType();
          if (raw == target) {
            // The substitution applies to these arguments at comparison
            // time (nested type variables included — PR #315 finding 5).
            Type[] actualArguments = parameterized.getActualTypeArguments();
            Map<TypeVariable<?>, Type> nested = new LinkedHashMap<>(substitution);
            // CodeRabbit thread 5012686327: an owner-parameterized
            // supertype seeds its owner chain first — the inner type's
            // supertypes use the owner's variables.
            seedOwnerArguments(parameterized, nested, substitution);
            TypeVariable<?>[] variables = raw.getTypeParameters();
            for (int i = 0; i < variables.length && i < actualArguments.length; i++) {
              nested.put(variables[i], actualArguments[i]);
            }
            return new Object[] {actualArguments, nested};
          }
          Map<TypeVariable<?>, Type> nested = new LinkedHashMap<>(substitution);
          TypeVariable<?>[] variables = raw.getTypeParameters();
          Type[] actualArguments = parameterized.getActualTypeArguments();
          for (int i = 0; i < variables.length && i < actualArguments.length; i++) {
            Type argument = actualArguments[i];
            if (argument instanceof TypeVariable) {
              Type replacement = substitution.get((TypeVariable<?>) argument);
              if (replacement != null) {
                argument = replacement;
              }
            }
            nested.put(variables[i], argument);
          }
          frontier.add(new Object[] {raw, nested});
        } else if (supertype instanceof Class) {
          if (supertype == target) {
            // Raw instantiation: compatibility cannot be ESTABLISHED —
            // the caller abstains (the conservative rule; the
            // autowiring path may still inject it).
            return null;
          }
          frontier.add(new Object[] {(Class<?>) supertype, empty});
        }
      }
    }
    return null;
  }

  /**
   * One generic-argument compatibility check, matching Spring 5.3's
   * generics-as-qualifiers semantics (probed against
   * DefaultListableBeanFactory#isTypeMatch): INVARIANT equality for
   * concrete classes, COVARIANT matching inside class arrays,
   * structural comparison of generic arrays, wildcard bounds enforced
   * on both sides, nested parameterized types recursed with the bean
   * side's type variables substituted — and REJECTION of unresolved
   * forms (a raw or type-variable instantiation does not satisfy a
   * parameterized member; the erasure-era "unresolved matches"
   * reading was disproved by the probe).
   */
  private static boolean argumentCompatible(Type declared, Type bean,
      Map<TypeVariable<?>, Type> substitution) {
    Type resolvedBean = resolveThrough(bean, substitution);
    if (resolvedBean instanceof GenericArrayType) {
      // CodeRabbit thread 5011972551: a generic-array candidate whose
      // components the retained substitution resolves (T[] -> String[]
      // through substituteNested's h64j Class-array rebuild) is
      // classified AFTER the substitution — the rebuilt Class array
      // reaches the covariant class-array compare instead of the
      // unresolved reject. A component with no replacement stays a
      // GenericArrayType and still rejects below (the safe direction).
      resolvedBean = substituteNested(resolvedBean, substitution);
    }
    if (declared instanceof WildcardType) {
      if (isUnresolved(resolvedBean)) {
        return false;
      }
      return wildcardAccepts((WildcardType) declared, resolvedBean, substitution);
    }
    if (resolvedBean instanceof WildcardType) {
      // PR #315 round-6 (probed): a CANDIDATE wildcard does not prove
      // a concrete binding — a Repo<? extends User> factory return left
      // the Repo<User> field unset even though the bound admits User.
      // Wildcards are honored on the INJECTION point only. (h51; the
      // branch is reachable once PR2's declared-return arm lands — at
      // PR1 the unresolved-T reject fires first for producer beans.)
      return false;
    }
    if (declared instanceof GenericArrayType
        && resolvedBean instanceof GenericArrayType) {
      return argumentCompatible(
          ((GenericArrayType) declared).getGenericComponentType(),
          ((GenericArrayType) resolvedBean).getGenericComponentType(), substitution);
    }
    // Mixed array forms (PR #315 round-10): a generic-array declared
    // argument against an array CLASS compares component-wise — a RAW
    // component class under a parameterized declared component carries no
    // constraint (the valid bindings the probe reported); any other
    // component mismatch rejects through the normal rules.
    if (declared instanceof GenericArrayType
        && resolvedBean instanceof Class && ((Class<?>) resolvedBean).isArray()) {
      return argumentCompatible(((GenericArrayType) declared).getGenericComponentType(),
          ((Class<?>) resolvedBean).getComponentType(), substitution);
    }
    if (resolvedBean instanceof GenericArrayType
        && declared instanceof Class && ((Class<?>) declared).isArray()) {
      return argumentCompatible(((Class<?>) declared).getComponentType(),
          ((GenericArrayType) resolvedBean).getGenericComponentType(), substitution);
    }
    if (declared instanceof ParameterizedType && resolvedBean instanceof Class) {
      // A NESTED raw class argument must EQUAL the declared raw type
      // (PR #315 round-12: Spring compares nested arguments
      // invariantly — an assignable-but-unequal subclass like OrderList
      // under List<User> is a mismatch; the raw List component control
      // still matches exactly). h65. EXCEPT an owner-qualified declared
      // type (Outer<String>.Inner) against a raw inner Class
      // (Outer.Inner): the raw class carries no owner and the corpus
      // raw-equal probe never covered owner-qualified shapes —
      // compatibility cannot be ESTABLISHED, so the mixed owner form
      // abstains (synthesis finding 2; a real Spring probe is the
      // residual). h64m.
      if (((ParameterizedType) declared).getOwnerType() != null) {
        return false;
      }
      Class<?> declaredRaw = (Class<?>) ((ParameterizedType) declared).getRawType();
      return declaredRaw.equals(resolvedBean);
    }
    if (declared instanceof Class && resolvedBean instanceof ParameterizedType) {
      // A concrete declared argument against a parameterized bean argument
      // is a known mismatch (probed: Repo<String> rejects Repo<List<User>>
      // in both directions). h50.
      return false;
    }
    if (isUnresolved(declared) || isUnresolved(resolvedBean)) {
      // A raw/type-variable/generic-array instantiation cannot be
      // ESTABLISHED as compatible (PR #315 round-6 probes: Spring's
      // isTypeMatch rejects it, while the autowiring path may still
      // inject it — the two disagree). The capture abstains — the
      // conservative rule, the safe direction. (Array PAIRS were
      // already compared structurally above.)
      return false;
    }
    if (declared instanceof Class && resolvedBean instanceof Class) {
      Class<?> declaredClass = (Class<?>) declared;
      Class<?> beanClass = (Class<?>) resolvedBean;
      if (declaredClass.isArray() && beanClass.isArray()) {
        return arrayComponentsCompatible(declaredClass, beanClass);
      }
      // Invariant: Spring does not inject a Repo<Child> bean into a
      // Repo<Parent> member (PR #315 round-3 finding 3). h38.
      return declaredClass.equals(beanClass);
    }
    if (declared instanceof ParameterizedType && resolvedBean instanceof ParameterizedType) {
      ParameterizedType declaredParameterized = (ParameterizedType) declared;
      ParameterizedType beanParameterized = (ParameterizedType) resolvedBean;
      Class<?> declaredRaw = (Class<?>) declaredParameterized.getRawType();
      Class<?> beanRaw = (Class<?>) beanParameterized.getRawType();
      if (declaredRaw.equals(beanRaw)) {
        // Owner-qualified parameterized types carry their variable in the
        // OWNER (the arguments array is EMPTY for e.g. Outer<T>.Inner), so
        // an arguments-only comparison accepts any owner — a bean
        // realizing Repo<Outer<Order>.Inner> would satisfy a declared
        // Repo<Outer<String>.Inner> member (area-2 review finding 2). The
        // corpus pinned owners only on the wildcard lower-bound path
        // (h64i); the owners are compared here too. h64k/h64l.
        if (!ownerCompatible(declaredParameterized.getOwnerType(),
            beanParameterized.getOwnerType(), substitution)) {
          return false;
        }
        Type[] declaredArguments = declaredParameterized.getActualTypeArguments();
        Type[] beanArguments = beanParameterized.getActualTypeArguments();
        if (declaredArguments.length != beanArguments.length) {
          // Unreachable through reflection; the defensive direction
          // abstains (OCR round 2 — the fourth site of the arity
          // family, this one in the recursion).
          return false;
        }
        for (int i = 0; i < declaredArguments.length; i++) {
          if (!argumentCompatible(declaredArguments[i], beanArguments[i],
              substitution)) {
            return false;
          }
        }
        return true;
      }
      // Different nested raw types: probed against Spring 5.3.31 —
      // generics-as-qualifiers matching is EXACT (Repo<ArrayList<User>>
      // does not satisfy Repo<List<User>>). h44.
      return false;
    }
    // Resolved-but-different argument forms (e.g. a Class against a
    // ParameterizedType): a known mismatch — reject (PR #315 round-5,
    // probed: Repo<String> does not satisfy Repo<List<User>>). h50.
    return false;
  }

  /**
   * True when the OWNER types of two same-raw parameterized types are
   * compatible (area-2 review finding 2): the bean side's owner is
   * rebuilt through the retained substitution (an unresolved
   * {@code Outer<T>} owner must reach {@code Outer<String>} before the
   * comparison) and the two owners then compare through the normal
   * argument rules — invariant for classes, recursed for parameterized
   * owners, rejected for mixed owner forms (the safe direction). Null
   * owners (top-level parameterized types) match only null owners.
   */
  private static boolean ownerCompatible(Type declaredOwner, Type beanOwner,
      Map<TypeVariable<?>, Type> substitution) {
    if (declaredOwner == null && beanOwner == null) {
      return true;
    }
    if (declaredOwner == null || beanOwner == null) {
      // An owner-qualified type against a top-level one: a known
      // mismatch — reject.
      return false;
    }
    return argumentCompatible(declaredOwner,
        substituteNested(beanOwner, substitution), substitution);
  }

  /**
   * Class arrays are covariant in Java and Spring honors that (probed:
   * a Repo&lt;Integer[]&gt; bean is injected into a Repo&lt;Number[]&gt;
   * member; Repo&lt;String[]&gt; is rejected) — compare component types
   * with assignability, recursing through nested arrays. Reachable on
   * the PR1 runtime path (a Class-Class array argument pair from
   * compareResolvedArguments); its pinning cells h49/h49b land in PR2
   * per the issue's cell-to-PR mapping, so the branch ships PR1-unpinned
   * as a receipted residual (corpus-probed semantics, PR #315
   * lines 1750-1754; PR2's lane closes the pin).
   */
  private static boolean arrayComponentsCompatible(Class<?> declared,
      Class<?> bean) {
    Class<?> declaredComponent = declared;
    Class<?> beanComponent = bean;
    while (declaredComponent.isArray() && beanComponent.isArray()) {
      declaredComponent = declaredComponent.getComponentType();
      beanComponent = beanComponent.getComponentType();
    }
    return declaredComponent.isAssignableFrom(beanComponent);
  }

  /**
   * True when {@code other} satisfies the wildcard's bounds: within the
   * upper bounds and above the lower bounds (`? extends User` accepts
   * User and its subtypes; `? super User` accepts User's supertypes).
   * Class bounds use assignability; parameterized upper bounds resolve
   * through the candidate's supertype closure (a raw candidate carries
   * no constraint); parameterized lower bounds accept the exact
   * instantiation and compatible supertype instantiations resolved
   * through the BOUND's hierarchy (PR #315 rounds 10-11, positive and
   * negative cells for both bounds: h62a-d, h64a-e).
   */
  private static boolean wildcardAccepts(WildcardType wildcard, Type other,
      Map<TypeVariable<?>, Type> substitution) {
    for (Type upper : wildcard.getUpperBounds()) {
      if (upper == Object.class) {
        continue;
      }
      if (upper instanceof Class && other instanceof Class) {
        if (!((Class<?>) upper).isAssignableFrom((Class<?>) other)) {
          return false;
        }
      } else if (upper instanceof Class && other instanceof ParameterizedType) {
        Class<?> upperClass = (Class<?>) upper;
        Class<?> otherRaw = (Class<?>) ((ParameterizedType) other).getRawType();
        if (!upperClass.isAssignableFrom(otherRaw)) {
          return false;
        }
      } else if (upper instanceof ParameterizedType
          && other instanceof ParameterizedType) {
        if (!parameterizedWithinBound((ParameterizedType) upper,
            (ParameterizedType) other, substitution)) {
          return false;
        }
      } else if (upper instanceof ParameterizedType && other instanceof Class) {
        Class<?> upperRaw = (Class<?>) ((ParameterizedType) upper).getRawType();
        if (!upperRaw.isAssignableFrom((Class<?>) other)) {
          return false;
        }
        // CodeRabbit thread 5011972563: an OWNER-QUALIFIED upper bound
        // against a raw inner Class bypasses the mixed-owner abstention
        // (the h64m rule) — the null hierarchy resolution would carry
        // no constraint and accept. Owner-qualified bounds abstain;
        // top-level raw bounds keep h62e's no-constraint semantics.
        if (((ParameterizedType) upper).getOwnerType() != null) {
          return false;
        }
        // A raw class under a parameterized upper bound: resolve its
        // instantiation; raw or unresolvable carries no constraint.
        Object[] resolution = genericArgumentsOf(upperRaw, (Class<?>) other, null);
        if (resolution != null
            && !compareResolvedArguments((ParameterizedType) upper, resolution)) {
          return false;
        }
      } else {
        return false;
      }
    }
    // java.lang.reflect.WildcardType contracts at most ONE lower
    // bound, so an early return inside this loop skips nothing (OCR
    // finding; the loop shape stays for symmetry with the upper loop).
    for (Type lower : wildcard.getLowerBounds()) {
      if (lower instanceof Class && other instanceof Class) {
        if (!((Class<?>) other).isAssignableFrom((Class<?>) lower)) {
          return false;
        }
      } else if (lower instanceof ParameterizedType
          && other instanceof ParameterizedType) {
        ParameterizedType lowerParameterized = (ParameterizedType) lower;
        ParameterizedType otherParameterized = (ParameterizedType) other;
        if (lowerParameterized.getRawType().equals(otherParameterized.getRawType())) {
          // CodeRabbit thread 5012540584: the lower-bound mirror of
          // parameterizedWithinBound's owner check — owner-qualified
          // bounds compare owners before the (possibly empty) argument
          // loop. h65a/h64i.
          if (!ownerCompatible(lowerParameterized.getOwnerType(),
              otherParameterized.getOwnerType(), substitution)) {
            return false;
          }
          Type[] lowerArguments = lowerParameterized.getActualTypeArguments();
          Type[] otherArguments = otherParameterized.getActualTypeArguments();
          if (lowerArguments.length != otherArguments.length) {
            // Unreachable through reflection; the defensive direction
            // abstains (OCR finding, arity family).
            return false;
          }
          // PR #315 round-24: the candidate argument must ACCEPT the
          // whole lower bound — the comparison direction is the OUTER
          // ? super's (the other accepts the lower), not the inner
          // upper-bound's. Test whether OTHER satisfies LOWER.
          for (int i = 0; i < lowerArguments.length; i++) {
            if (!lowerArgumentAccepts(lowerArguments[i], otherArguments[i],
                substitution)) {
              return false;
            }
          }
        } else {
          // PR #315 round-11: the candidate's argument is a SUPERTYPE
          // instantiation of the bound (Collection<User> under
          // ? super List<User> — List<User> is assignable to it). Resolve
          // the BOUND's instantiation of the other's raw through the
          // bound's own hierarchy, SEEDED with the bound's own arguments
          // (the mirror of the h62a upper-bound fix, direction flipped:
          // this BFS walks the BOUND's hierarchy, so a raw/unresolvable
          // resolution REJECTS — probed: a raw Collection supertype on
          // the declared side is a Spring-side mismatch, the false-
          // binding direction). h64a/h64b/h64c.
          Class<?> lowerRaw = (Class<?>) lowerParameterized.getRawType();
          Class<?> otherRaw = (Class<?>) otherParameterized.getRawType();
          if (!otherRaw.isAssignableFrom(lowerRaw)) {
            return false;
          }
          Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>(substitution);
          // CodeRabbit thread 5012686327: the BOUND type's owner chain
          // seeds before its own arguments — the walk through the
          // bound's hierarchy resolves the owner's variables.
          seedOwnerArguments(lowerParameterized, seed, substitution);
          TypeVariable<?>[] variables = lowerRaw.getTypeParameters();
          Type[] lowerArguments = lowerParameterized.getActualTypeArguments();
          for (int i = 0; i < variables.length && i < lowerArguments.length; i++) {
            seed.put(variables[i], lowerArguments[i]);
          }
          Object[] resolution = genericArgumentsOf(otherRaw, lowerRaw, seed);
          if (resolution == null) {
            // The bound's hierarchy realizes the supertype RAW — a
            // Spring-side mismatch (the plan-review round-1 probe), and
            // accepting it would fabricate a binding. h64c.
            return false;
          }
          // CodeRabbit thread 5011972568: the CANDIDATE argument is the
          // declared side of this reversed comparison and can still
          // carry unresolved variables the retained substitution
          // establishes (Collection<T> with T -> String) — substitute
          // before comparing, the mirror of the same-raw path's h64f
          // rule. Resolved mismatches (Collection<Integer>) still
          // reject through the normal rules (h64q).
          return compareResolvedArguments(
              (ParameterizedType) substituteNested(otherParameterized,
                  substitution), resolution);
        }
      } else if (lower instanceof ParameterizedType && other instanceof Class) {
        // PR #315 round-12: the Class argument must ACCEPT the lower
        // bound — its raw type must be assignable FROM the bound's raw
        // (String rejects ? super List<User>; Object stays eligible).
        // h66/h66b. CodeRabbit thread 5011972563: an OWNER-QUALIFIED
        // lower bound against a raw inner Class is the h64m mixed-owner
        // form — abstain (top-level raw bounds keep h67b's semantics).
        if (((ParameterizedType) lower).getOwnerType() != null) {
          return false;
        }
        Class<?> lowerRaw = (Class<?>) ((ParameterizedType) lower).getRawType();
        return ((Class<?>) other).isAssignableFrom(lowerRaw);
      } else {
        return false;
      }
    }
    return true;
  }

  /**
   * The ? super bound's argument accepts the candidate's argument
   * (PR #315 round-24): for the outer ? super List<Integer>, the
   * candidate List<Integer> does NOT satisfy ? super List<? extends Number>
   * when the inner ? extends Number's upper bound (Number) does not
   * accept Integer via the LOWER-BOUND direction. Verify the candidate's
   * argument is a supertype-instantiation of the bound's argument.
   */
  private static boolean lowerArgumentAccepts(Type boundArgument,
      Type candidateArgument, Map<TypeVariable<?>, Type> substitution) {
    Type resolvedCandidate = resolveThrough(candidateArgument, substitution);
    if (resolvedCandidate instanceof GenericArrayType) {
      // CodeRabbit thread 5012540575: a generic-array candidate whose
      // components the retained substitution resolves (T[] ->
      // String[].class) is classified BEFORE the unresolved gate — the
      // mirror of argumentCompatible's normalization. A component with
      // no replacement stays a GenericArrayType and still rejects
      // below (the safe direction). h64x/h64y.
      resolvedCandidate = substituteNested(resolvedCandidate, substitution);
    }
    if (boundArgument instanceof GenericArrayType) {
      // CodeRabbit thread 5012540575 (second requirement): a generic
      // array written in the member's DECLARED type is always fully
      // resolved (the declared side carries no variables) — compare it
      // structurally through the normal argument rules instead of
      // rejecting it solely for being a GenericArrayType. Unresolved
      // CANDIDATE components still reject inside argumentCompatible
      // (h65f/h65g; the h64x/h64y candidate normalization above runs
      // first).
      return argumentCompatible(boundArgument, resolvedCandidate,
          substitution);
    }
    if (isUnresolved(boundArgument) || isUnresolved(resolvedCandidate)) {
      return false;
    }
    if (boundArgument instanceof WildcardType) {
      // Unreachable through the unresolved gate above (isUnresolved
      // includes WildcardType): a wildcard in either argument position
      // under ? super already rejected. Kept explicit so a future edit
      // to the gate cannot silently turn wildcard pairs into the
      // equality compares below — reject, the conservative direction.
      return false;
    }
    if (boundArgument instanceof Class && resolvedCandidate instanceof Class) {
      // PR #315 round-25: concrete type arguments are INVARIANT inside
      // a lower bound — Repo<List<Number>> does NOT satisfy
      // ? super List<Integer> (their inner arguments differ). Only
      // EXACT equality accepts (the assignability direction was wrong).
      return ((Class<?>) boundArgument).equals(resolvedCandidate);
    }
    if (boundArgument instanceof ParameterizedType) {
      // PR #315 review (h64f): apply the retained substitutions INSIDE
      // concrete lower-bound arguments before the invariant comparison —
      // the candidate's nested argument can still carry unresolved type
      // variables (Base<T> implements Repo<List<List<T>>> with T -> String
      // retained), and comparing it un-substituted rejects a valid
      // binding. Concrete arguments remain invariant: a substituted
      // argument that still differs rejects (h64g).
      Type substituted = substituteNested(resolvedCandidate, substitution);
      return boundArgument.equals(substituted);
    }
    // Concrete type arguments inside a lower bound are invariant: only
    // exact structural equality accepts (Repo<List<Integer>> satisfies
    // ? super List<Integer>).
    return boundArgument.equals(resolvedCandidate);
  }

  /**
   * Rebuilds a concrete type with the retained substitution applied
   * INSIDE it (PR #315 review, h64f): type variables resolve through the
   * substitution, parameterized/wildcard/generic-array arguments rebuild
   * recursively; anything else returns unchanged.
   */
  private static Type substituteNested(Type type,
      Map<TypeVariable<?>, Type> substitution) {
    return substituteNested(type, substitution, new LinkedHashSet<String>());
  }

  /**
   * The path-tracked recursion (PR #315 round-2 review, h64h): resolving a
   * variable CONTINUES inside its replacement ({@code T -> List<U>} with
   * {@code U -> String} must reach {@code List<String>}), and a
   * replacement that refers back to a variable already on the traversal
   * path stops there — leaving it unresolved rejects downstream (the
   * safe direction) instead of recursing forever.
   */
  private static Type substituteNested(Type type,
      Map<TypeVariable<?>, Type> substitution, Set<String> path) {
    if (substitution == null) {
      return type;
    }
    if (type instanceof TypeVariable) {
      TypeVariable<?> variable = (TypeVariable<?>) type;
      String pathKey = variable.getName() + "@"
          + System.identityHashCode(variable.getGenericDeclaration());
      if (!path.add(pathKey)) {
        return type;
      }
      try {
        Type resolved = resolveThrough(type, substitution);
        if (resolved == type) {
          return type;
        }
        return substituteNested(resolved, substitution, path);
      } finally {
        path.remove(pathKey);
      }
    }
    if (type instanceof ParameterizedType) {
      ParameterizedType parameterized = (ParameterizedType) type;
      Type[] arguments = parameterized.getActualTypeArguments();
      Type[] substituted = new Type[arguments.length];
      boolean changed = false;
      for (int i = 0; i < arguments.length; i++) {
        substituted[i] = substituteNested(arguments[i], substitution, path);
        changed |= substituted[i] != arguments[i];
      }
      // PR #315 round-2 review (h64i control): the OWNER substitutes too —
      // a variable can sit in Outer<T> while Inner has no arguments of
      // its own; reflection equality compares owners, so the rebuilt
      // type carries the resolved owner. On the Rule E path the
      // resolution machinery usually substitutes the owner upstream
      // (h64i pins the shape green); this keeps the rebuild correct for
      // any type that reaches it unsubstituted.
      Type owner = parameterized.getOwnerType();
      Type substitutedOwner = owner == null ? null
          : substituteNested(owner, substitution, path);
      changed |= substitutedOwner != owner;
      if (!changed) {
        return type;
      }
      final Type resolvedOwner = substitutedOwner;
      return new ParameterizedType() {
        @Override
        public Type[] getActualTypeArguments() {
          return substituted;
        }

        @Override
        public Type getRawType() {
          return parameterized.getRawType();
        }

        @Override
        public Type getOwnerType() {
          return resolvedOwner;
        }

        @Override
        public boolean equals(Object other) {
          if (!(other instanceof ParameterizedType)) {
            return false;
          }
          ParameterizedType compared = (ParameterizedType) other;
          return getRawType().equals(compared.getRawType())
              && Objects.equals(getOwnerType(), compared.getOwnerType())
              && Arrays.equals(getActualTypeArguments(),
                  compared.getActualTypeArguments());
        }

        @Override
        public int hashCode() {
          // The owner participates in equals, so it participates in
          // the hash (OCR finding; the JDK's ParameterizedTypeImpl
          // hashes the owner too).
          return Arrays.hashCode(getActualTypeArguments())
              ^ getRawType().hashCode()
              ^ (resolvedOwner == null ? 0 : resolvedOwner.hashCode());
        }
      };
    }
    if (type instanceof WildcardType) {
      WildcardType wildcard = (WildcardType) type;
      Type[] upper = wildcard.getUpperBounds();
      Type[] lower = wildcard.getLowerBounds();
      Type[] substitutedUpper = new Type[upper.length];
      Type[] substitutedLower = new Type[lower.length];
      boolean changed = false;
      for (int i = 0; i < upper.length; i++) {
        substitutedUpper[i] = substituteNested(upper[i], substitution, path);
        changed |= substitutedUpper[i] != upper[i];
      }
      for (int i = 0; i < lower.length; i++) {
        substitutedLower[i] = substituteNested(lower[i], substitution, path);
        changed |= substitutedLower[i] != lower[i];
      }
      if (!changed) {
        return type;
      }
      return new WildcardType() {
        @Override
        public Type[] getUpperBounds() {
          return substitutedUpper;
        }

        @Override
        public Type[] getLowerBounds() {
          return substitutedLower;
        }

        @Override
        public boolean equals(Object other) {
          if (!(other instanceof WildcardType)) {
            return false;
          }
          WildcardType compared = (WildcardType) other;
          return Arrays.equals(getUpperBounds(), compared.getUpperBounds())
              && Arrays.equals(getLowerBounds(), compared.getLowerBounds());
        }

        @Override
        public int hashCode() {
          return Arrays.hashCode(getUpperBounds())
              ^ Arrays.hashCode(getLowerBounds());
        }
      };
    }
    if (type instanceof GenericArrayType) {
      GenericArrayType array = (GenericArrayType) type;
      Type component = array.getGenericComponentType();
      Type substitutedComponent = substituteNested(component, substitution, path);
      if (substitutedComponent == component) {
        return type;
      }
      // PR #315 round-2 review (h64j): a component that resolved to a
      // CLASS rebuilds as the runtime array class — the bound side
      // carries String[].class, and a GenericArrayType wrapper never
      // equals it. (The parameterized-component half of the corpus
      // claim — List<String>[] components keep the GenericArrayType
      // representation — is corpus behavior left UNPINNED at PR1;
      // only the Class-rebuild half is discriminated, h64j.)
      if (substitutedComponent instanceof Class) {
        return java.lang.reflect.Array
            .newInstance((Class<?>) substitutedComponent, 0).getClass();
      }
      return new GenericArrayType() {
        @Override
        public Type getGenericComponentType() {
          return substitutedComponent;
        }

        @Override
        public boolean equals(Object other) {
          return other instanceof GenericArrayType
              && substitutedComponent.equals(
                  ((GenericArrayType) other).getGenericComponentType());
        }

        @Override
        public int hashCode() {
          return substitutedComponent.hashCode();
        }
      };
    }
    return type;
  }

  /**
   * A parameterized upper bound accepts a parameterized bean argument
   * with the same raw (recursed) or with the bean's resolved
   * instantiation of the bound's raw (a raw/unresolvable instantiation
   * carries no constraint).
   */
  private static boolean parameterizedWithinBound(ParameterizedType bound,
      ParameterizedType other, Map<TypeVariable<?>, Type> substitution) {
    Class<?> boundRaw = (Class<?>) bound.getRawType();
    Class<?> otherRaw = (Class<?>) other.getRawType();
    if (boundRaw.equals(otherRaw)) {
      // CodeRabbit thread 5012540584: an owner-qualified type carries
      // its variable in the OWNER (the argument array is EMPTY for
      // Outer<T>.Inner), so an arguments-only loop is owner-blind —
      // the same ownerCompatible check the plain path applies (h64k).
      // h64z/h65b.
      if (!ownerCompatible(bound.getOwnerType(), other.getOwnerType(),
          substitution)) {
        return false;
      }
      Type[] boundArguments = bound.getActualTypeArguments();
      Type[] otherArguments = other.getActualTypeArguments();
      if (boundArguments.length != otherArguments.length) {
        // Unreachable through reflection; the defensive direction
        // abstains (OCR finding, arity family).
        return false;
      }
      for (int i = 0; i < boundArguments.length; i++) {
        if (!argumentCompatible(boundArguments[i], otherArguments[i], substitution)) {
          return false;
        }
      }
      return true;
    }
    if (boundRaw.isAssignableFrom(otherRaw)) {
      // Seed the resolution with the INCOMING substitution FIRST (PR #315
      // round-16: UserRepo extends Base<User> with Base<T> implements
      // Repo<ArrayList<T>> — the outer traversal already recorded T→User and
      // dropping it abstains a valid binding), then the OTHER type's own
      // arguments so its variables resolve through the hierarchy. h78/h78b.
      Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>(substitution);
      // CodeRabbit thread 5012686327: the CANDIDATE's owner chain seeds
      // before its own arguments — the candidate's owner instantiation
      // overrides the stale outer traversal bindings.
      seedOwnerArguments(other, seed, substitution);
      TypeVariable<?>[] variables = otherRaw.getTypeParameters();
      Type[] otherArguments = other.getActualTypeArguments();
      for (int i = 0; i < variables.length && i < otherArguments.length; i++) {
        // CodeRabbit threads 5011972573 + 5012117207 + 5012415207: the
        // candidate's argument is SUBSTITUTED through the incoming map
        // FIRST, then installed OVER the outer instantiation — an
        // EXPLICIT argument (Base<Integer>) overrides the outer binding
        // (the candidate really realizes Tag<Integer>), and a NESTED
        // self-reference (List<T> with T -> String) installs the
        // substituted List<String> (the candidate realizes
        // Tag<List<String>>, not the outer Tag<String>). The install is
        // skipped only when the RESOLVED argument still contains the
        // variable being mapped — a remaining cycle (an unresolvable
        // self-reference), the safe direction (h64v/h64w/h64t/h64u;
        // the direct-T control resolves to the outer value itself,
        // h64r/h64s).
        Type argument = otherArguments[i];
        Type resolved = substituteNested(argument, substitution);
        // CodeRabbit thread 5012540596: an UNRESOLVED candidate
        // variable must not create a cross-variable mapping (a raw
        // bean of Base<A,B> implements Repo<Base<B,String>>, Tag<A>
        // would install A -> B and B -> String and match Tag<String>
        // through the chain — nothing was established). Unresolved
        // resolved-arguments skip the install; a remaining cycle
        // (resolved still containing the variable being mapped) skips
        // it too. h65c; h64r/h64t/h64u/h64v/h64w preserved.
        if (!isUnresolved(resolved) && !containsVariable(resolved, variables[i])) {
          seed.put(variables[i], resolved);
        }
      }
      Object[] resolution = genericArgumentsOf(boundRaw, otherRaw, seed);
      if (resolution == null) {
        return true;
      }
      return compareResolvedArguments(bound, resolution);
    }
    return false;
  }

  /**
   * Seeds the OWNER chain's arguments into the walk substitution
   * (CodeRabbit thread 5012686327): a non-static inner type's
   * supertypes use the owner's variables, and the candidate's owner
   * instantiation ({@code Outer<Integer>.Inner}) is the authoritative
   * binding for them — it overrides the stale outer traversal
   * bindings ({@code Outer.O -> String} from
   * {@code Bean extends Outer<String>}). Walked from the outermost
   * owner inward, each owner's raw-type parameters map to its actual
   * arguments (resolved through the incoming substitution first);
   * installed AFTER the incoming substitution so they override stale
   * entries. The explicit-argument override and unresolved-variable
   * rejection rules of the seed loop apply here too.
   */
  private static void seedOwnerArguments(Type type,
      Map<TypeVariable<?>, Type> seed, Map<TypeVariable<?>, Type> substitution) {
    if (!(type instanceof ParameterizedType)) {
      return;
    }
    Type owner = ((ParameterizedType) type).getOwnerType();
    if (owner == null) {
      return;
    }
    // Outermost owner first, so inner owners override outer ones.
    seedOwnerArguments(owner, seed, substitution);
    if (owner instanceof ParameterizedType) {
      ParameterizedType ownerParameterized = (ParameterizedType) owner;
      Class<?> ownerRaw = (Class<?>) ownerParameterized.getRawType();
      TypeVariable<?>[] variables = ownerRaw.getTypeParameters();
      Type[] arguments = ownerParameterized.getActualTypeArguments();
      for (int i = 0; i < variables.length && i < arguments.length; i++) {
        Type resolved = substituteNested(arguments[i], substitution);
        if (!isUnresolved(resolved)
            && !containsVariable(resolved, variables[i])) {
          seed.put(variables[i], resolved);
        }
      }
    }
  }

  /** True when the type tree contains ANY type variable (the
   *  declaring-context rule of the producer branch — CodeRabbit thread
   *  5019427494). Type trees are finite, so the recursion terminates. */
  private static boolean containsTypeVariable(Type type) {
    if (type == null) {
      return false;
    }
    if (type instanceof TypeVariable) {
      return true;
    }
    if (type instanceof ParameterizedType) {
      ParameterizedType parameterized = (ParameterizedType) type;
      if (containsTypeVariable(parameterized.getOwnerType())) {
        return true;
      }
      for (Type argument : parameterized.getActualTypeArguments()) {
        if (containsTypeVariable(argument)) {
          return true;
        }
      }
      return false;
    }
    if (type instanceof GenericArrayType) {
      return containsTypeVariable(
          ((GenericArrayType) type).getGenericComponentType());
    }
    if (type instanceof WildcardType) {
      WildcardType wildcard = (WildcardType) type;
      for (Type bound : wildcard.getUpperBounds()) {
        if (containsTypeVariable(bound)) {
          return true;
        }
      }
      for (Type bound : wildcard.getLowerBounds()) {
        if (containsTypeVariable(bound)) {
          return true;
        }
      }
    }
    return false;
  }

  /** True when the type tree contains the variable (identity: a
   *  TypeVariable carries no equals). Type trees are finite, so the
   *  recursion terminates. */
  private static boolean containsVariable(Type type, TypeVariable<?> variable) {
    if (type == null) {
      return false;
    }
    if (type == variable) {
      return true;
    }
    if (type instanceof ParameterizedType) {
      ParameterizedType parameterized = (ParameterizedType) type;
      if (containsVariable(parameterized.getOwnerType(), variable)) {
        return true;
      }
      for (Type argument : parameterized.getActualTypeArguments()) {
        if (containsVariable(argument, variable)) {
          return true;
        }
      }
      return false;
    }
    if (type instanceof GenericArrayType) {
      return containsVariable(
          ((GenericArrayType) type).getGenericComponentType(), variable);
    }
    if (type instanceof WildcardType) {
      WildcardType wildcard = (WildcardType) type;
      for (Type bound : wildcard.getUpperBounds()) {
        if (containsVariable(bound, variable)) {
          return true;
        }
      }
      for (Type bound : wildcard.getLowerBounds()) {
        if (containsVariable(bound, variable)) {
          return true;
        }
      }
    }
    return false;
  }

  /** Chases type variables through the substitution map, with a cycle
   *  guard: a repeated variable (e.g. a seed mapping T→U→T) marks the
   *  shape unresolvable — the caller abstains rather than stall
   *  (PR #315 round-6). */
  private static Type resolveThrough(Type type, Map<TypeVariable<?>, Type> substitution) {
    Type current = type;
    Set<String> visited = new LinkedHashSet<>();
    while (current instanceof TypeVariable && substitution != null) {
      TypeVariable<?> variable = (TypeVariable<?>) current;
      if (!visited.add(variable.getName() + "@"
          + System.identityHashCode(variable.getGenericDeclaration()))) {
        return current;
      }
      Type replacement = substitution.get(variable);
      if (replacement == null || replacement == current) {
        break;
      }
      current = replacement;
    }
    return current;
  }

  /** True for type variables, wildcards, and generic arrays (unverifiable
   *  through this bounded check — no constraint). */
  private static boolean isUnresolved(Type type) {
    return type instanceof TypeVariable || type instanceof WildcardType
        || type instanceof GenericArrayType;
  }
}
