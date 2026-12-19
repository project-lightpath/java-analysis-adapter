import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Captures real Spring binding/bean metadata from a booted application
 * context and writes the bare {@code frameworkBindingMetadata} envelope
 * (PLAN-258, issue #258; PLAN-269 remediation).
 *
 * <p>Reflection-only (compiles against no Spring classes) and Java-8
 * compatible: the TARGET application's toolchain compiles and runs this
 * file on its own runtime classpath:
 *
 * <pre>
 * javac -cp &lt;app-classes:app-runtime-classpath&gt; -d &lt;out&gt; SpringBindingMetadataCapture.java
 * java  -cp &lt;out&gt;:&lt;app-classes:app-runtime-classpath&gt; SpringBindingMetadataCapture \
 *       &lt;app-main-class&gt; --output=&lt;bindings.json&gt; --app-packages=com.example
 * </pre>
 *
 * <p>The harness boots the application headlessly
 * ({@code spring.main.web-application-type=none}), walks the live
 * bean factory after refresh, and emits ONLY what the container
 * reports — no synthesis. Where an observation cannot be attributed
 * to a single injection point or proven through the observable
 * surface, it emits NO row (abstention; the adapter keeps the
 * source-only grade). A failed boot writes no file and returns
 * non-zero.
 *
 * <p>Declared abstentions (PLAN-258 D2, PLAN-269): inherited-superclass
 * injection points, {@code @Resource}/{@code @Inject} members,
 * non-public constructors, non-singleton-scoped beans (and factory
 * products whose {@code FactoryBean#isSingleton()} is false),
 * {@code ObjectProvider}/{@code Provider} shapes, collection/array/map
 * injection, definition-level qualifier/profile evidence,
 * factory-product constructors (the factory method invoked them — Rule
 * A), members requesting a type another member of the same owner also
 * requests (Rule B), non-autowire-candidate targets (Rule C),
 * qualifier-annotated members/parameters (Rule D), factory-shaped
 * beans as injection owners, and edge-less non-eager factory products
 * (product creation unobservable — PLAN-269 CR3). The
 * {@code --app-packages} gate fails closed: an empty list matches
 * nothing, an unknown {@code --} option aborts with usage, and
 * default-package (dot-less) class names are outside the gate.
 */
public final class SpringBindingMetadataCapture {

  private static final String REPOSITORY_MARKER =
      "org.springframework.data.repository.Repository";
  private static final String AUTOWIRED_ANNOTATION =
      "org.springframework.beans.factory.annotation.Autowired";
  /** CodeRabbit round-17: Spring resolves a @Value suggestion BEFORE bean
   *  candidates — a @Value injection point is never a bean binding. */
  private static final String VALUE_ANNOTATION =
      "org.springframework.beans.factory.annotation.Value";
  /** CodeRabbit round-22: Spring DEFERS @Lazy resolution to first use —
   *  the pre-use dependency list carries only @DependsOn edges, and the
   *  field holds a proxy; attributing a selected binding from the early
   *  list fabricates a selection Spring has not made. */
  private static final String LAZY_ANNOTATION =
      "org.springframework.context.annotation.Lazy";
  private static final String FACTORY_BEAN_INTERFACE =
      "org.springframework.beans.factory.FactoryBean";
  private static final String SMART_FACTORY_BEAN_INTERFACE =
      "org.springframework.beans.factory.SmartFactoryBean";
  /**
   * Rule D's qualifier FQN set (PLAN-269): Spring 5.3's
   * QualifierAnnotationAutowireCandidateResolver honors the javax
   * variants and @Named, so a Spring-@Qualifier-only check leaves the
   * qualified-counterexample reachable through them. tryLoad'd: absent
   * classes are inert, preserving the reflection-only contract.
   */
  private static final String[] QUALIFIER_ANNOTATIONS = {
      "org.springframework.beans.factory.annotation.Qualifier",
      "javax.inject.Qualifier",
      "javax.inject.Named",
      "jakarta.inject.Qualifier",
      "jakarta.inject.Named",
  };

  private SpringBindingMetadataCapture() {}

  /** Entry point that returns the exit code without killing the JVM. */
  public static int runCapture(String... args) {
    String mainClass = null;
    String output = null;
    String appPackages = "";
    for (String arg : args) {
      if (arg.startsWith("--output=")) {
        output = arg.substring("--output=".length());
      } else if (arg.startsWith("--app-packages=")) {
        appPackages = arg.substring("--app-packages=".length());
      } else if (arg.startsWith("--")) {
        // Fail closed on unknown options: a typo'd flag (or a typo'd
        // --app-packages value writing a valid-looking zero-row envelope)
        // must not pass silently (review finding 4).
        System.err.println("capture: unknown option '" + arg + "'");
        System.err.println("usage: SpringBindingMetadataCapture <app-main-class>"
            + " --output=<file> --app-packages=a,b");
        return 2;
      } else {
        mainClass = arg;
      }
    }
    if (mainClass == null || output == null) {
      System.err.println("usage: SpringBindingMetadataCapture <app-main-class>"
          + " --output=<file> [--app-packages=a,b]");
      return 2;
    }
    Set<String> packages = new LinkedHashSet<>();
    for (String pkg : appPackages.split(",")) {
      String trimmed = pkg.trim();
      if (!trimmed.isEmpty()) {
        packages.add(trimmed);
      }
    }
    // Fail closed (PLAN-258 R8-2): an empty package list matches nothing.
    // Headless mode is a run ARGUMENT, not a JVM-global property
    // (CodeRabbit round-13): the caller's JVM state is never touched or
    // left behind, and concurrent boots cannot interfere.
    try {
      Class<?> appClass = Class.forName(mainClass);
      Class<?> springApp = Class.forName("org.springframework.boot.SpringApplication");
      // PR-315 review (boot-precedence correction): Boot binds
      // spring.main.* onto the application during run(), AFTER the
      // programmatic setWebApplicationType call — the setter does NOT
      // outrank property sources. Headlessness therefore rides the
      // command-line run argument, the property source Spring addFirsts
      // above every standard source. A hostile EnvironmentPostProcessor
      // with addFirst can still outrank it — the documented residual
      // (no programmatic override survives environment binding).
      Object context;
      // PR-315 review (legacy-fallback ordering): ALL modern handles are
      // resolved BEFORE any startup code runs — only their LOOKUP failing
      // (an old Boot without the instance API) takes the legacy entry
      // point. An InvocationTargetException from the invocations is an
      // application failure whose startup effects already happened: it is
      // rethrown, never retried (a listener's bare ClassNotFoundException
      // must not look like a missing API).
      try {
        Constructor<?> bootConstructor = springApp.getConstructor(Class[].class);
        Class<?> webType = Class.forName(
            "org.springframework.boot.WebApplicationType");
        Method setWebApplicationType =
            springApp.getMethod("setWebApplicationType", webType);
        Method runApplication = springApp.getMethod("run", String[].class);
        Object none = java.lang.Enum.valueOf(
            (Class<? extends Enum>) (Class<?>) webType, "NONE");
        Object app = bootConstructor
            .newInstance(new Object[] {new Class<?>[] {appClass}});
        setWebApplicationType.invoke(app, none);
        context = runApplication.invoke(app, (Object) new String[] {
            "--spring.main.web-application-type=none"});
      } catch (InvocationTargetException startupFailure) {
        // Startup code ran and failed: never re-boot.
        throw startupFailure;
      } catch (Throwable modernApiMissing) {
        // The modern API surface is missing (an old Boot): the
        // run-argument form is the LEGACY path — headlessness rides the
        // argument there too, for the same binding reason.
        Method run = springApp.getMethod("run", Class.class, String[].class);
        context = run.invoke(null, appClass,
            new String[] {"--spring.main.web-application-type=none"});
      }
      if (context == null) {
        System.err.println("capture: context refresh failed (no context returned)");
        return 1;
      }
      // CodeRabbit round-14: the factory lookup itself joins the
      // cleanup-protected block — a failing getBeanFactory must not leak
      // the booted context either.
      String json;
      try {
        Object factory = context.getClass().getMethod("getBeanFactory").invoke(context);
        json = capture(factory, packages);
      } catch (Throwable captureFailure) {
        // Close the context on EVERY path after a successful boot
        // (implementation-review round 13): a failed capture must not leak
        // a running context into an in-process caller's JVM either. A
        // failing close is SUPPRESSED onto the original failure (CodeRabbit
        // round-16) — it must not hide the capture failure.
        try {
          closeContext(context);
        } catch (Throwable closeFailure) {
          captureFailure.addSuppressed(closeFailure);
        }
        throw captureFailure;
      }
      // Close the context before publication (CodeRabbit round-13): an
      // in-process caller must not leak a running context, and a close
      // failure fails the capture. The mini test context has no close
      // method — the reflective close tolerates its absence.
      closeContext(context);
      // Write the file only on success, atomically: a failed or partial
      // write must never leave a partial envelope that looks complete at
      // the requested path (CodeRabbit round-6). Files.write can leave a
      // truncated file behind when it throws mid-write; the temp-sibling
      // plus atomic move keeps any existing envelope intact on failure.
      Path outputPath = Paths.get(output).toAbsolutePath();
      // A relative --output spelling has no parent in the input path —
      // resolve it from the absolute path (CodeRabbit round-7). The temp
      // prefix is SHORT: a valid 255-character output basename plus
      // ".capture-" and a random suffix overflows the filename limit
      // (CodeRabbit round-10 probe).
      Path temporary = Files.createTempFile(outputPath.getParent(),
          ".cr-", ".tmp");
      try {
        Files.write(temporary, json.getBytes(StandardCharsets.UTF_8));
        // Strictly atomic: the Java 8 API permits an incomplete target
        // after a failed non-atomic move, and a partial envelope must
        // never appear at the requested path — fail (and clean up) when
        // atomic moves are unavailable instead of degrading.
        Files.move(temporary, outputPath,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
      } catch (Throwable writeFailed) {
        try {
          Files.deleteIfExists(temporary);
        } catch (Throwable cleanupIgnored) {
          // Best effort: the temp file lives beside the output path.
        }
        throw writeFailed;
      }
      return 0;
    } catch (Throwable t) {
      Throwable cause = t.getCause() != null ? t.getCause() : t;
      System.err.println("capture: " + cause);
      for (Throwable suppressed : t.getSuppressed()) {
        System.err.println("capture: suppressed: " + suppressed);
      }
      for (Throwable suppressed : cause.getSuppressed()) {
        System.err.println("capture: suppressed: " + suppressed);
      }
      return 1;
    }
  }

  /**
   * True when the bean definition carries an instance supplier
   * (CodeRabbit round-17) — a reflective getSupplier() returning non-null.
   * The mini models the flag; absent methods read as no supplier.
   */
  private static boolean hasInstanceSupplier(Object factory, Object definition) {
    try {
      // CodeRabbit round-18: Spring 5.3.31 exposes getInstanceSupplier()
      // (AbstractBeanDefinition), not getSupplier().
      Object supplier =
          definition.getClass().getMethod("getInstanceSupplier").invoke(definition);
      return supplier != null;
    } catch (Throwable noSupplierSurface) {
      return false;
    }
  }

  /**
   * Derives the property name from a setter name (setRepo → repo) using
   * JavaBeans decapitalization (CodeRabbit round-20): two leading capitals
   * stay (setURL → URL), one capital lowercases (setRepo → repo) —
   * Introspector.decapitalize semantics; null when not a setter shape.
   */
  private static String setterPropertyName(String methodName) {
    if (methodName == null || methodName.length() <= 3
        || !methodName.startsWith("set")) {
      return null;
    }
    String remainder = methodName.substring(3);
    char first = remainder.charAt(0);
    if (Character.isLowerCase(first)) {
      // CodeRabbit round-22: Spring 5.3.31 treats `setrepo` as the setter
      // for `repo` (AutowiredAnnotationBeanPostProcessor) — the remainder
      // IS the property name when it starts lowercase.
      return remainder;
    }
    if (remainder.length() > 1 && Character.isUpperCase(remainder.charAt(1))) {
      // JavaBeans: "URL" stays "URL".
      return remainder;
    }
    return Character.toLowerCase(first) + remainder.substring(1);
  }

  /**
   * True when the bean's observable surface is Spring's NullBean sentinel
   * (CodeRabbit rounds 20-22): a null-returning producer caches a NullBean,
   * and AbstractBeanFactory.getType returns NULL for it — so an
   * instantiated singleton (containsSingleton true) whose type lookup
   * reads null IS the sentinel. The real NullBean class exposes no
   * isNullBean() method; the type-null signature is the actual surface.
   * The check never calls getBean.
   */
  private static boolean isNullBean(Object factory, String name) {
    try {
      if (!((Boolean) invoke(factory, "containsSingleton", name))) {
        return false;
      }
      Class<?> type = (Class<?>) invoke(factory, "getType", name,
          Boolean.FALSE);
      return type == null;
    } catch (Throwable noSurface) {
      return false;
    }
  }

  /**
   * Non-creating evidence of a NON-NULL factory product (PR-315 review,
   * H29f). Callers must have PROVEN the product's creation first (an
   * eager SmartFactoryBean or a recorded inbound edge — Spring created
   * the product during refresh or dependency resolution), so
   * {@code getBean} here is a cache read, not an instantiation probe:
   * the real container serves the cached product, and a factory that
   * returned null serves its package-private NullBean sentinel (detected
   * by class name — the real class exposes no public surface) while
   * getType keeps returning the advertised type. Unreadable evidence
   * abstains.
   */
  private static boolean provenNonNullProduct(Object factory, String name) {
    try {
      Object product = invoke(factory, "getBean", name);
      return product != null
          && !"org.springframework.beans.factory.NullBean"
              .equals(product.getClass().getName());
    } catch (Throwable unreadable) {
      return false;
    }
  }

  /**
   * The MERGED bean definition (CodeRabbit round-19): Spring merges parent
   * definitions into the effective definition used for bean creation — a
   * reflective getMergedBeanDefinition(name) on the factory when it exposes
   * one (ConfigurableBeanFactory), falling back to the raw definition.
   * Absent methods read as the raw definition.
   */
  private static Object mergedDefinition(Object factory, String name,
      Object rawDefinition) {
    try {
      return factory.getClass()
          .getMethod("getMergedBeanDefinition", String.class).invoke(factory, name);
    } catch (Throwable noMergeSurface) {
      return rawDefinition;
    }
  }

  /**
   * True when the bean definition carries explicitly configured constructor
   * argument values (CodeRabbit round-18): a reflective
   * hasConstructorArguments() on the definition. Absent methods read as
   * none.
   */
  private static boolean hasConstructorArgumentValues(Object definition) {
    try {
      // CodeRabbit round-20: Spring 5.3.31's accessor is
      // hasConstructorArgumentValues() (BeanDefinition), not
      // hasConstructorArguments().
      Object configured = definition.getClass()
          .getMethod("hasConstructorArgumentValues").invoke(definition);
      return Boolean.TRUE.equals(configured);
    } catch (Throwable noSurface) {
      return false;
    }
  }

  /**
   * True when the bean definition carries an explicit value for the named
   * property (CodeRabbit round-18): a reflective getPropertyValues() whose
   * contains(propertyName) answers true. Absent surfaces read as none.
   */
  private static boolean hasExplicitPropertyValue(Object definition,
      String propertyName) {
    try {
      Object propertyValues =
          definition.getClass().getMethod("getPropertyValues").invoke(definition);
      Object contains = propertyValues.getClass()
          .getMethod("contains", String.class).invoke(propertyValues, propertyName);
      return Boolean.TRUE.equals(contains);
    } catch (Throwable noSurface) {
      return false;
    }
  }

  /** Closes the context when it exposes a close method (a missing close
   *  method is tolerated — the mini test context has none); a close
   *  FAILURE fails the capture (CodeRabbit round-13). */
  private static void closeContext(Object context) throws Exception {
    Method close;
    try {
      close = context.getClass().getMethod("close");
    } catch (NoSuchMethodException ignored) {
      return;
    }
    close.invoke(context);
  }

  // ---------------------------------------------------------------------
  // The bean-factory walk. Every reflective call targets the live
  // container's surface (or the test lane's mini factory, which implements
  // the same methods), so the harness needs no Spring classes to compile.
  // ---------------------------------------------------------------------

  private static String capture(Object factory, Set<String> packages) throws Exception {
    Class<?> repositoryMarker = tryLoad(REPOSITORY_MARKER);
    List<String> candidatesJson = new ArrayList<>();
    List<String> bindingsJson = new ArrayList<>();
    // One row per bean name, in definition order.
    String[] names = (String[]) invoke(factory, "getBeanDefinitionNames");
    // PLAN-269 CR3: a recorded dependency edge naming a bean proves that
    // bean's PRODUCT was created (Spring records edges only through real
    // product-dereference interactions, each of which fully creates the
    // product first; @DependsOn's getBean(dep) included).
    Set<String> inboundEdges = new LinkedHashSet<>();
    for (String name : names) {
      for (String dep : (String[]) invoke(factory, "getDependenciesForBean", name)) {
        inboundEdges.add(dep);
      }
    }
    Set<String> activeAppBeans = new LinkedHashSet<>();
    for (String name : names) {
      Object definition = invoke(factory, "getBeanDefinition", name);
      // CodeRabbit round-20: scope and laziness come from the MERGED
      // definition — inherited settings survive the merge.
      Object loop1Merged = mergedDefinition(factory, name, definition);
      // PR-315 review (H95b): producer classification, identity, and
      // target verification all read the MERGED definition — a child
      // inheriting a factory method is factory-produced here too.
      Object identityDefinition = loop1Merged != null ? loop1Merged : definition;
      if (loop1Merged == null || definition == null
          || !((Boolean) invoke(loop1Merged, "isSingleton"))) {
        // Non-singleton scopes are a declared abstention: the instantiation
        // probes below are singleton-only, so an active flag for a
        // prototype would synthesize a negative observation.
        continue;
      }
      Class<?> type = (Class<?>) invoke(factory, "getType", name, Boolean.FALSE);
      if (type == null) {
        // The non-initializing lookup could not read the type without
        // initializing the bean — abstain (CodeRabbit round-3 finding 1).
        continue;
      }
      if (isFactoryShaped(identityDefinition, factory)) {
        // PLAN-269 CR3: a FactoryBean-created bean is three different
        // observations (factory instance, factory scope, product type) —
        // never a loop-2 injection owner, and a candidates row only
        // through the scoped observability rule. (An abstract definition
        // is never instantiated, so the getSingleton-null guard inside
        // covers the isAbstract case implicitly here.)
        String row = factoryProductRow(factory, name, identityDefinition, type, type,
            repositoryMarker, packages, inboundEdges);
        if (row != null) {
          candidatesJson.add(row);
        }
        continue;
      }
      // CR1: recover the SOURCE identity BEFORE the gate. A JDK-proxied
      // app service's getType is the proxy class; the definition's bean
      // class carries the source identity. The MERGED definition supplies
      // the bean class — Spring's merge inherits it from the parent
      // (PR-315 review sweep: raw reads bypassed the H94c guard's key).
      Class<?> identityType = resolveSourceType(type, identityDefinition, packages);
      String factoryMethod = text(invoke(identityDefinition, "getFactoryMethodName"));
      // CR2 (CodeRabbit round-9): a factory-method row's identity is the
      // DECLARED return type, and the package gate applies to THAT
      // identity (PLAN-258 D2) — a vendor-declared producer returning an
      // app-package product is outside, and an app-declared producer
      // returning a vendor product is inside. The runtime product class
      // stays the member-discovery target; generated identities and
      // ambiguous overloads abstain.
      Class<?> productType;
      if (factoryMethod != null) {
        // The CR2 residual (restored after the round-9 gate refactor): a
        // GENERATED runtime product abstains even when the declared return
        // type is resolvable — the generated class is never emitted as a
        // candidate nor reflected for bindings.
        if (isGeneratedName(type.getName())) {
          continue;
        }
        productType = producerIdentityType(factory, identityDefinition, type);
        if (productType == null) {
          continue;
        }
        // CodeRabbit round-10/15: a @Bean method that RETURNS a FactoryBean
        // instance makes the bean factory-produced — the product identity
        // comes from getType, the product scope and activeness from the
        // factory instance (the singleton), and the CR3 observability rule
        // applies. The declared return (the FactoryBean class) is never the
        // candidate identity. Round-15: the classifier also checks the
        // REGISTERED INSTANCE — a factory declared through a non-FactoryBean
        // interface (@Bean Maker widget() returning a DemoFactory implements
        // Maker, FactoryBean<Widget>) is recognized by its singleton
        // instance, without creating the product.
        Class<?> factoryBeanInterface = tryLoad(FACTORY_BEAN_INTERFACE);
        boolean factoryInstanceRecognized = false;
        if (factoryBeanInterface != null) {
          Object singletonInstance = invoke(factory, "getSingleton", name);
          factoryInstanceRecognized = singletonInstance != null
              && factoryBeanInterface.isInstance(singletonInstance);
        }
        if (factoryBeanInterface != null
            && (factoryInstanceRecognized
                || factoryBeanInterface.isAssignableFrom(productType))) {
          // rowIdentity = productType here is the DECLARED return type
          // (producerIdentityType already resolved it) — the joinable
          // producer identity (CodeRabbit round-12).
          String row = factoryProductRow(factory, name, identityDefinition, type,
              productType, repositoryMarker, packages, inboundEdges);
          if (row != null) {
            candidatesJson.add(row);
          }
          continue;
        }
      } else {
        productType = identityType;
        // CodeRabbit round-17: a SUPPLIER-registered instance that is a
        // FactoryBean (definition names a non-FactoryBean class, no factory
        // method) routes to the product checks in the candidate pass too.
        Class<?> supplierFactoryInterface = tryLoad(FACTORY_BEAN_INTERFACE);
        if (supplierFactoryInterface != null
            && !isFactoryShaped(identityDefinition, factory)) {
          Object registeredInstance = invoke(factory, "getSingleton", name);
          if (registeredInstance != null
              && supplierFactoryInterface.isInstance(registeredInstance)) {
            String row = factoryProductRow(factory, name, identityDefinition, type,
                productType, repositoryMarker, packages, inboundEdges);
            if (row != null) {
              candidatesJson.add(row);
            }
            continue;
          }
        }
      }
      if (isGeneratedName(productType.getName())) {
        // Generated identities (CGLIB enhancers, JDK proxies) have no
        // recoverable source spelling — abstain the row and the
        // ownership (no loop-2 reflection over a generated class).
        continue;
      }
      if (!insideAppPackages(productType.getName(), packages)) {
        continue;
      }
      boolean instantiated = (Boolean) invoke(factory, "containsSingleton", name)
          && !isNullBean(factory, name);
      // PR-315 review: template-ness is a property of the DEFINITION, not
      // the predicted Java type. A producer declared to return an abstract
      // Base with a concrete runtime product is a REAL bean — its row
      // keeps the abstract return type as the producer identity (H94e);
      // an ABSTRACT definition abstains even when type prediction yields
      // a concrete class (H94d). Check isAbstract() on the MERGED
      // definition; the Java-modifier check survives only as the fallback
      // for definition surfaces without the accessor.
      Boolean definitionAbstract = reflectivelyInvokeBoolean(loop1Merged,
          "isAbstract");
      boolean abstractTemplate = definitionAbstract != null
          ? definitionAbstract.booleanValue()
          : productType != null
              && !productType.isInterface()
              && Modifier.isAbstract(productType.getModifiers());
      if (instantiated && !abstractTemplate) {
        activeAppBeans.add(name);
      }
      if (abstractTemplate) {
        continue;
      }
      String candidate = candidateRow(factory, name, type, productType,
          identityDefinition, repositoryMarker, packages, instantiated);
      if (candidate != null) {
        candidatesJson.add(candidate);
      }
    }
    // CodeRabbit round-22: PARTIAL observations of a source site must not
    // publish a class-wide selection. When several definitions share one
    // source class, every one of them must be observed (present in
    // activeAppBeans); if any definition of the class is missing from the
    // scanned set, the whole class abstains — the missing definition might
    // observe a different target.
    java.util.Map<String, Integer> activeTypeCounts = new LinkedHashMap<>();
    for (String activeName : activeAppBeans) {
      Class<?> activeType =
          (Class<?>) invoke(factory, "getType", activeName, Boolean.FALSE);
      if (activeType != null) {
        // CodeRabbit round-24: count by the SOURCE-resolved identity (the
        // definition class), not the runtime proxy class — a proxied bean
        // and its lazy sibling share the source class. The MERGED
        // definition supplies the bean class (PR-315 review sweep).
        Object activeDef = invoke(factory, "getBeanDefinition", activeName);
        Object activeMerged = mergedDefinition(factory, activeName, activeDef);
        Class<?> sourceType = activeType;
        if (activeDef != null) {
          try {
            sourceType = resolveSourceType(activeType,
                activeMerged != null ? activeMerged : activeDef, packages);
          } catch (Throwable sourceUnresolved) {
            sourceType = activeType;
          }
        }
        String activeKey = sourceType.getName();
        Integer activeCount = activeTypeCounts.get(activeKey);
        activeTypeCounts.put(activeKey, activeCount == null
            ? Integer.valueOf(1) : Integer.valueOf(activeCount + 1));
      }
    }
    java.util.Map<String, Integer> definedTypeCounts = new LinkedHashMap<>();
    for (String definedName : names) {
      Object definedDef = invoke(factory, "getBeanDefinition", definedName);
      if (definedDef == null
          || !((Boolean) invoke(definedDef, "isSingleton"))) {
        continue;
      }
      Class<?> definedType =
          (Class<?>) invoke(factory, "getType", definedName, Boolean.FALSE);
      if (definedType == null) {
        continue;
      }
      Class<?> definedSourceType = definedType;
      try {
        Object definedMerged = mergedDefinition(factory, definedName, definedDef);
        definedSourceType = resolveSourceType(definedType,
            definedMerged != null ? definedMerged : definedDef, packages);
      } catch (Throwable definedSourceUnresolved) {
        definedSourceType = definedType;
      }
      String definedKey = definedSourceType.getName();
      Integer definedCount = definedTypeCounts.get(definedKey);
      definedTypeCounts.put(definedKey, definedCount == null
          ? Integer.valueOf(1) : Integer.valueOf(definedCount + 1));
    }
    for (String name : activeAppBeans) {
      Class<?> type = (Class<?>) invoke(factory, "getType", name, Boolean.FALSE);
      if (type == null) {
        // The non-initializing lookup could not read the type without
        // initializing the bean — abstain (CodeRabbit round-3 finding 1).
        continue;
      }
      Object definition = invoke(factory, "getBeanDefinition", name);
      // CodeRabbit round-23: a CHILD definition can INHERIT a factory
      // method from its parent — the raw definition doesn't name it, but
      // the merged one does. The factory-method lookup reads the MERGED
      // definition (a false emission when the raw lookup misses it and
      // the constructor is scanned as autowired).
      Object loop2Merged = mergedDefinition(factory, name, definition);
      Object effectiveDefinition = loop2Merged != null ? loop2Merged : definition;
      // PR-315 review: the OWNER key is computed ONCE per definition and
      // used for the guard AND member discovery — the count maps are
      // keyed by the SOURCE-resolved identity (round-24), so a guard
      // looked up by the runtime name would miss them whenever the
      // runtime type is a JDK proxy. The MERGED definition supplies the
      // bean class — Spring's merge inherits it from the parent
      // (PR-315 review sweep: raw reads bypassed the H94c guard's key).
      Class<?> sourceType = type;
      try {
        if (definition != null) {
          sourceType = resolveSourceType(type, effectiveDefinition, packages);
        }
      } catch (Throwable sourceUnresolved) {
        sourceType = type;
      }
      String sourceKey = sourceType.getName();
      Integer activeCount = activeTypeCounts.get(sourceKey);
      Integer definedCount = definedTypeCounts.get(sourceKey);
      if (definedCount != null && activeCount != null
          && definedCount.intValue() > activeCount.intValue()) {
        // Some singleton definition of this class was not scanned (failed
        // the gate, was lazy, or was excluded): a partial observation —
        // the whole class abstains.
        continue;
      }
      String factoryMethod =
          text(invoke(effectiveDefinition, "getFactoryMethodName"));
      // PLAN-269 (loop-2 owner identity): a factory-method bean's
      // injection surface is the PRODUCT class (Spring's post-processors
      // inject its @Autowired fields/setters); the configuration class's
      // members are scanned once, for the config bean itself.
      Class<?> ownerType = factoryMethod != null ? type : sourceType;
      // CodeRabbit round-17: a supplier-created bean's constructor was
      // invoked by the SUPPLIER, never Spring-autowired — the constructor
      // points abstain exactly like factory-product constructors; fields
      // and methods keep scanning (Spring still injects those). The
      // supplier flag reads the MERGED definition — Spring's merge copies
      // the parent's instance supplier (PR-315 review sweep: the raw read
      // misclassified a supplier-inheriting child as Spring-autowired).
      boolean supplierCreated = hasInstanceSupplier(factory, effectiveDefinition);
      collectBindings(factory, name, ownerType, definition, bindingsJson,
          factoryMethod != null || supplierCreated);
    }
    // CodeRabbit round-13: two bean definitions of the SAME class produce
    // identical (site, target) observations — identical row strings — that
    // the D3 guard would misread as contradictory selections. Coalesce
    // them into one row (the digest id is part of the row string).
    List<String> coalescedBindings =
        new ArrayList<>(new LinkedHashSet<>(bindingsJson));
    return envelope(candidatesJson, coalescedBindings);
  }

  /** The source identity: the definition's bean class when it resolves to
   *  an app-package class, else the observed type (CR1); an enhanced
   *  configuration bean (whose runtime AND definition class are the CGLIB
   *  subclass) is walked to its source ancestor (CodeRabbit round-6). */
  private static Class<?> resolveSourceType(Class<?> type, Object definition,
      Set<String> packages) throws Exception {
    String definitionClass = text(invoke(definition, "getBeanClassName"));
    Class<?> resolved = type;
    if (definitionClass != null && insideAppPackages(definitionClass, packages)) {
      Class<?> declared = tryLoad(definitionClass);
      if (declared != null) {
        resolved = declared;
      }
    }
    if (isGeneratedName(resolved.getName())) {
      Class<?> source = sourceClass(resolved);
      if (source != null) {
        resolved = source;
      }
    }
    return resolved;
  }

  /**
   * True when the definition's bean class is a {@code FactoryBean} (the
   * interface is loaded reflectively; absent = inert = not factory-shaped).
   */
  private static boolean isFactoryShaped(Object definition, Object factory)
      throws Exception {
    Class<?> factoryBeanInterface = tryLoad(FACTORY_BEAN_INTERFACE);
    if (factoryBeanInterface == null) {
      return false;
    }
    String definitionClass = text(invoke(definition, "getBeanClassName"));
    if (definitionClass == null) {
      return false;
    }
    Class<?> declared = tryLoad(definitionClass);
    return declared != null && factoryBeanInterface.isAssignableFrom(declared);
  }

  /**
   * PLAN-269 CR3: a factory-shaped bean's candidates row. Emits ONLY what
   * the surface proves: the product identity from {@code getType}, the
   * product's singleton semantics from the factory instance's
   * {@code isSingleton()}, and the product's active state either from the
   * factory's absence (an honest negative) or from provable creation
   * (eager SmartFactoryBean, or an inbound recorded edge). Anything else
   * abstains — never a fabricated flag, never an instantiation probe.
   */
  private static String factoryProductRow(Object factory, String name, Object definition,
      Class<?> productType, Class<?> rowIdentity, Class<?> repositoryMarker,
      Set<String> packages, Set<String> inboundEdges) throws Exception {
    if (isGeneratedName(productType.getName())
        || !insideAppPackages(productType.getName(), packages)) {
      return null;
    }
    // CodeRabbit round-13: the EMITTED identity is gated too — a
    // vendor-declared FactoryBean return type is outside the app packages
    // even when the runtime product is inside.
    if (rowIdentity != productType
        && (isGeneratedName(rowIdentity.getName())
            || !insideAppPackages(rowIdentity.getName(), packages))) {
      return null;
    }
    Object factoryInstance = invoke(factory, "getSingleton", name);
    boolean active;
    if (factoryInstance == null) {
      // The factory was never created, so neither was the product — but
      // the product's SCOPE is also unobservable (isSingleton() is a
      // factory-instance method), and a possibly-prototype product must
      // not get a synthesized negative row (CodeRabbit re-review
      // follow-up; same doctrine as the non-singleton abstention).
      return null;
    } else {
      Class<?> factoryIface = tryLoad(FACTORY_BEAN_INTERFACE);
      Boolean productSingleton = reflectivelyInvokeBoolean(factoryInstance,
          "isSingleton", factoryIface);
      if (productSingleton == null || !productSingleton.booleanValue()) {
        // Unreadable or non-singleton product semantics: the existing
        // non-singleton abstention (a singleton-scoped factory definition
        // can produce non-singleton products).
        return null;
      }
      boolean eager = isEagerFactory(factoryInstance,
          mergedDefinition(factory, name, definition));
      active = eager || inboundEdges.contains(name);
      if (!active) {
        // A plain (non-eager) FactoryBean's product is created on demand
        // and cached out of sight: with no recorded inbound edge its
        // creation state is unobservable — abstain rather than synthesize.
        return null;
      }
      // PR-315 review (H29f): proven creation is not proof of a NON-NULL
      // product — Spring caches a NullBean sentinel when the factory
      // returned null while getType keeps returning the advertised type.
      // Under proven creation the cached product is observable without
      // re-creation (getBean is a cache read); a null product or the
      // sentinel abstains, and unreadable evidence abstains too.
      if (!provenNonNullProduct(factory, name)) {
        return null;
      }
    }
    // CodeRabbit round-12: the row carries rowIdentity — the type the
    // ADAPTER's source candidate records — so the join fires. For a
    // definition-FactoryBean (Spring Data) that is the product type
    // (getType resolves the repository interface); for a FactoryBean
    // returned by a @Bean method it is the DECLARED return type.
    return candidateRow(factory, name, rowIdentity, rowIdentity, definition,
        repositoryMarker, packages, active);
  }

  /**
   * Spring 5.3's preInstantiateSingletons eagerly creates a factory's
   * product only for eager {@code SmartFactoryBean}s; plain FactoryBean
   * products are on demand. Reflection-only: absent interface = plain.
   * A LAZY definition is never eagerly pre-instantiated (CodeRabbit
   * round-10 probe: a lazy SmartFactoryBean reporting isEagerInit()==true
   * still had its product created zero times after refresh), so the
   * eager flag counts only for non-lazy definitions.
   */
  private static boolean isEagerFactory(Object factoryInstance,
      Object definition) {
    try {
      Class<?> smart = tryLoad(SMART_FACTORY_BEAN_INTERFACE);
      if (smart == null || !smart.isInstance(factoryInstance)) {
        return false;
      }
      if (definition != null
          && ((Boolean) invoke(definition, "isLazyInit")).booleanValue()) {
        return false;
      }
      Boolean eager = reflectivelyInvokeBoolean(factoryInstance, "isEagerInit",
          smart);
      return eager != null && eager.booleanValue();
    } catch (Throwable t) {
      return false;
    }
  }

  /**
   * Invokes a no-arg boolean method reflectively, resolving it on the
   * PUBLIC INTERFACE when given (CodeRabbit round-16: a package-private
   * factory implementation is invoked through its public FactoryBean
   * interface — concrete-class invocation throws IllegalAccessException);
   * null when unreadable.
   */
  private static Boolean reflectivelyInvokeBoolean(Object target, String method,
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
    } catch (Throwable t) {
      return null;
    }
  }

  /**
   * The declared factory-method return type as the producer identity
   * (raw), falling back to the runtime product class when the declared
   * return is raw, a type variable, or unreadable; null for AMBIGUOUS
   * overloads (the caller abstains).
   */
  private static Class<?> producerIdentityType(Object factory, Object definition,
      Class<?> runtimeProductType) throws Exception {
    Type returnType = factoryMethodGenericReturnType(factory, definition);
    if (returnType == AMBIGUOUS_FACTORY_RETURN) {
      return null;
    }
    Class<?> declaredIdentity = null;
    if (returnType instanceof ParameterizedType) {
      declaredIdentity = (Class<?>) ((ParameterizedType) returnType).getRawType();
    } else if (returnType instanceof Class) {
      declaredIdentity = (Class<?>) returnType;
    }
    if (declaredIdentity != null && !isGeneratedName(declaredIdentity.getName())) {
      return declaredIdentity;
    }
    return runtimeProductType;
  }

  /** One candidates row, or null when the identity is ambiguous (abstain). */
  private static String candidateRow(Object factory, String name, Class<?> type,
      Class<?> productType, Object definition, Class<?> repositoryMarker,
      Set<String> packages, boolean active) throws Exception {
    String factoryMethod = text(invoke(definition, "getFactoryMethodName"));
    String factoryBean = text(invoke(definition, "getFactoryBeanName"));
    // CodeRabbit round-6/9: productType is the RESOLVED producer identity
    // (the declared return type for factory rows — the caller gated on
    // it; the runtime product class stays the member-discovery target).
    Class<?> identityType = productType;
    String candidateType;
    String kind;
    if (identityType.isInterface()) {
      // getType already resolves a repository bean to its interface
      // (the H16b fallback leg); the marker decides the kind.
      candidateType = normalize(identityType.getName());
      kind = repositoryMarker != null && repositoryMarker.isAssignableFrom(identityType)
          ? "repository" : "component";
    } else if (factoryMethod != null) {
      // CodeRabbit round-7: a PRODUCER row's identity is the declared
      // return type, preserved as-is — a concrete repository return
      // (@Bean JpaAccountRepository) must not be rewritten to its
      // repository interface, which would break the source producer
      // join; the interface selection below stays for component-scanned
      // beans (PLAN-258 F5).
      candidateType = normalize(identityType.getName());
      kind = "component";
    } else {
      // CR2: factory-method rows carry the product identity; ordinary
      // rows carry the recovered source identity.
      List<Class<?>> appInterfaces = new ArrayList<>();
      collectAppInterfaces(identityType, packages, appInterfaces);
      if (repositoryMarker != null) {
        List<Class<?>> repoInterfaces = new ArrayList<>();
        for (Class<?> iface : appInterfaces) {
          if (repositoryMarker.isAssignableFrom(iface)) {
            repoInterfaces.add(iface);
          }
        }
        if (repoInterfaces.size() == 1) {
          candidateType = normalize(repoInterfaces.get(0).getName());
          kind = "repository";
        } else if (repoInterfaces.isEmpty()) {
          candidateType = normalize(identityType.getName());
          kind = "component";
        } else {
          // More than one app-package Repository interface: which one is
          // the repository contract is a guess — abstain (PLAN-258 F5).
          return null;
        }
      } else {
        if (appInterfaces.size() > 1) {
          // Gate unavailable and the type carries more than one app-package
          // interface — abstain rather than guess (H21).
          return null;
        }
        candidateType = normalize(identityType.getName());
        kind = "component";
      }
    }
    if (factoryMethod != null) {
      kind = "producer";
    }
    StringBuilder row = new StringBuilder();
    row.append("  {\"id\": ").append(jsonString(name));
    row.append(", \"candidateType\": ").append(jsonString(candidateType));
    row.append(", \"kind\": ").append(jsonString(kind));
    if (factoryMethod != null) {
      String declaringType = resolveDeclaringType(factory, definition, factoryBean);
      if (declaringType != null) {
        row.append(", \"declaringType\": ").append(jsonString(declaringType));
      }
      row.append(", \"producerMethod\": ").append(jsonString(factoryMethod));
    }
    boolean primary = (Boolean) invoke(definition, "isPrimary");
    row.append(", \"active\": ").append(active);
    row.append(", \"primary\": ").append(primary);
    row.append("}");
    return row.toString();
  }

  /**
   * PLAN-269 CR2/CR4: the producer row's declaring type. For an instance
   * factory bean, {@code getType(factoryBean)} returns the CGLIB-enhanced
   * configuration class — walk to the first non-generated ancestor; the
   * walk reaching {@code java.lang.Object} (no source ancestor) omits the
   * field rather than serializing a generated name. For a static factory
   * (factoryBeanName null) the definition's bean class IS the
   * configuration class — recovered for free (round-4 INFO 9).
   */
  private static String resolveDeclaringType(Object factory, Object definition,
      String factoryBean) throws Exception {
    Class<?> declaring = null;
    if (factoryBean != null) {
      declaring = (Class<?>) invoke(factory, "getType", factoryBean, Boolean.FALSE);
      declaring = sourceClass(declaring);
    } else {
      String definitionClass = text(invoke(definition, "getBeanClassName"));
      if (definitionClass != null) {
        declaring = tryLoad(definitionClass);
        if (declaring != null && isGeneratedName(declaring.getName())) {
          declaring = sourceClass(declaring);
        }
      }
    }
    if (declaring == null || isGeneratedName(declaring.getName())) {
      return null;
    }
    return normalize(declaring.getName());
  }

  /**
   * Walks up from a CGLIB-enhanced class to the first non-generated
   * ancestor; null when none exists (the chain ends at Object).
   */
  private static Class<?> sourceClass(Class<?> enhanced) {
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
   * Generated binary names: Spring's CGLIB enhancer markers (5.3 and 6)
   * and JDK dynamic proxies (com.sun.proxy.$ProxyNN and the JDK-17+
   * jdk.proxyN.$ProxyNN). A user class legally named {@code A$$B} and a
   * nested {@code Outer$Inner} never match (the markers require the full
   * token; proxies require the {@code .$Proxy} segment). A user class
   * literally named {@code $ProxyN} in a package DOES match the proxy
   * pattern — a safe-direction over-match (abstention, documented
   * residual in PLAN-269/RESOLUTION-269).
   */
  private static boolean isGeneratedName(String binaryName) {
    return binaryName.contains("$$EnhancerBySpringCGLIB$$")
        || binaryName.contains("$$SpringCGLIB$$")
        || binaryName.contains(".$Proxy");
  }

  /** Emits one binding row per observed, injection-point-attributable edge. */
  private static void collectBindings(Object factory, String ownerName, Class<?> ownerType,
      Object definition, List<String> bindings, boolean factoryProduced) throws Exception {
    Class<?> autowired = tryLoad(AUTOWIRED_ANNOTATION);
    if (autowired == null) {
      return;
    }
    // CodeRabbit round-19: the merged definition (parent values survive).
    Object mergedDefinition = mergedDefinition(factory, ownerName, definition);
    List<Class<?>> qualifierAnnotations = new ArrayList<>();
    for (String fqn : QUALIFIER_ANNOTATIONS) {
      Class<?> qualifier = tryLoad(fqn);
      if (qualifier != null) {
        qualifierAnnotations.add(qualifier);
      }
    }
    Class<?> valueAnnotation = tryLoad(VALUE_ANNOTATION);
    Class<?> lazyAnnotation = tryLoad(LAZY_ANNOTATION);
    String owner = normalize(ownerType.getName());
    String[] dependencies = (String[]) invoke(factory, "getDependenciesForBean", ownerName);
    Set<String> dependencySet = new LinkedHashSet<>(Arrays.asList(dependencies));

    // Gather the owner's injection points first: Rule B abstains a type
    // requested by more than one member (a singleton edge cannot say
    // which member received it), and Rule D abstains qualifier-annotated
    // members/parameters (rows carry no qualifier fields, so filtered
    // selection cannot be verified — abstention is the only honest
    // direction).
    List<Object[]> points = new ArrayList<>();
    // Rule A: a factory-product constructor was invoked by the factory
    // method, never Spring-autowired — abstain the whole constructor.
    if (!factoryProduced) {
      // CodeRabbit round-15: Spring treats EVERY @Autowired constructor as
      // a candidate (whatever its visibility) and picks the most-satisfiable
      // one — with more than one, the selection is unidentifiable through
      // the erased surface. Abstain the whole constructor path; fields and
      // methods keep scanning.
      int autowiredConstructorCount = 0;
      for (Constructor<?> candidate : ownerType.getDeclaredConstructors()) {
        if (candidate.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
            (Class<?>) autowired)) {
          autowiredConstructorCount++;
        }
      }
      Constructor<?> chosen = autowiredConstructorCount > 1
          ? null : chooseConstructor(ownerType, autowired);
      // CodeRabbit round-18/19: explicitly CONFIGURED constructor argument
      // values are used by Spring BEFORE autowiring (ConstructorResolver.
      // createArgumentArray) — the constructor ran with the configured
      // values, so none of its parameters are Spring-selected. Abstain the
      // whole constructor when any argument value is configured (on the
      // MERGED definition — parent values survive the merge); fields and
      // methods keep scanning.
      if (chosen != null && hasConstructorArgumentValues(mergedDefinition)) {
        chosen = null;
      }
      // H42: a non-static inner class with a generic-signature constructor
      // has MORE raw parameters than generic ones (the implicit outer
      // instance is omitted from the generic array) — skip the
      // constructor points rather than crash on the mismatched arrays.
      if (chosen != null
          && chosen.getParameterTypes().length
              == chosen.getGenericParameterTypes().length) {
        // Rule F v2 (CodeRabbit round-12/13): when the class has ANY
        // no-arg constructor (Spring can fall back to a non-public one —
        // probed) AND the chosen constructor is the @Autowired one, the
        // constructor that ran is UNIDENTIFIABLE through the observable
        // surface — erased type-match-plus-edge is not proof (a raw match
        // can pass while the generic resolution fails, and edges can
        // exist without the constructor running). The whole constructor
        // abstains; the single-unambiguous-constructor path is untouched,
        // and fields and methods keep scanning. A required=true
        // constructor never falls back (probed — Spring fails the boot),
        // so counting its sibling no-arg over-abstains a provable binding:
        // the declared residual, the safe direction.
        boolean ambiguousConstructor = false;
        if (chosen.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
            (Class<?>) autowired)) {
          for (Constructor<?> candidate : ownerType.getDeclaredConstructors()) {
            // CodeRabbit round-13: Spring can fall back to a NON-PUBLIC
            // no-arg constructor — any no-arg alternative makes the
            // selection unidentifiable.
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
    // (inherited-superclass points are a declared abstention, H18).
    // Static fields are skipped: Spring 5.3.31 skips static @Autowired
    // members (CR5).
    for (Field field : ownerType.getDeclaredFields()) {
      if (Modifier.isStatic(field.getModifiers())) {
        continue;
      }
      if (field.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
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
    // Setter injection: one-parameter @Autowired methods (static skipped,
    // CR5; parameter qualifiers checked, Rule D).
    for (Method method : ownerType.getDeclaredMethods()) {
      if (Modifier.isStatic(method.getModifiers())
          || method.isBridge()
          || method.isSynthetic()
          || method.getParameterTypes().length != 1) {
        continue;
      }
      if (method.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
        if (hasQualifier(method.getAnnotations(), qualifierAnnotations)
            || hasQualifier(method.getParameterAnnotations()[0], qualifierAnnotations)
            || hasValue(method.getAnnotations(), valueAnnotation)
            || hasValue(method.getParameterAnnotations()[0], valueAnnotation)
            || hasLazy(method.getAnnotations(), lazyAnnotation)
            || hasLazy(method.getParameterAnnotations()[0], lazyAnnotation)) {
          continue;
        }
        // CodeRabbit round-18/19: an EXPLICIT property value overrides
        // annotation-driven setter injection (Spring's property population
        // supplies the configured object) — abstain the point. The check
        // reads the MERGED definition: a parent-configured value survives
        // the merge into the effective definition Spring uses.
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
          count == null ? Integer.valueOf(1) : Integer.valueOf(count.intValue() + 1));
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
   * constructor. A non-public {@code @Autowired} candidate abstains —
   * it IS Spring's selection, so substituting a public overload would
   * attribute a constructor that never ran (PR-315 review). Non-public
   * constructors without the marker are a declared abstention.
   */
  private static Constructor<?> chooseConstructor(Class<?> ownerType, Class<?> autowired) {
    Constructor<?>[] constructors = ownerType.getDeclaredConstructors();
    Constructor<?> annotated = null;
    for (Constructor<?> constructor : constructors) {
      if (constructor.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
        if (annotated != null) {
          // More than one @Autowired candidate: unidentifiable — the
          // caller (H74) abstains the whole path; abstain here too.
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
    if (publicOnes.size() == 1) {
      return publicOnes.get(0);
    }
    return null;
  }

  /**
   * Rule D detection: any qualifier annotation present directly, or ONE
   * meta-annotation level deep (a custom @JdbcRepo meta-annotated with
   * @Qualifier filters Spring's resolution exactly like a direct
   * @Qualifier).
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
                (Class<? extends java.lang.annotation.Annotation>) (Class<?>) qualifier)) {
          return true;
        }
      }
    }
    return false;
  }

  /** True when the point carries @Lazy — directly or through a composed
   *  annotation (CodeRabbit round-24) — with cycle protection. */
  private static boolean hasLazy(Annotation[] annotations, Class<?> lazyAnnotation) {
    if (annotations == null || lazyAnnotation == null) {
      return false;
    }
    for (Annotation annotation : annotations) {
      if (lazyAnnotation.isInstance(annotation)
          || carriesMetaAnnotation(annotation.annotationType(), lazyAnnotation,
              new LinkedHashSet<String>())) {
        return true;
      }
    }
    return false;
  }

  /** Walks the meta-annotation graph with cycle protection (round-24). */
  private static boolean carriesMetaAnnotation(Class<? extends Annotation> type,
      Class<?> target, Set<String> visited) {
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
   * True when the point carries a @Value suggestion (never a bean binding),
   * DIRECTLY or through any depth of composed annotations
   * (CodeRabbit round-18: a runtime-retained @NullRepo meta-annotated with
   * @Value is resolved by Spring before bean selection), with cycle
   * protection over the visited annotation types.
   */
  private static boolean hasValue(Annotation[] annotations, Class<?> valueAnnotation) {
    if (annotations == null || valueAnnotation == null) {
      return false;
    }
    for (Annotation annotation : annotations) {
      if (valueAnnotation.isInstance(annotation)
          || carriesValueMetaAnnotation(annotation.annotationType(), valueAnnotation,
              new LinkedHashSet<String>())) {
        return true;
      }
    }
    return false;
  }

  /** Walks the meta-annotation graph with cycle protection. */
  private static boolean carriesValueMetaAnnotation(Class<? extends Annotation> type,
      Class<?> valueAnnotation, Set<String> visited) {
    if (type == null || !visited.add(type.getName())) {
      return false;
    }
    for (Annotation meta : type.getAnnotations()) {
      if (valueAnnotation.isInstance(meta)) {
        return true;
      }
      if (carriesValueMetaAnnotation(meta.annotationType(), valueAnnotation, visited)) {
        return true;
      }
    }
    return false;
  }

  // ---------------------------------------------------------------------
  // Rule E: generics-as-qualifiers verification. Spring 5.3 resolves
  // injection points against the FULL parameterized type: generic
  // arguments act as autowiring qualifiers, matched INVARIANTLY for
  // concrete arguments, with wildcard bounds enforced (on the injection
  // point), type variables substituted through nested arguments, and a
  // factory-method bean's generic identity read from its DECLARED return
  // type. The erased type-match cannot see any of this, so the declared
  // generic arguments are verified before a binding is attributed, and
  // any shape whose compatibility cannot be ESTABLISHED (raw
  // instantiations, unresolved type variables, mixed forms) abstains —
  // the conservative rule. Note the capture rule is deliberately
  // stricter than Spring's autowiring in one place: the autowiring path
  // may still inject a raw/unresolved bean where isTypeMatch rejects
  // (CodeRabbit round-6 probes), and capture abstains rather than guess
  // which behavior applies.
  // ---------------------------------------------------------------------

  /**
   * True when the bound bean's generic instantiation of the declared
   * parameterized type is compatible with the declared arguments.
   */
  private static boolean genericQualifiersCompatible(Object factory, String bound,
      Object definition, ParameterizedType declared) throws Exception {
    // A factory-method bean's declared return type is authoritative for
    // the generic identity (CodeRabbit round-3 finding 6): the runtime
    // class of `@Bean Repo<Order> orderRepo()` leaves `T` unresolved
    // while the declared return type carries `Order`.
    Type returnType = factoryMethodGenericReturnType(factory, definition);
    if (returnType == AMBIGUOUS_FACTORY_RETURN) {
      return false;
    }
    if (returnType instanceof ParameterizedType) {
      ParameterizedType returnParameterized = (ParameterizedType) returnType;
      Class<?> declaredRaw = (Class<?>) declared.getRawType();
      Class<?> returnRaw = (Class<?>) returnParameterized.getRawType();
      if (returnRaw == declaredRaw) {
        Type[] beanArguments = returnParameterized.getActualTypeArguments();
        Type[] declaredArguments = declared.getActualTypeArguments();
        if (beanArguments.length != declaredArguments.length) {
          return true;
        }
        Map<TypeVariable<?>, Type> empty = new LinkedHashMap<>();
        for (int i = 0; i < beanArguments.length; i++) {
          if (!argumentCompatible(declaredArguments[i], beanArguments[i], empty)) {
            return false;
          }
        }
        return true;
      }
      if (declaredRaw.isAssignableFrom(returnRaw)) {
        // The declared return type realizes the declared raw through its
        // own hierarchy (CodeRabbit round-5: `Narrow<Order>` with
        // `Narrow<T> extends Repo<T>` resolves as `Repo<Order>`) — seed
        // the resolution with the return type's arguments and compare.
        Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>();
        TypeVariable<?>[] variables = returnRaw.getTypeParameters();
        Type[] returnArguments = returnParameterized.getActualTypeArguments();
        for (int i = 0; i < variables.length && i < returnArguments.length; i++) {
          seed.put(variables[i], returnArguments[i]);
        }
        Object[] resolution = genericArgumentsOf(declaredRaw, returnRaw, seed);
        if (resolution == null) {
          // Raw or unresolvable instantiation: capture cannot ESTABLISH
          // generic compatibility — abstain, the conservative rule.
          return false;
        }
        return compareResolvedArguments(declared, resolution);
      }
      // An unrelated declared return type carries no generic identity —
      // fall through to the runtime class, which will reject or resolve.
    }
    Class<?> boundType = (Class<?>) invoke(factory, "getType", bound, Boolean.FALSE);
    if (boundType == null) {
      // Unreadable without initialization: abstain.
      return false;
    }
    Object[] resolution = genericArgumentsOf(
        (Class<?>) declared.getRawType(), boundType, null);
    if (resolution == null) {
      // Raw or unresolvable instantiation: capture cannot ESTABLISH
      // generic compatibility (CodeRabbit round-6: isTypeMatch rejects
      // it while the autowiring path may still inject it — the two
      // disagree) — abstain, the conservative rule.
      return false;
    }
    return compareResolvedArguments(declared, resolution);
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
      return true;
    }
    for (int i = 0; i < beanArguments.length; i++) {
      if (!argumentCompatible(declaredArguments[i], beanArguments[i], substitution)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The declared generic return type of the bound bean's factory method,
   * reflected off the user configuration class (the CGLIB-enhanced
   * subclass is walked to the source class first — its declared methods
   * may lose generic information, CodeRabbit round-5); null when
   * unavailable. Factory methods WITH parameters are resolved; ALL
   * name-matching overloads — including concrete-class returns — must
   * agree on their return type or the shape is AMBIGUOUS (which method
   * produced the bean is not observable; abstention, the safe
   * direction). An unreadable signature (e.g. a type referenced only in
   * another overload's generic signature being absent from the runtime
   * classpath, throwing TypeNotPresentException) is also treated as
   * ambiguous rather than aborting the whole capture.
   */
  private static Type factoryMethodGenericReturnType(Object factory, Object definition)
      throws Exception {
    String factoryMethod = text(invoke(definition, "getFactoryMethodName"));
    if (factoryMethod == null) {
      return null;
    }
    Class<?> declaringClass = null;
    String factoryBean = text(invoke(definition, "getFactoryBeanName"));
    if (factoryBean != null) {
      declaringClass = (Class<?>) invoke(factory, "getType", factoryBean, Boolean.FALSE);
      declaringClass = sourceClass(declaringClass);
    } else {
      String definitionClass = text(invoke(definition, "getBeanClassName"));
      if (definitionClass != null) {
        declaringClass = tryLoad(definitionClass);
      }
    }
    if (declaringClass == null) {
      return null;
    }
    try {
      // CodeRabbit round-16: the producing method may be INHERITED from a
      // base class or declared as an interface DEFAULT method — getMethods()
      // covers both (public inherited). Declared methods are scanned first
      // so package-private producers keep working.
      Type agreed = null;
      java.util.List<Method> candidates = new ArrayList<>();
      for (Method method : declaringClass.getDeclaredMethods()) {
        if (method.getName().equals(factoryMethod)) {
          candidates.add(method);
        }
      }
      if (candidates.isEmpty()) {
        for (Method method : declaringClass.getMethods()) {
          if (method.getName().equals(factoryMethod)
              && method.getDeclaringClass() != Object.class) {
            candidates.add(method);
          }
        }
      }
      // No declaration found anywhere (the test lane's synthetic producer
      // registrations often do not model the config class's method): the
      // runtime product class remains the fallback identity, exactly as
      // before — the round-16 fix is the HIERARCHICAL search that finds
      // inherited and default declarations when they DO exist.
      if (candidates.isEmpty()) {
        return null;
      }
      for (Method method : candidates) {
        Type returnType;
        try {
          returnType = method.getGenericReturnType();
        } catch (Throwable unreadable) {
          // A signature referencing an absent class: exclude nothing —
          // this overload might be the producer.
          return AMBIGUOUS_FACTORY_RETURN;
        }
        if (returnType == null) {
          continue;
        }
        if (agreed == null) {
          agreed = returnType;
        } else if (!agreed.equals(returnType)) {
          // Ambiguous overloads: which method produced the bean is not
          // observable — abstain rather than guess.
          return AMBIGUOUS_FACTORY_RETURN;
        }
      }
      return agreed;
    } catch (Throwable unreadableHierarchy) {
      return AMBIGUOUS_FACTORY_RETURN;
    }
  }

  /** Marker: overloaded factory methods with disagreeing return types. */
  private static final Type AMBIGUOUS_FACTORY_RETURN = new Type() {
    @Override
    public String toString() {
      return "<ambiguous factory return type>";
    }
  };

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
    Set<String> seen = new LinkedHashSet<>();
    while (!frontier.isEmpty()) {
      Object[] entry = frontier.remove(frontier.size() - 1);
      Class<?> current = (Class<?>) entry[0];
      @SuppressWarnings("unchecked")
      Map<TypeVariable<?>, Type> substitution =
          (Map<TypeVariable<?>, Type>) entry[1];
      if (current == null || !seen.add(current.getName())) {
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
            // time (nested type variables included — finding 5).
            Type[] actualArguments = parameterized.getActualTypeArguments();
            Map<TypeVariable<?>, Type> nested = new LinkedHashMap<>(substitution);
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
   * parameterized member; the erasure-era "unresolved matches" reading
   * was disproved by the probe).
   */
  private static boolean argumentCompatible(Type declared, Type bean,
      Map<TypeVariable<?>, Type> substitution) {
    Type resolvedBean = resolveThrough(bean, substitution);
    if (declared instanceof WildcardType) {
      if (isUnresolved(resolvedBean)) {
        return false;
      }
      return wildcardAccepts((WildcardType) declared, resolvedBean, substitution);
    }
    if (resolvedBean instanceof WildcardType) {
      // CodeRabbit round-6 (probed): a CANDIDATE wildcard does not prove
      // a concrete binding — a Repo<? extends User> factory return left
      // the Repo<User> field unset even though the bound admits User.
      // Wildcards are honored on the INJECTION point only.
      return false;
    }
    if (declared instanceof GenericArrayType
        && resolvedBean instanceof GenericArrayType) {
      return argumentCompatible(
          ((GenericArrayType) declared).getGenericComponentType(),
          ((GenericArrayType) resolvedBean).getGenericComponentType(), substitution);
    }
    // Mixed array forms (CodeRabbit round-10): a generic-array declared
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
      // (CodeRabbit round-12: Spring compares nested arguments
      // invariantly — an assignable-but-unequal subclass like OrderList
      // under List<User> is a mismatch; the raw List component control
      // still matches exactly).
      Class<?> declaredRaw = (Class<?>) ((ParameterizedType) declared).getRawType();
      return declaredRaw.equals(resolvedBean);
    }
    if (declared instanceof Class && resolvedBean instanceof ParameterizedType) {
      // A concrete declared argument against a parameterized bean argument
      // is a known mismatch (probed: Repo<String> rejects Repo<List<User>>
      // in both directions).
      return false;
    }
    if (isUnresolved(declared) || isUnresolved(resolvedBean)) {
      // A raw/type-variable/generic-array instantiation cannot be
      // ESTABLISHED as compatible (CodeRabbit round-6 probes: Spring's
      // isTypeMatch rejects it, while the autowiring path may still
      // inject it — the two disagree). The capture abstains — the
      // conservative rule, the safe direction. (Array PAIRS were already
      // compared structurally above.)
      return false;
    }
    if (declared instanceof Class && resolvedBean instanceof Class) {
      Class<?> declaredClass = (Class<?>) declared;
      Class<?> beanClass = (Class<?>) resolvedBean;
      if (declaredClass.isArray() && beanClass.isArray()) {
        return arrayComponentsCompatible(declaredClass, beanClass);
      }
      // Invariant: Spring does not inject a Repo<Child> bean into a
      // Repo<Parent> member (CodeRabbit round-3 finding 3).
      return declaredClass.equals(beanClass);
    }
    if (declared instanceof ParameterizedType && resolvedBean instanceof ParameterizedType) {
      ParameterizedType declaredParameterized = (ParameterizedType) declared;
      ParameterizedType beanParameterized = (ParameterizedType) resolvedBean;
      Class<?> declaredRaw = (Class<?>) declaredParameterized.getRawType();
      Class<?> beanRaw = (Class<?>) beanParameterized.getRawType();
      if (declaredRaw.equals(beanRaw)) {
        Type[] declaredArguments = declaredParameterized.getActualTypeArguments();
        Type[] beanArguments = beanParameterized.getActualTypeArguments();
        if (declaredArguments.length != beanArguments.length) {
          return true;
        }
        for (int i = 0; i < declaredArguments.length; i++) {
          if (!argumentCompatible(declaredArguments[i], beanArguments[i], substitution)) {
            return false;
          }
        }
        return true;
      }
      // Different nested raw types: probed against Spring 5.3.31 —
      // generics-as-qualifiers matching is EXACT (Repo<ArrayList<User>>
      // does not satisfy Repo<List<User>>).
      return false;
    }
    // Resolved-but-different argument forms (e.g. a Class against a
    // ParameterizedType): a known mismatch — reject (CodeRabbit
    // round-5, probed: Repo<String> does not satisfy Repo<List<User>>).
    return false;
  }

  /**
   * Class arrays are covariant in Java and Spring honors that (probed:
   * a Repo&lt;Integer[]&gt; bean is injected into a Repo&lt;Number[]&gt;
   * member; Repo&lt;String[]&gt; is rejected) — compare component types
   * with assignability, recursing through nested arrays.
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
   * through the BOUND's hierarchy (rounds 10-11, with positive and
   * negative cells for both bounds: H62a-d, H64a-e).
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
          Type[] lowerArguments = lowerParameterized.getActualTypeArguments();
          Type[] otherArguments = otherParameterized.getActualTypeArguments();
          if (lowerArguments.length != otherArguments.length) {
            return true;
          }
          // CodeRabbit round-24: the candidate argument must ACCEPT the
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
          // CodeRabbit round-11: the candidate's argument is a SUPERTYPE
          // instantiation of the bound (Collection<User> under
          // ? super List<User> — List<User> is assignable to it). Resolve
          // the BOUND's instantiation of the other's raw through the
          // bound's own hierarchy, SEEDED with the bound's own arguments
          // (the mirror of the H62a upper-bound fix, direction flipped:
          // this BFS walks the BOUND's hierarchy, so a raw/unresolvable
          // resolution REJECTS — probed: a raw Collection supertype on
          // the declared side is a Spring-side mismatch, the false-
          // binding direction).
          Class<?> lowerRaw = (Class<?>) lowerParameterized.getRawType();
          Class<?> otherRaw = (Class<?>) otherParameterized.getRawType();
          if (!otherRaw.isAssignableFrom(lowerRaw)) {
            return false;
          }
          Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>(substitution);
          TypeVariable<?>[] variables = lowerRaw.getTypeParameters();
          Type[] lowerArguments = lowerParameterized.getActualTypeArguments();
          for (int i = 0; i < variables.length && i < lowerArguments.length; i++) {
            seed.put(variables[i], lowerArguments[i]);
          }
          Object[] resolution = genericArgumentsOf(otherRaw, lowerRaw, seed);
          if (resolution == null) {
            // The bound's hierarchy realizes the supertype RAW — a
            // Spring-side mismatch (the plan-review round-1 probe), and
            // accepting it would fabricate a binding.
            return false;
          }
          return compareResolvedArguments(otherParameterized, resolution);
        }
      } else if (lower instanceof ParameterizedType && other instanceof Class) {
        // CodeRabbit round-12: the Class argument must ACCEPT the lower
        // bound — its raw type must be assignable FROM the bound's raw
        // (String rejects ? super List<User>; Object stays eligible).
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
   * (CodeRabbit round-24): for the outer ? super List<Integer>, the
   * candidate List<Integer> does NOT satisfy ? super List<? extends Number>
   * when the inner ? extends Number's upper bound (Number) does not
   * accept Integer via the LOWER-BOUND direction. Verify the candidate's
   * argument is a supertype-instantiation of the bound's argument.
   */
  private static boolean lowerArgumentAccepts(Type boundArgument,
      Type candidateArgument, Map<TypeVariable<?>, Type> substitution) {
    Type resolvedCandidate = resolveThrough(candidateArgument, substitution);
    if (isUnresolved(boundArgument) || isUnresolved(resolvedCandidate)) {
      return false;
    }
    if (boundArgument instanceof WildcardType) {
      // A wildcard in the bound's argument position under ? super: the
      // candidate must satisfy the wildcard's direction relative to the
      // outer lower bound. Conservative: only accept when the candidate
      // equals the bound's argument or satisfies both wildcard bounds in
      // the ? super direction (the candidate must be a SUPERTYPE of the
      // lower bound's inner type).
      if (resolvedCandidate instanceof WildcardType) {
        WildcardType boundWildcard = (WildcardType) boundArgument;
        WildcardType candidateWildcard = (WildcardType) resolvedCandidate;
        // ? super List<? extends Number> accepts ? super List<Integer>:
        // the candidate's lower bound must accept the bound's lower bound.
        for (Type boundLower : boundWildcard.getLowerBounds()) {
          if (boundLower instanceof Class && resolvedCandidate instanceof WildcardType) {
            for (Type candidateLower : candidateWildcard.getLowerBounds()) {
              if (candidateLower instanceof Class
                  && !((Class<?>) candidateLower)
                      .isAssignableFrom((Class<?>) boundLower)) {
                return false;
              }
            }
          }
        }
        return true;
      }
      return false;
    }
    if (boundArgument instanceof Class && resolvedCandidate instanceof Class) {
      // CodeRabbit round-25: concrete type arguments are INVARIANT inside
      // a lower bound — Repo<List<Number>> does NOT satisfy
      // ? super List<Integer> (their inner arguments differ). Only
      // EXACT equality accepts (the assignability direction was wrong).
      return ((Class<?>) boundArgument).equals(resolvedCandidate);
    }
    if (boundArgument instanceof ParameterizedType) {
      // PR-315 review (H64f): apply the retained substitutions INSIDE
      // concrete lower-bound arguments before the invariant comparison —
      // the candidate's nested argument can still carry unresolved type
      // variables (Base<T> implements Repo<List<List<T>>> with T -> String
      // retained), and comparing it un-substituted rejects a valid
      // binding. Concrete arguments remain invariant: a substituted
      // argument that still differs rejects (H64g).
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
   * INSIDE it (PR-315 review, H64f): type variables resolve through the
   * substitution, parameterized/wildcard/generic-array arguments rebuild
   * recursively; anything else returns unchanged.
   */
  private static Type substituteNested(Type type,
      Map<TypeVariable<?>, Type> substitution) {
    if (substitution == null) {
      return type;
    }
    if (type instanceof TypeVariable) {
      return resolveThrough(type, substitution);
    }
    if (type instanceof ParameterizedType) {
      ParameterizedType parameterized = (ParameterizedType) type;
      Type[] arguments = parameterized.getActualTypeArguments();
      Type[] substituted = new Type[arguments.length];
      boolean changed = false;
      for (int i = 0; i < arguments.length; i++) {
        substituted[i] = substituteNested(arguments[i], substitution);
        changed |= substituted[i] != arguments[i];
      }
      if (!changed) {
        return type;
      }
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
          return parameterized.getOwnerType();
        }

        @Override
        public boolean equals(Object other) {
          if (!(other instanceof ParameterizedType)) {
            return false;
          }
          ParameterizedType compared = (ParameterizedType) other;
          return getRawType().equals(compared.getRawType())
              && java.util.Objects.equals(getOwnerType(), compared.getOwnerType())
              && Arrays.equals(getActualTypeArguments(),
                  compared.getActualTypeArguments());
        }

        @Override
        public int hashCode() {
          return Arrays.hashCode(getActualTypeArguments())
              ^ getRawType().hashCode();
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
        substitutedUpper[i] = substituteNested(upper[i], substitution);
        changed |= substitutedUpper[i] != upper[i];
      }
      for (int i = 0; i < lower.length; i++) {
        substitutedLower[i] = substituteNested(lower[i], substitution);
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
      Type substitutedComponent = substituteNested(component, substitution);
      if (substitutedComponent == component) {
        return type;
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
      Type[] boundArguments = bound.getActualTypeArguments();
      Type[] otherArguments = other.getActualTypeArguments();
      if (boundArguments.length != otherArguments.length) {
        return true;
      }
      for (int i = 0; i < boundArguments.length; i++) {
        if (!argumentCompatible(boundArguments[i], otherArguments[i], substitution)) {
          return false;
        }
      }
      return true;
    }
    if (boundRaw.isAssignableFrom(otherRaw)) {
      // Seed the resolution with the INCOMING substitution FIRST (CodeRabbit
      // round-16: UserRepo extends Base<User> with Base<T> implements
      // Repo<ArrayList<T>> — the outer traversal already recorded T→User and
      // dropping it abstains a valid binding), then the OTHER type's own
      // arguments so its variables resolve through the hierarchy.
      Map<TypeVariable<?>, Type> seed = new LinkedHashMap<>(substitution);
      TypeVariable<?>[] variables = otherRaw.getTypeParameters();
      Type[] otherArguments = other.getActualTypeArguments();
      for (int i = 0; i < variables.length && i < otherArguments.length; i++) {
        seed.put(variables[i], otherArguments[i]);
      }
      Object[] resolution = genericArgumentsOf(boundRaw, otherRaw, seed);
      if (resolution == null) {
        return true;
      }
      return compareResolvedArguments(bound, resolution);
    }
    return false;
  }

  /** Chases type variables through the substitution map, with a cycle
   *  guard: a repeated variable (e.g. a seed mapping T→U→T) marks the
   *  shape unresolvable — the caller abstains rather than stall
   *  (CodeRabbit round-6). */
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

  /**
   * The F3 restriction: a binding row is emitted only when the parameter's
   * type-match set intersected with the owner's recorded dependency edges
   * is a singleton AND the bound bean is an instantiated singleton.
   * Anything else abstains (no row).
   */
  private static void emitBinding(Object factory, String ownerName, String owner,
      String member, Class<?> parameterType, Type declaredGenericType,
      Integer parameterIndex, Set<String> dependencySet,
      List<String> bindings) throws Exception {
    if (!isBindableShape(parameterType)) {
      return;
    }
    String[] typeMatches = (String[]) invoke(factory, "getBeanNamesForType",
        parameterType, Boolean.TRUE, Boolean.FALSE);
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
    // CR7: a registered singleton without a bean definition makes
    // getBeanDefinition throw (it does not return null); abstain the
    // binding rather than fail the whole capture.
    if (!((Boolean) invoke(factory, "containsBeanDefinition", bound))) {
      return;
    }
    // PR-315 review (H95b): producer and generic-target metadata read the
    // MERGED definition — a bound child inheriting a factory method is
    // factory-produced in this pass too; the raw definition (no factory
    // method) would misclassify it as an ordinary component.
    Object boundRawDefinition = invoke(factory, "getBeanDefinition", bound);
    Object definition = mergedDefinition(factory, bound, boundRawDefinition);
    if (definition == null) {
      definition = boundRawDefinition;
    }
    // Rule E (CodeRabbit re-reviews, CR6 follow-ups): Spring 5.3 uses
    // generic type arguments as autowiring qualifiers — resolved
    // INVARIANTLY, with wildcard bounds checked, type variables
    // substituted through nested arguments, and a factory-method bean's
    // generic identity read from its DECLARED return type (the runtime
    // class alone leaves `T` unresolved). The erased type-match cannot
    // see any of this; verify before attributing and abstain on a
    // mismatch. Any shape whose compatibility cannot be ESTABLISHED
    // (raw instantiations, unresolved type variables, mixed forms)
    // abstains — the conservative rule (H9 pins the abstention; the
    // matching controls H36b/H37b/H40b/H43b/H44b/H48b pin the
    // established-compatibility emissions).
    if (declaredGenericType instanceof ParameterizedType) {
      if (!genericQualifiersCompatible(factory, bound, definition,
          (ParameterizedType) declaredGenericType)) {
        return;
      }
    }
    // CodeRabbit round-20: a BARE type-variable member (T repo on
    // Service<T extends Repo>) resolves against the INSTANCE class in
    // Spring — a registered OrderRepo does not satisfy UserService's
    // UserRepo-bound T. The erased lookup cannot see the binding, so the
    // point abstains.
    if (declaredGenericType instanceof TypeVariable) {
      return;
    }
    // CodeRabbit round-13: an @Bean method returning a FactoryBean is the
    // SAME factory shape in the binding pass — the candidate pass's
    // classification applies here too (the definition's bean class is the
    // configuration class, so isFactoryShaped alone misses it).
    boolean beanFactoryProducer = false;
    String boundFactoryMethod = text(invoke(definition, "getFactoryMethodName"));
    if (!isFactoryShaped(definition, factory) && boundFactoryMethod == null) {
      // CodeRabbit round-17: a supplier-registered FactoryBean instance with
      // no factory-method name is the same factory shape.
      Class<?> fbi = tryLoad(FACTORY_BEAN_INTERFACE);
      if (fbi != null) {
        Object registeredInstance = invoke(factory, "getSingleton", bound);
        beanFactoryProducer = registeredInstance != null
            && fbi.isInstance(registeredInstance);
      }
    }
    if (!isFactoryShaped(definition, factory) && boundFactoryMethod != null) {
      Class<?> factoryBeanInterface = tryLoad(FACTORY_BEAN_INTERFACE);
      Type returnType = factoryMethodGenericReturnType(factory, definition);
      if (factoryBeanInterface != null && returnType instanceof ParameterizedType) {
        Class<?> raw = (Class<?>) ((ParameterizedType) returnType).getRawType();
        beanFactoryProducer = factoryBeanInterface.isAssignableFrom(raw);
      } else if (factoryBeanInterface != null && returnType instanceof Class) {
        beanFactoryProducer = factoryBeanInterface.isAssignableFrom((Class<?>) returnType);
      }
      if (!beanFactoryProducer && factoryBeanInterface != null) {
        // CodeRabbit round-15: the REGISTERED INSTANCE recognizes a factory
        // declared through a non-FactoryBean interface, without creating
        // the product.
        Object singletonInstance = invoke(factory, "getSingleton", bound);
        beanFactoryProducer = singletonInstance != null
            && factoryBeanInterface.isInstance(singletonInstance);
      }
    }
    if (isFactoryShaped(definition, factory) || beanFactoryProducer) {
      // CR3: the binding edge itself proves the product was created (an
      // edge is recorded only through a product-dereference interaction),
      // so the observable checks are the factory instance's existence and
      // the product's singleton semantics.
      Object factoryInstance = invoke(factory, "getSingleton", bound);
      if (factoryInstance == null) {
        return;
      }
      Class<?> factoryIface = tryLoad(FACTORY_BEAN_INTERFACE);
      Boolean productSingleton = reflectivelyInvokeBoolean(factoryInstance,
          "isSingleton", factoryIface);
      if (productSingleton == null || !productSingleton.booleanValue()) {
        return;
      }
      // PR-315 review (H29f): the edge proves creation, not a non-null
      // product — a null-returning factory caches Spring's NullBean
      // sentinel while the type lookup keeps matching. The cached value
      // is observable under proven creation (a cache read); a null
      // product or the sentinel abstains, and unreadable evidence
      // abstains too.
      if (!provenNonNullProduct(factory, bound)) {
        return;
      }
    } else {
      if (!(((Boolean) invoke(definition, "isSingleton"))
          && ((Boolean) invoke(factory, "containsSingleton", bound))
            && !isNullBean(factory, bound))) {
        // Non-singleton, lazy-uninstantiated, or Spring's NullBean sentinel
        // (a null-returning producer): no fabricated active row (H17, H20,
        // CodeRabbit round-20).
        return;
      }
    }
    // Rule C: a type-match that is not an autowire candidate was never
    // Spring's selection — abstain rather than fabricate it.
    if (!((Boolean) invoke(definition, "isAutowireCandidate"))) {
      return;
    }
    String bindingId = digest(owner + "#" + member + "#" + parameterIndex);
    StringBuilder row = new StringBuilder();
    row.append("  {\"id\": ").append(jsonString(bindingId));
    row.append(", \"injectionOwner\": ").append(jsonString(owner));
    row.append(", \"injectionMember\": ").append(jsonString(member));
    row.append(", \"injectionType\": ").append(jsonString(normalize(parameterType.getName())));
    if (parameterIndex != null) {
      row.append(", \"parameterIndex\": ").append(parameterIndex.intValue());
    }
    row.append(", \"candidateId\": ").append(jsonString(bound));
    row.append(", \"selected\": true");
    row.append(", \"active\": true");
    row.append(", \"selectionReason\": \"runtime-observed container binding\"");
    row.append("}");
    bindings.add(row.toString());
  }

  /** Abstains for provider, collection, map, array, and Optional shapes
   *  (H7/H8; CodeRabbit round-16: Spring UNWRAPS Optional<Repo> injection
   *  points to Repo and injects Optional.empty() when unsatisfied — an
   *  Optional point is never bound to an Optional-typed bean). */
  private static boolean isBindableShape(Class<?> type) {
    if (type.isArray()) {
      return false;
    }
    // CodeRabbit round-24: provider wrappers are identified by their
    // Spring/JSR-330 FQCN, not by simple name — an application's own
    // demo.Provider or demo.ObjectProvider bean stays eligible.
    // PR-315 review: jakarta.inject.Provider joins the set — Spring 6.1
    // supplies a deferred resolver for the Jakarta FQN exactly like the
    // javax form (H97b).
    String name = type.getName();
    if ("javax.inject.Provider".equals(name)
        || "jakarta.inject.Provider".equals(name)
        || "org.springframework.beans.factory.ObjectProvider".equals(name)) {
      return false;
    }
    // CodeRabbit round-23: Spring supplies its OWN deferred resolver for
    // ObjectFactory injection points — the injected object is the
    // resolver, never the bean the erased lookup matches.
    if ("org.springframework.beans.factory.ObjectFactory".equals(name)) {
      return false;
    }
    // CodeRabbit round-24: ObjectFactory by simple name is NOT excluded —
    // only the Spring FQCN is (an application's own ObjectFactory stays
    // eligible); java.util.Optional remains excluded by class identity
    // (round-17, compared against java.util.Optional.class).
    // Class identity, not simple name (CodeRabbit round-17): an
    // application's own demo.Optional type stays eligible; only
    // java.util.Optional — which Spring unwraps — abstains.
    if (type == java.util.Optional.class) {
      return false;
    }
    if (Collection.class.isAssignableFrom(type) || Map.class.isAssignableFrom(type)) {
      return false;
    }
    return true;
  }

  /** The fail-closed app-package gate (R8-2). */
  private static boolean insideAppPackages(String binaryName, Set<String> packages) {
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

  /** Collects the app-package interfaces the type implements, directly or not. */
  private static void collectAppInterfaces(Class<?> type, Set<String> packages,
      List<Class<?>> result) {
    Set<String> seen = new LinkedHashSet<>();
    List<Class<?>> frontier = new ArrayList<>(Arrays.asList(type.getInterfaces()));
    Class<?> superclass = type.getSuperclass();
    while (superclass != null && superclass != Object.class) {
      // CodeRabbit round-22: interfaces inherited from a SUPERCLASS are
      // part of the bean's contract too.
      frontier.addAll(Arrays.asList(superclass.getInterfaces()));
      superclass = superclass.getSuperclass();
    }
    while (!frontier.isEmpty()) {
      Class<?> iface = frontier.remove(frontier.size() - 1);
      if (!seen.add(iface.getName())) {
        continue;
      }
      if (insideAppPackages(iface.getName(), packages)) {
        result.add(iface);
      }
      frontier.addAll(Arrays.asList(iface.getInterfaces()));
    }
  }

  // ---------------------------------------------------------------------
  // Reflection and JSON helpers.
  // ---------------------------------------------------------------------

  private static Object invoke(Object target, String method, Object... args)
      throws Exception {
    Class<?>[] parameterTypes = new Class<?>[args.length];
    for (int i = 0; i < args.length; i++) {
      parameterTypes[i] = args[i] instanceof String ? String.class
          : args[i] instanceof Class ? Class.class
          : args[i] instanceof Boolean ? Boolean.TYPE
          : args[i].getClass();
    }
    // For primitives the boxed getClass() mismatches; the mini surface
    // uses reference types only, so a plain lookup suffices.
    return target.getClass().getMethod(method, parameterTypes).invoke(target, args);
  }

  private static Class<?> tryLoad(String name) {
    try {
      // Non-initializing load (CodeRabbit round-10): Class.forName(name)
      // runs a lazy bean's static initializer; the metadata-only lookups
      // here must not. The harness runs on the application's own class
      // path, so its loader is the right one.
      return Class.forName(name, false,
          SpringBindingMetadataCapture.class.getClassLoader());
    } catch (Throwable t) {
      return null;
    }
  }

  private static String text(Object value) {
    return value instanceof String ? (String) value : null;
  }

  /** Source spelling for every emitted name: $-nested becomes .-nested (F4). */
  private static String normalize(String binaryName) {
    return binaryName.replace('$', '.');
  }

  private static String digest(String identity) throws Exception {
    MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
    byte[] hash = sha256.digest(identity.getBytes(StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder();
    for (int i = 0; i < 8; i++) {
      hex.append(String.format("%02x", hash[i]));
    }
    return "binding-" + hex;
  }

  private static String envelope(List<String> candidates, List<String> bindings) {
    StringBuilder json = new StringBuilder();
    json.append("{\n  \"schemaVersion\": \"0.1.0\",\n");
    json.append("  \"candidates\": [");
    json.append(joinRows(candidates));
    json.append("],\n");
    json.append("  \"resolvedBindings\": [");
    json.append(joinRows(bindings));
    json.append("]\n}\n");
    return json.toString();
  }

  private static String joinRows(List<String> rows) {
    StringBuilder joined = new StringBuilder();
    for (int i = 0; i < rows.size(); i++) {
      if (i > 0) {
        joined.append(",\n");
      }
      joined.append(rows.get(i));
    }
    if (!rows.isEmpty()) {
      joined.append("\n");
    }
    return joined.toString();
  }

  private static String jsonString(String value) {
    StringBuilder quoted = new StringBuilder("\"");
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c == '"') {
        quoted.append("\\\"");
      } else if (c == '\\') {
        quoted.append("\\\\");
      } else if (c == '\n') {
        quoted.append("\\n");
      } else if (c == '\r') {
        quoted.append("\\r");
      } else if (c == '\t') {
        quoted.append("\\t");
      } else if (c < 0x20) {
        quoted.append(String.format("\\u%04x", (int) c));
      } else {
        quoted.append(c);
      }
    }
    return quoted.append('"').toString();
  }

  /** Standard entry; thin wrapper so tests can call {@link #runCapture}. */
  public static void main(String[] args) {
    System.exit(runCapture(args));
  }
}
