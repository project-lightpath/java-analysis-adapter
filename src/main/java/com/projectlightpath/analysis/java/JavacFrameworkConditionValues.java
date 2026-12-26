package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Condition-annotation evidence, rendered from the index mirrors, with
 * the issue #202 conflict flag (the fail-closed values seam).
 *
 * <p>The presence gate consults the mirror (issue #202 §3.3): a name
 * that is textually absent but has a unique covering mirror is an
 * authority conflict (an escape-spelled or otherwise capture-invisible
 * spelling — javac knows the condition exists), so the whole set fails
 * closed rather than silently skipping it.
 *
 * <p>Controller (CodeRabbit CR-1, PR #208 + issue #209 slice 3,
 * PLAN-209 §2): an ordinary decline on ONE name must not mask a
 * CONFLICT on a LATER name — ordinary declines are sticky flags, a
 * conflict on ANY name is authoritative, and the ordinary decline is
 * returned only after every name was checked and none conflicted. A
 * MIRROR-ANSWERED conflict still counts as conflict PRESENCE for that
 * dominance rule: a conflict (any provability) plus an ordinary
 * decline on another name fails the whole set closed, while a set
 * whose conflicts are all provable and which has no ordinary decline
 * answers from the mirrors (conflicted names mirror-answered, clean
 * names normal).
 */
final class JavacFrameworkConditionValues {
  private JavacFrameworkConditionValues() {}

  /** The condition-set answer with the issue #202 conflict flag. */
  static JavacFrameworkAnnotationValues.ValuesOutcome conditionAnnotationsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      List<String> names,
      boolean canonical) {
    List<ConditionName> outcomes = new ArrayList<>();
    for (String name : names) {
      outcomes.add(conditionName(mirrors, file, block, name, canonical));
    }
    return controller(outcomes);
  }

  /**
   * The #268 registry-pilot form (the Quarkus arm): the textual parity
   * sets are PRE-COMPUTED per name (the row-filtered canonical
   * occurrence arguments) and the mirror filter is each row's
   * canonical SET — a lookalike occurrence never drives a parity
   * conflict and a lookalike mirror is never adopted. The CR-1
   * dominance controller, the #202 conflict grades, and the #209
   * mirror-answer chain are the SHARED controller — behavior-identical
   * between this form and the boolean (Spring) FORM (the per-name core
   * itself is NOT shared-identical: the trusted arm is set-form only,
   * #268-CR §1.3).
   *
   * <p>Presence rides the RAW VALUES channel deliberately (PLAN-268
   * §1.3): the canonical occurrences over the RAW block, NOT the
   * masked PRESENCE adapter — a VALUE-nested canonical occurrence
   * counts (the leak-pin axis's before-half requires it; the route
   * VALUE rows carry the same deviation).
   *
   * <p>Aggregation pin (PLAN-268 §1.4): the per-name evidence
   * concatenates in row order, per-name occurrence order, no dedup —
   * byte-matching the pre-migration raw shape.
   *
   * <p>#268-CR (PLAN-268-CR §1.3, CodeRabbit F3/F4): the VISIBLE
   * WILDCARD TRUSTED ARM. {@code trustedSourcesPerName} carries, per
   * name, the trust-and-mark probe's trusted RAW occurrence sources
   * (NULL when the probe declines — no canonical on-demand import,
   * an explicit noncanonical import, an in-file shadow). When the
   * canonical presence is false, a raw-visible occurrence exists, the
   * probe fired, and the row's mirror did not answer, the trusted arm
   * contributes the sources as ORDINARY evidence (#268-CR pass-2 N2:
   * no mirror answered them, so the answeredConflict tag — reserved
   * for mirror-provable conflicts — would trip the CR-1 dominance
   * beside a declined sibling) — a resolved no-arg mirror (CodeRabbit
   * F3) and an unresolved wildcard name beside answered siblings (F4)
   * keep their evidence instead of failing the block closed or
   * silently dropping. The
   * trusted-arm channel is controller-DEDUPED (the re-guess channel
   * keeps the no-dedup pin — the divergence is recorded). The escape
   * shapes (raw-visible EMPTY) and the probe-false raw-visible shapes
   * keep today's arms — the Spring boolean form passes NULL and its
   * armlist is untouched.
   */
  static JavacFrameworkAnnotationValues.ValuesOutcome conditionAnnotationsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      Map<String, List<String>> textualPerName,
      Map<String, List<String>> trustedSourcesPerName) {
    List<ConditionName> outcomes = new ArrayList<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      outcomes.addAll(conditionName(mirrors, row.simpleName(),
          textualPerName.getOrDefault(row.simpleName(), List.of()),
          AnnotationSurfaceRegistry.canonicalSet(row),
          trustedSourcesPerName == null
              ? null : trustedSourcesPerName.get(row.simpleName())));
    }
    return controller(outcomes);
  }

  /** The CR-1 dominance controller (shared by both forms, verbatim). */
  private static JavacFrameworkAnnotationValues.ValuesOutcome controller(
      List<ConditionName> outcomes) {
    List<String> result = new ArrayList<>();
    boolean conflictPresent = false;
    boolean declined = false;
    for (ConditionName outcome : outcomes) {
      if (outcome.conflict()) {
        return new JavacFrameworkAnnotationValues.ValuesOutcome(
            Optional.empty(), true);
      }
      if (outcome.answeredConflict()) {
        conflictPresent = true;
        if (outcome.evidence() != null) {
          result.add(outcome.evidence());
        }
        continue;
      }
      if (outcome.declined()) {
        declined = true;
        continue;
      }
      if (outcome.evidence() != null) {
        result.add(outcome.evidence());
      }
    }
    if (conflictPresent && declined) {
      return new JavacFrameworkAnnotationValues.ValuesOutcome(
          Optional.empty(), true);
    }
    if (declined) {
      return JavacFrameworkAnnotationValues.ValuesOutcome.DECLINED;
    }
    return new JavacFrameworkAnnotationValues.ValuesOutcome(
        Optional.of(List.copyOf(new LinkedHashSet<>(result))), false);
  }

  /**
   * One condition name's outcome: skip, decline, unprovable conflict,
   * mirror-answered conflict, or evidence. The {@code answeredConflict}
   * state (issue #209) is a conflict whose mirror provably held the
   * value: it contributes its evidence AND still counts as conflict
   * presence for the CR-1 dominance rule.
   */
  private record ConditionName(
      boolean conflict, boolean answeredConflict, boolean declined, String evidence) {}

  /**
   * Resolves one condition name against its mirror and occurrences
   * (the Spring boolean form — byte-identical, the JFCV:96 receipt:
   * canonical=true resolves the MERGED Spring set; false keeps no
   * filter). Presence keeps its historical channel too: canonical
   * reads the canonical occurrence gate, raw reads the raw block —
   * both over the RAW block, unmasked.
   */
  private static ConditionName conditionName(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String name,
      boolean canonical) {
    List<String> textual = canonical
        ? SourceMetadataScanner.annotationArguments(file, block, name)
        : SourceMetadataScanner.annotationArguments(block, name);
    Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
        JavacFrameworkAnnotationValues.uniqueMirror(mirrors, name,
            canonical ? SourceMetadataScanner.canonicalSpringAnnotationTypes(name) : null);
    if (canonical && textual.isEmpty()
        && MintArbitrationImportGuards.unicodeEscapePresent(null, file)
        && rawCarriesQualifiedCanonicalOccurrence(block, name,
            canonical ? SourceMetadataScanner.canonicalSpringAnnotationTypes(name) : null)
        && !mirror.flatMap(JavacFrameworkAnnotationValues::mirrorAnswer).isPresent()) {
      // The escape-decline consequence: the canonical gate dropped a
      // QUALIFIED canonical occurrence the raw block still carries
      // (an escape-bearing file). Presence is RESTORED as the
      // UNPROVABLE CONFLICT — javac knows the condition exists,
      // the textual layer cannot attribute it, and the controller's
      // unattributed outcome (condition_mirror_unattributed) fails
      // the bean closed, never an unconditioned bean. A
      // provably-answering mirror takes the normal path (its
      // attribution is authoritative). A root-shadow namesake decline
      // CAN coexist with escape presence (a same-CU member type named
      // jakarta while an unrelated string literal carries an escape):
      // the restored conflict abstains on that shape too — the
      // over-close direction (a missed condition answer, never a
      // mint); closure: #409. The null scanner is the fileScoped
      // contract's compute-direct path.
      return new ConditionName(true, false, false, null);
    }
    List<ConditionName> outcomes = conditionName(mirrors, name, textual,
        canonical ? SourceMetadataScanner.canonicalSpringAnnotationTypes(name) : null,
        null);
    // The boolean form's armlist never produces multiple outcomes (no
    // trusted arm) — the singleton is exact.
    return outcomes.get(0);
  }

  /**
   * The per-name core: presence is the textual parity set non-empty;
   * the mirror filter is the canonical set (NULL keeps the pre-pilot
   * no-filter behavior). The Spring boolean overload passes
   * {@code trustedSources == null} — its armlist is byte-identical
   * (PLAN-268-CR §1.3 threading; the trusted arm is set-form only).
   */
  private static List<ConditionName> conditionName(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String name,
      List<String> textual,
      Set<String> canonicalSet,
      List<String> trustedSources) {
    boolean present = !textual.isEmpty();
    Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
        JavacFrameworkAnnotationValues.uniqueMirror(mirrors, name, canonicalSet);
    if (!present) {
      return notPresentOutcome(name, mirror, trustedSources);
    }
    if (mirror.isEmpty()) {
      return List.of(new ConditionName(false, false, true, null));
    }
    // Occurrence-count parity, as in arguments(): the textual consumers
    // union over every occurrence; the index answers from one mirror.
    if (textual.size() != 1) {
      if (JavacFrameworkAnnotationValues.mirrorCovers(mirror.orElseThrow(), textual)) {
        // Issue #209 slice 3: the count-parity conflict answers from
        // the mirror when it provably holds the value.
        Optional<String> answered =
            JavacFrameworkAnnotationValues.mirrorAnswer(mirror.orElseThrow());
        if (answered.isPresent()) {
          return List.of(new ConditionName(false, true, false,
              conditionEvidence(mirror.orElseThrow(), answered.orElseThrow())));
        }
        return List.of(new ConditionName(true, false, false, null));
      }
      return List.of(new ConditionName(false, false, true, null));
    }
    if (!JavacFrameworkAnnotationValues.mirrorCovers(mirror.orElseThrow(), textual)) {
      return List.of(new ConditionName(false, false, true, null));
    }
    // CR-round follow-up F1 (PR #216): a sentinel-bearing mirror
    // declines on the clean arm — never a fabricated "<error>"-bearing
    // condition evidence string.
    if (!JavacFrameworkAnnotationValues.mirrorReadable(mirror.orElseThrow())) {
      return List.of(new ConditionName(false, false, true, null));
    }
    String args = JavacFrameworkAnnotations.renderedArguments(mirror.orElseThrow());
    if (!JavacFrameworkAnnotations.renderIsUsable(args)) {
      return List.of(new ConditionName(false, false, true, null));
    }
    return List.of(new ConditionName(false, false, false,
        conditionEvidence(mirror.orElseThrow(), args)));
  }


  /**
   * The not-present arm (#268-CR F3/F4 + the historical #202/#209
   * arms), extracted for the complexity gates (behavior-identical).
   * Order: a set-matching ANSWERABLE mirror keeps the
   * answeredConflict arm (the axis-10a shape); then the #268-CR
   * trusted arm (probe fired on a raw-visible wildcard occurrence,
   * mirror did not answer); then today's arms (the capture-invisible
   * escape semantics, the probe-false raw-visible skip).
   */
  private static List<ConditionName> notPresentOutcome(
      String name,
      Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror,
      List<String> trustedSources) {
    if (mirror.isPresent()
        && JavacFrameworkAnnotationValues.mirrorAnswer(mirror.orElseThrow()).isPresent()) {
      Optional<String> answered =
          JavacFrameworkAnnotationValues.mirrorAnswer(mirror.orElseThrow());
      return List.of(new ConditionName(false, true, false,
          conditionEvidence(mirror.orElseThrow(), answered.orElseThrow())));
    }
    // #268-CR pass-3 comment 4934996051 (the profile gate's conjunct-4
    // analog): a set-matching mirror whose explicit-value map is
    // NON-EMPTY but UNANSWERABLE (step 1 declined it) is a
    // VALUE-BEARING UNREADABLE conflict — the <error> sentinel, the
    // #216 family — and the fail-close PRECEDES the trusted arm: javac
    // provably held a value we cannot read, and the visible wildcard
    // occurrence must not suppress the #202 §3.3 semantics. Value-LESS
    // mirrors (the resolved no-arg stub, axis 12) and ANSWERABLE
    // mirrors (axis 10a) are untouched; the Spring boolean form (null
    // trusted sources) gets exactly step 3's outcome —
    // behavior-identical.
    if (mirror.isPresent() && !mirror.orElseThrow().values().isEmpty()) {
      return List.of(new ConditionName(true, false, false, null));
    }
    if (trustedSources != null && !trustedSources.isEmpty()) {
      // #268-CR N2 (CodeRabbit pass 2): the trusted sources are
      // ORDINARY evidence — no mirror answered them, so the
      // answeredConflict tag (reserved for mirror-provable conflicts)
      // would trip the CR-1 dominance beside a declined sibling and
      // abstain the whole block. Ordinary evidence keeps the DECLINED
      // path reachable: the re-guess recovers, the marker fires.
      List<ConditionName> trusted = new ArrayList<>();
      for (String source : trustedSources) {
        trusted.add(new ConditionName(false, false, false, source));
      }
      return List.copyOf(trusted);
    }
    // Issue #202 §3.3: a textually-absent name with a unique
    // covering mirror is an authority conflict (an escape-spelled or
    // otherwise capture-invisible spelling — javac knows the
    // condition exists), not a silent skip. Issue #209 slice 3: the
    // conflict answers from the mirror when it provably holds the
    // value; a value-less mirror is UNPROVABLE and stays fail-closed,
    // because an empty render is vacuously usable and cannot be
    // trusted to mean the source wrote no arguments.
    if (mirror.isPresent()) {
      Optional<String> answered =
          JavacFrameworkAnnotationValues.mirrorAnswer(mirror.orElseThrow());
      if (answered.isPresent()) {
        return List.of(new ConditionName(false, true, false,
            conditionEvidence(mirror.orElseThrow(), answered.orElseThrow())));
      }
      return List.of(new ConditionName(true, false, false, null));
    }
    return List.of(new ConditionName(false, false, false, null));
  }
  /**
   * Whether the RAW block carries a QUALIFIED canonical occurrence of
   * the name (the masked form, matching the row-form sibling's
   * discipline: a value-nested occurrence never counts).
   */
  private static boolean rawCarriesQualifiedCanonicalOccurrence(
      String block, String name, java.util.Set<String> canonicalSet) {
    if (canonicalSet == null) {
      return false;
    }
    String masked = SourceMetadataScanner.maskAnnotationArguments(block);
    return SourceMetadataScanner.annotationOccurrences(masked, name).stream()
        .map(occurrence -> SourceMetadataScanner.annotationType(
            occurrence.source()))
        .anyMatch(type -> type.contains(".")
            && canonicalSet.contains(type));
  }

  /** The mirror-rendered condition evidence string (the clean-path shape). */
  private static String conditionEvidence(
      JavacSourceSymbolIndex.AnnotationInfo mirror, String args) {
    return args.isEmpty()
        ? "@" + mirror.canonicalName()
        : "@" + mirror.canonicalName() + "(" + args + ")";
  }
}
