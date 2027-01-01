# PLAN-470 — unfollowed supertype clauses withhold (issue #470)

Spec of record: `docs/design/binding-001-supplier-rule-family.md`
(decision step 4, "Superclass resolution"), `PLAN-428-REBUILD.md` §7.

## Requirements

| id | requirement |
|----|-------------|
| R1 | An owner whose first-level supertype names its own supertype and does not declare the spelling in the rung's namespace yields UNPROVEN at the inherited rungs, never a fall-through to the import rung. |
| R2 | A class, enum, or record owner with any `implements` clause (with or without `extends`) yields UNPROVEN unless every clause name resolves to no supply. |
| R3 | An interface owner's superinterfaces after the first follow R2's rule. |
| R4 | A clause name resolves to "no supply" only when it is a `java.lang` or `java.lang.annotation` public top-level type, or a walked type that declares no member of the spelling in the rung's namespace (any access) and names no supertype. |
| R5 | An unwalked or unestablishable clause name yields UNPROVEN. Any other JDK type (`java.io.Serializable`, `java.util.*`) is unestablishable. |
| R6 | A first-level supertype that claims the spelling still yields RESOLVED (claim beats withhold), also when a sibling clause names a supertype. |
| R7 | The member-type rung and the field rung share one decision; the rung supplies only its namespace predicate (member type: `declaresType`; field: `fieldNames()`). A field never hides a member type, and the reverse. |
| R8 | `binding-001` is amended in place: the p25 row (javac-invalid, code withholds), the `import java.lang.*` sentence (decided absence is correct), and the multi-level residual (now withheld). |

## Design

- Extraction first. The inherited-rung cluster moves from `TargetBindingSources` into a new package-private class `TargetBindingInheritedRungs`.
  The cluster is `inheritedMemberTypeClaimForOwner`, `inheritedFieldClaimForOwner`, `superclassFactsOf` with its resolution callees, and the `SuperclassResolution`/`SuperclassFacts` records (widened to package-private).
  Helpers shared with other rungs (`packageSupply`, `typeDeclarationOf`, `declaresType`, `enclosingChain`) widen to package-private and stay in place.
  The move is behavior-identical and lands as its own REFACTOR commit before RED.
- One entry point replaces the two `...ForOwner` methods: `claimForOwner(scanner, unit, owner, spelling, Rung)` with `Rung {MEMBER_TYPE, FIELD}`. `TargetBindingLadder` has two call sites to update.
- `superclassFactsOf` takes the clause name as a parameter. The sibling clauses are the owner's `implements` entries (an interface owner: the entries after the first); each resolves through the same precedence chain as the first-level name.
- The `cr82` CONTRACT evidence phrase changes to the new withhold's phrase: the outcome stays UNPROVEN, and the unfollowed `implements` clause is now the first reason (an inherited member type beats a type parameter, cr42). This one edit to an existing row is sanctioned by this plan.
- Decision order at the rung: unestablishable first-level supply → first-level claim → sibling clauses and first-level chain (R1-R5) → null.
- Lint: the extraction lowers the `TargetBindingSources` WMC/ATFD/CC. The two baseline rows are re-derived at the measured lower values (the fingerprint embeds the metrics); the new class is measured and baselined only if a rule fires.

## Fixture convention

The decoy `Target` in the supplier chain declares `String need();`.
A cell where the decoy must bind uses `@Target(value = ElementType.TYPE_USE, need = "x")`; a cell where the real annotation must bind uses `@Target(ElementType.TYPE_USE)`.
Each fixture compiles under javac 17 only if the expected supplier binds.
Every javac-proved fixture carries a negative control with the decoy removed.

## Cells (next free id cr190)

