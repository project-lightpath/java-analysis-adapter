# RESOLUTION-158 — Quartz job registration model (§2 item 2, carved from #94)

Issue: project-lightpath/java-analysis-adapter#158 (carved out of #94 §2).
Branch: `issue-94-registration-models`. Plan:
`docs/plans/PLAN-94-quartz.md` (seven adversarial review rounds, 46
findings, all addressed pre-implementation; confidence 0.90).

## What landed

The §2 registration-model-first principle, implemented for Quartz: **a
fact is emitted only when BOTH gates hold** — the entry gate (arm A:
`implements org.quartz.Job`, entry method `execute`; arm B: `extends
org.springframework.scheduling.quartz.QuartzJobBean`, entry method
`executeInternal`, arm B wins when both match; concrete non-local class
with static-member evidence when nested; entry method declared by the
type itself with exactly one parameter resolving canonically to
`org.quartz.JobExecutionContext`) AND the registrar gate (a canonical
Spring `@Bean` method, in a Spring component, returning
`org.quartz.JobDetail`, whose BODY contains a canonically-resolved
`JobBuilder.newJob(X.class)`). `implements Job` alone never emits — an
unregistered Job implementation is unreachable dead code.

- `QuartzJobRegistrationScanning` (new): entry gate + dialect-normalized
  join (dotted literal vs `$`-joined declaration, both compared).
- `QuartzRegistrarSiteScanning` (new, the PMD-forced REFACTOR split):
  registrar-site extraction — the `(?<![\w$.])JobBuilder\s*\.\s*newJob\s*\(`
  receiver matchers on the offset-preserving literal-masked source
  (qualified arm always; simple arm only with the canonical explicit
  import), the `\(\s*name\s*\.class\b` first-argument shape, and the
  method-body containment anchored at `method.end() - 1`.
- `RegistrarSite` / `QuartzJobEntrypoint` records carry the registrar
  file/line/spelling/resolved-type across the scanning→emission boundary.
- Emission (`BoundedFrameworkModelEntrypointFacts.quartzFacts`): built
  through `Fact.framework` directly — N `registrar_call_site` evidences
  (one per registrar file, the first carrying mechanism/kind/
  `registrationMetadata`/`registrationMetadataObserved`) plus one
  `job_entry_method` evidence on the job's file. Rule
  `spring-quartz-job`, caller "Quartz scheduler (Spring
  SchedulerFactoryBean)", kind `quartz_job`, mechanisms `QuartzJob` /
  `QuartzJobBean`. Ladder: new family `spring-quartz-job-registrations`
  (own id — the r2a/E15 lesson); family observed ⇒ POSSIBLE
  (`registrationMetadataObserved=true`, the route-fact tracking
  precedent), absent ⇒ UNRESOLVED (fact retained, abstained); never
  DEFINITE (bean conditions/@Profile and scheduler startup are runtime
  state). Spring Boot scan only; the framework guard sits in the
  scanning wrapper (the Z26 cell pins the Quarkus decline).

## Test evidence

- 41 cells (Z1–Z33 + Z1b/Z3b/Z19b/Z19c/Z19d/Z23b/Z23c/Z30b), one @Test
  each. RED_94Q: 18 failed against unchanged production code (17
  emitting + Z28); 23 decline cells passed as regression pins.
