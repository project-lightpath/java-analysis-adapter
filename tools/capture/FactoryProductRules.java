import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The factory-product observability rules (issue #375, S5 of the #308
 * rebuild; PLAN-269 CR3 rebuilt): the candidates-row rule for a
 * FactoryBean-created bean, the binding-pass classification and
 * observability arm, and the partial-observation guard. Reflection-only
 * and Java-8 compatible, like the rest of the harness.
 *
 * <p>A FactoryBean-created bean is THREE different observations (the
 * factory instance, the factory's product scope, the product type) — a
 * candidates row or a binding is emitted ONLY when every leg is
 * observable: the factory singleton exists, the product reports
 * singleton semantics, creation is proven (an eager
 * {@code SmartFactoryBean} at a NON-LAZY definition, or an inbound
 * edge), AND non-creating evidence of a NON-NULL product exists through
 * Spring 5.3.31's protected
 * {@code FactoryBeanRegistrySupport.getCachedObjectForFactoryBean(String)}
 * — a cache read that cannot run {@code getObject()}. A cache miss, a
 * null value, the {@code NullBean} sentinel (at the REAL FQN
 * {@code org.springframework.beans.factory.support.NullBean}), or an
 * unavailable accessor abstains. NEVER {@code getBean}: an edge can be a
 * {@code getBean("&name")} factory dereference that proves nothing
 * about the product — the cache read resolves that #315 {@code &name}
 * residual (tracker #287/#297); the mini's {@code GET_BEAN_CALLS}
 * counter makes any creating probe a lane-visible failure.
 *
 * <p>Merged definitions (the #315 sweep-close bug class): every
 * producer fact this class reads — factory-method name, declared
 * return, supplier, laziness, scope, abstractness — arrives on the
 * MERGED definition from the caller
 * ({@code ContainerSurface.mergedDefinition} is applied upstream); no
 * raw read exists here.
 *
 * <p>Abstention is always the safe direction (AGENTS: a false DEFINITE
 * is the primary bug class). The gates COMPOSE: the cache read
 * co-enforces the product-semantics and proven-creation legs (in Spring
 * 5.3.31 a non-singleton product is never retained in the cache, and
 * an uncreated product is a miss), so a cell whose fixture abstains at
 * one leg usually pins the composition, not the single gate — the
 * lane's emitting controls (h29a/h29b/h58b/h30) carry the leg-specific
 * discrimination (the pre-push area-3 review finding 3).
 */
final class FactoryProductRules {

  /** Spring 5.3.31's SmartFactoryBean interface, loaded reflectively
   *  (absent = plain factory = never eager). */
  static final String SMART_FACTORY_BEAN_INTERFACE =
      "org.springframework.beans.factory.SmartFactoryBean";

  private FactoryProductRules() {}

  /**
   * A factory-shaped bean's candidates row, or null (abstain). Gate
   * order (each abstention is a named observability gap, corpus
   * semantics with the cache-read deviation — the corpus read the cache
   * through {@code getBean}, which the rebuild must never call):
   * generated/out-of-package product type; generated/out-of-package
   * EMITTED identity (a vendor-declared FactoryBean return is outside
   * the app packages even when the runtime product is inside); absent
   * factory singleton (the product's scope AND creation state are both
   * unobservable — an active:false row would be a synthesized negative
   * for a possibly-prototype product); non-singleton or unreadable
   * product semantics; unproven creation (not eager at a non-lazy
   * definition and no inbound edge — a plain FactoryBean's product is
   * created on demand and cached out of sight); unproven NON-NULL
   * product (the cache read).
   *
   * <p>The row's identity is {@code rowIdentity} — the type the
   * ADAPTER's source candidate records, so the join fires: the product
   * type for a definition-class FactoryBean (the Spring-Data shape,
   * where getType resolves the repository interface), the DECLARED
   * return for a @Bean method returning a FactoryBean.
   */
  static String factoryProductRow(Object factory, String name,
      Object mergedIdentityDefinition, Class<?> productType,
      Class<?> rowIdentity, Class<?> repositoryMarker, Set<String> packages,
      Set<String> inboundEdges) throws Exception {
    if (ContainerSurface.isGeneratedName(productType.getName())
        || !ContainerSurface.insideAppPackages(productType.getName(), packages)) {
      return null;
    }
    // CodeRabbit PR #384 thread 5021365244: a lambda class can be a
    // factory product's IDENTITY — Spring 5.3.31's getTypeForFactoryBean
    // returns getObjectType() UNCHECKED, so the lambda check runs on
    // rowIdentity OUTSIDE the equality guard (the factory route passes
    // the SAME getType result as both classes). A declared identity
    // whose runtime product is a lambda KEEPS its row (the S2 h33d
    // receipt); the generated-name and package checks stay conditional
    // on the classes differing.
    // The recall-7 receipt (mirroring ContainerSurface.isGeneratedName's
    // $ProxyN twin): the bare $$Lambda substring ABSTAINS a legitimate
    // class whose binary name merely contains it (a user-written
    // Outer$$LambdaHolder) — the SAFE-direction over-match, receipted
    // residual; HotSpot's actual shape is $$Lambda$N (digits after the
    // final $).
    if (rowIdentity.getName().contains("$$Lambda")
        || (rowIdentity != productType
            && (ContainerSurface.isGeneratedName(rowIdentity.getName())
                || !ContainerSurface.insideAppPackages(rowIdentity.getName(),
                    packages)))) {
      return null;
    }
    Object factoryInstance = ContainerSurface.invoke(factory,
        "getSingleton", name);
    if (factoryInstance == null) {
      return null;
    }
    Class<?> factoryBeanInterface = ContainerSurface.tryLoad(
        ContainerSurface.FACTORY_BEAN_INTERFACE);
    Boolean productSingleton = ContainerSurface.reflectivelyInvokeBoolean(
        factoryInstance, "isSingleton", factoryBeanInterface);
    if (productSingleton == null || !productSingleton.booleanValue()) {
      return null;
    }
    boolean eager = isEagerFactory(factoryInstance, mergedIdentityDefinition);
    if (!eager && !inboundEdges.contains(name)) {
      return null;
    }
    if (!provenNonNullProduct(factory, name)) {
      return null;
    }
    return CandidateScanner.candidateRow(factory, name, rowIdentity,
        mergedIdentityDefinition, repositoryMarker, packages, true);
  }

  /**
   * Spring 5.3's preInstantiateSingletons eagerly creates a factory's
   * product only for eager {@code SmartFactoryBean}s at NON-LAZY
   * definitions; a LAZY definition is never pre-instantiated (probe
   * receipt: a lazy SmartFactoryBean reporting isEagerInit()==true had
   * its product created zero times after refresh), and plain
   * FactoryBean products are on demand. Reflection-only: absent
   * interface = plain = false. The lazy check is defense-in-depth whose
   * abstention is co-enforced by the cache read: in Spring 5.3.31 as in
   * the mini's addLazyFactoryBean, a lazy definition's product is never
   * cached at refresh, so the two legs encode ONE Spring fact (the h59
   * receipt; the pre-push area-3 review finding 1).
   */
  static boolean isEagerFactory(Object factoryInstance,
      Object mergedDefinition) {
    try {
      Class<?> smart = ContainerSurface.tryLoad(SMART_FACTORY_BEAN_INTERFACE);
      if (smart == null || !smart.isInstance(factoryInstance)) {
        return false;
      }
      if (mergedDefinition != null
          && ((Boolean) ContainerSurface.invoke(mergedDefinition,
              "isLazyInit")).booleanValue()) {
        return false;
      }
      Boolean eager = ContainerSurface.reflectivelyInvokeBoolean(
          factoryInstance, "isEagerInit", smart);
      return eager != null && eager.booleanValue();
    } catch (Throwable unreadable) {
      return false;
    }
  }

  /**
   * Non-creating evidence of a NON-NULL product: Spring 5.3.31's
   * separate product cache read (protected
   * getCachedObjectForFactoryBean). A cache MISS reads null — under
   * proven creation a miss is the {@code getBean("&name")}
   * factory-dereference shape (the recorded edge never obtained the
   * product), so it abstains exactly like a null value; the NullBean
   * sentinel is detected by class name at the REAL FQN; an unavailable
   * accessor reads null. NEVER getBean (receipt: PR #315 thread
   * 4969623925/4969623937; the S2 plan receipted the corpus's getBean
   * read as the deviation the rebuild corrects).
   */
  static boolean provenNonNullProduct(Object factory, String name) {
    Object product = ContainerSurface.cachedFactoryProduct(factory, name);
    return product != null
        && !ContainerSurface.NULL_BEAN_CLASS_NAME.equals(
            product.getClass().getName());
  }

  /**
   * True when the BOUND bean is factory-produced in the binding pass
   * (the #315 CodeRabbit rounds 13/15/17 shape, all reads on the MERGED
   * definition): for a definition with NO factory method, the bean
   * class assignable to FactoryBean, else the registered singleton
   * instance implementing it (a supplier-registered factory declared
   * through a non-FactoryBean interface); for a factory-method target,
   * the DECLARED return assignable to FactoryBean, falling back to the
   * registered instance (a factory declared through a non-FactoryBean
   * interface). Imported helpers — CandidateScanner.isFactoryShaped
   * and factoryMethodGenericReturnType — never a second
   * factory-return resolver or shape test (the BY IMPORT
   * discipline).
   *
   * <p>Routing precedence (CodeRabbit PR #384 thread 5022218437 — the
   * binding mirror of the candidate-pass 5021519815 fix): the MERGED
   * factory-method name is read FIRST; isFactoryShaped (the bean class)
   * applies only to factory-method-less definitions. A static producer
   * whose HOLDER implements FactoryBean but whose product is an
   * ordinary object is an ordinary producer in BOTH passes — the
   * bean-class test alone misrouted it to the factory arm and the
   * binding abstained on a non-factory singleton.
   */
  static boolean classifyFactoryProduced(Object factory, String bound,
      Object mergedDefinition) throws Exception {
    String boundFactoryMethod = ContainerSurface.text(
        ContainerSurface.invoke(mergedDefinition, "getFactoryMethodName"));
    if (boundFactoryMethod == null
        && CandidateScanner.isFactoryShaped(mergedDefinition)) {
      return true;
    }
    Class<?> factoryBeanInterface = ContainerSurface.tryLoad(
        ContainerSurface.FACTORY_BEAN_INTERFACE);
    if (factoryBeanInterface == null) {
      return false;
    }
    if (boundFactoryMethod == null) {
      Object registeredInstance = ContainerSurface.invoke(factory,
          "getSingleton", bound);
      return registeredInstance != null
          && factoryBeanInterface.isInstance(registeredInstance);
    }
    Type returnType = CandidateScanner.factoryMethodGenericReturnType(
        factory, mergedDefinition);
    Class<?> raw = null;
    if (returnType instanceof ParameterizedType) {
      raw = (Class<?>) ((ParameterizedType) returnType).getRawType();
    } else if (returnType instanceof Class) {
      raw = (Class<?>) returnType;
    }
    if (raw != null && factoryBeanInterface.isAssignableFrom(raw)) {
      return true;
    }
    Object singletonInstance = ContainerSurface.invoke(factory,
        "getSingleton", bound);
    return singletonInstance != null
        && factoryBeanInterface.isInstance(singletonInstance);
  }

  /**
   * The binding-pass observability arm for a factory-produced BOUND
   * target. The binding edge is the PROVEN-CREATION leg (an edge is
   * recorded only through a product-dereference interaction) — NOT
   * proof of a non-null product: an edge can be a
   * {@code getBean("&name")} factory dereference, which the non-creating
   * cache read below resolves (the #315 residual; tracker #287/#297).
   * The observable checks are the factory singleton's existence, the
   * product's singleton semantics, and the non-null cached product.
   */
  static boolean factoryTargetObservable(Object factory, String bound)
      throws Exception {
    Object factoryInstance = ContainerSurface.invoke(factory,
        "getSingleton", bound);
    if (factoryInstance == null) {
      return false;
    }
    Class<?> factoryBeanInterface = ContainerSurface.tryLoad(
        ContainerSurface.FACTORY_BEAN_INTERFACE);
    Boolean productSingleton = ContainerSurface.reflectivelyInvokeBoolean(
        factoryInstance, "isSingleton", factoryBeanInterface);
    if (productSingleton == null || !productSingleton.booleanValue()) {
      return false;
    }
    return provenNonNullProduct(factory, bound);
  }

  /**
   * The round-19 OCR folds (the compute-once + never-null findings):
   * the per-active-bean bindingOwnerType results ride back to the
   * caller - BindingScanner's main loop reuses them instead of
   * recomputing the reflective owner per bean (the in-method
   * comment's compute-once invariant now holds across the WHOLE
   * pass), and the never-null contract (documented on
   * bindingOwnerType) removed the dead null guards. The Java-8
   * file tree forbids a record - the carrier is a plain static
   * nested class.
   */
  static final class ActiveOwnerObservation {
    private final Set<String> partialOwnerKeys;
    private final List<Class<?>> activeOwnerTypes;
    // The recall-run invariant strengthening: the bean names of the
    // owner walk, exactly parallel to activeOwnerTypes (same loop,
    // same order) — the consumer's fail-fast check pairs them
    // positionally so a same-size reorder or substitution inside
    // this walk is DETECTED, not just a size change.
    private final List<String> activeOwnerBeanNames;

    ActiveOwnerObservation(Set<String> partialOwnerKeys,
        List<Class<?>> activeOwnerTypes,
        List<String> activeOwnerBeanNames) {
      this.partialOwnerKeys = partialOwnerKeys;
      this.activeOwnerTypes = activeOwnerTypes;
      this.activeOwnerBeanNames = activeOwnerBeanNames;
    }

    List<String> activeOwnerBeanNames() {
      return activeOwnerBeanNames;
    }

    Set<String> partialOwnerKeys() {
      return partialOwnerKeys;
    }

    List<Class<?>> activeOwnerTypes() {
      return activeOwnerTypes;
    }
  }

  /**
   * The partial-observation guard (the #315 CodeRabbit round-22 rule):
   * owner-type names whose class has an UNOBSERVED eligible singleton
   * definition — the whole class abstains (the missing definition might
   * observe a different target).
   *
   * <p>ONE key for both count passes, the guard, and member discovery:
   * {@code BindingScanner.bindingOwnerType} BY IMPORT (receipt: #315
   * round-2 thread 4969623960) — the product type for producers, the
   * source-recovered identity for ordinary beans. Counts default to
   * zero (a key absent from a map reads 0); the guard is only consulted
   * for active owners, so every consulted key has activeCount >= 1.
   *
   * <p>{@code definedTypeCounts} reads the MERGED scope, excludes
   * ABSTRACT definitions (the receipted third deviation from the
   * corpus: a template never instantiates, so it can never be an
   * unobserved active definition — PLAN-375 finding 1; the issue's own
   * h94f note is the spec of record), and COUNTS concrete lazy
   * singletons (the h94 partial shape).
   *
   * <p>Unobserved producers (CodeRabbit PR #384 threads 5021624635 /
   * 5021624651): an UNINSTANTIATED factory-method bean's getType reads
   * its PREDICTED type (the declared return), which can be a SUPERTYPE
   * of the runtime class it would produce — so the count key can never
   * match the runtime owner class it may produce. Each unobserved
   * eligible producer abstains every active owner key K with
   * P != K && P.isAssignableFrom(K) (the necessary condition: a produced
   * K is assignable to the declared return; member discovery keeps the
   * runtime key and the lazy producer is NEVER instantiated). A
   * producer whose predicted type is NULL (Spring 5.3.31's
   * getTypeForFactoryMethod returns null for overloaded factory methods
   * with unrelated returns) or an eligible definition with a NULL
   * predicted type abstains ALL active owner keys — the product class
   * is unobservable (AGENTS: a false DEFINITE is the primary bug
   * class; a silently skipped eligible definition is a defect). The
   * enumerated-overload alternative is receipted in PLAN-375 as a
   * follow-up (it would need a second factory-return resolver surface,
   * which the ownership contract forbids).
   *
   * <p>Receipted residual #2 (safe direction, the recall-8 receipt): an
   * INSTANTIATED singleton whose product type is generated or
   * out-of-package is absent from activeBeans (the row-side identity
   * gates drop it) yet present in definedTypeCounts (only the
   * singleton/abstract pre-filters apply here) — a key collision with
   * an active owner then abstains the whole owner class even though
   * the definition was fully observed. Aligning the two filters would
   * couple the row-side identity gates into the guard's denominator;
   * receipted instead, same class as the factory-shaped case below.
   *
   * <p>Receipted residual (safe direction): a factory-shaped definition
   * counts under the bindingOwnerType key of its factory class when
   * that class is app-package, its PRODUCT type when the factory class
   * is framework — and factory products never enter the active set (a
   * product created by getObject() is populated by the factory, not
   * Spring), so such a key is permanently defined>active and any
   * same-key producer or ordinary bean abstains. Corpus-conformant.
   */
  static ActiveOwnerObservation ownerObservation(Object factory,
      Set<String> packages, List<Object[]> activeBeans) throws Exception {
    // The owner key of each active bean is computed ONCE (the OCR round-1
    // finding): both the active count and the guard consult read the
    // same list — bindingOwnerType must not run twice per bean.
    List<String> activeOwnerKeys = new ArrayList<>();
    List<Class<?>> activeOwnerClasses = new ArrayList<>();
    List<Class<?>> activeOwnerTypes = new ArrayList<>();
    List<String> activeOwnerBeanNames = new ArrayList<>();
    Set<String> activeNames = new LinkedHashSet<>();
    Map<String, Integer> activeTypeCounts = new LinkedHashMap<>();
    for (Object[] active : activeBeans) {
      activeNames.add((String) active[0]);
      activeOwnerBeanNames.add((String) active[0]);
      Class<?> ownerType = BindingScanner.bindingOwnerType(factory,
          (String) active[0], (Class<?>) active[1], active[3], packages);
      activeOwnerTypes.add(ownerType);
      activeOwnerKeys.add(ownerType.getName());
      activeOwnerClasses.add(ownerType);
      increment(activeTypeCounts, ownerType.getName());
    }
    Map<String, Integer> definedTypeCounts = new LinkedHashMap<>();
    // Unobserved producers' predicted types (thread 5021624635) and the
    // global-abstain flag for unobservable product types (thread
    // 5021624651).
    List<Class<?>> unobservedProducerTypes = new ArrayList<>();
    boolean unobservableProductType = false;
    String[] names = (String[]) ContainerSurface.invoke(factory,
        "getBeanDefinitionNames");
    for (String definedName : names) {
      Object rawDefinition = ContainerSurface.invoke(factory,
          "getBeanDefinition", definedName);
      // The OCR pass-10 fold: the shared merged-then-raw idiom —
      // ContainerSurface.effectiveDefinition (BY IMPORT, never a
      // second implementation).
      Object definition = ContainerSurface.effectiveDefinition(
          factory, definedName, rawDefinition);
      if (definition == null
          || !((Boolean) ContainerSurface.invoke(definition, "isSingleton"))) {
        continue;
      }
      Boolean definitionAbstract = ContainerSurface.reflectivelyInvokeBoolean(
          definition, "isAbstract");
      // The recall-8 sibling sweep (the CandidateScanner twin): an
      // UNREADABLE isAbstract surface falls back to the Java-modifier
      // check — the same fallback scanDetailed's main loop applies,
      // so the defined-count pass and the active pass agree on
      // abstract template-ness.
      if (definitionAbstract == null) {
        Class<?> fallbackType = (Class<?>) ContainerSurface.invoke(
            factory, "getType", definedName, Boolean.FALSE);
        definitionAbstract = fallbackType != null
            && !fallbackType.isInterface()
            && Modifier.isAbstract(fallbackType.getModifiers());
      }
      if (definitionAbstract.booleanValue()) {
        continue;
      }
      Class<?> type = (Class<?>) ContainerSurface.invoke(factory, "getType",
          definedName, Boolean.FALSE);
      if (type == null) {
        // Thread 5021624651: an eligible definition whose product type
        // cannot be read is never silently dropped — the classes it can
        // produce are unobservable, so every active owner abstains.
        // The active-set containment check is REMOVED (the OCR round-4
        // dead-guard fold): a bean in the active set always has a
        // non-null type (CandidateScanner.scanDetailed abstains on a
        // null getType BEFORE adding to activeBeans, and both passes
        // invoke the same non-initializing getType on the same merged
        // definition), so type==null here implies the bean is not
        // active — the flag is unconditional and the invariant is
        // documented rather than guarded.
        unobservableProductType = true;
        continue;
      }
      Class<?> ownerType = BindingScanner.bindingOwnerType(factory,
          definedName, type, definition, packages);
      increment(definedTypeCounts, ownerType.getName());
      // Thread 5021624635: an unobserved PRODUCER is counted under its
      // predicted type, but it may produce any subtype of that type at
      // runtime — its key cannot constrain the classes it may produce.
      if (!activeNames.contains(definedName)
          && ContainerSurface.text(ContainerSurface.invoke(definition,
              "getFactoryMethodName")) != null) {
        unobservedProducerTypes.add(ownerType);
      }
    }
    Set<String> partial = new LinkedHashSet<>();
    for (int i = 0; i < activeOwnerKeys.size(); i++) {
      String key = activeOwnerKeys.get(i);
      int activeCount = countOf(activeTypeCounts, key);
      int definedCount = countOf(definedTypeCounts, key);
      if (definedCount > activeCount || unobservableProductType) {
        partial.add(key);
        continue;
      }
      // Thread 5021624635: an unobserved producer's predicted type P may
      // be a SUPERTYPE of this runtime owner class — the producer could
      // produce it at runtime (a produced class is assignable to the
      // declared return).
      for (Class<?> predicted : unobservedProducerTypes) {
        if (predicted != activeOwnerClasses.get(i)
            && predicted.isAssignableFrom(activeOwnerClasses.get(i))) {
          partial.add(key);
          break;
        }
      }
    }
    return new ActiveOwnerObservation(partial, activeOwnerTypes,
        activeOwnerBeanNames);
  }

  private static void increment(Map<String, Integer> counts, String key) {
    Integer count = counts.get(key);
    counts.put(key, count == null ? Integer.valueOf(1)
        : Integer.valueOf(count.intValue() + 1));
  }

  private static int countOf(Map<String, Integer> counts, String key) {
    Integer count = counts.get(key);
    return count == null ? 0 : count.intValue();
  }
}
