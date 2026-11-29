# PLAN-83 — Attestation-manifest to start-node join (signed public-symbol attestation RFE)

Issue: project-lightpath/java-analysis-adapter#83
Driver: the signed public-symbol attestation RFE (gist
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
that join: an attested public symbol resolves against the emitted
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
7. **The attestation RFE shapes the input.** Each impacted symbol carries a fully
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
(the RFE's conditional disambiguator); **null and blank are normalized
to absent at construction** (round 4 finding 2 — a blank must not
descriptor-contradict every fact; it means "no disambiguator", the S4/S5
semantics); `className`/`methodName` required non-blank AND `#`-free
(round 3 finding 3 — load-bearing: displayName is
`className#methodName`; validation mirrors `RouteSelectionCriteria`'s
blank rejection plus this grammar guard).

The join resolves the symbol to START EDGES over non-abstained facts
(certainty != UNRESOLVED, the existing grammar's filter), with an explicit
**family disposition table** (review round 1 finding 3 — the existing link
grammar already excludes some families from identity joins and the
attestation join must not silently diverge):

| relationshipType | Start edge / hop? | Reason |
|---|---|---|
| `invokes`, `declared_invokes`, `interface_dispatch`, `service_loader`, `callback` | yes | provider call edges, signature-carrying (`ProviderFactNormalizer.sootupEvidence` always emits `callerSignature`/`calleeSignature`; `callback` is the lambda-caller arm of `SootUpCallGraphExtractor.relationshipType`, first-class in the existing grammar — round 8 finding 1) |
| `delegated_implementation`, `generated_implementation` | yes | the #41 chain grammar (signature-less; unqualified, see hop rule) |
| `framework_entrypoint` | termination only | the root treatment (`attachExactProviderIdentities` passes them through) |
| `lifecycle_callback` | termination only (round 9 finding 1) | the caller is the synthetic non-method `"Spring Boot application lifecycle"` / `"Spring ApplicationContext"` (BoundedFrameworkModelSpringFacts.java:340) — entrypoint-shaped root, same treatment as `framework_entrypoint`; POSSIBLE when bean metadata observed, UNRESOLVED otherwise |
| `reflection` | no — excluded, listed in detail | mirrors the existing grammar's unconditional exclusion (JavaAnalysisAdapter.java:262) even though javac-proven reflection facts can be DEFINITE — consistency with the owner grammar over per-fact re-litigation |
| `proxy_dispatch` | no — excluded, listed in detail | mirrors the existing grammar's exclusion for non-proxy joiners |
| `dependency_injection` | no — excluded, listed in detail | synthetic non-method nodes (`spring:injection:Owner#member(type)` callers, `Type#<init>` bean callees) — bean-wiring claims, not method calls |

Excluded-by-policy name-matches are listed in the result `detail` — a
policy exclusion is visible, never silent.

- **Provider facts** (callee == displayName): descriptor-present attestation
  requires `calleeSignature == descriptor` (confirmed start edge);
  signature-present facts with a different descriptor are
  descriptor-contradicted (not start edges; listed in the result for
  visibility). Production provider call facts always carry both signatures
  (`ProviderFactNormalizer.sootupEvidence`); signature-absent evidence is
  handled defensively as an **unconfirmed** start edge (round 1 finding 6:
  the `Evidence.sootup` 5-arg factory is dead code — the defensive cell is
  robustness, not a production gap).
- **Framework facts** (callee == displayName): join as **unconfirmed** start
  edges (descriptor unverifiable from emitted evidence, finding 2/5). No
  ADMITTED framework family currently emits `targetDescriptor` (round 2
  finding 1: it appears only on DI/proxy/reflection families, all
  excluded by the disposition table), so confirmed/contradicted framework
  starts are exercised via hand-built facts only (S8) — kept as a
  forward-compat rule restricted to admitted families.
- **mappingStatus** (RFE vocabulary, consumer-derived by THIS join):
  - `matched` — at least one start edge (confirmed or unconfirmed), OR a
    zero-hop entrypoint attestation (round 3 finding 1, option b: an
    attestation naming a non-abstained `framework_entrypoint` OR
    `lifecycle_callback` callee (round 11 finding 1) — precisely
    the RFE's `public_entry_point` relationship — yields
    `matched` with a root-only chain: `edges: []`, the entrypoint fact as
    root, `allEdgesDefinite` vacuously true, `definite` = root certainty
    definite). **Composition (round 4 finding 1): the two are not
    either/or — the result carries a root-only chain for EVERY
    non-abstained entrypoint fact matching the attested callee (multiple
    routes to one handler = multiple root-only chains, the fan-in
    doctrine), PLUS the ordinary walked chains from every admitted
    in-edge of that callee (W9's sibling rule); nothing is
    short-circuited.** Pinned by S12b. Chains reported with per-edge
    certainty.
  - `no_match` — zero non-abstained facts name-match, OR every name-match
    is descriptor-contradicted or excluded-by-policy (the attested overload
    is not in the fact sets; the contradicted signatures and exclusions
    are listed — never a silent empty). Abstained-only name-matches are
    listed in `detail` as `abstained` (round 1 finding 9: "adapter saw it
    and abstained" is a different answer than "symbol absent").
  - `ambiguous` — descriptor-absent attestation whose displayName matches
    ≥2 distinct target identities among non-abstained ADMITTED facts
    (provider `calleeSignature` values; framework `targetDescriptor`
    values where an admitted family carries them — round 2 finding 1).
    **Precedence: `ambiguous` dominates `matched`** (round 2 finding 3) —
    a descriptor-absent attestation with both an unconfirmed start-edge
    candidate and ≥2 distinct identities abstains; the abstention doctrine
    picks the safe direction. Pinned by S5b. With a descriptor present,
    provider matching is exact by construction and fan-in (finding 3) is
    NOT ambiguity — multiple facts sharing one identity are multiple
    branches.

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
  signature material (the RFE: the signature covers symbol identity, not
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
- **Hop matching rule** (round 1 finding 1 — three explicit buckets, no
  silent drops): at a node, candidate in-edges are non-abstained,
  non-excluded facts with callee == node displayName, partitioned:
  - *signature-carrying* (`calleeSignature` present): node descriptor
    known → take only the matching group; node descriptor unknown
    (arrived via a signature-less edge) → proceed only when the
    signatures collapse to ONE distinct value (the link-grammar
    uniqueness precedent, `attachExactProviderIdentities`
    exactTargets.size() == 1, JavaAnalysisAdapter.java:266-268);
    otherwise the branch abstains as an `ambiguous_hop` with the
    signatures listed.
  - *signature-less* (framework families — delegation callers,
    generated_implementation): followed as **unqualified
    branches** carrying `descriptorStatus: unconfirmed`. Entrypoint
    in-edges are NOT in this bucket — they are consumed exclusively by
    the termination rule (round 2 finding 2; following one would walk to
    the synthetic non-method caller `external HTTP GET /path`). This is a
    documented over-approximation (round 1 finding 1): the finding-6
    overload-collision hazard is closed for signature-carrying edges
    only; a signature-less edge at an overloaded node cannot be
    descriptor-filtered and is marked unconfirmed rather than silently
    dropped or silently trusted.
  - *`targetDescriptor`-only*: used for START-edge confirmation only
    (S8); as a hop in-edge it is treated as signature-less (round 3
    finding 4 — no admitted family emits it today; forward-compat kept
    minimal and stated).
- **Termination** (round 1 finding 5; round 10 finding 2): a node that is
  the callee of a non-abstained `framework_entrypoint` OR
  `lifecycle_callback` fact terminates THAT BRANCH at the root; the
  node's other in-edges still produce sibling branches (a route handler
  also invoked by application code yields both the root chain and the
  sibling chains — no silent drop). Abstained (UNRESOLVED) roots —
  entrypoint or lifecycle — are excluded by the non-abstained filter, so
  such roots surface as `unterminated` with the abstained root listed —
  the safe direction, pinned by a cell. Branches that end without a root
  are reported `unterminated` with a reason: `no_entrypoint_reached`
  (fact exhaustion), `ambiguous_hop` (hop abstention, signatures in the
  entry), `cycle` (round 13 finding 1). Cycles: visited-set per
  chain walk; a repeated (displayName, descriptor) node stops the branch,
  reported as a cycle termination — no infinite expansion, no silent
  truncation.
- **displayName dialect note** (round 1 finding 7): provider spellings
  come from Soot binary names (`demo.Outer$Inner#m`); framework spellings
  come from the source index, where some families decline nested types
  (routes: `JavaAnalysisAdapterTest` asserts nested routes do not emit)
  and others emit `$`-nested declaring types (#84 N-cells). The join uses
  each family's exact emitted spelling — no normalization layer — and the
  boundary cells below pin the actual behavior empirically; divergence
  between families on one symbol is listed in `detail`, not reconciled.
- Chains are the root-terminated paths; `unterminated` branches ride
  along on the result. Output is deterministically ordered (sorted by fact
  id then edge order) — the byte-stability discipline of the JSON writer.

### Result shape (JSON-serializable, mirrors the hand-built-map writer style)

```
AttestationReverseChain {
  attestation { className, methodName, descriptor, displayName }
  mappingStatus: matched | no_match | ambiguous
  detail                        // reasons, contradicted/ambiguous signatures,
                                // excluded-by-policy and abstained name-matches
  chains [ {
    edges [ { factId, factSet, relationshipType, caller, callee,
              certainty, calleeSignature?, descriptorStatus? } ]
    allEdgesDefinite: boolean
    definite: boolean            // allEdgesDefinite AND root certainty definite
    root { factId, caller, certainty, relationshipType,
           descriptorStatus }    // round 4 finding 3 + round 7 finding 1:
                                 // keyed on the TERMINAL NODE's descriptor
                                 // knowledge vs the root fact's signature
                                 // evidence — unconfirmed whenever the root
                                 // fact is signature-less AND any descriptor
                                 // is in play (the attestation's or the
                                 // terminal node's arrived descriptor);
                                 // confirmed only when no descriptor is in
                                 // play or the root fact's signature
                                 // evidence matches
  } ]
  unterminated [ { edges..., reason } ]   // branches that end without a
                                          // root, by reason:
                                          // no_entrypoint_reached (fact
                                          // exhaustion), ambiguous_hop
                                          // (signatures listed in the
                                          // entry), cycle (round 13
                                          // finding 1)
}
```

`root.certainty` is carried explicitly (round 1 finding 2): entrypoint
roots are never DEFINITE from real emissions today (routes and #84 roots
are POSSIBLE-or-UNRESOLVED; the route machinery reserves the DEFINITE
slot for registration metadata it does not yet carry) — the definite-root
answer is exercised via hand-built facts only (round 2 finding 5), so a
chain's terminal claim is bounded by the root fact's own certainty —
`definite` on the chain is true only when every edge AND the root are
definite; a definite-only chain to a possible root is a different answer
than a definite-only chain to a definite root, and neither is conflated
with a chain containing possible edges.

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
  → matched. Complete pinned inventory (round 3 finding 2):
  `chains` = exactly one root chain — edges definite(delegation,
  unconfirmed start) → possible(declared_invokes) → definite(invokes),
  root = route fact (possible, `external HTTP GET /accounts`);
  `allEdgesDefinite` false, `definite` false, root
  `descriptorStatus` unconfirmed (round 7 finding 1: descriptor in play,
  signature-less route root);
  `unterminated` = exactly two branches — the `OtherService#touch`
  fan-in branch (declared_invokes possible edge, then no further facts:
  reason `no_entrypoint_reached`) and the
  `spring-data-proxy:demo.AccountRepository` signature-less
  generated_implementation branch (reason `no_entrypoint_reached`).
- S12 zero-hop entrypoint attestation (round 3 finding 1): attestation
  naming `demo.AccountController#create` → matched, one root-only chain
  (`edges: []`, route root), `allEdgesDefinite` true, `definite` false
  (possible root), root `descriptorStatus` unconfirmed (descriptor
  present, route fact signature-less).
- S12b zero-hop × application in-edge (round 4 finding 1): the same
  handler also invoked by application code → the root-only chain AND the
  walked sibling chains all present.
- S12c zero-hop, descriptor absent (round 5 finding 2): root
  `descriptorStatus` confirmed (the vacuous branch).
- S12d zero-hop on a non-abstained `lifecycle_callback` callee
  (round 11 finding 1): `matched`, root-only chain, root certainty per
  the lifecycle fact (POSSIBLE when bean metadata observed), root
  `descriptorStatus` per the descriptor-in-play rule.
- S13 hand-built definite chain (round 5 finding 1): definite edges +
  definite root (hand-built facts — no production family reaches a
  definite root today) → `allEdgesDefinite` true AND `definite` true.
- S2 descriptor-contradicted with NO other name-match (precondition pinned,
  round 1 finding 8): attestation names `save` with a descriptor no
  non-abstained, non-excluded fact carries and no framework fact
  name-matches → no_match, contradicted signatures listed.
- S2b contradiction × matched composition (round 6 finding 1): one
  provider edge contradicts (different descriptor) while another
  name-match admits a start edge (same attested descriptor, or a
  framework unconfirmed start) → `matched` with the start edge per its
  own status AND the contradicted signature listed in `detail` — nothing
  short-circuited.
- S3 no name-match → no_match (empty chains, detail names the symbol).
- S4 descriptor-absent + unique identity → matched, unconfirmed start.
- S5 descriptor-absent + two distinct identities among ADMITTED facts →
  ambiguous, abstain (hand-built-facts cell; no admitted framework family
  carries `targetDescriptor` today — round 2 finding 1).
- S5b ambiguous-dominates-matched (round 2 finding 3): descriptor-absent
  attestation with both an unconfirmed start-edge candidate AND two
  distinct identities → `ambiguous`, not `matched`.
- S6 abstained-fact exclusion AND visibility: an UNRESOLVED fact with a
  matching callee is not a start edge and is listed in `detail` as
  abstained (round 1 finding 9).
- S6b abstained × matched composition (round 7 finding 2): an admitted
  start edge coexists with the abstained name-match → `matched`, the
  abstained fact still listed in `detail`.
- S7 unconfirmed framework start: delegation-fact start edge carries
  descriptorStatus unconfirmed; certainty passthrough unchanged.
- S8 `targetDescriptor`-carrying ADMITTED framework fact (hand-built —
  forward-compat, no production family emits it): confirmed vs
  contradicted.
- S9 defensive signature-absent evidence (robustness cell, not a
  production gap — round 1 finding 6) → unconfirmed start, visible.
- S10 input validation: blank class/method rejected; blank descriptor
  allowed (conditional disambiguator).
- S11 excluded-by-policy families: reflection / proxy_dispatch /
  dependency_injection name-matches produce no start edge and are listed
  in `detail` (round 1 finding 3).
- S11b excluded × matched composition (round 7 finding 2): an admitted
  start edge coexists with the excluded name-match → `matched`, the
  exclusion still listed in `detail`.
- S14 walked-chain root descriptorStatus, descriptor-absent variant
  (round 7 finding 1): descriptor-absent attestation whose walk arrives
  at the terminal node with a known descriptor (last edge's
  `callerSignature`) and a signature-less route root → root
  `descriptorStatus` unconfirmed (a descriptor is in play).
- S15 hand-built root confirmed-by-signature-match (round 14 finding 1):
  a hand-built root fact whose `targetDescriptor` evidence matches the
  in-play descriptor → root `descriptorStatus` confirmed (unreachable
  from real emissions today, same hand-built discipline as S8/S13).
- S15b hand-built root signature-mismatch (round 15 finding 1): a
  hand-built root fact whose `targetDescriptor` evidence differs from
  the in-play descriptor → root `descriptorStatus` unconfirmed, and the
  branch STILL terminates at that root (termination is not withdrawn on
  mismatch — pinned, not inferred).

Walk semantics (W-cells):
- W1 hop descriptor filtering: node descriptor known → only the matching
  signature group (the overload edge is NOT followed).
- W2 hop uniqueness: node descriptor unknown + one distinct signature →
  proceed; two distinct → ambiguous_hop branch abstention, listed.
- W3 entrypoint termination at route / main / listener /
  lifecycle_callback roots (four cells); root certainty carried
  (round 1 finding 2).
- W3b lifecycle_callback termination (round 9 finding 1): a
  `CommandLineRunner#run`-style node reached by the walk terminates at
  the POSSIBLE lifecycle root (signature-less → root `descriptorStatus`
  unconfirmed); the UNRESOLVED-metadata variant maps to the W10
  abstained-root treatment; a zero-hop attestation on the lifecycle
  callee composes per S12 (root-only chain, S12 semantics) and is
  `matched` per D1 (round 11 finding 1) — pinned as its own S-cell
  (S12d), not only inside this W-cell.
- W4 unterminated branch (spring-data-proxy caller) reported.
- W5 cycle: A→B→A walk stops, reported as cycle.
- W6 per-edge certainty passthrough + `allEdgesDefinite` vs `definite`
  (root-bounded) — definite-only chain, possible-root chain, and
  possible-edge chain are three distinct answers (round 1 finding 2).
- W7 signature-trust isolation: same triple, different construction path →
  identical result (structural: no signature input exists).
- W8 determinism: two queries on equal facts → identical JSON bytes.
- W9 termination ends ONE branch: an entrypoint callee with sibling
  application in-edges yields root chain AND sibling chains (round 1
  finding 5).
- W10 abstained entrypoint root: chain surfaces `unterminated` with the
  abstained root listed (round 1 finding 5).

Boundary cells (round 1 finding 7, AGENTS.md boundary discipline — red-first
assertions pinned here; the descriptor spellings below are the exact
`MethodSymbol.descriptor()` dialect the probe observed as
`calleeSignature`):
- B1 nested `$` owner (`demo.Outer$Inner#m`): provider vs framework
  spelling divergence listed in `detail`, not reconciled.
- B2 empty and primitive-only descriptors: a hand-built provider edge
  with `MethodSymbol("demo.X", "tick", "()V")` joins an attestation with
  descriptor `()V` (exact string identity; asserts no descriptor parsing
  occurs in the join).
- B3 array/primitive descriptors: `([Ljava/lang/String;IJ)V`-style
  descriptor round-trips as exact string identity on a hand-built edge.
- B4 `<init>` and `lambda$` callers as intermediate nodes: hand-built
  edges with callers `MethodSymbol("demo.Bridge", "lambda$audit$0",
  "()V")` and `("demo.X", "<init>", "()V")` — assert they are ordinary
  walkable nodes (displayName `demo.Bridge#lambda$audit$0`), hop
  descriptor taken from `callerSignature`, no special-casing; the
  lambda-caller edge MUST be built with `relationshipType: "callback"`
  (round 8 finding 1 — the real emission arm for lambda callers, not
  `invokes`, so the family is exercised).
- B5 exact-boundary displayName (single-char class and method names;
  assert the validation rejects a className containing `#` and a
  methodName containing `#`).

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
  (attestation-RFE producer/publisher work); `mappingStatus`/`evidenceStatus`
  beyond the join's own vocabulary; new descriptor machinery on framework
  emissions (the unconfirmed bucket is the honest representation of
  finding 2/5 — adding descriptors to delegation facts is a follow-up if
  an owner needs confirmed delegation starts).

## Scope amendment (2026-11-29, post-review — issue #83 scope extension)

The issue scope was extended after the CodeRabbit loop closed: the
adapter provides and **ingests an attestation manifest that triggers
the analysis**. Delivered on top of the reviewed design, same TDD
discipline (RED_83 scope-extension commit `a994a16`):

- `AttestationManifest` — the adapter-owned dialect, RFE
  R1-shaped symbol records (kind, FQN, disambiguating descriptor,
  language, relationship), loaded from a file. Validation: non-empty
  symbol set (never "nothing affected"), method-kind only (class-level
  symbols are not a join target), Java only, both R1 relationships
  accepted. Kind and language are Java-profile-inferable and optional;
  the descriptor is the conditional disambiguator. When the RFE's Java
  profile is approved, the alignment surface is this loader alone —
  the join and walk do not change.
- `AttestationManifestAnalysis` — one join per manifest symbol over
  the analyzed fact sets, deterministically ordered (displayName, then
  descriptor); abstaining answers included.
- `ManualAnalysisMain --attestation=<manifest>
  --attestation-output=<path>` — the manifest triggers the attestation
  analysis over the same scan; the facts output is unchanged.
- Static fixtures: `src/test/resources/attestation/
  example-attestation-manifest.json` (the example manifest, carrying
  both R1 relationships) and `expected-attestation-analysis.json` (the
  byte-pinned golden output — fact IDs are path-independent: they hash
  relative source paths + descriptors + lines). S17 asserts byte
  equality end-to-end; mutation receipt (k) pins the deterministic
  ordering. Cells M1-M8 cover the loader and its validation.
- Still producer-side and out of scope (RFE deferred): signing,
  subject/artifact digest binding, publication, coverageStatus.

## Risks / residuals

- Name-only intermediate matching when the incoming edge lacks
  `callerSignature` AND candidate groups collapse to one signature is an
  accepted over-approximation (documented; the unique-signature gate is
  the same bound the existing link grammar accepts).
- Signature-less in-edges at overloaded nodes are followed unqualified
  with `descriptorStatus: unconfirmed` (round 1 finding 1) — the honest
  representation of the family asymmetry; a strict consumer filters on
  `descriptorStatus`.
- The result's `unconfirmed` start edges answer the symbol NAME at
  descriptor-less families; a strict-descriptor consumer filters on
  `descriptorStatus` (stated in the result contract, not silently).

## Plan review record

- Round 1 (adversarial, Engram-grounded subagent): 9 findings (2 HIGH,
  5 MAJOR, 2 MINOR), all addressed above — (1) HIGH hop rule undefined for
  signature-less in-edges: three-bucket rule added, finding-6 closure
  claim retracted to signature-carrying edges; (2) HIGH root certainty
  dropped: `root.certainty` + chain `definite` added, W6 re-scoped;
  (3) MAJOR family disposition table added (reflection/proxy_dispatch/DI
  excluded-by-policy with visibility, S11); (4) MAJOR ambiguous cell counts
  framework `targetDescriptor` identities; (5) MAJOR termination
  ends-one-branch + abstained-root cells (W9/W10); (6) MAJOR S9 premise
  corrected (dead-code factory; robustness cell); (7) MAJOR displayName
  dialect note + B1-B5 boundary cells; (8) MINOR S2 precondition pinned;
  (9) MINOR abstained name-matches surfaced in detail. Survived: fan-in as
  branches, D2 adapter ownership purity, gates/floor compliance.
- Round 2 (delta): 5 findings (1 HIGH, 3 MAJOR, 1 MINOR), all addressed —
  (1) HIGH `targetDescriptor` rules contradicted the disposition table
  (only excluded families carry it): identity counting and confirmation
  restricted to admitted families, S5/S8 re-scoped hand-built, DI hop
  bucket deleted; (2) MAJOR entrypoint removed from the followable hop
  bucket (termination-exclusive); (3) MAJOR ambiguous-dominates-matched
  precedence stated, S5b added; (4) MAJOR B2-B4 pinned as red-first
  assertions (exact-string descriptor identity, `<init>`/`lambda$`
  ordinary nodes); (5) MINOR definite-root unreachability from real
  emissions stated (hand-built only). NIT (6): touched-files evidence
  recorded — floor only in Makefile:24, sootup lane keyed purely on
  @Tag via pom.xml:74/94 (no registration for a new tagged class),
  providerFacts()/frameworkFacts() public at SemanticCallFacts.java:609/613.
- Round 3 (termination check): round-2 fixes verified correct and
  consistent; 4 findings (2 MAJOR, 2 MINOR), all addressed — (F1) MAJOR
  zero-hop entrypoint attestation unclassified: matched-with-root-only-
  chain semantics chosen (option b, RFE public_entry_point), S12;
  (F2) MAJOR S1 branch inventory pinned in full (1 root chain + 2
  unterminated branches with reasons); (F3) MINOR `#`-free validation
  added to D1's contract; (F4) MINOR targetDescriptor bucket restricted
  to start-edge confirmation (hops treat it as signature-less).
- Round 4 (termination check): round-3 fixes verified; 3 findings (1
  MAJOR, 2 MINOR), all addressed — (1) MAJOR zero-hop × sibling in-edge
  composition pinned (root-only chains for every entrypoint match PLUS
  walked chains, nothing short-circuited), S12b; (2) MINOR blank
  descriptor normalized to absent; (3) MINOR root record carries
  descriptorStatus so zero-hop chains never drop the qualification.
- Round 5 (termination check): round-4 fixes verified sound; 2 MINOR
  findings, both cell gaps closed — (1) the definite==true output path
  now pinned by hand-built S13; (2) the vacuously-confirmed zero-hop root
  descriptorStatus branch pinned by S12c. No HIGH/MAJOR findings;
  no fabrication path found.
- Round 6 (termination check): 1 MINOR — contradiction × matched
  composition unpinned; closed with S2b. Loop continues to round 7 for
  the zero-finding termination check.
- Round 7: 2 MINOR, both closed — (1) walked-chain root
  `descriptorStatus` re-keyed on the terminal node's descriptor knowledge
  (S1 pinned unconfirmed; S14 descriptor-absent variant added); (2) S6b /
  S11b composition cells close the abstained × matched and excluded ×
  matched sub-cells of the round-6 class.
- Round 8: 1 MAJOR — the `callback` family (lambda-caller arm of
  `SootUpCallGraphExtractor.relationshipType`) had no disposition; added
  to the admitted provider row and B4's lambda edge pinned to
  `relationshipType: "callback"`.
- Round 9: 1 MAJOR — `lifecycle_callback` (synthetic non-method
  lifecycle caller) had no disposition; added as termination-only
  (mirroring `framework_entrypoint`) with W3b cells (possible root,
  UNRESOLVED-metadata variant, zero-hop composition). All emitted
  relationshipTypes now have explicit dispositions.
- Round 10: 2 MINOR — the emitted set is 12 relationshipTypes, not 13
  (enumerated: provider lane `invokes`, `declared_invokes`,
  `interface_dispatch`, `service_loader`, `callback`, `reflection`,
  `proxy_dispatch`; framework lane `delegated_implementation`,
  `generated_implementation`, `framework_entrypoint`,
  `lifecycle_callback`, `dependency_injection`), and the Termination
  bullet now names `lifecycle_callback` alongside `framework_entrypoint`.
- Round 11: 1 MAJOR — D1's `matched` definition did not include the
  `lifecycle_callback` zero-hop case W3b requires (one-hand-doesn't-know
  propagation); fixed in D1 and pinned as S12d.
- Round 12: 1 MINOR — S12d was referenced but missing from the S-list;
  added.
- Round 13: 1 MINOR — `unterminated` widened to carry all rootless
  branches by reason (`no_entrypoint_reached`, `ambiguous_hop`, `cycle`).
- Round 14: 1 MINOR — the root `descriptorStatus` confirmed-by-match
  branch pinned by hand-built S15 (the last unpinned output path).
  Reviewer assessment: converged after this cell.
- Round 15: 1 MINOR — the root signature-mismatch branch pinned by S15b
  (unconfirmed, termination not withdrawn).
