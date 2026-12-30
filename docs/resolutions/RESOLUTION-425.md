# RESOLUTION-425 — the consult (#425): the OCR ensemble loop register

The pre-push OCR loop for `import-consult-425` (base `3f49b034`,
issue #425). Plan of record: `docs/plans/PLAN-425.md` (rev 5, committed
`954a390d`; the saga rewording `23b0cd33`). This document is the
per-round disposition ledger (GitHub threads carry only direct
responses, never this register). The staged decline-first trial's B-arm
precedents (RESOLUTION-418/419) govern the mechanics; the
corroboration-scoped exit (≥2/4 + every HIGH probe-verified), the
monotonicity guard keyed on findings_new, and the 12-round cap.

## Commit sequence

- `954a390d` PLAN-425 (the plan of record; five adversarial rounds,
  24 findings folded, 92% exit verdict).
- `7bec727d` RED_01 (the nine failing resolution cells, quoted).
- `0134b4a6` GREEN_01 (the consult + the six families' lifts + the
  flipped parents; +813/−258 across 16 files).
- `23b0cd33` the saga-gate rewording (three plan doc lines).
- `a8516df2` REFACTOR_01 (the three-way consult split — Form A;
  java-lint PASS; the clean-build full suite green).

## Round trend (the class lens governs; post-disposition counts)

| Round | Head | Union | >=2/4 | Post-disposition | Shape |
|-------|------|-------|-------|------------------|-------|
| 1 | a8516df2 | pending | pending | pending | pending |

## Probes of record

1. **The RED run at HEAD**: the nine cells failed with the interim
   declines' observables (quoted in RED_01's message); twin 6
   classified KEEPER at HEAD (the kind consult already resolves the
   legal static import — the resolved shadow owns the method route,
   [/api]; the parent's [/api/items] is the abstention lane's).
2. **Sabotage matrix**: PENDING (runs after the ensemble; the consult
   disarmed per cell).
3. **Compile-health premises**: one errorCodesFor line per twin and
   retained decline (in the cells; the premise assertions green).
4. **Arming probes**: the FEPT family-1 and family-2 arming cells
   carry both directions (the escape-bearing resolution + the
   escape-free controls beside them).
