package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Issue #342 — the declared-type-candidate `$`-conflation cell matrix
 * (PLAN-342 §5.1). The NESTING `$`-join tolerance is javac-correct for
 * nested names (probe P1/P8: the dotted spelling {@code
 * demo.Outer.Inner} resolves the binary {@code demo.Outer$Inner}); a
 * LITERAL `$` in a package or type identifier is an identifier
 * character and never conflates with the dotted spelling (P4/P5c/P10:
 * javac rejects the dotted spelling of a literal-`$` name). The
 * discriminator is the declared set: a nesting-join `$` has a prefix
 * that is itself a declared rendering, a literal `$` never does.
 *
 * <p>The conflation cells are RED at HEAD (the one-sided
 * {@code candidate.replace('$','.')} conflates); the nesting and
 * verbatim cells pin the tolerance that must survive the fix. Direct
 * static calls; production reaches this method only through the
 * dotted-spelling gate (TextLayer19:258), so every arm-2 cell pins
 * its fixture package explicitly (the {@code startsWith} guard changes
 * {@code resolvedQualified}).
 */
final class QualifiedDeclaredTypeCandidatesTest {

  private static final AtomicInteger SYNTHETIC = new AtomicInteger();

  /** A synthetic file whose package is the only load-bearing part. */
  private static SourceFile file(String packageName) {
    String source = "package " + packageName + ";\nclass Synthetic {}\n";
    boolean blank = packageName.isBlank();
    return new SourceFile(
        Path.of("qdtc-" + SYNTHETIC.incrementAndGet() + ".java"),
        "synthetic.java",
        source,
        source,
        packageName,
        blank ? "Synthetic" : packageName + ".Synthetic",
        "Synthetic",
        0,
        false,
        false);
  }

  private static List<String> candidates(
      String normalized,
      String packageName,
      String... declared) {
    return SourceMetadataScannerTextLayer00.qualifiedDeclaredTypeCandidates(
        normalized, file(packageName), List.of(declared));
  }

  // ------------------------------------------------------------------
  // NESTING joins — the tolerance that must keep working (P1/P8)
  // ------------------------------------------------------------------

  /** N1: the arm-1 nesting join — the #337-era shape, unchanged. */
  @Test
  void nestingJoinStillMatchesArm1() {
    assertEquals(List.of("demo.Outer$Inner"),
        candidates("demo.Outer.Inner", "demo", "demo.Outer", "demo.Outer$Inner"),
        "N1: a declared demo.Outer$Inner resolves the dotted spelling"
            + " demo.Outer.Inner (the nesting $-join is javac-correct, P1)");
  }

  /** N2: deep nesting — every level's prefix is a declared rendering. */
  @Test
  void deepNestingJoinsAtEveryLevel() {
    assertEquals(List.of("demo.A$B$C"),
        candidates("demo.A.B.C", "demo",
            "demo.A", "demo.A$B", "demo.A$B$C"),
        "N2: the chain root and every intermediate level are declared,"
            + " so both $-joins convert (probe P1's deep form)");
  }

  /** N3: the arm-2 nesting join — package prepended to a dotted spelling. */
  @Test
  void nestingJoinStillMatchesArm2() {
    assertEquals(List.of("demo.Outer$Inner"),
        candidates("Outer.Inner", "demo", "demo.Outer", "demo.Outer$Inner"),
        "N3: the package-qualified arm resolves Outer.Inner in package"
            + " demo to demo.Outer$Inner (fixture package pinned: the"
            + " startsWith guard builds resolvedQualified from it)");
  }

  /** N4: blank-package nesting (probe P13/P13b). */
  @Test
  void blankPackageNestingJoinMatches() {
    assertEquals(List.of("Outer$Inner"),
        candidates("Outer.Inner", "", "Outer", "Outer$Inner"),
        "N4: a default-package nested type resolves its dotted spelling"
            + " (P13b: dotted Outer.Inner resolves in the default package)");
  }

  // ------------------------------------------------------------------
  // LITERAL-$ conflation — every cell in this section is RED at HEAD
  // (the V1 verbatim control lives with the verbatim pins below)
  // ------------------------------------------------------------------

  /**
   * L1: the probe receipt — a literal-`$` PACKAGE never conflates with
   * the dotted spelling (P4: javac rejects the dotted spelling against
   * the literal-`$` package's class).
   */
  @Test
  void literalDollarPackageNeverMatchesDottedSpelling() {
    assertEquals(List.of(),
        candidates("jakarta.ws.rs.Path", "demo", "jakarta$ws.rs.Path"),
        "L1: a declared top-level jakarta$ws.rs.Path must NOT resolve the"
            + " dotted spelling jakarta.ws.rs.Path (P4: the dotted spelling"
            + " does not exist against the literal-$ package)");
  }

