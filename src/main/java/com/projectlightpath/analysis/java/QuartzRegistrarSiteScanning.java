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
   * Qualified registrar receiver. The left guard rejects Java
   * identifier-part characters — including Unicode letters, since
   * unflagged {@code \w} is ASCII-only — and dots, so user-package tails
   * like {@code xorg.quartz.JobBuilder}, suffix overlaps like
   * {@code MyJobBuilder} and {@code πJobBuilder} never match.
   */
  private static final Pattern QUALIFIED_REGISTRAR = Pattern.compile(
      "(?<![\\p{javaJavaIdentifierPart}.])org\\.quartz\\.JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /**
   * Simple registrar receiver; requires the canonical explicit import and
   * no qualification dot even when whitespace separates it (an optional
   * captured dot means a user-qualified tail like {@code demo .
   * JobBuilder} and the occurrence is declined). The left guard rejects
   * Java identifier-part characters, Unicode included.
   */
  private static final Pattern SIMPLE_REGISTRAR = Pattern.compile(
      "(?<![\\p{javaJavaIdentifierPart}.])(?:(\\.)\\s*)?JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /** First-argument class literal: the complete argument, then the paren.
   * The name accepts Java identifier tokens — Unicode letters and a
   * leading {@code $} included, since unflagged {@code \w} is ASCII-only —
   * and whitespace (or a comment, blanked to whitespace in the masked
   * view) may separate the dot from {@code class}. */
  private static final Pattern CLASS_LITERAL_ARGUMENT = Pattern.compile(
      "\\(\\s*([\\p{L}$_][\\p{javaJavaIdentifierPart}.$]*)\\s*\\.\\s*class\\s*\\)");

  /** Collects the canonical {@code JobBuilder.newJob(X.class)} registrar sites. */
  static List<SourceMetadataScannerState.RegistrarSite> registrarSites(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.RegistrarSite> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      boolean canonicalBuilderImport =
          SourceMetadataScanner.importedTypes("JobBuilder", file)
              .contains(QUARTZ_JOB_BUILDER);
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
    // A member type named JobBuilder in the DECLARING TYPE's scope
    // shadows the canonical import at the call (JLS 6.4.1) — the simple
    // arm declines for this seam only; a member of an unrelated type in
    // the same file does not shadow it, and the qualified
    // org.quartz.JobBuilder path always stays. A LOCAL class JobBuilder
    // declared in THIS @Bean method's body is in scope at the call
    // site (JLS 6.3 — the use site is inside the method body, where a
    // local IS in scope; the class-level sites of the other
    // memberTypeShadowsImport callers take the local FILTER, this
    // method-body site takes the positional guard — the P2.15
    // post-implementation review's MAJOR: without it, a same-method
    // local namesake rebound the simple arm and fabricated a quartz
    // registration javac would never make).
    boolean simpleArmAllowed =
        !memberTypeShadowsImport(scanner, file, "JobBuilder", declaringType)
        && !localRegistrarTypeInMethodBody(scanner, file, method)
        // P2.15 post-impl round-2 MAJOR: members INHERITED into the
        // declaring type (or an enclosing type) shadow the canonical
        // import at the call site (JLS 6.4.1/6.3; javac-probed — the
        // reviewer's fixture: Config extends Base, Base declares
        // JobBuilder, the import-bound call cannot compile against the
        // inherited member's shape). Including-Self variant: the
        // method-BODY site sees the declaring type's own inherited
        // members too.
        && !InheritedSuperclassResolution
            .inheritedMemberTypeShadowsImportIncludingSelf(
                scanner, file, "JobBuilder", declaringType);
    collect(scanner, file, masked, method.end(), bodyEnd,
        QUALIFIED_REGISTRAR.matcher(masked), declaringType, result);
    if (canonicalBuilderImport && simpleArmAllowed) {
      collect(scanner, file, masked, method.end(), bodyEnd,
          SIMPLE_REGISTRAR.matcher(masked), declaringType, result);
    }
  }

  /**
   * True when a local class named {@code JobBuilder} is declared
   * anywhere in this @Bean method's body — the guard declines the
   * WHOLE method, a deliberate SUPERSET of the JLS 6.3 declaration
   * scope (a local declared AFTER the call, or inside a nested block
   * not containing the call, still suppresses — javac-probed both
   * shapes bind to the import and hold REAL registrations, so this is
   * an over-decline in the safe direction; recorded as the guard's
   * bounded approximation). When the local IS in scope at the call
   * (the round-1 MAJOR shape) it shadows the import — JLS 6.3: the
   * use site lives inside the method, where a local class is in
   * scope; the class-level sites of the veto, extends-resolution and
   * arm-B callers instead take the memberTypeShadowsImport LOCAL
   * FILTER, because their use sites are outside any method body.
   * P2.15 post-implementation review MAJOR + round-2 MINOR.
   */
  private static boolean localRegistrarTypeInMethodBody(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if ("JobBuilder".equals(type.name())
          && scanner.isLocalType(file, type)
          && SourceMetadataScanner.methodContains(file, method, type.start())) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when the occurrence's innermost containing type is the @Bean
   * method's declaring type or one of its `$`-ancestors — the scopes the
   * composite binding primitive can walk. Anonymous bodies yield
   * {@code "unknown"} and local-class bodies yield
   * {@code pkg.Config$1Local}-style names, both outside — declined.
   * The ancestor branch is defensive, not load-bearing (any in-body
   * occurrence is at the declaring type or deeper).
   */
  private static boolean typeInDeclaringScope(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      int offset,
      String declaringType) {
    String siteType = scanner.typeContaining(file, offset);
    return declaringType.equals(siteType)
        || declaringType.startsWith(siteType + "$");
  }

  /**
   * True when a MEMBER type (never a LOCAL declaration at a
   * CLASS-LEVEL site — JLS 6.3: a local class is in scope only inside
   * its method, so it cannot shadow an import at a sibling
   * declaration; the local filter was added by #159 P2.15 F2 after a
   * method-local namesake wrongly suppressed a REAL veto — the
   * fabrication direction. A METHOD-BODY use site is different: a
   * same-method local IS in scope there, and the one such caller —
   * the quartz receiver arm — adds the positional guard
   * localRegistrarTypeInMethodBody) named {@code simpleName} is
   * declared within the enclosing chain of {@code typeName} — and
   * therefore shadows a same-named single-type import (JLS 6.4.1).
   * Shared by the receiver arm (JobBuilder, scoped to the @Bean
   * method's declaring type), the arm-B superclass resolution
   * (QuartzJobBean, scoped to the job type's enclosing chain), and
   * the veto spelling-shadow guard (ArcVetoScanning). Bounded to the
   * file's own declarations: an inherited member type from a
   * superclass is the inheritedMemberTypeShadowsImport arm.
   */
  static boolean memberTypeShadowsImport(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!simpleName.equals(type.name())
          || scanner.isLocalType(file, type)) {
        continue;
      }
      String enclosing = SourceMetadataScanner.typeDeclarations(file).stream()
          .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
          .max(java.util.Comparator.comparingInt(
              SourceMetadataScannerState.TypeInfo::start))
          .map(outer -> scanner.typeContaining(file, outer.start()))
          .orElse(null);
      if (enclosing == null) {
        continue;
      }
      // #242 round 17 (DFTI5): positional containment via the shared
      // helper — the former `startsWith(enclosing + "$")` test
      // misread a real top-level `Repo$X`-named type as nested.
      if (SourceMetadataScannerTextLayer12.ownerNestedInEnclosing(
          file, typeName, enclosing)) {
        return true;
      }
    }
    return false;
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
      String declaringType,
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
      // Simple arm only: a variable named JobBuilder in scope at the
      // call shadows the imported type (JLS 6.5 — parameters, locals,
      // fields via the composite primitive); and an occurrence inside
      // an anonymous or local-class body escapes that composite's
      // scope walk, so it declines conservatively (equality-or-ancestor
      // predicate; the descendant prefix would pass local-class
      // spellings and re-open the fabrication direction).
      if (receiver.groupCount() > 0
          && (scanner.hasVisibleValueNamed(file, "JobBuilder", receiver.start())
              || !typeInDeclaringScope(
                  scanner, file, receiver.start(), declaringType))) {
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
