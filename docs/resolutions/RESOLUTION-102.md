# RESOLUTION-102 — Certainty composition: declared_invokes + guaranteed delegation + unique DI wiring

Issue: project-lightpath/java-analysis-adapter#102
Branch: `issue-102-certainty-composition` from `origin/main` @ `556aacc`
Plan: `docs/plans/PLAN-102.md` (rounds 1-3 adversarial plan review, confidence 0.84)

## Status

- PLAN_102 `55d72f4` + round-1 amendments `7d7a3a7` + round-2 amendments
  `7549d8b`; round-3 termination check: 0 new addressable findings.
- RED_102 `78abaf2`: 29 cells (C1-C28; C20 carries the C20b target-
  disagreement cell, C21 the prefix sub-cells) failing against
  behavior-neutral stubs — the additive `Chain.composition` component
  (4-arg compatibility constructor keeps every existing construction
  site and test unchanged) and a null-returning rule.
- GREEN_102 `64ec553`: the rule, query wiring, additive JSON. Gates:
  adapter-test 966 (floor raised 937 → 966), java-lint 0 new findings
  (PMD placement refactor: `pin` split into `delegationFactIds` /
  `wiring` / `alternativeDispatchTarget` under the complexity
  thresholds, behavior identical), evidence-validate pass.

## What was built

The answer to the issue's question is a NEW chain-level answer kind —
not an upgrade of any existing field:

- `AttestationReverseChain.Composition(grade, hops)` on each `Chain`,
  additive and nullable; `allEdgesDefinite`, `definite`, every edge
  certainty, and the `entrypoints()` selection rule are untouched. An
  all-definite chain carries no composition (it is already definite).
- The pin rule (`AttestationReverseChainComposition`, PLAN-102 D2),
  applied to every non-definite `declared_invokes` hop:
  1. every `delegated_implementation` fact for the hop's callee is
     DEFINITE and they agree on their target — this encodes every
     issue-bound degradation (repositoryBaseClass override, @Query
     reroute, fragments, reactive contracts, derived queries) because
     the FLPATH-5075 ladder already downgrades each one;
  2. the `spring:injection:` wiring facts for the hop caller's owner
     and the callee's interface type are non-abstained, each with
     exactly one candidate whose type IS the interface (an app
     implementation or blank producer type does not pin); owner
     spellings normalize `$`↔`.`, generic parameters erase, and a
     simple-name join requires a unique simple name among the
     surface's candidate types;
  3. no application-origin `interface_dispatch` alternative from the
     same caller with the same method name (dependency-origin
     alternatives are excluded — a dependency cannot implement an
     app-declared interface; `invokes` edges are different bytecode
     sites).
- Two grades (D3), keyed on the wiring facts' own certainty:
  `proven_by_composition` (all wiring DEFINITE — the injection
  ladder's exact binding/candidate/active-set selection) and
  `unique_candidate_wiring` (unique source-visible candidate, binding
  metadata not observed — the demo's shape, and the honest ceiling:
  surfaced, never presented as definite). Per-hop fact ids
  (`edgeFactId`, `wiringFactIds`, `delegationFactIds`) keep WHICH hops
  were proven how visible — the #83 passthrough contract. The claim is
  scoped to the pinned hops' edges only, never the root's certainty.
- Zero diagnostics: `scan.diagnostics()` and the
  `ServiceLoaderDescriptorScanner.isUnique` DEFINITE block untouched
  (no blast radius).

## Evidence

- RED/GREEN: 29 cells, 10 positive (composition present with exact
  grade and fact ids; per-edge honesty asserted unchanged) and 19
  negative (every degradation, the guard and its scope, the
  join-grammar boundary cells: caller prefix, `<init>`, simple vs
  FQCN, no-dot, cross-package same-simple-name, nested owner,
  generic/array/annotated parameters, producer blank candidateType,
  overload siblings and target disagreement, UNRESOLVED edge,
  all-definite chain, possible root).
- Demo verification (EVIDENCE_102, scratch outside the tree: this
  worktree's adapter run over the Lightwell demo context per its
  `run-demo.sh` shapes, demo repo @ f154aab, app @ 8e2b6d3): all 24
  chains and all 11 entrypoints for `SimpleJpaRepository#save` carry
  `unique_candidate_wiring` with the expected hop evidence
  (`sootup-declared-f5acf559` pinned by the
  `AccountService#<init>(AccountRepository)` wiring fact and the
  definite `AccountRepository#save` delegation fact, all ids verified
  present in the emitted facts); the `declared_invokes` edge stays
  possible and `allEdgesDefinite`/`definite` stay false — the
  individual edges' honesty is unchanged end-to-end.
- Gates at GREEN: `make adapter-test` 966/0 (baseline 937),
  `make java-lint` 0 new findings, `make evidence-validate` pass.

## Residuals (documented, from the plan)

- Receiver provenance: the fact surface carries no receiver-variable
  join (`sootupEvidence` drops `CallEdge.invocationReceiver`; DI
  evidence carries no field name), so the pin rests on the
  alternative-dispatch guard plus the bounded-scan doctrine (an
  implementor outside the selected sources and classpath is outside
  the bounded model entirely — the adapter's standing
  not-evidence-of-absence scope).
- A simple-name join may attach an out-of-surface same-simple-name
  injection point whose parameter's true FQCN differs from the hop's
  interface — ONLY when the parameter text is unqualified (qualified
  foreign text never joins, C29); the `candidateType == T` check
  bounds the remaining damage to the contrived case where that
  injection point's unique candidate IS the hop's interface.
  In-surface collisions are blocked outright (C24).
- A same-named invokeinterface on a DIFFERENT interface in the same
  calling method, with an app implementor in view, blocks the pin
  spuriously — conservative (abstention) direction, accepted.
- The delegation join `hop.callee == delegation caller` is
  exact-string; a nested repository interface's `$`/`.` spelling
  divergence fails silently (abstention).

## Post-implementation review loop

- Round 1 (full, code): 6 findings (0 HIGH). Addressed in REVIEW_102:
  (1) MEDIUM — C12/C28 passed at the join, never exercising the
  `candidateType != T` / blank-candidate guard; added C12b/C28b with
  FQCN parameters that join and block at the guard (floor 966 → 968).
  (2) LOW — out-of-surface simple-name collision residual added to
  this record. (3) LOW — this section recorded. (4) NIT — the
  delegation NUL-encoding replaced by an id → target map.
  (5) NIT — C19 now parses the JSON tree instead of substring
  matching. (6) NIT — the surface candidate-type set hoisted out of
  the per-fact wiring loop (O(facts²) → O(facts)).
- CodeRabbit PR #105 round 1 (2 inline findings): (1) qualified
  foreign-package DI parameter no longer joins by simple name (C29,
  RED-first: the cell pinned `unique_candidate_wiring` before the fix;
  floor 968 → 969); (2) the demo-presentation guidance below now
  states the definite-presentation condition explicitly.

## Demo presentation

The reference consumer (project-lightpath/java-analysis-adapter-demo)
can render the composition from the additive `composition` field, with
this presentation condition: ONLY the `proven_by_composition` grade
may be presented as definite. The `unique_candidate_wiring` grade
(the demo's shape) is a distinct, sub-definite answer — "real but
needs the wiring check" — and must NOT be labeled definite; a non-null
`composition` is not by itself a definite claim. The demo repo's own
update is out of scope here and verifiable against this fixture.
