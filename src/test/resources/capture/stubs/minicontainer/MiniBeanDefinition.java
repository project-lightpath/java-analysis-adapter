package minicontainer;

/** One bean definition the test configures per cell. */
public final class MiniBeanDefinition {

  private final String beanClassName;
  private final String factoryBeanName;
  private final String factoryMethodName;
  private final boolean singleton;
  private final boolean primary;
  private final boolean autowireCandidate;

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate) {
    this.beanClassName = beanClassName;
    this.factoryBeanName = factoryBeanName;
    this.factoryMethodName = factoryMethodName;
    this.singleton = singleton;
    this.primary = primary;
    this.autowireCandidate = autowireCandidate;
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
}
