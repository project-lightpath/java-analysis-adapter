# RESOLUTION-87-88 — ServiceLoader precision: provider eligibility (#87), multi-statement derived chains / receiver-mismatch over-abstention (#88)

Issues: project-lightpath/java-analysis-adapter#87, #88 (from the #85
triage, item 1 — the remaining live ServiceLoader certainty-fidelity gaps).
Branch: `issue-87-88-serviceloader-precision` from `origin/main` @ `fb07b4e`
(PR #105 merge), rebased onto `origin/main` @ `1b65356` (PR #106 merge —
issue #71's advisory-visibility work landed mid-flight; the rebase
conflicted only on the Makefile floor literal, resolved as main's 997 +
this branch's 68 cells = 1065; no semantic conflicts, full gates re-run
green at the rebased head). Commits: PLAN_87_88 (4 adversarial rounds),
RED_87_88 `931552d`, GREEN_87_88 `68c8db9` (+ the sanctioned fixture edit
and the lint-driven restructure), EVIDENCE_87_88 (this commit).

## What changed

### #87 — the provider eligibility model

`ServiceLoaderProviderEligibility` (source arm, javac index) +
`ServiceLoaderProviderClassfile` (dependency arm, ASM) answer whether a
provider named by a descriptor can be instantiated by
`java.util.ServiceLoader`, in four states:

- **ELIGIBLE** — an accessible, concrete class with a public no-arg
  constructor in the REFLECTION domain. Source arm: the javac index's new
  `MemberInfo.access` / `TypeShape.publicType` / `TypeShape.abstractType`
  components plus `JavacReflectionConstructors`' synthetic-parameter
  prefixes (a non-static MEMBER owner's enclosing instance, an enum's
  name/ordinal). Dependency arm: the class file (which materializes every
  implicit constructor) reduces to the access flags + a public
  `public <init>()V` + the provider's OWN InnerClasses entry.
- **INELIGIBLE** — proven not instantiable (`interface_provider`,
  `enum_provider`, `abstract_provider`, `class_not_accessible`,
  `non_static_inner_provider`, `no_accessible_noarg_ctor`). The ONLY state
  that downgrades: `isUnique` conjoins
  `!blocksPromotion(eligibility)`, the limitation sentence is appended
  after the existing first-match-wins chain, and the resolution evidence
  carries `providerEligibility`/`providerEligibilityReason`/
  `providerEligibilityBasis` — the #62/#76 visibility-only channel, never
  `scan.diagnostics()` (whose blast radius is scan-global).
- **ABSENT / UNKNOWN** — evidence-only, never a downgrade. The analyzed
  classpath is provably partial by design (plan-review round 1: two pinned
  DEFINITE cells name providers that exist only as descriptor entries;
  WAR-contained and MR-JAR-versioned providers are invisible to a plain
  name lookup), so absence within the model is recorded, not punished.

Eligibility is evaluated whenever a sole provider is selected (the evidence
attribute rides every resolution, including module-info / explicit-loader /
malformed-blocked ones); the downgrade applies only when the selection
would otherwise be unique. Memoized per provider per normalize on
`ServiceLoaderDescriptorEvidenceCache`.

