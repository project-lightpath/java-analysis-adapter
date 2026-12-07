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
 * member by the OFFSET WINDOW: the member whose start offset lies in
 * [textual match start, textual match end) — the anchor char immediately
 * before the declaration (structurally <= the declaration's first token,
 * which is where javac starts the member) and the body brace or
 * semicolon. The window contains exactly the declaration's own header
 * tokens, so within one owner (where name + erasure is unique in legal
 * Java — same-erasure duplicates are rejected by javac and dropped by
 * the index) no declaration can borrow another's shape, on the same line
 * or on separate lines. The window REPLACES the earlier line-span
 * correlation (appendix C, CodeRabbit round 6 finding 1): the textual
 * method line derives from an annotation-position heuristic over raw
 * source, which a comment containing {@code @} can shift onto a
 * sibling's line — offsets are immune to that corruption, and
 * comment-corrupted parameter text cannot cause mis-attribution either
 * (the offset window, not the corrupted textual arity, pins the
 * declaration's identity; the index's canonical shape remains the
 * truth).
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
            // Error-type members STAY available during correlation
            // (CodeRabbit round 4): filtering them earlier lets an
            // unresolved-parameter declaration select — and borrow the
            // shape of — its resolvable same-line sibling. The error member
            // is rejected after its declaration has been selected.
            .filter(member -> withinDeclarationWindow(member, method))
            .toList();
    if (correlated.size() > 1) {
      // DEFENSIVE-ONLY (appendix B): the window [anchor, match end)
      // contains exactly the declaration's own member in legal Java — no
      // token of another member can start inside another declaration's
      // header. If a future shape ever violates that, prefer the member
      // with the smallest start offset at or after the anchor.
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
   * True when the indexed member's declaration starts within the textual
   * declaration's own window [match start, match end): the match start is
   * the anchor char immediately before the declaration (structurally <=
   * the declaration's first token, which is where javac starts the
   * member), and the match end is the body brace or semicolon — so the
   * window contains exactly this declaration's header tokens and no other
   * member's. The OFFSET window replaces the line-span filter (appendix
   * C, CodeRabbit round 6 finding 1): the textual method line is derived
   * from an annotation-position heuristic over raw source, which a
   * comment containing {@code @} can shift onto a sibling's line — the
   * offsets are immune to that corruption. An UNKNOWN position (null or
   * a non-positive start offset) declines.
   */
  private static boolean withinDeclarationWindow(
      JavacSourceSymbolIndex.MemberInfo member,
      SourceMetadataScannerState.MethodInfo method) {
    if (member.position() == null || member.position().startOffset() < 0) {
      return false;
    }
    long start = member.position().startOffset();
    return start >= method.start() && start < method.end();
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

  /** JEP 512 launchable shape: void return, no or one String[] parameter, non-private. */
  private static boolean isLaunchableShape(JavacSourceSymbolIndex.MemberInfo member) {
    return member.returnType().equals("void")
        && (member.parameterTypes().isEmpty()
            || member.parameterTypes().equals(List.of("java.lang.String[]")))
        && !"private".equals(member.access());
  }
}
