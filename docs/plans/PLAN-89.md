# PLAN-89 — Migrate proxyTargetTypeMatches to javac index shapes

Issue: project-lightpath/java-analysis-adapter#89 (filed by the #85 triage
item 3; RESOLUTION-61 §Residuals names this "its own follow-up").
Branch: `issue-89-proxy-target-javac-shapes` from `origin/main` @ `075c94d`
(the PR #92 / #90 merge — the anchor normalization this plan builds on).

## 1. Problem and binding scope

`BoundedFrameworkModelMetadataMatching.proxyTargetTypeMatches` (:98) still
matches proxy target types TEXTUALLY while every neighboring contract
matcher (the #61 C1-C5 cells) resolves through javac index shapes behind
`flpath.java.symbolindex`. Binding scope (the issue + #61's ladder
discipline):

- **Repair-only substitution**: a textual TRUE is NEVER overridden; index
  shapes fill textual vacuums (textual FALSE → shape-proven TRUE) only;
  no fabricated match, ever. (There is no null→FALSE promotion class
  here: the matcher is boolean and the shape arm can only produce TRUE
  or decline.)
- The flag-off path stays byte-identical (pinned by flag-off twins in
  every cell; the opt-out gate lives INSIDE the seam).
- The change is confined to the proxyTargetTypeMatches matcher and its
  call site (`matchingProxyMetadata`); no edits to SemanticCallFacts or
  JavaAnalysisAdapter (#83's in-flight surface); no edits to existing
  tests; new cells live in a NEW test class
  (`JavacProxyTargetMigrationTest`, the Javac*MigrationTest pattern).

## 2. Vacuum inventory (preflight, derived from source)

The textual matcher's arms today:

1. `metadataType.equals(target.file().typeName())` → TRUE. Note
   `typeName()` is the file's TOP-LEVEL type (TextLayer07: package +
   simple name of the primary type); a proxy method declared in a
   NESTED type still carries the top-level name.
2. `metadataType.contains(".")` → FALSE (any qualified divergent
   spelling).
3. Simple name equals the file's TOP-LEVEL simple name
   (case-insensitive) AND exactly one scanned file has that top-level
   simple name → TRUE; otherwise FALSE.

Divergent spellings that currently fail to match (the vacuums the shapes
can repair — all share one mechanism: the metadata row names the target
method's NESTED declaring type, which the top-level-keyed textual arms
cannot see):

- **V1**: binary nested spelling `demo.Outer$Inner` — arm 2 FALSE.
- **V2**: dotted nested canonical `demo.Outer.Inner` — arm 2 FALSE.
- **V3**: nested simple name `Inner` — arm 2/3 compare the TOP-LEVEL
  simple name (`Outer`), FALSE even though `Inner` is unique in the
  scan.
- **V4 (granularity)**: arm 3's uniqueness counts FILES by top-level
  simple name; nested types are invisible to it, in both directions
  (a unique nested name is not repaired; a nested same-simple-name
  shadow is not counted as ambiguity).

Non-vacuums (textual answers kept, cells pin them):

- Qualified exact (`demo.Outer`) → TRUE (arm 1; for a nested-method
  target this is the pre-existing top-level over-approximation —
  kept by repair-only, characterized).
- Qualified divergent (`demo.Other`, case-divergent `demo.outer`) →
  FALSE; the shape arm compares canonical/binary identities and must
  agree (a different type is a different type).
- Ambiguous top-level simple name → FALSE; the index simple-name
  lookup finds ≥2 → decline (abstention preserved).
- Generic-spelled row (`demo.Outer$Inner<java.lang.String>`) → FALSE;
  **no erasure** (decision D1 below) — stays FALSE in both flag states.

## 3. Design

### 3.1 The seam: `JavacProxyTargetTypeShapes` (new class)

Same shape as `JavacInjectionTypeShapes`: package-private, bare
Optionals, NO evidence channel, the `flpath.java.symbolindex` opt-out
gate INSIDE (flag off ⇒ every method empty ⇒ byte-identical textual
behavior). One query:

```java
/** The unique usable index type declaring the proxy target's method,
 *  or empty on every decline. */
Optional<JavacSourceSymbolIndex.TypeInfo> declaringType(ProxyTarget target)
```

- The owner anchor is `scanner.ownerTypeFor(file, method)` — the
  #77/#90 `declarationStart` normalization. NEVER a raw
  `typeContaining(file, method.start())` (the #90 divergence: the
  METHOD regex can consume the preceding nested type's `}`).
- Lookup: `index.typesIn(file.path())` filtered to
  `canonicalName.equals(owner) || binaryName.equals(owner)` and
  `JavacFrameworkAnnotations.shapeIsUsable`, requiring EXACTLY ONE.
  A misanchored owner simply names no index type → decline; a
  duplicate-name file is a compile error the index flags unusable.
- Anonymous owners (`computeTypeContaining` → `"unknown"`) name no
  index type → decline. Local-class owners decline STRUCTURALLY
  (review round 1, finding 1): `shapeIsUsable` excludes the LOCAL and
  ANONYMOUS nesting kinds categorically, so no local-class owner can
  produce a usable index type in either flag state — the decline is
  by construction, not probe-dependent.

### 3.2 The ladder: repair-only in `proxyTargetTypeMatches`

```java
static boolean proxyTargetTypeMatches(
    SourceMetadataScanner scanner, String metadataType,
    SourceMetadataScannerState.ProxyTarget target,
    Supplier<Optional<JavacSourceSymbolIndex.TypeInfo>> declaringType) {
  if (metadataType.equals(target.file().typeName())) {
    return true;                       // arm 1 — never overridden
  }
  if (metadataType.contains(".")
      || !simpleName(metadataType).equalsIgnoreCase(target.file().simpleTypeName())) {
    return shapeMatches(scanner, metadataType, declaringType);   // vacuum
  }
  if (scanner.files().stream().filter(file ->
          file.simpleTypeName().equalsIgnoreCase(metadataType)).count() == 1) {
    return true;                       // arm 3 — never overridden
  }
  return shapeMatches(scanner, metadataType, declaringType);     // vacuum
}
```

`shapeMatches` (the seam's second method, gate inside; the
qualified/unqualified split uses the SAME predicate as arm 2 —
`metadataType.contains(".")`):

- Declines (empty declaring type) → FALSE.
- Any spelling containing `<` declines (review round 1, finding 2 —
  the shape arm performs NO generic erasure; the textual arms'
  existing erasure through `simpleName()` is untouched, and
  repair-only means the shape arm only ever sees spellings the
  textual arms already refused).
- Qualified metadata spelling: TRUE iff it EQUALS the declaring type's
  `canonicalName` or `binaryName` (exact, case-sensitive — the two
  legitimate spellings of the SAME indexed declaration; repairs V1/V2).
- Unqualified metadata spelling: the raw last segment after the final
  `.` (no erasure); TRUE iff case-insensitive equal to the declaring
  type's canonical last segment AND exactly ONE usable index type
  (across `typesIn` of every scanned file) has that simple name
  case-insensitively AND it IS the declaring type (repairs V3;
  preserves arm-3-style abstention on ambiguity).

Uniqueness-scan granularity (review round 1, finding 3, corrected
claim): the index-wide count is over USABLE types only, so it can
REPAIR a textual ambiguity abstention when the duplicate simple name
is error-shaped (`shapeIsUsable` excludes it). This is an ACCEPTED,
cell-pinned divergence (A16): the same evidence class as #61's
MirrorLookup named-filter rule — an error-typed declaration is not a
usable referent, and the unique usable declaration is the true
referent. It is NOT equivalent-or-stricter to arm 3's file count in
this direction; the claim is scoped to: the shape arm runs only after
a textual FALSE, and declines whenever the index itself is ambiguous.

The seam memoizes the usable-simple-name counts ONCE per instance
(review round 1, finding 5): the unqualified arm's index-wide scan is
a lazily-built count map inside the seam, not a per-row rescan.

### 3.3 Threading and laziness

`matchingProxyMetadata` creates ONE seam instance per call
(construction is cheap — no index work) and ONE lazily-memoized
supplier for the declaring-type lookup (the #61 review-round-1
discipline: no eager seam work on the textual-answer path;
per-target, not per-row — `matchingProxyMetadata` is called exactly
once per target, `BoundedFrameworkModel.java:624`):

```java
Supplier<Optional<TypeInfo>> declaringType = memoized(
    () -> JavacProxyTargetTypeShapes.of(scanner).declaringType(target));
```

A tiny inline memoization holder (null-sentinel) — no new dependency.
Signature change confined to the `BoundedFrameworkModel` family (the
matcher is static, called from exactly one place).

### 3.4 Decisions to adjudicate at plan review

- **D1 — no generic erasure in the SHAPE arm**: any shape-arm input
  containing `<` declines. The textual arms' own erasure (arm 2's
  `simpleName()` disjunct erases generics; arm 3's file count compares
  the raw spelling) is untouched — repair-only scopes the decision to
  the new code only. A QUALIFIED generic row
  (`demo.Outer$Inner<java.lang.String>`) is textual FALSE (arm 2) and
  stays FALSE; an UNQUALIFIED generic row the textual arms refused
  stays FALSE too (A11b pins both). Alternative rejected: erasing
  would admit parameterization-narrow rows (the #61 B5/B7 lesson).
- **D2 — type-level proof, not member-level**: the declaring type is
  proven by unique-usable-type-name-in-file, NOT by the
  unique-member lookup. Rationale: type identity does not depend on
  overload resolution (same-arity overloads share a declaring type);
  the member seam would needlessly decline overloaded proxy methods
  (descriptorless ambiguity is handled downstream by
  `descriptorlessProxyRowAmbiguous`). The anchor + unique-name + same
  file + usable filter is the same evidence class every
  ownerTypeFor consumer uses.
- **D3 — case-insensitive unqualified arm only**: the qualified shape
  arm is case-sensitive (mirrors arm 1/2's exactness); the
  unqualified arm is case-insensitive with case-insensitive
  uniqueness (mirrors arm 3 and C6's deliberate over-approximation).

## 4. Test matrix — `JavacProxyTargetMigrationTest` (new class)

Harness: the JavacInjectionContractMigrationTest pattern — @Isolated,
SAME_THREAD, flag save/restore, TempDir source roots,
`springContext`/`analyze` helpers, flag-off twin in every cell,
byte-identical parity snapshots where identities are involved.

**RED-discovered behavior fact (the flag-off golden form)**: an
unmatched proxy row does NOT suppress the proxy fact — the model
emits a POSSIBLE `potential_framework_proxy_target` fact for every
(non-skipped) target regardless of row matches. The flag-off golden
is therefore "the potential fact exists and stays non-DEFINITE"
(mirroring #61's UNRESOLVED goldens), NOT "no fact". The only truly
fact-less flag-off cell is the Quarkus non-normal-scoped skip (Q2).

Spring fixture base (the nested-owner shape every vacuum shares):

```java
@Component public class Outer {
  public static class Inner {
    @Transactional public void tick() { }
  }
}
```

(file-level bean check passes on the top-level `@Component`; the
proxy method lives in the nested type; `target.file().typeName()` is
`demo.Outer`).

| Cell | Fixture/row | Flag-off | Flag-on |
|---|---|---|---|
| A1 | row `demo.Outer$Inner` (binary) | no proxy fact | proxy_dispatch callee `demo.Outer#tick`, exact → DEFINITE |
| A2 | row `demo.Outer.Inner` (dotted canonical) | no proxy fact | DEFINITE (repair) |
| A3 | row `Inner` (simple, unique index-wide) | no proxy fact | DEFINITE (repair) |
| A4 | row `Inner` + second `Helper`-style `Inner` in another file's nested type | no proxy fact | no proxy fact (index finds 2 → decline) |
| A5 | two top-level files `a.Thing`/`b.Thing`, row `Thing`, target top-level `a.Thing` | no fact | no fact (abstention preserved) |
| A6 | row `demo.Other` / `demo.outer` (divergent qualified) | no fact | no fact (no fabrication) |
| A7 | top-level target, row exact `demo.Service` | DEFINITE | DEFINITE (control, parity) |
| A8 | nested-method target, row names TOP-LEVEL `demo.Outer` | matches (textual over-approximation) | matches (kept — repair-only characterization) |
| A9 | anonymous-class owner method (if `methods(file)` surfaces it; else seam-level) | decline | decline |
| A10 | local-class owner `demo.Outer$1Local` — STRUCTURAL decline (`shapeIsUsable` excludes LOCAL) | decline | decline |
| A11 | row `demo.Outer$Inner<java.lang.String>` (qualified generic) | no fact | no fact (D1 pin) |
| A11b | row `Inner<String>` (unqualified generic; arm 2's erasing simple-name disjunct compares `Inner` vs the top-level `Outer` → textual FALSE) | no fact | no fact (D1 pin — red under an erasing-simpleName mutation) |
| A12 | seam-level: `declaringType` empty flag-off, `Optional[demo.Outer$Inner]` flag-on (the D6b pattern) | empty | present |
| A13 | error-shaped declaring type — CYCLIC inheritance (`public static class Inner extends Inner { }`; probe P3: `extends missing.B` does NOT set type-level errorType, only cyclic inheritance does) | decline | decline |
| A14 | acceptance cell asserts `on.diagnostics().isEmpty()` (no evidence channel, no scan-global blast radius) | — | empty |
| A15 | #90 divergence pin — First nested INSIDE Inner, `tick` directly after First's `}`: `Outer { static class Inner { static class First { } @Transactional public void tick() { } } }` — the raw anchor resolves `demo.Outer$Inner$First` (a usable index type, so the qualified arm declines under the mutation), the normalized anchor resolves `demo.Outer$Inner`; row `demo.Outer$Inner` | no fact | repair (red under the raw-anchor mutation) |
| A16 | accepted divergence (finding 3, round 2): TOP-LEVEL target `demo.Inner`, simple row `Inner`, plus a CYCLIC duplicate `other.Inner extends Inner` in a SECOND PACKAGE (same-package would trip `flagDuplicates` and mark both unusable — no repair, wrong mechanism) — arm 3 counts 2 files → FALSE; the index sees exactly 1 USABLE Inner → repair | no fact | repair (the cyclic duplicate is not a usable referent) |
| A17 | interaction (finding 4): row with targetType shape-repaired AND candidateId = nested simple name `Inner` — the candidateId filter still compares TOP-LEVEL simple names (`simpleName` splits on `.` only, so the full binary `demo.Outer$Inner` spelling is also dropped) → row dropped (characterization: the candidateId filter is out of scope; the fixture's bindingCandidates, if any, must not pair the row's candidateId with a top-level candidateType) | no fact | no fact |
| A18 | interaction (finding 4): two same-name overloads in nested `Inner` — a descriptor-bearing row repairs (D2: overloads share the declaring type); a descriptorless row keeps the `descriptorlessProxyRowAmbiguous` downgrade | no fact | descriptor row repairs; descriptorless stays downgraded |
| Q1 | one Quarkus twin (CDI normal-scoped nested owner, binary row) | no fact | repair (same seam) |
| Q2 | Quarkus NON-normal-scoped target × repaired active+selected DESCRIPTOR-BEARING row (`exactMetadataTarget` requires `!descriptorlessProxyRowAmbiguous`; a descriptorless row would keep the skip) | no fact (skipped) | fact EMITS (sanctioned vacuum-fill promotion: the row is external metadata naming the true target, the same evidence class that rescues non-normal targets with textual matches) |
| A6b | case-divergent binary spelling `demo.outer$inner` (finding 6) | no fact | no fact (qualified arm is case-sensitive) |

Mutation receipts (EVIDENCE_89, each red under exactly its own
mutation): remove the shape arm ⇒ A1-A3; raw
`typeContaining(file, method.start())` anchor ⇒ A15 (and A12);
remove the `enabled()` gate ⇒ every flag-off twin; remove the
uniqueness filter in the unqualified arm ⇒ A4/A5; remove the usable filter ⇒
A13/A16; remove the canonical-or-binary exactness (simple-name the
qualified arm) ⇒ A6/A6b; erase generics in the shape arm ⇒ A11b.

## 5. TDD and gates

- **RED_89**: the full cell table above as failing tests (+ scratch
  probes outside the tree, receipts in the commit message: P1 — the
  vacuum inventory premise, `typeName()` is top-level for a nested
  method's file, arms 2/3 fail on `Inner` spellings; P3 — the
  error-type mechanism of A13/A16, probe-verified: `extends missing.B`
  does NOT set type-level `errorType` (only the supertype mirror is
  ERROR), cyclic inheritance DOES — never verify error-type premises
  by inspection. P2, the local-class anchor probe, was withdrawn at
  review round 1: the LOCAL decline is structural — `shapeIsUsable`
  excludes the nesting kind).
- **GREEN_89**: the seam + matcher wiring, minimal.
- **EVIDENCE_89**: mutation receipts; gates: `make adapter-test`
  (floor read off main at branch time: **849**; raised to the observed
  count — new cells only, zero other churn), `make java-lint` zero
  findings (new small class + one matcher method — no GodClass-relevant
  structural change; if PMD disagrees, helios08 JDK 17 scratch-check
  per #64), `make evidence-validate`.
- Zero edits to existing tests. `JavacAbstentionEvidenceTest` untouched.

## 6. Out of scope (residuals, carried from #61/#85)

- Generic erasure in the shape arm (D1; the textual arms' own erasure
  is untouched) and metadata-side C6 spellings.
- The candidateId filter's top-level simple-name comparison (A17 —
  the filter is out of scope; only the targetType matcher migrates).
- The A8 top-level over-approximation (kept by repair-only).
- Fact-identity spellings (`callee` keeps `file.typeName()`; the
  matcher change does not touch fact IDs — #83's surface stays
  disjoint).
- The #16/#26 parity harness owns the flag-on/off measurement.

## 7. Parallel work

#83 (attestation-manifest join) is in flight from the same main. This
plan touches `BoundedFrameworkModelMetadataMatching.java`, one new
seam class, one new test class, and (if the floor moves) the Makefile
floor literal — disjoint from SemanticCallFacts/JavaAnalysisAdapter.
If #83 merges mid-flight: rebase, re-read the floor, re-measure.

Confidence score (post review round 3, 6 + 6 + 2 findings
incorporated): **0.91** — three source-grounded adversarial passes;
the round-3 fixture-precision fixes (A15's First-inside-Inner shape,
A16's second-package cyclic duplicate) make every mutation receipt
non-vacuous, and the probe-backed cyclic mechanism, diagnostics
isolation, and seam discipline are verified sound.
