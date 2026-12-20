# PLAN-340-CR1 — CodeRabbit round 1 on PR #340 (branch 243-c-fresh-build)

The standing CodeRabbit resolution loop, this round: 13 inline threads
(14 discrete requirements — thread 4980952557 carries two findings). Both
fields of every thread were triaged separately (Issue body = what is
wrong; Prompt-for-AI-agents = how to fix + use cases/hypotheticals).
The raw thread text is receipted in the session transcript, not in this
repo (ephemeral-working-document rule).

**ArC 3.40.1 verification (first-hand, the bot's cited URL, fetched
2026-12-18):** `BeanDeployment.findBeans` in
`independent-projects/arc/processor/.../BeanDeployment.java` (tag 3.40.1)
confirms all three ArC-cited claims:

1. The producer-method arm registers the declaring class for a producer
   WITHOUT any staticness test: `producerMethods.add(method);
   if (!hasBeanDefiningAnnotation) { ... beanClasses.add(beanClass); }`
   — no `Modifier.isStatic(method.flags())` anywhere in the arm.
2. `!annotationStore.hasAnnotation(method, DotNames.VETOED_PRODUCER)`
   gates BOTH the producer-method and producer-field arms — a
   method-level `@io.quarkus.arc.VetoedProducer` excludes the producer
   before any findBeans add.
3. The constructor-eligibility skip fires BEFORE producer discovery:
   `if (!beanClass.hasNoArgsConstructor()) { ... if
   (numberOfConstructorsWithInject == 0 && numberOfConstructorsWithoutInject
   != 1) { skipped.add(NO_BEAN_CONSTRUCTOR); continue; } }` — the
   `continue` precedes the producer walk, so a class with two
   parameterized constructors and no `@Inject` constructor never grants
   producer evidence (this PR's prior receipted "decline-direction"
   static-producer exclusion was WRONG for staticness but the ArC
   citation does not rescue it — the WIP removal stands, receipted here).

The disagreement the round-1 prompt asked to surface: our previous
static-producer exclusion was receipted as decline-direction over-
approximation; the ArC citation CONTRADICTS that receipt (ArC does not
test staticness). Resolution: the exclusion is REMOVED (the ArC fact
settles it), and the receipt is superseded — recorded here and in the
GREEN commit message. No owner escalation needed: the citation settles
the direction and both bot fields agree.

---

## Findings and dispositions

### R1 — thread 4980952633 (MAJOR, TextLayer05:51): possessive import continuation
**Spec of record (Issue):** "Restore the possessive continuation in
`SourceMetadataScannerTextLayer05.java` and keep the ignorable character
class" — the `+`-quantified continuation `(?:...[...]+){0,64}` lets the
matcher give back characters at each dot when `\s*;` fails; the
`(?<=\.)` branch then re-splits the same text, ~2^d attempts for d dots.
**Spec of record (Prompt):** "Restore possessive matching for the import
continuation in both wildcard-capable patterns: ... TextLayer05 and
`extractOnDemandImportPackages` in TextLayer06. Keep
`\p{javaIdentifierIgnorable}` in the character class and ensure complete
spaced imports are still matched up to, but not including, the
semicolon."

**Sibling sweep (every `+`-vs-`*+` continuation site in the codebase):**
| site | shape | disposition |
|---|---|---|
| `CDI_PRODUCER_IMPORT` (TextLayer05:51) | `]+){0,64}` non-possessive | FIX — `]++){0,64}` |
| `extractOnDemandImportPackages` (TextLayer06:113) | `]+){0,64}` non-possessive | FIX — `]++){0,64}` |
| `extractImportedNames` (TextLayer06:93) | `]*+){0,64}` possessive | RECEIPT — already possessive (REVIEW_300_01) |
| `SINGLE_STATIC_IMPORT` (MintArbitration:78) | `]*+){0,64}` possessive | RECEIPT — already possessive (D5 sixth-tail sweep) |
| `hasOnDemandImport` exact-scan fallback (TextLayer06:168) | `Pattern.quote` literal, no alternation | RECEIPT — no backtracking surface |

**Probes (by run, scratch — deleted before commit):** for EACH of the
four matchers (a helper that reflects the private patterns via the
package-private parse entry points): `import a` + `" . "`×200 + `;`;
same with no `;`; `import a` + `".a"`×2000 compact + `;`; same no `;`;
accepted-shape control `import jakarta . enterprise . inject . * ;`
(K201 fixture text). Measure wall time with a 10s kill; a hang on the
pre-fix tree and linear time post-fix confirms. No JUnit RED cell is
possible for a hang (behavior is identical on accepted shapes); the fix
is GREEN-style with the probe receipts in the commit message.

### R2 — thread 4980952563 (MAJOR, InjectionMemberScanning:83): wildcard-admitted @Resource loses ResourceDefault
**Spec (Issue):** wildcard-admitted `@Resource` points carry no
`ResourceDefault:<name>`; only a qualified spelling or single-type
import is recognized. **Spec (Prompt):** "Update qualifier enrichment at
both injection-point mint sites to pass the per-marker Resource binding
decision, so wildcard-admitted Resource points receive their default
resource name. Preserve explicit name values and qualifier abstention,
and do not infer resource names for Inject or Autowired points."

**Fix:** add a `wildcardResourceAdmit` boolean parameter to
`JavacFrameworkQualifierFamilies.injectionQualifiers` (defaulted overload
for existing callers), OR-ed into the `hasResource` conjunct
(`hasCanonicalResourceAnnotation` stays as-is — the WILDCARD residual
documented on `hasCanonicalResourceAnnotation`/TextLayer16:309 is
RETired by this row and its javadoc updated). Both mint sites
(InjectionMemberScanning field + method) compute it from the arbiter's
row: `wildcardRow.map(r -> r.simpleName().equals("Resource")).orElse(false)`.
The constructor mint and parameter-level enrichment pass `false`
(registry-only, K119; no member-level arbiter row exists there).
Sibling sweep of `injectionQualifiers` callers: InjectionMemberScanning
field site, method site (both FIX); the parameter-level mint inside
`FrameworkInjectionScanning.injectionParameters` (receipt: passes
`false`, no arbiter row exists at parameter level);
`SourceMetadataScannerTextLayer19.injectionQualifiers` (textual twin —
receipt: its only callers are WsQualifiedAnnotationNameTest cells; the
production pipeline goes through JavacFrameworkQualifierFamilies).

**Probes (RED cells + run):** Spring component,
`import jakarta.annotation.*;`, `@Resource Store inventory` field and
`@Resource void setInventory(Store v)` setter — both carry
`ResourceDefault:inventory`; single-type-import control unchanged
(existing WsQualifiedAnnotationNameTest cells stay green); a wildcard
`@Inject`/`@Autowired` admit gains NO ResourceDefault; an explicit
`@Resource(name="x")` still mints `Resource:x` and suppresses the
default; qualifier-mirror abstention still yields no families.

### R3 — thread 4980952536 (Min, FrameworkBeanScanning:201): @Carrier(@Produces) false-admits a producer
**Spec (Issue):** mask annotation arguments before the occurrence search
in `cdiProducerAnnotation`; a direct `@Produces` keeps its name after
masking; other consumers keep the raw block. **Spec (Prompt):** "strip
comments and mask annotation arguments before searching for 'Produces';
keep the raw annotation block unchanged for other consumers."

**Fix:** `TextLayer12.cdiProducerAnnotation` searches
`maskAnnotationArguments(stripComments(block))` (the bot's suggested
diff: mask; stripComments is part of the mask chain — the existing
`maskAnnotationArguments` already runs the full internal chain per the
ArcVetoScanning F1 receipt, so the mask call alone suffices and matches
the K127h discipline used by the registry adapter).
**Sibling sweep:** every `annotationOccurrences` consumer on an
annotation block — the registry adapter and arbiter already mask
(K127h); `hasInjectionAnnotation` masks (E-add-1); the
`isProducer`/Spring arm (`scanner.springBeanAnnotation`) is receipted:
Spring producer recognition is name-table-driven through the same
canonical-occurrence machinery (verify in plan review; if it reads a raw
block with a value-occurrence hazard, fix it in the same change).
**Probes:** `@Carrier(@Produces) void m()` inside an
`jakarta.enterprise.inject.*`-importing class → owner NOT producer
evidence, no candidate, no injection facts; direct `@Produces` control
still admits; the K158/K148b/K218 existing cells stay green.

### R4 — thread 4980952549 (Min, FrameworkBeanScanning:252): static-producer exclusion removed
**Spec (Issue):** "Remove the producer staticness filter and update
K148b's `StaticFactory148b` expectation. Keep the separate static
**injection member** rejection. Use exact owner names in K148b:
`Factory148b#gadget` is also a suffix of `StaticFactory148b#gadget`."
**Spec (Prompt):** same. **Verified against the cited ArC 3.40.1
source** (see header): no staticness test in the producer arm.
**Fix:** delete the `hasModifier(..., "static")` skip in
`producerEvidenceOwners` (WIP already does); update K148b to exact
caller strings (`startsWith("quarkus:injection:demo.Outer148b$…")`) and
flip the StaticFactory148b expectation to ADMITS (its `@Inject` member
mints). The static INJECTION MEMBER mint check
(InjectionMemberScanning) is untouched.
**Probes:** K148b RED-first: with current main the static-arm asserts 0
— the RED cell asserts 1 and fails; post-fix green; `Plain148b` still 0;
instance arm still 1.

### R5 — thread 4980952557 first finding (Min, FrameworkBeanScanning:255): method-level @VetoedProducer
**Spec (Issue):** "Exclude a canonically vetoed method from producer
evidence. If the same owner declares another valid, non-vetoed producer,
keep its evidence." **Spec (Prompt):** "a method canonically annotated
with io.quarkus.arc.VetoedProducer does not promote its owner. Preserve
evidence when that owner declares another valid, non-vetoed producer."
**Verified against ArC 3.40.1** (VETOED_PRODUCER gates both producer
arms).
**Fix:** `ArcVetoScanning.isArcVetoedProducerMethod` (canonical FQN set
`io.quarkus.arc.VetoedProducer`, `canonicalAnnotationOccurrences` with
BODY scope on the masked method block) consulted in
`producerEvidenceOwners` before the isProducer add (WIP already does).
The per-method loop preserves sibling producers by construction.
**Probes:** RED cell: nested class whose ONLY producer is
`@Produces @io.quarkus.arc.VetoedProducer Widget m()` + `@Inject` member
→ no injection fact; same owner with a second clean producer → fact
mints; class-level `@Vetoed` shape-gate behavior unchanged (existing
cells); a `@Carrier(@VetoedProducer(...))` value occurrence does not
veto (mask).

### R6 — thread 4980952557 second finding (Min/Heavy-lift, FrameworkBeanScanning:253-255): constructor eligibility on the producer-only admission path
**Spec (Issue):** "Apply the constructor eligibility check to this
admission path. Preserve classes with an implicit or explicit no-arg
constructor, a single unannotated constructor in non-strict mode, or a
valid `@Inject` constructor." **Spec (Prompt):** "check constructor
eligibility before recording the owner." **Verified against ArC 3.40.1**
(NO_BEAN_CONSTRUCTOR skip precedes producer discovery; non-strict rule:
no no-arg ctor → need ≥1 `@Inject` ctor OR exactly 1 plain ctor).
**Fix:** new package-private helper (in FrameworkBeanScanning or a
PMD-forced sibling class, placement receipted) `arcConstructorEligible(
scanner, file, ownerType)`: resolve the owner type's declaration
(`typeDeclaration`/`typeHeader`), collect its constructor-shaped members
(method name equals the type's simple name, blank return type), and
apply the ArC rule: eligible iff (NO declared constructors — the
implicit no-arg — OR a declared NO-ARG constructor, which wins even
beside parameterized overloads; #357 round-5 correction, thread
4993905313: the former "no constructor-shaped member with parameters"
wording wrongly failed the no-arg+parameterized shape that the probes
below and the k345 NoArgPlusPlain345 cell pin as ADMITTED) OR (≥1
ctor carrying a canonical `@Inject`) OR (exactly 1 ctor,
unannotated). Consulted in
`producerEvidenceOwners` after the veto gate, before the add.
**Probes (RED cells):** two parameterized ctors, neither `@Inject` →
owner not admitted (its `@Inject` members do not mint); implicit no-arg
→ admitted; explicit no-arg → admitted; single parameterized unannotated
ctor → admitted; two ctors, one `@Inject` → admitted; a no-arg-present
class with a second parameterized ctor → admitted (no-arg wins).

### R7 — thread 4980952571 (Min, MintArbitration:78): non-ASCII identifiers invisible to both import vetoes; 65-dot compact
**Spec (Issue):** "Use Java identifier tokenization for both checks.
Preserve the distinction between single imports and `.*` imports. If a
potentially relevant import exceeds a parser limit, do not treat it as
proof that the marker is unshadowed." Also: "The static pattern also
spends one repetition per compact dot, so an otherwise valid 65-dot
import is missed."
**Spec (Prompt):** "tokenize Java identifiers so imports containing
Unicode identifiers such as café are recognized, and ensure compact dots
do not consume identifier-segment limits. Preserve the distinction
between single imports and .* imports; if a potentially relevant import
exceeds a parser limit, do not treat it as proof that the marker is
unshadowed."

**Fix (three parts):**
(a) Widen the identifier classes in ALL import patterns to JLS 3.8
shapes: start `[\p{L}_$\p{Sc}]`, part
`[\p{L}\p{N}_$\p{Sc}\p{M}\p{javaIdentifierIgnorable}]` (a conservative
superset of `Character.isJavaIdentifierStart/Part`; `\p{No}`
over-inclusion is capture-width only and normalizeAnnotationText keeps
substantive chars). Sites (sibling sweep, same shape everywhere):
`SINGLE_STATIC_IMPORT` (MintArbitration), `extractImportedNames`
(TextLayer06), `extractOnDemandImportPackages` (TextLayer06),
`CDI_PRODUCER_IMPORT` (TextLayer05), `hasOnDemandImport`'s
CACHEABLE_PACKAGE gate (receipt: the exact-scan fallback already covers
non-ASCII/`$` packages — widen CACHEABLE_PACKAGE to the same class so
the cache hits, behavior identical). The k198/k204 ignorable cells and
the `Produces\u0301` decline stay green (U+0301 is `\p{M}`, captured,
NOT ignorable → normalize keeps it → a DIFFERENT name).
(b) Add `.` to SINGLE_STATIC_IMPORT's segment classes (compact dots ride
one repetition; `extractImportedNames`/on-demand/CDI already carry `.`).
`import static x.Inject.*;` still fails `\s*;` at `*` (the `*` stays out
of the class — the vacuity receipt, k202/k202b).
(c) Fail-closed dropout guard: new package-private helper
`ImportParseSafety.droppedImportMentions(SourceFile file, String
simpleName)`: true when a line of the literal-masked source that
(i) begins `import` (with optional `static`), (ii) ends `;`, (iii)
normalizes to a body containing `.`+simpleName, is ABSENT from the union
of the parser's captures (`extractImportedNames` + single-static
captures + on-demand packages) — i.e. dropped solely by the {0,64}
bound (>64 spaced dots) or a still-out-of-class char. Consulted as an
extra veto conjunct in `MintArbitration.arbitratedSimpleInjectAdmit`
(after conjunct (e)) and — sibling sweep — in
`TextLayer12.cdiProducerAnnotation`'s wildcard fallback (the producer
path's identical "no explicit import" proof). Both consults DECLINE
(never admit) on a dropout: an unparsable import is never proof the
marker is unshadowed.

