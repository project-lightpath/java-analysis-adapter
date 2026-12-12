# RESOLUTION-256 — Close the path-only classpath tolerance: strict manifest-required dependency evidence

Issue: project-lightpath/java-analysis-adapter#256
Plan: `docs/plans/PLAN-256.md` (4 adversarial review rounds: 2 blockers +
1 major, 2 blockers + 1 minor, 1 blocker + 1 minor, 1 blocker + 2 minor —
all dispositioned before implementation; convergence 0.30 → 0.72 → 0.88
→ 0.90).

## What landed

- **W1 — manifest-required classpath (wire)**: a serialized context with
  a non-empty `dependencyClasspath` and no `dependencyCoordinateManifest`
  is rejected with "non-empty dependencyClasspath requires
  dependencyCoordinateManifest: re-prepare the context with dependency
  coordinates" (mirrors VPE `validateAbsentManifest`). Enforced in
  `Layer05.addDependencyClasspath` — the MODEL validator and the
  programmatic `Builder` surface are untouched, preserving the
  wildcard-expansion feature family (bounded expansion and its
  `dependency_enumeration_limit` / `dependency_wildcard_archive_skipped`
  diagnostics).
- **W2 — no wildcards on the serialized wire**: `dependencyPath` drops
  its wildcard early-return and `allowWildcard` parameter;
  `validateNormalizedPath` rejects any wildcard path with "contains an
  invalid wildcard" (the historical message, preserved — the shape
  rejects before directory existence, which the flipped
  missing-wildcard-directory cell now pins). The dead helpers
  `validateWildcardPath` (Layer04) and `validWildcard` (Layer01) are
  removed.
- **W3 — Maven-tool gating (RECORDED SANCTIONED OVER-STRICTNESS)**: a
  manifest present requires a Maven build tool
  (`isMavenTool`: trim + case-insensitive "maven", mirroring the
  producer). Non-Maven + replay metadata → "non-Maven build evidence
  cannot carry Maven replay metadata: <tool>"; manifest + non-Maven +
  no replay → "dependency coordinate manifest requires a Maven build
  tool: <tool>". Upstream ACCEPTS manifest + non-Maven + no replay and
  reclassifies PRESENT_EMPTY as absent before the tool check; the Java
  side rejects both because `present()` is presence-aware and the
  model's manifest⇄replay coupling requires completeness. Stricter than
  upstream in the fail-closed direction — sanctioned by the issue text
  and pinned by cells X3b/X3c. Message-level sub-case: a gradle build
  carrying an explicit-NULL replay field rejects here with the
  non-Maven-tool message (Java decides replay presence by key
  presence), where upstream rejects the same shape earlier with
  "build.<field> must not be null" — behavior equivalent (both
  fail-closed), message-only divergence.
- **W4 — top-level `sourceRevision` validation mirror**: required
  non-blank ("analysis context sourceRevision is required") and must
  equal `provenance.sourceRevision` ("analysis context sourceRevision
  must match provenance.sourceRevision") — both messages verbatim from
  VPE `validateContextIdentity`. Validation only: never bound into the
  model, never emitted.

## TDD sequence

RED_256_1 (the designed red set, verified in surefire) → GREEN_256_1
(production W1-W4 + the seven sanctioned test edits + docs; the
PMD-forced placement change — `AnalysisContextLoaderRows` — shipped
inside GREEN per AGENTS' placement-change rule, documented below) →
EVIDENCE_256_1 gages + this record.

## Forced placement (PMD GodClass, documented per AGENTS)

`java-lint` tripped GodClass on Layer06 (WMC=49, threshold 47 — the
#255 refactor had moved row parsing there; #256's additions tipped it).
Moving the row trio to Layer05 tripped Layer05 (WMC=73). The trio now
lives in the new narrow collaborator `AnalysisContextLoaderRows
extends Layer04`, with `Layer05 extends Rows` — pure static relocation
within the single inheritance chain, zero behavior or signature change,
no test edits; every caller sees the same package-private statics.

## VPE-side contract-watch (from this session's #35 coordination)

VPE #35's plan (`PLAN-16-assessment-provider.md` §2.1-2.3, confidence
0.91, its own review in flight) answers the `application` watch item:
the AssessmentInput join is COORDINATOR-SIDE — "neither
`SemanticCallFacts` nor the path-witness attestation must carry
`TargetApplication`, application id/name/repository, or the target
revision". `application` and `fixture.repositoryPath` are therefore
**drop-by-design, permanent** (tolerated-and-dropped; never bound, never
emitted). The provider's facts-payload guarantees (three `coverage`
counters, two `limitations` arrays — additive and optional) are fields
the adapter already emits. Re-triage trigger: if #35's own review
revises its contract section, or VPE #24's artifact-subject binding
moves identity into artifact content.

## Gates

- `make adapter-test`: BUILD SUCCESS, zero failures (full suite + the
  sootup lane, final state).
- `make java-lint`: PASS — 0 new PMD findings.

## Residuals (documented tolerances, none sweatable)

- Programmatic Builder path-only contexts (dev workflows; not serialized
  handoffs — the issue freezes that surface).
- Top-level unknown-field acceptance for `application`,
  `fixture.repositoryPath` — but note top-level `sourceRevision` is now
  VALIDATED (W4) though still not bound into the model.
- RECORDED PRE-EXISTING DIVERGENCE (re-pinned by X6, not changed by
  this PR): the replay-without-manifest rule behaves differently in its
  two sub-cases. A maven+complete-replay+no-manifest context is VALID
  upstream (validateAbsentManifest's tail call accepts it) but fails
  the adapter load (fail-closed, safe); a maven+no-replay+no-manifest
  context loads here (X5) but fails upstream's decode. Both directions
  are VPE-emission-invisible; X6 now freezes the first as expected
  Java behavior.
- Adapter attestation-output surface: awaits VPE #34's artifact schema
  (separate cycle when scheduled).
