# PLAN-243-CR3 §13 — Round 13: the fourteen PR-#280 fresh-pass threads (in-PR fixes)

Branch `issue-243-heavy-lifts-v2` (d8cf8036, the squashed re-PR of
#253). All fourteen threads fix IN THIS PR per the owner's directive;
this section is the round-13 plan the review loops run against. TDD
per AGENTS.md: RED first (each red by run), minimal GREEN, mutation
kills, full gates after every item, receipts in commit messages.

Cell IDs continue the K-series: K209-K215 are cherry-picked from the
author's sibling branches (their RED/GREEN receipts carry over — the
v2 tree is content-identical to d08796ff where those runs happened);
new cells: K216 (receiver exclusion), K217 (witness-cap reason),
K218 (spaced qualified annotations), K219 (ignorable identifiers),
K220 (inherited namesake at the mint sites), K221 (child index). The
test-strength threads (10, 11, 12, 13, 14) strengthen existing cells
per their specs.

## Item order (dependency-driven)

1. **A. Cherry-pick group** — threads 2, 9, 13, 1.
2. **F. Thread 3 (MAJOR)** — inherited namesake at the shared
   arbitration.
3. **G. Thread 4 (MAJOR, perf)** — the scan-local child index.
4. **B. Threads 5+12** — receiver exclusion + K188b.
5. **C. Thread 6** — witness-cap limitation reason.
6. **D. Thread 7** — spaced qualified annotations.
7. **E. Thread 8** — identifier-ignorable suffixes.
8. **H. Thread 10** — index guards (test-only).
9. **I. Thread 11** — K186 strengthen (test-only).
10. **J. Thread 14** — K151 ordering (test-only).

---

## A. Cherry-pick group (threads 2, 9, 13, 1)

The v2 tree is content-identical to d08796ff; the author's
sibling-branch commits apply as cherry-picks with `-x`, plan-doc
hunks dropped on conflict (this section supersedes them as the
receipt anchor). Per thread:

