package minicontainer;

/** One bean definition the test configures per cell. */
public final class MiniBeanDefinition {

  /** PR-315 review: Spring's BeanDefinition#isAbstract — an abstract
   *  template definition supplies metadata, never an instance. */
  private boolean abstractDefinition;

  private final String beanClassName;
  private final String factoryBeanName;
  private final String factoryMethodName;
  private final boolean singleton;
  private final boolean primary;
  private final boolean autowireCandidate;
  private final boolean lazyInit;
  private final boolean supplierPresent;
  private final boolean constructorArguments;
  private final java.util.Set<String> explicitProperty;

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, false, false, false,
        java.util.Collections.<String>emptySet());
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, lazyInit, false, false,
        java.util.Collections.<String>emptySet());
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit, boolean supplierPresent) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, lazyInit, supplierPresent, false,
        java.util.Collections.<String>emptySet());
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit, boolean supplierPresent,
      boolean constructorArguments, java.util.Set<String> explicitProperty) {
    this.beanClassName = beanClassName;
    this.factoryBeanName = factoryBeanName;
    this.factoryMethodName = factoryMethodName;
    this.singleton = singleton;
    this.primary = primary;
    this.autowireCandidate = autowireCandidate;
    this.lazyInit = lazyInit;
    this.supplierPresent = supplierPresent;
    this.constructorArguments = constructorArguments;
    this.explicitProperty = explicitProperty;
  }

  /** CodeRabbit round-18: Spring 5.3.31's accessor is getInstanceSupplier()
   *  (AbstractBeanDefinition), not getSupplier(). */
  public Object getInstanceSupplier() {
    return supplierPresent ? (Runnable) () -> {} : null;
  }

  /** CodeRabbit round-20: Spring 5.3.31's accessor is
   *  hasConstructorArgumentValues() (BeanDefinition). */
  public boolean hasConstructorArgumentValues() {
    return constructorArguments;
  }

  /** CodeRabbit round-18: explicit property values (an overridden setter). */
  public Object getPropertyValues() {
    return new MiniPropertyValues(explicitProperty);
  }

  /** A minimal BeanPropertyValues surface: contains(propertyName). */
  public static final class MiniPropertyValues {
    private final java.util.Set<String> names;
    MiniPropertyValues(java.util.Set<String> names) {
      this.names = names;
    }
    public boolean contains(String propertyName) {
      return names.contains(propertyName);
    }

    java.util.Set<String> names() {
      return names;
    }
  }

  public String getBeanClassName() {
    return beanClassName;
  }

  public String getFactoryBeanName() {
    return factoryBeanName;
  }

  public String getFactoryMethodName() {
    return factoryMethodName;
  }

  public boolean isSingleton() {
    return singleton;
  }

  public boolean isPrimary() {
    return primary;
  }

  /** PLAN-269 CR6 Rule C: Spring's autowire-candidate filter. */
  public boolean isAutowireCandidate() {
    return autowireCandidate;
  }

  /** CodeRabbit round-10: a lazy definition is not eagerly pre-instantiated. */
  public boolean isLazyInit() {
    return lazyInit;
  }

  /** PR-315 review: template-ness lives on the DEFINITION (Spring's
   *  isAbstract), not on the predicted Java type. */
  public boolean isAbstract() {
    return abstractDefinition;
  }

  /** Package-private: the mark survives only through the merge copies. */
  void markAbstract() {
    abstractDefinition = true;
  }
}