  /**
   * L2: a literal-`$` TYPE name never conflates with the dotted
   * spelling (P5c: javac rejects the dotted spelling; fixture declares
   * no {@code demo.a}, else the prefix rule would join and the cell
   * pins the R2 residual instead).
   */
  @Test
  void literalDollarTypeNameNeverMatchesDottedSpelling() {
    assertEquals(List.of(),
        candidates("demo.a.b", "demo", "demo.a$b"),
        "L2: a declared top-level demo.a$b must NOT resolve the dotted"
            + " spelling demo.a.b (P5c)");
  }

  /**
   * L4: the arm-2 package-literal conflation — in a file of package
   * {@code a$b}, the dotted spelling of a nested member must resolve
   * only the SAME-package nesting join, never the unrelated
   * {@code a.b} package's rendering whose blanket replace collides
   * with the dotted target (P4 shape at the package-qualified arm).
   */
  @Test
  void armTwoLiteralDollarPackageNeverMatchesForeignNestedRendering() {
    assertEquals(List.of("a$b.Outer$Inner"),
        candidates("Outer.Inner", "a$b",
            "a$b.Outer", "a$b.Outer$Inner", "a.b.Outer", "a.b.Outer$Inner"),
        "L4: the package-qualified target keeps its literal $ (a$b.Outer.Inner)"
            + " so only the same-package join matches; the a.b.Outer$Inner"
            + " rendering must not resolve it");
  }

  /** L5: blank-package literal (P13c: dotted a.b does not resolve). */
  @Test
  void blankPackageLiteralDollarNeverMatchesDottedSpelling() {
    assertEquals(List.of(),
        candidates("a.b", "", "a$b"),
        "L5: a default-package top-level a$b must NOT resolve the dotted"
            + " spelling a.b (P13c; fixture declares no top-level a)");
  }

  // ------------------------------------------------------------------
  // Preservation pins — green at HEAD through arm 2's target-side
  // dotted conversion, green post-fix through the prefix rule
  // ------------------------------------------------------------------

  /**
   * L3: the mixed literal+join candidate (P5d: the canonical form of a
   * nested type inside a literal-`$` outer keeps the outer's literal
   * `$` — {@code demo.a$b.c$d}).
   */
  @Test
  void mixedLiteralAndJoinKeepsLiteralDollarInCanonicalForm() {
    assertEquals(List.of("demo.a$b$c$d"),
        candidates("demo.a$b.c$d", "demo", "demo.a$b", "demo.a$b$c$d"),
        "L3: only the join $ converts — the canonical dotted form keeps"
            + " the literal $ of the outer type (P5d)");
    assertEquals(List.of(),
        candidates("demo.a.b.c", "demo", "demo.a$b", "demo.a$b$c$d"),
        "L3-empty: the fully-dotted spelling of the mixed name resolves"
            + " nothing (P5c at every level)");
  }

  /**
   * B6: the join-THEN-literal mirror order (P11/P12: the canonical
   * form of a nested type with a literal `$` in its own simple name is
   * {@code demo.Outer.He$llo}; P12b: {@code demo.Outer.Hello} does not
   * resolve).
   */
  @Test
  void joinThenLiteralOrderKeepsNestedLiteralDollar() {
    assertEquals(List.of("demo.Outer$He$llo"),
        candidates("demo.Outer.He$llo", "demo", "demo.Outer", "demo.Outer$He$llo"),
        "B6: the join $ converts, the literal $ inside He$llo is kept"
            + " (P12: the canonical form resolves)");
    assertEquals(List.of(),
        candidates("demo.Outer.Hello", "demo", "demo.Outer", "demo.Outer$He$llo"),
        "B6-empty: dropping the literal $ resolves nothing (P12b)");
  }

  /** V1 control: the verbatim `$` spelling of a literal-`$` package resolves (P3). */
  @Test
  void literalDollarPackageMatchesVerbatim() {
    assertEquals(List.of("jakarta$ws.rs.Path"),
        candidates("jakarta$ws.rs.Path", "demo", "jakarta$ws.rs.Path"),
        "V1: the verbatim spelling with its literal $ resolves (P3: javac"
            + " accepts the verbatim spelling)");
  }

  /** V2: a mixed verbatim spelling resolves itself. */
  @Test
  void mixedVerbatimSpellingMatches() {
    assertEquals(List.of("demo.a$b$c$d"),
        candidates("demo.a$b$c$d", "demo", "demo.a$b", "demo.a$b$c$d"),
        "V2: the verbatim binary-style spelling resolves verbatim");
  }

