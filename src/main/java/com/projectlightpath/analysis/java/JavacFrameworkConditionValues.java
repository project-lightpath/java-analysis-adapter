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
   * mirror-answer chain are the SHARED private core — byte-identical
   * between this form and the boolean (Spring) form.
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
   */
  static JavacFrameworkAnnotationValues.ValuesOutcome conditionAnnotationsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows,
      Map<String, List<String>> textualPerName) {
    List<ConditionName> outcomes = new ArrayList<>();
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      outcomes.add(conditionName(mirrors, row.simpleName(),
          textualPerName.getOrDefault(row.simpleName(), List.of()),
          AnnotationSurfaceRegistry.canonicalSet(row)));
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
    return conditionName(mirrors, name, textual, canonical
        ? SourceMetadataScanner.canonicalSpringAnnotationTypes(name) : null);
  }

  /**
   * The per-name core (shared by both forms): presence is the textual
   * parity set non-empty; the mirror filter is the canonical set
   * (NULL keeps the pre-pilot no-filter behavior).
   */
  private static ConditionName conditionName(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String name,
      List<String> textual,
      Set<String> canonicalSet) {
    boolean present = !textual.isEmpty();
    Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
        JavacFrameworkAnnotationValues.uniqueMirror(mirrors, name, canonicalSet);
    if (!present) {
      // Issue #202 §3.3: a textually-absent name with a unique
      // covering mirror is an authority conflict (an escape-spelled or
      // otherwise capture-invisible spelling — javac knows the
      // condition exists), not a silent skip. Issue #209 slice 3: the
      // conflict answers from the mirror when it provably holds the
      // value (value-bearing with a usable render); a value-less
      // mirror (an unresolved annotation type — javac dropped the
      // element values) is UNPROVABLE and stays fail-closed, because
      // an empty render is vacuously usable and cannot be trusted to
      // mean the source wrote no arguments.
      if (mirror.isPresent()) {
        Optional<String> answered =
            JavacFrameworkAnnotationValues.mirrorAnswer(mirror.orElseThrow());
        if (answered.isPresent()) {
          return new ConditionName(false, true, false,
              conditionEvidence(mirror.orElseThrow(), answered.orElseThrow()));
        }
        return new ConditionName(true, false, false, null);
      }
      return new ConditionName(false, false, false, null);
    }
    if (mirror.isEmpty()) {
      return new ConditionName(false, false, true, null);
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
          return new ConditionName(false, true, false,
              conditionEvidence(mirror.orElseThrow(), answered.orElseThrow()));
        }
        return new ConditionName(true, false, false, null);
      }
      return new ConditionName(false, false, true, null);
    }
    if (!JavacFrameworkAnnotationValues.mirrorCovers(mirror.orElseThrow(), textual)) {
      return new ConditionName(false, false, true, null);
    }
    // CR-round follow-up F1 (PR #216): a sentinel-bearing mirror
    // declines on the clean arm — never a fabricated "<error>"-bearing
    // condition evidence string.
    if (!JavacFrameworkAnnotationValues.mirrorReadable(mirror.orElseThrow())) {
      return new ConditionName(false, false, true, null);
    }
    String args = JavacFrameworkAnnotations.renderedArguments(mirror.orElseThrow());
    if (!JavacFrameworkAnnotations.renderIsUsable(args)) {
      return new ConditionName(false, false, true, null);
    }
    return new ConditionName(false, false, false,
        conditionEvidence(mirror.orElseThrow(), args));
  }

  /** The mirror-rendered condition evidence string (the clean-path shape). */
  private static String conditionEvidence(
      JavacSourceSymbolIndex.AnnotationInfo mirror, String args) {
    return args.isEmpty()
        ? "@" + mirror.canonicalName()
        : "@" + mirror.canonicalName() + "(" + args + ")";
  }
}
