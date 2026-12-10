# PLAN-213 — Verify ArC 3.40.1 registration of STATIC inherited @Observes methods (K33, #172 follow-up)

Status: IMPLEMENTED (CELLS_213 2ce14b41 → EVIDENCE_213; 3 adversarial
plan-review rounds, verdict PLAN-SOUND round 3 with zero new addressable
findings; mutation receipts m1/m2/m3 and gates in RESOLUTION-213).
Issue: #213
Branch: `issue-213-static-observers` (from origin/main @ 1338f616)
Methodology: TDD (this change is cells + docs ONLY — no production change),
RED-style mutation receipts still prove both cells guard their arms.

## 0. Artifact-verified facts (preflight, all first-hand)

Source: `~/.m2/repository/io/quarkus/arc/arc-processor/3.40.1/arc-processor-3.40.1.jar`,
`javap -c -p` (`BeanDeployment`, `ObserverGenerator`, whole-jar constant-pool
scan). Scratch disassembly is ephemeral (opencode temp dir), not committed;
the offsets below are the receipt.

- **F1 — findBeans registers static `@Observes` with no staticness filter.**
  The per-class method sweep (`BeanDeployment.findBeans`, bytecode offsets
  1015–1048 for `OBSERVES`, 1102–1135 for `OBSERVES_ASYNC`) adds ANY
  `@Observes`-annotated method into the observer map
  (`Map.computeIfAbsent` at 1033, `Set.add` at 1041–1048) before the
  declaring-class abstract check at 1049–1057. There is no
  `Modifier.isStatic` branch anywhere in the collection path.
- **F2 — the inherited superclass walk shares that exact code.** The same
  sweep runs on the superclass-chain loop (`findBeans` offsets 813–1221:
  `superName` at 1185, `IndexClassLookupUtils.getClassByName` at 1206–1212,
  dedupe at 867–874 via `MethodSignatureKey` — staticness ignored). A
  static `@Observes` inherited into a subclass bean registers through the
  same arm as an instance one.
- **F3 — ObserverGenerator actively supports static observers.**
  `ObserverGenerator.lambda$generateNotify$33` reads
  `Modifier.isStatic(MethodInfo.flags())` (offsets 62–68) and branches at
  144 (`iload` of the flag at 142; `ifne 522` at 144): static observers skip
  declaring-provider acquisition and
  are invoked statically — first-class support, not tolerance.
- **F4 — no static-observer rejection exists anywhere in the 3.40.1 jar.**
  Whole-jar scan of every constant pool for a "static"-qualified observer
  prohibition: none. The only "must not … static" string in the jar is
  `"%s bean must not declare non-static final methods …"` (`Beans.class`,
  unrelated). Quarkus #7938's historic rejection is gone in 3.40.1.
- **F5 — adapter state (current main).** K33
  (`k33InheritedObserverStaticMethodEmits`) pins the static-inherited
  emission; its javadoc documents it as a consistency contract, "not an
  ArC claim" — the gap this issue closes. The DIRECT arm's static
  `@Observes` emission (Gate.BEAN ignores staticness) has NO dedicated pin
  today; the closest cells are K8 (concrete + instance `@Observes`) and
  K6 (abstract + static `@Scheduled`, different raw-index arm).

## 1. Decision

