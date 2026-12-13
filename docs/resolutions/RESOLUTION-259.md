# RESOLUTION-259 — Canonical @Path identity for both bean-gate twins (E-add-3)

Issue #259 (carved from #250 task 3, deferred behind #246-B per
PLAN-250 §1 and the owner's "after, not beside it" — issuecomment-
7652867061). Plan: `docs/plans/PLAN-259.md` (PLAN_259_01..04, four
adversarial review rounds: round 1 NEEDS-WORK 0.75 → two open JLS
cells closed; round 2 IMPL-SOUND 0.90 → five folds; round 3 0.88 → two
folds; round 4 READY-FOR-RED 0.95, zero addressable findings, the
JLS 7.5.1 same-CU collision claim javac-probed).

## The dependency preflight (the pickup checklist's first box)

PR #247 (#246 items A-F, including item B — the
`memberTypeShadowsImportFor`/`...ForHeader` guard on
`canonicalAnnotationOccurrences`) was merged into origin/main at
`a50d820e` (2026-12-13T18:32:38Z). The branch is based on that merged
state (origin/main IS an ancestor of HEAD) — the policy builds on the
guarded 6-arg form as planned; no deferral.

## What landed (GREEN_259_01)

`FrameworkInjectionScanning`: one canonical set
(`CANONICAL_PATH_ANNOTATIONS = {jakarta.ws.rs.Path, javax.ws.rs.Path}`)
and one shared helper `canonicalPathDeclared(file, owner, maskedBlock)`
— both bean-gate twins call it and nothing else changed:

- the file-level `componentOrPath` @Path disjunct (canonical,
  headerScoped=true, owner `file.typeName()`), and
