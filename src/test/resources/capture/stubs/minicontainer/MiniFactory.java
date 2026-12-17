package minicontainer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The test-implemented mini ConfigurableListableBeanFactory: registers
 * beans with their types, dependency edges, and instantiation state per
 * the scenario, so the harness's reflection runs against real semantics
 * (PLAN-258 R2-3; PLAN-269 mini-container upgrades).
 *
 * <p>Spring-contract modeling notes (PLAN-269):
 * <ul>
 * <li>{@link #getBeanDefinition(String)} THROWS for unknown names (real
 * Spring's getBeanDefinition does not return null) — the
 * {@code containsBeanDefinition} guard is what makes definition-less
 * singletons abstain instead of failing the capture.</li>
 * <li>{@link #getSingleton(String)} returns a non-null marker instance
 * when the singleton exists and null otherwise; it never instantiates.
 * For a factory-shaped bean the returned object is the FACTORY instance
 * (the factory is the singleton cached under the plain name, matching
 * Spring).</li>
 * <li>An instantiated factory bean also adds its name to the
 * instantiated-singletons set, so {@code containsSingleton} observes the
 * factory (Spring semantics).</li>
 * </ul>
 */
public final class MiniFactory {

  private final Map<String, Class<?>> types = new LinkedHashMap<>();
  private final Map<String, Class<?>> factoryTypes = new LinkedHashMap<>();
  private final Map<String, MiniBeanDefinition> definitions = new LinkedHashMap<>();
  private final Map<String, String[]> dependencies = new LinkedHashMap<>();
  private final Set<String> instantiatedSingletons = new LinkedHashSet<>();
  private final Map<String, Object> singletonInstances = new LinkedHashMap<>();
  /** PR-315 review (H29f): the cached PRODUCT for factory-shaped beans
   *  (normally a marker; Spring's NullBean sentinel for a null product). */
  private final Map<String, Object> productInstances = new LinkedHashMap<>();

  public void addBean(String name, Class<?> type, boolean singleton, boolean primary,
      String[] dependencies) {
    addBean(name, type, singleton, primary, dependencies, true);
  }

  /** PLAN-269 CR6 Rule C: the autowire-candidate knob (default true above). */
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

  /**
   * A JDK-proxied bean (PLAN-269 CR1): {@code getType} returns the
   * runtime (proxy) type while the definition carries the source class.
   */
  public void addProxiedBean(String name, Class<?> runtimeType, Class<?> definitionClass,
      String[] dependencies) {
    types.put(name, runtimeType);
    definitions.put(name, new MiniBeanDefinition(
        definitionClass.getName(), null, null, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /**
   * An instance {@code @Bean} product in Spring's real definition shape
   * (PLAN-269 CR2): the definition's bean class name is the CONFIGURATION
   * class (the registered factory bean's type), the factory method name
   * is recorded, and the product type resolves via {@code getType}.
   */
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

  /**
   * A static {@code @Bean} product (PLAN-269 CR2): bean class name is the
   * configuration class, factory bean name is null.
   */
  public void addStaticProducerBean(String name, Class<?> productType,
      String factoryMethodName, Class<?> configClass, String[] dependencies) {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        configClass.getName(), null, factoryMethodName, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /**
   * A registered singleton with NO bean definition (PLAN-269 CR7).
   */
  public void addDefinitionLessSingleton(String name, Class<?> type, String[] dependencies) {
    types.put(name, type);
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /**
   * A factory-shaped bean (PLAN-269 CR3): definition bean class name is
   * the factory class, {@code getType} resolves the product type, and
   * {@code getSingleton} returns a fresh factory instance when
   * instantiated.
   */
  public void addFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType, boolean instantiated) throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, false));
    dependencies.put(name, new String[0]);
    if (instantiated) {
      instantiatedSingletons.add(name);
      java.lang.reflect.Constructor<?> ctor =
          factoryInstanceClass.getDeclaredConstructor();
      ctor.setAccessible(true);
      singletonInstances.put(name, ctor.newInstance());
      productInstances.put(name, new Object());
    }
  }

  /**
   * A SUPPLIER-created bean (CodeRabbit round-17): the definition reports an
   * instance supplier; the harness must not attribute the constructor the
   * supplier invoked to Spring.
   */
  public void addSupplierBean(String name, Class<?> type, String[] dependencies) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /**
   * A bean whose producer returned NULL (CodeRabbit rounds 20-22): Spring
   * caches a NullBean sentinel under the name, and getType returns null
   * for it — the REAL observable surface (the sentinel class exposes no
   * isNullBean() method). The mini registers: definition present,
   * containsSingleton true, getType null.
   */
  public void addNullBean(String name, Class<?> type, String[] dependencies) {
    types.put(name, null);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true));
    this.dependencies.put(name, dependencies);
    instantiatedSingletons.add(name);
    singletonInstances.put(name, new Object());
  }

  /**
   * A bean with explicitly CONFIGURED constructor argument values
   * (CodeRabbit round-18): Spring uses them before autowiring.
   */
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

  /**
   * A bean with an EXPLICIT property value overriding a setter
   * (CodeRabbit round-18).
   */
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

  /**
   * A CHILD bean whose PARENT definition carries the explicit property value
   * (CodeRabbit round-19): the merge exposes the parent's value on the
   * effective definition.
   */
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

  /** CodeRabbit round-19: the merged definition (parent values included). */
  private final Map<String, java.util.Set<String>> parentProperties =
      new LinkedHashMap<>();

  /**
   * Spring's ConfigurableBeanFactory#getMergedBeanDefinition: the effective
   * definition the container uses — the child's surface plus the parent's
   * property values.
   */
  public MiniBeanDefinition getMergedBeanDefinition(String name) {
    MiniBeanDefinition child = definitions.get(name);
    String inheritedMethod = inheritedFactoryMethods.get(name);
    java.util.Set<String> parent = parentProperties.get(name);
    if (child == null) {
      return child;
    }
    if (inheritedMethod != null
        && (child.getFactoryMethodName() == null
            || child.getFactoryMethodName().isEmpty())) {
      MiniBeanDefinition inherited = new MiniBeanDefinition(child.getBeanClassName(),
          child.getFactoryBeanName(), inheritedMethod, child.isSingleton(),
          child.isPrimary(), child.isAutowireCandidate(), child.isLazyInit(),
          child.getInstanceSupplier() != null, child.hasConstructorArgumentValues(),
          ((MiniBeanDefinition.MiniPropertyValues) child.getPropertyValues()).names());
      if (child.isAbstract()) {
        inherited.markAbstract();
      }
      child = inherited;
    }
    if (parent == null || parent.isEmpty()) {
      return child;
    }
    java.util.Set<String> merged = new LinkedHashSet<String>();
    merged.addAll(((MiniBeanDefinition.MiniPropertyValues) child.getPropertyValues()).names());
    merged.addAll(parent);
    MiniBeanDefinition mergedDefinition = new MiniBeanDefinition(child.getBeanClassName(),
        child.getFactoryBeanName(), child.getFactoryMethodName(), child.isSingleton(),
        child.isPrimary(), child.isAutowireCandidate(), child.isLazyInit(),
        child.getInstanceSupplier() != null, child.hasConstructorArgumentValues(),
        merged);
    if (child.isAbstract()) {
      mergedDefinition.markAbstract();
    }
    return mergedDefinition;
  }

  /**
   * A SUPPLIER-registered FactoryBean instance (CodeRabbit round-17): the
   * definition names a NON-FactoryBean class and has no factory method, but
   * the registered singleton implements FactoryBean — both passes must
   * classify it as a factory product.
   */
  public void addSupplierFactoryBean(String name, Class<?> productType,
      Class<?> declaredClass, Class<?> instanceClass) throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        declaredClass.getName(), null, null, true, false, true, false, true));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
    java.lang.reflect.Constructor<?> ctor = instanceClass.getDeclaredConstructor();
    ctor.setAccessible(true);
    singletonInstances.put(name, ctor.newInstance());
    productInstances.put(name, new Object());
  }

  /**
   * A FactoryBean whose product was created and came back NULL
   * (PR-315 review, H29f): Spring 5.3.31 caches its package-private
   * NullBean sentinel under the name while getType KEEPS returning the
   * advertised type — the factory singleton, the edge, and the type
   * lookup all pass, so only the cached product value distinguishes the
   * shape. The sentinel is modeled at Spring's exact FQN so the
   * harness's reflective name check fires.
   */
  public void addFactoryBeanReturningNull(String name,
      Class<?> factoryInstanceClass, Class<?> productType, boolean instantiated)
      throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, false));
    dependencies.put(name, new String[0]);
    if (instantiated) {
      instantiatedSingletons.add(name);
      java.lang.reflect.Constructor<?> ctor =
          factoryInstanceClass.getDeclaredConstructor();
      ctor.setAccessible(true);
      singletonInstances.put(name, ctor.newInstance());
      Class<?> nullBean = Class.forName(
          "org.springframework.beans.factory.NullBean");
      java.lang.reflect.Constructor<?> nullCtor =
          nullBean.getDeclaredConstructor();
      nullCtor.setAccessible(true);
      productInstances.put(name, nullCtor.newInstance());
    }
  }

  /**
   * A FactoryBean returned by a factory method (CodeRabbit round-10): the
   * definition carries the configuration class and the factory method
   * name (like any producer), while getType resolves the PRODUCT and
   * getSingleton returns the factory instance.
   */
  public void addFactoryBeanProducer(String name, Class<?> productType,
      String factoryMethodName, Class<?> configClass, Class<?> factoryInstanceClass,
      String[] dependencies, boolean instantiated) throws Exception {
    types.put(name, productType);
    factoryTypes.put(name, factoryInstanceClass);
    definitions.put(name, new MiniBeanDefinition(
        configClass.getName(), null, factoryMethodName, true, false, true, false));
    this.dependencies.put(name, dependencies);
    if (instantiated) {
      instantiatedSingletons.add(name);
      java.lang.reflect.Constructor<?> ctor =
          factoryInstanceClass.getDeclaredConstructor();
      ctor.setAccessible(true);
      singletonInstances.put(name, ctor.newInstance());
      productInstances.put(name, new Object());
    }
  }

  /**
   * A LAZY factory-shaped bean whose factory instance exists (CodeRabbit
   * round-10): the definition is lazy (not eagerly pre-instantiated) but
   * the factory singleton was created on demand — the product's creation
   * state is unobservable even when the factory reports eager init.
   */
  public void addLazyFactoryBean(String name, Class<?> factoryInstanceClass,
      Class<?> productType) throws Exception {
    types.put(name, productType);
    definitions.put(name, new MiniBeanDefinition(
        factoryInstanceClass.getName(), null, null, true, false, true, true));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
    singletonInstances.put(name,
        factoryInstanceClass.getDeclaredConstructor().newInstance());
    productInstances.put(name, new Object());
  }

  /**
   * A CHILD definition INHERITING a factory method from its parent
   * (CodeRabbit round-23): the RAW definition doesn't name the method, but
   * the MERGED definition does (Spring's ChildBeanDefinition merge).
   */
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

  private final Map<String, String> inheritedFactoryMethods =
      new LinkedHashMap<>();

  /** The merged definition adds the inherited factory method (round-23). */
  public MiniBeanDefinition getMergedBeanDefinitionFor(String name) {
    MiniBeanDefinition child = definitions.get(name);
    String inherited = inheritedFactoryMethods.get(name);
    if (child == null || inherited == null) {
      return child;
    }
    MiniBeanDefinition merged = new MiniBeanDefinition(child.getBeanClassName(),
        child.getFactoryBeanName(), inherited, child.isSingleton(), child.isPrimary(),
        child.isAutowireCandidate(), child.isLazyInit(),
        child.getInstanceSupplier() != null, child.hasConstructorArgumentValues(),
        ((MiniBeanDefinition.MiniPropertyValues) child.getPropertyValues()).names());
    if (child.isAbstract()) {
      merged.markAbstract();
    }
    return merged;
  }

  /**
   * A second LAZY definition of a class that also has an active singleton
   * (CodeRabbit round-22): the partial-observation abstention.
   */
  public void addSecondLazyDefinition(String name, Class<?> type) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true,
        true));
    dependencies.put(name, new String[0]);
  }

  public void addNotInstantiated(String name, Class<?> type) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false, true));
    dependencies.put(name, new String[0]);
  }

  /**
   * An ABSTRACT template definition (PR-315 review): isAbstract() is true
   * while the bean class is CONCRETE and the singleton EXISTS — the
   * abstention must come from the definition flag, not from the predicted
   * Java type.
   */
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

  public boolean containsBeanDefinition(String name) {
    return definitions.containsKey(name);
  }

  /** Real Spring's contract: throws for unknown names, never returns null. */
  public MiniBeanDefinition getBeanDefinition(String name) {
    MiniBeanDefinition definition = definitions.get(name);
    if (definition == null) {
      throw new IllegalArgumentException(
          "No bean named '" + name + "' is defined");
    }
    return definition;
  }

  /**
   * Spring's one-arg type lookups can initialize a lazy factory; the mini
   * models that side effect with TYPE_LOOKUP_INITIALIZED (H41). The
   * explicit forms honor their flags (CodeRabbit round-5 strengthening:
   * changing getType(name, false) to true, or allowEagerInit to true,
   * trips the flag).
   */
  public static boolean TYPE_LOOKUP_INITIALIZED = false;

  public Class<?> getType(String name) {
    return getType(name, true);
  }

  /** Spring 5.3's ConfigurableBeanFactory#getType(String, boolean). */
  public Class<?> getType(String name, boolean allowInit) {
    if (allowInit) {
      TYPE_LOOKUP_INITIALIZED = true;
    }
    return types.get(name);
  }

  public String[] getBeanNamesForType(Class<?> type) {
    return getBeanNamesForType(type, true, true);
  }

  /** Spring 5.3's three-arg form; includeNonSingletons honored. */
  public String[] getBeanNamesForType(Class<?> type, boolean includeNonSingletons,
      boolean allowEagerInit) {
    if (allowEagerInit) {
      TYPE_LOOKUP_INITIALIZED = true;
    }
    if (type == null) {
      return new String[0];
    }
    java.util.List<String> names = new java.util.ArrayList<>();
    for (Map.Entry<String, Class<?>> entry : types.entrySet()) {
      boolean matches = entry.getValue() != null && type.isAssignableFrom(entry.getValue());
      if (!matches && factoryTypes.containsKey(entry.getKey())) {
        // A FactoryBean-returned bean type-matches its factory instance
        // class too (CodeRabbit round-14 correction: this mini models the
        // PLAIN name; real Spring records &name for the dereference —
        // same outcome for the fixture shapes, and the &-dereference
        // capture itself is the declared PLAN-269 residual).
        Class<?> factoryClass = factoryTypes.get(entry.getKey());
        matches = type.isAssignableFrom(factoryClass);
      }
      if (matches) {
        MiniBeanDefinition definition = definitions.get(entry.getKey());
        if (definition != null && !includeNonSingletons && !definition.isSingleton()) {
          continue;
        }
        names.add(entry.getKey());
      }
    }
    return names.toArray(new String[0]);
  }

  public String[] getDependenciesForBean(String name) {
    String[] deps = dependencies.get(name);
    return deps == null ? new String[0] : deps;
  }

  public boolean containsSingleton(String name) {
    return instantiatedSingletons.contains(name);
  }

  /** Never instantiates: returns the existing singleton or null. */
  public Object getSingleton(String name) {
    return singletonInstances.get(name);
  }

  /**
   * PR-315 review (H29f): getBean NEVER creates here — the harness calls
   * it only under PROVEN creation (an eager SmartFactoryBean or a
   * recorded inbound edge), where the real container serves a cached
   * value. For factory-shaped beans the cached PRODUCT is returned: a
   * marker for a normal product, or Spring's NullBean sentinel when the
   * factory returned null (getType keeps returning the advertised type
   * either way).
   */
  public Object getBean(String name) {
    if (productInstances.containsKey(name)) {
      return productInstances.get(name);
    }
    return singletonInstances.get(name);
  }
}
