# PLAN-448 — S2a-2 slice zero: never-admitted entry accessors (main-based)

Spec of record: issue #448 (the bounded DD — problem, classification, refuted
alternative, two-accessor design, check-cell spec, acceptance criteria).
This plan is sequencing plus the main-tree re-derivation; nothing here
overrides the issue.

Base tree: origin/main @ 0e69afae. The issue's inventory was measured against
the unmerged `s2a-428-sealed-admission` branch; the re-derivation below is
grep-verified against main. Salvage source: PR #452 (closed, unmerged),
commits 50eb2bad (plan), d82ab0e9 (RED cell design), b4ed0023 (accessors +
reroute) — design reference only, never a rebase target.

## Main-tree re-derivation (16 invocation lines / 9 functions, all in WildcardBindingUniverse.java)

Main predates #428: the WildcardBindingSuppliers consumers
(factsExtendsClause, factsImplementsNames, implementsWildcardPresent,
inheritedChainSupplies, presentButEmptyImplementsEitherLane) do not exist,
siblingClauseNeverAdmitted and implementsTargetPreGateRejects do not exist,
and PermitsAstIndex.SupertypeEntry carries NO wildcardPresent/arrayPresent
components. SupertypeEntry is constructed only in
PermitsAstIndex.supertypeEntry (tests never construct it) — the record
extension forces no test edits.

- MARK (2 functions / 4 lines): extendsClauseOfFacts (:1761/:1763 — the
  GREEN_01 two-gate shape: the class-kind implements gate and the ext gate,
  both fail-closed to ExtendsClause(true,true,[])), backEdgeNames
  (:4430/:4431 — anyNeverAdmitted → null, the malformed-header abstain).
- EXCLUDE (6 functions / 11 lines): occurrenceHasSealedSuperinterface names
  filter (:2603), siblingClauseKindsClean (:2839), matchedClauseToken
  (:2959/:2960), interfaceNamingOfEntries (:3131), classNamingOfEntries
  (:3148/:3152/:3156/:3161), kindPairedEntries (:3793/:3795 — returns the
  admissible view).
- PRESENCE (1 function / 1 line): deeperHierarchyAbstains (:629) — stays
  raw, allowlisted, polarity comment.

## The main-tree design delta (owner-approved)

The issue's EXCLUDE classification is safe on the #428 tree because MARK
pre-checks gate the lanes upstream; on main they do not exist. Rerouting the
sibling lanes EXCLUDE-only flips reject→admit:

- `class Sib implements ClassX<?>` (ClassX a class): today the kind check
  rejects the sweep; EXCLUDE-only reads names=[] → clean.
- `class Sib extends Base implements SI<?>` (SI a class): today ILLEGAL
  naming rejects the sweep; EXCLUDE-only reads the wildcard invisible →
  naming=NONE → the sibling is silently SKIPPED → the sweep may admit over
  the error-typed CU.

Owner ruling (2026-12-30): the slice ADDS siblingClauseNeverAdmitted (MARK,
BOTH entry lists per issue design-1 — classNamingOfEntries consumes
extendsEntries in both kind arms) consulted ahead of the sibling naming/kind
lanes, fail-closed = sweep REJECT; and occurrenceHasSealedSuperinterface
gains its MARK pre-gate per the issue's mixed classification
(anyNeverAdmitted → return false, the over-decline direction of a
disjunction feed). kindPairedEntries and matchedClauseToken are EXCLUDE-only
safely by construction (null/none = fail-closed). deeperHierarchyAbstains
stays raw (P1 counterexample: `class C implements int` — raw non-empty, every
flag clean).

## Parse-side detection (ported from the #428 branch; probe receipts in the issue)

SupertypeEntry +2 components (wildcardPresent, arrayPresent);
supertypeEntry reads the ORIGINAL tree: containsWildcard(t) (direct
type-argument wildcards only; nested G<L<?>> legal; permits entries never
scanned) and topLevelArray(t) (annotations unwrapped). Arrays stay excluded
by extractability alone; the !wildcardPresent conjunct in admissibleEntries
is load-bearing (P3).

## Probes (ExtProbe driver shape, pinned 17.0.21.1+2, run before implementation)

P1 `class C implements int {}` — parse-clean, entry extractable=false, flags
false (the PRESENCE counterexample). P2 `I[]` — arrayPresent=true,
extractable=false. P3 `I<?>` — extractable=true, wildcardPresent=true.
P6 `class Sib extends Base[] implements SI` — extends array beside clean
implements (the new gate's discriminator). P8 `I<?>, J` mixed clause —
admissible=[J] non-empty (gate order load-bearing). P4/P5 permits-shape
parse errors stay header-gated.

## Sequencing (TDD)

1. RED_01 — run and observed red:
   - NeverAdmittedEntryRoutingTest (NEW, adapted from #452 d82ab0e9):
     parse-only JavacTask scan of src/main/java outside PermitsAstIndex;
     same-method co-occurrence rule; allowlist =
     {WildcardBindingUniverse.java#deeperHierarchyAbstains}; stale-row,
     overload, initializer, and member-reference guards; scan-visibility
     pins; CWD guard. RED: the 9 functions.
   - Behavior cells: parse-flag cells in PermitsAstIndexTest (P1/P2/P3
     shapes); one rung-style seam cell pinning the sibling-lane reject
     (`class Sib extends Base[] implements SI` and `class Sib implements
     SI<?>` shapes must REJECT the sweep — today they admit).
2. GREEN_01 — parse-side flags; anyNeverAdmitted; admissibleEntries;
   siblingClauseNeverAdmitted (both lists); the 9-function reroute; the
   occurrence MARK pre-gate; the PRESENCE polarity comment; dead
   extractable() conjuncts removed from entriesName/entriesContainSpelling/
   matchedEntrySpelling (all callers grep-verified admissible); helper
   javadoc input contracts. Full suite green; any suite flip adjudicated
   against the receipted-change list.
3. REFACTOR — Form A or B over the batch-grown methods; suite green between.
4. EVIDENCE — make adapter-test / java-lint (baseline re-derivation if the
   PermitsAstIndex GodClass row moves) / adapter-coverage; routing-cell
   discriminator probes (scratch raw consumer; accessor-call removal; field
   initializer raw read; TypeFacts::implementsEntries member reference);
   saga gate zero.
5. Pre-push adversarial full-tree review; OCR pass to 0 undispositioned;
   push; PR closing #448.

## Out of scope (issue boundary)

The WildcardBindingSuppliers consumers and implementsTargetPreGateRejects
(#428/#462-466 build them against the invariant); full semantic unification
(refuted); the S2b hunks; textual-fallback residuals; the D19/D20 family
(#431); mixed-clause verdicts over error-typed CUs at lanes with no gate on
main today (pre-existing class, unchanged except where the new gates close
it).
