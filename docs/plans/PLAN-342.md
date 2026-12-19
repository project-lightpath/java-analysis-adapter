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

## 4. Fix design

Add one static helper to `SourceMetadataScannerTextLayer00`:

```java
/** Dotted (canonical) form of a declared candidate, converting ONLY
 *  the nesting `$`-joins — a `$` whose prefix is itself a declared
 *  type rendering. Literal `$`s (in package or type identifiers) are
 *  preserved, so a literal-`$` FQN never conflates with the dotted
 *  spelling (issue #342). */
static String nestingDottedName(String candidate, Set<String> declaredTypeNames)
```

Implementation: single pass; a `$` at index i is replaced by `.` iff
`declaredTypeNames.contains(candidate.substring(0, i))`. Candidates
without `$` return unchanged (fast path).

`qualifiedDeclaredTypeCandidates` builds `Set<String>` from the passed
`declared` list once, then:

- **Arm 1** (:89-92): `candidate.equals(normalized)
  || nestingDottedName(candidate, declaredSet).equals(normalized)`.
  The source spelling `normalized` is NEVER converted — a `$` written
  in source is a literal identifier character (P3/P5d).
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

This matches javac's own canonical-name conversion (P5d: canonical
`demo.a$b.c$d` — literal `$` kept, join `$` converted), which is the
repo's javac-parity doctrine. No new scan surface; both consumers
(`declaredOwnerCandidates` → `declaredTypeCandidates`, and
`resolveParentType`) inherit the fix through the single call path
(TextLayer19:258-260 is the only caller of
`qualifiedDeclaredTypeCandidates`).

### Residuals (documented, bounded)

- **R1 (implicit-class root)**: a compact-file implicit class is the
  `$`-chain root but has no `typeDeclarations` entry, so its rendering
  (`pkg.Implicit`) is not in `allDeclaredTypeNames()`; a nested
  candidate `Implicit$Helper`'s first `$` fails the prefix test and
  stays literal → a dotted spelling `Implicit.Helper` abstains.
  Direction: false ABSTENTION (safe). Cross-file dotted references to
  an implicit class's members are the only trigger; noted as follow-up.
- **R2 (prefix-declared literal namesake)**: P9/P10 — a top-level
  literal `other.Outer$Inner` coexisting with `other.Outer` converts
  under the prefix rule and matches the dotted `other.Outer.Inner`,
  which javac rejects. The old code conflated this AND every other
  literal-`$` shape; the fix strictly narrows it. Closing it needs a
  structured declared set (top-level vs nested flags) — follow-up
  candidate, not smuggled into this PR (AGENTS PR granularity).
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
- **LITERAL-$ (must decline, the RED cells)**: L1 package-literal
  (the probe receipt: `jakarta$ws.rs.Path` vs `jakarta.ws.rs.Path`
  → empty); L2 type-name literal (`demo.a$b` vs `demo.a.b` → empty);
  L3 mixed literal+join (`demo.a$b$c$d` ↔ `demo.a$b.c$d` matches;
  ↔ `demo.a.b.c` empty — the prefix-suffix OVERLAP cell);
  L4 arm-2 package-literal (package `a$b`: verbatim matches; the
  `a.b$Path` nested rendering vs target `a$b.Path` → empty, RED);
  L5 blank-package literal (`a$b` vs `a.b` → empty).
- **VERBATIM (must keep matching)**: V1 literal-`$` spelling verbatim
  (`jakarta$ws.rs.Path` → itself); V2 mixed verbatim (`demo.a$b$c$d`
  → itself).
- **BOUNDARY**: B1 single-char join (`p.A$b` ↔ `p.A.b`);
  B2 trailing-`$` (`p.C$` verbatim only; `p.C.` never asked — the
  exact-boundary probe is that `substring` arithmetic never fires on
  an out-of-range index); B3 empty declared list; B4 `$` at index 0
  impossible — guarded by construction (empty prefix never declared);
  B5 arm-2 `startsWith(packageName+".")` guard: spelling already
  qualified stays unqualified.

