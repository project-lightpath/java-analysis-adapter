# RESOLUTION-83 — Attestation-manifest to start-node join (signed public-symbol attestation RFE)

Issue: project-lightpath/java-analysis-adapter#83
Branch: `issue-83-attestation-join` from `origin/main` @ `075c94d`.
Plan: `docs/plans/PLAN-83.md` (16 adversarial review rounds, loop closed
at 0 findings).

## What was built

The adapter-owned join from a signed public-symbol attestation (RFE)
(class + method + optional JVM descriptor) to the emitted
`SemanticCallFacts` start node, with the reverse chain to an entrypoint
root answerable end-to-end with per-edge certainty:

- `AttestationSymbol` — validated input record (blank/`#` rejection,
  blank descriptor normalized to absent: the RFE's conditional
  disambiguator). No signature or trust material is accepted — the
  signature covers symbol identity, not reachability, and cannot leak
  into chain certainty (structural isolation, pinned by W7).
- `AttestationReverseChainQuery` — the start-edge ladder: family
  dispositions for all 12 emitted relationshipTypes (provider call
  edges + delegation/generated walkable; framework_entrypoint and
  lifecycle_callback termination-only; reflection/proxy_dispatch/
  dependency_injection excluded by policy and listed in `detail`),
  descriptor confirmation (`calleeSignature`/`targetDescriptor`), the
  matched/no_match/ambiguous statuses with ambiguity dominating
  matched, and the visibility detail (contradicted signatures,
  abstained and excluded name-matches).
- `AttestationReverseChainWalk` — the three-bucket hop rule
  (signature-carrying groups descriptor-filtered at known nodes,
  signature-less edges followed unqualified with
  `descriptorStatus: unconfirmed`, uniqueness gate at
  descriptor-unknown nodes), termination at entrypoint/lifecycle roots
  ending one branch (siblings continue), zero-hop composition,
  cycle and ambiguous_hop/no_entrypoint_reached reporting.
- `AttestationReverseChain` + `AttestationReverseChainJsonWriter` —
  the result records and a deterministic JSON document. A definite-only
  chain, a chain containing possible edges, and a definite-only chain
  to a possible root are three different answers (`allEdgesDefinite`,
  `definite` root-bounded, per-edge certainty passthrough).

## The three issue DECISIONS (with the evidence that decided them)

1. **Join contract form** (PLAN-83 D1): attestation triple → target
   identity over non-abstained facts; provider matching is
   descriptor-exact, descriptor-less families join unconfirmed, and
   abstention holds on no-match, all-contradicted, and ambiguous
   (descriptor-absent with ≥2 distinct identities). Decided by the
   preflight probe: provider call facts always carry `calleeSignature`
   (`ProviderFactNormalizer.sootupEvidence`), framework delegation
   facts carry no JVM descriptor, and the guaranteed-method contract
   table is name-keyed — so descriptor-exactness is only enforceable
   on the provider family, and the honest representation elsewhere is
   the unconfirmed bucket, never a silent name-only claim.
2. **Ownership** (D2): adapter-owned query API, pure over the public
   fact surface. The JSON carries the raw attributes but none of the
   ladder rules (family asymmetry, abstained exclusion, hop
   uniqueness, exclusions) — the same structural reason the
   2026-11-21 rgctl adjudication kept the delegation ladder
   adapter-owned. A consumer-side join was probed and rejected.
3. **Certainty passthrough** (D3): every edge carries the underlying
   fact's certainty, relationshipType, factSet, factId — never
   upgraded; each chain carries `allEdgesDefinite` and root-bounded
   `definite` as first-class fields; `descriptorStatus` qualifies
   every unverifiable join surface instead of silently trusting it.

## Evidence

- Preflight probe (scratch, deleted pre-RED, captured under system
  temp): the #41 chain joined end-to-end on a compiled fixture; fan-in
  (two `declared_invokes` facts, one identity) confirmed benign; the
  abstained `dependency_injection` fact confirmed excludable; the
  delegation fact's evidence asymmetry confirmed.
- RED_83 `381c746`: 37 cells (S1-S15b, W1-W10, B1-B5 plus scan-based
  route/main/listener/lifecycle fixtures), all failing against
  behavior-neutral stubs.
- GREEN_83 `a3021dc`: minimal implementation at two seams
  (query ladder + walk). PMD GodClass on the single-class version
  (WMC=50, TCC=0.95%) refactored away by extracting
  `AttestationReverseChainWalk` before GREEN landed — behavior
  identical, all 37 cells green.
