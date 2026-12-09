package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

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
    List<String> result = new ArrayList<>();
    boolean conflictPresent = false;
    boolean declined = false;
    for (String name : names) {
      ConditionName outcome = conditionName(mirrors, file, block, name, canonical);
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

  /** Resolves one condition name against its mirror and occurrences. */
  private static ConditionName conditionName(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String name,
      boolean canonical) {
    boolean present = canonical
        ? SourceMetadataScanner.canonicalSpringAnnotation(file, block, name)
        : SourceMetadataScanner.hasAnnotation(block, name);
    Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
        JavacFrameworkAnnotationValues.uniqueMirror(mirrors, name, canonical);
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
    List<String> textual = canonical
        ? SourceMetadataScanner.annotationArguments(file, block, name)
        : SourceMetadataScanner.annotationArguments(block, name);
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
