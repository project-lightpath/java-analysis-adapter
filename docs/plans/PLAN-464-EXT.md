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
- **`declaresRecordOrEnum` dropped, no consumer (2026-12-31,
  in-session).** The issue's landing list names the predicate; the
  design reads modifier legality through the D2 matrix alone, which
  leaves it no consumer, so it does not land.
- **Entry-annotation seam is the binding-model slice's
  (2026-12-31, in-session).** The model slice (#463) builds the
  verdict members (`entryAnnotationsProven`,
  `entriesAnnotationSuspect`) and the name ladder
  (`bareAnnotationProven`, `sentinelOrOneSegmentImportShaped`,
  `declaresTopLevelName`). The extension only consumes the verdict
  and is sequenced behind that slice's merge; the ~150 raw lines
  leave this estimate.
- **Sanctioned edits to existing tests (2026-12-31, in-session).**
  Exactly: the mechanical signature updates in `PermitsAstIndexTest`,
  `NeverAdmittedEntryRoutingTest` and
  `PermitsIndexSiblingMigrationTest`; the `@Deprecated` to TYPE_USE
  marker swap in the two migration classes; and any existing test
  that pins the all-kind `final` read and fails under the D2 matrix,
  each named in its RED commit message. No assertion is weakened.
- **Signature ripple is in scope, one PR (2026-12-31, in-session).**
  The accessor proof parameter and the `scanner` parameter on
  `extendsClauseOfFacts` and `backEdgeNames` land with their callers
  (the Universe sites, `TargetBindingSources`, and the three test
  files above) as the first behavior-neutral commit, after the
  model slice merges.
- **Class-bytes seam (2026-12-31, in-session).** A new
  `WildcardBinaryLookup` method returns the class bytes, reusing the
  existing directory and archive lookup (FOUND/ABSENT/UNREADABLE
  semantics unchanged); a JDK type is read from `jrt:/`; the
  `PermittedSubclasses` attribute is read with the ASM `ClassReader`
  already on the classpath; an unreadable class file retains.
- **Input scope (2026-12-30, in-session).** This extension drops the
  core's compiling-input assumption: source that javac rejects is in
  scope, and each malformed shape is handled by retaining, never by
  interpreting the malformed text.

## Size estimate

Reference-tree measurements of the forward-port hunks (raw = with
javadoc, code = non-blank non-comment), taken BEFORE the no-text
ruling: the clause-reader and kind-gate rows and part of the consult
rows shrink. Re-measure at cut. The entry-name ladder (~150 raw, ~100 code) is
the model slice's and is excluded.

| Component | Raw | Code |
|---|---|---|
| Permits machinery (D7) | ~250 | ~150 |
| Classpath-supertype rule + class-bytes seam (D6; ASM `ClassReader`, `jrt:/`, archive/directory entries) | ~120 | ~80 |
| Sealed-edge and superinterface consults (D3–D6, D11) | ~730 | ~375 |
| Suppliers-side accessibility + any-source helpers | ~200 | ~130 |
| Clause readers and kind gates (D8, D9) | ~240 | ~135 |
| Changed existing methods (D2, D10, D12) | ~250 | ~160 |
| Entry facts growth (`PermitsAstIndex`) | ~30–50 | ~15–30 |
| **Production total** | **~1.75k** | **~1.0k** |
| Tests (39+1 Universe cells and helpers, the matrix file, test edits) | ~1.4–1.6k | ~1.2k |
| **Total** | **~3.15–3.35k** | **~2.2k** |

Both columns exceed the ~2k threshold; sibling slices were budgeted at
~1.75k and ~1.1k.

## Items the plan must settle

Settled by the owner rulings above: the entry-annotation seam, the
existing-test edits, the signature ripple, the class-bytes seam.
Items 1 and 2 below assume the extension lands AFTER the
supplier-predicate slice (#465): the core's Milestone 1 is
production code that compiles, so the supplier-predicate slice is
the critical path and this extension is deferred behind it. Under
that order #465 creates the rung test class and lands
`anySourceDeclaration`; items 1 and 2 are re-opened for the owner on
that basis.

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
3. **Cell seam.** The kind-matrix cell asserts through the
   supplier-lane predicate at the reference. Here it asserts at the
   Universe consult, or moves to the supplier-predicate slice. The
   extends-then-`implements` cell becomes a javac parse-error retain
   cell at the clause reader.
4. **Cut-time checks.** The binding-model verdict signature; the
   consumer of each D13 widened member (`isDirectMemberOf` and
   `samePhysicalFile` trace only to the reference diff). Corpus
   findings for the class-bytes seam: ASM `ClassReader` is already in use (`ServiceLoaderProviderClassfile`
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
