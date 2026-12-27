# PLAN-433 — S4: capture harness consistency — the tools/capture lane alignment (#321 split)

Issue #433. Slice `s4-capture-consistency`; stacking INDEPENDENT (rides
anywhere in the S1→S3 order). Rebuilt fresh off `origin/main @ 99d7a87c`
(main is identical to the reference diff base `f33d3858` on this slice's
ten files, so the reference delta `f33d3858..dba26e72` restricted to this
surface is the whole slice; anchors located by described shape, not line
number). The bounded spec of record below; ratified shape on issue #433.

## Requirements

- **R1 (six-file listing)**: `CaptureLaneSupport.HARNESS_SOURCES` is the
  ONE list of the six harness sources; the five lane tests' private
  `HARNESS` copies are deleted. Shared JSON row helpers (`candidateRows`,
  `candidateRow`, `onlyBinding`) hoisted into `CaptureLaneSupport`; the
  per-lane private copies deleted (fourteen in total: five `HARNESS`
  lists plus nine JSON helpers, two of the `onlyBinding` set beyond the
  reference delta). The
  empty-classpath compile still fails any missing file (mechanical
  enforcement unchanged).
- **R2 (merged-then-raw fold)**:
  `ContainerSurface.effectiveDefinition` is the single implementation of
  the merged-then-raw idiom; the three inline copies (CandidateScanner
  main loop, FactoryProductRules defined-pass, BindingScanner
  bound-target) consult it. `factoryBeanSourceClass`'s
  `mergedDefinition(factory, name, null)` site is NOT this idiom (it
  needs the null signal to abstain) and stays.
- **R3 (abstract classification)**:
  `ContainerSurface.abstractTemplate` — `isAbstract` off the definition
  when readable, else the Java-modifier check on the NON-INITIALIZING
  `getType` — shared by the candidate edge scan and the guard's
  defined-pass. The candidate main loop keeps its local check (its
  fallback needs the already-computed productType; a second getType call
  would be churn).
- **R4 (abstract-template edge exclusion — the behavior change)**: an
  ABSTRACT template definition contributes NO inbound edge: it never
  instantiates (Spring 5.3.31 `BeanDefinition#isAbstract`), so its
  stub-registered dependencies must not satisfy the proven-creation leg
  of `FactoryProductRules.factoryProductRow`. False-DEFINITE class: the
  phantom edge fabricates a creation the runtime never performed.
- **R5 (owner observation)**:
  `FactoryProductRules.ownerObservation` returns `ActiveOwnerObservation`
  {activeOwnerTypes (positionally parallel to activeBeans),
  partialOwnerKeys}; `BindingScanner`'s binding loop consumes it —
  `bindingOwnerType` runs ONCE per active bean (previously twice: guard
  + loop). `bindingOwnerType` is NEVER-NULL (factory arm returns the
  runtime type; `resolveSourceType` keeps a non-null resolved; the
  catch-all returns the runtime type) — documented in its javadoc; the
  two `if (ownerType == null) continue;` guards are removed.
- **R6 (unconditional unobservable-product flag)**: in the guard's
  defined-pass, a null `getType` sets `unobservableProductType`
  unconditionally — an active bean always has a non-null type (the
  candidate pass abstains on null BEFORE adding to activeBeans);
  probe-verified (P2).
- **R7 (MiniFactory arity spelling)**:
  `addLazyStaticProducerBean` spells the 8-arg `MiniBeanDefinition`
  constructor (supplierPresent=false explicit). Behavior-identical (the
  7-arg defaults the same value).
- **R8 (pins-nothing fixes)**: `AssemblyLaneTest` h12b/h12c assert the
  row's `candidateType`, not the `candidateId` the filter already
  matched.
- **R9 (frozen envelope)**: no schema/spelling change;
  `AnalysisContextLoader` unchanged; the only row-content change is R4's
  intended abstention; Assembly h12…h12c stay green.

