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
  index type → decline. Local classes anchor as `demo.Outer$1Local`
  (ordinal form, the binary convention) — probe-verified at RED
  (probe P2) before any cell relies on it.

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

`shapeMatches` (the seam's second method, gate inside):

- Declines (empty declaring type) → FALSE.
- Qualified metadata spelling: TRUE iff it EQUALS the declaring type's
  `canonicalName` or `binaryName` (exact, case-sensitive — the two
  legitimate spellings of the SAME indexed declaration; repairs V1/V2).
- Unqualified metadata spelling: derive the simple name from the
  declaring type's canonical last segment; TRUE iff case-insensitive
  equal AND exactly ONE usable index type (across `typesIn` of every
  scanned file) has that simple name case-insensitively AND it IS the
  declaring type (repairs V3; preserves arm-3-style abstention on
  ambiguity at INDEX granularity — strictly ≥ the textual file-count
  granularity, so it can only decline where the textual count already
  declined or was blind).

No generic erasure anywhere in the seam (decision D1).

### 3.3 Threading and laziness

`matchingProxyMetadata` computes ONE lazily-memoized supplier per
target (the #61 review-round-1 discipline: no eager seam work on the
textual-answer path; per-target, not per-row):

```java
Supplier<Optional<TypeInfo>> declaringType = memoized(
    () -> JavacProxyTargetTypeShapes.of(scanner).declaringType(target));
```

A tiny inline memoization holder (null-sentinel) — no new dependency.
Signature change confined to the `BoundedFrameworkModel` family (the
matcher is static, called from exactly one place).

### 3.4 Decisions to adjudicate at plan review

- **D1 — no generic erasure on proxy rows**: a `Thing<User>` row
  naming a raw declaring type stays FALSE (both flags). Rationale: the
  #61 B5/B7 lesson (erased generic rows fabricating/downgrading) and
  RESOLUTION-61's "generic rows stay textual" residual. Alternative
  rejected: erasing would admit parameterization-narrow rows.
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
| A10 | local-class owner `demo.Outer$1Local` (probe P2 first) | decline | repair iff index binary agrees |
| A11 | row `demo.Outer$Inner<java.lang.String>` (generic) | no fact | no fact (D1 pin) |
| A12 | seam-level: `declaringType` empty flag-off, `Optional[demo.Outer$Inner]` flag-on (the D6b pattern) | empty | present |
| A13 | error-shaped declaring type (nested `Inner extends missing.B`) — `shapeIsUsable` false | decline | decline |
| A14 | acceptance cell asserts `on.diagnostics().isEmpty()` (no evidence channel, no scan-global blast radius) | — | empty |
| A15 | #90 divergence pin: proxy method declared AFTER a sibling nested type (raw anchor would resolve the sibling; normalized anchor resolves the true owner) — row names the TRUE owner | no fact | repair (red under the raw-anchor mutation) |
| Q1 | one Quarkus twin (CDI normal-scoped nested owner, binary row) | no fact | repair (same seam) |

Mutation receipts (EVIDENCE_89, each red under exactly its own
mutation): remove the shape arm ⇒ A1-A3; raw
`typeContaining(file, method.start())` anchor ⇒ A15 (and A12);
remove the `enabled()` gate ⇒ every flag-off twin; remove the
uniqueness filter in the unqualified arm ⇒ A4/A5; remove the usable
filter ⇒ A13; remove the canonical-or-binary exactness (simple-name
the qualified arm) ⇒ A6.

## 5. TDD and gates

- **RED_89**: the full cell table above as failing tests (+ scratch
  probes P1: the vacuum inventory premise — `typeName()` is
  top-level for a nested method's file, arms 2/3 fail on `Inner`
  spellings; P2: local-class anchor vs index binary name; both run
  from a scratch directory outside the tree, receipts in the commit
  message).
- **GREEN_89**: the seam + matcher wiring, minimal.
- **EVIDENCE_89**: mutation receipts; gates: `make adapter-test`
  (floor read off main at branch time: **849**; raised to the observed
  count — new cells only, zero other churn), `make java-lint` zero
  findings (new small class + one matcher method — no GodClass-relevant
  structural change; if PMD disagrees, helios08 JDK 17 scratch-check
  per #64), `make evidence-validate`.
- Zero edits to existing tests. `JavacAbstentionEvidenceTest` untouched.

## 6. Out of scope (residuals, carried from #61/#85)

- Generic erasure on proxy rows (D1) and metadata-side C6 spellings.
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

Confidence score (pre-review): **0.82** — the ladder shape is the
proven #61/#62 pattern and the vacuum inventory is derived from
source, but the nested-owner premise (P1) and the local-class anchor
(P2) are unprobed, and D1-D3 await adversarial adjudication.