ArC 3.40.1 REGISTERS static inherited observers (F1–F4) ⇒ the issue's
step-3 branch: **keep K33 as an emission and ground it.** No production
change; no symmetric staticness gate is warranted (a gate would fabricate
a decline against ArC's actual behavior — the wrong direction).

## 2. Work items

1. **K33 javadoc upgrade** (test-only edit, sanctioned by the issue):
   replace the "documents consistency, not an ArC claim" wording with the
   ArC-3.40.1-grounded claim, citing RESOLUTION-213 (F1/F2/F3). The
   assertion is untouched.
2. **New pin K96 — direct-arm static `@Observes`** (the first cell whose
   expectation is now a first-hand ArC claim, and the symmetric kill cell
   so a future staticness gate on the direct emission cannot land silently
   — the same symmetry logic the issue applies to the decline branch):
   fixture `quarkusRoot("quarkus-k96/src/main/java")`, concrete
   `@ApplicationScoped` class declaring
   `static void onStaticEvent(@Observes String)` ⇒ EMITS
   (`framework_entrypoint` fact, certainty as emitted today).
   Verified green at HEAD before commit (the pin protocol of P2.14.2 —
   pins are verified GREEN at HEAD, no RED partition exists for them).
3. **RESOLUTION-213**: receipts F1–F5 with bytecode offsets, the m1/m2
   mutation partitions, gates.
4. **PLAN-213 status update** at delivery.

## 3. Test matrix

| Cell | Shape | Expect |
|------|-------|--------|
| K33 (edit) | javadoc only — static `@Observes` on abstract bean-annotated base + concrete subclass bean | unchanged: emits |
| K96 (new pin) | concrete `@ApplicationScoped` class with `static void onStaticEvent(@Observes String)` | emits |

Pairwise: static × direct (K96) and static × inherited (K33) now cover
both emission channels of the static dimension — K33's fact rides
`quarkusBeanEvidenceTypes` membership (the inherited-observer evidence
channel) while K96 declares its own bean class through the candidate
channel; both funnel into the ONE `@Observes` scan
(`FrameworkEntrypointScanning.entrypointMethods`, Gate.BEAN). The cells
therefore guard the two ways a future staticness gate could be inserted.

## 4. TDD protocol

No production change ⇒ no RED/GREEN pair. Commit record (the P2.14.2
pins-only precedent — cells verified GREEN at HEAD, then an EVIDENCE
commit carrying gates and mutation partitions):

- **CELLS_213**: K96 pin + K33 javadoc upgrade (+ this plan). Commit
  message states the pins-only exemption explicitly: no RED partition
  exists for pins (P2.14.2 precedent — PLAN-159 §P2.14.2 — and the
  `SCENARIOS_166` precedent for non-vocabulary commit names).
- **EVIDENCE_213**: gates results and the mutation receipts below folded
  into RESOLUTION-213.

Receipts:

1. **Pin verification**: K96 (and re-read K33) green at HEAD before any
   commit; scratch probe class deleted before the gates (fa12ba9d lesson).
2. **Mutation receipts** (temporary production mutations, focused K-cell
   run, then restore; full red/green partitions recorded by run).
   Architecture note (round-1 plan review): there is ONE
   `@Observes` scan (`FrameworkEntrypointScanning.entrypointMethods`,
   Gate.BEAN), and the "direct" vs "inherited" channels are the two
   disjuncts of `isBeanDeclared`
   (`quarkusBeanEvidenceTypes.contains(type) ||
   isQuarkusBeanCandidateDeclared(...)`); `InheritedObserverScanning` only
   feeds the evidence set and never emits. The mutations are therefore
   CHANNEL-DISCRIMINATING, not arm-local:
   - m1 (**evidence-channel mutation** — the closest realization of
     "decline static on the inherited route"): add a static-method filter
     in `InheritedObserverScanning` (`observesMethodSignatureKeys` or the
     base predicate) so the base never enters `quarkusBeanEvidenceTypes`
     ⇒ red exactly **{K33}**; K96 stays green (its class is its own bean
     candidate, evidence channel untouched).
   - m2 (**candidate-channel mutation**): thread `staticMethod` from
     `gateAllows` into the Quarkus branch of `isBeanDeclared` and add a
     static-method decline on the `!quarkusBeanEvidenceTypes.contains`
     (candidate) conjunct — the branch is Quarkus-scoped, and the
     `@Scheduled` path is unaffected because static methods short-circuit
     in `Gate.BEAN_OR_DECLARED_STATIC` before this gate ⇒ red exactly
     **{K96}**; K33 stays green.
   - m3 (**blanket-gate mutation**, the symmetry receipt): apply a
     static-method decline inside Gate.BEAN itself (or the shared
     `@Observes` scan) ⇒ red **⊇ {K33, K96}** — proving the two pins
     jointly close the whole static dimension, and demonstrating why a
     naive future gate cannot slip past either pin (Gate.BEAN is also
     Spring's listener gate, so any Spring static-listener collateral is
     recorded in the same run, not a partition failure).
   All partitions are recorded by run in RESOLUTION-213; if an attempted
   mutation mis-targets (the r2/r3 lesson from #169), the mutated run is
   discarded and the corrected run is the receipt.
3. **Gates**: `make adapter-test` (zero failures), `make java-lint`
   (zero findings), `make adapter-coverage` (floor 85.0, no raise
   expected — test-only).

## 5. Delivery steps

1. CELLS_213 + EVIDENCE_213 as above.
2. Push; open the PR closing #213; monitor the pipeline to green.
3. Post `@coderabbitai full review` on the PR and disposition all findings
   before merge (AGENTS "Before pushing").
4. Update PLAN-213 status; RESOLUTION-213 lands under docs/resolutions/.

## 6. Blast radius / risks

- No production code touched ⇒ no scan-global diagnostic, no certainty
  change for any existing cell. The two edits are one javadoc block and
  one added test method.
- Risk 1: K96 turns red at HEAD (the direct arm unexpectedly declines
  static `@Observes`). That would contradict F5's reading of Gate.BEAN —
  if it happens, the pin becomes a RED cell and the issue's decline
  branch (step 2) activates with a receipt; do NOT force it green.
- Risk 2: review questions the whole-jar "no rejection" scan (F4). The
  scan covered every class in the jar plus `bcextensions`; the observable
  rejection vocabulary in ArC is a `String` constant in this artifact, so
  the vacuous scan is sound; javap-based, first-hand.

## 7. Confidence

**0.93.** The decision rests on four independent first-hand receipts
(F1–F4) that all point the same way, and the change itself carries no
production risk. The residual 0.07: bytecode-offset interpretation (an
unmapped invokedynamic lambda could in principle hide a filter —
mitigated by F3/F4's independent evidence), and the direct-arm emission
not yet run at HEAD (Risk 1 handles it: a red pin is evidence, not a
failure).

## 8. Commit-record note (K33 javadoc edit)

The K33 javadoc revision is a doc-only change inside the test — allowed
by the plan; AGENTS "zero edits to existing tests" is satisfied because
the issue itself sanctions the K33 re-pin (issue step 3: "attach the
receipt reference to its javadoc").
