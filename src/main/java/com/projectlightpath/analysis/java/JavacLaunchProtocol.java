package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;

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
 * {@link JavacFrameworkMemberLookup} pattern: the flag, owner, and index
 * gates come free through {@code lookup} (silent decline when the seam is
 * off, the owner is absent or ambiguous, or the member is an error type),
 * and the index's canonical spellings — never a textual protocol regex —
 * are the shape truth. Lookalikes ({@code main(String)},
 * {@code main(int[])}, two-parameter mains) decline here because their
 * canonical parameter types do not match.
 */
final class JavacLaunchProtocol {
  private JavacLaunchProtocol() {}

  /**
   * The correlated launchable main member for one textual candidate, or
   * empty when the index declines or the shape is not launchable. The
   * lookup uses the method's OWN name — the caller's precondition
   * guarantees it is {@code "main"} — so a non-main method can never be
   * correlated against a class's real main (the review-r1 wrong-attribution
   * guard).
   */
  static Optional<JavacSourceSymbolIndex.MemberInfo> launchableMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType) {
    return JavacFrameworkMemberLookup.forContext(scanner.context)
        .lookup(declaringType, method.name(), "method",
            JavacFrameworkAnnotations.parameterArity(method.parameters()))
        .member()
        .filter(JavacLaunchProtocol::isLaunchableShape);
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
