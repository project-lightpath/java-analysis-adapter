# SPLIT-264 — the PR #286 breakdown (sub-issue bodies, pre-approval draft)

Source of record: the CI-green tree at `90c805ef`+ on
`issue-264-cross-file-resolution` (all three gates green; the 159
commits squash at merge). Methodology: the #243/#280 split (Engram
"PR split methodology"). Sequential merges — each sub-PR branches off
main AFTER its predecessor merges, carries ONE squashed commit of its
domain's final state, and diffs against main (budget-full reviews).

Parent: issue #264. PR #286 stays OPEN until the in-flight CodeRabbit
verification pass resolves the 3 pending threads — its findings are
routed into these bodies before any branch is cut (never split
mid-verification).

---

## SUB-ISSUE 1 — the wildcard-binding resolution engine (PR A)

**Scope**: the JLS 6.4.1 adjudication ladder, its full-universe
consults, its clause parser, the scanner seams it consumes, and the
route/veto/repository lane arms that observe it.

**Production files** (17 Java + the config rider):
- `WildcardBindingResolution.java` (+665) — the ladder
- `WildcardBindingUniverse.java` (+946) — rungs 3-5, containment, the binary tri-state
- `WildcardBindingSuppliers.java` (+845) — rung 6 + the kind gate
- `JavacTypeParameterClause.java` (+136) — the shared clause parser
- `SourceMetadataScanner.java` (+28) — the fact-level lookup-failure slot
- `SourceMetadataScannerState.java` (+7) — the AnnotationOccurrence offsets
- `SourceMetadataScannerTextLayer05.java` (+4), `...TextLayer06.java` (+11), `...TextLayer09.java` (+230) — the import extractors + the applied-position walk
- `SourceMetadataScannerRepositoryLayer.java` (+38/−49) — the ladder seam + prose
- `SourceMetadataScannerConfigurationLayer.java` (+8)
- `AnnotationSurfaceRegistry.java` (+4), `AnnotationSurfaceWildcard.java` (+153/−92) — the route lane's widened arms
- `FrameworkRouteScanning.java` (+24/−16), `FrameworkRouteValues.java` (+24/−19)
- `ArcVetoScanning.java` (+28/−10) — the veto wildcard arm
- `FrameworkConditionProfileValues.java` (+9/−7)
- `config/java-lint-baseline.json` (+35) — the reviewed degenerate-TCC entries

**Test files**:
- `WildcardBindingResolutionTest.java` (+2814) — ALL ~100 cells and
  every harness helper (root/springRoot/quarkusRoutes/analyzeSpring/
  compileClasses/delegationFacts*). Every cell exercises engine
  surfaces through the route/veto/repository seams this PR owns.
- `GeneratedRouteMediaSurfaceMatrixTest.java`, `GeneratedRouteMethodValueSurfaceMatrixTest.java` — the two marker flips.
- `FrameworkEntrypointFactsTest.java` — HUNK CONTRACT: this PR carries
  ONLY the `k53VetoedWildcardImportSuppresses` flip (a behavioral
  consequence of the veto wildcard arm; main's k53 asserts EMITS and
  would fail without it). Every other FES-test hunk routes to
  sub-issue 2.

