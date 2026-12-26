package com.projectlightpath.analysis.java;

/**
 * The mint arbiter's COMPETING-SUPPLIER and BINDABILITY arms,
 * extracted from {@link MintArbitration} as a PMD-forced placement
 * change (PR #370 round-7 gates: the GodClass metric — a
 * static-method home always sits near TCC 0, so each class stays
 * under the WMC threshold; behavior identical, receipted in the
 * commit message per the AGENTS placement rule).
 *
 * <p>The family answers what an on-demand import can SUPPLY (the
 * competing-wildcard guard: top-level public namesakes in imported
 * packages, static-on-demand holders' member types) and which
 * members a single-static import can BIND (the
 * staticness/accessibility predicates shared by the holder arms).
 */
final class MintArbitrationSuppliers {

  private MintArbitrationSuppliers() {}

  /**
   * The static-on-demand import probe (CodeRabbit round 1, thread
   * 5001512333 — conjunct (g)): the HOLDERS named by
   * {@code import static p.Holder.*;} lines. Same identifier classes
   * and inter-segment alternation as SINGLE_STATIC_IMPORT; the tail
   * is the on-demand star (an on-demand static import never SHADOWS
   * — JLS 6.4.1 — but its holder's MEMBER TYPES supply the simple
   * name, which conjunct (g) treats as a competing wildcard
   * supplier).
   */
  private static final java.util.regex.Pattern STATIC_ON_DEMAND_IMPORT =
      java.util.regex.Pattern.compile(
          "(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s+static\\s+"
              + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+"
              + "(?:\\s*+\\.\\s*+"
              + "[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)"
              + "\\s*+\\.\\s*+\\*\\s*+;");
  /**
   * Conjunct (g) — the competing wildcard supplier (CodeRabbit round
   * 1, thread 5001512333 — MAJOR): TRUE when a NON-canonical
   * on-demand import can SUPPLY an accessible type of the simple name
   * from the scan. Two flavors:
   * <ul>
   * <li>type-on-demand {@code import p.*;} — a scanned CU in package
   *     {@code p} declares a TOP-LEVEL type of the simple name that
   *     is PUBLIC (a package-private namesake cannot be supplied
   *     cross-package, JLS 6.5.5.1/6.6.1 — vetoing it would false-
   *     decline a compiling file; same-package namesakes already
   *     decline via conjunct (d));
   * <li>static-on-demand {@code import static p.Holder.*;} — the
   *     holder declares an ACCESSIBLE STATIC MEMBER type of the
   *     simple name (the {@link #holderMemberTypeCanBind} machinery;
   *     MEMBER-ONLY — a holder whose own simple name equals the
   *     marker with no member type of that name supplies nothing,
   *     the k202b guard);
   * <li>type-on-demand NAMING A TYPE {@code import p.Holder.*;}
   *     (thread 5009133096 follow-up + reply 5018904416 — LEGAL per
   *     JLS 7.5.2 PackageOrTypeName, javac-probed) — the named
   *     type's ACCESSIBLE member types are supplied REGARDLESS of
   *     staticness (the requireStatic=false variant; a non-static
   *     public member class ambiguates the canonical wildcard —
   *     k407). OWN DECLARED members only: 7.5.2 supplies nothing
   *     INHERITED (javac-probed P4 — "declared in"), so the variant
   *     skips the inherited arms and the unknown-superclass veto;
   *     both forms share the declaring-file scan, the
   *     duplicate-match fail-closed, and the hiding finality.
   * </ul>
   * The canonical FQNs' packages are EXCLUDED before the two
   * TYPE-on-demand supplier checks (k222/k230/k202/k202b/k203b
   * regression guards); the STATIC-on-demand arm consults its
   * holders UNFILTERED — canonical FQNs resolve against the
   * classpath only (no in-scan declaring file), and excluding them
   * there would REMOVE a fail-closed veto — the open-world
   * residual governs: a wildcard whose package/holder
   * is not in the scan cannot be proven to supply, so the marker
   * stays.
   */
  static boolean competingWildcardSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName, java.util.Set<String> canonicalFqns) {
    java.util.Set<String> canonicalPackages = new java.util.HashSet<>();
    for (String fqn : canonicalFqns) {
      canonicalPackages.add(fqn.substring(0, fqn.lastIndexOf('.')));
    }
    // Fresh-eyes hardening: the scanned package names as a Set — an
    // import whose package has NO scanned file cannot supply anything
    // (skip before the files() pass; the O(W x F) shape dies for the
    // no-supplier case, the common one).
    java.util.Set<String> scannedPackages = new java.util.HashSet<>();
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      scannedPackages.add(candidate.packageName());
    }
    if (typeOnDemandSupplierPresent(
            scanner, file, simpleName, canonicalPackages, scannedPackages)) {
      return true;
    }
    // CodeRabbit thread 5009133096 follow-up + reply 5018904416: a
    // type-on-demand spelling that NAMES A TYPE (import p.Holder.*;
    // where p.Holder is a class — LEGAL, JLS 7.5.2's PackageOrTypeName
    // names a type as well as a package) imports the named type's
    // ACCESSIBLE member types REGARDLESS of staticness (javac-probed:
    // a public inner class member resolves through it; the former
    // static-only predicate missed the non-static member class and
    // admitted an ambiguous use). Resolve the imported name as a TYPE
    // and check its accessible member types with the
    // requireStatic=false variant — a competing-supplier shape under
    // the fail-closed policy. An INERT class (no same-named member)
    // still admits; an unresolvable name stays the open-world
    // residual; the STATIC-on-demand arm below keeps the JLS 7.5.4
    // static-only predicate.
    for (String imported : SourceMetadataScanner.onDemandImportPackages(file)) {
      if (canonicalPackages.contains(imported)) {
        continue;
      }
      java.util.Optional<String> resolved =
          scanner.resolveReferenceType(imported, file);
      if (resolved.isEmpty()) {
        continue;
      }
      if (MintArbitrationHolders.holderMemberTypeCanBind(
              scanner, file, resolved.orElseThrow(), simpleName, false)) {
        return true;
      }
    }
    return staticOnDemandHolderSupplies(scanner, file, simpleName);
  }

  /**
   * Conjunct (g)'s static-on-demand holders arm (the S1a extraction;
   * PMD placement receipt): the {@code import static p.Holder.*;}
   * prefixes come facts-first from the Authority's ImportFacts (the
   * folded spelling exact; the single-static form and sentinels
   * excluded by the onDemand/static flags — k202b pins the vacuous
   * on-demand arm), the possessive regex the degradation lane,
   * byte-identical; the holder consult itself is unchanged.
   * Canonical FQNs are NOT filtered on this arm (the class javadoc
   * receipt above: excluding them would remove a fail-closed veto).
   */
  private static boolean staticOnDemandHolderSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    java.util.List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      for (PermitsAstIndex.ImportFact fact : facts) {
        if (fact.staticImport() && fact.onDemand() && !fact.errorSentinel()
            && holderSupplies(scanner, file, fact.qualifiedName(), simpleName)) {
          return true;
        }
      }
      // The union arm (a sentinel unit keeps the textual retain): the
      // possessive regex's malformed retains (an unresolvable holder
      // supplies — the open-world residual) stay; the keyword-dot
      // shape matches NEITHER arm (a sentinel is never a name —
      // k202c's receipt). The FOLDED on-demand sentinel (an escape
      // the regex cannot see) supplies through the facts arm's shape
      // check — the same folded-hole closure as the prefix view's
      // marker.
      if (facts.stream().anyMatch(
          fact -> sentinelSupplies(fact, file.source()))) {
        return true;
      }
      return SourceMetadataScannerFileExtracts.importSentinelPresent(file)
          && textualHolderSupplies(scanner, file, simpleName);
    }
    return textualHolderSupplies(scanner, file, simpleName);
  }


  /** A sentinel that supplies: folded (any escape — the precedence
   *  rule's over-abstain direction) or an unterminated star (the
   *  missing-semi shape; k202c's semicolon-terminated slice stays
   *  excluded). Shared by both supplier sites. */
  private static boolean sentinelSupplies(
      PermitsAstIndex.ImportFact fact, String source) {
    return fact.errorSentinel()
        && (fact.foldedSentinel(source)
            || unterminatedStar(fact, source));
  }

  /** An unterminated star-shaped static sentinel: the stripped slice
   *  contains a star tail without a closing semicolon (the
   *  missing-semi shape — no escape, no textual match; the
   *  under-supply residual). k202c's keyword-dot slice ends ';' and
   *  stays excluded. */
  private static boolean unterminatedStar(
      PermitsAstIndex.ImportFact fact, String source) {
    if (!fact.staticImport() || !fact.errorSentinel()
        || fact.start() < 0 || fact.end() <= fact.start()
        || fact.end() > source.length()) {
      return false;
    }
    String stripped = source.substring((int) fact.start(), (int) fact.end())
        .replaceAll("\\s+", "");
    return stripped.contains(".*") && !stripped.endsWith(";");
  }

  /** The textual arm of {@link #staticOnDemandHolderSupplies}: the
   *  malformed-retain matcher, shared by the degradation lane and the
   *  sentinel-present union. */
  private static boolean textualHolderSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    java.util.regex.Matcher matcher = STATIC_ON_DEMAND_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    while (matcher.find()) {
      if (holderSupplies(scanner, file,
              SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1)),
              simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * One holder's supply consult (the shared body of both lanes): the
   * holder spelling resolves CONTEXTUALLY from the requesting unit
   * (JLS 6.5.5.1); an unresolvable spelling
   * contributes nothing (the out-of-scan residual).
   */
  private static boolean holderSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String holder, String simpleName) {
    java.util.Optional<String> resolvedHolder =
        scanner.resolveReferenceType(holder, file);
    String matchName = resolvedHolder.isEmpty()
        ? holder : resolvedHolder.orElseThrow();
    return MintArbitrationHolders.holderMemberTypeCanBind(
        scanner, file, matchName, simpleName);
  }

  /**
   * Whether the candidate file's TOP-LEVEL type named simpleName is
   * PUBLIC — the accessibility filter of conjunct (g)'s type-on-demand
   * arm (a package-private namesake cannot be supplied cross-package,
   * JLS 6.5.5.1/6.6.1 — vetoing it would false-decline a compiling
   * file). The modifier header is the backward slice to the ACTUAL
   * {@code {};} boundary in the annotation-argument-masked view (the
   * k366-fixed shape: no floor, no file-start fallback). OCR
   * neutral-charter pass (7aec4baa, k416): a DUPLICATE per-file
   * namesake (two same-named top-level types in one file — illegal
   * input) vetoes FAIL-CLOSED — the first namesake's non-publicness
   * must not suppress a public second (the family standard; a
   * first-match take false-ADMITS).
   */
  static boolean publicTopLevelNamesakePresent(
      SourceMetadataScannerState.SourceFile candidate,
      String simpleName) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(
        candidate.structuralSource());
    boolean seenNamesake = false;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(candidate)) {
      if (simpleName.equals(type.name())
          // Round 7 follow-through: a SECONDARY top-level type's
          // typeContaining renders its OWN name (self-containment),
          // not the file's primary — top-level-ness is
          // enclosingType == null, which holds for the primary and
          // every secondary alike.
          && SourceMetadataScanner.enclosingType(candidate, type) == null) {
        if (seenNamesake) {
          return true;
        }
        seenNamesake = true;
        int boundary = type.start() - 1;
        while (boundary >= 0 && "{};".indexOf(masked.charAt(boundary)) < 0) {
          boundary--;
        }
        if (SourceMetadataScanner.hasModifier(
            masked.substring(boundary + 1, type.start()), "public")) {
          return true;
        }
        // Non-public first namesake: CONTINUE — the duplicate guard
        // (or a public later namesake) decides; only the loop's end
        // returns false.
      }
    }
    return false;
  }

  /**
   * The TYPE-ON-DEMAND arm of conjunct (g) (the PMD-forced
   * extraction): a non-canonical imported package carrying an
   * in-scan PUBLIC top-level namesake supplies the simple name. The
   * compact-skip and no-pre-filter receipts live inline.
   */
  private static boolean typeOnDemandSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      java.util.Set<String> canonicalPackages,
      java.util.Set<String> scannedPackages) {
    for (String imported : SourceMetadataScanner.onDemandImportPackages(file)) {
      if (canonicalPackages.contains(imported)
          || !scannedPackages.contains(imported)) {
        continue;
      }
      for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
        // OCR round 2 (finding 6): compact units are skipped
        // defensively (their members are never package-level types)
        // — UNREACHABLE via a legal import today (a compact unit is
        // unnamed-package only, and no import names the unnamed
        // package), receipted in the thread reply.
        if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
          continue;
        }
        // CodeRabbit round 7 (thread 5009133096): no primary-name
        // pre-filter — publicTopLevelNamesakePresent scans EVERY
        // top-level type of the file (a SECONDARY top-level type in
        // the imported package escapes the simpleTypeName check).
        if (candidate.packageName().equals(imported)
            && publicTopLevelNamesakePresent(candidate, simpleName)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * #340 CR1 (thread 4980952609): whether one matched member TYPE is
   * accessible and static from the requesting compilation unit. The
   * modifier text sits BEFORE the declaration keyword
   * ({@code TypeInfo.start()} anchors there), so the header is the
   * backward slice to the preceding statement boundary.
   * <ul>
   * <li>#340 CR3 (thread 4981861818): a member type IMMEDIATELY owned
   *     by an interface is implicitly PUBLIC (JLS §9) — the access
   *     decision applies it before the modifier arithmetic.
   * <li>#340 CR3 (thread 4981861823): a PROTECTED member type is
   *     accessible within the declaring package (JLS 6.6.1) — the
   *     same-package branch excludes only PRIVATE; cross-package
   *     package-private and protected stay inaccessible.
   * <li>#340 CR3 (thread 4981861837): a nested interface — annotation
   *     interfaces included, which render kind "interface" in the
   *     TYPE_DECLARATION kind group — is implicitly STATIC (JLS §9)
   *     with no static token; the matched type's own kind decides
   *     first, then the IMMEDIATE owner's (an enclosing interface
   *     makes its member types implicitly static too — the former
   *     any-containing probe over-accepted staticness for deeper
   *     nesting, an over-veto in the safe direction, now exact).
   * <li>Class-owned private members stay inaccessible in every
   *     package (the k350 negative control).
   * </ul>
   *
   * <p>#340 CR4 (thread 4983002782): the boundary scan runs over the
   * ANNOTATION-ARGUMENT-MASKED view — the mask is 1:1
   * length-preserving (comments, string-literal interiors, and
   * annotation argument interiors blanked; annotation NAME tokens
   * survive), so an annotation argument's braces ({@code
   * @SuppressWarnings({"unused"}) @interface ...}) never terminate
   * the modifier prefix, and the header keeps its access modifiers
   * for BOTH directions (losing {@code public} false-declines a
   * cross-package import; losing {@code private} false-vetoes a
   * same-package one). The same composition the
   * TextLayer11.typeAnnotationBlock sibling scan already uses; the
   * header text itself stays the ORIGINAL source at the same
   * offsets.
   *
   * <p>BOUNDARY SHAPE (S2a, #353 — CodeRabbit round-5 thread
   * 4983804708, verbatim: "Do not use file start when the boundary
   * search exceeds 500 characters."): the scan walks back to the
   * ACTUAL {@code {};} boundary in the masked view with NO floor and
   * NO file-start fallback — the reference's 500-char floor fell to
   * {@code boundary = 0} on long argument spans, and the resulting
   * header (everything from file start) carried ENCLOSING modifiers:
   * a private member type behind a 600-char {@code @SuppressWarnings}
   * argument false-vetoed a compiling import (k366 pins the fixed
   * admit). Identical to the {@code typeAnnotationBlock} shape.
   *
   * <p>OCR regression pass (2026-12-23): the former
   * {@code staticImportableMemberType} wrapper (the requireStatic=true
   * shorthand) is DELETED — zero callers since the requireStatic
   * refactor; THIS method is the one member-supply predicate (the
   * big receipt block above moved here from the wrapper).
   *
   * <p>CodeRabbit reply 5018904416 (thread 5009133096 follow-up): the
   * member-type supply predicate for BOTH on-demand import forms. JLS
   * 7.5.4 (static-on-demand) supplies ACCESSIBLE STATIC members only
   * ({@code requireStatic = true}, every pre-R4 caller); JLS 7.5.2
   * (type-on-demand naming a TYPE — legal since PackageOrTypeName)
   * supplies the named type's ACCESSIBLE member types REGARDLESS of
   * staticness ({@code requireStatic = false}; javac-probed under the
   * pinned Temurin 17: a {@code public class Inject {}} member of
   * {@code p.Holder} resolves through {@code import p.Holder.*;} and
   * AMBIGUATES a same-named canonical wildcard — the decline class;
   * a package-private member is NOT supplied cross-package — the
   * inaccessible control). The ACCESSIBILITY rule is identical in
   * both forms (JLS 6.6.1); only the staticness requirement differs.
   */
  static boolean memberTypeSuppliableToImport(
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      SourceMetadataScannerState.TypeInfo type,
      boolean requireStatic) {
    String source = holderFile.structuralSource();
    String masked = SourceMetadataScanner.maskAnnotationArguments(source);
    int boundary = type.start() - 1;
    while (boundary >= 0 && "{};".indexOf(masked.charAt(boundary)) < 0) {
      boundary--;
    }
    String header = source.substring(boundary + 1, type.start());
    boolean samePackage = holderFile.packageName()
        .equals(requestingFile.packageName());
    boolean accessible = enclosingTypeIsInterface(holderFile, type)
        || SourceMetadataScanner.hasModifier(header, "public")
        || (samePackage
            && !SourceMetadataScanner.hasModifier(header, "private"));
    if (!accessible) {
      return false;
    }
    if (!requireStatic) {
      return true;
    }
    if (SourceMetadataScanner.hasModifier(header, "static")) {
      return true;
    }
    // A nested interface (annotation interfaces included — they render
    // kind "interface"), a nested ENUM, and a nested RECORD are
    // implicitly static (JLS §9 / 8.9 — CodeRabbit round 1, thread
    // 500151624704); an immediately interface-owned member type is
    // too. Ordinary non-static member classes stay excluded.
    return "interface".equals(type.kind())
        || "enum".equals(type.kind())
        || "record".equals(type.kind())
        || enclosingTypeIsInterface(holderFile, type);
  }

  /**
   * Whether the member type's IMMEDIATE enclosing type is an
   * interface kind (#340 CR3, thread 4981861818 — "immediate
   * interface ownership"; annotation interfaces render kind
   * "interface" in the TYPE_DECLARATION kind group, so one kind check
   * covers both).
   */
  static boolean enclosingTypeIsInterface(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    SourceMetadataScannerState.TypeInfo enclosing =
        SourceMetadataScanner.enclosingType(file, type);
    return enclosing != null && "interface".equals(enclosing.kind());
  }

}
