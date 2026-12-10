# RESOLUTION-213 — Verify ArC 3.40.1 registration of STATIC inherited @Observes methods (K33, #172 follow-up)

Issue: #213 (finding 1 of the RESOLUTION-172 post-implementation review).
Branch: `issue-213-static-observers` (from origin/main @ 1338f616).
Plan: PLAN-213 (3 adversarial rounds; round-3 verdict PLAN-SOUND, loop
terminated with zero new addressable findings).
Outcome: the issue's **step-3 branch** — ArC 3.40.1 REGISTERS static
inherited observers, so K33 stays an emission and is upgraded from the
adapter-consistency contract to the first-hand ArC claim; the symmetric
K96 pin closes the direct/candidate channel. No production behavior
change.

## Receipts (arc-processor 3.40.1 javap, first-hand)

Disassembled from
`~/.m2/repository/io/quarkus/arc/arc-processor/3.40.1/arc-processor-3.40.1.jar`
(`javap -c -p`); independently re-verified by the plan-review rounds
(plan r2 trace + r3 re-disassembly).

- `BeanDeployment.findBeans` collects `@Observes`/`@ObservesAsync`
  methods with **no staticness filter** (offsets 1015–1048 / 1102–1135;
  `computeIfAbsent` map add at 1033, `Set.add` within 1041–1048, before
  the declaring-class abstract check at 1049–1057).
- The **inherited superclass walk shares that exact collection path**
  (offsets 813–1221: `superName` at 1185,
  `IndexClassLookupUtils.getClassByName` at 1206–1212; the two
  `Modifier.isStatic` calls in the method sit at 272 and 1670, both
  OUTSIDE the observer sweep; signature dedupe at 867–874 via
  `MethodSignatureKey`, staticness ignored).
- `ObserverGenerator.lambda$generateNotify$33` **actively supports static
  observers**: `Modifier.isStatic(MethodInfo.flags())` at offsets 62–68
  (`isStatic` invokestatic at 65), static-invoke branch at 144
  (`iload` of the flag at 142; `ifne 522` at 144)
  — first-class support, not tolerance.
- **No static-observer rejection exists in the jar** (whole-jar scan of
  every class's constant pool, 316 classes): the only "must not … static"
  string is the unrelated `"%s bean must not declare non-static final
  methods …"` (`Beans.class`). Quarkus #7938's historic rejection is gone
  in 3.40.1. Jakarta CDI 4 §10.4 ("may be either static or non-static")
  is satisfied by ArC's behavior.

## What landed (CELLS_213, 2ce14b41 — pins + javadoc only)

- **New pin K96** (`k96DirectStaticObservesOnConcreteBeanEmits`): a
  concrete `@ApplicationScoped` class declaring a
  `static void onStaticEvent(@Observes String)` EMITS — the first cell
  whose expectation is a first-hand ArC claim, and the candidate-channel
  half of the static × `@Observes` pairwise (symmetric kill cell with
  K33: a future staticness gate slipping into either the candidate
  conjunct or Gate.BEAN itself redds K96 or both).
- **K33 javadoc upgrade** (sanctioned by the issue, step 3): from
  "documents the adapter's consistency, not an ArC claim" to the
  grounded claim citing these receipts. Assertion untouched.
- **`InheritedObserverScanning.isAbstractObservesBeanBase` javadoc**
  (comment-only): the matching "Staticness is deliberately not consulted
  — … (K33, the adapter-consistency contract)" paragraph now cites the
  ArC 3.40.1 no-static-filter receipts instead of the consistency
  argument.
- **PLAN-213** committed with the cells (plan-vs-implementation
  coherence).

## Mutation receipts (temporary production mutations, recorded by run)

Focused serial runs (`-Dtest=…k33…+…k96…`) for m1/m2; full
`FrameworkEntrypointFactsTest` (320 tests) for m3.

- **m1 — evidence channel** (static-method skip in
  `InheritedObserverScanning.observesMethodSignatureKeys`): red exactly
  **{K33}** (`expected: <1> but was: <0>`, facts `[]` — the base never
  enters `quarkusBeanEvidenceTypes`); **K96 green**.
- **m2 — candidate channel, Quarkus-scoped** (in `gateAllows`'
  Gate.BEAN branch: static Quarkus methods require evidence membership —
  the channel-discriminating realization of the plan's candidate-conjunct
  decline): red exactly **{K96}** (`expected: <1> but was: <0>`);
  **K33 green** (evidence membership short-circuits). Quarkus
  `@Scheduled` untouched (static methods short-circuit in
  `Gate.BEAN_OR_DECLARED_STATIC` before this gate); Spring untouched
  (mutation is framework-scoped).
- **m3 — blanket symmetrical decline** (`!staticMethod && …` in
  Gate.BEAN itself, both frameworks): red **exactly {K33, K96}** over the
  FULL 320-test FrameworkEntrypointFactsTest run — zero Spring collateral
  (the suite has no static Spring listener cells), proving the two pins
  jointly close the whole static dimension: no staticness gate can
  land in either channel without reddening at least one of them.

All three mutations restored; `git diff` empty against CELLS_213 before
the gates.

## Gates

- `make adapter-test`: zero failures (post-restore full suite run).
- `make java-lint`: PASS, zero new findings.
- `make adapter-coverage`: 85.0 line floor met (test-only change; no
  raise expected or attempted).

## Residuals

None new. The static dimension of the `@Observes` family is now fully
pinned on both channels, each grounded in first-hand ArC 3.40.1
receipts. Post-implementation review round 1 dispositioned:

- K96 javadoc symbol citation corrected (review finding 1): the
  candidate conjunct lives in `isBeanDeclared` —
  `isQuarkusBeanCandidateDeclared` — not "isQuarkusBeanDeclared".
- K33's ASSERTION MESSAGE intentionally still reads the
  consistency-contract phrasing (review finding 2): PLAN-213 froze the
  assertion ("the assertion is untouched"), and the failure message is
  part of the assertion line; the grounded rationale lives in the
  javadoc directly above. Deliberate, not stale — a message edit would
  exceed the issue's javadoc-only sanction.
- F3 offset citation harmonized to 62–68 across PLAN/RESOLUTION (review
  finding 3).

Historical note for the AGENTS backlog (out of scope here):
AGENTS.md still references `config/coverage-floor.json` and
`make validator-test`, which no longer exist at HEAD (the floor is
native JaCoCo in pom.xml) — flagged by plan-review rounds 2–3 as an
AGENTS hygiene item, not a #213 defect.
