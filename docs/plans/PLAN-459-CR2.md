# PLAN-459-CR2 — the round-2 CodeRabbit fix batch on PR #459

The round-2 review (6549131068, on 2c8b5a5) plus the C7 charter addition
(2026-12-29 19:45Z, in_reply_to 5089129255). Six findings. The standing
resolution-loop prompt governs; this batch is the implementation slice
(RED -> GREEN -> lint -> Form B). No push, no comments, no thread
resolutions from this session.

## Findings (spec of record, restated)

1. **Permits presence, facts-first** (inline b2ecacd1): "In the same-file
   branch of the permits check, use `TypeFacts.permits()` when the index
   owns the declaration, so escaped `permits` keywords are recognized and
   inference is used only when the clause is absent. Keep
   `positionalPermitsIndex` as the lookup for fallback files."
2. **Enclosing type-parameter abstentions** (inline 2bb2efba): "Update the
   type-parameter check used by `spellingNamesLevelTypeParameter` so it
   recognizes abstentions caused by enclosing scopes, not only `level`'s
   own type parameters; alternatively, carry the abstention cause from
   the resolver. Preserve the existing member-before-type-parameter
   precedence, and ensure a type-variable superclass abstention is not
   treated as a source-miss exemption."
3. **Superinterface accessibility** (inline 525e70c1): "Apply
   declaration-scope accessibility checks to the resolved target before
   returning either SKIP or ADMIT in the implements-target validation
   path, so an inaccessible interface from another package rejects the
   hierarchy. Preserve access to private interfaces within the same
   enclosing top-level body, and retain the supplier when the hierarchy
   is rejected."
4. **Test nit** (6bbd4c0d): make `Top$Usage` final so the permits-name
   assertion cannot pass on the missing sealed-hierarchy modifier.
5. **bySimple bare-annotation collision** (thread 5090314149): "Line 3555
   still uses `bySimple` without resolving the annotation: a scanned
   TYPE_USE annotation can prove an unrelated binary-imported `@Mark`
   that lacks TYPE_USE. Please resolve the annotation identity and add a
   regression test for the binary-import collision."
6. **C7 cross-file same-package Target shadow** (charter addition): the
   simple `Target` meta-annotation spelling is proven ONLY when the unit
   single-type-imports `java.lang.annotation.Target` OR no scan-owned
   `@interface` named Target exists in the same package; the round-1
   residual registration is REJECTED by CR. Qualified spellings
   unaffected; the same-unit pre-pass stays the first guard.

Pre-merge-check items (Linked Issues cell additions, AGENTS.md
out-of-scope removal) are OWNER-RULED, out of this batch's scope; the
AGENTS.md process section was since replaced by the standing prompt of
record (2026-12-29).

## Probes (pinned JDK 17.0.21.1+2, verbatim receipts in
s2a-rework-probes/, session-side)

| id | shape | observed |
|----|-------|----------|
| r2a-escaped-permits | `sealed interface I \u0070ermits Good {}` + Good + Bad in one CU | error: "class is not allowed to extend sealed class: I (as it is not listed in its permits clause)" — byte-identical to the unescaped control (r2a-control) |
| r2b-enclosing-tp | `Outer<T> { class Holder extends T; interface IHolder extends T }` | error: "unexpected type ... found: type parameter T ... declared in class Outer"; the interface arm adds "non-static type variable T cannot be referenced from a static context" |
| r2c-cross-package | b.Holder implements package-private a.Hidden | error: "Hidden is not public in a; cannot be accessed from outside package" (both the import and the implements site) |
| r2c-control | private interface implemented inside the same top-level body | exit clean |
| r2d-binary | q imports binary other.Mark (no @Target) and writes `implements @Mark I` while source p.Mark carries TYPE_USE | error: "annotation @Mark not applicable in this type context" — the CR shape verbatim |
| r2d-sim | the in-source simulation: `import zzz.Mark` (unresolvable) + same p.Mark TYPE_USE | error: "package zzz does not exist" — the CU is javac-rejected, retain is the adapter answer |
| c7-shadow | package p declares `@interface Target {}` (no members) in another unit; Mark annotated `@Target(...)` simple spelling | error: "cannot find symbol: method value()" — the same-package Target shadows java.lang's |
| c7-shadow-full | same but user Target carries `ElementType[] value()` | error: "annotation @Mark not applicable in this type context" — the user Target compiles as a PLAIN annotation, the meta-effect is absent, Mark is not TYPE_USE |
| c7-control | package q, no custom Target, simple Target + TYPE_USE Mark | annotation arms clean (only the public-class-file-name cosmetic error) |
| c7-import-wins | package p with the user Target AND `import java.lang.annotation.Target;` in the Mark unit | annotation arms clean — the single-type import beats the same-package type (JLS 6.4.1), the meta-effect is present |

