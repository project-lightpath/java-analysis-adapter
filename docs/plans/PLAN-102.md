# PLAN-102 — Certainty composition: declared_invokes + guaranteed delegation + unique DI wiring

Issue: project-lightpath/java-analysis-adapter#102
Branch: `issue-102-certainty-composition` from `origin/main` @ `556aacc` (PR #104; adapter-test floor 937).

## Problem

On the Lightwell spring-boot-example, every reachability chain for
`SimpleJpaRepository#save` crosses exactly one `declared_invokes`
(possible) edge — the interface dispatch from `AccountService#create` to
`AccountRepository#save` — while the adapter holds facts that jointly pin
that dispatch:

- a `dependency_injection` fact for
  `AccountService#<init>(AccountRepository)` with `candidateCount=1`,
  candidateType = the repository interface FQCN, certainty POSSIBLE
  (unique source-visible candidate; no `frameworkBindingMetadata` rows in
  the demo context), and
- the FLPATH-5075 guaranteed-CRUD `delegated_implementation` fact
  (`AccountRepository#save` → `SimpleJpaRepository#save`, DEFINITE).

The chain presents "1 possible hop". The question: can the composed
answer present as definite without changing the individual edges'
honesty?

## The #41 position, re-derived

PLAN-41 §Settled decisions binds the EDGE grade only:
`declared_invokes` is "`possible` — a declared-target fact, not a
resolved dispatch." That choice is about per-fact honesty and is not
re-litigated. No recorded rationale in PLAN-41/RESOLUTION-41 addresses a
CHAIN-level composition claim — the six review rounds graded the edge
and the delegation ladder, never a composition of the two with the DI
wiring. The certainty passthrough contract (#83/PLAN-83 D3) is the
binding constraint here: per-edge certainty is "never upgraded, never
merged", and a definite-only chain and a possible-containing chain are
DIFFERENT answers. Therefore the composition must be a NEW chain-level
answer kind, not an upgrade of any existing field.

## Settled decisions

### D1 — Composition is a chain-level additive grade

`AttestationReverseChain` gains a nullable `composition`
component. `allEdgesDefinite`, `definite`, every `Edge.certainty`, and
the `entrypoints()` selection rule are untouched. JSON gains a
`composition` key only when non-null — the writer's `chain()` map is
hand-built, so additivity comes from conditional key insertion (the
NON_NULL mapper is belt-and-braces), keeping the absent-case output
byte-identical for all existing consumers and goldens. An all-definite
chain carries `composition: null` — it is already definite; composition
adds no claim.

### D2 — The rule (per non-definite hop)

`composition` is non-null iff the chain has at least one non-definite
edge, EVERY non-definite edge is a pinned `declared_invokes` hop, and no
edge is UNRESOLVED. A hop `H` (caller `O#m`, callee `T#x`) is pinned
when all of the following hold over the full fact surface (provider +
framework; pure query, no re-scan):

1. **Guaranteed delegation.** The facts with relationshipType
   `delegated_implementation` and caller == `H.callee` are non-empty and
   ALL are certainty DEFINITE, and all agree on their callee target
   (delegation facts carry no signature evidence — the
   `spring_data_backing_selection` attributes hold
   `repositoryMethod`/`backingTarget` only — so per-overload
   discrimination is impossible; the all-DEFINITE + target-agreement
   check is the conservative substitute). This single precondition
   encodes every degrade path the issue lists, because the FLPATH-5075
   ladder already downgrades each one: `repositoryBaseClass` override
   (in-scope → POSSIBLE; out-of-scope/unresolved/multiple → UNRESOLVED +
   diagnostic), `@Query` reroute (POSSIBLE, retargeted to the
   string-query machinery), fragment overrides (POSSIBLE), reactive
   contracts (UNRESOLVED), derived queries (POSSIBLE). Overloads sharing
   the bare caller identity are handled conservatively: any non-definite
   sibling, or definite siblings disagreeing on target, blocks the pin.
   The join `H.callee` == delegation caller is exact-string (the
   verified grammar: both sides `typeName + "#" + name`); a nested
   repository interface's `$`/`.` spelling divergence fails the join
   silently — abstention direction, stated residual (C25 normalizes the
   owner side only, where the spellings are knowable).
2. **Unique wiring.** The `dependency_injection` facts for injection
   owner == `O` and parameter type == `T` are non-empty, none is
   UNRESOLVED, and each carries a `bean_candidate` evidence with
   `candidateCount=1` whose
   `candidateType` == `T` (the
   repository-interface proxy candidate — an app-declared implementation
   as the unique candidate does NOT pin: the call would dispatch there,
   not to the framework backing; a producer candidate with a blank
   `candidateType` likewise does not pin — abstention). The injection
   owner is parsed from the DI fact's caller
   `spring:injection:<owner>#<member>(<paramType>)`
   (BoundedFrameworkModel.java:493-494): the `spring:injection:` prefix
   is REQUIRED — a fact with any other prefix (`quarkus:injection:`) is
   not a join candidate (consistent with the Quarkus out-of-scope
   clause). The raw parameter text is the `parameter` attribute of the
   first evidence (kind `constructor_injection` for Spring). Owner and
   parameter matching normalize spellings (C21/C24-C26 cells):
   - Owner: hop owners come from Soot signatures (`$`-nested), DI owners
     from source extraction (`.`-nested); compare after normalizing
     `$` to `.`.
   - Parameter: the DI evidence parameter is raw declaration text —
     erase generic arguments (`Foo<A,B>` → `Foo`) before comparing;
     then FQCN equality, or — only for UNQUALIFIED parameter text —
     simple-name equality when exactly one distinct `candidateType` in
     the fact surface has that simple name (qualified text naming a
     different FQCN never matches: Spring may inject a subtype, so a
     foreign qualified parameter whose candidate happens to be this
     hop's interface must not join — CodeRabbit PR #105 round 1); a
     cross-package same-simple-name pair must NOT join; array (`[]`)
     or annotated shapes do not match (abstention).
3. **No visible alternative dispatch target.** No application-origin
   `interface_dispatch` fact with the same caller, the same method name,
   a different callee owner, and (when both carry one) the same
   `calleeSignature`. Scope justification (code fact,
   `SootUpCallGraphExtractor.relationshipType`/`interfaceDispatch`,
   lines 141-172): an edge is labeled `interface_dispatch` exactly when
   its stmt's invoke expr is a `JInterfaceInvokeExpr` (or the callee
   owner is an interface type) — so every CHA-emitted alternative from
   the SAME invokeinterface site, including to an app implementor, is
   `interface_dispatch`; `invokes` edges always come from different
   bytecode sites (invokevirtual) and are deliberately NOT guarded
   (guarding them would spuriously block any same-named method call on
   another receiver). Rationale: an app-declared implementor of the
   interface in the compiled view — including anonymous/local classes,
   which are never bean candidates — is surfaced by CHA as an
   application-origin dispatch alternative from the same call site
   (PLAN-41 Spike 1: CHA emits zero provider facts for repository
   invokes with no implementor in view; with one in view it emits the
   edge). Dependency-origin alternatives (e.g. logback `Logger#info`)
   are excluded via their `targetOrigin` evidence attribute — the
   attribute is written ONLY on dependency-origin facts
   (ProviderFactNormalizer.java:303-306), so application-origin means
   "no `targetOrigin` attribute on the sootup_call evidence" and
   dependency means "attribute present and `dependency`". They are not
   the same bytecode site's application dispatch (and a dependency
   cannot implement an app-declared interface).
   Residual, documented: an implementor outside the selected sources
   AND outside the analysis classpath is outside the bounded model
   entirely (the adapter's standing not-evidence-of-absence doctrine);
   the composition claim is scoped to the bounded scan, exactly like
   every DEFINITE the adapter already emits.

**Receiver provenance (stated residual).** The rule proves that `O`
holds an injection point of type `T` whose unique bounded candidate is
the repository proxy, and that `T#x`'s backing is framework-guaranteed.
It does NOT prove that the receiver of the invoke inside `O#m` IS the
injected instance (the fact surface carries no receiver-variable join:
`sootupEvidence` drops `CallEdge.invocationReceiver`, and the DI
evidence symbols carry no field name). The pin rests on: any in-view
alternative implementor triggers precondition 3, and out-of-view
instantiatees are the bounded-scan residual above. A same-named
invokeinterface on a DIFFERENT interface in the same calling method,
with an app implementor in view, blocks the pin spuriously —
conservative (abstention) direction, accepted and documented.

### D3 — Two grades, wiring-certainty-aware

The issue flags that a possible-grade wiring fact with a unique
candidate is a different input than a definite-grade one, and the
FLPATH-5075 certainty contract says DEFINITE requires observed binding
metadata. So:

- `proven_by_composition` — every contributing wiring fact is DEFINITE
  (the injection ladder's DEFINITE: exact binding selection, exact
  candidate selection, or exact active set — keyed on the fact's
  certainty grade alone). The composed chain may present as definite.
- `unique_candidate_wiring` — contributing wiring facts are POSSIBLE
  (unique source-visible candidate, binding metadata not observed). The
  composition is real and surfaced, but does NOT present as definite;
  this is the demo's shape, and the honest ceiling for it.

The composition claim is scoped to the pinned hops' edges ONLY and
never to the root's certainty: a chain with a pinned hop and a POSSIBLE
root still has `definite == false` (the existing
`definiteEdgesToPossibleRootAreNotDefinite` answer is unchanged); the
root remains its own first-class field.

The grade records per-hop evidence — `PinnedHop(edgeFactId,
wiringFactIds, delegationFactIds)` — so WHICH hops were proven how
stays visible (the passthrough contract). Mixed tiers take the weakest
grade among ALL contributing wiring facts, per hop and across hops.

### D4 — Where it lives

New package-private `AttestationReverseChainComposition`
(`static Composition composition(Chain chain, List<Fact> allFacts)`),
invoked from `AttestationReverseChainQuery.query` after the walk over
`walk.chains()` (the DI facts are in `all` but excluded from the walk —
EXCLUDED_FAMILIES — so no walk changes). `Chain` keeps a 4-arg
compatibility constructor delegating to the canonical 5-arg one with
`null` composition, so no existing construction site or test changes.
JSON: `AttestationReverseChainJsonWriter.chain` emits `composition`
when non-null. `entrypoints()` representatives carry the field verbatim
(selection untouched — #100's contract is byte-preserved). The
composition adds ZERO diagnostics — `scan.diagnostics()` and the
`ServiceLoaderDescriptorScanner.isUnique` DEFINITE block are untouched
(no blast radius). `Chain.equals/hashCode/toString` change semantics
with the new component — no current consumer depends on them
(`AttestationReverseChainEntrypoints.select` compares via fields, never
`equals`); noted so a future `equals` consumer does not silently
appear.

## Test matrix (equivalence classes, not examples)

New `AttestationReverseChainCompositionTest` (hand-built facts, same
helper grammar as `AttestationReverseChainQueryTest`):

- C1 demo shape (values from the live demo `out/facts.json`, cited so
  plan-time/run-time drift is caught): DI fact
  `spring:injection:com.redhat.lightwell.service.AccountService#<init>(AccountRepository)`
  → `com.redhat.lightwell.repository.AccountRepository#<init>`,
  certainty possible, `candidateCount=1`, `candidateType=
  com.redhat.lightwell.repository.AccountRepository`; delegation
  `com.redhat.lightwell.repository.AccountRepository#save` →
  `org.springframework.data.jpa.repository.support.SimpleJpaRepository#save`,
  definite → composition `unique_candidate_wiring`, hop lists the three
  fact ids, edges and `allEdgesDefinite`/`definite` unchanged (possible
  stays possible).
- C2 definite wiring (injection-ladder DEFINITE: exact binding,
  candidate, or active-set selection) → `proven_by_composition`.
- C3–C8 degradations (each → null): in-scope `repositoryBaseClass`
  (delegation POSSIBLE), out-of-scope/unresolved base class (UNRESOLVED),
  `@Query` reroute (POSSIBLE, retargeted), fragment override (POSSIBLE),
  reactive contract (UNRESOLVED), derived query (POSSIBLE).
- C9 ambiguous wiring (`candidateCount=2`) → null.
- C10 conditional/profile unknown (DI UNRESOLVED) → null.
- C11 no DI fact for owner/type → null.
- C12 unique candidate is an app implementation (candidateType != T)
  → null.
- C13 possible non-`declared_invokes` hop in the chain → null.
- C14 all-definite chain → null.
- C15 UNRESOLVED edge in chain (direct rule unit cell) → null.
- C16 alternative-dispatch guard: application-origin
  `interface_dispatch`, same caller/method/different owner → null;
  PAIRWISE with the DI fact present (the receiver-provenance
  interaction — guard must fire even when wiring is unique).
- C17 guard scope: dependency-origin alternative
  (`targetOrigin=dependency`) → composition still present; an
  `invokes` edge, same caller/method/different owner (different
  bytecode site) → composition still present.
- C18 mixed wiring tiers across two hops → weakest grade.
- C19 JSON additivity: `composition` key present when non-null, absent
  when null (writer-level assertions).
- C20 overload sibling: second delegation fact same caller, POSSIBLE
  → null; C20b two DEFINITE same-caller delegations with DIFFERENT
  callee targets → null (delegation facts carry no signature evidence,
  so disagreement blocks).
- C21 boundary cells for the owner/parameter parse: the
  `spring:injection:` caller prefix (present; wrong-framework
  `quarkus:injection:` prefix → not a join candidate; absent prefix →
  not a join candidate), `<init>` member, simple-name vs FQCN
  parameter, no-dot (default-package) type name; owner and member
  contain no `#` in valid input, so these are parse-robustness probes
  (probed empirically per AGENTS boundary rules).
- C22 multiple DI facts same owner+type, all unique, same candidate
  → still composed.
- C23 `entrypoints()` representative carries composition verbatim.
- C24 cross-package same-simple-name pair: two repository interfaces
  `com.a.AccountRepository` / `com.b.AccountRepository` in the surface,
  DI parameter simple name `AccountRepository` → no simple-name join
  (abstain unless the surface has exactly one distinct candidateType
  with that simple name).
- C25 nested owner: hop owner `demo.Outer$Service` (Soot spelling) vs
  DI owner `demo.Outer.Service` (source spelling) → normalized join
  fires.
- C26 parameter grammar: generic `AccountRepository<Account,Long>`
  (erased before compare), array `AccountRepository[]` (no match),
  annotated parameter (no match).
- C27 root scoping: pinned hop + POSSIBLE root → composition present,
  `definite` still false.
- C28 producer candidate with blank `candidateType` as the unique
  candidate → null (abstention).

## TDD sequencing and gates

- **RED_102**: C1–C28 failing against behavior-neutral stubs (the
  `composition` accessor returning null / record present but rule
  unimplemented). Compile-stub documented in the commit message if
  needed.
- **GREEN_102**: `AttestationReverseChainComposition`, `Chain`
  component + compatibility constructor, query wiring, JSON emission —
  minimal.
- **EVIDENCE_102**: run the adapter against the Lightwell demo context
  (scratch, outside the tree; demo repo @ project-lightpath/
  java-analysis-adapter-demo, context per its `run-demo.sh`) and verify
  every `SimpleJpaRepository#save` chain carries
  `unique_candidate_wiring` with the expected fact ids; gates re-run;
  `docs/resolutions/RESOLUTION-102.md`.

Gates after every item (binding): `make adapter-test` (execution count
must not decrease from the 937 floor; raised floor recorded),
`make java-lint` (zero findings), `make evidence-validate`. Zero edits
to existing tests (the compatibility constructor makes this possible;
any PMD-forced placement change is documented in the commit message).

## Out of scope

- Demo-repo presentation changes (separate repo; this PR is verifiable
  against the fixture as above).
- Any change to `entrypoints()` selection, edge certainties,
  `allEdgesDefinite`/`definite` semantics, or the DI fact emission.
- Quarkus composition (declared_invokes is SPRING_BOOT-only).

## Confidence score

**0.84** (rounds 1-2 adversarial review findings addressed: receiver
provenance stated, guard scope justified by code fact, parameter/owner
normalization cells, root scoping, caller-prefix and target-agreement
precision) — high on the seam shape
(query-level, additive record + compatibility constructor, no
walk/assembly changes; the demo fact shapes verified against the live
out/facts.json and cited in C1), medium on the join grammar details
(C21/C24-C26 probes) and on the alternative-dispatch guard's
conservatism (same-name different-interface app dispatches may
spuriously block; abstention direction, documented). The two-grade
answer deliberately keeps the demo's shape below definite; if review
derives a stronger honest position for possible-grade wiring, that is
a plan amendment, not an implementation liberty.
