# PLAN-243 — The four heavy lifts from #238 (PR #242's review loop)

Issue: project-lightpath/java-analysis-adapter#243. Branch
`issue-243-heavy-lifts` from `origin/main` (1b338df3). The four
findings are CodeRabbit Minor threads from PR #242's review history
(round-13 "Heavy lifts" table in `docs/plans/PLAN-238.md` on branch
`issue-238-entrypoint-followups`, HEAD c0ad6dc3 of
`issue-242-reference-material` carries the code they were filed
against).

## 0. Preflight facts (first-hand, 2026-12-11)

### 0.1 The dependency on the seed graft (blocking for ALL FOUR items)

All four findings target PR-242-era machinery that is NOT on
origin/main at 1b338df3 — verified by grep on this tree:

| Item | Target seam | On main? |
|------|-------------|----------|
| 1 (C7vu-) | per-signature witness channel (`inheritedObserverSignatures`, `witnessedFor`, `QuarkusGateEvidence`), `memberGatewayAllows` | NO — main has only the #214 type-granular `inheritedObserverBases` witness |
| 2 (C7vvC) | `memberGatewayAllows` member gate + the anonymous gate and member-gate consumer of the producer channel | PARTIAL — main HAS `addProducerCandidates` + the `candidateId` pipeline (`FrameworkBeanScanning.java:184`, `:221`) and `multi_type_file` abstention is load-bearing on main for producer correlation (pinned by `JavacProducerSignatureCapTest`); NOT on main: the anonymous gate (ref `:209-213`) and `memberGatewayAllows` as the consumer |
| 3 (C7vvL) | `observerSignatureKey` with the \u0001 domain tag and the correlation | PARTIAL — main HAS `observerSignatureKey` (InheritedObserverScanning:170) and `JavacMemberCorrelation` with the `multi_type_file` abstention (`JavacMemberCorrelation.java:279`); NOT on main: the flag-aware canonical rendering, the \u0001 tag, and the observer seam's engagement of the abstention |
| 4 (C7vvU) | `skipInlineTypeUseAnnotations` (the inline annotation-name scan inside it) | NO — main's `qualifiedIdentifierEnd` is ALREADY whitespace-tolerant around the dot (skipWhitespace at :30 and :34) and the seed's segmented version KEEPS that tolerance (`segmentAfterDot` skips whitespace on both sides of the dot); the whitespace-blind code is ONLY the annotation-name scan in the seed's `skipInlineTypeUseAnnotations` (consumed set = identifier-part ∪ {'.'}, no whitespace between segments) — that is where `@demo . Mark` breaks, and where the fix goes. Do NOT touch `segmentAfterDot` itself. |

The seed session (ses_d9878b553ffek4IGf6shQaPpfg, worktree
`238-seed-dispositions`, branch `issue-238-seed-dispositions`) is
grafting the validated items 1-4 core onto origin/main; at preflight
it has ZERO commits beyond main. Sequencing options were put to the
owner (item-4-first is VOID: item 4 also depends on the graft — see
the table above). Default per the issue text: rebase from origin/main
when the seed lands pieces we need; everything below is designed to
compose on top of the grafted state.

### 0.2 Item-3 seam map (the hardest, spiked first — spike status below)

- `JavacMemberCorrelation.correlatedWithIndex` abstains with
  `multi_type_file` when `singleTypeFile(file)` is false.
  `singleTypeFile` counts ALL index types in the file — nested types
  included — so BOTH the K125 child (nested `java/lang/String`) and
  the C7vvL child (unrelated top-level `Helper243L`) abstain.
- After the multi_type_file guard, the lookup is already tightly
  bound: `sameFileOwnerMembers` (absolute-normalized path identity +
  owner type), name + kind + arity filter, `error_type_member`
  abstention, unique-member correlation or the `JavacOverloadBijection`.
  The `withinDeclarationWindow` offset check is NOT a bijection
  clause: `windowed()` wraps the ENTIRE correlatedWithIndex outcome
  (unique-member path included), so the strict retry keeps window
  identity validation on both paths.