**Probes (RED cells + run):** `import café.Inject;` + `import
jakarta.inject.*;` + simple `@Inject` on an Arc bean → declines (false
DEFITE killed); `import static café.Outer.Inject;` same → declines;
65-dot compact `import static a.b.(…65 segments…).Inject;` → recognized
and vetoes; a 200-spaced-dot import mentioning `.Inject` → dropout
guard declines; on-demand distinction preserved: `import café.*;` alone
never mints and never vetoes; K222/K204/K225 arbiter cells stay green;
the R1 timing probes re-run on the widened classes (rejected-shape
timing: the backtracking fires on the FAILING match).

### R8 — thread 4980952582 (Min, MintArbitration:167): samePackageTypeCandidates $ and subpackage defects
**Spec (Issue):** "Require the declaring package to equal
`sourceFile.packageName()`. Determine nesting from the declaration, not
from `$` in the qualified name. Keep a top-level namesake in the same
package as a veto. Exclude a nested namesake, because it is not in scope
for the bean." **Spec (Prompt):** same.
**Fix:** rewrite `SourceMetadataScannerTextLayer17.samePackageTypeCandidates`
to carry (file, type) pairs: a candidate is veto-eligible iff
`candidateFile.packageName().equals(sourceFile.packageName())` (exact;
unnamed-package equality preserved) AND the declaration is TOP-LEVEL —
`typeContaining(candidateFile, type.start())` equals the declaration's
own package-qualified name (blank package: simple name) — AND
`simpleName(...)` of that qualified name equals the requested name.
Nesting from declaration position, never from `$` in the name.
**Probes (RED cells):** bean `p$tools.Bean` + top-level `p$tools.Inject`
+ wildcard → declines (veto fires); bean `p.Bean` + `p.tools.Inject` +
wildcard → ADMITS (subpackage is not in scope through on-demand);
nested `p.Outer$Inject` namesake → ADMITS (not in scope); unnamed-package
top-level namesake → declines (existing k-cell parity).

### R9 — thread 4980952594 (Min, MintArbitration:229): inherited types in single-static imports
**Spec (Issue):** "Resolve importable inherited types before treating a
resolved holder as non-shadowing. Keep an accessible field-only import
non-shadowing." **Spec (Prompt):** "check inherited member types in
superclasses and superinterfaces before treating a resolved holder as
non-shadowing."
**Fix:** in `holderMemberTypeCanBind`, after the own-declaration loop,
also consult `InheritedMemberNames.inheritedMemberTypeNames(scanner,
holderFile, holder, true)` (holderFile = the scanned file whose
`typeName()` equals the holder) and return true when it contains the
simple name — the #301 D5 machinery (single-level superclass chain;
multi-level is the documented house residual, receipted in AGENTS.md).
An accessible FIELD-only import (holder resolves, no type member own or
inherited) still does not veto.
**Probes (RED cells):** `Holder extends Parent`, Parent declares public
`@interface Inject`, bean has `import static x.Holder.Inject;` +
`jakarta.inject.*` + simple `@Inject` → declines; field-only control
(`public static int Inject` field, no type anywhere) → still admits;
unresolved holder → still vetoes (the receipted decline-direction
residual).

### R10 — thread 4980952609 (Min, MintArbitration:250): accessibility/static membership of the matching member type
**Spec (Issue):** "Check accessibility and static membership from the
importing compilation unit. An accessible member annotation must still
veto." **Spec (Prompt):** "resolve whether the static import can access
that type ... including its accessibility and static membership. Do not
veto a valid field import when the matching member annotation is
inaccessible; continue to veto when the member annotation is
accessible."
**Fix:** in `holderMemberTypeCanBind`, the matched member type must be
importable from the REQUESTING file: its declaration header
(`typeHeader`-style slice of the holder file) must carry `public`, or
the holder's package must equal the requesting file's package
(package-private); AND `static` (explicitly, or implicitly by being a
member of an interface — kind `interface`/`@interface`). A private
member annotation never satisfies can-bind → falls through to the
field-form arm (no veto).
**Probes (RED cells):** holder with `public static int Inject` field +
`private @interface Inject`, bean `import static x.Holder.Inject;` +
wildcard → ADMITS (the field import binds; the private type is
inaccessible); same shape with `public static @interface Inject` →
veto; package-private same-package member annotation → veto;
package-private cross-package → no veto.

### R11 — thread 4980952616 (Min, TextLayer05:45): wildcard producer fallback ignores the single-static Produces shadow
**Spec (Issue):** "Use the existing single-static type check for the
wildcard fallback. Do not reject a resolved static field named
`Produces`, and keep fully qualified `@jakarta.enterprise.inject.Produces`
independent of the simple-name check." **Spec (Prompt):** same.
**Fix:** `TextLayer12.cdiProducerAnnotation`'s wildcard arm adds
`&& !(scanner != null && MintArbitration.staticImportShadowsSimpleName(
scanner, file, "Produces"))` (WIP already does; R9/R10's upgrades to
that helper apply here automatically — the sibling consumer). A resolved
static FIELD named Produces does not veto (field-form arm); the fully
qualified spelling is decided by the canonical-contains arm before this
conjunct.
**Probes (RED cells):** `import jakarta.enterprise.inject.*;` +
`import static other.Holder.Produces;` (Holder declares public member
`@interface Produces`) + simple `@Produces` method → no producer
candidate/evidence; a resolved static `Produces` field control → still
admits; qualified `@jakarta.enterprise.inject.Produces` control → still
admits; K218/K201 cells stay green.

### R12 — thread 4980952678 (Min, FactsTest:18454): K158 asserts the owner set directly — SANCTIONED TEST EDIT
**Spec (Issue):** "Assert the owner set directly: require
`demo.Outer158$Factory158` and reject any owner contributed by the
anonymous declaration. Keep the existing instance-field and
static-field assertions. Use a valid anonymous allocation, such as
`new Object() { ... }`." **Spec (Prompt):** same.
**Fix:** K158's anonymous arm becomes `java.util.function.Supplier<Widget158>
anon() { return new Object() { @Produces Widget158 anonMake() {...} }; }`
— wait: `new Object()` cannot be assigned to `Supplier` without
implementing get(); instead the anon allocation is a standalone
statement: `Object o = new Object() { @Produces Widget158 anonMake() {
return null; } };` inside a method — a VALID anonymous body (the current
`new Supplier<>(){}` shape does not compile: `get()` is unimplemented —
the javac-recovery dependency the bot named). Add a package-private test
seam assertion: the test calls
`FrameworkBeanScanning.producerEvidenceOwners(scanner, QUARKUS)`
(both are package-private in the same package; the test constructs the
scanner through the same helper the suite's scanner-level cells use —
locate the existing seam during implementation; if no seam exists, add a
package-private static test-visible builder on the scanner, receipted
as a behavior-neutral test seam). Assert the set EQUALS
`Set.of("demo.Outer158$Factory158")` — the anonymous declaration
contributes nothing (it has no nameable owner and never enters).
Receipt the sanctioned edit in the commit message (bot's own ask).
**Probes:** owner-set equals-assertion; instance-field mint stays;
static-field non-mint stays; anonMake contributes no fact (belt).

### R13 — thread 4980952689 (Min, FactsTest:18505): K197 foreign negative fixture competes with a CDI wildcard — SANCTIONED TEST EDIT
**Spec (Issue):** "Add a real `other.Produces` annotation and a
`jakarta.enterprise.inject.*` import to the fixture. Then losing the
foreign import changes the outcome from rejection to admission. Keep the
check at `beanCandidates` with a positive control so a later javac
abstention cannot hide a false admission." **Spec (Prompt):** same.
**Fix:** write `other/Produces.java` (a real `@interface Produces`) into
the K197 fixture root; add `import jakarta.enterprise.inject.*;` to
Lookalike197. Now: foreign `other.Produces\u200C` visible → explicitOther
→ `demo.Lookalike197#also` declines (assert 0, unchanged); if the
foreign import were dropped → wildcard admits (the assertion flips —
the fixture now PINS the parser's visibility). The check stays at
`candidateIds` (beanCandidates level) and Host197 stays as the positive
control.
**Probes:** Lookalike197#also = 0 with the real competing wildcard
present; a mutation probe (scratch): remove the foreign import line →
the cell's assertion would fail (pins-nothing defect killed); Host197
positive control green.

### R14 — thread 4980952702 (Min, FactsTest:18540): U+200C inside identifiers in K198/K204 — SANCTIONED TEST EDIT
**Spec (Issue):** "Use `Pro\u200Cduces` and `enter\u200Cprise` in K198,
and `import jakarta.inject\u200C.*;` in K204. For K198's
substantive-suffix control, use a declared `Produces\u0301` type instead
of `ProducesX`." **Spec (Prompt):** same ("place it within
`jakarta.inject` in K204").
**Fix:** K198 Host198: `import jakarta.enterprise.inject.Pro\u200Cduces;`
(ignorable INTERIOR of the final segment — valid Java; the
stripping-equality is a javac-probed fact, not a JLS 3.3 rule — #357
round-2 correction, fresh-eyes edge 5; PLAN-302's JLS 3.8 cite
corrected the same way in this PR; the landed k198/k204 CELL
javadocs' own JLS 3.3 cites ride their OWNING slices: k198 rides #352
(S1 owns the D5 parser cells), k204 rides #353 (S2a's cell list
names it));
Mid198: `import jakarta.enter\u200Cprise.inject.Produces;`; NegControl198
control: declare `other/Produces\u0301.java` (real annotation type) and
`import other.Produces\u0301;` — with R7's `\p{M}` widening the line is
CAPTURED, normalized with U+0301 intact → a DIFFERENT type → no veto →
still admits through the wildcard (the substantive-suffix decline
exercised at the Unicode boundary instead of via a letter suffix).
K204 Host204: `import jakarta.inject\u200C.*;` (U+200C before the `.`
— stripped by the javac-probed ignorable normalization — the on-demand
body normalizes to `jakarta.inject.*`; the "JLS 3.3" attribution above
is corrected by the #357 round-2 fold: the equality is probed, not a
chapter rule). Update the stale prose in the K198/K204 javadocs
(the `\u200C`-after-`.` and `-after-*` shapes they describe are gone;
the `@Injec` truncated-name control and the #300 receipted residual
prose stay accurate — re-audit).
**Probes:** Host198/Mid198/NegControl198/K204 cells green post-fix with
the new spellings; K201's spaced-wildcard cell untouched.

---

## Stale-prose audit (every comment/javadoc the change makes false)

1. `FrameworkBeanScanning.producerEvidenceOwners` javadoc: "INSTANCE
   producers only (the receipt's findBeans arm — a STATIC producer never
   registers the class)" — FALSE after R4; rewrite with the ArC 3.40.1
   receipt (no staticness test) and the R5/R6 gates.
2. K148b section header in the test (lines ~18226-18233): "INSTANCE
   producer-only" — rewrite.