**Routed CodeRabbit threads** (this PR's files, all dispositioned on
the source branch; re-land the receipts in the sub-PR's plan):
- Round 4: 4945379072 (JTPC); 4945379085/…91/…104/…115/…129/…138/…148/…155/…163 (WBS); 4945379178/…189/…199 (WBU); 4945379204/…213 (WBRT)
- Round 5: 4948581737 (the container-applied refinement — the fix site is TextLayer09.containedByContainer, this PR; PR B carries the FES consumer)
- Round 6: 4952382499/…933/…554 (WBS); 4952435226 (WBRT prose)
- Round 7: 4952692819 (ArcVeto + the WBR extractor); 4952692866 (RouteScanning); 4952692875/…888 (JTPC); 4952692905/…918 (RepositoryLayer); 4952692933 (TextLayer06); 4952692945 (TextLayer09 boundary); 4952692958/…976/…984 (WBS); 4952692996/…012 (WBU); 4952693025/…040 (WBRT); 4952692834 (perf — DISPOSITIONED to the parent follow-up)
- Round 8: 4953934453/…7500 (WBS); 4953918453 (the CI ancestor-walk root-cause)
- Round 9: 4955701193/…8882 (WBU); 4955711019/4955727409 (WBRT); 4955921333 (the permits cell)
Key receipts: the kind-gate probe-backed split (P2c/P2d/P7/P10), the
lexical rung (P4/P8/P11b), the containment walks, the hiding rules,
the field declarator discipline, the rung-5 tri-state + the
parent-traversable ancestor walk, the import normalization, the
entry-gate poison (CR-…148 preserved, the P15a receipt).

**Dependencies**: none (branches off main).
**Gates**: adapter-test / java-lint / adapter-coverage, sequential on
helios08. `supply-chain-scan` and `license-inventory` are
main-identical (both poms untouched) — the omission is a decision, not
an oversight; CI runs them anyway.
**Coverage-floor note**: PR B's FES cells also exercise engine paths;
if any engine surface were covered ONLY through FES, PR A alone could
dip under the 85% floor — the round-1 audit found none (grep: no
FES-only engine surface), so an A-alone shortfall would itself be a
finding.

**Pitfalls** (bake into the sub-PR): CodeRabbit re-finds receipted
residuals unless a reply cites this sub-issue; it probes its own
examples (never disposition by inspection); it reads assertion
messages and javadocs for stale prose; the strict-scan
value-admission, the ISR `$`-split walk, and the R7-2 memoization are
DISPOSITIONED residuals carried by the parent — cite them, never
re-fix them in a review round.

---

## SUB-ISSUE 2 — the FES/veto widened occurrence arms (PR B)

**Scope**: the framework-entrypoint lane's wildcard admission — the
applied-position selection with the repeatable-container carve-out —
and the e2e scenario pinning it.

**Production files** (2 Java + the docs rider):
- `FrameworkEntrypointScanning.java` (+94/−34) — the containerNames
  registry, the OccurrenceQuery wiring, the parameter-applied observer
  mode
- `EntrySurfaceCoverageLedger.java` (+56/−23) + `docs/entry-surface-coverage.md` (+1)

**Test files**:
- `FrameworkEntrypointFactsTest.java` (+607/−13, EXCEPT the k53 hunk):
  the r4/r7 cells (annotation values, containers, observers, the
  Vetoed boundary), `wildcardImportListenerIsResolved`, the walk
  guards, the residual guard.
- e2e: the `wildcard-import-decline` → `wildcard-import-resolution`
  5-path rename (3 R100 sources + expected-facts delete/add),
  discovery-safe post-#231.

**Routed CodeRabbit threads**: 4945379055 (the value-nested listener
Major), 4952692850 (@Observes parameter positions),
4952692857 (container identity). The container-applied refinement
(4948581737) and the r7 boundary cells
(4952692945/…2819/…933) route to PR A — their fix sites are the
engine files this PR consumes.

**Dependencies**: sub-issue 1 (branches off main after PR A merges —
FES calls the engine from its first line).
**Gates**: as above; supply-chain/license likewise main-identical.
**Pitfalls**: the container carve-out requires the IMMEDIATELY
enclosing container to be applied (round-5) and its identity proven
(round-7 L) — both pinned; the observer lane's parameter block is
F1-masked (value-nested shapes are mask-pinned, the anchor cells are
the live ones).

---

## SUB-ISSUE 3 — the #264 documentation (PR C)

**Scope**: the plan and resolution records receipting the whole arc.

**Files** (4):
- `docs/plans/PLAN-264.md` (+682)
- `docs/plans/PLAN-264-coderabbit.md` (+917)
- `docs/resolutions/RESOLUTION-264.md` (+338)
- `docs/plans/SPLIT-264.md` (this document — the split record)

**Dependencies**: merges LAST (receipts the merged state of PRs A and
B). Documentation-only — no red-first cell per AGENTS.
**Pitfalls**: receipts must describe the COMMITTED trees of the
sub-PRs (adjust the commit hashes at merge time), never the dying PR's
working tree.

---

## Cross-cutting checklist (parent #264)

- [ ] The verification pass on PR #286 resolves/updates the 3 pending
      threads BEFORE the PR closes; its findings route into these bodies.
- [ ] The partition is a partition: every diff hunk of #286 lands in
      exactly one sub-PR; the k53 hunk is the only cross-file contract.
- [ ] Every routed thread appears in exactly one sub-issue's receipt
      list (PR B's routing NOTES that point at PR A's fix sites are
      disambiguation, not dual routing).
- [ ] Sub-PR gates run on helios08 sequentially (no concurrent make).
- [ ] Fold → COMMIT → mutate; verify folds by `git diff | grep -c '^@@'`,
      never a script's success message; force-clean recompiles between steps.
- [ ] The owner-flagged escalations (CR-…954's three-lane surface, §1a,
      the dispositioned residuals) carry on the parent issue, not the sub-PRs.

---

## ROUND 10 (the verification pass of 2026-12-17 04:03Z) — PR A's pre-publication fix list

All 13 findings route to SUB-ISSUE 1 (the engine file set; zero in PR
B's files). Per the owner's direction they are ADDRESSED on the
source-of-record branch BEFORE PR A is published. Triage verdicts are
run-verified at implementation time; probes follow the round-4
discipline.

| # | ID | Finding | Group |
|---|----|---------|-------|
| R10-1 | …449 | The route fallback trusts a VALUE-nested `@Wrap(@Path("/leak"))` occurrence (no applied-position filter on the widened trust arm) — the old fallback marked it; the new one trusts it | ASW filter |
| R10-2 | …463 (MAJOR) | `<T extends A & B>` — the clause walk rejects `&` after a directly applied `@Query`; the intersection bound loses the string-query target | JTPC/TL09 vocabulary |
| R10-3 | …473 | The CANONICAL same-package annotation counts as a shadow (a jakarta.ws.rs resource in package jakarta.ws.rs) — carry the resolved FQN and compare with `canonical` before SHADOWED; demo.Path stays a shadow | WBR rungs 3/5 |
| R10-4 | …481 | An EXPLICITLY IMPORTED canonical container (`import ...KafkaListeners;`) fails the wildcard-only container gate — resolve the applied container through the strict identity check first | WBR container consult |
| R10-5 | …492 | `public static String Path[];`, multi-declarators, and annotated declarators fail the field check's prefix/suffix rules — parse modifiers and individual declarators; keep rejecting initializer assignments | WBS field discipline |
| R10-6 | …503 | The member-depth check searches `Inner` for the prefix `other.Holder$Inner` — use the RESOLVED TypeInfo for the body opening | WBS field discipline |
| R10-7 | …509 (MAJOR) | The supplier consults ignore UNREADABLE binary results — a readable root with an unreadable `other/` dir can prove a bare @Path; use the tri-state for both prefix and member probes | WBS binary consults |
| R10-8 | …514 (MAJOR) | `extends permits.Base` — `permits` as a PACKAGE name false-ends the slice; recognize it only at a real clause boundary; abstain when the slice yields no name | WBU clauseEnd |
| R10-9 | …517 (MAJOR) | A single-static TYPE import (`import static other.Holder.Base;`) resolves the extends name before the same-package decoy — resolve accessible static member types at the import step or abstain; a static FIELD named Base must not displace a type | WBU fullUniverseTypeFile |
| R10-10 | …525 (MAJOR) | An unsearchable-but-readable ROOT: exists()/notExists() both false — the walk returns ABSENT and the health gate passes; distinguish confirmed absence from access failure at the root and child (their javac probe) | WBU ancestor walk |
| R10-11 | …530 | `.zip` dependencies: the health gate accepts them as enumerable but the lookup never reads entries — align the archive contract (consult entries or report unenumerable) | WBU binary contract |
| R10-12 | …535 | The local-class guard asserts on callee containing "Local" — assert NO route facts for the fixture instead | WBRT cell |
| R10-13 | …541 | `unselectedKafkaListenerLookalikeDeclines` filters caller() — filter callee() so an incorrect admission fails the guard | WBRT cell |

**Sequencing**: these fixes land on the #286 branch (the source of
record), the three gates re-run, THEN PR A is cut from the final
tree — the sub-PR publishes with the findings already addressed and
each routed thread's reply citing the sub-issue.
