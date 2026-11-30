package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * javac index shapes for the proxy-target type matching (issue #89).
 *
 * <p>Every shape is javac's resolution of an ACTUAL indexed
 * declaration — the proxy method's declaring type, resolved through
 * the #77/#90-normalized {@code ownerTypeFor} anchor — and every
 * method declines (empty / false) on every decline path (flag off,
 * absent index, misanchored or anonymous owner, duplicate names,
 * error-shaped or LOCAL/ANONYMOUS nesting kinds, ambiguous or
 * unusable shapes). The opt-out gate lives INSIDE: with the flag off
 * the seam is empty and the matching surface keeps its exact textual
 * behavior.
 *
 * <p>Participation rule (PLAN-89 §3): the shape arm fills a textual
 * FALSE vacuum only (repair-only) — a textual TRUE is never
 * overridden. The seam carries NO evidence channel: a decline IS the
 * textual answer.
 */
final class JavacProxyTargetTypeShapes {
  private final SourceMetadataScanner scanner;

  /** Lazily-built usable simple-name counts (one scan per instance). */
  private Map<String, Long> usableSimpleNameCounts;

  private JavacProxyTargetTypeShapes(SourceMetadataScanner scanner) {
    this.scanner = scanner;
  }

  /** Returns the shapes bound to one scanner's context. */
  static JavacProxyTargetTypeShapes of(SourceMetadataScanner scanner) {
    return new JavacProxyTargetTypeShapes(scanner);
  }

  /**
   * The unique usable index type declaring the proxy target's method,
   * or empty on every decline. The owner anchor is the shared
   * {@code ownerTypeFor} helper (the #77/#90 {@code declarationStart}
   * normalization — NEVER the raw {@code typeContaining(file,
   * method.start())}); a misanchored or anonymous (`unknown`) owner
   * names no index type and declines. A duplicate-name file is a
   * compile error the index flags unusable.
   */
  Optional<JavacSourceSymbolIndex.TypeInfo> declaringType(
      SourceMetadataScannerState.ProxyTarget target) {
    if (!JavacSourceSymbolIndex.enabled() || target == null) {
      return Optional.empty();
    }
    Optional<JavacSourceSymbolIndex> index =
        JavacSourceSymbolIndex.of(scanner.context);
    if (index.isEmpty()) {
      return Optional.empty();
    }
    String owner = scanner.ownerTypeFor(target.file(), target.method());
    List<JavacSourceSymbolIndex.TypeInfo> usable = index.orElseThrow()
        .typesIn(target.file().path()).stream()
        .filter(type -> type.canonicalName().equals(owner)
            || type.binaryName().equals(owner))
        .filter(JavacFrameworkAnnotations::shapeIsUsable)
        // REVIEW_89_1 (MAJOR): the name-keyed lookup alone trusts the
        // textual span-to-name mapping; an anchor misattribution to a
        // same-named usable sibling would fabricate a repair. The
        // resolved shape must actually DECLARE the method — the data
        // is already in the record, and the decline is the safe
        // direction (receipt M8: under the raw-anchor mutation, a row
        // naming the misattributed sibling does not repair).
        // REVIEW_89_2: METHOD kind only — constructors are indexed
        // with the owner's simple name, so a sibling class NAMED like
        // the method would pass a kind-less name test through its
        // implicit constructor (receipt M9).
        .filter(type -> type.members().stream()
            .anyMatch(member -> "method".equals(member.kind())
                && member.name().equals(target.method().name())))
        .toList();
    return usable.size() == 1
        ? Optional.of(usable.get(0))
        : Optional.empty();
  }

  /**
   * Whether the metadata spelling names the declaring type, through
   * the shape arm only (a textual FALSE vacuum). The qualified arm is
   * EXACT and case-sensitive (the canonical and binary spellings of
   * the SAME indexed declaration); the unqualified arm mirrors the
   * textual arm-3 semantics (case-insensitive, uniqueness-required)
   * at INDEX granularity. A spelling with generic arguments declines
   * — the shape arm never erases generics (PLAN-89 D1). A dotless
   * `$`-spelling of a default-package nested type is unreachable by
   * the qualified arm (no dot) and never equals the unqualified
   * simple segment — a documented unfilled vacuum, safe by decline.
   * Cost note (REVIEW_89_1): the usable simple-name counts are
   * memoized per SEAM INSTANCE, and the seam is constructed per
   * proxy target — O(targets x files) in the worst case, accepted:
   * the counts scan is lazy and only the unqualified vacuum arm
   * triggers it.
   */
  boolean shapeMatches(
      String metadataType,
      Supplier<Optional<JavacSourceSymbolIndex.TypeInfo>> declaringType) {
    if (!JavacSourceSymbolIndex.enabled()
        || metadataType == null
        || metadataType.contains("<")) {
      return false;
    }
    Optional<JavacSourceSymbolIndex.TypeInfo> shape = declaringType.get();
    if (shape.isEmpty()) {
      return false;
    }
    String normalized = metadataType.trim();
    if (normalized.contains(".")) {
      return normalized.equals(shape.orElseThrow().canonicalName())
          || normalized.equals(shape.orElseThrow().binaryName());
    }
    if (!normalized.equalsIgnoreCase(
        simpleSegment(shape.orElseThrow().canonicalName()))) {
      return false;
    }
    return usableSimpleNameCounts().getOrDefault(normalized, 0L) == 1L;
  }

  /**
   * The case-insensitive counts of every usable index type's simple
   * name across the scanned files, computed once per seam instance
   * (the unqualified arm's uniqueness filter — never a per-row
   * rescan). The map's equivalence is {@code String
   * .CASE_INSENSITIVE_ORDER} — the SAME relation as the
   * {@code equalsIgnoreCase} comparisons the counts feed: a
   * lowercased-key map would diverge for case-fold variants
   * (`Inner` vs dotless-ı `ınner`, CodeRabbit CR-1) and under-declare
   * the ambiguity.
   */
  private Map<String, Long> usableSimpleNameCounts() {
    if (usableSimpleNameCounts != null) {
      return usableSimpleNameCounts;
    }
    Optional<JavacSourceSymbolIndex> index =
        JavacSourceSymbolIndex.of(scanner.context);
    if (index.isEmpty()) {
      usableSimpleNameCounts = Map.of();
      return usableSimpleNameCounts;
    }
    Map<String, Long> counts =
        new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (JavacSourceSymbolIndex.TypeInfo type
          : index.orElseThrow().typesIn(file.path())) {
        if (!JavacFrameworkAnnotations.shapeIsUsable(type)) {
          continue;
        }
        String simple = simpleSegment(type.canonicalName());
        if (!simple.isEmpty()) {
          counts.merge(simple, 1L, Long::sum);
        }
      }
    }
    usableSimpleNameCounts = counts;
    return usableSimpleNameCounts;
  }

  /** The raw last dot-segment of a spelling (no generic erasure). */
  private static String simpleSegment(String spelling) {
    if (spelling == null) {
      return "";
    }
    return spelling.substring(spelling.lastIndexOf('.') + 1);
  }
}