5. **Sibling sweep**: every unicodeEscape* consult site enumerated in
   PLAN-425 §1; the out-of-scope decline consumers re-verified
   unchanged by the full-suite green (the route/media/condition/
   profile/qualifier lanes' cells all passed).
6. **Stale-prose audit**: the saga-gate enforces the comment-line
   discipline mechanically (exit 0 at a8516df2); the four `#409`
   assertion-message pointers and the "DECLINE CORRECTION" family
   re-derived to name the consult.
7. **Decline-consequence census**: the lifted sites' consumer set
   maps to the pinning cells — MintArbitration→injection facts (the
   FEPT family-1 cell), TL12→producer facts (the family-2 cell),
   QCR→the qualified canonical (twin 7), RepositoryLayer→delegation
   facts (twins 3-5, rows 5/8), TL21/TL14/TL09→owner resolution
   (twins 1/2/10, row 9), WBR→binding verdicts (twin 6). Every
   consumer's post-lift verdict is a green cell — no unreceipted
   default remains.
8. **Verdict-gate lanes** (scratch cells, deleted before commit):
   failed-index buildFailed=true ⇒ lifted=false, declineStands=true;
   null-facts lane ⇒ lifted=false, declineStands=true (the fixture is
   also compile-dirty; the clean-but-null-facts sub-shape stays
   structural behind the importFacts conjunct); the unseen-file lane
   is guarded by the compiledUnit positive-membership conjunct
   (module-info never registers as a scannable file in the probe's
   shape — receipted honestly).
9. **Boundary probes**: the name-first matching key's offset receipt
   (the raw extractor's starts sit in the leading trivia outside
   javac's member spans — probed on the twin-3 fixture, quoted in the
   consult's javadocs); the multiset correspondence is invariant to
   the escaped member-type declaration's phantom raw methods.
10. **TL09 run-probe**: the family-5 arming cell pins the resumed
    java.lang.reflect admit (the observed binding, not inspection).
11. **Parallel-suite receipt**: the full suite green under the
    JUnit-parallel pool; no system-property mutation.
12. **saga-detector**: EXIT 0 at every recorded head.

## Gates

Six gates EXIT 0 at a8516df2: adapter-test (clean build, all lanes),
java-lint (PASS, zero new findings — the REFACTOR_01 receipts),
adapter-coverage ("All coverage checks have been met" — the 85%
floor), java25-e2e (BUILD SUCCESS), supply-chain-scan (exit 0),
license-inventory ("THIRD-PARTY-NOTICES.md is current").

## Process receipts

- The stale-class/ECJ hazard struck twice (the NoClassDefFoundError
  run, the "Unresolved compilation problems" run): sequential gate
  runs over a dirty target/ served stale artifacts — every terminal
  observation is clean-build-verified (mvn clean first).
- The Spring @Configuration/@Bean WILDCARD admit declines
  pre-existing (probed escape-free with stubs AND
  explicit-imports-minting) — the planned JAAT family-2 fixture was
  pins-nothing; the cell re-derived onto the k357s direct-predicate
  shape (the TL12 conjunct's own CDI @Produces lane).

## Round 18 (the CodeRabbit round: nine findings + the lint CI failure)

Commit sequence (rebased onto the owner's main-merge 0cb687e4):
`d412713d` RED_02, `5015be1c` GREEN_02, `d5a3ca2a` REFACTOR_02,
`1922d4d1` FIX_18 (the fan-out reviews' findings). The five failing
cells + the born-green refutation pin; the probes of record:

1. **C1 (nested owners skip enclosing superclasses) — REFUTED**:
   `SourceMetadataScanner.typeDeclarations` is
   `PermitsTypeDeclarations.Authority`-backed (javac-parse decode),
   so the inherited arm ahead of the fold
   (`InheritedMemberNames.inheritedMemberTypeNames`, the
   enclosing-chain levels) SEES the escape-spelled member (probed
   `inheritedNames=[Inject]` on the exact bot-shaped fixture; the
   seam admit declines at HEAD). Born-green pin:
   `enclosingSuperclassEscapeSpelledInjectNamesakeDeclinesTheAdmit`.
   No production change — the finding's premise (a raw declaration
   walk blind to escapes) is false in this tree.
2. **C2 (qualified canonical beside a bare namesake)**: the veto
   blanks only the BARE occurrence
   (`RepositoryEscapeResolution.retainedFirstArmAdmits`). The
   plan's p4 both-retained probe (a canonical single-type import
   retaining the bare occurrence beside a same-package shadow) is
   REFUTED as illegal Java: with the canonical import present the
   bare spelling binds Spring's Query, so both spellings on one
   method are a duplicate non-repeatable annotation (probed:
   `compiler.err.duplicate.annotation.missing.container` — the
   fixture is COMPILED_ERRORS and the cell pins nothing); the
   reachable edge is the member-namesake shape the C2 cell pins.
3. **C5/C5b (truncated diagnostics / skipped flow)**: `-Xmaxerrs
   10000` (complete capture; the belt `diagnosticsTruncated` guards
   the tail — the retained-row bound is receipted in the javadoc)
   + `-XDshould-stop.ifError=FLOW` (flow for every unit despite
   errors). Probed under BOTH pinned JDKs through the index's own
   call shape: default captures exactly 100 of 120 errors and drops
   the flow-error unit beside an attribution error; both flags
   record everything. The ZERO-GLOBAL design was REFUTED by the
   plan review (it flipped
   `benignEscapeSiblingAdmitsTheQueryDelegation` and
   `escapedSamePackageQueryTypeResolvesOnTheLiftedSibling`); the
   errors-lane cells keep their lifts (few errors, complete
   capture).
4. **C8 (escape-spelled superclass)**: the shared fold's
   `escapeSpelledParentPresent` term (memoized under
   `consultParentSpelling`) — reads the same masked view +
   `parentSpellings` the raw walk reads. RESIDUALS (receipted):
   implements-clause spellings fire too; the term gates the
   facts-gated consumers (WBR head, QCR) as well — both
   decline-direction over-approximations.
5. **C9 (comment-text PROVEN_CANONICAL)**:
   `EscapeMemberCorrespondence.parsedAnnotationBacksOccurrence`
   (+Memoized; the key carries member AND owner — the fan-out
   review caught the owner-less key's cross-owner collision) wired
   at five sites, MEMBER-ANCHORED where the site carries the member
   (WBR's site.method, the arbiter rows, the producer method, both
   queryAnnotated arms — the fan-out review caught the
   owner-anchored any-match letting a sibling member's parsed
   annotation back a ghost; pinned by
   `crossMemberGhostNeverBorrowsASiblingsParsedAnnotation`).
   The producer ghost guard stays in its WILDCARD-dependent group —
   member-anchored with the block count; the EXPLICIT-import arm
   stays ungated (the arm's own design: the canonical import is
   javac-provable textually). The fresh-eyes finding that an
   explicit-import ghost ADMITS through that arm is REFUTED by the
   extraction barrier (probed: the raw METHOD regex cannot carry
   escape-formed comment text into a member's annotation block —
   both ghost-probe blocks read EMPTY, so the ghost row never
   reaches any row driver; pinned by
   `explicitImportGhostProducesNeverReachesTheAdmit`). The same
   barrier holds the cross-member borrowing shape out of the
   adapter lanes (pinned end-to-end by
   `crossMemberGhostNeverBorrowsASiblingsParsedAnnotation`); the
   member-anchored guard itself is pinned at the SEAM
   (`memberAnchoredGhostNeverBorrowsASiblingsParsedAnnotation` —
   the pre-fix owner-anchored any-match would have borrowed the
   sibling's backing there). The hoisting experiment that broke
   the condition matrix's seven escape-hybrid cells (whose Config
   dirtiness is the deliberate `(MISSING)` error the pins ride) is
   receipted above.
   RESIDUALS (receipted): the QCR qualified-root lane and
   `canonicalAnnotationOccurrences`' qualified arm — ghost QUALIFIED
   occurrences can still be retained and mint canonical evidence
   (no member anchor at those consult shapes without a mid-loop
   contract change; follow-up candidate); owner-anchored sites
   (WBR header sites, the synthetic Ws cells) match any parsed
   annotation under the owner — ghost-beside-real-name residual,
   decline-miss direction; the INVERTED wiring declines on
   unlifted files (the deliberate degradation-lane change, receipted
   in the consult's class javadoc).
6. **The correspondence's annotation-element asymmetry** (found by
   the C2 cell's first fixture): the raw METHOD regex cannot parse
   DEFAULTED annotation elements (`String value() default "";`) —
   member annotation types with defaulted elements break the
   raw-vs-mirror method multiset (over-abstention,
   decline-direction). The cells avoid defaulted elements; the
   asymmetry is the receipted residual (the escaped-declaration
   twin keeps passing — the flat regex sees the element either way
   when the declaration corrupts registration).
7. **C3 (mirror guards)**: the two flagged cells + the four sibling
   new cells carry `Assumptions.assumeTrue(JavacSourceSymbolIndex
   .enabled())`; all six SKIP under
   `-Dflpath.java.symbolindex=false` (probed). The pre-existing 59+12
   flag-off failures in older unguarded cells are the documented
   pre-existing boundary (out of the finding's scope).
8. **Lint gate**: `EscapeResolutionConsult` split three ways
   (`EscapeDecodedNamesakes`, `EscapeInheritedNamesakes`,
   `EscapeMemberCorrespondence`), `cdiProducerAnnotation` →
   `CdiProducerAdmission`, `queryAnnotated` → `RepositoryEscapeResolution`
   (decomposed; the layer keeps thin delegates). RETIRED by
   measurement: the consult/TL12 GodClass rows' findings and the
   queryAnnotated CC finding no longer fire; the RepositoryLayer
   GodClass row retired WITH its finding. RE-DERIVED: the five WBR
   rows (WMC=126/ATFD=12, NPath 103973, cognitive 45, cyclomatic
   33, class-CC 126) over the ghost-guard conjunct — the plugin's
   canonicalJson is the sorted-key form the gate log prints (the
   sha256 of those exact lines; the first insertion-order
   derivation attempt failed the gate — the receipt).
9. **The saga-detector**: zero over the cumulative diff at every
   recorded head (the round/tag narrative-comment sweep — the
   receipts live in commit messages and this register).

## Round 20 (the CodeRabbit round: eight findings + the 5090007545 follow-up)

Commit sequence: `62e3dcd6` RED_04, `8dd697e9` GREEN_04 (amended over the
saga retag), `2e6c613a` FIX_22 + REFACTOR_04 (the review folds),
`5d9c424a` REFACTOR_04 (the lint-forced extraction, amended over the
saga retag).

**The grouped RCA** (the owner's ruling: the RCA addresses all findings
as groups, never per-comment patches):

ROOT CAUSE: round 19 fixed flagged SITES without deriving the
INVARIANTS each site violates. Two defect families follow:

- Group 1 — unprobed claims over the residual surface (F1, F3, F4, F7):
  a direction/boundary/binding claim written into a receipt, javadoc,
  or cell without a probe establishing it. 4/4 probe-verified
  instances (the owner-anchored "decline-miss" that was admit-
  direction; the extraction-barrier receipt probed over one region;
  the p2b cell's refuted JLS 6.3 shadow; the holder-file check whose
  read set was never enumerated).
- Group 2 — un-audited consumers on new guards (F5, F6): two
  definitions of "occurrence" where one invariant governs; a boolean
  veto carrying no decline class feeding a DEFINITE-minting consumer.
  2/2 code-verified.
- Group 3 — terminal (F2: the standing rounds-7/9 clamp dispositions,
  cited; F8: mechanical guards).

The four disciplines are amended into the coderabbit-review-loop skill
(the methodology session's R29 adjudication, `77db1f6` — all four >90%,
the retrodictive A/B validated against this round's findings). The
meta-rule (the owner's): a fix batch's own new code is review surface
OUR loops own before the push — CodeRabbit finding a gap in it is our
review's miss.

**The fixes** (each enforced at its invariant's decision
point, the ADDITION BUDGET's option selection applied):

1. F1 (5090007545): the owner-anchored ghost lane backs header
   occurrences from the site owner's OWN type-level annotations,
   COUNT-compared (the single-type anchor); the members loop deleted.
   The round-18 "decline-miss" receipt corrected — the shape was
   admit-direction.
2. F2 (5091169473): TERMINATED by the standing owner-gated
   dispositions (rounds 7/9 — names/annotations release-independent;
   the k357s cells pin them green under the clamped harness). No code.
3. F3 (5091169491): the FACT lane refuted (p8 born-green — the
   mirror-first consult holds the injection, the C1 class); the SEAM
   fixed: holderSuperclassEscapeBlind (the inherited arm's own
   machinery, the RENDERING fed — the nested-holder fix) mapped FALSE
   at the tri-state, the VETO at the on-demand lane (plus the
   holder-OWN-file check), UNKNOWN at the kind gate (the isEmpty gate
   dropped — the raw member view unprovable in general; the benign-
   super over-abstention named and pinned); the superinterface
   cross-file tail vetoed (decline-direction; the kind lane's
   implements abstention pinned separately).
4. F4 (5091169501): the member-anchored QUALIFIED ghost guard (full
   canonical name, count-compared) + the OWNER-ANCHORED form for the
   class-header lane; threaded at the minting method-block callers
   (the walker overload via the OccurrenceQuery record, the registry
   adapters, the injection method path, the route method lanes,
   ladderTrustedArguments); the CONSTRUCTOR threading REVERTED (the
   extraction regex cannot capture generic constructors — the barrier
   is the receipt; the anchor wrongfully declined real injections).
5. F5 (5091169505): the Query ghost-guard count includes qualified
   canonical spellings.
6. F6 (5091169519): the arm-parity abstENTION — recorded at the veto's
   firing point (and at the ghost gate for the MIXED shape: a
   parse-backed occurrence beside an unexplained raw one keeps the
   abstention, never the plain-CRUD DEFINITE); the proven-class
   discriminator; the identities reader in RepositoryEscapeResolution
   (the lint-forced extraction; the layer's GodClass finding retired
   by measurement — the round-18 retirement stands).
7. F7 (5091169530): the owner-scoped fold's LOCAL/ANONYMOUS filter
   (the $N artifact; the standing local-class-header-position-shadow
   disposition cited); the cell flipped to the javac-correct admit
   (the count=1 element-spelling premise, asserted).
8. F8 (5091169536): the two mirror guards.

**Owner-gated declines** (the decline-first default; pre-existing
lanes outside the round's findings, next-slice sized — follow-up
issues, the sweep tables in the round-20 plan):
- The sibling/competitor raw reads on escape-free requesters (the
  arbiter's (d)/(g) arms, the QCR lane, type-on-demand suppliers).
- The owner-side EXTENDS read (the F3 invariant's largest single-level
  gap — `InheritedMemberNames`'s level walk).

**Gates**: adapter-test 3171/0 clean; java-lint PASS (the two WBS
rows re-derived per their convention at CC=238/cyclomatic-19 over the
superclass belt; the fingerprint form = the gate log's printed line);
adapter-coverage (the EVIDENCE run); saga-detector zero at every
recorded head.

## Round 21 (the CodeRabbit round: four findings — the anchoring/count round)

The four unaddressed threads of the 2026-12-30T00:11Z changes-requested
review, worked per the coderabbit-review-loop skill in the
`cr-loop-457` worktree. Both fields of every finding are the working
spec; the plan below restates each requirement with its coverage row.

### The RCA (all four >90%, traced to live paths at `23b16c80`)

**C-Anchoring (r5092670690, EscapeMemberCorrespondence:178) — the
member anchor is kind-blind and owner-blind.** `uniqueMemberNamed`
accepts every member kind of every type in the file; both the simple
backing (`parsedAnnotationCountOnMember`) and the qualified backing's
member lane consume it. Two live fabrication paths, both through the
FIELD lane (the `INJECT_FIELD` regex matches the literal-masked view
where escape-formed comments stay plain text — the ghost field
declaration is retained with its annotation block; the METHOD lane is
held out by the probed extraction barrier, ghost blocks read EMPTY —
round-18's receipt, re-cited as the method-lane contingency):
(a) KIND: a ghost field `wire` (escape-comment text) is backed by the
same-named live METHOD `wire`'s parsed annotation — the field site's
occurrence count is covered by a member javac binds at a different
site kind; (b) OWNER: a ghost field in bean A is backed by same-named
bean B's annotated member. INVARIANT: the ghost guard's parsed-backing
surface is the site's OWN member — exact declaring-owner match AND
exact member-kind match; ambiguity within (owner, kind) declines;
member-non-null with owner-null fails closed. SWEEP: every
`uniqueMemberNamed` consumer (simple count, qualified member lane) and
`methodMembersNamed` (`decodedMemberAnnotationNames` — method-kind
already, owner missing: thread it); the memo keys carry the kind.
Mirror kinds probed from `JavacSourceSymbolIndex.memberKind()`:
"method", "constructor", "enum_constant", "field".

**C-Identity (r5092670701, EscapeMemberCorrespondence:185) — the
count correspondence is one-sided.** The parsed side matches by simple
name (any canonical), the raw side counts only exact-simple spellings
(`equals` filter) — a live foreign annotation (`@other.Inject`) never
enters the raw count, so its parsed annotation satisfies a comment
ghost's count. INVARIANT (the count correspondence, both findings'
defect classes subsumed): the raw count counts EVERY raw annotation
occurrence whose simple name equals the marker — bare AND qualified,
any qualifier — and backing requires the member's simple-name-matched
parsed count to cover that total (multiset-exact for every probed
shape: a foreign qualified live occurrence consumes its own parsed
annotation, so the ghost has no counterpart left). SWEEP: the four
raw-count sites — `MintArbitration.simpleOccurrenceCount`,
`WildcardBindingResolution.simpleOccurrenceCount`,
`CdiProducerAdmission.simpleProducesCount`,
`RepositoryEscapeResolution.queryOccurrenceUnbacked`. MECHANISM
DEVIATION RECEIPT (surfaced to the owner): the prompt field
prescribes counting "only annotations from the accepted canonical
set", split per spelling; that literal mechanism double-counts parsed
annotations across the split and flips
`ghostBesideRealQueryKeepsTheAbstention` (a green cell pinning the
mixed-shape discipline: real bare + ghost qualified must abstain) —
the qualified split would back the ghost with the real bare's parsed
annotation while the bare split backs the bare with the same one.
The unified simple-total invariant satisfies every use case in BOTH
fields (each is a coverage row below) without the double count.
RESIDUAL (named, receipted): an escape-spelled LIVE annotation
(raw spelling differs, javac-decoded) on the same member can balance
a comment ghost's count — no span correspondence exists (probed
round-18: raw starts sit outside javac's member spans); requires the
adversarial co-occurrence of an escape-spelled live annotation and a
comment ghost on one member; the binding arms still decline the
escape-spelled spelling's wildcard admits on the raw-occurrence
short-circuit (a miss, never a fabrication).

**C-QueryGhost (r5092670712, RepositoryEscapeResolution:546) — the
repository lane's qualified ghost is unguarded.** `queryAnnotated`
calls the MEMBER-LESS walker form (the 8-arg
`canonicalAnnotationOccurrences`), so `memberName` is null,
`qualifiedGhostLane` is OFF, and a comment-ghost qualified canonical
`@org.springframework…Query` is RETAINED; `queryOccurrenceUnbacked`
then backs it through simple-name matching where a live
`@other.Query` satisfies the count — the method is admitted as a
Spring Data query although javac sees no Spring annotation (false
DEFINITE delegation; traced live at HEAD). FIX, three parts:
(i) thread the member-anchored `OccurrenceQuery` (method.name()) into
`queryAnnotated`'s walker call — the qualified ghost guard blanks the
ghost qualified occurrence (the member-anchored form the lane already
has); (ii) the C-Identity widened count makes the ghost gate fire
(ghost-qualified-spring + live-qualified-other = 2 raw > 1 parsed);
(iii) the round-20 mixed rule (a ghost-gated decline beside a
parse-backed occurrence keeps the ABSTENTION, never a plain-CRUD
DEFINITE) extends to the two decline paths the widening newly opens:
the wildcard tail's ghost gate (no record there today — a bare live
@Query beside a ghost qualified other.Query would fall to a
DEFINITE plain-CRUD over a live Spring binding) and the decoded
occurrence arm's decline — both record when
`queryOccurrenceUnbacked && parsedAnnotationCountOnMember ≥ 1`
(a live same-simple parsed annotation exists, so the raw count's
excess is a ghost, never javac-absence). `queryOccurrenceUnbacked`
additionally returns false on a ZERO raw count (the count-0 artifact
read "unbacked"; every existing call site passes raw ≥ 1 by
construction — the bare/retained gates precede it — so the tighten is
behavior-identical there and prevents the new call site's artifact).
ARM-PARITY (b3): the record's consumer
(`queryAdmissionEscapeDeclinedIdentities` → the
`spring_data_query_admission_declined` abstention) is unchanged; the
PROVEN-namesake and pure-ghost no-record classes are unchanged.

**C-Vacuous (r5092670723, FrameworkEntrypointFactsTest:19564) — the
round-20 super/iface holder cells pin nothing.** The four fixture
types (`WidgetSuperHolder`, `SuperHolderHost`, `WidgetIfaceHolder`,
`IfaceHolderHost`) write `\\u0040` (double backslash) — the fixture
files carry the literal escape text, javac decodes it (the compile
stays clean, the premise passes), but the raw annotation scan never
sees an `@` — the arbiter's occurrence short-circuit declines BEFORE
any holder/superclass/interface check runs, so the zero-fact
assertions pass with the fail-close deleted. FIX per the finding:
single-backslash `\u0040` for the four types' annotations (the
sibling cells' style — raw-visible after the test-compile decode),
keep `Inj\\u0065ct` and `int \\u0061ux` (the escape suppliers), and
add one control per test WITHOUT the shadowing static import
asserting a `dependency_injection` fact for the host — the
anti-vacuity probe (the control FAILS at HEAD: the vacuity's direct
observable).

### The cells (RED_05 — each carries its compile-health + escape-armed premises)

1. `foreignAnnotationNeverBacksAGhostSimpleInjectOccurrence`
   (FrameworkEntrypointFactsTest): live `@other.Inject` + type-param
   ghost `@Inject` on `wire` — 0 injection facts (RED at HEAD: 1).
2. `ghostFieldNeverBorrowsASameNamedMethodsBacking`: ghost field
   `@Inject Widget wire;` inside an escape-formed comment + live
   `@Inject void wire(Widget w)` — field 0, method 1 (RED: field 1).
3. `ghostFieldNeverBorrowsASiblingOwnersBacking`: ghost field in bean
   A + live annotated field `wire` in bean B — A 0, B 1 (RED: A 1).
4. `ghostMethodNeverBorrowsASiblingOwnersBacking` (CONTINGENCY (ii):
   the method-lane extraction barrier may make it born-green — then it
   pins the barrier and the field cells carry the fix's proof).
5. `foreignQueryAnnotationNeverBacksAGhostCanonicalSpelling`
   (SpringDataDelegationLadderTest): live `@other.Query` + type-param
   ghost qualified canonical — UNRESOLVED abstention + the
   `spring_data_query_admission_declined` marker (RED at HEAD: the
   false ADMISSION).
6. The over-decline control, carried by the pre-existing
   `qualifiedOnlyQueryAdmitsOnTheEscapeBearingFile` (round 20's cell;
   no new cell minted — the review-fold receipt): real qualified
   canonical only — the delegation mints.
7. `superclassHolderControlAdmitsWithoutTheShadowingImport` /
   `interfaceHolderControlAdmitsWithoutTheShadowingImport` (RED at
   HEAD: 0 facts — the vacuity observable) + the four fixture flips
   (the main cells must STAY green, now non-vacuously).

### (b2) upstream audit

The ghost guard's inputs, producer by producer: raw occurrence counts
(TextLayer09 `annotationOccurrences` + `annotationType` — simple-name
semantics unchanged, the widening only adds qualified same-simple
occurrences the matcher already yields); member identity (the
`INJECT_FIELD` regex and TextLayer13's method regex over the
literal-masked view — escape-formed comment text is plain text to
both, the ghost-declaration premise; owner via `typeContaining`); the
parsed view (`JavacSourceSymbolIndex` Extractor — kinds enumerated
above, canonical annotation names rendered per member). Probed: the
field extractor retains escape-comment declarations (the masker's
comment blindness — the class this PR documents); the method
extractor's barrier (round-18) re-cited.

### (d) stale-prose audit (the claims the diff makes or breaks)

- `EscapeMemberCorrespondence`: `uniqueMemberNamed`'s javadoc ("a
  same-named field-and-method pair is an ambiguity") — now
  kind-partitioned, the pair is NOT an ambiguity (each site reads its
  own kind); `parsedAnnotationBacksOccurrence`'s "exactly-one mirror
  method member" — now owner+kind anchored; the memo-key javadocs
  gain the kind; `decodedMemberAnnotationNames`' "MATCHING KEY: NAME
  ONLY" gains the owner scope.
- `RepositoryEscapeResolution.queryOccurrenceUnbacked`: "The count
  includes QUALIFIED canonical spellings" → every same-simple-name
  occurrence; the zero-count tighten receipted.
- `MintArbitration`'s MemoKey javadoc already lists memberName — add
  the kind.
- The walker's `qualifiedGhostLane` comment (TL12) — the repository
  lane joins the member-anchored form.

### (e) coverage map (requirement | location | probe | result)

Filled at GREEN with commands/hashes; every row's probe is a cell or
a cited fact. Requirement decomposition per finding, both fields:

**Observed results** (RED at `f891f065`, GREEN at `00058fd3`; the
targeted runs used the pinned JDK 17.0.21.1+2 via
`spike/scripts/bootstrap-maven.sh`, `-Dtest=` filters):

- RED_05 receipts (all failing at HEAD `23b16c80` exactly as the
  findings claim): C-Identity cell 1 fact vs 0 expected
  (`foreignAnnotationNeverBacksAGhostSimpleInjectOccurrence`);
  C-Anchoring-kind 2 facts vs 1
  (`ghostFieldNeverBorrowsASameNamedMethodsBacking` — the ghost FIELD
  borrowed the same-named METHOD's parsed annotation);
  C-Anchoring-owner 1 ghost fact vs 0
  (`ghostFieldNeverBorrowsASiblingOwnersBacking` — the ghost in
  OwnerHosts borrowed RealOwnerBean's live member);
  C-QueryGhost the FALSE ADMISSION minted
  `AbstractStringBasedJpaQuery#execute` where the abstention was
  expected (`foreignQueryAnnotationNeverBacksAGhostCanonicalSpelling`).
- The method-lane twin
  (`ghostMethodNeverBorrowsASiblingOwnersBacking`) is BORN-GREEN —
  the extraction barrier holds the ghost method's block EMPTY
  (contingency (ii) receipted; the cell stays as the barrier's pin
  plus defense-in-depth for the owner anchor).
- C-Vacuity probes, both directions quoted: pre-flip fixtures +
  BOTH fail-closes sabotaged (`holderSuperclassEscapeBlind` →
  false, the interface tail's escape veto → dead) — the two main
  cells STILL PASSED (they pinned nothing; 2/2 green under
  sabotage); post-flip + same sabotage — both FAIL (2/2 red, the
  assertions now ride the fail-closes). The controls
  (`superclassHolderControlAdmits…`,
  `interfaceHolderControlAdmits…`) MINT their 1 fact each — the
  fixtures reach the admit path.
- GREEN run: all 26 round-21 + regression cells green in one
  filtered run (FEPT 16/16, SDLT 10/10); the WBR seam + DCLD +
  WQANT suites green in a second run (148/148).

C-Anchoring: R1 kind threading (field sites ↔ field backing, method
sites ↔ method backing) → EscapeMemberCorrespondence lookup + memo
keys → cells 2 (field/method pair) and the arming cells' field arm;
R2 owner restriction (exact declaring-owner, ambiguity within owner
declines) → same lookup → cell 3; R3 owner-null fail-close → the
lookup's guard → cited fact (the null path is unreachable through
ownerTypeFor today, the CdiProducer receipt); R4 memo keys carry the
kind → the fileScoped key builders → cited fact (key strings carry
the kind segment); R5 "owner filtering alone does not permit
cross-kind matches" → cell 2 (owner SAME, kind differs).
C-Identity: R6 `@other.Inject` never backs a ghost simple occurrence
→ cell 1; R7 the accepted-set/memo-key prescription → the
simple-total invariant + the deviation receipt above (the set is not
an input: the guard is a correspondence check, the binding arms own
set-membership — cited fact); R8 the use case `@other.Inject` +
type-param ghost in a wildcard-importing bean → cell 1 (its exact
shape); R9 sweep — the four count sites widened → cells 1, 5, 6 and
the green regression probes below.
C-QueryGhost: R10 qualified occurrences backed by full canonical
identity (a foreign annotation cannot satisfy the count) → cell 5
(abstention) + cell 6 (admission); R11 the ghost never admits as a
Spring query → cell 5's RED-at-HEAD trace; R12 the member-anchored
walker threading → queryAnnotated's OccurrenceQuery → cells 5/6 +
`ghostBesideRealQueryKeepsTheAbstention` (green, the mixed
discipline); R13 the abstention record on the newly-opened decline
paths → cells 5 + the wildcard-tail mixed shape (the
`ghostBesideReal…` regression probe).
C-Vacuous: R14 literal `@` in the four fixture types → the fixture
flips → the escape-armed premises (the escape still fires via
`\\u0061ux`/`Inj\\u0065ct`); R15 the controls mint → cells 7; R16 the
main cells stay green non-vacuously → the flipped fixtures' 0-fact
assertions + the controls' 1-fact assertions together.
Regression probes (the green cells the widening/threading must not
flip): `ghostBesideRealQueryKeepsTheAbstention`,
`qualifiedCanonicalQueryBesideABareNamesakeStaysAdmitted`,
`qualifiedOnlyQueryAdmitsOnTheEscapeBearingFile`,
`escapedCanonicalBesideForeignBareQueryAdmits`,
`unprovablyDeclinedQueryKeepsTheAbstention`,
`benignEscapeWildcardInjectAdmitsUnderTheMirror`,
`benignEscapeWildcardProducerAdmitsUnderTheMirror`,
`localClassNamedInjectNeverShadowsTheFieldAdmit`,
`literalDollarTopLevelNameNeverShadowsTheWildcardAdmit`,
`crossMemberGhostNeverBorrowsASiblingsParsedAnnotation`,
`ghostBesideRealQualifiedProducesDeclinesTheWholeArm`,
`escapeFormedCommentGhostDoesNotReceiveProvenCanonical`,
`memberAnchoredGhostNeverBorrowsASiblingsParsedAnnotation`,
`classHeaderGhost*`/`classHeaderLive*`,
`escapedStaticImportResolvesAtTheSeam`, the SDLT twins 3-5, the
decline-retention cells (errors-lane, flow-skip, maxerrs) — ALL GREEN
in the two filtered runs above and the full-suite gate run.

### Line economy

Signature threading + widened counts + record hooks ≈ 120 net src
lines (EXTEND, no new classes — the budget's default lane); test
cells + fixture flips ≈ 300 lines, every one prescribed by a finding
or its control.

### The adversarial plan-review folds (one round, no actionable items left)

The fresh-context review confirmed all four RCAs live at HEAD, traced
the deviation argument correct ("the literal per-spelling split
provably flips `ghostBesideRealQueryKeepsTheAbstention`; the
simple-total invariant is the only one of the three mechanisms that
keeps it green"), and returned three amendments, folded:

1. **The qualified-lane sweep gains `AnnotationSurfaceWildcard:156`**
   (the value-arm's qualified ghost guard) — the third external
   `parsedQualifiedAnnotationBacksOccurrenceMemoized` caller; it
   passes owner today and takes `method == null ? null : "method"`
   for the kind (header rows keep the owner-anchored lane).
2. **The anchor's null semantics are pinned**: `memberName == null`
   keeps the OWNER-ANCHORED type-level lane (kind N/A — the
   FEPT:19155 seam call's shape); `memberName != null` REQUIRES
   owner and kind, failing closed on either null (the R3 receipt;
   the reviewer's ownerTypeFor-cannot-yield-null citation stands).
   The kind strings are the mirror's own (`memberKind()`:
   "method", "field", "constructor", "enum_constant") — an
   enum-constant namesake never backs a field site (exact match,
   receipted).
3. **The raw-side simple-name derivation is named**:
   `EscapeDecodedNamesakes.canonicalSimpleNameOf(annotationType(
   occurrence.source()))` at all four widened count sites — the same
   helper the parsed side rides, so the two derivations cannot
   diverge.
4. Two receipts added to the register below: (a) the
   both-blanked-qualified shape — a ghost qualified spring beside a
   REAL qualified spring blanks BOTH at the newly-threaded walker
   guard (per-name count 2 > parsed 1), retained falls empty, and the
   decoded occurrence arm rescues the LIVE binding through the
   mirror's parsed spring annotation (admit, no record — the record
   arms only on the arm's DECLINE); no fabrication, the ghost never
   mints; (b) the foreign-live-only mixed subclass (a live
   `@other.Query` beside a ghost) abstains conservatively —
   javac-truth would be plain CRUD (the foreign annotation is not
   Spring's), the abstention is the finding's own prescribed
   expectation and decline-direction.

The review also verified: no other ghost-count sites exist
(`FrameworkConditionProfileValues:316` is a blank-arguments gate);
`parsedAnnotationCountOnMember`'s external caller
(RepositoryEscapeResolution:343) gains owner+kind with the internal
one; the constructor lane is registry-only (no ghost-guard consumer
anchors a constructor, and the mirror's "constructor" kind is
fail-closed under a method/field kind filter); F3's fixture-2
expectation is already pinned by
`qualifiedOnlyQueryAdmitsOnTheEscapeBearingFile` (cited as the
control, no new cell).

### Round 21 pre-push topology (the fan-out + synthesis receipts)

Three parallel area reviews (fresh context, narrow charters over the
cumulative diff) + one chained synthesis: (1) the finding-grounded
fresh-eyes pass — all four findings SATISFIED, six new edges traced
(all decline-direction or outcome-equivalent; the zero-count
tighten's decoded-arm claim corrected and the raw-invisible-local
shape PINNED in FIX_27); (2) the full-tree class sweep — 18
findings, 0 REAL (both invariants hold at every consumer site; the
memo keys carry every verdict input; the kind strings exhaustive);
(3) the conformance/prose/hygiene pass — plan conformance complete,
two REAL minors (a mis-cited finding ID; missing escape-armed
premises) FOLDED in FIX_26; (4) the chained synthesis — PUSH-READY,
zero actionable items (the decline-direction residuals receipted:
the three-occurrence over-decline, the qualified-lane exact-match
miss; the null-owner fail-close traced UNREACHABLE through
computeContainingName). The lint-gate folds: the ASW ghost-lane
extracted into `qualifiedOccurrenceBacked` (behavior-identical; the
cognitive-20 finding retired by measurement) and the five WBR rows
re-derived per their convention (FIX_25).

### Round 21 gates (the clean-build receipts at `29245249`)

`make adapter-test` EXIT 0 (mvn clean first — the mid-run-edit race
that failed the first coverage attempt is the register's own
stale-artifact receipt, re-honored): default lane 3184/0, all
executions green. `make adapter-coverage` EXIT 0 (clean build):
"All coverage checks have been met", java25 exit 0, floor exit 0.
`make java-lint` EXIT 0: "java lint gate: PASS (no findings outside
the reviewed baseline)".
