# PLAN-428-REBUILD — the S2a rebuild: the re-split + the @Target binding-resolution model (PR-1)

Spec of record for PR-1; the re-split proposal for the slice. The closed
loop's history lives in PR #459 and the reference tree; this plan carries
rules and requirements only.

## 0. Rulings this plan executes

- PR #459 closed unmerged per the owner's re-split ruling (the #243/#280
  precedent): five CodeRabbit rounds never reached zero; the @Target
  provability family re-opened each round because fixes closed
  demonstrated cells instead of the derived JLS matrix. The slice
  re-splits into smaller PRs, rebuilt FRESH off `origin/main`.
- Design mandate: the @Target family closes at design time as ONE
  binding-resolution model (Form A) — a single ordered pass over the
  unit's import/scope facts producing per-fact proven/unproven with the
  evidence chain; a cell per matrix cell; no stacked booleans threaded
  through methods.
- REFACTOR is a doing phase (owner ruling 2026-12-30): after GREEN, the
  restructuring is DONE — expect real Form A commits, never reflexive
  null Form B receipts (the closed loop's conjunct-farm failure).
- Budget ceilings are owner-ruled per PR: stop-and-escalate, never fix
  past one. Never resolve CR threads, never force-push, never merge.
- The matrix derivation is the requirement set for PR-1: 50 probe cells
  under the pinned javac 17.0.21.1
  (`/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2`), receipts at
  `probes/matrix/` (session-side,
  `/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/s2a-review-459/probes/matrix/`;
  `run.sh` regenerates every receipt), each cell = `Decl.java` +
  `Use.java` + verbatim `err.txt` + `exit.txt`.
- Reference assets: branch `s2a-428-rework` @ `2b3992c3` — READ-only,
  never pushed. Known-good content transplants; the stacked-boolean
  design does not (§3.4).

## 1. The re-split proposal (owner ratification gate — nothing cuts before the ruling)

Four PRs, each a fresh branch off `origin/main` (the #300-#303
precedent: rebuilt fresh, never sliced from the reference tree).
Estimated against the reference diff (9,183 insertions, 15 files):

| PR | content | est. gross | deps |
|----|---------|-----------|------|
| PR-1 | The @Target binding-resolution model: parse-side scope facts, the model class, the 50-cell truth table (this plan §2-§7) | ~2.4k | none |
| PR-2 | Universe sealed-admission core + permits machinery + its ODSR sealed cells (issue #428's Universe hunks) | ~2.6k | PR-1 merged |
| PR-3 | Suppliers supplier-lane predicate (hierarchyEdgesValid, direct-member arms, inherited gates) + wiring the model into all 10 consumer sites | ~2k | PR-2 merged |
| PR-4 | TL12 rowEscapeDeclined + SupertypeEntry.wildcardPresent + kind-matrix/spelling/migration cells | ~2k | PR-2, PR-3 |

- PR-2 depends on PR-1 because the sealed region's entry-annotation
  retention sites (the walk-entry reader, the sibling sweeps, candidate
  validation, the cyclic back-edge) consume the model's verdict.
- PR-1 lands with no production consumer until PR-2/3 wire the sites —
  compile-clean unused, receipted per the `directMemberEdgeValid`
  precedent (issue #428's hunk contract).
- The OWNER-VETO FLAG on the partial-ODSR carve (issue #428 body)
  transfers to PR-2's own plan: surface before cutting.
- PR-2..4 get their own DDs at their own time; issue #428's method-hunk
  inventory (Universe/Suppliers/TL12 anchors, verified against the RED/
  GREEN commits at cut time) is their scoping basis. The reference
  tree's PLAN-428 rev 3 + PLAN-428-CR1 + PLAN-459-CR2 carry the
  transplant detail; they are reference, not spec.

## 2. PR-1 requirements — the matrix (spec of record)

Derived: JLS 6.4.1 name-resolution (axis 1) × 9.7.1 element-value
grammar (axis 2) × 9.6.4.1/9.7.4 applicability (axis 3). Current =
the closed loop's design at `2b3992c3`. 14 disagree cells; all others
agree. Probe families by the battery's own section headers: `t*`
axis 1a (Target binding), `e*` axis 1b (ElementType qualifier), `m*`
axis 1c (TYPE_USE member), `g*` axis 2 (grammar), `a*` axis 3
(applicability).

### 2.1 The disagree list (14 cells — each is a discriminating RED cell)

12 false DEFINITEs over javac-rejected source, 2 safe-direction false
retains over legal Java:

| id | shape | javac (pinned 17.0.21.1) | derived | closed-loop current |
|----|-------|--------------------------|---------|---------------------|
| N1 | user-enum `ElementType` single-type import, bare qualifier | `incompatible types: p2.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS (false DEFINITE) |
| N2 | user-class `ElementType` with field alias | `an enum annotation value must be an enum constant` | reject | ADMITS |
| N3 | same-CU user enum `ElementType` | same class as N1 | reject | ADMITS |
| N4 | same-package user enum `ElementType` (another CU) | same class as N1 | reject | ADMITS |
| N5 | no `ElementType` binding at all | `cannot find symbol: class ElementType` | reject | ADMITS |
| N6 | `{TYPE_USE, 0}` mixed argument list | `int cannot be converted to ElementType` | reject | ADMITS |
| N7 | nested array `{{TYPE_USE}}` | `annotation value not of an allowable type` | reject | ADMITS |
| N8 | `other = TYPE_USE` unknown element name | `cannot find symbol` + missing-default | reject | ADMITS |
| N9 | `new ElementType[]{TYPE_USE}` | `'new' not allowed in an annotation` | reject | ADMITS (initializers scanned, wrapper never rejected) |
| N10 | duplicate `@Target` | `Target is not a repeatable annotation type` | reject | ADMITS (loop returns on first TYPE_USE-reading annotation) |
| N11 | nested same-CU class `Target` + on-demand `java.lang.annotation.*` | `incompatible types: Holder.Target cannot be converted to Annotation` | reject | ADMITS (`declaresAnnotationTarget` net is @interface-only; `packagesDeclaringAnyTarget` top-level-only) |
| N12 | enclosing-class static field `TYPE_USE` shadows single-static import | `an enum annotation value must be an enum constant` (in-scope variable > single-static import, JLS 6.4.1) | reject | ADMITS (import consult never sees the unit's own scope) |
| N13 | wildcard static import `ElementType.*` | LEGAL | proven | retains (false retain, safe direction) |
| N14 | parenthesized `(ElementType.TYPE_USE)` | LEGAL | proven | retains (`ParenthesizedTree` unhandled) |

### 2.2 The agreeing cells (truth-table pins, ~36)

Per axis, the battery's own cells: 1a — same-CU @interface/class
`Target`, real import, user @interface/class imports, same-package
any-kind, on-demand scan-owned/external/both, no-import, qualified
spellings (immune), real-import-beats-same-package, identical-duplicate
collapse, distinct-competitor ambiguity. 1b/1c — field alias,
no-binding, competing/identical statics. 2 — the well-formed grammar
shapes. 3 — an UNTARGETED `@Mark` on an implements entry is
javac-REJECTED (absent `@Target` licenses declaration contexts and NO
type contexts — the exact-TYPE_USE entry rule is precisely javac's
rule); `@Mark Outer.Inner` applies to the whole type (9.7.4); javac
honors ONLY `java.lang.annotation.Target` as the meta-annotation even
when a user `Target` self-reports TYPE_USE.

### 2.3 The collapsed families (the design's load-bearing insight)

- **F1 whole-argument-list well-formedness (N6-N10)**: one validator
  over the full argument tree — every element a compile-time
  `ElementType` enum constant, no `new`, no unknown element name, no
  duplicates.
- **F2 the bare `ElementType` qualifier is binding-blind (N1-N5)**: the
  same JLS 6.4.1 ladder already built for `Target`, applied to
  `ElementType`.
- **F3 in-scope declarations shadow the consulted import (N11, N12)**:
  the ladder IS JLS 6.4.1 precedence — these cannot exist as special
  cases.
- **F4 legal constant spellings missed (N13, N14)**: the one-pass
  binding resolution closes them as a side effect.

## 3. PR-1 design — the ONE model

### 3.1 Parse side (`PermitsAstIndex`, extends main's 726-line base)

`UnitFacts` gains raw scope facts — NO pre-digested booleans:

- the unit's declared types at every nesting depth, kind-recorded
  (class / interface / @interface / enum / record) — the same-CU rung
  of the ladder, including member types (N11's hole);
- field names per enclosing scope — the in-scope-variable rung (N12's
  hole);
- each `@interface`'s `@Target` annotation TREES verbatim (argument
  trees, spellings, positions), collected recursively into member
  types (transplant shape: the reference `collectAnnotationTargets`
  recursion);
- imports: main's `ImportFact` (static/on-demand/sentinel) is reused
  unchanged.

### 3.2 The binding-resolution pass (new class; name settled at review)

ONE ordered walk per compilation unit, per resolved name (`Target`,
the `ElementType` qualifier spelling, the `TYPE_USE` member), weakest
to strongest, per JLS 6.4.1/6.5 and the repo's AGENTS ladder:

1. on-demand imports — `java.lang` / `java.lang.annotation` checked
   directly; walked scan-owned packages against the scan's
   name-declaration sets; unwalked = unproven;
2. same-package top-level types (another CU);
3. single-type and single-static imports — identical collapse,
   distinct = ambiguous = unproven; an import CYCLE retains;
4. same-CU declared types and their member types at every nesting
   depth;
5. in-scope variables (fields) — beat single-static imports by
   construction (N12).

A QUALIFIED spelling bypasses the ladder (decides its own binding).
Output: per name, RESOLVED(identity) / AMBIGUOUS / UNRESOLVED, with
the evidence chain (which rung decided, against which fact).

### 3.3 The whole-argument-list validator (F1) + the verdict

An `@interface`'s `@Target` fact is TYPE_USE-PROVEN iff:

- the `Target` binding RESOLVED to the real
  `java.lang.annotation.Target` (javac honors no other
  meta-annotation — axis-3 receipt), AND
- the argument list is well-formed: exactly one `@Target`, every
  element resolves through the bindings to the real
  `java.lang.annotation.ElementType.TYPE_USE` enum constant — no
  field aliases, no `new`, no unknown element name, no duplicates, no
  nested arrays, no mixed types.

Verdict vocabulary: `PROVEN` / `UNPROVEN-BINDING(reason)` /
`REJECTED-SHAPE(reason)`. Both non-proven directions RETAIN at the
entry sites (fail-closed — never a PROVEN over an illegal hierarchy);
the reason rides the evidence chain. Memoized per scanner (transplant:
the reference `WeakHashMap` index pattern).

### 3.4 Deletion register — NOT transplanted from the reference tree

The stacked-conjunct machinery: `AnnotationTargetFact`'s pre-digested
fields (`typeUseTargeted`, `openSimpleTarget`, `simpleTargetSpelling`,
`importedTargetFqns`), `targetBindingProven`, `unitImportsElementTypeTypeUse`,
`unitDeclaresTarget`, `qualifierIsElementType`, `readsTypeUse`,
`onDemandTargetSupplyEstablished`, `packagesDeclaringAnyTarget`
(top-level-only), the `declaresAnnotationTarget` @interface-only net,
and `bySimple`'s disagreeing-pair map. None of these shapes recur in
PR-1; the ladder subsumes them.

### 3.5 Transplant register — known-good content reused

The memoized per-scanner index; the parse-side recursion into member
types; the 10 `entryAnnotationsProven` consumer call-site contracts
(`WildcardBindingUniverse` ×7, `WildcardBindingSuppliers` ×3 — the
sites themselves ride PR-2/3); the fail-closed retain vocabulary.

## 4. Cells

- ONE cell per probe cell the battery enumerates (`run.sh` is the
  authority; 50). Fixture = the probe's `Decl.java`/`Use.java`
  transcribed verbatim (the probe dir pins the mapping by
  construction); assertion = the probe's derived verdict, with the
  reason class asserted for every non-proven cell.
- The 14 §2.1 rows are the discriminating cells; the §2.2 sets land as
  truth-table pins grouped by axis family.
- Test class: NEW, model-level (the seam-harness scanner + the model's
  public API; no supplier-lane dependency). No edits to existing tests
  (the plan sanctions none).
- Pairwise interaction minimum (AGENTS): the matrix crosses import ×
  declaration × member × grammar by construction (N11, N12, the
  real-import-beats-same-package pin, the on-demand × same-package
  both-declared cell).

## 5. Probes + coverage map

- Receipt rule: every row cites its probe dir's `err.txt`/`exit.txt`
  (verbatim javac under the pinned JDK). A direction claim (admit /
  retain) carries a probe receipt (r1); a barrier claim names its
  region class (r2); every binding claim carries its compile-truth
  premise — the probe's `Use.java` compiles ONLY under the claimed
  binding (r3).
- The map: one row per §2.1 cell (14), one per family (F1-F4), one
  per axis pin-set (5). Location and observed result fill at GREEN /
  pre-push; a row holding a probe name with no observed output is
  blank, never absent.

## 6. Sequence, gates, budget

0. THIS plan's adversarial review loop: fresh-context subagent, full
   review per `coderabbit-review-loop` (requirements restated,
   invariants swept, producers probed, decline consumers named,
   coverage row per requirement) — loop until no actionable findings;
   escalations are owner rulings.
1. Owner ratification gate: the §1 split + the PR-1 ceiling.
2. RED_01 — the 50 cells against a compile stub of the model's seam.
3. GREEN_01 — the model, minimal.
4. REFACTOR_01 — Form A: the restructuring is DONE (real commits;
   the model's own shape is the restructuring).
5. EVIDENCE_01 — gates, all exit 0: `make adapter-test` (zero
   failures), `make java-lint` (zero findings), `make
   adapter-coverage` (85% floor), `make supply-chain-scan`,
   `make license-inventory`; every probe the plan promised runs before
   the push, never dispositioned by inspection.
6. Pre-push topology (fan-out area reviews + chained synthesis over
   the cumulative diff), the OCR gate loop to recorded-0 in the
   ensemble form, preemption + fixture passes, then PR-1 opens.
   `@coderabbitai full review` after pushing; findings dispositioned
   before any merge (the owner merges).

Budget: PR-1 ceiling PROPOSED at 2,400 gross (production ~900-1,100;
tests ~1,300-1,500 for 50 cells + helpers). A sum that grows past the
owner-ruled ceiling is STOP-and-escalate, never a finding to fix
through.

## 7. Residuals (registered, not waived)

- Binary `@Target` annotations (jakarta et al.) are unprovable by the
  scan-owned lookup — annotated entries carrying them retain (safe
  direction; transfers from #459's register).
- External on-demand packages withhold (contents unestablishable);
  the degradation lane (import facts not authoritative) withholds.
- Constant-shaped arguments from EXTERNAL types stay unproven
  (retain); scan-owned field aliases are rejected-shape (N2's family).
- The model is consumer-less until PR-2/3 (receipted, §1).
- Named-module cross-package permits, the textual-fallback lane, and
  the class-prefix binary-implements over-decline transfer to PR-2/3's
  registers (from #459's residual register).
