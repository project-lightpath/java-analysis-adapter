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
 * ({@code mirrorUnattributed}: a unique mirror that the textual
 * occurrence set cannot denote) is split by provability (issue #209
 * slice 3): when the mirror can PROVABLY yield the answer
 * (value-bearing with a usable render, and literals present for the
 * Quarkus path kind) the seam ANSWERS FROM THE MIRROR through the
 * same chain a clean site uses; {@code mirrorUnattributed} fires only
 * for the UNPROVABLE conflict (a value-less mirror, an unusable
 * render, or unextractable literals), where the consumer fails closed
 * with {@code profile_mirror_unattributed} /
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
  record ArgumentsOutcome(Optional<String> value, boolean mirrorUnattributed) {
    static final ArgumentsOutcome DECLINED =
        new ArgumentsOutcome(Optional.empty(), false);
  }

  /**
   * One literal-path-values answer plus the issue #209 conflict flag:
   * {@code mirrorUnattributed} is true exactly when a unique covering
   * mirror exists but cannot yield a usable answer (value-less, an
   * unusable render, or no literals) — the textual re-guess that
   * follows is known-contaminated and the route facts must carry the
   * decline's evidence.
   */
  record PathValuesOutcome(Optional<List<String>> value, boolean mirrorUnattributed) {
    static final PathValuesOutcome DECLINED =
        new PathValuesOutcome(Optional.empty(), false);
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

  /**
   * The #262 registry-pilot form (the Quarkus media arms): the
   * pre-computed canonical textual set + the row's canonical mirror
   * set — see {@link #argumentsOutcome(List, String, List, Set)}.
   */
  static ValuesOutcome valuesOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String annotation,
      String attribute,
      List<String> textual,
      java.util.Set<String> canonicalSet) {
    ArgumentsOutcome args = argumentsOutcome(mirrors, annotation, textual, canonicalSet);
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

  /**
   * QUARKUS literal path values from the index, with the issue #209
   * conflict flag. On the count-parity conflict the seam first tries
   * the mirror-answer (value-bearing mirror, usable render, literals
   * present — the same chain a clean site uses); when the mirror
   * cannot yield a usable answer the conflict is UNPROVABLE and the
   * caller's textual re-guess is known-contaminated
   * ({@code mirrorUnattributable}).
   */
  /**
   * QUARKUS literal path values, with the issue #209 conflict flag —
   * the #262 registry-pilot form: the caller supplies the canonical
   * occurrence arguments (the row-filtered textual parity set) and
   * the row's canonical mirror set. On the count-parity conflict the
   * seam first tries the mirror-answer (a value-bearing SET-MATCHING
   * mirror, usable render, literals present); when the mirror cannot
   * yield a usable answer the conflict is UNPROVABLE and the caller's
   * textual re-guess is known-contaminated ({@code mirrorUnattributable}).
   */
  static PathValuesOutcome pathValuesOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String annotation,
      List<String> textual,
      java.util.Set<String> canonicalSet) {
    if (textual.size() != 1) {
      Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
          uniqueMirror(mirrors, annotation, canonicalSet);
      if (mirror.isPresent() && mirrorCovers(mirror.orElseThrow(), textual)) {
        Optional<List<String>> answered = mirrorPathAnswer(mirror.orElseThrow());
        if (answered.isPresent()) {
          return new PathValuesOutcome(answered, false);
        }
        return new PathValuesOutcome(Optional.empty(), true);
      }
      return PathValuesOutcome.DECLINED;
    }
    return new PathValuesOutcome(
        uniqueMirror(mirrors, annotation, canonicalSet)
            .filter(mirror -> mirrorCovers(mirror, textual))
            // CR-round follow-up F1 (PR #216): sentinel-bearing mirrors
            // decline on the clean arm.
            .filter(JavacFrameworkAnnotationValues::mirrorReadable)
            .map(JavacFrameworkAnnotations::renderedArguments)
            .filter(JavacFrameworkAnnotations::renderIsUsable)
            .map(args -> SourceMetadataScanner.literalPathValues(
                SourceMetadataScanner.selectedValue(args, "value")))
            .filter(Optional::isPresent)
            .map(Optional::orElseThrow)
            .map(literals -> List.copyOf(new LinkedHashSet<>(literals))),
        false);
  }

  /** The mirror's provably-usable literal path values, or empty. */
  private static Optional<List<String>> mirrorPathAnswer(
      JavacSourceSymbolIndex.AnnotationInfo mirror) {
    if (mirror == null) {
      return Optional.empty();
    }
    return mirrorAnswer(mirror)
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
   * The controller and the per-name resolution live in
   * {@link JavacFrameworkConditionValues} (the issue #209 PMD-forced
   * extraction - behavior-identical, documented in GREEN_209_01).
   */
  static ValuesOutcome conditionAnnotationsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      List<String> names,
      boolean canonical) {
    return JavacFrameworkConditionValues.conditionAnnotationsOutcome(
        mirrors, file, block, names, canonical);
  }

  /**
   * The mirror's PROVABLY-usable rendered arguments, or empty when the
   * mirror cannot answer (issue #209 slice 3, PLAN-209 §2): the mirror
   * must be VALUE-BEARING (an empty render is vacuously usable, so
   * render usability alone cannot detect the value-less mirror of an
   * unresolved annotation type), READABLE (free of javac's
   * {@code <error>} sentinel), and its render usable — the same
   * render a clean site uses.
   */
  static Optional<String> mirrorAnswer(
      JavacSourceSymbolIndex.AnnotationInfo mirror) {
    if (mirror.values().isEmpty() || !mirrorReadable(mirror)) {
      return Optional.empty();
    }
    String args = JavacFrameworkAnnotations.renderedArguments(mirror);
    return JavacFrameworkAnnotations.renderIsUsable(args)
        ? Optional.of(args)
        : Optional.empty();
  }

  /**
   * Reports whether the mirror's element values are free of javac's
   * {@code <error>} sentinel (CodeRabbit CR-1 + the CR-round follow-up
   * F1, PR #216): an unresolved CONSTANT renders as the sentinel
   * String — QUOTED, so render usability ignores it — and would
   * fabricate an {@code <error>} value. EVERY arm that renders a
   * mirror's arguments as an answer, clean or conflict, gates on
   * this; a sentinel-bearing mirror declines (no authority claim) on
   * the clean arms and is UNPROVABLE on the conflict arms.
   */
  static boolean mirrorReadable(
      JavacSourceSymbolIndex.AnnotationInfo mirror) {
    return mirror.values().values().stream()
        .noneMatch(value -> value.contains("<error>"));
  }

  /** Returns the unique gate-matching mirror's arguments, or declines. */
  private static ArgumentsOutcome arguments(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String annotation,
      boolean canonical) {
    return argumentsOutcome(mirrors, file, block, annotation, canonical);
  }

  /**
   * The #262 registry-pilot form: the textual parity set is
   * PRE-COMPUTED by the caller (the canonical occurrence arguments of
   * the surface row) and the mirror filter is the row's canonical SET
   * (a {@code demo.Path} lookalike mirror is never adopted; a
   * canonical REST mirror stays VALUES-authoritative). The Quarkus
   * value arms use this form.
   */
  static ArgumentsOutcome argumentsOutcome(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String annotation,
      List<String> textual,
      java.util.Set<String> canonicalSet) {
    // Occurrence-count parity, as in the boolean form: the textual
    // consumers union over every occurrence (a nested @Name inside
    // another annotation's arguments counts), while the index path
    // answers from the one declaration mirror — any count other than
    // exactly one declines.
    if (textual.size() != 1) {
      Optional<JavacSourceSymbolIndex.AnnotationInfo> mirror =
          uniqueMirror(mirrors, annotation, canonicalSet);
      if (mirror.isPresent() && mirrorCovers(mirror.orElseThrow(), textual)) {
        Optional<String> answered = mirrorAnswer(mirror.orElseThrow());
        if (answered.isPresent()) {
          return new ArgumentsOutcome(answered, false);
        }
        return new ArgumentsOutcome(Optional.empty(), true);
      }
      return ArgumentsOutcome.DECLINED;
    }
    return new ArgumentsOutcome(
        uniqueMirror(mirrors, annotation, canonicalSet)
            .filter(mirror -> mirrorCovers(mirror, textual))
            .filter(JavacFrameworkAnnotationValues::mirrorReadable)
            .map(JavacFrameworkAnnotations::renderedArguments)
            .filter(JavacFrameworkAnnotations::renderIsUsable),
        false);
  }

  /**
   * Returns the unique gate-matching mirror's arguments, or declines
   * (issue #209: the package-private outcome surface for the route
   * callers, which need the unprovable-conflict flag to mark their
   * textual re-guesses).
   */
  static ArgumentsOutcome argumentsOutcome(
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
        // Issue #209 slice 3: the conflict mirror may PROVABLY hold the
        // answer — value-bearing with a usable render — in which case
        // the seam answers from it through the same chain a clean site
        // uses (the conflict disqualified the TEXTUAL set, which is
        // not consulted). Without a provable answer (a value-less
        // mirror — including the vacuous-mirrorCovers shapes — or an
        // unusable render) javac holds a value we cannot read and the
        // conflict stays fail-closed (issue #202 slice 2).
        Optional<String> answered = mirrorAnswer(mirror.orElseThrow());
        if (answered.isPresent()) {
          return new ArgumentsOutcome(answered, false);
        }
        return new ArgumentsOutcome(Optional.empty(), true);
      }
      return ArgumentsOutcome.DECLINED;
    }
    return new ArgumentsOutcome(
        uniqueMirror(mirrors, annotation, canonical)
            .filter(mirror -> mirrorCovers(mirror, textual))
            // CR-round follow-up F1 (PR #216): a sentinel-bearing
            // mirror (an unresolved CONSTANT) declines on the clean
            // arm too — never a fabricated "<error>" value.
            .filter(JavacFrameworkAnnotationValues::mirrorReadable)
            .map(JavacFrameworkAnnotations::renderedArguments)
            .filter(JavacFrameworkAnnotations::renderIsUsable),
        false);
  }

  /**
   * Returns the unique gate-accepted mirror for one annotation name
   * (#262 registry pilot): the SET-parameterized form. {@code null}
   * keeps the pre-pilot no-filter behavior; a set adopts only mirrors
   * whose canonical name it contains.
   */
  static Optional<JavacSourceSymbolIndex.AnnotationInfo> uniqueMirror(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors, String name,
      java.util.Set<String> canonicalSet) {
    List<JavacSourceSymbolIndex.AnnotationInfo> matches = mirrors.stream()
        .filter(mirror -> JavacFrameworkAnnotations.simpleName(mirror).equals(name))
        .filter(mirror -> canonicalSet == null
            || canonicalSet.contains(mirror.canonicalName()))
        .toList();
    return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
  }

  /** Returns the unique mirror for one gate-accepted annotation name. */
  static Optional<JavacSourceSymbolIndex.AnnotationInfo> uniqueMirror(
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors, String name, boolean canonical) {
    // The boolean form delegates: canonical=true resolves the MERGED
    // Spring set (route+proxy+bean maps — the condition lane's
    // JFCV:96 semantics stay byte-identical); false keeps no filter.
    return uniqueMirror(mirrors, name,
        canonical ? SourceMetadataScanner.canonicalSpringAnnotationTypes(name) : null);
  }

  /**
   * Reports whether a mirror can stand in for the textual occurrences.
   * Unresolved annotation types yield value-less mirrors (javac drops the
   * element values of error-typed annotations): when the textual
   * occurrence carried arguments, declining is the safe direction.
   */
  static boolean mirrorCovers(
      JavacSourceSymbolIndex.AnnotationInfo mirror, List<String> textualArguments) {
    return !mirror.values().isEmpty()
        || textualArguments.stream().noneMatch(args -> !args.isBlank());
  }
}
