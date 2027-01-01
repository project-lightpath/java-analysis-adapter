# Producer-Evidence Admission and the Qualified-Canonical Consult (the 243-C/D lane)

Status: ACCEPTED (owner ruling, 2027-01-01 — the approval is the merge
of pull 497; DD-first per conventions-001 rev 2)
Deciders: @jordigilh
References: issues #243 (item 2, C7vvC), #302 (the lane charter and
hunk-ownership contract), #354 #355 #356 #303 (the lane's slices),
DD-001 (javac-first resolution, the degraded-results model), DD-002
(the fallback lane declines on blindness), binding-001 (the supplier
rule family — the neighboring binding lane), PR #340 round-2 GREEN
receipts (the QCR residuals), admission-001/002 (the neighboring
sealed-admission lane)

## Changelog

- rev 1 (2027-01-01): initial draft — the lane's design extracted
  from the #302 charter, DD-001/DD-002 rulings, and the frozen
  reference tree's receipted behavior, ahead of the #354 slice.
- rev 2 (2027-01-01): status flip DRAFT → ACCEPTED — the owner
  ratified by merging PR 497 and the 2027-01-01 dispatch ruling on
  the #354 slice (the #498 pattern that flipped admission-001/002);
  landed on main via #499.

## Context

The adapter declares producer-based framework facts: a bean whose
`@Produces`-shaped member (or constructor) makes it a producer, the
injection members its products feed, and the entrypoints those
injections expose. Two channels decide these facts:

1. **Producer-evidence admission** — which files own producer
   evidence (`producerEvidenceOwners`), and which injection members
   the member gate admits (`memberGatewayAllows`).
2. **The qualified-canonical consult (QCR)** — whether a qualified
   or canonical annotation spelling at a producer/mint site denotes
   the framework's annotation, resolved against the file's imports,
   shadows, and same-package/same-CU declarations.

