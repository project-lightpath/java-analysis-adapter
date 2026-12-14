package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Issue #94 §2: the Quartz job registration model. A job implementation is
 * a framework entrypoint only when its registration is OBSERVED at a
 * bounded registrar seam — a canonical Spring {@code @Bean} method,
 * declared in a Spring component, returning {@code org.quartz.JobDetail},
 * whose body contains {@code JobBuilder.newJob(X.class)} (extracted by
 * {@link RegistrationCallSiteTextualScanning}, the #267 registry-c row
 * adapter). The annotation or implements
 * clause alone is never entrypoint evidence: an unregistered {@code Job}
 * implementation is unreachable dead code, and a fact emitted without
 * proven registration would fabricate a reachability root (the primary
 * bug class; abstention is always the safe direction).
 *
 * <p>Entry gate (arm A: {@code implements org.quartz.Job}, entry method
 * {@code execute}; arm B: {@code extends QuartzJobBean}, entry method
 * {@code executeInternal} — QuartzJobBean's {@code execute} is final and
 * dispatches there; arm B wins when both match). The declared type must be
 * a concrete, non-local class with static-member evidence when nested,
 * and the entry method must be declared by the type itself with exactly
 * one parameter resolving canonically to
 * {@code org.quartz.JobExecutionContext}.
 *
 * <p>Registrar matching is dialect-normalized: a class literal resolves to
 * the dotted spelling while declaring types render {@code $}-joined, so
 * both dialects are compared (the {@code JavacReflectionArguments}
 * precedent for textual-dialect unification).
 */
final class QuartzJobRegistrationScanning {

  private static final String QUARTZ_JOB = "org.quartz.Job";
  private static final String QUARTZ_JOB_BEAN =
      "org.springframework.scheduling.quartz.QuartzJobBean";
  private static final String QUARTZ_JOB_EXECUTION_CONTEXT =
      "org.quartz.JobExecutionContext";

