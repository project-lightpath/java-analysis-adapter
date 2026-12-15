package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The bean-candidate annotation-values seam (the @Profile and the
 * @Conditional* families): the mirror-first outcome with the #202
 * conflict flag, the #202 fail-closed abstention, and — since #268 —
 * the QUARKUS arm's registry-row consults (canonical presence, parity
 * sets, mirror identity, and the trust-and-mark re-guess). The SPRING
 * arm keeps its merged-set delegation, byte-identical (the JFCV:96
 * receipt). EXTRACTED from {@code FrameworkBeanScanning} at #268 — a
 * PMD-forced, behavior-identical move (FrameworkBeanScanning's WMC
 * crossed the GodClass threshold when the lane's Quarkus arm landed;
 * placement documented per AGENTS).
 */
final class FrameworkConditionProfileValues {
  private FrameworkConditionProfileValues() {}

  /** The occurrence site context the values seam needs (the #268 threading). */
  record ValuesSite(
      SourceMetadataScannerState.SourceFile file,
      String block,
      String owner,
      boolean methodBlock,
      String memberIdentity) {}

  /**
   * One annotation-block values answer plus the issue #202 conflict
   * flag: on {@code unattributed} the block's answer is fail-closed
   * empty (no textual re-guess); otherwise the seam answer or — on a
   * non-conflict decline — the textual re-guess (the flag-off path).
   * The #268 wildcard field is the VISIBILITY-ONLY trust-and-mark
   * marker: it never enters {@code profileAbstention} /
   * {@code conditionAbstention}, so the #202 caps
   * (BoundedFrameworkModel certainty:469-473) fire exactly as before
   * — the migration changes IDENTITY, not the abstention ladder.
   */
  record BlockValues(
      List<String> values, boolean unattributed,
      JavacAbstentionEvidence wildcard) {}

  /** The lane's condition names — the registry's canonical aggregation order. */
  static List<String> conditionNames() {
    return AnnotationSurfaceRegistry.CONDITION_NAMES;
  }

  /** Extracts one bean annotation-value family, index first. */
  static BlockValues beanValues(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> mirrors,
      String kind,
      ValuesSite site) {
    if (framework == AnalysisContext.Framework.QUARKUS) {
      // #268: the Quarkus arm consults the REGISTRY ROWS — canonical
      // presence, canonical parity sets, canonical mirror identity,
      // and the trust-and-mark re-guess. The Spring arm below stays
      // on its merged-set delegation, BYTE-IDENTICAL (the JFCV:96
      // receipt).
      return quarkusValues(mirrors.orElse(List.of()), kind, site);
    }
    JavacFrameworkAnnotationValues.ValuesOutcome outcome =
        kind.equals("profile")
            ? JavacFrameworkAnnotationValues.valuesOutcome(
                mirrors.orElse(List.of()), site.file(), site.block(),
                "Profile", null, true)
            : JavacFrameworkAnnotationValues.conditionAnnotationsOutcome(
                mirrors.orElse(List.of()), site.file(), site.block(),
                conditionNames(), true);
    if (outcome.mirrorUnattributed()) {
      return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
    }
    return new BlockValues(outcome.value()
        .orElseGet(() -> textualValues(scanner, framework,
            site.file(), site.block(), kind)),
        false, JavacAbstentionEvidence.NONE);
  }

