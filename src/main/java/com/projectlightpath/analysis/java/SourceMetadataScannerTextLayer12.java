package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer12 extends SourceMetadataScannerTextLayer11 {

  SourceMetadataScannerTextLayer12(AnalysisContext context) {
    super(context);
  }



  /** Extracts the outer return type, retaining generic arguments for producer matching. */
static String returnType(String declaration) {
    String cleaned = maskAnnotationArguments(stripComments(declaration))
        .replaceAll(STRIP_ANNOTATION_NAME, " ")
        .replaceAll("\\b(public|protected|private|static|final|synchronized|abstract|native|default|strictfp)\\b", " ")
        .trim();
    cleaned = compactGenericWhitespace(cleaned);
    if (cleaned.isBlank()) {
      return "";
    }
    String[] parts = cleaned.split("\\s+");
    return parts[parts.length - 1].trim();
  }

  /** Extracts exact source spellings for a bounded set of annotation names. */
static List<String> annotationSources(String block, List<String> names) {
    List<String> result = new ArrayList<>();
    for (String name : names) {
      result.addAll(annotationOccurrences(block, name).stream()
          .map(AnnotationOccurrence::source)
          .toList());
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

static boolean hasAnnotation(String block, String name) {
    return !annotationOccurrences(block, name).isEmpty();
  }

static List<AnnotationOccurrence> canonicalAnnotationOccurrences(
      SourceMetadataScanner scanner,
      InheritedShadowScope inheritedShadowScope,
      SourceFile file, String ownerTypeName, String block,
      String simpleName, Set<String> canonical, boolean headerScoped) {
    List<AnnotationOccurrence> occurrences = annotationOccurrences(block, simpleName);
    if (occurrences.isEmpty()) {
      return List.of();
    }
    boolean canonicalImport = importedTypes(simpleName, file).stream().anyMatch(canonical::contains);
    // #246 item B (the memberTypeShadowsImport pattern, JLS 6.4.1/6.3):
    // a simple spelling admits only when the name BINDS to the import
    // at the occurrence's scope. A MEMBER type with the annotation's
    // simple name shadows the single-type import inside its ENCLOSING
    // type's body — not file-wide (a namesake in a SIBLING type is out
    // of scope at the occurrence, the z23c10 rule) and not a
    // method-local namesake (in scope only inside its method; these
    // positions are headers/annotation blocks/parameter lists, outside
    // any body-local scope, the K90 discipline). ownerTypeName == null
    // means the caller's wrapper has no owner in hand: the guard is
    // SKIPPED and the path keeps its pre-#246 behavior (the recorded
    // wrapper residual — manifestations enumerated in PLAN-246 §B).
    //
    // #301 (PLAN-301 D5): INHERITED member types shadow the import too
    // (JLS 6.4.1 precedence: inherited member types sit ABOVE the
    // single-type import; the on-demand import is already structurally
    // weaker — a simple spelling admits only through a canonical
    // single-type import). The arm is selected by the caller's BLOCK
    // KIND, never the channel name: BODY (method parameter lists and
    // method annotation blocks) consults the owner's own inherited
    // members (IncludingSelf, JLS 6.3); HEADER (class-annotation
    // blocks — the veto site's recorded #226-legacy boundary,
    // class-level co-annotations, canonicalPathDeclared's two
    // class-header sites) consults only the ENCLOSING CHAIN
    // (JDK-4901280: the type's own superclass is being named or not
    // yet in scope at its own header). A null scanner keeps the
    // pre-#301 behavior (the wrapper residual, receipted in the
    // commit). PER-OCCURRENCE by construction: the qualified-canonical
    // pre-gate above admits a qualified spelling before this test can
    // blank it (the K222 whole-window-veto lesson), and a method
    // carrying both spellings keeps the qualified occurrence (K196).
    // The qualified-canonical arm carries its OWN root-scope guard
    // (JLS 6.5.2/6.5.5.1): a root that names an in-scope type binds
    // the qualified name THROUGH the type and is never the canonical
    // annotation — declined at the arm, never blanked from the window,
    // so a method carrying both spellings keeps the canonical
    // qualified occurrence. The guard reads the SITE scope
    // (inheritedShadowScope), never the simple-name guards'
    // headerScoped flag: callers like ArcVetoScanning.isArcVetoed
    // pass HEADER scope with headerScoped=false (the frozen
    // simple-name boundary), and a BODY-scoped member-shadow arm at a
    // class header would blank a qualified veto javac binds
    // (JDK-4901280) — a lost veto fabricates a bean. The simple-name
    // guards below keep headerScoped (the frozen boundary untouched).
    return occurrences.stream()
        .filter(occurrence -> (canonical.contains(annotationType(occurrence.source()))
                && QualifiedCanonicalResolution
                    .qualifiedCanonicalRootShadowVerdict(
                        scanner, file, ownerTypeName,
                        inheritedShadowScope == InheritedShadowScope.HEADER,
                        annotationType(occurrence.source()))
                    == QualifiedCanonicalResolution.Verdict.NONE)
            || annotationType(occurrence.source()).equals(simpleName) && canonicalImport
                // #246 §CR1 P1 (CR-1/CR-2, JLS 6.3): headerScoped swaps
                // the shadow scope for occurrences at a CLASS HEADER —
                // a member namesake's scope (the class BODY) does not
                // yet cover its own class header (JDK-4901280), so only proper
                // ANCESTOR scopes shadow there; method-body, parameter-list
                // and annotation-block occurrences keep the body scope
                // (the original guard, K133).
                && (ownerTypeName == null
                    || !(headerScoped
                        ? memberTypeShadowsImportForHeader(
                            file, simpleName, ownerTypeName)
                        : memberTypeShadowsImportFor(
                            file, simpleName, ownerTypeName))
                    && !inheritedMemberShadows(
                        scanner, inheritedShadowScope, file,
                        simpleName, ownerTypeName)))
        .toList();
  }

  /**
   * The #301 D5 inherited member-type shadow: BODY consults the owner's
   * own single-level inherited members plus the enclosing chain; HEADER
   * consults only the enclosing chain. A null scanner keeps the
   * pre-#301 behavior (the recorded wrapper residual).
   */
  private static boolean inheritedMemberShadows(
      SourceMetadataScanner scanner,
      InheritedShadowScope inheritedShadowScope,
      SourceFile file,
      String simpleName,
      String ownerTypeName) {
    if (scanner == null) {
      return false;
    }
    return InheritedMemberNames.inheritedMemberTypeNames(
            scanner, file, ownerTypeName,
            inheritedShadowScope == InheritedShadowScope.BODY)
        .contains(simpleName);
  }

  /**
   * #246 item B: the member-type-shadows-import guard, ENCLOSING-CHAIN
   * SCOPED: a member type named {@code simpleName} shadows the
   * single-type import at the occurrence only when its ENCLOSING type
   * is the occurrence's owner or an ancestor of it (the owner equals
   * the enclosing type, or the owner chain nests in it through
   * *POSITIONAL* containment — {@link #ownerNestedInEnclosing}, never
   * a {@code $}-name prefix: a real top-level type named
   * {@code Repo$X} is not nested inside {@code Repo}, K147). MEMBER-only
   * and LOCAL-EXCLUDED (the K90 discipline: a local class is in scope
   * only inside its method).
   */
  static boolean memberTypeShadowsImportFor(
      SourceFile file, String simpleName, String ownerTypeName) {
    for (SourceMetadataScannerState.TypeInfo type : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (enclosing == null) {
        continue;
      }
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)
          // The #443 D19/D20 enclosing-side IDENTITY tie — the
          // member's ACTUAL
          // enclosing declaration (by position) must contain the
          // owner. The K90 filter never excludes MEMBERS of local
          // classes (isLocalType is false for them), and a local's
          // `$`-ordinal render string-equals a literal-`$` type,
          // so the render alone lies (the render collision; the
          // owner is not inside the local, the shadow never
          // fires at javac).
          && enclosingPositionallyContainsOwner(file, type, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The #443 D19/D20 identity tie: true when the member's innermost
   * enclosing declaration by POSITION contains a declaration rendering
   * {@code ownerTypeName}. IDENTITY-
   * based, never count-based; a TOP-LEVEL namesake passes vacuously
   * (K154); straddle shapes DELIBERATELY over-shadow
   * (precision loss, never a false definite).
   */
  // REGISTERED RESIDUAL (#443 D19/D20, owner #431; transplant-
  // required): the no-encloser arm returns TRUE (the vacuous
  // top-level pass) — the cross-slice divergence is receipted on
  // #431; this transplant carries the predicate as-designed.
  // PROBE RECEIPT (S2a round-1 union, pinned 17.0.21.1+2): the
  // anyMatch is VACUOUS on its own motivating render-collision
  // shape — a local class L declared in Top renders
  // "p.Top$1L" at its own start (the ic3 $-ordinal), so the ENCLOSER
  // SELF-MATCHES (typeContaining(L.start)=="p.Top$1L" &&
  // L.start within [L.start,L.end)), and memberTypeShadowsImportFor
  // over a member of L with ownerTypeName "p.Top$1L" (a top-level
  // literal-$ type NOT in L's scope) reads TRUE — the false-shadow
  // direction. The fix is #431's (the self-match exclusion);
  // behavior unchanged here per the owner disposition.
  // PERF RECEIPT (#408-family): the double typeDeclarations
  // materialization + the per-owner typeContaining recompute is
  // quadratic-plus; the per-scanner memoization follow-up owns it.
  private static boolean enclosingPositionallyContainsOwner(
      SourceFile file, SourceMetadataScannerState.TypeInfo member,
      String ownerTypeName) {
    SourceMetadataScannerState.TypeInfo innermost = null;
    // RECEIPT (S2a round-1 union, LOW/maintainability): this
    // innermost-enclosing-declaration scan is byte-identical to
    // WildcardBindingUniverse.isDirectMemberOf's positional loop —
    // deliberately NOT deduplicated here (the shared helper would
    // cross the S2b slice boundary; receipted, not fixed).
    for (SourceMetadataScannerState.TypeInfo candidate
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (candidate.start() < member.start()
          && member.start() < candidate.end()
          && (innermost == null || candidate.start() > innermost.start())) {
        innermost = candidate;
      }
    }
    if (innermost == null) {
      return true;
    }
    final SourceMetadataScannerState.TypeInfo encloser = innermost;
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(owner ->
            SourceMetadataScanner.typeContaining(file, owner.start())
                .equals(ownerTypeName)
            && encloser.start() <= owner.start()
            && owner.start() < encloser.end());
  }

  /**
   * #347 (PLAN-347 §2.1): the STRICTLY LEVEL-SCOPED member consult for
   * the interleaved rung-2b/2 walk — true when the given level (by its
   * rendered containing name) declares a member type named
   * {@code simpleName}. Reuses the K90/implicit-class namesake
   * declarations and the enclosing-owner rendering of the whole-chain
   * consult verbatim, so the per-level hit set equals the single
   * consult's set on resolved chains (the subsumption receipt: a
   * namesake's enclosing owner matches exactly one chain level); a
   * LOCAL-class level never matches here (its members are themselves
   * classified local by {@code isLocalType} and excluded by the K90
   * filter — the consult at a local level is vacuous, the collect
   * flag carries the safety). The #443 D20 positional-identity
   * conjunct: the render equality PLUS the direct-member positional
   * identity — a member of a LOCAL class (whose `$`-ordinal render
   * string-equals a literal-`$` top-level level name) never
   * satisfies the level's member consult (the render-collision
   * discipline; the javadoc's K90-exemption claim did not cover
   * members-of-locals).
   */
  static boolean levelDeclaresMemberType(
      SourceFile file, String levelDeclaredName,
      int levelDeclarationStart, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo type
        : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (levelDeclaredName.equals(enclosing)
          && WildcardBindingUniverse.isDirectMemberOf(
              file, type, levelDeclaredName, levelDeclarationStart)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The namesake declarations of one simple name in the file — real
   * member/local declarations only (the K90 discipline: locals never
   * shadow an import at these class-level sites). Shared by both
   * shadow-scope variants (the CPD dedup of §CR1's lint gate).
   */
  private static java.util.List<SourceMetadataScannerState.TypeInfo> namesakeDeclarations(
      SourceFile file, String simpleName) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(type -> simpleName.equals(type.name())
            && !SourceMetadataScanner.isLocalType(file, type))
        .toList();
  }

  /**
   * The enclosing owner of one namesake declaration: the innermost
   * DECLARED outer type's computed owner, or — #246 §CR1 P11
   * (CR-13) — the IMPLICITLY declared class for a zero-depth member
   * of a compact file (file.typeName() IS the owner string
   * computeTypeContaining renders for containing-empty offsets;
   * identity by construction, round-2 fold 7; javac-probed, JLS 25
   * 6.4.1/7.1.5), or null for a genuine top-level declaration in an
   * ordinary file. Shared by both shadow-scope variants.
   */
  private static String namesakeEnclosingOwner(
      SourceFile file, SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
        .max(java.util.Comparator.comparingInt(
            SourceMetadataScannerState.TypeInfo::start))
        .map(outer -> SourceMetadataScanner.typeContaining(file, outer.start()))
        .orElseGet(() -> file.implicitClass()
            // #246 §CR3 S2 (CR 4901178628): an anonymous-CONTAINED
            // declaration is scoped to its anonymous body (JLS), never to
            // the implicit class — the fallback excludes it (the
            // compact-file Quarkus repro: the namesake borrowed the
            // implicit owner and killed the canonical runner at the file
            // root). Zero-depth member namesakes stay covered (k154).
            // The check reuses the isLocalType precedent (anonymousTypes()
            // noneMatch, inclusive both ends — no new layer seam).
            && SourceMetadataScannerFileExtracts.of(file).anonymousTypes()
                .stream().noneMatch(range ->
                    range.start() <= type.start() && type.start() <= range.end())
            ? file.typeName() : null);
  }

  /**
   * #246 §CR1 P1 (CR-1/CR-2, JLS 6.3): the HEADER-scoped form. A member
   * type's scope is the class BODY — the class's own annotation header
   * sits OUTSIDE it (JDK-4901280; javac-probed: a self-member namesake at
   * the class header binds the IMPORT), so at class-header occurrences
   * only namesakes whose ENCLOSING type is a PROPER ANCESTOR of the class
   * shadow the import: the self-member (enclosing == the class, or nested
   * in it) never fires here. Method-body/parameter occurrences keep the
   * body-scoped {@link #memberTypeShadowsImportFor} (K133).
   */
  static boolean memberTypeShadowsImportForHeader(
      SourceFile file, String simpleName, String ownerTypeName) {
    for (SourceMetadataScannerState.TypeInfo type : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (enclosing == null) {
        continue;
      }
      // JLS 6.3 (P1): the class's OWN members are out of scope at its
      // header — fire only when the occurrence's owner sits strictly
      // inside a PROPER ancestor (the self/nested-in-self shapes fail
      // the second conjunct). An implicit class folds in via P11: its
      // zero-depth members are body-scoped for BODY occurrences (the
      // k149b probe direction), never a proper-ancestor header here.
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)
          && !ownerNestedInEnclosing(file, enclosing, ownerTypeName)
          // The same #443 D19/D20 enclosing-side IDENTITY tie as the
          // body-scoped form (the identity tie is receipted VACUOUS on the local-class
          // render-collision shape, and the round-5 union trace shows it
          // can NEVER fire: the encloser self-matches the anyMatch and
          // ownerNestedInEnclosing short-circuits on name equality —
          // the false shadow over the colliding shape is LIVE at both
          // call sites (owner #431; the round-5 trace receipt). Removal
          // would widen the false-shadow direction, so the conjunct
          // stays for the non-colliding identity shapes it does bind.
          && enclosingPositionallyContainsOwner(file, type, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * #246 item B: positional containment, never a {@code $}-name prefix —
   * a REAL TOP-LEVEL type whose simple name CONTAINS {@code $} (a CU
   * may legally declare {@code Repo$X} beside {@code Repo}) is not
   * nested inside the other. The owner counts as nested only when its
   * OWN declaration position lies inside the enclosing type's
   * declaration span, LEFT-EDGE INCLUSIVE so owner == enclosing
   * (self-containment, the K133 shape) keeps firing. The name-to-
   * declaration resolution must be UNIQUE: a CU may hold a top-level
   * {@code Repo$X} AND a nested member rendering to the same containing
   * name, so ZERO or MULTIPLE matches are UNRESOLVABLE — fail closed
   * to the prefix test (the decline-safe direction).
   */
  static boolean ownerNestedInEnclosing(
      SourceFile file,
      String ownerTypeName,
      String enclosingName) {
    if (ownerTypeName.equals(enclosingName)) {
      return true;
    }
    java.util.List<SourceMetadataScannerState.TypeInfo> owners =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> SourceMetadataScanner.typeContaining(file, type.start())
                .equals(ownerTypeName))
            .toList();
    java.util.List<SourceMetadataScannerState.TypeInfo> enclosings =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> SourceMetadataScanner.typeContaining(file, type.start())
                .equals(enclosingName))
            .toList();
    if (owners.size() != 1 || enclosings.size() != 1) {
      return ownerTypeName.startsWith(enclosingName + "$");
    }
    SourceMetadataScannerState.TypeInfo owner = owners.get(0);
    SourceMetadataScannerState.TypeInfo enclosing = enclosings.get(0);
    return enclosing.start() <= owner.start() && owner.start() < enclosing.end();
  }

  /**
   * Checks a method declaration modifier without reading annotation arguments as
   * modifiers. #246 item F: the full C7vu5 chain — maskStringLiterals
   * interposed BETWEEN stripComments and maskAnnotationArguments (the
   * single shared modifier helper, every caller inherits). A two-literal
   * quote-state swallow could otherwise erase a REAL modifier between
   * the literals; literals inside annotation arguments were already
   * blanked by the argument mask, so the interposition can only restore
   * erased modifiers, never unmask new ones (K135).
   */
static boolean hasModifier(String block, String modifier) {
    // #238 seed S6: maskStringLiterals interposed BETWEEN
    // stripComments and the argument mask (the single shared modifier
    // helper — every caller inherits). Behavior-identical here: the
    // S0 internal chain already guarantees literal-safety — the
    // interposition is kept for provenance parity with the reference
    // state (external chains are idempotent-harmless, K132 pins the
    // invariants).
    String structural = maskAnnotationArguments(
        maskStringLiterals(stripComments(block == null ? "" : block)));
    // #246 §CR1 P3 (CR-5) + §CR2 Q2 (CR 4898901361): a TRUE
    // identifier boundary — \b treats '$' as a boundary, but '$' IS a
    // Java identifier part (JLS 3.8), so return types like T$static (a
    // nested class named $static, a legal identifier) falsely tripped
    // modifier checks and dropped real members. §CR2 Q2: \w is
    // ASCII-ONLY by default, so the [\w$] form missed UNICODE
    // identifier parts — a return type éstatic false-tripped the
    // same way. The javaIdentifierPart class covers BOTH ($ is
    // javaIdentifierPart=true; å, U+0301, U+00AD, U+200E receipted
    // in PLAN-246 §CR2; U+0000 unreachable — mask fills are spaces
    // only, a declared non-vector). Every hasModifier consumer
    // inherits; the 11-channel enumeration lives in PLAN-246 §CR1
    // P3; k151 + k160 pin both directions.
    return Pattern.compile("(?<!\\p{javaJavaIdentifierPart})" + Pattern.quote(modifier)
        + "(?!\\p{javaJavaIdentifierPart})").matcher(structural).find();
  }

  /**
   * Recognizes only the CDI producer annotation, not JAX-RS response
   * producers. #246 item B (ENCLOSING-SCOPED namesake completion): the
   * simple {@code @Produces} spelling admits only when the name BINDS
   * to the imported canonical annotation at the method's scope — a
   * MEMBER type named Produces shadows the SINGLE-TYPE import inside
   * its enclosing type's body ({@link #memberTypeShadowsImportFor},
   * JLS 6.4.1; a namesake in a SIBLING type is out of scope, the
   * z23c10 rule; K142). The ON-DEMAND import form is shadowed CU-WIDE
   * by any same-CU TOP-LEVEL type named Produces (JLS 6.4.1 — the
   * weakest declaration form; file-level scope is CORRECT for
   * top-level, K143) and by a same-package TOP-LEVEL namesake in
   * ANOTHER selected compilation unit on the WILDCARD-ONLY path (an
   * explicit canonical import stays authoritative over the cross-file
   * namesake, JLS 6.4.1). The QUALIFIED canonical spelling is not
   * shadow-proof: its ROOT must resolve to the package — a member
   * type named jakarta/javax in scope binds the qualified name
   * through itself instead (JLS 6.5.2/6.5.5.1 —
   * {@link QualifiedCanonicalResolution#qualifiedCanonicalRootShadowVerdict}).
   * The top-level arm uses anyMatch, NOT noneMatch: a file with NO
   * Produces declaration has an EMPTY stream and noneMatch returns
   * true vacuously, rejecting every valid
   * wildcard-import producer (the DDbGR inversion, K143's first half).
   */
  static boolean cdiProducerAnnotation(
      SourceMetadataScanner scanner, SourceFile file,
      String ownerTypeName, String block) {
    // #246 §CR1 P4 (CR-6): ONE import parser for both decisions —
    // importsCdiProducer tolerates whitespace before the ';' (its
    // own `\s*;` tail); the old substring check disarmed the guard on the spaced
    // spelling `import jakarta.enterprise.inject.* ;` and admitted a
    // non-CDI producer (k143b's receipt: the lookalike candidate formed).
    // The check also reads the literal-masked view — an in-literal import
    // string ("import ... ;" inside a method body) cannot arm the guard.
    // #300 CodeRabbit PR-#325 round-2 fold: the wildcard import spelling
    // is ws-tolerant to match importsCdiProducer — a spaced
    // `import jakarta . enterprise . inject . *;` must arm the shadow
    // term exactly like the compact one, or a top-level Produces type
    // would fail to disarm a spaced wildcard importer.
    // #302 D5 (REVIEW_302_3 finding 2): the LITERAL-KEYWORD regex is
    // DELETED — the wildcard arm delegates to the ONE tolerant parser
    // (TextLayer05.wildcardCdiImporter), so the keyword-internal
    // ignorable shapes stay consistent with importsCdiProducer BY
    // CONSTRUCTION (never two tolerances for one decision).
    boolean wildcardCdiImporter =
        SourceMetadataScannerTextLayer05.wildcardCdiImporter(file);
    boolean topLevelProduces = QualifiedCanonicalResolution
        .cuTopLevelTypeNamed(file, "Produces");
    // An INHERITED member type named Produces shadows BOTH import
    // paths at once (JLS 6.4.1: inherited member types sit ABOVE a
    // single-type import; BODY-scoped IncludingSelf — the producer
    // METHOD's declaring type is the owner, so the owner's own
    // single-level inherited members are in scope, JLS 6.3). An
    // unresolvable level contributes NO names (the shadow cannot
    // fire, the admit keeps its prior answer — never fabrication).
    // Multi-level and implements-clause namesakes stay the
    // FLPATH-5124 residual.
    // The owner null-guard is the wrapper residual's direction: a
    // null owner keeps the pre-guard admit (the guard is SKIPPED,
    // the same skip memberTypeShadowsImportFor's callers always had
    // for ownerless blocks; the null path is unreachable through
    // ownerTypeFor today).
    boolean shadowed = (ownerTypeName != null
        && memberTypeShadowsImportFor(file, "Produces", ownerTypeName))
        || (wildcardCdiImporter && topLevelProduces)
        // The CROSS-FILE same-package arm — wildcard-only (an explicit
        // canonical import stays authoritative over the namesake, the
        // helper's internal gate).
        || QualifiedCanonicalResolution
            .crossFileSamePackageNamesakeShadowsWildcard(
                wildcardCdiImporter, scanner, file)
        || (scanner != null && ownerTypeName != null
            && InheritedMemberNames.inheritedMemberTypeNames(
                scanner, file, ownerTypeName, true).contains("Produces"));
    // CodeRabbit round 1 (thread 4980952536): the occurrence search reads
    // the RAW block — a nested VALUE occurrence `@Carrier(@Produces)`
    // armed the admit (the K127h class). Mask the annotation arguments
    // before the search (a direct `@Produces` keeps its name token after
    // masking, so it still matches; the raw block stays unchanged for
    // every other consumer).
    String maskedBlock =
        SourceMetadataScanner.maskAnnotationArguments(block);
    return annotationOccurrences(maskedBlock, "Produces").stream()
        .map(AnnotationOccurrence::source)
        .map(SourceMetadataScanner::annotationType)
        .anyMatch(annotation -> (CDI_PRODUCER_ANNOTATIONS.contains(annotation)
                // The QUALIFIED canonical spelling counts as producer
                // evidence only when its ROOT resolves to the package
                // (JLS 6.5.2/6.5.5.1 — a member type named
                // jakarta/javax in scope binds the qualified name
                // through itself; the method is NOT a CDI producer).
                // A simple-name Produces shadow does NOT reach this
                // arm: the qualified spelling stays canonical.
                && QualifiedCanonicalResolution
                    .qualifiedCanonicalRootShadowVerdict(
                        scanner, file, ownerTypeName, false, annotation)
                    == QualifiedCanonicalResolution.Verdict.NONE)
            || annotation.equals("Produces") && importsCdiProducer(file)
                && !shadowed
                // A single-static import resolving to a member
                // annotation named Produces binds the simple name
                // ABOVE the on-demand import (JLS 6.4.1) — decline the
                // CDI admit (a resolved static FIELD named Produces
                // does not veto, JLS 6.5.2; the qualified spelling is
                // the contains arm above and never reaches here). A
                // single-type import of the same simple name beside
                // the static form is a JLS 7.5.1 compile-time error,
                // so the conjunct never sees a legal explicit-import
                // shape it could over-veto (k190's own receipt).
                && !(scanner != null
                    && MintArbitrationImportGuards.fileScoped(
                        scanner, file, "Produces", "staticProducesShadow",
                        () -> MintArbitration.staticImportShadowsSimpleName(
                            scanner, file, "Produces")))
                // A potentially relevant UNESCAPED import line the
                // bounded parsers DROPPED (a malformed body, or an
                // unterminated line at EOF) is never proof the simple
                // Produces is unshadowed — decline the admit.
                && !MintArbitration.unparsedImportMentions(scanner, file, "Produces")
                // DECLINE CORRECTION: the WILDCARD-DEPENDENT
                // admit declines on an escape-bearing requesting file —
                // the BLANKET view, mirroring the arbiter's own
                // always-run conjunct at wildcardSimpleNameAdmitted's
                // tail: an escape-folded
                // single-type import naming Produces is invisible to
                // every raw conjunct here (the relevance check, the
                // shadow arms, and the unparsed probe all read the
                // unfolded text), so the admit would mint a producer
                // whose binding an escaped import owns. The
                // wildcard-dependency is INLINED with the MEMOIZED
                // escape guard FIRST, for cost: the conjunct's OWN
                // added cost is zero on
                // escape-free files (the memoized guard short-circuits
                // before the explicit check; the arm's pre-existing
                // conjuncts — importsCdiProducer, unparsedImportMentions
                // — still run per occurrence exactly as before, and the
                // explicit check follows that same per-occurrence
                // shape, running only on escape-bearing files — the
                // rare lane); an explicit
                // canonical import is provable textually and stays
                // UNGATED (JLS 6.4.1). The QUALIFIED
                // contains arm consults QCR, whose own escape decline
                // (the facts-gated view, the consult's first conjunct)
                // owns that arm's fail-close. NO scanner-null gate: the
                // guard reads the
                // FILE's raw source, so the degradation call shape
                // fail-closes too. The over-decline is BY DESIGN (a
                // missed admit, never a false DEFINITE).
                && !(MintArbitrationImportGuards.unicodeEscapePresent(
                        scanner, file)
                    && wildcardCdiImporter
                    && !SourceMetadataScannerTextLayer05
                        .explicitCdiProducerImport(file)));
  }

static String selectedValue(String args, String attribute) {
    if (attribute == null) {
      String explicit = attributeValue(args, "value");
      return explicit == null ? args.trim() : explicit;
    }
    String selected = attributeValue(args, attribute);
    return selected == null ? "" : selected;
  }

static List<String> annotationArguments(String block, String name) {
    return annotationOccurrences(block, name).stream().map(AnnotationOccurrence::arguments).toList();
  }

  /** Resolves on-demand imports only against unambiguous scanned source types. */
  List<String> onDemandImportedTypes(String type, SourceFile sourceFile) {
    return onDemandImportedTypeNames(
        type,
        sourceFile,
        files().stream().map(SourceFile::typeName));
  }

  /** Resolves on-demand imports against the bounded set of known JDK types. */
static List<String> onDemandImportedJdkTypes(String type, SourceFile sourceFile) {
    return onDemandImportedTypeNames(type, sourceFile, KNOWN_JDK_TYPE_NAMES.stream());
  }

static Optional<List<String>> typeVariableBoundsInParameters(
      String parameters, String variable) {
    for (String parameter : splitTopLevelArguments(parameters)) {
      String normalizedParameter = stripLeadingTypeParameterAnnotations(parameter);
      Matcher declaration = Pattern.compile(
              "^\\s*" + Pattern.quote(variable) + "(?:\\s+extends\\s+(.+))?\\s*$")
          .matcher(normalizedParameter);
      if (!declaration.matches()) {
        continue;
      }
      if (declaration.group(1) == null) {
        return Optional.of(List.of());
      }
      return Optional.of(splitTypeIntersectionBounds(declaration.group(1)).stream()
          .map(SourceMetadataScanner::stripLeadingTypeParameterAnnotations)
          .filter(bound -> !bound.isBlank())
          .toList());
    }
    return Optional.empty();
  }

static List<String> parentSpellings(TypeInfo type, String header) {
    int extendsIndex = topLevelKeywordIndex(header, "extends");
    int implementsIndex = topLevelKeywordIndex(header, "implements");
    int permitsIndex = topLevelKeywordIndex(header, "permits");
    List<String> result = new ArrayList<>();
    if (type.kind().equals("interface")) {
      addInterfaceParents(result, header, extendsIndex, permitsIndex);
    } else {
      addClassParents(result, header, extendsIndex, implementsIndex, permitsIndex);
    }
    return result;
  }

static Optional<ForScope> forScopeAt(String source, int declaration, int opening) {
    int closing = matchingDelimiter(source, opening, '(', ')');
    if (closing < 0 || declaration <= opening || declaration >= closing) {
      return Optional.empty();
    }
    int semicolon = topLevelHeaderDelimiter(source, opening + 1, closing, ';');
    int colon = semicolon < 0
        ? topLevelHeaderDelimiter(source, opening + 1, closing, ':')
        : -1;
    if ((semicolon < 0 || declaration >= semicolon)
        && (colon < 0 || declaration >= colon)) {
      return Optional.empty();
    }
    int bodyStart = skipWhitespace(source, closing + 1);
    int bodyEnd = bodyStart < source.length() && source.charAt(bodyStart) == '{'
        ? matchingDelimiter(source, bodyStart, '{', '}')
        : statementEnd(source, bodyStart);
    return bodyEnd < 0
        ? Optional.empty()
        : Optional.of(new ForScope(opening, bodyStart, bodyEnd, semicolon < 0 && colon >= 0));
  }

static String dynamicTarget(String source, int offset, String symbol) {
    String literal = firstQuotedArgument(source, offset);
    if (symbol.equals("Class.forName") || symbol.equals("ClassLoader.loadClass")) {
      return (literal == null ? "unknown" : literal) + "#unknown";
    }
    if (symbol.equals("getDeclaredMethod") || symbol.equals("getMethod")) {
      return "unknown#" + (literal == null ? "unknown" : literal);
    }
    return "unknown#unknown";
  }
}