- `withSilencedEvidence`: when `index.buildFailed()`, an abstention
  is converted to EMPTY (the #25 integrity rule) — that case
  SUPPRESSES the abstention code, so the strict retry TRIGGERS ONLY
  on (abstained AND evidence code == multi_type_file AND index
  build succeeded). The silenced case never retries and falls back
  to text (tag defense → the K125 one-side-correlated residual,
  POSSIBLE-graded) — fail-safe, and stated here so the retry's
  trigger condition is unambiguous.
- K125 under correlation: the child's `onEvt(java.lang.String)`
  canonicalizes to the NESTED `demo.Child125.java.lang.String` —
  which does NOT equal the base's canonical `java.lang.String`.
  Therefore a STRICT variant that tolerates multi_type_file leaves
  K125's no-collision assertion intact (obscured overload stays an
  overload), while the C7vvL genuine override (canonical ==
  canonical) finally collides and suppresses. The K125 protection
  never depended on the tag staying the ONLY mechanism — it depends
  on the two keys being GENUINELY different types, which correlation
  preserves.

### 0.3 Spike (item 3) — SCRATCH, outside the tree

Worktree `/private/var/folders/.../T/opencode/spike-243-c7vvl`
(detached at c0ad6dc3, reference branch — not for merge, scratch
only): cell `spike243LOneSideCorrelatedOverrideSuppresses` (the
C7vvL shape exactly) + a one-guard removal of the multi_type_file
abstention at the observer-key seam.

PHASE-A RECEIPT (run 2026-12-11, pinned JDK 17.0.21.1 + maven
3.9.11, unmodified c0ad6dc3): the cell went RED exactly as the
finding describes — the child's override emits its own
`demo.Child243L#onEvt` framework_entrypoint (certainty=POSSIBLE),
the base KEEPS the extra `demo.Base243L#onEvt`
framework_entrypoint (expected 0, was 1 — the suppression failure),
and the child's quarkus-proxy fact carries
`javacAbstention=multi_type_file` in its evidence attributes
(the abstention visibly propagates into the fact stream, and #62
per-member evidence is present pre-retry). Byproduct receipts:
the observer family's witnessed/direct facts grade POSSIBLE in
this corpus (item-1's grade pinning has an observed value); and
surefire 3.6.1 silently runs ZERO tests on a combined
`Class#method1+method2` filter in this repo — every filtered run
must be verified as a non-zero test count (phase B is two
single-method invocations for that reason).

PHASE-B RECEIPT (run 2026-12-11, same worktree, the multi_type_file
guard removed — mark `SPIKE-243L` at JavacMemberCorrelation.java:277
— and one single-method invocation per cell, each verified by a
method-named surefire XML record): B1 spike cell Tests run: 1,
Failures: 0 — the GENUINE override now suppresses the inherited
observer (base fact count 0 as expected). B2 K125 Tests run: 1,
Failures: 0 — the obscured overload KEEPS both facts exactly as the
\u0001 tag guaranteed, because under correlation the child's
parameter renders the NESTED `demo.Child125.java.lang.String` and
the two keys are genuinely different. SPIKE VERDICT: the item-3
design's load-bearing invariant is CONFIRMED empirically — the
STRICT variant both fixes C7vvL and preserves K125.

ROUND-2 SPIKE RECEIPT (run 2026-12-11, second scratch worktree at
c0ad6dc3, the SCOPED production-shape retry — a
`correlatedMethodStrict` that tolerates multi_type_file, fired from
`observerSignatureKey` only on a multi_type_file abstention from a
non-build-failed index; every other guard kept):
- A1 spike243SScopedRetrySuppressesOverride: Tests run 1, Failures
  0 — the C7vvL shape suppresses under the SCOPED retry (not just
  the global-removal probe).
- A2 k125: Tests run 1, Failures 0 — K125 green under the scoped
  retry too.
- B (the empirical standing-pin sweep): the FULL
  FrameworkEntrypointFactsTest default lane, 370 tests, exactly ONE
  failure — k146StaticAndFinalInjectionMembersDecline. PRISTINE
  VERDICT (separate untouched worktree at c0ad6dc3, run 2026-12-11,
  method-named XML verified): the SAME cell fails identically on
  the unmodified tree (Tests run 1, Failures 1, same "expected 0,
  but was 2" on staticField/finalField) — CERTIFIED PRE-EXISTING,
  the #246 checklist item C defect verbatim (the INJECT_FIELD
  regex group captures modifiers so the static/final exclusion
  slice is empty — static METHOD half green, FIELD half open).
  Boundary rule: #246 scope, reply-with-issue-link only, never
  fixed in this PR. The scoped retry therefore flipped ZERO cells
  in the 370-test sweep — the standing-pin sweep's bottom line,
  empirically clean. Caveat: the default-lane run covers FactsTest
  only; the sootup/large-archive lanes were not in this sweep (the
  production standing-pin sweep rides the real gate runs anyway).
- Item-4 probes (same run): C1 RED 8/9 on today's scan (the
  whitespace-overlap, bare-dot, empty-segment, single-char,
  tab/newline, trailing-dot, and argument shapes all fail today);
  C3 all 9 GREEN after the whitespace-aware segment scan;
  C4 K129 and C5 K126 regression cells GREEN. Item-4 confidence
  0.85 → 0.93 — the fix is validated RED/GREEN end-to-end with its
  regression cells, on the reference tree; production lands the
  same diff on the grafted tree.