- **Thread 2 (4923679861, MAJOR)** — interface member types are
  implicitly public (JLS 17 §9.5 — probe-receipted twice: javac
  rejects `private @interface P{}` inside an interface at
  --release 17 AND 21) AND the same-file veto moves into the
  matching member-type branch ("keep the veto lifted for a
  field-only import" — the thread covers BOTH #273 items).
  Cherry-picks: `c75a2e52` (RED_273_1: K209 cells + the
  staticImportShadows unit harness), `19fe8235` (GREEN: the
  isInterfaceType conjunct), `505cfbcd` (RED_273_2: K210 cells),
  `502b8630` (GREEN: the same-file move), `1959b705`
  (PIN_273_3: the cross-file-private false control — also
  thread 13's direct exercise). RED re-verified red by run on the
  v2 tree before each GREEN.
- **Thread 13 (4923679913)** — the direct same-file static-import
  backstop exercise: the K210f-shape unit cell (== true, the
  same-file-before-private ORDER pin) + the field-only unit cell
  (== false) land with the cherry-picks; the spec's "isolate the
  helper result from lexical member-shadow rejection" is exactly
  the unit harness's design (no e2e witness involved).
- **Thread 9 (4923679881, #274 item 1)** — declarator-side array
  dimensions into the parsed type (both parser arms; the observer
  key site :702-712 consumes parameter.type() so `Foo<TAB>x[]` and
  `Foo x` no longer collide). Cherry-picks: `ecc649f9` (RED: the
  K211/K212 cells), `d73f733b` (GREEN: POST_NAME_DIMS in both
  arms), `26c1f629` (REFACTOR hoist), `0d0ea4e0` (fold: the
  trailing-comma pin, the javacTypeShapeDivergence-absence pin,
  src/test parts only).
- **Thread 1 (4923679865, MAJOR, #278 item 1)** — the witness
  channel's child gate ignores candidate-ROW activity. The
  thread's spec sanctions the DROP choice ("either drop that
  witness, or keep the fact POSSIBLE"): the inactive-children set
  threads from the model context, fail-open on absence (the
  provider filter's convention at :317); an inactive child
  contributes NOTHING (no method-key retention, no field-witness
  flag) — the fact disappears entirely rather than degrading to
  POSSIBLE, which satisfies "must not be DEFINITE" and stays
  decline-direction. Cherry-picks: `00a25dc2` (RED: K213 cells +
  analyzeVerifiedRows), `864304d2` (GREEN: the 5-arg overload +
  BaseClaimSurvey threading). Mutation M39 receipts carry.

Gate receipts from the sibling branches carry (same tree); the
full gates re-run once on the cherry-pick head before item F.

## F. Thread 3 (4923679856, MAJOR) — inherited namesake at the shared arbitration

**Defect.** A cross-file superclass declaring `public @interface
Inject {}` shadows a subclass's simple `@Inject` (JLS 6.4.1 —
inherited member types sit above the on-demand import AND the
single-type import). The shared simple-spelling fallback
(InheritedInjectionKeys:172-176's neighborhood — the
arbitratedSimpleInjectAdmit decision) checks DECLARED namesakes
(memberTypeShadowsImportFor, cuTopLevelNamesake) but the
inherited check (inheritedMemberTypeShadowsImportIncludingSelf)
runs only in the witness-local wrapper; the three mint sites
(InjectionMemberScanning:79-87 fields, :176-188 initializers,
FrameworkInjectionScanning:142-149 constructors) accept the
wildcard/spaced-import marker through the fallback — a scoped
subclass passes the member gate and constructors bypass the
witness lookup entirely: a false injection fact.

**Fix.** Add the inherited-namesake conjunct to the shared
simple-spelling arbitration BEFORE both legs (the wildcard admit
and the fallback), mirroring the witness-local wrapper's shape:
`inheritedMemberTypeShadowsImportIncludingSelf(scanner, file,
"Inject", owner)`. QUALIFIED Jakarta spellings stay eligible (the
fallback requires a simple-spelling occurrence — the qualified arm
never consults this check); unshadowed simple spellings stay
valid. The same check serves the Produces arbitration
(FrameworkBeanScanning:423-425/:544-546's shared helper) — audit
and close both in this item (AGENTS class-closure).

**RED cells (K220).** Cross-file `Parent { public @interface
Inject {} }` + scoped `Child extends Parent` with
`import jakarta.inject.*;` and a plain `@Inject Helper dep;` →
the foreign member type binds (javac-probed), the point must NOT
admit (0 facts; pre-fix 1 — the false admit). Arms: the wildcard
import; the spaced single-type import
(`import jakarta . inject . Inject;`); the FIELD site; the
INITIALIZER site; the CONSTRUCTOR site (the bypass path); the
produces-namesake control (a Parent-nested `@interface Produces`
vetoes the wildcard producer admit); the unshadowed control
(no parent namesake → 1 fact); the qualified-spelling control
(`@jakarta.inject.Inject Helper dep;` → 1 fact, the qualified arm
stays eligible). Mutation M42: remove the conjunct → the
false-admit arms red.

## G. Thread 4 (4923679871, MAJOR, perf) — resolve each superclass once per scan

**Defect.** The witness loop re-resolves every child's superclass
for every base (InheritedInjectionKeys:1126-1129 →
InheritedSuperclassResolution:85-89/:103-124 — a full file scan
per call): N bases × M children = N×M×files visits (the 1,000×
1,000 shape ≈ 2 billion).

**Fix (K221).** Build a SCAN-LOCAL index ONCE per
inheritedInjectionWitnesses build: one pass over
files×typeDeclarations resolving each child's direct superclass
(extendedSuperclass) — keyed by resolved superclass name → the
list of (file, type, typeName) children; UNRESOLVED results are
cached too (a sentinel empty-list entry keyed by the child's
type name, so a repeated failure never rescans). The per-base
witness walk then iterates ONLY the indexed children of that
base (replacing the files×types loop inside
witnessedByBeanChild); the per-member claim checks
(unclaimedMethodKeys) run unchanged on the indexed children.
BEHAVIOR-IDENTICAL for the counts: the index enumerates exactly
the children the old loop found (same resolution, same filters —
the loop's `members == null` base-side guard moves to the
indexed iteration). RED: a source-count probe cell (a
fixture-macro shape is impractical at 1,000 — pin the INDEX's
behavior: a K-cell asserting the witness map is IDENTICAL
pre/post refactor on the existing K20/K151/K187 family
fixtures, plus a unit probe that the resolution cache is
consulted once — instrument via a counting subclass? NO —
receipted by the existing green cells + the perf note; the plan
review decides whether a mechanical count cell is required).
Mutation M43: bypass the index (fall back to the full scan) →
all witness cells still green (behavior-identical by design —
the mutation is a PERF regression, receipted by inspection, not
a red).

## B. Threads 5+12 — receiver exclusion and K188b

**Thread 5 (4923679837).** For `@Inject void init(Base this,
Helper helper)` on a witnessed base, the key builder excludes
`this` but the fact loop (:260-275) still sends the receiver to
binding resolution and shifts `helper` to index 1. FIX: the
receiver-free parameter list for BOTH the count (:206-209) and
the fact loop — `helper` emits at index 0, no receiver fact,
receiver-free initializers keep their indices. RED (K216): a
witnessed base with an explicit receiver initializer — assert
exactly ONE fact (helper at parameterIndex=0), no receiver fact;
a receiver-free initializer control (indices unchanged). The
receiver detection: a parameter named `this` (the K208
tab-receiver precedent).
**Thread 12 (4923679905).** K188b inspects ALL facts for
`Base188b#init`: exactly one Helper188b fact with
injection_point parameterIndex=0 (post-thread-5 the shifted
index is a defect), the receiver fact ABSENT (post-5), the
existing POSSIBLE assertion for the unresolved override kept.

## C. Thread 6 (4923679844) — the witness-cap reason reaches the fact

**Defect.** When exact metadata selects one candidate and ONLY
witness abstention prevents DEFINITE, the limitation still says
"exact framework selection metadata is incomplete" — the applied
cap reason does not reach `selectedFacts`/`limitation`
(BoundedFrameworkModel:413-443, :855-866). FIX (K217): thread
the witness-abstention flag into the fact request so the
limitation arm reports the UNPROVEN INITIALIZER OVERRIDE
IDENTITY as the cap reason when (and only when) the witness cap
alone lowered the grade; the stronger-UNRESOLVED explanations
are preserved (the arms order: stronger caps keep their
messages). `certainty` itself is UNCHANGED. RED: the K186b shape
(exact metadata + witness abstention) asserts the limitation
string names the unproven override identity; pre-fix it names
incomplete metadata.

## D. Thread 7 (4923679851) — spaced qualified annotations

**Defect.** `@jakarta . enterprise . inject . Produces` — the
method extractor accepts the declaration but
`annotationOccurrences`' qualified-name regex permits no
whitespace (TextLayer09:40-42), so both producer admission paths
drop the owner. FIX (K218): whitespace-tolerant qualified-name
recognition in the shared `annotationOccurrences` (the
K201/K203 mixed-spacing precedent's transposition), preserving
complete identifier boundaries. RED: a spaced-qualified
`@Produces` producer in an unscoped nested Factory admits its
owner (the helper-count surface); the compact spelling control
stays green. (The thread's diagnostic alternative is taken only
if a shape cannot be recognized — the fix keeps the shape
recognized, no diagnostic needed.)

## E. Thread 8 (4923679877) — identifier-ignorable suffixes

**Defect.** `@Observes<U+200C>` — javac resolves it as `Observes`
(U+200C is an identifier part); the new lookahead rejects it and
the observer entrypoint disappears. FIX (K219): normalize
identifier-ignorable characters for annotation-name comparison
in the TextLayer09 lookahead (the canonicalAnnotationOccurrences
family); `@Observes$Other`-style SUBSTANTIVE suffixes stay
rejected. RED: `on(@Observes<U+200C> Event<X> event)` on a scoped
bean emits the observer entrypoint; `$Other` control stays
declined. Bot-probed on OpenJDK 17.0.21.1 (the thread's receipt).

## H. Thread 10 (4923679886) — index guards (test-only)

`Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())` before
fixture setup (the K116/K189b pattern; the JVM property never
touched from this class) on the index-dependent cells: K150,
K161, K162, K169, K170 (canonical suppression), K184/K185
(DEFINITE), K193/K153c (collision outcomes), K186 (the
producer-signature cap), and the ten "also applies" line refs
(14753, 14825, 15015, 15071, 16145, 16217, 16332, 16923, 19877,
20182 — each line's owning cell gains the guard or an explicit
opt-out assertion where the thread allows it). The guards are
plan-sanctioned edits to existing cells.

## I. Thread 11 (4923679897) — K186 proves both caps (test-only)

Assert the baseInit fact carries `makeRow` candidateId evidence
and the expected producer descriptor (the K189 precedent);
assert the initializer classifies WITNESSED_BY_ABSTENTION at the
witness lookup (or a paired case removing only the
producer-signature uncertainty yields POSSIBLE — the lookup
assertion is the cheaper, plan-preferred route; the guard from
thread H covers the index dependency).

## J. Thread 14 (4923679922) — K151 ordering (test-only)

Analyze `Lonely151` + helper BEFORE writing either child; assert
no `Lonely151#widget` fact (the no-subclass case); keep the
existing zero-count check after both children are present.

---

## Gates, review loops, receipts

Full gates after every item (adapter-test / java-lint /
adapter-coverage). Plan-review subagent loop to >90 BEFORE
implementation; implementation-review subagent loop to >90
after. Push origin/issue-243-heavy-lifts-v2 (additive commits on
d8cf8036; rebase first if the parent moved the branch). Inline
receipts on all 14 threads quoting only pushed hashes, ≥65s
apart, presence-checked; NEVER resolve threads; never merge;
escalate stalemates.

## Revision log

- REV 1 (2026-12-14): initial consolidation from the fourteen
  PR-#280 thread bodies (fetched via gh api, full text), the
  sibling-branch receipts (issue-273-accessibility,
  issue-274-tab-parser, issue-278-witness-activity — all based on
  the content-identical d08796ff tree), and the v2-tree seam
  reads (InheritedInjectionKeys:172-176/:585-591/:1120-1134,
  InheritedInjectionScanning:158-167).
