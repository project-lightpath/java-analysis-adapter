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
    // #340 CR2 (thread 4981606934): the qualified-canonical arm now
    // carries its OWN root-scope guard — a root that names an
    // in-scope type is declined at the arm (never blanked from the
    // window); the K196 both-spellings behavior keeps the CANONICAL
    // qualified occurrence (the simple conjunct's guards are
    // untouched).
    return occurrences.stream()
        .filter(occurrence -> (canonical.contains(annotationType(occurrence.source()))
                // #340 CR2 (thread 4981606934): the qualified canonical
                // spelling admits only when its ROOT resolves to the
                // package — a root that names an in-scope type binds
                // the qualified name THROUGH the type (JLS
                // 6.5.2/6.5.5.1) and is never the canonical
                // annotation. Every flip of this guard is a decline
                // (the spelling was never the canonical annotation in
                // javac's binding either).
                && !QualifiedCanonicalResolution.qualifiedCanonicalRootShadows(
                    scanner, file, ownerTypeName,
                    // FIX batch M9 (consolidated round, family D2 — bot
                    // 5045119970): the qualified-root guard reads the
                    // SITE scope, never the simple-name guards'
                    // headerScoped flag. The ArcVetoScanning.isArcVetoed
                    // caller passes HEADER scope with headerScoped=false
                    // (the frozen #226-legacy simple-name boundary), so
                    // the pre-fix guard ran the BODY-scoped member-shadow
                    // arm at a CLASS HEADER and blanked a qualified
                    // @jakarta.enterprise.inject.Vetoed that javac binds
                    // (JDK-4901280: the class's own members are not yet
                    // in scope at its own header) — the veto was LOST (a
                    // fabricated bean, the cell's RED receipt). The
                    // simple-name guards below KEEP headerScoped (the
                    // frozen boundary is untouched). Sibling sweep: every
                    // OTHER caller passes a CONSISTENT (scope,
                    // headerScoped) pair, so this is the only behavior
                    // flip.
                    inheritedShadowScope == InheritedShadowScope.HEADER,
                    annotationType(occurrence.source())))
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
   * #340 CR2 (thread 4981606934): the qualified-canonical ROOT-shadow
   * resolution lives in {@link QualifiedCanonicalResolution} (a
   * PMD-forced, behavior-identical relocation — this class's GodClass
   * WMC crossed the metric's threshold when the helpers landed,
   * receipted in the commit message); the same-CU top-level probe
   * (cuTopLevelTypeNamed) moved with it.
   */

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
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)) {
        return true;
      }
    }
    return false;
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
   * flag carries the safety).
   */
  static boolean levelDeclaresMemberType(
      SourceFile file, String levelDeclaredName, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo type
        : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (levelDeclaredName.equals(enclosing)) {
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
          && !ownerNestedInEnclosing(file, enclosing, ownerTypeName)) {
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
   * top-level, K143) and, #340 CR2 (thread 4981606956), by a
   * same-package TOP-LEVEL namesake in ANOTHER selected compilation
   * unit (JLS 6.4.1: a same-package type beats the on-demand import)
   * on the WILDCARD-ONLY path — an explicit canonical import stays
   * authoritative over the cross-file namesake. The top-level arm
   * uses anyMatch, NOT noneMatch:
   * a file with NO Produces declaration has an EMPTY stream and
   * noneMatch returns true vacuously, rejecting every valid
   * wildcard-import producer (the DDbGR inversion, K143's first half).
   * #340 CR2 (thread 4981606934): the QUALIFIED canonical spelling is
   * NOT shadow-proof — its ROOT must resolve to the package; a member
   * type named jakarta/javax in scope binds the qualified name through
   * itself (JLS 6.5.2/6.5.5.1) and the method is not a CDI producer
   * ({@link QualifiedCanonicalResolution#qualifiedCanonicalRootShadows}).
   *
   * <p>FIX batch M2 (PLAN-354 §5.5): the SIMPLE-name admit arm now
   * consults the mirror's compiled-state verdict (the
   * {@code wildcardSimpleNameAdmitted} seam's own gate) — a
   * WILDCARD-only import makes the admit wildcard-dependent evidence,
   * so a COMPILED_ERRORS file declines it wholesale (DD-001: the
   * import set of a non-compiling file is unprovable — the same
   * decline the injection mint applies); an EXPLICIT canonical import
   * is provable textually and stays UNGATED, as does the QUALIFIED
   * spelling's contains arm; COMPILED_CLEAN skips ONLY the
   * malformed-import guard conjunct ({@code unparsedImportMentions} —
   * the arbiter's R1 skip-set), and any unavailable verdict (flag-off,
   * mirror-unavailable, buildFailed, releaseClamped) degrades to
   * today's textual behavior.
   */
  static boolean cdiProducerAnnotation(
      SourceMetadataScanner scanner, SourceFile file, String ownerTypeName, String block) {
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
    // FIX batch M2 (PLAN-354 §5.5): the wildcard arm's compiled-state
    // consult — the SAME DD-001 wholesale decline the injection mint
    // applies (wildcardSimpleNameAdmitted's first conjunct). A simple
    // @Produces bound through the ON-DEMAND import is wildcard-
    // dependent evidence; on a COMPILED_ERRORS file the import set is
    // unprovable, so the admit declines. The EXPLICIT-import admit is
    // provable textually and stays UNGATED (the QUALIFIED/canonical
    // contains arm above is ungated for the same reason). NOT_COMPILED
    // (flag-off, mirror-unavailable, buildFailed, releaseClamped — the
    // R4 usable gate via mirrorCompiledStateOf) degrades to today's
    // textual behavior. Per-FILE, never scan-global. A null scanner
    // (the degradation call shape) skips the consult entirely.
    boolean explicitCdiImport =
        SourceMetadataScannerTextLayer05.explicitCdiProducerImport(file);
    JavacSourceSymbolIndex.CompiledState mirrorState =
        scanner == null
            ? JavacSourceSymbolIndex.CompiledState.NOT_COMPILED
            : MintArbitration.mirrorCompiledStateOf(scanner, file);
    boolean wildcardDependentAdmit =
        importsCdiProducer(file) && !explicitCdiImport;
    boolean mirrorClean =
        mirrorState == JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN;
    // #302 D4 (k182b): an INHERITED member type named Produces shadows
    // the import at the producer admit too (JLS 6.4.1: inherited member
    // types sit ABOVE a single-type import — the #301 D5 discipline
    // applied to the producer walk, BOTH import paths at once through
    // this one conjunct; BODY-scoped IncludingSelf: the producer
    // METHOD's declaring type is the owner, so the owner's own
    // single-level inherited members are in scope, JLS 6.3). The
    // scanner-armed consult follows the engine precedent; an
    // unresolvable level contributes NO names (fail direction: the
    // shadow cannot fire, the admit keeps its pre-#302 answer — never
    // fabrication). Multi-level and implements-clause namesakes stay
    // the receipted FLPATH-5124 residual.
    boolean shadowed = memberTypeShadowsImportFor(file, "Produces", ownerTypeName)
        || (wildcardCdiImporter && topLevelProduces)
        // #340 CR2 (thread 4981606956): the CROSS-FILE same-package
        // arm (the helper carries the receipts — the explicit-import
        // authority gate, the GREEN_340_4 predicate consult, the
        // wrapper-residual null-scanner direction; the same-CU arm
        // above is UNCHANGED — a different JLS cell).
        || QualifiedCanonicalResolution
            .crossFileSamePackageNamesakeShadowsWildcard(
                wildcardCdiImporter, scanner, file)
        || (scanner != null && InheritedMemberNames.inheritedMemberTypeNames(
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
                // #340 CR2 (thread 4981606934): the QUALIFIED canonical
                // spelling counts as producer evidence only when its
                // ROOT resolves to the package — a member type named
                // jakarta/javax in scope binds the qualified name
                // through itself (JLS 6.5.2/6.5.5.1) and the method is
                // NOT a CDI producer. A simple-name Produces shadow
                // does NOT reach this arm (the bot's keep-behavior
                // cell, k351c): the qualified spelling stays canonical
                // and admits.
                && !QualifiedCanonicalResolution.qualifiedCanonicalRootShadows(
                    scanner, file, ownerTypeName, false, annotation))
            || annotation.equals("Produces") && importsCdiProducer(file)
                && !shadowed
                // CodeRabbit round 1 (thread 4980952616): the WILDCARD
                // producer path now consults the SAME single-static
                // TYPE-form check the injection arbiter publishes —
                // `import static other.Holder.Produces;` binds a simple
                // `@Produces` to the member annotation ABOVE the
                // on-demand import (JLS 6.4.1) and must decline the
                // CDI admit (a resolved static FIELD named Produces
                // does not veto — JLS 6.5.2; a fully qualified
                // @jakarta.enterprise.inject.Produces is the canonical
                // contains arm and never reaches this conjunct).
                && !(scanner != null
                    && MintArbitration.staticImportShadowsSimpleName(
                        scanner, file, "Produces"))
                // #340 CR1 (thread 4980952571, the producer-path
                // sibling of the arbiter's fail-closed conjunct): a
                // potentially relevant import line the bounded parsers
                // DROPPED (over the {0,64} spaced-dot bound, or a
                // malformed body) is never proof the simple Produces
                // is unshadowed — decline the admit. (S2a signature
                // adaptation, #353: the guard gained the scanner-first
                // memo parameter — the reference's 2-arg call
                // transplants as the 3-arg form; a null scanner keeps
                // the memo path's own null handling.) DEGRADATION
                // LAYER (FIX batch M2, the arbiter's R1 skip-set
                // contract): skipped on a COMPILED_CLEAN mirror
                // verdict — javac parsed the file, so the parser-limit
                // fail-close is moot; consulted only when that verdict
                // is unavailable (flag-off, mirror-unavailable,
                // NOT_COMPILED).
                && (mirrorClean
                    || !MintArbitration.unparsedImportMentions(scanner, file, "Produces"))
                // FIX batch M2: the wildcard-dependent admit declines
                // wholesale on a COMPILED_ERRORS file (the explicit-
                // import admit is provable and stays ungated).
                && !(wildcardDependentAdmit
                    && mirrorState
                        == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS)
                // DECLINE CORRECTION (owner ruling 2026-12-24, the
                // revert-and-decline rework of the FIX_10 decoded-view
                // layer): the wildcard-dependent admit ALSO declines on
                // an escape-bearing requesting file, REGARDLESS of
                // compiled state — an eligible JLS 3.3 escape makes the
                // file's import lines unmatchable-raw, so the wildcard
                // arm's shadow checks (the explicit-import gate, the
                // single-static veto, the unparsed conjunct) are blind
                // to escape-spelled imports and could admit a shadowed
                // simple @Produces (a false DEFINITE; a clean mirror
                // verdict proves the DECODED semantics, not the textual
                // layer's ability to see the imports). Over-decline
                // receipted (the S2a residual (a) class); the proper
                // closure is the javac-first import-resolution consult
                // (the filed follow-up). The QUALIFIED contains arm is
                // covered by the same decline inside
                // QualifiedCanonicalResolution.qualifiedCanonicalRootShadows.
                // ALWAYS-RUN per the DECLINE CORRECTION ruling (the
                // ensemble round-2's M1): the conjunct carries NO
                // scanner-null gate — the guard reads the FILE's raw
                // source, never the scanner, so the NULL-SCANNER
                // degradation call shape still fail-closes (the memo's
                // WeakHashMap accepts the null key; pre-fix the
                // `scanner != null` gate made the null shape ADMIT the
                // escape-bearing producer — the m2e RED receipt).
                && !(wildcardDependentAdmit
                    && MintArbitrationImportGuards.unicodeEscapePresent(
                        scanner, file)));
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