  // ------------------------------------------------------------------
  // BOUNDARY (AGENTS: empty / single-char / exact-boundary)
  // ------------------------------------------------------------------

  /** B1: single-character join boundary (P7: class A$b is legal). */
  @Test
  void singleCharacterJoinMatches() {
    assertEquals(List.of("p.A$b"),
        candidates("p.A.b", "p", "p.A", "p.A$b"),
        "B1: a one-character simple name joins the same as any other");
  }

  /**
   * B2: trailing-`$` exact boundary (P7: class C$ is legal) — the
   * verbatim spelling resolves; the dotted {@code p.C.} spelling (a
   * dangling-dot shape no source can write) resolves nothing. RED at
   * HEAD: the blanket replace turns {@code p.C$} into {@code p.C.}.
   */
  @Test
  void trailingDollarStaysLiteral() {
    assertEquals(List.of("p.C$"),
        candidates("p.C$", "p", "p.C$"),
        "B2-verbatim: the trailing-$ name resolves its own spelling (P7)");
    assertEquals(List.of(),
        candidates("p.C.", "p", "p.C$"),
        "B2-boundary: the dangling-dot spelling p.C. resolves nothing —"
            + " the trailing $ is a literal identifier character, and the"
            + " substring arithmetic of the join rule never fires on it");
  }

  /**
   * B4: `$` at index 0 — the empty prefix is never a declared rendering,
   * so the join rule cannot fire and the (unwritable) dotted shape
   * resolves nothing. RED at HEAD (the blanket replace converts the
   * leading `$` to a dot); the guard is by construction, probed here
   * empirically rather than dispositioned by inspection.
   */
  @Test
  void leadingDollarStaysLiteral() {
    assertEquals(List.of(),
        candidates(".Helper", "", "$Helper"),
        "B4: a leading-$ candidate resolves nothing — the empty prefix is"
            + " never in the declared set, so no join converts it");
  }

  /** B3: an empty declared universe resolves nothing (both arms). */
  @Test
  void emptyDeclaredUniverseResolvesNothing() {
    assertEquals(List.of(), candidates("demo.Outer.Inner", "demo"),
        "B3-empty-declared: no candidates, no match");
    assertEquals(List.of(), candidates("Outer.Inner", "demo"),
        "B3-empty-arm2: the package-qualified arm also resolves nothing");
  }

  /** B5: an already package-qualified spelling is not re-qualified. */
  @Test
  void alreadyQualifiedSpellingIsNotRequalified() {
    assertEquals(List.of("demo.Path"),
        candidates("demo.Path", "demo", "demo.Path"),
        "B5: the startsWith(packageName + \".\") guard leaves an already-"
            + "qualified spelling unqualified (verbatim arm)");
  }

  // ------------------------------------------------------------------
  // CR-1 CELLS (CodeRabbit round 1, PR #364; probes P14/P15)
  // ------------------------------------------------------------------

  /**
   * CR1 (RED against the greedy canonical form): an unrelated
   * prefix-declared namesake coexisting with a nested member whose
   * own simple name carries a literal `$` (P14: the pair is legal;
   * P14b: javac RESOLVES the canonical spelling; P15: the greedy
   * form's `demo.Outer.He.llo` does not exist). The greedy form
   * converts BOTH `$`s (the second `$`'s prefix `demo.Outer$He` is
   * declared) and declines the canonical spelling — an
   * admit-direction regression versus HEAD's arm-2 target-side
   * conversion. The alignment walk joins only the first `$` and
   * keeps the nested name's literal `$`.
   */
  @Test
  void unrelatedPrefixNamesakeDoesNotBreakCanonicalNestingMatch() {
    assertEquals(List.of("demo.Outer$He$llo"),
        candidates("demo.Outer.He$llo", "demo",
            "demo.Outer", "demo.Outer$He$llo", "demo.Outer$He"),
        "CR1: the canonical spelling demo.Outer.He$llo resolves the nested"
            + " demo.Outer$He$llo even when the unrelated top-level"
            + " demo.Outer$He is declared (P14b: javac resolves the"
            + " spelling; the greedy form over-converts to"
            + " demo.Outer.He.llo, which javac rejects — P15)");
  }

