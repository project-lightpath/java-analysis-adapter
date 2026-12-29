# PLAN-454 — the beanKind kind-decline channel (issue #454, row 2 of #444)

Branch `beanKind-abstention-454`, cut from origin/main @ `e75937f2`
(PR #453's squash head). Design of record: issue #454 (the owner's
authorization), PLAN-444 §6.1 (identical design), DD-002 (the
decline-on-blindness contract this extends). This document is the
bounded slice spec: requirements, design deltas beyond §6.1, the cell
roster, probes, gates, residuals.

## 1. The defect (probed at e75937f2; PLAN-444 §6.1's receipts)

`beanKind` (TL17:21-39) classifies through the escape-filtered
`canonicalSpringAnnotation` precedence loop. On a file bearing a
unicode escape outside import territory, a qualified canonical
`@org.springframework.stereotype.Service` beside a simple `@Component`
reads kind **`Component`** — the Service-first precedence lost,
silently (miss-direction; the candidate still forms). The wrong-kind
`repository_interface` shape is unreachable (probed, PLAN-444 §6.1:
the candidate gate shares the filtered view; pinned in-tree by
`beanKindPinsTheEscapeFilteredConsult`).

Why decline/reuse cannot serve (issue #454, verbatim design): the kind
is a scalar `String` on `BeanCandidate` — a declined kind has no
channel; reusing `qualifierAbstention`/`mirrorAbstention` would
misattribute the lookup kind (the family-separation discipline,
`JavacAbstentionEvidence` contract javadoc :24-46, :152-158); a
sentinel kind string would change every kind consumer's contract (the
`repository_interface` gate at `FrameworkBeanScanning:89`,
`BoundedFrameworkModelSpringFacts:43`, the identity rows at
`BoundedFrameworkModelIdentity:213/228/247`,
`SootUpRepositoryDeclaredInvokes:32`, fact rendering) — a dropped
promised behavior. The owner authorized the ADDITION on this slice.

## 2. The design (issue #454's four parts, made concrete)

1. **Eighth evidence slot.** `BeanCandidate` gains
   `JavacAbstentionEvidence kindAbstention` after `conditionAbstention`
   (the fail-closed group; the wildcard markers stay last). Compact
   constructor null-normalizes; the 3-arg convenience constructor and
   both full-constructor call sites (`FrameworkBeanScanning:86`
   type-candidate, `:280` producer — hardcoded kind `"producer"`, no
   kind consult, `NONE`) carry the arithmetic.