- GREEN-time corrections (all fixture-shape or assertion-strength
  fixes, the E1b precedent; each documented in its commit):
  - Z19c: the fixture's `import org.quartz.JobDetail;` per JLS 6.4.1
    SHADOWS the same-package `demo.JobDetail` lookalike, so the return
    type legitimately resolved canonically; the import was removed so
    same-package resolution selects the lookalike. The cell also
    exposed a real bug: the registrar spelling anchor used
    `receiver.start() + literal.group().length()` instead of
    `literal.end()` — fixed.
  - Z14: `BaseJob` was written `abstract` (it implements
    `executeInternal`, so concrete is legal); the abstract filter —
    not the registrar gate — would have declined it, making the m2/m11
    receipts unkillable. Made concrete.
  - Z20: the fixture lacked `import demo.MyJob;`, so under the m4
    mutation the class literal itself failed to resolve and the cell
    declined at the wrong gate (isolation bug, the Z19d class); import
    added.
  - Z13/Z23b/Z27/Z31: strengthened to assert certainty POSSIBLE (the
    plan's §4 assertion standard) — without it, m8 could not redden
    them.
  - Z31: the overload cell could not detect a wrong-overload selection
    (one fact per type; the callee spelling is identical for both
    overloads). Fixture order swapped (execute(String) declared first)
    and a `job_entry_method` line anchor added (line 7); the
    parameter-shape gate now selects the JobExecutionContext overload
    regardless of declaration order.
- Mutation receipts m1–m13, each executed red under exactly its own
  mutation, then reverted (production restored and re-verified green):
  - m1 parent check removed ⇒ Z5/Z6/Z7/Z12/Z16/Z33.
  - m2 registrar requirement removed ⇒ Z2/Z4/Z14/Z17/Z18/Z19/Z19c/
    Z19d/Z20/Z21/Z23(decline probes)/Z23b/Z23c(decline fixtures) — 13
    cells. Execution note: the mutation needed an emission-side
    attribute fallback on the `job_entry_method` evidence (with no
    registrar site the attributes ride on nothing and the fact is
    undetectable by the kind-attribute helper); the receipt tests the
    gate, not the detector.
  - m3 @Bean+JobDetail-return requirement dropped (component check and
    body containment stay) ⇒ Z18/Z19/Z19c/Z19d/Z23b; Z17 green.
  - m4 canonical receiver import resolution dropped (regex untouched)
    ⇒ Z20/Z21; Z23/Z23c green.
  - m5 kind+abstract filters dropped (local and static-member stay) ⇒
    Z8/Z9/Z15.
  - m6 arm-selection swap ⇒ all 17 emitting cells red, and Z28 (its
    fact vanishes — mechanically required; the plan stated the 17).
  - m7 metadata-family gate removed ⇒ Z28.
  - m8 family collapsed onto `spring-listener-annotations` ⇒ Z28 + all
    17 emitting cells; Z29 green.
  - m9 name-only parent match, both arms ⇒ Z5/Z6/Z16. Execution note:
    the arm-B mutation had to match the SPELLING (a canonical
    resolution that returns empty for a lookalike never reaches the
    name check).
  - m10 local-class filter dropped ⇒ DEVIATION: a local class can never
    carry static-member evidence (JLS 14.3), so the local filter alone
    cannot redden Z11. Executed as local+static-member drop ⇒ Z30 red;
    Z11 remained green under a THIRD independent gate — the local
    class's literal does not resolve through `resolveReferenceType`
    (declared-type candidates exclude method-local declarations). Z11
    is a triple-gated pin (local filter, static-member evidence,
    literal resolution); no single-gate mutation inside the quartz
    model can kill it. Recorded, not fixed — the safe direction holds
    under all three gates.
  - m11 inherited entry methods accepted (a subclass registrar credits
    the declared superclass's entry) ⇒ Z14.
  - m12 whole-file search instead of method body ⇒ Z23b, and Z27 (the
    same whole-file search double-collects its two registrars — an
    additional correct manifestation of the same mutation).
  - m13 parameter-shape check dropped ⇒ Z31 + Z16.
- Gates: `make adapter-test` 1234 executions (floor raised 1193→1234,
  +41, zero failures); `make java-lint` PASS (zero findings) under the
  pinned Temurin 17.0.21.1 — one PMD-forced REFACTOR: registrar-site
  extraction split into QuartzRegistrarSiteScanning (GodClass +
  CognitiveComplexity), behavior identical, 142/142 green under it;
  `make adapter-coverage` business-logic line coverage 86.58% (floor
  85.0 holds).

## Implementation review (round 1, adversarial subagent — 6 findings)

- (1) MAJOR, fixed red-first (Z34): the method-body delimiter ran on
  the RAW source, so a brace inside a comment shifted the body end —
  a `// todo {` comment let a decoy `newJob` in a sibling plain method
  be attributed to the @Bean seam (fabrication), and a `// }` comment
  truncated the body (silent decline). Fix: `methodBodyEnd` matches on
  the offset-preserving masked source; the brace at `method.end()-1`
  is identical in both views. Z34 pins both directions.
- (2) MINOR, fixed red-first (Z35): `extendsQuartzJobBean` used the
  plain `keywordIndex`, so a type-parameter bound's `extends`
  (`X<T extends Bound>`) shadowed the superclass clause and arm B
  silently declined a genuine QuartzJobBean subclass. Fix:
  `topLevelKeywordIndex` (the `parentSpellings`/`addClassParents` arm
  the plan pinned).
- (3) NIT, fixed in the same change (behavior-identical, documented
  here per the placement rule): `entryMethod` was computed twice per
  type (isPresent probe + orElseThrow); now returned once as a
  nullable MethodInfo.
- (4) NIT, recorded: the per-registrar-file evidence carries the FIRST
  site's line; later same-file occurrences contribute symbols only
  (the plan's "path/line at its newJob occurrence(s)" was ambiguous).
- (5) NIT, recorded: `RegistrarSite` carries a fourth field
  (`jobType`, the resolved class literal) beyond the plan's three —
  required by the dialect-normalized join; this record amends the plan
  shape.
- (6) NIT, fixed: Z23's probe fixture directories renamed
  (`z23-lowercase`/`z23-whitespace`) so they no longer shadow the
  Z23b/Z23c cell labels.
- Reviewer-verified clean: the full fabrication sweep (lookalikes,
  on-demand imports, seam shapes, receiver boundaries, declaration
  shapes, cross-framework guard, dialect join at depth 2, duplicate-id
  merge), the masked-source matcher arithmetic, every evidence
  consumer (all iterate; no get(0) attribute assumption), 41 cells
  with zero deletions, and the gates arithmetic. Post-review floor:
  1236 (41 + Z34/Z35).
- Round 2 (fresh reviewer): verdict CLEAN, 4 findings, all closed —
  (1) the dialect-join package/class-name collision residual recorded
  above; (2) Z35 extended with the nested-bound
  (`Map<String, ? extends Number>`) and wildcard
  (`Comparable<? extends MyBeanJob<T>>`) shapes (same @Test method,
  floor unchanged); (3) the accidentally mangled `mainFacts` signature
  whitespace restored; (4) the implements/permits `keywordIndexAfter`
  divergence recorded above. The round-1 fixes were verified sound
  (the masked/raw brace identity argument, HeaderDepth angle-tracking,
  the nullable rewrite's single call site).

## CodeRabbit PR review (8 MINOR findings, all addressed)

- (1) Package-aware dialect join: `jobNameMatches` builds the dotted
  form from the file's `packageName()` instead of a blind
  `replace('$','.')`, so literal dollar signs in package identifiers
  are preserved (a `demo$x` package can no longer be conflated with
  `demo.x`). The exotic cross-package fabrication direction of
  implementation-review round 2 finding 1 is closed by the same
  change.
- (2) Whitespace-separated qualified receiver tails (`demo .
  JobBuilder.newJob(...)`) now decline: the simple-arm pattern captures
  an optional qualification dot and the occurrence is rejected when it
  matched (red-first fixture z23c7; the qualified arm has no group).
- (3) The class-literal argument must now be the COMPLETE argument:
  `\.class\s*\)` — `newJob(MyJob.class.getName())` (a String argument)
  declines (red-first fixture z23e).
- (4) A member type named `JobBuilder` declared in the registrar file
  shadows the canonical import (JLS 6.4.1) — the simple arm now
  declines for such files (`declaresMemberJobBuilder`; red-first
  fixture z23c8). The qualified `org.quartz.JobBuilder` path stays.
  Inherited member types from superclasses remain the house
  inheritance residual.
- (5) Z31 now requires exactly ONE `job_entry_method` evidence before
  asserting its line (an empty filtered stream can no longer pass).
- (6) Z27's two registrars now use distinct spellings (simple +
  fully-qualified) and both exact symbol strings are asserted.
- (7) The decline helper identifies quartz facts by `modelRule()`
  (`spring-quartz-job`) instead of the evidence-kind attribute, so a
  fact with job-entry evidence but no registrar evidence is still
  detected; Z1 keeps the separate kind-attribute assertion.
- (8) Z11's local class moved INTO the @Bean method (the class literal
  now sits in the same scope, exercising local-class detection at the
  actual seam instead of an unrelated scanner gate). Receipt effect:
  the m10 mutation (local + static-member-evidence drop) now kills Z11
  (`demo.Config$1LocalJob` — the same-file literal resolves) alongside
  Z30 — Z11 is no longer triple-gated, and the earlier m10 deviation
  note is superseded by this fixture.

Gates after the CodeRabbit fixes: `make adapter-test` 1236/1236
(execution count unchanged — the new probes are fixtures inside
existing @Test methods), `make java-lint` PASS,
`make adapter-coverage` 86.66% (floor 85.0).

## Post-merge floor note (#157 e2e suite merged mid-PR)

PR #157 (the #153 e2e scenario suite) merged to main after this
branch's EVIDENCE: its 31 new tests raised main's floor 1193→1224, and
the merge commit on this branch raised the combined floor to
**1267** (1224 + this PR's 43 cells; the CodeRabbit round-2 review
flagged the 1267 gate as failing against the stale 1236 expectation —
a false positive, receipts on the thread: the local run prints
`total=1267 (recorded baseline 1267)` and CI's Adapter-tests check is
green at 1267). RESOLUTION-94's pointer entry and this record now
state the final floor.

## CodeRabbit round 6 (2 findings, fixed red-first; plan: PLAN-158-round6, 4 review rounds)

- **Whitespace/comment between dot and class** (thread 4808385419):
  `JobBuilder.newJob(MyJob. class)` and `MyJob./* x */class` are legal
  Java and were declined before resolution. `CLASS_LITERAL_ARGUMENT`
  gains `\.\s*class` (comments blank to whitespace in the masked
  view). Red-first Z39 (two fixtures).
- **Variable binding shadows the receiver** (thread 4808385423): a
  parameter/local/field named `JobBuilder` shadows the imported type
  at the call (JLS 6.5) and the simple arm fabricated a registrar
  site — the round-2 recorded residual, promoted to a fix. The simple
  arm now declines via the composite
  `scanner.hasVisibleValueNamed` primitive (parameters; locals
  including catch/resource/for-each; fields), and — closing the
  round-2-plan-review escape — an occurrence inside an anonymous or
  local-class body (where the composite's owner/scope walk cannot
  follow) declines conservatively via the equality-or-ancestor
  `typeInDeclaringScope` predicate. `collect` gains the
  `declaringType` parameter (inert for the qualified arm). Red-first
  Z40/Z40b/Z40c (parameter/local/field shadows — all fabricated
  before) and Z40d (differently-named-binding and sibling-method-local
  emit pins; anonymous-class and local-class declines). Residuals
  recorded: lambda parameters, instanceof patterns, enum constants,
  single-static-imported fields, inherited library-superclass fields.
- Receipts m14/m15/m16 executed red, each under exactly its own
  mutation (m14 hasVisibleValueNamed only ⇒ Z40/Z40b/Z40c; m15 the
  post-dot `\s*` ⇒ Z39 both fixtures; m16 the conservative decline ⇒
  Z40d; the stated green cells verified green under each). Floor
  1270→1275. Gates: adapter-test 1275/1275, java-lint PASS, coverage
  86.74%.

## CodeRabbit round 7 (1 finding, fixed red-first)

- **A bare `instanceof` type test is not a variable declaration**
  (thread 4811840495): `if (candidate instanceof JobBuilder)` made
  the shared `simpleLocalDeclaration` primitive treat `JobBuilder` as
  a declared variable (the "type" captured was the keyword
  `instanceof`, which `isDeclarationKeyword` did not exclude), so the
  round-6 binding check over-declined a canonical registrar — a real
  registered job lost its fact (a regression against the pre-round-6
  revision, exactly the finding's example). Fix: `instanceof` added to
  `isDeclarationKeyword` (TextLayer01) — strictly correct for every
  consumer (a bare type test never declares a variable), and a type
  PATTERN (`instanceof JobBuilder jb`) binds `jb`, not `JobBuilder`,
  so it never matched the variable-name search anyway (it stays in
  the recorded residual list). Red-first cell Z41 (floor 1275→1276);
  the Z40 family stays green (the real parameter/local/field shadows
  still decline). The change touches a shared scanner primitive —
  blast radius covered by the full suite (149/149, including the
  reflection-layer consumers of `simpleLocalDeclaration`).

## CI adapter-coverage failure diagnostic (resolved as pre-existing flake)

The lane failed on `a568ac2` and the empty-commit retry `6d7a1fd`
with `FAIL (test exit 1, report/floor exit 0)` — the FLOOR PASSED
(86.55%); the failing test is
`JavacResolverAccuracyTest.harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`
("the harness must not touch the production resolver flag ==>
expected: <null> but was: <textual>") — a pre-existing
system-property-leak guard (#56 spike baseline) that fails only in
the coverage lane under the jacoco agent's timing (a latent
parallel-ordering leak between tests; this PR's diff touches nothing
resolver-related, and the identical suite passes in the adapter-test
lane and locally at the CI lane shape). Same class as the lane
flakiness AGENTS documents. Follow-up candidate: make the guard
order-independent (reset the property in the test) — out of this
PR's scope; recorded here per the weakness-disposition rule.

## CodeRabbit round 5 (2 findings, both fixed red-first)

- **Member type named `QuartzJobBean` shadows the import in the arm-B
  extends clause** (the arm-B mirror of the round-1 JobBuilder finding):
  a file importing the Spring `QuartzJobBean` and declaring a nested
  type of the same name binds a simple `extends QuartzJobBean` clause
  to the NESTED type, but the resolver consulted the import and arm B
  emitted `executeInternal` for the user subclass — a fabricated root.
  Fixed: a simple superclass spelling declines when
  `memberTypeShadowsImport` finds a same-named member in the job
  type's scope; qualified spellings stay unambiguous. Red-first cell
  Z37 (Wrapper with nested QuartzJobBean + SubJob).
- **Unicode/`$`-prefixed class-literal arguments**: the literal pattern
  `[A-Za-z_][\w.$]*` rejected legal Java identifiers like `ΠJob` and
  `$Job` before resolution (false decline). Fixed:
  `[\p{L}$_][\p{javaJavaIdentifierPart}.$]*`. Red-first cell Z38
  (ΠJob and $Job both emit through the two-gate model).
- PMD-forced refactor in the same change (behavior identical,
  documented per the placement rule): the two near-identical
  member-shadow helpers (JobBuilder receiver arm, QuartzJobBean
  arm-B) tripped CPD duplication — extracted into the shared
  `QuartzRegistrarSiteScanning.memberTypeShadowsImport(scanner, file,
  simpleName, typeName)`. Floor 1268→1270 (Z37/Z38). Gates:
  adapter-test 1270/1270, java-lint PASS, coverage 86.70%.

## CodeRabbit round 4 (the lost-fix regression — honest record)

CodeRabbit's persistence caught a real regression: the package-aware
dialect join shipped in the 287d9ff COMMIT MESSAGE but not in its
CODE. Root cause: the fix sat uncommitted in the working tree when the
Z11 receipt re-verification ran `git checkout --` on
QuartzJobRegistrationScanning.java, silently reverting it; the
subsequent `git add -A` committed the reverted file. Nothing caught it
because no cell pinned the `$`-package distinction — my "fix confirmed"
thread replies were false, and CodeRabbit's verification scripts were
right to keep the thread open.

- Re-applied red-first with a pinning cell (Z36, floor 1267→1268): a
  job in `demo.jobs` registered from an unrelated package, plus an
  unregistered namesake in the `demo$jobs` package — under the blind
  replace BOTH emitted (the unregistered `demo$jobs.MyJob#execute`
  fabricated a root); with the package-aware join only the registered
  job emits.
- Scanner-primitive observation recorded while isolating the cell
  (pre-existing, outside this PR's scope): `resolveReferenceType`
  canonicalizes an import from a SUB-PACKAGE OF THE CONSUMER'S OWN
  package to a `$`-hybrid name (`demo.jobs.MyJob` imported from package
  `demo` resolves as `demo.jobs$MyJob`), a safe-direction decline for
  quartz registrars in that shape (and plausibly for the bean-producer
  arm). Z36's fixture keeps the registrar in an unrelated package to
  isolate the join; the sub-package-of-own-package residual is recorded
  here per the weakness-disposition rule.
- Gates after: adapter-test 1268/1268, java-lint PASS, coverage 86.66%.

## CodeRabbit round 3 (2 refined findings, both fixed red-first)

- **Unicode identifier boundaries on both receiver lookbehinds**: the
  unflagged ASCII `\w` let `πJobBuilder.newJob(...)` match the simple
  arm (π is a Java identifier part but not ASCII). Both arms now use
  `(?<![\p{javaJavaIdentifierPart}.])`. Red-first fixture z23c9.
- **Member-type shadowing limited to the call's scope**: the earlier
  file-wide `declaresMemberJobBuilder` over-declined — a nested
  `JobBuilder` belonging to an unrelated type in the same file
  disabled valid calls elsewhere. Replaced by
  `memberJobBuilderShadows(scanner, file, declaringType)`, which
  declines only when the member is in the declaring type's scope
  (its own body, an enclosing type, or a local declaration inside
  one of its methods — the local case folds in through the innermost
  enclosing type). Red-first fixture z23c10 (unrelated member ⇒
  emits) alongside the kept in-scope decline pin z23c8. Gates after:
  adapter-test 1267/1267, java-lint PASS, coverage 86.66%.

## Residuals (documented declines — safe direction)

- `import static org.quartz.JobBuilder.newJob;` + bare `newJob(X.class)`
  declines (the bounded receiver-spelling shape).
- `JobBuilder.newJob().ofType(X.class)` chained binding declines.
- `JobDetailFactoryBean.setJobClass(X.class)` at the same seam declines.
- `MethodInvokingJobDetailFactoryBean` registrar arm declines (string
  method-name and bean-name binding — item-3 shapelessness).
- On-demand `import org.quartz.*;` for the JobDetail return type, the
  Job parent, the receiver, and the JobExecutionContext parameter
  declines (on-demand never canonical for a library type; Z16/Z19d/Z21).
- Inherited `execute`/`executeInternal` from user superclasses (Z12/
  Z14; the house multi-level-inheritance residual).
- A concrete job class without a no-arg constructor still emits
  (over-approximation, weakness-disposition record — Quartz would fail
  at runtime with InstantiateException).
- JLS 6.5 variable shadowing of the receiver: a local/field named
  `JobBuilder` whose type exposes a static `newJob`, alongside an
  unused canonical import, would emit for a call dispatching to the
  user type (over-approximation; requires a deliberate same-name
  collision).
- Dialect-join package/class-name collision (implementation-review
  round 2, finding 1): when a package and a class share a name (legal
  Java), a registrar literal resolving to the top-level
  `demo.Outer.MyJob` also credits the nested `demo.Outer$MyJob` through
  the `replace('$','.')` arm — a fact for the nested type without its
  own registration. Exotic precondition (deliberate collision), same
  rarity class as the JLS 6.5 receiver residual; recorded, not gated.
- The implements/permits end-lookup in `extendsQuartzJobBean` uses the
  plain `keywordIndexAfter` while the configuration layer uses
  `topLevelKeywordIndex` — behaviorally equivalent in legal headers (no
  keyword can occur inside extends-clause generics); divergence
  recorded (implementation-review round 2, finding 4).
- Whitespace inside `.class` (`X . class`) declines (safe-direction
  false decline; legal but stylistically vanishing).
- No bounded contract declares `spring-quartz-job-registrations` today;
  production quartz facts stay UNRESOLVED until one does (the ladder's
  contract-level visibility rule). Declaration surface: a metadata
  declaration with that id, kind `source_annotations`, attesting that
  the contract's source annotation metadata (rooted at `src/main/java`)
  covers the Quartz registrar call sites.

## Items 1 and 3 (unchanged dispositions)

- EJB `@MessageDriven` / JCA activation specs: still blocked on a third
  contract (#158 item 2) — registration is app-server deployment,
  unobservable in the bounded model. Do not force.
- Programmatic listener/scheduler registration: still shapeless (#158
  item 3) — re-probe only when an #71 estate uses one; abstention.
