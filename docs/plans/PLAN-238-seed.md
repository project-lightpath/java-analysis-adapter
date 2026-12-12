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

CONFIDENCE: 0.85 after plan-review round 1 (0.82 pre-review; rationale §7).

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
| Mask discipline: TextLayer07 `maskAnnotationArguments` internal C7vu5 chain (stripComments + maskStringLiterals inside the masker; kills the K130 fabrication-direction bug at the root and the K131/K136 lost-fact bugs), parameter-position observer mask + witness-side occurrence mask with the R12 order fixes, promotion-builder argument masks (C7vuz), hasModifier full chain (DAgU8) | ef8399bd root fix + R12/R15 order-correct forms | K120, K126, K126b, K127, K127b (ConsumeEvent + Scheduled TWINS), K127c, K127d–g, K132 (in **ScannerExtractionCacheTest**), K130, K131, K135, K136 |
| Anonymous-'unknown' exclusion design-in (the K144/K145 shapes): promotion-builder anonymous-position skips (DFTIf), blanket entrypoint-scan anonymous guard (K144 F1 fold), member-gate anonymousPosition hoisted decline (DAgU0, declaration-start-normalized probe) | c0ad6dc3 + 902b1aeb + 91981f12 | K134, K144, K145 (mutations mv22 + the mv24-family) |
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
TextLayer12 (definition), TextLayer13, FrameworkBeanScanning,
ArcVetoScanning:72, AutoAddScopeTypesScanning:121 (via its
canonicalMethodAnnotation helper), FrameworkEntrypointScanning:321/:346,
InheritedObserverScanning:188, ConfigurationLayer:40,
RepositoryLayer:134.)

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
| JavacFrameworkQualifierTable | KEEP the javadoc design note only (true on the seed tree; no behavior) |
| InheritedObserverScanning | KEEP ALL item-1 hunks (S1/S6), with the :188 witness-side scan reverting to the 4-arg occurrences call |
| FrameworkEntrypointScanning | KEEP item-1 plumbing/witnessedFor/Gate.BEAN (S1), evidence admission (S2), K144 blanket anonymous guard (S1), parameter-position mask chain (S6); REVERT the owner args at :321/:346 |
| AutoAddScopeTypesScanning | KEEP ALL (R3 javadocs, canonicalMethodAnnotation helper minus the owner param, promotion-builder masks, DFTif anonymous skips; S2) |
| BoundedFrameworkModel | KEEP ALL (member gate + promotions + anonymous probe; S5) |
| ArcVetoScanning | KEEP the mask-chain javadoc sentence (S0, reworded seed-neutral); REVERT the :72 owner-arg call |
| FrameworkLayer00 | KEEP ALL (proxyTargets unified predicate, generatedMethods anonymous gate) |
| FrameworkEntrypointFactsTest | CARRY K105–K132 (incl. K124b, K127b twins, K127c–h), K134/K135/K136/K144/K145 + sanctioned edits (K58/K60/K61/K87, the three assertion-message/javadoc micro-edits from the renumber). DROP K133/K142/K143/K146/K147 and their fixtures |
| JavaAnalysisAdapterTest | KEEP the +17 mechanics-fixture adaptation |
| ObserverSignatureKeyFlagStateTest (new) | KEEP (K122/K122b) |
| QuarkusGeneratedGateTest (new) | KEEP (K114, untagged default lane) |
| ScannerExtractionCacheTest | KEEP the +44 (K132 mask-chain idempotence/1:1-length probe cell) |

Docs: graft PLAN-238.md/RESOLUTION-238.md verbatim; AGENTS.md +13;
e2e notes. SHORT receipt comments only; reference comments citing
"#242 round N" are reworded to cite the cell/issue, never a closed
PR's round numbers.

## 3. TDD sequence (RED first, gates after every item)

Every step's GREEN grafts EXACTLY the ledger hunks named for that
step — never a whole file (plan-review round 1, finding 2: whole-file
grafting at one step would land later steps' cells green, breaking
red-first for their RED commits).

