# PLAN-464-EXT — the sealed-admission extension (implementation plan, deferred)

Status: DRAFT — DEFERRED (the extension to the core; pending
ratification of docs/design/admission-002, the spec of record;
this plan only sequences it)
Deciders: @jordigilh
Spec: docs/design/admission-002-sealed-admission-non-compiling-input.md

## Owner rulings

- **Own PR, split from the core (2026-12-31, in-session).** The
  extension's design and plan land in a PR of their own, apart from
  the core's, so the core's review can reach zero findings. The
  extension implementation lands as ONE PR; the overage against the
  ~2k threshold is receipted in its PR body. The AGENTS.md loop-shape
  stop still applies (past ~10 CodeRabbit rounds, or rounds that
  never reach zero findings: STOP and propose a split to the owner).
- **JDK class bytes from `jrt:/` (2026-12-31, in-session).** The
  classpath-supertype rule (D6) reads a JDK type's class file from
  the analysis JVM's `jrt:/` file system.

- **Gate placement (2026-12-30, in-session).** The `PermitsAstIndex`
  accessors take the entry-annotation proof as a parameter.
- **No hand-rolled text reads (2026-12-30, in-session).** A blind
  declaration retains; no textual reader is added. The textual
  helpers of the reference tree (`clauseNames`, the textual
  `implementsNames`, `textualWildcardInClauses`,
  `sliceContainsWildcard`, `nearestPreKeywordTokenIsAt`, the
  permits-slice helpers, the textual arms of `declaresNonSealed`
  and `isAnnotationType`, `preparedHeaderOf`) are NOT ported.
- **Input scope (2026-12-30, in-session).** This extension drops the
  core's compiling-input assumption: source that javac rejects is in
  scope, and each malformed shape is handled by retaining, never by
  interpreting the malformed text.

## Size estimate

Reference-tree measurements of the forward-port hunks (raw = with
javadoc, code = non-blank non-comment), taken BEFORE the no-text
ruling: the clause-reader and kind-gate rows and part of the consult
rows shrink. Re-measure at cut.

| Component | Raw | Code |
|---|---|---|
| Permits machinery (D7) | ~250 | ~150 |
| Classpath-supertype rule + class-bytes seam (D6; ASM `ClassReader`, `jrt:/`, archive/directory entries) | ~120 | ~80 |
| Sealed-edge and superinterface consults (D3–D6, D11) | ~730 | ~375 |
| Suppliers-side accessibility + any-source helpers | ~200 | ~130 |
| Clause readers and kind gates (D8, D9) | ~240 | ~135 |
| Entry-name ladder | ~150 | ~100 |
| Changed existing methods (D2, D10, D12) | ~250 | ~160 |
| Entry facts growth (`PermitsAstIndex`) | ~30–50 | ~15–30 |
| **Production total** | **~1.9k** | **~1.1k** |
| Tests (39+1 Universe cells and helpers, the matrix file, test edits) | ~1.4–1.6k | ~1.2k |
| **Total** | **~3.3–3.5k** | **~2.3k** |

Both columns exceed the ~2k threshold; sibling slices were budgeted at
~1.75k and ~1.1k.

## Items the plan must settle

1. **Test partition.** The reference `WildcardOnDemandSupplierRungTest`
   is one class of 138 cells: 93 assert through the supplier-lane
   predicates (`hierarchyAdmits`, `inheritedGatesAdmit`), 39 call the
   Universe consults directly, one is pure Universe, five are seam
   cells. OWNER-VETO FLAG: this slice would CREATE the class with only
   the Universe-predicate cells and the supplier-predicate slice would
   EXTEND it. The owner may veto the partial class (alternative: a
   Universe-only class under another name).
2. **Landing list is not closed under calls.** The issue lists the
   Tier-1 methods; they call helpers it does not name (the per-target
   gate and its pre-gates, `unresolvableImplementsRetains`, the
   same-file arm, the permits-admission helpers), plus
   two Suppliers-side helpers: `superclassEdgeAccessible` (with
   `importQualifierPathAdmits`, `sameTopLevelBody`, `topLevelBodyOf`,
   `protectedAccessThroughSubclass`) and `anySourceDeclaration`. The
   supplier-predicate slice's issue lists `anySourceDeclaration` as its
   own landing, and the parent issue assigns
   `qualifiedBackEdgeCycleRetains` to the cyclic-guard slice while
   `supplierEdgeValid` needs it. Owner rules who lands each.
3. **Entry-annotation seam ownership.** The design consumes the
   verdict `entryAnnotationsProven`. Which slice builds the verdict
   members (`entryAnnotationsProven`, `entriesAnnotationSuspect`) and
   which the name ladder (`bareAnnotationProven`,
   `sentinelOrOneSegmentImportShaped`, `declaresTopLevelName`) is
   UNRESOLVED (no owner ruling is recorded); the ~150 raw-line drop
   if the binding-model slices own them is likewise unresolved.
4. **Edits to existing tests** (the zero-edits rule needs each
   sanctioned): two migration test classes swap `@Deprecated` for a
   TYPE_USE marker (~57 reference-tree lines); one rung test grows;
   every main test pinning all-kind `final` is swept.
5. **Cell seam.** The kind-matrix cell asserts through the
   supplier-lane predicate at the reference. Here it asserts at the
   Universe consult, or moves to the supplier-predicate slice. The
   extends-then-`implements` cell becomes a javac parse-error retain
   cell at the clause reader.
6. **Signature ripple.** `extendsClauseOfFacts` and `backEdgeNames`
   gain `scanner`, forcing one-line caller edits in methods other
   slices own; the two `PermitsAstIndex` accessors take the proof
   parameter, forcing edits at every caller and in
   `PermitsAstIndexTest`. In scope or sequenced behind them?
7. **`declaresRecordOrEnum` dropped (owner decision pending).** The
   design reads modifier legality through the D2 matrix alone, which
   leaves the predicate no consumer; the issue's landing list names
   it. Landing it with no consumer is declined unless the owner
   rules otherwise or the supplier-predicate slice cites one.
8. **Cut-time checks.** The binding-model verdict signature; the
   consumer of each D13 widened member (`isDirectMemberOf` and
   `samePhysicalFile` trace only to the reference diff); which
   existing class-file parser reads `PermittedSubclasses` for a
   classpath-resolved supertype (D6). Corpus findings: ASM
   `ClassReader` is already in use (`ServiceLoaderProviderClassfile`
   reads zip and directory entries of `applicationClasses()` and
   `dependencyClasspath()`), and the Universe reaches the same
   `AnalysisContext` through `scanner.context`; but its lookup
   (`WildcardBinaryLookup.binaryEntryState`) returns only
   FOUND/ABSENT/UNREADABLE, never bytes, so a bytes-returning seam is
   a plumbing item sized in the table above. JDK types
   (`Serializable`, `Object`) are in neither medium; they are read
   through `jrt:/` (owner ruling), so an unreadable or sealed JDK type is
   the JDK case that retains.

## Sequencing

TDD per item: RED (failing cells; a cell that does not fail without
the design pins nothing) → GREEN → REFACTOR → EVIDENCE. Before the
push: the five gates (`make adapter-test`, `make java-lint`,
`make adapter-coverage`, `make supply-chain-scan`,
`make license-inventory`), the OCR gate, and the saga detector;
every CodeRabbit finding is dispositioned before merge.