### 5.2 Consumer direction cells — new
`DeclaredCandidateLiteralDollarTest` (scanner over a small source
tree, `new SourceMetadataScanner(context)` per
`JavacAbstentionEvidenceTest:1266`; direct package-private calls)

- **C1 `declaredOwnerCandidates`/`resolveOwnerType`**: source root
  declaring package `jakarta$ws.rs` with `@interface Path`; a usage
  file in `demo` writing the DOTTED spelling — `resolveOwnerType`
  must ABSTAIN (empty) post-fix; currently returns the literal-`$`
  candidate (RED). Control cell: the verbatim spelling resolves.
- **C2 `resolveParentTypes`**: declared top-level `a$b.Base`; usage
  `class Usage extends a.b.Base` — the parent list must NOT contain
  `a$b.Base` post-fix (RED); control: `extends a$b.Base` verbatim
  resolves; control: nested `demo.Outer$Inner` parent via dotted
  spelling still resolves (N-parity at the consumer).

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
| `TextLayer00:21 sourceFile()` | strips owner at FIRST `$` | False ABSTENTION direction for a literal-`$` top-level owner (`demo.a$b` → looks for `demo.a` → empty → downstream declines; nesting case unaffected). Safe direction; receipt here, no change. |
| `TextLayer18:187,202 qualifiedThisOwner` | both sides converted | Symmetric dotted comparison + a verbatim third disjunct (`type.name().equals(qualifier)`) catches literal-`$` qualifiers; cross-form false matches need a literal/nested pair javac rejects (P6). No change. |
| `InactiveWitnessTypes:120-121` | both sides converted | Symmetric; P6 protects the cross-form pair; decline-safe direction per its own receipt. No change. |
| `QuartzJobRegistrationScanning:185-188` | one-sided on the TYPE-NAME suffix | The documented guard preserves literal `$` in the PACKAGE only; a literal-`$` type name in the default-package arm (whole-string replace) and in the post-package suffix remains conflated — same defect class, DIFFERENT surface. **File a follow-up issue** (registered residual), do not smuggle the fix into this PR (AGENTS PR granularity; the fix needs the declared-set context and its own cell matrix). |
| `AdvisoryFactMentions:103-105` | renders the dotted spelling of a nested type alongside the binary one (adds spellings, never removes) | Over-approximate spelling set for mention matching; the dotted spelling it fabricates for a literal-`$` nested name matches nothing extra in valid input (P6). No change. |
| `AttestationReverseChainComposition:220-223` | normalizes Soot `$` spellings to dotted | Input is Soot binary names (nesting joins by construction); output-compared against dotted spellings. No change. |

## 7. TDD commit plan

1. `PLAN-342` (this document) — doc commit.
2. `RED_342_1` — `QualifiedDeclaredTypeCandidatesTest` (all 5.1 cells)
   + `DeclaredCandidateLiteralDollarTest` (5.2 cells); literal-`$`
   cells fail at HEAD (probe receipts in the commit message: L1
   currently returns `[jakarta$ws.rs.Path]`).
3. `GREEN_342_1` — `nestingDottedName` + both filter arms; minimal
   change; no consumer signatures touched.
4. `REFACTOR_342_1` — only if needed (helper placement if PMD
   objects; behavior identical).
5. `EVIDENCE_342_1` — gates run; probe receipts P1-P10 referenced;
   residual register (R1-R3) restated in the PR description.

Budget: ~1 production file + 2 test files, well under the 600-LOC
alarm. If the review loop passes ~10 CodeRabbit rounds or the diff
balloons, STOP and propose the split per AGENTS.

## 8. Confidence

0.9 pre-review. The discriminator (prefix ∈ declared set) is derived
from the `typeContaining` rendering invariant (every nesting level is
itself a declared rendering) and matches javac's canonical-name
conversion on every probed shape (P1-P10). Open risks: the implicit-
class root gap (R1) and the consumer-cell observables (whether
`resolveOwnerType`/`resolveParentTypes` are directly callable with the
planned harness — they are package-private instance methods on the
same class the tests already construct). Adversarial plan review
(next step) must challenge the sibling-sweep dispositions (especially
Quartz and TextLayer18) and the boundary matrix completeness.
