import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Captures real Spring binding/bean metadata from a booted application
 * context and writes the bare {@code frameworkBindingMetadata} envelope
 * (PLAN-258, issue #258).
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
 * to a single injection point, it emits NO row (abstention; the
 * adapter keeps the source-only grade). A failed boot writes no file
 * and returns non-zero.
 *
 * <p>Declared abstentions (PLAN-258 D2): inherited-superclass injection
 * points, {@code @Resource}/{@code @Inject} members, non-public
 * constructors, non-singleton-scoped beans,
 * {@code ObjectProvider}/{@code Provider} shapes, collection/array/map
 * injection, and definition-level qualifier/profile evidence emit no
 * claims — qualifier and profile attributes are not observable through
 * the bean-definition surface the harness reads, so the emitted rows
 * carry no qualifier/profile fields and the adapter's empty-list
 * wildcard semantics apply (an ABSENT qualifier list never filters a
 * candidate; review finding 1). The
 * {@code --app-packages} gate fails closed: an empty list matches
 * nothing, an unknown {@code --} option aborts with usage, and
 * default-package (dot-less) class names are outside the gate.
 */
public final class SpringBindingMetadataCapture {

  private static final String REPOSITORY_MARKER =
      "org.springframework.data.repository.Repository";
  private static final String AUTOWIRED_ANNOTATION =
      "org.springframework.beans.factory.annotation.Autowired";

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
      if (type == null || !insideAppPackages(type.getName(), packages)) {
        continue;
      }
      // A CGLIB-proxied bean's runtime type is the generated subclass
      // (..EnhancerBySpringCGLIB..): the definition's bean class carries
      // the SOURCE identity — prefer it when it resolves to an
      // app-package class, so emitted owners/candidateTypes stay
      // joinable to the source spelling.
      Class<?> identityType = type;
      String definitionClass = text(invoke(definition, "getBeanClassName"));
      if (definitionClass != null && insideAppPackages(definitionClass, packages)) {
        Class<?> declared = tryLoad(definitionClass);
        if (declared != null) {
          identityType = declared;
        }
      }
      boolean instantiated = (Boolean) invoke(factory, "containsSingleton", name);
      if (instantiated) {
        activeAppBeans.add(name);
      }
      String candidate = candidateRow(factory, name, type, identityType, definition,
          repositoryMarker, packages, instantiated);
      if (candidate != null) {
        candidatesJson.add(candidate);
      }
    }
    for (String name : names) {
      if (!activeAppBeans.contains(name)) {
        // Only instantiated singleton app beans contribute injection points.
        continue;
      }
      Class<?> type = (Class<?>) invoke(factory, "getType", name);
      if (type == null) {
        continue;
      }
      Object definition = invoke(factory, "getBeanDefinition", name);
      Class<?> identityType = type;
      String definitionClass = text(invoke(definition, "getBeanClassName"));
      if (definitionClass != null && insideAppPackages(definitionClass, packages)) {
        Class<?> declared = tryLoad(definitionClass);
        if (declared != null) {
          identityType = declared;
        }
      }
      collectBindings(factory, name, identityType, bindingsJson);
    }
    return envelope(candidatesJson, bindingsJson);
  }

  /** One candidates row, or null when the identity is ambiguous (abstain). */
  private static String candidateRow(Object factory, String name, Class<?> type,
      Class<?> identityType, Object definition, Class<?> repositoryMarker,
      Set<String> packages, boolean instantiated) throws Exception {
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
      String declaringType = null;
      if (factoryBean != null) {
        Class<?> declaring = (Class<?>) invoke(factory, "getType", factoryBean);
        if (declaring != null) {
          declaringType = normalize(declaring.getName());
        }
      }
      if (declaringType != null) {
        row.append(", \"declaringType\": ").append(jsonString(declaringType));
      }
      row.append(", \"producerMethod\": ").append(jsonString(factoryMethod));
    }
    boolean primary = (Boolean) invoke(definition, "isPrimary");
    row.append(", \"active\": ").append(instantiated);
    row.append(", \"primary\": ").append(primary);
    row.append("}");
    return row.toString();
  }

  /** Emits one binding row per observed, injection-point-attributable edge. */
  private static void collectBindings(Object factory, String ownerName, Class<?> ownerType,
      List<String> bindings) throws Exception {
    Class<?> autowired = tryLoad(AUTOWIRED_ANNOTATION);
    if (autowired == null) {
      return;
    }
    String owner = normalize(ownerType.getName());
    String[] dependencies = (String[]) invoke(factory, "getDependenciesForBean", ownerName);
    Set<String> dependencySet = new LinkedHashSet<>(Arrays.asList(dependencies));

    // Constructor injection: the single constructor, or the @Autowired one.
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
    if (chosen != null) {
      Class<?>[] parameters = chosen.getParameterTypes();
      for (int i = 0; i < parameters.length; i++) {
        emitBinding(factory, ownerName, owner, "<init>", parameters[i],
            Integer.valueOf(i), dependencySet, bindings);
      }
    }
    // Field injection: declared fields of the owner class only
    // (inherited-superclass points are a declared abstention, H18).
    for (Field field : ownerType.getDeclaredFields()) {
      if (field.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
          (Class<?>) autowired)) {
        emitBinding(factory, ownerName, owner, field.getName(), field.getType(),
            null, dependencySet, bindings);
      }
    }
    // Setter injection: one-parameter @Autowired methods.
    for (Method method : ownerType.getDeclaredMethods()) {
      if (method.getParameterTypes().length == 1
          && method.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>)
              (Class<?>) autowired)) {
        emitBinding(factory, ownerName, owner, method.getName(),
            method.getParameterTypes()[0], null, dependencySet, bindings);
      }
    }
  }

  /**
   * The F3 restriction: a binding row is emitted only when the parameter's
   * type-match set intersected with the owner's recorded dependency edges
   * is a singleton AND the bound bean is an instantiated singleton.
   * Anything else abstains (no row).
   */
  private static void emitBinding(Object factory, String ownerName, String owner,
      String member, Class<?> parameterType, Integer parameterIndex,
      Set<String> dependencySet, List<String> bindings) throws Exception {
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
    Object definition = invoke(factory, "getBeanDefinition", bound);
    if (definition == null || !((Boolean) invoke(definition, "isSingleton"))
        || !((Boolean) invoke(factory, "containsSingleton", bound))) {
      // Non-singleton or lazy-uninstantiated bound bean: no fabricated
      // active row (H17, H20).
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
