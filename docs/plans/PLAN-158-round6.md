# PLAN-158-round6 — CodeRabbit round-6 remediation + coverage-lane diagnostic

Issue: project-lightpath/java-analysis-adapter#158 (PR #161). Scope: the
two actionable round-6 findings, the two threads awaiting CodeRabbit's
resolve pass, and the CI adapter-coverage failure. Consolidates the
remaining review rounds into one bounded change.

## 0. Triage of the four unresolved threads

1. **4805826866** (round-1, member-type `JobBuilder` shadow) — fix in
   since `287d9ff`, refined round 3 (scope-limited) and round 5 (shared
   `memberTypeShadowsImport`); pinned by z23c8/z23c10; receipt posted;
   thread marked OUTDATED by CodeRabbit. **No code change** — awaiting
   its resolve pass; final reply points at the receipts.
2. **4807821651** (round-5, Unicode class literals) — fixed in
   `a568ac2` red-first (z38); receipt posted; thread OUTDATED.
   **No code change** — same.
3. **4808385419** (round-6, whitespace between dot and `class`) —
   VALID, false decline: `JobBuilder.newJob(MyJob. class)` is legal
   Java and the literal pattern requires adjacent `.class`. **Fix A.**
4. **4808385423** (round-6, variable binding shadows the receiver) —
   VALID, the JLS 6.5 over-approximation recorded as a residual in
   round 2 now promoted to a fix: a parameter/local/field named
   `JobBuilder` shadows the imported type at the call, and the simple
   arm fabricates a registrar site. **Fix B.** Every scanner primitive
   needed exists: method parameters
   (`SourceMetadataScanner.parameters`), scope-aware locals
   (`activeLocalDeclaration(file, owner, variable, offset)`),
   scope-aware fields (`visibleField(file, variable, offset)`).

## 1. Fix A — whitespace (and comments) between dot and class

`CLASS_LITERAL_ARGUMENT` becomes
`\(\s*([\p{L}$_][\p{javaJavaIdentifierPart}.$]*)\s*\.\s*class\s*\)`.
The masked source blanks comments to whitespace, so comment-separated
`./*x*/class` is covered by the same change. The closing-paren check
is untouched (expression continuations still decline).

Cell **Z39** (red-first, two fixtures in one @Test): plain whitespace
`JobBuilder.newJob(MyJob. class)` AND comment-separated
`JobBuilder.newJob(MyJob./* x */class)` at otherwise valid seams ⇒ both
EMIT (currently declined; the comment shape is covered by the same
`\s*` because the masked source blanks comments to whitespace,
offset-preserving). The decline directions (`.class.getName()`, string
argument) stay pinned by z23e.

## 2. Fix B — variable binding shadows the simple receiver

In `collect`, for each SIMPLE-arm occurrence (discriminated by the
existing matcher-shape test — the simple-arm matcher carries the
optional-dot group, `groupCount() > 0`, and the occurrence is
unqualified, `group(1) == null`), decline when a variable named
`JobBuilder` is in scope at the occurrence offset, per JLS 6.5
precedence (variable beats single-type import). The check is the
existing composite primitive
`scanner.hasVisibleValueNamed(file, "JobBuilder", receiver.start())`
(ReflectionLayer03), which composes exactly the three shadow arms:
method parameters (`hasParameter`), scope-aware locals
(`activeLocalDeclaration` with the owner resolved at the occurrence
offset), and scope-aware fields (`visibleField`). Semantics: true ⇒
shadowed ⇒ decline. The redundant parameter re-parse and MethodInfo
plumbing are avoided entirely (round-1 plan-review finding 1 — the
plan's original three-way enumeration passed a `$`-joined string where
`activeLocalDeclaration` takes the owning `MethodInfo`).

The qualified `org.quartz.JobBuilder.newJob(...)` arm is unaffected
(no group; unambiguous spelling). The member-type check (round 5) is
unchanged and composes: member types and variables are separate shadow
classes.

**Anonymous/local-class bodies (round-2 plan-review finding 1 — the
fabrication direction is closed, not just recorded):** an occurrence
inside an anonymous-class or local-class method rebinds
`methodContaining` to the inner method and `typeContaining` to
`"unknown"` or the local-class name, so `hasVisibleValueNamed`'s arms
miss enclosing locals and the component's fields while the seam still
reaches the call — a fabricated root. Fix: the simple arm additionally
DECLINES when `scanner.typeContaining(file, receiver.start())` is not
the @Bean method's declaring type and not one of its `$`-enclosing
chain (i.e., the call sits inside an anonymous/local-class body whose
scope the composite primitive cannot bound). Safe over-decline; the
qualified arm is unaffected. Pinned by a fixture in Z40d.

