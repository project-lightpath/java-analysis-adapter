package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Issue #342 — the declared-type-candidate `$`-conflation cell matrix
 * (PLAN-342 §5.1/§9). The NESTING `$`-join tolerance is javac-correct
 * for nested names (probe P1/P8: the dotted spelling {@code
 * demo.Outer.Inner} resolves the binary {@code demo.Outer$Inner}); a
 * LITERAL `$` in a package or type identifier is an identifier
 * character and never conflates with the dotted spelling (P4/P5c/P10:
 * javac rejects the dotted spelling of a literal-`$` name). The
 * discriminator is ACTUAL DECLARATION OWNERSHIP (§9): the true join
 * positions of a rendering are the `$`s its own construction appends
 * (computeContainingName), so the predicate is CANONICAL-OR-VERBATIM —
 * a candidate matches its verbatim binary rendering or its full
 * canonical dotted form, nothing else (P17a-d: partial conversions
 * are javac-rejected).
 *
 * <p>The fixtures use a STRUCTURAL builder mirroring production's
 * construction rule (§9.4a): {@code pkg + "." + root}, then {@code
 * "$" + level} per nesting level, with the implicit-class branch
 * recording EMPTY joins (P16 — the implicit class's name is not
 * source-referenceable). The CR2-P10 drift guard (in
 * {@link DeclaredCandidateLiteralDollarTest}) asserts the builder's
 * joins equal production's {@code computeTypeContainingJoins} for
 * the same source shapes, so fixture drift fails a cell rather than
 * surviving by inspection.
 */
final class QualifiedDeclaredTypeCandidatesTest {

  private static final AtomicInteger SYNTHETIC = new AtomicInteger();

  /**
   * One declared rendering plus its TRUE nesting-join indexes — the
   * positions where production's {@code typeContaining} construction
   * APPENDS a `$` (never the `$`s inside simple names or package
   * identifiers).
   */
  record Rendering(String name, Set<Integer> joins) {

    /** A normal top-level rendering — no appended `$`s, all literal. */
    static Rendering topLevel(String pkg, String simple) {
      return new Rendering(pkg.isBlank() ? simple : pkg + "." + simple, Set.of());
    }

    /**
     * A nested rendering — {@code pkg.root$level...}; the join
     * indexes are the appended `$`s, computed by the same
     * construction rule production follows.
     */
    static Rendering nested(String pkg, String root, String... levels) {
      StringBuilder name =
          new StringBuilder(pkg.isBlank() ? root : pkg + "." + root);
      Set<Integer> joins = new java.util.HashSet<>();
      for (String level : levels) {
        joins.add(name.length());
        name.append('$').append(level);
      }
      return new Rendering(name.toString(), Set.copyOf(joins));
    }

    /**
     * A member rendering of a compact source file's implicitly
     * declared class (JEP 512): the name is built the same way, but
     * the joins are EMPTY — the implicit class's name is not
     * source-referenceable (probe P16: {@code Implicit.Helper} is
     * javac-rejected even in-file), so its root `$` must never
     * convert. This is the ONE builder exception mirroring
     * production's one rule (§9.2 item 1).
     */
    static Rendering implicitRoot(String root, String... levels) {
      StringBuilder name = new StringBuilder(root);
      for (String level : levels) {
        name.append('$').append(level);
      }
      return new Rendering(name.toString(), Set.of());
    }

