# PLAN-243-CR3 §13 — Round 13: the fourteen PR-#280 fresh-pass threads (in-PR fixes)

Branch `issue-243-heavy-lifts-v2` (d8cf8036, the squashed re-PR of
#253). All fourteen threads fix IN THIS PR per the owner's directive;
this section is the round-13 plan the review loops run against. TDD
per AGENTS.md: RED first (each red by run), minimal GREEN, mutation
kills, full gates after every item, receipts in commit messages.

Cell IDs continue the K-series: only K209-K213 land in this round
(the picks; K214/K215 are the #278 items 2/3, NOT among the 14
threads — their commits stay RESERVED on the sibling branch so a
later pick cannot collide with the new numbering; the v2 tree's
K-series tail is K208, so K216+ are free). The v2 tree is identical
to d08796ff in every file the picks touch, EXCEPT
BoundedFrameworkModel.java's non-overlapping PLAN-258 D3 guard region
(:645-658) plus four E2e test-support files — the picks' hunks sit in
identical context; the full-gate re-run on the cherry-pick head is
the receipt (round-1 finding 6). New cells: K216 (receiver
exclusion), K217 (witness-cap reason), K218 (spaced qualified
annotations), K219 (ignorable identifiers), K220 (inherited namesake
at the mint sites). The test-strength threads (10, 11, 12, 13, 14)
strengthen existing cells per their specs. G (the child index) is the ONE exception to the
RED-first header: a behavior-identical perf REFACTOR under the green
suite (REV 2 finding 3) — the REFACTOR commit is its artifact, no
K221 cell is written.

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
  thread 13's direct exercise), plus the two javadoc corrections
  from the sibling impl-review folds: `5ea3b977`'s
  InheritedInjectionKeys residual-qualifier + finding-ID hunk and
  `a2d302dd`'s TextLayer02 POST_NAME_DIMS group-semantics hunk
  (round-1 finding 14 — pick only those files' hunks). RED
  re-verified red by run on the v2 tree before each GREEN.
  CONFLICT RULE (round-1 finding 7): `00a25dc2` hits a genuine UU in
  FrameworkEntrypointFactsTest.java (the 274 group's K211 cells vs
  the 278 group's K213 cells at the same anchor) — keep BOTH sides,
  273/274 cells before 278 cells, RED re-verified by run after the
  resolution. `0d0ea4e0`'s plan-doc hunks drop (this section
  supersedes them).
  SIBLING MANIFESTATION (round-1 finding 5, AGENTS
  weakness-disposition): `InheritedSuperclassResolution
  .isInheritedIntoPackage` (:267-280) carries the SAME JLS 9.5
  misread (an interface-superclass member type reads unmodified —
  not inherited — the shadow fails — a false admit through the
  extends-resolution guard). Per the blocking-defect rule this
  closes IN THIS ITEM: transpose the isInterfaceType conjunct at
  the accessibility table (the isAccessibleMethod precedent,
  TextLayer19:80-87), with a K209-series control cell (an
  interface-superclass namesake shape) — folded into the thread-2
  item's GREEN, not a separate PR.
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
  src/test parts only). COMPOSITION RED (round-1 finding 4): the
  #274 RED cells never touch the observer suppression path — a
  K211o cell pins the OBSERVER collision directly (a witnessed
  observer base with `on(@Observes Foo<TAB>x[])` and a child
  `on(Foo x)`: pre-pick the identical textSignatureKey suppresses
  the base witness and the entrypoint disappears; post-pick the
  keys differ and the entrypoint survives). EXECUTION LANE (REV 3
  round-2 finding 3): with the index ON, javac correlation
  distinguishes the methods and the cell is GREEN pre-pick — the
  thread's own scenario runs the TEXT FALLBACK, so the cell runs
  index-OFF via the dedicated-class `System.setProperty(
  "flpath.java.symbolindex","false")` save/restore precedent
  (PLAN-278's k215a-off shape: @Isolated + SAME_THREAD, never
  from FactsTest), written and verified RED BY RUN on the v2 tree
  BEFORE the picks land.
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

**Fix (REV 2 round-1 finding 1 — gate the WHOLE mint decision).**
All three mint sites are `registryDeclared || arbitratedAdmit`
(:79-87, :176-188, :142-149); a conjunct inside
`arbitratedSimpleInjectAdmit` alone leaves the REGISTRY arm
(canonical-strict single-type imports) admitting the shadowed
spelling — and the house's own K36 receipt (:166-169: an inherited
member type shadows BOTH the single-type and the on-demand import)
makes that the same false-DEFINITE class. The mint shape is pinned (REV 3 round-2 finding 1 — the literal
gate would false-decline QUALIFIED spellings, which resolve directly
per JLS 6.5 and never see the namesake check's simple-name input):
`qualifiedCanonicalOccurrence || (!inheritedNamesake &&
(registryDeclared || arbitratedAdmit))` — the QUALIFIED-CANONICAL
PRE-GATE built from the same `annotationOccurrences(window,
"Inject")` + canonical-identity check as the witness lane's own
:157-164 order (the pre-gate BEFORE the namesake gate), computed
over the mint's masked window. Unshadowed simple spellings stay
valid. MARKER AXIS (REV 4 round-3 finding 1 — the disjunction
admits THREE markers, not one: `injectionAnnotationDeclared`
iterates Inject/Autowired/Resource, AnnotationSurfaceRegistry
:199-203, and the mint sites run framework-independently): the
namesake gate and the qualified pre-gate are evaluated PER
ADMITTING MARKER (each marker with its own canonical set and its
own inherited-namesake check — the superclass shape `public
@interface Autowired {}` + a compact Spring single-type import +
plain `@Autowired` shadows the import per the K36 receipt and
admits a false SPRING fact with no downstream gate, the witness
lane being QuarkUS-guarded). The K220 matrix gains one Autowired
namesake arm (the Spring false admit, red pre-fix) and one
Resource control per the same shape. PRODUCES AUDIT
(round-1 finding 9, CLOSED): both Produces arms already consult the
inherited check — compact `declinedByShadow`
(FrameworkBeanScanning:444-450) and the spaced path (:530-534); the
K220 produces control is a born-green PIN, no new conjunct.

**RED cells (K220).** Cross-file `Parent { public @interface
Inject {} }` + scoped `Child extends Parent` with a plain
`@Inject Helper dep;` → the foreign member type binds
(javac-probed), the point must NOT admit (0 facts; pre-fix 1 — the
false admit). Arms: the WILDCARD import; the COMPACT single-type
import (`import jakarta.inject.Inject;` — the registry arm,
round-1 finding 1); the SPACED single-type import
(`import jakarta . inject . Inject;`); the FIELD site; the
INITIALIZER site; the CONSTRUCTOR site (the bypass path); the
unshadowed control (no parent namesake → 1 fact); the
qualified-spelling control (`@jakarta.inject.Inject Helper dep;`
→ 1 fact). ACCESSIBILITY AXIS (round-1 finding 10): an INACCESSIBLE
inherited namesake (private parent member; cross-package
package-private parent member) must NOT shadow (1 fact) and a
same-package package-private parent member MUST shadow (0 facts).
The produces-namesake control is a born-green PIN (the audit's
finding). Mutation M42: remove the mint-site gate → the
false-admit arms red.

## G. Thread 4 (4923679871, MAJOR, perf) — resolve each superclass once per scan

**Defect.** The witness loop re-resolves every child's superclass
for every base (InheritedInjectionKeys:1126-1129 →
InheritedSuperclassResolution:85-89/:103-124 — a full file scan
per call): N bases × M children = N×M×files visits (the 1,000×
1,000 shape ≈ 2 billion).

**Fix (K221) — REV 2: a REFACTOR under green tests, not RED/GREEN
(round-1 finding 3).** Build a SCAN-LOCAL index ONCE per
inheritedInjectionWitnesses build: one pass over
files×typeDeclarations resolving each child's direct superclass
(extendedSuperclass) — keyed by resolved superclass name → the
list of (file, type, typeName) children; UNRESOLVED results are
cached too, keyed by the (file path, typeName) PAIR — round-1
finding 2: the resolution is FILE-DEPENDENT (samePackageTypeName
filters by file.packageName()), so a type-name-only key poisons
file B with file A's failure; the pair key keeps repeated
failures from rescanning without cross-file poisoning. The
per-base witness walk then iterates ONLY the indexed children of
that base (replacing the files×types loop inside
witnessedByBeanChild); the per-member claim checks
(unclaimedMethodKeys) run unchanged on the indexed children.
BEHAVIOR-IDENTICAL by construction (the index enumerates exactly
the children the old loop found). COMMIT SHAPE: ONE REFACTOR
commit under the green suite — the full existing green suite IS
the K221 pre/post equivalence pin (a parallel reference path
would double the seam); the perf claim is receipted by inspection
(the N×M×files walk becomes N+M+Σindexed). M43 DROPPED — a
behavior-identical mutation cannot redden; calling it a kill
would be vacuous.

## B. Threads 5+12 — receiver exclusion and K188b

**Thread 5 (4923679837).** For `@Inject void init(Base this,
Helper helper)` on a witnessed base, the key builder excludes
`this` but the fact loop (:260-275) still sends the receiver to
binding resolution and shifts `helper` to index 1. FIX: the
receiver-free parameter list for BOTH the count (:206-209) and
the fact loop — `helper` emits at index 0, no receiver fact,
receiver-free initializers keep their indices. RECEIVER
PREDICATE (round-1 finding 13): a FIRST-POSITION parameter named
`this` — the key side's own closure predicate (the K199/K200f/
K200t/K200g/K208 family) — so qualified/generic/tab receivers
are covered and illegal non-leading `this`-named shapes cannot
over-drop. RED (K216): a witnessed base with an explicit
receiver initializer — assert exactly ONE fact (helper at
parameterIndex=0), no receiver fact; a receiver-free initializer
control (indices unchanged); a tab-receiver control (the K208
shape's indices stay correct).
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
alone lowered the grade. MECHANISM (round-1 finding 12): the
limitation builder recomputes the would-be-DEFINITE arms (absent
the :642-644 witness-cap return) alongside its existing inputs;
the arm is inserted AFTER `competitorQualifierDeclined` (:858)
and the matchCount>1 ternary (:864), BEFORE the default (:866) —
a K186-shaped point (a stronger UNRESOLVED cap) keeps its
existing message. LIMITATION STRING (pinned, REV 3 round-2 finding 4 — generalized
off 'initializer': the witness cap covers inherited FIELD points
alike): 'Exact framework selection metadata selects one
candidate, but the inherited member override identity is
unproven, so the witness cap limits certainty.' `certainty` itself is UNCHANGED. RED: the K186b shape
(exact metadata + witness abstention) asserts the limitation
string names the unproven override identity; pre-fix it names
incomplete metadata.

## D. Thread 7 (4923679851) — spaced qualified annotations

**Defect.** `@jakarta . enterprise . inject . Produces` — the
method extractor accepts the declaration but
`annotationOccurrences`' qualified-name regex permits no
whitespace (TextLayer09:40-42), so both producer admission paths
drop the owner. FIX (K218): whitespace-tolerant qualified-name
recognition in the shared `TextLayer09.annotationOccurrences`
(round-1 finding 15: `canonicalAnnotationOccurrences` is
TextLayer12 — untouched), preserving complete identifier
boundaries. IDENTITY PATH (REV 3 round-2 finding 2 — the regex
alone cannot green the cell): `annotationType` (TextLayer05:48-55)
strips `@` and truncates at `(` but never normalizes INTERNAL
whitespace, so a widened pattern finds the occurrence yet
`canonical.contains(annotationType(...))` fails — the fix
normalizes whitespace around qualified-name separators in the
occurrence's identity rendering (a shared seam; the consumer
sweep receipted per AGENTS: TextLayer12:68-69, the witness
pre-gate :159-161, the producer qualifiedCanonicalProduces
envelope). BLAST RADIUS (round-1 finding 11): the seam serves
every Inject/@Observes consumer — the K218 RED covers a
spaced-qualified `@Produces` producer in an unscoped nested
Factory (the helper-count surface) AND a spaced-qualified
`@jakarta . inject . Inject` injection occurrence (the
Inject-side arm); the compact spelling controls stay green. (The
thread's diagnostic alternative is taken only if a shape cannot
be recognized — the fix keeps the shape recognized, no
diagnostic needed.)