- S1 (sootup lane, `AttestationReverseChainSootupTest`): the
  RESOLUTION-41 chain answered end-to-end —
  `SimpleJpaRepository#save` attestation → definite(delegation,
  unconfirmed start) → possible(declared_invokes) → definite(invokes)
  → possible route root; exactly 1 root chain + 2 unterminated
  branches (OtherService fan-in, spring-data-proxy) with reasons.

## Mutation receipts (executed, red under exactly their own mutation)

- (a) non-abstained filter dropped at start resolution ⇒ S6 red
  (`expected: <NO_MATCH> but was: <MATCHED>`).
- (b) hop-uniqueness gate dropped ⇒ W2 red.
- (c) hop descriptor filtering dropped ⇒ W1 red.
- (d) `allEdgesDefinite` collapsed to constant ⇒ W6 red.
- (e) ambiguous-dominates-matched dropped ⇒ S5b red.
- (f) root `descriptorStatus` collapsed to always-confirmed ⇒ S12 red.
- (g) sibling continuation after a root dropped ⇒ W9 red (round 1).
- (h) hop bucketing regressed to `signatureEvidence` (targetDescriptor
  grouped, silent branch drop) ⇒ W11 red (round 1).
- (i) arrived terminal descriptor dropped from the root in-play set ⇒
  S16 red (round 1).
- (j) independent abstained-root recording dropped ⇒ W10 red
  (CodeRabbit round 1).
- (k) manifest-level deterministic ordering dropped ⇒ S17 golden red
  (scope extension).

## Implementation review record

- Round 1 (adversarial, Engram-grounded subagent): 7 findings (4 MAJOR,
  2 MINOR, 1 NIT), all addressed red-first in REVIEW_83_1 —
  (1) MAJOR `targetDescriptor` was treated as signature-carrying at
  hops, violating the round-3 plan rule (silent branch drop): hops now
  bucket by `calleeSignature` only, pinned by W11; (2) MAJOR the walked
  root's in-play descriptor dropped the arrived descriptor, allowing a
  false CONFIRMED root when the root evidence matched the attestation's
  descriptor but not the terminal node's: confirmation now requires
  matching EVERY in-play descriptor, pinned by S16; (3) MAJOR the W9
  sibling-continuation cell was missing (a mutation dropping sibling
  branches survived the suite): W9 added and mutation-pinned (g);
  (4) MAJOR GREEN had corrected the RED tests' S1 inventory
  (edges-per-branch 1→2 — each unterminated branch path includes the
  start edge, the plan-conformant inventory) and added `@Component` to
  the W3/W3b scan fixtures (bean-gated families require bean
  declarations): documented here and in the REVIEW_83_1 commit message
  as RED-cell corrections, not implementation-fitting edits; (5) MINOR
  the descriptor-absent ambiguity gate now counts root-family signature
  evidence; (6) MINOR the contradicted-signature detail list is sorted
  (TreeSet); (7) NIT unused `Map` import removed. The round-1 fixes
  regrew `AttestationReverseChainWalk` past PMD's GodClass threshold
  (WMC=55): refactored again by extracting
  `AttestationReverseChainFacts` (indexing/evidence helpers) and
  `AttestationReverseChainAssembly` (result records assembly) — behavior
  identical, all 40 cells green, java-lint PASS. Three new cells added
  red-first (W9 sibling continuation, W11 targetDescriptor-only hop,
  S16 every-in-play root confirmation), each mutation-pinned (g)(h)(i).
  Floor 886 → 889.
- Round 2 (incorporation verification + final pass): all seven round-1
  fixes verified correct and complete; 2 findings — (F1) MINOR stale
  886 in the Gates section corrected to 889; (F2) NIT
  `ambiguous_hop`'s signature listing used `signatureEvidence`
  (conflating targetDescriptor into hop visibility, the exact
  conflation W11 removed from bucketing): now lists `calleeSignature`
  only, pinned by the W2 targetDescriptor-exclusion assertion.
- Round 3 (termination check): round-2 fixes verified; 1 MINOR — the
  edge record's `calleeSignature` output field still conflated
  `targetDescriptor` (a targetDescriptor-only fact reported a
  calleeSignature it does not carry): now reads `calleeSignature`
  evidence only, pinned by W11's null assertion.
- Round 4 (termination check): **0 addressable findings** — loop
  terminated.

## CodeRabbit record (post-push, PR #96)

