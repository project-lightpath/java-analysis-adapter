# PLAN-464 — the Universe's supplier-edge admission, production-code core (implementation plan)

Status: DRAFT (pending ratification of docs/design/admission-001; the
design is the spec of record, this plan only sequences it)
Deciders: @jordigilh
Spec: docs/design/admission-001-universe-supplier-edge-admission.md
Extension (its own PR): docs/plans/PLAN-464-EXT.md

## Owner rulings

- **Milestone 1 targets production code (2026-12-30, in-session).**
  The analyzed input compiles; the per-shape admission machinery is
  the extension (admission-002), implemented later.
- **Core and extension in separate PRs (2026-12-31, in-session).**
  The extension (admission-002, PLAN-464-EXT) lands in a PR of its
  own; this PR carries the core only, and the core implementation
  lands as ONE PR. The AGENTS.md loop-shape stop applies (past ~10
  CodeRabbit rounds, or rounds that never reach zero findings: STOP
  and propose a split to the owner).
- **No hand-rolled text reads (2026-12-30, in-session).** A blind
  declaration retains; no textual reader is added.

## Size estimate

An estimate from the design, not a measurement: production is the
guard plus two consults (tens of lines); tests are the design's 13 UNV
rows and one NAR row. Far below the ~2k loop-risk threshold; re-measure at cut.

## Items the plan must settle

1. **Consumer fit.** Confirm against the supplier-predicate slice's
   issue that `supplierEdgeValid`, `superinterfaceEdgesValid`, and
   `declarationReadable` are all it needs from this slice (its
   issue lists `sealedSuperclassPresent`, `hierarchyEdgesValid`,
   `anySourceDeclaration`, none of which the core provides).
2. **Issue re-mapping.** The design maps #399, #400, #404 and the
   kind-matrix cells to the extension (admission-002); the owner
   re-labels those issues on the tracker.
3. **Existing tests.** The core edits no existing test; confirm by
   running the accessor-routing cell and the permits-index suites.
4. **Cut-time checks.** The exact resolution call that classifies an
   entry name as source or binary (D4).

## Sequencing

TDD per item: RED (failing cells; a cell that does not fail without
the design pins nothing) → GREEN → REFACTOR → EVIDENCE. Before the
push: the five gates (`make adapter-test`, `make java-lint`,
`make adapter-coverage`, `make supply-chain-scan`,
`make license-inventory`), the OCR gate, and the saga detector;
every CodeRabbit finding is dispositioned before merge.
