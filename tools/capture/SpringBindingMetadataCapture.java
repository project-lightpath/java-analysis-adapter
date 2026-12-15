import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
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
    System.setProperty("spring.main.web-application-type", "none");
    try {
      Class<?> appClass = Class.forName(mainClass);
      Class<?> springApp = Class.forName("org.springframework.boot.SpringApplication");
      Method run = springApp.getMethod("run", Class.class, String[].class);
      Object context = run.invoke(null, appClass, new String[0]);
      if (context == null) {
        System.err.println("capture: context refresh failed (no context returned)");
        return 1;
      }
      Object factory = context.getClass().getMethod("getBeanFactory").invoke(context);
      String json = capture(factory, packages);
      // Write the file only on success: a failed capture must never
      // produce a partial file that looks complete.
      Files.write(Paths.get(output), json.getBytes(StandardCharsets.UTF_8));
      return 0;
    } catch (Throwable t) {
      Throwable cause = t.getCause() != null ? t.getCause() : t;
      System.err.println("capture: " + cause);
      return 1;
    }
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
      if (definition == null || !((Boolean) invoke(definition, "isSingleton"))) {
        // Non-singleton scopes are a declared abstention: the instantiation
        // probes below are singleton-only, so an active flag for a
        // prototype would synthesize a negative observation.
        continue;
      }
      Class<?> type = (Class<?>) invoke(factory, "getType", name);
      if (type == null) {
        continue;
      }
      if (isFactoryShaped(definition, factory)) {
        // PLAN-269 CR3: a FactoryBean-created bean is three different
        // observations (factory instance, factory scope, product type) —
        // never a loop-2 injection owner, and a candidates row only
        // through the scoped observability rule.
        String row = factoryProductRow(factory, name, definition, type,
            repositoryMarker, packages, inboundEdges);
        if (row != null) {
          candidatesJson.add(row);
        }
        continue;
      }
      // CR1: recover the SOURCE identity BEFORE the gate. A JDK-proxied
      // app service's getType is the proxy class; the definition's bean
      // class carries the source identity.
      Class<?> identityType = resolveSourceType(type, definition, packages);
      String factoryMethod = text(invoke(definition, "getFactoryMethodName"));
      // CR2: a factory-method row's identity is the PRODUCT (the
      // definition carries the configuration class); the gate is applied
      // to the product, never to the definition-recovered config class.
      Class<?> productType = factoryMethod != null ? type : identityType;
      if (isGeneratedName(productType.getName())) {
        // Generated identities (CGLIB enhancers, JDK proxies) have no
        // recoverable source spelling — abstain the row and the
        // ownership (no loop-2 reflection over a generated class).
        continue;
      }
      if (!insideAppPackages(productType.getName(), packages)) {
        continue;
      }
      boolean instantiated = (Boolean) invoke(factory, "containsSingleton", name);
      if (instantiated) {
        activeAppBeans.add(name);
      }
      String candidate = candidateRow(factory, name, type, productType, definition,
          repositoryMarker, packages, instantiated);
      if (candidate != null) {
        candidatesJson.add(candidate);
      }
    }
    for (String name : activeAppBeans) {
      Class<?> type = (Class<?>) invoke(factory, "getType", name);
      if (type == null) {
        continue;
      }
      Object definition = invoke(factory, "getBeanDefinition", name);
      String factoryMethod = text(invoke(definition, "getFactoryMethodName"));
      // PLAN-269 (loop-2 owner identity): a factory-method bean's
      // injection surface is the PRODUCT class (Spring's post-processors
      // inject its @Autowired fields/setters); the configuration class's
      // members are scanned once, for the config bean itself.
      Class<?> ownerType = factoryMethod != null ? type
          : resolveSourceType(type, definition, packages);
      collectBindings(factory, name, ownerType, bindingsJson, factoryMethod != null);
    }
    return envelope(candidatesJson, bindingsJson);
  }

  /**
   * The source identity: the definition's bean class when it resolves to
   * an app-package class, else the observed type (CR1).
   */
  private static Class<?> resolveSourceType(Class<?> type, Object definition,
      Set<String> packages) throws Exception {
    String definitionClass = text(invoke(definition, "getBeanClassName"));
    if (definitionClass != null && insideAppPackages(definitionClass, packages)) {
      Class<?> declared = tryLoad(definitionClass);
      if (declared != null) {
        return declared;
      }
    }
    return type;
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
      Class<?> productType, Class<?> repositoryMarker, Set<String> packages,
      Set<String> inboundEdges) throws Exception {
    if (isGeneratedName(productType.getName())
        || !insideAppPackages(productType.getName(), packages)) {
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
      Boolean productSingleton = reflectivelyInvokeBoolean(factoryInstance,
          "isSingleton");
      if (productSingleton == null || !productSingleton.booleanValue()) {
        // Unreadable or non-singleton product semantics: the existing
        // non-singleton abstention (a singleton-scoped factory definition
        // can produce non-singleton products).
        return null;
      }
      boolean eager = isEagerFactory(factoryInstance);
      active = eager || inboundEdges.contains(name);
      if (!active) {
        // A plain (non-eager) FactoryBean's product is created on demand
        // and cached out of sight: with no recorded inbound edge its
        // creation state is unobservable — abstain rather than synthesize.
        return null;
      }
    }
    return candidateRow(factory, name, productType, productType, definition,
        repositoryMarker, packages, active);
  }

  /**
   * Spring 5.3's preInstantiateSingletons eagerly creates a factory's
   * product only for eager {@code SmartFactoryBean}s; plain FactoryBean
   * products are on demand. Reflection-only: absent interface = plain.
   */
  private static boolean isEagerFactory(Object factoryInstance) {
    try {
      Class<?> smart = tryLoad(SMART_FACTORY_BEAN_INTERFACE);
      if (smart == null || !smart.isInstance(factoryInstance)) {
        return false;
      }
      Boolean eager = reflectivelyInvokeBoolean(factoryInstance, "isEagerInit");
      return eager != null && eager.booleanValue();
    } catch (Throwable t) {
      return false;
    }
  }

  /** Invokes a no-arg boolean method reflectively; null when unreadable. */
  private static Boolean reflectivelyInvokeBoolean(Object target, String method) {
    try {
      Object result = target.getClass().getMethod(method).invoke(target);
      return result instanceof Boolean ? (Boolean) result : null;
    } catch (Throwable t) {
      return null;
    }
  }

  /** One candidates row, or null when the identity is ambiguous (abstain). */
  private static String candidateRow(Object factory, String name, Class<?> type,
      Class<?> productType, Object definition, Class<?> repositoryMarker,
      Set<String> packages, boolean active) throws Exception {
    String factoryMethod = text(invoke(definition, "getFactoryMethodName"));
    String factoryBean = text(invoke(definition, "getFactoryBeanName"));
    String candidateType;
    String kind;
    if (type.isInterface()) {
      // getType already resolves a repository bean to its interface
      // (the H16b fallback leg); the marker decides the kind.
      candidateType = normalize(type.getName());
      kind = repositoryMarker != null && repositoryMarker.isAssignableFrom(type)
          ? "repository" : "component";
    } else {
      // CR2: factory-method rows carry the PRODUCT identity; ordinary
      // rows carry the recovered source identity.
      List<Class<?>> appInterfaces = new ArrayList<>();
      collectAppInterfaces(productType, packages, appInterfaces);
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
          candidateType = normalize(productType.getName());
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
        candidateType = normalize(productType.getName());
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
      declaring = (Class<?>) invoke(factory, "getType", factoryBean);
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
      List<String> bindings, boolean factoryProduced) throws Exception {
    Class<?> autowired = tryLoad(AUTOWIRED_ANNOTATION);
    if (autowired == null) {
      return;
    }
    List<Class<?>> qualifierAnnotations = new ArrayList<>();
    for (String fqn : QUALIFIER_ANNOTATIONS) {
      Class<?> qualifier = tryLoad(fqn);
      if (qualifier != null) {
        qualifierAnnotations.add(qualifier);
      }
    }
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
      Constructor<?> chosen = chooseConstructor(ownerType, autowired);
      if (chosen != null) {
        Class<?>[] parameters = chosen.getParameterTypes();
        Type[] genericParameters = chosen.getGenericParameterTypes();
        Annotation[][] parameterAnnotations = chosen.getParameterAnnotations();
        for (int i = 0; i < parameters.length; i++) {
          if (hasQualifier(chosen.getAnnotations(), qualifierAnnotations)
              || hasQualifier(parameterAnnotations[i], qualifierAnnotations)) {
            continue;
          }
          Object[] point = {"<init>", parameters[i], Integer.valueOf(i),
              genericParameters[i]};
          points.add(point);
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
        if (hasQualifier(field.getAnnotations(), qualifierAnnotations)) {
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
          || method.getParameterTypes().length != 1) {
        continue;
      }
      if (method.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
        if (hasQualifier(method.getAnnotations(), qualifierAnnotations)
            || hasQualifier(method.getParameterAnnotations()[0], qualifierAnnotations)) {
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
   * The single public constructor, or the @Autowired one (non-public
   * constructors are a declared abstention).
   */
  private static Constructor<?> chooseConstructor(Class<?> ownerType, Class<?> autowired) {
    Constructor<?>[] constructors = ownerType.getDeclaredConstructors();
    Constructor<?> chosen = null;
    for (Constructor<?> constructor : constructors) {
      if (!Modifier.isPublic(constructor.getModifiers())) {
        continue;
      }
      if (constructor.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
        chosen = constructor;
        break;
      }
    }
    if (chosen == null) {
      List<Constructor<?>> publicOnes = new ArrayList<>();
      for (Constructor<?> constructor : constructors) {
        if (Modifier.isPublic(constructor.getModifiers())) {
          publicOnes.add(constructor);
        }
      }
      if (publicOnes.size() == 1) {
        chosen = publicOnes.get(0);
      }
    }
    return chosen;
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

  // ---------------------------------------------------------------------
  // Rule E: generics-as-qualifiers verification. Spring 5.3 resolves
  // injection points against the FULL parameterized type (generic
  // arguments act as autowiring qualifiers); the harness's erased
  // type-match cannot see that, so the declared generic arguments are
  // verified against the bound bean's resolved generic instantiation.
  // Unverifiable shapes (raw instantiations, type variables, wildcards)
  // carry no generic constraint in Spring either and stay compatible —
  // abstaining them would lose every raw-typed bean (H9's shape).
  // ---------------------------------------------------------------------

  /**
   * True when the bound bean's instantiation of the declared
   * parameterized type is compatible with the declared generic
   * arguments. A bean that does not declare the interface generically
   * (a raw instantiation, or not at all in its closure) carries no
   * generic constraint.
   */
  private static boolean genericArgumentsCompatible(ParameterizedType declared,
      Class<?> beanType) {
    Class<?> rawType = (Class<?>) declared.getRawType();
    Type[] beanArguments = genericArgumentsOf(rawType, beanType);
    if (beanArguments == null) {
      // Not found, or found as a raw instantiation: no constraint.
      return true;
    }
    Type[] declaredArguments = declared.getActualTypeArguments();
    if (beanArguments.length != declaredArguments.length) {
      return true;
    }
    for (int i = 0; i < beanArguments.length; i++) {
      if (!typeArgumentCompatible(declaredArguments[i], beanArguments[i])) {
        return false;
      }
    }
    return true;
  }

  /**
   * The actual type arguments under which {@code beanType} (or a
   * supertype in its closure, with type variables substituted) realizes
   * {@code target}; null when the target is realized RAW or not found —
   * both carry no generic constraint.
   */
  private static Type[] genericArgumentsOf(Class<?> target, Class<?> beanType) {
    List<Object[]> frontier = new ArrayList<>();
    Map<TypeVariable<?>, Type> empty = new LinkedHashMap<>();
    frontier.add(new Object[] {beanType, empty});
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
          Type[] actualArguments =
              substituteAll(parameterized.getActualTypeArguments(), substitution);
          if (raw == target) {
            return actualArguments;
          }
          Map<TypeVariable<?>, Type> nested = new LinkedHashMap<>();
          TypeVariable<?>[] variables = raw.getTypeParameters();
          for (int i = 0; i < variables.length && i < actualArguments.length; i++) {
            nested.put(variables[i], actualArguments[i]);
          }
          frontier.add(new Object[] {raw, nested});
        } else if (supertype instanceof Class) {
          if (supertype == target) {
            // Raw instantiation: no generic constraint.
            return null;
          }
          frontier.add(new Object[] {(Class<?>) supertype, empty});
        }
      }
    }
    return null;
  }

  /**
   * One generic-argument compatibility check: unresolved (type-variable,
   * wildcard, or non-class/non-parameterized) arguments on either side
   * carry no constraint; classes use assignability in the declared
   * direction (the bean's argument must be assignable to the declared
   * one, Spring's generics-qualifier semantics); nested parameterized
   * types recurse when their raw types match.
   */
  private static boolean typeArgumentCompatible(Type declared, Type bean) {
    if (isUnresolved(declared) || isUnresolved(bean)) {
      return true;
    }
    if (declared instanceof Class && bean instanceof Class) {
      return ((Class<?>) declared).isAssignableFrom((Class<?>) bean);
    }
    if (declared instanceof ParameterizedType && bean instanceof ParameterizedType) {
      ParameterizedType declaredParameterized = (ParameterizedType) declared;
      ParameterizedType beanParameterized = (ParameterizedType) bean;
      if (!declaredParameterized.getRawType()
          .equals(beanParameterized.getRawType())) {
        Object declaredRaw = declaredParameterized.getRawType();
        Object beanRaw = beanParameterized.getRawType();
        if (declaredRaw instanceof Class && beanRaw instanceof Class) {
          return ((Class<?>) declaredRaw).isAssignableFrom((Class<?>) beanRaw);
        }
        return true;
      }
      Type[] declaredArguments = declaredParameterized.getActualTypeArguments();
      Type[] beanArguments = beanParameterized.getActualTypeArguments();
      if (declaredArguments.length != beanArguments.length) {
        return true;
      }
      for (int i = 0; i < declaredArguments.length; i++) {
        if (!typeArgumentCompatible(declaredArguments[i], beanArguments[i])) {
          return false;
        }
      }
      return true;
    }
    return true;
  }

  /** True for type variables, wildcards, and generic arrays (unverifiable
   *  through this bounded check — no constraint). */
  private static boolean isUnresolved(Type type) {
    return type instanceof TypeVariable || type instanceof WildcardType
        || type instanceof GenericArrayType;
  }

  /** Substitutes type variables through the accumulated super-instantiation. */
  private static Type[] substituteAll(Type[] arguments,
      Map<TypeVariable<?>, Type> substitution) {
    Type[] substituted = new Type[arguments.length];
    for (int i = 0; i < arguments.length; i++) {
      Type argument = arguments[i];
      if (argument instanceof TypeVariable && substitution != null) {
        Type replacement = substitution.get((TypeVariable<?>) argument);
        if (replacement != null) {
          argument = replacement;
        }
      }
      substituted[i] = argument;
    }
    return substituted;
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
    String[] typeMatches = (String[]) invoke(factory, "getBeanNamesForType", parameterType);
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
    // Rule E (CodeRabbit re-review, CR6 follow-up): Spring 5.3 uses
    // generic type arguments as autowiring qualifiers — a
    // `Repo<User>` member does not match a bean implementing
    // `Repo<Order>` even when the erased raw type matches. The erased
    // `getBeanNamesForType` cannot see this; verify the declared
    // generic arguments against the bound bean's resolved
    // instantiation and abstain on a mismatch (never on an
    // unverifiable shape — a raw/unresolved bean-side instantiation
    // carries no generic constraint in Spring either).
    if (declaredGenericType instanceof ParameterizedType) {
      Class<?> boundType = (Class<?>) invoke(factory, "getType", bound);
      if (boundType != null
          && !genericArgumentsCompatible((ParameterizedType) declaredGenericType,
              boundType)) {
        return;
      }
    }
    // CR7: a registered singleton without a bean definition makes
    // getBeanDefinition throw (it does not return null); abstain the
    // binding rather than fail the whole capture.
    if (!((Boolean) invoke(factory, "containsBeanDefinition", bound))) {
      return;
    }
    Object definition = invoke(factory, "getBeanDefinition", bound);
    if (isFactoryShaped(definition, factory)) {
      // CR3: the binding edge itself proves the product was created (an
      // edge is recorded only through a product-dereference interaction),
      // so the observable checks are the factory instance's existence and
      // the product's singleton semantics.
      Object factoryInstance = invoke(factory, "getSingleton", bound);
      if (factoryInstance == null) {
        return;
      }
      Boolean productSingleton = reflectivelyInvokeBoolean(factoryInstance, "isSingleton");
      if (productSingleton == null || !productSingleton.booleanValue()) {
        return;
      }
    } else {
      if (!(((Boolean) invoke(definition, "isSingleton"))
          && ((Boolean) invoke(factory, "containsSingleton", bound)))) {
        // Non-singleton or lazy-uninstantiated bound bean: no fabricated
        // active row (H17, H20).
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

  /** Abstains for provider, collection, map, and array shapes (H7/H8). */
  private static boolean isBindableShape(Class<?> type) {
    if (type.isArray()) {
      return false;
    }
    String simpleName = type.getSimpleName();
    if ("Provider".equals(simpleName) || "ObjectProvider".equals(simpleName)) {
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
          : args[i].getClass();
    }
    // For primitives the boxed getClass() mismatches; the mini surface
    // uses reference types only, so a plain lookup suffices.
    return target.getClass().getMethod(method, parameterTypes).invoke(target, args);
  }

  private static Class<?> tryLoad(String name) {
    try {
      return Class.forName(name);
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