  /**
   * CR1 new-match pin (absent at pre-fix HEAD, green under both the
   * greedy form and the walk): a CROSS-package arm-1 match — the
   * first cell whose file package is not the spelling's prefix. The
   * dotted spelling of a nested member with a literal-`$` simple
   * name resolves; HEAD's blanket replace destroyed it (CodeRabbit
   * thread 4993760588; javac-correct per P12).
   */
  @Test
  void crossPackageDottedSpellingOfLiteralDollarNestedNameMatches() {
    assertEquals(List.of("other.Outer$He$llo"),
        candidates("other.Outer.He$llo", "demo",
            "other.Outer", "other.Outer$He$llo"),
        "CR1-new-match: the cross-package spelling other.Outer.He$llo"
            + " resolves the nested other.Outer$He$llo — a javac-correct"
            + " match (P12) that HEAD's blanket replace destroyed");
  }

  /**
   * R4 residual pin (#358 item 9, asserted like R2): a cross-package
   * R2-namesake chain — `x.M$N` is a top-level literal-`$` namesake
   * of a nested N that does not exist — makes the javac-rejected
   * spelling `x.M.N.Hi$lo` resolve `x.M$N$Hi$lo`. String-level
   * discrimination is impossible (the namesake renders identically
   * to a genuine nesting prefix); every converted `$` still requires
   * a declared prefix, bounding the corner to the full R2-chain
   * coexistence. Registered in #358; needs the structured declared
   * set.
   */
  @Test
  void crossPackageR2NamesakeChainResidualStaysMatched() {
    assertEquals(List.of("x.M$N$Hi$lo"),
        candidates("x.M.N.Hi$lo", "usage",
            "x.M", "x.M$N", "x.M$N$Hi$lo"),
        "R4: the cross-package namesake-chain spelling x.M.N.Hi$lo"
            + " resolves x.M$N$Hi$lo — the javac-rejected residual is"
            + " bounded by the R2 namesake condition and registered in"
            + " #358 (needs a structured declared set)");
  }

  /**
   * CR1 boundary companion: a candidate dot can never align with a
   * target `$` — the walk fails positionally (L4's constraint now
   * enforced per-position rather than by form equality). The target
   * `p$Q.Inner` names a literal-`$` package `p$Q`; the candidate
   * `p.Q$Inner` (package `p.Q`, nested `Outer`-style join) cannot
   * reach it because a `.` never converts to a `$`.
   */
  @Test
  void positionalDotAgainstTargetDollarNeverMatches() {
    assertEquals(List.of(),
        candidates("p$Q.Inner", "demo", "p.Q", "p.Q$Inner"),
        "CR1-boundary: a candidate '.' never converts to the target's"
            + " literal $ — the walk fails at the mismatching position");
    assertEquals(List.of(),
        candidates("demo.Outer.Inner.Tails", "demo",
            "demo.Outer", "demo.Outer$Inner", "demo.Outer$Inner$Tail"),
        "CR1-boundary-length: a length mismatch fails before any"
            + " alignment is attempted (the fast path — $ and . are both"
            + " one character, so a converted join preserves length and"
            + " only a genuinely different spelling mismatches)");
  }

  // ------------------------------------------------------------------
  // RESIDUAL PINS — anchor the documented residuals to #358
  // ------------------------------------------------------------------

  /**
   * R1 (RED, abstain direction, #358 item 5): the implicit-class chain
   * root has no typeDeclarations entry, so its rendering is not in the
   * declared set and the join rule declines the dotted spelling — a
   * false ABSTENTION (the safe direction), newly introduced by the fix
   * where the blanket replace used to match (through arm 1; arm 2 sits
   * behind the non-empty-early return).
   */
  @Test
  void implicitRootDottedSpellingAbstains() {
    assertEquals(List.of(),
        candidates("Implicit.Helper", "", "Implicit$Helper"),
        "R1: with no Implicit rendering in the declared set (the compact-"
            + "file implicit-class shape) the dotted spelling abstains —"
            + " the false-abstention residual, registered in #358");
  }

  /**
   * R2 (identical under old and new code, #358 item 6): a top-level
   * literal namesake whose prefix is itself a declared type still
   * converts under the prefix rule (P9/P10: the pair coexists legally,
   * but javac rejects the dotted spelling) — string-level
   * discrimination is impossible; pinned so the residual is anchored.
   */
  @Test
  void prefixDeclaredLiteralNamesakeResidualStaysMatched() {
    assertEquals(List.of("other.Outer$Inner"),
        candidates("other.Outer.Inner", "demo", "other.Outer", "other.Outer$Inner"),
        "R2: the prefix-declared literal namesake still matches the dotted"
            + " spelling — the javac-rejected residual is UNCHANGED by the"
            + " fix and registered in #358 (needs a structured declared set)");
  }
}
