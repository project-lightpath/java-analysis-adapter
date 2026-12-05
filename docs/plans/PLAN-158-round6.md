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

Cell **Z39** (red-first): `JobBuilder.newJob(MyJob. class)` at an
otherwise valid seam ⇒ EMITS (currently declines); the decline
directions (`.class.getName()`, string argument) stay pinned by z23e.

## 2. Fix B — variable binding shadows the simple receiver

In `collect`, for each SIMPLE-arm occurrence, decline when a variable
named `JobBuilder` is in scope at the occurrence offset, per JLS 6.5
precedence (variable beats single-type import):

- a parameter of the @Bean method named `JobBuilder`
  (`SourceMetadataScanner.parameters(file, method.parameters())`,
  name match);
- an active local declaration named `JobBuilder`
  (`scanner.activeLocalDeclaration(file, declaringType, "JobBuilder",
  receiver.start())` — present means shadowed);
- a visible field named `JobBuilder`
  (`scanner.visibleField(file, "JobBuilder", receiver.start())` —
  non-null means shadowed).

The qualified `org.quartz.JobBuilder.newJob(...)` arm is unaffected
(unambiguous spelling). The member-type check (round 5) is unchanged
and composes: member types and variables are separate shadow classes.
Residual (recorded, unchanged): lambda parameters and catch parameters
named `JobBuilder` (the house scope-rule residual — JLS 6.3 arms not
covered by `activeLocalDeclaration`); a variable whose type ITSELF
exposes a canonical Quartz-shaped `newJob` is still declined (safe
direction — the binding check declines regardless of the variable's
type).

Cells (red-first, each currently EMITS through the shadowed receiver):
- **Z40**: `@Bean JobDetail detail(FakeBuilder JobBuilder) { return
  JobBuilder.newJob(MyJob.class); }` with canonical import + a
  `FakeBuilder` class exposing a static `newJob` ⇒ NO fact.
- **Z40b**: local `FakeBuilder JobBuilder = ...;` before the call ⇒
  NO fact.
- **Z40c**: field `private FakeBuilder JobBuilder;` on the component ⇒
  NO fact.
- **Z40d** (pin, green from the start): the same shapes with the
  variable named otherwise (e.g. `builder`) ⇒ EMITS — the check must
  not over-decline ordinary calls.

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
- EVIDENCE: `make adapter-test` (floor 1270 → 1274, +4 cells),
  `make java-lint`, `make adapter-coverage` (85.0 floor holds),
  mutation-style receipts (m14: drop the binding check ⇒ Z40/Z40b/
  Z40c red; m15: revert the `\s*` in the literal pattern ⇒ Z39 red).
- Inline replies with commit-anchored receipts on all four threads
  (1 and 2 re-pointing at the existing fixes; 3 and 4 with the new
  receipts).

## 5. Files touched

- `QuartzRegistrarSiteScanning.java` (literal pattern `\.\s*class`;
  variable-binding check in `collect`).
- `FrameworkEntrypointFactsTest.java` (Z39/Z40/Z40b/Z40c/Z40d, zero
  edits to existing cells).
- `Makefile` (floor 1274), `docs/plans/PLAN-158-round6.md`,
  `docs/resolutions/RESOLUTION-158.md` (round-6 record).

Confidence: 0.88 — both fixes use proven primitives with existing
callers; residual risk is the exact semantics of
`activeLocalDeclaration`/`visibleField` (verified by their existing
tests during implementation) and PMD pressure on the growing
`collect` method.