## Acceptance cells

- **`h29h`** (FactoryProductLaneTest, NEW): a plain FactoryBean
  referenced ONLY by an abstract template — the mini's `productCreated`
  knob models the phantom reference, so the product cache holds a value;
  OLD code emits an active:true row (creation "proven" by a template
  that never ran — RED confirmed pre-fix at the pre-change tree's
  FactoryProductLaneTest:331),
  NEW code abstains. The cell supplies its own
  `package demo; public class TemplateHolder {}` source and carries
  `.appPackages("demo")` explicitly (the first gate of
  `factoryProductRow` is otherwise the operative abstention under BOTH
  code states and the RED leg never fires).
- Existing cells stay green (the discriminating net): h95/h95b
  (cross-pass merged-factory-method consistency), h58c/h58d (CodeRabbit
  PR #384 threads 5021519815/5022218437), h94i/h94j (threads
  5021624635/5021624651), the h29 family, h94f/h94g/h94h, Assembly h12
  family, S1 smoke.
- Sanctioned existing-test edits: the helper hoisting (five lanes) and
  the h12b/h12c assertion retarget (R8). No other test edits.

## Probes (PR-body receipts)

- **P1** (CandidateScanner :129 area / thread 5021519815): A/B run of
  the h58c holder shape plus the merged-map path on the pre-change and
  post-change harness — identical envelope bytes (p1a sha256
  `c5c8d7f96d1fafb87bafd6797603c0dae376e103038f442fa4d3eaf9cc56d7d2`
  on both sides), exit 0, no NPE.
- **P2** (FactoryProductRules :413 area / thread 5021624635): A/B run on
  the unobserved-producer shapes (h94i/h94j) — identical envelopes; plus
  the direct probe that a null-type name can never sit in activeBeans,
  making the unconditional flag behavior-preserving.
- Boundary probes N/A: no new substring/index arithmetic (R2/R3 helpers
  are orchestration over existing arithmetic-free paths).

## Gates (this slice's own hash; #367's receipts do not transfer)

`make adapter-test` (all six lanes), `make java-lint`,
`make adapter-coverage` (85% floor; the harness files are outside the
bundle denominator by construction), `make supply-chain-scan`,
`make license-inventory`.

## Residuals (safe direction, receipted in javadoc)

- A user class whose binary name merely contains `$$Lambda` abstains
  (HotSpot's real shape is `$$Lambda$N`).
- An instantiated singleton whose product type is generated or
  out-of-package is absent from activeBeans yet present in
  definedTypeCounts — a key collision abstains the owner class.
- `effectiveDefinition` falls back to the raw definition where the old
  main loop skipped (a merge surface RETURNING null — a non-Spring
  surface; Spring 5.3.31's `getMergedBeanDefinition` throws for unknown
  names and never returns null for a defined bean; the mini throws,
  matching Spring).
- The `abstractTemplate` fallback's two arms diverge from the old code
  only on surfaces where `isAbstract` is UNREADABLE: the guard's
  defined-pass is abstention-REMOVING (an abstract-`getType` definition
  leaves definedTypeCounts where the old code counted it) and the
  candidate edge scan is abstention-ADDING (its outbound edges are
  dropped). Both are unreachable on every contract surface
  (MiniBeanDefinition and Spring 5.3.31 `AbstractBeanDefinition` always
  expose `isAbstract`; both factories throw for unknown names). The
  null-type sub-arm keeps the old keep-the-edges behavior (the proposed
  safe-direction flip would break h94j's receipted abstain-all
  ordering).
- The candidate main loop's local abstract check and the shared
  helper's fallback can classify differently only on a surface lacking
  `isAbstract` where the producer-resolved productType and the
  non-initializing `getType` disagree — same unreachable family.

## Stop condition

>10 CodeRabbit rounds or a diff nobody can hold in mind ⇒ STOP and
re-split per AGENTS.md.