    /**
     * An unwritable-shape boundary probe (B4): a rendering production
     * can never produce, so the joins map misses it and the predicate
     * answers verbatim-only.
     */
    static Rendering raw(String name) {
      return new Rendering(name, Set.of());
    }
  }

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
      Rendering... declared) {
    Map<String, Set<Integer>> nestingJoins = new LinkedHashMap<>();
    for (Rendering rendering : declared) {
      nestingJoins.put(rendering.name(), rendering.joins());
    }
    return SourceMetadataScannerTextLayer00.qualifiedDeclaredTypeCandidates(
        normalized, file(packageName),
        List.copyOf(nestingJoins.keySet()), nestingJoins);
  }

  // ------------------------------------------------------------------
  // NESTING joins — the tolerance that must keep working (P1/P8)
  // ------------------------------------------------------------------

  /** N1: the arm-1 nesting join — the #337-era shape, unchanged. */
  @Test
  void nestingJoinStillMatchesArm1() {
    assertEquals(List.of("demo.Outer$Inner"),
        candidates("demo.Outer.Inner", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner")),
        "N1: a declared demo.Outer$Inner resolves the dotted spelling"
            + " demo.Outer.Inner (the nesting $-join is javac-correct, P1)");
  }

  /** N2: deep nesting — every level's join converts. */
  @Test
  void deepNestingJoinsAtEveryLevel() {
    assertEquals(List.of("demo.A$B$C"),
        candidates("demo.A.B.C", "demo",
            Rendering.topLevel("demo", "A"),
            Rendering.nested("demo", "A", "B"),
            Rendering.nested("demo", "A", "B", "C")),
        "N2: both appended $-joins convert — the canonical form of the"
            + " deepest level (probe P1's deep form)");
  }

  /** N3: the arm-2 nesting join — package prepended to a dotted spelling. */
  @Test
  void nestingJoinStillMatchesArm2() {
    assertEquals(List.of("demo.Outer$Inner"),
        candidates("Outer.Inner", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner")),
        "N3: the package-qualified arm resolves Outer.Inner in package"
            + " demo to demo.Outer$Inner (fixture package pinned: the"
            + " startsWith guard builds resolvedQualified from it)");
  }

  /** N4: blank-package nesting (probe P13/P13b). */
  @Test
  void blankPackageNestingJoinMatches() {
    assertEquals(List.of("Outer$Inner"),
        candidates("Outer.Inner", "",
            Rendering.topLevel("", "Outer"),
            Rendering.nested("", "Outer", "Inner")),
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
        candidates("jakarta.ws.rs.Path", "demo",
            Rendering.topLevel("jakarta$ws.rs", "Path")),
        "L1: a declared top-level jakarta$ws.rs.Path must NOT resolve the"
            + " dotted spelling jakarta.ws.rs.Path (P4: the dotted spelling"
            + " does not exist against the literal-$ package)");
  }

  /**
   * L2: a literal-`$` TYPE name never conflates with the dotted
   * spelling (P5c: javac rejects the dotted spelling; fixture declares
   * no {@code demo.a}, else the cell pins the R2 residual instead).
   */
  @Test
  void literalDollarTypeNameNeverMatchesDottedSpelling() {
    assertEquals(List.of(),
        candidates("demo.a.b", "demo",
            Rendering.topLevel("demo", "a$b")),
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
            Rendering.topLevel("a$b", "Outer"),
            Rendering.nested("a$b", "Outer", "Inner"),
            Rendering.topLevel("a.b", "Outer"),
            Rendering.nested("a.b", "Outer", "Inner")),
        "L4: the package-qualified target keeps its literal $ (a$b.Outer.Inner)"
            + " so only the same-package join matches; the a.b.Outer$Inner"
            + " rendering must not resolve it");
  }

  /** L5: blank-package literal (P13c: dotted a.b does not resolve). */
  @Test
  void blankPackageLiteralDollarNeverMatchesDottedSpelling() {
    assertEquals(List.of(),
        candidates("a.b", "",
            Rendering.topLevel("", "a$b")),
        "L5: a default-package top-level a$b must NOT resolve the dotted"
            + " spelling a.b (P13c; fixture declares no top-level a)");
  }

  // ------------------------------------------------------------------
  // Preservation pins — green at HEAD through arm 2's target-side
  // dotted conversion, green post-fix through canonical-or-verbatim
  // ------------------------------------------------------------------

  /**
   * L3: the mixed literal+join candidate (P5d: the canonical form of a
   * nested type inside a literal-`$` outer keeps the outer's literal
   * `$` — {@code demo.a$b.c$d}).
   */
  @Test
  void mixedLiteralAndJoinKeepsLiteralDollarInCanonicalForm() {
    assertEquals(List.of("demo.a$b$c$d"),
        candidates("demo.a$b.c$d", "demo",
            Rendering.topLevel("demo", "a$b"),
            Rendering.nested("demo", "a$b", "c$d")),
        "L3: only the appended join converts — the canonical dotted form"
            + " keeps the literal $ of the outer type (P5d)");
    assertEquals(List.of(),
        candidates("demo.a.b.c", "demo",
            Rendering.topLevel("demo", "a$b"),
            Rendering.nested("demo", "a$b", "c$d")),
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
        candidates("demo.Outer.He$llo", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "He$llo")),
        "B6: the appended join converts, the literal $ inside He$llo is"
            + " kept (P12: the canonical form resolves)");
    assertEquals(List.of(),
        candidates("demo.Outer.Hello", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "He$llo")),
        "B6-empty: dropping the literal $ resolves nothing (P12b)");
  }

  /** V1 control: the verbatim `$` spelling of a literal-`$` package resolves (P3). */
  @Test
  void literalDollarPackageMatchesVerbatim() {
    assertEquals(List.of("jakarta$ws.rs.Path"),
        candidates("jakarta$ws.rs.Path", "demo",
            Rendering.topLevel("jakarta$ws.rs", "Path")),
        "V1: the verbatim spelling with its literal $ resolves (P3: javac"
            + " accepts the verbatim spelling)");
  }

  /** V2: a mixed verbatim spelling resolves itself. */
  @Test
  void mixedVerbatimSpellingMatches() {
    assertEquals(List.of("demo.a$b$c$d"),
        candidates("demo.a$b$c$d", "demo",
            Rendering.topLevel("demo", "a$b"),
            Rendering.nested("demo", "a$b", "c$d")),
        "V2: the verbatim binary-style spelling resolves verbatim");
  }

  // ------------------------------------------------------------------
  // BOUNDARY (AGENTS: empty / single-char / exact-boundary)
  // ------------------------------------------------------------------

  /** B1: single-character join boundary (P7: class A$b is legal). */
  @Test
  void singleCharacterJoinMatches() {
    assertEquals(List.of("p.A$b"),
        candidates("p.A.b", "p",
            Rendering.topLevel("p", "A"),
            Rendering.nested("p", "A", "b")),
        "B1: a one-character simple name joins the same as any other");
  }

  /**
   * B2: trailing-`$` exact boundary (P7: class C$ is legal) — the
   * verbatim spelling resolves; the dotted {@code p.C.} spelling (a
   * dangling-dot shape no source can write) resolves nothing.
   */
  @Test
  void trailingDollarStaysLiteral() {
    assertEquals(List.of("p.C$"),
        candidates("p.C$", "p",
            Rendering.topLevel("p", "C$")),
        "B2-verbatim: the trailing-$ name resolves its own spelling (P7)");
    assertEquals(List.of(),
        candidates("p.C.", "p",
            Rendering.topLevel("p", "C$")),
        "B2-boundary: the dangling-dot spelling p.C. resolves nothing —"
            + " the trailing $ is a literal identifier character, never an"
            + " appended join");
  }

  /**
   * B4: `$` at index 0 — the empty prefix is never a declared rendering,
   * so no join converts and the (unwritable) dotted shape resolves
   * nothing.
   */
  @Test
  void leadingDollarStaysLiteral() {
    assertEquals(List.of(),
        candidates(".Helper", "",
            Rendering.raw("$Helper")),
        "B4: a leading-$ candidate resolves nothing — production can never"
            + " append a join at index 0, so the predicate answers"
            + " verbatim-only for the unwritable shape");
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
        candidates("demo.Path", "demo",
            Rendering.topLevel("demo", "Path")),
        "B5: the startsWith(packageName + \".\") guard leaves an already-"
            + "qualified spelling unqualified (verbatim arm)");
  }

  // ------------------------------------------------------------------
  // CR-1 CELLS (CodeRabbit round 1, PR #364; probes P14/P15)
  // ------------------------------------------------------------------

  /**
   * CR1: an unrelated prefix-declared namesake coexisting with a nested
   * member whose own simple name carries a literal `$` (P14: the pair
   * is legal; P14b: javac RESOLVES the canonical spelling; P15: the
   * over-converted `demo.Outer.He.llo` does not exist). The join set
   * is the ONE appended `$` — the unrelated `demo.Outer$He` rendering
   * is not nesting evidence for it.
   */
  @Test
  void unrelatedPrefixNamesakeDoesNotBreakCanonicalNestingMatch() {
    assertEquals(List.of("demo.Outer$He$llo"),
        candidates("demo.Outer.He$llo", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "He$llo"),
            Rendering.topLevel("demo", "Outer$He")),
        "CR1: the canonical spelling demo.Outer.He$llo resolves the nested"
            + " demo.Outer$He$llo even when the unrelated top-level"
            + " demo.Outer$He is declared (P14b: javac resolves the"
            + " spelling; P15: demo.Outer.He.llo, which the greedy form"
            + " over-converted to, does not exist)");
  }

  /**
   * CR1 new-match pin (absent at pre-fix HEAD, green under both the
   * greedy form and the structural walk): a CROSS-package arm-1 match —
   * the first cell whose file package is not the spelling's prefix. The
   * dotted spelling of a nested member with a literal-`$` simple name
   * resolves; HEAD's blanket replace destroyed it (CodeRabbit thread
   * 4993760588; javac-correct per P12).
   */
  @Test
  void crossPackageDottedSpellingOfLiteralDollarNestedNameMatches() {
    assertEquals(List.of("other.Outer$He$llo"),
        candidates("other.Outer.He$llo", "demo",
            Rendering.topLevel("other", "Outer"),
            Rendering.nested("other", "Outer", "He$llo")),
        "CR1-new-match: the cross-package spelling other.Outer.He$llo"
            + " resolves the nested other.Outer$He$llo — a javac-correct"
            + " match (P12) that HEAD's blanket replace destroyed");
  }

  // ------------------------------------------------------------------
  // CR-2 CELLS (CodeRabbit round 2; probes P6/P9/P10/P17)
  // ------------------------------------------------------------------

  /**
   * CR2-P1 (the 4994033396 fixture, RED against the prefix-rule walk):
   * a top-level literal-`$` namesake chain — `x.M$N` names a top-level
   * class whose name contains a literal `$`; `M` has NO nested `N` —
   * must NOT be treated as nesting evidence. The candidate's only true
   * join is the SECOND `$` (index 5); the `$` at index 3 lives inside
   * the root name `M$N`. The javac-rejected `x.M.N.Hi$lo` resolves
   * nothing (P6b).
   */
  @Test
  void crossPackageR2NamesakeChainIsRejected() {
    assertEquals(List.of(),
        candidates("x.M.N.Hi$lo", "usage",
            Rendering.topLevel("x", "M"),
            Rendering.topLevel("x", "M$N"),
            Rendering.nested("x", "M$N", "Hi$lo")),
        "CR2-P1: the namesake chain x.M.N.Hi$lo resolves nothing — the"
            + " top-level x.M$N's literal $ is not nesting evidence"
            + " (javac rejects the spelling, P6b)");
  }

  /** CR2-P2: the TRUE canonical of the same chain resolves. */
  @Test
  void canonicalOfTheNamesakeChainResolves() {
    assertEquals(List.of("x.M$N$Hi$lo"),
        candidates("x.M$N.Hi$lo", "usage",
            Rendering.topLevel("x", "M"),
            Rendering.topLevel("x", "M$N"),
            Rendering.nested("x", "M$N", "Hi$lo")),
        "CR2-P2: the canonical spelling x.M$N.Hi$lo resolves the nested"
            + " member of the literal-$ top-level (P6c)");
  }

  /**
   * CR2-P4 (R2 flipped to a decline, superset closure of P9/P10): a
   * top-level literal namesake whose prefix is a declared type has NO
   * appended joins — the javac-rejected `other.Outer.Inner` (P10)
   * resolves nothing. The prefix-declaredness heuristic admitted this;
   * actual declaration ownership does not.
   */
  @Test
  void prefixDeclaredLiteralNamesakeIsRejected() {
    assertEquals(List.of(),
        candidates("other.Outer.Inner", "demo",
            Rendering.topLevel("other", "Outer"),
            Rendering.topLevel("other", "Outer$Inner")),
        "CR2-P4: the prefix-declared literal namesake other.Outer$Inner has"
            + " no appended joins — the dotted spelling other.Outer.Inner"
            + " (javac-rejected, P10) resolves nothing");
  }

  /**
   * CR2-P12 (the ambiguous-corner narrowing): with the unrelated
   * `demo.Outer$He` declared, the walk-v1 admit
   * `demo.Outer.He.llo` declines — the second `$` is not a true join,
   * and canonical-or-verbatim converts all joins or none.
   */
  @Test
  void ambiguousCornerAdmitNarrowsAway() {
    assertEquals(List.of(),
        candidates("demo.Outer.He.llo", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "He$llo"),
            Rendering.topLevel("demo", "Outer$He")),
        "CR2-P12: demo.Outer.He.llo resolves nothing — only the canonical"
            + " demo.Outer.He$llo (CR1) and the verbatim binary form match");
  }

  /**
   * CR2-P13 (partial join conversions, probes P17b/P17c): only the
   * canonical `demo.Outer.Inner.Deep` resolves (P17a); converting SOME
   * of the joins — `demo.Outer$Inner.Deep` (P17b) and
   * `demo.Outer.Inner$Deep` (P17c) — is javac-rejected, and so is the
   * full binary spelling (P17d, pre-existing verbatim-arm behavior).
   */
  @Test
  void partialJoinConversionsAreRejected() {
    assertEquals(List.of("demo.Outer$Inner$Deep"),
        candidates("demo.Outer.Inner.Deep", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner"),
            Rendering.nested("demo", "Outer", "Inner", "Deep")),
        "CR2-P13-canonical: the full canonical spelling resolves (P17a)");
    assertEquals(List.of(),
        candidates("demo.Outer$Inner.Deep", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner"),
            Rendering.nested("demo", "Outer", "Inner", "Deep")),
        "CR2-P13-partial-1: demo.Outer$Inner.Deep resolves nothing"
            + " (javac-rejected, P17b)");
    assertEquals(List.of(),
        candidates("demo.Outer.Inner$Deep", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner"),
            Rendering.nested("demo", "Outer", "Inner", "Deep")),
        "CR2-P13-partial-2: demo.Outer.Inner$Deep resolves nothing"
            + " (javac-rejected, P17c)");
  }

  /**
   * CR1 boundary companion: a candidate dot can never align with a
   * target `$` — the predicate fails positionally.
   */
  @Test
  void positionalDotAgainstTargetDollarNeverMatches() {
    assertEquals(List.of(),
        candidates("p$Q.Inner", "demo",
            Rendering.topLevel("p", "Q"),
            Rendering.nested("p", "Q", "Inner")),
        "CR1-boundary: a candidate '.' never converts to the target's"
            + " literal $ — the predicate fails at the mismatching position");
    assertEquals(List.of(),
        candidates("demo.Outer.Inner.Tails", "demo",
            Rendering.topLevel("demo", "Outer"),
            Rendering.nested("demo", "Outer", "Inner"),
            Rendering.nested("demo", "Outer", "Inner", "Tail")),
        "CR1-boundary-length: a length mismatch fails before any"
            + " alignment is attempted (the fast path — $ and . are both"
            + " one character, so a converted join preserves length and"
            + " only a genuinely different spelling mismatches)");
  }

  // ------------------------------------------------------------------
  // RESIDUAL PINS
  // ------------------------------------------------------------------

  /**
   * R1 (4994033401, REFUTED — probe P16): a compact source file's
   * implicitly declared class name is NOT source-referenceable —
   * `Implicit.Helper` is javac-REJECTED even in-file ("package
   * Implicit does not exist"), though the unqualified `Helper`
   * compiles and the binary name is `Implicit$Helper`
   * (javap-verified). The pre-fix blanket-replace match was itself a
   * conflation; the abstention is the javac-correct behavior, and the
   * implicit-root rendering carries EMPTY joins so no join ever
   * converts for it. Formerly #358 item 5 — closed as
   * refuted-not-a-defect.
   */
  @Test
  void implicitRootDottedSpellingAbstains() {
    assertEquals(List.of(),
        candidates("Implicit.Helper", "",
            Rendering.implicitRoot("Implicit", "Helper")),
        "R1: the dotted spelling Implicit.Helper resolves nothing — the"
            + " implicit class's name is not source-referenceable (P16),"
            + " so the pre-fix match was the conflation and the abstention"
            + " is javac-correct");
  }
}