## E. Thread 8 (4923679877) — identifier-ignorable suffixes

**Defect.** `@Observes<U+200C>` — javac resolves it as `Observes`
(U+200C is an identifier part); the new lookahead rejects it and
the observer entrypoint disappears. FIX (K219): normalize
identifier-ignorable characters for annotation-name comparison
in the `TextLayer09.annotationOccurrences` lookahead (:40-42 —
round-1 finding 15), with the tail handled ZERO-WIDTH (REV 3
round-2 finding 2: `(?=IGNORABLE*(?![\p{javaJavaIdentifierPart}]))`
— a consuming group would record `@Observes<U+200C>` as the
source and fail every annotationType equality across the
@Observes/@Inject consumers); `@Observes$Other`-style SUBSTANTIVE
suffixes stay rejected. RED: `on(@Observes<U+200C> Event<X>
event)` on a scoped bean emits the observer entrypoint; `$Other`
control stays declined. Bot-probed on OpenJDK 17.0.21.1 (the
thread's receipt). PAIRWISE PROBE (round-1 finding 11): one
combined spaced-qualified + ignorable-suffix shape
(`@jakarta . inject . Inject<U+200C>`) — the D+E seam arms
compose; pin by run at RED.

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

- REV 6 (2026-12-15, the implementation-review round-2 folds — verdict
  5 actionable, confidence 90; the three round-1 Majors verified
  closed, the isInterfaceType conjunct-class sweep clean, the N×M
  sweep clean):
  1. (MAJOR) The Resource NAMESAKE arm added (cross-file
      `Parent { public @interface Resource {} }` + compact
      `import jakarta.annotation.Resource;` + plain `@Resource` → 0
      facts) — the blocking leg's own pin: a regression dropping
      "Resource" from the gate's marker list, or breaking its
      pre-gate/namesake leg, now reds k220rn.
  2. (Minor) The spaced-bracket residual receipt repointed IN-TREE
      (PLAN-243-CR3-R13 REV 5 item 4 — the PLAN-273-274 pointer was
      itself a dangling ref) and the seam notes added beside both
      POST_NAME_DIMS "compact" comments.
  3-5. (Nit) The ObserverChild.type component dropped; the transposed
      child-walk body re-indented one level left; the doubled
      close-paren in the repointed comment fixed.
- REV 5 (2026-12-15, the implementation-review round-1 folds — verdict
  11 actionable, confidence 88; all 14 threads verified implemented):
  1. (MAJOR) The K220 matrix's four dropped arms ADDED: the Resource
     control, the cross-package package-private axis, the same-package
     package-private axis, and the produces-namesake born-green PIN.
     The cross-package arm CAUGHT A REAL BUG: the K209i interface
     conjunct in isInheritedIntoPackage read typeContaining(member) —
     the MEMBER's own name, and every @interface member IS kind
     "interface" — so EVERY annotation-type member read accessible;
     corrected to the ENCLOSING HOLDER (superTypeName), with the
     round-1 fix comment in the code.
  2. (MAJOR) The observer channel's N×M resolution loop (thread
     4923679871's class) FIXED — the same scan-local child index
     transposed into inheritedObserverSignatures
     (witnessedObserverSignatureKeys iterates the indexed children;
     the 497-cell FactsTest green run is the equivalence pin).
  3. (MAJOR) The observer channel's inactive-child boundary (thread
     4923679865's class) RECEIPTED NOT FIXED: the channel is
     scanner-level (messageListenerMethods has no model context;
     threading the candidate rows cascades the entrypoint scan's
     signatures) — a follow-up with its own plan, owner-flagged; the
     receipt sits in witnessedObserverSignatureKeys' javadoc.
  4. (Minor) The spaced-bracket declarator (`Foo x []`) corruption
     RECEIPTED as the PLAN-273-274 B.2 compact-forms residual: both
     POST_NAME_DIMS patterns match brackets tight against the name;
     `Foo x []` splits at the last whitespace (name=`[]`,
     type=`Foo x`) — the same pre-existing seam, decline/over-admit
     direction, out of the thread-9 compact scope.
  5. (Minor) The stale receiver residual javadoc UPDATED (the K188b
     receipt now asserts the receiver fact ABSENT; the fact-side
     remaining residual is the qualified `Outer.this` constructor
     receiver).
  6. (Minor) The PLAN-278 references repointed at
     PLAN-243-CR3-R13 (this tree).
  7. (Minor) receiverFreeParameters' comment corrected to the
     NAME-ONLY form with the qualified-constructor-receiver residual
     receipted.
  8. (Minor) K211o's @Override dropped (the methods do not override
     each other — the suppression is key collision).
  9. (Nit) The per-item gate cadence AMENDED: the round ran the full
     gates at the EVIDENCE head plus targeted neighborhood runs per
     item; items C/D/E carry kill-receipted REDs in their commit
     messages (C: the K217 arm disable; F: M42) rather than committed
     RED states — the plan's cadence note is the deviation receipt.
  10. (Nit) The vestigial cache comment corrected (defensive pair-key
      pin, no re-entry today).
  11. (Nit) The mint gate's whole-window block on any shadowed marker
      RECEIPTED as decline-direction over-veto (contrived —
      `@Inject @Resource` under a parent `@interface Resource`
      drops the genuine jakarta fact; per-marker independence is
      follow-up scope).
