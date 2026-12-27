import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;

/**
 * The shared reflection surface every capture slice extends (issue #372,
 * S2 of the #308 rebuild). Reflection-only and Java-8 compatible: the
 * harness compiles against the TARGET application's toolchain with no
 * Spring classes on the compile classpath (the split-compile discipline
 * mechanically enforces this — a direct stub reference fails the
 * standalone compile). Every call targets the live container's surface
 * (or the test lane's mini factory, which implements the same methods).
 *
 * <p>Ownership (issue #372): S2 owns this file. S3-S6 add helpers by
 * appending; S2 hunks are never rewritten without a receipt link.
 *
 * <p>Non-initializing discipline (receipt: PR #315 thread 4969623925):
 * every metadata load honors Spring's non-initializing forms —
 * {@code Class.forName(name, false, loader)} and
 * {@code getType(name, false)} — and the creating surfaces
 * ({@code getBean}, one-arg {@code getType}) are never called.
 */
final class ContainerSurface {

  /** Spring 5.3.31's FactoryBean interface, loaded reflectively (an
   *  absent class reads as inert). */
  static final String FACTORY_BEAN_INTERFACE =
      "org.springframework.beans.factory.FactoryBean";

  /** Spring Data's repository marker, loaded reflectively (absent =
   *  the gate unavailable; the component identity is the fallback). */
  static final String REPOSITORY_MARKER =
      "org.springframework.data.repository.Repository";

  /**
   * Spring 5.3.31's PACKAGE-PRIVATE NullBean sentinel FQN. S1 receipt
   * (issue #372 setup, CodeRabbit-verified citation on #371): the real
   * package is {@code org.springframework.beans.factory.support} — the
   * #315 body's older {@code ...factory.NullBean} spelling was WRONG,
   * so the rebuilt harness detects the sentinel by THIS class name.
   * The real class exposes no public surface — detection is by class
   * name only, never by method.
   */
  static final String NULL_BEAN_CLASS_NAME =
      "org.springframework.beans.factory.support.NullBean";

  private ContainerSurface() {}

  /** Invokes a method on the live container surface reflectively,
   *  matching the parameter types this harness passes (String, Class,
   *  boolean primitive, else the argument's own class). The mini
   *  surface uses reference types only, so a plain lookup suffices for
   *  primitives (the boxed getClass() mismatch never arises). */
  static Object invoke(Object target, String method, Object... args)
      throws Exception {
    Class<?>[] parameterTypes = new Class<?>[args.length];
    for (int i = 0; i < args.length; i++) {
      parameterTypes[i] = args[i] instanceof String ? String.class
          : args[i] instanceof Class ? Class.class
          : args[i] instanceof Boolean ? Boolean.TYPE
          : args[i].getClass();
    }
    return target.getClass().getMethod(method, parameterTypes).invoke(target, args);
  }

  /** Non-initializing load (receipt: PR #315 round-10 probe):
   *  Class.forName(name) runs a lazy bean's static initializer; the
   *  metadata-only lookups here must not. An unreadable class is null
   *  (inert), never a failure. */
  static Class<?> tryLoad(String name) {
    try {
      return Class.forName(name, false,
          ContainerSurface.class.getClassLoader());
    } catch (Throwable unreadable) {
      return null;
    }
  }

  /** A reflective String value, or null when the value is not one. */
  static String text(Object value) {
    return value instanceof String ? (String) value : null;
  }

  /** Source spelling for every emitted name: $-nested becomes
   *  .-nested (PLAN-258 F4). */
  static String normalize(String binaryName) {
    return binaryName.replace('$', '.');
  }

  /** The fail-closed app-package gate (PLAN-258 R8-2): an empty list
   *  matches nothing; a dot-less (default-package) class name is
   *  outside the gate; a package prefix matches only across the dot
   *  boundary. */
  static boolean insideAppPackages(String binaryName, Set<String> packages) {
    if (binaryName.indexOf('.') < 0) {
      // Default-package (dot-less) class names are outside the gate.
      return false;
    }
    String packageName = binaryName.substring(0, binaryName.lastIndexOf('.'));
    for (String pkg : packages) {
      if (packageName.equals(pkg) || packageName.startsWith(pkg + ".")) {
        return true;
      }
    }
    return false;
  }

  /**
   * Generated binary names: Spring's CGLIB enhancer markers (5.3 and 6)
   * and JDK dynamic proxies (com.sun.proxy.$ProxyNN and the JDK-17+
   * jdk.proxyN.$ProxyNN). A user class legally named {@code A$$B} and a
   * nested {@code Outer$Inner} never match (the markers require the
   * full token; proxies require the {@code .$Proxy} segment —
   * empirically probed, receipt: PR #315's h33a). A user class literally
   * named {@code $ProxyN} in a package DOES match the proxy pattern — a
   * safe-direction over-match (abstention), a documented residual.
   */
  static boolean isGeneratedName(String binaryName) {
    return binaryName.contains("$$EnhancerBySpringCGLIB$$")
        || binaryName.contains("$$SpringCGLIB$$")
        || binaryName.contains(".$Proxy");
  }

  /**
   * Walks up from a CGLIB-enhanced class to the first non-generated
   * ancestor; null when none exists (the chain ends at Object — the
   * declared residual behind the declaringType omission, receipt: PR
   * #315's h33c thread).
   */
  static Class<?> sourceClass(Class<?> enhanced) {
    Class<?> current = enhanced;
    while (current != null && isGeneratedName(current.getName())) {
      current = current.getSuperclass();
    }
    if (current == null || current == Object.class) {
      return null;
    }
    return current;
  }