- Full review (CHILL profile): 2 actionable findings.
  - (1) `visit` recorded an abstained root only on dead-end branches
    (W10's original shape), so an abstained root at a node with
    followable in-edges was invisible — the incomplete-scan-visibility
    doctrine. **Addressed red-first in CODERABBIT_83_1**: an
    `abstained_root` unterminated entry (path edges + ids detail) is
    recorded at every visited node with abstained roots, independently
    of followability; the dead-end `no_entrypoint_reached` entry is
    suppressed for that branch (the abstained root is its terminal
    outcome). W10 re-scoped to both arms; mutation receipt (j) pins the
    independent recording.
  - (2) Suggested continuing signature-less in-edges through an
    `ambiguous_hop` instead of abstaining the branch. **Dispositioned
    as a no-change with rationale**: the whole-branch abstention is the
    plan-pinned behavior (PLAN-83 W2, mutation receipt (b)) — at an
    identity-ambiguous node, following any edge (even a signature-less
    one) propagates potential false attribution of the wrong overload,
    and abstention is the repo's safe direction; the abstention is
    visible (unterminated entry with the signatures listed), so nothing
    is silently dropped. A per-candidate over-approximation would be a
    plan-level change for an owner to request. The withdrawal's note —
    signature-less candidates at the ambiguous node required input-fact
    inspection — was addressed in CODERABBIT_83_2: the `ambiguous_hop`
    detail now lists the signature-less candidate fact ids; pinned by
    the W2 candidate-ids assertion.

Confidence score: **0.92** — the join ladder and walk are each enforced
at one seam, nine mutation receipts hold, the full suite shows zero
churn in existing tests at 889 executions, every design claim cites
code that was read or probed (16 plan-review rounds + 4 implementation
review rounds, all Engram-grounded), and the S1 end-to-end cell pins
the RESOLUTION-41 chain exactly. The residual 0.08: the
signature-less unqualified branches and the descriptor-unknown
uniqueness gate are documented over-approximations (judgment calls
bounded by the existing link grammar's own bound), and the
`targetDescriptor` forward-compat branches are pinned only by
hand-built cells because no production family emits them today.

## Gates

`make adapter-test` **889 executions** (default=774, large=1,
sootup=114; floor raised 849 → 886 → 889 across GREEN and REVIEW_83_1),
zero failures, zero churn in existing tests; `make java-lint` PASS with
0 new findings (the GodClass finding on the pre-split query was
refactored away before GREEN landed); `make evidence-validate` pass.

## Scope extension: manifest ingestion (2026-11-29, issue #83 extended)

The issue scope was extended to cover the manifest gap: the adapter
provides and **ingests an attestation manifest that triggers the
analysis**. Same TDD discipline (RED `a994a16`, GREEN below):

- `AttestationManifest` — adapter-owned dialect, RFE
  R1-shaped symbol records (kind, FQN, conditional descriptor,
  language, relationship); validates non-empty sets, method kind, Java,
  and both R1 relationships; maps each record onto the join triple.
  The alignment surface when the RFE is approved is this loader alone.
- `AttestationManifestAnalysis` — per-symbol joins, deterministically
  ordered; `ManualAnalysisMain --attestation` /
  `--attestation-output` wires the trigger.
- Static fixtures under `src/test/resources/attestation/`: the example
  manifest (both R1 relationships) and the byte-pinned golden output
  (S17, sootup lane — fact IDs hash relative paths, so the golden is
  machine-independent). Cells M1-M8 cover loader validation and
  manifest-level determinism; mutation receipt (k) pins the ordering.
- Gates after the extension: adapter-test **898** (floor raised
  889 → 898), java-lint PASS (a PreserveStackTrace finding on the
  first loader draft was refactored away by moving validation out of
  the record constructor), evidence-validate pass.

- CodeRabbit round 2 (scope-extension commits): 1 Minor — a missing or
  explicit-null `relationship` hit `Set.of(...).contains(null)`, which
  throws NPE and bypasses the validation message (and the CLI's
  catch). **Addressed red-first in CODERABBIT_83_3**: null-checked
  before the lookup; M3 extended with omitted and explicit-null cells
  (both red under the pre-fix NPE). Gates re-run green at 898.

## Residuals

- Signature-less in-edges at overloaded nodes are followed unqualified
  with `descriptorStatus: unconfirmed` — the documented
  over-approximation (PLAN-83 round 1 finding 1); a strict consumer
  filters on `descriptorStatus`.
- The descriptor-unknown uniqueness gate accepts the same bound the
  existing link grammar accepts (`exactTargets.size() == 1`).
- No admitted framework family emits `targetDescriptor` today; the
  confirmed/contradicted framework-start and root branches are
  forward-compat rules pinned by hand-built cells (S8, S15, S15b).
