import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The capture harness entry point (issue #372, S2 of the #308 rebuild):
 * boots the target application headlessly, walks the live bean
 * factory's definitions through {@link CandidateScanner}, and writes
 * the bare {@code frameworkBindingMetadata} envelope —
 * {@code {schemaVersion, candidates, resolvedBindings}} — atomically,
 * only on success.
 *
 * <p>Reflection-only (compiles against no Spring classes) and Java-8
 * compatible: the TARGET application's toolchain compiles and runs this
 * file tree on its own runtime classpath:
 *
 * <pre>
 * javac -encoding UTF-8 -cp &lt;app-classes:app-runtime-classpath&gt; -d &lt;out&gt; \
 *       tools/capture/CaptureMain.java tools/capture/ContainerSurface.java \
 *       tools/capture/CandidateScanner.java tools/capture/BindingScanner.java \
 *       tools/capture/GenericQualifierMatcher.java tools/capture/FactoryProductRules.java
 * java  -cp &lt;out&gt;:&lt;app-classes:app-runtime-classpath&gt; CaptureMain \
 *       &lt;app-main-class&gt; --output=&lt;bindings.json&gt; --app-packages=com.example
 * </pre>
 *
 * <p>Boot block contracts (receipt: PR #315 threads 4962696365/4962696371):
 * ALL modern handles resolve BEFORE any startup code runs; only a
 * LOOKUP failure takes the legacy entry point. An
 * {@code InvocationTargetException} — whatever its cause, including a
 * listener's bare {@code ClassNotFoundException} — is rethrown, never
 * retried. Headlessness rides
 * {@code --spring.main.web-application-type=none} as a command-line run
 * ARGUMENT on both paths: Boot binds {@code spring.main} onto the
 * application during {@code run()} after the setter, so the setter does
 * not outrank property sources. A hostile {@code EnvironmentPostProcessor}
 * with {@code addFirst} can still outrank the run argument — the
 * DOCUMENTED residual (the real Boot surface has no programmatic
 * override that survives environment binding; tracked by the #308
 * rebuild's residuals list).
 *
 * <p>The context is closed on every path after a successful boot; a
 * failing close is suppressed onto the original failure. A failed
 * capture writes no file and returns non-zero.
 */
public final class CaptureMain {

  private CaptureMain() {}

  /** Entry point that returns the exit code without killing the JVM:
   *  0 on success, 1 on capture/boot failure, 2 on usage. */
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
        // must not pass silently.
        System.err.println("capture: unknown option '" + arg + "'");
        System.err.println("usage: CaptureMain <app-main-class>"
            + " --output=<file> --app-packages=a,b");
        return 2;
      } else {
        mainClass = arg;
      }
    }
    if (mainClass == null || output == null) {
      System.err.println("usage: CaptureMain <app-main-class>"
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
    // Headless mode is a run ARGUMENT, not a JVM-global property: the
    // caller's JVM state is never touched or left behind, and concurrent
    // boots cannot interfere.
    try {
      Class<?> appClass = Class.forName(mainClass);
      Class<?> springApp = Class.forName("org.springframework.boot.SpringApplication");
      // Boot binds spring.main.* onto the application during run(),
      // AFTER the programmatic setWebApplicationType call — the setter
      // does NOT outrank property sources. Headlessness therefore rides
      // the command-line run argument, the property source Spring
      // addFirsts above every standard source. A hostile
      // EnvironmentPostProcessor with addFirst can still outrank it —
      // the documented residual (see the class javadoc).
      Object context;
      // ALL modern handles are resolved BEFORE any startup code runs —
      // only their LOOKUP failing (an old Boot without the instance API)
      // takes the legacy entry point. An InvocationTargetException from
      // the invocations is an application failure whose startup effects
      // already happened: it is rethrown, never retried (a listener's
      // bare ClassNotFoundException must not look like a missing API).
      try {
        java.lang.reflect.Constructor<?> bootConstructor =
            springApp.getConstructor(Class[].class);
        Class<?> webType = Class.forName(
            "org.springframework.boot.WebApplicationType");
        java.lang.reflect.Method setWebApplicationType =
            springApp.getMethod("setWebApplicationType", webType);
        java.lang.reflect.Method runApplication =
            springApp.getMethod("run", String[].class);
        Object none = java.lang.Enum.valueOf(
            (Class<? extends Enum>) (Class<?>) webType, "NONE");
        Object app = bootConstructor
            .newInstance(new Object[] {new Class<?>[] {appClass}});
        setWebApplicationType.invoke(app, none);
        context = runApplication.invoke(app, (Object) new String[] {
            "--spring.main.web-application-type=none"});
      } catch (java.lang.reflect.InvocationTargetException startupFailure) {
        // Startup code ran and failed: never re-boot.
        throw startupFailure;
      } catch (Throwable modernApiMissing) {
        // The modern API surface is missing (an old Boot): the
        // run-argument form is the LEGACY path — headlessness rides the
        // argument there too, for the same binding reason.
        java.lang.reflect.Method run =
            springApp.getMethod("run", Class.class, String[].class);
        context = run.invoke(null, appClass,
            new String[] {"--spring.main.web-application-type=none"});
      }
      if (context == null) {
        System.err.println("capture: context refresh failed (no context returned)");
        return 1;
      }
      // The factory lookup joins the cleanup-protected block: a failing
      // getBeanFactory must not leak the booted context either.
      String json;
      try {
        Object factory = context.getClass().getMethod("getBeanFactory")
            .invoke(context);
        CandidateScanner.ScanResult scanResult =
            CandidateScanner.scanDetailed(factory, packages);
        json = envelope(scanResult.rows(),
            BindingScanner.scan(factory, packages, scanResult));
      } catch (Throwable captureFailure) {
        // Close the context on EVERY path after a successful boot: a
        // failed capture must not leak a running context into an
        // in-process caller's JVM. A failing close is SUPPRESSED onto
        // the original failure — it must not hide the capture failure.
        try {
          closeContext(context);
        } catch (Throwable closeFailure) {
          captureFailure.addSuppressed(closeFailure);
        }
        throw captureFailure;
      }
      // Close the context before publication: an in-process caller must
      // not leak a running context, and a close failure fails the
      // capture. A context with no close method is tolerated
      // (reflection-only rule).
      closeContext(context);
      // Write the file only on success, atomically: a failed or partial
      // write must never leave a partial envelope that looks complete at
      // the requested path. The temp prefix is SHORT: a valid
      // 255-character output basename plus a longer prefix and a random
      // suffix would overflow the filename limit.
      Path outputPath = Paths.get(output).toAbsolutePath();
      // A relative --output spelling has no parent in the input path —
      // resolve it from the absolute path.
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

  /** Closes the context when it exposes a close method (a missing close
   *  method is tolerated); a close FAILURE fails the capture. */
  private static void closeContext(Object context) throws Exception {
    java.lang.reflect.Method close;
    try {
      close = context.getClass().getMethod("close");
    } catch (NoSuchMethodException ignored) {
      return;
    }
    close.invoke(context);
  }

  /** The bare envelope: the loader-primary key spellings only. The
   *  binding rows are S3's {@code BindingScanner} output (issue #373);
   *  the S2 boundary's always-empty list is gone. */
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

  /**
   * The writer's string escaping (the serialization contract S6's
   * round-trip cells pin from the loader side): JSON quotes,
   * backslashes, and every control character — the named escapes for
   * newline/carriage-return/tab, and the four-hex-digit unicode escape
   * form for the remaining C0 range — so a serialized value never breaks
   * the document.
   */
  static String jsonString(String value) {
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