- REV 4 (2026-12-14): adversarial plan-review round 3 folded (verdict
  2 actionable, confidence 90; the per-item disposition found every
  item sound except F's marker axis):
  1. (MAJOR) F's gate and pre-gate are evaluated PER ADMITTING
     MARKER (Inject/Autowired/Resource — the disjunction admits
     three, and an Autowired superclass namesake admits a false
     Spring fact with no downstream gate); the K220 matrix gains
     the Autowired namesake arm and a Resource control.
  2. (Nit) The dangling K221 parenthetical dropped from the
     new-cells header.
- REV 3 (2026-12-14): adversarial plan-review round 2 folded (verdict
  5 actionable, confidence 90; ten REV 2 folds verified, thread-spec
  fidelity clean):
  1. (MAJOR) F's mint shape pinned with the QUALIFIED-CANONICAL
     PRE-GATE: `qualifiedCanonicalOccurrence || (!inheritedNamesake &&
     (registryDeclared || arbitratedAdmit))` — the literal whole-mint
     gate would false-decline qualified spellings (they resolve
     directly per JLS 6.5 and never see the namesake check's
     simple-name input); the pre-gate mirrors the witness lane's own
     :157-164 order.
  2. (MAJOR) D's IDENTITY PATH named (annotationType never
     normalizes internal whitespace — normalize around
     qualified-name separators, consumer sweep receipted); E's tail
     pinned ZERO-WIDTH (a consuming group would record
     @Observes<U+200C> as the source and fail every equality).
  3. (MAJOR) K211o's execution lane named: index-OFF via the
     dedicated-class setProperty precedent (index-ON the cell is
     green pre-pick — javac correlation distinguishes the methods).
  4. (Minor) K217's string generalized off 'initializer' (the
     witness cap covers inherited FIELD points alike).
  5. (Nit) The dangling K221 cell ID dropped; the G REFACTOR
     exception noted in the RED-first header.
