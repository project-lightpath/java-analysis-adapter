# PLAN-238-seed — Fresh-seed rebuild of issue #238's eight dispositions

Issue: project-lightpath/java-analysis-adapter#238. Branch
`issue-238-seed-dispositions` from `origin/main` (1b338df3). This is the
deliberate restart of PR #242 (closed 2026-12-11 after its review loop
ballooned; closing notes + #246 carry the boundary). The validated
implementations are GRAFTED from branch `issue-242-reference-material`
(tip c0ad6dc3, which contains origin/main 1b338df3 in full — verified by
merge-base), NOT re-derived. The old `docs/plans/PLAN-238.md` (65-commit
archaeology, 18 review rounds) and `docs/resolutions/RESOLUTION-238.md`
are grafted VERBATIM as the receipt record; THIS file is the seed's own
plan and owns the graft boundary.

CONFIDENCE: 0.91 after plan-review round 5 (**PLAN-SOUND**; 0.82 pre-review; rationale §7).

## 0. Preflight (done, first-hand)

- PR #242 closing notes read; #246 (pre-existing-seam track, sib of #243)
  and #243 (four heavy lifts) read. Reference branch = old branch tip
  (91981f12) + the round-17 in-flight batch (c0ad6dc3).
- Real #242 surface vs origin/main (the old local `main` pointer was
  stale at #189 — all diffs taken against origin/main): 17 main files
  (+1013/−166), 5 test files (+3008/−50), 2 e2e resources, AGENTS.md
  (+13), PLAN-238/RESOLUTION-238.
- K-cell census on the reference tree: K105–K136, K144/K145 exist;
  K133/K142/K143/K146/K147 are the excluded families (§1.3); K137–K141
  and K138 never existed (the R16 coverage-trim record, DDbGJ).
- Harness sanity on this branch: `main` tip = 1b338df3; seed tree is
  clean at it.

## 1. Scope

### 1.1 In (graft, with cells and receipts)

| Piece | Source state | Cells |
|---|---|---|
| Item 1 — per-signature witness channel, FINAL form (per-key map, flag-aware canonical signature key with \u0001 domain tag, C7vvH witness pre-filter, DAgVI base-eligibility ordering, C7vvP declaredSignatureKeys precompute, C-p1N child-side name pre-filter) | R9/R10/R13-14 validated state | K105/K106/K106b, K116 (flipped, C-p1k assumption-gated), K117, K122/K122b (ObserverSignatureKeyFlagStateTest), K123 (import-fixed, DAgVR), K125 |
| Item 2 — scheduler evidence admission (R3) + the six-site doc folds | GREEN_238_2 | K107 |
| Item 3 — findBeans-shaped gates at proxyTargets / addTypeCandidate / componentOrPath (constructor arm untouched; K127h file-level @Path mask from day one) | GREEN_238_3 + R14 | K108–K111, K109b, K109c; sanctioned edits K58/K60/K61 (+ K87 javadoc-only) |
| Item 4 — producer + generated anonymous-range gates; qualifiedIdentifierEnd type-use fix (F2-corrected: segmentAfterDot → TextLayer08 skipInlineTypeUseAnnotations) | GREEN_238_4 + R12/R14 | K112, K112b, K114 (QuarkusGeneratedGateTest, untagged), K129, K113 (PIN, item 5) |
| Member gate family (CR-2 architecturally complete): scanner relaxation, uniform memberGatewayAllows, nested @Path arm with F1 mask in the CORRECT order (mask(strip(...))), QuarkusInjectionPromotions admission (K128), constructor-arm PIN | R7–R14 validated state | K115, K118, K119 (PIN), K121, K124, **K124b**, K128 |
| Mask discipline: TextLayer07 `maskAnnotationArguments` internal C7vu5 chain (stripComments + maskStringLiterals inside the masker; kills the K130 fabrication-direction bug at the root and the K131/K136 lost-fact bugs), parameter-position observer mask + witness-side occurrence mask with the R12 order fixes, promotion-builder argument masks (C7vuz), hasModifier full chain (DAgU8) | ef8399bd root fix + R12/R15 order-correct forms | K120, K126, K126b, K127, K127b (ConsumeEvent + Scheduled TWINS), K127c, K127d–h, K132 (in **ScannerExtractionCacheTest**), K130, K131, K135, K136 |
| Anonymous-'unknown' exclusion design-in (the K144/K145 shapes): promotion-builder anonymous-position skips (DFTIf), blanket entrypoint-scan anonymous guard (K144 F1 fold), member-gate anonymousPosition hoisted decline (DAgU0, declaration-start-normalized probe) | c0ad6dc3 + 902b1aeb + 91981f12 | K134, K144, K145 (mutation census: mv22 ⇒ {K134} only; NO old-branch mutation exists for the K144/K145 guards — their receipts are the S1 withhold-probe (K144), the S1 RED (K145), and cell green by run) |
| Mechanics-fixture adaptations (CR-2): three JavaAnalysisAdapterTest cells' nested owners become true @ApplicationScoped candidates | 769cdf09 | same cells, counts unchanged |
| e2e doc-only: observes-unscoped-decline expected-facts.json note + PlainObservers.java javadoc | GREEN_238_2 | no assertion change |
| AGENTS.md: the full-tree pre-push review rule, the fix-the-class mandate, the boundary rule (+13) | R16 codifications | — |
| PLAN-238.md + RESOLUTION-238.md verbatim (receipt record) + this plan | old branch | — |

