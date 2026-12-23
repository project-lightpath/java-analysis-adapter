import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loop-2 of the capture harness (issue #373, S3 of the #308 rebuild): the
 * binding pass over the ACTIVE scanned beans. Emits ONLY what the
 * container reports — one resolvedBindings row per observed,
 * injection-point-attributable edge; every shape whose selection cannot
 * be proven abstains (an absent row keeps the adapter's source-only
 * grade; fail-open is forbidden).
 *
 * <p>Rules A–D and the F3 restriction are documented at their sites with
 * their receipts (PLAN-258/PLAN-269, PR #315): Rule A — factory-product
 * and supplier-created constructors were invoked by the factory/supplier,
 * never Spring. Rule B — a type requested by more than one member
 * abstains for all of them. Rule C — a non-autowire-candidate type-match
 * was never Spring's selection. Rule D — qualifier-annotated,
 * @Value-annotated (direct or composed), and @Lazy points abstain. F3 —
 * a type-match set intersected with the recorded dependency edges must
 * be a singleton (getDependenciesForBean alone is never evidence).
 *
 * <p>Owner identity: the binding OWNER is the product class for
 * factory-method beans (Spring injects the product's members), the
 * source-recovered identity for ordinary beans — {@link #bindingOwnerType},
 * introduced here and reused by S5's count passes BY IMPORT. Explicit
 * constructor argument values and property values read the MERGED
 * definition (S2's {@code ContainerSurface.mergedDefinition}) — never a
 * second merge path.
 *
 * <p>Rule E seam (issues #373/#374): {@code emitBinding} calls
 * {@code GenericQualifierMatcher.compatible(...)}, whose body S4
 * REPLACED — parameterized members are verified against the bound
 * bean's generic instantiation; raw/erased members pass; a bare
 * type-variable member passes the seam and abstains through the
 * member-shape rule of THIS pass, which stays regardless of the body.
 *
 * <p>S5 (issue #375): a factory-shaped BOUND target — the merged
 * definition's bean class assignable to FactoryBean, a producer whose
 * declared return is assignable, or a registered singleton implementing
 * it — passes only through FactoryProductRules.classifyFactoryProduced
 * + factoryTargetObservable (the CR3 binding arm; the binding edge is
 * the proven-creation leg, the cache read the non-null evidence). The
 * partial-observation guard
 * (FactoryProductRules.ownerObservation, keyed by THIS
 * class's bindingOwnerType) abstains a whole owner class when any
 * eligible singleton definition of it is unobserved — the S3-boundary
 * fail-open residual is closed.
 *
 * <p>Reflection-only and Java-8 compatible: compiles against the TARGET
 * application's toolchain with no Spring classes on the compile classpath.
 */
final class BindingScanner {

  private static final String AUTOWIRED_ANNOTATION =
      "org.springframework.beans.factory.annotation.Autowired";
  private static final String VALUE_ANNOTATION =
      "org.springframework.beans.factory.annotation.Value";
  private static final String LAZY_ANNOTATION =
      "org.springframework.context.annotation.Lazy";

  /** Rule D's qualifier FQN set (Spring 5.3's
   *  QualifierAnnotationAutowireCandidateResolver honors the javax
   *  variants and @Named). tryLoad'd: absent classes are inert. */
  private static final String[] QUALIFIER_ANNOTATIONS = {
      "org.springframework.beans.factory.annotation.Qualifier",
      "javax.inject.Qualifier",
      "javax.inject.Named",
      "jakarta.inject.Qualifier",
      "jakarta.inject.Named",
  };

  private BindingScanner() {}

  /**
   * The binding rows for the ACTIVE scanned beans, in scan order,
   * coalesced (two definitions of the same class produce identical
   * (site, target) rows — duplicates are not contradictory selections).
   * The whole pass abstains when the {@code @Autowired} annotation class
   * is absent (the safety valve that keeps annotation-less surfaces
   * inert rather than failing the capture).
   */
  static List<String> scan(Object factory, Set<String> packages,
      CandidateScanner.ScanResult scanResult) throws Exception {
    List<String> bindings = new ArrayList<>();
    Class<?> autowired = ContainerSurface.tryLoad(AUTOWIRED_ANNOTATION);
    if (autowired == null) {
      return bindings;
    }
    List<Class<?>> qualifierAnnotations = new ArrayList<>();
    for (String fqn : QUALIFIER_ANNOTATIONS) {
      Class<?> qualifier = ContainerSurface.tryLoad(fqn);
      if (qualifier != null) {
        qualifierAnnotations.add(qualifier);
      }
    }
    Class<?> valueAnnotation = ContainerSurface.tryLoad(VALUE_ANNOTATION);
    Class<?> lazyAnnotation = ContainerSurface.tryLoad(LAZY_ANNOTATION);
    // S5 (issue #375): the partial-observation guard — one
    // bindingOwnerType key for both count passes, the guard, and member
    // discovery; a class with an unobserved eligible singleton
    // definition abstains whole. The round-19 OCR fold: the helper
    // returns the per-bean owner types (computed ONCE) — this loop
    // reuses them, never a second reflective owner consult per bean.
    FactoryProductRules.ActiveOwnerObservation observation =
        FactoryProductRules.ownerObservation(factory, packages,
            scanResult.activeBeans());
    List<Object[]> activeBeans = scanResult.activeBeans();
    // The OCR pass-10 fold: the POSITIONAL COUPLING invariant made
    // explicit — activeOwnerTypes() must be exactly parallel to
    // activeBeans (one owner per bean, same order); a future skip,
    // filter, or reorder in ownerObservation would silently read the
    // WRONG owner (and guard the wrong key) with no failure signal.
    // Fail fast instead.
    if (observation.activeOwnerTypes().size() != activeBeans.size()) {
      throw new IllegalStateException(
          "activeOwnerTypes parallel-list invariant broken: "
              + observation.activeOwnerTypes().size()
              + " owners for " + activeBeans.size() + " active beans");
    }
    // The recall-run strengthening: the SIZE check alone misses a
    // same-size reorder or one-for-one substitution inside
    // ownerObservation; the parallel bean-name list (built in the
    // same loop) pairs positionally — any misalignment fails fast,
    // not just a count change.
    for (int i = 0; i < activeBeans.size(); i++) {
      String walkName = observation.activeOwnerBeanNames().get(i);
      String beanName = (String) activeBeans.get(i)[0];
      if (!walkName.equals(beanName)) {
        throw new IllegalStateException(
            "activeOwnerTypes parallel-list invariant broken at index "
                + i + ": owner walked for '" + walkName
                + "' but the active bean is '" + beanName + "'");
      }
    }
    for (int beanIndex = 0; beanIndex < activeBeans.size(); beanIndex++) {
      Object[] active = activeBeans.get(beanIndex);
      String name = (String) active[0];
      Object effectiveDefinition = active[3];
      Class<?> ownerType = observation.activeOwnerTypes().get(beanIndex);
      if (observation.partialOwnerKeys().contains(ownerType.getName())) {
        // Some eligible singleton definition of this owner class was not
        // scanned (failed the gate, was lazy, or was excluded): a
        // partial observation — the whole class abstains.
        continue;
      }
      // Rule A's factory/supplier detection reads the MERGED definition
      // (S2's ContainerSurface surface): a child inheriting a factory
      // method or a parent's instance supplier is factory/supplier-created
      // here too.
      String factoryMethod = ContainerSurface.text(
          ContainerSurface.invoke(effectiveDefinition, "getFactoryMethodName"));
      boolean supplierCreated = hasInstanceSupplier(effectiveDefinition);
      collectBindings(factory, name, ownerType, effectiveDefinition,
          bindings, factoryMethod != null || supplierCreated, autowired,
          qualifierAnnotations, valueAnnotation, lazyAnnotation);
    }
    return new ArrayList<>(new LinkedHashSet<>(bindings));
  }

  /**
   * The binding-OWNER key: the class whose members the emitted rows
   * describe — the RUNTIME product type for factory-method beans (Spring
   * injects the product's members; the configuration class's members are
   * scanned once, for the config bean itself), the source-recovered
   * identity for ordinary (possibly JDK-proxied) beans. S5's count passes
   * and partial-observation guard reuse this helper BY IMPORT — never a
   * second implementation.
   *
   * <p>NEVER NULL (the round-19 OCR fold's contract documentation): every
   * exit is a non-null class — the factory-method arm returns the
   * runtime type, the source-recovery arm's {@code resolveSourceType}
   * falls back to the runtime type itself, and its catch-all returns
   * the runtime type; callers must not null-check (the dead guards the
   * fold removed) and must not dereference-guard around it either.
   */
  static Class<?> bindingOwnerType(Object factory, String name,
      Class<?> runtimeType, Object effectiveDefinition, Set<String> packages)
      throws Exception {
    String factoryMethod = ContainerSurface.text(
        ContainerSurface.invoke(effectiveDefinition, "getFactoryMethodName"));
    if (factoryMethod != null) {
      return runtimeType;
    }
    try {
      return CandidateScanner.resolveSourceType(runtimeType,
          effectiveDefinition, packages);
    } catch (Throwable sourceUnresolved) {
      return runtimeType;
    }
  }

  /** Emits one binding row per observed, injection-point-attributable
   *  edge of the owner's discovered injection points. */
  private static void collectBindings(Object factory, String ownerName,
      Class<?> ownerType, Object mergedDefinition, List<String> bindings,
      boolean factoryProduced, Class<?> autowired,
      List<Class<?>> qualifierAnnotations, Class<?> valueAnnotation,
      Class<?> lazyAnnotation) throws Exception {
    String owner = ContainerSurface.normalize(ownerType.getName());
    String[] dependencies = (String[]) ContainerSurface.invoke(factory,
        "getDependenciesForBean", ownerName);
    Set<String> dependencySet = new LinkedHashSet<>(Arrays.asList(dependencies));

    List<Object[]> points = new ArrayList<>();
    // Rule A: a factory-product constructor was invoked by the factory
    // method, never Spring-autowired — abstain the whole constructor.
    if (!factoryProduced) {
      // Spring treats EVERY @Autowired constructor as a candidate
      // (whatever its visibility) and picks the most-satisfiable one —
      // with more than one, the selection is unidentifiable through the
      // erased surface: abstain the whole constructor path.
      int autowiredConstructorCount = 0;
      for (Constructor<?> candidate : ownerType.getDeclaredConstructors()) {
        if (candidate.isAnnotationPresent(asAnnotationType(autowired))) {
          autowiredConstructorCount++;
        }
      }
      Constructor<?> chosen = autowiredConstructorCount > 1
          ? null : chooseConstructor(ownerType, autowired);
      // Explicitly CONFIGURED constructor argument values are used by
      // Spring BEFORE autowiring — none of the constructor's parameters
      // are Spring-selected. Abstain the whole constructor (merged
      // definition: parent values survive the merge).
      if (chosen != null && hasConstructorArgumentValues(mergedDefinition)) {
        chosen = null;
      }
      // A non-static inner class with a generic-signature constructor has
      // MORE raw parameters than generic ones (the implicit outer instance
      // is omitted from the generic array) — skip the constructor points
      // rather than crash on the mismatched arrays.
      if (chosen != null
          && chosen.getParameterTypes().length
              == chosen.getGenericParameterTypes().length) {
        // When the class has ANY no-arg constructor (Spring can fall back
        // to a non-public one) AND the chosen constructor is the
        // @Autowired one, the constructor that ran is UNIDENTIFIABLE
        // through the observable surface — the whole constructor
        // abstains. A required=true constructor never falls back (Spring
        // fails the boot), so counting its sibling no-arg over-abstains a
        // provable binding: the declared residual, the safe direction
        // (receipt: #315 rounds 12/13).
        boolean ambiguousConstructor = false;
        if (chosen.isAnnotationPresent(asAnnotationType(autowired))) {
          for (Constructor<?> candidate : ownerType.getDeclaredConstructors()) {
            if (candidate.getParameterTypes().length == 0) {
              ambiguousConstructor = true;
              break;
            }
          }
        }
        if (!ambiguousConstructor) {
          Class<?>[] parameters = chosen.getParameterTypes();
          Type[] genericParameters = chosen.getGenericParameterTypes();
          Annotation[][] parameterAnnotations = chosen.getParameterAnnotations();
          for (int i = 0; i < parameters.length; i++) {
            if (hasQualifier(chosen.getAnnotations(), qualifierAnnotations)
                || hasQualifier(parameterAnnotations[i], qualifierAnnotations)
                || hasValue(chosen.getAnnotations(), valueAnnotation)
                || hasValue(parameterAnnotations[i], valueAnnotation)
                || hasLazy(chosen.getAnnotations(), lazyAnnotation)
                || hasLazy(parameterAnnotations[i], lazyAnnotation)) {
              continue;
            }
            Object[] point = {"<init>", parameters[i], Integer.valueOf(i),
                genericParameters[i]};
            points.add(point);
          }
        }
      }
    }
    // Field injection: declared fields of the owner class only
    // (inherited-superclass points are a declared abstention). Static
    // fields are skipped: Spring 5.3.31 skips static @Autowired members.
    for (Field field : ownerType.getDeclaredFields()) {
      if (Modifier.isStatic(field.getModifiers())) {
        continue;
      }
      if (field.isAnnotationPresent(asAnnotationType(autowired))) {
        if (hasQualifier(field.getAnnotations(), qualifierAnnotations)
            || hasValue(field.getAnnotations(), valueAnnotation)
            || hasLazy(field.getAnnotations(), lazyAnnotation)) {
          continue;
        }
        Object[] point = {field.getName(), field.getType(), null,
            field.getGenericType()};
        points.add(point);
      }
    }
    // Setter injection: one-parameter @Autowired methods (static, bridge,
    // and synthetic skipped; parameter qualifiers checked, Rule D).
    for (Method method : ownerType.getDeclaredMethods()) {
      if (Modifier.isStatic(method.getModifiers())
          || method.isBridge()
          || method.isSynthetic()
          || method.getParameterTypes().length != 1) {
        continue;
      }
      if (method.isAnnotationPresent(asAnnotationType(autowired))) {
        if (hasQualifier(method.getAnnotations(), qualifierAnnotations)
            || hasQualifier(method.getParameterAnnotations()[0],
                qualifierAnnotations)
            || hasValue(method.getAnnotations(), valueAnnotation)
            || hasValue(method.getParameterAnnotations()[0], valueAnnotation)
            || hasLazy(method.getAnnotations(), lazyAnnotation)
            || hasLazy(method.getParameterAnnotations()[0], lazyAnnotation)) {
          continue;
        }
        // An EXPLICIT property value overrides annotation-driven setter
        // injection — Spring's property population supplies the
        // configured object. The check reads the MERGED definition: a
        // parent-configured value survives the merge.
        String propertyName = setterPropertyName(method.getName());
        if (propertyName != null
            && hasExplicitPropertyValue(mergedDefinition, propertyName)) {
          continue;
        }
        Object[] point = {method.getName(), method.getParameterTypes()[0], null,
            method.getGenericParameterTypes()[0]};
        points.add(point);
      }
    }
    // Rule B: group by erased parameter type; a type requested by more
    // than one member abstains for ALL of them.
    Map<String, Integer> typeRequestCount = new LinkedHashMap<>();
    for (Object[] point : points) {
      Class<?> parameterType = (Class<?>) point[1];
      Integer count = typeRequestCount.get(parameterType.getName());
      typeRequestCount.put(parameterType.getName(),
          count == null ? Integer.valueOf(1)
              : Integer.valueOf(count.intValue() + 1));
    }
    for (Object[] point : points) {
      Class<?> parameterType = (Class<?>) point[1];
      if (typeRequestCount.get(parameterType.getName()).intValue() != 1) {
        continue;
      }
      emitBinding(factory, ownerName, owner, (String) point[0], parameterType,
          (Type) point[3], (Integer) point[2], dependencySet, bindings);
    }
  }

  /**
   * The constructor Spring would run: the sole {@code @Autowired}
   * candidate (whatever its visibility), else the single public
   * constructor. A non-public {@code @Autowired} candidate abstains — it
   * IS Spring's selection, so substituting a public overload would
   * attribute a constructor that never ran. The unannotated branch
   * requires the public constructor to be the class's ONLY declared
   * constructor — with a private sibling, Spring 5.3.31 falls back to the
   * no-arg constructor for ordinary registration.
   */
  static Constructor<?> chooseConstructor(Class<?> ownerType,
      Class<?> autowired) {
    Constructor<?>[] constructors = ownerType.getDeclaredConstructors();
    Constructor<?> annotated = null;
    for (Constructor<?> constructor : constructors) {
      if (constructor.isAnnotationPresent(asAnnotationType(autowired))) {
        if (annotated != null) {
          // More than one @Autowired candidate: unidentifiable — abstain.
          return null;
        }
        annotated = constructor;
      }
    }
    if (annotated != null) {
      return Modifier.isPublic(annotated.getModifiers()) ? annotated : null;
    }
    List<Constructor<?>> publicOnes = new ArrayList<>();
    for (Constructor<?> constructor : constructors) {
      if (Modifier.isPublic(constructor.getModifiers())) {
        publicOnes.add(constructor);
      }
    }
    if (constructors.length == 1 && publicOnes.size() == 1) {
      return publicOnes.get(0);
    }
    return null;
  }

  /**
   * The F3 restriction plus the shape guards: a row is emitted only when
   * the parameter's type-match set intersected with the owner's recorded
   * dependency edges is a singleton AND the bound bean is an instantiated
   * singleton the container reports as selectable. Anything else abstains.
   */
  private static void emitBinding(Object factory, String ownerName,
      String owner, String member, Class<?> parameterType,
      Type declaredGenericType, Integer parameterIndex,
      Set<String> dependencySet, List<String> bindings) throws Exception {
    if (!isBindableShape(parameterType)) {
      return;
    }
    String[] typeMatches = (String[]) ContainerSurface.invoke(factory,
        "getBeanNamesForType", parameterType, Boolean.TRUE, Boolean.FALSE);
    List<String> intersection = new ArrayList<>();
    for (String candidate : typeMatches) {
      if (dependencySet.contains(candidate)) {
        intersection.add(candidate);
      }
    }
    if (intersection.size() != 1) {
      return;
    }
    String bound = intersection.get(0);
    // A registered singleton without a bean definition makes
    // getBeanDefinition THROW (it does not return null); abstain the
    // binding rather than fail the whole capture.
    if (!((Boolean) ContainerSurface.invoke(factory, "containsBeanDefinition",
        bound))) {
      return;
    }
    Object boundRawDefinition = ContainerSurface.invoke(factory,
        "getBeanDefinition", bound);
    // The OCR pass-10 fold: the shared merged-then-raw idiom —
    // ContainerSurface.effectiveDefinition (BY IMPORT).
    Object definition = ContainerSurface.effectiveDefinition(
        factory, bound, boundRawDefinition);
    // The Rule E seam (issues #373/#374): S4 owns the matching body; at
    // this boundary the body verifies PARAMETERIZED members (raw/erased
    // members pass; a bare type-variable member passes the seam and is
    // abstained by the member-SHAPE rule below, which stays regardless
    // of the seam body: the erased lookup cannot see the instance-class
    // binding, and h90 discriminates this rule).
    if (!GenericQualifierMatcher.compatible(factory, bound, definition,
        declaredGenericType)) {
      return;
    }
    if (declaredGenericType instanceof TypeVariable) {
      return;
    }
    // S5 (issue #375): a factory-produced BOUND target passes only
    // through the CR3 binding arm — the binding edge is the
    // proven-creation leg (an edge is recorded only through a
    // product-dereference interaction), NOT proof of a non-null product:
    // an edge can be a getBean("&name") factory dereference, which the
    // non-creating cache read inside factoryTargetObservable resolves
    // (the #315 &name residual; tracker #287/#297).
    if (FactoryProductRules.classifyFactoryProduced(factory, bound,
        definition)) {
      if (!FactoryProductRules.factoryTargetObservable(factory, bound)) {
        return;
      }
    } else if (!(((Boolean) ContainerSurface.invoke(definition, "isSingleton"))
        && ((Boolean) ContainerSurface.invoke(factory, "containsSingleton",
            bound))
        && !ContainerSurface.isNullBean(factory, bound))) {
      // Non-singleton, lazy-uninstantiated, or Spring's NullBean sentinel
      // (a null-returning producer): no fabricated active row.
      return;
    }
    // Rule C: a type-match that is not an autowire candidate was never
    // Spring's selection — abstain rather than fabricate it.
    if (!((Boolean) ContainerSurface.invoke(definition, "isAutowireCandidate"))) {
      return;
    }
    String bindingId = digest(owner + "#" + member + "#" + parameterIndex);
    StringBuilder row = new StringBuilder();
    row.append("  {\"id\": ").append(CaptureMain.jsonString(bindingId));
    row.append(", \"injectionOwner\": ").append(CaptureMain.jsonString(owner));
    row.append(", \"injectionMember\": ").append(CaptureMain.jsonString(member));
    row.append(", \"injectionType\": ").append(
        CaptureMain.jsonString(ContainerSurface.normalize(parameterType.getName())));
    if (parameterIndex != null) {
      row.append(", \"parameterIndex\": ").append(parameterIndex.intValue());
    }
    row.append(", \"candidateId\": ").append(CaptureMain.jsonString(bound));
    row.append(", \"selected\": true");
    row.append(", \"active\": true");
    row.append(", \"selectionReason\": \"runtime-observed container binding\"");
    row.append("}");
    bindings.add(row.toString());
  }

  /**
   * Abstains for provider, collection, map, array, and Optional shapes.
   * Provider wrappers are identified by their Spring/JSR-330 FQCN, not by
   * simple name — an application's own demo.Provider or demo.ObjectFactory
   * bean stays eligible; java.util.Optional is excluded by CLASS identity
   * (an application's own demo.Optional stays eligible; Spring unwraps
   * only the java.util one).
   */
  static boolean isBindableShape(Class<?> type) {
    if (type.isArray()) {
      return false;
    }
    String name = type.getName();
    if ("javax.inject.Provider".equals(name)
        || "jakarta.inject.Provider".equals(name)
        || "org.springframework.beans.factory.ObjectProvider".equals(name)) {
      return false;
    }
    // Spring supplies its OWN deferred resolver for ObjectFactory
    // injection points — the injected object is the resolver, never the
    // bean the erased lookup matches.
    if ("org.springframework.beans.factory.ObjectFactory".equals(name)) {
      return false;
    }
    if (type == java.util.Optional.class) {
      return false;
    }
    if (java.util.Collection.class.isAssignableFrom(type)
        || java.util.Map.class.isAssignableFrom(type)) {
      return false;
    }
    return true;
  }

  /**
   * Rule D detection: any qualifier annotation present directly, or ONE
   * meta-annotation level deep (a custom @JdbcRepo meta-annotated with
   * @Qualifier filters Spring's resolution exactly like a direct one).
   */
  private static boolean hasQualifier(Annotation[] annotations,
      List<Class<?>> qualifierAnnotations) {
    if (annotations == null) {
      return false;
    }
    for (Annotation annotation : annotations) {
      for (Class<?> qualifier : qualifierAnnotations) {
        if (qualifier.isInstance(annotation)
            || annotation.annotationType().isAnnotationPresent(
                asAnnotationType(qualifier))) {
          return true;
        }
      }
    }
    return false;
  }

  /** True when the point carries @Value — directly or through any depth
   *  of composed annotations — with cycle protection. */
  private static boolean hasValue(Annotation[] annotations,
      Class<?> valueAnnotation) {
    return carriesAnnotation(annotations, valueAnnotation);
  }

  /** True when the point carries @Lazy — directly or composed. */
  private static boolean hasLazy(Annotation[] annotations,
      Class<?> lazyAnnotation) {
    return carriesAnnotation(annotations, lazyAnnotation);
  }

  /** The composed-annotation walk shared by @Value and @Lazy (cycle
   *  protection over the visited annotation types). */
  private static boolean carriesAnnotation(Annotation[] annotations,
      Class<?> target) {
    if (annotations == null || target == null) {
      return false;
    }
    for (Annotation annotation : annotations) {
      if (target.isInstance(annotation)
          || carriesMetaAnnotation(annotation.annotationType(), target,
              new LinkedHashSet<String>())) {
        return true;
      }
    }
    return false;
  }

  /** Walks the meta-annotation graph with cycle protection. */
  private static boolean carriesMetaAnnotation(
      Class<? extends Annotation> type, Class<?> target, Set<String> visited) {
    if (type == null || !visited.add(type.getName())) {
      return false;
    }
    for (Annotation meta : type.getAnnotations()) {
      if (target.isInstance(meta)) {
        return true;
      }
      if (carriesMetaAnnotation(meta.annotationType(), target, visited)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Derives the property name from a setter name (setRepo → repo) using
   * JavaBeans decapitalization: two leading capitals stay (setURL → URL),
   * one capital lowercases (setRepo → repo); a LOWERCASE remainder IS the
   * property name (setrepo → repo, Spring 5.3.31
   * AutowiredAnnotationBeanPostProcessor). Null when not a setter shape.
   */
  static String setterPropertyName(String methodName) {
    if (methodName == null || methodName.length() <= 3
        || !methodName.startsWith("set")) {
      return null;
    }
    String remainder = methodName.substring(3);
    char first = remainder.charAt(0);
    if (Character.isLowerCase(first)) {
      return remainder;
    }
    if (remainder.length() > 1 && Character.isUpperCase(remainder.charAt(1))) {
      // JavaBeans: "URL" stays "URL".
      return remainder;
    }
    return Character.toLowerCase(first) + remainder.substring(1);
  }

  /** True when the definition carries an instance supplier (Spring 5.3.31
   *  AbstractBeanDefinition#getInstanceSupplier): the supplier, not the
   *  container, invoked the constructor. Absent methods read as none. */
  private static boolean hasInstanceSupplier(Object definition) {
    try {
      Object supplier = definition.getClass()
          .getMethod("getInstanceSupplier").invoke(definition);
      return supplier != null;
    } catch (Throwable noSupplierSurface) {
      return false;
    }
  }

  /** True when the definition carries explicitly configured constructor
   *  argument values (Spring 5.3.31 BeanDefinition#
   *  hasConstructorArgumentValues). Absent methods read as none. */
  private static boolean hasConstructorArgumentValues(Object definition) {
    try {
      Object configured = definition.getClass()
          .getMethod("hasConstructorArgumentValues").invoke(definition);
      return Boolean.TRUE.equals(configured);
    } catch (Throwable noSurface) {
      return false;
    }
  }

  /** True when the definition carries an explicit value for the named
   *  property (getPropertyValues().contains(propertyName)). Absent
   *  surfaces read as none. */
  private static boolean hasExplicitPropertyValue(Object definition,
      String propertyName) {
    try {
      Object propertyValues = definition.getClass()
          .getMethod("getPropertyValues").invoke(definition);
      Object contains = propertyValues.getClass()
          .getMethod("contains", String.class).invoke(propertyValues,
              propertyName);
      return Boolean.TRUE.equals(contains);
    } catch (Throwable noSurface) {
      return false;
    }
  }

  @SuppressWarnings("unchecked")
  private static Class<? extends Annotation> asAnnotationType(Class<?> type) {
    return (Class<? extends Annotation>) type;
  }

  /** The stable digest id of owner/member/parameterIndex (the loader's
   *  row identity, PLAN-258 F7). */
  private static String digest(String identity) throws Exception {
    MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
    byte[] hash = sha256.digest(identity.getBytes(StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder();
    for (int i = 0; i < 8; i++) {
      hex.append(String.format("%02x", hash[i]));
    }
    return "binding-" + hex;
  }
}