Both channels historically lived as textual conjunct-sets spread
across scanner layers, with per-lane escape predicates. The PR #340
review loop produced the receipts that forced this design: the
admit's shadow matrix must be complete and split by import path;
per-lane escape predicates drift (DD-002's arm-parity finding); and
every Java-semantics question in the consults resolves javac-first
(DD-001), never by extending the textual matcher.

## Terminology

- **Producer evidence** — the occurrence-level proof that a file
  declares a producer member: instance `@Produces`-shaped members on
  shape-eligible owners, keyed by owner type, never by candidate id.
- **Member gate** — the predicate deciding whether an injection
  member (field/method/constructor) is a mint site for framework
  facts (`memberGatewayAllows`).
- **QCR (QualifiedCanonicalResolution)** — the tri-state consult
  (PROVEN / SHADOWED / abstain) deciding whether an annotation
  spelling at a consult site binds the framework's canonical FQN.
- **Shadow conjuncts** — the six ways a simple spelling can be
  non-canonical: member shadow, same-CU top-level namesake,
  inherited namesake, same-package namesake, static-import shadow,
  foreign single-type import.
- **Mint arbitration** — the disjunction at the field/method mint
  sites (registry row ∨ arbiter consult) that turns an admitted
  occurrence into a fact.
- **Witness channel** — the inherited-injection witness
  (`witnessPointDefensesDecline`) attesting extraction completeness
  for inherited members.

## The design

### 1. Producer evidence is occurrence-scoped and owner-keyed

`producerEvidenceOwners` computes, per model build, the set of owner
types holding instance producer members. The set is keyed by owner
type (`ownerTypeFor`), never by candidate id, and admits only
shape-eligible owners. Static producer members never enter the set.
A file contributes producer evidence only when its producer
occurrence passes the QCR consult for the producer annotation
itself — an occurrence shadowed by any applicable conjunct declines.

### 2. The admit's shadow matrix is complete and import-path-split

The producer admit evaluates the six shadow conjuncts, split by the
import path in force at the occurrence:

- **Wildcard-on-demand path**: all six conjuncts apply (member
  shadow, same-CU top-level, inherited, same-package, static-import,
  foreign single-type).
- **Canonical single-type-import path**: member, same-CU top-level,
  and inherited conjuncts only. A same-package namesake in another
  compilation unit is shadowed BY the import (JLS 6.4.1), so that
  conjunct cannot fire on this path — the coexistence is valid
  compiling input and an acceptance cell pins the canonical spelling
  PROVEN under it (javac-probed under 17.0.21: `import q.B` beside
  `p.B` compiles and resolves to the imported type). A single-static
  import of a namesake beside a single-type import IS a compile-time
  error (javac-probed: "a type with the same simple name is already
  defined by the single-type-import"), and the consult does not model
  compile-conflict shapes as shadows (the §11.2 record).

No admit arm skips a conjunct its path requires. The conjunct set is
enumerated per path in the plan of each slice and probed per
boundary (AGENTS: derive equivalence classes, not examples).

### 3. QCR is a tri-state consult, javac-first

`QualifiedCanonicalResolution` answers PROVEN_CANONICAL,
SHADOWED (naming the shadow), or abstains. Syntax questions —
imports, unicode escapes, `$`-spellings, whitespace — resolve
through the javac mirror's index (DD-001 §1); the textual read is the
degradation fallback (DD-001 §2). On lanes the index cannot
attribute, the consult declines rather than guesses (DD-002 §1: the
fallback lane rides the correlated lane's decline contract; one
escape contract per family, never per-lane predicates). An
unresolved static-import holder's veto behavior follows the owner
policy recorded on the commissioning issue (#412's tri-state
consult ruling), never a silent admit.

### 4. The signature cluster is atomic

The `cdiProducerAnnotation` signature change (scanner param), its
`FrameworkBeanScanning.isProducer` call-site hunk, and the
spaced-wildcard import test arms land together or not at all. A
partial landing leaves the producer admit consulting a signature
that does not exist — the cluster is the unit of deployment.

### 5. Mint arbitration is a disjunction with receipted declines

Field/method mint sites decide by (registry row ∨ arbiter consult).
A decline on both arms declines the fact with the machine-readable
diagnostic; a decline never falls through to a definitive lane
(DD-002's arm-parity rule). Wholesale declines carry the marker (the
incomplete-scan visibility law).

### 6. The witness channel attests extraction completeness

The inherited-injection witness gates inherited members on
extraction completeness (`witnessPointDefensesDecline`): a witness
that cannot attest the member was fully extracted declines, rather
than minting from partial evidence. The producer set and the witness
arm compose: `memberGatewayAllows` consumes the producer set, and
the witness map's consumption receives this lane's producer-set
variable per the #302 hunk-ownership contract.

## Non-goals

- The sealed-hierarchy admission lane and its Universe consumer
  sites (admission-001/002).
- The @Target binding model and supplier rule family
  (binding-001/002).
- The capture harness and its delegation program (#297).
- SootUp scene construction and ServiceLoader descriptor scanning.
- Modeling compile-conflict shapes as runtime shadows (they are
  javac-invalid input; the degraded-results model governs).

## Interfaces

- **Consumed**: the javac mirror's import/index consults (DD-001);
  the framework registries' rows; MintArbitration's import guards.
- **Exposed**: `producerEvidenceOwners` (the owner set consumed by
  the witness channel's filter arm), the `memberGatewayAllows`
  signature (constructor/field/method gates), QCR's tri-state
  verdict at its consult sites (TL12's MintArbitration consults,
  AnnotationSurfaceWildcard's ladder arms, WsQualifiedAnnotationName
  sites), and the machine-readable decline diagnostics.
- **Hunk-ownership contract**: the `BoundedFrameworkModel` co-owned
  hunk splits per the #302 charter — producer set and gateway
  arguments here; the witness-map consumption and inactive-child set
  on the D slice, which rebases on this lane.

## Alternatives considered

- **Per-lane escape predicates** (one predicate per consult site):
  rejected — DD-002's arm-parity finding; drift between lanes is the
  observed failure class.
- **Textual-only admits with conjunct patches**: rejected — DD-001's
  drift rule; the residual ledger grows every round.
- **Candidate-id-keyed producer sets**: rejected — one type doubling
  as produced+injected minted two candidate-paired facts (the #243
  K148 lesson); owner-type keying is the contract.
- **Silent degradation on un-attributable lanes**: rejected — the
  empty-relaxation class (DD-002's probed finding); blindness
  declines.

## Requirements

Derived from the design, as consequences:

1. Every producer admit path enumerates its full conjunct set, with
   per-conjunct boundary probes.
2. No consult site holds a private escape predicate; declines ride
   the family contract.
3. The signature cluster lands atomically.
4. Producer sets are owner-keyed; static members never enter.
5. Declines are marked and machine-readable; unmarked skips are
   defects.
6. The witness channel cannot mint from unattested extraction.
7. Any Java-semantics question resolves javac-first; the textual
   read appears only in the degradation mode.

## Acceptance cells

The lane's cells (k182b, k190, k203/k203u, k346/k347, k351 family,
k352, k353 family, k356/k357, and the witness-channel cells) pin
these requirements by method name, per the frozen reference tree's
behaviors and assertion targets — including the canonical-path
same-package coexistence cell (valid input: the single-type import
shadows the same-package namesake, PROVEN, never SHADOWED). Each slice's plan enumerates its
cells with the failure mode named; probes receipt directions, and no
"bounded by contrivedness" claim lands without its probe receipt.
