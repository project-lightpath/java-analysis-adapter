package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The #262 registry pilot: the declarative annotation-surface rows and
 * the engine adapters. Two adapters live here (the always-mask
 * presence channel and the raw-block canonical occurrence channel for
 * values and symbol evidence, with the two {@code *FromArguments}
 * fallback extraction helpers); the MIRROR adapter (the
 * set-parameterized {@code uniqueMirror} and the registry-pilot
 * {@code pathValuesOutcome}/{@code valuesOutcome} forms) lives in
 * {@code JavacFrameworkAnnotationValues}, filtering the javac mirror
 * index by the rows' canonical sets. The occurrence side rides the
 * existing binding engine ({@code canonicalAnnotationOccurrences}, the
 * #246-B guarded form).
 *
 * <p>The owner's amendment (issuecomment-7682764177): the remaining
 * surface work adopts a REGISTRY-BASED architecture — rows carry
 * identity (simpleName → canonical FQN set), occurrence scope (the
 * header/body-scoped guard decision), gate, co-annotations, certainty
 * ceiling, and per-row rationale (the javadoc-preservation rule); the
 * scanners consult rows instead of hardcoding names. Existing bespoke
 * scanners stay untouched (the migration discipline: families migrate
 * opportunistically); the Quarkus REST family and the three injection
 * markers are the pilot's seventeen rows; #268 adds the Quarkus
 * condition/profile lane's sixteen rows (thirty-three total).
 *
 * <p>The trust mechanism is generated from each row: the JLS matrix
 * (lookalike decline, canonical admit, javax admit, qualified admit,
 * namesake-shadow decline, header-scope pin, nested-value gate
 * decline, mixed-occurrence values, leak pin) is generated per row by
 * {@code Generated*SurfaceMatrixTest} — no family can skip a matrix
 * cell.
 *
 * <p>{@code gate} and {@code coAnnotations} are MIGRATION-SCHEMA-ONLY
 * in the pilot (declared for the registry-b/c consumers and future
 * family migrations; no adapter consumes them — the explicit inert
 * marker, never silent). {@code ceiling} is machine-checked: the
 * consistency test asserts every row declares its PER-KIND ceiling
 * (routes POSSIBLE, BFMRF:53-55; injections DEFINITE —
 * exactBindingSelection/exactCandidateSelection,
 * BoundedFrameworkModel certainty:516-518) and that emitted facts
 * never exceed it, so the coverage declaration cannot silently drift.
 */
final class AnnotationSurfaceRegistry {

  /**
   * The occurrence scope forms the pilot's rows use. PARAMETER is
   * deliberately ABSENT (round-3 finding 6): a future PARAMETER row
   * requires an explicit enum addition — it cannot be silently added
   * to a generator that has no harness for it.
   */
  enum Scope { CLASS_HEADER, METHOD_BLOCK }

  /** The engine-adapter + generated-cell harness selector. */
  enum Kind { ROUTE_CLASS_GATE, ROUTE_CLASS_VALUE, ROUTE_METHOD_VALUE, ROUTE_VERB,
    ROUTE_MEDIA_CLASS, ROUTE_MEDIA_METHOD, INJECTION_MARKER,
    /** #268: the Quarkus condition/profile lane — one kind per site form, per family. */
    PROFILE_CLASS, PROFILE_METHOD, CONDITION_CLASS, CONDITION_METHOD }

  /**
   * The declaring-type qualification for one scan (the FES Gate shape,
   * re-declared here — FES's own enum is private and stays untouched).
   * MIGRATION-SCHEMA-ONLY in the pilot: rows supply IDENTITY; the
   * scanners retain their flow-control.
   */
  enum Gate { BEAN, DECLARED, BEAN_OR_DECLARED }

  /** A class-level co-annotation requirement (any-of; the FES record shape, re-declared). */
  record CoAnnotation(String simpleName, List<String> canonicalNames) {}

  /** One declarative annotation-surface row: all fields are load-bearing data. */
  record AnnotationSurfaceRow(
      String simpleName,
      List<String> canonicalFqns,
      Scope scope,
      Kind kind,
      Gate gate,
      List<CoAnnotation> coAnnotations,
      SemanticCallFacts.Certainty ceiling,
      String rationale) {

    AnnotationSurfaceRow {
      if (simpleName == null || simpleName.isBlank()
          || canonicalFqns == null || canonicalFqns.isEmpty()
          || scope == null || kind == null || gate == null
          || coAnnotations == null || ceiling == null
          || rationale == null || rationale.isBlank()) {
        throw new IllegalArgumentException("malformed surface row: " + simpleName);
      }
      canonicalFqns = List.copyOf(canonicalFqns);
      coAnnotations = List.copyOf(coAnnotations);
    }
  }

  private static final List<String> WS_RS_PATH = List.of("jakarta.ws.rs.Path", "javax.ws.rs.Path");
  private static final List<String> WS_RS_CONSUMES =
      List.of("jakarta.ws.rs.Consumes", "javax.ws.rs.Consumes");
  private static final List<String> WS_RS_PRODUCES =
      List.of("jakarta.ws.rs.Produces", "javax.ws.rs.Produces");
  private static final SemanticCallFacts.Certainty ROUTE_CEILING =
      SemanticCallFacts.Certainty.POSSIBLE;
  /** CodeRabbit finding (PR #263): injection facts legitimately reach DEFINITE through exactBindingSelection/exactCandidateSelection (BoundedFrameworkModel certainty:516-518) — the per-kind ceiling. */
  private static final SemanticCallFacts.Certainty INJECTION_CEILING =
      SemanticCallFacts.Certainty.DEFINITE;
  /**
   * CodeRabbit finding (PR #263) precedent applied to the #268 lane: the
   * profile/condition identity rides {@code bean_candidate} evidence of
   * {@code dependency_injection} facts that legitimately reach DEFINITE
   * through exactBindingSelection/exactCandidateSelection
   * (BoundedFrameworkModel certainty:514-518) — the per-kind ceiling.
   */
  private static final SemanticCallFacts.Certainty CONDITION_PROFILE_CEILING =
      SemanticCallFacts.Certainty.DEFINITE;
  /**
   * The condition-family simple names, in the lane's canonical
   * aggregation order (the FrameworkBeanScanning order; the #268
   * aggregation pin: name-loop order, per-name occurrence order, no
   * dedup — byte-matching the pre-migration raw shape).
   */
  static final List<String> CONDITION_NAMES = List.of(
      "Conditional", "ConditionalOnBean", "ConditionalOnMissingBean", "ConditionalOnClass",
      "ConditionalOnMissingClass", "ConditionalOnProperty", "ConditionalOnExpression");
  private static final String CONDITION_PKG =
      "org.springframework.boot.autoconfigure.condition";
  private static final String PROFILE_FQN =
      "org.springframework.context.annotation.Profile";
  /**
   * The per-name condition FQNs — CodeRabbit F1 (PR #283): Conditional
   * lives in the CONTEXT package (the Spring map's spelling,
   * State:244), the six ConditionalOn* names in the Boot package. The
   * uniform Boot concatenation was the wrong-identity defect.
   */
  private static final java.util.Map<String, String> CONDITION_FQNS =
      java.util.Map.of(
          "Conditional", "org.springframework.context.annotation.Conditional",
          "ConditionalOnBean", CONDITION_PKG + ".ConditionalOnBean",
          "ConditionalOnMissingBean", CONDITION_PKG + ".ConditionalOnMissingBean",
          "ConditionalOnClass", CONDITION_PKG + ".ConditionalOnClass",
          "ConditionalOnMissingClass", CONDITION_PKG + ".ConditionalOnMissingClass",
          "ConditionalOnProperty", CONDITION_PKG + ".ConditionalOnProperty",
          "ConditionalOnExpression", CONDITION_PKG + ".ConditionalOnExpression");

  private static List<String> verbSet(String verb) {
    return List.of("jakarta.ws.rs." + verb, "javax.ws.rs." + verb);
  }

  private static List<String> verbs() {
    return List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");
  }

  /** The thirty-three rows: the seventeen #262 pilot rows + the sixteen #268 rows. */
  static List<AnnotationSurfaceRow> rows() {
    List<AnnotationSurfaceRow> result = new ArrayList<>();
    result.add(new AnnotationSurfaceRow("Path", WS_RS_PATH, Scope.CLASS_HEADER,
        Kind.ROUTE_CLASS_GATE, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the Quarkus class route gate — jakarta/javax-only identity (the K81"
            + " lookalike family, route edition; the #259 seam-wide precedent)."));
    result.add(new AnnotationSurfaceRow("Path", WS_RS_PATH, Scope.CLASS_HEADER,
        Kind.ROUTE_CLASS_VALUE, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the Quarkus class @Path value fallback (FRV:75) — canonical identity."));
    result.add(new AnnotationSurfaceRow("Path", WS_RS_PATH, Scope.METHOD_BLOCK,
        Kind.ROUTE_METHOD_VALUE, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the Quarkus method @Path values (FRS:276-278) + the :344 presence"
            + " (methodPathsAllowed) — canonical identity, body-scoped guard."));
    for (String verb : verbs()) {
      result.add(new AnnotationSurfaceRow(verb, verbSet(verb), Scope.METHOD_BLOCK,
          Kind.ROUTE_VERB, Gate.DECLARED, List.of(), ROUTE_CEILING,
          "#262: the REST verb gate — jakarta/javax-only identity."));
    }
    result.add(new AnnotationSurfaceRow("Consumes", WS_RS_CONSUMES, Scope.CLASS_HEADER,
        Kind.ROUTE_MEDIA_CLASS, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the media value arms (FRV:170-178) — canonical identity; the"
            + " 'ALL REST annotation-identity sites' charter reading."));
    result.add(new AnnotationSurfaceRow("Consumes", WS_RS_CONSUMES, Scope.METHOD_BLOCK,
        Kind.ROUTE_MEDIA_METHOD, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the media value arms (FRV:170-178) — canonical identity."));
    result.add(new AnnotationSurfaceRow("Produces", WS_RS_PRODUCES, Scope.CLASS_HEADER,
        Kind.ROUTE_MEDIA_CLASS, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the media value arms (FRV:170-178) — canonical identity."));
    result.add(new AnnotationSurfaceRow("Produces", WS_RS_PRODUCES, Scope.METHOD_BLOCK,
        Kind.ROUTE_MEDIA_METHOD, Gate.DECLARED, List.of(), ROUTE_CEILING,
        "#262: the media value arms (FRV:170-178) — canonical identity."));
    result.add(new AnnotationSurfaceRow("Inject",
        List.of("jakarta.inject.Inject", "javax.inject.Inject"),
        Scope.METHOD_BLOCK, Kind.INJECTION_MARKER, Gate.BEAN, List.of(), INJECTION_CEILING,
        "#262 (issuecomment-7682242120): the injection markers gain canonical"
            + " identity beside the E-add-1 mask primitive."));
    result.add(new AnnotationSurfaceRow("Autowired",
        List.of("org.springframework.beans.factory.annotation.Autowired"),
        Scope.METHOD_BLOCK, Kind.INJECTION_MARKER, Gate.BEAN, List.of(), INJECTION_CEILING,
        "#262 (issuecomment-7682242120): the injection markers gain canonical"
            + " identity; Autowired has no javax spelling."));
    result.add(new AnnotationSurfaceRow("Resource",
        List.of("jakarta.annotation.Resource", "javax.annotation.Resource"),
        Scope.METHOD_BLOCK, Kind.INJECTION_MARKER, Gate.BEAN, List.of(), INJECTION_CEILING,
        "#262 (issuecomment-7682242120): the injection markers gain canonical"
            + " identity."));
    // #268: the Quarkus condition/profile lane — sixteen rows (one per
    // consumed site form; the Spring side stays on its merged-set
    // delegation, byte-identical — the JFCV:96 receipt). No jakarta or
    // javax spelling exists for any of the eight names.
    result.add(new AnnotationSurfaceRow("Profile", List.of(PROFILE_FQN),
        Scope.CLASS_HEADER, Kind.PROFILE_CLASS, Gate.BEAN, List.of(),
        CONDITION_PROFILE_CEILING,
        "#268: the Quarkus class-header @Profile values — canonical identity"
            + " (the lookalike fabrication the lane carried, FBS:149-163)."));
    result.add(new AnnotationSurfaceRow("Profile", List.of(PROFILE_FQN),
        Scope.METHOD_BLOCK, Kind.PROFILE_METHOD, Gate.BEAN, List.of(),
        CONDITION_PROFILE_CEILING,
        "#268: the Quarkus producer-method @Profile values — canonical identity."));
    for (String condition : CONDITION_NAMES) {
      result.add(new AnnotationSurfaceRow(condition, List.of(CONDITION_FQNS.get(condition)),
          Scope.CLASS_HEADER, Kind.CONDITION_CLASS, Gate.BEAN, List.of(),
          CONDITION_PROFILE_CEILING,
          "#268: the Quarkus class-header " + condition + " evidence — canonical"
              + " identity (the JFCV:94/:124 raw reads this row replaces)."));
      result.add(new AnnotationSurfaceRow(condition, List.of(CONDITION_FQNS.get(condition)),
          Scope.METHOD_BLOCK, Kind.CONDITION_METHOD, Gate.BEAN, List.of(),
          CONDITION_PROFILE_CEILING,
          "#268: the Quarkus producer-method " + condition + " evidence — canonical"
              + " identity."));
    }
    return List.copyOf(result);
  }

  /** One row by kind + simple name (the site-consult key). */
  static AnnotationSurfaceRow row(Kind kind, String simpleName) {
    return rows().stream()
        .filter(row -> row.kind() == kind && row.simpleName().equals(simpleName))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException(
            "no surface row for " + kind + "/" + simpleName));
  }

  /** The row's canonical set (the mirror-identity filter). */
  static Set<String> canonicalSet(AnnotationSurfaceRow row) {
    return Set.copyOf(row.canonicalFqns());
  }

  // ------------------------------------------------------------------
  // Adapter 1 — PRESENCE: always mask, then the guarded canonical
  // check (the #259 twin discipline as a structural invariant: a
  // @Wrap(@Name(...)) VALUE never fires a gate).
  // ------------------------------------------------------------------

  /** True when the (masked) block declares a REAL canonical occurrence binding at {@code owner}'s scope. */
  static boolean surfaceDeclared(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return surfaceDeclared(scanner, row, file, owner, rawBlock, null, null);
  }

  /**
   * The MEMBER-ANCHORED variant: threads the
   * qualified-canonical ghost guard (the type-param comment ghost)
   * into the walker; method-block callers hold the member, header
   * callers take the walker's OWNER-ANCHORED lane (the type's own
   * annotations are the backing surface).
   */
  static boolean surfaceDeclared(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberName,
      String memberKind) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
        scanner, new SourceMetadataScannerTextLayer12.OccurrenceQuery(
            inheritedScope(row), file, owner, masked, row.simpleName(),
            canonicalSet(row), row.scope() == Scope.CLASS_HEADER,
            memberName, memberKind)).isEmpty();
  }

  /** The injection-marker consult: any of the three marker rows declaring canonically. */
  static boolean injectionAnnotationDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return injectionAnnotationDeclared(
        scanner, file, owner, rawBlock, null, null);
  }

  /** The MEMBER-ANCHORED variant (the same threading). */
  static boolean injectionAnnotationDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner,
      String rawBlock, String memberName, String memberKind) {
    for (String marker : List.of("Inject", "Autowired", "Resource")) {
      if (surfaceDeclared(scanner,
          row(Kind.INJECTION_MARKER, marker), file, owner, rawBlock,
          memberName, memberKind)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Round 17 (CodeRabbit thread 5039303628): the MARKER-SPECIFIC
   * owner-aware Resource consult — the enrichment's canonical
   * decision. NOT {@link #injectionAnnotationDeclared} (marker-
   * agnostic: it ORs Inject/Autowired/Resource and would admit an
   * unshadowed {@code @Inject} in a mixed block, re-fabricating the
   * default through the back door). Carries the owner-scoped shadow
   * rejection {@code surfaceDeclared} applies: a member-declared
   * {@code @interface Resource} shadows the canonical single-type
   * import (JLS 6.4.1) and adds NO default name — while qualified
   * canonical spellings still admit (the K222 whole-window lesson)
   * and unshadowed simples admit (the canonicalImport arm).
   */
  static boolean resourceAnnotationDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return surfaceDeclared(scanner,
        row(Kind.INJECTION_MARKER, "Resource"), file, owner, rawBlock);
  }

  /**
   * The #301 D5 site scope of one row: CLASS_HEADER rows keep the
   * ENCLOSING-CHAIN-ONLY inherited arm (JDK-4901280); every other scope
   * is a BODY site (the owner's own inherited members are in scope,
   * JLS 6.3). Row-driven by construction — never a per-channel constant.
   */
  private static InheritedShadowScope inheritedScope(AnnotationSurfaceRow row) {
    return row.scope() == Scope.CLASS_HEADER
        ? InheritedShadowScope.HEADER
        : InheritedShadowScope.BODY;
  }

  // ------------------------------------------------------------------
  // Adapter 2 — VALUES: the guarded canonical occurrences over the RAW
  // block (arguments preserved). The VALUE-nested leak (a canonical
  // import + @Wrap(@Name("/leak"))) is the RESIDUAL_PINNED boundary —
  // occurrences carry no positions, so nested values cannot be
  // excluded without the raw-slicing redesign (ledger entry 10).
  // ------------------------------------------------------------------

  /** The canonical occurrences' argument texts, in order (the value channel's per-occurrence input). */
  static List<String> surfaceOccurrenceArguments(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return surfaceOccurrenceArguments(scanner, row, file, owner, rawBlock,
        null, null);
  }

  /** The MEMBER-ANCHORED variant (the same threading). */
  static List<String> surfaceOccurrenceArguments(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberName,
      String memberKind) {
    return SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, new SourceMetadataScannerTextLayer12.OccurrenceQuery(
                inheritedScope(row), file, owner, rawBlock,
                row.simpleName(), canonicalSet(row),
                row.scope() == Scope.CLASS_HEADER, memberName, memberKind))
        .stream()
        .map(SourceMetadataScannerState.AnnotationOccurrence::arguments)
        .toList();
  }

  /** The canonical occurrences' source spellings (the symbol-evidence channel; rendering NOT masked). */
  static List<String> surfaceOccurrenceSources(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return surfaceOccurrenceSources(scanner, row, file, owner, rawBlock,
        null, null);
  }

  /** The MEMBER-ANCHORED variant (the same threading). */
  static List<String> surfaceOccurrenceSources(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberName,
      String memberKind) {
    return SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, new SourceMetadataScannerTextLayer12.OccurrenceQuery(
                inheritedScope(row), file, owner, rawBlock,
                row.simpleName(), canonicalSet(row),
                row.scope() == Scope.CLASS_HEADER, memberName, memberKind))
        .stream()
        .map(SourceMetadataScannerState.AnnotationOccurrence::source)
        .toList();
  }

  /**
   * The Quarkus path-value fallback over the canonical occurrences'
   * arguments — the per-occurrence semantics of the former
   * {@code pathValues} preserved verbatim (all-or-nothing on
   * non-literal values, the TextLayer16:149-160 decline shape).
   */
  static List<String> pathValuesFromArguments(List<String> arguments) {
    List<String> result = new ArrayList<>();
    for (String args : arguments) {
      String selected = SourceMetadataScanner.selectedValue(args, "value");
      Optional<List<String>> literals = SourceMetadataScanner.literalPathValues(selected);
      if (literals.isEmpty()) {
        return List.of();
      }
      result.addAll(literals.get());
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

  /**
   * The Quarkus media-value fallback over the canonical occurrences'
   * arguments — the per-occurrence union semantics of the former
   * {@code mediaValues} preserved verbatim (skip-blank, raw
   * non-literal fallback, the MediaType constant map).
   */
  static List<String> mediaValuesFromArguments(List<String> arguments) {
    return SourceMetadataScanner.mediaValues(
        SourceMetadataScanner.values(arguments, null));
  }

   // The wildcard trust-and-mark machinery (the probe, the trusted
   // argument/source collectors, and the visibility marker) lives in
   // {@link AnnotationSurfaceWildcard} since #268 — a PMD-forced,
   // behavior-identical extraction (the registry's WMC crossed the
   // GodClass threshold when the lane's collectors landed beside the
   // route ones; placement documented per AGENTS).

  // The wildcard trust-and-mark machinery (the probe, the trusted
  // argument/source collectors, and the visibility marker) lives in
  // {@link AnnotationSurfaceWildcard} since #268 — a PMD-forced,
  // behavior-identical extraction (the registry's WMC crossed the
  // GodClass threshold when the lane's collectors landed beside the
  // route ones; placement documented per AGENTS).

  private AnnotationSurfaceRegistry() {}
}