2. **Key family.** `JavacAbstentionEvidence.kindAttributes()` →
   `keyedAttributes("javacKindAbstention")` (the `profileAttributes`
   precedent, :186-188); the contract javadoc's fail-closed
   enumeration (:29-40) gains the code. Abstention code:
   **`kind_mirror_unattributed`** (the `qualifier_mirror_unattributed`
   naming precedent — the escape-blind canonical consult's decline);
   member identity: the type name (the class-level
   `qualifierOutcome` precedent, `FrameworkBeanScanning:129-130`).
   Fail-closed: the wrong-kind candidate KEEPS its fallback kind
   (`Component`), carries the evidence, and the matched fact caps at
   UNRESOLVED — the `BoundedFrameworkModel:457-459` symmetric-cap
   precedent extended, not a kind-value change. The cap's fabrication
   class: kind participates in NO matching filter (verified — the
   certainty request's filter chain touches qualifiers/profiles/
   conditions/type shape only), and the repository-fact IDs embedding
   `candidate.kind()` are unreachable for a kindAbstention candidate
   (the repository override never consults beanKind) — so the wrong
   kind corrupts neither matching nor identity TODAY; the cap guards
   the kind label the CANDIDATE RECORD carries and its consumers, and
   every future kind consumer, per the owner-authorized fail-closed design (issue #454),
   at the attestation-chain cost of excluding such facts from
   DEFINITE chains (decline-direction, receipted).
3. **Detection** (`FrameworkBeanScanning`, the
   `escapeDeclinedQualifiedPrimary` placement precedent :433-441):
   fires when the file is escape-blind under the JFQF BLANKET detector
   (`MintArbitrationImportGuards.unicodeEscapePresent(null, file)`,
   JFQF:235 — the threading-family over-decline INHERITED knowingly,
   issue #454's receipt instruction; NOT re-derived) and the class
   block carries a QUALIFIED CANONICAL occurrence of a beanKind name
   (`carriesQualifiedCanonicalOccurrence`, TL09:78-83 — the shared
   escape-decline probe; the admitting shape: the occurrence exists
   textually, exactly JFQF's null-file-consult clause) over the
   beanKind name set (Service/Component/Repository/Configuration/
   Controller/RestController/Named — TL17:33, the consult's own list),
   with the canonical set taken from the CONSULT'S own
   `canonicalSpringAnnotationTypes(name)` (TL13:260 — the union
   consult, not the bean table JFQF uses; identical at HEAD, pinned to
   the consult so the mirror cannot diverge from it later). The block
   is the RAW `file.classAnnotationBlock()` the consult itself scans
   (TL12:54) — deliberately NOT the `maskAnnotationArguments` the
   `@Primary` precedent applies: the Primary probe guards a mint
   (facts-gated, import-position admits), this probe mirrors the
   consult's blindness (blanket, all escapes) — the asymmetry is the
   two detectors' own, receipted as R2.
   **Wiring**: the evidence is computed ONLY in the non-repository arm
   of `addTypeCandidate` (beside the `scanner.beanKind(...)` call,
   FBS:89), and ONLY when the Quarkus list did not answer (the same
   `hasAnnotation` short-circuit TL17:23-31 applies — a QUARKUS
   candidate whose kind the Spring loop produced keeps the detection,
   the consult ran); the repository override (`repository_interface`)
   and the producer arm (hardcoded kind `"producer"`) never consult
   beanKind → no detection. The Quarkus-unanswered arm (a QUARKUS
   candidate whose kind the Spring loop produced) is UNCONSTRUCTIBLE
   for type candidates: the Quarkus candidate gate
   (`cdiBeanDeclared` → `cdiBean`) requires a CDI scope, `Stereotype`,
   or `Named` in the class block — every one is a
   `QUARKUS_KIND_ANNOTATIONS` name, so the Quarkus loop always
   answers first; receipted, not cell'd.
4. **Cap + attributes.** `BoundedFrameworkModel.certainty` :457-459:
   the symmetric candidate-side cap's anyMatch gains
   `candidate.kindAbstention().present()`. `candidateEvidence` :867
   pattern: `attributes.putAll(candidate.kindAbstention()
   .kindAttributes())` beside the qualifier family's line.

### 2.1 Detection does NOT gate on precedence rank

A dropped name ranking BELOW the surviving kind (simple `@Service` +
qualified `@Component` dropped) cannot change the kind answer, yet the
mirror declines (the consult was blind; the dropped spelling could
have been any name). RECEIPTED as the designed over-abstention (R1)
— the JFQF mirror semantics ("a surviving simple family no longer
masks the drop", PLAN-444 §2.2), not a precedence-indexed predicate.

## 3. Acceptance cells

Home: `JavacQualifierDeclineAuthorityTest` (@Isolated-adjacent lane;
the `beanKindPinsTheEscapeFilteredConsult` pin's home). Every decline
cell carries its counterfactual twin (PR #453's rule).

| # | Cell | Kind | Pins |
|---|------|------|------|
| K1 | AMEND `beanKindPinsTheEscapeFilteredConsult` (plan-sanctioned) | RED | Keeps both existing pins (qualified-only forms NO candidate; BothKinds kind `Component`); ADDS the voice: `kindAbstention()` present, code `kind_mirror_unattributed`, member `demo.BothKinds`; the comment's follow-up-family note superseded |
| K2 | NEW `kindDeclineCapsTheMatchedFact` (@Tag sootup) + in-cell escape-free twin | RED | BothKinds + unique-type Consumer: fact certainty UNRESOLVED, `javacKindAbstention`/`javacKindAbstentionMember` attributes present, callee unchanged (visibility, not matching); twin: clean file → kind `Service`, no evidence, fact certainty the ladder's own answer (PROBED at the fix batch: POSSIBLE — no binding-metadata rows at this fixture shape; the escape arm's UNRESOLVED is the kind cap's alone) |
| K3 | NEW both-flags pin (the §9.9 fresh-context loop) + the clean-file negative on both flags | RED | FLAG=true keeps the abstention (the kind consult is the TEXTUAL canonical consult — no mirror repair exists; distinct from the qualifier lane's flag-on repair); the clean arm asserts silence on both flags (the detection is flag-independent in BOTH directions) |
| K4 | NEW valued-shape two-family cell + clean-valued twin | RED | `@Service("svc")` qualified dropped beside simple `@Component`: `kindAbstention` AND `qualifierAbstention` both present (the name-bearing qualifier drop fires the JFQF class-level decline) — the family-separation pin; the clean-valued twin (escape-free) asserts kind `Service`, no `kindAbstention` |
| K5 | NEW foreign-qualified control | KEEPER | `@missing.Service` (DECLARED fixture stub — the positive-control discipline) beside simple `@Component` on the escape file: no `kindAbstention` (lookalike suppression — the capture fails the table) |
| K6 | NEW truncated-capture control | KEEPER | `@org.springframework.stereotype.Service$Other` on the escape file: no `kindAbstention` (the occurrence NAME FILTER rejects the `$`-continuation at TL09:37-39 — `endsWith("." + name)` fails — so the consult itself never saw it; nothing it would admit was dropped) |
| K7 | NEW repository-arm control | KEEPER | Repository-contract candidate, qualified dropped Service + escape: kind `repository_interface`, no `kindAbstention` (the override answered; the consult never ran) |
| K8 | NEW import-position over-decline receipt (@Tag sootup, fact-level) | RED | Escape ONLY inside an import (`import ja\u0076a.util.List;`): the kind consult ADMITS (facts-gated QCR) → kind `Service`; the blanket detector still fires → `kindAbstention` present, the matched fact capped UNRESOLVED with the `javacKindAbstention` attribute — R2 pinned as designed at BOTH levels |
| K10 | NEW precedence-certain over-abstention pin | KEEPER | The dropped qualified spelling ranks BELOW the answering name (`@Component` simple + `@org…Repository` dropped): kind `Component` (certain), `kindAbstention` STILL present — R1 pinned as designed. The same-name shape is illegal Java (duplicate annotation type) — unconstructible, receipted here |
| K9 | NEW Quarkus control | KEEPER | `@ApplicationScoped` bean with a qualified canonical Spring Service dropped on the escape file: kind `ApplicationScoped`, no `kindAbstention` (the Quarkus list answered) |

## 4. Probes (empirical; scratch probes live outside the tree)

- P1 ground truth at the RED commit: re-quote PLAN-444 §6.1's probe
  (BothKinds kind `Component`, no evidence channel) and the twin
  (clean file → `Service`).
- P2 RED observations for K1-K4, K8 (`-Dtest` failures quoted in the
  RED commit message); KEEPERs: the kind-VALUE assertions verified
  passing pre-change; the no-`kindAbstention` absence assertions land
  with the RED compile stub (the field does not exist pre-change).
- P3 boundary matrix per AGENTS: capture class (qualified canonical —
  declines; foreign qualified — suppressed; simple — untouched;
  `$`-continuation — suppressed) × escape position (non-import — declines; import-position — over-decline, K8; the position axis collapses to import/non-import because the blanket detector reads the whole FILE, MAIG:134-137, and the consult's decline is the facts-gated QCR arm, QCR:119 — any non-import position behaves identically) × value class (valued —
  K4; bare — K1) × lane (Spring flag off — K1; Spring flag on — K3;
  repository — K7; producer — scratch-probed NONE; QUARKUS — K9).
  The 7-name axis: Service cell'd (K1); one more name scratch-probed
  (Named, the `javax.inject.Named` table edge) — the set iteration is
  structural. One occurrence-shape probe: the SPACED qualified
  spelling (`@ org . springframework . … Service`) — TL09:54-64
  normalizes the head, so the detection should fire; the one qualified
  shape the fixtures never spell spaced.
- P4 timing: the detection adds one uncached whole-file escape scan
  per candidate on escape-bearing files (the MAIG retention trade,
  PLAN-444 §2.2's receipt); quote the suite timing delta at EVIDENCE.

## 5. Gates

`make adapter-test` / `make java-lint` / `make adapter-coverage` (85%
floor) after every item, on helios08 via the git-bundle pattern;
RED/GREEN/REFACTOR/EVIDENCE commits per AGENTS TDD; saga-detector zero
before any push; the OCR pass and the 4-run corroboration ensemble
read zero new actionable findings before push.

## 6. Residuals ledger (this slice)

- **R1** precedence-blind decline (§2.1): a dropped name ranking below
  the surviving kind still abstains — decline-direction, the JFQF
  mirror semantics, pinned by K10. Same class: a qualified canonical
  occurrence whose
  root SHADOWS (QCR:123-133) was declined even on a clean file — the
  detection still fires there (occurrence-existence is the admitting
  clause; there is no value to consult), decline-direction. The
  same-name shape (a simple and a qualified spelling of one
  annotation type) is UNCONSTRUCTIBLE — duplicate annotations are
  compile errors under any spelling.
- **R2** import-position-escape over-decline: INHERITED from the JFQF
  blanket detector (issue #454: "receipt it, do not re-derive") —
  pinned by K8; the closure is the #425 facts-gated consult family.
- **R3** the kind consult has NO flag-on repair (no mirror correlation
  exists for the textual canonical consult): the abstention voices on
  BOTH flags — pinned by K3; decline-direction.
- **R4** sibling consults reading the same filtered view for
  kind-adjacent gates (`FrameworkRouteScanning:86` RestController,
  `SourceMetadataScannerFrameworkLayer00:236-238`) are OUT OF SCOPE
  (row 6's per-fact-channel problem class; named for the follow-up
  ledger).
- **R5** `sourceAnnotations`'s designed miss (PLAN-444 §5 row 4)
  keeps its census receipt — unchanged by this slice.
- **R6** no CR-1 analogue for the kind family (ensemble probe, the
  1/4 HIGH refuted): a kind-declined competitor removed by the
  qualifier filter is removed on TRUE MERITS — its qualifier set is
  known (kind empties nothing), so its ineligibility is proven and
  the clean winner's fact is truthfully DEFINITE (probed: qualifier-
  requested injection, kind-blind competitor with a known mismatched
  qualifier, binding rows present → `demo.CleanBean` at DEFINITE). The
  CR-1 capture at `BoundedFrameworkModel:243-244` stays
  qualifier-only by design; adding kind there would downgrade provable
  facts.
