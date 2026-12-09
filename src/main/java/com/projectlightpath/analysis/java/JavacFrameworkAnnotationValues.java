package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Framework annotation-value interpretation over index mirrors: route
 * paths, http methods, media values, headers, params, profiles, and
 * condition evidence, rendered from the #21 index and fed into the
 * UNCHANGED textual leaf shape functions.
 *
 * <p>Declines come in two grades (issue #202 slice 2): a NON-CONFLICT
 * decline (no unique mirror — the flag-off path and index misses; a
 * value-less mirror over unresolved types; an unusable render) keeps
 * the caller's textual answer — the safe direction. A CONFLICT
 * ({@code mirrorUnattributed}: a unique, value-bearing mirror that the
 * textual occurrence set cannot denote) is AUTHORITATIVE — the
 * consumer fails closed with {@code profile_mirror_unattributed} /
 * {@code condition_mirror_unattributed} evidence and no textual
 * re-guess.
 */
final class JavacFrameworkAnnotationValues {
  private static final Pattern REQUEST_METHOD = Pattern.compile(
      "RequestMethod\\.(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS)");

  private JavacFrameworkAnnotationValues() {}

  /**
   * One values answer plus the issue #202 authority flag: when
   * {@code mirrorUnattributed} is true, the seam held a unique mirror
   * that the textual occurrence set could not denote (the CONFLICT —
   * value-bearing when the textual side carried arguments; a blank or
   * absent textual side conflicts on mirror presence alone), the value
   * is fail-closed empty, and the consumer must NOT re-guess
   * textually. A false flag with an empty value is a non-conflict
   * decline (no mirror, value-less mirror over non-blank arguments,
   * unusable render) — the textual re-guess keeps firing exactly as
   * before, which is also the flag-off execution path.
   */
  record ValuesOutcome(Optional<List<String>> value, boolean mirrorUnattributed) {
    /** The non-conflict decline: no value, no authority claim. */
    static final ValuesOutcome DECLINED =
        new ValuesOutcome(Optional.empty(), false);
  }

  /** One arguments answer plus the issue #202 conflict flag. */
  private record ArgumentsOutcome(Optional<String> value, boolean mirrorUnattributed) {
    static final ArgumentsOutcome DECLINED =
        new ArgumentsOutcome(Optional.empty(), false);
  }

  /** Attribute values of one gate-accepted annotation, from the index. */
  static Optional<List<String>> values(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation,
      String attribute,
      boolean canonical) {
    return valuesOutcome(mirrors, file, block, annotation, attribute, canonical)
        .value();
  }

  /**
   * Attribute values of one gate-accepted annotation, from the index,
   * with the issue #202 conflict flag (the fail-closed values seam).
   */
  static ValuesOutcome valuesOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation,
      String attribute,
      boolean canonical) {
    ArgumentsOutcome args = arguments(mirrors, file, block, annotation, canonical);
    if (args.mirrorUnattributed()) {
      return new ValuesOutcome(Optional.empty(), true);
    }
    return new ValuesOutcome(
        args.value().map(arg -> SourceMetadataScanner.values(List.of(arg), attribute)),
        false);
  }

  /** Spring mapping paths (value/path attributes) from the index. */
  static Optional<List<String>> mappingPaths(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation) {
    return arguments(mirrors, file, block, annotation, true).value().map(args -> {
      LinkedHashSet<String> result = new LinkedHashSet<>();
      for (String attribute : List.of("value", "path")) {
        String selected = SourceMetadataScanner.attributeValue(args, attribute);
        if (selected == null) {
          continue;
        }
        Optional<List<String>> literals =
            SourceMetadataScanner.literalPathValues(selected);
        if (literals.isEmpty()) {
          return List.<String>of();
        }
        result.addAll(literals.get());
      }
      if (!result.isEmpty()) {
        return List.copyOf(result);
      }
      // F8 cardinality: no value/path attribute means the annotation is
      // present with no explicit path (List.of("")), never a drop.
      boolean explicit = SourceMetadataScanner.attributeValue(args, "value") != null
          || SourceMetadataScanner.attributeValue(args, "path") != null;
      return explicit ? List.of() : List.of("");
    });
  }

  /** RequestMapping http methods from the index. */
  static Optional<List<String>> requestMappingHttpMethods(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block) {
    return arguments(mirrors, file, block, "RequestMapping", true).value().map(args -> {
      List<String> result = new ArrayList<>();
      String selected = SourceMetadataScanner.attributeValue(args, "method");
      if (selected == null) {
        result.addAll(SourceMetadataScanner.SUPPORTED_HTTP_METHODS);
        return List.copyOf(new LinkedHashSet<>(result));
      }
      Matcher matcher = REQUEST_METHOD.matcher(selected);
      while (matcher.find()) {
        result.add(matcher.group(1));
      }
      return List.copyOf(new LinkedHashSet<>(result));
    });
  }

  /** Media values of one gate-accepted annotation, from the index. */
  static Optional<List<String>> mediaValues(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation,
      String attribute) {
    return values(mirrors, file, block, annotation, attribute, true)
        .map(SourceMetadataScanner::mediaValues);
  }

  /** QUARKUS literal path values from the index. */
  static Optional<List<String>> pathValues(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String block,
      String annotation) {
    List<String> textual = SourceMetadataScanner.annotationArguments(block, annotation);
    // Occurrence-count parity, as in arguments(): the textual consumers
    // union over every occurrence; the index answers from one mirror.
    if (textual.size() != 1) {
      return Optional.empty();
    }
    return uniqueMirror(mirrors, annotation, false)
        .filter(mirror -> mirrorCovers(mirror, textual))
        .map(JavacFrameworkAnnotations::renderedArguments)
        .filter(JavacFrameworkAnnotations::renderIsUsable)
        .map(args -> SourceMetadataScanner.literalPathValues(
            SourceMetadataScanner.selectedValue(args, "value")))
        .filter(Optional::isPresent)
        .map(Optional::orElseThrow)
        .map(literals -> List.copyOf(new LinkedHashSet<>(literals)));
  }

  /** Reports whether a mapping annotation names an explicit path attribute. */
  static Optional<Boolean> hasExplicitMappingPath(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation) {
    return arguments(mirrors, file, block, annotation, true).value()
        .map(args -> SourceMetadataScanner.attributeValue(args, "value") != null
            || SourceMetadataScanner.attributeValue(args, "path") != null);
  }

  /**
   * Condition-annotation evidence, rendered from the index mirrors,
   * with the issue #202 conflict flag (the fail-closed values seam).
   *
   * <p>The presence gate consults the mirror (issue #202 §3.3): a name
   * that is textually absent but has a unique covering mirror is an
   * authority conflict (an escape-spelled or otherwise
   * capture-invisible spelling — javac knows the condition exists),
   * so the whole set fails closed rather than silently skipping it.
   */
  static ValuesOutcome conditionAnnotationsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      List<String> names,
      boolean canonical) {
    List<String> result = new ArrayList<>();
    // CodeRabbit CR-1 (PR #208): an ordinary decline on ONE name must
    // not mask a CONFLICT on a LATER name — the conflict is
    // authoritative for the whole set. Ordinary declines are therefore
    // sticky flags, and the ordinary decline is returned only after
    // every name has been checked and none conflicted (the D4-only and
    // flag-off fallbacks are preserved: a set with ordinary declines
    // and no conflict still declines to the textual re-guess).
    boolean declined = false;
    for (String name : names) {
      ConditionName outcome = conditionName(mirrors, file, block, name, canonical);
      if (outcome.conflict()) {
        return new ValuesOutcome(Optional.empty(), true);
      }
      if (outcome.declined()) {
        declined = true;
        continue;
      }
      if (outcome.evidence() != null) {
        result.add(outcome.evidence());
      }
    }
    if (declined) {
      return ValuesOutcome.DECLINED;
    }
    return new ValuesOutcome(Optional.of(List.copyOf(new LinkedHashSet<>(result))), false);
  }

  /** One condition name's outcome: skip, decline, conflict, or evidence. */
  private record ConditionName(
      boolean conflict, boolean declined, String evidence) {}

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
        uniqueMirror(mirrors, name, canonical);
    if (!present) {
      // Issue #202 §3.3: a textually-absent name with a unique
      // covering mirror is an authority conflict (an escape-spelled or
      // otherwise capture-invisible spelling — javac knows the
      // condition exists), not a silent skip.
      return mirror.isPresent() && mirrorCovers(mirror.orElseThrow(), List.of())
          ? new ConditionName(true, false, null)
          : new ConditionName(false, false, null);
    }
    if (mirror.isEmpty()) {
      return new ConditionName(false, true, null);
    }
    List<String> textual = canonical
        ? SourceMetadataScanner.annotationArguments(file, block, name)
        : SourceMetadataScanner.annotationArguments(block, name);
    // Occurrence-count parity, as in arguments(): the textual consumers
    // union over every occurrence; the index answers from one mirror.
    if (textual.size() != 1) {
      return mirrorCovers(mirror.orElseThrow(), textual)
          ? new ConditionName(true, false, null)
          : new ConditionName(false, true, null);
    }
    if (!mirrorCovers(mirror.orElseThrow(), textual)) {
      return new ConditionName(false, true, null);
    }
    String args = JavacFrameworkAnnotations.renderedArguments(mirror.orElseThrow());
    if (!JavacFrameworkAnnotations.renderIsUsable(args)) {
      return new ConditionName(false, true, null);
    }
    return new ConditionName(false, false, args.isEmpty()
        ? "@" + mirror.orElseThrow().canonicalName()
        : "@" + mirror.orElseThrow().canonicalName() + "(" + args + ")");
  }

  /** Returns the unique gate-matching mirror's arguments, or declines. */
  private static ArgumentsOutcome arguments(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation,
      boolean canonical) {
    List<String> textual = canonical
        ? SourceMetadataScanner.annotationArguments(file, block, annotation)
        : SourceMetadataScanner.annotationArguments(block, annotation);
    // Occurrence-count parity: the textual consumers union over EVERY
    // occurrence (a nested @Name inside another annotation's arguments
    // counts), while the index path answers from the one declaration
    // mirror — any count other than exactly one declines.
    if (textual.size() != 1) {
      // Issue #202 slice 2: the count-parity failure with a unique,
      // covering mirror present is an AUTHORITY CONFLICT — an
      // ASCII-named index mirror the textual occurrence set cannot
      // denote (a JLS 3.3 unicode-escape spelling, a nested
      // same-simple-name occurrence, or an @-name whitespace
      // spelling). The decline is authoritative: the consumer fails
      // closed instead of re-guessing from the very capture the
      // mirror set could not correlate. Without a covering mirror
      // (flag off, index miss, value-less mirror) this stays a
      // NON-CONFLICT decline and the textual re-guess keeps firing.
      Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
          uniqueMirror(mirrors, annotation, canonical);
      if (mirror.isPresent() && mirrorCovers(mirror.orElseThrow(), textual)) {
        return new ArgumentsOutcome(Optional.empty(), true);
      }
      return ArgumentsOutcome.DECLINED;
    }
    return new ArgumentsOutcome(
        uniqueMirror(mirrors, annotation, canonical)
            .filter(mirror -> mirrorCovers(mirror, textual))
            .map(JavacFrameworkAnnotations::renderedArguments)
            .filter(JavacFrameworkAnnotations::renderIsUsable),
        false);
  }

  /** Returns the unique mirror for one gate-accepted annotation name. */
  private static Optional<JavacSourceSymbolIndex.AnnotationInfo> uniqueMirror(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors, String name, boolean canonical) {
    List<JavacSourceSymbolIndex.AnnotationInfo> matches = mirrors.stream()
        .filter(mirror -> JavacFrameworkAnnotations.simpleName(mirror).equals(name))
        .filter(mirror -> !canonical
            || SourceMetadataScanner.canonicalSpringAnnotationTypes(name)
                .contains(mirror.canonicalName()))
        .toList();
    return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
  }

  /**
   * Reports whether a mirror can stand in for the textual occurrences.
   * Unresolved annotation types yield value-less mirrors (javac drops the
   * element values of error-typed annotations): when the textual
   * occurrence carried arguments, declining is the safe direction.
   */
  private static boolean mirrorCovers(
      JavacSourceSymbolIndex.AnnotationInfo mirror, List<String> textualArguments) {
    return !mirror.values().isEmpty()
        || textualArguments.stream().noneMatch(args -> !args.isBlank());
  }
}
