# PLAN-342 — the TextLayer00 one-sided `$→.` conflation in the declared-type-candidate machinery

Issue: #342 (part of the #264 residual register; discovered by the #318
CodeRabbit round, receipt `docs/plans/PLAN-318.md` §8). Branch
`342-textlayer00-conflation` cut from `origin/main` `d06416c6`.

## 1. Spec of record (from the issue body)

> - The NESTING `$`-join tolerance keeps working (a declared
>   `demo.Outer$Inner` still matches the source spelling
>   `demo.Outer.Inner` — that conversion is javac-correct for nested
>   names).
> - A LITERAL-`$` package or type spelling never conflates with the
>   dotted spelling (the verbatim arm only), in BOTH filter arms
>   (:90-91 and :96-105).
> - Cells for both consumers (`declaredOwnerCandidates`,
>   `resolveParentType`) pin the direction, with the sibling sweep over
>   every remaining one-sided `replace('$','.')` site … verify each
>   against the tree, do not trust the inventory blindly.
> - Derive the boundary matrix per AGENTS (empty/single-char/
>   prefix-suffix overlap/exact-boundary; literal-`$` in package vs in
>   type name vs both; blank package) and probe every cell EMPIRICALLY
>   with javac under the pinned 17.0.21.1+2 — never by inspection.

Direction of error: a wrong resolved-type candidate feeds
`declaredOwnerCandidates` (`TextLayer20:34-39`, javac-correlation owner
resolution — a wrong owner misattributes a javac-correlated fact = a
potential false DEFINITE) and `resolveParentType`/`resolveParentTypes`
(`TextLayer21:102-135`). Abstention is the safe direction.

## 2. Root cause

`SourceMetadataScannerTextLayer00.qualifiedDeclaredTypeCandidates`
(:87-107) matches a declared candidate against a dotted source spelling
via `candidate.replace('$','.')` — one-sided, converting EVERY `$`,
including literal `$`s inside package identifiers and type simple
names. Arm 2 (:96-105) additionally converts the TARGET side:
`dotted = resolvedQualified.replace('$','.')` where `resolvedQualified`
is built from `sourceFile.packageName()` (itself possibly literal-`$`).

The declared candidates are `allDeclaredTypeNames()` renderings
(`typeContaining`, TextLayer16:49-108): `pkg.TopLevel` joined to nesting
levels with `$` — so a `$` in a candidate is EITHER a nesting join
(`demo.Outer$Inner`) or a literal identifier character
(`jakarta$ws.rs.Path`, `demo.a$b$c$d`). The rendering alone cannot say
which — but the DECLARED SET can: a nesting join `$` at index i has a
prefix (`candidate.substring(0, i)`) that is itself a declared type
rendering, because `typeContaining` renders every enclosing level and
`allDeclaredTypeNames()` enumerates every declaration. A literal `$`
in a package or type name never has that property.

## 3. Empirical probe receipts (javac, pinned Temurin 17.0.21.1+2,
scratch dir outside the tree, 2026-12-19)