  /**
   * The MERGED bean definition (Spring 5.3.31
   * ConfigurableBeanFactory#getMergedBeanDefinition): the effective
   * definition the container uses — a child inherits scope, factory
   * method, template-ness and property values through the merge
   * (receipt: PR #315 threads 4962696385/4962696398/4969623950). A
   * reflective lookup on the factory; absent OR THROWING merge surfaces
   * read as the raw definition (the container surface the definition
   * came from is the best remaining evidence — never a failure that
   * abstains the whole scan).
   */
  static Object mergedDefinition(Object factory, String name,
      Object rawDefinition) {
    try {
      return factory.getClass()
          .getMethod("getMergedBeanDefinition", String.class).invoke(factory, name);
    } catch (Throwable noMergeSurface) {
      return rawDefinition;
    }
  }

  /** The effective definition for one bean: the MERGED view with the
   *  RAW as the null fallback — the single implementation of the
   *  merged-then-raw idiom every producer-fact ROW read uses
   *  (factoryBeanSourceClass deliberately passes a NULL raw — the
   *  abstain signal, not a fallback — and consults
   *  {@link #mergedDefinition} directly). */
  static Object effectiveDefinition(Object factory, String name,
      Object rawDefinition) {
    Object merged = mergedDefinition(factory, name, rawDefinition);
    return merged != null ? merged : rawDefinition;
  }

  /** True when the definition is an ABSTRACT template: isAbstract off
   *  the definition when the surface is readable, else the
   *  Java-modifier check on the non-initializing getType — the
   *  classification shared by the candidate edge scan and the guard's
   *  defined pass (the candidate main loop keeps its local check,
   *  whose fallback reuses the already-computed productType; an
   *  abstract template never instantiates: it records no dereference
   *  edges and is never an eligible defined definition). */
  static boolean abstractTemplate(Object factory, Object definition,
      String name) throws Exception {
    Boolean definitionAbstract = definition == null ? null
        : reflectivelyInvokeBoolean(definition, "isAbstract");
    if (definitionAbstract == null) {
      Class<?> type = (Class<?>) invoke(factory, "getType", name,
          Boolean.FALSE);
      return type != null
          && !type.isInterface()
          && Modifier.isAbstract(type.getModifiers());
    }
    return definitionAbstract.booleanValue();
  }

  /**
   * Non-creating evidence of a factory product (receipt: PR #315's
   * H29f threads): Spring 5.3.31 separates the product cache from the
   * creating lookup — FactoryBeanRegistrySupport's
   * {@code getCachedObjectForFactoryBean(String)} is a protected,
   * side-effect-free cache read, located by walking the container's
   * class hierarchy. Never calls getBean; a miss, an unreadable
   * accessor, or an absent method reads null.
   */
  static Object cachedFactoryProduct(Object factory, String name) {
    for (Class<?> containerClass = factory.getClass(); containerClass != null;
        containerClass = containerClass.getSuperclass()) {
      try {
        Method accessor = containerClass.getDeclaredMethod(
            "getCachedObjectForFactoryBean", String.class);
        accessor.setAccessible(true);
        return accessor.invoke(factory, name);
      } catch (NoSuchMethodException keepWalking) {
        // Spring's accessor sits further up the hierarchy.
      } catch (Throwable unreadable) {
        return null;
      }
    }
    return null;
  }

  /**
   * True when the bean under the name is (or would read as) Spring's
   * NullBean sentinel: the sentinel under the singleton name or in the
   * product cache, detected BY CLASS NAME at the REAL FQN
   * {@code org.springframework.beans.factory.support.NullBean} (the S1
   * deviation receipt — the #315 body's older FQN was wrong). Never
   * calls getBean; unreadable surfaces read false.
   *
   * <p>S5 correction (issue #375 body-correction comment, PR #377 thread
   * 5005042285): Spring 5.3.31's AbstractBeanFactory#getType SKIPS a
   * cached NullBean singleton and predicts the type from the bean
   * definition, so a null type reading is NOT the sentinel's signature
   * — the old type-null leg was the over-modeling the correction
   * removed. The abstention keys on the SINGLETON-CACHE sentinel (h89).
   */
  static boolean isNullBean(Object factory, String name) {
    try {
      if (!((Boolean) invoke(factory, "containsSingleton", name))) {
        return false;
      }
      Object singleton = invoke(factory, "getSingleton", name);
      if (singleton != null
          && NULL_BEAN_CLASS_NAME.equals(singleton.getClass().getName())) {
        return true;
      }
      Object product = cachedFactoryProduct(factory, name);
      return product != null
          && NULL_BEAN_CLASS_NAME.equals(product.getClass().getName());
    } catch (Throwable noSurface) {
      return false;
    }
  }

  /**
   * Invokes a no-arg boolean method reflectively, resolving it on the
   * PUBLIC INTERFACE when given (receipt: PR #315 round-16 — a
   * package-private factory implementation is invoked through its
   * public FactoryBean interface; concrete-class invocation throws
   * IllegalAccessException); null when unreadable.
   */
  static Boolean reflectivelyInvokeBoolean(Object target, String method,
      Class<?>... publicInterfaces) {
    try {
      Method resolved = null;
      for (Class<?> iface : publicInterfaces) {
        try {
          resolved = iface.getMethod(method);
          break;
        } catch (NoSuchMethodException notOnThisInterface) {
          // try the next
        }
      }
      if (resolved == null) {
        resolved = target.getClass().getMethod(method);
      }
      Object result = resolved.invoke(target);
      return result instanceof Boolean ? (Boolean) result : null;
    } catch (Throwable unreadable) {
      return null;
    }
  }
}