### 1.2 Design-ins (owner directive — from the FIRST commit, not patches)

1. Anonymous declaration positions (owner string 'unknown') are excluded
   from EVERY evidence channel this PR admits work in: the
   observer-bean-evidence path (K144), the promotion builders (K145),
   the member gate (K134). Cells land with the code (red-first per
   shape; the arms are grafted validated, not re-derived).
2. Every new guard is checked against ALL existing pinned cells before
   landing (the z23c10 lesson): the full lane, not the touched class.
3. Mask sites call `maskAnnotationArguments` and inherit the internal
   C7vu5 chain; NO per-call-site chains are invented. External chains
   already present in the grafted validated state stay (idempotent-
   harmless, K132-proven).
4. Receipt comments are SHORT — one line + issue/cell reference.
5. REFACTOR steps (C7vvP, any PMD-forced decomposition) are their own
   commits under green tests.

### 1.3 Out (receipted with issue links — never fixed here)

- #246-A: the `unknown` sentinel DESIGN root (a colliding representation
  — the arm-guards carried here are the reference scaffolding #246 will
  delete once the root lands).
- #246-B: the member-type-shadows-import family — the
  `canonicalAnnotationOccurrences` member-shadow reject **and its
  nullable-owner SIGNATURE change** (the seed reverts to origin/main's
  `canonicalAnnotationOccurrences(file, block, simpleName, canonical)`
  and `cdiProducerAnnotation(file, block)`; only the reject BODY is
  not enough — the extra parameter is the family's scaffolding and
  must not survive), `memberTypeShadowsImportFor`/K147 containment,
  the `cdiProducerAnnotation` owner/K142 guard (incl. its DDbGR
  wildcard sub-guard), FMS Quarkus-runner owner scoping, Quartz
  scoping additions, and cells K133/K142/K143. (z23c10 is a
  PRE-EXISTING pinned main cell and stays green — verify by run.)
- #246-C: static/final injected-member contract (DFTIp) incl. the static
  METHOD skip and cell K146 (the reference field-half carries a KNOWN
  OPEN DEFECT — must not land).
- #246-D: the base-side correlation-perf member index. The grafted
  C-p1N child-side pre-filter and C7vvH/C7vvP come along only because
  they are part of the validated item-1 state.
- #246-E: the remaining keyword scans (returnType, topLevelKeywordIndex,
  FMS C-STYLE arm — grammatically unreachable, record only).
- #243: the four heavy lifts (C7vu-/C7vvC/C7vvL/C7vvU) and the mint-side
  unknown-sentinel siblings.
- Items 5–8 of #238 stay documented residuals (K113 PIN; K59/K63,
  K68–K70, K81 guards cited).

### 1.4 Boundary (quote verbatim in review replies)

"Findings on pre-existing seams or on review-loop-added code are #246/
#243 scope — reply with the issue link, never fix in-PR."

## 2. Graft mechanics — the per-file, per-hunk KEEP/REVERT ledger

(Plan-review round 1, finding 1: this ledger is the execution
artifact. "KEEP MAIN" files are NOT grafted at all. The #246-B
signature rule: every call site reverts to origin/main's
`canonicalAnnotationOccurrences(file, block, simpleName, canonical)` /
`cdiProducerAnnotation(file, block)` — reference hunks that only
supply the owner argument are reverted, in-scope hunks beside them
keep. Compile closure verified against the full call-site census:
TextLayer12 (definition), TextLayer13, ArcVetoScanning:72,
AutoAddScopeTypesScanning:121 (via its canonicalMethodAnnotation
helper), FrameworkEntrypointScanning:321/:346, InheritedObserver
Scanning:188, ConfigurationLayer:40, RepositoryLayer:134.
[Round-2 finding 7 correction: FrameworkBeanScanning has NO
canonicalAnnotationOccurrences call — its reverted call is the 2-arg
cdiProducerAnnotation at :202.])

