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
 * markers are the pilot's seventeen rows.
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
    ROUTE_MEDIA_CLASS, ROUTE_MEDIA_METHOD, INJECTION_MARKER }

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

  private static List<String> verbSet(String verb) {
    return List.of("jakarta.ws.rs." + verb, "javax.ws.rs." + verb);
  }

  private static List<String> verbs() {
    return List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");
  }

  /** The seventeen pilot rows: one row per consumed site form. */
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
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
        file, owner, masked, row.simpleName(), canonicalSet(row),
        row.scope() == Scope.CLASS_HEADER).isEmpty();
  }

  /** The injection-marker consult: any of the three marker rows declaring canonically. */
  static boolean injectionAnnotationDeclared(
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    for (String marker : List.of("Inject", "Autowired", "Resource")) {
      if (surfaceDeclared(row(Kind.INJECTION_MARKER, marker), file, owner, rawBlock)) {
        return true;
      }
    }
    return false;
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
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, rawBlock, row.simpleName(), canonicalSet(row),
            row.scope() == Scope.CLASS_HEADER)
        .stream()
        .map(SourceMetadataScannerState.AnnotationOccurrence::arguments)
        .toList();
  }

  /** The canonical occurrences' source spellings (the symbol-evidence channel; rendering NOT masked). */
  static List<String> surfaceOccurrenceSources(
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, rawBlock, row.simpleName(), canonicalSet(row),
            row.scope() == Scope.CLASS_HEADER)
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

  /**
   * The trust-and-mark value fallback's argument list (the owner
   * direction, PR #263; the follow-up charter is #264), or NULL when the
   * probe declines: when the wildcard probe's in-file shadowing checks
   * pass, the simple occurrences bind the ONE canonical package — their
   * arguments (plus the qualified-canonical ones') are TRUSTED for
   * value extraction instead of dropped. The caller keeps the
   * {@code route_values_wildcard_ambiguous} marker: the cross-file
   * same-package/inherited shadow (the fragment boundary, #264) can
   * still flip the binding.
   */
  static List<String> wildcardTrustedArguments(
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    if (!wildcardCanonicalAmbiguity(row, file, owner, rawBlock)) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName()) || canonicalSet(row).contains(type)) {
        result.add(occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-canonical ambiguity probe (CodeRabbit round 2,
   * PR #263): TRUE when a simple-spelling occurrence of the row's name
   * is present in the raw block, the canonical policy DECLINED it (no
   * simple-bound canonical occurrence), and the file carries an
   * on-demand import of one of the row's canonical packages — the
   * simple name MAY bind canonically at runtime (JLS 6.4.1: a
   * same-package namesake wins over an on-demand import, so the
   * binding is genuinely ambiguous to the textual seam). A
   * wildcard-bound value is NOT error-typed when the framework is on
   * the compilation classpath: the runtime value is real, and a
   * mirror-disarmed fallback that drops it mints the route at the
   * WRONG path — the marker below makes that manifestation loud.
   */
  static boolean wildcardCanonicalAmbiguity(
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    boolean canonicalSimple = SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, rawBlock, row.simpleName(), canonicalSet(row),
            row.scope() == Scope.CLASS_HEADER)
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(row.simpleName()));
    if (canonicalSimple) {
      return false;
    }
    // CodeRabbit round 3 (PR #263): an EXPLICIT single-type import of the
    // simple name — canonical or not — provably wins the binding over
    // the on-demand import (JLS 6.4.1: single-type beats on-demand), so
    // the wildcard is not the binding force and there is no ambiguity.
    // (A canonical import already returned false above; a noncanonical
    // one makes the binding provably NOT canonical — no marker.)
    if (!SourceMetadataScanner.importedTypes(row.simpleName(), file).isEmpty()) {
      return false;
    }
    // CodeRabbit round 5 (the trust-path shadow fix, a Major): the
    // IN-FILE namesake shadows also provably win over the on-demand
    // import, and TRUSTING a shadowed occurrence fabricates its value.
    // Two forms, scope-aware (JLS 6.4.1/6.3):
    // (a) a same-compilation-unit TOP-LEVEL type named X — in scope for
    //     the whole CU, above the on-demand form;
    // (b) a MEMBER type named X in the occurrence owner's enclosing
    //     chain — the #246-B guard, body-scoped for method blocks,
    //     header-scoped for class headers (JDK-4901280: a SELF-member
    //     namesake does not shadow at its own header).
    if (sameFileTopLevelNamesake(file, row.simpleName())) {
      return false;
    }
    if (row.scope() == Scope.CLASS_HEADER
        ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
            file, row.simpleName(), owner)
        : SourceMetadataScanner.memberTypeShadowsImportFor(
            file, row.simpleName(), owner)) {
      return false;
    }
    boolean simplePresent = SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(row.simpleName()));
    if (!simplePresent) {
      return false;
    }
    return row.canonicalFqns().stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
  }

  /**
   * A same-compilation-unit TOP-LEVEL type named {@code simpleName} (a
   * declaration not nested inside any other declared type) — in scope
   * for the whole compilation unit, ranking above an on-demand import
   * (JLS 6.4.1). Nested member namesakes are NOT top-level; their
   * scope-aware handling is the #246-B guard.
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    java.util.List<SourceMetadataScannerState.TypeInfo> declarations =
        SourceMetadataScanner.typeDeclarations(file);
    for (SourceMetadataScannerState.TypeInfo type : declarations) {
      if (!simpleName.equals(type.name())) {
        continue;
      }
      boolean nested = declarations.stream()
          .anyMatch(other -> other.start() < type.start() && type.start() < other.end());
      if (!nested) {
        return true;
      }
    }
    return false;
  }

  /**
   * The wildcard-ambiguity abstention evidence for one value-arm site
   * (NONE when unambiguous). Visibility-only by the #209
   * javacRouteAbstention channel contract: the marked facts keep their
   * textual values, certainty, status, limitation, and ID.
   */
  static JavacAbstentionEvidence wildcardAmbiguityEvidence(
      AnnotationSurfaceRow row, SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity) {
    return wildcardCanonicalAmbiguity(row, file, owner, rawBlock)
        ? new JavacAbstentionEvidence(
            "route_values_wildcard_ambiguous", memberIdentity, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  private AnnotationSurfaceRegistry() {}
}
