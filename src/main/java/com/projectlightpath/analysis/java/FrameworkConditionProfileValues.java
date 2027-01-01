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
 * arm keeps its merged-set delegation (the JFCV:96 receipt — the
 * supply arms are unchanged by this slice; the consult-blindness
 * trigger below is its addition); the pre-dispatch trigger abstains
 * both arms' condition and profile answers on escape-bearing and
 * unresolved-root files first. Extracted from {@code
 * FrameworkBeanScanning} (a
 * PMD-forced, behavior-identical move: FrameworkBeanScanning's WMC
 * crossed the GodClass threshold when the lane's Quarkus arm landed;
 * placement documented per AGENTS).
 */
final class FrameworkConditionProfileValues {
  private FrameworkConditionProfileValues() {}

  /**
   * The occurrence site context the values seam needs (the #268
   * threading). #268-CR F2: {@code wildcardIdentity} is the
   * VISIBILITY-ONLY marker's member identity — the producer method's
   * OWNER-NORMALIZED identity (ownerTypeFor), unlike the #202
   * abstention identity, which keeps its historical
   * file.typeName() spelling (byte-identity).
   */
  record ValuesSite(
      SourceMetadataScannerState.SourceFile file,
      String block,
      String owner,
      boolean methodBlock,
      String memberIdentity,
      String wildcardIdentity) {}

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
    // The kind domain is closed ("condition" | "profile" - every
    // caller passes one of the two; the third ternary branch the
    // ensemble flagged as unreachable is REMOVED, never a silent
    // empty-list fall-through).
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> escapeRows =
        kind.equals("condition")
            ? conditionRows(site.methodBlock())
            : List.of(AnnotationSurfaceRegistry.row(
                site.methodBlock()
                    ? AnnotationSurfaceRegistry.Kind.PROFILE_METHOD
                    : AnnotationSurfaceRegistry.Kind.PROFILE_CLASS,
                "Profile"));
    // The mirror-answer rule, applied symmetrically with the media
    // seam (escapeDeclinedMediaEvidence) and the Quarkus marker rule,
    // and PER-ROW like both: the mirror folds escapes before parsing,
    // so a row whose mirror RESOLVED is attributable regardless of
    // what the textual consult dropped — that row's decline is
    // suppressed, but a DIFFERENT row's unmirrored drop still
    // abstains (the mixed-block shape: one answered row must never
    // mask another row's lost condition).
    // The consult-blindness trigger, this arm's own views: the blanket
    // escape blindness OR the per-root occurrence tie — the unresolved
    // single-static root of an OCCURRING root's FQN within a DECLINED
    // row's own canonical set (the open-world class — the binding is
    // unprovable, so the block's condition or profile presence is
    // unattributable; the tie is per root, never per set — a foreign
    // root's blindness never abstains a block whose occurrences are
    // all proven-root spellings). The declined-rows build IS the
    // trigger's anyDeclined conjunct (required in BOTH the escape and
    // the tie arms) AND the tie's scoping input (the sibling gates'
    // pairing - the veto tied to the rows that occur and decline,
    // never an absent row's) - so it runs on every gate evaluation;
    // the pre-extraction shape skipped it only on the
    // (escape-false, fold-false) corner, by spending the costlier
    // unscoped import-facts fold first. The tie rides the per-file
    // memo (once per DISTINCT root). Supply-independent by
    // construction: the trigger fires BEFORE the framework supply
    // consults, so the wrapper-admitted Spring textual supply cannot
    // mint a conditioned/profiled DEFINITE over the unprovable
    // binding.
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> declinedRows =
        escapeRows.stream()
            .filter(row -> rowEscapeDeclined(mirrors, site, row))
            .toList();
    if (!declinedRows.isEmpty()
        && (MintArbitrationImportGuards.unicodeEscapePresent(scanner, site.file())
            || declinedRows.stream().anyMatch(row ->
                MintArbitration.occurrenceRootUnresolved(
                    scanner, site.file(), site.block(), row.simpleName(),
                    AnnotationSurfaceRegistry.canonicalSet(row))))) {
      // The wholesale decline, EITHER consult-blindness class: the
      // blanket escape blindness (the canonical consult drops every
      // qualified spelling on the degradation lane and for escapes
      // OUTSIDE import territory; an import-position escape is
      // javac-grounded and the consult admits — the LOCAL trigger is
      // the blanket approximation, over-declining there: the
      // threading-family residual) OR the unresolved single-static
      // root of a declined row's canonical set (fires on files with
      // NO escape at all - the mirror-independent open-world class).
      // Either way the block's condition or profile presence is
      // unattributable — abstain through the existing unattributed
      // channel (the code names the pre-existing CHANNEL, never the
      // trigger; the escape arm minted it mirror-independently since
      // the wholesale decline landed), never an unconditioned or
      // unprofiled bean. The RAW-block
      // probe is deliberate and asymmetric with the route seam's
      // argument-masked one: BOTH value consults count value-nested
      // occurrences (TextLayer09 masks only comments and string
      // literals), so this probe must see them; the route seam's
      // probes mask arguments and so miss the value-nested dropped
      // shape (miss-direction, the standing mask-divergence
      // residual). An
      // escape INSIDE the annotation name itself and a SIMPLE
      // spelling whose canonical import is escape-spelled both match
      // neither the consult nor this probe — the fail-open shapes
      // the textual occurrence scan always had.
      return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
    }
    if (framework == AnalysisContext.Framework.QUARKUS) {
      // #268: the Quarkus arm consults the REGISTRY ROWS — canonical
      // presence, canonical parity sets, canonical mirror identity,
      // and the trust-and-mark re-guess. The Spring arm below stays
      // on its merged-set delegation (the JFCV:96 receipt — the SUPPLY
      // arms are unchanged by this slice; the consult-blindness
      // trigger above is its addition).
      return quarkusValues(scanner, mirrors.orElse(List.of()), kind, site);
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
      SourceMetadataScanner scanner,
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String kind,
      ValuesSite site) {
    SourceMetadataScannerState.SourceFile file = site.file();
    String block = site.block();
    String owner = site.owner();
    if (kind.equals("profile")) {
      return profileValues(scanner, mirrors, site);
    }
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows = conditionRows(site.methodBlock());
    Map<String, List<String>> textualPerName = new LinkedHashMap<>();
    Map<String, List<String>> trustedPerName = new LinkedHashMap<>();
    Map<String, Boolean> mirrorAnsweredPerName = new LinkedHashMap<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      textualPerName.put(row.simpleName(),
          AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
              scanner, row, file, owner, block));
      // The trust-and-mark probe per
      // row — NULL when it declines. The probe's trusted SOURCES feed
      // the core's trusted arm; the mirror-answered flag feeds the
      // marker rule.
      trustedPerName.put(row.simpleName(),
          AnnotationSurfaceWildcard.trustedSources(scanner, row, file, owner, block));
      mirrorAnsweredPerName.put(row.simpleName(),
          JavacFrameworkAnnotationValues
              .uniqueMirror(mirrors, row.simpleName(),
                  AnnotationSurfaceRegistry.canonicalSet(row))
              .flatMap(JavacFrameworkAnnotationValues::mirrorAnswer)
              .isPresent());
    }
    JavacFrameworkAnnotationValues.ValuesOutcome outcome =
        JavacFrameworkConditionValues.conditionAnnotationsOutcome(
            mirrors, rows, textualPerName, trustedPerName);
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
        : conditionReGuess(scanner, rows, file, owner, block);
    // #268-CR §1.3 marker rule: the marker fires when the outcome is
    // empty (the historical gate) OR when a row took the trusted arm
    // — probe fired AND that row's mirror did not answer (CodeRabbit
    // F4: a nonempty answer can be incomplete; the per-row rule
    // keeps the axis-10a mirror-answered shape marker-free).
    return new BlockValues(values, false,
        conditionWildcardEvidence(scanner, mirrors, rows, trustedPerName,
            mirrorAnsweredPerName, mirrorAnswered, site));
  }


  /**
   * The @Profile arm (extracted for the complexity gates —
   * behavior-identical): the row consult, the #268-CR §1.3b
   * visible-wildcard gate, and the trust-and-mark fallback.
   */
  private static BlockValues profileValues(
      SourceMetadataScanner scanner,
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors, ValuesSite site) {
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
        site.methodBlock()
            ? AnnotationSurfaceRegistry.Kind.PROFILE_METHOD
            : AnnotationSurfaceRegistry.Kind.PROFILE_CLASS,
        "Profile");
    List<String> canonicalArguments = AnnotationSurfaceRegistry
        .surfaceOccurrenceArguments(scanner, row, site.file(), site.owner(), site.block());
    JavacFrameworkAnnotationValues.ValuesOutcome outcome =
        JavacFrameworkAnnotationValues.valuesOutcome(
            mirrors, "Profile", null, canonicalArguments,
            AnnotationSurfaceRegistry.canonicalSet(row));
    List<String> trusted = AnnotationSurfaceWildcard.trustedArguments(
        scanner, row, site.file(), site.owner(), site.block());
    // #268-CR §1.3b + §4.1 (CodeRabbit F3's analog, then pass-2 N1):
    // the gate demotes the mirrorUnattributed outcome to DECLINED ONLY
    // for the intended visible NO-ARGUMENT shape — ALL FOUR conjuncts
    // required:
    // (1) the probe fired on a raw-visible simple occurrence
    //     (trusted != null — the escape shapes keep the fail-close);
    // (2) the canonical arguments are EMPTY (canonical-present parity
    //     conflicts fail closed);
    // (3) every raw-visible SIMPLE occurrence carries BLANK arguments
    //     (a value-bearing occurrence like @Profile(MISSING) keeps the
    //     fail-close);
    // (4) the covering mirror's explicit-value map is EMPTY (an
    //     unreadable value-bearing mirror — the <error> sentinel, the
    //     #216 family — keeps the fail-close; a resolved no-arg stub
    //     has an empty map and passes).
    // The demoted shape reaches the EXISTING trust-and-mark fallback
    // below (a no-arg annotation yields the empty value — arguments()
    // is the empty string, TextLayer09:32-40) and the marker fires.
    if (outcome.mirrorUnattributed()
        && (trusted == null
            || !canonicalArguments.isEmpty()
            || !allRawSimpleOccurrencesBlank(row, site)
            || JavacFrameworkAnnotationValues
                .uniqueMirror(mirrors, "Profile",
                    AnnotationSurfaceRegistry.canonicalSet(row))
                .map(mirror -> !mirror.values().isEmpty()).orElse(false))) {
      return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
    }
    List<String> values = outcome.value().orElseGet(() ->
        SourceMetadataScanner.values(
            trusted != null ? trusted : canonicalArguments, null));
    // The marker fires only when the MIRROR supplied no value (the
    // FRS:319-322 round-3 rule): an authoritative mirror answer
    // resolves the wildcard binding correctly. A PRESENT-BUT-EMPTY
    // profile answer counts as answered — asymmetric with the
    // condition arm by design (impl-review round 1, finding 5); both
    // directions decline-safe and visibility-only.
    return new BlockValues(values, false, outcome.value().isEmpty()
        ? AnnotationSurfaceWildcard.ambiguityEvidence(
            scanner, row, site.file(), site.owner(), site.block(),
            site.wildcardIdentity())
        : JavacAbstentionEvidence.NONE);
  }

  /**
   * The N1 gate's conjunct (3): every raw-visible SIMPLE occurrence of
   * the row's name carries BLANK arguments (the pinned predicate —
   * qualified spellings excluded; they are closed by conjunct 2).
   */
  private static boolean allRawSimpleOccurrencesBlank(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row, ValuesSite site) {
    return SourceMetadataScanner
        .annotationOccurrences(site.block(), row.simpleName()).stream()
        .filter(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(row.simpleName()))
        .allMatch(occurrence -> occurrence.arguments().isBlank());
  }

  /**
   * The condition arm's marker rule (#268-CR §1.3, extracted for the
   * complexity gates): the marker fires when the outcome is empty
   * (the historical gate) OR when a row took the trusted arm — probe
   * fired AND that row's mirror did not answer (CodeRabbit F4: a
   * nonempty answer can be incomplete; the per-row rule keeps the
   * axis-10a mirror-answered shape marker-free).
   */
  private static JavacAbstentionEvidence conditionWildcardEvidence(
      SourceMetadataScanner scanner,
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      Map<String, List<String>> trustedPerName,
      Map<String, Boolean> mirrorAnsweredPerName,
      boolean mirrorAnswered,
      ValuesSite site) {
    JavacAbstentionEvidence wildcard = JavacAbstentionEvidence.NONE;
    boolean trustedFired = trustedArmFired(rows, trustedPerName, mirrorAnsweredPerName);
    if (mirrorAnswered && !trustedFired) {
      return wildcard;
    }
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      wildcard = AnnotationSurfaceWildcard.ambiguityEvidence(
          scanner, row, site.file(), site.owner(), site.block(),
          site.wildcardIdentity());
      if (wildcard.present()) {
        break;
      }
    }
    return wildcard;
  }

  /**
   * The Quarkus condition re-guess (#268 trust-and-mark): per name,
   * the wildcard-trusted occurrence SOURCES or the canonical ones.
   * Aggregation pin: name-loop order, per-name occurrence order, NO
   * dedup — byte-matching the pre-migration raw
   * {@code conditionAnnotations(block)} shape (TextLayer11:112-122).
   */
  private static List<String> conditionReGuess(
      SourceMetadataScanner scanner,
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      SourceMetadataScannerState.SourceFile file, String owner, String block) {
    List<String> result = new ArrayList<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      List<String> trusted =
          AnnotationSurfaceWildcard.trustedSources(scanner, row, file, owner, block);
      result.addAll(trusted != null ? trusted
          : AnnotationSurfaceRegistry.surfaceOccurrenceSources(scanner, row, file, owner, block));
    }
    return List.copyOf(result);
  }

  /**
   * Reports whether any row took the trusted arm: the probe fired
   * (trusted sources non-null) and that row's mirror did not answer
   * (the #268-CR marker rule's incompleteness predicate).
   */
  private static boolean trustedArmFired(
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      Map<String, List<String>> trustedPerName,
      Map<String, Boolean> mirrorAnsweredPerName) {
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      if (trustedPerName.get(row.simpleName()) != null
          && !mirrorAnsweredPerName.get(row.simpleName())) {
        return true;
      }
    }
    return false;
  }

  /**
   * The per-row escape decline (the out7/area-review mixed-block
   * rule): the row carries a qualified canonical occurrence the
   * consult dropped AND that row's own mirror stayed silent - one
   * answered row never masks another row's lost condition.
   */
  private static boolean rowEscapeDeclined(
      Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> mirrors,
      ValuesSite site,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row) {
    return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
               site.block(), row.simpleName(),
               AnnotationSurfaceRegistry.canonicalSet(row))
        && !JavacFrameworkAnnotationValues
               .uniqueMirror(mirrors.orElse(List.of()), row.simpleName(),
                   AnnotationSurfaceRegistry.canonicalSet(row))
               .flatMap(JavacFrameworkAnnotationValues::mirrorAnswer)
               .isPresent();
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
