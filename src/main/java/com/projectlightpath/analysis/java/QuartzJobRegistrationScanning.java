package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #94 §2: the Quartz job registration model. A job implementation is
 * a framework entrypoint only when its registration is OBSERVED at a
 * bounded registrar seam — a canonical Spring {@code @Bean} method,
 * declared in a Spring component, returning {@code org.quartz.JobDetail},
 * whose body contains {@code JobBuilder.newJob(X.class)}. The annotation
 * or implements clause alone is never entrypoint evidence: an unregistered
 * {@code Job} implementation is unreachable dead code, and a fact emitted
 * without proven registration would fabricate a reachability root (the
 * primary bug class; abstention is always the safe direction).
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
  private static final String QUARTZ_JOB_DETAIL = "org.quartz.JobDetail";
  private static final String QUARTZ_JOB_BUILDER = "org.quartz.JobBuilder";
  private static final String QUARTZ_JOB_EXECUTION_CONTEXT =
      "org.quartz.JobExecutionContext";

  /**
   * Qualified registrar receiver. The left guard rejects word characters,
   * dots, and {@code $} (a legal Java identifier part), so user-package
   * tails like {@code xorg.quartz.JobBuilder} and suffix overlaps like
   * {@code MyJobBuilder} never match.
   */
  private static final Pattern QUALIFIED_REGISTRAR = Pattern.compile(
      "(?<![\\w$.])org\\.quartz\\.JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /** Simple registrar receiver; requires the canonical explicit import. */
  private static final Pattern SIMPLE_REGISTRAR = Pattern.compile(
      "(?<![\\w$.])JobBuilder\\s*\\.\\s*newJob\\s*\\(");

  /** First-argument class literal inside the call's parentheses. */
  private static final Pattern CLASS_LITERAL_ARGUMENT = Pattern.compile(
      "\\(\\s*([A-Za-z_][\\w.$]*)\\s*\\.class\\b");

  /** Extracts the Quartz job entrypoints with their registrar sites. */
  static List<SourceMetadataScannerState.QuartzJobEntrypoint> quartzJobEntrypoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    if (framework != AnalysisContext.Framework.SPRING_BOOT) {
      return List.of();
    }
    List<SourceMetadataScannerState.RegistrarSite> sites = registrarSites(scanner);
    if (sites.isEmpty()) {
      return List.of();
    }
    List<SourceMetadataScannerState.QuartzJobEntrypoint> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        String entryMethodName = entryMethodName(scanner, file, type, typeName);
        if (entryMethodName == null) {
          continue;
        }
        String mechanism = entryMethodName.equals("execute")
            ? "QuartzJob" : "QuartzJobBean";
        List<SourceMetadataScannerState.RegistrarSite> matched = sites.stream()
            .filter(site -> jobNameMatches(site.jobType(), typeName))
            .toList();
        if (matched.isEmpty()) {
          continue;
        }
        SourceMetadataScannerState.MethodInfo entryMethod =
            entryMethod(scanner, file, typeName, entryMethodName).orElseThrow();
        result.add(new SourceMetadataScannerState.QuartzJobEntrypoint(
            new SourceMetadataScannerState.FrameworkEntrypointMethod(
                file, entryMethod, typeName, "quartz_job", mechanism,
                List.of(typeName + "#" + entryMethod.name())),
            matched));
      }
    }
    return List.copyOf(result);
  }

  /** Collects the canonical {@code JobBuilder.newJob(X.class)} registrar sites. */
  private static List<SourceMetadataScannerState.RegistrarSite> registrarSites(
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
        if (!scanner.springBeanAnnotation(file, method.annotationBlock())
            || method.returnType().isBlank()) {
          continue;
        }
        int declarationStart =
            SourceMetadataScanner.declarationStart(file, method.start());
        String declaringType = scanner.typeContaining(file, declarationStart);
        if (!scanner.springComponent(file, declaringType)) {
          continue;
        }
        if (!QUARTZ_JOB_DETAIL.equals(
            scanner.resolveReferenceType(
                    method.returnType(), file, declarationStart)
                .orElse(""))) {
          continue;
        }
        String source = file.source();
        if (method.end() < 1
            || method.end() - 1 >= source.length()
            || source.charAt(method.end() - 1) != '{') {
          continue;
        }
        int bodyEnd = SourceMetadataScanner.matchingDelimiter(
            source, method.end() - 1, '{', '}');
        if (bodyEnd < 0) {
          continue;
        }
        collect(scanner, file, masked, method.end(), bodyEnd,
            QUALIFIED_REGISTRAR.matcher(masked), result);
        if (canonicalBuilderImport) {
          collect(scanner, file, masked, method.end(), bodyEnd,
              SIMPLE_REGISTRAR.matcher(masked), result);
        }
      }
    }
    return List.copyOf(result);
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
      int spellingEnd = literal.end();
      result.add(new SourceMetadataScannerState.RegistrarSite(
          file,
          file.lineAt(receiver.start()),
          file.source().substring(receiver.start(), spellingEnd),
          jobType));
    }
  }

  /**
   * Returns the entry method name for one declared type, or null when the
   * entry gate declines: not a concrete non-local class, no static-member
   * evidence when nested, no canonical arm, or no own entry method with
   * the JobExecutionContext parameter shape. Arm B wins when both match.
   */
  private static String entryMethodName(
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
    String entryMethodName = armB ? "executeInternal" : "execute";
    return entryMethod(scanner, file, typeName, entryMethodName).isPresent()
        ? entryMethodName
        : null;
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
    int extendsIndex = SourceMetadataScanner.keywordIndex(header, "extends");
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
    return scanner
        .resolveKnownFrameworkType(superclass.get(0), file, Set.of(QUARTZ_JOB_BEAN))
        .filter(QUARTZ_JOB_BEAN::equals)
        .isPresent();
  }

  /**
   * The entry method declared by the type itself with exactly one
   * parameter resolving canonically to JobExecutionContext. An inherited
   * or differently-shaped overload is not followed.
   */
  private static Optional<SourceMetadataScannerState.MethodInfo> entryMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String entryMethodName) {
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!method.name().equals(entryMethodName)) {
        continue;
      }
      String declaringType = scanner.typeContaining(
          file, SourceMetadataScanner.declarationStart(file, method.start()));
      if (!declaringType.equals(typeName)) {
        continue;
      }
      List<SourceMetadataScannerState.Parameter> parameters =
          SourceMetadataScanner.parameters(file, method.parameters());
      if (parameters.size() != 1) {
        continue;
      }
      if (!QUARTZ_JOB_EXECUTION_CONTEXT.equals(
          scanner.resolveReferenceType(
                  parameters.get(0).type(), file, method.start())
              .orElse(""))) {
        continue;
      }
      return Optional.of(method);
    }
    return Optional.empty();
  }

  /**
   * True when the resolved registrar literal names the declared type:
   * either dialect directly, or the dotted spelling against the
   * {@code $}-joined declaration name.
   */
  private static boolean jobNameMatches(String resolved, String declaredType) {
    return declaredType.equals(resolved)
        || declaredType.replace('$', '.').equals(resolved);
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
