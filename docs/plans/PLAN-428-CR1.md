# PLAN-428-CR1 — the S2a rework: the first CodeRabbit round, addressed at the pre-review tree

The rework of closed PR #450 per the owner direction: the tree at 406df50b
(this branch's baseline, plus two AGENTS.md commits) is the owner-ratified
pre-review state; the input findings are CodeRabbit's FIRST round on that
tree — review 6532137508 and its follow-up 6532306288 (both bodies and all
inline comments). The coderabbit-review-loop skill governs end to end.

## Budget (owner ruling, 2026-12-28, this session)

- Baseline RATIFIED as-is: 6,483 insertions / 588 deletions vs main
  (merge-base 3f49b034) — the owner-directed pre-review tree.
- Fix-batch ceiling: **+400 gross production+test lines** (the plan doc is
  excluded). PR ceiling ~7.5k gross.
- The line sum is checked at the plan stage and before every push. Past the
  ceiling is a STOP-and-escalate to the owner, never a finding to fix
  through.
- MEASUREMENT (round-1 NIT 9 — the exclusion set is explicit):
  `git diff --stat 3f49b034..HEAD -- src/main src/test` — production and
  test ONLY. AGENTS.md, docs/, and the lint-baseline config are outside
  the ceiling by the owner's ruling (the #376 net-code+test precedent).
  BASELINE UNDER THE MEASUREMENT COMMAND (round-2 NIT 10, measured at
  949a7562's parent): 6,282 insertions + 519 deletions = **6,801 gross**.
  The pre-push check is mechanical: the src-only gross must stay
  ≤ **7,201** (6,801 + 400).
- Projected fix batch after the round-2 fold: ~125-135 production +
  ~250 test (F2/F3 standalone cells run ~22-28 lines without a Usage
  file — cells that pass importer context through the predicate's own
  arguments need no Usage fixture; F1/F4 builders + assertion-only
  cells ≈ 80-90)
  ⇒ **~385 gross**. The round-1 blocker fixes (cells 6/7) are
  review-directed requirements and are never silently dropped to fit;
  past 400 the escalation fires.

## The OCR-gate determination (round-2 corrected; plan-reviewer: challenge this)

The OCR gate does not RUN for this round, by the owner's execution
directive (the five make gates + the CodeRabbit loop, stated in the
rework tasking and re-stated in the 2026-12-28 progress direction).
Round-1's "no `.opencodereview/` state exists" was FALSE — the state
directory exists and is LIVE INPUT:
- `.opencodereview/ensemble-exit-stamp` — the PRIOR loop's 4-run
  ensemble exit at fafb2ff0 (2026-12-28T03:33Z), verified an ancestor
  of this branch's HEAD: the prior OCR loop is CLOSED.
- `.opencodereview/review-receipts.md` — the owner-ruled hunk
  contracts BIND this plan's scope (the :4636 receipt below cites
  one); its registered residual "implementsNames escape-blind read …
  the facts-first kind-paired arm is the follow-up" is the receipt F4
  EXECUTES.
- `.opencodereview/waivers.json` — nine standing dispositions
  (S2b-1 seam booleans, textual-lane array/escape blindness) that
  apply to any re-derived finding on this slice's cells.
No ensemble pass runs at this round's push; the owner's five-gates
directive governs. This determination is owner-directed, recorded for
the plan review, and revocable by the owner at any checkpoint.

## The findings (carriers; both fields verbatim)

Four distinct findings, deduped across the two reviews (F3's body twin in
6532137508 and its inline thread in 6532306288 are one requirement set).
All four are Minor / Functional Correctness; all four are over-abstention
or false-admit edges on the sealed-admission lane. F4 is threadless
(body-only "Additional comments" in 6532137508).

### F1 — r5075303194, `WildcardBindingSuppliers.java:2185-2187`

Issue field:

> **Check superclass accessibility from the declaration scope, not the
> import scope.**
>
> A public `Outer.Child` can legally extend a private `Outer.Base`
> declared in the same top-level class. Private access is allowed within
> that enclosing top-level body. The reused import-accessibility helper
> rejects every private type, so the new gate rejects this valid
> superclass edge. ([docs.oracle.com](https://docs.oracle.com/javase/specs/jls/se17/html/jls-6.html))
>
> For `Child` with a private `Path` member, `onDemandSupplierPresent` now
> retains the supplier at Lines 1409–1410 instead of reaching the
> private-member exclusion. Keep the import-accessibility check for
> imported prefixes. Use a declaration-scope accessibility check for
> superclass edges, including same-enclosing-type access.

Prompt field:

> Update the superclass-edge gate near `prefixAccessibleToImporter` to use
> a declaration-scope accessibility check that permits private types
> accessible within the same enclosing top-level body. Keep
> `prefixAccessibleToImporter` for imported prefixes, and ensure
> `onDemandSupplierPresent` still excludes suppliers with a private
> `Path` member when this superclass check applies.

### F2 — r5075303210, `WildcardBindingUniverse.java:6153-6154`

Issue field:

> **Preserve literal `$` characters in permits matching.**
>
> Consider separate files declaring `sealed class Base permits p.C$X` and
> `final class C$X extends Base` in package `p`. The prefix has the
> identifier `C$X`, but this replacement produces `p.C.X`. Neither the
> simple-name alternative nor the package-relative alternative matches the
> qualified entry `p.C$X`. The new gate therefore rejects the permitted
> edge.
>
> Build the dotted spelling from the declaration identity, using the
> existing `dottedFormOf` logic. Convert nesting boundaries, not literal
> identifier characters. Java identifiers can contain `$`.
> ([docs.oracle.com](https://docs.oracle.com/javase/specs/jls/se17/html/jls-6.html))

Prompt field:

> Update the permits-matching prefix construction to use the existing
> dottedFormOf logic on the declaration identity instead of replacing
> every `$` in prefixType.declaredName(); convert nesting boundaries while
> preserving literal `$` characters in identifiers.

### F3 — r5075433023 (+ the 6532137508 body twin), `WildcardBindingUniverse.java:6160-6161`

Issue field (inline thread, the superset):

> **Cross-package `permits` entries never match.**
>
> The canonical spelling adds the package a second time. `prefixDotted`
> already starts with the package. For `q.Child`, `canonical` becomes
> `q.q.Child`, so the valid entry `q.Child` does not match. The supplier
> then loses its definite result for a legal hierarchy.
>
> ```java
> // Named module. Sealed type p.Base permits a subclass in package q.
> package p;
> public sealed class Base permits q.Child {}
>
> package q;
> public final class Child extends p.Base {}
> ```
>
> Build the canonical name from the declaration's dotted name without
> adding the package again. Keep the same-package checks unchanged.
> Module kind also matters. In an unnamed module, javac rejects a
> cross-package `permits` entry, so this shape must keep its current
> non-admitted result. Admit the qualified cross-package entry only when
> the sealed type is in a named module. Correct the Javadoc at lines
> 6037-6039 in the same change, because it describes the doubled spelling
> as canonical.

The 6532137508 body field (the twin, folded — its extra step-by-step
premises are the same site):

> `prefixType.declaredName()` already includes the package. For `p.Child`,
> `canonical` becomes `p.p.Child`, so a `permits p.Child` entry in a
> sealed type from package `q` never matches. The gate then rejects the
> hierarchy. This affects only named-module code, where the JLS allows
> cross-package `permits` entries.
>
> Do not fix this by changing `canonical` to `prefixDotted` alone. In an
> unnamed module, javac rejects a cross-package `permits` entry, and that
> change would admit it. Admit a cross-package entry only when the sealed
> type and the subtype are in the same named module. Until the scanner
> reads module status, keep rejecting cross-package entries.

Prompt field:

> Update the cross-package permits handling near prefixDotted to use the
> declaration's dotted name directly, without prepending prefixPkg; keep
> same-package checks unchanged. Admit qualified cross-package entries
> only when the sealed type is in a named module, preserving the current
> non-admitted result for unnamed modules. Correct the Javadoc describing
> the canonical spelling.

Both fields stand and agree: the construction is fixed AND cross-package
admission stays rejected until named-module status is modeled (the body
field's "Until the scanner reads module status, keep rejecting" sanctions
the interim fail-closed behavior; the named-module admission becomes a
REGISTERED RESIDUAL, not modeled here).

### F4 — threadless body finding, 6532137508 "Additional comments",
`WildcardBindingUniverse.java:5570-5572` (call sites :5277, :5307,
:5367, :5395)

Issue field:

> **Annotated `implements` entries are read as the wrong name on the
> textual path.**
>
> For `class Child extends Base implements @TypeUseMarker I`, the
> facts-based read yields `I`. The textual reread used by the sealed-edge
> checks yields `@TypeUseMarker I`. Resolution cannot match that token. A
> class prefix then treats the entry as undecidable and retains the
> supplier before the private-member exclusion runs. The result is
> over-abstention, not an unsafe admission.
>
> When the parse index owns the file, use the facts-derived, kind-paired
> names. Apply this to each textual `implementsNames(prefixType, …)` call
> on the prefix in the supplier sealed-edge checks:
> WildcardBindingUniverse.java:5277, :5307, :5367, and :5395. Interface
> prefixes must keep reading their extends list. Keep the textual fallback
> for files the index does not own.

Prompt field:

> Update the four textual `implementsNames(prefixType, …)` calls in the
> supplier sealed-edge checks to use the facts-derived, kind-paired names
> when the parse index owns the file; retain the textual fallback for
> files it does not own. Preserve the existing behavior of reading the
> extends list for interface prefixes.

## Verification against the current tree (all four reproduce)

- F1: `inheritedEdgeGatesValid` (WBS:2177) gates the superclass edge at
  :2185 through `prefixAccessibleToImporter` → `importableToImporter`
  ("private never" — WBS:348-364). A same-top-level-body private
  superclass is rejected; `onDemandSupplierPresent` retains at
  WBS:1409-1410 before the member exclusion at :1413.
- F2: `permitsEntryAdmitsSupertype` builds `prefixDotted =
  prefixType.declaredName().replace('$', '.')` (WBU:6153-6154) — mangles
  `C$X` → `C.X` in both directions (misses the legal entry; matches a
  legal entry naming a DIFFERENT nested type — a false DEFINITE).
- F3: `canonical = prefixPkg + "." + prefixDotted` (WBU:6160-6161) with
  `declaredName()` already package-qualified (TextLayer16:100-103) —
  dead for legal entries, and FALSELY MATCHES a permits entry naming a
  real distinct `p.p.Child` type (the collision false-admit). The javadoc
  at :6036-6043 describes the doubled spelling as canonical.
- F4: the four supplier sealed-edge sites call the textual
  `implementsNames` (WBU:5570+, `typeNames` keeps `@TypeUseMarker I` as
  one token); the facts reader `factsImplementsNames` (WBS:1983-1998)
  already yields the kind-paired `I` and is used facts-first by
  `hierarchyEdgesValid` itself (WBS:1735-1738) — the four deeper sites
  diverge from that discipline.

## Fix designs (minimal shapes; line-economy per Hard rule 8)

1. **F1**: in WBS, a package-private `superclassEdgeAccessible(resolved,
   prefixType)` used at :2185: true when the two declarations share the
   same top-level body — `sameTopLevelBody` compares (FILE identity,
   top-level declarationStart) pairs, NEVER name equality (round-2
   NIT 9: two files each declaring a class named `Outer` must not
   admit), walking the existing `innermostEnclosing` chain — JLS 6.6.1
   spans the whole top-level body; else the existing
   `prefixAccessibleToImporter(resolved.file(),
   resolved.declarationStart(), prefixType.file().packageName())`.
   Callers :128 and :1388 (imported-prefix gates) are NOT touched.
   RESIDUAL (receipted, review round 1): the IMPLICITLY-DECLARED-class
   top-level body (compact files, the java25 lane — JLS 7.3) has no
   top-level TypeInfo to anchor the walk (TextLayer16:104-116, the ic3
   family), so compact-file members fall to the import-scope fallback
   and RETAIN (over-abstention, the safe direction); registered with
   the ic3 residual family, follow-up on the java25 fixture lane.
2. **F2**: in WBU, a package-private `declarationInfoOf(ResolvedType)`
   that locates the TypeInfo by `declarationStart` (the :6137-6143 loop
   pattern, extracted), plus `dottedFormOf(ResolvedType)` reusing the
   existing `dottedFormOf(SourceFile, TypeInfo)` (already
   `$`-preserving, facts-first with the textual chain fallback).
   `permitsEntryAdmitsSupertype` uses it for `prefixDotted`. Fail-closed:
   an unlocated declaration keeps the current retention (the existing
   `prefixSimpleName == null` gate at :6144-6150 retains first).
3. **F3**: delete the malformed `canonical` arm (WBU:6160-6161,
   :6168) — after F2 the dotted arm already carries the well-formed
   package-qualified spelling, INSIDE the samePackage conjunction;
   cross-package entries keep rejecting (fail-closed, the unnamed-module
   javac behavior — probe P7). The named-module cross-package admission
   becomes a REGISTERED RESIDUAL (probe P8 establishes the legal shape;
   entry point for the follow-up: module-info.java presence detection —
   `SourceRootWalkSupport.java:60-63` and `JavacSourceSymbolIndex.java:454`
   both exclude it today). The javadoc at :6036-6043 is rewritten to the
   same-package-only contract + the residual.
4. **F4**: in WBU, a package-private
   `implementsNamesFactsFirst(prefixType, header)`:
   `parsedFactsAt(prefixType.file(), prefixType.declarationStart())` —
   when facts exist AND the kind is not INTERFACE, return the facts
   implements names (`WildcardBindingSuppliers.factsImplementsNames`
   widened private → package-private); otherwise the existing textual
   `implementsNames(prefixType, header)` (interface prefixes keep the
   extends read by construction — implementsNames switches the clause at
   :5596-5600). The four call sites (:5277, :5307, :5367, :5395) swap to
   the wrapper. PRE-RED scratch check (review round 1, NIT 12): confirm
   the textual slice retains an annotation-bearing implements entry
   before writing cell 10 (a `typeNames` read of `implements
   @TypeUseMarker I`), so cell 10's RED premise is observed, not assumed.
5. **F2 sibling sites** (the `$`-mangle class, swept): WBU:2784, :2998,
   :3743 build BOTH `superSimpleName` (the naive
   `lastIndexOf('$')`/`.` split — the exact hazard D01's receipt forbids
   at :6131-6135: a literal-`$` top-level name mis-splits) and
   `superDotted` from `declaredName()`. All three sites swap BOTH
   spellings to the `declarationInfoOf` lookup (`info.name()` for the
   simple name, `dottedFormOf(file, info)` for the dotted). The
   downstream identity compare (`siblingResolvesTo` :3015-3017:
   samePhysicalFile + declarationStart equality) already defends the
   false-attribution direction and is receipted as belt-and-braces —
   the fix removes the mangle at the source so the defense is never
   load-bearing. Fail-closed on a lookup miss, PER SITE (round-3
   major 3 — the polarity is explicit; a naive "exclude the sibling"
   implementation vacuously admits, the primary bug class):
   `everyNamingSiblingAdmits` → `return false` (retain);
   `siblingResolvesTo` → `return true` (the existing
   `matchedToken == null` fail-closed at :3001-3003);
   `permitsEntryIdentity` → `return null` (the :3725-3728 contract);
   `permitsEntryAdmitsSupertype` → the existing :6144-6150 retain.
   Out-of-scope receipts (corrected per review round 1, Major 6):
   - TextLayer18:187/:202 — a source `this`-qualifier tolerance whose
     literal-`$` simple names are rescued by the verbatim third arm at
     :196 (PLAN-318's per-site rationale, not a binary render).
   - InactiveWitnessTypes:120-121, QuartzJobRegistrationScanning:186-188,
     AttestationReverseChainComposition:220-222 (`normalize`'s
     `replace('$','.')` — the Composition class, per PLAN-318:529),
     ContainerSurface:87 — genuine binary-name renders where `$`→`.`
     is the correct discipline.
   - AdvisoryFactMentions:105 — a source dotted render with the same
     mangle exposure, OUTSIDE the sealed-admission lane (advisory
     mentions); registered as a sibling residual for the follow-up
     ledger, not fixed here (scope: the slice's hunk contracts).
   - TextLayer00:87-107 — the same class, prior-convicted and already
     registered on #264 (PLAN-318); that registration stands.
   - WBU:4636-4639 (`cyclicPairWithOccurrence`'s occurrence simple
     name) — the same naive-split class, false-not-cyclic over a
     literal-`$` occurrence (round-2 major 4). OUT OF SCOPE per the
     owner-ruled hunk contract (`.opencodereview/review-receipts.md`:
     the Universe cyclic/retry region is S2b-2's, #430); the correct
     spelling is already available to that slice via `declarationChain`
     (:4663-4670). REGISTERED on the residual ledger for #430.
   - InjectionMemberScanning:57 (round-2 NIT 13) — the naive-split
     class outside the sealed lane; registered on the sibling-residual
     ledger alongside AdvisoryFactMentions:105.

## Sibling sweeps + producer-input audits (b)

- **F1 callers of `prefixAccessibleToImporter`**: :128 (static-import
  kind lane — imported prefix, KEPT), :1388 (onDemandSupplierPresent
  imported-prefix gate, KEPT), :2185 (superclass edge, FIXED). No other
  caller applies import-scope accessibility to a superclass edge — the
  sweep is closed by the three-caller enumeration.
- **F1 producers**: `sameTopLevelBody` consumes `typeDeclarations` +
  the `innermostEnclosing` chain — both pre-existing readers already
  looped in production (`prefixAccessibleToImporter` :388-393 walks the
  same chain). Guard inputs (declarationStart identity) come from
  `resolveDotted`, the established resolution product.
- **F2/F3 producers**: `prefixDotted` consumes `dottedFormOf`
  (parsedFactsAt facts, or the TypeInfo chain — both pre-existing);
  the permits entries come from `typeNames` over the comment-stripped,
  masked `superHeader` slice (the REGISTERED textual residual lane —
  unchanged by this fix). `dropPackagePrefix` boundary behavior on the
  corrected `$`-bearing dotted form is covered by cell 4/5/9 fixtures
  (single-char package `p`, the `p.p.Child` overlap).
- **F4 producers**: the wrapper consumes `parsedFactsAt` +
  `factsImplementsNames` (the #399 entry model). Non-extractable entries
  (wildcard/array-bearing) vanish from the facts names list — the
  never-admitted family is gated UPSTREAM by the shape gates
  (`implementsWildcardPresent` inside `prefixClauseShapeRejects`,
  WBS:1741) before the four sites are reachable; the existing cells
  `wildcardArgumentImplementsEntryRetains` /
  `wildcardArgumentExtendsEntryRetains` /
  `wildcardArgumentBackEdgeRetains` MUST stay green (they are the
  regression pins for this audit).

## Probes (c) — pinned Temurin 17.0.21.1+2, fixtures outside the tree

Probe dir: `/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/s2a-rework-probes/`.
Every use case / hypothetical / "should" in either field maps to a probe
row or a fact-cited NA:

All probes RUN under the pinned Temurin 17.0.21.1+2 (probe dir
`.../T/opencode/s2a-rework-probes/`, receipts in the commit message).

| id | shape | observed |
|----|-------|----------|
| P1 | `class Outer { private static class Base {} public static class Child extends Base {} }` | exit 0 (JLS 6.6.1) |
| P2 | `public class Holder { private static class Base {} }` + other top-level/file `class Child extends Holder.Base {}` | exit 1: "Base has private access in Holder" |
| P2b | SAME-FILE variant (cell 2's discriminating shape): one file `public class Holder { private static class Base {} }` + `class OtherTop { static class ChildX extends Holder.Base {} }` | exit 1: "Base has private access in Holder" — run in round 2, receipts cell 2's same-file premise |
| P3 | `class Outer { static class Mid { private static class Base {} } static class Child extends Mid.Base {} }` | exit 0 (whole top-level body) |
| P4 | pkg p: `sealed class Base permits p.C$X {}` + `final class C$X extends Base {}` | exit 0 (F2's own example; the literal-$ qualified entry is legal) |
| P5a | pkg p: `sealed class Base permits p.C.X {}` + nested `C.X extends Base` | exit 0 (the nested dotted spelling is legal) |
| P5b | pkg p: `sealed class Base permits p.C.X {}` (C.X extends Base) + `final class C$X extends Base {}` | exit 1: "duplicate class: p.C.X" — the top-level `C$X` and nested `C.X` collide on binary names; the fixture is error-typed, and today's gate ADMITS it (the mangled `p.C.X` matches the entry) — the conflation false-DEFINITE, pinned by cell 5 |
| P5c | pkg p: `sealed class Base permits p.C$X {}` + nested `C.X extends Base` | exit 1: "cannot find symbol: class C$X" — the $-render names only literal-$ classes; nested classes' qualified spelling is dotted-ONLY, so the fix's arm set (dotted, no binary render) is complete and today's no-match for this shape is correct |
| P6 | one file: `sealed class S$up {}` + `final class Holder extends S$up {}` (permits omitted, inferred) | exit 0 — the two-declaration pair's LEGALITY receipt (round-2 NIT 11); the shape itself is vacuously green at the gate (round-1 blocker 1) and cell 6's fixture is P6b's three-declaration shape |
| P6b | one file: `sealed class S$up {}` + `final class Holder extends S$up {}` + a PLAIN `class Sib extends S$up {}` | exit 1: "sealed, non-sealed or final modifiers expected" on Sib — the cell-6 premise, verbatim |
| P7 | unnamed module: pkg p `public sealed class Base permits q.Child {}` + pkg q `public final class Child extends p.Base {}` | exit 1: "class Base in unnamed module cannot extend a sealed class in a different package" — the F3 fail-closed premise, verbatim |
| P8 | P7 + `module-info.java` (`exports p; exports q;`) | exit 0 (named module — the residual's legal shape) |
| P9 | pkg p: `class p { static class Child {} }` + `public sealed class Base permits p.p.Child {}` + `public final class Child extends Base {}` | exit 1: "cannot find symbol: class p" + "invalid permits clause" — the top-level Child is not permitted; today's gate ADMITS it via the malformed canonical (`p.p.Child` == entry) — the collision false-DEFINITE, pinned by cell 9 |
| P10 | `@Target(TYPE_USE) @interface TypeUseMarker {}` + `class Child extends Base implements @TypeUseMarker I {}` | exit 0 — the annotation must carry `@Target(ElementType.TYPE_USE)` (a bare `@interface` is declaration-only and javac-rejects the type-use position); the cell fixtures carry the @Target form |
| P11 | F4's "the facts read yields I" | pinned by cell 10's RED→GREEN (adapter behavior, not a javac fact); the PRE-RED scratch check (fix design §4) observes the textual token first |
| P12 | default package: `sealed class Base permits C$X {}` + `final class C$X extends Base {}` | exit 0 (the blank-package boundary after the canonical arm's deletion — probe-only receipt: the deletion moves the blank-package arm onto `samePackage && entry.equals(prefixDotted)`, behavior-identical since `"".equals("")` holds; no pinning cell, round-3 minor 7) |
| NA-1 | F2's "use the existing dottedFormOf logic" | design constraint satisfied by reuse (fix design §2); no probe distinguishes reuse-vs-reimplementation |
| NA-2 | F4's "keep the textual fallback for files the index does not own" | the wrapper's null-facts branch IS the fallback (`implementsNamesFactsFirst`); the registered textual-fallback residual class (escaped keywords, the mangled-annotation lane) is out of scope by the finding's own instruction |
| NA-3 | F3's "keep same-package checks unchanged" | the samePackage conjunction and its three arms are untouched (fix design §3); existing same-package cells + cell 4's qualified-entry admit pin them |

## Stale-prose audit (d)

- WBU:6036-6043 javadoc — REWRITTEN (the "CANONICAL qualified spelling
  (prefixPkg + "." + prefixDotted) always matches" claim becomes false;
  states the same-package-only contract and the named-module residual).
- WBU:6151-6152 comment ("the dotted form ($-joins become dots)") —
  rewritten to the dottedFormOf contract ($ preserved, nesting joins dotted).
- WBU:6131-6135 (round-2 minor 5) — the D01 comment ("the last-$/.
  split is the LOOKUP-FAILURE fallback ONLY") goes stale when the loop
  is extracted into `declarationInfoOf` and the naive splits are
  deleted from the sibling sites; rewritten to the extraction's
  contract.
- WBU:5547-5550 (round-2 minor 5) — the REGISTERED RESIDUAL on
  `implementsNames` ("the feeding read is still TEXTUAL") becomes
  partially false once four callers feed facts-first; rescoped to the
  FALLBACK and INTERFACE arms only.
- WBS:2165-2176 javadoc on `inheritedEdgeGatesValid` ("wired against the
  PREFIX's package for accessibility … the amendment-1 discipline") —
  becomes partially false once the same-top-level-body arm lands
  (round-1 Major 8): rewritten to the declaration-scope-first contract.
- WBS:2182-2184 comments (the R15-3 import-scope wording) — rewritten to
  the declaration-scope arm + the import fallback.
- The four F4 sites' surrounding comments — checked for "textual reread"
  claims made stale by the swap.
- New comments state only probe-verified invariants; no round numbers,
  thread refs, or provenance (saga-detector discipline; the detector runs
  over the fix batch's added lines before every push).

## Coverage map (e) — one row per discrete requirement

Location/result filled after implementation, before the push.

| req | requirement (source) | code location | probe / evidence | observed |
|-----|----------------------|---------------|------------------|----------|
| R1 | private superclass in the same top-level body admits (F1 issue) | WBS superclassEdgeAccessible | P1, P3; cell 1 | RED at d9fee071 (retains), green at cd9e7080 |
| R2 | imported-prefix gates keep prefixAccessibleToImporter (F1 prompt) | WBS:128, :1388 untouched | fact-cited: sites not edited | WBS:128/:1451 untouched in the bca1fce6..HEAD diff (the conformance charter) |
| R3 | private `Path` member still excluded when the edge admits (F1 prompt) | WBS onDemandSupplierPresent flow | cell 3 | RED at d9fee071 (retains at the edge), excluded at cd9e7080 |
| R4 | private superclass outside the top-level body still rejects (F1) | WBS superclassEdgeAccessible fallback | P2; cell 2 | guard green at base and HEAD (P2b's same-file receipt) |
| R5 | literal-`$` identifier permits entry admits (F2 issue) | WBU:6153 via dottedFormOf | P4; cell 4 | RED at d9fee071, green at cd9e7080 (through the identity lane) |
| R6 | the mangled conflation never admits (F2, both directions) | WBU:6163-6167 arms | P5a/P5b; cell 5 | RED at d9fee071 (false admit), retained at cd9e7080 |
| R7a | the `$`-mangle sibling sites :2784/:2998 fixed, not just the flagged site (sweep) | WBU:2779-2798 via declarationInfoOf | P6b; cell 6 | RED at d9fee071 (vacuous admit), retained at cd9e7080 |
| R7b | the `$`-mangle identity site :3743 fixed (explicit-permits lane) | WBU:3738-3743 via declarationInfoOf | cell 7 | RED at d9fee071 (identity-lane retain), green at cd9e7080 |
| R19 | the naive `lastIndexOf('$')` simple-name splits fixed at source; the identity-compare defense receipted (round-1 Major 3) | WBU:2779-2783, :2995-2997, :3738-3742 | cell 6; receipt: `siblingResolvesTo` :3015-3017 | the splits replaced by declarationInfoOf at b1c05a6e; the defense receipted |
| R20 | the implicit-class top-level body divergence receipted, fail-safe direction stated (round-1 Major 4) | WBS sameTopLevelBody fallback | fact-cited NA: TextLayer16:104-116 (ic3); retain, never false-admit; java25-lane residual | the fallback receipted (the conformance charter); the residual registered |
| R8 | construction reuses the existing dottedFormOf (F2 prompt) | WBU dottedFormOf overload | fact-cited: reuse (NA-1) | dottedFormOf(file, info) at all four sites (the conformance charter) |
| R9 | canonical built without doubling the package (F3 issue) | WBU:6160-6161 deleted | P7 premise; cells 4/8/9 (cell 7 is the :3387 identity lane and does not pin the canonical arm) | canonical arm deleted at b1c05a6e; cells 4/8/9 green at cd9e7080 |
| R10 | cross-package entries keep rejecting in unnamed modules (F3 both fields) | WBU samePackage conjunction | P7; cell 8 | guard green pre/post repair; the repaired fixture pins the entry match (R27) |
| R11 | named-module cross-package admission registered as residual (F3) | javadoc + PR residual register | P8 | the residual registered in the matcher javadoc + the PR body |
| R12 | javadoc at :6037-6039 corrected (F3 issue) | WBU:6036-6043 | stale-prose audit row | rewritten at b1c05a6e (the conformance charter verified) |
| R13 | same-package checks unchanged (F3 prompt) | WBU:6163-6167 | NA-3; existing cells green | the three anyMatch arms untouched; the suite green at cd9e7080 |
| R14 | facts-derived kind-paired implements names at the four sites (F4) | WBU wrapper + 4 sites | P10; cell 10 (cross-file layout, the :5307 arm); the :5277/:5367/:5395 swaps verified in the plan-conformance review against the finding's four-site list (round-4 minor 2: all three named so the checklist cannot skip :5367; three of the four swaps carry no behavioral pin — existing cells exercise those arms only with unannotated entries — receipted under the line-economy fold) | RED at d9fee071, green at cd9e7080; all four sites swapped (no fifth caller) |
| R15 | interface prefixes keep the extends read (F4 both fields) | wrapper's interface branch | fact-cited NA: WBU:5596-5600 + the wrapper branch + the finding's own instruction; behavioral pin: the existing q17ba cell (ODSR:1303-1329) exercises the interface-prefix extends read and must stay green | q17ba green at cd9e7080 (the suite) |
| R16 | textual fallback preserved for unowned files (F4 prompt) | wrapper's null-facts branch | NA-2 | the wrapper's null-facts branch (the conformance charter) |
| R17 | admit the valid hierarchy, then exclude the private member (F4 expected) | the lane flow | cell 11 | RED at d9fee071 (retains at the edge), excluded at cd9e7080 |
| R18 | the #399 never-admitted family unregressed (producer audit) | upstream shape gates | existing wildcard/array cells green | ODSR:2561/:2658/:2689 green at cd9e7080 |

## Cells (11 + shared builders), `WildcardOnDemandSupplierRungTest`

Cell families share fixture builders (the round-1 line-economy fold: the
measured per-cell cost is ~31-34 lines standalone; a shared builder drops
each cell to ~15-22). Zero edits to existing tests.

**F1 family — one builder writes the fixture file (package p,
round-2 minor 8; no Usage file — the predicate calls take the
importer package directly):**
`p/Outer.java` = `public class Outer { private static class Base {}
public static class Child extends Base { private @interface Path {} } }`
+ the SAME-FILE sibling top-level `class OtherTop { public static class
ChildX extends Outer.Base {} }` (round-1 major 7). The cells' dotted
args are `p.Outer.Child` / `p.Outer.Base` / `p.OtherTop.ChildX` —
`resolveDotted` matches `dottedFormOf`'s dotted spellings, never `$`.

1. `privateSuperclassSameTopLevelBodyAdmits` — RED.
   `inheritedGatesAdmit(p.Outer.Child, p.Outer.Base)` true (the
   nested-depth variant rides the same walk; P1/P3 receipts).
2. `privateSuperclassSameFileSiblingTopLevelBodyRetains` — guard, and the
   discriminating shape is SAME-FILE/different-top-level (a naive
   same-file `sameTopLevelBody` mis-implementation fails exactly here;
   round-1 Major 7). `inheritedGatesAdmit(p.OtherTop.ChildX,
   p.Outer.Base)` false (P2b's same-file receipt: "Base has private
   access in Holder").
3. `privateSuperclassEdgeAdmitsPathMemberExcluded` — RED. Direct
   `onDemandSupplierPresent` call (round-3 minor 5: the 6-arg form
   takes the importer's SourceFile — pass the fixture's own file —
   with `staticRequired=false`; the asserted return is `false` =
   excluded, `true` = retain, polarity verified against the
   :1388-1392 retain arms) on Child with the private `Path` member →
   excluded (the CR :1409-1410 flow; R3).

**F2/F3 family — standalone fixtures (each isolates one site):**

4. `literalDollarPermitsEntryAdmits` — RED. CROSS-FILE (round-2
   blocker 1: the :6153-6168 mangle fires only through the cross-file
   callers at :5303/:5974; a same-file fixture routes through
   permitsListAdmits' already-`$`-preserving entry side and is vacuously
   green): `p/Base.java` = `public sealed class Base permits p.C$X {}`,
   `p/C$X.java` = `public final class C$X extends Base {}` — separate
   files of package p (F2's own "separate files" instruction).
   `hierarchyAdmits(p.C$X)` true.
5. `nestedDottedEntryNeverAdmitsLiteralDollarPrefix` — RED (today's
   false DEFINITE). CROSS-FILE for the same reason. P5b's shape;
   `hierarchyAdmits(p.C$X)` false over the duplicate-class error-typed
   source (the collision fires across files in one compilation).
6. `plainSiblingOverLiteralDollarSealedSuperclassRetains` — RED (today's
   false DEFINITE). The ROUND-1 REDESIGN (blocker 1), DEFAULT PACKAGE
   pinned (round-3 minor 6 — the `up`/`S.up` spellings; the cell's
   dotted arg is `Holder`): THREE declarations
   in one CU — `sealed class S$up {}` + `final class Holder extends S$up
   {}` + a PLAIN `class Sib extends S$up {}`. Today the naive
   `superSimpleName`=`up` and the mangled `superDotted`=`S.up` both miss
   Sib's token `S$up` (the sweep excludes Sib, vacuously admits over the
   javac-rejected CU); post-fix the token matches via the
   `declarationInfoOf` spellings, Sib fails the modifier predicate, the
   sweep retains. `hierarchyAdmits(Holder)` false. P6b receipts javac's
   error.
7. `literalDollarSealedSuperclassExplicitPermitsAdmits` — RED (today's
   over-retention). ROUND-1 ADDITION (blocker 2), ROUND-3 ROUTE FIX
   (blocker 1: the identity lane is SAME-FILE only —
   `sealedPermitsOccurrence` hard-returns true for cross-file at
   WBU:2275-2277, and a cross-file fixture admits today through the
   unmangled prefix-side matcher, making the cell vacuously green):
   ONE compilation unit, `p/B$ase.java` = `public sealed class B$ase
   permits Holder {}` + `final class Holder extends B$ase {}` (Holder
   package-private — one public top-level per file; the extends clause
   UNQUALIFIED — a qualified `extends p.B$ase` would match the
   already-`$`-preserving `declaredName` spelling today and not be
   RED). The route :5386 → `sealedPermitsOccurrence` →
   `permitsListAdmits` :2328 → `permitsEntryIdentity` :3741-3743 →
   `permitsEntryValidatedIdentity`'s `entriesNameSpellings` mangles the
   SUPERCLASS's spellings today (`ase`/`p.B.ase`), missing Holder's
   token `B$ase`; post-fix it admits. `hierarchyAdmits(p.Holder)` true.
   This is the ONLY cell routing through :3743 (R7b), and the same-file
   shape is also the budget-cheaper correction (the walk-lane
   alternative needs a Usage-file harness, ~+30-50 lines).
8. `crossPackagePermitsEntryRetainsUnnamedModule` — guard. P7's shape;
   `hierarchyAdmits(q.Child)` false (R10).
9. `doubledPackageCollisionEntryRetains` — RED (today's false DEFINITE).
   CROSS-FILE. P9's shape; `hierarchyAdmits(p.Child)` false over the
   invalid-permits source (R9's delete-must-not-admit edge).

**F4 family — one builder writes the annotated-implements root
(CROSS-FILE layout, round-3 major 2 — the firing arm is :5307, the
implements half of the :5304 cross-file consult; :5367 is the
same-file NON-SEALED branch and unreachable for this shape):**
`p/Base.java` = `public sealed class Base permits Child {}` +
`@Target(TYPE_USE) @interface TypeUseMarker {}` + `public interface I
{}`; `p/Child.java` = `public final class Child extends Base
implements @TypeUseMarker I {}` (P10's receipt: the bare `@interface`
is declaration-only and javac-rejects the type-use position; Child is
`final` so the sealed-superclass modifier holds). The source is LEGAL
Java (round-2 NIT 12) — the defect is the ADAPTER's textual reread,
which is the cell's point; cell 11's variant adds the private `Path`
member to Child.

10. `annotatedImplementsFactsAdmits` — RED. `hierarchyAdmits(Child)` true
    (the four WBU sites' facts-first swap; R14).
11. `annotatedImplementsPrivateMemberStillExcluded` — RED. Direct
    `onDemandSupplierPresent` (cell 3's call spec: the fixture's own
    file as the importer, `staticRequired=false`, assert `false` =
    excluded) → excluded (R17, the F4 lane mirror of cell 3).

**Trimmed to a fact-cited NA (the budget fold):** the
interface-prefix guard (former cell 12) — R15 cites WBU:5596-5600 (the
extends-clause switch `implementsNames` performs for interface prefixes)
+ the wrapper's interface branch (which routes interface prefixes to
that untouched textual read) + the finding's own instruction
("Interface prefixes must keep reading their extends list"). The
annotated-extends-over-interface retain is the registered
textual-fallback residual class.

Expected RED set at the base tree: 1, 3, 4, 5, 6, 7, 9, 10, 11.
Guards green at base: 2, 8.

## TDD commit plan

1. `RED_428_CR1` — the cells above; record the failing set (expected
   RED: 1, 3, 4, 5, 6, 7, 9, 10, 11; guards 2, 8 green at base).
2. `GREEN_428_CR1` — the minimal fix family (fix designs §1-§5).
3. `REFACTOR_428_CR1` — behavior-identical: consolidate the repeated
   find-TypeInfo-by-declarationStart pattern (the :6137 loop and the new
   overload) into one helper, if GREEN leaves it duplicated; proof =
   the same 11 cells green after each step.
4. `EVIDENCE_428_CR1` — the five gates, the lint-baseline re-derivation,
   the probe receipts, the coverage-map fill.

## Pre-push topology + gates

- Fan-out over the CUMULATIVE diff (3f49b034..HEAD): (i) plan-conformance
  review; (ii) finding-grounded fresh-eyes pass (raw findings only, no
  plan) listing every unsatisfied requirement + new edges; (iii) the
  repo's risk lenses (false-DEFINITE direction, fixture validity,
  stale prose, test hygiene).
- Chained synthesis over the union; fix or escalate; loop.
- The five gates at the exact HEAD: `make adapter-test` (zero failures),
  `make java-lint` (zero findings; baseline re-derived),
  `make adapter-coverage` (85% floor), `make supply-chain-scan`,
  `make license-inventory`. Every probe above runs before the push —
  never dispositioned by inspection.
- The saga detector runs over every fix batch's added lines.
- Budget re-measured before the push:
  `git diff --stat 3f49b034..HEAD -- src/main src/test` must stay
  within baseline + 400.

## PR contract (Hard rule 4)

Contract-only body: what the slice does, the sealed-admission lane, the
four finding fixes, the residual register (named-module cross-package
permits; the textual-fallback lane). No methodology, no ledgers, no
round narration. Links issue #428. `@coderabbitai full review` after the
push; replies are one line per requirement (requirement → code location
→ pushed hash), threads never resolved by us.

## The preemption batch (owner ruling 2026-12-29: preempt in-slice; the ceiling moves 400 → ~482 measured)

The preemption charter (the closed PR's accumulated CR probe map) surfaced
two same-class findings anchoring on THIS tree's pre-existing cross-file
matcher. Both restated verbatim from the closed PR's inline threads.

### F5 — "Permits admission does not check every entry on the supplier
path" (Minor · Functional Correctness · Quick win)

Issue field:

> On the supplier path, a sealed superclass's `permits` list is admitted
> when any one entry matches the prefix. The other entries are never
> resolved. An unresolvable entry, such as `q.Missing` in `p.Base
> permits q.Child, q.Missing`, can leave the list invalid while the
> match on `q.Child` still returns true. The supplier then clears the
> member over that invalid hierarchy, where it should retain it.
>
> Validate every permits entry before the prefix match. Each entry must
> resolve to a direct subtype, and no two entries may resolve to the
> same declaration. Keep the single valid entry admitted. The occurrence
> lane already applies this check in `permitsListAdmits`. The supplier
> cross-file path needs the same check in `permitsEntryAdmitsSupertype`,
> for both the cross-package and same-package arms.

Prompt field:

> Update WildcardBindingUniverse.permitsEntryAdmitsSupertype to validate
> every entry in the sealed superclass's permits list before admitting a
> prefix match: each entry must resolve to a direct subtype, and entries
> must not resolve to the same declaration. Preserve admission when the
> list has one valid matching entry, and apply this validation in both
> cross-package and same-package arms, consistent with permitsListAdmits.

### F6 — "Check package and module locality for every permits entry"
(Minor · Functional Correctivity · Quick win)

Issue field:

> `permitsEntryAdmitsSupertype` applies the locality test only to the
> prefix. Other entries pass identity and accessibility checks without a
> package check. In an unnamed module, one cross-package entry makes the
> permits list invalid, but this return can still admit a same-package
> prefix as a definite subtype.
>
> For example, in separate files with no `module-info.java` at the
> shared root: `p/Base.java` = `public sealed class Base permits Child,
> q.Other {}`, `p/Child.java` = `final class Child extends Base {}`,
> `q/Other.java` = `public final class Other extends p.Base {}`. Here
> `Child` passes the `samePackage` short-circuit. `q.Other` is never
> checked for locality, so the list is admitted. javac rejects `q.Other`
> in this unnamed-module setup.
>
> Apply the same locality rule to each resolved permits entry, not only
> to the prefix. An entry in the sealed declaration's package is local.
> A cross-package entry is admissible only through the named-module gate
> in `permitsCrossPackageAdmissible`, with the entry on the same
> governing root. If any entry fails that rule, retain the whole list. A
> single-entry `permits Child` clause in the same package must stay
> admitted.

Prompt field:

> Update permitsEntryAdmitsSupertype to apply the locality rule to every
> resolved permits entry before admitting the list: same-package entries
> are local, while cross-package entries require permitsCrossPackage-
> Admissible to approve the named-module gate and shared governing root.
> If any entry fails, retain the whole list; keep same-package
> single-entry permits clauses admitted.

Both fields stand; the named-module gate (`permitsCrossPackageAdmissible`)
is the CLOSED tree's mechanism and does not exist here. The resolution
is THIS tree's F3 fail-closed ruling: a cross-package entry retains
(never admits) until module status is modeled — the shared registered
residual. The locality rule therefore reads: every entry's resolved
candidate must share the sealed declaration's package; a cross-package
MATCHED candidate rejects (fail-closed), never a definite over the
javac-rejected list.

### Fix design §6 (minimal shapes; round-5 reworked)

1. **F5 (every-entry identity + dedup)**: in the matcher's tail
   (`permitsEntryAdmitsSupertype`), before the spelling anyMatch, loop
   every `permitted` entry through `permitsEntryIdentity` (same class,
   private access is fine) with the parameter mapping FAITHFULLY
   ANCHORED AT THE SEALED DECLARATION'S FILE (round-5 major 2: the
   permits clause lives in the SUPERCLASS's file; the loop passes
   `supertype.file()` as the `file` argument — `permitsEntrySources`
   roots the candidate universe there and the accessibility gate
   reads its package; `topLevelReading` is
   `entry.indexOf('.') >= 0 ? entry : (superPkg.isBlank() ? "" :
   superPkg + ".") + entry` — the isBlank guard copied verbatim from
   the :3410 shape, the blank-package boundary receipted below) and
   `enclosingRendersOf(supertype)` carries the nesting context. A null
   identity or a duplicate identity retains (the :3433-3435 reject
   precedent, now a fresh matcher-lane `resolvedIdentities` set).
   The single-entry `permits Child` clause stays admitted (the
   identity resolves; the anyMatch then matches).
2. **F6 (locality)**: NO new conjunct (round-5 major 3: the
   `permitsEntrySources` same-package filter (WBU:4385) already keeps
   cross-package candidates OUT of the identity lane — the conjunct
   was dead code). The F6 mechanism IS the every-entry loop: a
   cross-package entry (`q.Other`) finds no candidate in the
   superclass's same-package universe → identity null → the whole
   list retains. The anyMatch's `samePackage` conjunct stays as the
   spelling-side twin.
3. **Registered residual (round-5 blocker 1)**: a fully-valid nested
   `p.p.Child` entry beside a matching `Holder` — javac rejects the
   clause (the in-scope class `p` shadows the package reading,
   P9/P13's "cannot find symbol"), but the adapter's entry matcher
   resolves the entry (no JLS 6.5.2 scope-precedence model) and the
   list admits — a false-DEFINITE residual routed to the
   cross-package/name-resolution policy follow-up (FLPATH-5124
   family). Cell 12 therefore uses F5's canonical unresolvable shape
   (`q.Missing`), which the loop genuinely closes.

### Probes

| id | shape | observed |
|----|-------|----------|
| P13 | pkg p: `p/Base.java` = `public sealed class Base permits Holder, p.p.Child {}` + `p/p.java` (nested Child extends Base) + `p/Holder.java` = `public final class Holder extends Base {}` | exit 1: "cannot find symbol: class p" + "invalid permits clause" — the unresolvable entry invalidates the WHOLE clause; the prefix is not permitted; the pre-fix gate ADMITS (the anyMatch on Holder) — the false-DEFINITE premise, verified |
| P14 | F6's own example: `p/Base.java` = `public sealed class Base permits Child, q.Other {}` + `p/Child.java` + `q/Other.java`, no module-info | exit 1: "class Base in unnamed module cannot extend a sealed class in a different package" — the cross-package entry invalidates the whole list; the pre-fix gate admits Child as definite — the premise, verified |

### Cells (12-13, 16; cells 14-15 live in the F7 section below)

12. `unresolvableEntryBesideMatchRetains` — RED (today's false
    DEFINITE). F5's canonical shape (round-5 blocker 1: NOT the P13
    class-p shape — its nested entry resolves in the adapter's
    universe and the defect would survive): cross-file package p,
    `p/Base.java` = `public sealed class Base permits Holder,
    q.Missing {}` + `p/Holder.java` = `public final class Holder
    extends Base {}`; `hierarchyAdmits(p.Holder)` false (pre-fix the
    anyMatch on `Holder` admits; post-fix `q.Missing` resolves to
    nothing in the superclass's same-package universe → null →
    retain).
13. `crossPackageEntryInvalidatesWholeListRetains` — RED (today's
    false DEFINITE). P14's shape; `hierarchyAdmits(p.Child)` false
    (the entry `q.Other` finds no same-package candidate — the F6
    mechanism; the pre-fix anyMatch on `Child` admits).
16. `duplicateIdentityEntriesRetains` — RED (round-5 major 4: R22's
    dedup must be BEHAVIORALLY pinned — the occurrence lane's
    :3433-3435 precedent covers a different code path). Cross-file
    package p: `public sealed class Base permits Holder, p.Holder {}
    + `public final class Holder extends Base {}`; both spellings
    resolve to ONE declaration → the fresh matcher-lane
    `resolvedIdentities` set rejects (javac: "must not contain
    duplicates"); pre-fix the anyMatch on `Holder` admits → RED;
    `hierarchyAdmits(p.Holder)` false.
    Cell 8's guard repair (R27) and the F1-fixture receipt ride this
    same RED commit.

### Coverage rows

| req | requirement | code location | probe / evidence | observed |
|-----|-------------|---------------|------------------|----------|
| R21 | every entry resolves to a direct subtype before the prefix match (F5 both fields) | the matcher's every-entry loop | P13; cell 12 | RED at c7742212 (admits), retained at cd9e7080 |
| R22 | no two entries resolve to the same declaration (F5) | the loop's fresh matcher-lane identity dedup | cell 16 (behavioral pin; the :3433-3435 precedent is the occurrence lane's twin) | RED at c7742212, retained at cd9e7080 (cell 16) |
| R23 | the locality rule applies to every resolved entry (F6 issue) | the every-entry loop + the permitsEntrySources same-package universe (WBU:4385) — the mechanism, not a conjunct (round-5 major 3) | P14; cell 13 | RED at c7742212 (admits), retained at cd9e7080 |
| R24 | a single valid matching entry stays admitted (F5 prompt) | the loop + anyMatch conjunction | cell 4 green through the identity lane | green at cd9e7080 |
| R25 | same-package single-entry clauses stay admitted (F6 prompt) | unchanged anyMatch arms | existing same-package cells green | the suite green at cd9e7080 |
| R26 | the named-module admission stays the registered residual (F6 prompt's gate) | the fail-closed loop + the residual | P8; the F3 residual row | the residual registered (the javadoc + the PR body) |
| R26b | the P9 class-p shape (a fully-valid nested p.p.Child beside a match) registers as the false-DEFINITE residual (round-5 blocker 1) | the entry matcher's missing scope-precedence model | P9/P13 receipts; routed to the FLPATH-5124 family | registered (the residual register) |
| R26c | the loop's blank-package branch (the isBlank guard) is receipted untested (round-5 minor 5) | the copied :3410 shape | fact-cited: the guarded construction is fail-closed by construction (`.Child` never matches) — the P12-class receipt | receipted (the guarded construction copied verbatim) |
| R27 | cell 8 pins the cross-package conjunct's mechanism, not the A6 abstention (risk-lens round-1 finding 3) | cell 8's fixture: `import p.Base;` + unqualified extends | the pre-fix fixture abstains at the T-4 qualified-head boundary; the fixed fixture forces the entry match | repaired at c7742212 (RED batch); green pre/post |
| R28 | the sealedSuperinterfaceAdmits entry-gate javadoc states the post-F4 caller truth (risk-lens round-1 finding 1) | WBU:5830-5835 reworded | the escaped `\u003F`/array divergence registered as the residual (probe: parse-clean, attribution-rejected) | rewritten at fc76888e (the risk-lens charter verified) |
| R29 | the class-prefix binary-implements over-decline is registered (risk-lens round-1 finding 2) | the unresolvableImplementsRetains javadoc note | probe: `implements Serializable` compiles clean; the retain is the fail-closed direction; the pin cell is the residual's follow-up | registered at fc76888e (unresolvableImplementsRetains javadoc) |
| R34 | the matcher's javadoc gains the every-entry validation contract (round-5 minor 6: "must LIST one of..." alone goes stale post-fix) | WBU:6090-6106 rewritten | the F5/F6 fold | rewritten at fc76888e |
| R35 | the samePackage-conjunct residual comment gains the every-entry loop's terms (round-5 minor 6) | WBU:6210-6213 rewritten | the F5/F6 fold | rewritten at fc76888e |

Mechanical pre-push budget (owner-ruled 2026-12-29, the full-list
ruling): the ceiling moved 7,600 → **≤ 8,100 gross** for the
synthesis fix list (batches 3A-3D). Measured at the batch-3 head:
7,872 gross (7,288 insertions + 584 deletions), measured as
`git diff --stat 3f49b034..HEAD -- src/main src/test`; past it is a
STOP-and-escalate. Future receipts cite SYMBOLS, not line numbers
(the batch-3 lesson: the lines drifted three times).

### F7 — the fresh-eyes HIGH (fix-induced; owner ruling 2026-12-29: fix in-batch)

Finding text (single field — a fresh-eyes charter finding):

> A non-TYPE_USE-annotated implements entry now admits over
> javac-rejected source. Fixture: `sealed class Base permits Child` +
> `final class Child extends Base implements @NonTypeUse I` where
> `@NonTypeUse` lacks `@Target(ElementType.TYPE_USE)` — javac rejects
> ("annotation @NonTypeUse not applicable in this type context"),
> parse-clean, so `parseErrorsInHeader` cannot see it.
> `hierarchyEdgesValid(p.Child)` = false at 406df50b (the textual read
> was the accidental belt) → true at HEAD. Cause:
> `PermitsAstIndex.cleanNameTree` unconditionally unwraps
> `AnnotatedTypeTree`, and `supertypeEntry` records no
> annotation-target fact, so `implementsNamesFactsFirst` returns clean
> `["I"]` for target-illegal annotations at all four converted sites.
> No gate consults annotation targets. Sibling twin: the pre-existing
> Suppliers-side facts read has the same blindness.

Independently verified in-session: probe P15 (javac exit 1, the
verbatim rejection; a bare `@interface` without `@Target` is equally
rejected in a type context — JLS 9.6.4.1), and the
`cleanNameTree` unwrap at PermitsAstIndex:590-591.

### Fix design §7 (annotation-target provability; fail-closed; design-review reworked)

1. **The set's home and timing (design-review major 4)**: the index is
   a per-unit parser — the TYPE_USE set lives in a SCAN-LEVEL memoized
   helper that iterates the scanner's files and forces each file's
   authority ONCE, built EAGERLY before the first consult (an
   incrementally-built set is unsound: a consult landing between file
   parses could admit over a pair the full scan would disagree on).
   `supertypeEntry` records the annotation SPELLINGS at construction
   (before the `cleanNameTree` unwrap); provability is decided at
   CONSULT time.
2. **The @Target read dispositions (design-review major 5)**: bare
   `MemberSelectTree` `ElementType.TYPE_USE` → proven; `value =`
   `AssignmentTree` → unwrap to the value; `NewArrayTree` → proven iff
   any member reads TYPE_USE; fully-qualified chains
   (`java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)`
   — cell 10's own spelling) → the chain's last two segments read
   `ElementType.TYPE_USE`; a bare `IdentifierTree` spelled exactly
   `TYPE_USE` → proven (javac requires an ElementType constant — a
   compiling bare `TYPE_USE` IS the static-imported member); every
   other shape (constants like `Const.TU`) → unprovable → retain (the
   over-abstention residual). `TypeFacts` gains a NEW annotation
   fact (it drops annotations today).
3. **The lookup (design-review major 3)**: qualified entry spellings
   EXACT-MATCH against the set's DOTTED names (`TypeFacts.dottedName`
   exists); nested/other-qualifier forms → conservative retain; bare
   spellings keep the simple-name + disagreeing-pair rule (a
   same-named pair with disagreeing targets proves NEITHER).
   Registered residual: a BINARY annotation sharing a scan-owned
   TYPE_USE annotation's simple name — the bare-simple collision is
   unprovable → retain (safe direction); qualified spellings cannot
   collide (exact-match).
4. **The wiring (design-review blocker 1)**: the never-admitted
   family is enumerated, not assumed — the WBS:1909 conjunct, the
   WBS:2013 fold, WBU:2887 `anyEntryNeverAdmitted`, the WBU:2629-2631
   occurrence gate, WBU:4591 `backEdgeNames`, WBU:6069
   `implementsTargetPreGateRejects` — the supplier sites' closure is
   AS-BUILT by the flag plumbing (the direct arm's shape gates at
   prefixClauseShapeRejects; the inherited arm's implementsClause
   retain), superseding the literal per-site retains: the
   empty-means-absent hazard is unreachable on both arms (the
   conformance charter's traced closure). One flag on
   `SupertypeEntry`; the consumer checks are the enumerated gates
   plus the walk-entry extends reader and the occurrence gate (both
   wired in batch 3).
5. **Lane scoping (design-review blocker 2 — OWNER RULED 2026-12-29:
   close EVERY lane; the ~7,600 ceiling accepted)**: F7's fail-closed
   policy applies to the sibling/candidate naming lanes as well. The
   two cells that pinned SHADOWED over `extends @Deprecated Base`
   (PermitsIndexSiblingMigrationTest:166, PermitsIndexQualifiedMigration-
   Test:94 — javac-rejected shapes, P16's pinned-JDK receipt) get
   OWNER-SANCTIONED fixture edits: the incidental `@Deprecated`
   decoration swaps for a legal TYPE_USE marker declared in the
   fixture, preserving each cell's shadowing intent while removing
   the enshrined false DEFINITE. The zero-edits rule is waived for
   exactly these two fixtures by this ruling.
6. **Registered residual (safe direction)**: BINARY TYPE_USE
   annotations (jakarta et al.) are unprovable → retain; the
   sibling/candidate-lane annotation blindness (item 5); the
   constant-shaped @Target arguments (item 2). Legal source-owned
   TYPE_USE annotations admit (cell 10 stays green through the
   proof).

### F7 probes

| id | shape | observed |
|----|-------|----------|
| P15 | pkg p: `@interface NonTypeUse {}` (no @Target) + sealed Base permits Child + `final class Child extends Base implements @NonTypeUse I` | exit 1: "annotation @NonTypeUse not applicable in this type context" — the attribution-time rejection the parse lane cannot see |
| P16 | `class Base {}` + `final class A extends @Deprecated Base {}` | exit 1 under the pinned 17.0.21.1+2: "annotation @Deprecated not applicable in this type context" — @Deprecated's @Target lacks TYPE_USE; the two existing sibling/candidate-lane cells pin SHADOWED over this javac-rejected shape (the lane-scoping residual's receipt) |

### F7 cells (14-15)

14. `nonTypeUseAnnotatedImplementsEntryRetains` — RED (today's false
    DEFINITE, post-F4). P15's shape; `hierarchyAdmits(p.Child)` false.
15. `nonTypeUseAnnotatedExtendsEntryRetains` — RED (the extends twin
    of the same class). `final class Child extends @NonTypeUse Base`
    (Base sealed permitting Child); `hierarchyAdmits(p.Child)` false.
    Cell 10 (the legal TYPE_USE case) is the pass-both control and
    must stay green through the proof.

### F7 coverage rows

| req | requirement | code location | probe / evidence | observed |
|-----|-------------|---------------|------------------|----------|
| R30 | a non-TYPE_USE-annotated supertype entry retains, both clauses (F7) | the never-admitted gate family | P15; cells 14/15 | RED at c7742212 (both admit), retained at cd9e7080 |
| R31 | the provability is per-annotation and fail-closed (F7 fix design) | the index's TYPE_USE set + lookup | the disagreeing-pair rule; cell 14's no-@Target shape | cell 14 retained at cd9e7080 (the shape dispositions landed) |
| R32 | legal TYPE_USE annotations keep admitting (F7's constraint) | the proof's pass arm | cell 10 green through the proof | green at cd9e7080 (the proof's pass arm) |
| R33 | binary TYPE_USE annotations register as the safe-direction residual (F7) | the residual row + javadoc | fact-cited: unresolvable spellings are unprovable by construction | registered (the wrapper javadoc + the PR body) |
| R33b | the @Deprecated cells' fixtures get the owner-sanctioned TYPE_USE-marker swap, EXTENDED from the two ruled cells to the five same-class shapes the wiring exposed (the false DEFINITEs are removed, not receipted) | five fixture swaps across PermitsIndexSiblingMigrationTest and PermitsIndexQualifiedMigrationTest (plus annotatedSealedSuperinterfaceSatisfiesNonSealed in batch 3 — six total) | P16/P17 (pinned-JDK verbatim); every shadowing pin preserved over legal source | swapped at c7742212 and f4533b4a |
| R33c | the supplier sites' empty-means-absent semantics carry present-but-never-admitted retains (design-review blocker 1) | the four supplier sites' closure is the flag plumbing (the as-built receipt) — the shape gates + the implementsClause retain | cells 14/15 + cell 11's supplier-lane reachability | the shape-gate conjuncts landed at fc76888e; cells 14/15/11 retained through the supplier lane at cd9e7080 |