| File | Disposition |
|---|---|
| TextLayer07 | KEEP ALL (internal C7vu5 chain + javadoc; S0) |
| TextLayer08 | KEEP ALL (qualifiedIdentifierEnd/segmentAfterDot type-use fix; S4) |
| TextLayer12 | KEEP hasModifier chain hunk only (S6). REVERT: canonicalAnnotationOccurrences signature + member-shadow reject, memberTypeShadowsImportFor, ownerNestedInEnclosing, cdiProducerAnnotation guard block |
| TextLayer13 | KEEP MAIN (both hunks are null-owner signature adaptations only) |
| FrameworkBeanScanning | KEEP addTypeCandidate unified predicate (S3) + producer anonymous gate (S4). REVERT: cdiProducerAnnotation 3-arg call (→ main's 2-arg) |
| FrameworkInjectionScanning | KEEP scanner relaxation, componentOrPath unified + K127h masked @Path, memberGatewayAllows (S3/S5), the componentOrPath/constructor prose. REVERT: BOTH DFTIp hunks (field static/final skip; static-method skip) |
| FrameworkMainMethodScanning | KEEP MAIN (pure #246-B namesake) |
| QuartzRegistrarSiteScanning | KEEP MAIN (pure #246-B containment) |
| SourceMetadataScannerConfigurationLayer | KEEP MAIN (owner-arg call only) |
| SourceMetadataScannerRepositoryLayer | KEEP MAIN (owner-arg call only) |
| JavacFrameworkQualifierTable | KEEP MAIN (post-impl round 1, finding 1: the reference's javadoc design note is #246-B-family PROSE about the member-namesake guard machinery this seed does not carry — DROPPED; the drop is the sixth entry of RESOLUTION-238-seed's named-delta ledger) |
| InheritedObserverScanning | KEEP ALL item-1 hunks (S2/S6), with the :188 witness-side scan reverting to the 4-arg occurrences call |
| FrameworkEntrypointScanning | KEEP evidence admission + K144 blanket anonymous guard + parameter-position mask chain (S1 — the item-2 step; the mask lands WITH its enabler, round-3 finding 1), item-1 plumbing/witnessedFor/Gate.BEAN (S2); the :321/:346 owner args REVERT to the 4-arg call |
| AutoAddScopeTypesScanning | KEEP ALL (R3 javadocs, canonicalMethodAnnotation helper minus the owner param, promotion-builder masks, DFTif anonymous skips; S1) |
| BoundedFrameworkModel | KEEP ALL (member gate + promotions + anonymous probe; S5) |
| ArcVetoScanning | KEEP the mask-chain javadoc sentence (S0, reworded seed-neutral); REVERT the :72 owner-arg call |
| FrameworkLayer00 | KEEP ALL (proxyTargets unified predicate, generatedMethods anonymous gate) |
| FrameworkEntrypointFactsTest | CARRY K105–K131 (incl. K124b, K127b twins, K127c–h), K134/K135/K136/K144/K145 + sanctioned edits (K58/K60/K61/K87, the three assertion-message/javadoc micro-edits from the renumber). DROP K133/K142/K143/K146/K147 and their fixtures |
| JavaAnalysisAdapterTest | KEEP the +17 mechanics-fixture adaptation |
| ObserverSignatureKeyFlagStateTest (new) | KEEP (K122/K122b) |
| QuarkusGeneratedGateTest (new) | KEEP (K114, untagged default lane) |
| ScannerExtractionCacheTest | KEEP the +44 (K132 mask-chain idempotence/1:1-length probe cell) |

Docs: graft PLAN-238.md/RESOLUTION-238.md verbatim; AGENTS.md +13;
e2e notes. SHORT receipt comments only; reference comments citing
"#242 round N" are reworded to cite the cell/issue, never a closed
PR's round numbers. PROSE-AUDIT additions (round-2 finding 5): (a)
the AutoAddScopeTypesScanning canonicalMethodAnnotation javadoc's
claim that the shared seam "carries" the ENCLOSING-SCOPED
member-namesake guard is STRUCK — the seed reverts that guard, so
the seam carries only the C7vu5 mask discipline; (b) the
componentOrPath comment is STAGED: at step 3 it describes only the
unified predicate + masked @Path; the scanner-relaxation and
member-arm sentences land with step 5's hunks; (c) every grafted
comment's factual claims are re-audited against the seed tree at
each GREEN (the AGENTS prose-audit mandate).

## 3. TDD sequence (RED first, gates after every item)

Every step's GREEN grafts EXACTLY the ledger hunks named for that
step — never a whole file (plan-review round 1, finding 2: whole-file
grafting at one step would land later steps' cells green, breaking
red-first for their RED commits).

| # | Commit | Hunks grafted (per the §2 ledger) | Cells |
|---|---|---|---|
| D0 | docs | graft PLAN-238.md + RESOLUTION-238.md verbatim; this plan; AGENTS +13 | — |
| 0 | RED_238_S0 → GREEN_238_S0 | **FIRST.** TextLayer07 internal C7vu5 chain + the ArcVeto javadoc sentence | K130 (fabrication-direction), K131/K136 (lost-fact) — RED by run vs main; K132 (probe/pin, green by construction both sides, ScannerExtractionCacheTest) |
| 1 | RED_238_S1 → GREEN_238_S1 | The ITEM-2 precedented order: item 2 FIRST (the old branch's validated order — GREEN_238_2 2f2290bc landed before GREEN_238_1 b24a3c1b; every item-1 cell was validated against an item-2-armed tree, round-2 finding 1). RED_238_S1: FES evidence admission + the FES parameter-position mask chain (mask(maskStringLiterals(stripComments(...))), correct order — the mask lands WITH its enabler: without it the newly admitted scheduler-promoted classes mint the K120 phantom nested-value observer, an unguarded false-DEFINITE window, round-3 finding 1); AutoAddScopeTypesScanning javadocs + helper (no owner param) + promotion-builder masks + DFTif anonymous skips; six-site doc folds + the two e2e notes | RED by run vs the S0 tree: K107, K145; probe-verified-at-land (mint-direction only — raw MINTS the phantom, so the withhold inside GREEN reddens; round-4 finding 2): K144, K120; PIN green-on-arrival, disclosed (order/literal cells: `annotationOccurrences` already runs the internal strip+literal chain, so the full-withhold state stays green; their partial-state kills are receipted by §3.1 mv18/mv19 in scratch — round-4 finding 2): K126, K127c (moved from S6 with their chain), K127b (BOTH twins), K127d, K127e |
| 2 | RED_238_S2 → GREEN_238_S2 | The ITEM-1 witness machinery in its FINAL reference form (C7vvP precompute + C-p1N name filter + C7vvH pre-filter + DAgVI ordering + flag-aware canonical key with \u0001 tag INCLUDED — no C7vvP-less intermediate ever existed on the reference, round-2 finding 2); FES witnessedFor/Gate.BEAN wiring (4-arg occurrences call); the three item-1-vocabulary micro-edits (the :7418 assertion message + the K73/K94 javadocs — they describe inheritedObserverSignatures/witnessedObserverSignatureKeys and are FALSE prose before this step, round-3 finding 6) | RED by run vs the S1 tree: K105/K106/K106b, K116; PIN green-on-arrival, disclosed: K117, K122, K122b (ObserverSignatureKeyFlagStateTest), K125 (the tag kills the cross-domain collision pre-emptively; verify-green by run, never a silent flip) |
| 3 | RED_238_S3 → GREEN_238_S3 | FrameworkBeanScanning addTypeCandidate predicate; FrameworkLayer00 proxyTargets predicate; FrameworkInjectionScanning componentOrPath unified + K127h masked @Path (the componentOrPath PROSE is staged to describe only what exists at this step — the S5 relaxation/member-arm sentences land at S5, round-2 finding 5) | RED by run: K108–K111, K109b, K109c, **K127h** (raw file-level hasAnnotation admits the @Wrap(@Path) value); sanctioned K58/K60/K61/K87 (amend-RED, the #159 four-flip precedent) |
| 4 | RED_238_S4 → GREEN_238_S4 | FrameworkBeanScanning producer anonymous gate; FrameworkLayer00 generatedMethods gate; TextLayer08 type-use fix (PMD decomposition as its own REFACTOR if forced) | RED by run: K112, K112b, K114, K129; PIN: K113 (item-5 package-info characterization — green by design) |
| 5 | RED_238_S5 → GREEN_238_S5 | FrameworkInjectionScanning scanner relaxation; BoundedFrameworkModel promotions/member-gate wiring; memberGatewayAllows whole (incl. K128 admission, K134 anonymousPosition, nested @Path arm — correct mask order from day one) | [EXECUTION NOTE, post-impl round 2 finding 4: the RED by run was 3 cells — K115/K118/K134; K121/K128 were green-on-arrival at the RED commit (their old-branch reds were intermediate states the seed never builds — their kills are receipted by the mv13/mv20 arm mutations inside GREEN, disclosed in GREEN_238_S5's message); disposed in commit 535fb05d] |
| 6 | RED_238_S6 → GREEN_238_S6 | InheritedObserverScanning witness-side chain (4-arg call); TextLayer12 hasModifier chain | [EXECUTION NOTE, post-impl round 2 finding 4: NO RED commit exists at this step — the witness-side chain landed at S2 in final form and the hasModifier seam was pre-closed by S0's internal chain, so K123/K126b/K127g/K135 are verified PINS (the K123 two-mask probe reddens on the withholds, not the tree); disposed in commit b9e40412] |
| 7 | EVIDENCE_238 + RESOLUTION-238-seed | gates, mutation receipts, floor | — |

(REFACTOR step collapsed: C7vvP/C-p1N land inside GREEN_238_S2 in
final form, round-2 finding 2. Any PMD-forced decomposition stays its
own REFACTOR commit under green tests.)

EXECUTION NOTE (round-2 finding 9): the §3/FES and FIS diffs are
single contiguous hunks that INTERLEAVE steps — the graft is
hand-edited per the ledger, not `git apply`; every step's diff is
re-verified against the reference tree after landing (expected
eventual residual vs reference: exactly the §2 REVERT hunks plus the
FactsTest DROP set (K133/K142/K143/K146/K147) and the receipt-
comment rewordings — all three documented in the §2 table).

Per-item gates: `make adapter-test` zero failures (all three executions),
`make java-lint` zero findings; `make adapter-coverage` at S6/EVIDENCE
(≥0.85). No e2e fixture renamed/removed ⇒ no stale-copy hazard; the
e2e content-only notes need no `rm -rf target/test-classes/e2e`.

### 3.1 Mutation receipts

Grafted PLAN-238 receipts stand as history. The seed RE-RUNS (focused
runs, by-run partitions recorded) EVERY mutation whose targeted code is
carried — the completeness rule is the section's own: mv1/mv2a/mv2b
(channel), mv3 (scheduler), mv4/mv5/mv6 (gates), mv7 (producer),
mv8 (generated), mv9/mv10/mv11 (member gate family), mv12/mv13
(masks), mv14 (canonical arm ⇒ {K116, K122b}), mv15 (K122
finally-restore dropped — the isolated-class leak check; receipt the
run in ObserverSignatureKeyFlagStateTest precisely), mv16/mv17
(K124 mask / \u0001 tag), mv18/mv19 (order; SUBSUMED — see the
RESOLUTION's account: the external-chain swaps are idempotent-harmless
under the internal chain and were verified NOT to redden; the
family's literal/comment kill is mv24's, receipted at S0),
mv20 (K128 admission),
mv22 (K134), mv23 (K135), mv24 (internal chain ⇒
{K130, K131, K136}). Excluded with their families: mv21 (K133),
mv25 (K142), and the K146-family.

## 4. Review protocol

Adversarial READ-ONLY plan-review subagents (model
enmaas-anthropic/rits/zai-org/glm-5-3#high per owner direction),
Engram-grounded, CodeRabbit severity style; findings dispositioned in
§6; loop with fresh subagents until a round finds nothing new and
addressable. Post-implementation: same, full-tree sweep per AGENTS
(verify the round's fixes, re-hunt the bug class codebase-wide, audit
every prose claim the diff's comments make, probe fixtures for
pins-nothing defects). Then one PR (scope block in the body, see task
directive), `@coderabbitai full review`, pipeline watched; pre-existing
seam findings receipted with the §1.4 sentence + issue link; findings
inside the seed diff get the full process. No merge without the owner.

## 5. Risks

- Hunk-execution risk is retired by the §2 per-file/per-hunk ledger
  (plan-review round 1 verified the exclusion set factually; the seed's
  plan-review and post-impl sweeps re-diff every graft against the
  reference tree — expected residual: exactly the §2 REVERT hunks
  plus the FactsTest DROP set and the receipt-comment rewordings).
- Cells whose red/green status was never directly measured against the
  SEED's intermediate trees are verified by run at their RED time:
  every cell expected RED is run-red before its GREEN lands (the old
  receipts were taken against the OLD branch's intermediates, not
  this sequence's); the enumerated PIN cells (K113, K117, K119,
  K122/K122b (ObserverSignatureKeyFlagStateTest), K125, K132, the
  K127b twins, K126, K127c, K127d, K127e, K123, K126b, K127, K127f,
  K124, K124b, K127g) and the withhold-probe group (K144, K120 at S1
  — mint-direction only) are verified by run and disclosed in their
  commit messages — never flipped silently, and never reddened by
  planting a broken chain in the tree (round-4 finding 2: a FULL
  withhold leaves order/literal cells green because
  `annotationOccurrences` already runs the internal strip+literal
  chain; their partial-chain kills are receipted by the §3.1 mv18/
  mv19 scratch re-runs — the only place partial states legitimately
  exist).
- The internal-chain landing (step 0) fixes pre-existing sites; this is
  owner-directed (#246-F decision: land here) and declared up front.

## 6. Plan-review disposition log (filled per round)

- **Round 1** (fresh subagent, READ-ONLY, Engram/gh-grounded, full
  factual verification of the graft boundary): verdict NEEDS-WORK —
  1 CRITICAL, 3 MAJOR, 3 MINOR, 3 NIT; all ten folded. F1 (CRITICAL:
  the §2 mixed-file list omitted the #246-B ripple closure — 8
  call-site files + the definition; pure-out files never excluded) ⇒
  §2 replaced with the per-file/per-hunk KEEP/REVERT ledger and the
  explicit signature-reversion rule. F2 (MAJOR: whole-file grafts at
  one step would land later steps' cells green) ⇒ every GREEN names
  its ledger hunks. F3 (MAJOR: mv14/mv15/mv20 omitted) ⇒ §3.1
  completeness rule enforced, all three added. F4 (MAJOR: K124b
  orphaned) ⇒ carried in §1.1/S5 (the nested-@Path order-twin proof
  cell). F5/F6/F7 (MINOR: K127b twins, K132's host file, mixed-file
  count) ⇒ §1.1/§2 corrected. F8 (NIT: qualifier-table javadoc is
  true and guard-free) ⇒ KEPT. F9/F10 (NITs) ⇒ row order, wording.
  Reviewer-verified with no findings: merge-base, diff sizes, K96
  renumber headroom, K137–K141 nonexistence, K143 exclusion
  consistency (the DDbGR wildcard guard lives wholly inside the
  excluded cdiProducerAnnotation block — no half state), z23c10
  provenance, e2e note-only status, S0 order-cleanliness, and "no
  GREEN depends on an excluded hunk".

- **Round 2** (fresh subagent, READ-ONLY, full factual re-verification
  of round-1 folds plus cumulative-tree red-first analysis): verdict
  NEEDS-WORK — 1 CRITICAL, 3 MAJOR, 3 MINOR, 2 NIT; all nine folded.
  F1 (CRITICAL: K144's control assertion needs item 2's evidence
  admission; the old branch grafted item 2 BEFORE item 1) ⇒ S1/S2
  swapped to the old validated order; K144 + its guard moved to S1
  (item-2 step) as probe-verified-at-land. F2 (MAJOR: a C7vvP-less
  item-1 intermediate never existed; C-p1N unassigned to any step) ⇒
  item-1 machinery grafted in FINAL reference form at S2; REFACTOR
  step collapsed. F3 (MAJOR: ~10 mask-family cells are green-on-
  arrival pins, misclassified RED; K127c's variable behavior belongs
  to S6's chain) ⇒ reclassified and enumerated (§3/§5), K127c moved
  to S6, broken intermediates explicitly banned. F4 (K127h unowned in
  §3) ⇒ added to S3 (genuinely red there). F5 (grafted javadoc claims
  #246-B machinery the seed reverts; componentOrPath prose describes
  unbuilt S5 state at S3) ⇒ §2 prose-audit additions (a)/(b)/(c).
  F6 (§5 residual sentence + mechanics GREEN→RED re-placement) ⇒
  §5 rewritten; re-placement disclosed in the S5 commit-message
  spec. F7 (census label) ⇒ corrected. F9 (interleaved single
  hunks) ⇒ §3 execution note (hand-edit, re-diff each step).
  Round-2 verified clean, first-hand: full hunk accounting of all
  17+4 files, no KEEP depends on a REVERT, K109c/K111 red-then-green
  through S5, S5 hunk coherence (no fabrication window in any
  S1–S5 intermediate — every intermediate delta is abstention-
  direction), excluded fixtures unshared (K133/K142/K143/K146/K147),
  mv1–mv25 receipt census complete for carried code, and the genuine
  RED placements now in §3 (K116/K123/K120/K135/K121/K128/K145/
  K107/K115/K118/K134/K127h all verified reddenable at their steps).
  [ROUND-3 CORRECTION: the "no fabrication window in any S1-S5
  intermediate" sentence above is FALSE — round 3 found the K120
  phantom mint window between the S1 admission and the then-S6
  parameter mask; see the round-3 entry. The rest of the clean list
  stands.][PR-#248 CORRECTION, PLAN-248-review A2: the S5 clause of
  the remainder is ALSO falsified — the relaxation opened a net-new
  fabrication window vs merge-base through the reverted-seam raw
  checks (the @Carrier(@Inject) / @Carrier(@ApplicationScoped)
  windows, empirically probed at PR #248 CodeRabbit threads T3/T4);
  knowingly shipped with #246 adoption as the closure path. Full
  receipts: RESOLUTION-238-seed, "PR #248 CodeRabbit round 1
  dispositions".]

- **Round 3** (fresh subagent, READ-ONLY, convergence round on the
  amended plan): verdict NEEDS-WORK — 1 MAJOR, 3 MINOR, 1 NIT; all
  five folded. F1 (MAJOR: the S1 item-2 admission opens the K120
  phantom mint window — a scheduler-promoted class's nested
  @Carrier(@Observes) value mints a false-DEFINITE message_listener
  from S1 until the then-S6 parameter mask; the plan's §6 round-2
  "no fabrication window" claim was FALSE, and the underlying
  ConsumeEvent half is pre-existing/#246 scope while the
  seed-introduced population extension is in-seed sequencing) ⇒ the
  FES parameter-position mask chain moved to S1 (lands WITH its
  enabler, mirroring K144); K120 reclassified probe-verified-at-land;
  K126/K127c moved with it; K127/K127f moved to S5 with their
  nested-arm hunk; §6 round-2 entry annotated, §3.1 receipts
  re-pointed. F2 (the round-2 fold left round-1's duplicated tail in
  §6) ⇒ deleted. F3 (§2 AutoAdd step tag stale post-swap) ⇒ S1.
  F4 (§5 PIN enumeration missed K117) ⇒ rewritten, probe group
  separated. F5 (K127h missing from §1.1) ⇒ K127d–h. F6 (the three
  item-1 micro-edits unassigned) ⇒ S2 row (they are FALSE prose
  before the item-1 methods exist). Verified clean, first-hand: the
  K144 probe recipe executable with S0-tree-only dependencies;
  InheritedObserverScanning/FES item-1 machinery has ZERO namesake
  references beyond the ledger-reverted calls; the sanctioned-edit
  accounting arithmetic closes exactly (3 micro-edits + K87 + K58/
  K60/K61, no unaccounted modified pre-existing FactsTest cell; the
  +17 mechanics cells are fixture-only); both e2e diffs content-only
  with issue/cell vocabulary.

- **Round 4** (fresh subagent, READ-ONLY, final pre-implementation
  audit): verdict NEEDS-WORK — 2 MAJOR, 1 MINOR; all three folded.
  F1+F2 (same root: the round-3 withhold-probe reclassification
  assumed same-chain ⇒ same withheld-probe behavior, but
  `annotationOccurrences` already runs the internal strip+literal
  chain, so a FULL withhold leaves order/literal cells green — only
  MINT-direction cells redden) ⇒ K123 moved to S6 PIN (its mint-side
  half landed at S1; both-masks-absent red receipted by a pre-S1
  scratch probe in the commit message), K126/K127c → S1 PINs, K127/
  K127f → S5 PINs; their partial-state kills receipted by §3.1
  mv18/mv19 scratch re-runs only; the withhold-probe group is now
  exactly {K144, K120}; S6 retains red-first via K135 (main's
  hasModifier IS the partial state). F3 (§1.1 parenthetical cited
  nonexistent K144/K145 mutations) ⇒ corrected to mv22 ⇒ {K134} plus
  the actual receipts. Verified clean, first-hand: S1 hunk
  separability (the three S1 hunks reference only main statics —
  zero item-1-shaped dependencies, the interleaving is comment-
  narrative only); IOS :188 witness-side hunk self-contained;
  K135/S6-after-S5 confirmed; machine census of all cell IDs and
  mutations (§1.1 == union of §3 rows, one owner each, zero excluded
  leakage) PASS; the independent e2e census — no scenario reddens at
  S1's gate (the only @Scheduled+@Observes fixture classes are the
  TokenBoundary twins, already @ApplicationScoped-emitting; the
  observes-unscoped-decline fixture has no @Scheduled; Spring
  message_listener scenarios ride Set.of() evidence); AGENTS process
  conformance no drift.

- **Round 5** (fresh subagent, READ-ONLY, convergence certification):
  verdict **PLAN-SOUND** — 2 NITs, both mechanical, both folded:
  N1 (§2 FactsTest CARRY range read K105–K132; K132's sole home is
  ScannerExtractionCacheTest) ⇒ K105–K131. N2 (the "expected
  residual vs reference" phrase omitted the FactsTest DROP set and
  the receipt-comment rewordings) ⇒ extended at both sites. Verified
  clean, first-hand: all round-4 folds landed; machine census §1.1 ==
  §3 == §5 (46 carried IDs, one owner each); 27-file census closes;
  the FactsTest physical-graft questions SETTLED (per-step cell
  graft, per-cell excision of the DROP blocks, headers under the
  rewording rule, no shared fixtures, no dangling comments);
  normative behavioral pass — executed plan ≡ reference modulo
  exactly the #246-B/owner-arg/DFTIp absence, DROP set, rewordings;
  gates/mutations/protocol executable as written.


## 6b. Post-implementation review log (owner-directed loops)

- **Round 1** (fresh subagent, READ-ONLY, full-tree sweep,
  Engram-grounded): verdict NEEDS-WORK — zero BEHAVIORAL defects in
  the grafted code (the graft-residual audit, pinned-cell census,
  factOwner/cdiBean/'unknown'/mask-family re-hunts, prose audit,
  pins-nothing fixture probes, DROP/KEEP census, and the fabrication
  hunt ALL passed first-hand); 1 MAJOR + 2 MINOR + 2 NIT, all
  docs/comments. F1 (the JavacFrameworkQualifierTable "KEEP the
  javadoc note" ledger line was never executed — seed ≡ main there,
  an UNLISTED residual breaking the closability invariant) ⇒ the
  note dispositioned DROPPED instead (it is #246-B-family prose
  about guard machinery the seed does not carry), the §2 ledger
  amended + RESOLUTION named-delta entry 6. F2 (12 closed-PR
  round-number references survived in grafted cell
  javadocs/messages) ⇒ reworded. F3 (the flag-state class's javadocs
  mechanically mangled by the bulk reword) ⇒ rewritten with the
  original meaning. F4/F5 (javadoc-opener indent, K130 message
  shortening, the FBS comment relocation) ⇒ normalized + ledgered
  (entry 7). Fold: comments/docs only, zero assertion changes;
  focused re-run 366/366 by run.

- **Round 2** (fresh subagent, READ-ONLY, full-tree sweep):
  verdict NEEDS-WORK — zero behavioral defects (second consecutive
  round); all round-1 folds verified landed, every behavioral re-hunt
  PASS. F1 (MAJOR: the round-1 reword left the wrapped continuation
  of each replaced citation line orphaned — ~27 sites, several
  DELETING the clause that states what a cell proves) ⇒ every
  affected comment/javadoc block RESTORED from the reference via a
  curated phrase map and per-cell splice (IOS regenerated from the
  reference + the :188 revert; FactsTest javadocs spliced from the
  reference; QGGT header restored). F2 (7 closed-PR identifiers
  survived the F2 census) ⇒ reworded; zero '#242'/round-number
  tokens remain in grafted content (pre-existing main cells' own
  provenance text is out of scope by the graft rule). F3 (three
  fold-introduced "the the") ⇒ fixed. F4 (the S5 3-of-5 RED and the
  S6 no-RED deviations were disclosed only in commit messages) ⇒
  EXECUTION NOTE annotations added to §3 rows 5-6; §3.1's mv18/mv19
  kill-receipt wording aligned with the RESOLUTION's subsumption
  account. F5 (the EVIDENCE commit's "Splenetic probe" typo) ⇒ a
  mangled word, materially unambiguous; noted here, commit messages
  are immutable history. All fold changes comments/docs only.

- **Round 3** (fresh subagent, READ-ONLY, full-tree sweep):
  verdict NEEDS-WORK — zero behavioral defects (third consecutive
  round); the IOS production audit confirmed the regeneration equals
  reference-minus-the-:188-owner-arg exactly. F1-F5+F7+F8 (residual
  hand-splice artifacts: one dangling '14, C-p0f' fragment, one
  double-article, one unbalanced K124 paren, five citation tokens
  dropped vs their kept twins, the observerSignatureKey caveat
  rewritten-not-restored, two awkward splices, one ambiguous
  post-impl citation) ⇒ ALL sites repaired from the reference with
  a UNIFORM '#238 record round N, <token>' citation vocabulary
  (the round's own mandate: token-level, not hand-spliced); the
  observerSignatureKey NON-compiling-file caveat RESTORED verbatim
  (seed-vocabulary citations only). F6 (the round-2 F2 claim was
  overbroad) ⇒ wording corrected above. Fold is comments/docs only.
  REFACTOR (owner direction, pre-push): the 44 grafted cells
  reorganized from step-order into FAMILY order with the
  house-convention section banners (a pure permutation — the cell
  set is provably identical; behavior-identical under the green
  suite).

- **Round 4** (fresh subagent, READ-ONLY, convergence certification):
  verdict NEEDS-WORK — zero behavioral defects (fourth consecutive
  round); the REFACTOR's purity PROVEN (per-cell byte-identical, code
  line multiset identical), the gate receipts independently recounted
  (385 arithmetic, e2e 86), and the graft-boundary hunt PASS. The
  blocker: the round-3 fold's own claims overstated — its
  vocabulary-conversion machinery reproduced the mangle class at
  seven sites (one raw U+0001 control byte introduced at IOS:408,
  K124's paren still unbalanced, doubled C7vuz/C7vu5, duplicated
  C6BFi/plan-review-gap phrases, a spurious word, one invented
  non-resolving QGGT citation, one truth-inverting message reword)
  plus three NIT asymmetries. ALL TWELVE folded in one purely
  mechanical restore-from-reference fold (code-line multiset
  verified untouched on both FactsTest and IOS — no gate re-run
  required per the round's own proof; a compile/focused pass run as
  insurance). This entry corrects the round-3 entry's overstatements
  on the record: "closed at EVERY site" and "UNIFORM vocabulary"
  were true of neither at commit time.

- **Round 5** (fresh subagent, FINAL convergence certification):
  verdict REFUTED — 11 of the 12 round-4 items landed exact and true,
  but the K126 message reword (item 9) NEVER landed (the round-4
  fold's replace target missed the wrapped string), making the
  round-4 commit message and §6b entry ("ALL TWELVE folded")
  overstatements — the exact class round 4 flagged in round 3. Folded
  NOW in the follow-up commit: the one-token 'makes' -> 'fixes' fix;
  K116's citation gains its 'round 14' (NIT-1); the banner-indent
  item ADJUDICATED (NIT-2): the first banner line WAS normalized in
  the round-4 fold, but the sweep exposed the class's full size —
  ALL 44 grafted javadoc openers sat flush-left (the graft's import
  pipeline dropped the 2-space indent); all 45 openers re-indented to
  the house 2-space form in the same fold. Round 5's own machine
  sweep otherwise certified the surface clean (zero control bytes,
  zero placeholders/doubled tokens/unbalanced fragments, every
  citation resolving, no new fold artifacts, code-line multiset held
  — the full-lane/lint/coverage receipts remain valid). One more
  fresh verification round follows this fold per the fix-the-class
  discipline that rounds 2-5 each burned.

- **Round 6** (fresh subagent, the post-follow-up verification):
  all THREE round-5 prescriptions landed byte-exact (the K126
  'fixes' token, K116's 'round 14', and the opener re-indent —
  count 45, but ONE line too many: the pre-existing class-javadoc
  opener at FactsTest:20, flush-left since origin/main and in the
  reference, was improperly normalized; it is now the only indented
  top-level class-javadoc opener in the tree). Also adjudicated
  false: round 5's note that the banner indent had landed in the
  ROUND-4 fold (it had not — a second unlanded round-4 item).
  Fold at the follow-up commit: line 20 reverted to flush-left,
  this entry corrects both prose claims, and the round-6 verdict's
  residual is closed. Everything else certified clean by the
  round-6 machine sweep (zero control bytes, deliberate unbalanced
  samples adjudicated, all citations resolving, receipts valid).

## 7. Confidence

**0.91 after plan-review round 5 — PLAN-SOUND, loop closed**
(0.82 pre-review, R1 0.85, R2 0.87, R3 0.89, R4 0.90). Decomposition: items 2/3/4 ~0.93; item 1 (final-form
graft, old-branch-precedented ordering) ~0.87; mask-chain step 0
~0.88; member-gate family ~0.86; docs/graft mechanics ~0.95.
Residual risk: implementation slippage in the interleaved-hunk hand
edits — addressed by the per-step re-diff residual check and the §4
post-implementation loops.