| cell | shape | expected |
|------|-------|----------|
| cr151 | `Decl extends Mid`, `Mid extends Base2`, `Target` in `Base2` | UNPROVEN |
| cr152 | `Decl extends Base implements I`, `Target` in `I` | UNPROVEN |
| cr153 | `interface Decl extends A, B, C`, `Target` in `C` | UNPROVEN |
| cr154 | `class Decl implements I` (no `extends`) | UNPROVEN |
| cr155 | `enum Decl implements I` | UNPROVEN |
| cr156 | `record Decl() implements I` | UNPROVEN |
| cr157 | `Decl extends Mid`, `Mid` declares `Target` and extends `Base2` | RESOLVED `Mid.Target` |
| cr158 | `class Decl implements Runnable`, on-demand real annotation | RESOLVED real |
| cr159 | `implements` a walked interface that declares nothing and names no supertype | RESOLVED real |
| cr160 | `implements java.io.Serializable` | UNPROVEN |
| cr161 | field-lane pin of cr151 (`TYPE_USE`) | UNPROVEN |
| cr162 | field-lane pin of cr152 (`TYPE_USE`) | UNPROVEN |
| cr163 | `Mid` declares a FIELD `Target`, `Base2` declares the type | UNPROVEN |
| cr164 | `Mid` declares a PRIVATE type `Target`, `Base2` declares one | RESOLVED real |
| cr165 | `Decl extends Base implements I`, `Base.Target` claims, `I extends J` | RESOLVED `Base.Target` |
| cr166 | `Mid` declares a private `Target`, sibling `I` declares `Target` | UNPROVEN |
| cr167 | `Outer` declares `Target`; nested `static class Decl implements I` with `I.Target` | UNPROVEN |
| cr168 | `Outer` declares `Target`; nested owner implements a walked empty `I` | RESOLVED `Outer.Target` |
| cr169 | `Decl<T> implements I`, `Target` in `I` | UNPROVEN |
| cr170 | `Decl extends Mid`, `Mid implements Runnable` | UNPROVEN |
| cr171 | `class Decl implements A, B`, `Target` in `B` | UNPROVEN |
| cr172 | `class Decl implements p2.Empty<?>` (javac-invalid pin), walked empty `Empty` | UNPROVEN |
| cr173 | `class Decl implements p2.I`, `I extends J`, `Target` in `J` | UNPROVEN |
| cr174 | `interface Decl extends A, C`, `C extends J`, `Target` in `J` | UNPROVEN |
| cr175 | `class Decl implements I`, `I` an unscanned same-package type | UNPROVEN |
| cr176 | `class Decl extends I`, `I` an unscanned same-package type | UNPROVEN |
| cr177 | `interface Decl extends I`, `I` an unscanned same-package type | UNPROVEN |
| cr178 | `interface Decl extends Runnable, I`, `I` an unscanned same-package type | UNPROVEN |
| cr179 | `Decl extends p2.Outer.Mid`, nested `Mid extends Base2` declares `Target` | RESOLVED `Outer.Mid.Target` |
| cr180 | the same shape, `Mid` declares a PRIVATE `Target`, `Base2` declares one | RESOLVED real |
| cr181 | `Decl implements Runnable`, single-type `Target` import, unwalked on-demand `java.util.*` | RESOLVED real |
| cr182 | `Decl extends Thread`, single-type `Target` import, unwalked on-demand `q.*` | RESOLVED real |
| cr183 | `Decl<Target> implements Runnable` (the type-parameter guard) | UNPROVEN |
| cr184 | `interface Decl extends Annotation`, unwalked on-demand `q.*` beside an explicit `java.lang.annotation.*` | RESOLVED real |
| cr185 | `interface Decl extends Annotation`, the same without `q.*` | RESOLVED real |
| cr186 | `Decl extends Thread$State`, unscanned same-package `Thread$State` (decoy) | UNPROVEN |
| cr187 | `abstract class Decl implements Thread$UncaughtExceptionHandler`, real `Target` | UNPROVEN |
| cr188 | `interface Decl extends Thread$UncaughtExceptionHandler`, real `Target` | UNPROVEN |
| cr189 | `import ext.*; class Decl extends Thread$State`, `ext` unwalked (javac-ambiguous pin, the cr172 precedent) | UNPROVEN |

cr161/cr162 are javac-invalid by nature (an inherited field is never an enum constant); they follow the cr103 precedent.
Each cell needs a CONTRACT row (identity, evidence phrase).
The same-package and cross-package variants of cr151 and cr152 are rows of one parameterized agreeing pin if the first RED run shows a divergence; otherwise they are not added.

## Probes (run before the push, never by inspection)

1. javac 17.0.21.1 `--release 17 -proc:none -Xlint:none` on every type-lane fixture, with the negative control for each.
2. Resolver run of cr151-cr185 on the extraction commit: the UNPROVEN cells return `RESOLVED real=true` or fall through (the red state).
3. Boundary probes: interface with exactly one vs two vs three superinterfaces; class with `extends` and zero `implements`; `extends @Ann Base`; a nested-of-nested constant (p6b/p21 closure).
4. The pinned matrix before and after the extraction and after GREEN: any flip of an existing cell becomes a RED cell in its own batch.
5. `make java-lint` before and after the extraction: record the WMC/ATFD/CC of `TargetBindingSources` and the new class.

