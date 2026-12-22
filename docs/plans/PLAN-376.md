# PLAN-376 — S6 — Capture rebuild: assembly, envelope/loader round-trip, close-out (#308)

Issue: project-lightpath/java-analysis-adapter#376 (parent #308).
Branch: `rebuild-308-s6`, cut off `origin/main` @ d8668ee2 (the S5 merge,
PR #384). S1–S5 are ALL MERGED: d8668ee2 (S5), 36fb10b0 (S4-PR2), 440129e0
(S4-PR1), 980a4a4c (S3), a74a7c42 (S2), 641c5dd3 (S1). Receipt corpus:
closed PR #315's threads (semantics citations only).

## Scope (from the issue body + the dispatcher's S5 close-out addendum)

Integration ONLY — no production hunks are expected (S2–S5 own behavior;
S6 integrates and documents). Five cells in one S6-owned lane class
(`AssemblyLaneTest`), plus the #308 close-out:

- `h1HappyPathEmitsRepositoryCandidateAndSelectedBinding` — the end-to-end
  smoke: one boot, one repository candidates row, one selected binding —
  the integration of every lower slice's separately-approximated cells.
- `h12EnvelopeRoundTripsThroughTheContextLoader` — the adapter-side
  `AnalysisContextLoader` seam: the capture envelope (bare
  `{schemaVersion: "0.1.0", candidates, resolvedBindings}`) is embedded
  into a full 0.2.0 context document and loads WITHOUT adapter changes.
- `h12bContextDocumentEscapesPathsWithQuotes` — quote/control characters
  in serialized paths round-trip through the context document into the
  loader (receipt: #315 round-12; the old tree's `jsonString` escaping —
  now `CaptureMain.jsonString`, pinned lane-side by S2's h55b; this cell
  re-pins it from the document/loader side).
- `h12cTokenBearingPathRoundTrips` — token-bearing paths substitute in a
  SINGLE pass (`Matcher.appendReplacement` never rescans the replacement)
  and round-trip through the loader (receipts: #315 rounds 13 and 20;
  S2's h55c pinned the writer side through
  `MavenEvidenceRequests.fillTokens`; this cell re-pins it from the
  loader/document side).
- `h41TypeLookupsNeverInitialize` — the whole-envelope non-initialization
  guarantee over a FULL capture (both passes' lookups, asserted once:
  `TYPE_LOOKUP_INITIALIZED` false, `GET_BEAN_CALLS` 0, no static
  initializer marker, rows present). The S5 addendum: this runs against
  the landed S5 surface — the partial-observation guard inside
  `BindingScanner.scan` via `FactoryProductRules`, and
  `ContainerSurface.isNullBean` with the type-null leg REMOVED (the
  singleton-cache sentinel is the surface, the h89 correction).

Close-out duties: `RESOLUTION-308.md` (referencing PR #315's threads as
receipts), the PLAN-258 capture-section note (the rebuild's contract
carryover and deviations), the AGENTS.md PR-granularity/threshold
cross-links, tracker issues for the untracked receipted residuals, the
consolidated RESIDUAL LEDGER as a comment on #308 linked from the PR, and
the branch/worktree cleanup list (OWNER's call — nothing is deleted here).

Out: any new production behavior. Any production defect surfaced by the
integration cells routes back to the owning slice as a follow-up with a
receipt, NOT an in-scope patch. The envelope JSON schema is frozen by
S2's writer; a round-trip failure that forces a schema change is an S2
contract change with cross-slice review.

## Verified preflight facts (code-grounded at d8668ee2)

- The harness is SIX files (`CaptureMain`, `ContainerSurface`,
  `CandidateScanner`, `BindingScanner`, `GenericQualifierMatcher`,
  `FactoryProductRules` — the S5 addendum's list, already the HARNESS
  constant in all four lanes). The lane's `harnessSource` must carry all
  six; `CaptureMain`'s compile-recipe javadoc already names them.
- The envelope writer emits loader-primary spellings only
  (`CaptureMain.envelope` + `CandidateScanner.candidateRow` +
  `BindingScanner.emitBinding`): candidates rows carry
  `id`/`candidateType`/`kind`(/`declaringType`/`producerMethod`)`/active`/
  `primary`; binding rows carry `id`/`injectionOwner`/`injectionMember`/
  `injectionType`(/`parameterIndex`)/`candidateId`/`selected`/`active`/
  `selectionReason`. The loader's `FrameworkBindingMetadataDocument`
  accepts every one (aliases `candidateType`/`beanType`, `candidateId`/
  `bindingId`); omitted optional fields (`contracts`, `qualifiers`,
  `profiles`, `conditions`, `path`, `providerFactId`) default to
  null→empty in `AnalysisContextLoaderLayer02.nonNull`. Required fields
  (`id`, `type`, `kind`; `id`, `injectionOwner`, `injectionType`,
  `candidateId`) are all present on every emitted row — verified against
  both row builders' append sequences.
- `bindingMetadata(ContextDocument)` accepts envelope schemaVersion
  `"0.1.0"` (the loader's only accepted value; PLAN-258 D2/R4-4 parity)
  and defaults a missing one — the capture envelope carries it, so the
  bare-embed shape loads.
- A full loadable 0.2.0 context document template exists test-side
  (`SerializedDependencyCoordinateHandoffTest.writeContext`): required
  root fields are `schemaVersion`, `contextDigest`, `id`, `fixtureId`,
  `framework`, `frameworkVersion`, `javaRelease`, `repositoryRoot`,
  `sourceRevision`, `selectedProfile`, `analysisScope`,
  `applicationClasses`, `dependencyClasspathRequired`, `sourceRoots`,
  `build`, `provenance` (+ `limitations`); the no-coordinates legacy
  shape (`dependencyClasspathRequired: false`, empty classpath) loads
  without a manifest. The S6 lane mirrors this shape (lane-owned helper;
  ZERO edits to existing tests).
- The single-pass substitution helper is real and shared:
  `MavenEvidenceRequests.fillTokens` (package-private since S2, pinned by
  h55c). S6's h12b/h12c reuse it exactly — no lane-local copy.
- The loader resolves `repositoryRoot`/`applicationClasses`/
  `sourceRoots[].path` as real paths (existence and containment checks),
  so the document cells create REAL directories under `@TempDir`,
  including the quote-bearing and token-bearing spellings (both legal on
  macOS/APFS and on Windows-path spellings the receipts cite).
- Lane machinery: `CaptureLaneSupport.compileAndBoot` harness mode
  reflectively invokes `CaptureMain.runCapture`, fills `exitCode`, and
  reads `TYPE_LOOKUP_INITIALIZED`/`GET_BEAN_CALLS` AFTER the run — the
  h41 observables are machinery-provided (S1-owned, add-only if needed;
  preflight found no knob missing).
- The binding fixture shape (S3 receipts): a bean with a dependency edge
  plus a source declaring `@Autowired` members; the stub surface carries
  `org.springframework.beans.factory.annotation.Autowired`.
- S1's smoke cell is `CaptureLaneS1SmokeTest.s1StubsCompileAndBootSmoke`
  (1 cell); the five behavior lanes are BootAndCandidateLaneTest (49),
  BindingRulesLaneTest (44), GenericMatcherLaneTest (85),
  FactoryProductLaneTest (32 after the S5 CodeRabbit rounds). All six
  lanes are in the gate blast radius (dispatcher addendum).

## Design

### `AssemblyLaneTest` (S6-owned lane, `com.projectlightpath.analysis.java`)

Mirrors the existing lane skeleton: `@TempDir`, `ObjectMapper JSON`, the
six-file HARNESS constant, `harnessFixture()`, and a `capture(fixture)`
helper returning the parsed envelope. Additive lane-local helpers:

- `contextDocument(String envelopeJson, Map<String,String> tokenValues)` —
  builds the 0.2.0 context document through
  `MavenEvidenceRequests.fillTokens` (the REAL single-pass helper) with
  `@ENVELOPE@` / `@ROOT@` / `@CLASSES@` / `@SRC@` tokens, writing the
  result to a file; h12b/h12c drive their path spellings through the same
  template. The template is the minimal loadable shape (legacy
  no-coordinates form; `dependencyClasspathRequired: false`).
- `loadContext(Path)` — `AnalysisContextLoader.load` (the adapter-side
  seam under test).

Cell shapes:

- h1: `bean("accountRepository", "demo.AccountRepository")` +
  `bean("accountService", "demo.AccountService", deps=["accountRepository"])`
  + a source declaring `@Autowired AccountRepository accountRepository;`
  on the service. Assert: exit 0; ONE candidates row
  (`id=accountRepository`, `candidateType=demo.AccountRepository`,
  `kind=component`, `active=true`); ONE binding row
  (`injectionOwner=demo.AccountService`, `candidateId=accountRepository`,
  `selected=true`, `active=true`,
  `selectionReason="runtime-observed container binding"`); the binding's
  `id` digest joins the candidate (the h1 join smoke).
- h12: run the h1 capture, embed the envelope text, load, and assert the
  round-trip at the `AnalysisContext.FrameworkBindingMetadata` level
  (schemaVersion, one candidate with the emitted id/type/kind/active, one
  selected binding with the emitted owner/member/type/candidateId). The
  envelope is embedded VERBATIM (the file bytes the harness wrote) — no
  re-serialization — so the cell pins the writer↔loader contract, not a
  Jackson↔Jackson tautology.
- h12b: REAL directories `we"ird`, a control-character-bearing name, and
  the h1 capture envelope (which itself contains a quote-bearing bean
  name in a second fixture bean) substituted into the document template;
  `AnalysisContextLoader.load` succeeds and the paths round-trip
  (`context.repositoryRoot()`, `applicationClasses`,
  `sourceRoots` path) with the quote/control spellings intact.
- h12c: REAL directories named `@CLS@` and nested `@SRC@` (a serialized
  path that itself contains a token literal); single-pass substitution
  through `fillTokens`; the loader round-trips both paths UN-rewritten —
  a sequential `.replace` chain would have rewritten one of them
  (the S2 h55c discrimination, now proven at the loader seam).
- h41: the h1 fixture PLUS a `notInstantiated("lazyRepository",
  "demo.LazyStatic")` bean whose class writes a marker file from its
  static initializer (the h63 shape). Assert over the FULL capture: exit
  0, `typeLookupInitialized` false, `getBeanCalls` 0, marker absent, AND
  the envelope still carries the candidate row (lazy, `active=false`)
  plus the selected binding — both passes observed without initializing.

### RED/GREEN discipline for an integration-only slice

S6 owns no production file, so the S2/S3 "missing-harness boundary" RED
shape does not exist. The PLAN-258 precedent governs: characterization
cells that pass as soon as the carrier exists are receipted as such (G1,
G3–G8; S2's h55c). RED_376 commits the lane and MEASURES each cell; the
expected outcome per this preflight is five born-green pins (every seam
was verified landed above). Any cell that fails at RED is a defect in an
OWNING slice (S2 writer, S3 binding pass, S5 guard, or the adapter
loader) — routed as a follow-up issue with the RED receipt, per the
ownership contract, never an in-scope patch. Discrimination is provided
by EVIDENCE-time probes (the S2/S3 lane precedent): a sequential-replace
substitution probe flips h12c's assertion; a `jsonString` escaping
mutation probe flips h12b's envelope leg; both receipted.

### Close-out artifacts

- `docs/resolutions/RESOLUTION-308.md` — the #308 resolution record:
  the six slices' merge receipts, PR #315's threads as the receipt
  corpus, the consolidated residual ledger, and the close checklist.
- `docs/plans/PLAN-258.md` — a short capture-section note: the rebuild
  kept the envelope contract (bare 0.1.0 envelope, loader-primary
  spellings, output-file semantics) and moved the harness to
  `tools/capture/` (six files) with the boot/atomic-write contracts
  receipted in PLAN-372..376; deviations from the #315 tree are
  enumerated per slice plan.
- `AGENTS.md` — the PR-granularity/threshold cross-links: the capture
  lanes' HARNESS-list rule, the per-slice LOC ceilings (S2 2.02k, S3
  2.097k, S4 2.19k, S5 1.789k, S6 ~1.0k) with their plan receipts, and
  the pointer to PLAN-371..376.
- Tracker issues for the untracked residuals (see the ledger below) so
  #308 can close with every residual owner-tracked.
- The residual ledger comment on #308, linked from the PR body.

### Consolidated residual ledger (drafted at plan time; posted at close)

1. D2/F5 most-specific repository-interface refinement (S2, CodeRabbit
   thread 5009793615) — multi-interface abstention is the owner-ratified
   semantics; the refinement needs a tracker issue.
2. Assignable-raw owner-identity conservative abstention (S4, h40j /
   CodeRabbit thread 5019427502) — carrying owners through the walk is
   the receipted heavy-lift alternative; needs a tracker issue.
3. Spring's definition-level type-match cache ordering (S4, CodeRabbit
   thread 5011872505) — unobservable; the producer abstention guard is
   the conservative stand-in; needs a tracker issue.
4. preInstantiateSingletons late-registration false-active trust
   assumption (S5) — tracker links #287/#297 (already open).
5. The guard's abstain-all scope refinement — follow-up issue #385
   (already open).
6. EnvironmentPostProcessor addFirst outranking the run argument (S2,
   documented residual in `CaptureMain`'s javadoc) — needs a tracker
   issue.
7. Multi-hop substitution bounds (S2/h55c, #315 round-20 shape) — the
   single-pass substitution never rescans replacements, so a replacement
   containing a token literal is final; a deliberate multi-hop
   substitution feature would need its own contract — needs a tracker
   issue.
8. h33c Object-walk omission (S2) — `declaringType` omitted when the
   walk reaches Object (no source ancestor); declared residual, receipt
   in `CandidateScanner` javadoc; needs a tracker issue.
9. OCR corpus waivers (S4, `.opencodereview/waivers.json` — gitignored):
   two re-derivations of corpus-settled BFS semantics (diamond-path
   dedup, raw-vs-parameterized path order) waived with corpus receipts,
   owner-tracked under #374 — quoted into RESOLUTION-308 so the waiver
   record survives the gitignored file.
10. Branch/worktree cleanup (OWNER's call, listed, not executed): branch
    `split-258-capture-harness` and any remaining `../jaa-*` S2–S5
    worktrees are deletable once the receipt harvest is confirmed.

## TDD sequencing and gates

- RED_376: `AssemblyLaneTest` committed alone; every cell measured and
  its outcome receipted in the commit message (born-green pins per the
  preflight, or an owning-slice follow-up with the failure receipt).
- GREEN_376: nothing expected (no production hunks); if a cell failed at
  RED, the owning-slice follow-up is filed and the cell is
  `@Disabled`-free and left failing ONLY if the owner directs — the
  default is the follow-up issue plus a plan receipt. (Preflight
  predicts no GREEN work.)
- REFACTOR_376: only if needed.
- EVIDENCE_376: `make adapter-test` (zero failures — the lane-level
  blast radius: S1 smoke 1, BootAndCandidate 49, BindingRules 44,
  GenericMatcher 85, FactoryProduct 32, Assembly lane 5), `make
  java-lint` (zero findings), the discrimination probes receipted, LOC
  measured against the ~1.0k budget (two-PR fallback if exceeded).
- The BUNDLE-wide JaCoCo line floor stays >=0.85 (the harness compiles
  into a scratch dir outside `target/`, so the denominator is
  unaffected; stated bundle-wide, never per-module).
- Pre-push adversarial review per the kubernaut topology (area fan-out +
  chained synthesis) under the coderabbit-review-loop skill; OCR gate
  looped to 0 open findings with waivers receipted BEFORE the PR; ONE
  CodeRabbit full-review round on the PR, incremental passes only,
  never re-request on a reviewed head; never resolve threads without
  owner authorization; the owner merges everything.
- Gates after every item (adapter-test zero failures, java-lint zero
  findings).

## Confidence

86 — preflight verified every seam against the landed d8668ee2 tree
(envelope spellings vs loader records; the loadable document template;
the shared fillTokens helper; the h41 observables), and the slice owns
no production surface. The born-green prediction is the main risk to
receipt honestly; a red cell would redirect to an owning slice rather
than expand scope.
