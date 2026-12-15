# PLAN-243-CR3-R14 — the three CodeRabbit round-13 follow-up replies

Branch `issue-243-heavy-lifts-v2` (af584d0a, pushed). Three follow-ups
on the round-13 receipts; the same standing loop applies (plan review
> 90, RED-first, gates, impl review > 90, push, inline receipts, no
thread resolution without authorization).

## 1. Fix A (4925269556, on thread 4923679856) — the mint gate admits PER MARKER

**Defect (the bot's exact shape, verified against the code).** With
`Parent { public @interface Autowired {} }` in a separate file and a
child field `@jakarta.inject.Inject @Autowired Helper dep;`, the
per-marker loop in `inheritedNamesakeBlocksMint`
(InheritedInjectionKeys ~:216-247) skips the Inject marker at the
qualified-canonical pre-gate, then finds Autowired's simple occurrence
shadowed and returns TRUE for the WHOLE window — the field mint
declines and the CANONICAL qualified `@jakarta.inject.Inject` fact is
lost (a false DECLINE of a genuine marker — the exact over-veto
receipted as REV 5 item 11, now escalated by the bot to a required
fix).

**Fix.** The block fires only when NO marker independently admits:
return TRUE iff (a) at least one marker has a simple occurrence whose
inherited namesake shadows it, AND (b) NO marker in the window has a
qualified-canonical occurrence, AND (c) NO marker has an unshadowed
simple occurrence. Equivalently: any marker with a
qualified-canonical occurrence, or a simple occurrence that is NOT
shadowed, vetoes the block for the whole window (that marker is a
genuine injection marker for this member).

**RED cell (K222).** The bot's shape verbatim: cross-file
`Parent222 { public @interface Autowired {} }`; a scoped
`Child222 extends Parent222` with
`@jakarta.inject.Inject @Autowired Helper222 dep;` → the qualified
Inject fact MUST admit (pre-fix 0 facts — the block kills it; the
RED). Controls: the same shape WITHOUT the qualified Inject (simple
`@Inject @Autowired` under the Autowired namesake — the wildcard
Inject arm is also shadowed? NO — the parent declares only Autowired;
the simple `@Inject` is UNSHADOWED → admits under clause (c) → 1
fact, the unshadowed-simple control); the pure shadowed arm
(`@Autowired` alone → 0 facts, the K220rn behavior preserved); the
mixed `@Inject @Resource` under a parent `@interface Resource` (the
original REV-5 item-11 receipt shape — now admits via the unshadowed
simple Inject).

**Mutation M44.** Revert to the any-shadowed-marker block → the
qualified-mixed arm reds.

## 2. Fix B (4925333269, on thread 4923679886) — the three misplaced guards

**Defect.** The round-13 guard pass regex-matched the FIRST method
per K-prefix: `k150ClassHeaderShadowDoesNotSuppressCoAnnotation`,
`k161NoteGatedOnLaunchShape`,
`k162AnonymousContainedNamesakeOutOfScope` got guards; the bot's
thread-spec cells — `k150InheritedInitializerDedup` (~:21681),
`k161InitializerParameterIdentity` (~:14729),
`k162SameArityOverloadsLocateByOffset` (~:14795) — remain unguarded
(index-off they fail their canonical-suppression/identity
assertions).

**Fix.** Read each of the six cells and guard exactly the
index-dependent ones: the three named cells gain the
`Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())` guard
before fixture setup (the K116 pattern); the three mis-guarded cells
KEEP their guards only if their own assertions are index-dependent
(read by fact — the ClassHeader/NoteGated/Anonymous cells' claims
decide), else the guard moves off them (an unnecessary guard SKIPS a
flag-off run that could pass, reducing coverage). No JVM property
writes from this class.

**RED shape.** Guards are skip-l semantics — a "red" is not
available in the default lane (the guards only matter flag-off).
Receipt: with `-Dflpath.java.symbolindex=false`, the three newly
guarded cells SKIP instead of failing (verified by a dedicated-class
probe run per the K211o precedent — NOT from FactsTest; a one-shot
scratch invocation, receipted in the commit message). Tests-only.

## 3. Fix C (4925276778, on thread 4923679871) — the claim check reuses the index resolution

**Defect.** The index build resolves each child's superclass ONCE,
but `unclaimedMethodKeys` (InheritedInjectionKeys ~:1213-1219) calls
`InheritedSuperclassResolution.extendedSuperclass` AGAIN for every
indexed child (the `.map(survey.baseTypeName()::equals).orElse(false)`
guard) — for simple superclass names this re-scans the selected
files, re-introducing the N×M resolution cost the index removed (the
bot's line evidence :1216; the pair-cache never consulted).

**Fix.** Thread the RESOLVED superclass from the index into the
claim check: the `ChildType` record carries the resolved superclass
name (computed once at the index build); `unclaimedMethodKeys`
receives it (a new parameter or a per-child record) and the extends
guard compares it against `survey.baseTypeName()` directly — NO
second `extendedSuperclass` call. The observer channel's
`ObserverChild` gains the same field where its walk re-resolves (the
bot's second script highlighted the observer's `levelShadows` chain —
audit and close any remaining re-resolution inside the two walks by
the same threading; the deep `inheritedMemberTypeShadowsImport*`
chain resolves OTHER levels (enclosing scopes), which the index does
not cover — those stay as the AGENTS multi-level residual, receipted,
NOT re-cached).

**Behavior-identity.** The index's resolved value IS the value the
guard recomputes (same function, same inputs) — the full green suite
is the pin; no RED (a pure perf/structure change). REFACTOR-shaped
but rides Fix A's commit boundary: land as its own REFACTOR commit.

## Item order

1. Fix A (RED → GREEN → M44) — the only behavior change.
2. Fix C (REFACTOR under green tests).
3. Fix B (tests-only; the guard moves + the flag-off probe receipt).
Gates after the batch (the plan is small; the EVIDENCE head carries
the full sequence). Plan-review loop > 90 BEFORE implementation; impl
review > 90 after; push; inline receipts on the three threads.

## Revision log

- REV 1 (2026-12-15): consolidated from the three bot follow-up
  replies (4925269556, 4925333269, 4925276778 — fetched by ID, full
  text) and the af584d0a seam reads.