The scratch tree removed the guard GLOBALLY in round 1 and SCOPED
in round 2 (empirical probes only); the production design remains
the observer-key-only retry. Item-3 confidence 0.55 → 0.7 → 0.85
(scoped retry validated, sweep empirically clean of any flip — the
one failure is the certified-pre-existing #246 item C defect; the
last increments need only the grafted-tree RED/GREEN).

### 0.4 #246 interactions (port, do not re-derive)

- The working internal-chain `maskAnnotationArguments` /
  `ownerNestedInEnclosing` versions RIDE THE SEED GRAFT (they were
  part of the PR-242 validated core, rounds 16-18). This PR does NOT
  re-port them. If — and only if — the graft lands WITHOUT a chain
  this PR needs, port that one chain from
  `issue-242-reference-material` (c0ad6dc3), and note it in the
  commit message as a backport with its origin line.
- #246 checklist items possibly closed BY REFERENCE through this
  work: none at preflight; the mask/sentinel items ride the graft
  (the graft's own PR carries them). The DAgU0 mint-side
  `unknown`-sentinel siblings (anonymous-body @Observes admitted via
  `isBeanDeclared` bean-evidence / `witnessedFor` map lookup when a
  real `unknown` is promoted) carry a production comment saying
  "#243-class" but are OUTSIDE this issue's four items → they are
  #246 scope; the PR body says so explicitly so the scope gate does
  not bounce them back here.

## 1. The four items (design + confidence)

### Item 1 — C7vu-: inherited injection sites (confidence 0.82 post-receipt)

Shape: `@ApplicationScoped abstract Base` with `@Inject` members; a
single-level concrete BEAN subclass makes them real (ArC injects
inherited members). Retain the injection fact when a bean-evidence
subclass witness exists — mirror of the seed's item-1 witness
channel (`witnessedFor` / `QuarkusGateEvidence`), applied to the
injection member gate (`memberGatewayAllows`) instead of the
@Observes gate. Boundaries: single level of extends resolution (the
`InheritedSuperclassResolution` precedent); subclass bean evidence
per the unified `isQuarkusBeanCandidateDeclared` predicate
(non-static-member / vetoed subclass witnesses nothing — K57/K50
discipline); decline when no witness.

Certainty grade (named, plan-review NIT-9): the retained
inherited-injection fact carries THE SAME GRADE THE GRAFTED
OBSERVER WITNESS CARRIES — the DIRECT-ARM grade (Gate-verified;
DEFINITE-equivalent when whole-scan uniqueness holds and
`scan.diagnostics()` is empty), NOT a special evidence grade. The
witness arm in the observer seam is a `QuarkusGateEvidence` flag
through the SAME gateAllows as direct beans (reference
`FrameworkEntrypointScanning` ~:269-279); the injection analog must
not invent a different certainty policy. The one-side-correlated
mixed-key case of item 3 is the only POSSIBLE-graded residual near
this item, and it stays K125's.

Member-KIND matrix (plan-review MAJOR-2, AGENTS derivation rule —
the cells come from ArC's injection recipient inventory, not from
the finding's one example; `BoundedFrameworkModel.java:148` feeds
the gate BOTH field and method points, and the static/final
exclusion lives in `fieldInjectionPoints` UPSTREAM of the gate — so
each cell is probed through the GATE, not assumed excluded earlier):
- (a) inherited @Inject FIELD member through a bean-subclass
  witness — the C7vu- RED cell itself;
- (b) inherited @Inject METHOD member (initializer injection)
  through the same witness — probed, not assumed: confirm the graft
  routes method injection points through `memberGatewayAllows` and
  record the routing in a plan fold;
- (c) STATIC base member under a bean-subclass witness — injection
  is the OPPOSITE regime from the observer analog (which had no
  staticness filter because ArC has none; CDI 4.1 3.6: an injected
  field is non-static). Disposition: the base's static members
  decline. If `fieldInjectionPoints` already excludes them, pin the
  cell green-side anyway (characterization pin, the item-5
  precedent) so an upstream refactor cannot flip it silently;
- (d) VISIBILITY: a private `@Inject` base field —
  receipt-required (ArC member injection walk / CDI 4.1 3.6 allow
  inherited private-field injection on the same bean instance);
  the receipt (javap or ArC source walk, the #172 precedent) lands
  with the GREEN commit, then the cell pins the retained fact;
- (e) CONSTRUCTOR members: PLAN-238:647 removed the constructor
  KIND — confirm on the grafted tree that no constructor injection
  point reaches `memberGatewayAllows`; if one does, disposition it
  explicitly (decline + record), never assume;
- (f) FACT IDENTITY: the retained member's fact keeps the BASE as
  owner (`Base#field`), mirroring the observer analog where the
  base's inherited observer keeps the base's fact id while the
  child's override emits its own — pinned in cell (a)'s assertions
  (downstream matching depends on the choice).

TDD cells: (a) RED; (b) RED; (c) green pin plus the initial-method
override-dedup cell (see the ArC receipt below: a child initializer
with the same MethodOverrideKey overrides the base's — the retained
inherited initializer must NOT double-emit through the child);
(d) receipt-backed RED→GREEN; (e) routing confirmation + pin;
no-witness decline; non-candidate witness decline (K57); veto
decline (K50); one-level bound (grandchild does not witness through
middle); pairwise with the K115 per-member gate cells.

ArC RECEIPT, first-hand (arc-processor 3.40.1 source,
`Injection.forClassBean`/`getAllInjectionPoints`, cross-checked
against the local jar's bytecode at
~/.m2/repository/io/quarkus/arc/arc-processor/3.40.1; fetched from
the quarkusio/quarkus 3.40.1 tag 2026-12-11): the superclass walk
is RECURSIVE — `forClassBean(beanClass, info, ...)` follows
`superName` via `getClassByName(beanDeployment.getBeanArchiveIndex(),
...)` (index-read, like the #172 observer walk), harvesting
bottom-up so overridden initializers dedup, performed top-down.
Cell answers: (b) inherited initializer methods are real, with
MethodOverrideKey dedup (name+params+returnType+visibility; private
never overridden; package-private package-scoped) — a child
initializer overriding the base's suppresses the base's, exactly
the observer channel's shape; (c) static/final fields and static
methods are warned and IGNORED — the decline is ArC-verbatim;
(d) PRIVATE inherited fields are harvested with NO visibility
check — retained; (e) inherited constructors are NEVER injection
points (`skipConstructors=true` in the recursion; the single-non-
noarg-constructor logic runs only at `beanClass.equals(classInfo)`)
— decline; (f) `InjectionPointInfo.fromField(field, beanClass, ...)`
carries the BEAN class as the injection point's context, while the
annotation target is the field itself — matching the base-owner
fact identity.

Confidence 0.82 post-receipt: the machinery template exists (seed
item-1), and the ArC receipt above is now FIRST-HAND — walk +
member-KIND answers all positive for retention. Residual risk
collapses to the graft wiring only.

### Item 2 — C7vvC: producer-declaring nested beans (confidence 0.85 post-receipt)

Shape: shape-eligible nested owner (the nested Arc bean candidate /
nested @Path arms of `memberGatewayAllows`) declaring an instance
`@Produces` method is a dependent bean with real injection sites —
admit at the member gate via producer-channel evidence (the
`addProducerCandidates` → candidateId pipeline, already
position-checked by #242's item-4 anonymous gate). Design: extend
`memberGatewayAllows`'s evidence inputs with a producer-EVIDENCE
OWNER set (same wiring style as `observerBeanEvidence`). Keep the
K112/K113 anonymous abstention intact; producers inside anonymous
bodies must keep declining.

Owner identity contract (plan-review r2 MAJOR-1, re-pinned — NOT
`factOwner`): the candidateId's owner IS `scanner.factOwner`, which
for every non-implicit file is the file-TOP-LEVEL type — keying the
admission set on candidateId would key it on the OUTER `@Path` type
of the C7vvC shape, which (i) never matches the injection point's
owner (the NESTED type, derived through `typeContaining` /
`ownerTypeFor` at the member gate's callers) so the admission
silently no-ops, and (ii) worse, would open the member gate for the
outer type's OWN members whenever any nested type in the file
declares a producer — false admission, the primary bug class,
breaking the K118/K119 non-candidate-outer discipline. The evidence
set is therefore built from the POSITION-RESOLVED producer owner —
`scanner.ownerTypeFor(file, method)` at the `producerCandidate` walk
(the #77 normalization `producerCandidate` ALREADY uses for its own
correlation and mirror lookups) — which is the SAME helper and
spelling domain the member-gate callers use for the injection
point's owner. The conjunction the gate enforces: nested
shape-eligibility (the existing nested arms) AND the owner in the
producer-evidence set; the outer type is NEVER admitted through
this channel. Both sides of the contains check render owner names
through the single `typeContaining` renderer — method injection
points via `ownerTypeFor` (= `typeContaining ∘ declarationStart`),
field points via `typeContaining` directly (r3 NIT-1, ref
:290/:335) — so a spelling mismatch cannot arise by construction,
and the RED cell asserts the admission itself (a wrong keying fails
loudly at RED, not silently no-op).

TDD cells: the C7vvC shape RED (nested Factory's injection site
admitted), anonymous-producer decline (existing K112 regression),
promoted-owner interplay, non-producer nested decline,
outer-never-admitted control (an injection point on the OUTER
@Path type itself still declines/abides by its own arms while a
nested sibling Factory's producer admits only the Factory's
members), no-evidence nested decline (the same nested shape without
@Produces).

Confidence 0.75 → 0.85 post-receipt: bounded, the evidence channel
pattern exists, the owner-domain unification is pinned on the shared
helper, and the ArC receipt is now FIRST-HAND —
arc-processor 3.40.1 `BeanDeployment.findBeans` (~:1213-1228): in
NON-strict mode (the Quarkus default; `strictCompatibility` only
arms the CDI-Lite-TCK decline) a class declaring an instance
`@Produces` method with NO bean-defining annotation is added to
`beanClasses` AS @DEPENDENT ("Producer method found but %s has no
bean defining annotation - using @Dependent"), and its producers
are NOT inherited ("non-inherited methods" — a subclass never
inherits the producer record). Records for the GREEN commit: (a)
the declaration-side granularity is the DECLARING class (the nested
Factory — matching the ownerTypeFor-keyed evidence set, never the
outer type); (b) the strict-mode arm declines the same shape —
recorded as a residual the adapter deliberately does not model (it
models the default mode); (c) @VetoedProducer escapes the
registration — already handled by the K55/K50 veto discipline.
Remaining risk: graft wiring only.

### Item 3 — C7vvL: one-side-correlated override suppression (confidence 0.85 post-sweep; see the §0.3 receipts)

Design: a STRICT correlation variant for the observer key only —
when the standard `correlatedMethod` abstains with `multi_type_file`
evidence AND the index did not build-fail (the `withSilencedEvidence`
case suppresses the code and never retries — §0.2), retry a strict
lookup that REMOVES only that guard and keeps
`comment_corrupted_parameters`, `error_type_member`, `member_absent`,
the bijection ambiguity handling, and the `withinDeclarationWindow`
offset validation (which wraps the WHOLE outcome, unique-member path
included — §0.2). Key invariant (§0.2): K125 stays green because
correlation preserves the genuine type difference (the index records
the obscured parameter as the nested type's qualified name
`demo.Child125.java.lang.String`); the tag stays as defense-in-depth
for the case the strict retry ALSO abstains (then the key falls back
to text and the K125 pin's one-side-correlated residual applies,
POSSIBLE-graded). Abstention visibility: the strict retry is a
KEY-RENDERING concern — the #62 abstention evidence is recorded
exactly as today for every member that STILL abstains (r3 NIT-3: a
member that correlates under the retry no longer carries the
multi_type_file abstention, by design — correlation replaces
abstention, and the standing-pin sweep covers each such cell's
grade movement); the retry never suppresses or adds scan
diagnostics.

PRE-RED standing-pin sweep (plan-review MAJOR-3, the AGENTS
weakness-disposition rule applied forward): the retry flows through
the single-sourced `observerSignatureKey`, so it flips keys at ALL
THREE consumers — the witness-map base keys
(`observesMethodSignatureKeys`), the child collision set
(`declaredSignatureKeys`), and the gate lookup
(`witnessedFor`). Before any RED cell is authored, enumerate every
observer-path cell in `FrameworkEntrypointFactsTest` whose fixture
puts a SECOND INDEXED TYPE on the file of a base or child in the key
path (multi-type file ⇒ today a forced TEXT key), and predict its
post-retry verdict cell-by-cell. The sweep's table lands in the
RESOLUTION-243 record before the RED commit; any cell whose
prediction is not a clean keep goes into the plan as its own cell.

Hazards to probe in the spike (and in RED/GREEN): (a) same child
file with the override in one top-level type and a same-name
same-arity member in the OTHER top-level type — the group is
OWNER-SCOPED (`sameFileOwnerMembers` filters `index.type(ownerType)`
to the candidate's own file, so the other top-level type's member
never enters the group and the bijection is not the mechanism here;
`windowed` remains the backstop for a textual-owner misderivation).
The pinned observable: the override correlates undisturbed — probe
that it does, regardless of mechanism; (b) a multi-type file
PLUS a comment-corrupted parameter text —
comment guard fires first, stays abstained; (c) error-typed members
in the group keep abstaining; (d) opt-out
(`flpath.java.symbolindex=false`) keeps the whole text residual
(K122).

Confidence 0.85 post-sweep (0.55 paper → 0.70 global probe → 0.85):
§0.3's receipts confirm the SCOPED retry fixes C7vvL, K125 stays
green under it, and the 370-test default-lane sweep flipped ZERO
cells under the retry — its one failure is the certified
PRISTINE-PRE-EXISTING k146 / #246 item C defect (reply-with-link
only). Remaining increment: the grafted-tree RED/GREEN.

### Item 4 — C7vvU: whitespace-aware qualified annotation names (confidence 0.93 post-probe)

JLS 3.5 permits whitespace around the dot in `@demo . Mark`. The
seed's `skipInlineTypeUseAnnotations` scans bare identifier/dot
characters and BREAKS on whitespace before the dot (consumed set is
identifier-part ∪ {'.'}), so the post-dot segment parser
(`segmentAfterDot` → qualifiedIdentifierEnd's segmented form) sees a
spurious `-1`/misparse and the K129 type-use anonymous gate
degrades. Fix: make the inline scan whitespace-aware in the same
style as main's current `qualifiedIdentifierEnd` (skipWhitespace
between segments; a whitespace-separated dot is a SEGMENT SEPARATOR,
not an identifier character). The fix touches ONLY the name scan in
`skipInlineTypeUseAnnotations` — `segmentAfterDot` itself is already
whitespace-correct (§0.1 row 4).

Boundary probes per AGENTS (plan-review NIT-8 — pinned expected
verdicts, RUN not inspected, in the RED commit's scratch probe):
- `@ . Mark` (dot immediately after @ with whitespace): TODAY
  parses (the '.' is inside the consumed set and the loop lands on
  an identifier start) — this is a MALFORMED shape (JLS requires an
  IdentifierName after `@`); the fix defines it as `-1` (a bare dot
  is a segment separator with an EMPTY first segment, and
  `Character.isJavaIdentifierStart('.')` is false), so the cell
  pins the NEW `-1` verdict explicitly;
- pure overlap pair: `@A.B` and `@ A . B` must parse IDENTICALLY
  (same end offset, same name) — the overlap-existence cell;
- `@demo . Mark(...)` — whitespace name PLUS arguments: the
  argument-skip arm must still find and skip the parenthesized
  arguments;
- empty segment after dot (`@demo . 5`): `-1` (identifier-start
  fails);
- single-char segments (`@a . b`): parse to end-of-name;
- newlines and tabs (not just spaces) around the dot: parse —
  JLS 3.5 whitespace includes them;
- trailing dot at EOF (`@demo .`): the CHAIN verdict is `-1` (r2
  MINOR-2, level pinned: the dot IS consumed as a segment separator,
  then the segment-start probe finds no identifier — `-1` at
  qualifiedIdentifierEnd's chain level, exactly as main's
  `qualifiedIdentifierEnd` and the segmented version both net on a
  dot with no following segment; the pre-fix inline skipper merely
  arrives at the same `-1` through segmentAfterDot's
  identifier-start check). The cell pins `-1`, not
  "name ends at demo".
TDD cell: the K129-shape anonymous gate with `@demo . Mark`
type-use annotation (RED on the grafted state), plus the
ordinary-text control; the boundary probes above are asserted in
the same cell family (or a companion cell for the `@ . Mark`
verdict change).

Confidence 0.93 post-probe: §0.3's round-2 receipts validate the
fix RED/GREEN end-to-end on the reference tree — 8/9 probes RED on
today's scan, 9/9 GREEN after the whitespace-aware segment scan,
K129/K126 regressions green. Production lands the same diff on the
grafted tree; the residual is reviewer/lane coverage at gate time.

## 2. TDD sequence (per item, per AGENTS)

RED_n (failing cell, exactly-expected red set) -> GREEN_n (minimal
fix, `make adapter-test` zero failures + `make java-lint` zero
findings) -> REFACTOR if needed -> EVIDENCE (receipts: mvN mutation
red-set, coverage floor via `make adapter-coverage`). Order item 4
→ 2 → 1 → 3 (risk-ascending), or as the seed's landing dictates —
all after the seed graft is on main and this branch is rebased.
Adversarial plan review (subagent, glm-5-3#high, full-tree) on THIS
plan before any RED; post-implementation full review loops until no
new addressable findings; `@coderabbitai full review` after push.

## 3. Boundary (verbatim)

"Findings on pre-existing seams or on review-loop-added code outside
THIS issue's four items are #246 scope — reply with the issue link,
never fix in-PR."

Declared in the PR body up front with the four-item scope list.
