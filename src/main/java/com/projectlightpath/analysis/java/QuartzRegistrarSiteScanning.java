package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #94 §2: extraction of the Quartz registrar call sites — the
 * canonical Spring {@code @Bean} methods, declared in Spring components,
 * returning {@code org.quartz.JobDetail}, whose bodies contain a
 * canonically-resolved {@code JobBuilder.newJob(X.class)}. Split from
 * {@link QuartzJobRegistrationScanning} under the PMD GodClass ceiling;
 * behavior identical (the REFACTOR_94Q placement change).
 */
final class QuartzRegistrarSiteScanning {

  private static final String QUARTZ_JOB_DETAIL = "org.quartz.JobDetail";
  private static final String QUARTZ_JOB_BUILDER = "org.quartz.JobBuilder";

  /**
   * Qualified registrar receiver. The left guard rejects word characters,
   * dots, and {@code $} (a legal Java identifier part), so user-package
   * tails like {@code xorg.quartz.JobBuilder} and suffix overlaps like
   * {@code MyJobBuilder} never match.
   */
  private static final Pattern QUALIFIED_REGISTRAR = Pattern.compile(
      "(?<![\\w$.])org\\.quartz\\.JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /**
   * Simple registrar receiver; requires the canonical explicit import and
   * no qualification dot even when whitespace separates it (an optional
   * captured dot means a user-qualified tail like {@code demo .
   * JobBuilder} and the occurrence is declined).
   */
  private static final Pattern SIMPLE_REGISTRAR = Pattern.compile(
      "(?<![\\w$.])(?:(\\.)\\s*)?JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /** First-argument class literal: the complete argument, then the paren. */
  private static final Pattern CLASS_LITERAL_ARGUMENT = Pattern.compile(
      "\\(\\s*([A-Za-z_][\\w.$]*)\\s*\\.class\\s*\\)");

  /** Collects the canonical {@code JobBuilder.newJob(X.class)} registrar sites. */
  static List<SourceMetadataScannerState.RegistrarSite> registrarSites(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.RegistrarSite> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      // A member type named JobBuilder in the file shadows the canonical
      // import at the call (JLS 6.4.1) — the simple arm declines for the
      // whole file; the qualified org.quartz.JobBuilder path stays.
      boolean canonicalBuilderImport =
          SourceMetadataScanner.importedTypes("JobBuilder", file)
              .contains(QUARTZ_JOB_BUILDER)
          && !declaresMemberJobBuilder(file);
      String masked =
          SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        collectFromMethod(scanner, file, masked, method, canonicalBuilderImport, result);
      }
    }
    return List.copyOf(result);
  }

  /** Adds this method's registrar sites when it is a @Bean-JobDetail seam. */
  private static void collectFromMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked,
      SourceMetadataScannerState.MethodInfo method,
      boolean canonicalBuilderImport,
      List<SourceMetadataScannerState.RegistrarSite> result) {
    if (!scanner.springBeanAnnotation(file, method.annotationBlock())
        || method.returnType().isBlank()) {
      return;
    }
    int declarationStart =
        SourceMetadataScanner.declarationStart(file, method.start());
    String declaringType = scanner.typeContaining(file, declarationStart);
    if (!scanner.springComponent(file, declaringType)
        || !QUARTZ_JOB_DETAIL.equals(
            scanner.resolveReferenceType(
                    method.returnType(), file, declarationStart)
                .orElse(""))) {
      return;
    }
    int bodyEnd = methodBodyEnd(masked, method);
    if (bodyEnd < 0) {
      return;
    }
    collect(scanner, file, masked, method.end(), bodyEnd,
        QUALIFIED_REGISTRAR.matcher(masked), result);
    if (canonicalBuilderImport) {
      collect(scanner, file, masked, method.end(), bodyEnd,
          SIMPLE_REGISTRAR.matcher(masked), result);
    }
  }

  /**
   * True when the file declares a NESTED type named JobBuilder — a member
   * type that shadows the canonical import in the enclosing scopes (JLS
   * 6.4.1). Bounded to the file's own declarations: an inherited member
   * type from a superclass is the documented house inheritance residual.
   */
  private static boolean declaresMemberJobBuilder(
      SourceMetadataScannerState.SourceFile file) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(type -> "JobBuilder".equals(type.name())
            && SourceMetadataScanner.typeDeclarations(file).stream()
                .anyMatch(outer ->
                    outer.start() < type.start() && type.start() < outer.end()));
  }

  /**
   * Returns the method body's closing-brace offset in the MASKED source,
   * or -1 (no body). The delimiter match must run on the comment-masked
   * view: a brace inside a comment shifts the raw-source match, which
   * both fabricates (a decoy in a sibling method falls inside the
   * widened body) and silently declines (a truncated body drops a real
   * registration) — implementation-review round 1, finding 1. The brace
   * at {@code method.end() - 1} is identical in both views.
   */
  private static int methodBodyEnd(
      String masked, SourceMetadataScannerState.MethodInfo method) {
    if (method.end() < 1
        || method.end() - 1 >= masked.length()
        || masked.charAt(method.end() - 1) != '{') {
      return -1;
    }
    return SourceMetadataScanner.matchingDelimiter(
        masked, method.end() - 1, '{', '}');
  }

  /** Adds one site per canonical receiver match with a class-literal argument. */
  private static void collect(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked,
      int bodyStart,
      int bodyEnd,
      Matcher receiver,
      List<SourceMetadataScannerState.RegistrarSite> result) {
    while (receiver.find()) {
      if (receiver.start() < bodyStart || receiver.start() > bodyEnd) {
        continue;
      }
      // A captured qualification dot (simple arm only — the qualified
      // arm has no group) means a whitespace-separated user-qualified
      // tail (demo . JobBuilder) — declined.
      if (receiver.groupCount() > 0 && receiver.group(1) != null) {
        continue;
      }
      Matcher literal = CLASS_LITERAL_ARGUMENT.matcher(masked);
      literal.region(receiver.end() - 1, bodyEnd);
      if (!literal.find() || literal.start() != receiver.end() - 1) {
        continue;
      }
      String jobType = scanner
          .resolveReferenceType(literal.group(1), file, receiver.end())
          .orElse(null);
      if (jobType == null) {
        continue;
      }
      result.add(new SourceMetadataScannerState.RegistrarSite(
          file,
          file.lineAt(receiver.start()),
          file.source().substring(receiver.start(), literal.end()),
          jobType));
    }
  }

  private QuartzRegistrarSiteScanning() {}
}
