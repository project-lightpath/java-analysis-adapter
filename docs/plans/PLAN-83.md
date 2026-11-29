# PLAN-83 — Attestation-manifest to start-node join (ADR-0057)

Issue: project-lightpath/java-analysis-adapter#83
Driver: ADR-0057 signed public-symbol attestations (gist
d5c489e4d4f4ef13a1cafc20eaf225ba / lightwell/architecture !154; fetched and
read 2026-11-28). Design precedent: RESOLUTION-41 "Reverse chain delivered".
Branch: `issue-83-attestation-join` from `origin/main` @ `075c94d`.

## Problem

The adapter emits fact sets (provider + framework, certainty per fact); the
consumer (VPE) assembles "given a public symbol, walk to entrypoints".
RESOLUTION-41 verified the edge grammar is reverse-chain-complete
(`SimpleJpaRepository#save` ←(definite, delegated_implementation)
`AccountRepository#save` ←(possible, declared_invokes) `AccountService#create`
←(definite, invokes) `AccountController#create` ← HTTP route) and recorded
that the attestation start node (class+method+descriptor) can join this
grammar without redesign — designed, never implemented. This issue builds
that join: an ADR-0057 attestation symbol resolves against the emitted
`SemanticCallFacts`, and the reverse chain to an entrypoint root is answerable
with per-edge certainty, abstaining on no-match and ambiguous match.

## Preflight evidence (probe, 2026-11-28)

Scratch probe `AttestationJoinProbeTest` (in-tree only while spiking, deleted
before RED; captured log at system temp
`/var/folders/.../T/opencode/probe-run.log`, not committed). Fixture: the
#41 chain plus a `@RestController` route root and a second call site of
`save` (fan-in), compiled with the SootUp lane. Findings, all line-cited in
the log:

1. **The chain joins end-to-end over emitted facts.** Provider facts carry
   `calleeSignature` (JVM descriptor) on every call edge:
   `sootup-declared-f8f1b1eb` (callee `demo.AccountRepository#save`,
   `calleeSignature (Ljava/lang/Object;)Ljava/lang/Object;` — the contract
   erasure, not the site's static type), `sootup-call-e828708e`
   (DEFINITE invokes into `AccountService#create`). The delegation fact
   `spring-data-delegation-...-save-bac23b7d5b69a988` has caller
   `demo.AccountRepository#save`, callee
   `org.springframework.data.jpa.repository.support.SimpleJpaRepository#save`,
   certainty definite. The route fact
   `spring-boot-route-demo-accountcontroller-create-get-accounts-...` has
   callee `demo.AccountController#create`, relationshipType
   `framework_entrypoint`.
2. **Descriptor evidence is family-asymmetric.** Provider call edges always
   carry `calleeSignature` (`SemanticCallFacts.Evidence.sootup` 6-arg
   overload, SemanticCallFacts.java:106-119). Framework delegation facts
   carry only `repositoryMethod` (bare name for guaranteed methods, source
   signature for declared ones), `repositoryContract`, `backingTarget` — no
   JVM descriptor. Route/entrypoint and generated_implementation facts carry
   no descriptor. `targetDescriptor` appears on none of this scan's facts
   (it exists in the grammar for other families via
   `JavaAnalysisAdapter.targetDescriptorsMatch`, JavaAnalysisAdapter.java:274-282).
3. **Fan-in is real and benign**: two `declared_invokes` facts
   (`AccountService#create`, `OtherService#touch`) share callee
   `demo.AccountRepository#save` + the same `calleeSignature`. Multiple
   facts, ONE target identity — the reverse-reachability answer must report
   both branches, not abstain.
4. **Abstained facts are name-unmatchable or misleading**:
   `dependency_injection` UNRESOLVED with callee `AccountService#<unresolved-bean>`
   — the non-abstained filter (certainty != UNRESOLVED, the existing
   `links()` grammar, JavaAnalysisAdapter.java:310) excludes them.
5. **The guaranteed-method contract table is name-keyed**
   (`SPRING_DATA_GUARANTEED_CONTRACT_METHODS`,
   SourceMetadataScannerFrameworkLayer00.java:242-258;
   `RepositoryMethod.identity()` is the bare name for guaranteed methods,
   SourceMetadataScannerState.java:548). No stored JVM descriptors: a
   descriptor-exact join on delegation targets cannot be derived from the
   table today.
6. **The overload-collision hazard is real at intermediate hops.** An app
   that declares `int save(Account, int)` alongside the inherited
   `save(S)` gets a second `declared_invokes` edge
   (`(Ldemo/Account;I)I`) whose delegation does NOT target
   `SimpleJpaRepository#save`. A walk that name-matches intermediate hops
   would fabricate a branch into `SimpleJpaRepository#save`. Probe basis:
   the `unrelatedOverloadDoesNotDowngradeCrud` cell
   (SpringDataDelegationLadderTest.java:94-105) proves declared overloads
   are separate RepositoryMethods with separate delegation facts.
7. **ADR-0057 shapes the input.** Each impacted symbol carries a fully
   qualified name, kind, and "a disambiguator where overloads or
   same-name definitions exist" — the Java profile disambiguator is the
   JVM descriptor; it is CONDITIONAL, not always present.
   `mappingStatus` is consumer-derived; empty/unresolved is never
   "unaffected". The signature covers symbol identity, NOT reachability.
8. **The JSON surface** (SemanticCallFactsJsonWriter, schemaVersion 0.1.0)
   carries callee/calleeSignature/status per fact — a naive consumer join
   is possible, but the ladder rules (abstained exclusion, family asymmetry,
   hop-uniqueness, erasure dialect) are not in the JSON.

## Decisions (the issue's three open DECISIONS)

### D1 — Join contract form

`AttestationSymbol(className, methodName, descriptor)` — binary FQCN with
`$` nesting (the `JvmBinaryNames`/`MethodSymbol.displayName` grammar
`owner#name`), JVM method descriptor
(`(Ljava/lang/Object;)Ljava/lang/Object;` dialect, identical to
`MethodSymbol.descriptor()` / `calleeSignature`). `descriptor` is OPTIONAL
(ADR-0057's conditional disambiguator); `className`/`methodName` required
non-blank (validation mirroring `RouteSelectionCriteria`).

The join resolves the symbol to START EDGES over non-abstained facts
(certainty != UNRESOLVED, the existing grammar's filter):

- **Provider facts** (callee == displayName): descriptor-present attestation
  requires `calleeSignature == descriptor` (confirmed start edge);
  signature-present facts with a different descriptor are
  descriptor-contradicted (not start edges; listed in the result for
  visibility); signature-absent provider facts join as **unconfirmed**
  start edges (the 5-arg `Evidence.sootup` overload emits no signatures —
  the gap must be visible, never silent).
- **Framework facts** (callee == displayName): join as **unconfirmed** start
  edges (descriptor unverifiable from emitted evidence, finding 2/5), except
  facts carrying `targetDescriptor` evidence, which are confirmed or
  contradicted by exact comparison (the existing
  `targetDescriptorsMatch` grammar).
- **mappingStatus** (ADR-0057 vocabulary, consumer-derived by THIS join):
  - `matched` — at least one start edge (confirmed or unconfirmed);
    chains reported with per-edge certainty.
  - `no_match` — zero non-abstained facts name-match, OR every name-match
    is descriptor-contradicted (the attested overload is not in the fact
    sets; the contradicted signatures are listed — never a silent empty).
  - `ambiguous` — descriptor-absent attestation whose displayName matches
    ≥2 distinct `calleeSignature` values among non-abstained provider
    facts (cannot disambiguate; abstain, list the signatures). This is the
    reachable ambiguity cell; with a descriptor present, provider matching
    is exact by construction and fan-in (finding 3) is NOT ambiguity —
    multiple facts sharing one identity are multiple branches.

### D2 — Ownership: adapter-owned query API

**Adapter-owned.** The join is a pure query over the emitted
`SemanticCallFacts` (no re-scan, no new scanner machinery), exposed as a
new production class over the public surface
(`providerFacts()`/`frameworkFacts()`/`Fact` records). Evidence:

- The rgctl adjudication (2026-11-21,
  `analysis/java-callgraph-adjudication/report.md`) kept the delegation
  ladder adapter-owned for the same structural reason: ladder semantics
  (abstained exclusion, family asymmetry, uniqueness gates) are
  certainty-ladder policy — the repo's primary contract — and a consumer
  reimplementation drifts silently. Findings 2/4/6 are exactly the rules a
  JSON-only consumer would get wrong (name-only delegation joins,
  abstained `<unresolved-bean>` callees, hop overload-collisions).
- The alternative (consumer-side join over emitted JSON) was probed
  (finding 8): the JSON carries the raw attributes but none of the rules;
  a correct consumer join would re-implement this ladder outside its
  owner. Rejected.
- The query takes ONLY (className, methodName, descriptor) — no signature,
  no verification input. Structural signature-trust isolation: the join
  cannot leak signature trust into chain certainty because it never sees
  signature material (ADR-0057: the signature covers symbol identity, not
  reachability; pinned by a test asserting identical output for the same
  triple regardless of caller).

### D3 — Provenance/certainty passthrough

- Every chain edge carries the underlying fact's certainty,
  relationshipType, factSet, factId — never upgraded, never merged. A
  definite-only chain and a chain containing possible edges are DIFFERENT
  answers: each chain carries `allEdgesDefinite` as a first-class field.
- The start edge carries `descriptorStatus` (confirmed | unconfirmed); the
  chain's claim is qualified accordingly, never silently.
- `unterminated` branches (dead ends without an entrypoint root, e.g. the
  `spring-data-proxy:` generated_implementation caller) and `ambiguous`
  hops are reported, not dropped (the incomplete-scan-visibility doctrine).

## Design

### Walk semantics (reverse reachability)

- Node identity: (displayName, descriptor-or-unknown). The start node's
  descriptor is the attestation's (or unknown when absent). Each hop's node
  descriptor is the incoming edge's `callerSignature` when present.
- **Hop matching rule** (closes the finding-6 fabrication hazard): at a
  node, candidate in-edges are non-abstained facts with callee == node
  displayName, grouped by `calleeSignature`:
  - node descriptor known → take the matching group only;
  - node descriptor unknown (arrived via a descriptor-less edge, e.g. a
    delegation fact's caller) → proceed only when the groups collapse to
    ONE distinct signature (the link-grammar uniqueness precedent,
    `attachExactProviderIdentities` exactTargets.size() == 1,
    JavaAnalysisAdapter.java:266-268); otherwise the branch abstains as an
    `ambiguous_hop` with the signatures listed.
- **Termination**: a node that is the callee of a `framework_entrypoint`
  fact terminates the chain at that root (route selectionCriteria, main,
  listener, scheduled — RESOLUTION-84's roots all use this
  relationshipType). Branches that exhaust facts without a root are
  reported `unterminated`. Cycles: visited-set per chain walk; a repeated
  (displayName, descriptor) node stops the branch, reported as a cycle
  termination — no infinite expansion, no silent truncation.
- Chains are the root-terminated paths; `unterminated` branches ride
  along on the result. Output is deterministically ordered (sorted by fact
  id then edge order) — the byte-stability discipline of the JSON writer.

### Result shape (JSON-serializable, mirrors the hand-built-map writer style)

```
AttestationReverseChain {
  attestation { className, methodName, descriptor, displayName }
  mappingStatus: matched | no_match | ambiguous
  detail                        // reasons, contradicted/ambiguous signatures
  chains [ {
    edges [ { factId, factSet, relationshipType, caller, callee,
              certainty, calleeSignature?, descriptorStatus? } ]
    allEdgesDefinite: boolean
    root { factId, caller }     // e.g. "external HTTP GET /accounts"
  } ]
  unterminated [ { edges..., reason } ]
}
```

### Files

- New: `src/main/java/.../AttestationSymbol.java` (input record),
  `AttestationReverseChainQuery.java` (join + walk, one seam),
  `AttestationReverseChain.java` (result records + Jackson-free writer
  method mirroring `SemanticCallFactsJsonWriter`'s hand-built maps).
- New test: `AttestationReverseChainQueryTest` (default lane, source-only
  fixtures where possible) + one `@Tag("sootup")` end-to-end cell
  replicating the probe chain (compiled fixture, real descriptors).
- Touched: `Makefile` (SurefireTestCounter floor 849 → observed), nothing
  else in production. No edits under `spike/`. No edits to existing tests.

## Test matrix (equivalence classes from the grammar, not examples)

Start-edge resolution (S-cells):
- S1 chain end-to-end (sootup lane): attestation
  `SimpleJpaRepository#save` + `(Ljava/lang/Object;)Ljava/lang/Object;`
  → matched; chain edges definite(delegation) → possible(declared_invokes)
  → definite(invokes) → root route; `allEdgesDefinite` false; both fan-in
  branches present.
- S2 descriptor-contradicted: attestation names `save` with a descriptor
  no fact carries → no_match, contradicted signatures listed.
- S3 no name-match → no_match (empty chains, detail names the symbol).
- S4 descriptor-absent + unique signature → matched, unconfirmed start.
- S5 descriptor-absent + two distinct signatures → ambiguous, abstain.
- S6 abstained-fact exclusion: an UNRESOLVED fact with a matching callee
  is not a start edge (source-only fixture with an abstained DI fact).
- S7 unconfirmed framework start: delegation-fact start edge carries
  descriptorStatus unconfirmed; certainty passthrough unchanged.
- S8 `targetDescriptor`-carrying framework fact: confirmed vs contradicted.
- S9 signature-absent provider fact (5-arg Evidence) → unconfirmed start,
  visible.
- S10 input validation: blank class/method rejected; blank descriptor
  allowed (conditional disambiguator).

Walk semantics (W-cells):
- W1 hop descriptor filtering: node descriptor known → only the matching
  signature group (the overload edge is NOT followed).
- W2 hop uniqueness: node descriptor unknown + one distinct signature →
  proceed; two distinct → ambiguous_hop branch abstention, listed.
- W3 entrypoint termination at route / main / listener roots (three cells).
- W4 unterminated branch (spring-data-proxy caller) reported.
- W5 cycle: A→B→A walk stops, reported as cycle.
- W6 per-edge certainty passthrough + allEdgesDefinite true vs false
  (definite-only chain is a distinct answer).
- W7 signature-trust isolation: same triple, different construction path →
  identical result (structural: no signature input exists).
- W8 determinism: two queries on equal facts → identical JSON bytes.

## TDD sequencing and gates

- RED_83: all cells above failing (the query class may appear as a
  behavior-neutral compile stub, documented in the commit message).
- GREEN_83: minimal implementation at one seam
  (`AttestationReverseChainQuery`).
- EVIDENCE_83: RESOLUTION-83.md with probe receipts, mutation pins (at
  minimum: drop the non-abstained filter → S6 red; drop the hop-uniqueness
  gate → W2 red; drop descriptor filtering → W1 red; collapse
  allEdgesDefinite → W6 red), gates re-run.
- Gates after every commit: `make adapter-test` (floor 849, raise to
  observed), `make java-lint` (0 findings; #64 caveat: local JDK 27 vs
  CI JDK 17 GodClass — verify on helios08 with ~/jdk17 if PMD measures a
  MODIFIED file differently), `make evidence-validate`.

## Out of scope

- New entrypoint kinds (#94 backlog); the VPE's own traversal;
  attestation-manifest parsing, signature verification, digest binding
  (ADR-0057 producer/publisher work); `mappingStatus`/`evidenceStatus`
  beyond the join's own vocabulary; new descriptor machinery on framework
  emissions (the unconfirmed bucket is the honest representation of
  finding 2/5 — adding descriptors to delegation facts is a follow-up if
  an owner needs confirmed delegation starts).

## Risks / residuals

- Name-only intermediate matching when the incoming edge lacks
  `callerSignature` AND candidate groups collapse to one signature is an
  accepted over-approximation (documented; the unique-signature gate is
  the same bound the existing link grammar accepts).
- The result's `unconfirmed` start edges answer the symbol NAME at
  descriptor-less families; a strict-descriptor consumer filters on
  `descriptorStatus` (stated in the result contract, not silently).