## Mutants (one per GREEN; each must fail a named cell)

| mutant | killed by |
|--------|-----------|
| sibling check skipped | cr152, cr154, cr167 |
| sibling scan stops at index 1 | cr153 |
| only the first `implements` entry checked | cr171 |
| kind guard limited to CLASS | cr155, cr156 |
| first-level chain check removed | cr151 |
| rung predicate counts any member kind | cr163, cr164 |
| private first-level declaration does not hide | cr164 |
| first-level declaration returns null instead of reaching the sibling check | cr166 |
| claim-beats-withhold order swapped | cr165 |
| sibling clause naming a supertype treated as no supply | cr173, cr174 |
| non-`java.lang` JDK clause treated as no supply | cr160 |
| `java.lang` clause withholds | cr158 |
| walked empty clause withholds | cr159, cr168 |
| field rung not wired | cr161, cr162 |
| never-admitted sibling entry ignored | cr172 |
| unscanned same-package name read as no supply | cr175, cr176, cr177, cr178 |
| `java.lang` clause name always withholds | cr158, cr181 |
| nested first-level supertype that names a supertype withholds | cr179, cr180 |
| unwalked on-demand package always withholds | cr181, cr182 |
| type-parameter guard removed | cr183 |
| `jdkSuppliesOnDemand` reduced to the `java.lang`-only test | cr184, cr185, cr108 |
| JDK nested binary name treated as a top-level JDK supply | cr186, cr187, cr188 (outcome), cr189 (evidence only) |

## Gates

- `make adapter-test` (zero failures), `make java-lint` (zero findings; the `TargetBindingSources` rows re-derived at lower values, the `TargetBindingInheritedRungs` GodClass row added, the retired `TargetBindingSources` cyclomatic row removed), `make adapter-coverage` (85% floor).
- `python3 ~/.config/opencode/plugins/saga-gate/saga-detector.py --diff origin/main..HEAD` exits 0.
- Commit order: plan, REFACTOR (extraction), FIXTURES, RED, GREEN, REFACTOR, EVIDENCE, DD amendment.
- Budget: extraction is a move (equal additions and deletions); new logic and cells about +250 lines. The moved line count is measured at the extraction commit and checked against the ~2k diff threshold before RED.
- OCR ensemble pass at zero new actionable findings before the PR.

## Residuals

- The first-level supertype's own `implements` clauses withhold (R1) instead of being followed; following them is the FLPATH-5124 policy family.
- Any unwalked clause (a JDK type outside `java.lang` and `java.lang.annotation`, a third-party interface) withholds; recall cost is limited to `@interface` declarations nested in an owner that names such a clause.
- Valid input reaches the field rung's withhold: an owner with an unestablishable sibling clause (e.g. `implements java.io.Serializable`) beside a static-imported constant (`@Target(TYPE_USE)` with `import static ...ElementType.TYPE_USE`) yields UNPROVEN before the import supplies the constant. This is a recall cost, not a false DEFINITE.
- The inherited-field fixtures cr161 and cr162 are javac-invalid pins (an inherited field is never an enum constant), separate from the valid-input recall cost above.
- The p25 shape (inherited constant beside the real enum's wildcard-static import) is javac-invalid; the code withholds.
- Multi-element `@Target({A, B})` keeps only the first element in `TargetUse`; the consumer decides the use shape in #464.
- An unscanned same-package type that shares a `java.lang` (or on-demand `java.lang.annotation`) simple name is read as the JDK type (#483).
- A clause naming a JDK nested type by its binary spelling
  (`Thread$State`) withholds even when javac binds the JDK type and
  the import alone supplies the spelling: a recall cost, the safe
  direction.
- `jdkSuppliesOnDemand` reads the running JDK: a name added after the input's release reads as JDK-supplied on a newer JDK. Supported releases: 17 and above.
- A spelling that matches none of a use's roles is classified UNRESOLVED at the use-explicit seam; no legal-Java path reaches it (the resolver has no caller until #464 wires the sites), so the guard lands with that caller.
- A Java 25 `import module X;` is read as an ordinary single-type import; module imports are not modeled.
