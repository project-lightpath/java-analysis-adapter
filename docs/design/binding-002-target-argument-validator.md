# The Whole-Argument-List Validator + the Verdict Vocabulary (#463)

Status: DRAFT (owner ratification pending on issue #463) —
RETROACTIVE: written from the decided receipts (PLAN-428-REBUILD's
ruled sections, the probe battery, the predecessor loop), not
DD-first; where this doc and the code disagree, the doc is
suspect.
Deciders: @jordigilh (the 2026-12-29 chain ruling: #462 → #470 →
#463 → #464 → #465 → #466)
References: issue #463, PLAN-428-REBUILD §3.3/§2.2b/§2.4 (the
branch-current rev, as amended through the #472 loop), DD-001 (the
degraded-results model), binding-001 (the supplier rule family —
this slice cuts off its merged head)

## Changelog

- rev 1 (2026-12-30): back-filled from PLAN-428-REBUILD's ruled
  sections, the probe battery, the predecessor loop (pull 475).
- rev 2 (2026-12-30): the audit's findings closed — g08 restored
  to PROVEN, the g21 cell cited (pull 476).
- rev 3 (2026-12-30): rewritten as a design document — the
  decision procedure, the verdict decision table, the fail-closed
  retain rule stated as design (pull 476).

## Context

The binding layer resolves the three provability names per
`@Target` use. This document is the DESIGN of the layer above it:
the validator that adjudicates an `@interface`'s whole `@Target`
argument list, and the verdict vocabulary the entry sites consume.
Its output is the seam the #464/#465 consumer sites call — the
ten `entryAnnotationsProven` sites' single decision point.

## The design

### The validator's input contract

The validator walks the VERBATIM annotation tree (the TargetUse's
tree slot), keyed by position — never the binding layer's derived
strings, which are conveniences for the single-name seam. Within
one use, a spelling that matches multiple roles resolves in the
priority order target > qualifier > member; the validator
re-derives roles from the tree and never asks the binding seam a
role it cannot answer.

### The decision procedure

An `@interface`'s `@Target` fact is TYPE_USE-PROVEN iff ALL of:

1. The `Target` binding RESOLVED to the real
   `java.lang.annotation.Target` (javac honors no other
   meta-annotation — the a04 receipt).
2. The argument list is well-formed: exactly one `@Target` (g18 —
   not repeatable); the walk unwraps `AssignmentTree` (the element
   name must be `value` — any other name is ill-formed per g09, a
   REPEATED element name is ill-formed: g21, `duplicate element
   'value' in annotation @Target`) and `ParenthesizedTree`
   (transparent, JLS 15.8.5 — g15); every element an
   enum-constant reference resolving through the bindings into the
   real `java.lang.annotation.ElementType` — no field aliases, no
   `new` (g13/g14 — the grammar rejection stands on JLS 9.7.1,
   never on g13's crash receipt), no duplicates (g20 — `repeated
   annotation target`), no nested arrays (g06), no mixed types
   (g05), no conditionals (g17), no string/int/class literals
   (g10/g11/g12).
3. At least one element resolves to the real
   `java.lang.annotation.ElementType.TYPE_USE` constant.

The quantifier pair is a design invariant: every-element alone
makes `@Target({})` a vacuous PROVEN — the declaration is LEGAL
Java (probed under the pinned 17.0.21.1: the Decl compiles clean)
but licenses nothing, so every entry-site use rejects
(`annotation @Mark not applicable in this type context`) — g07
must adjudicate REJECTED-VALUE-SET, never PROVEN; at-least-one
alone admits the ill-formed lists (g05, g06, g09-g14, g17, g18,
g20).

### The verdict vocabulary

A decision table over (binding outcome × list form × value set):

- `PROVEN` — all three conditions hold.
- `REJECTED-BINDING(reason)` — the ladder DECIDED the binding and
  it is not the real one, including decided-absent (e07, m05, t10)
  and scan-decidable ambiguity (t15, t08b, e09b, m06).
- `UNPROVEN-BINDING(reason)` — the scan cannot establish the supply
  (t09 — the sole scan-vs-javac divergence; the degradation lane).
- `REJECTED-SHAPE(reason)` — bindings real, argument list
  ill-formed (g05, g06, g09-g14, g17, g18, g20, g21 — g07 is NOT
  here: the empty array is well-formed and adjudicates
  REJECTED-VALUE-SET; g08 is NOT here: its full shape
  `@Target(value = ElementType.TYPE_USE)` is well-formed and
  PROVEN because it carries TYPE_USE — a WELL-FORMED `value =`
  assignment carrying no TYPE_USE (e.g. `@Target(value = FIELD)`)
  is REJECTED-VALUE-SET, never REJECTED-SHAPE; an ill-formed one
  (`@Target(value = 1)`, the g11 literal) is REJECTED-SHAPE —
  well-formedness is decided before the value set).
- `REJECTED-VALUE-SET(reason)` — a well-formed list licensing no
  type context (g04, g07: no TYPE_USE element).

The boundary rule: a member/qualifier the ladder DECIDED and found
not-real is REJECTED-BINDING (N2/e02b/m02's field aliases); an
argument-list ill against REAL bindings is REJECTED-SHAPE.

An `@interface` declaring NO `@Target` fact adjudicates
REJECTED-BINDING (decided-absent at the FACT level — absent
`@Target` licenses declaration contexts and no type contexts; the
a07/a08 receipts) — no sixth class is minted.

### The fail-closed retain rule

All non-PROVEN verdicts RETAIN at the entry sites — never a PROVEN
over an illegal hierarchy. The reason rides the evidence chain;
the verdict is memoized per scanner.

## Acceptance cells

- The 28 g/a cells (the battery's grammar and applicability axes):
  **7 named discriminating** (g05, g06, g09, g14, g18, g20 — the
  reject receipts — plus g15, the false-retain receipt) + **21
  agreeing pins** as parameterized rows (the ruled shape).
- The repeated-element cell g21 exists in the matrix battery
  (`@Target(value = TYPE_USE, value = FIELD)`, verbatim receipt:
  `duplicate element 'value' in annotation @Target`, exit 1) —
  the ruled 28 grows to 29 with g21, a named cell with the same
  authority as the g-receipts.
- The derived-verdict assertion added to each of the 61 binding
  fixtures (one verdict line per cell).
- t09's verdict is UNPROVEN-BINDING with its javac receipt cited
  in the cell (the scan-side outcome).

## Residuals (slice register)

- Binary `@Target` annotations (jakarta et al.) are unprovable by
  the scan-owned lookup — annotated entries retain (safe
  direction).
- Constant-shaped arguments from EXTERNAL types stay unproven; the
  t09 divergence (unwalked on-demand supply) maps to
  UNPROVEN-BINDING.
- g13's javac crash is the shape's receipt — the grammar rejection
  stands on JLS 9.7.1, never on the crash.
- The verdict API is consumer-less until the #464/#465 slices wire
  the ten sites (the compile-clean unused receipt).

## Budget, gates

Ceiling ~1.1k gross (ruled 2026-12-29): production ~350-450 +
tests ~450-600; plan-stage and pre-push checks enforced. The five
AGENTS gates at this slice's own hash; saga zero before any push;
loop-shape stop per AGENTS.