Runtime grounding (probes): the JDK's `ServiceLoader.getConstructor` calls
`Class.getConstructor()` (public ctors only) and `setAccessible(true)` only
for explicit modules — so a package-private class with a public no-arg
constructor fails at runtime (`IllegalAccessException`, probe) and a
package-private class with an implicit constructor fails
(`NoSuchMethodException`, probe); a PUBLIC class with an implicit
constructor loads fine (JLS 8.8.9 — the default constructor has the class's
access). javac reports the implicit default and the record canonical
constructor with `mods=[]` (probe), which is why `MemberInfo.access` treats
a package-level zero-arg constructor on a public type as public
(documented residual: an explicitly declared package-private no-arg
constructor on a public class is index-indistinguishable from the implicit
one and stays eligible — today's behavior, the safe direction).

### #88 — `ServiceLoaderDerivedChain`

`P p = ServiceLoader.load(P.class).findFirst().orElseThrow(); p.record();`
now correlates: dataflow-limited local provenance, wired as an alternative
authority per site in `ServiceLoaderCallSiteReader` (`loadStatus`'s gate
and the `selectedSites` filter — the predicate is pinned so a literal
disjunction inside the chained filter cannot drop derived sites).
`targetMethod`/`targetReceiver` are hoisted above the `loadStatus` gate.

Every guard from the plan: the head grammar (optional `final`, type or
`var`, no dot before the local — `holder.p`/`this.p` abstain; generic type
arguments stripped), the exact direct-chain initializer (`orElseThrow`
ONLY as the terminal of `.findFirst().orElseThrow()`; a zero-suffix local
holds a `ServiceLoader` and a `findFirst()`-only local holds an
`Optional` — neither correlates), the same-block brace rule, the
reassignment guard, the line-scoped consumption count, and the
receiver-mismatch tolerance (a divergent bytecode local spelling is
tolerated only when the provenance-pinned invocation is the only
target-method occurrence on the whole line). The backward head scan stops
at a depth-0 `(` (a for-header declaration's head sits after the
parenthesis — D24 pins the update-clause consumption; body consumption
abstains via the brace rule, D17). Masking is internal (raw source in,
masked scans), exactly like the sibling checks.

Visibility widenings (visibility-only, one source of truth):
`ServiceLoaderCallSiteSource.DIRECT_PROVIDER_CHAIN`, `parameterReassigned`,
`receiverName`.

### Lint-driven restructure (zero-behavior)

The first GREEN tripped 10 new PMD findings. Fixes: the classfile arm
split into `ServiceLoaderProviderClassfile`; `fromSourceShape` decomposed
(`shapeVerdict` / `zeroArgConstructorAccess`); the derived chain's
`assignmentEquals`/`invokeIsBoundThroughLocal` decomposed
(`isPlainAssignment`, `receiverToleranceAccepts`,
`initializerIsExactDirectChain`); the scanner's eligibility wiring hoisted
into `ServiceLoaderProviderEligibility` helpers and two orphaned private
overloads deleted; `ElementReader.memberAccess` made branch-free (a stream
lookup) so the reader's GodClass weight stays at its baselined level.

## Cells

- `ServiceLoaderProviderEligibilityTest` (23): the E1-E13/E18/E21 rule
  matrix (JLS 8.8.9 / 8.9.2 / 8.10.4.2 / 8.10.3 / 13.1), the LOCAL/ANONYMOUS
  unprovability, the dependency arm (jar E14, own-entry InnerClasses E22,
  absent E15, corrupt E16, unreadable-entry E16b, flag-off classfile basis
  E17), and the source-arm integration cell.
- `ServiceLoaderDerivedChainTest` (29): D1-D25, D26 (cast initializer),
  D27 (method-reference sibling), D28/D28b (generic head spellings — the
  positive direction pinned; the tightened regex's negative direction is
  defense-in-depth not constructible in valid Java, an accepted-unpinned
  disposition per implementation-review round 2), and the masked-literal
  guard.
- `JavaAnalysisAdapterTest` (7 e2e): W1 (eligible keeps DEFINITE with
  evidence), W2 (private ctor downgrades with evidence + appended
  limitation), W3 (absent keeps DEFINITE with absence evidence), E7/E9
  end-to-end downgrades, D1/D15 (multi-statement chain classifies
  `service_loader` and resolves DEFINITE through the full SootUp path),
  D23 (loader-typed local does not fabricate the classification).

One sanctioned existing-test edit (PLAN-87-88 §3.3, blast-radius audit):
`JavacServiceLoaderSiteResolverTest
.sourceErrorInOneFileDowngradesACleanSiblingEdge`'s clean arm pinned
DEFINITE on a package-private provider (`final class ProviderImpl`) that
ServiceLoader provably cannot instantiate — the fixture's provider became
`public final`; both assertions unchanged.

## Mutation receipts (executed; each red under exactly its own mutation)

1. Accept any zero-arg ctor access ⇒ E3 red (private no-arg).
2. Treat all records eligible ⇒ E7 red.
3. Remove the non-static MEMBER verdict ⇒ E9 red (the reason assertion).
4. Remove the same-block brace rule ⇒ D4 red.
5. Remove the reassignment guard ⇒ D3 red.
6. Remove the initializer-start whitespace rule ⇒ D26 red (the cast shape;
   D5's `wrap(...)` is guarded by the head scan's depth-0 `(` rule — the
   two guards are complementary, each with its own cell).
7/8. Widen `blocksPromotion` beyond INELIGIBLE (ABSENT/UNKNOWN downgrade) ⇒
   W3 red.
9. Unscope the receiver-mismatch tolerance from the line ⇒ D8 red.
10. Whitelist `orElseThrow` generally in the initializer chain ⇒ D25 red.

## Scratch probes (ephemeral, outside the tree)

- Backward head scan: load near file start; `=` inside a masked string
  literal in an earlier statement; single-character local+type names;
  type/local prefix and suffix overlaps; cast parentheses in an earlier
  statement; head directly after `{` — all pass (correlate or abstain as
  designed).
- Dependency-arm name arithmetic: default-package class (no `/` in the
  entry name), `$`-named top-level class, single-char class — all resolve
  and classify correctly.
- JDK behavior: `ServiceLoader.getConstructor` (public-only
  `getConstructor`, `setAccessible` only for explicit modules);
  package-private class + public ctor ⇒ `IllegalAccessException`;
  package-private class + implicit ctor ⇒ `NoSuchMethodException`;
  public class + implicit ctor ⇒ loads.

## Gates

`make adapter-test` **1036 executions** (default=913, large=1, sootup=122;
main's floor 969 + 68 new cells; Makefile literal raised 969 → 1037, the
last nine from the implementation-review and CodeRabbit cells), zero
failures; `make java-lint` PASS (zero new findings after the restructure —
the GodClass/complexity/unused-method findings were fixed in code, not
baselined; `ElementReader`'s weight restored to its baselined level with a
branch-free `memberAccess`); `make evidence-validate` pass.

## Documented residuals

- An explicit package-private no-arg constructor on a public class (and a
  record's explicitly reduced-access canonical) is index-indistinguishable
  from the implicit one and stays eligible — safe direction.
- A public member class nested in a package-private outer is inaccessible
  at runtime but the index records no outer accessibility — stays eligible.
- ABSENT/UNKNOWN do not downgrade (the classpath model is partial by
  design); the evidence attribute makes the distinction visible.
- Derived chains: lambda-mediated consumption in a later statement
  (`o.ifPresent(p -> p.record())`), chains through fields/parameters/return
  values, and cross-block consumption abstain (lost correlation).
- WAR-contained and MR-JAR-versioned providers are invisible to the
  dependency arm's name lookup — recorded as ABSENT, never a downgrade.
- javac's `mods=[]` modeling of implicit constructors is JDK-version
  variance; the E1/E6 cells pin the eligible direction.

## Review record

- **Plan review**: 4 adversarial rounds (Engram-grounded subagents):
  11 → 10 → 9 → 5 findings (4 HIGH / 5 MINOR / 2 NIT; 2 HIGH / 5 MINOR /
  3 NIT; 1 HIGH / 4 MINOR / 4 NIT; 1 HIGH / 2 MINOR / 2 NIT). Material
  corrections: ABSENT made evidence-only (pinned-cell proof the classpath
  model is partial), receiver-mismatch uniqueness line-scoped (false-DEFINITE
  guard), the initializer grammar pinned then tightened to the exact direct
  chain (loader/Optional-typed locals excluded), the conjunctive
  class-accessibility rule (runtime-probed), the dot-before-name head rule,
  the backward-walk stop rule, the loadStatus blast-radius obligations, and
  the probe obligations. Loop closed at round 4 (closure round verdict: no
  further round warranted), confidence 0.88.
- **Implementation review**: round 1 (fresh Engram-grounded adversarial
  subagent): 0 HIGH / 3 MINOR / 3 NIT, mergeable verdict. All six findings
  addressed red-first in REVIEW_87_88_1: (1) the classfile arm now
  distinguishes an UNREADABLE classpath entry (UNKNOWN
  `dependency_unreadable`) from a searched-and-missing provider (ABSENT) —
  pinned by `e16bUnreadableClasspathEntryIsUnknownNotAbsent`; (2) a
  `::targetMethod` method-reference occurrence on the consuming line now
  abstains (the same-statement authority's unchanged rule, extended to the
  line scope) — pinned by `d27MethodReferenceSiblingOnTheConsumingLine
  Abstains`; (3) the limitation separator matches the plan pin
  ("; additionally, "); (4) the dead defensive branch in `appendLimitation`
  removed (javadoc states the invariant); (5) the head grammar's generic
  component tightened to `[^=(){};]*`; (6) the widened-member set
  documented (the implementation widens `parameterReassigned`/`receiverName`
  — the members the derived chain actually calls — not the plan §4 names;
  recorded here as the documentation-only divergence). Full gates re-run
  green at the amended head (1026 executions; floor 1024 → 1026). Round 2
(closure round, 0 HIGH / 1 MINOR / 2 NIT): all six round-1 fixes verified
incorporated; the three pinning gaps addressed in REVIEW_87_88_2 — D28/D28b
pin the generic head spelling (positive direction; the negative direction
is an accepted-unpinned defense-in-depth disposition), the W2 assertion now
pins the exact composed limitation string including the "; additionally, "
separator, and this record's cell counts corrected. Floor 1026 → 1028.
Loop closed.

- **CodeRabbit full review (post-push, round 1)**: 5 Major + 4 Minor
  findings, all nine verified valid and addressed red-first in
  CODERABBIT_107_1 (failing cells D29-D33, E23-E25, plus the D28
  target-line correction) and the GREEN fixes in the same push: the
  declaration grammar's type group is now MANDATORY (a bare `p = load(...)`
  could bind a field — Major 1); the reassignment scan bounds at the
  MATCHED same-line target, not the first (Major 2); unqualified
  same-method calls on the consuming line count as competitors for the
  receiver-mismatch tolerance (Major 3); a for-header local binds only
  within the header and its reassignment scan extends over the whole loop
  statement, so neither an after-loop same-named field call (Major 4) nor a
  loop-body write before the update clause (Major 5, JLS 14.14.1.2) can
  bind; module-info providers are never constructor-tested (a `provides`
  entry may use a public static `provider()` factory — Minor 6, pinned by
  E23); a declared-but-missing classpath entry makes the search incomplete
  (UNKNOWN `classpath_incomplete`, never ABSENT — Minor 7, E24); an
  applicable `META-INF/versions/N` override makes the base entry
  non-decisive (UNKNOWN `versioned_entry_unproven` — Minor 8, E25); the
  D28 cell's target line corrected so it reaches the initializer check
  (Minor 9). CodeRabbit round 2 verified the dispositions and left one
  follow-up open (the D33 thread): a braceless `if/else` for-body's write
  sits beyond the first body-statement terminator, so the loop-statement
  extent was unprovable — addressed in CODERABBIT_107_2 with D34
  (braceless-body for-header locals abstain entirely; a braced body's
  extent is proven and D24/D33 stay green). Documented residual: a for-header local declared after another
  init declaration (`for (int i = 0; P p = ...`) is not detected as a
  for-header shape (the backward head scan stops at the init `;`) — the
  same scope guards do not apply; rare shape, safe-direction gap only,
  recorded here. Full gates re-run green at 1036 executions (floor
  1028 → 1036), and again at 1037 after the CodeRabbit round-2 follow-up
  (floor 1036 → 1037).

Confidence score: **0.87** — every rule is runtime- or JLS-grounded with
probes, ten mutation receipts hold, the full suite shows exactly the new
cells and zero churn beyond the one sanctioned fixture edit, and the
evidence channel follows the #62/#76 precedent.
