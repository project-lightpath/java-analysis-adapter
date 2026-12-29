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

**The round-20 fixes** (each enforced at its invariant's decision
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