| # | Shape | javac verdict |
|---|-------|---------------|
| P1 | `demo.Outer.Inner` (dotted spelling) vs nested `static class Inner` | compiles; binary `demo.Outer$Inner` — the nesting join is legitimate |
| P2 | package `jakarta$ws.rs`, top-level `@interface Path` | legal; binary/class rendering `jakarta$ws.rs.Path` |
| P3 | usage `@jakarta$ws.rs.Path("/x")` (verbatim `$` spelling) | compiles — verbatim arm must keep matching |
| P4 | usage `@jakarta.ws.rs.Path("/x")` against P2 only | **error: package jakarta.ws.rs does not exist** — the dotted spelling must NOT resolve the literal-`$` candidate (the #342 conflation, pinned) |
| P5 | top-level `class a$b` with `static class c$d` | legal; binary `demo.a$b`, `demo.a$b$c$d` — literal `$` in a type name, AND mixed literal+join `$`s in one candidate |
| P5c | dotted `demo.a.b` against P5 | **error** — dotted spelling does not resolve |
| P5d | verbatim `demo.a$b x; demo.a$b.c$d y;` | compiles — the canonical dotted form of a nested type inside a literal-`$` outer keeps the outer's literal `$` (`demo.a$b.c$d`) |
| P6 | top-level `Outer$Inner` + `Outer { class Inner {} }` in one package | **error: duplicate class** — the binary-name-collision ambiguity cannot occur in valid input |
| P7 | single-char and trailing-`$` names (`class A$b`, `class C$`) | legal — boundary cells |
| P8 | `demo.Outer.Inner i; new demo.Outer.Inner()` | compiles — dotted nested spellings are the source-side form |
| P9 | top-level `other.Outer` + top-level literal `other.Outer$Inner` (no nested Inner) | COEXIST legally (no binary collision) |
| P10 | dotted `other.Outer.Inner` against P9 | **error: cannot find symbol** — see residual R2 |
| P11 | join-THEN-literal order: `class Outer { static class He$llo {} }` | legal; binary `demo.Outer$He$llo`; the canonical dotted form `demo.Outer.He$llo` RESOLVES (P12), `demo.Outer.Hello` does not (P12b) — the B6 cell's shape |
| P13 | blank package: nested `Outer$Inner` + literal `a$b` top-level | both legal; dotted `Outer.Inner` resolves (P13b), dotted `a.b` does not (P13c) — the N4/L5 cells' shape |
| P14 | CR-1: unrelated prefix-declared namesake — top-level `Outer$He` coexisting with nested `Outer.He$llo` | legal (no binary collision); the canonical `demo.Outer.He$llo` RESOLVES (P14b) but `demo.Outer.He.llo` does not (P15) — the greedy canonical form over-converts and loses the match |

## 4. Fix design

Add one static helper to `SourceMetadataScannerTextLayer00`:

```java
/**
 * Whether the target is reachable from the declared candidate by
 * converting a DECLARED-CONSISTENT subset of the candidate's
 * {@code $}s to dots: a {@code $} converts only where its prefix is
 * itself a declared type rendering (a nesting join), and where the
 * target carries the dot at that position. Literal {@code $}s (in
 * package or type identifiers) are preserved, so a literal-
 * {@code $} FQN never conflates with a purely-dotted spelling
 * (issue #342). Subsumes verbatim equality: equal strings align
 * trivially. Where a namesake renders identically to a genuine
 * nesting prefix, the walk over-approximates exactly as string-level
 * resolution must (residuals R2/R4, #358). The ANONYMOUS_OWNER
 * marker never reaches the prefix test — computeTypeContaining
 * returns the bare marker before any {@code $}-joining, so no
 * declared candidate can be {@code marker$X} and a marker candidate
 * carries no {@code $}.
 */
static boolean matchesNestingDotted(
    String candidate, String target, Set<String> declaredTypeNames)
```

Implementation: a per-position alignment walk over the
(candidate, target) pair — the CR-1 amendment below. The
ANONYMOUS_OWNER marker (`\uE000…`) cannot reach the walk's prefix
test: `computeTypeContaining` returns the bare marker BEFORE any
`$`-joining (TextLayer16:55-64), so no declared candidate can be
`marker$X` and a marker candidate carries no `$` at all.

### CR-1 amendment (CodeRabbit round 1, PR #364): the alignment walk
replaces the greedy canonical form

The original design computed ONE canonical form by converting every
`$` with a declared prefix. That greedy form is WRONG when an
unrelated prefix-declared namesake coexists with a nested member
whose own simple name contains a literal `$` (probes P14/P15,
javac-verified):

```java
package demo;
public class Outer { public static class He$llo {} }  // binary demo.Outer$He$llo
public class Outer$He {}                               // unrelated top-level, legal
```

The canonical name of the nested type is `demo.Outer.He$llo` and
javac RESOLVES that dotted spelling (P14b) — but the greedy form
converts BOTH `$`s (the second `$`'s prefix `demo.Outer$He` is
declared), producing `demo.Outer.He.llo`, which javac rejects (P15):
an admit-direction regression versus HEAD's arm-2 target-side
conversion (which matched the spelling) — CodeRabbit round 1,
thread 4993735225.

The discriminator is therefore not "compute the canonical form" but
"can the target be reached by converting a DECLARED-CONSISTENT
subset of the candidate's `$`s":

```java
static boolean matchesNestingDotted(
    String candidate, String target, Set<String> declaredTypeNames) {
  if (candidate.length() != target.length()) {
    return false;
  }
  for (int index = 0; index < candidate.length(); index++) {
    char current = candidate.charAt(index);
    char expected = target.charAt(index);
    if (current == expected) {
      continue;                    // literal agreement (incl. $ == $)
    }
    if (current == '$' && expected == '.') {
      if (!declaredTypeNames.contains(candidate.substring(0, index))) {
        return false;              // not a nesting join — literal $
      }
      continue;
    }
    return false;                  // . cannot become $; chars must agree
  }
  return true;
}
```

The walk subsumes the verbatim disjunct (equal strings align
trivially), requires every converted `$` to have a declared prefix
(the original #342 conflation stays declined: `jakarta` is not a
declared type), and admits a match when ANY declared-consistent
segmentation reaches the target — so `demo.Outer$He$llo` matches
BOTH `demo.Outer.He$llo` (join the first `$` only; P14b) and, in the
ambiguous corner where the segmentation `Outer>He>llo` is also
declared-consistent, `demo.Outer.He.llo` — the R2-class
over-approximation, bounded by the coexistence requirement; for
THAT target HEAD's blanket replace also matched unconditionally.

Corrected narrowing claim (replaces "every post-fix match was a HEAD
match"): arm 2 admits nothing new versus HEAD (walk-match against
`resolvedQualified` implies HEAD's arm-2 dotted match). Arm 1's new
matches are bounded by the R2 namesake condition on EVERY converted
`$`: each requires a declared prefix, so a new match either is
javac-correct (the `other.Outer.He$llo` shape — a nested member with
a literal-`$` simple name that HEAD's blanket replace destroyed;
javac resolves it, P12) or sits in the combined R2+literal-`$`+
cross-package corner (R4, #358 item 9): declared `x.M`, `x.M$N`
(top-level literal namesake), `x.M$N$Hi$lo`; a file in an unrelated
package writing `x.M.N.Hi$lo` (javac-rejected — `x.M.N` does not
exist) now matches where HEAD abstained. String-level discrimination
is impossible (the namesake renders identically to a nesting
prefix); R4 is pinned as a documented residual cell anchored to #358,
the same treatment as R2.

New cells (CR1): the P14 fixture — declared {demo.Outer,
demo.Outer$He$llo, demo.Outer$He}, spelling `demo.Outer.He$llo` →
[demo.Outer$He$llo]; RED against the greedy implementation at the
branch HEAD. The bot-requested new-match pin — declared {other.Outer,
other.Outer$He$llo}, file package `demo` (CROSS-package arm 1, the
first cell exercising a package that is not the spelling's prefix),
spelling `other.Outer.He$llo` → [other.Outer$He$llo]; green
post-walk, absent at HEAD (the javac-correct match the fix gains).
The R4 pin — declared {x.M, x.M$N, x.M$N$Hi$lo}, package `usage`,
spelling `x.M.N.Hi$lo` → declined by the CR-2 canonical-or-verbatim
predicate (CR2-P1; #358 item 9 closed at this seam): the literal `$`
inside the top-level name `M$N` is not a join, so the spelling never
resolves. Companion boundary cells: the
`. cannot become $` positional mismatch (candidate `a.b$Outer$Inner`
vs target `a$b.Outer.Inner` stays empty — L4's constraint now
enforced positionally) and the length-mismatch fast path.

`qualifiedDeclaredTypeCandidates` builds `Set<String>` from the passed
`declared` list once, then:

- **Arm 1** (:89-92): `matchesNestingDotted(candidate, normalized,
  declaredSet)` — subsumes the verbatim equality. The source spelling
  `normalized` is NEVER converted — a `$` written in source is a
  literal identifier character (P3/P5d).
- **Arm 2** (:96-105): drop the `dotted = resolvedQualified.replace…`
  line entirely — both of `resolvedQualified`'s parts (the package
  name and the source spelling) carry only literal `$`s, so the
  candidate's nesting-dotted form compares against
  `resolvedQualified` itself. Legit arm-2 nesting (package `demo`,
  spelling `Outer.Inner` → target `demo.Outer.Inner`, candidate
  `demo.Outer$Inner`) is unchanged; a literal-`$` package (`a$b`)
  keeps its `$` in the target (mirrors the QuartzJobRegistrationScanning
  package guard) so an unrelated `a.b$Path` nested rendering can no
  longer match `a$b.Path`'s dotted form.

- **Fall-through invariant (new in the fixed code)**: arm 1's
  narrowing lets a case that arm 1 previously early-returned reach
  arm 2 for the first time. This is safe: post-fix, arm 2's only
  matches are nesting-dotted candidate forms against the UNCONVERTED
  `resolvedQualified`, and every L-cell fixture pins its package so
  arm 2 is provably empty there. Stated here because every
  arm-2-dependent cell's correctness rests on it.
- **Pre-existing both-spellings coexistence (receipted, out of this
  diff's surface)**: a declared set containing BOTH a nested
  `demo.Outer$Inner` and a legal top-level `demo.Outer.Inner`
  (package `demo.Outer`, no binary collision) resolves the dotted
  spelling through the VERBATIM arm to the top-level — an ordering
  luck the untouched verbatim arm already had; noted in #358 so a
  reviewer probing the diff does not mistake it for fix-introduced.

This admits javac's own canonical-name conversion among the
declared-consistent segmentations (P5d: canonical `demo.a$b.c$d` —
literal `$` kept, join `$` converted), which is the repo's
javac-parity doctrine; where a namesake renders identically to a
genuine nesting prefix, the walk over-approximates exactly as
string-level resolution must (R2/R4, #358). No new scan surface;
both consumers (`declaredOwnerCandidates` → `declaredTypeCandidates`,
and `resolveParentType`) inherit the fix through the single call
path (TextLayer19:258-260 is the only caller of
`qualifiedDeclaredTypeCandidates`).

### Residuals (documented, bounded, and PINNED by §5.1 cells;
tracker: #358)

- **R1 (implicit-class root)**: a compact-file implicit class is the
  `$`-chain root but has no `typeDeclarations` entry, so its rendering
  (`pkg.Implicit`) is not in `allDeclaredTypeNames()`; a nested
  candidate `Implicit$Helper`'s first `$` fails the prefix test and
  stays literal → a dotted spelling `Implicit.Helper` abstains.
  Direction: false ABSTENTION (safe). Cross-file dotted references to
  an implicit class's members are the only trigger. Pinned by cell R1
  below; registered in #358.
- **R2 (prefix-declared literal namesake)**: P9/P10 — a top-level
  literal `other.Outer$Inner` coexisting with `other.Outer` (no nested
  `Inner` — legal, no binary collision). The prefix-rule walk admitted
  the dotted `other.Outer.Inner` (javac-rejected); the CR-2 fold
  (§9) CLOSES this at the seam — actual declaration ownership gives a
  top-level rendering NO joins, and the CR2-P4 cell pins the decline.
  Registered in #358 item 6, closed there by the CR-2 comment.
- **R3 (local-type ordinals)**: candidates with local-class ordinals
  (`Outer$1Local`) convert to `Outer.1Local`, which no dotted spelling
  can equal — harmless, matches nothing, verbatim arm unaffected
  (unchanged from old behavior).

## 5. Test matrix

### 5.1 Unit cells — new `QualifiedDeclaredTypeCandidatesTest`
(direct static calls, `syntheticSource` harness pattern from
`WsQualifiedAnnotationNameTest`; `SourceFile` constructor gives a
configurable `packageName`)

Equivalence classes from the JLS/javac name model (P1-P10), not
enumerated examples — every cell one bounded assertion:

- **NESTING (must keep matching)**: N1 arm-1 join; N2 deep
  `A$B$C` ↔ `A.B.C`; N3 arm-2 join (package + simple dotted spelling);
  N4 blank-package nesting (`Outer$Inner` ↔ `Outer.Inner`).
- **LITERAL-$ (the RED cells — each fails at HEAD)**: L1 package-literal
  (the probe receipt: `jakarta$ws.rs.Path` vs `jakarta.ws.rs.Path`
  → empty, currently returns the candidate); L2 type-name literal
  (`demo.a$b` vs `demo.a.b` → empty, currently matches); L4 arm-2
  package-literal (package `a$b`: verbatim matches; the `a.b$Path`
  nested rendering vs target `a$b.Path` → empty, currently matches);
  L5 blank-package literal (`a$b` vs `a.b` → empty, currently
  matches; fixture declares no `a`).
- **FIX-PRESERVATION PINS (green at HEAD through arm-2's target-side
  dotted conversion, and green post-fix through
  `matchesNestingDotted`)**: L3 mixed literal+join (`demo.a$b$c$d` ↔
  `demo.a$b.c$d` matches — at HEAD via arm 2's target-side replace;
  ↔ `demo.a.b.c` empty, never matched); B6 join-THEN-literal
  (`demo.Outer$He$llo` ↔ `demo.Outer.He$llo` matches via the prefix
  rule, ↔ `demo.Outer.Hello` empty — probes P11/P12/P12b). Every
  arm-2-dependent cell pins its fixture's package explicitly (the
  `startsWith(packageName+".")` guard changes `resolvedQualified`; a
  wrong-package fixture silently vacates the arm being probed).
- **CR1 CELLS (RED against the greedy implementation; probes
  P14/P15)**: the unrelated-prefix coexistence — declared {demo.Outer,
  demo.Outer$He$llo, demo.Outer$He}, spelling `demo.Outer.He$llo` →
  [demo.Outer$He$llo] (the greedy form over-converts to
  `demo.Outer.He.llo` and declines; javac resolves the spelling,
  P14b). Companion boundary cells: the positional `. cannot become $`
  mismatch and the length-mismatch fast path.
- **VERBATIM (must keep matching)**: V1 literal-`$` spelling verbatim
  (`jakarta$ws.rs.Path` → itself); V2 mixed verbatim (`demo.a$b$c$d`
  → itself).
- **BOUNDARY**: B1 single-char join (`p.A$b` ↔ `p.A.b`);
  B2 trailing-`$` (`p.C$` verbatim only) AND its exact-boundary probe
  (`p.C.` — the dangling-dot spelling — is RED at HEAD: the blanket
  replace turns `p.C$` into `p.C.`); B3 empty declared list; B4 `$`
  at index 0 (the unwritable dotted `.Helper` shape is RED at HEAD —
  the blanket replace converts the leading `$`; post-fix the empty
  prefix is never declared so the join rule cannot fire); B5 arm-2
  `startsWith(packageName+".")` guard: spelling already qualified
  stays unqualified; B6 join-THEN-literal mirror order
  (`demo.Outer$He$llo` with `demo.Outer` declared and no
  `demo.Outer$He` type: joins to `demo.Outer.He$llo` — matches the
  verbatim-`$` dotted spelling, declines `demo.Outer.Hello`).
- **RESIDUAL PINS** (post-CR-2 states): R1 — REFUTED, not a defect
  (P16: the implicitly declared class's name is not
  source-referenceable; the pre-fix match of `Implicit.Helper` was
  itself a conflation; the cell keeps its abstention expectation
  with corrected prose, and the CR2-P11 consumer cell pins the
  abstention at the owner-resolution surface); R2 — CLOSED at this
  seam by the CR-2 predicate (CR2-P4 pins the decline; #358 item 6);
  R4 — likewise closed (CR2-P1). Both L-cell fixtures still state
  their namesake-freedom explicitly (L5's `a$b` fixture declares no
  `a`, else the cell pins nothing).

### 5.2 Consumer direction cells — new
`DeclaredCandidateLiteralDollarTest` (scanner over a small source
tree, `new SourceMetadataScanner(context)` per
`JavacAbstentionEvidenceTest:1266`; direct package-private calls)

- **C1 `declaredOwnerCandidates`/`resolveOwnerType`**: source root
  declaring package `jakarta$ws.rs` with `@interface Path`; a usage
  file in `demo` writing the DOTTED spelling —
  `declaredOwnerCandidates` must return EMPTY post-fix (asserted
  directly — the primary pin), and `resolveOwnerType` must ABSTAIN
  (empty). The abstention traverses the `onDemandImportedTypes` +
  `knownOwnerType` fallthrough (`TextLayer21:96-99`;
  `knownOwnerType` knows only `java.lang.reflect` shapes), noted in
  the cell's message so it cannot silently vacate on a table change.
  Both assertions currently FAIL at HEAD (the literal-`$` candidate
  resolves — RED). Control cell: the verbatim spelling resolves.
- **C2 `resolveParentTypes`**: declared top-level `a$b.Base`; usage
  `class Usage extends a.b.Base` — the parent list must NOT contain
  `a$b.Base` post-fix (RED; the `TypeReference` is obtained via
  `findTypeReference("demo.Usage")`, `TextLayer17:145-154`); control:
  `extends a$b.Base` verbatim resolves; control: nested
  `demo.Outer$Inner` parent via dotted spelling still resolves
  (N-parity at the consumer).

### 5.3 Gates

`make adapter-test` (ADAPTER_TEST_PARALLELISM=8, zero failures),
`make java-lint` (own baseline entries only; retain the pre-existing
stale entries per the helios08 ruling), `make adapter-coverage`
(85% floor). Every matrix cell is its own empirical probe (executed by
the test lane itself); no cell is dispositioned by inspection.

## 6. Sibling sweep (verified against the tree at `d06416c6`)

| Site | Shape | Disposition |
|------|-------|-------------|
| `TextLayer00:90-91, :105` | one-sided, candidate side | **FIX** (this PR) |
| `TextLayer00:102` | one-sided, TARGET side (arm 2) | **FIX** (deleted; target keeps literal `$`) |
| `TextLayer00:21 sourceFile()` | strips owner at FIRST `$` | For a literal-`$` top-level owner `demo.a$b` this looks for `demo.a` — and when a top-level `demo.a` legally coexists (no binary collision) it returns the WRONG FILE, not empty: `TextLayer06.sourceLineContains` (:34-45) runs its token check against the wrong file (a line-number coincidence admits evidence) and `ServiceLoaderSourceCache` (:25-26) builds the site cache for the wrong file — the javac-correlation misattribution surface. **Registered in #358** (needs the nesting-join discriminator, out of this PR's surface). |
| `TextLayer18:187,202 qualifiedThisOwner` | both sides converted | The P6 shield covers literal-`$` TYPE names only: a literal-`$`-package owner rendering (`jakarta$ws.rs.Path` from `typeContaining`/`lexicalOwnerNames`) dots to `jakarta.ws.rs.Path` and matches a qualifier naming a DIFFERENT, legally-coexisting dotted type — wrong owner for a `this` expression (false-attribution direction), and unlike literal type names there is no binary collision to prevent the pair (probe P4 shape). **Registered in #358**; not fixed here (needs declared-set context the helper lacks). |
| `InactiveWitnessTypes:120-121` | both sides converted | Symmetric, with its own package-`$` boundary receipt at :104-108 and a decline-safe direction per its own javadoc. No change. |
| `QuartzJobRegistrationScanning:185-188` | one-sided on the TYPE-NAME suffix | The documented guard preserves literal `$` in the PACKAGE only; a literal-`$` type name in the default-package arm (whole-string replace) and in the post-package suffix remains conflated — same defect class, DIFFERENT surface, needing declared-set context `jobNameMatches` does not have. **Registered in #358** (AGENTS PR granularity; own cell matrix required). |
| `AdvisoryFactMentions:103-105` | renders the dotted spelling of a nested type alongside the binary one (adds spellings, never removes) | Over-approximate spelling set for mention matching; harmless for literal-`$` type names (P6). No change. |
| `AttestationReverseChainComposition:220-223` | normalizes BOTH sides (`normalize(injectionOwner).equals(normalize(owner))`) | Symmetric, but a compiled class of a literal-`$` PACKAGE and a real dotted namesake have different binary names and normalize to the SAME string — a wrong join composes attestation wiring evidence (false-DEFINITE direction; no binary collision). **Registered in #358**; not fixed here (different surface, own matrix). |
| `TextLayer01:42-48 normalizeDeclaredTypeName` (inverse direction: dotted→`$`) | one-sided `remainder.replace('.', '$')` | The MIRROR conflation: a dotted remainder under the site package normalizes onto a literal-`$` declared spelling. Reachable from the SAME consumers this PR fixes (`resolveOwnerType`/`resolveParentType` → TextLayer21:87/131/140); the `contains("$")` verbatim short-circuit (:39-41) means the trigger is a dotted spelling of a literal-`$` type — javac-invalid (P4/P5c), so garbage-in-only, but a non-compiling or unresolved spelling can still reach it. **Registered in #358**; not fixed here (its own cell matrix; touching it would also shift every normalizeDeclaredTypeName consumer beyond this issue's surface). |
| `AdvisoryTypeLookup:169,177` and `AdvisoryJavacNameAnswers:303` (inverse direction) | dotted query → `$`-binary spelling expansion | Advisory-lane lookup OVER-APPROXIMATION (query-shape candidates for the advisory index, per PLAN-197's advisory-lane scope carve-out), not DEFINITE promotion. A query `demo.a.b` probing `demo.a$b` can only surface advisory answers, never a DEFINITE fact. Receipted here; no change. |

## 7. TDD commit plan

1. `PLAN-342` (this document) — doc commit. Follow-up issue #358
   registered BEFORE the RED commit (the residual pins cite it).
2. `RED_342_1` — `QualifiedDeclaredTypeCandidatesTest` (all 5.1 cells)
   + `DeclaredCandidateLiteralDollarTest` (5.2 cells); the RED set
   fails at HEAD: L1/L2/L4/L5, R1, B2-boundary, and the 5.2 consumer
   cells (probe receipts in the commit message: L1 currently returns
   `[jakarta$ws.rs.Path]`). L3/B6/V/N cells are the green
   preservation pins and pass at HEAD. (Review-loop addition: the B4
   leading-`$` cell joined the RED set with a simulated at-HEAD
   receipt — the blanket replace converts the leading `$`.)
3. `GREEN_342_1` — `nestingDottedName` + both filter arms; minimal
   change; no consumer signatures touched. (Superseded at step 6:
   the CR-1 fold renames the helper to `matchesNestingDotted` and
   replaces the greedy canonical form with the alignment walk.)
4. `REFACTOR_342_1` — only if needed (helper placement if PMD
   objects; behavior identical).
5. `EVIDENCE_342_1` — gates run; probe receipts P1-P13 referenced;
   residual register (R1-R3) restated in the PR description.
6. `RED_CR1_1` / `GREEN_CR1_1` — the CodeRabbit round-1 folds (PR
   #364): the CR1 coexistence cell (P14/P15) against the greedy
   implementation; the alignment-walk replacement
   (`matchesNestingDotted`); RESOLUTION-342's narrowing claim
   corrected; probes P14/P15 added to §3.
7. `RED_CR2_1` / `GREEN_CR2_1` — the CodeRabbit round-2 folds (PR
   #364, threads 4994033396/4994033401; §9): the structural Rendering
   fixture model; the R2/R4 flips plus the CR2-P12/P13
   canonical-or-verbatim cells; the join threading through
   TextLayer16/FileExtracts/TextLayer17/TextLayer19/TextLayer00; the
   CR2-P10 drift guard and CR2-P11 consumer cell; probe P16 refutes
   the implicit-class finding (R1 closed as refuted); probes P17a-d;
   RESOLUTION-342 and #358 items 5/6/9 updated.

Budget: ~1 production file + 2 test files, well under the 600-LOC
alarm. If the review loop passes ~10 CodeRabbit rounds or the diff
balloons, STOP and propose the split per AGENTS.

## 8. Confidence

0.9 pre-review. Round 1 (NEEDS-FINDINGS 0.82): three §6 dispositions
unsound for literal-`$` PACKAGES (no binary collision — the P6
shield covers literal type names only), registered in #358; matrix
gained B6 and the R1/R2 pins. Round 2 (NEEDS-FINDINGS 0.86): R1
reclassified as a RED abstain-direction cell (it changes behavior;
only R2 is identical-under-both); L3 reclassified as a
fix-preservation pin (green at HEAD via arm-2's target-side
dotted conversion) with explicit arm-2 fixture packages; probes
P11-P13 added (join-then-literal canonical form, blank-package
shapes — both confirmed the plan's claims); the ANONYMOUS-marker
non-interaction receipt added to §4. Round 3 (NEEDS-FINDINGS 0.88,
narrow): the INVERSE-direction `.replace('.','$')` family added to
§6 (TextLayer01 normalizeDeclaredTypeName registered in #358 as
the mirror conflation reachable from the same consumers; the
AdvisoryTypeLookup/AdvisoryJavacNameAnswers query expansions
receipted as advisory-lane over-approximation); R1's mechanism
prose corrected (arm 1 only — arm 2 is behind the early return);
the arm-1→arm-2 fall-through invariant and the pre-existing
both-spellings-coexistence receipt added to §4. All six hard
checks of round 3 passed: every RED cell fails at HEAD, every
green pin survives the post-fix predicate, the boundary matrix is
complete, the comparison order is safe, no stale prose, and the
sibling inventory is now closed in BOTH conversion directions.

Round 4 (READY-FOR-RED 0.91) closed the plan. Implementation
reviews: round 1 NEEDS-FINDINGS 0.86 (B4 cell, V1 placement, RED
enumeration — folded at 308fe543), fresh-eyes APPROVE 0.9, final
verification PASS 0.92.

CR-1 (PR #364 CodeRabbit round 1 + amendment review, 2026-12-20):
the greedy canonical form over-converts when an unrelated
prefix-declared namesake coexists with a literal-`$` nested name
(probes P14/P15) — replaced by the alignment walk. The amendment
review (NEEDS-FINDINGS 0.85) falsified the first corrected-narrowing
draft: a cross-package R2-namesake chain (`x.M`, `x.M$N`,
`x.M$N$Hi$lo` vs spelling `x.M.N.Hi$lo`) is a NEW false match vs
HEAD — registered as R4 (#358 item 9), pinned as a residual cell.
New cells: CR1 coexistence, the cross-package new-match pin, R4,
and the two boundary companions. The walk's full §5.1 matrix
simulation, the arm-2 impossibility argument, and the ambiguous-
corner statement were verified in that review.

## 9. CR-2 plan (CodeRabbit round 2, threads 4994033396 / 4994033401):
the structured declared set — actual declaration ownership

### 9.1 Spec of record (both fields, verbatim)

Thread 4994033396 — Issue field:

> **Do not treat a declared namesake as nesting evidence.**
> For `class M {}` and `class M$N { static class Hi$lo {} }` in package
> `x`, this check accepts `x.M.N.Hi$lo` as `x.M$N$Hi$lo`. Both
> prefixes exist, but `M` has no nested `N`.
> This is a new false candidate, not the unchanged R2 case. The old
> direct comparison rejected the remaining literal `$`; the
> package-qualified arm also rejected it from package `usage`.
> Use actual declaration ownership to identify nesting joins.
> Preserve the valid `Outer.He$llo` match. Update the R4 assertion
> at `src/test/java/com/projectlightpath/analysis/java/QualifiedDeclaredTypeCandidatesTest.java:336-345`
> to reject the unrelated namesake chain.

Prompt field:

> Update the candidate-matching logic in
> `SourceMetadataScannerTextLayer00` to use actual declaration
> ownership when identifying nesting joins, rather than accepting a
> join merely because its prefix matches a declared type name.
> Preserve valid matches such as `Outer.He$llo`, and update the R4
> assertion in `QualifiedDeclaredTypeCandidatesTest` to reject the
> unrelated `M`/`M$N` namesake chain.

Thread 4994033401 — Issue field:

> **Compact-file dotted references lose their owner.**
> In a compact source file, a member type of the implicit class has
> the declared rendering `Implicit$Helper`. The implicit class
> `Implicit` has no type declaration, so `allDeclaredTypeNames()`
> never produces `Implicit`. `matchesNestingDotted` requires the
> prefix `Implicit` in the declared set before it converts `$` to
> `.`. As a result, `Implicit.Helper` does not match `Implicit$Helper`
> in either filter arm. The previous blanket replacement matched it.
> For an in-file reference such as `Implicit.Helper`,
> `declaredOwnerCandidates` returns an empty list. Owner resolution
> then tries on-demand imports and `knownOwnerType`. `knownOwnerType`
> resolves only a fixed set of JDK names, so the owner is not
> resolved.
> The matcher must accept the compact unit's implicit class as a
> valid nesting prefix. Member types of the implicit class must match
> their dotted spelling as they did before this change. The test
> `implicitRootDottedSpellingAbstains` asserts `List.of()` for this
> case, so it locks in the regression. Its expectation must change to
> the resolved candidate.

Prompt field:

> Update matchesNestingDotted to accept the compact source unit's
> implicit class as a valid nesting prefix, so an in-file reference
> such as Implicit.Helper matches the declared member type
> Implicit$Helper and produces the resolved candidate. Update the
> implicitRootDottedSpellingAbstains test expectation to assert that
> candidate instead of an empty list.

Field agreement: both threads' fields agree on the requirement; the
R4 prompt field prescribes the mechanism ("actual declaration
ownership") and the implicit-class prompt field prescribes a
mechanism (accept the implicit class as a prefix). The implemented
mechanism — join positions taken from the rendering's OWN
construction — satisfies both requirements and both use cases; the
implicit-class mechanism difference is that no prefix-declaredness
is consulted at all (the join is simply known), which is strictly
more precise than accepting the root as a prefix. Surfaced to the
owner in the PR reply.

### 9.2 The fix

The prefix-declaredness heuristic is replaced by ACTUAL DECLARATION
OWNERSHIP: `typeContaining` inserts a `$` exactly at the nesting
boundaries it builds (TextLayer16:87-107 — the `$`s inside simple
names and package identifiers are never inserted), so the TRUE join
positions of every rendering are known at construction time. Thread
them through:

1. **TextLayer16**: `computeTypeContaining` builds a
   `record ContainingName(String name, Set<Integer> joinIndexes)`
   (the `$` positions it appends). The implicit-class branch records
   EMPTY joins — the implicit class's name is not source-referenceable
   (probe P16), so its root `$` must never convert; the anonymous-
   marker early return also yields empty joins (the marker carries
   no `$`); the existing method keeps its signature (returns
   `.name()`); new `computeTypeContainingJoins(file, index)` returns
   `.joinIndexes()`. ONE rule, recorded at construction — no
   downstream filter step to drift from it.
2. **FileExtracts**: the `typeContaining` memo becomes record-valued
   (one memo map, no drift, no double computation);
   `typeContaining(file, index)` returns `.name()`; new
   `typeContainingJoins(file, index)` returns `.joinIndexes()`.
3. **TextLayer17**: new `declaredNestingJoins()` — the same
   enumeration as `allDeclaredTypeNames()` (:156-162), returning an
   INSERTION-ORDERED `LinkedHashMap<String, Set<Integer>>`
   (rendering → true join indexes), so the candidate list derived
   from its key set preserves `allDeclaredTypeNames()`'s stream
   order and `qualifiedDeclaredTypeCandidates`'s output order is
   provably unchanged. Identical renderings from different
   declarations imply the P6 binary collision (javac-illegal
   input). On a conflicting-joins collision the entry is kept with
   EMPTY joins — FAIL-CLOSED per the abstention-is-safer doctrine
   (an unknown/conflicted rendering matches verbatim only); the
   union alternative would be fail-open and is rejected on that
   doctrine, not on reachability.
4. **TextLayer00**: `matchesNestingDotted(candidate, target,
   declaredTypeNames)` becomes `(candidate, target, Map<String,
   Set<Integer>> nestingJoins)` with a CANONICAL-OR-VERBATIM
   predicate (probes P17a-d, pinned 17.0.21.1+2: only the canonical
   spelling of a nested type resolves — partial join conversions
   `demo.Outer$Inner.Deep` and `demo.Outer.Inner$Deep` are
   javac-REJECTED, as is the full binary spelling):
   verbatim equality first; otherwise at every TRUE join index of
   the candidate the target must carry a dot (and the candidate a
   `$`), and at every non-join index the characters must agree — so
   ALL true joins convert or none does. The prefix-declaredness
   rule and the per-call `HashSet` build are DELETED. Arm 2
   unchanged in shape (the same predicate against the unconverted
   `resolvedQualified`). Renderings whose construction took the
   implicit-class branch contribute EMPTY joins (P16).
   Walk v2 also narrows walk v1's ambiguous-corner admit
   (`demo.Outer.He.llo` with `demo.Outer$He` declared now declines —
   the second `$` is not a true join; expected flip, pinned by the
   CR2-P12 cell) and declines both partial-conversion shapes
   (pinned by the CR2-P13 cells).
5. **TextLayer19**: `declaredTypeCandidates` obtains the map
   (`declaredNestingJoins()`) and derives the candidate LIST from
   the map's key set — one enumeration, so candidate/join divergence
   is structurally impossible; the map (not `allDeclaredTypeNames()`)
   becomes the single source passed to
   `qualifiedDeclaredTypeCandidates`.

Effects (all javac-probed): R4 declines (`x.M$N$Hi$lo`'s true joins
are only the SECOND `$` — index 5, the one appended between the
top-level `M$N` and `Hi$lo`; the `$` at index 3 lives inside the
root name `M$N` and the one at index 8 inside `Hi$lo`, both literal
— `x.M.N.Hi$lo` requires converting the index-3 literal, rejected,
CR2-P1/P6b);
R2 declines (`other.Outer$Inner` top-level has NO joins;
`other.Outer.Inner` is javac-rejected, P10); the implicit-root R1
STAYS an abstention (P16 refutes the bot's premise — the pre-fix
match was the conflation); CR1/B6/L3/N/V/L/B cells re-derived —
unchanged outcomes except the R2/R4 flips.

Probe P16 (javac 25.0.5.1+2, the java25 lane JDK): a compact source
file `class Helper {} void main() { Implicit.Helper h = null; }`
FAILS — "package Implicit does not exist"; the unqualified `Helper`
compiles; the binary name is `Implicit$Helper` (javap-verified); a
second CU also fails. The implicitly declared class's name is not
source-referenceable (JEP 512).

### 9.3 Sibling sweep (the mechanism change)

- No new `replace('$','.')` or `.replace('.','$')` site is introduced;
  the #358-registered sibling sites are untouched (their receipts
  stand; #358 items 5/6/9 — the seam-local residuals — CLOSE with
  this fix; the cross-file sites stay open).
- The walk's production caller TextLayer19:257-260 DOES change (it
  obtains the map and derives the candidate list from its key set —
  §9.2 item 5); `nestedDeclaredTypeCandidates` and
  `enclosingDeclaredTypes` are untouched (they receive the derived
  list, same renderings as `allDeclaredTypeNames()` produced).
- `sourceFile.typeName()`/`allDeclaredTypeNames()` behavior is
  UNCHANGED (the record refactor is internal to the memo).

### 9.4 Probes (every use case / hypothetical in either field)

| # | Probe | Expected |
|---|-------|----------|
| CR2-P1 | The R4 chain: declared M, M$N (top-level), M$N$Hi$lo (nested); spelling `x.M.N.Hi$lo` (the bot's own fixture) | EMPTY (RED at current branch) |
| CR2-P2 | The true canonical of the same chain: `x.M$N.Hi$lo` | [x.M$N$Hi$lo] |
| CR2-P3 | Implicit-class root (AMENDED after probe P16): the implicit class's name is NOT source-referenceable — `Implicit.Helper` is javac-REJECTED even in-file (P16: "package Implicit does not exist"; the unqualified `Helper` compiles; binary `Implicit$Helper` javap-verified; a second CU also fails). Finding 4994033401's premise is REFUTED: the pre-fix match was itself a conflation. The R1 cell STAYS an abstention pin, its prose rewritten to cite P16; implicit-root renderings contribute EMPTY joins to the map | EMPTY (unchanged at the branch HEAD — the cell's message is corrected, not its expectation) |
| CR2-P4 | R2 shape: top-level `other.Outer$Inner` (no joins), spelling `other.Outer.Inner` (javac-rejected, P10) | EMPTY (flips the R2 residual pin to a decline) |
| CR2-P5 | "Preserve valid matches such as `Outer.He$llo`": the CR1 cell under walk v2 | unchanged [demo.Outer$He$llo] |
| CR2-P6 | javac empirical (ALL RUN): the M/M$N/M$N$Hi$lo fixture compiles (P6a), `x.M.N.Hi$lo` does not resolve (P6b), `x.M$N.Hi$lo` does (P6c), the compact-file probes (P16, run under the java25 lane JDK 25.0.5.1+2) | receipts in §3/§9 |
| CR2-P7 | Full §5.1 matrix re-derivation under walk v2 (the plan-review subagent must simulate every cell) | R2/R4 flip to declines; the ambiguous-corner admit narrows (CR2-P12); the partial-conversion shapes decline (CR2-P13); R1 stays an abstention with corrected prose |
| CR2-P8 | Unknown-candidate default: a rendering absent from the joins map matches verbatim only | decline for dotted spellings |
| CR2-P9 | Conflicting-joins collision (identical rendering, different joins — javac-impossible input) | EMPTY joins, fail-closed (§9.2 item 3) |
| CR2-P10 | Test-fixture drift guard: for representative source shapes (normal nesting, literal-`$` top-level, nested-in-literal-`$`, the R4 chain, AND the implicit-class root), the test builder's stated joins must EQUAL production `computeTypeContainingJoins` over the same fixture — a scanner-level cell (the consumer harness, `.javaRelease(25)` for the compact fixture: the loader gate is `context.javaRelease() >= 25` at SourceMetadataScannerTextLayer07.java:74-78 / CompactSourceFileDetection.java:44, a builder parameter — the scanner is text-based, no JDK-25 runtime needed) asserting builder==production | equal |
| CR2-P11 | Consumer direction for the implicit root (the 4994033401 field's own consequence chain): a scanner-level compact fixture at `.javaRelease(25)` — `declaredOwnerCandidates` returns empty for `Implicit.Helper` and `resolveOwnerType` abstains through the on-demand/knownOwnerType fallthrough — asserting the REFUTED direction's current behavior is deliberate (P16) and not a consumer-path regression. Not-applicable ONLY if the release-25 load empirically fails, citing the exact file:line gate that blocked it | empty / abstain |
| CR2-P12 | Ambiguous-corner narrowing: declared {demo.Outer, demo.Outer$He$llo, demo.Outer$He}, spelling `demo.Outer.He.llo` | EMPTY (a walk-v1 admit, declined by canonical-or-verbatim — the second `$` is not a true join) |
| CR2-P13 | Partial join conversions (probes P17b/P17c, pinned 17.0.21.1+2): declared demo.Outer{Inner{Deep}} (joins at both levels), spellings `demo.Outer$Inner.Deep` and `demo.Outer.Inner$Deep` | both EMPTY (javac rejects both; only the canonical `demo.Outer.Inner.Deep` resolves, P17a; the full binary spelling is also rejected, P17d — pre-existing verbatim-arm behavior, unchanged) |

### 9.4a Test fixture model (the unit cells' join source)

The unit cells' fixtures use a STRUCTURAL builder mirroring
production's construction rule — NOT the prefix heuristic (a
prefix-derived builder inverts the R1 and R2 cells: it would record
no join for `Implicit$Helper`'s root but a false join for the
top-level `other.Outer$Inner`):

```java
// rendering = pkg + "." + root, then "$" + level per nesting level;
// joinIndexes = the positions of the APPENDED "$"s (computed by the
// builder, never hand-written) — with ONE exception mirroring
// production's one rule (§9.2 item 1): the implicit-class branch
// records EMPTY joins (P16 — the implicit class's name is not
// source-referenceable), so implicitRoot joins={} even though the
// branch does append that "$".
Rendering.nested("demo", "Outer", "Inner")   // demo.Outer$Inner, joins={10}
Rendering.topLevel("x", "M$N")               // x.M$N, joins={} (literal $)
Rendering.implicitRoot("Implicit", "Helper") // Implicit$Helper, joins={} (P16)
```

The builder's construction rule is the same one
`computeTypeContaining` follows (TextLayer16:87-107), and the
CR2-P10 drift guard asserts the equality empirically for the
representative shapes, so fixture drift is caught by a failing cell
rather than by inspection.

### 9.5 Stale-prose audit

Everything describing the prefix-declaredness rule goes stale: the
`matchesNestingDotted` javadoc, the inline arm comment in
`qualifiedDeclaredTypeCandidates`, PLAN-342 §4 (the walk sketch and
the CR-1 amendment's "declared-consistent" framing — the corrected
narrowing claim is superseded by an EXACTNESS claim: the predicate
is CANONICAL-OR-VERBATIM — arm 1 admits a declared candidate's
verbatim binary rendering and its full canonical dotted form,
nothing else (probes P17a-d: partial conversions and non-canonical
mixed forms are javac-rejected), with the R3 carve-out:
local-ordinal joins (`Outer$1Local` → `Outer.1Local`) remain
canonical-form-convertible but unwritable in source — a
pre-existing harmless over-approximation, unchanged), §5.1 cell
prose (R1/R2/R4 rows), §7 (CR-2 entry), §8 (CR-2 history),
RESOLUTION-342 (the fix paragraph, cells count, residuals),
#358 items 5/6/9 (close at this seam; the item-5 closing comment
must state the abstention is javac-correct per P16 — NOT that the
root joined a prefix set, which the item's own body proposed and
P16 refutes), the test-file javadocs and the flipped cells'
messages. Also stale, enumerated: (a) §4's Residuals paragraphs —
R1's "fails the prefix test" mechanism and R2's "converts under the
prefix rule and matches, pinned by cell R2" prose, both of which v2
flips to declines; (b) the CR-1 amendment's ambiguous-corner admit
sentence ("matches BOTH … `demo.Outer.He.llo`"), false under
canonical-or-verbatim (CR2-P12); (c) §4's ANONYMOUS-marker receipt,
which cites "the walk's prefix test" — the invariant survives
trivially (the marker never enters the map) but the cited mechanism
is deleted.

### 9.6 Coverage map

| Requirement | Code location | Probe/evidence | Observed |
|---|---|---|---|
| R4 chain rejected (both fields, thread 4994033396) | TextLayer00.matchesNestingDotted v2 | CR2-P1 cell | (filled at push) |
| Valid matches preserved (prompt field) | same | CR1/B6/N cells re-derived | (filled) |
| Implicit root: cell prose corrected, expectation UNCHANGED (both fields, thread 4994033401 — REFUTED) | implicit-root renderings → empty joins | CR2-P3 cell + probe P16 | (filled) |
| The 4994033401 consequence chain (declaredOwnerCandidates empty → resolveOwnerType abstains through the fallthrough) is deliberate, not a consumer regression | consumer cell at javaRelease(25) | CR2-P11 | (filled) |
| R2 decline (superset closure) | walk v2 | CR2-P4 cell | (filled) |
| javac parity for every new outcome | probes P9/P10/P14 + CR2-P6 | javac run receipts | (filled) |
| No sibling regression | §9.3 | full gate run | (filled) |
| Stale prose | §9.5 | fresh-eyes pass | (filled) |

### 9.7 Commit plan

`RED_CR2_1` (the two flipped residual cells — R2 and R4 — plus the
canonical-or-verbatim cells CR2-P12/P13 as new RED pins against the
walk-v1 branch, all under the structural fixture model) →
`GREEN_CR2_1` (the structured walk: join threading through
TextLayer16/FileExtracts/TextLayer17/TextLayer19/TextLayer00) →
doc folds → gates → post-implementation reviews (plan-alignment +
fresh-eyes on the raw findings) → push → inline replies quoting
pushed hashes.

CR-2 (PR #364 CodeRabbit round 2, threads 4994033396/4994033401,
2026-12-20): §9 planned the structured declared set — actual
declaration ownership — over four adversarial rounds (0.85 / 0.88 /
0.84 / READY-FOR-IMPLEMENTATION 0.92). Probe P16 (javac 25.0.5.1+2)
REFUTED the implicit-class finding's premise: the implicitly
declared class's name is not source-referenceable, so the pre-fix
match was itself a conflation and R1 closes as refuted (#358 item
5). Probes P17a-d (pinned 17.0.21.1+2) falsified the walk's
exactness claim for partial join conversions — the predicate
tightened to canonical-or-verbatim, which also closes R2 and R4 at
the seam (#358 items 6/9). The full §5.1 matrix was re-simulated
under the final predicate in review round 3; the CR2-P10 drift
guard pins builder==production joins (including the compact-file
shape at release 25), and the post-implementation fresh-eyes pass
independently reproduced P16 and verified both findings addressed
(zero unsatisfied requirements).