  /** The fail-closed abstention for one conflicted values block. */
  static JavacAbstentionEvidence valuesAbstention(
      BlockValues values, String code, String member) {
    return values.unattributed()
        ? new JavacAbstentionEvidence(code, member, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** The #268 Quarkus arm: both value families over their registry rows. */
  private static BlockValues quarkusValues(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String kind,
      ValuesSite site) {
    SourceMetadataScannerState.SourceFile file = site.file();
    String block = site.block();
    String owner = site.owner();
    if (kind.equals("profile")) {
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
          site.methodBlock()
              ? AnnotationSurfaceRegistry.Kind.PROFILE_METHOD
              : AnnotationSurfaceRegistry.Kind.PROFILE_CLASS,
          "Profile");
      List<String> canonicalArguments =
          AnnotationSurfaceRegistry.surfaceOccurrenceArguments(row, file, owner, block);
      JavacFrameworkAnnotationValues.ValuesOutcome outcome =
          JavacFrameworkAnnotationValues.valuesOutcome(
              mirrors, "Profile", null, canonicalArguments,
              AnnotationSurfaceRegistry.canonicalSet(row));
      if (outcome.mirrorUnattributed()) {
        return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
      }
      List<String> trusted =
          AnnotationSurfaceWildcard.trustedArguments(row, file, owner, block);
      List<String> values = outcome.value().orElseGet(() ->
          SourceMetadataScanner.values(
              trusted != null ? trusted : canonicalArguments, null));
      // The marker fires only when the MIRROR supplied no value (the
      // FRS:319-322 round-3 rule): an authoritative mirror answer
      // resolves the wildcard binding correctly. Asymmetric with the
      // condition arm by design (impl-review round 1, finding 5): a
      // PRESENT-BUT-EMPTY profile answer (a resolved canonical stub
      // with an empty-args annotation) counts as answered — no
      // re-guess, the empty value stands — while the condition arm's
      // all-skip empty answer re-guesses (the #268 reachability note
      // below). Both directions decline-safe and visibility-only.
      return new BlockValues(values, false, outcome.value().isEmpty()
          ? AnnotationSurfaceWildcard.ambiguityEvidence(
              row, file, owner, block, site.memberIdentity())
          : JavacAbstentionEvidence.NONE);
    }
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows = conditionRows(site.methodBlock());
    Map<String, List<String>> textualPerName = new LinkedHashMap<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      textualPerName.put(row.simpleName(),
          AnnotationSurfaceRegistry.surfaceOccurrenceArguments(row, file, owner, block));
    }
    JavacFrameworkAnnotationValues.ValuesOutcome outcome =
        JavacFrameworkConditionValues.conditionAnnotationsOutcome(
            mirrors, rows, textualPerName);
    if (outcome.mirrorUnattributed()) {
      return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
    }
    // The controller's all-skip shape ANSWERS empty (unlike the
    // @Profile arm's DECLINED) — a wildcard-bound occurrence is
    // invisible to the canonical presence, so an empty-or-absent
    // answer runs the trust-and-mark re-guess exactly like a
    // decline would (the raw arm's reachability preserved).
    boolean mirrorAnswered = outcome.value()
        .map(values -> !values.isEmpty()).orElse(false);
    List<String> values = mirrorAnswered
        ? outcome.value().orElseThrow()
        : conditionReGuess(rows, file, owner, block);
    JavacAbstentionEvidence wildcard = JavacAbstentionEvidence.NONE;
    if (!mirrorAnswered) {
      for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
        wildcard = AnnotationSurfaceWildcard.ambiguityEvidence(
            row, file, owner, block, site.memberIdentity());
        if (wildcard.present()) {
          break;
        }
      }
    }
    return new BlockValues(values, false, wildcard);
  }

  /**
   * The Quarkus condition re-guess (#268 trust-and-mark): per name,
   * the wildcard-trusted occurrence SOURCES or the canonical ones.
   * Aggregation pin: name-loop order, per-name occurrence order, NO
   * dedup — byte-matching the pre-migration raw
   * {@code conditionAnnotations(block)} shape (TextLayer11:112-122).
   */
  private static List<String> conditionReGuess(
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      SourceMetadataScannerState.SourceFile file, String owner, String block) {
    List<String> result = new ArrayList<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      List<String> trusted =
          AnnotationSurfaceWildcard.trustedSources(row, file, owner, block);
      result.addAll(trusted != null ? trusted
          : AnnotationSurfaceRegistry.surfaceOccurrenceSources(row, file, owner, block));
    }
    return List.copyOf(result);
  }

  /** The condition rows for one block form, in the lane's canonical order. */
  private static List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> conditionRows(
      boolean methodBlock) {
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> result = new ArrayList<>();
    for (String name : conditionNames()) {
      result.add(AnnotationSurfaceRegistry.row(
          methodBlock
              ? AnnotationSurfaceRegistry.Kind.CONDITION_METHOD
              : AnnotationSurfaceRegistry.Kind.CONDITION_CLASS,
          name));
    }
    return List.copyOf(result);
  }

  /** The textual re-guess for one non-conflict decline (the SPRING arm — untouched). */
  private static List<String> textualValues(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String kind) {
    return kind.equals("profile")
        ? scanner.profileValues(file, block)
        : scanner.conditionAnnotations(file, block);
  }
}
