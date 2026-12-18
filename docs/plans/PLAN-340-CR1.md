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
apply the ArC rule: eligible iff (no constructor-shaped member with
parameters — implicit or explicit no-arg) OR (≥1 ctor carrying a
canonical `@Inject`) OR (exactly 1 ctor, unannotated). Consulted in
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
(ignorable INTERIOR of the final segment — valid Java per JLS 3.3);
Mid198: `import jakarta.enter\u200Cprise.inject.Produces;`; NegControl198
control: declare `other/Produces\u0301.java` (real annotation type) and
`import other.Produces\u0301;` — with R7's `\p{M}` widening the line is
CAPTURED, normalized with U+0301 intact → a DIFFERENT type → no veto →
still admits through the wildcard (the substantive-suffix decline
exercised at the Unicode boundary instead of via a letter suffix).
K204 Host204: `import jakarta.inject\u200C.*;` (U+200C before the `.`
— stripped by JLS 3.3, the on-demand body normalizes to
`jakarta.inject.*`). Update the stale prose in the K198/K204 javadocs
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

## Coverage map (requirement | location | probe/evidence | observed result — filled before push)

| # | requirement | code location | probe/evidence | observed result |
|---|---|---|---|---|
| R1a | TextLayer05 continuation possessive | TextLayer05 CDI_PRODUCER_IMPORT | scratch timing probe (200 spaced dots, 2000 compact dots, ±`;`) | _blank until push_ |
| R1b | TextLayer06 on-demand continuation possessive | extractOnDemandImportPackages | same probe family | _blank_ |
| R1c | extractImportedNames sibling | TextLayer06:93 | receipt: already possessive + probe re-run | _blank_ |
| R1d | SINGLE_STATIC_IMPORT sibling | MintArbitration:78 | receipt: already possessive + probe re-run | _blank_ |
| R1e | spaced import still matched to `;` | both patterns | K201 cell + `import a . b . c . d ;` acceptance probe | _blank_ |
| R2a | wildcard @Resource field keeps ResourceDefault | JavacFrameworkQualifierFamilies.injectionQualifiers + field mint | RED cell k— (Spring component, `jakarta.annotation.*`) | _blank_ |
| R2b | wildcard @Resource setter keeps ResourceDefault | method mint | same cell's setter arm | _blank_ |
| R2c | single-type import control unchanged | existing WsQualifiedAnnotationNameTest cells | gate run | _blank_ |
| R2d | Inject/Autowired wildcard admits gain no ResourceDefault | mint flag is per-marker | k222 cell extension | _blank_ |
| R2e | explicit name + abstention preserved | `Resource:` guard untouched | existing cells + new control | _blank_ |
| R3 | @Carrier(@Produces) not producer evidence | TextLayer12.cdiProducerAnnotation | RED cell + K158/K148b green | _blank_ |
| R4a | static producer admits owner | FrameworkBeanScanning.producerEvidenceOwners | K148b RED→GREEN (exact names) | _blank_ |
| R4b | static INJECTION member still rejected | InjectionMemberScanning untouched | K158 cell | _blank_ |
| R5a | @VetoedProducer method grants no evidence | ArcVetoScanning.isArcVetoedProducerMethod | RED cell | _blank_ |
| R5b | sibling clean producer preserves evidence | same loop | RED cell second arm | _blank_ |
| R6a | two plain param ctors → no admission | new ctor-eligibility helper | RED cell | _blank_ |
| R6b | no-arg / single plain / @Inject ctor → admission | same | RED cell arms | _blank_ |
| R7a | `import café.Inject;` vetoes | widened classes | RED cell | _blank_ |
| R7b | `import static café.Outer.Inject;` vetoes | SINGLE_STATIC_IMPORT widening | RED cell | _blank_ |
| R7c | 65-dot compact recognized | `.` in static segment class | RED cell | _blank_ |
| R7d | over-limit import → fail-closed decline | ImportParseSafety dropout guard | RED cell (200 spaced dots) | _blank_ |
| R7e | `.*` distinction preserved | `*` stays out of single classes | k202/k202b/K222 cells | _blank_ |
| R7f | Produces\u0301 substantive suffix declines | normalize keeps \p{M} chars | R14 control cell | _blank_ |
| R8a | `p$tools` top-level namesake vetoes | TextLayer17.samePackageTypeCandidates | RED cell | _blank_ |
| R8b | `p.tools.Inject` not vetoed (subpackage) | exact package equality | RED cell | _blank_ |
| R8c | nested namesake not vetoed | nesting-from-declaration | RED cell | _blank_ |
| R9 | inherited member type in static import vetoes | holderMemberTypeCanBind + InheritedMemberNames | RED cell | _blank_ |
| R9b | field-only import stays non-shadowing | field-form arm | RED cell control | _blank_ |
| R10a | private member annotation does not veto | accessibility check in can-bind | RED cell | _blank_ |
| R10b | public static member annotation vetoes | same | RED cell control | _blank_ |
| R11 | single-static Produces shadow declines wildcard producer | TextLayer12 wildcard arm consult | RED cell | _blank_ |
| R11b | resolved static Produces field still admits | field-form arm | RED cell control | _blank_ |
| R11c | qualified Produces independent | canonical arm | RED cell control | _blank_ |
| R12 | K158 owner set asserted directly | FrameworkEntrypointFactsTest k158 | owner-set equals + valid anon allocation | _blank_ |
| R13 | K197 fixture competes with wildcard | k197 cell | 0-count with competing wildcard + mutation probe | _blank_ |
| R14a | K198 U+200C inside identifiers | k198 cell | new spellings green | _blank_ |
| R14b | K198 control Produces\u0301 | k198 NegControl | control admits through wildcard | _blank_ |
| R14c | K204 `jakarta.inject\u200C.*` | k204 cell | admit-control green | _blank_ |
| G1 | make adapter-test zero failures | gate | exit code 0 | _blank_ |
| G2 | make java-lint zero findings | gate | exit code 0 | _blank_ |
| G3 | make adapter-coverage floor met | gate | exit code 0 | _blank_ |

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