3. K148b cell javadoc: "a STATIC producer never enters the evidence set
   (producers are instance members; the ArC receipt's findBeans arm)" —
   rewrite to the static-admits expectation.
4. K158 javadoc "an ANONYMOUS producer never enters the evidence set"
   — still TRUE (the K112 gates stay), keep but re-anchor to the
   owner-set assertion.
5. `TextLayer16.hasCanonicalResourceAnnotation` javadoc: "Residual: a
   WILDCARD-bound simple spelling ... also declines" — FALSE after R2
   (the mint-site decision covers it); rewrite to name the mint-site
   binding decision.
6. `TextLayer19.injectionQualifiers` comment block (lines 157-166) —
   same rewrite for the javac twin's comment if it repeats the residual
   claim.
7. MintArbitration class javadoc + `staticImportShadowsSimpleName`
   javadoc: the "(e) a resolved holder declaring NO type member ...
   FIELD form" receipt — extend with the inherited-type (R9) and
   accessibility (R10) arms; the "top-level, first-position-biased"
   holder-resolution prose stays.
8. K198/K204 javadocs (R14) and the `#302 D5` comments on the TextLayer
   patterns (R1/R7 touch their behavior: mention the widened identifier
   classes and the dropout guard).
9. `SourceMetadataScannerTextLayer05.importsCdiProducer` comment block —
   references the tolerance receipts; append the R7 widening receipt.

## TDD sequencing (commit plan)

- `PLAN_340_CR1` — this document.
- `RED_340_1` — R2, R3, R4, R5, R11 cells (producer/mint behavior).
- `RED_340_2` — R6 cells (constructor eligibility).
- `RED_340_3` — R7, R8, R9, R10 cells (arbiter/veto behavior).
- `RED_340_4` — R12/R13/R14 sanctioned test edits (they are RED where
  they encode new expectations: R12 owner-set + valid anon allocation,
  R13 competing wildcard + real other.Produces, R14 new spellings +
  Produces\u0301 control — the R14 spellings pass on the CURRENT tree
  only partially; the cells' new normalization expectations are
  verified against pre-fix behavior and the deltas documented).
- `GREEN_340_1` — R1 (regex possessive; probe receipts in the message;
  no RED possible for a hang).
- `GREEN_340_2` — R2 wiring (+ TextLayer16 javadoc rewrite).
- `GREEN_340_3` — R3 + R11 (TextLayer12 mask + single-static consult).
- `GREEN_340_4` — R4 + R5 + R6 (FrameworkBeanScanning + ArcVetoScanning
  + K148b flip).
- `GREEN_340_5` — R7 + R8 + R9 + R10 (import classes, dropout guard,
  samePackage rewrite, holder upgrades).
- `REVIEW_340_CR1_1` — plan-review + impl-review + fresh-eyes folds.
- `EVIDENCE_340_CR1` — gates + probe receipts.

The uncommitted WIP found in the worktree (TextLayer05/06 possessive
restores, ArcVetoScanning helper, FrameworkBeanScanning consult, the
TextLayer12 mask+consult, K148b expectation edits) is STASHED before the
RED commits and re-applied as the corresponding GREEN commits (it is
subsumed by R1, R3, R4, R5, R11 — validated against this plan; the
K148b WIP assertion duplication is cleaned to the exact-name form).

## Coverage map (requirement | location | probe/evidence | observed result — FILLED, pre-push)

| # | requirement | code location | probe/evidence | observed result |
|---|---|---|---|---|
| R1a | TextLayer05 continuation possessive | TextLayer05 CDI_PRODUCER_IMPORT (dots in FIRST class only) | scratch timing probe: `" . "`x200 ±`;` | 0-1ms, linear (a733998d; pre-fix shape >150s at x130) |
| R1b | TextLayer06 on-demand continuation possessive | extractOnDemandImportPackages | same probe + `" . "`x2000 | 0ms / 0ms, linear (a733998d) |
| R1c | extractImportedNames sibling | TextLayer06 | receipt: already possessive + probe re-run | 0ms linear; 2000-dot compact receipt cell green (a733998d) |
| R1d | SINGLE_STATIC_IMPORT sibling | MintArbitration | receipt + probe re-run | 0ms linear (a733998d) |
| R1e | spaced import still matched to `;` | all four patterns | K201 cell + accept probes | K201 green; accepts 0ms with matches (a733998d) |
| R2a | wildcard @Resource field keeps default name | JavacFrameworkQualifierFamilies.injectionQualifiers + field mint | k344 (Spring, `jakarta.annotation.*`) | Resource:inventory on the field; green (008a044b) |
| R2b | wildcard @Resource setter keeps default name | method mint | k344 setter arm | Resource:inventory decapitalized; green (008a044b) |
| R2c | single-type import control unchanged | hasCanonicalResourceAnnotation untouched | k344 + WsQualifiedAnnotationNameTest | green; suite green (adapter-test exit 0) |
| R2d | Inject/Autowired admits gain no ResourceDefault | per-marker flag | k344 InjectOnly344 + positive mint control | green (008a044b) |
| R2e | explicit name + abstention preserved | `Resource:` guard untouched | k344 ExplicitName344 (Resource:explicit) | green (008a044b) |
| R3 | @Carrier(@Produces) not producer evidence | TextLayer12.cdiProducerAnnotation (masked search) | k341 candidateIds + facts | no candidate/fact; direct control admits (d8f59fe7) |
| R4a | static producer admits owner | producerEvidenceOwners (exclusion removed) | k148b exact names | Factory=1, StaticFactory=1, Plain=0 (9eb45827) |
| R4b | static INJECTION member still rejected | InjectionMemberScanning untouched | k158 static-field arm | 0 staticGadget facts |
| R5a | @VetoedProducer method grants no evidence | ArcVetoScanning.isArcVetoedProducerMethod | k343 | VetoedOnly=0 facts (9eb45827) |
| R5b | sibling clean producer preserves evidence | same loop | k343 VetoedPlusClean | 1 fact; green |
| R5c | value occurrence not a veto | masked block | k343 Carrier343 | 0 facts; green |
| R6a | two plain param ctors → no admission | ArcVetoScanning.arcConstructorEligible (PMD placement) | k345 + helper assertions | 0 facts; helper false (ce92846f) |
| R6b | no-arg / single plain / @Inject ctor → admission | same | k345 arms + helper | 1/1/1 facts; helper true (ce92846f) |
| R7a | `import café.Inject;` vetoes | widened classes, all four parsers | k346 | 0 facts SingleImport346 (d8f59fe7) |
| R7b | `import static café.Outer346.Inject;` vetoes | SINGLE_STATIC_IMPORT widening | k346 | 0 facts StaticImport346 (d8f59fe7) |
| R7c | 65-dot compact recognized | `.` in possessive FIRST class | k347 Dots347 | 0 facts (unresolved-holder veto); probe 0ms (a733998d) |
| R7d | over-limit spaced import → fail-closed decline | MintArbitration.unparsedImportMentions | k347 Spaced347 + clean-import control | 0 facts; Control347 admits 1 (d1bd4cca, a733998d) |
| R7e | `.*` distinction preserved | `*` stays out of single/static classes | k202/k202b/k222 cells | all green (adapter-test exit 0) |
| R7f | Produces\u0301 (substantive suffix) is a DIFFERENT type — the namesake veto declines to fire and the wildcard ADMITS | `\p{M}` captured, normalize keeps it | k198 NegControl (declared Produces\u0301) | admits through the wildcard — the different type never vetoes |
| R8a | `p$tools` top-level namesake vetoes | TextLayer17.samePackageTypeCandidates | k348 Bean348 | 0 facts (658cc0e0) |
| R8b | `p.tools.Inject` not vetoed | exact package equality | k348 Bean348b | 1 fact (658cc0e0) |
| R8c | nested namesake not vetoed | nesting-from-declaration | k348 Bean348c | 1 fact (658cc0e0) |
| R9 | inherited member type in static import vetoes | holderMemberTypeCanBind inherited consult | k349 Host349 | 0 facts; field-only Host349f admits 1 (d8f59fe7) |
| R10a | private member annotation does not veto | staticImportableMemberType | k350 Host350 | 1 fact (d8f59fe7) |
| R10b | public static member annotation vetoes | same | k350 Host350p | 0 facts (d8f59fe7) |
| R10c | package-private cross-package does not veto | same | k350 Host350n | 1 fact (d8f59fe7) |
| R11 | single-static Produces shadow declines wildcard producer | TextLayer12 wildcard-arm consult | k342 Factory342 | no candidate; field-import and qualified controls admit (d8f59fe7) |
| R12 | K158 owner set asserted directly | k158 + scannerFor seam | owner-set equals {demo.Outer158$Factory158}; valid `new Object(){...}` allocation | green (87d5eb87 test edit; suite green) |
| R13 | K197 fixture competes with wildcard | k197 cell | real `other.Produces` + `jakarta.enterprise.inject.*`; Lookalike=0, Host=1 | green (87d5eb87 test edit) |
| R14a | K198 U+200C inside identifiers | k198 cell (Pro\u200Cduces, enter\u200Cprise) | both hosts classify canonical | green |
| R14b | K198 control Produces\u0301 | k198 NegControl | control admits through the wildcard | green |
| R14c | K204 `jakarta.inject\u200C.*` | k204 cell | admit-control green; @Injec control declines | green |
| G1 | make adapter-test zero failures | gate | exit code | 0 (two consecutive full runs; one transient fork SIGKILL re-run clean) |
| G2 | make java-lint zero findings | gate | exit code | 0 (PMD new findings 0; 2 baseline findings resolved by the REFACTOR placement) |
| G3 | make adapter-coverage floor met | gate | exit code | 0 ("All coverage checks have been met") |

## REVIEW_340_CR1_2 — the R1 probe contradiction and its resolution

**The probe contradicted the plan's predicted outcome (escalation-class
fact, resolved in-plan and flagged for the owner):** the plan's R1
predicted the bot's possessive restore (`]+` → `]++`) cures the
~2^d failing-match blowup. The probe (scratch, temp dir, watchdog at
10s) showed it does NOT: with `.` riding in the segment classes beside
the inter-segment alternation, the FAILING shape (`import a` +
`" . "`×N + `;`) saturates the {0,64} bound and explodes — d=130
exceeded 150s — in the WIP `]++` shape AND in the PRE-EXISTING
`]*+` extractImportedNames (the hang is pre-existing on this input
class, not a PR regression; REVIEW_300_01's linear receipt only covered
COMPACT `.a`×2000, which stays linear in both shapes).