  /** Extracts the Quartz job entrypoints with their registrar sites. */
  static List<SourceMetadataScannerState.QuartzJobEntrypoint> quartzJobEntrypoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    if (framework != AnalysisContext.Framework.SPRING_BOOT) {
      return List.of();
    }
    List<SourceMetadataScannerState.RegistrarSite> sites =
        RegistrationCallSiteTextualScanning.registrarSites(scanner);
    if (sites.isEmpty()) {
      return List.of();
    }
    List<SourceMetadataScannerState.QuartzJobEntrypoint> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        // #246 §CR1 P12 (CR-14): a class declared INSIDE an anonymous
        // body reports the anonymous marker as its owner. Left ungated,
        // jobNameMatches' dotted-form build strips the assumed package
        // prefix off the marker ("anonymous".substring(pkg+1) ->
        // e.g. "nonymous") and ALIASES it onto a REAL registrar-named
        // job (probe-verified arithmetic; the marker also reaches the
        // entrypoint fact symbol through the computed owner). The
        // anonymous-owner decline kills the aliasing; the real job and
        // the open-world display paths are untouched (k155). The
        // substring(package+1) boundary hazard in jobNameMatches keeps
        // its guarding comment there.
        if (SourceMetadataScanner.isAnonymousOwner(typeName)) {
          continue;
        }
        SourceMetadataScannerState.MethodInfo entryMethod =
            entryMethod(scanner, file, type, typeName);
        if (entryMethod == null) {
          continue;
        }
        List<SourceMetadataScannerState.RegistrarSite> matched = sites.stream()
            .filter(site -> jobNameMatches(site.jobType(), typeName, file))
            .toList();
        if (matched.isEmpty()) {
          continue;
        }
        String entryMethodName = entryMethod.name();
        String mechanism = entryMethodName.equals("execute")
            ? "QuartzJob" : "QuartzJobBean";
        result.add(new SourceMetadataScannerState.QuartzJobEntrypoint(
            new SourceMetadataScannerState.FrameworkEntrypointMethod(
                file, entryMethod, typeName, "quartz_job", mechanism,
                List.of(typeName + "#" + entryMethod.name())),
            matched));
      }
    }
    return List.copyOf(result);
  }

  /**
   * Returns the entry method for one declared type, or null when the
   * entry gate declines: not a concrete non-local class, no static-member
   * evidence when nested, no canonical arm, or no own entry method with
   * the JobExecutionContext parameter shape. Arm B wins when both match.
   */
  private static SourceMetadataScannerState.MethodInfo entryMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    boolean shape = "class".equals(type.kind())
        && !scanner.isLocalType(file, type)
        && !SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "abstract")
        && hasStaticMemberEvidence(file, type);
    if (!shape) {
      return null;
    }
    boolean armB = extendsQuartzJobBean(scanner, file, type, typeName);
    boolean armA = !armB
        && scanner.implementsNamedInterface(file, typeName, QUARTZ_JOB);
    if (!armA && !armB) {
      return null;
    }
    return entryMethod(scanner, file, typeName,
        armB ? "executeInternal" : "execute");
  }

  /**
   * True when the extends-clause superclass spelling resolves canonically
   * to {@code org.springframework.scheduling.quartz.QuartzJobBean}. The
   * extends arm only: with no extends clause there is no arm-B candidate
   * (parentSpellings element 0 would then be the first interface).
   */
  private static boolean extendsQuartzJobBean(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    // The extends index must be depth-aware (topLevelKeywordIndex): a
    // type-parameter bound's `extends` precedes the superclass clause and
    // would shadow it — implementation-review round 1, finding 2.
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      return false;
    }
    int from = extendsIndex + "extends".length();
    int implementsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", from);
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = implementsIndex >= 0
        ? implementsIndex
        : permitsIndex >= 0 ? permitsIndex : header.length();
    List<String> superclass = SourceMetadataScanner.typeNames(
        header.substring(from, end));
    if (superclass.isEmpty()) {
      return false;
    }
    String spelling = superclass.get(0);
    // A SIMPLE superclass spelling binds to an enclosing member type —
    // or to a member INHERITED into an enclosing type (JLS 6.4.1 /
    // 6.3: members inherited by an enclosing type are in scope at the
    // clause, same-level inheritance edge; the P2.15 post-implementation
    // round-2 MAJOR: an inherited namesake FABRICATED arm-B facts before
    // this arm was wired) — before the import; when such a member
    // shadows the import in this type's scope, the extends clause does
    // not reach the Spring base class and arm B declines. A qualified
    // spelling is unambiguous.
    if (spelling.indexOf('.') < 0
        && (SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
                file, "QuartzJobBean", typeName)
            || InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
                scanner, file, "QuartzJobBean", typeName))) {
      return false;
    }
    return scanner
        .resolveKnownFrameworkType(spelling, file, Set.of(QUARTZ_JOB_BEAN))
        .filter(QUARTZ_JOB_BEAN::equals)
        .isPresent();
  }

  /**
   * The entry method declared by the type itself with exactly one
   * parameter resolving canonically to JobExecutionContext. An inherited
   * or differently-shaped overload is not followed.
   */
  private static SourceMetadataScannerState.MethodInfo entryMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String entryMethodName) {
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!method.name().equals(entryMethodName)
          || !declaringTypeOf(scanner, file, method).equals(typeName)) {
        continue;
      }
      List<SourceMetadataScannerState.Parameter> parameters =
          SourceMetadataScanner.parameters(file, method.parameters());
      if (parameters.size() == 1
          && QUARTZ_JOB_EXECUTION_CONTEXT.equals(
              scanner.resolveReferenceType(
                      parameters.get(0).type(), file, method.start())
                  .orElse(""))) {
        return method;
      }
    }
    return null;
  }

  /** The method's declaring type, with the declarationStart normalization. */
  private static String declaringTypeOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    return scanner.typeContaining(
        file, SourceMetadataScanner.declarationStart(file, method.start()));
  }

  /**
   * True when the resolved registrar literal names the declared type:
   * either dialect directly, or the dotted spelling against the
   * declaration's dotted form. The dotted form is built from the file's
   * package name so literal dollar signs in package identifiers are
   * preserved — a blind {@code replace('$','.')} would conflate a
   * {@code demo$jobs} package with the unrelated {@code demo.jobs}
   * package and fabricate a root for the unregistered namesake (Z36).
   */
  // #246 §CR1 P12: the dotted build's substring(packageName.length()+1)
  // is a BOUNDARY HAZARD for non-package spellings (the anonymous marker
  // would strip to a colliding suffix) — guarded by the caller's
  // isAnonymousOwner decline, never by arithmetic here.
  private static boolean jobNameMatches(
      String resolved, String declaredType,
      SourceMetadataScannerState.SourceFile file) {
    if (declaredType.equals(resolved)) {
      return true;
    }
    String packageName = file.packageName();
    String dotted = packageName.isEmpty()
        ? declaredType.replace('$', '.')
        : packageName + "." + declaredType
            .substring(packageName.length() + 1).replace('$', '.');
    return dotted.equals(resolved);
  }

  /**
   * True when a nested declaration is effectively static (the
   * {@code hasStaticMemberEvidence} treatment re-expressed; the record arm
   * is unreachable here because the entry gate requires kind "class" —
   * kept out deliberately, the class-only gate declines records first).
   */
  private static boolean hasStaticMemberEvidence(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return !isNestedDeclaration(file, type)
        || SourceMetadataScanner.hasModifier(
            SourceMetadataScanner.typeAnnotationBlock(file, type.start()), "static")
        || isImmediatelyEnclosedByInterface(file, type);
  }

  /** True when the declaration sits inside another type's body. */
  private static boolean isNestedDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  /** True when the innermost enclosing declaration is an interface (JLS 9.5). */
  private static boolean isImmediatelyEnclosedByInterface(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
        .max(java.util.Comparator.comparingInt(
            SourceMetadataScannerState.TypeInfo::start))
        .map(outer -> "interface".equals(outer.kind()))
        .orElse(false);
  }

  private QuartzJobRegistrationScanning() {}
}
