package minicontainer;

/** One bean definition the test configures per cell. */
public final class MiniBeanDefinition {

  private final String beanClassName;
  private final String factoryBeanName;
  private final String factoryMethodName;
  private final boolean singleton;
  private final boolean primary;
  private final boolean autowireCandidate;
  private final boolean lazyInit;

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, false);
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit) {
    this.beanClassName = beanClassName;
    this.factoryBeanName = factoryBeanName;
    this.factoryMethodName = factoryMethodName;
    this.singleton = singleton;
    this.primary = primary;
    this.autowireCandidate = autowireCandidate;
    this.lazyInit = lazyInit;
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
}