**Resolution (the bot's own second sentence sanctions it):** `.` rides
ONLY in the FIRST (possessive) class of each pattern — a compact body
still parses whole (the REVIEW_300_01 2000-dot on-demand receipt cell
stays green; a 65-dot compact single-static import is RECOGNIZED and
vetoes through the unresolved-holder arm) — and the REPETITION tails
are dot-free: every spaced dot is then consumed by exactly ONE
alternation branch, and the failing match is LINEAR (probe: 0-1ms at
`" . "`×200, `" . "`×2000, and `.a`×2000, all four matchers, with and
without `;`). A >64-SPACED-dot import line is dropped by the parser —
the R7 fail-closed dropout guard (`unparsedImportMentions`) declines a
relevant dropped line instead of treating it as proof of no shadow
(the thread's own second sentence). k347 pins both arms (65-compact
recognized; 200-spaced fail-closed) plus a clean-import admit control;
k201/k202/k222 and the WsQualifiedAnnotationNameTest receipts pin the
accepted spaced/compact/wildcard spellings stay green.

## Adversarial plan-review record (REVIEW_340_CR1_1)

**Deviation (surfaced to the owner):** the harness refuses nested
subagent dispatch ("Subagent depth limit reached (1)") — this session is
itself a subagent. The skill's adversarial-plan-review, implementation-
review, and fresh-eyes SUBAGENT steps are impossible here; they were
performed as rigorous self-review passes with fresh fact-checks against
the code, and the owner should re-run them from the parent session (or
waive) before the bot's next round.

Self-review findings (all folded):
1. **R8 sibling missed by the first draft** (MAJOR): `samePackageTypeCandidates`
   has a SECOND consumer — `SourceMetadataScannerTextLayer20.
   declaredOwnerCandidates` → `TextLayer21.resolveOwnerType` (the
   anonymous/owner-naming resolution). The R8 rewrite (exact package
   equality, nesting-from-declaration) applies to BOTH consumers; for
   resolveOwnerType the new semantics are strictly more correct (a
   simple spelling resolves only to a same-package top-level type), but
   the change is receipted here and the owner-resolution cells are
   gate-watched.
2. R12 feasibility CONFIRMED: the test suite constructs
   `new SourceMetadataScanner(context)` directly (lines 1832, 17971,
   11968) — the scanner seam exists; no production seam change needed.
3. R2 feasibility CONFIRMED: `AnnotationSurfaceRow` is a record exposing
   `simpleName()`.
4. R6 shape CONFIRMED: constructors surface through `methods(file)` with
   `name == file.simpleTypeName()` (the K119 method-mint exemption is
   the precedent); the blank-returnType assumption is probed by the
   first RED cell run before the GREEN lands.
5. R7 risk checked: `\p{M}` in the part class makes
   `import other.Produces\u0301;` CAPTURED and normalized to a
   substantive (different) name — this is what R14's control needs; the
   K222/K204/K225/K201 accept-paths are unaffected (their characters
   are in the widened classes).
6. Verdict: the map holds a row for every discrete requirement in both
   fields of all 13 threads (14 requirements); implementable as written.

## Residuals (documented, not fixed this round)

- Multi-level inheritance chains beyond the single-level #301 machinery
  (R9 rides the existing house residual, AGENTS.md-linked).
- Holder resolution stays top-level/first-position-biased (the receipted
  bias; R9/R10 do not change it).
- The dropout guard declines on ANY unparsable-but-`;`-terminated import
  mentioning the marker — a decline-direction over-approximation,
  enumerated: arbiter admit + producer wildcard fallback only.
- `@Inject\u200C` truncated-annotation-identifier production remains
  #300's receipted residual (prose updated only where stale).

---

# CR round 2 — threads 4981606934, 4981606948, 4981606956 (2026-12-18)

## Reconciliation receipt (task order 1): the #337 merge vs this branch

**Mechanics:** local (11 commits, round-1 fix set + REFACTOR_340_CR1_4)
REBASED onto `origin/243-c-fresh-build` (c2629ed3 = merge of main
bringing a0663e41/#337). Rebase chosen over merge: linear reviewable
history, every commit message intact, and the repo squash-merges so the
branch shape is review-only anyway. The rebase was TEXTUALLY CLEAN
(#337 touches `WildcardBindingUniverse`/`WildcardBindingResolution`/
`AnnotationSurfaceWildcard`/`FrameworkRouteScanning`/
`EntrySurfaceCoverageLedger` + `WildcardSamePackageNamesakeTest` — no
file this branch's 11 commits touch).

**Semantic decision — PARALLEL, not subsuming or conflicting:** #337
implements JLS 6.4.1 same-package-source-namesake shadowing as
`WildcardBindingUniverse.samePackageAdjudication` (rung 3 of the
ENTRY-SURFACE wildcard-binding ladder: route/entry adjudication,
SHADOWED/UNPROVABLE outcomes); this branch's GREEN_340_4 implements the
same JLS rule as `SourceMetadataScannerTextLayer17
.samePackageTypeCandidates` (the MINT-ARBITRATION and owner-resolution
predicate). The two share NO code and NO decision lane; neither
subsumes the other. Composition rule for round 2: every round-2
same-package consult (R17 producer wildcard, R15 arm iv) rides THIS
branch's predicate (`samePackageTypeCandidates`) — one predicate per
lane, never a transcribed copy of #337's walk (the drift rule).
#337's CR-1 fresh-eyes receipt REGISTERED the declared-type-candidate
machinery's literal-$ one-sided conversion as pre-existing main
behavior on parent #264's residual register, naming
`qualifiedDeclaredTypeCandidates` (TextLayer00) as the remaining
sibling; GREEN_340_4 already fixed `samePackageTypeCandidates` on this
branch, and TextLayer00's site remains on #264's register (NOT fixed
here — outside this PR's charter, same ruling as #337's).

## R15 — thread 4981606934 (Min, FrameworkBeanScanning:253):
qualified `@jakarta.enterprise.inject.Produces` vs a member type named
`jakarta`

**Spec (Issue, verbatim):** "A member type named `jakarta` can make a
qualified `@Produces` non-CDI, and the new owner evidence still promotes
its class. [...] `cdiProducerAnnotation` returns true for
`@jakarta.enterprise.inject.Produces` because it compares only the
spelling. [...] Expected — The producer predicate rejects the
member-bound spelling, so `Factory` gets no owner evidence. [...] A
qualified spelling whose root names a member type in scope should not
count as producer evidence. A simple-name `Produces` shadow must not
disable the qualified spelling. Keep that behavior."
**Spec (Prompt, verbatim):** "Update the shared `cdiProducerAnnotation`
predicate used by `isProducer` so qualified
`@jakarta.enterprise.inject.Produces` counts as producer evidence only
when its root `jakarta` resolves to the package, not a member type in
scope. Preserve acceptance of the qualified spelling when a simple-name
`Produces` is shadowed."

**Fix:** new static helper `SourceMetadataScannerTextLayer12
.qualifiedCanonicalRootShadows(scanner, file, ownerTypeName,
headerScoped, qualifiedName)` — TRUE when the qualified spelling's
ROOT (the segment before the first `.`; `indexOf('.') <= 0` → false,
the simple-name guards own unqualified spellings) resolves to a TYPE in
scope at the occurrence, JLS 6.5.2/6.5.5.1:
- (i) same-CU TOP-LEVEL type named root — the `topLevelProduces` filter
  shape (not local, not anonymous-contained, no enclosing declaration),
  extracted to a shared `cuTopLevelTypeNamed(file, name)` helper and
  reused by the existing `topLevelProduces` arm (behavior-identical);
  top-level scope spans the whole CU, header included;
- (ii) enclosing-chain MEMBER type named root —
  `memberTypeShadowsImportFor[Header]` per the headerScoped flag
  (ownerTypeName null → inert, the recorded wrapper residual);
- (iii) INHERITED member type named root — `InheritedMemberNames
  .inheritedMemberTypeNames(scanner, file, ownerTypeName, !headerScoped)`
  (BODY→IncludingSelf per the existing precedent; scanner null → inert);
- (iv) same-package TOP-LEVEL type in another scanned CU —
  `scanner.samePackageTypeCandidates(root, file)` non-empty (the
  GREEN_340_4 exact-package/declaration-nesting predicate; scanner
  null → inert).
Wired into (a) `cdiProducerAnnotation`'s `CDI_PRODUCER_ANNOTATIONS
.contains` arm (headerScoped=false — method block), and (b)
`canonicalAnnotationOccurrences`' `canonical.contains` arm
(TextLayer12:91, headerScoped from the existing parameter).

**Sibling sweep (every site accepting a qualified canonical by
spelling — grep family `canonical.contains` /
`canonicalSet(row).contains` / `CDI_PRODUCER_ANNOTATIONS.contains` /
`SPRING_BEAN_ANNOTATION_TYPES` value contains / FQN `equals`):**
- `canonicalAnnotationOccurrences:91` — FIXED (the registry lane:
  `AnnotationSurfaceRegistry.surfaceDeclared` for every row — Inject,
  Autowired, Resource, Path, verbs, Consumes/Produces media, Profile,
  conditions; `ArcVetoScanning`'s two consults (its :89 contains reads
  the FILTERED list, fixed by construction); the Spring stereotype
  seam via the null-owner wrapper; `canonicalAnnotation`/
  `canonicalSpringAnnotationOccurrences`). One site, all consumers.
- `AnnotationSurfaceWildcard.ladderTrustedArguments:111-114` and
  `trustedOccurrences:208-211` — FIXED (the VALUE-arm collectors: a
  root-shadowed qualified spelling must not contribute route/profile/
  condition VALUES; both have scanner/file/owner in hand — the same
  helper with `row.scope() == CLASS_HEADER` as headerScoped).
- `TextLayer16.canonicalQualifiedAnnotationName` (qualifier tier 2),
  `JavacFrameworkQualifierTable.occurrenceCanonicalFqn:85`, and
  `TextLayer16.canonicalResourceOccurrence:325` — RESIDUAL FAMILY,
  receipted as one lane: the qualifier/table classification surface
  (family rendering and Resource default-name enrichment — never a
  producer/bean/owner DEFINITE; the manifestation requires the same
  contrived member-named-`jakarta` shape on an injection member's
  annotation block, and a bean whose owner evidence was correctly
  declined never reaches the producer arm's enrichment).
  `ArcVetoScanning.isCanonicalVetoedName`'s only caller is the tier-2
  site — covered by this receipt. Registering on the round-2 residual
  list; plumbing scanner/owner through the static qualifier stacks is
  out of round scope.
- Single-type import of a type named `jakarta` (`import foo.jakarta;`)
  and on-demand-import root supply — RESIDUAL (contrived; needs the
  general import-parser consult per root; JLS 6.5.2 includes them, but
  the bot's own scope is "member type in scope" and the machinery cost
  is a separate lane).
- A LOCAL class named `jakarta` — excluded per the K90 discipline
  (locals never shadow at these class-level sites), same ruling as the
  existing member-shadow guard.
- `javax` root (`javax.enterprise.inject.Produces`), `io` root
  (`@io.quarkus.arc.VetoedProducer`), `org` root (Spring FQNs) —
  parametric in the helper (root extracted from the spelling); probed
  once each by the k-cells' machinery reuse, no per-root code.

**Stale prose:** `cdiProducerAnnotation` javadoc (the "shadow-proof"
claim on the qualified arm — now root-scoped); the
`canonicalAnnotationOccurrences` comment block (the "qualified-canonical
pre-gate above admits a qualified spelling before this test can blank
it" sentence — still true for the SIMPLE conjunct's guards, extended
with the root-shadow); `topLevelProduces` extraction moves the comment
with the code.

**Probes (cells, FrameworkEntrypointFactsTest):**
- k351 PRIMARY: the bot's own shape — nested
  `jakarta.enterprise.inject.Produces` member chain; Factory's
  `@jakarta.enterprise.inject.Produces` method + `@Inject` field → NO
  owner evidence, NO dependency_injection fact. RED.
- k351b control: same fixture with the member chain named `net` (or
  removed) → the qualified spelling ADMITS (proves the fixture admits
  absent the shadow — pins-nothing guard). PIN.
- k351c (the bot's keep-behavior cell): member type named `Produces` in
  scope + qualified `@jakarta.enterprise.inject.Produces` → STILL
  admits. PIN (K142/K81 family).
- k351d REGISTRY sibling: nested `jakarta` member + field
  `@jakarta.inject.Inject Widget w;` (qualified injection spelling,
  registry lane) → NOT minted; control without the jakarta member →
  minted. RED + PIN.
- k351e: same-CU TOP-LEVEL type named `jakarta` (root arm i) shadows
  the qualified producer spelling → no evidence. RED.
- k351f: same-package OTHER-CU top-level `jakarta` (root arm iv;
  `demo/jakarta.java`) shadows → no evidence. RED.
- k351g: INHERITED member named `jakarta` (root arm iii; superclass
  declaring `public static class jakarta`) shadows → no evidence. RED.
- javax-root probe: the k351 fixture's producer spelled
  `@javax.enterprise.inject.Produces` with a nested `javax` member →
  no evidence (parametric machinery, one cell). RED.

## R16 — thread 4981606948 (Min, InjectionMemberScanning:188): wildcard
admission mints a nested constructor

**Spec (Issue, verbatim):** "Wildcard admission can mint a nested
constructor as a method injection point. The method loop skips a
candidate only when its name equals the outer file's simple type name
(InjectionMemberScanning.java:187). A nested constructor is not excluded
by that check. [...] Decline the wildcard branch when the matched method
name equals the simple name of its innermost owner. Keep registry
admission unchanged."
**Spec (Prompt, verbatim):** "Update the wildcard-admission branch in
InjectionMemberScanning to reject a matched method when its name equals
the simple name of its innermost owner, preventing nested constructors
from being minted as method injection points. Keep registry-based
admission unchanged."

**Fix:** third disjunct in `methodInjectionPoints`' skip guard:
`(!declared && method.name().equals(owner.substring(Math.max(
owner.lastIndexOf('$'), owner.lastIndexOf('.')) + 1)))` — the
innermost-owner simple-name cut, the same expression
`ArcVetoScanning.arcConstructorEligible` uses (the K119 identification
rule). Registry-path admission (declared) untouched.

**Sibling sweep:** the FIELD mint site has no constructor shape (a
field is never named by its owner — fact-cited NA); the CONSTRUCTOR
mint stays registry-only (the K119 ruling, load-bearing in the e2e
expectation — NA by ruling); parameter-level consults name parameters,
not members — NA. The flagged site is the only wildcard-admit loop that
can see a constructor-shaped `MethodInfo`.

**Stale prose:** the `#302 D1` comment at the method-loop skip guard
("the K119 constructor exemption does NOT extend here") gains the
round-2 sentence (the wildcard branch now declines constructor shapes;
registry admission unchanged).

**Probes:**
- k352 PRIMARY: wildcard `jakarta.inject.*` only; nested
  `@Inject public Inner(Store v)` constructor-shaped declaration
  (modifier-preceded shape per the bot) → NOT minted as a method
  injection point. RED.
- k352b control: the same nested class's `@Inject void setX(Store v)`
  → minted (the wildcard arbiter still serves genuine methods). PIN.
- k352c control: explicit `import jakarta.inject.Inject;` + the
  constructor → the REGISTRY-PATH METHOD-SHAPED fact
  `Inner352c#Inner352c` (injectionKind=method — the R26e probe found
  NO nested `<init>` fact; the control pins the registry-path
  method-shaped mint, not a constructor mint; the #344 escalation
  carries the nested-constructor mint). PIN.
- Boundary: owner without `$`/`.` in the simple cut (top-level owner)
  — covered by k352c's shape; no-arg constructor `@Inject public
  Inner()` — parameters empty → the mint requires non-empty
  parameters, no mint either way (fact-cited NA row).

## R17 — thread 4981606956 (Min, TextLayer12:376): same-package other-CU
namesake shadows the CDI wildcard

**Spec (Issue, verbatim):** "Check other compilation units in the same
package before accepting a CDI wildcard. With
`import jakart\u200Ca.enterprise.inject.*;` and a separate, selected
`demo/Produces.java`, simple `@Produces` in package `demo` binds to
`demo.Produces`. The old parser missed this wildcard. The new parser
recognizes it, but the wildcard shadow check stops at the current file.
As a result, a non-CDI method can now form a producer candidate and
supply owner evidence. [...] Check same-package declarations on the
wildcard-only path. Keep `import jakarta.enterprise.inject.Produces;`
authoritative over a namesake in another file, and keep the wildcard
positive when there is no namesake."
**Spec (Prompt, verbatim):** "Extend the CDI wildcard shadow check in
SourceMetadataScannerTextLayer12 to inspect declarations in other
selected compilation units in the same package when wildcardCdiImporter
is the only import path. Treat a same-package Produces declaration as
shadowing the wildcard, while keeping an explicit
jakarta.enterprise.inject.Produces import authoritative and accepting
the wildcard when no same-package namesake exists."

**Fix:** `TextLayer05` exposes `explicitCdiProducerImport(file)` (the
ONE parser's `explicitCdi` flag — never a second tolerance);
`cdiProducerAnnotation`'s `shadowed` disjunction gains the conjunct
`(wildcardCdiImporter && !explicitCdiProducerImport(file) && scanner
!= null && !scanner.samePackageTypeCandidates("Produces", file)
.isEmpty())` — JLS 6.4.1: a same-package top-level type in another CU
beats the on-demand import (wildcard path shadowed) but LOSES to the
single-type import (explicit stays authoritative — hence the
`!explicit` gate). The existing same-CU `topLevelProduces` arm is
untouched (same-CU top-level beats the single-type import too — a
different JLS cell, unchanged).

**Sibling sweep:** the INJECTION-marker wildcard path ALREADY consults
same-package other-CU namesakes — `MintArbitration
.arbitratedSimpleInjectAdmit` conjunct (d) (fact-cited: MintArbitration
:182-187, added in #302 D1 — moved by the #340 CR4 extraction to
`wildcardSimpleNameAdmitted` :229-235 @ 1cfc22a3, the current cite) — the producer wildcard path was the
UNSYMMETRIC sibling; this fix restores symmetry through the same
predicate (`samePackageTypeCandidates`), never a copy. `wildcardCdiImporter`
has exactly one consumer (TextLayer12:347 — grep-verified at round 2;
#357 round-2 note: the consumer sits at :408-409 on the reference
tree @ 1cfc22a3 after the CR4-extraction shifts). The
entry-surface wildcard lane is #337's `samePackageAdjudication`
(parallel lane, receipted above). Compact-unit namesakes are missed
vacuously (the k225 receipt, shared residual).

**Stale prose:** `cdiProducerAnnotation` javadoc's on-demand sentence
("shadowed CU-WIDE by any same-CU TOP-LEVEL type named Produces")
gains the cross-file arm; the wildcard-arm comment block names the
explicit-authoritative gate.

**Probes:**
- k353 PRIMARY (the bot's own example): package demo; Host imports
  `jakart\u200Ca.enterprise.inject.*;` (the tolerant-parse wildcard
  spelling — the old-parser-miss/new-parser-hit delta the bot names);
  a separate `demo/Produces.java` top-level `@interface Produces`;
  Host's `@Produces Widget make()` + `@Inject Dep dep` → NO owner
  evidence, no dependency_injection fact. RED.
- k353b: plain `import jakarta.enterprise.inject.*;` + the namesake →
  no evidence (the un-spaced twin; the mechanism is the normalized
  parse, not the \u200C). RED.
- k353c PIN: wildcard, NO namesake → admits (the K143/K222 positive
  stays; the k225-style vacuous-miss control).
- k353d PIN (the bot's authoritative cell): explicit
  `import jakarta.enterprise.inject.Produces;` + the cross-file
  namesake → ADMITS (single-type import beats the same-package type).

## Round-2 coverage map (rows R15-R17, appended to the round-1 map; results filled before push)

| # | requirement | code location | probe/evidence | observed result |
|---|---|---|---|---|
| R15a | root member shadow declines qualified producer | TextLayer12.qualifiedCanonicalRootShadows + cdiProducerAnnotation contains arm | k351 RED→GREEN | GREEN: Factory351#dep 0 post-fix; 17/17 k34*/k35* run green on the f6858711 tree |
| R15b | fixture admits absent the shadow | same | k351b PIN | GREEN: Factory351b#dep 1 pre- and post-fix (own-root isolation — a top-level jakarta anywhere in demo binds every demo CU's root, the entanglement receipted in the cell) |
| R15c | simple Produces shadow does not disable qualified | canonical arm untouched by root guard | k351c PIN | GREEN: Factory351c#dep 1 post-fix (the bot's keep-behavior cell) |
| R15d | registry lane: qualified @jakarta.inject.Inject declines under jakarta member | canonicalAnnotationOccurrences:91 | k351d RED→GREEN | GREEN: Shadowed351d mint gone (was ABSTAINED-1), Elsewhere351d control EMITTED |
| R15e | same-CU top-level root shadow | arm (i) | k351e RED→GREEN (own root) | GREEN: Factory351e#dep 0 post-fix (minted pre-fix) |
| R15f | same-package other-CU root shadow | arm (iv) | k351f RED→GREEN (own root) | GREEN: Factory351f#dep 0 post-fix (minted pre-fix) + helper assertFalse |
| R15g | inherited member root shadow | arm (iii) | k351g RED→GREEN | GREEN: Factory351g#dep 0 post-fix + helper assertFalse |
| R15h | javax root parametric | same helper | k351h RED→GREEN | GREEN: Factory351h#dep 0 post-fix + helper assertFalse |
| R15j | value-arm collectors root-shadowed | AnnotationSurfaceWildcard:111/:208 + helper | the collectors share the helper; k351-family run | GREEN on the shared-helper wiring (both collectors' canonicalSet.contains arms carry the guard) |
| R15i | unqualified spelling → helper false | `indexOf('.')<=0` guard | scratch cut probe (deleted): "Produces"→false, ".x"→false, "j.x"→true (member arm), nullOwner/nullScanner→false | observed run 2026-12-18, all as designed |
| R16a | wildcard nested-constructor shape not minted | InjectionMemberScanning.methodInjectionPoints skip guard | k352 RED→GREEN | GREEN: Inner352#Inner352 0 (was 1, carrying injection_wildcard_ambiguous — the bot's exact mechanism) |
| R16b | genuine nested method still minted | arbiter unchanged for methods | k352b PIN | GREEN: Inner352#setValue 1 pre- and post-fix |
| R16c | registry-path METHOD-SHAPED mint unchanged (no nested <init> fact exists — the R26e probe; #344 carries the constructor mint) | declared path untouched | k352c PIN | GREEN: Inner352c#Inner352c ≥1 pre- and post-fix (injectionKind=method) |
| R17a | \u200C wildcard + cross-file namesake → no evidence | TextLayer05.explicitCdiProducerImport + cdiProducerAnnotation shadow conjunct | k353u helper-level RED→GREEN | GREEN: wildcardCdiImporter PIN true; cdiProducerAnnotation false post-fix (was true) |
| R17b | plain wildcard + namesake → no evidence | same | k353 RED→GREEN | GREEN: Host353b#dep 0 post-fix (minted pre-fix) |
| R17c | wildcard, no namesake → admits | existing arms untouched | k353c PIN | GREEN pre- and post-fix: Host353c#dep 1 |
| R17d | explicit import authoritative over namesake | `!explicit` gate | k353d PIN | GREEN: Host353d#dep 1 pre- and post-fix |
| G4 | make adapter-test zero failures (round-2 tree) | gate | exit code 0 | PASS: BUILD SUCCESS, zero failures across the default/large-archive/sootup lanes, run under the pinned Temurin 17.0.21.1 (the local default JDK 27 flips one PRE-EXISTING conditional arm of WildcardBinaryUniverseTest.canonicalBinaryIdentityIsNotAShadow — the T-3 recorded harness limitation the test's own comment names; green on origin under JDK 27 identically; not a regression, receipted in REVIEW_340_CR2_2) |
| G5 | make java-lint zero findings (round-2 tree) | gate | exit code 0 | PASS: java lint gate PASS, PMD new findings 0, CPD 0 — after the REFACTOR_340_CR2_1 PMD-forced placements (wildcardAdmitsConstructorShape extraction; QualifiedCanonicalResolution class holding the root-shadow machinery; WMC 71→under-threshold) |
| G6 | make adapter-coverage floor met (round-2 tree) | gate | exit code 0 | PASS: "All coverage checks have been met"; the JDK-17 suite zero-failure, the java25 phase ran 14 cells (7+7, failures 0, errors 0), the digest guards held |

## Round-2 TDD sequencing

- `PLAN_340_CR2` — this section (plan + reconciliation receipt).
- `RED_340_CR2` — k351/k351d/k351e/k351f/k351g/javax, k352, k353/k353b
  cells (RED where they encode new expectations; k351b/k351c/k352b/
  k352c/k353c/k353d are PIN cells verified green pre-fix — the
  pins-nothing discipline).
- `GREEN_340_CR2_1` — R16 (the mint-site guard; smallest, isolated).
- `GREEN_340_CR2_2` — R15 (the root-shadow helper + the two wirings +
  cuTopLevelTypeNamed extraction + stale prose).
- `GREEN_340_CR2_3` — R17 (explicitCdiProducerImport + the wildcard
  shadow conjunct + stale prose).
- `REVIEW_340_CR2` — plan-review/implementation-review/fresh-eyes
  folds.
- `EVIDENCE_340_CR2` — gates G4-G6 + probe receipts in the map.

## Round-2 residuals (registered, not fixed)

- The qualifier-lane root-shadow family:
  `TextLayer16.canonicalQualifiedAnnotationName`,
  `JavacFrameworkQualifierTable.occurrenceCanonicalFqn`, and
  `TextLayer16.canonicalResourceOccurrence` (see R15 sibling sweep).
- Single-type import (`import foo.jakarta;`) and on-demand root supply
  for the qualified-canonical root (R15).
- Local-class root namesake (K90 discipline, as ever).
- Compact-unit same-package namesake missed vacuously on the producer
  wildcard path (the k225 receipt, now shared by R17).
- `TextLayer00.qualifiedDeclaredTypeCandidates` literal-$ one-sided
  conversion — stays on parent #264's register (the #337 CR-1
  fresh-eyes receipt; outside this PR's charter).

## Adversarial plan-review record (REVIEW_340_CR2_1)

**Deviation (same as round 1, surfaced to the owner):** nested
subagent dispatch is refused at this session's depth ("Subagent depth
limit reached (1)") — the skill's adversarial-plan-review,
implementation-review, and fresh-eyes subagent steps are performed as
rigorous self-review passes with fresh fact-checks against the code;
the owner should re-run them from the parent session (or waive).

Self-review findings (all folded):
1. **Sweep gap (MAJOR, folded):** the first draft's sweep missed
   `AnnotationSurfaceWildcard.ladderTrustedArguments:111-114` and
   `trustedOccurrences:208-211` (the VALUE-arm collectors accept
   `canonicalSet(row).contains(type)` with scanner/owner in hand) and
   the qualifier-lane family
   (`JavacFrameworkQualifierTable.occurrenceCanonicalFqn:85`,
   `TextLayer16.canonicalResourceOccurrence:325`). Folded into the R15
   sweep above: the two value-arm collectors are FIXED (route/profile
   values are real facts), the qualifier trio receipted as one
   residual family.
2. **Null-owner guards (MAJOR, folded):** the root-shadow helper's
   arms (ii)/(iii) must be inert when `ownerTypeName`/`scanner` is
   null — the existing `canonicalAnnotationOccurrences` filter guards
   `ownerTypeName == null` BEFORE its shadow consults (line 100), and
   `inheritedMemberShadows` guards `scanner == null`; the helper
   follows both precedents. Arm (iv) (same-package consult) keeps
   firing with a null owner (it needs no owner) but is scanner-gated.
3. **R17 direction check (CONFIRMED):** `shadowed` gates only the
   simple-name conjunct (`importsCdiProducer && !shadowed`,
   TextLayer12:391); with an explicit import only, `wildcardCdiImporter`
   is false and the new conjunct is inert — the explicit path can
   never be shadowed by it; with BOTH imports present the
   `!explicitCdiProducerImport` gate keeps the explicit path
   authoritative (JLS 6.4.1: same-package types lose to single-type
   imports). `explicitOther` making `importsCdiProducer` false moots
   the conjunct (no admit either way).
4. **R16 over-approximation (CONFIRMED, receipted):** a legit
   non-constructor method whose name equals the owner's simple name
   (e.g. `void Inner(...)` in `Outer$Inner`) is also declined on the
   WILDCARD path (name-based decline per the bot's directive); the
   registry path keeps it. Decline-direction, receipted in the
   implementation comment.
5. **Flip audit (CONFIRMED):** every behavior flip of the shared-filter
   fix is a site where the qualified spelling was never the canonical
   annotation (javac binds it to the member type): ArcVetoScanning's
   qualified arm, the registry's surface rows, the Spring stereotype
   wrapper, the value collectors. All flips are decline-direction
   EXCEPT the VETO arm (#357 round-5 correction, thread 4993905318):
   there a qualified `@VetoedProducer` resolving to a member type
   removes a FALSE veto — a valid producer can now GRANT evidence —
   an admission-direction flip, and the correct one (javac binds the
   qualified spelling to the member type; the method was never
   canonically vetoed). Existing PIN cells are unaffected unless a
   fixture declares a
   top-level/member type named `jakarta`/`javax`/`org`/`io` (none does
   — the K-cell fixtures are name-suffixed; the gates watch).
6. Verdict: the map holds a row for every discrete requirement in both
   fields of all three threads; implementable as written. Confidence
   90+.

## REVIEW_340_CR2_2 — the implementation/fresh-eyes self-review record

**Deviation (same as round 1):** the implementation-review and
fresh-eyes subagent passes are self-performed (nested dispatch is
refused at this session's depth); every fact below was re-verified
against the code by run or grep, and the owner should re-run the
subagent passes from the parent session (or waive).

Findings (all folded):
1. **Fixture entanglement (found by the GREEN run):** a TOP-LEVEL type
   named `jakarta` in ANY same-package CU binds the qualified root for
   EVERY same-package CU (arm (iv) is package-wide by JLS 6.4.1) —
   the first k351 draft's shared root shadowed its own net/Produces
   controls. Fold: k351e and k351f ride their OWN roots (the cell
   javadoc receipts it). Same class of finding in k353: the
   `jakart\u200Ca` spelling suppressed root-wide end-to-end emission on
   the pre-fix tree (probed: producerEvidenceOwners contained the owner
   while the pipeline emitted nothing) — k353u probes that spelling at
   the helper level. [#357 round-2 correction, fresh-eyes finding 1:
   the ORIGINAL "illegal-character source" attribution is REFUTED by
   probe — under the pinned 17 the line parses cleanly and javac strips
   the U+200C (the SAME identifier as `jakarta`; PLAN-302's own probed
   claim in this PR). The OBSERVED suppression was real ON THE TREE
   WHERE IT WAS OBSERVED (the pre-R17 round-2 tree); the current-tree
   k353/k353u cells are green, so no LIVE suppression is claimed —
   the residual is the UNEXPLAINED mechanism of the historical
   observation. Follow-up: #361. The fold's conclusion (own-root
   fixtures for k351e/k351f/k353) and k353u's helper-level pins stand
   unchanged. The landed k353u javadoc still asserts the refuted
   illegal-character claim (FactsTest:21115-21118/:21185-21187 @
   1cfc22a3) — its correction rides #354, the slice owning the
   k353-family cells and the QCR/TextLayer12 arms.]
2. **k352 fixture missing owner evidence (found by the RED run):** the
   member gate's producer-evidence arm serves NESTED owners only — a
   TOP-LEVEL producer-only owner is declined by the 4950954399 ruling
   (componentOrPath; follow-up #338). The k352/k353 factories are
   nested in Outers / carry @ApplicationScoped accordingly.
3. **Gate-environment artifact (found by the G4 run):**
   `make adapter-test` does not pin a JDK; under the machine default
   (JDK 27) the PRE-EXISTING conditional route-observable arm of
   `WildcardBinaryUniverseTest.canonicalBinaryIdentityIsNotAShadow`
   fires and its marker expectation fails — verified IDENTICALLY on
   the untouched origin/243-c-fresh-build (c2629ed3) and green under
   the pinned Temurin 17.0.21.1. NOT a regression; gates are judged
   under the pinned JDK, matching CI.
4. **PMD placements (G5 run):** the round's additions crossed
   CognitiveComplexity (methodInjectionPoints) and GodClass WMC
   (TextLayer12, 71). Folded REFACTOR_340_CR2_1:
   wildcardAdmitsConstructorShape extraction; the new
   QualifiedCanonicalResolution class (cuTopLevelTypeNamed,
   qualifiedCanonicalRootShadows,
   crossFileSamePackageNamesakeShadowsWildcard). Behavior-identical;
   placements receipted in the commit message; k-cells re-run green
   post-move; lint gate PASS.
5. **Sibling re-hunt post-fix:** the qualified-canonical-by-contains
   class is now fully guarded at the four fact-bearing seams; the
   qualifier-lane trio stays the receipted residual (TextLayer16
   tier-2, JavacFrameworkQualifierTable.occurrenceCanonicalFqn,
   TextLayer16.canonicalResourceOccurrence). The constructor-mint
   class has no other wildcard consumer (the arbiter is consulted
   only from the two mint sites; the field loop sees no constructor
   shapes). The wildcard-import class has exactly one consumer
   (TextLayer12, grep-verified) beside the arbiter's own (d) conjunct.
6. **Stale-prose audit:** cdiProducerAnnotation javadoc (qualified-arm
   root scope + the cross-file wildcard arm + explicit-authoritative
   gate), canonicalAnnotationOccurrences comment block (the
   root-scope guard on the qualified arm, K196 intact),
   InjectionMemberScanning skip-guard comment, TextLayer05
   explicitCdiProducerImport javadoc, the moved-helper javadocs
   (placement receipts), and the moved-link fix
   ({@link QualifiedCanonicalResolution#...}). MintArbitration's
   conjunct prose stays accurate (unchanged behavior).
7. Verdict: all three round-2 threads' requirements hold rows with
   observed results; confidence 90+ per finding.

---

## ROUND 3 (#340 CR3 — 13 CodeRabbit threads, 2026-12-18; all Minor)

Triage: both bot fields per thread fetched
(`gh api pulls/340/comments --paginate`, ids 4981861800-4982254453).
Thread 4981861849 carries TWO findings in one body (identifier classes +
the first-dot-spaced forward-token-scan heavy lift) — both get rows.
The 5 test threads (k343/k345/k347/k350n/k352c) are sanctioned edits to
this-PR cells per the bot's own asks. Verbatim specs of record:

- **R18 (4981861800, ArcVetoScanning:173):** "Count a member as a
  constructor only when its return type is blank. Remove any leading
  type-parameter list, such as `<T>`, before this check, so generic
  constructors are still counted. Apply this check before any of the
  flags in the loop are set." (Issue: "A method that declares a return
  type and has the same name as the nested class is counted as a
  constructor... `void Factory() {}` sets `noArgConstructor`.")
- **R19 (4981861808, ArcVetoScanning:182):** "Restrict the constructor
  check to the `Inject` marker. Keep the broader three-marker check for
  the field and method callers that use it."
- **R20 (4981861813, InjectionMemberScanning:185):** "Compute the
  Resource wildcard binding for the `Resource` marker on its own. Do
  not derive it from the admitting row." Both field and method sites;
  `@Autowired @Resource` triggers it too; shadowed Resource adds no
  default name.
- **R21 (4981861818, MintArbitration:380):** "Include immediate
  interface ownership in the access decision. Keep class-owned private
  and package-access members subject to their existing access
  restrictions." (JLS §9: interface member types are implicitly
  public.)
- **R22 (4981861823, MintArbitration:383):** "Do not exclude
  `protected` in the same-package branch. Continue to reject private
  members and inaccessible protected members from other packages."
  (JLS 6.6.1.)
- **R23 (4981861837, MintArbitration:387):** "Accept implicit static
  membership from the matched type's kind. Keep the access check so
  private annotation interfaces remain non-shadowing." (JLS §9: nested
  annotation interfaces are implicitly static; `@interface` renders
  kind "interface" in the TYPE_DECLARATION kind group.)
- **R24 (4981861849, TextLayer06:103 + TextLayer05:70-71 + "also
  applies to 134"):** (a) "Use Java identifier-start and identifier-part
  checks here and in TextLayer05. Keep dots and `*` separate from
  identifier characters. Continue to strip only identifier-ignorables,
  not substantive marks such as U+0301." (b) "Use one forward token
  scan for these extractors and the producer parser. Keep the
  no-backtracking behavior, preserve compact and spaced spellings, and
  classify `.*` only as on-demand." — regardless of dot count / where
  whitespace sits.
- **R25 (4982254440, QualifiedCanonicalResolution:88):** "Check whether
  a single-type import binds the root to a type, including a
  single-static import that resolves to a member type. Do not reject a
  field-only static import. Keep the qualified spelling canonical when
  the root resolves to the package. ... apply the shared fix so the
  registry and both value collectors use it."
- **R26 (test threads):** k343 (4981861865): "Use
  `@VetoedCarrier343(@VetoedProducer)` beside a direct `@Produces`.
  Expect one injection fact for `Carrier343#gadget`, and keep the
  direct-veto negative." k345 (4981861882): "Add two unannotated
  parameterized overloads to the direct helper fixture... Keep this
  fixture out of the end-to-end scan if it would trigger the unrelated
  constructor double-mint path." k347 (4981861896): "Assert the parser's
  `staticImportShadowsSimpleName` decision... the check must fail when
  the line is dropped." k350n (4981861904): "Add `public static int
  Inject = 1;` to `Holder350n`... The import can then bind the field
  while the wildcard supplies the annotation type." k352c (4982254453):
  "Assert one `demo.Outer352c$Inner352c#<init>` injection fact... Keep
  the wildcard constructor and method assertions separate."

Sibling sweeps:
- R18/R19: the constructor-ENUMERATION-for-eligibility class has ONE
  site (arcConstructorEligible; FrameworkBeanScanning:282 is its only
  caller). The constructor-IDENTIFICATION siblings are decline-direction
  or load-bearing and stay: `wildcardAdmitsConstructorShape` (R16's
  receipted decline-direction over-approximation), the K119
  `file.simpleTypeName()` exemption (load-bearing ruling), the
  constructor-mint `constructorInfos` (top-level keyed, the k345
  double-mint receipt), RegistrationCallSiteTextualScanning:115 and
  FrameworkBeanScanning:173 (`returnType().isBlank()` as producer
  filters — different predicate, no name matching).
- R20: both mint sites share `injectionQualifiers`'s
  `wildcardResourceAdmit` param; the constructor mint calls plain
  `qualifiers` (no flag) — untouched. `wildcardResourceAdmitsMarker`
  (the row-derived helper) is DELETED once both sites switch.
- R21/R22/R23: the accessibility/static machinery is one helper
  (`staticImportableMemberType`) consulted from
  `holderMemberTypeCanBind` — both its arms change together; the
  inherited arm consults `InheritedMemberNames` (unchanged). The
  any-containing `enclosingKindIsInterface` is replaced by IMMEDIATE
  ownership (`enclosingType`) per the bot's "immediate interface
  ownership" — this also corrects the implicitly-static check for
  class-in-interface-nested members (the former any-containing probe
  over-accepted staticness there; over-acceptance = over-veto = the
  safe direction, now exact).
- R24: the four widened matchers change together (TextLayer06 ×2,
  TextLayer05 CDI_PRODUCER_IMPORT, MintArbitration SINGLE_STATIC_IMPORT)
  — all share the same forward-token body. `hasOnDemandImport`'s
  non-cacheable exact-scan fallback requires compact `. *` spelling for
  non-ASCII packages — PRE-EXISTING residual (unchanged by this round,
  receipted): the cacheable path reads the captured set (space-tolerant).
- R25: the shared helper serves all four root-shadow consumers
  (TextLayer12 registry lane + producer contains arm,
  AnnotationSurfaceWildcard both value collectors) — one fix covers the
  sweep. Self-shadow guard probed: a canonical explicit import
  (`import jakarta.enterprise.inject.Vetoed;`) never ends `.root`, so
  the arm cannot fire on the canonical spelling's own import.

Probes promised (all by run):
- R18: MethodsOnly (2 void namesake methods, 0 ctors) → eligible;
  VoidMethod (void no-arg namesake method + 2 param ctors) → ineligible;
  generic `<T>` and bounded `<T extends X>` ctors still counted.
- R19: @Autowired-only and @Resource-only ctor + 2 plain ctors →
  ineligible; @Inject + 2 plain → eligible; field/method 3-marker
  consults unchanged (k344 family green).
- R20: mixed @Inject @Resource field and @Autowired @Resource setter
  under dual wildcards keep `Resource:inventory`; explicit-@Inject +
  wildcard-@Resource keeps it too; same-package `Resource` namesake
  suppresses the default (own root); InjectOnly control gains none.
- R21/R22/R23: interface-owned `@interface Inject` (no modifiers) vetoes
  cross-package; same-package protected static vetoes; cross-package
  package-private control admits (k350n pin); class-holder public
  `@interface` (no static token) vetoes.
- R24: U+203F part / U+2163 start recognized; 65-dot compact and
  65-dot first-dot-spaced recognized by extractImportedNames and
  SINGLE_STATIC_IMPORT (unresolved holder → `staticImportShadowsSimpleName`
  true); 200 spaced dots recognized (k347 message updated); `.*` never
  explicit; `import static x.Y.*;` still dropped (k202/k202b green);
  U+0301 accepted in captures but never collapsed (k198/k346 green);
  rejected-shape timing: `import a`+`.a`×2000 (no `;`), `import a`+` . `×2000,
  spaced-2000 variants — all linear under the @Timeout(20) cell;
  malformed `import a..Inject;` still dropped → unparsedImportMentions
  fires (new k347 arm).
- R25: `import other.jakarta;` + qualified `@jakarta.enterprise.inject.Produces`
  → no producer evidence; single-static member-type root → declines;
  field-only static root → canonical kept; explicit canonical import
  control → canonical kept; registry-lane twin declines.
- R26: k343 1-fact pin; k345 helper assertion discriminating (2 plain
  overloads make @Inject necessary); k347 direct recognition pin;
  k350n field-import pin; k352c `<init>` assertion (RED probe FIRST —
  the nested-constructor `<init>` mint may not exist; disposition
  below).

k352c disposition (pre-declared): the nested-constructor `<init>` mint
is the k345-receipted latent defect (constructor mints key on
`file.simpleTypeName()`; nested ctors surface only as the method-shaped
double-mint). The RED probe decides: if the `<init>` fact is absent,
this thread escalates to the owner (a production constructor-mint
extension with e2e blast radius — the K119 load-bearing over-approximation
— is NOT built unilaterally mid-round; the loop-shape rule governs).

### Round-3 coverage map (results filled before push)

| row | requirement | location | probe | result |
|---|---|---|---|---|
| R18a | namesake METHOD (return type) never a ctor | ArcVetoScanning.memberIsConstructorShaped + arcConstructorEligible | k354 MethodsOnly assertTrue | GREEN (RED pre-fix): eligible post-fix, 0.06s; the boundary-token strip probed (first draft false-admitted via k345 TwoPlainCtors) |
| R18b | `void Factory()` sets no flag | same | k354 VoidMethod assertFalse | GREEN (RED pre-fix): ineligible post-fix |
| R18c | generic + bounded ctors still counted | same (balanced type-param strip) | k354 Generic/Bounded assertFalse | GREEN: both ineligible (2 ctors) post-fix |
| R19a | @Autowired-only ctor ineligible | Inject-only surfaceDeclared consult | k354 Autowired assertFalse | GREEN (RED pre-fix): 2 plain ctors stay ineligible |
| R19b | @Resource-only ctor ineligible | same | k354 Resource assertFalse | GREEN (RED pre-fix) |
| R19c | @Inject ctor eligible; 3-marker field/method unchanged | same | k354 Inject assertTrue + k344 green | GREEN: eligible post-fix; k344/k345 green in the full lane |
| R20a | mixed field keeps ResourceDefault | MintArbitration.wildcardResourceAdmitted + InjectionMemberScanning field site | k355 field arm | GREEN (RED pre-fix): Resource:inventory present |
| R20b | mixed setter (Autowired+Resource) keeps it | method site | k355 setter arm | GREEN (RED pre-fix): Resource:inventory present |
| R20c | explicit Inject + wildcard Resource keeps it | same (registry-path arm) | k355 ExplicitInject355 | GREEN (RED pre-fix): Resource:inventory present |
| R20d | shadowed Resource: no default, point mints | same | k355s own-root control | GREEN: 1 fact, no Resource: prefix |
| R21a | interface-owned member implicitly public | MintArbitration.staticImportableMemberType immediate-owner arm (enclosingTypeIsInterface) | k356 Host356 | GREEN (RED pre-fix): 0 facts, veto armed |
| R21b | class-owned package-private cross-package still inaccessible | same | k350n (fixture-fixed: +public static int Inject) | GREEN: Host350n 1 fact (the field-import pin, thread 4981861904) |
| R22a | same-package protected accessible | samePackage && !private | k356p Host356p | GREEN (RED pre-fix): 0 facts |
| R22b | cross-package protected/package-private rejected | same | k356n cross-package control | GREEN: 1 fact (field-form reading stands) |
| R23a | nested @interface implicitly static | `"interface".equals(type.kind())` arm | k356s Host356s | GREEN (RED pre-fix): 0 facts |
| R24a | U+203F part / U+2163 start | \p{javaJavaIdentifierStart/Part} in all four matchers | S-cell javaIdentifierClassesAndForwardTokenScan | GREEN (RED pre-fix): both captured |
| R24b | first-dot-spaced 65-dot recognized, all matchers | forward token scan (possessive, unbounded) | S-cell + k347 staticImportShadowsSimpleName TRUE pin | GREEN (RED pre-fix): explicit/CDI/on-demand/static arms all parse; k347 pins |
| R24c | 200 spaced dots recognized (message updated) | same | k347 Spaced347 arm | GREEN: 0 facts via the recognized foreign binding; the k353u-style direct probes re-affirm |
| R24d | no-backtracking rejected shapes | possessive token alternation, disjoint classes | tightDotHangClass @Timeout(20) incl. spaced/dangling 2000-twins | GREEN: cell 0.062s (RED pre-fix: spaced on-demand arm hung-class dropped) |
| R24e | `.*` on-demand only; static-on-demand dropped; malformed dropped→guard | star-free explicit/static segments | S-cell + k347 Malformed347 arm | GREEN: extractImportedNames empty on `.*` and static lines; Malformed347 0 facts via the guard; k202/k202b green in lane |
| R24f | U+0301 accepted, never collapsed | capture+normalize | S-cell distinctness assert + k346 | GREEN: cafe\u0301 and café both captured, distinct |
| R25a | single-type imported root shadows | QualifiedCanonicalResolution.importedTypes arm | k357 Factory357 | GREEN (RED pre-fix): 0 facts |
| R25b | single-static member-type root shadows | same (staticImportShadowsSimpleName reuse) | k357c Factory357c | GREEN (RED pre-fix): 0 facts |
| R25c | field-only static root kept canonical | same (field form never binds) | k357b Factory357b | GREEN: 1 fact |
| R25d | package root stays canonical (incl. explicit canonical import) | same | k357d + k351 family | GREEN: 1 fact under the canonical import; k351 family green (registry + both collectors share the helper) |
| R26a | k343 real producer to veto | k343 Carrier343 (@VetoedCarrier343(@VetoedProducer) beside direct @Produces) | 1-fact assertion | GREEN: Carrier343#gadget 1 (discriminating — a nested-value veto mistake would drop it to 0) |
| R26b | k345 @Inject ctor necessary | k345 InjectCtor345 +2 plain overloads | helper assertTrue | GREEN: eligible post-fix; a lost @Inject recognition flips it to 3-plain ineligible |
| R26c | k347 recognition pin (fails when dropped) | MintArbitration.staticImportShadowsSimpleName direct | k347 helper pins (TRUE for Dots347, FALSE for Spaced347) | GREEN: both pinned |
| R26d | k350n accessible field | Holder350n +public static int Inject | Host350n 1-fact pin | GREEN: the import binds the field; the package-private annotation stays non-shadowing |
| R26e | k352c `<init>` constructor fact | k352c assertion | RED PROBE (run 2026-12-18): ZERO `demo.Outer352c$Inner352c#<init>` facts exist — only the method-shaped `Inner352c#Inner352c` double-mint fact (injectionKind=method); the nested-constructor mint keys on file.simpleTypeName() and does not fire for nested owners | **ESCALATED to the owner** (the bot's ask requires the nested-constructor mint extension; not built mid-round per the loop-shape rule — **#344 carries it**). The method-shaped assertion kept green with the probe receipted inline |

Stale-prose audit list: ArcVetoScanning.arcConstructorEligible javadoc
(Inject-only + constructor shape), MintArbitration
SINGLE_STATIC_IMPORT + arbitratedSimpleInjectAdmit javadocs (loop
restructure), InjectionMemberScanning wildcardResourceAdmitsMarker
javadoc (helper deleted), TextLayer05 CDI_PRODUCER_IMPORT +
importsCdiProducer comments ({0,64}/first-class/"NEVER
\p{javaJavaIdentifierPart}" prose — now the Character classes ARE the
matcher's classes, rewritten with the k198 distinctness receipt and the
No/Me narrowing receipt), TextLayer06 both extractor comments, k347
fixture comments + Spaced347 assertion message, the
QualifiedCanonicalResolution residuals sentence (imported-root arm
closed), JavacFrameworkQualifierFamilies.injectionQualifiers javadoc
(flag now computed independently, both paths).

**Deviation (same as rounds 1-2):** adversarial plan/implementation
reviews and the fresh-eyes pass are self-performed at this session's
depth (nested dispatch refused); every claim re-verified by run or
grep; the parent session should re-run or waive.

### Round-3 fresh-eyes pass (self-performed, same depth deviation as rounds 1-2)

Re-read both bot fields per thread against the cumulative diff, then
the adversarial sweep over the round's own changes:

1. **Regex complexity (R24):** the four matchers are possessive
   end-to-end with segment classes DISJOINT from `\s`/`.`/`*` — no
   ambiguity for backtracking to exploit; the failing match is one
   linear pass, probe-observed (tightDot incl. the new spaced/dangling
   2000-segment twins, 0.062s under @Timeout(20)).
2. **Data-integrity edges:** the imported-root arm cannot fire on the
   canonical spelling's own import (`import jakarta...Vetoed;` never
   ends `.root`, k357d control pins 1 fact); the static arm's
   unresolved-holder veto is the receipted decline-direction residual
   (k349 family green). The Resource decision keeps every shadow
   conjunct (k355s own-root control: shadowed Resource drops the
   default, point still mints).
3. **Sibling patterns:** constructor enumeration for eligibility has
   one site; per-marker decisions derived from the admitting row had
   exactly the two mint sites (the wildcard-evidence marker stays
   row-derived BY DESIGN — it reports what admitted); the
   accessibility predicate is one helper; the root-shadow consumers
   all share the one helper; the four import matchers changed
   together (the PACKAGE/TYPE patterns already used Java's classes).
   `hasOnDemandImport`'s non-cacheable compact-spelling fallback is
   the receipted PRE-EXISTING residual (unchanged this round).
4. **Stale prose:** unparsedImportMentions and the
   SINGLE_STATIC_IMPORT javadoc still cited the {0,64} bound — fixed
   (REFACTOR_340_CR3_1); k347 fixture comments and the Spaced347
   message updated; the QualifiedCanonicalResolution residuals
   sentence updated; ArcVetoScanning/InjectionMemberScanning/
   JavacFrameworkQualifierFamilies javadocs updated for their new
   semantics.
5. **Test hygiene:** every new cell was observed RED pre-fix or pins
   a discriminating control (k343's 1-fact assertion flips on a veto
   mistake; k357b/k356n flip on an over-firing arm; the k347
   recognition pin flips on a parser dropout). No save/restore state,
   no leak pins.
6. **Loop-shape check:** no NEW Major-class defect disclosed by this
   round's changes. The one Major-shaped gap surfaced (k352c's missing
   nested `<init>` mint) is PRE-EXISTING, round-1-receipted, and is
   ESCALATED rather than built.
7. Verdict: 12 of 13 threads closed with >90 confidence; thread
   4982254453 (k352c) ESCALATED with the probe evidence.

---

## ROUND 4 (#340 CR4 — 11 CodeRabbit threads / 12 findings, 2026-12-18; all Minor)

Posted 20:38Z, ids 4983002729-4983002823. Thread 4983002778 carries
TWO findings in one body (the javax-identity gate + the wildcard-bound
jakarta @Inject eligibility) — 12 requirements total. Pre-fix
mechanics PROBED empirically (scratch probe, deleted before commit;
see each row): the METHOD pattern admits an indented invocation
`Factory();` through a token=SPACE + `\s+` backtracking match with a
whitespace-only prefix and `;` terminator, and misses column-zero
package-private / `$`-named constructor declarations entirely (no
type token before the name) — the probe observed both directly over
`methods(file)` output.

### R26 — thread 4983002729 (Min, ArcVetoScanning:140): wildcard-imported @VetoedProducer

**Spec (Issue, verbatim):** "The veto must recognize a simple
`@VetoedProducer` that binds to `io.quarkus.arc.VetoedProducer`
through an on-demand import. It must apply the same shadowing rules as
the explicit import. A different type with the same simple name must
not veto the producer. Choosing how to handle an on-demand name that
another wildcard package could also supply is a design decision for
the author." **Prompt field:** "Update the method-level veto check in
ArcVetoScanning to recognize simple @VetoedProducer when it resolves
to io.quarkus.arc.VetoedProducer through an on-demand import, applying
the same shadowing rules as the explicit import and ensuring a
different type with the same simple name does not veto. Decide how to
handle ambiguity when another wildcard package could supply the name,
and preserve the outcome that a vetoed method grants no producer
evidence."

**Design decision (the thread's author question, decline-direction
per the owner's standing instruction):** when
`import io.quarkus.arc.*;` is present and the simple name is
unshadowed by every textual guard, the veto is HONORED even if
another on-demand import could also supply the name — JLS 6.4.1 makes
a dual-wildcard supply ambiguous (the simple use would not compile),
and honoring the veto is the fact-decline direction (no fabricated
bean evidence). Receipted here and in the helper javadoc.

**Fix:** `isArcVetoedProducerMethod` adds a wildcard arm beside the
existing single-type-import arm, delegating to the parameterized
`MintArbitration.wildcardSimpleNameAdmitted(scanner, file, owner,
masked, "VetoedProducer", Set.of("io.quarkus.arc.VetoedProducer"))`
(the SAME arm set the injection arbiter uses: on-demand membership,
explicit-import precedence, same-CU top-level namesake, member
namesake scope-aware, inherited namesake, same-package cross-file
candidates, single-static shadow, unparsed-import fail-closed — the
#357 round-4 POLARITY note (thread 4993529252, probed by run): the
fail-closed conjunct is ADMIT-safe but VETO-UNSAFE — a dropped line
ENDING in `.VetoedProducer` (e.g. the malformed
`import x.9a.VetoedProducer;`, digit-start segment) fires the guard,
the shared predicate returns false, and the veto arm DISARMS the veto
→ the vetoed method KEEPS producer evidence — a false-DEFINITE class.
REQUIRED (spec for the owning slice #356, the veto half): the veto
consult must WITHHOLD producer evidence on a dropout (abstain — the
evidence-granting side of the polarity fail-closes, mirroring the
admit side). A dropped line that would bind a DIFFERENT
`VetoedProducer` type means the annotation is NOT canonical — no veto
is the correct outcome there; the abstain-on-dropout rule covers the
ambiguous case, and the R26 same-named-type rule's outcome rides this
statement. The
drift rule: one shared implementation, refactored from
`wildcardMarkerAdmitted` which keeps its row-based delegate).

**Sibling sweep:** the wildcard-binding decision family —
`cdiProducerAnnotation` (Produces, its own arm chain, unchanged),
`wildcardMarkerAdmitted`/`wildcardResourceAdmitted` (Inject/Resource
mints, now delegating to the shared parameterized helper,
byte-identical), `AnnotationSurfaceWildcard.canonicalAmbiguity` (the
probe core, now set-parameterized with the row form delegating),
ladder channel (route values, row-driven, unchanged). No other
simple-name-wildcard consumers exist (Engram sweep: on-demand
binding decisions are exactly these sites).

**Probes:** k358 RED cell — nested owner, simple `@VetoedProducer`
producer under `import io.quarkus.arc.*;` → 0 injection facts for the
owner's nested `@Inject` member (pre-fix 1); control: a member
`@interface VetoedProducer` namesake in scope (same-CU shadow) → NOT
a veto → 1 fact (the "different type must not veto" requirement);
control: explicit single-type import veto (k341/k342 family, green
pre/post). Rejected-shape probe: dual-wildcard supply
(`import io.quarkus.arc.*; import com.foo.*;`) honors the veto
(decline direction).

### R27 — thread 4983002745 (Min, ArcVetoScanning:180): constructors missed by the method scan

**Spec (verbatim):** "A package-private constructor with no modifier
and no leading space or tab before its name, such as `Foo(int x) {`
at column zero. The `METHOD` pattern needs a type token before the
name, so it does not match. Two such constructors leave
`anyConstructor` false. The gate then admits the owner, although ArC
skips it." + "A constructor whose declared name contains `$`, such as
`Factory$Impl`. The `METHOD` name group does not match `$`... Use
constructor declarations that the scanner recognizes at any
indentation and for any declared name. The owner must be admitted
only when the scanner finds no constructor, or when its constructors
satisfy ArC's rules. Keep implicit no-arg admission for a type that
declares no constructors." **Prompt field:** same, plus fail-closed
direction (executor instruction): "or otherwise fail-closed
(decline-direction) when the scan can't see the owner's constructors."

**Fix:** the gate stops enumerating constructors through
`methods(file)` (whose pattern needs a type token) and consults a
DEDICATED constructor-declaration scan keyed by the owner's TYPE
DECLARATION (the `TypeInfo` resolved through `typeContaining` — the
declared name, so `$`-names match by `Pattern.quote(type.name())`):
boundary + annotations/modifiers + optional type-parameter list +
declared name + `(params)` + `throws`? + `{`, at the owner's
direct-member brace depth, with a newline-boundary guard (an empty
prefix after a `\n` boundary is accepted only when the preceding
non-whitespace character is `;`, `{`, `}` or start-of-file — killing
`void\nFactory() {` / `record\nFactory(...) {` / `new\nFactory() {`
line-split false positives). Unresolvable owner (zero or multiple
`TypeInfo` matches, the K147 shape) → fail-closed: ineligible. The
existing `memberIsConstructorShaped` methods-based shape gate is
subsumed (the new pattern requires no return type by construction)
and is deleted with its javadoc.

**Sibling sweep:** `extractConstructors` (TextLayer11 — mint path)
has the same boundary shape but CANNOT be reused: it lacks the
type-parameter group (generic constructors, k354 pins) and adding it
would change mint-path counts (the K119 countsMatch arithmetic);
receipted as the reason for the gate-dedicated scan. Other METHOD
consumers (~15 sites) are unaffected — the pattern is untouched.

**Probes:** k359 RED cells — column-zero two-plain-ctors → ineligible
(pre-fix eligible); `$`-named two-plain-ctors → ineligible (pre-fix
eligible); probed boundary conditions: single-`$`-name ctor
(non-strict eligible), indented package-private ctor (recognized,
k345 arms stay green).

### R28 — thread 4983002754 (Min, ArcVetoScanning:180): record canonical constructor

**Spec (verbatim):** "For `record Factory(String name)` with an extra
`Factory(int n) { this(""); }`, ArC sees two plain parameterized
constructors. `methods(file)` does not supply the implicit
`Factory(String)` constructor, so the gate counts only the explicit
overload and admits the owner... Include the canonical constructor
once, whether implicit, compact, or explicit. A record with only its
canonical constructor must still pass in non-strict mode."
**Prompt:** "include each record's canonical constructor exactly
once, whether implicit, compact, or explicit. Ensure an overloaded
record counts both its canonical constructor and the overload, while
a record with only its canonical constructor still passes in
non-strict mode."

**Fix:** for a `record`-kind owner the gate reads the record header's
component list (`record Name(components)` at `TypeInfo.start()`),
detects the compact form (`Name {` at member depth), and counts the
canonical ONCE when neither an explicit constructor with
normalized-equal parameter text nor a compact form is found
(implicit). Normalization: stripComments + string-literal mask +
annotation-token strip + whitespace collapse, applied identically to
both sides; empty components → no-arg.
 #357 round-3 boundary note
(owner-ruled, the round-1 4A card): "normalized-equal" is EXACT
spelling equality after the normalization above — QUALIFIED-vs-SIMPLE
spellings do NOT match (`String` vs `java.lang.String`): such a record
counts the explicit constructor AND the implicit canonical →
over-count → the gate DECLINES it. This is the receipted over-decline
residual (PLAN-345's residual list; decline-direction, never a false
DEFINITE), not a rule the doc promises to close.

**Probes:** k360 RED cell — `record RecP(String name)` + `RecP(int
n)` overload → ineligible (pre-fix eligible); `SoloP(String name)`
alone → eligible (non-strict single-plain; pre-fix eligible by the
WRONG arm — implicit no-arg — post-fix by plain==1; the probe
observed the pre-fix reason); zero-component record → eligible
(no-arg canonical). Compact-form probe: `record CompactP(int x) {
CompactP { } }` → one constructor counted once (eligible, non-strict
1 plain).

### R29 — thread 4983002762 (Min, ArcVetoScanning:188): invocation statements

**Spec (verbatim):** "The method matcher accepts the indented call
because it allows a whitespace prefix and a `;` terminator. The call
has the same owner and a blank prefix after cleanup, so it sets
`noArgConstructor`... Require a constructor declaration in the
owner's body, not just a matching name and blank prefix. Keep the
positive cases for actual no-arg and generic constructors."

**Fix:** subsumed by R27's dedicated scan — the constructor
declaration pattern REQUIRES the `{` body opener (an invocation ends
`;`) and the direct-member depth check; the probe observed the
phantom `\n      Factory();` METHOD match (token=SPACE + `\s+`
backtracking) that dies with the `methods(file)` consultation.

**Probes:** k361 RED cell — nested Factory: two parameterized ctors +
`void Factory()` method + `Factory();` invocation in another method →
ineligible (pre-fix eligible via the phantom no-arg); keep-behavior
positives: explicit no-arg + one parameterized → eligible; generic
ctor → counted (k354 arms).

### R30 — thread 4983002772 (Min, ArcVetoScanning:192): comment-only parameter list

**Spec (verbatim):** "With `Factory(/* no args */)` beside two
parameterized overloads, the method extractor returns the original
comment as the parameter text. `isBlank()` is false, so the gate
counts three plain constructors and rejects a valid producer owner.
Strip comments before checking whether the parameter list is empty.
Keep both `Factory()` and the two-parameterized-constructor negative
as controls."

**Fix:** the gate's blank-parameters check runs
`stripComments(params)` before `isBlank()` (raw parameter text kept
for the fact layer; the bot's fix direction).

**Probes:** k362 RED cell — indented `Factory(/* no args */)` + two
parameterized → eligible (pre-fix ineligible: 3 plain); controls:
`Factory()` + two parameterized → eligible (no-arg; pre/post);
two parameterized alone → ineligible (pre/post).

### R31 — thread 4983002778 finding A (Min, ArcVetoScanning:197): javax.inject.Inject is not an ArC injection constructor

**Spec (verbatim):** "With three parameterized constructors and only
one marked `@javax.inject.Inject`, the registry row sets
`injectConstructor` and the gate admits the producer owner. ArC
3.40.1 checks `jakarta.inject.Inject`... Use the Jakarta identity for
THIS gate without narrowing the shared injection-marker row. Keep the
existing Jakarta positive control."

**Fix:** the gate's injection-constructor consult replaces the
registry-row consult with a jakarta-only canonical consult —
`canonicalAnnotationOccurrences(scanner, BODY, file, owner, masked,
"Inject", Set.of("jakarta.inject.Inject"), false)` (qualified
jakarta + simple bound to a jakarta single-type import; the javax
import leaves the simple arm's `canonicalImport` false → plain
arithmetic). The shared INJECTION_MARKER row (jakarta+javax) is
untouched for the field/method/constructor MINT sites. Javadoc
rewritten (stale-prose: the round-3 "registry Inject-row consult"
sentence).

**Probes:** k363 RED cell — file with `import javax.inject.Inject;`,
three ctors, one `@javax.inject.Inject` → ineligible (pre-fix
eligible via the row consult); jakarta positive control = k354
Inject354 (explicit import, green pre/post).

### R32 — thread 4983002778 finding B (Min, ArcVetoScanning:197): wildcard-bound jakarta @Inject eligibility

**Spec (verbatim):** "Change the import in K345's three-constructor
fixture to `import jakarta.inject.*;`. ArC still sees an injection
constructor, but the registry requires an explicit import for the
simple spelling. The gate counts three plain constructors and
excludes the owner... Resolve the wildcard binding for eligibility
only; do not change the registry-only constructor mint. Keep a
foreign `Inject` namesake as a rejection control."

**Fix:** the gate's injection-constructor consult adds the wildcard
arm — `wildcardSimpleNameAdmitted(scanner, file, owner, masked,
"Inject", Set.of("jakarta.inject.Inject"))` (R26's shared helper) —
for ELIGIBILITY ONLY; the constructor MINT stays registry-only
(the K119 ruling, untouched). K345's Outer345c fixture import
changes to `import jakarta.inject.*;` (the bot's own fixture edit).
Foreign-namesake control: a member `@interface Inject` in scope →
shadow → ineligible (3 plain).

**Probes:** k345's `InjectCtor345` assertion stays assertTrue and
goes RED under the fixture change pre-fix (three plain ctors make
the @Inject recognition necessary, thread 4981861882 discipline);
the namesake arm stays assertFalse pre and post (becomes
load-bearing post-fix).

### R33 — thread 4983002782 (Min, MintArbitration:427): annotation argument braces as boundaries

**Spec (verbatim):** "If `x.Holder` declares `public
@SuppressWarnings({"unused"}) @interface Inject {}`, the backward
scan stops at the annotation argument's `}`. The extracted header
loses `public`, so a requester in another package fails the access
check... Recover the complete modifier prefix with balanced
annotation handling. Preserve both `public` and `private`; losing
`private` can cause the opposite error within the same package."
**Prompt:** "balance annotation argument braces so they do not
terminate the modifier prefix."

**Fix:** the backward boundary scan in
`staticImportableMemberType` runs over
`maskAnnotationArguments(structuralSource())` (1:1
length-preserving: comments, string literals, and annotation
argument interiors are blanked, annotation NAME tokens survive) —
the same composition `TextLayer11.typeAnnotationBlock` (the sibling
backward scan) already uses; the header substring keeps the ORIGINAL
source text at the same offsets.

**Sibling sweep:** backward boundary scans —
`TextLayer11.typeAnnotationBlock` (already masked ✓),
`MintArbitration.staticImportableMemberType` (the flagged site,
fixed); no other backward `;{}`-stop scans exist (Engram sweep).

**Probes:** k364 RED cell — holder `public
@SuppressWarnings({"unused"}) @interface Inject {}` + single-static
import from another package → the import BINDS the member type →
vetoes the wildcard admit → 0 facts (pre-fix: header loses `public` →
import unbound → 1 fact); the same-package private twin: `private
@SuppressWarnings({"unused"}) @interface Inject {}` in the same
package → header keeps `private` → inaccessible → 1 fact.

### R34 — thread 4983002794 (Min, k347): assert the 200-dot import recognition

**Spec (verbatim):** "If the parser drops the import, the
unparsed-import guard still suppresses `Spaced347#widget`, and the
static-import probe still returns `false`. Both assertions pass.
Assert that `importedTypes("Inject", spaced)` contains the full
normalized name. Keep the fact-count assertion to check the
downstream veto."

**Fix (test pin):** k347 adds
`assertEquals(List.of("a" + ".c".repeat(200) + ".Inject"),
importedTypes("Inject", spacedFile))` — the parser-recognition pin at
the same layer as the round-3 static-import pin.

### R35 — thread 4983002809 (Min, k352): reject both caller forms

**Spec (verbatim):** "The zero-count assertion rejects
`Inner352#Inner352`, but it accepts an `Inner352#<init>` fact. If the
constructor mint starts accepting wildcard imports directly, K352
still passes. Reject both caller forms for `Inner352`, and keep the
`setValue` and explicit-import controls."

**Fix (test pin):** k352 adds a zero-count assertion for
`Inner352#<init>` beside the existing `Inner352#Inner352` one.

### R36 — thread 4983002817 (Min, k356n): accessible member for the cross-package control

**Spec (verbatim):** "`Host356n` imports `p.Holder356p.Inject`, but
`Holder356p` declares only a protected annotation. The import names
no accessible member from `demo`, so the fixture does not exercise
the field-only case claimed by the assertion. Add `public static int
Inject = 1;` to `Holder356p`."

**Fix (test pin):** k356's `Holder356p` gains `public static int
Inject = 1;` beside the protected annotation — the cross-package
import binds the accessible FIELD (field-form, non-shadowing), the
assertion's claim becomes genuine.

### R37 — thread 4983002823 (Min, k357c): resolvable lookalike for the single-static root

**Spec (verbatim):** "Once the import binds `jakarta` to
`Holder357c.jakarta`, `@jakarta.enterprise.inject.Produces` cannot
resolve: the imported type has no `enterprise` member. A zero-fact
assertion on invalid source does not establish that the adapter
rejects a valid non-CDI annotation. Give the imported `jakarta` type
the same nested `enterprise.inject.Produces` chain as the
ordinary-import fixture. Assert the rejection at the producer
predicate as well as at the fact layer."

**Fix (test pin):** k357's `Holder357c.jakarta` becomes the nested
chain (`public static class enterprise { public static class inject
{ public @interface Produces { } } }`, mirroring `other/jakarta.java`);
k357c adds the helper-level producer-predicate assertion
(`assertFalse(cdiProducerAnnotation(...))`) beside the fact-layer
zero-count.

### Round-4 TDD sequencing

- RED_340_CR4_1: cells k358-k363 + k364 arms (all observed RED
  pre-fix at the probe-documented lines) + the sanctioned test pins
  R34-R37 + the K345 fixture edit (R32) — one commit, test-only.
- GREEN_340_CR4_1..n: R26/R32 (the shared wildcardSimpleNameAdmitted
  parameterization + veto/eligibility arms), R27/R28/R29/R30 (the
  dedicated constructor scan + record canonical), R31 (jakarta-only
  consult), R33 (the masked backward scan) — minimal per-finding
  commits.
- REFACTOR/EVIDENCE per the house gates; PMD placements receipted.

### Round-4 coverage map (results filled before push)

| # | requirement | location | probe/evidence | observed result |
|---|---|---|---|---|
| R26 | wildcard @VetoedProducer veto honored, unshadowed only; same-named different type must not veto; dual-wildcard = honor (decline) | ArcVetoScanning.isArcVetoedProducerMethod wildcard arm → MintArbitration.wildcardSimpleNameAdmitted (69b69f99) | k358 RED (85002c02: both wildcard arms 1 fact) → GREEN; Host358b member-namesake control 1 fact; DualWildcard358 arm | k358 green @ 69b69f99; k352/k355/k356 regression cells green (byte-identical delegates) |
| R27a | column-zero package-private ctors recognized; owner admitted only when ctors satisfy ArC rules; implicit no-arg kept | ArcVetoScanning.arcConstructorEligible → TextLayer13.ownerConstructorDeclarations (7fe695b9) | k359 RED (eligible=true pre-fix) → assertFalse | k359 green @ 7fe695b9; k345 implicit/explicit/single-plain arms green |
| R27b | `$`-containing declared ctor names | same (Pattern.quote(TypeInfo.name()), 7fe695b9) | k359 Factory$359 RED → assertFalse; Solo$359 single-plain assertTrue | green @ 7fe695b9 |
| R27c | unresolvable owner fails closed | arcConstructorEligible owner resolution (7fe695b9) | SCRATCH PROBE (deleted pre-commit): top-level `Repo$X` + nested `Repo.X` both rendering `demo.Repo$X`, queried through both files | eligible=false from BOTH files (the K147 duplicate-render fail-closed), probe run 2026-12-18 |
| R27d | newline-boundary guard: line-split return-type/keyword/alloc shapes rejected | TextLayer13.boundaryPrecedesRealDeclaration (7fe695b9) | SCRATCH PROBE: `void`⏎`Split(Widget w)` + `Split(int n)` — counted-as-ctor would give 2 plain (false), rejected gives 1 plain (true) | eligible=true (the split shape NOT counted — discriminating), probe run 2026-12-18 |
| R28 | record canonical counted once (implicit/compact/explicit); canonical-only record passes non-strict | arcConstructorEligible record arm (7fe695b9) | k360 RED (Overload360 eligible=true pre-fix) → assertFalse; Solo360/Zero360/Compact360 assertTrue; SCRATCH PROBE: record implementing Comparable with the component list split across lines + overload → false | k360 green @ 7fe695b9; Imp360 probe false |
| R29 | invocation statements never count; keep no-arg + generic positives | the `{`+member-depth requirements (7fe695b9) | k361 RED (phantom no-arg, probe-observed METHOD token=SPACE match) → assertFalse; NoArg361 assertTrue; k354 Generic/Bounded arms green | green @ 7fe695b9 |
| R30 | comment-only params = zero args; `Factory()` + two-parameterized controls kept | gate's stripComments before isBlank (7fe695b9) | k362 RED (3 plain pre-fix) → assertTrue; Plain362 assertFalse | green @ 7fe695b9 |
| R31 | javax.Inject not an ArC injection ctor; shared row untouched; jakarta positive kept | jakarta-only canonical consult (69e79d45) | k363 RED (row consult admitted javax) → assertFalse; k354 Inject354 green | green @ 69e79d45 |
| R32 | wildcard jakarta @Inject recognized for ELIGIBILITY only; mint stays registry-only; foreign namesake rejected | gate wildcard arm + K345 fixture edit (69e79d45) | k345 InjectCtor345 RED under the wildcard fixture (3 plain) → assertTrue; Shadowed345c assertFalse; mint sites untouched (k352c registry-path control green) | green @ 69e79d45 |
| R33 | annotation-arg braces don't terminate the backward header scan; public AND private preserved | MintArbitration.staticImportableMemberType masked scan (3c1fc296) | k364 RED: public arm 1 fact pre-fix → 0; private arm 0 pre-fix → 1 (both flipped) | green @ 3c1fc296; k349/k350/k356/k357 family green |
| R34 | importedTypes contains the full normalized 200-dot name | k347 pin (85002c02) | pin green; a dropout would empty the list and fail it | green @ 85002c02 |
| R35 | both Inner352 caller forms rejected | k352 pin (85002c02) | pin green | green @ 85002c02 |
| R36 | Holder356p gains `public static int Inject = 1;` | k356 fixture edit (85002c02) | Host356n admits via the genuine field-form | green @ 85002c02 |
| R37 | Holder357c.jakarta gets the nested chain; predicate + fact assertions | k357c fixture + helper assertion (85002c02) | cdiProducerAnnotation false at the make site; 0 facts | green @ 85002c02 |

Additional probe receipts (the R27 throws-clause boundary): a
`throws`-clause constructor beside a plain one → 2 plain, ineligible
(scratch probe, deleted pre-commit). Residuals registered this round:
nested-generic type-parameter bounds (`<T extends Comparable<? super
T>>`) exceed the single-level `<[^>{}]+>` house bound METHOD itself
carries (pre-existing, receipted); an invalid record canonical
name-mismatch counts the implicit twin (over-decline, safe
direction).

### Round-4 review records (self-performed at full depth — the
### subagent-depth-limit deviation, REVIEW_340_CR1_1 precedent)

Plan review: verified the sibling sweeps (wildcard-binding decisions
= cdiProducerAnnotation + wildcardMarkerAdmitted/wildcardResourceAdmitted
+ canonicalAmbiguity's three consumers + the ladder channel — all
swept or parameterized; backward `;{}` scans = typeAnnotationBlock
(already masked) + staticImportableMemberType (fixed) + memberHeader
(RECEIPTED not-manifestable: its consumers classify initializer
blocks and no legal initializer header puts load-bearing tokens
before an annotation argument)); verified maskAnnotationArguments is
1:1 length-preserving (R33 offsets); verified the member-depth check
structurally rejects the record/class-header false matches.

Post-implementation + fresh-eyes pass over the cumulative diff
(37918cc4..094b8901, re-reading both bot fields per thread):

1. Regex complexity: the three new patterns are single-pass linear
   (bounded {0,31} annotation/modifier groups; single-class `[^)]*`
   and `[^{;]+` captures; no nested quantifiers over one class);
   rejected shapes exercised by the probe cells (0.07s).
2. Data integrity: the K147 duplicate-render owner fails closed
   (probed both files); the eager jakarta consult is pure-textual
   waste on the no-arg arm, no behavior change (REFACTOR receipt);
   offsets across declarationMaskedSource/structuralSource/source
   are 1:1 by construction.
3. Sibling patterns: METHOD untouched (~15 consumers unaffected);
   extractConstructors untouched (K119 countsMatch preserved);
   memberHeader receipted above.
4. Stale prose: arcConstructorEligible + memberIsConstructorShaped
   (superseded note) + wildcardMarkerAdmitted + canonicalAmbiguity
   javadocs rewritten; the edited cells' javadocs updated in the RED
   commit.
5. Test hygiene: every new cell observed RED pre-fix or pins a
   discriminating control (k358's Host358b in-root positive proves
   the root emits — the 0-fact arms are veto-driven, not
   javac-suppressed); no save/restore state, no leak pins.
6. Loop-shape check: no new Major-class defect; the constructor-gate
   fixes closed their class without spawning same-class edges (the
   two registered residuals are pre-existing house shapes or
   invalid-source over-declines). No split recommendation.

Gates (exit codes, 2026-12-18): `make adapter-test` 0 under the
pinned Temurin 17.0.21.1 (2407 tests, 0 failures; the machine-JDK-27
run reproduced ONLY the documented WildcardBinaryUniverseTest
artifact), `make java-lint` 0 (zero findings after the
NPath-forced REFACTOR_340_CR4_1), `make adapter-coverage` 0 (floor
met, "All coverage checks have been met").

Stale-prose audit list (updated as the diff lands): the
arcConstructorEligible javadoc (round-3 "registry Inject-row consult"
sentence → jakarta-only + wildcard arms; the "methods(file)" sentence
→ the dedicated scan), memberIsConstructorShaped javadoc (deleted with
the helper), wildcardMarkerAdmitted javadoc (parameterization note),
the k345/k352/k356/k357 cell javadocs (fixture edits), the
AnnotationSurfaceWildcard.canonicalAmbiguity javadoc (set-parameterized
core note).

