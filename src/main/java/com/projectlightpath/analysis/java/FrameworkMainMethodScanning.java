package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Issue #84: classic-protocol main-method entrypoint extraction, marking
 * Quarkus runner usage. Extracted from FrameworkEntrypointScanning in #94
 * (PMD GodClass placement change — behavior identical).
 *
 * <p>Issue #165 adds the JEP 512 launch-protocol arm: under
 * {@code javaRelease >= 25}, non-classic main shapes (instance, no-arg,
 * non-public) are recognized from the javac index via
 * {@link JavacLaunchProtocol}.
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

  /** Extracts classic-protocol and JEP 512 launch-protocol main methods. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> mainMethods(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        // Shared precondition (the classic arm's own first gate): only
        // textual main candidates reach either arm. Without the name gate
        // the launch arm would correlate a non-main method against the
        // class's real main and mis-attribute the fact (review r1 BLOCKER).
        if (!method.name().equals("main") || !method.returnType().equals("void")) {
          continue;
        }
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        // Issue #211 (slice 5 of #197): javac's correlated member shape
        // is PRIMARY for the classic gate. A positively correlated
        // member's canonical shape decides classic eligibility (the
        // unchanged classicMain record — javac decides the GATE only);
        // a non-classic correlated shape falls straight to the launch
        // arm exactly as a textual-ladder rejection does. Every other
        // correlation outcome (flag off, no index, silenced build
        // failure, multi_type_file, comment_corrupted_parameters,
        // error_type_member, overload-group conflicts) keeps the #186
        // textual ladder, and member_absent declines only under the
        // owner-conditioned, name-level-conditioned seam below.
        String ownerType = scanner.ownerTypeFor(file, method);
        JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
            .correlatedMethod(file, ownerType, method);
        if (correlation.memberOptional().isPresent()
            && indexCompilesAtEstateRelease(scanner)) {
          JavacSourceSymbolIndex.MemberInfo member =
              correlation.memberOptional().orElseThrow();
          if (member.publicMember() && member.staticMember()
              && member.parameterTypes().equals(List.of("java.lang.String[]"))) {
            result.add(classicMain(file, method, declaringType,
                usesQuarkusRunner(scanner, file, method)));
          } else {
            SourceMetadataScannerState.FrameworkEntrypointMethod launchProtocol =
                launchProtocolMain(scanner, file, method, declaringType);
            if (launchProtocol != null) {
              result.add(launchProtocol);
            }
          }
          continue;
        }
        if (declinesOnMemberAbsence(scanner, file, ownerType, correlation)) {
          continue;
        }
        if (isClassicMain(scanner, file, method)) {
          result.add(classicMain(file, method, declaringType,
              usesQuarkusRunner(scanner, file, method)));
          continue;
        }
        SourceMetadataScannerState.FrameworkEntrypointMethod launchProtocol =
            launchProtocolMain(scanner, file, method, declaringType);
        if (launchProtocol != null) {
          result.add(launchProtocol);
        }
      }
    }
    return List.copyOf(result);
  }

  /** The classic-protocol fact record for one classic main method. */
  private static SourceMetadataScannerState.FrameworkEntrypointMethod classicMain(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType,
      boolean quarkusRunner) {
    return new SourceMetadataScannerState.FrameworkEntrypointMethod(
        file,
        method,
        declaringType,
        "main",
        quarkusRunner ? "quarkus" : "plain",
        quarkusRunner
            ? List.of("public static void main(String[])", "Quarkus.run(")
            : List.of("public static void main(String[])"));
  }

  /**
   * Issue #165: the JEP 512 launch-protocol arm, gated on the estate's
   * {@code javaRelease >= 25} so pre-25 estates keep the classic protocol.
   * Shape truth is the javac index's canonical member shape
   * ({@link JavacLaunchProtocol}), never a textual protocol regex; the arm
   * only fires for shapes the classic arm rejected, so a classic main keeps
   * its single classic fact.
   */
  private static SourceMetadataScannerState.FrameworkEntrypointMethod launchProtocolMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType) {
    if (scanner.context.javaRelease() < 25) {
      return null;
    }
    JavacSourceSymbolIndex.MemberInfo member =
        JavacLaunchProtocol.launchableMain(scanner, method, file, declaringType).orElse(null);
    if (member == null) {
      return null;
    }
    boolean quarkusRunner = usesQuarkusRunner(scanner, file, method);
    String spelling = JavacLaunchProtocol.shapeSpelling(member);
    return new SourceMetadataScannerState.FrameworkEntrypointMethod(
        file,
        method,
        declaringType,
        "main",
        quarkusRunner ? "jep512-quarkus" : "jep512",
        quarkusRunner ? List.of(spelling, "Quarkus.run(") : List.of(spelling));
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
    String maskedParameters = SourceMetadataScanner
        .maskAnnotationArguments(method.parameters()).trim();
    if (!scanner.commandLineRunnerParameters(method.parameters())
        && !C_STYLE_STRING_ARRAY.matcher(maskedParameters).matches()) {
      return false;
    }
    // Issue #165 appendix C (CodeRabbit round 6 finding 4): the classic
    // protocol's parameter must be java.lang.String[], and the textual
    // shape alone cannot tell a lookalike String — an explicit
    // single-type import of another String, or an in-scope declared type
    // named String (JLS 6.4.1: both beat the implicit java.lang on-demand
    // import) — from the real one. The same lookalike discipline the
    // runner spelling and the annotation mechanisms enforce; newly
    // reachable in compact files since the #165 crash fix.
    return resolvesToJavaLangString(scanner, file, method, maskedParameters);
  }

  /**
   * True when the simple {@code String} spelling of a classic main's
   * parameter resolves to {@code java.lang.String} in the declaring file:
   * the qualified {@code java.lang.String} spelling is self-identifying;
   * a METHOD type parameter named String (JLS 6.3 — javac-probed: the
   * shape compiles and the launcher rejects it, the parameter erasing to
   * {@code Object[]}) shadows; a SINGLE-STATIC-IMPORT naming String as
   * its last segment imports a shadowing type (the on-demand static
   * spelling never shadows — ambiguity error or classic); an IN-SCOPE
   * declared or inherited type named String shadows (checked BEFORE the
   * import, per CodeRabbit round 7 finding 5 — a canonical import does
   * not rescue a shadow); an explicit single-type import must then be
   * the canonical one (any other, or an ambiguous set, declines) — a
   * canonical import also beats a SAME-PACKAGE top-level String in
   * another compilation unit (j28b); with no import, a same-package
   * top-level String (issue #186) shadows the implicit java.lang
   * on-demand import and declines; only then does the implicit import
   * govern. Multi-level inheritance outside the lexical machinery's
   * followed set is a recorded residual.
   */
  private static boolean resolvesToJavaLangString(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String maskedParameters) {
    if (maskedParameters.contains("java.lang.String")) {
      return true;
    }
    if (methodDeclaresTypeParameterString(file, method)) {
      return false;
    }
    if (singleStaticImportNamesString(file)) {
      return false;
    }
    if (stringShadowedAtDeclarationSite(scanner, file, method)) {
      return false;
    }
    List<String> imported = scanner.importedTypes("String", file);
    if (!imported.isEmpty()) {
      return imported.size() == 1 && imported.get(0).equals("java.lang.String");
    }
    if (samePackageDeclaresTopLevelString(scanner, file)) {
      return false;
    }
    return true;
  }

  /**
   * True when another selected compilation unit of the SAME package
   * declares a TOP-LEVEL type named {@code String} (JLS 6.5: every
   * top-level type of the package's CUs is in scope, and JLS 6.4.1:
   * same-package beats the implicit java.lang on-demand import —
   * javac-probed: the main is not launchable). Deliberately DIVERGES
   * from the {@code resolveContractType} same-package arm's
   * {@code simpleTypeName} filter: that is the file's FIRST top-level
   * type, and a secondary top-level String (whose file-primary type is
   * something else) shadows identically — the candidate scan iterates
   * the declared TypeInfos and keeps unenclosed ones of any declaration
   * kind (class/interface/record/enum). A String NESTED inside another
   * same-package type is not in scope (j28c). Compact units are
   * skipped entirely ({@link #isCompactUnit} — their textual types are
   * members of the implicit class, and the implicit class itself does
   * not shadow a sibling CU, CodeRabbit PR #189 round 1, both shapes
   * javac-probed; j28g). Blank==blank package
   * equality is load-bearing: a compact receiver and a no-package
   * String.java share the unnamed package (j28f). The declaring file
   * itself is excluded for clarity only — its own top-level String is
   * already declined by {@code stringShadowedAtDeclarationSite} (j26).
   * Called only when no single-type import named String exists: a
   * canonical {@code import java.lang.String;} beats the same-package
   * type (j28b), so this arm sits AFTER the import branch.
   */
  private static boolean samePackageDeclaresTopLevelString(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    for (SourceMetadataScannerState.SourceFile other : scanner.files()) {
      if (other == file
          || !other.packageName().equals(file.packageName())
          || isCompactUnit(scanner, other)) {
        continue;
      }
      if (declaresTopLevelString(other)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when the file was routed as a compact source file (JEP 512,
   * the TextLayer07 routing conditions replicated exactly): its
   * textual types are MEMBERS of the implicitly declared class, not
   * top-level types of the package, so they never shadow a sibling
   * CU's main (CodeRabbit PR #189 round 1, javac-probed: a compact
   * Holder.java's member {@code class String} does not affect a
   * sibling App.java's classic main, which launches). The mirror
   * shape — a compact String.java whose IMPLICIT class is named
   * String — also launches (javac-probed: the implicit class does not
   * shadow java.lang.String for a sibling CU), so compact units are
   * skipped entirely.
   */
  private static boolean isCompactUnit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return CompactSourceFileDetection.implicitlyDeclaredClassName(file.path())
            != null
        && scanner.context.javaRelease() >= 25
        && file.packageName().isEmpty()
        && CompactSourceFileDetection.hasUnenclosedMethodDeclaration(
            JavaSourceText.maskStringLiterals(file.structuralSource()));
  }

  /**
   * True when the file declares an unenclosed (top-level) type named
   * {@code String}, of any declaration kind — the secondary-top-level
   * and enum shapes are the point (j28e), which a first-type
   * ({@code simpleTypeName}) filter would miss.
   */
  private static boolean declaresTopLevelString(
      SourceMetadataScannerState.SourceFile file) {
    for (SourceMetadataScannerState.TypeInfo candidate
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (candidate.name().equals("String")
          && !isEnclosedBy(candidate, file)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when the candidate type declaration sits inside another
   * declared type's body (JLS 6.5: only TOP-LEVEL types of the
   * package's compilation units are in scope at a sibling CU's main —
   * a String nested in another same-package type does not shadow,
   * j28c).
   */
  private static boolean isEnclosedBy(
      SourceMetadataScannerState.TypeInfo candidate,
      SourceMetadataScannerState.SourceFile file) {
    for (SourceMetadataScannerState.TypeInfo enclosing
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (enclosing.start() != candidate.start()
          && enclosing.start() <= candidate.start()
          && candidate.start() < enclosing.end()) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when the method's own type-parameter section names
   * {@code String} (JLS 6.3: in scope for the parameter types). Scanned
   * over the declaration header with comments stripped and annotation
   * arguments masked (a {@code <String>} inside an annotation argument
   * or a comment would false-positive); for a classic main's header the
   * only {@code <} is the type-parameter section (the return type is
   * void).
   */
  private static boolean methodDeclaresTypeParameterString(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String header = SourceMetadataScanner.maskAnnotationArguments(
        file.structuralSource().substring(
            method.start(),
            Math.min(method.start() + method.annotationBlock().length(),
                file.structuralSource().length())));
    return TYPE_PARAMETER_STRING.matcher(header).find();
  }

  private static final Pattern TYPE_PARAMETER_STRING =
      Pattern.compile("<\\s*String\\b");

  /**
   * True when the file single-static-imports a type named String (the
   * last import segment): such an import shadows java.lang.String
   * (javac-probed). The on-demand spelling ({@code import static x.*;})
   * never shadows and is deliberately not matched. A single-static
   * import of a static FIELD named String also matches — the textual
   * detection cannot distinguish type from field, a recorded safe
   * over-approximation.
   */
  private static boolean singleStaticImportNamesString(
      SourceMetadataScannerState.SourceFile file) {
    return SINGLE_STATIC_IMPORT_STRING.matcher(file.source()).find();
  }

  private static final Pattern SINGLE_STATIC_IMPORT_STRING =
      Pattern.compile("(?m)^\\s*import\\s+static\\s+[\\w.]+\\.String\\s*;");

  /**
   * True when a type named {@code String} is in scope at the method's
   * declaration site (JLS 6.3/6.4.1): a type whose body encloses the
   * declaration; a MEMBER type of any enclosing type (in scope throughout
   * the enclosing body — a sibling nested String of the declaring type
   * shadows, CodeRabbit round 7 finding 5); or a top-level type of the
   * compilation unit (in scope throughout the unit — in a compact file
   * these are the implicit class's members). A member type of a SIBLING
   * nested type is not in scope (finding 6: {@code Other.String} is not
   * visible at {@code App.main}); a member of a member
   * ({@code Inner.String} inside {@code Shadow}) is not in scope in the
   * outer body either.
   */
  private static boolean stringShadowedAtDeclarationSite(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    List<SourceMetadataScannerState.TypeInfo> declared =
        SourceMetadataScanner.typeDeclarations(file);
    List<SourceMetadataScannerState.TypeInfo> chain = declared.stream()
        .filter(type -> type.start() <= method.start()
            && method.start() < type.end())
        .sorted(java.util.Comparator.comparingInt(
            SourceMetadataScannerState.TypeInfo::start))
        .toList();
    java.util.Set<Integer> chainStarts = new java.util.HashSet<>();
    for (SourceMetadataScannerState.TypeInfo type : chain) {
      chainStarts.add(type.start());
    }
    for (SourceMetadataScannerState.TypeInfo candidate : declared) {
      if (!candidate.name().equals("String")) {
        continue;
      }
      if (chainStarts.contains(candidate.start())) {
        return true;
      }
      int enclosingStart = -1;
      for (SourceMetadataScannerState.TypeInfo other : declared) {
        if (other.start() != candidate.start()
            && other.start() <= candidate.start()
            && candidate.start() < other.end()
            && other.start() > enclosingStart) {
          enclosingStart = other.start();
        }
      }
      if (enclosingStart < 0 || chainStarts.contains(enclosingStart)) {
        return true;
      }
    }
    // Inherited member types: each enclosing chain type's inherited
    // members are in scope at the declaration (the existing lexical
    // machinery resolves extends AND implements, cross-file, with
    // accessibility checks — appendix D, shadow-space cells 2 and 4).
    for (String owner : chainTypeNames(scanner, file, chain)) {
      if (!scanner.inheritedMemberTypeCandidates(owner, "String", file)
          .isEmpty()) {
        return true;
      }
    }
    return false;
  }

  /** The rendered name of the enclosing chain, outermost first. */
  private static List<String> chainTypeNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      List<SourceMetadataScannerState.TypeInfo> chain) {
    if (chain.isEmpty()) {
      return List.of();
    }
    // Issue #191: the chain name joins the typeContaining spelling —
    // ONE name for the innermost type, which renders the full chain
    // (pkg.Outer$Inner, or Nested$Helper in an implicit-class file).
    // The previous flat fold could not express local-class ordinals
    // (Outer$L matched nothing in the declared-name set, so a local
    // class's inherited members were never consulted — j29j) and
    // resolved a compact member type's FLAT name against a same-named
    // real top-level type (j29h).
    return List.of(scanner.typeContaining(
        file, chain.get(chain.size() - 1).start()));
  }

  /**
   * Issue #211 (PLAN-211 §3.2): the owner-conditioned,
   * name-level-conditioned {@code member_absent} decline. The
   * correlation abstains member_absent (the name+kind+arity group is
   * empty), the owner key resolves to exactly one shape-usable index
   * type declared in the candidate's OWN file (the launch-arm owner
   * discipline, {@link JavacLaunchProtocol} — an owner-key miss keeps
   * the ladder: javac has no provable opinion about THIS declaration),
   * AND the owner's name-level member list is empty ({@code main}
   * under ANY kind or arity — a member existing outside the
   * correlation group means an arity/kind disagreement, where the
   * false-attribution derivation does not hold and the ladder
   * decides). Measured VACUOUS on constructible business input
   * (PLAN-211 §9-S5): the decline is protective, silent (no fact, no
   * diagnostic — R4, the launch-arm precedent), and the
   * {@code withSilencedEvidence} guard in the correlation already
   * protects build-failed indexes.
   */
  static boolean declinesOnMemberAbsence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      JavacCorrelation correlation) {
    if (correlation.abstentionOptional()
        .filter(evidence -> "member_absent".equals(evidence.code()))
        .isEmpty()) {
      return false;
    }
    return indexCompilesAtEstateRelease(scanner)
        && ownerResolvedInOwnFile(scanner, file, ownerType)
        && nameLevelMemberAbsent(scanner, ownerType);
  }

  /**
   * Whether the index compiled at the estate's java release (no
   * {@code release_clamped} degradation): a clamped compilation's
   * member shapes are not provable at the estate's language level —
   * newer-syntax units (compact source files at a runtime below 25)
   * poison sibling name resolution — so the classic gate declines to
   * the ladder. A degraded index degrades to today's behavior, never
   * to fact loss (the #211 coverage-lane lesson: JDK 17 lane,
   * release-25 estate).
   */
  private static boolean indexCompilesAtEstateRelease(
      SourceMetadataScanner scanner) {
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> !index.releaseClamped())
        .orElse(false);
  }

  /**
   * The launch-arm owner discipline: the owner key resolves to exactly
   * one shape-usable index type declared in the candidate's own file.
   */
  private static boolean ownerResolvedInOwnFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType) {
    if (ownerType == null || ownerType.isEmpty()) {
      return false;
    }
    java.nio.file.Path declarationFile =
        file.path().toAbsolutePath().normalize();
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> index.type(ownerType).stream()
            .filter(JavacFrameworkAnnotations::shapeIsUsable)
            .filter(type -> declarationFile.equals(type.file()))
            .count() == 1)
        .orElse(false);
  }

  /**
   * The name-level condition (round 6, finding 1): no index member
   * named {@code main} exists for the owner under any kind or arity.
   */
  private static boolean nameLevelMemberAbsent(
      SourceMetadataScanner scanner, String ownerType) {
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> index.members(ownerType, "main").isEmpty())
        .orElse(false);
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