- REV 2 (2026-12-14): adversarial plan-review round 1 folded (verdict
  15 actionable, confidence 88; the pick sequence probe-verified
  viable):
  1. (BLOCKER) F's fix gates the WHOLE `registryDeclared ||
     arbitratedAdmit` disjunction at each mint site (the registry arm
     alone would keep the compact-single-type false admit); the
     compact-single-type arm added to the K220 matrix.
  2. (MAJOR) G's unresolved cache keyed by the (file, typeName) PAIR
     (resolution is file-dependent; a type-name key cross-poisons).
  3. (MAJOR) G relabeled a REFACTOR under green tests; M43 dropped as
     vacuous.
  4. (MAJOR) A K211o: the observer-collision composition RED, red by
     run pre-pick.
  5. (MAJOR) A: the isInheritedIntoPackage sibling manifestation
     (JLS 9.5 misread) closes IN the thread-2 item per the
     blocking-defect rule.
  6-7. (Minor) the precise tree-identity claim; the 00a25dc2 UU
     conflict rule (keep both, 273/274 before 278, RED re-verified).
  8. (Minor) K214/K215 reserved; only K209-K213 land.
  9-10. (Minor) the Produces audit recorded CLOSED (born-green pin);
     the K220 accessibility-axis cells (private/cross-package
     package-private must not shadow; same-package must).
  11. (Minor) D+E: the Inject-side spaced-qualified arm and the
     combined spaced+ignorable pairwise probe.
  12. (Minor) C: the K217 mechanism named (arm order after
     competitorQualifierDeclined and the matchCount ternary, before
     the default) and the limitation string pinned.
  13. (Minor) B: the first-position+name receiver predicate (the key
     side's own closure).
  14-15. (Nit) the two javadoc-correction picks (5ea3b977,
     a2d302dd); the seam named precisely
     (TextLayer09.annotationOccurrences).
- REV 1 (2026-12-14): initial consolidation from the fourteen
  PR-#280 thread bodies (fetched via gh api, full text), the
  sibling-branch receipts (issue-273-accessibility,
  issue-274-tab-parser, issue-278-witness-activity — all based on
  the content-identical d08796ff tree), and the v2-tree seam
  reads (InheritedInjectionKeys:172-176/:585-591/:1120-1134,
  InheritedInjectionScanning:158-167).
