import java.lang.annotation.Annotation;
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
import java.util.LinkedHashSet;
import java.util.List;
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
 */
public final class SpringBindingMetadataCapture {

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
      } else if (!arg.startsWith("--")) {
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

  /** Capture stub for RED_258: the emitter is not implemented yet. */
  private static String capture(Object factory, Set<String> packages) {
    throw new UnsupportedOperationException("not implemented (RED_258 stub)");
  }

  /** Standard entry; thin wrapper so tests can call {@link #runCapture}. */
  public static void main(String[] args) {
    System.exit(runCapture(args));
  }
}
