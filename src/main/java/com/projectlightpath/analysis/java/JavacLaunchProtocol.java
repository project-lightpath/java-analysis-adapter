package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Issue #165: the JEP 512 launch-protocol correlation seam. A textual main
 * candidate that the classic {@code isClassicMain} arm rejected is
 * re-examined against the javac index: when the estate declares
 * {@code javaRelease >= 25}, the correlated member's CANONICAL shape
 * decides launchability (JEP 512, final in JDK 25: static or instance,
 * {@code void} return, zero or one {@code java.lang.String[]} parameter,
 * any access except private — the launcher rejects private mains).
 *
 * <p>Mirrors the {@link JavacFrameworkAnnotations} /
 * {@link JavacFrameworkMemberLookup} discipline: silent decline when the
 * seam is off, the owner is absent or ambiguous, or the member is an error
 * type — and the index's canonical spellings, never a textual protocol
 * regex, are the shape truth.
 *
 * <p>Member selection correlates the textual declaration with its indexed
 * member by SOURCE POSITION (the textual declaration line must fall within
 * the indexed member's inclusive line span — probe-verified aligned,
 * including annotated declarations, where javac's element position starts
 * at the annotations). Position correlation replaces the arity-only
 * lookup, so a class with same-arity different-shape overloads on
 * SEPARATE lines ({@code void main(String[])} alongside
 * {@code void main(int[])}) resolves each declaration to its own member
 * instead of declining as ambiguous: within one owner, name + erasure is
 * unique in legal Java (same-erasure duplicates are rejected by javac and
 * dropped by the index), so position cannot borrow another declaration's
 * shape.
 * SAME-LINE same-arity overloads are disambiguated by the OFFSET
 * discriminator: the textual match start (the anchor char immediately
 * before the declaration) is always <= the indexed member's own start
 * offset, and the declaration's member is the unique one with the
 * smallest start offset at or after the anchor (probe-verified; no token
 * can sit between the anchor and the declaration's first token) — so a
 * launchable {@code main(String[])} sharing a line with an equal-arity
 * overload still emits, and comment-corrupted parameter text cannot
 * cause mis-attribution (the offset, not the corrupted textual arity,
 * pins the declaration's identity; the index's canonical shape remains
 * the truth).
 */
final class JavacLaunchProtocol {
  private static final Pattern DOLLAR_DIGIT = Pattern.compile("\\$\\d");

  private JavacLaunchProtocol() {}

  /**
   * The correlated launchable main member for one textual candidate, or
   * empty when the index declines or the shape is not launchable. The
   * lookup uses the method's OWN name — the caller's precondition
   * guarantees it is {@code "main"} — so a non-main method can never be
   * correlated against a class's real main (the review-r1 wrong-attribution
   * guard).
   *
   * <p>Source-file identity (CodeRabbit round 2): the unique usable owner
   * must be declared in the SAME file as the textual declaration. Without
   * this, a flat-named nested type in a compact file (the documented
   * {@code Helper} residual — the textual layer renders its members with
   * the flat name) could validate its shape against a same-named top-level
   * type declared in a DIFFERENT file.
   */
  static Optional<JavacSourceSymbolIndex.MemberInfo> launchableMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.MethodInfo method,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    if (!JavacSourceSymbolIndex.enabled()
        || declaringType == null
        || declaringType.isEmpty()
        || DOLLAR_DIGIT.matcher(declaringType).find()) {
      return Optional.empty();
    }
    Optional<JavacSourceSymbolIndex> index = JavacSourceSymbolIndex.of(scanner.context);
    if (index.isEmpty()) {
      return Optional.empty();
    }
    // The JavacFrameworkMemberLookup owner discipline: a unique,
    // shape-usable owner entry (an integrity-failed index serves empty
    // maps, so it declines here fail-close), declared in the textual
    // declaration's own file.
    java.nio.file.Path declarationFile =
        file.path().toAbsolutePath().normalize();
    List<JavacSourceSymbolIndex.TypeInfo> usable =
        index.orElseThrow().type(declaringType).stream()
            .filter(JavacFrameworkAnnotations::shapeIsUsable)
            .filter(type -> declarationFile.equals(type.file()))
            .toList();
    if (usable.size() != 1) {
      return Optional.empty();
    }
    List<JavacSourceSymbolIndex.MemberInfo> correlated =
        usable.get(0).members().stream()
            .filter(member -> member.name().equals(method.name()))
            .filter(member -> "method".equals(member.kind()))
            // Error-type members STAY available during position and arity
            // correlation (CodeRabbit round 4): filtering them earlier lets
            // an unresolved-parameter declaration select — and borrow the
            // shape of — its resolvable same-line sibling. The error member
            // is rejected after its declaration has been selected.
            .filter(member -> positionContains(member.position(), method.line()))
            .toList();
    if (correlated.size() > 1) {
      // Same-line overloads share the line span (CodeRabbit round 2):
      // disambiguate by the OFFSET discriminator first (issue #165
      // appendix B) — the textual match start (the anchor char
      // immediately before the declaration) is always <= the indexed
      // member's own start offset, and the declaration's member is the
      // UNIQUE one with the smallest start offset at or after the anchor
      // (probe-verified on same-line pairs; no token can sit between the
      // anchor and the declaration's first token).
      long anchor = method.start();
      List<JavacSourceSymbolIndex.MemberInfo> atOrAfterAnchor =
          correlated.stream()
              .filter(member -> member.position().startOffset() >= anchor)
              .toList();
      if (!atOrAfterAnchor.isEmpty()) {
        long minimum = atOrAfterAnchor.stream()
            .mapToLong(member -> member.position().startOffset())
            .min().orElse(-1);
        List<JavacSourceSymbolIndex.MemberInfo> selected =
            atOrAfterAnchor.stream()
                .filter(member -> member.position().startOffset() == minimum)
                .toList();
        if (selected.size() == 1) {
          correlated = selected;
        }
      }
    }
    if (correlated.size() > 1) {
      // The arity fallback: DEFENSIVE-ONLY — position() collapses a
      // negative start offset to a null position, so every candidate
      // carries a real offset and this branch is unreachable for real
      // declarations (kept for the same reason other defensive arms
      // are). Disambiguate by textual arity when it is countable — a
      // corrupted count (-1) keeps the conservative decline.
      int arity =
          JavacFrameworkAnnotations.parameterArity(method.parameters());
      if (arity >= 0) {
        correlated = correlated.stream()
            .filter(member -> member.parameterTypes().size() == arity)
            .toList();
      }
    }
    if (correlated.size() != 1) {
      return Optional.empty();
    }
    return correlated.stream()
        .filter(member -> !member.errorType())
        .filter(JavacLaunchProtocol::isLaunchableShape)
        .findFirst();
  }

  /**
   * The evidence spelling of one launchable main, per the PLAN-165 grammar:
   * no access modifier, an optional {@code static} prefix, the canonical
   * parameter shape — for example {@code "void main()"},
   * {@code "static void main(String[])"}.
   */
  static String shapeSpelling(JavacSourceSymbolIndex.MemberInfo member) {
    return (member.staticMember() ? "static " : "")
        + "void " + member.name()
        + "(" + (member.parameterTypes().isEmpty() ? "" : "String[]") + ")";
  }

  /**
   * True when the indexed member's inclusive line span contains the textual
   * declaration line. An UNKNOWN position (null, or a non-positive line)
   * declines — the conservative direction.
   */
  private static boolean positionContains(
      JavacSourceSymbolIndex.MemberPosition position, long line) {
    return position != null
        && position.startLine() > 0
        && line > 0
        && position.startLine() <= line
        && line <= position.endLine();
  }

  /** JEP 512 launchable shape: void return, no or one String[] parameter, non-private. */
  private static boolean isLaunchableShape(JavacSourceSymbolIndex.MemberInfo member) {
    return member.returnType().equals("void")
        && (member.parameterTypes().isEmpty()
            || member.parameterTypes().equals(List.of("java.lang.String[]")))
        && !"private".equals(member.access());
  }
}