| # | Commit | Hunks grafted (per the §2 ledger) | Cells |
|---|---|---|---|
| D0 | docs | graft PLAN-238.md + RESOLUTION-238.md verbatim; this plan; AGENTS +13 | — |
| 0 | RED_238_S0 → GREEN_238_S0 | **FIRST.** TextLayer07 internal C7vu5 chain + the ArcVeto javadoc sentence | K130 (fabrication-direction), K131/K136 (lost-fact), K132 (probe; ScannerExtractionCacheTest) |
| 1 | RED_238_S1 → GREEN_238_S1 | The ITEM-1 SUBSET of the validated state: InheritedObserverScanning per-key map + flag-aware canonical key (\u0001 tag) + C7vvH pre-filter + DAgVI ordering (C7vvP follows as REFACTOR); FrameworkEntrypointScanning witnessedFor/Gate.BEAN wiring (4-arg occurrences call) + K144 blanket anonymous guard | K105/K106/K106b, K116/K117/K122b, K144; K125; K122 lands PIN-style (verify-green by run, never a silent flip; ObserverSignatureKeyFlagStateTest lands here) |
| 2 | RED_238_S2 → GREEN_238_S2 | FES evidence admission; AutoAddScopeTypesScanning javadocs + helper (no owner param) + promotion-builder masks + DFTif anonymous skips; the six-site doc folds + the two e2e notes | K107, K127b (BOTH twins), K127c, K127d, K127e, K145 |
| 3 | RED_238_S3 → GREEN_238_S3 | FrameworkBeanScanning addTypeCandidate predicate; FrameworkLayer00 proxyTargets predicate; FrameworkInjectionScanning componentOrPath unified + K127h masked @Path | K108–K111, K109b, K109c; sanctioned K58/K60/K61/K87 |
| 4 | RED_238_S4 → GREEN_238_S4 | FrameworkBeanScanning producer anonymous gate; FrameworkLayer00 generatedMethods gate; TextLayer08 type-use fix (PMD decomposition as its own REFACTOR if forced) | K112, K112b, K114, K129; K113 lands PIN (item 5) |
| 5 | RED_238_S5 → GREEN_238_S5 | FrameworkInjectionScanning scanner relaxation; BoundedFrameworkModel promotions/member-gate wiring; memberGatewayAllows whole (incl. K128 admission, K134 anonymousPosition, nested @Path arm — correct mask order) | K115, K118, K119 (PIN), K121, K124, K124b, K128, K134 (+ mechanics-fixture adaptation in the RED, the #159 amend-RED convention) |
| 6 | RED_238_S6 → GREEN_238_S6 | FES parameter-position mask chain (mask(strip(...)), correct order); InheritedObserverScanning witness-side chain (4-arg call); TextLayer12 hasModifier chain | K120, K123, K126, K126b, K127, K127f, K127g, K135 |
| 7 | REFACTOR | C7vvP declaredSignatureKeys precompute (own commit, FOS-verified under the S1 cells) | — |
| 8 | EVIDENCE_238 + RESOLUTION-238-seed | gates, mutation receipts, floor | — |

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
(K124 mask / \u0001 tag), mv18/mv19 (order), mv20 (K128 admission),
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
  reference tree — expected residual: exactly the §2 REVERT hunks).
- Cells whose red/green status vs origin/main was never directly
  measured (K122 PIN-style, K132 probe) are verified by run at RED
  time; any that cannot redden are recorded, never silently flipped.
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

## 7. Confidence

**0.85** after plan-review round 1 (pre-review 0.82). Decomposition:
items 2/3/4 (grafted validated state, bounded surface) ~0.9; item 1
(canonical-key machinery + flag state, highest interaction surface)
~0.8; mask-chain step 0 (pre-existing-seam fix by owner direction,
cleaner than per-site chains) ~0.85; member-gate family (rename:
per-hunk ledger surgery, now fully specified) ~0.83; docs/graft
mechanics ~0.95. Residual risk implementation slippage and
graft-boundary misclassification, both addressed by the §4 loops and
the re-diff residual check.
