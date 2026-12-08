# RESOLUTION-187 — JDK 25 javac resolver baseline record for the java25-e2e lane

Issue #187 (follow-up from #155 part 3 / #165). Branch
`issue-187-resolver-baseline`, plan `docs/plans/PLAN-187.md` (shipped
after 2 adversarial review rounds: r1 F1-F7, r2 R2-1..R2-4, all
folded; r2 verdict: no third round needed for mechanical folds).

## What changed (all test-scope + wiring; zero production changes)

1. **`Java25ResolverObservationCatalog`** — the frozen 18-cell matrix
   across three families: IMPLICIT (ic1-ic7: compact files, rich and
   nested variants, classic/instance-main contrasts, file-base
   boundary cells `record.java` and `A.java`), POSITION (ps1-ps6:
   stacked annotations, annotated field/parameter, same-line pairs,
   unannotated control, annotated compact main, and the annotated
   same-line pairwise with a first-position off-by-one canary),
   ERROR_RECOVERY (er1/er2a type-less VALID units, er2b garbage, er3
   field-only compact, er4 annotated error member — the POSITION×ERROR
   pairwise).
2. **`Java25ResolverObservationHarness`** — renders the
   `JavacSourceSymbolIndex` view per cell as a canonical
   `javac-25-resolver-observation.v1` tree (types with shapes and
   supertypes, members with position spans/offsets and annotation
   mirrors, diagnostics), deterministically ordered. The compared view
   is a projection RULE: drop exactly the diagnostic `message`
   (forensics-only), re-sort by code|path|line|column, include
   schema/javaVersion/runtimeFeature — the 17 `stableSites` discipline.
3. **`Java25ResolverObservationMain`** — the recording entry; hard
   fails unless the runtime is feature 25 and refuses non-deterministic
   output. Not a @Test, so no lane count is affected.
4. **`spike/results/javac-symbol-resolver-observation-25.json`** — the
   frozen record, recorded under the digest-pinned Temurin
   25.0.5.1+2 (`javaVersion` 25.0.5.1+2-LTS). Re-record on pin advance;
   never diff across pins (#64 discipline). The 17 record is never
   consulted by the 25 lane.
5. **`Java25ResolverAccuracyTest`** (`@Tag("java25")`, 5 @Test) —
   fresh-run-vs-record compare, determinism + path-cleanliness,
   implicit-class modeling (TOP_LEVEL implicit class named after the
   file base; nested member types as their own MEMBER entries),
   position spans (annotation-start offsets read from the catalog's own
   source text — an independent oracle; same-line pairs ordered and
   non-overlapping; implicit-constructor point spans), and error
   recovery split by shape (type-less VALID units pin clean acceptance;
   broken units pin visible error rows that are never integrity
   failures).
6. **Wiring (same change, the sync rule)**: `make java25-e2e` runs
   `-Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest` with
   `--expected-tests 11` (6+5); `Java25LaneWiringTest` anchors and the
   count-sync test updated to sum both classes. `pom.xml` and `ci.yml`
   unchanged (tag-based execution). `make java-lint` stays on the
   Temurin 17.0.21.1 pin; the 25 lane gains no PMD/measurement role.

## TDD

- RED_187_01 (2db5eacf): all new code + wiring, no record. Lane ran 11
  tests with exactly one failure — the missing record (by design). A
  first-run prediction error was folded before commit: javac 25 indexes
  a compact file's nested member type as its own MEMBER-nesting entry
  (`Nested.Helper`), so "exactly one type per compact file" became
  "exactly one TOP_LEVEL type" + the MEMBER-entry pin. The
  position-span and error-recovery oracles passed on the first run
  (annotation-start offsets, same-line ordering, er1/er2a clean
  acceptance, er2b/er3/er4 error rows — the r2 R2-1 prediction held).
  The tracked `tools/gates/__pycache__` bytes churned in this commit
  (compiled current source; the files are tracked by pre-existing
  convention) — the REFACTOR commit message misattributed this churn
  (implementation review r2 F2; branch state verified correct).
- GREEN_187_01 (27d09234): the record, recorded via the Main under the
  pinned 25.
- Implementation review r2 (session ses_dac33d2abffe8yHeVDbmCtmosi):
  SHIP. F1 folded (the matrix is 18 cells, not 17 — the count predated
  the er2a/er2b split); the ps4 implicit-constructor point-span check's
  kind string corrected from "CONSTRUCTOR" to the index's lowercase
  "constructor", making the previously unreachable block live (r1
  finding 2's mitigation was the record compare; the assertion now
  holds directly too); F3 (exception masking in the finally) accepted
  as a test-scope over-approximation — dual failure is unreachable for
  self-written regular files, single caller audited.

## Evidence (final gates, 2026-12-07)

- `make java25-e2e` (JDK25_BOOTSTRAP at the pinned Temurin
  25.0.5.1+2): `check_surefire_lane: OK: tests=11 failures=0 errors=0
  skipped=0`, BUILD SUCCESS.
- `make adapter-test`: BUILD SUCCESS, zero failures (default 1173 +
  large-archive 1 + sootup 190; the new class is java25-tagged and
  excluded from every default execution — no count reduction).
- `make java-lint` (JDK_BOOTSTRAP at the pinned Temurin 17.0.21.1+2):
  `java lint gate: PASS (no findings outside the reviewed baseline)`
  (the FAIL line in the log is the lint plugin's own self-test fixture
  exercising the fail path, not the adapter tree).
- `make validator-test`: 107/107 OK (wiring regressions in lockstep).

## Policy change (owner direction, 2026-12-08): visibility-only lane guard

The exact expected-test count was deprecated lane-locally too — the
number of tests is not a quality measure anywhere; code coverage is the
adequacy gate, and the java25 lane is deliberately outside the coverage
denominator. `check_surefire_lane.py` no longer takes
`--expected-tests`; its contract is visibility only: reports present,
at least one test ran, zero failures/errors/skips. The Makefile recipe
dropped the flag, the `Java25LaneWiringTest` count-sync test was
removed (replaced by a pin that the recipe must NOT pass
`--expected-tests`), and AGENTS.md records the policy. TDD:
RED_187_04 (validator cells failing against the count-taking guard) →
GREEN_187_04 (the guard, recipe, and docs). The earlier wiring
description in this record (the `--expected-tests 11` bump) is
superseded by this section.

## Residuals (documented, deliberately unfixed)

- The record's diagnostic `message` text is JDK-build-specific; it is
  stored for forensics but excluded from every comparison, so a pin
  advance only re-records structural drift, not message churn.
- The catalog freezes the issue's three scope clauses and their
  pairwise/boundary interactions, not the full 17-record matrix
  (ServiceLoader-site cells stay 17-lane territory by design).
- `ic3`'s flat-name residual from #165 (a member type of an implicit
  class keeps the flat textual name for classic-arm facts) is
  untouched; the record pins the INDEX side only.

## Control objectives

The frozen 25 record is a configuration-drift control (FedRAMP
CM-2/CM-4, SOC2 CC-8 lineage; OWASP ASVS V14.2 build-pipeline
integrity): javac resolver behavior under the pinned toolchain becomes
a tamper-evident artifact whose silent drift fails CI, and the
exact-count lane guard keeps incomplete verification visible. No
runtime attack surface added (test-scope only).
