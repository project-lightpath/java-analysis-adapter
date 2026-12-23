package minicontainer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The test-implemented mini ConfigurableListableBeanFactory: an explicit
 * Spring 5.3.31 contract model (issue #371, S1). Each registration knob
 * models a real container shape so the capture harness's reflection runs
 * against real semantics. Modeled contracts (each with its Spring
 * citation):
 *
 * <ul>
 * <li>{@link #getBeanDefinition(String)} THROWS for unknown names —
 *     Spring 5.3.31's {@code DefaultListableBeanFactory#getBeanDefinition}
 *     throws {@code NoSuchBeanDefinitionException}, never returns null.
 *     The {@link #containsBeanDefinition(String)} guard is what makes
 *     definition-less singletons abstain instead of failing the capture
 *     (receipt: PR #315's routed thread for
 *     {@code h25DefinitionLessSingletonTargetAbstains}).</li>
 * <li>One-arg type lookups model the initialization side effect: Spring
 *     5.3.31's {@code AbstractBeanFactory#getType(String)} delegates to
 *     {@code getType(String, boolean)} with {@code allowInit=true}, which
 *     can initialize a lazy factory bean; the explicit forms honor their
 *     flags. Modeled as the static {@link #TYPE_LOOKUP_INITIALIZED}
 *     flag.</li>
 * <li>{@link #getSingleton(String)} returns the existing singleton or
 *     null and NEVER instantiates (Spring 5.3.31
 *     {@code DefaultSingletonBeanRegistry#getSingleton(String)}). For a
 *     factory-shaped bean the singleton under the plain name is the
 *     FACTORY instance, matching Spring's factory caching.</li>
 * <li>The product cache is SEPARATE from factory instantiation (Spring
 *     5.3.31 {@code FactoryBeanRegistrySupport#getCachedObjectForFactoryBean}):
 *     {@link #getCachedObjectForFactoryBean(String)} is the protected
 *     NON-CREATING cache read — null on a cache miss. The product is
 *     cached only under real creation: an eager {@code SmartFactoryBean}
 *     at refresh (Spring's {@code preInstantiateSingletons} creates only
 *     eager SmartFactoryBean products), or a dereference edge (the
 *     harness-side proof the lane derives from the fixture's inbound
 *     dependencies).</li>
 * <li>{@link #getBean(String)} CREATES on a cache miss in the real
 *     container ({@code getObject()} runs); the mini counts its calls in
 *     {@link #GET_BEAN_CALLS} so the lane can assert capture never
 *     probes it (receipt: PR #315 threads 4969623925/4969623937).</li>
 * </ul>
 */
public final class MiniFactory {

  private final Map<String, Class<?>> types = new LinkedHashMap<>();
  private final Map<String, Class<?>> factoryTypes = new LinkedHashMap<>();
  private final Map<String, MiniBeanDefinition> definitions = new LinkedHashMap<>();
  private final Map<String, String[]> dependencies = new LinkedHashMap<>();
  private final Set<String> instantiatedSingletons = new LinkedHashSet<>();
  private final Map<String, Object> singletonInstances = new LinkedHashMap<>();
  /** The cached PRODUCT for factory-shaped beans: a marker, or Spring's
   *  package-private NullBean sentinel when the factory returned null. */
  private final Map<String, Object> productInstances = new LinkedHashMap<>();
  /** Parent property values a CHILD definition inherits through the merge. */
  private final Map<String, Set<String>> parentProperties = new LinkedHashMap<>();
  /** Factory methods a CHILD definition inherits from its parent through
   *  the merge (Spring's ChildBeanDefinition). */
  private final Map<String, String> inheritedFactoryMethods = new LinkedHashMap<>();

  /** How many times the one-arg type-lookup surface initialized a bean. */
  public static boolean TYPE_LOOKUP_INITIALIZED = false;

  /** How many times {@link #getBean(String)} was called: the detected
   *  hazard — capture must NEVER call it; the product evidence is the
   *  non-creating cache read instead. */
  public static int GET_BEAN_CALLS = 0;

  /** A plain singleton/prototype bean (Spring: a class-based
   *  GenericBeanDefinition; addBean(String, Class, boolean, boolean,
   *  String[]) is the five-arg default-true form). */
  public void addBean(String name, Class<?> type, boolean singleton, boolean primary,
      String[] dependencies) {
    addBean(name, type, singleton, primary, dependencies, true);
  }

  /** The autowire-candidate knob (Spring 5.3.31
   *  AbstractBeanDefinition#isAutowireCandidate — the resolver skips
   *  non-candidates while getBeanNamesForType still lists them). */
  public void addBean(String name, Class<?> type, boolean singleton, boolean primary,
      String[] dependencies, boolean autowireCandidate) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, singleton, primary,
        autowireCandidate));
    this.dependencies.put(name, dependencies);
    if (singleton) {
      instantiatedSingletons.add(name);
      singletonInstances.put(name, new Object());
    }
  }

  /** A JDK-proxied bean: {@code getType} returns the runtime (proxy)
   *  type while the definition carries the SOURCE class (Spring 5.3.31:
   *  a JDK proxy bean's definition still names the user class). */
  public void addProxiedBean(String name, Class<?> runtimeType, Class<?> definitionClass,
      String[] dependencies) {
    types.put(name, runtimeType);
    definitions.put(name, new MiniBeanDefinition(
        definitionClass.getName(), null, null, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** An instance {@code @Bean} product in Spring's real definition shape:
   *  the definition's bean class name is the CONFIGURATION class (the
   *  registered factory bean's type), the factory method is recorded,
   *  and the product type resolves via {@code getType}. */
  public void addProducerBean(String name, Class<?> productType, String factoryBeanName,
      String factoryMethodName, String[] dependencies) {
    types.put(name, productType);
    Class<?> factoryType = types.get(factoryBeanName);
    definitions.put(name, new MiniBeanDefinition(
        factoryType == null ? null : factoryType.getName(), factoryBeanName,
        factoryMethodName, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A static {@code @Bean} product: bean class name is the configuration
   *  class, factory bean name is null. */
  public void addStaticProducerBean(String name, Class<?> productType,
      String factoryMethodName, Class<?> configClass, String[] dependencies) {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        configClass.getName(), null, factoryMethodName, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A LAZY, NOT-INSTANTIATED static producer definition (S5-additive,
   *  CodeRabbit PR #384 threads 5021624635/5021624651): getType returns
   *  the PREDICTED type — Spring 5.3.31's AbstractBeanFactory#getType
   *  predicts from the factory method's declared return while the bean
   *  is uninstantiated (an instantiated bean reads its runtime class
   *  from the singleton cache). A NULL predictedType models the
   *  UNRESOLVED shape: overloaded factory methods with unrelated return
   *  types, where getTypeForFactoryMethod returns null. */
  public void addLazyStaticProducerBean(String name, Class<?> predictedType,
      String factoryMethodName, Class<?> configClass) {
    types.put(name, predictedType);
    // supplierPresent is EXPLICITLY false: this fixture models a
    // factory-METHOD producer (Spring 5.3.31's lazy static @Bean
    // definition carries a factory method, never an instance
    // supplier — the addStaticProducerBean sibling's shape). The
    // 8-arg constructor is spelled out so the boolean arity is
    // unambiguous (the OCR round-1/round-6 reviews misread the
    // 7-arg lazyInit-only form as carrying supplierPresent).
    definitions.put(name, new MiniBeanDefinition(
        configClass.getName(), null, factoryMethodName, true, false, true,
        true, false));
    dependencies.put(name, new String[0]);
  }

  /** A registered singleton with NO bean definition (Spring 5.3.31
   *  DefaultSingletonBeanRegistry#registerSingleton). */
  public void addDefinitionLessSingleton(String name, Class<?> type, String[] dependencies) {
    types.put(name, type);
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A bean produced by an INSTANCE factory method (Spring 5.3.31's
   *  RootBeanDefinition for a @Bean product): the definition's bean class
   *  name is EMPTY — the factory bean name and factory method carry the
   *  production identity, and getType resolves the product (issue #372,
   *  CodeRabbit thread 5010020190: the empty-class-name instance case the
   *  JDK-proxy source recovery faces). */
  public void addInstanceFactoryProduct(String name, Class<?> productType,
      String factoryBeanName, String factoryMethodName) {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        null, factoryBeanName, factoryMethodName, true, false, true));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A factory-shaped bean: the definition's bean class name is the
   *  FACTORY class and {@code getType} resolves the PRODUCT type. The
   *  five-arg form derives the product cache from the eager-refresh rule
   *  alone; the six-arg form adds the dereference-edge proof. */
  public void addFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType, boolean instantiated) throws Exception {
    addFactoryBean(name, factoryInstanceClass, productType, instantiated, false);
  }

  /** The product cache is populated only under real creation: an eager
   *  SmartFactoryBean at refresh (Spring 5.3.31
   *  DefaultListableBeanFactory#preInstantiateSingletons creates the
   *  FACTORY for every non-lazy singleton factory definition but the
   *  PRODUCT only for eager SmartFactoryBeans), or a dereference edge
   *  ({@code productCreated}) — AND only when the factory reports a
   *  SINGLETON product (Spring 5.3.31 FactoryBeanRegistrySupport caches
   *  the product only when {@code factory.isSingleton()}). An
   *  instantiated factory alone caches NOTHING. The FACTORY registration
   *  is independent of product caching: {@code instantiated} registers
   *  the factory singleton unconditionally. */
  public void addFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType, boolean instantiated, boolean productCreated)
      throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, false));
    dependencies.put(name, new String[0]);
    if (instantiated) {
      instantiatedSingletons.add(name);
      Object factoryInstance = newFixtureInstance(factoryInstanceClass);
      singletonInstances.put(name, factoryInstance);
      if (cacheProduct(factoryInstance, productCreated)) {
        productInstances.put(name, new Object());
      }
    }
  }

  /** A FactoryBean whose product was created and came back NULL: Spring
   *  5.3.31 caches its package-private NullBean sentinel under the name
   *  while {@code getType} KEEPS returning the advertised type — the
   *  sentinel exposes no public surface, so detection is by CLASS NAME
   *  only. The mini registers the sentinel at Spring's exact FQN. */
  public void addFactoryBeanReturningNull(String name,
      Class<?> factoryInstanceClass, Class<?> productType, boolean instantiated)
      throws Exception {
    addFactoryBeanReturningNull(name, factoryInstanceClass, productType,
        instantiated, false);
  }

  /** The NullBean lands in the product cache only when the product was
   *  actually created (a dereference edge, or an eager refresh) AND the
   *  factory reports a singleton product. The FACTORY registers
   *  independently of product caching ({@code instantiated} alone). */
  public void addFactoryBeanReturningNull(String name,
      Class<?> factoryInstanceClass, Class<?> productType, boolean instantiated,
      boolean productCreated) throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, false));
    dependencies.put(name, new String[0]);
    if (instantiated) {
      instantiatedSingletons.add(name);
      Object factoryInstance = newFixtureInstance(factoryInstanceClass);
      singletonInstances.put(name, factoryInstance);
      if (cacheProduct(factoryInstance, productCreated)) {
        Class<?> nullBean = Class.forName(
            "org.springframework.beans.factory.support.NullBean");
        java.lang.reflect.Constructor<?> nullCtor =
            nullBean.getDeclaredConstructor();
        nullCtor.setAccessible(true);
        productInstances.put(name, nullCtor.newInstance());
      }
    }
  }

  /** A SUPPLIER-created bean: the definition reports an instance supplier
   *  (Spring 5.3.31 AbstractBeanDefinition#getInstanceSupplier — the
   *  supplier, not the container, invoked the constructor). */
  public void addSupplierBean(String name, Class<?> type, String[] dependencies) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A supplier-registered FactoryBean instance: the definition names a
   *  NON-FactoryBean class and has no factory method, but the registered
   *  singleton implements FactoryBean — both passes must classify it as
   *  a factory product. */
  public void addSupplierFactoryBean(String name, Class<?> productType,
      Class<?> declaredClass, Class<?> instanceClass) throws Exception {
    addSupplierFactoryBean(name, productType, declaredClass, instanceClass, false);
  }

  /** Product cache only under real creation (see {@link #addFactoryBean}). */
  public void addSupplierFactoryBean(String name, Class<?> productType,
      Class<?> declaredClass, Class<?> instanceClass, boolean productCreated)
      throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        declaredClass.getName(), null, null, true, false, true, false, true));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
    Object factoryInstance = newFixtureInstance(instanceClass);
    singletonInstances.put(name, factoryInstance);
    if (cacheProduct(factoryInstance, productCreated)) {
      productInstances.put(name, new Object());
    }
  }

  /** A FactoryBean returned by a factory method: the definition carries
   *  the configuration class and the factory method name (like any
   *  producer), while {@code getType} resolves the PRODUCT and
   *  {@code getSingleton} returns the factory instance. */
  public void addFactoryBeanProducer(String name, Class<?> productType,
      String factoryMethodName, Class<?> configClass, Class<?> factoryInstanceClass,
      String[] dependencies, boolean instantiated) throws Exception {
    addFactoryBeanProducer(name, productType, factoryMethodName, configClass,
        factoryInstanceClass, dependencies, instantiated, false);
  }

  /** Product cache only under real creation (see {@link #addFactoryBean}). */
  public void addFactoryBeanProducer(String name, Class<?> productType,
      String factoryMethodName, Class<?> configClass, Class<?> factoryInstanceClass,
      String[] dependencies, boolean instantiated, boolean productCreated)
      throws Exception {
    types.put(name, productType);
    factoryTypes.put(name, factoryInstanceClass);
    definitions.put(name, new MiniBeanDefinition(
        configClass.getName(), null, factoryMethodName, true, false, true, false));
    this.dependencies.put(name, dependencies);
    if (instantiated) {
      instantiatedSingletons.add(name);
      Object factoryInstance = newFixtureInstance(factoryInstanceClass);
      singletonInstances.put(name, factoryInstance);
      if (cacheProduct(factoryInstance, productCreated)) {
        productInstances.put(name, new Object());
      }
    }
  }

  /** A LAZY factory-shaped bean whose factory instance exists (created on
   *  demand): the definition is lazy so the product was NEVER eagerly
   *  pre-instantiated — nothing sits in the product cache even when the
   *  factory reports eager init (Spring 5.3.31: a lazy definition is
   *  never pre-instantiated by preInstantiateSingletons). Laziness
   *  prevents EAGER creation; it does not prevent dependency-driven
   *  creation: the three-arg form models the no-dereference shape (cache
   *  empty); the four-arg form adds the dereference-edge proof. */
  public void addLazyFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType) throws Exception {
    addLazyFactoryBean(name, factoryInstanceClass, productType, false);
  }

  /** The product is cached when a real consumer dereferenced it
   *  ({@code productCreated}) and the factory reports a singleton
   *  product. The EAGER-REFRESH ARM IS DELIBERATELY ABSENT here: a lazy
   *  definition is never eagerly pre-instantiated (Spring 5.3.31
   *  preInstantiateSingletons skips lazy definitions — a lazy
   *  SmartFactoryBean reporting isEagerInit() true still had its product
   *  created zero times after refresh), so eagerness alone must never
   *  populate the cache on this path. */
  public void addLazyFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType, boolean productCreated) throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, true));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
    Object factoryInstance = newFixtureInstance(factoryInstanceClass);
    singletonInstances.put(name, factoryInstance);
    if (productCreated && factoryReportsSingleton(factoryInstance)) {
      productInstances.put(name, new Object());
    }
  }

  /** A bean whose producer returned NULL: Spring 5.3.31 caches the NullBean
   *  sentinel under the name in the SINGLETON cache, and
   *  AbstractBeanFactory#getType SKIPS a cached NullBean when inspecting
   *  the singleton instance — it predicts the type from the bean
   *  definition instead, so a null product does NOT erase known type
   *  metadata: getType keeps returning the declared type while
   *  getSingleton exposes the sentinel. A plain null-created bean is not
   *  a FactoryBean product, so the factory product cache stays a miss
   *  for it. */
  public void addNullBean(String name, Class<?> type, String[] dependencies)
      throws Exception {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    Class<?> nullBean = Class.forName(
        "org.springframework.beans.factory.support.NullBean");
    java.lang.reflect.Constructor<?> nullCtor =
        nullBean.getDeclaredConstructor();
    nullCtor.setAccessible(true);
    singletonInstances.put(name, nullCtor.newInstance());
  }

  /** A bean with explicitly CONFIGURED constructor argument values (Spring
   *  5.3.31 uses them before autowiring). */
  public void addConfiguredCtorArgBean(String name, Class<?> type,
      String[] dependencies) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        false, false, true, java.util.Collections.<String>emptySet()));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A bean with an EXPLICIT property value overriding a setter. */
  public void addExplicitPropertyBean(String name, Class<?> type,
      String[] dependencies, String propertyName) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        false, false, false, java.util.Collections.singleton(propertyName)));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A CHILD bean whose PARENT definition carries the explicit property
   *  value: the merge exposes the parent's value on the effective
   *  definition. The parent's NAME is recorded for fixture fidelity (the
   *  merge model exposes the registered parent values directly; it does
   *  not need the parent to be separately registered). */
  public void addParentPropertyBean(String name, Class<?> type,
      String[] dependencies, String parentName, String propertyName) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        false, false, false, java.util.Collections.<String>emptySet()));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
    parentProperties.put(name, java.util.Collections.singleton(propertyName));
  }

  /** A CHILD definition INHERITING a factory method from its parent: the
   *  RAW definition doesn't name the method, but the MERGED definition
   *  does (Spring 5.3.31 ChildBeanDefinition merge). */
  public void addParentFactoryMethod(String name, Class<?> type,
      String factoryMethodName, String[] dependencies) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true));
    this.dependencies.put(name, dependencies);
    inheritedFactoryMethods.put(name, factoryMethodName);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /** A second LAZY definition of a class that also has an active
   *  singleton: the partial-observation shape. */
  public void addSecondLazyDefinition(String name, Class<?> type) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        true));
    dependencies.put(name, new String[0]);
  }

  /** A defined-but-not-instantiated singleton: an UNREQUESTED @Lazy
   *  bean — the definition carries lazyInit=true (as Spring's does for
   *  a lazy definition; a non-lazy definition would be eagerly
   *  pre-instantiated) and the singleton cache stays empty (nobody
   *  requested it). */
  public void addNotInstantiated(String name, Class<?> type) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        true));
    dependencies.put(name, new String[0]);
  }

  /** An ABSTRACT template definition (Spring 5.3.31
   *  BeanDefinition#isAbstract): an abstract definition supplies
   *  metadata, never an instance — the mark lives on the DEFINITION, not
   *  the predicted Java type, so the bean class is CONCRETE and the
   *  singleton EXISTS here. */
  public void addAbstractTemplate(String name, Class<?> type, String[] dependencies) {
    types.put(name, type);
    MiniBeanDefinition definition = new MiniBeanDefinition(
        type.getName(), null, null, true, false, true);
    definition.markAbstract();
    definitions.put(name, definition);
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  public String[] getBeanDefinitionNames() {
    return definitions.keySet().toArray(new String[0]);
  }

  /** Constructs a FIXTURE-declared factory class reflectively
   *  (S5-additive, issue #375): a fixture class may be PACKAGE-PRIVATE
   *  (the h76 shape — Spring's own factory registrations face the same
   *  access check and pass because the container's reflective surface
   *  uses accessible-object overrides), so the no-arg constructor is
   *  made accessible first. Additive-only: public fixture classes
   *  construct exactly as before. */
  private static Object newFixtureInstance(Class<?> fixtureClass)
      throws ReflectiveOperationException {
    java.lang.reflect.Constructor<?> constructor =
        fixtureClass.getDeclaredConstructor();
    constructor.setAccessible(true);
    return constructor.newInstance();
  }

  public boolean containsBeanDefinition(String name) {
    return definitions.containsKey(name);
  }

  /** Spring 5.3.31's contract (DefaultListableBeanFactory#getBeanDefinition):
   *  THROWS for unknown names, never returns null. */
  public MiniBeanDefinition getBeanDefinition(String name) {
    MiniBeanDefinition definition = definitions.get(name);
    if (definition == null) {
      throw new IllegalArgumentException(
          "No bean named '" + name + "' is defined");
    }
    return definition;
  }

  /** Spring 5.3.31 ConfigurableBeanFactory#getMergedBeanDefinition: the
   *  effective definition the container uses — the child's surface plus
   *  the parent's property values and inherited factory method, with
   *  isAbstract, getInstanceSupplier, hasConstructorArgumentValues, and
   *  the property names all surviving the merge copy (receipt: PR #315
   *  threads 4969623911-family, sweep-close). Like Spring, THROWS for
   *  unknown names, never returns null. */
  public MiniBeanDefinition getMergedBeanDefinition(String name) {
    MiniBeanDefinition child = definitions.get(name);
    if (child == null) {
      throw new IllegalArgumentException(
          "No bean named '" + name + "' is defined");
    }
    String inheritedMethod = inheritedFactoryMethods.get(name);
    if (inheritedMethod != null
        && (child.getFactoryMethodName() == null
            || child.getFactoryMethodName().isEmpty())) {
      child = withFactoryMethod(child, inheritedMethod);
    }
    java.util.Set<String> parent = parentProperties.get(name);
    if (parent == null || parent.isEmpty()) {
      return child;
    }
    java.util.Set<String> merged = new LinkedHashSet<String>();
    merged.addAll(propertyNames(child));
    merged.addAll(parent);
    return new MiniBeanDefinition(child.getBeanClassName(),
        child.getFactoryBeanName(), child.getFactoryMethodName(), child.isSingleton(),
        child.isPrimary(), child.isAutowireCandidate(), child.isLazyInit(),
        child.getInstanceSupplier() != null, child.hasConstructorArgumentValues(),
        merged, child.isAbstract());
  }

  /** The merged definition for a child inheriting ONLY the factory
   *  method (the getMergedBeanDefinition arm without parent values).
   *  Like Spring, THROWS for unknown names, never returns null. */
  public MiniBeanDefinition getMergedBeanDefinitionFor(String name) {
    MiniBeanDefinition child = definitions.get(name);
    String inherited = inheritedFactoryMethods.get(name);
    if (child == null) {
      throw new IllegalArgumentException(
          "No bean named '" + name + "' is defined");
    }
    if (inherited == null) {
      return child;
    }
    return withFactoryMethod(child, inherited);
  }

  private static MiniBeanDefinition withFactoryMethod(MiniBeanDefinition child,
      String factoryMethodName) {
    return new MiniBeanDefinition(child.getBeanClassName(),
        child.getFactoryBeanName(), factoryMethodName, child.isSingleton(),
        child.isPrimary(), child.isAutowireCandidate(), child.isLazyInit(),
        child.getInstanceSupplier() != null, child.hasConstructorArgumentValues(),
        propertyNames(child), child.isAbstract());
  }

  private static java.util.Set<String> propertyNames(MiniBeanDefinition definition) {
    return ((MiniBeanDefinition.MiniPropertyValues) definition.getPropertyValues())
        .names();
  }

  /** Spring 5.3.31 ConfigurableBeanFactory#getType(String): delegates to
   *  the two-arg form with allowInit=true — the initialization side
   *  effect. */
  public Class<?> getType(String name) {
    return getType(name, true);
  }

  /** Spring 5.3.31 ConfigurableBeanFactory#getType(String, boolean): the
   *  explicit form honors its allowInit flag. */
  public Class<?> getType(String name, boolean allowInit) {
    if (allowInit) {
      TYPE_LOOKUP_INITIALIZED = true;
    }
    return types.get(name);
  }

  public String[] getBeanNamesForType(Class<?> type) throws ReflectiveOperationException {
    return getBeanNamesForType(type, true, true);
  }

  /** Spring 5.3.31's ListableBeanFactory three-arg form: includeNonSingletons
   *  and allowEagerInit honored. RECEIPTED DIVERGENCE (PR #315): this mini
   *  matches a FactoryBean-returned bean under its PLAIN name where real
   *  Spring records {@code &name} for the factory-dereference shape — same
   *  outcome for the fixture shapes; the &-dereference capture itself is
   *  the declared PLAN-269 residual (#287/#297). */
  public String[] getBeanNamesForType(Class<?> type, boolean includeNonSingletons,
      boolean allowEagerInit) throws ReflectiveOperationException {
    if (allowEagerInit) {
      TYPE_LOOKUP_INITIALIZED = true;
    }
    if (type == null) {
      return new String[0];
    }
    java.util.List<String> names = new java.util.ArrayList<>();
    for (Map.Entry<String, Class<?>> entry : types.entrySet()) {
      // Spring 5.3.31 evaluates PRODUCT eligibility first and falls
      // through to the FACTORY-type match when product eligibility
      // fails — including a scope rejection: a query matching BOTH the
      // non-singleton product and the singleton factory keeps the name
      // (the FACTORY's scope governs that match), while a query matching
      // only the rejected product drops it.
      boolean productMatch = entry.getValue() != null
          && type.isAssignableFrom(entry.getValue());
      boolean factoryMatch = factoryTypes.containsKey(entry.getKey())
          && type.isAssignableFrom(factoryTypes.get(entry.getKey()));
      if (productMatch || factoryMatch) {
        MiniBeanDefinition definition = definitions.get(entry.getKey());
        // Spring 5.3.31 excludes abstract (template) definitions from
        // type enumeration before type matching (an abstract definition
        // supplies metadata, never an instance); getBeanDefinitionNames
        // keeps listing them.
        if (definition != null && definition.isAbstract()) {
          continue;
        }
        if (definition != null && !includeNonSingletons && !definition.isSingleton()) {
          continue;
        }
        // Read the product scope from an EXISTING factory instance only —
        // an absent factory is not initialized here.
        boolean productEligible = productMatch
            && (includeNonSingletons || factoryProductReportsSingleton(entry.getKey()));
        if (productEligible || factoryMatch) {
          names.add(entry.getKey());
        }
      }
    }
    return names.toArray(new String[0]);
  }

  /** The product scope of a factory-shaped bean, from its EXISTING
   *  factory instance: false when the instance reports a non-singleton
   *  product. A plain bean (or an absent factory instance) reads true —
   *  nothing is initialized and the ordinary definition scope governs. */
  private boolean factoryProductReportsSingleton(String name)
      throws ReflectiveOperationException {
    Object instance = singletonInstances.get(name);
    if (instance == null) {
      return true;
    }
    return factoryReportsSingleton(instance);
  }

  public String[] getDependenciesForBean(String name) {
    String[] deps = dependencies.get(name);
    return deps == null ? new String[0] : deps;
  }

  public boolean containsSingleton(String name) {
    return instantiatedSingletons.contains(name);
  }

  /** Never instantiates: returns the existing singleton or null. For a
   *  factory-shaped bean this is the FACTORY instance (Spring caches the
   *  factory under the plain name). */
  public Object getSingleton(String name) {
    return singletonInstances.get(name);
  }

  /** Spring 5.3.31 FactoryBeanRegistrySupport#getCachedObjectForFactoryBean:
   *  the protected NON-CREATING product-cache read. Null on a cache miss;
   *  Spring's NullBean sentinel when the factory returned null. Reflects
   *  ONLY created products — a lazy factory's un-created product reads
   *  null. */
  public Object getCachedObjectForFactoryBean(String name) {
    return productInstances.get(name);
  }

  /** A counter-only hazard probe modeling the real container's getBean
   *  (Spring 5.3.31 AbstractBeanFactory#getBean CREATES on a miss —
   *  {@code getObject()} runs): the mini counts its calls so the lane
   *  can assert capture never probes it, and returns the existing cached
   *  value without creating. A detected hazard, not a surface. */
  public Object getBean(String name) {
    GET_BEAN_CALLS = GET_BEAN_CALLS + 1;
    if (productInstances.containsKey(name)) {
      return productInstances.get(name);
    }
    return singletonInstances.get(name);
  }

  /** Spring's preInstantiateSingletons test: only eager SmartFactoryBean
   *  products are created at refresh. The ABSENT optional interface
   *  reads as plain (false); a non-smart factory reads false; an
   *  isEagerInit() INVOCATION FAILURE propagates (Spring 5.3.31's
   *  preInstantiateSingletons does not suppress it). */
  private static boolean isEagerSmartFactory(Object factoryInstance)
      throws ReflectiveOperationException {
    Class<?> smart;
    try {
      smart = Class.forName("org.springframework.beans.factory.SmartFactoryBean");
    } catch (ClassNotFoundException absentInterface) {
      return false;
    }
    if (!smart.isInstance(factoryInstance)) {
      return false;
    }
    return ((Boolean) smart.getMethod("isEagerInit").invoke(factoryInstance))
        .booleanValue();
  }

  /** Spring 5.3.31 FactoryBeanRegistrySupport: the product is cached only
   *  under real creation (an eager refresh or a dereference edge) AND
   *  only when the factory reports a SINGLETON product
   *  ({@code factory.isSingleton()}); a non-singleton product is never
   *  retained in the cache. The ABSENT FactoryBean interface reads as
   *  singleton (the common case); an isSingleton() INVOCATION FAILURE
   *  propagates. */
  private static boolean cacheProduct(Object factoryInstance, boolean productCreated)
      throws ReflectiveOperationException {
    if (!productCreated && !isEagerSmartFactory(factoryInstance)) {
      return false;
    }
    return factoryReportsSingleton(factoryInstance);
  }

  /** The factory's product scope, or true when the instance is not
   *  FactoryBean-shaped (the ordinary definition scope governs). */
  private static boolean factoryReportsSingleton(Object factoryInstance)
      throws ReflectiveOperationException {
    Class<?> factoryBean;
    try {
      factoryBean = Class.forName("org.springframework.beans.factory.FactoryBean");
    } catch (ClassNotFoundException absentInterface) {
      return true;
    }
    if (!factoryBean.isInstance(factoryInstance)) {
      return true;
    }
    return ((Boolean) factoryBean.getMethod("isSingleton")
        .invoke(factoryInstance)).booleanValue();
  }
}
