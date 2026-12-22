package minicontainer;

import java.util.Collections;
import java.util.Set;

/**
 * One bean definition the lane configures per cell — an explicit Spring
 * 5.3.31 BeanDefinition contract model (issue #371, S1).
 *
 * <p>Template-ness lives on the DEFINITION (Spring 5.3.31
 * {@code BeanDefinition#isAbstract()}: an abstract definition supplies
 * metadata, never an instance), NOT on the predicted Java type — so the
 * bean class can be concrete while the definition is abstract. The mark
 * is package-private and survives only through the merge copies
 * (receipt: PR #315 sweep-close).
 *
 * <p>Accessor spellings follow Spring 5.3.31 exactly:
 * {@code AbstractBeanDefinition#getInstanceSupplier()} (not
 * getSupplier), {@code BeanDefinition#hasConstructorArgumentValues()}.
 */
public final class MiniBeanDefinition {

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
  private final Set<String> explicitProperty;
  private final boolean abstractFlag;

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, false, false, false,
        Collections.<String>emptySet(), false);
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, lazyInit, false, false,
        Collections.<String>emptySet(), false);
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit, boolean supplierPresent) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, lazyInit, supplierPresent, false,
        Collections.<String>emptySet(), false);
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit, boolean supplierPresent,
      boolean constructorArguments, Set<String> explicitProperty) {
    this(beanClassName, factoryBeanName, factoryMethodName, singleton, primary,
        autowireCandidate, lazyInit, supplierPresent, constructorArguments,
        explicitProperty, false);
  }

  public MiniBeanDefinition(String beanClassName, String factoryBeanName,
      String factoryMethodName, boolean singleton, boolean primary,
      boolean autowireCandidate, boolean lazyInit, boolean supplierPresent,
      boolean constructorArguments, Set<String> explicitProperty,
      boolean abstractFlag) {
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
    this.abstractFlag = abstractFlag;
  }

  /** Spring 5.3.31 AbstractBeanDefinition#getInstanceSupplier(). */
  public Object getInstanceSupplier() {
    return supplierPresent ? (Runnable) () -> {} : null;
  }

  /** Spring 5.3.31 BeanDefinition#hasConstructorArgumentValues(). */
  public boolean hasConstructorArgumentValues() {
    return constructorArguments;
  }

  /** Spring 5.3.31 BeanDefinition#getPropertyValues(): a minimal
   *  contains(propertyName) surface. */
  public Object getPropertyValues() {
    return new MiniPropertyValues(explicitProperty);
  }

  /** A minimal BeanPropertyValues surface: contains(propertyName). */
  public static final class MiniPropertyValues {
    private final Set<String> names;

    MiniPropertyValues(Set<String> names) {
      this.names = names;
    }

    public boolean contains(String propertyName) {
      return names.contains(propertyName);
    }

    Set<String> names() {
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

  /** Spring 5.3.31's autowire-candidate filter. */
  public boolean isAutowireCandidate() {
    return autowireCandidate;
  }

  /** A lazy definition is not eagerly pre-instantiated (Spring 5.3.31
   *  preInstantiateSingletons skips lazy definitions). */
  public boolean isLazyInit() {
    return lazyInit;
  }

  /** Spring 5.3.31 BeanDefinition#isAbstract(): template-ness lives on
   *  the DEFINITION, not the predicted Java type. */
  public boolean isAbstract() {
    return abstractDefinition || abstractFlag;
  }

  /** Package-private: the mark survives only through the merge copies. */
  void markAbstract() {
    abstractDefinition = true;
  }
}