- the `memberGatewayAllows` nested arm (same helper, owner = the
  nested owner's `$`-form runtime name).

The K127h mask chain is retained verbatim at both arms (the canonical
identity is ADDED over the masked block, never substituted for it).
No per-arm divergence is structurally possible (the E-add-1/2 class);
the Spring arms are untouched.

Positive controls stayed green with ZERO edits: K121 (nested jakarta
@Path admits, 2 facts) and K127h (file-level masked chain) — both
verified in the GREEN run.

## Cells (RED_259_01, FrameworkEntrypointFactsTest — tests only)

| Cell | Shape | Direction |
|---|---|---|
| K259a | file-level same-package `@Path("/x")` lookalike | RED→decline (1 fact minted pre-fix) |
| K259b | nested-arm lookalike (K121 shape, import swapped) | RED→decline (2 facts pre-fix) |
| K259c | member `@interface Path` shadows the canonical import (JLS 6.4.1; the #246-B hard case) | RED→decline (1 fact pre-fix) |
| K259d | self-member namesake at its own header (JDK-4901280: binds the import) | PIN admit |
| K259e | javax spelling, both twins | PIN admit |
| K259f | qualified `@jakarta.ws.rs.Path` beats the lookalike | PIN admit |
| K259g | explicit import beats the other-CU same-package competitor (JLS 6.4.1) | PIN admit |
| K259h | sibling-top-level namesake out of scope at another type's header (z23c10) | PIN admit |

RED receipt (targeted surefire, bootstrapped Maven, release 17):
Tests run 8, Failures 3 — exactly a/b/c, with exactly the predicted
fact counts. GREEN receipt: Tests run 10 (8 K259 + K121 + K127h),
Failures 0.

## Residuals (the boundary ledger, PLAN-259 §3 — never fixed in-PR)

- On-demand imports (`import jakarta.ws.rs.*;` + simple `@Path`):
  declines — `importedTypes` reads explicit imports only; family-wide
  for every `canonicalAnnotationOccurrences` consumer (a twins-only
  wildcard arm would fork the canonical family's rigor — the
  E-add-1/2 class). Decline-direction.
- Same-package-canonical files (`package jakarta.ws.rs;` declaring
  `@Path`, no self-import): declines. Pathological; family-wide.
- Whitespace-qualified imports (`import jakarta . ws . rs . Path;`):
  invisible to import resolution (TextLayer06:80; PLAN-250 §10.3).
  Decline-direction.
- Whitespace-qualified annotation NAMES
  (`@jakarta . ws . rs . Path(...)`): NO occurrence is produced at all
  (the occurrence regex TextLayer09:25-26 is tight) — decline. The
  #250 whitespace-tolerance lives in the MASKER (TextLayer07:152-160),
  a different seam. Decline-direction.
- Cross-file inherited member namesake (superclass declares member
  `@interface Path`): the guard reads same-FILE declarations — the
  twins ADMIT where javac binds the superclass member. ADMIT-direction
  (the one false-DEFINITE entry), the #246 guard family's own recorded
  residual scope (PLAN-246 §B, the FLPATH-5124 family). Boundary
  sentence in the helper javadoc.
- K127h malformed-annotation masker leak: unchanged, pre-existing,
  false-positive direction, pinned by the K127 family.
- File-level guard-decline branch (impl-review observation): an
  ordinary top-level type has no proper in-file ancestor, so
  `memberTypeShadowsImportForHeader` can never fire at the file-level
  twin for ordinary CUs — the branch is reachable only for
  compact/implicit-class file shapes; the file-level owner argument is
  pinned on the ADMIT side only (K259d's equals fast-path), covered
  structurally by the one shared helper (PLAN-259 §2's cross-cell
  disposition).

## Sibling sites (PLAN-259 §4 — documented, no changes)

The other simple-name `@Path` sites are NOT bean-gate admissions and
stay simple-name, each carrying this record as its boundary + E-family
link (#243/#246-class): `FrameworkRouteScanning:75` (quarkusClassPath
probe), `:276-278`/`:344` (method route mirrors), `FrameworkRouteValues:
72-75` (route-value extraction — javac mirror authoritative when
present), `SourceMetadataScannerState:170` /
`TextLayer16:175-176` (name-classification/symbol lists). A canonical
route-mechanism registry (the FES AnnotationMechanism lane) for plain
Jakarta REST routes is a follow-up family candidate, not in-PR.

## Evidence (EVIDENCE_259 receipts)

- `make adapter-test`: BUILD SUCCESS, zero failures — 1602 tests
  (default, 1 skipped pre-existing), 1 (large-archive), 321 (sootup);
  all executions zero failures (run on GREEN tree, 2026-12-13).
- `make java-lint`: PASS — PMD enforced findings 23 (GodClass 4),
  all within the reviewed baseline; new findings 0 (the printed
  "Fixture/new finding" row is the gate actor's own self-test lane,
  final verdict PASS, BUILD SUCCESS; digest-pinned Temurin 17.0.21.1
  via the bootstrap path).
- `make adapter-coverage`: PASS — jacoco `check@coverage-floor` "All
  coverage checks have been met" (bundle line covered-ratio >= 0.85,
  ManualAnalysisMain excluded; the 17-lane + sootup executions + the
  JDK-25 java25 execution appending to the same jacoco.exec; tests
  1602+1+321+14 all green under the agents).
- Dedication: the RED and GREEN receipts are in the RED_259_01/
  GREEN_259_01 commit messages; the plan loop's four adversarial
  rounds and the implementation review (IMPL-SOUND 0.92, two folds in
  REVIEW_259_01) are recorded in PLAN-259 and above.
- Receipt precision (final-round note): REVIEW_259_01's comment edit is
  a zero CLASS-IDENTITY delta (JaCoCo class-ids exclude
  LineNumberTables, so the coverage receipt rides soundly; the
  line-number bytes do shift). The PMD baseline
  (config/java-lint-baseline.json) carries 25 entries vs the 23
  enforced at this tree — two fingerprints resolved on the tree before
  this branch (current ⊆ baseline is the PASS semantics; no baseline
  edit in this diff).