Residual (recorded, corrected across plan-review rounds): **lambda
parameters and instanceof pattern variables** named `JobBuilder` are
the uncovered JLS 6.3 arms — catch parameters, try-with-resources
variables, and for-each variables ARE covered by
`activeLocalDeclaration`'s scope machinery. A variable whose type
ITSELF exposes a canonical Quartz-shaped `newJob` is still declined
(safe direction — the binding check declines regardless of the
variable's type). **Fields inherited from a superclass outside the
scanned sources** (round-2 finding 3): a library-superclass field
named `JobBuilder` shadows the import (JLS 6.4.1) but is invisible to
`visibleField`'s parent walk (only scan-declared types resolve) —
same rarity class as the recorded inherited-member-type house
residual.

Cells (red-first, each currently EMITS through the shadowed receiver):
- **Z40**: `@Bean JobDetail detail(FakeBuilder JobBuilder) { return
  JobBuilder.newJob(MyJob.class); }` with canonical import + a
  `FakeBuilder` class exposing a static `newJob` ⇒ NO fact.
- **Z40b**: local `FakeBuilder JobBuilder = ...;` before the call ⇒
  NO fact.
- **Z40c**: field `private FakeBuilder JobBuilder;` on the component ⇒
  NO fact.
- **Z40d** (pin, green from the start; three fixtures in one @Test):
  the same shapes with the variable named otherwise (e.g. `builder`)
  ⇒ EMITS; a `FakeBuilder JobBuilder` LOCAL IN A SIBLING METHOD of the
  same component with the ordinary call in the @Bean method ⇒ EMITS
  (pins that the locals/params arms are method-scoped, not
  file-scoped — round-2 plan-review finding 2); and an anonymous-class
  body containing the call ⇒ NO fact (the conservative decline above;
  red-first against the current code, which emits).

## 3. CI adapter-coverage diagnostic

The lane failed on `a568ac2` and the empty-commit retry `6d7a1fd`;
identical content passes locally at CI's lane shape
(`ADAPTER_TEST_PARALLELISM=4`, full `make adapter-coverage`:
86.6979% vs floor 85.0, and the suite passes without the agent on CI).
The retry's ~42-second completion indicates a PREPARATION failure
(bootstrap/agent download/clean, exit 2), not a coverage miss. Action:
fetch the job log once the GitHub REST rate limit resets (02:47Z);
if preparation — rerun; if floor/test — diagnose against the log
before pushing the fixes (the push itself also retriggers the lane).

## 4. Gates and evidence

- RED: Z39/Z40/Z40b/Z40c fail against unchanged production code
  (each currently emits through the declined arm); Z40d green as a pin.
- GREEN: minimal pattern + binding-check changes.
- EVIDENCE: `make adapter-test` (floor 1270 → **1275** — five new
  @Test methods: Z39/Z40/Z40b/Z40c/Z40d, one each per the house
  pattern), `make java-lint`, `make adapter-coverage` (85.0 floor
  holds), mutation-style receipts (m14: drop the binding check ⇒
  Z40/Z40b/Z40c red, Z40d green; m15: revert the post-dot `\s*` in the
  literal pattern ⇒ Z39 red — both fixtures — while z23e/z23d stay
  green).
- Inline replies with commit-anchored receipts on all four threads
  (1 and 2 re-pointing at the existing fixes; 3 and 4 with the new
  receipts).

## 5. Files touched

- `QuartzRegistrarSiteScanning.java` (literal pattern `\.\s*class`;
  `hasVisibleValueNamed` binding check inside `collect`, gated on the
  simple-arm matcher shape and unqualified occurrence).
- `FrameworkEntrypointFactsTest.java` (Z39/Z40/Z40b/Z40c/Z40d, zero
  edits to existing cells).
- `Makefile` (floor 1275), `docs/plans/PLAN-158-round6.md`,
  `docs/resolutions/RESOLUTION-158.md` (round-6 record).

## 6. Review record

- Round 2 (fresh subagent): 3 findings (2 MINOR, 1 NIT), all addressed
  — (1) anonymous/local-class bodies escaped the binding check (owner
  rebinding + `"unknown"` type containing): CLOSED with a conservative
  decline (simple arm declines when the occurrence's `typeContaining`
  is outside the declaring type's `$`-chain) rather than merely
  recorded, because it is a fabrication direction; (2) Z40d gains the
  sibling-method-local pin (method-scoped, not file-scoped) and the
  anonymous-class fixture; (3) the inherited-library-superclass-field
  residual clause added. The reviewer verified sound: the pattern
  delta and comment masking, the arm discrimination, the
  `hasVisibleValueNamed` signature and per-arm scoping, the catch/
  resource/for-each coverage claim, the 1275 floor arithmetic, and
  m14/m15 killability.
- Round 1 (adversarial subagent): 5 findings (1 MAJOR, 3 MINOR, 1
  NIT), all addressed — (1) MAJOR the three-way binding-check
  enumeration passed a `$`-joined string where `activeLocalDeclaration`
  takes the owning `MethodInfo`; replaced with the existing composite
  `hasVisibleValueNamed` primitive; (2) residual list corrected (catch/
  resource/for-each variables ARE covered; lambda parameters and
  instanceof patterns are the uncovered arms); (3) floor arithmetic
  fixed to 1275 (five @Test methods); (4) the binding check's arm
  discrimination specified (inside `collect`, gated on the simple-arm
  matcher shape and unqualified occurrence); (5) Z39 gains the
  comment-separated fixture. The reviewer verified clean: JLS 6.5
  precedence, `visibleField`'s lexical+parent scope blast radius,
  `hasParameter`/`parameters` signatures, cell writability, m14/m15
  killability, and the CI section's facts.

Confidence: 0.90 — both fixes use proven primitives with existing
callers (now the correctly-signatured composite); residual risk is PMD
pressure on the growing `collect` method.
