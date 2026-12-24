package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.Set;

/**
 * PLAN-354 §5.2 Phase C (probe W1, the raw-split sweep): the
 * JOIN-AWARE segmentation of resolved-declaration renderings — the
 * {@link DeclaringFileResolution#joinNormalized} discipline (only
 * TRUE nesting-join {@code $} positions convert; the {@code $}s
 * inside simple names stay raw), replacing the raw
 * {@code Math.max(lastIndexOf('$'), lastIndexOf('.'))} split and the
 * {@code replace('$','.')} construction that fabricated
 * {@code "A.B"} from a literal-{@code $} name {@code "A$B"}.
 *
 * <p>EXTRACTED from {@link WildcardBindingUniverse} as a PMD-forced
 * placement change (the java-lint lane's GodClass WMC threshold —
 * the {@code JavacMemberDiagnostics} precedent); behavior identical,
 * receipted in the commit message per the AGENTS placement rule.
 */
final class JoinAwareSegmentation {

  private JoinAwareSegmentation() {}

  /**
   * The JOIN-AWARE simple name of one resolved declaration. The raw
   * split mis-segments a {@code $}-in-name simple name — a top-level
   * {@code sealed class A$B} yields segment {@code "B"} and a true
   * NAMER silently escapes the sibling sweep (the FAIL-OPEN the
   * charter receipts). The declared type's own name never contains a
   * nesting join (joins exist only BETWEEN rendering segments), so
   * the name is read from the declaration itself
   * ({@link SourceMetadataScanner#innermostType} at the declaration
   * start — the type's own span contains its own start), which is
   * join-free by construction and {@code $}-native. Degradation: when
   * no textual declaration matches the start (a constructed
   * rendering), today's raw split stands (behavior-identical).
   * Local-class ordinals: the rendering renders {@code Nested$1L}
   * where the raw split yields {@code 1L} and the declared name is
   * {@code L} — the source spelling a clause actually uses — so the
   * declared-name read is the javac-correct segment; the flip
   * direction is fail-closed (a previously-escaping namer now
   * applies its admission predicate), the safe direction.
   */
  static String simpleName(
      SourceMetadataScannerState.SourceFile file,
      int declarationStart,
      String rendering) {
    SourceMetadataScannerState.TypeInfo declared =
        SourceMetadataScanner.innermostType(file, declarationStart);
    if (declared != null) {
      return declared.name();
    }
    return rendering.substring(
        Math.max(rendering.lastIndexOf('$'), rendering.lastIndexOf('.')) + 1);
  }

  /**
   * The JOIN-NORMALIZED dotted spelling of one resolved declaration's
   * rendering. The join positions are indexed in the CANONICAL
   * rendering's coordinates ({@code typeContaining} at the
   * declaration start), so a rendering equal to the canonical
   * rendering converts exactly; a rendering that is a SUFFIX of the
   * canonical one (the probe fixtures' package-less spellings)
   * inherits the canonical's joins shifted into its own coordinates;
   * any other constructed rendering keeps today's raw replace
   * (behavior-identical degradation).
   *
   * <p>SUFFIX-OVERLAP BOUNDARY PROBE (FIX batch M8, probed 2026-12-24,
   * scratch, deleted): the suffix path is cut-position-invariant,
   * including the MID-SEGMENT cut — a suffix shifts EVERY character
   * uniformly, so a canonical join at index {@code i} maps onto the
   * rendering's own {@code '$'} exactly ({@code "uter$X$Y"} of
   * canonical {@code "pkg.Outer$X$Y"} normalizes to
   * {@code "uter.X.Y"}, both joins converted); a join cut off by the
   * suffix start is dropped ({@code "Y"} keeps its literal self);
   * {@code joinNormalized} only converts positions holding a
   * {@code '$'}, so a mis-shifted join landing on a non-join
   * character is inert. Boundary cells probed: canonical-equal,
   * package-less suffix, single-segment suffix, mid-segment cut,
   * empty rendering (guarded), and the literal-{@code $} name
   * ({@code "A$B"} — the name's own {@code '$'} is NOT a join and
   * stays raw).
   */
  static String dotted(
      SourceMetadataScannerState.SourceFile file,
      int declarationStart,
      String rendering) {
    String canonical =
        SourceMetadataScanner.typeContaining(file, declarationStart);
    Set<Integer> joins =
        SourceMetadataScannerTextLayer16.typeContainingJoins(
            file, declarationStart);
    if (canonical.equals(rendering)) {
      return DeclaringFileResolution.joinNormalized(rendering, joins);
    }
    if (!rendering.isEmpty() && canonical.endsWith(rendering)) {
      int shift = canonical.length() - rendering.length();
      Set<Integer> shifted = new HashSet<>();
      for (int join : joins) {
        if (join - shift >= 0) {
          shifted.add(join - shift);
        }
      }
      return DeclaringFileResolution.joinNormalized(rendering, shifted);
    }
    return rendering.replace('$', '.');
  }
}
