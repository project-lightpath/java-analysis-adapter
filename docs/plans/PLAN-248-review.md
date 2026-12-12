# PLAN-248-review — PR #248 CodeRabbit round 1: triage and dispositions

PR #248 (branch `issue-238-seed-dispositions`, HEAD c97c1aa3). CodeRabbit
opened 7 unresolved threads (2 Major, 5 Minor). Every claim was verified
first-hand against the code before triage. The boundary rule governs:
"Findings on pre-existing seams or on review-loop-added code are #246/
#243 scope — reply with the issue link, never fix in-PR."

CONFIDENCE: 0.93 post-round-2 (empirical HEAD-vs-merge-base probes run and folded; substance verified by two fresh reviewers; residual risk = receipt-accuracy, now text-fixed) (one in-diff comment fix + six receipts;
risk is receipt-accuracy, addressed by the verification log below).

## 1. Triage (all seven threads, each verified in code)

| # | Thread | Severity | Verified fact | Verdict |
|---|---|---|---|---|
| T1 | Scheduler-promoted types bypass the member-shadow check (comment on PLAN-seed:121) | Minor | `canonicalMethodAnnotation` uses the 4-arg `canonicalAnnotationOccurrences` deliberately minus the owner/member-shadow guard — the #246-B revert ripple (PLAN-seed §2 ledger). CR itself concedes the comment's "reverts a check" premise is wrong (no such check exists in the seed or at merge-base). The namesake shape requires a SINGLE-TYPE import (`import io.quarkus.scheduler.Scheduled;` + a member `@interface Scheduled` — the DAgUv/K133 fixture): `canonicalImport` comes from `importedTypes`, which consults explicit single-type imports only (TextLayer06:59-72), so the member namesake shadows it (JLS 6.4.1) and the promotion fires on the WRONG annotation. With an ON-DEMAND import the same namesake yields canonicalImport=false — declined, abstention-direction, safe. The false-DEFINITE window is single-type-import-shaped only. | RECEIPT → #246-B (cells K133+ excluded by ledger; the reference implementation exists on issue-242-reference-material) |
| T2 | Skip static/final `@Inject` fields (comment on PLAN-seed:124) | Major | `fieldInjectionPoints` (:251-285) has NO modifier check by construction (both DFTIp hunks reverted per the ledger); merge-base ALREADY emitted static-field facts for every gate-passing top-level bean (raw `cdiBean` gate) — the seed widened the fixture space via the relaxation, the hole predates it. The reference's field-half carries a KNOWN OPEN DEFECT (INJECT_FIELD group(1) captures modifiers). | RECEIPT → #246-C (the static/final contract work, incl. the reference's field-half defect fix, lives there) |
| T3 | `@Carrier(@Inject)` annotation value read as an injection marker (FIS:43) | Minor | `INJECT_FIELD` runs over `file.structuralSource()` and `hasInjectionAnnotation` is a RAW name match (TextLayer13:153-157) — no canonical check, no argument mask. MERGE-BASE fabricates the same shape in any gate-passing file; the relaxation widened the fixture space (gate-failing files with candidate nested owners). Never touched in #242's 18 rounds. | PROBE: HEAD mints `Outer3$Nested#bogus` on the relaxation window; merge-base mints nothing there (and mints the same shape in gate-passing files — pre-existing hole, net-new fixture space). RECEIPT → #246 (injection-scan seam, the #246-E "audit rather than sweep" family — K120's argument-mask class applied to the injection scanner). In-diff masking REJECTED with reasons: the checks live in fieldInjectionPoints/methodInjectionPoints — the functions the #246-C/E ledger owns with their RED cells — and a T3-only fix is the partial fix the plan itself calls an AGENTS weakness-disposition violation (FIS:209-212); K120/S1 is distinguishable (it rode the seed's own S0 design-in inside its own enabler hunk). |
| T4 | `@Carrier(@ApplicationScoped)` value counts as scope evidence (FIS:225) | Minor | `cdiBeanDeclared` → `cdiBean(block)` is a RAW `hasAnnotation` over the declaring-type block (TextLayer13:146-150) — an annotation ARGUMENT value fires it. Same pre-existing rawness, present at merge-base for every file-level cdiBean call (merge-base FIS:99-100 componentOrPath = raw cdiBean(classAnnotationBlock); merge-base FrameworkBeanScanning:57 identical). PROBE: HEAD mints `Outer4$Nested#real` (resolved callee, POSSIBLE) on the relaxation window; merge-base mints nothing there. RECEIPT → #246 (same family as T3). In-diff masking REJECTED with reasons: `cdiBeanDeclared` is deliberately shape/veto-blind for the #172 base arm (FES javadoc :557-570) — masking it is scan-global blast radius the seed may not touch; same partial-fix violation as T3. |
| T5 | Non-jakarta `@Path` lookalike admitted by the nested-resource arm (FIS:248) | Minor | The K121 arm's `hasAnnotation(masked-block, "Path")` is simple-name BY DESIGN: the grafted plan's own words — "the simple hasAnnotation matches the file-level arm's exact (non-canonical) rigor; referenced as an inherited F1-family residual, not extended". File-level twin identical on merge-base. | RECEIPT → documented residual (the K81 lookalike family; PLAN-238.md round 8 (:767-769) records the arm's deliberate rigor parity) |
| T6 | `new Outer<String>.Inner<Integer>(){...}` not recorded as an anonymous range (Layer00:245) | Major | VERIFIED in `anonymousConstructorOpening` (TextLayer13:125-143): `qualifiedIdentifierEnd` returns AT the `<` after `Outer` (TL08:31-34), `skipConstructorTypeArguments` consumes `<String>`, and the -1 is the final `(`-check failing at the `.` (TL13:141). PROBE: 0 ranges for the missed shape; `Outer()`, `Outer<String>()`, `Outer.Inner()` controls all record 1; merge-base and reference IDENTICAL (the reference's TextLayer13 delta touches only the null-owner signatures elsewhere). At merge-base the member fabricated via position-blind factOwner REGARDLESS; the seed's gates strictly NARROWED the class — this shape behaves exactly as before the seed (probe: Host6 fabricates identically on both trees). | RECEIPT → #246-A family, a NEWLY-CAPTURED sub-item #246's A-F list does not yet name (a new small parser fix, genuinely new surface for the parallel track; the reply must NOT imply an existing registry item). |
| T7 | K118 javadoc describes the wrong baseline; nested assertion does not pin a merge-base change (FactsTest:11360) | Minor | PARTIALLY TRUE. The javadoc's "the whole file is skipped at the file gate" is TRUE for the cell's RED baseline (the post-S4 tree: the unified candidate predicate at the file level rejects the abstract outer) but FALSE for MERGE-BASE (whose shape-blind raw `cdiBean` observed the file and emitted both members). The cell DOES pin a change vs merge-base — the outer's own members DECLINE (merge-base emits them; the top-level member arm enforces the decline — mv11's partition). The javadoc just never names its baseline. | IN-DIFF FIX → A1: name the baseline in the javadoc (comment-only; zero assertion change; the cell's discriminating power is documented, not altered) |

## 2. Actions

- **A1 (the only code-tree change)**: K118 javadoc baseline-naming
  correction in src/test/java/com/projectlightpath/analysis/java/FrameworkEntrypointFactsTest.java:11349-11361 — replace the ambiguous "Today the whole file is skipped
  at the file gate" sentence with a two-baseline statement: TRUE at
  the cell's RED baseline (the post-S4 tree, unified predicate file
  gate), FALSE at merge-base (shape-blind raw `cdiBean` observed and
  emitted the whole file — the cell's merge-base discriminator IS the
  outer-decline half), and the RED-half claim scoped to its true
  baseline. Comment-only; the assertions are already correct.
- **A2**: RESOLUTION-238-seed gains a "PR #248 CodeRabbit round 1
  dispositions" section carrying the six receipts (T1-T6) verbatim
  from §1 — the durable record the inline replies cite — AND an
  explicit CORRECTION of the standing round-2 claim ("no fabrication
  window in any S1-S5 intermediate"): the S5 relaxation DID open a
  net-new fabrication window vs merge-base through the reverted-seam
  raw checks (T3/T4 probe rows), distinct from the S1 K120 sequencing
  window that round 3 already corrected; knowingly shipped with #246
  adoption as the closure path (boundary rule, in-diff fix rejected
  per the recorded rationale) — AND an in-place annotation at the
  claim's home, PLAN-238-seed §6 round-2 bracket (:296-306), so the
  "the rest of the clean list stands" remainder no longer asserts the
  falsified S5 clause (the round-3 in-place precedent).
- **A3**: push; inline replies on all 7 threads (T7: the fix receipt;
  T1-T6: the boundary sentence + issue link + the verified fact by
  which #246 adopts the item).
- Explicitly NOT done: any T1-T6 fix. All six are pre-existing seams
  (each verified to exist at merge-base and/or in the reference tree);
  #246 is the parallel-fix track with the reference implementations.

## 3. Review protocol

Adversarial / CodeRabbit-style plan-review subagent (enmaas-anthropic/
rits/zai-org/glm-5-3#high), Engram-grounded, fact-checking every row of
§1 and the A1 text against the tree; loop fresh reviewers until nothing
addressable and confidence >90%. After implementation: the same-style
full review of the diff (A1+A2 only, plus the seven inline replies'
drafts), looped, confidence >90% or escalate. Then push + post.

## 4. Disposition log (filled per round)

- **Round 1** (fresh subagent, empirical-probe-grounded): NEEDS-WORK — 5 folded: the S5 fabrication-window probe rows (T3/T4 mint net-new facts vs merge-base on the relaxation surface; the standing round-2 "no fabrication window" sentence falsified and its correction chartered); the in-diff-fix-vs-receipt rationale recorded on T3/T4; T1's shape corrected to SINGLE-TYPE imports only (canonicalImport consults explicit imports — TextLayer06:59-87); T6's mechanism trace replaced by the probe receipt + rerouted as #246-A-family NEWLY-CAPTURED (no existing registry item implied); two citation fixes (PLAN-238.md round 8:767-769; the reference code-comment scope note deleted as unverifiable — see round 2).
- **Round 2** (fresh subagent, full re-anchoring + issue-link filing check): NEEDS-WORK — 2 MINOR + 2 NIT, all folded: the T4 parenthetical re-anchored to verifiable merge-base sites (FIS:99-100, FBS:57; the cited reference comment does not exist); A2's correction extended to the claim's HOME (the PLAN-238-seed §6 :296-306 bracket, in-place annotation); the confidence preamble updated to post-probe state; A1 names FrameworkEntrypointFactsTest.java:11349-11361. All five issue-routings CONFIRMED against #246's actual A-F items (B/C/E/A-family all genuine); A1's two-baseline story verified in git history (S3 967e74ab^ tree vs merge-base 1b338df3); the thread census re-confirmed (7 threads, paths+lines exact). Round-2's reviewer certifies the loop closes here: PLAN-SOUND at 0.93.