## Fix design

1. `permitsEntryAdmitsSupertype`: hold the `parsedFactsAt` handle; the
   same-file presence read becomes `!superFacts.permits().isEmpty()` on
   the facts lane, `permitsIndex >= 0` on the textual fallback. Escaped
   clauses then select NO inference and the textual slice below finds no
   clause and rejects (fail-closed; the false-UNPROVABLE direction only —
   receipted residual, the facts-first ENTRY read is the follow-up).
2. `scopedAbstentionTracesTypeParameter`: after the own-level check, walk
   `declarationChain` outward; per enclosing level, a member hit returns
   false (the resolver would HIT, preserving member-before-tp), an
   enclosing tp match returns true (retain). The resolver's inherited
   consult and band guards are not mirrored — their abstentions can only
   over-retain (safe direction), receipted in the javadoc.
   `declarationChain`'s unused scanner parameter is dropped (behavior
   identical).
3. `implementsTargetAdmits`: consult
   `WildcardBindingSuppliers.superclassEdgeAccessible` (the extends
   lane's lane-tested discipline — same-top-level-body private access,
   JLS 6.6.2 protected-through-subclass, import discipline fallback)
   after the kind check, before SKIP/ADMIT.
4. `Top$Usage` -> `final class Top$Usage` in the D01 cell.
5. `entryAnnotationsProven`: the bare arm resolves the annotation — a
   single-type import of the spelling decides (proven iff the imported
   FQN is a scan-owned TYPE_USE fact; competing distinct imports retain),
   otherwise the same-package relative set proves it (a top-level
   fact's relativeDotted IS the bare spelling; a nested one never
   matches). `bySimple` (the disagreeing-pair map) is deleted — its only
   consumer was the false prover. Residual: on-demand-import and
   java.lang resolutions stay unproven (retain).
6. `AnnotationTargetFact` gains `openSimpleTarget` (the bare-Target
   binding is neither same-unit-shadowed nor import-proven);
   `provabilityIndexOf` collects the per-package top-level
   `@interface Target` set in a first pass and combines in the second:
   proven = typeUseTargeted && (!openSimpleTarget || package declares
   no Target). Parse side: `cut.getImports()` read for the
   `java.lang.annotation.Target` single-type import.

## Cells

- `escapedPermitsSameFileInferenceRetains` (1, RED)
- `enclosingTypeParameterAbstentionRetains` (2, RED; extends + interface
  arms, one fixture)
- `packagePrivateSuperinterfaceCrossPackageRetains` (3, RED arm) + the
  private-same-top-level-body control arm (green-both)
- `binaryImportBareCollisionRetains` (5, RED; the r2d-sim shape)
- `samePackageTargetShadowsMetaAnnotationRetains` (6, RED arm) + the
  no-Target package control arm (green-both)

## Budget

Measured at 12595971: 7,784 insertions + 593 deletions = **8,377 gross**
(`git diff --stat 3f49b034..HEAD -- src/main src/test`). Ceiling 8,400 —
headroom 23 lines. This batch cannot fit (six findings, five RED cells);
the expected overshoot is recorded in the report for the owner's ruling,
per the round-1 precedent (STOP-and-escalate, never silent).

FINAL (measured at 7650356c, the batch complete): 8,055 insertions +
602 deletions = **8,657 gross — +257 over the 8,400 ceiling**. The
batch's own diff is 330 insertions / 68 deletions across five files
(WBU, PAI, WBS, WBR, the rung test). The overshoot stands for the
owner's ruling; the batch was implemented at maximum line economy
(single-decision cells with in-fixture control arms, shared consults,
the bySimple map deleted net of its consumer).
