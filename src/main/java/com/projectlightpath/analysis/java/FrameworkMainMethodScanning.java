package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Issue #84: classic-protocol main-method entrypoint extraction, marking
 * Quarkus runner usage. Extracted from FrameworkEntrypointScanning in #94
 * (PMD GodClass placement change — behavior identical).
 */
final class FrameworkMainMethodScanning {
  private FrameworkMainMethodScanning() {}

  /** Simple-receiver Quarkus runner usage inside a main body. */
  private static final Pattern QUARKUS_RUN_SIMPLE =
      Pattern.compile("(?<![\\w$.])Quarkus\\s*\\.\\s*run\\s*\\(");

  /** Qualified Quarkus runner usage inside a main body. */
  private static final Pattern QUARKUS_RUN_QUALIFIED =
      Pattern.compile("(?<![\\w$])io\\.quarkus\\.runtime\\.Quarkus\\s*\\.\\s*run\\s*\\(");

  /** C-style single String-array parameter: the [] sits on the name. */
  private static final Pattern C_STYLE_STRING_ARRAY = Pattern.compile(
      "^(?:(?:final|@[\\w.]+)\\s+)*(?:java\\.lang\\.)?String\\s+\\w+\\s*\\[\\]\\s*$");

  /** Extracts classic-protocol main methods, marking Quarkus runner usage. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> mainMethods(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        if (!isClassicMain(scanner, file, method)) {
          continue;
        }
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        boolean quarkusRunner = usesQuarkusRunner(scanner, file, method);
        result.add(new SourceMetadataScannerState.FrameworkEntrypointMethod(
            file,
            method,
            declaringType,
            "main",
            quarkusRunner ? "quarkus" : "plain",
            quarkusRunner
                ? List.of("public static void main(String[])", "Quarkus.run(")
                : List.of("public static void main(String[])")));
      }
    }
    return List.copyOf(result);
  }

  /** Classic JVM launch protocol: public static void main(String[]-shaped). */
  private static boolean isClassicMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    if (!method.name().equals("main") || !method.returnType().equals("void")) {
      return false;
    }
    if (!SourceMetadataScanner.hasModifier(method.annotationBlock(), "public")
        || !SourceMetadataScanner.hasModifier(method.annotationBlock(), "static")) {
      return false;
    }
    // The shared commandLineRunnerParameters normalization does not fold a
    // C-style trailing [] on the parameter name into the type; the exact
    // shape below covers that variant here ONLY (the CommandLineRunner
    // lifecycle path keeps its behavior), because a silently skipped
    // launchable main would lose a reachability root without a diagnostic.
    // Annotation arguments are masked first so an annotated parameter
    // (@SuppressWarnings("x") String args[]) matches like the type-position
    // variant does.
    return scanner.commandLineRunnerParameters(method.parameters())
        || C_STYLE_STRING_ARRAY.matcher(SourceMetadataScanner
            .maskAnnotationArguments(method.parameters()).trim()).matches();
  }

  /** Runner evidence bounded to the main method's own body, literal-masked. */
  private static boolean usesQuarkusRunner(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String structural = file.structuralSource();
    if (method.end() <= 0 || method.end() > structural.length()
        || structural.charAt(method.end() - 1) != '{') {
      return false;
    }
    int closing = SourceMetadataScanner.matchingDelimiter(
        structural, method.end() - 1, '{', '}');
    if (closing < 0) {
      return false;
    }
    String body = JavaSourceText.maskStringLiterals(
        structural.substring(method.end(), closing));
    // The qualified spelling is self-identifying. The simple spelling can
    // resolve to a user-defined same-simple-name class (JLS 6.5), so it
    // requires an explicit canonical import in the declaring file — the
    // same lookalike discipline the annotation mechanisms enforce.
    if (QUARKUS_RUN_QUALIFIED.matcher(body).find()) {
      return true;
    }
    if (!scanner.importedTypes("Quarkus", file).contains("io.quarkus.runtime.Quarkus")) {
      return false;
    }
    return QUARKUS_RUN_SIMPLE.matcher(body).find();
  }
}
