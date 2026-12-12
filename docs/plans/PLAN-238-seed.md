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

CONFIDENCE: 0.82 pre-review (rationale §7).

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
| Member gate family (CR-2 architecturally complete): scanner relaxation, uniform memberGatewayAllows, nested @Path arm with F1 mask in the CORRECT order (mask(strip(...))), QuarkusInjectionPromotions admission (K128), constructor-arm PIN | R7–R14 validated state | K115, K118, K119 (PIN), K121, K124, K128 |
| Mask discipline: TextLayer07 `maskAnnotationArguments` internal C7vu5 chain (stripComments + maskStringLiterals inside the masker; K130-class real fabrication bugs die at the root), parameter-position observer mask + witness-side occurrence mask with the R12 order fixes, promotion-builder argument masks (C7vuz), hasModifier full chain (DAgU8) | ef8399bd root fix + R12/R15 order-correct forms | K120, K126, K126b, K127, K127b, K127c, K127d–g, K130, K131, K132, K135, K136 |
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
  `canonicalAnnotationOccurrences` member-shadow reject + nullable-owner
  param, `memberTypeShadowsImportFor`/K147 containment, the
  `cdiProducerAnnotation` owner/K142 guard, FMS Quarkus-runner owner
  scoping, Quartz scoping additions, qualifier-table changes, and cells
  K133/K142/K143. (z23c10 is a PRE-EXISTING pinned main cell and stays
  green — verify by run.)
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

## 2. Graft mechanics

- Take the reference tree's file state for every in-scope file, then
  surgically revert the out-of-scope hunks (mixed files: TextLayer12,
  FrameworkBeanScanning, FrameworkInjectionScanning, FrameworkMainMethod
  Scanning, QuartzRegistrarSiteScanning, TextLayer13, JavacFramework-
  QualifierTable — each listed with its revert in the RESOLUTION ledger).
- Test cells: port the §1.1 cell list verbatim from the reference tree;
  drop K133/K142/K143/K146/K147 and their fixtures; keep everything else
  byte-identical where main-stop conflicts do not force a renumber
  (there are none: main's top cell is #239's K96; the branch numbering
  K105+ was chosen exactly for that).
- Docs: graft PLAN-238.md/RESOLUTION-238.md verbatim; AGENTS.md +13;
  e2e notes. SHORT receipt comments only.

## 3. TDD sequence (RED first, gates after every item)

| # | Commit | Content |
|---|---|---|
| D0 | docs | graft PLAN-238.md + RESOLUTION-238.md verbatim; this plan |
| 1 | RED_238_S1 → GREEN_238_S1 | Item 1 channel (final form). RED = K105/K106/K106b + K116/K117/K122b + K125 (red by run vs origin/main; K122 lands PIN-style green — verify and record). GREEN = the validated InheritedObserverScanning/FrameworkEntrypointScanning state + mask-chain prerequisite (see step 0 order note) |
| 0 | RED_238_S0 → GREEN_238_S0 | **First**: the TextLayer07 internal C7vu5 chain (the design-in every later mask rides on). RED = K130/K131/K136 (real pre-existing fabrication-direction bugs — landed here by owner direction per #246-F, declared in the PR body); K132 probe cell |
| 2 | RED_238_S2 → GREEN_238_S2 | Item 2: K107; scheduler evidence admission + promotion-builder masks (C7vuz) + DFTIf anonymous skips (K145, K127b/c/d/e) + the six-site doc folds + the observer-side anonymous exclusion (K144) |
| 3 | RED_238_S3 → GREEN_238_S3 | Item 3: K108–K111 + sanctioned K58/K60/K61/K87; three unified gates; K127h |
| 4 | RED_238_S4 → GREEN_238_S4 | Item 4: K112/K112b/K114/K129 (+ K113 PIN); producer + generated gates, qualifiedIdentifierEnd (PMD decomposition as its own REFACTOR if forced) |
| 5 | RED_238_S5 → GREEN_238_S5 | Member gate: K115/K118 (+ mechanics-fixture adaptation in the RED per the #159 amend-RED convention), K119 PIN; uniform memberGatewayAllows + scanner relaxation + nested @Path arm (K121/K124, order-correct) + K128 + anonymousPosition (K134, mv22) |
| 6 | RED_238_S6 → GREEN_238_S6 | Observer mint-side masks with the R12 order fixes: K120/K123/K126/K126b/K127/K127f/K127g; hasModifier chain (K135) |
| 7 | REFACTOR | C7vvP precompute (own commit); DAgVI ordering folds into GREEN_238_S1 |
| 8 | EVIDENCE_238 + RESOLUTION-238-seed | gates, mutation receipts, floor |

Per-item gates: `make adapter-test` zero failures (all three executions),
`make java-lint` zero findings; `make adapter-coverage` at S6/EVIDENCE
(≥0.85). No e2e fixture renamed/removed ⇒ no stale-copy hazard; the
e2e content-only notes need no `rm -rf target/test-classes/e2e`.

### 3.1 Mutation receipts

Grafted PLAN-238 receipts stand as history. The seed RE-RUNS (focused
runs, by-run partitions recorded) the mutations whose targeted code is
carried: mv1/mv2a/mv2b (channel), mv3 (scheduler), mv4/mv5/mv6 (gates),
mv7 (producer), mv8 (generated), mv9/mv10/mv11 (member gate family),
mv12/mv13/mv16/mv17 (masks/tag), mv18/mv19 (order), mv22 (K134),
mv23 (K135), mv24 (internal chain ⇒ {K130,K131,K136}). Excluded with
their families: mv21 (K133), mv25 (K142), and the K146-family.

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

- Hunk surgery on the six mixed files is the main defect surface; the
  plan-review and post-impl sweeps re-diff every graft against the
  reference tree (expected residual: exactly the §1.3 hunks).
- Cells whose red/green status vs origin/main was never directly
  measured (K122 PIN-style, K132 probe) are verified by run at RED
  time; any that cannot redden are recorded, never silently flipped.
- The internal-chain landing (step 0) fixes pre-existing sites; this is
  owner-directed (#246-F decision: land here) and declared up front.

## 6. Plan-review disposition log (filled per round)

- (pending)

## 7. Confidence

**0.82** pre-review. Decomposition: items 2/3/4 (grafted validated
state, bounded surface) ~0.9; item 1 (canonical-key machinery + flag
state, highest interaction surface) ~0.78; mask-chain step 0 (pre-
existing-seam fix by direction, cleaner than per-site chains) ~0.85;
member-gate family (mixed-file surgery) ~0.78; docs/graft mechanics
~0.95. Residual risk is implementation slippage and graft-boundary
misclassification, both addressed by the §4 loops and the residual
re-diff.
