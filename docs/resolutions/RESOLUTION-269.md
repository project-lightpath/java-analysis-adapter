# RESOLUTION-269 — CodeRabbit round-1 remediation of the capture harness

PR: project-lightpath/java-analysis-adapter#269 (issue #258 part A)
Branch: `issue-258-capture-harness`
Commits: `63936307` (RED_269 + PLAN-269), `dc0f34f3` (GREEN_269), rebased
onto the coordinator-merged head `3bf31d70` (parts B/C, #271/#285).

## Input

CodeRabbit full review of 2026-12-15T04:08:44Z (run
`d55e862e-6008-48dc-8986-c5cb9e7c3e81`, head `3bf31d70`): 6 Major + 1
Minor inline finding on `tools/capture/SpringBindingMetadataCapture.java`
and 2 nitpicks on `SpringBindingMetadataCaptureTest.java`.

## Triage

All nine findings were checked against PLAN-258's 11 adversarial plan
rounds, RESOLUTION-258, and closed PR #265: none pre-dispositioned — the
record settled the plan design, the D3 guard, and the matrices; the
runtime-semantics gaps were never probed (the H lane's mini container
under-modeled the shapes that expose them). All nine accepted as real and
fixed; one root cause: the harness emitted rows whose identity,
activeness, or attribution the observed surface does not prove.

## What was done

- **PLAN-269** (docs/plans/PLAN-269.md, v6): the remediation plan,
  adversarially reviewed over six rounds by an independent subagent
  (confidence trajectory 42 → 58 → 74 → 84 → 90 → 93 GO; all findings
  incorporated per round — see the plan's Review record).
- **RED_269** (`63936307`): sixteen verified-red cells (H3 as the CR2
  regression proof under the Spring-shaped mini, H23-H28, H29d/e, H30,
  H31, H32, H33b/c, H34, H35) + characterization cells (H29a/b/c, H33a,
  the H16 rework) + the split-compile machinery (CR9) + mini-container
  upgrades to real Spring shapes (producer definitions carry the config
  class, `getBeanDefinition` throws for unknown names,
  `containsBeanDefinition`/`getSingleton`, `addProxiedBean`/
  `addStaticProducerBean`/`addDefinitionLessSingleton`/`addFactoryBean`,
  the autowire-candidate knob, FactoryBean/SmartFactoryBean/javax+ja
  karta inject stubs).
- **GREEN_269** (`dc0f34f3`): the harness fixes CR1-CR7 (source-identity
  recovery before the package gate; product identity for factory rows
  with generated-name abstention; the scoped FactoryBean observability
  rule; the CGLIB declaringType walk; static-member skip; Rules A-D;
  the `containsBeanDefinition` guard).

## CodeRabbit thread mapping

| Thread (file:line at review head) | Fix | Pinned by |
|---|---|---|
| `SpringBindingMetadataCapture.java:145` — recover source identity before the package gate | CR1 (`resolveSourceType`, gate moved) | H26 |
| `:157` — static `@Bean` producers get the config class as `candidateType` | CR2 (product identity; generated abstention; static `declaringType` recovered) | H27, H3, H33b |
| `:160` — distinguish a `FactoryBean` from its product | CR3 (scoped observability: `getSingleton`, `isSingleton()`, eager/edge rule) | H29a-e, H30 |
| `:250` — use the source configuration type for `declaringType` | CR4 (`sourceClass` walk; Object-walk abstains the field) | H28, H33c |
| `:311` — exclude static fields and methods from injection discovery | CR5 | H31 |
| `:346-348` — singleton intersection is not proof of member injection | CR6 Rules A-E (factory-product constructors, same-type multi-member, autowire-candidate, qualifiers incl. javax/jakarta `@Qualifier`/`@Named` + one meta level, generics-as-qualifiers per the re-review follow-up) | H23, H24, H34, H35, H36/H36b |
| `:350` — handle singleton dependencies with no bean definition | CR7 (`containsBeanDefinition` guard) | H25 |
| Test `:422` — exercise the Repository-selection gate in H16 | CR8 (concrete-implementation fixture) | H16 |
| Test `:822` — compile the harness separately from the stubs | CR9 (`--release 8`, empty `-classpath` and `-sourcepath`, harness first) | machinery |

## Declared residuals (PLAN-269)

1. CGLIB-enhanced factory products (proxyTargetClass): abstained via the
   generated-name rule — no metadata rather than a wrong identity.
2. Single unqualified member with a same-type `@DependsOn` edge:
   Rules A-D remove the factory-constructor, multi-member,
   non-candidate, and qualifier-filtered paths but are not proof that
   injection occurred — the surviving shape (an eligible same-type
   candidate plus a dependency edge while the member was genuinely
   not injected) remains possible, and qualifier types registered on
   a custom `QualifierAnnotationAutowireCandidateResolver` with no
   meta-annotation link are undetectable through this surface.
3. A caller that registers a PLAIN-NAME dependency without creating the
   product (round-20 correction: a recorded `&widget` edge does NOT
   match the plain `widget` name — `registerDependentBean` resolves
   aliases but does not strip `&`, so the `&`-dereference is NOT in
   this bucket), and the late-registration eager-flag case (rounds
   20-22): both FALSE-ACTIVE outcomes — an emitted `active:true` that
   is not a product-creation observation — not abstentions (round-24
   distinction). Edge-less non-eager factory products and
   factory-shaped beans as injection owners remain the safe ABSTENTION
   cases (no row). A `factoryBeanObjectCache` surface extension is
   the named follow-up (#287; #297 additionally delegates the
   resolution semantics). Referenced Spring Data repositories stay
   observable (H29b — the demo acceptance carrier).
4. The `.$Proxy` generated-name pattern over-matches a legal user class
   named `$ProxyN` in an app package (implementation-review INFO):
   safe-direction abstention, documented in the harness javadoc.

## Gates (run on helios08, 2026-12-15, offloaded per coordinator)

At GREEN head `dc0f34f3` and confirmed again at `a36a5388`, `34247ddb`,
`d06fd202`, `6d97c374`, `e4da6e31`, `26644752`, `db9b6156`,
`b2968b1c`, `dd43daa9`/`171895e1`, `57f5d9ea`, and `c0aa5a77` (the
re-review-fix heads; logs `/tmp/269-adapter-test-*.log` and
`/tmp/269-java-lint-*.log` on helios08, `/tmp/269-local-*.log` locally
for the two fallback rounds):

- `make adapter-test`: BUILD SUCCESS, exit 0 — zero failures across all
  surefire executions (final default-execution summary 332 tests, 0
  failures, 0 errors; 113 per-class "Tests run" lines across the three
  executions; logs `/tmp/269-adapter-test.log`,
  `/tmp/269-adapter-test-2.log` on helios08).
- `JDK_BOOTSTRAP=/root/jdk17 make java-lint`: BUILD SUCCESS, exit 0 —
  zero PMD findings (logs `/tmp/269-java-lint.log`,
  `/tmp/269-java-lint-2.log` on helios08).

## Implementation review

Independent adversarial implementation review (subagent, CodeRabbit
style, grounded in the plan and code), round 1: **88/100** — verdict
"implementation matches the plan"; RED/GREEN claims verified
empirically (a scratch re-run of the RED commit shows exactly the
sixteen plan-enumerated red cells), full-tree sweep clean (single mini
consumer, `declaringType`-absent tolerated by the consumer, parts B/C
untouched, boundary probes as claimed). One actionable: H31's fixture
collided with Rule B (both static members shared a type), so CR5
pinned nothing — fixed by reworking the fixture to distinct per-member
types (static `RepoA` field + static `RepoB` setter + instance `RepoC`
field), after which removing the CR5 guards changes the cell's output
(verified). INFO items incorporated: H25's RED expectation
(`candidates: 1`) was corrected to 2 in GREEN (the RED cell failed
earlier, at the exit-code assert, so the wrong count was never
exercised); the `.$Proxy` pattern over-matches a legal user class
named `$ProxyN` (safe abstention, now documented in the harness
javadoc and the residuals below); H23's RED cause was the loop-2 owner
bug rather than a spurious constructor row (the post-fix pin still
discriminates Rule A — without it the cell emits 2 rows).

## CodeRabbit re-review (head 5f4ab39a, 2026-12-15T04:56Z)

- **Resolved by CodeRabbit**: CR1, CR2, CR4, CR5, CR7 threads (5 of 7
  inline threads; CR2's resolution carried an explicit "Thanks for
  fixing this ... Review thread resolved"). The two nitpicks had no
  separate threads; both were addressed and summarized in the PR
  comment of 2026-12-15T04:55Z.
- **CR6 thread**: still open with no follow-up posted yet (my action
  reply is the thread's last comment); awaiting CodeRabbit's next pass.
- **CR3 thread**: follow-up with two findings:
  1. **Absent-factory `active:false` rows skip product-scope
     verification — FIXED** (RED_269b + GREEN_269b): an absent factory
     instance leaves the product's scope (`isSingleton()` is a
     factory-instance method) AND creation state unobservable; the
     harness now abstains the whole row (H29c reworked to expect no
     row; verified red against the previous rule, green after the fix).
  2. **An inbound edge can be an `&`-factory dereference, marking the
     product active without creating it** — analyzed and dispositioned
     as the declared residual (PLAN-269 round-3 finding 4): within the
     harness's BINDING-emission scope the shape is unreachable (an
     emitted binding's member is one Spring actually autowired — a
     singleton type-match plus Rules A-D means Spring injected the
     product, creating it; `@DependsOn`'s plain `getBean(dep)` also
     creates the product), so it can only surface on the CANDIDATES
     row's `active` flag, where the `&`-edge is indistinguishable from
     a product edge through the `ConfigurableListableBeanFactory` read
     surface without instantiating. Abstaining on edge-based active
     would delete every referenced Spring Data repository — the demo
     acceptance shape. Residual declared; named follow-up: a
     `factoryBeanObjectCache` surface extension (#287; #297
     additionally delegates the resolution semantics). Replied inline; if the
     thread stays unresolved after the next clean re-review, escalate
     to the coordinator with this analysis.

## CodeRabbit re-review round 2 (heads 34247ddb/2882cce6, 05:16-05:18Z)

CodeRabbit auto-reviewed the new heads:

- **CR5 thread RESOLVED** ("Review thread resolved", after recording the
  distinct-types learning our H31 rework had implemented).
- **CR3 thread**: CodeRabbit CORRECTED its own `&`-edge claim (it could
  not establish that a standard factory dereference records a
  plain-name edge in 5.3.31) and reframed the residual as "a custom
  caller can still register a plain-name dependency without creating
  the product"; the absent-factory fix was confirmed present
  ("The absent-factory fix is present at the current head"). CodeRabbit
  offered a follow-up issue for the activity ambiguity — accepted in
  the thread reply (4924959593); the residual disposition stands
  (abstaining on edge-based active would delete the referenced-Spring-
  Data acceptance shape; `factoryBeanObjectCache` surface extension is
  the named follow-up mechanism, #287).
- **CR6 thread**: NEW finding — Spring 5.3 uses generic type arguments
  as autowiring qualifiers, so a `Repo<User>` member does not match a
  bean implementing `Repo<Order>` even when the erased raw type
  matches and an edge exists (the harness's erased type-match would
  emit a fabricated selected binding). **FIXED** (RED_269c + GREEN_
  269c): Rule E — the declared generic arguments are verified against
  the bound bean's resolved generic instantiation (BFS over the bean's
  generic supertype closure with type-variable substitution;
  unverifiable shapes — raw instantiations, type variables, wildcards
  — carry no generic constraint in Spring either and stay compatible,
  preserving H9's raw-bean shape). H36 pins the mismatch abstention
  (red pre-fix: the false binding emitted), H36b the positive control;
  the `@Autowired` stub gains Spring's `required` flag for fixture
  fidelity.

## CodeRabbit re-review round 3 (heads f688966d, 06:17/06:22Z)

Five new Major findings plus a CR6-thread follow-up — all real, all
fixed in GREEN_269d (`6d97c374`, RED_269d before it):

1. **Non-initializing type lookups** (line 181): the one-arg
   `getType`/`getBeanNamesForType` can initialize a lazy
   `SmartFactoryBean`, letting the capture observe a factory its own
   lookup created. Every harness lookup now uses the two-arg
   `getType(name, false)` and the three-arg
   `getBeanNamesForType(type, true, false)`; a type unreadable without
   initialization abstains. The mini's one-arg forms model Spring's
   initializing variants via `TYPE_LOOKUP_INITIALIZED`, and the lane
   pins the harness never trips them (H41, threaded through
   `CaptureRun`).
2. **Constructor raw/generic array mismatch** (line 520): a non-static
   inner class with a generic-signature constructor has more raw than
   generic parameters (probed empirically: raw 2 / gen 1) — the
   mismatch now skips the constructor points instead of aborting the
   whole capture (H42).
3. **Invariant concrete generic arguments** (line 737): Spring matches
   concrete arguments exactly — `Repo<Child>` does not satisfy
   `Repo<Parent>`. Rule E now uses invariant equality (H38).
4. **Bounded wildcard constraints** (line 770): `Repo<? extends User>`
   rejects `Repo<Order>` and accepts `Repo<User>` — bounds enforced on
   both sides (H37/H37b).
5. **Nested type-variable substitution** (line 785):
   `Base<T> implements Repo<List<T>>` with `OrderRepo extends
   Base<Order>` resolves to `Repo<List<Order>>` — the BFS substitution
   is applied lazily into nested comparison (H39).
6. **Factory-method declared return type** (line 824): `@Bean
   Repo<Order>` returning `GenericRepo<Order>` resolves its generic
   identity from the DECLARED return type (reflected off the
   configuration class), falling back to the runtime class only for
   raw/type-variable returns (H40/H40b).

Gates at `6d97c374`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0 (logs `/tmp/269-adapter-test-5.log`,
`/tmp/269-java-lint-5.log` on helios08); the H lane is 57/57.

## CodeRabbit re-review round 4 (head 363a4864, 06:56/06:57Z)

Two follow-ups on the round-3 threads — both resolved in GREEN_269e
(`e4da6e31`, RED_269e before it), each verified against real Spring
5.3.31 semantics (jars fetched fresh on helios08; probe:
`ResolvableType.forClassWithGenerics(...)` matching, the check
`GenericTypeAwareAutowireCandidateResolver` uses):

1. **Nested raw exactness** (invariance thread): `Repo<List<User>>`
   does NOT accept `Repo<ArrayList<User>>` — Spring's
   generics-as-qualifiers matching is exact at every nesting level
   (probed: A `Repo<List<User>> <- Repo<ArrayList<User>>` = false; B a
   class implementing `Repo<ArrayList<User>>` = false; D top-level
   subtype = false). The previous hierarchy-resolving branch accepted
   the assignable-but-unequal raw; it now requires equal raws and
   abstains otherwise (H44; equal-nested control H44b).
2. **Factory methods with parameters** (factory-return thread): the
   return-type lookup no longer matches only zero-argument methods —
   `Repo<Order> orderRepoBean(Dependency dep)` resolves its declared
   generics (H43/H43b); overloaded methods must agree on their generic
   return type, and disagreeing overloads mark the shape ambiguous —
   which method produced the bean is not observable — so the binding
   abstains (H43c, the safe direction).

Gates at `e4da6e31`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 62/62. All seven ORIGINAL CodeRabbit
threads are resolved by CodeRabbit; the remaining open threads are the
round-3/4 follow-ups awaiting its next pass.

## CodeRabbit re-review round 5 (head e66120d6, 07:29/07:39Z)

Ten findings (one follow-up + nine new, several with CodeRabbit's own
Spring 5.3.31 probes) — all fixed in GREEN_269f (`26644752`, RED_269f
before it), each semantic change re-probed against Spring 5.3.31's own
`DefaultListableBeanFactory#isTypeMatch` on helios08 (fresh
spring-core/spring-beans/commons-logging jars):

1. **Overload incompleteness** (07:29, follow-up): mixed-form overloads
   (a parameterized return and a concrete-class return) join the
   ambiguity check — the concrete return cannot be excluded as the
   producer (H46).
2. **H42 edge** (Minor): the inner bean now carries an edge to the
   registered `Outer` singleton, so a positional mispairing of the
   shorter generic array would emit a spurious binding — the
   skip-assertion now discriminates.
3. **H43c discrimination** (Minor): the member requests
   `Repo<? extends Parent>` and the overloads return `Repo<Parent>` /
   `Repo<Child>` — either alone would be compatible, so the
   zero-binding assertion detects selection of either overload.
4. **Mini lookup flags** (Minor): the explicit overloads honor their
   boolean flags (a regression to `true` trips the flag); H41 also
   asserts the binding, proving the lookups ran.
5. **Declared return through supertypes** (Major): a seeded BFS
   resolves `Narrow<Order>` (`Narrow<T> extends Repo<T>`) as
   `Repo<Order>` — probed 5a/5b (H45/H45b).
6. **User-class factory reflection** (Major): factory-method
   reflection reads the source configuration class (the `sourceClass`
   walk) — a CGLIB-enhanced subclass may lose generic signatures.
7. **Unreadable overload signatures** (Major): a
   `TypeNotPresentException` from a class absent at runtime marks the
   shape ambiguous and the binding abstains — the capture never aborts
   after a successful boot (defensive; the lane cannot model a
   compile-only class, documented here).
8. **Generic arrays** (Major): compared structurally through component
   recursion — probed 8a/8b (H48/H48b).
9. **Class arrays covariant** (Minor, a real injection the invariant
   rule LOST): `Repo<Integer[]>` satisfies `Repo<Number[]>` — probed
   9a/9b/9c (H49/H49b).
10. **Mixed argument forms** (Major): `Repo<String>` rejects
    `Repo<List<User>>` — probed 10 (H50).

**Doctrine change (probes):** Spring's `isTypeMatch` REJECTS raw and
unresolved (type-variable) instantiations against parameterized members
(`rawRepo`/`genericRepo` against `Repo<User>` = false), overturning the
erasure-era "unresolved matches" reading — Rule E v3 abstains on
unresolved forms, and H9 was reworked to an abstention cell (the
original expectation emitted a binding Spring would not have made; the
erased-spelling rule lives on in the matching controls).

Gates at `26644752`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 70/70 (logs `/tmp/269-adapter-test-7.log`,
`/tmp/269-java-lint-7.log` on helios08).

## CodeRabbit re-review round 6 (heads aafae9e4/db9b6156, 08:5x + two 05:16 threads)

Eight findings (two from the 05:16 round, read late; six new) — all
fixed in GREEN_269g (`db9b6156`, RED_269g before it):

1. **Producer identity is the declared factory-method return type**
   (05:16 thread, Major): `@Bean Gateway gateway()` returning
   StripeGateway now emits `candidateType=demo.Gateway` (the source
   producer's type) — the runtime product class stays the
   member-discovery target; ambiguous overloads abstain the row (H52).
2. **Enhanced configuration beans recover their source ancestor**
   (05:16 thread, Minor): the `resolveSourceType` walk applies to
   configuration beans whose runtime AND definition class are the
   CGLIB subclass — their candidate row and bindings survive; the
   separate abstention for enhanced factory products is kept (H53).
3. **H9 wording** (Minor): comments and assertions now say capture
   cannot ESTABLISH generic compatibility (the conservative rule) —
   CodeRabbit's own probe showed the autowiring path still injects raw
   beans even where isTypeMatch rejects; we adopted that framing.
4. **H41b** (Minor): a parameterized-member positive cell
   (`UserRepo implements Repo<User>`) checks the flag on a path that
   reaches Rule E's lookups.
5. **H42 edge** (Minor): `Outer implements Repo<String>` +
   `Inner(Repo<String>)` — a positional mispairing of the shorter
   generic array now PASSES Rule E and would emit, so the
   sibling-only assertion discriminates.
6. **Atomic envelope write** (Minor): temp sibling + ATOMIC_MOVE
   (REPLACE_EXISTING fallback) + cleanup — a mid-write failure can no
   longer leave a partial envelope at the requested path.
7. **Type-substitution cycle guard** (Major): a repeated type variable
   resolves to unresolvable and the binding abstains instead of
   stalling the capture. (The first draft used Java 9's
   `Integer.identityHashCode`; the lane's `--release 8` standalone
   compile caught it — the CR9 machinery proving itself.)
8. **Candidate wildcards do not prove concrete bindings** (Major): a
   `Repo<? extends User>` factory return no longer binds a `Repo<User>`
   member (their probe: the field stays unset); wildcards stay honored
   on the injection point (H51).

Gates at `db9b6156`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 74/74 (logs `/tmp/269-adapter-test-8.log`,
`/tmp/269-java-lint-8.log` on helios08).

## CodeRabbit re-review round 7 (head 9b2a124e, 09:13Z)

Three threads carried follow-ups — all fixed in GREEN_269h
(`b2968b1c`, RED_269h before it):

1. **Concrete repository producer returns** (producer-identity thread):
   the repository-interface selection no longer rewrites a producer
   row's CONCRETE declared return — `@Bean JpaAccountRepository` keeps
   `candidateType=demo.JpaAccountRepository`; the F5 selection stays
   for component-scanned beans (H54).
2. **Atomic write gaps**: the parent resolves from the ABSOLUTE output
   path (a relative `--output` spelling no longer NPEs the temp-file
   creation, H55) and the non-atomic fallback is dropped — the Java 8
   API permits an incomplete target after a failed non-atomic move, so
   the capture fails and cleans up when atomic moves are unavailable.
3. **Stale comments**: the two remaining "raw types stay compatible"
   comments now state the guard's actual behavior — compatibility that
   cannot be ESTABLISHED abstains (the conservative rule), with the
   honest note that the autowiring path may still inject a raw bean
   where isTypeMatch rejects.

Gates at `b2968b1c`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 76/76 (logs `/tmp/269-adapter-test-9.log`,
`/tmp/269-java-lint-9.log` on helios08).

## CodeRabbit re-review round 9 (heads 30962496/dd43daa9, 11:53Z; reviews resumed)

Reviews had PAUSED at the reviewed-commit limit (CodeRabbit's 08:47
comment); `@coderabbitai resume` restored them at 11:42Z. One new
finding plus the two lingering threads:

1. **Declared-identity package gate** (Minor, new): the gate for
   factory-method rows now applies to the DECLARED return type
   (PLAN-258 D2's own text) — a `vendor.Gateway`-declared producer
   returning a `demo.StripeGateway` emits nothing under
   `--app-packages=demo` (H56), and the reverse shape (declared
   `demo.Gateway`, vendor runtime class) stays inside and emits its
   declared identity instead of being dropped (H56b). The identity
   resolution moved into a `producerIdentityType` helper the gate
   shares. Fixed in GREEN_269j (`dd43daa9`). Its follow-up restored
   the CR2 residual the refactor had dropped — a GENERATED runtime
   product abstains even behind a resolvable declared identity (H57;
   GREEN_269k `171895e1`).
2. **Atomic-write thread**: CodeRabbit confirmed the fix at 10:00
   ("Thanks for fixing this ... Review thread resolved"); the resolved
   flag lagged while reviews were paused.
3. **Comments thread**: all stale comments corrected — the three sites
   CodeRabbit named (Rule E section header, seeded-resolution branch,
   emitBinding block) on `30962496`, plus a FOURTH site the owner's
   verification pass caught on `genericArgumentsOf`'s raw-instantiation
   branch (a residual "no generic constraint" comment whose null return
   in fact abstains — fixed on the flag-lag verification head);
   CodeRabbit acknowledged the first two.

**Flag-lag verification (owner directive, 2026-12-15T15:xxZ)**: both
remaining threads' fixes verified present on the pushed head
(`git merge-base --is-ancestor` against `b2968b1c` and `30962496`;
content probes of the absolute-parent write, the strict ATOMIC_MOVE
with no REPLACE_EXISTING fallback, and the ESTABLISHED-comment
wording); the fourth stale comment was the only gap found and is
fixed. No thread was resolved manually.

**Gate-host fallback**: helios08 became unreachable (DNS failure,
retried over several minutes) during this round — the gates ran
LOCALLY per the coordinator's fallback guidance at `dd43daa9` and
again at `171895e1`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0 (`/tmp/269-local-adapter-test*.log`,
`/tmp/269-local-java-lint*.log`); the H lane is 79/79.

## CodeRabbit re-review round 10 (head 3fe1190f, 15:24/15:29Z)

Twelve findings (ten new + two follow-ups) — all fixed in GREEN_269l
(`57f5d9ea`, RED_269l `35000ce0` before it; eight cells verified red
pre-fix):

1. **H8 discrimination** (Minor): the member requests a RAW List so
   only the collection guard abstains it.
2. **H29e edge** (Minor): an inbound edge isolates the candidate-side
   product-scope check.
3. **H46 discrimination** (Minor): both overloads independently pass
   Rule E (a concrete `UserRepo implements Repo<User>` return plus the
   parameterized `Repo<User>` return).
4. **H55 clobber** (Minor): a unique per-run relative name — the cell
   never deletes or clobbers a pre-existing working-directory file.
5. **H35 discrimination** (Minor): the two qualified members request
   DIFFERENT types so Rule B cannot mask the qualifier guards.
6. **Short temp prefix** (Minor): `.cr-` — their Corretto probe showed
   a 255-character basename plus the old suffix overflowing the
   filename limit.
7. **FactoryBean-returned producers** (Major): a `@Bean` method
   returning a FactoryBean routes to the CR3 observability rule —
   product identity from the non-initializing type lookup, product
   scope and activeness from the factory instance (the singleton); a
   non-singleton product abstains (H58), a singleton product with an
   edge emits the PRODUCT identity (H58b).
8. **Lazy eager flag** (Minor): `isEagerFactory` consults the
   definition — a LAZY definition never earns the eager flag (their
   probe: product creations zero after refresh) (H59; the mini gains
   `isLazyInit` and the lazy-factory registration).
9. **Optional-constructor selection** (Major, Rule F): when the class
   has a public no-arg constructor and the chosen constructor is the
   `@Autowired` (skippable) one, Spring may have run the no-arg (their
   probe) — proof that the autowired constructor ran is EVERY
   parameter satisfied (type-match ∩ edge); without it the whole
   constructor abstains (H60), with it both bindings emit (H60b).
10. **Mixed array forms** (follow-up): a raw `List[]` component under
    a declared `List<User>[]` carries no constraint (H61a); the
    parameterized mismatch still rejects (H61b).
11. **Non-initializing metadata loads** (Minor): `tryLoad` uses
    `Class.forName(name, false, loader)` — a marker-writing static
    block stays silent during capture (H63).
12. **Parameterized wildcard bounds** (follow-up): the upper bound
    resolves through the bean's supertype closure SEEDED with the
    bean's own arguments (`ArrayList<User>` under `? extends
    List<User>`, H62a/b); parameterized lower bounds match exactly
    (H62c/d).

Gates at `57f5d9ea` (helios08 back online): adapter-test exit 0 (332
tests, zero failures), java-lint exit 0; the H lane is 91/91 (logs
`/tmp/269-adapter-test-11.log`, `/tmp/269-java-lint-11.log`).

## CodeRabbit re-review round 11 (coordinator-relayed, 4932526480)

One finding — fixed through the full directive loop:

**Lower-bound supertype resolution**: `wildcardAccepts`' parameterized
LOWER bound now resolves through the bound's supertype closure — a
`Repo<Collection<User>>` bean satisfies `Repo<? super List<User>>`
(their probe, re-verified end-to-end by our adversarial reviewer
against Spring 5.3.31: isTypeMatch AND real injection agree). The rule
mirrors the H62a upper-bound fix with the direction flipped, SEEDED
with the bound's own arguments — and, per the plan-review round-1
probe, a raw/unresolvable resolution REJECTS (the flipped BFS walks
the declared hierarchy; null-accept would fabricate a binding on the
`MyList implements Collection` raw shape).

Review loop: plan round 1 NO GO (74/100 — the null-accept defect and
unpinned matrix cells), round 2 **GO (93/100)** after incorporating
both; the reviewer probe-verified the implementation itself.
TDD: RED_269m (`ab8af714`, H64a/H64e verified red) → GREEN_269m
(`c0aa5a77`); cells H64a-e close the flipped matrix (match, mismatch,
raw-bound, flipped-direction negative, multi-hop).

Gates at `c0aa5a77`: adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 96/96 (logs `/tmp/269-adapter-test-12.log`,
`/tmp/269-java-lint-12.log` on helios08).

Declared residual: contrived nested-wildcard and raw-diamond bound
shapes over-reject (the conservative direction).

## Review-loop record

- Plan review: six rounds, 42 → 58 → 74 → 84 → 90 → 93 (GO).
- Implementation review: round 1 88/100 (one actionable: H31
  pins-nothing — fixed); round 2 **95/100 GO** — the H31 discrimination
  proven empirically in a scratch worktree (removing either CR5 guard
  flips the cell; the field and setter guards each pin independently;
  all other 46 cells unaffected), all round-1 findings dispositioned,
  no remaining actionable, full-tree sweep carried over (the fix commit
  changes only the test fixture and a javadoc comment). Merge readiness
  rested only on the full-gate re-run at `a36a5388`, which is green
  (both exits 0, zero failures, zero findings).

## CodeRabbit re-review round 12 (head 6655f0fe, 18:26Z)

Seven findings (plus the two older open threads awaiting this pass) —
all fixed in GREEN_269n (`c26e13f2`, RED_269n `a4e36e69` before it;
four cells verified red; the adversarial review verified every claim
against the adapter's matcher code and Spring 5.3.31, qualified GO
90/100 with three minor items folded in):

1. **H29a edge removal** (Minor): the eager branch alone admits the row.
2. **H35 Named coverage** (Minor): `javax.inject.Named` restored on the
   setter parameter.
3. **H12 JSON escaping** (Minor): the context document's path
   placeholders are JSON-escaped; pinned by **H12b** (a `we"ird`
   directory round-trips); the dead `.formatted` call dropped.
4. **Factory-producer row identity** (Minor/Heavy): a @Bean
   FactoryBean-producer row carries the DECLARED return type — the
   identity the adapter's source producer candidate records
   (`FrameworkBeanScanning` uses the method return type; the reviewer
   verified the join semantics against
   `BoundedFrameworkModelCandidateMetadata`) — while the CR3
   product-scope/activeness semantics still gate the row. H58b's
   assertion moved to the declared identity (the join precondition);
   the Spring Data shape keeps the product identity.
5. **Rule F v2** (Major): an optional @Autowired constructor beside a
   public no-arg is unidentifiable through the observable surface
   (owner-level edges are never member-attributed) — the whole
   constructor abstains; H60 unchanged; **H60b reworked** to an
   abstention cell. The `required=true` over-abstention is a declared
   residual (the harness never reads the attribute; the conservative
   direction).
6. **Nested raw-class equality** (Minor): the nested raw leg compares
   the raw class for EQUALITY — `Repo<OrderList>` rejects under
   `Repo<List<User>>` (H65); the raw-EQUAL leg pinned (H67a).
7. **Lower-bound Class direction** (Major): a Class argument under a
   parameterized lower bound is checked against the bound's raw —
   `Repo<String>` rejects `? super List<User>` (H66), `Repo<Object>`
   stays eligible (H66b), the raw-equal leg pinned (H67b).

Gates at `c26e13f2` (rebased onto the coordinator's main merge
`5e3bfa12`): adapter-test exit 0 (332 tests, zero failures),
java-lint exit 0; the H lane is 102/102 (logs
`/tmp/269-adapter-test-13.log`, `/tmp/269-java-lint-13.log`).

### Round-12 follow-ups (18:49Z pass)

- **Jackson path serialization** (H12 thread): `jsonPath` serializes
  through Jackson — every JSON control character is escaped (a newline
  or tab in a valid path no longer breaks the document); H12b
  round-trips a quote-bearing path through the parsed document.
- **The join test** (FactoryBean-producer thread): the new e2e
  scenario `spring-binding-factory-producer-join` matches the HAND-WRITTEN
  row (shaped exactly as the capture harness emits it, passed from the
  scenario's frameworkBindingMetadata block) against the SCANNED `@Bean`
  producer candidate through the real
  adapter pipeline — the consumer's `@Autowired SingletonDemoFactory`
  field fact grades DEFINITE with `claim=resolved_bean_binding` and
  the binding evidence (`candidateMetadataId=widget`,
  `candidateId=demo.Config#widget()`,
  `bindingMetadataId=binding-consumer-factory`). Discriminating check
  run: flipping the row's `candidateType` to the pre-fix product
  identity (`demo.Widget`) breaks the join and fails the scenario.

Gates at `767d5569`: adapter-test exit 0 (333 tests, zero failures —
the join scenario added one), java-lint exit 0; the H lane is 102/102
and the e2e suite 98/98 (logs `/tmp/269-adapter-test-14.log`,
`/tmp/269-java-lint-14.log` on helios08).

## CodeRabbit re-review round 13 (head 4d1c865f, 20:35Z)

Eight findings — all fixed in GREEN_269o (`f0ad640a`, RED_269o before
it with four cells verified red; the adversarial implementation review
scored 88/100 and both its actionable items are folded in):

1. **Single-pass token substitution** (Minor): all H12 context-template
   tokens substitute in one `Matcher.appendReplacement` pass; the
   full sweep converted MavenEvidenceRequests' three sequential
   `.replace` chains to a shared `fillTokens` helper; **H12c** pins a
   token-bearing path.
2. **Headless run argument** (Minor): `--spring.main.web-application-
   type=none` is a run argument — no JVM-global property.
3. **Context close** (Minor): the context closes on every path after a
   successful boot (a failed capture closes before rethrowing — the
   review's failure-path finding), before publication.
4. **rowIdentity gate** (Minor): `factoryProductRow` gates the declared
   FactoryBean identity alongside the runtime product (H68).
5. **Rule F: non-public fallbacks** (Major): any no-arg constructor
   counts (probed: Spring fell back to a private one; H69); the
   `required=true` over-abstention is declared in the comment.
6. **Join-claim narrowed** (Minor): the scenario pins the adapter join;
   factory-object injection stays the declared `&`-abstention residual.
7. **Binding-pass factory classification** (Major): `emitBinding`
   classifies @Bean-FactoryBean targets and applies the CR3 product
   checks (H70; the mini models Spring's `&name` type matching).
8. **Identical-observation coalescing** (Minor): duplicate (site,
   target) rows coalesce — the D3 guard no longer misreads agreeing
   duplicates (H71).

Gates at `f0ad640a`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 107/107, the e2e suite 98/98 (logs
`/tmp/269-adapter-test-15.log`, `/tmp/269-java-lint-15.log`).

## CodeRabbit re-review round 14 (head 759dee4d, 21:10Z)

The 21:10 pass resolved the Rule F and join-claim threads ("Thanks for
the fix" / "the fixture note now limits its claim... documented") and
left one actionable follow-up:

- **Failing factory lookup leaks the context** (context-close thread):
  the `getBeanFactory` lookup itself now sits inside the
  cleanup-protected block — a failing lookup closes the booted context
  before rethrowing. **H72** pins it: a `ClosableFailingContext` stub
  (lookup throws, close sets a readable flag) produces exit 1, no
  output file, and `CLOSED=true`. Fixed in GREEN_269p (`7a895ac7`).
- **Join-thread correction** (resolved): the mini's comment now states
  it models the PLAIN name; real Spring records `&name` for the
  dereference (same outcome for the fixture shapes; `&`-dereference
  capture is the declared PLAN-269 residual).

Gates at `7a895ac7`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 108/108 (logs
`/tmp/269-adapter-test-16.log`, `/tmp/269-java-lint-16.log`).

## CodeRabbit re-review round 15 (head d1e509ec, 01:19Z)

Two findings on the still-open threads — fixed in GREEN_269q
(`92f9f2aa`, RED_269q `dcb9c23f` before it with both cells verified
red):

1. **Instance-recognized factories** (Major, FactoryBean-producer
   thread): the factory classification in BOTH passes now also checks
   the REGISTERED SINGLETON INSTANCE for FactoryBean assignability —
   `@Bean Maker widget()` returning a `DemoFactory implements Maker,
   FactoryBean<Widget>` routes to the CR3 product checks without
   creating the product; a non-singleton product abstains the
   candidate row AND the binding (H73). The declared producer identity
   stays separate from that decision; the observable singleton
   repository path is untouched.
2. **Multi-@Autowired constructor ambiguity** (Rule F thread): Spring
   treats every `@Autowired` constructor as a candidate, whatever its
   visibility, and picks the most-satisfiable — with more than one the
   selection is unidentifiable through the erased surface and the
   whole constructor path abstains (H74); fields and methods keep
   scanning; the single-@Autowired path and Rule F's no-arg check are
   unchanged.

Gates at `92f9f2aa`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 110/110 (logs
`/tmp/269-adapter-test-17.log`, `/tmp/269-java-lint-17.log`).

## CodeRabbit re-review round 16 (head 91824c39, 06:22Z)

Five findings — fixed in GREEN_269r (`3a8a325e`, RED_269r `d7e01c62`
before it with three cells verified red; rebased onto the
coordinator's main merges):

1. **Close failures hide the capture failure** (Minor): a failing
   close on the failure path is SUPPRESSED onto the original exception
   (`addSuppressed`); the outer handler prints suppressed causes so
   both appear on stderr. The success-path behavior is unchanged.
2. **Invoke factory methods through public interfaces** (Minor): the
   boolean helpers resolve each method on the public
   FactoryBean/SmartFactoryBean interface first — a package-private
   factory implementation is no longer dropped from either pass (the
   mini makeAccessible's the factory constructor, as real Spring
   does). H76.
3. **Inherited/default @Bean methods** (Minor/Heavy): the
   factory-method lookup searches declared methods first, then
   `getMethods()` for inherited and interface DEFAULT declarations —
   the declared return type is found and gated (H77: a default
   `vendor.Gateway gateway()` abstains exactly as the direct
   declaration would). A declaration found NOWHERE keeps the
   runtime-class fallback: the test lane's synthetic producer
   registrations do not model the config class's method (documented);
   disagreeing declarations stay AMBIGUOUS.
4. **Outer type-variable substitutions in bound checks** (Minor):
   `parameterizedWithinBound` and the lower-bound branch seed the
   resolution with the INCOMING substitution before the argument's own
   variables — `UserRepo extends Base<User>` with
   `Base<T> implements Repo<ArrayList<T>>` satisfies
   `Repo<? extends List<User>>` (H78); `Base<Order>` abstains (H78b).
5. **Optional injection points** (Minor): `isBindableShape` excludes
   `java.util.Optional` — Spring unwraps `Optional<Repo>` to `Repo`
   and injects `Optional.empty()` when unsatisfied; an Optional point
   is never bound to an Optional-typed bean (H79).

Gates at `3a8a325e`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 115/115 (logs
`/tmp/269-adapter-test-18.log`, `/tmp/269-java-lint-18.log`).

## CodeRabbit re-review round 17 (head 3bf7f8b1, 07:26Z)

Five findings — all fixed in `9e5243da`:

1. **PLAN-258 usage note** (Minor, docs): the usage note moved outside
   the command block; the javac line names
   `tools/capture/SpringBindingMetadataCapture.java` for a
   repository-root invocation.
2. **Supplier-registered FactoryBean instances** (Major): the
   classifier checks the REGISTERED singleton instance even when the
   definition has no factory-method name — both the candidate pass
   (loop-1's else branch) and the binding pass (emitBinding's
   boundFactoryMethod == null arm) route to the CR3 product checks;
   a non-singleton product abstains both rows (H80). Ordinary
   supplier-created singletons and observable Spring Data repository
   products stay eligible.
3. **Supplier-supplied constructor arguments** (Major): a
   supplier-created bean's constructor abstains (the supplier invoked
   it — its arguments are not Spring's; the edges prove only startup
   dependencies); fields and methods keep scanning (H81). The mini
   models `getSupplier()` on the definition.
4. **@Value injection points** (Major): a point carrying
   `@Value` abstains on fields, methods, and parameters — Spring
   resolves the suggested value BEFORE searching bean candidates
   (H82); a `Value` stub accompanies the fixture.
5. **Optional by class identity** (Minor): the abstention matches
   `java.util.Optional.class`, not the simple name — an application's
   own `demo.Optional` stays eligible (H83).

Gates at `9e5243da`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 119/119 (logs
`/tmp/269-adapter-test-19.log`, `/tmp/269-java-lint-19.log`).

## Loop closure (2026-12-16T08:40Z)

**ALL 70 review threads are resolved by CodeRabbit — zero manual
resolutions.** The last flag (round-12 Rule F) resolved at 07:44Z on the
07:26Z pass that also processed the round-17 replies. The PR is
MERGEABLE with the six CI checks green at the final head `7cbcee42`
(CodeRabbit's own check re-runs on its own schedule; the six repository
checks — Adapter tests, Java lint, ServiceLoader e2e, adapter-coverage,
java25-e2e, supply-chain — all pass).

Seventeen CodeRabbit review rounds were processed in this loop: the
original 9 findings (round 1), then sixteen follow-up passes, each
triaged against the PLAN-269/RESOLUTION-269 record, consolidated,
implemented under RED/GREEN discipline with verified-red cells,
adversarially reviewed, gated on helios08 (local fallback during its
DNS outage), replied inline, and left for CodeRabbit to resolve. The H
lane grew from 47 to 119 cells; the harness is 1740 lines; the
declared residuals are enumerated in PLAN-269 and above.

## CodeRabbit re-review round 18 (head 7cbcee42, 08:41Z)

Eight findings — all fixed in `f9d35eb1` (RED verified by stashing the
harness):

1. **H1 explicit parameterIndex** (Minor, test): the cell requires an
   explicit integral node (Jackson's missing-node `asInt()`==0 can no
   longer hide the field's absence).
2. **H77 instance producer** (Minor, test): the default-method gate cell
   uses the INSTANCE producer path so the factory-bean lookup resolves
   the inherited declaration.
3. **H79 Optional producer** (Minor, test): the cell registers the
   declared `Optional<Repo>` producer so the Optional guard is the
   discriminator (H83 stays the `demo.Optional` positive control).
4. **H82 per-point @Value discrimination** (Minor, test): the valued
   points carry `@Autowired` and distinct erased types.
5. **`getInstanceSupplier()`** (Major): the supplier accessor is
   Spring's real `AbstractBeanDefinition.getInstanceSupplier()` — the
   round-17 `getSupplier()` lookup threw against the real definition
   surface and the abstention silently failed; both the harness and the
   mini renamed.
6. **Configured constructor arguments** (Major): explicitly configured
   argument values are used by Spring BEFORE autowiring
   (`ConstructorResolver.createArgumentArray`) — the whole constructor
   abstains when `hasConstructorArguments()` reports any (H84); fields
   and methods keep scanning.
7. **Explicit property values override setters** (Major):
   `getPropertyValues().contains(propertyName)` abstains the setter
   point when an explicit value is configured (H85).
8. **Composed `@Value`** (Major): the detection walks the
   meta-annotation graph with a visited set (cycle protection),
   applied at fields, methods, and constructor parameters (H86); the
   `Value` stub gains `ANNOTATION_TYPE` targeting.

**Interim-status note (issue #297)**: the Rule E family
(generic/wildcard/nested matching), qualifier and @Value detection,
the CGLIB sourceClass walk, and the JSON escaping are the documented
interim implementation — the sanctioned replacement (reflective
delegation to Spring's own ResolvableType/isTypeMatch/resolver APIs,
javac-precedent) is tracked in issue #297; the round-18 inline replies
carry this reference on the delegation-scope threads.

Gates at `f9d35eb1`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 122/122 (logs
`/tmp/269-adapter-test-20.log`, `/tmp/269-java-lint-20.log`).

## CodeRabbit re-review round 19 (head b7d67542, 12:34Z)

Two follow-ups (the getInstanceSupplier thread resolved with thanks):

1. **Inherited property values** (Major, reopened): both
   definition-surface checks — `hasConfiguredConstructorArguments` and
   `hasExplicitPropertyValue` — read the MERGED definition: a
   reflective `getMergedBeanDefinition(name)` on the factory
   (ConfigurableBeanFactory's surface) falling back to the raw
   definition, so a PARENT's property value survives the merge into
   the effective definition Spring uses. **H87** pins the parent-child
   shape (the overridden setter abstains although the child definition
   carries no value); the mini models the merge. Interim status: same
   as round-18 — the delegation refactor is tracked in #297.
2. **H79 fixture** (Minor): corrected to `staticProducer` so the
   declared `Optional<Repo>` factory method actually resolves (their
   review noted the `.producer` registration could not).

Gates at `d29f45f1`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 123/123 (logs
`/tmp/269-adapter-test-21.log`, `/tmp/269-java-lint-21.log`).

## CodeRabbit re-review round 20 (head 7cbb3606, 14:39Z)

Fourteen findings (4 docs, 4 test strengthenings, 4 harness Majors,
2 harness Minors) — all fixed in `d3d9fc97` (RED verified by stashing
the harness and mini):

1. **PLAN-258 D4 acceptance cross-refs** (Minor, docs): the acceptance
   now names the sibling parts (B #271, C #285) carrying the grading
   and evidence work; reviewers are pointed at the out-of-scope record.
2. **PLAN-258 H9 abstention wording** (Minor, docs): H9 documented as a
   zero-binding abstention cell; H36b named for the erased spelling.
3. **PLAN-269 CR2 historical note** (Minor, docs): the round-1 fix text
   is marked historical; the current declared-return rule (rounds
   9-12, H56) is stated alongside.
4. **`&`-dereference residual corrected** (Minor, docs):
   `registerDependentBean` does NOT strip `&` — a recorded `&widget`
   edge does not satisfy the plain-name check; the residual is the
   caller who registers a plain-name dependency without obtaining the
   product.
5. **H1 exact zero** (Minor, test): `isIntegralNumber()` +
   `bigIntegerValue()==BigInteger.ZERO` (asInt() narrows 4294967296).
6. **H55 finally cleanup** (Minor, test): the unique relative path is
   deleted in `finally` even when an assertion throws.
7. **H12c dual-token** (Minor, test): the source root is named `@CLS@`
   and the classes path `@SRC@` — either sequential order rewrites one.
8. **Standalone compile empty directory** (Minor, test): a FRESH empty
   directory for `-classpath`/`-sourcepath` (OpenJDK 17 treats `""` as
   the working directory).
9. **JavaBeans decapitalization** (Major): `setterPropertyName`
   implements Introspector semantics — `setURL` → `URL` stays, two
   leading capitals preserved (H88 both cases).
10. **`hasConstructorArgumentValues()`** (Major): Spring's real
    accessor, renamed in the harness and mini.
11. **NullBean sentinel** (Major): `isNullBean` reads the cached
    singleton for the null sentinel WITHOUT calling getBean; both the
    candidate pass and emitBinding abstain (H89).
12. **Bare type-variable members** (Major): a `TypeVariable` declared
    generic type abstains — the erased lookup cannot see the
    instance-class binding (H90).
13. **Merged scope/laziness** (Minor): the loop-1 scope check and
    `isEagerFactory` read the MERGED definition (inherited settings
    survive).
14. **Late-registration eager flag** (Minor/Heavy): declared residual —
    registration time is unobservable through this surface; the
    eager-flag path is retained for pre-refresh registrations (the
    overwhelmingly common case), and the late-registration shape is
    documented in PLAN-269. **Distinguished from abstention (round-24)**:
    for a late-registered eager SmartFactoryBean the harness can emit
    `active:true` even when the product was not created — a FALSE-ACTIVE
    row, not a safe abstention; a plain-name dependency edge can produce
    the same false-active result. The edge-less non-eager case ABSTAINS
    (no row). These are two different outcomes: the false-active cases
    are the residual; the abstention cases are the safe direction.

Interim status (issue #297): items 9-13 are in the delegation scope;
the round-20 replies carry the #297 reference on those threads.

Gates at `d3d9fc97`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 126/126 (logs
`/tmp/269-adapter-test-22.log`, `/tmp/269-java-lint-22.log`).

## CodeRabbit re-review round 22 (head 12e4b2c5, 17:08Z)

Ten findings (classified under the disposition policy) — all fixed in
`14cf0263`:

1. **PLAN-258 inert-by-construction caveat** (class-4 docs): the
   outside-app row is inert WHEN THE BEAN NAME MATCHES NO SOURCE TYPE
   FQCN — the G8 collision case (direct-ID arm) is named.
2. **PLAN-269 late-registration residual** (class-4 docs): the
   non-lazy post-refresh-registration eager-flag exception is recorded
   with the #297 delegation mechanism.
3. **RESOLUTION-269 &-residual corrected** (class-4 docs): a recorded
   `&widget` edge does NOT match the plain name; the residual is the
   plain-name-registering caller.
4. **The REAL NullBean surface** (class-1): `isNullBean` reads
   `containsSingleton && getType == null` — the actual signature (the
   sentinel class exposes no `isNullBean()` method); the mini
   re-modeled (definition present, containsSingleton true, getType
   null); H89 reworked to the total-abstention expectation.
5. **Programmatic headless override** (class-4): the harness prefers
   `new SpringApplication(class)` + `setWebApplicationType(NONE)` +
   `run(args)` — outranking every property source including an
   `EnvironmentPostProcessor` with `addFirst`; the run-argument form
   remains the legacy fallback; new `WebApplicationType` stub.
6. **Lowercase setter names** (class-1): `setrepo` → `repo` (Spring
   5.3.31's AutowiredAnnotationBeanPostProcessor); an explicit value
   overrides it (H91).
7. **Partial observations abstain** (class-1): loop-2 counts active vs
   defined singletons per class — any unscanned singleton definition
   of the class abstains the whole class's bindings (H94); the
   complete-observation control coalesces (H94b).
8. **NullBean FactoryBean products** (class-1): emitBinding's factory
   arm checks `isNullBean` — a `getObject()`-null factory never binds.
9. **@Lazy injection points abstain** (class-1): `hasLazy` at all
   three sites — Spring defers resolution to first use; the pre-use
   edge is only `@DependsOn` (H92); new `Lazy` stub.
10. **Superclass interface walk** (class-4): `collectAppInterfaces`
    walks `getSuperclass()` — the repository contract inherited from a
    base class is collected (H93).

Gates at `14cf0263`: adapter-test exit 0 (333 tests, zero failures),
java-lint exit 0; the H lane is 131/131 (logs
`/tmp/269-adapter-test-23.log`, `/tmp/269-java-lint-23.log`).

## CodeRabbit re-review round 23 (head a6faf4aa, 21:30Z)

Nine findings (classified under the disposition policy) — all fixed in
`503264b7` (rebased onto the coordinator's main merge `f499ecaf`):

1. **H39 matching nested-generic control** (class-3, implemented — the
   cell pins delegated behavior): the positive control added.
2. **H89 defined null-returning producer** (class-4, test): the fixture
   models a producer whose factory method declares Repo; the mini
   registers the real surface.
3. **H90 type-variable field on the registered class** (class-4, test):
   `T repo` declared on `UserService` directly — `getDeclaredFields`
   sees it.
4. **H92 one matching dependency** (class-4, test): a single Repo edge
   so the intersection is a singleton and only the `@Lazy` check
   abstains it.
5. **H94 proxied partial observation** (class-4, test): strengthened
   with a proxied active definition.
6. **SpringApplication varargs constructor** (class-4, stub): Boot
   2.7's real signature `Class<?>...` — the harness requests
   `Class[].class`; the stub matches.
7. **Merged-definition factory owners** (class-1): the loop-2
   factory-method lookup reads the MERGED definition — a child
   inheriting a factory method from its parent abstains the
   constructor (H95); the mini models the inherited method in
   `getMergedBeanDefinition`.
8. **Bridge methods excluded** (class-1): the setter loop skips
   `isBridge()` and `isSynthetic()` — the compiler-generated bridge
   with the erased parameter no longer emits a phantom duplicate
   (H96).
9. **ObjectFactory abstains** (class-1): `isBindableShape` excludes
   `ObjectFactory` alongside Provider/ObjectProvider — Spring supplies
   its own deferred resolver (H97); an `ObjectFactory` stub
   accompanies the fixture.

Gates at `503264b7`/`f499ecaf`: adapter-test exit 0 (335 tests, zero
failures), java-lint exit 0; the H lane is 134/134 (logs
`/tmp/269-adapter-test-24.log`, `/tmp/269-java-lint-24.log`).

## CodeRabbit re-review round 24 (head cd85ba67, 23:07Z)

Fifteen findings — the core class-1 fixes and identity corrections are
in `8a670404`; the docs corrections and the remaining test
strengthenings follow in this commit:

1. **Composed @Lazy detection** (class-1): `hasLazy` walks the
   meta-annotation graph with cycle protection — a runtime annotation
   carrying `@Lazy` abstains like a direct one.
2. **Parameterized lower-bound direction** (class-1): the candidate
   argument must ACCEPT the whole lower bound — the comparison
   direction is the outer `? super`'s, not the inner upper-bound's.
   `Repo<List<Integer>>` does NOT satisfy `? super List<? extends
   Number>` (round-24 probe).
3. **No startup retry** (class-1): a FAILURE from the application
   itself must NOT be retried — only API-shape failures
   (NoSuchMethod/ClassNotFound from an old Boot) take the legacy
   fallback; application failures fail the capture.
4. **Partial-observation by SOURCE owner** (identity): the guard keys
   by the source-resolved identity (the definition class), not the
   runtime proxy class — a proxied active bean and its lazy sibling
   share the source class.
5. **Provider wrappers by FQCN** (identity): javax.inject.Provider,
   ObjectProvider, and ObjectFactory are excluded by their FQCNs — an
   application's own demo.Provider stays eligible; H7 reworked with
   the real JSR-330 interface.
6. **Producer identity wording** (docs): PLAN-258 states the
   declared-return rule for producer rows.
7. **Active-vs-abstention distinction** (docs): RESOLUTION-269
   distinguishes the false-active late-registration cases from the
   safe abstention cases.
8. **Hand-written join row** (docs): the join scenario's rows are
   hand-written (shaped as the capture emits), not captured — the
   wording is corrected.

Gates at `8a670404`: adapter-test exit 0 (335 tests, zero failures),
java-lint exit 0; the H lane is 134/134.
