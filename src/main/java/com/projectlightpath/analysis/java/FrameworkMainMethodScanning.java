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
        if (SourceMetadataScanner.isAnonymousOwner(declaringType)) {
          // #246 item A: an anonymous class never mints under the
          // bounded model — but a classic-shaped main IS genuinely
          // launchable (CR-12's probe: App$1 runs and exits 0), so
          // THAT coverage loss must be VISIBLE per AGENTS (§CR1 P10):
          // the record carries the path and line out to the facts'
          // visibility section (NOT scan.diagnostics(): the isUnique
          // blast radius). The mint decline itself stays in both
          // shapes (k148/k157 pin the no-fact half).
          // #246 §CR3 S1 (CR 4901178623): the launchability claim is
          // gated on the FULL classic shape — isClassicMain VERBATIM
          // (public + static + the String[] parameter shape + the
          // String resolution). A non-launch-shaped anonymous main
          // declines silently: nothing real was lost, so no record.
          // Residual: a JEP-512 instance-main in an anon body at
          // javaRelease>=25 under-records (the channel is <25-scoped).
          if (isClassicMain(scanner, file, method)) {
            scanner.noteDeclinedDeclaration(file.displayPath(), method.line(),
                "main method in an anonymous body declined "
                    + "(launchable as Outer$1 in the JVM, unnameable in "
                    + "the bounded model)");
          }
          continue;
        }
        emitMain(scanner, file, method, declaringType, result);
      }
    }
    return List.copyOf(result);
  }

  /**
   * The classic/launch decision and emission for one main candidate.
   * Issue #211 (slice 5 of #197): javac's correlated member shape is
   * PRIMARY for the classic gate — the decision ladder lives in
   * {@link JavacMainMethodAuthority} (the #94 extraction precedent);
   * every decline/abstention path keeps the #186 textual ladder.
   */
  private static void emitMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType,
      List<SourceMetadataScannerState.FrameworkEntrypointMethod> result) {
    String ownerType = scanner.ownerTypeFor(file, method);
    JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
        .correlatedMethod(file, ownerType, method);
    switch (JavacMainMethodAuthority.decide(
        scanner, file, ownerType, correlation, method)) {
      case CLASSIC -> result.add(classicMain(file, method, declaringType,
          usesQuarkusRunner(scanner, file, method)));
      case LAUNCH_ONLY -> addLaunchProtocol(scanner, file, method, declaringType, result);
      case DECLINE -> {
        // The owner-resolved member_absent false attribution: no fact,
        // no diagnostic (R4, the launch-arm precedent).
      }
      case LADDER -> emitTextual(scanner, file, method, declaringType, result);
    }
  }

  /** The pre-#211 textual ladder arm: classic first, then launch. */
  private static void emitTextual(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType,
      List<SourceMetadataScannerState.FrameworkEntrypointMethod> result) {
    if (isClassicMain(scanner, file, method)) {
      result.add(classicMain(file, method, declaringType,
          usesQuarkusRunner(scanner, file, method)));
      return;
    }
    addLaunchProtocol(scanner, file, method, declaringType, result);
  }

  /** Emits the JEP 512 launch-protocol fact when the shape is launchable. */
  private static void addLaunchProtocol(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType,
      List<SourceMetadataScannerState.FrameworkEntrypointMethod> result) {
    SourceMetadataScannerState.FrameworkEntrypointMethod launchProtocol =
        launchProtocolMain(scanner, file, method, declaringType);
    if (launchProtocol != null) {
      result.add(launchProtocol);
    }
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
    // CR-5 (#266): the shared parameters() normalization now folds a
    // C-style trailing [] on the parameter name into the type, so the
    // commandLineRunnerParameters String[] check covers that variant
    // everywhere (the former exact-shape arm here and its
    // CommandLineRunner-keeps-its-behavior boundary are retired —
    // both lanes see the same normalized shape).
    if (!scanner.commandLineRunnerParameters(method.parameters())) {
      return false;
    }
    String maskedParameters = SourceMetadataScanner
        .maskAnnotationArguments(method.parameters()).trim();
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
    return CompactSourceFileDetection.isCompactUnit(scanner.context, file);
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
   * (JLS 6.4.1, javac-probed). The facts lane is primary — folded
   * spellings ({@code Strin\u0067}) shadow and string-literal
   * lookalikes never false-positive on it; the raw-source regex is
   * the degradation lane AND the sentinel-present retain arm —
   * line-anchored over the RAW source, so a string-literal lookalike
   * CAN false-positive the retain (decline direction, never
   * exceeding the receipted pre-S1a baseline). The on-demand
   * spelling ({@code import static x.*;}) never shadows (JLS 6.4.1
   * gives shadowing to single static imports only — the shape is
   * excluded from the retain arm by its own regex). A single-static
   * import of a static FIELD named String also matches — parse-only
   * cannot distinguish type from field, a recorded safe
   * over-approximation.
   */
  private static boolean singleStaticImportNamesString(
      SourceMetadataScannerState.SourceFile file) {
    // Facts-first — the Authority's
    // ImportFacts carry the folded spelling the regex cannot see; a
    // sentinel or on-demand static import never shadows (the javadoc's
    // over-approximation note stays: parse-only cannot distinguish a
    // field named String). The regex over the raw source stays the
    // degradation lane, byte-identical.
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      if (singleStaticStringFact(facts)) {
        return true;
      }
      // The union arm (a sentinel unit keeps the textual retain).
      return SourceMetadataScannerFileExtracts.importSentinelPresent(file)
            && !SourceMetadataScannerFileExtracts.foldedSentinelPresent(file)
          && SINGLE_STATIC_IMPORT_STRING.matcher(file.source()).find();
    }
    // The incomplete-coverage union: the raw index keeps the folded
    // admits the textual arm cannot see; the retains stay textual.
    return singleStaticStringFact(
            SourceMetadataScannerFileExtracts.uncoveredIndexImports(file))
        || SINGLE_STATIC_IMPORT_STRING.matcher(file.source()).find();
  }

  /** The facts arm of {@link #singleStaticImportNamesString} — the
   *  shared filter over either list (null-safe). */
  private static boolean singleStaticStringFact(
      List<PermitsAstIndex.ImportFact> facts) {
    if (facts == null) {
      return false;
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.staticImport() && !fact.onDemand() && !fact.errorSentinel()
          && fact.qualifiedName().endsWith(".String")) {
        return true;
      }
    }
    return false;
  }

  private static final Pattern SINGLE_STATIC_IMPORT_STRING =
      Pattern.compile("(?m)^\\s*import\\s+static\\s+[\\w.]+\\.String\\s*;");

      /**
   * #246 §CR4 U1 (CR 4901957378): a member type of an anonymous class
   * is in scope ONLY within that anonymous body (JLS 6.3). The shadow
   * chains above hold only NAMED declared types — anonymous bodies are
   * not TypeInfos — so without this filter a String declared in a
   * SIBLING anonymous body computes its enclosing to the shared named
   * type and false-shadows this main, skipping the §CR3-S1
   * launchability note for a genuinely launchable main (CR's Corretto
   * probe: Holder$2 launches).
   *
   * <p>Filter: the INNERMOST anonymous range containing the candidate,
   * via {@code anonymousTypeContaining} (the plan-review R4-F1 pin —
   * an any-range version lets a String member of inner anon {@code C}
   * shadow a main in outer {@code A}'s body outside {@code C}); the
   * candidate shadows only if the METHOD is inside that same innermost
   * range. String members of the main's OWN body survive in both
   * declaration orders (member scope is position-independent —
   * R4-F2's tripwire).
   *
   * <p>Named residuals (#243 link, RESOLUTION-246 §CR4): local-class
   * Strings inside anonymous bodies (the enclosing arm still resolves
   * their enclosing to the named type — false shadow, silent note
   * under-record); an anonymous class inheriting a member String from
   * its supertype is under-shadowed (the chain holds only declared
   * types).
   */
  private static boolean anonymousScopeExcludesCandidate(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo candidate,
      SourceMetadataScannerState.MethodInfo method) {
    SourceMetadataScannerState.AnonymousType anon =
        SourceMetadataScannerTextLayer15.anonymousTypeContaining(
            file, candidate.start());
    return anon != null
        && !(anon.start() <= method.start() && method.start() <= anon.end());
  }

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
      // #246 §CR4 U1 (CR 4901957378): anonymous-scope filter — see
      // anonymousScopeExcludesCandidate (the PMD placement move:
      // behavior identical, documented in the GREEN commit message).
      if (anonymousScopeExcludesCandidate(file, candidate, method)) {
        continue;
      }
      if (stringCandidateShadows(declared, candidate, chainStarts)) {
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

  /**
   * Arm evaluation for one surviving String candidate (#246 §CR4 U1:
   * extracted from stringShadowedAtDeclarationSite for the PMD
   * complexity ceiling — behavior identical, the placement documented
   * in the GREEN commit message). Arm 1: the candidate itself is on
   * the method's enclosing chain. Arm 2: the candidate's INNERMOST
   * enclosing declared type is on the chain (or there is none — a
   * top-level String shadows everywhere in the CU).
   */
  private static boolean stringCandidateShadows(
      List<SourceMetadataScannerState.TypeInfo> declared,
      SourceMetadataScannerState.TypeInfo candidate,
      java.util.Set<Integer> chainStarts) {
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
    return enclosingStart < 0 || chainStarts.contains(enclosingStart);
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
    // #246 item B (ENCLOSING-SCOPED, the memberTypeShadowsImport
    // pattern): a MEMBER type named Quarkus shadows the single-type
    // import only inside its enclosing type's body (JLS 6.4.1/6.3;
    // a namesake in a SIBLING type is out of scope at the usage, the
    // z23c10 rule).
    String runnerOwner = scanner.typeContaining(
        file, scanner.declarationStart(file, method.start()));
    // The #267 shared simple-receiver guards (implementation-review
    // round 1 MAJOR: the sibling-site sweep — the quartz folds must not
    // stay site-scoped): a same-CU TOP-LEVEL namesake + the canonical
    // import is a JLS 7.5.1 compile-time conflict (uncompilable source,
    // declined); and a LAMBDA parameter named Quarkus anywhere in the
    // body makes the whole-body simple arm decline — a deliberate
    // SUPERSET of the JLS 6.3 lambda-body scope (this path has no
    // composite scope walk, and the pinned cell's call sits OUTSIDE the
    // lambda body, so the decline is an over-decline in the safe
    // direction, not a fabrication fix — follow-up #277).
    if (!scanner.importedTypes("Quarkus", file).contains("io.quarkus.runtime.Quarkus")
        || SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Quarkus", runnerOwner)
        || RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, "Quarkus")
        || RegistrationCallSiteTextualScanning.lambdaParameterNamesake(body, "Quarkus")) {
      return false;
    }
    return QUARKUS_RUN_SIMPLE.matcher(body).find();
  }
}
