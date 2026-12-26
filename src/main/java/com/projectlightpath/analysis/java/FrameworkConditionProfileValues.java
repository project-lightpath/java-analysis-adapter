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
    if (framework == AnalysisContext.Framework.QUARKUS) {
      // #268: the Quarkus arm consults the REGISTRY ROWS — canonical
      // presence, canonical parity sets, canonical mirror identity,
      // and the trust-and-mark re-guess. The Spring arm below stays
      // on its merged-set delegation, BYTE-IDENTICAL (the JFCV:96
      // receipt).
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
      List<String> guarded =
          AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
              scanner, row, file, owner, block);
      boolean escapeRestored = false;
      if (guarded.isEmpty()
          && MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
        // The escape-decline consequence (the row-form sibling of the
        // Spring boolean arm's fix): the canonical gate may have
        // dropped a QUALIFIED canonical occurrence the raw block
        // still carries. Only QUALIFIED canonical occurrences
        // restore presence (simple-name occurrences are not restored
        // — the matrix's escape-spelled simple fixtures keep their
        // receipted lanes; genuine namesake declines are not
        // resurrected — not escape-bearing).
        // MASKED-locate, PRESENCE-ONLY restoration: the mask
        // (literal/comment/argument interiors blanked, offsets
        // preserved) locates the occurrences (pseudo-matches never
        // count), and the restored entry carries only the masked
        // occurrence — the controller's outcome for restored
        // presence is the UNPROVABLE CONFLICT (the abstention), which
        // never reads the argument values, so the blanked arguments
        // are the correct restoration (the raw values are neither
        // needed nor safely extractable across literal interiors).
        String maskedBlock = SourceMetadataScanner.maskAnnotationArguments(block);
        guarded = SourceMetadataScanner.annotationOccurrences(
                maskedBlock, row.simpleName())
            .stream()
            .filter(occurrence -> {
              String type = SourceMetadataScanner.annotationType(
                  occurrence.source());
              return type.contains(".")
                  && AnnotationSurfaceRegistry.canonicalSet(row).contains(type);
            })
            .map(occurrence -> occurrence.arguments())
            .toList();
        escapeRestored = !guarded.isEmpty();
      }
      // The mirror-answered flag is computed BEFORE the escape check
      // reads it (the check and the tail evidence both read the map;
      // the put must precede the first read for the current row).
      mirrorAnsweredPerName.put(row.simpleName(),
          JavacFrameworkAnnotationValues
              .uniqueMirror(mirrors, row.simpleName(),
                  AnnotationSurfaceRegistry.canonicalSet(row))
              .flatMap(JavacFrameworkAnnotationValues::mirrorAnswer)
              .isPresent());
      if (escapeRestored) {
        // Restored presence answers as the UNATTRIBUTED CONFLICT
        // directly (the boolean arm's semantics): the re-guess path
        // would read the RAW block and could mint a textual answer
        // over an unattributable occurrence. An ANSWERING mirror is
        // also abstained — the blanked restored arguments can never
        // satisfy the core's mirror-coverage parity, so the
        // mirror-answered evidence is unreachable through this lane;
        // the over-close is the receipted decline direction (the
        // mirror's own lane answers when the occurrence is not
        // escape-declined). Closure: #403.
        return new BlockValues(List.of(), true, JavacAbstentionEvidence.NONE);
      }
      textualPerName.put(row.simpleName(), guarded);
      // #268-CR §1.3: the trust-and-mark probe per row — NULL when
      // it declines. The probe's trusted SOURCES feed the core's
      // trusted arm.
      trustedPerName.put(row.simpleName(),
          AnnotationSurfaceWildcard.trustedSources(scanner, row, file, owner, block));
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
