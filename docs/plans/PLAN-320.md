# PLAN-320 — T-5: the single-static-import kind gate (rung 6's static arm)

Status: the T-5 tier plan of the #264 from-scratch decomposition.
Issue #320; depends on T-1 (#316), T-2 (#317), T-3 (#338→#318),
T-4 (#319) — merged at b644d85b. The reference implementation
(PR-286 head `issue-264-cross-file-resolution` @ 477aa3f1:
`WildcardBindingSuppliers` in full, the `WildcardBindingResolution`
kind-aware entry gate, and `WildcardBindingUniverse`
`singleStaticTypeImportResolution` / `staticImportMemberResolution`)
is read as the acceptance matrix; its code is REBUILT FRESH against
the T-1..T-4 seam (the split record's owner exception — rebuilt
clean, never transplanted).

## 0. Spec basis (verbatim requirements of record)

From the #320 body / SPLIT-264-v2 T-5:

- **Goal**: "the TYPE / FIELD / UNKNOWN tri-state for
  `import static p.Holder.Name;` — the field grammar (declarators,
  array types, multi-declarators, annotated declarators), modifiers
  and keywords read as TOKENS (Java-identifier boundaries: `R$static`
  is one identifier, `publicType` is not `public`), the member-depth
  check through the RESOLVED TypeInfo, static-eligibility, the
  private-member hides-inherited rule (JLS 8.5), the
  malformed-import abstention, the static-on-demand arm (inherited
  members supply ⇒ abstain), the normalized-import inventory contract
  (`importsCdiProducer` reads the whitespace-normalized capture —
  R18-2, this body's sibling-lane assignment), and the
  deeper-hierarchy kind abstention (R18-7: the Grand shape ⇒
  UNKNOWN, never a FIELD fall-through)."
- **Interim-abstention clause**: "the kind gate resolves its PREFIX
  only for plain package-qualified top-level spellings; every other
  prefix shape (literal-`$` forms, dotted-nested, on-demand) ⇒
  UNKNOWN until T-6 lands."
- **Acceptance cells**: "the P2/P5/P7/P10 families; R10-5/6 (the
  fixture declares a top-level type LITERALLY named `Holder$Inner`
  from the start — the P18 javac receipt is the SPEC EVIDENCE that
  the $-form never names the nested type; the PROVEN expectation is
  the member-depth check through the resolved literal TypeInfo);
  R10-9 (the static-type import beats the same-package decoy —
  removes T-4's interim abstention); R21-3/4."
- **Pitfalls**: "a FIELD never displaces a type; an UNKNOWN kind
  abstains, never a FIELD fall-through."
- **Owner's task charter** (the #320 assignment): retire the R10-9
  INTERIM abstention — "a single-static import known to name a
  NON-type does not block the extends resolution; one that is
  kind-unresolved (or kind-ambiguously resolvable) still abstains";
  reconcile the entry-gate poison wrapper's
  `static_import_kind_unresolved:` reason vocabulary and its
  consumers; do NOT regress the T-2 cell
  `canonicalBinaryIdentityIsNotAShadow`'s race-tolerant conditional
  arm (PLAN-319 §9b R2-7); probe javac ground truth for the
  member-type vs field vs method shapes and the JLS 7.5.1/7.5.3
  conflict shapes (CodeRabbit found the TYPE×single-type conflict on
  #343's cell-23 fixture).

**Charter divergence, receipted (decided here, for the plan review
to adversarially re-derive):** the SPLIT record's interim clause
restricts prefix resolution to "plain package-qualified top-level
spellings", but the CONVERGED reference resolves dotted-nested
prefixes (`other.Holder.Child.Query`,
`singleStaticInheritedConsultStaysOnPrefixHierarchy`) and literal-`$`
prefixes (R10-5/6: a top-level type LITERALLY named `Holder$Inner`
matches its own dotted form and never a nested one — the P18
receipt). This tier follows the reference: prefix resolution is the
UNIQUE DOTTED-FORM match over the declared universe
(`WildcardBindingUniverse.resolveDotted` semantics — zero or
duplicate matches ⇒ UNKNOWN), nested and literal-`$` spellings
included. The clause's on-demand half stays: `import static P.*;`
carries no single member spelling and is the static-on-demand arm's
consult, not the kind gate's.

## 1. What exists on main (preflight receipts)

- The entry gate (`WildcardBindingResolution.adjudicateRaw`): the
  name-matched well-formed single-static scan
  (`singleStaticImportReasons` / `collectWellFormedStatic`) collects
  `static_import_kind_unresolved:<P>` for EVERY matching import —
  the interim T-1 rule; the one-segment and keyword-dot malformed
  branches (`malformed_static_import:`) are name-independent and
  stay; the reasons poison every definite exit through the wrapper.
- The T-4 interim at the extends arm
  (`WildcardBindingUniverse.fullUniverseTypeFileInner` arm iii,
  `fileHasSingleStaticImportOf`): ANY single-static import of the
  spelling (well-formed name-matched, or any malformed static
  import) ⇒ ABSTAIN.
- The single-type arm (`TypeImportView` + `namesakeOrArmVerdict`):
  distinct-collapse duplicates, the namesake conflict exit, the
  ignored-self-import filter, canonical ⇒ PROVEN / non-canonical ⇒
  SHADOWED. `TypeImportView.of` has exactly ONE caller
  (`adjudicateRaw`) — the merge's blast radius is the ladder alone.
- Helpers already on main: `typeAnnotationBlock(file, start)`,
  `hasModifier`, `keywordIndexAfter`,
  `InheritedSuperclassResolution.isInheritedIntoPackage` (the T-4
  widened reuse),
  `WildcardBindingUniverse.resolveDotted` / `dottedFormOf` /
  `isNested` / `walkedSources` / `topLevelKeywordIndex` /
  `clauseEnd` / `typeHeader`, `SourceMetadataScanner.importedTypes`,
  `RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake`.
- The legacy probes stay byte-identical (PLAN-316's receipt):
  `canonicalAmbiguity` (AnnotationSurfaceWildcard:295) and the
  condition-profile lane never consult the kind gate.
- R18-2 (`importsCdiProducer` reads the whitespace-normalized
  capture): ALREADY LANDED on main via #300
  (SourceMetadataScannerTextLayer05:36-37 — the capture runs through
  `normalizeAnnotationText` before the table lookups). This tier
  only RECEIPTS it; no change.
- The flip-sweep BASIS (round-1 review, finding 9 — the caller
  closure, not a fixture census): `adjudicateRaw` /
  `fullUniverseTypeFile` / `singleStaticImportReasons` are consumed
  ONLY by `AnnotationSurfaceWildcard` (the ladder lanes) and
  WBU-internal callers; every other fixture carrying a
  single-static import (`GeneratedServiceLoaderMatrixTest`,
  `ServiceLoaderNameResolutionMatrixTest`,
  `JavacResolverFixtureCatalog`, `JavaAnalysisAdapterTest`,
  `ServiceLoaderCallSiteSourceTest`) rides the legacy lanes, which
  never consult the ladder. The sweep below is therefore complete
  BY CONSTRUCTION over the ladder's caller closure; a future lane
  rewiring re-opens it.
- Existing cells that pin the interim abstention (the flip
  inventory — the sanctioned-edit list of §3e):
  - `WildcardBindingSkeletonTest.entryGateUnknownPoisonsTheProvenExit`
    (cell 3b): fixture `other.Holder` declares `public @interface
    Path` (TYPE-kind) beside a canonical single-type import ⇒
    post-T-5 the CONFLICT shape (P-k2a) keeps UNPROVABLE+marker; the
    REASON folds to `duplicate_single_type_import:Path` (the
    conflict machinery of §2.2). The cell's own comment anticipates
    the fold ("the abstention is DURABLE, even after T-5's kind
    resolution").
  - `WildcardBindingSkeletonTest.classFirstSelectionPreservesThe
    MethodWildcardsReasons` (round-1 review, finding 3 — MISSED by
    the first inventory): the same P-k2a shape (Holder's member
    @interface Path beside the canonical single-type import) ⇒ the
    asserted `static_import_kind_unresolved:other.Holder` reason
    folds to `duplicate_single_type_import:Path`; the
    "kind-unresolved reason" prose folds with it. The cell's
    class-first-selection pin (the member identity) is untouched.
  - `WildcardBindingSkeletonTest.mirrorAnswerBypassesTheFoldUnder
    EntryGateUnknown` (cell 3c — round-1 review, finding 4): the
    fixture's `public static final Object Path` field becomes
    NON_TYPE post-T-5 (P-k1b) — the entry-gate UNKNOWN the cell
    depends on disappears (a SILENT pin inversion: assertions stay
    green, the registered mirror-first residual loses its only
    fixture, the prose goes stale). The fixture is RE-BASED on a
    durably-UNKNOWN kind (`private @interface Path` on Consts —
    P-k6a's class) so the mirror-first-over-UNKNOWN pin keeps a
    live fixture; prose folds.
  - `WildcardBindingSkeletonTest.multipleMatchingStaticImportsCollectOneReasonEach`:
    both fixtures are member-free, no-clause classes ⇒ NON_TYPE
    post-T-5 ⇒ reasons vanish. The fixture gains a `private
    @interface Path` in each holder (declared-member ⇒
    not-importable ⇒ UNKNOWN — P-k6a's class) so the cell keeps
    pinning one-reason-per-import; assertions unchanged.
  - `WildcardInheritedMemberRungTest.singleStaticImportOfTheExtendsNameAbstainsInterim`
    (cell 22): `other.Holder` declares `public static class Base`
    ⇒ TYPE-kind at the extends name ⇒ the R10-9 retirement FLIPS
    the seam verdict UNPROVABLE → SHADOWED (the import binds
    `p.Holder$Base` over the same-package decoy — probe P-k5). The
    cell is RE-LABELED as the R10-9 acceptance cell.
  - `WildcardInheritedMemberRungTest.poisonWrapperFlipsARungFourShadowed`
    (cell 23): `other.Holder` declares `public static class Path`
    ⇒ TYPE-kind × the canonical single-type import ⇒ the conflict
    keeps UNPROVABLE; the reason assertion folds from
    `startsWith("static_import_kind_unresolved:")` to
    `duplicate_single_type_import:Path`; the "compilable while the
    kind stays unresolved" prose folds.
  - Verified UNCHANGED (kinds stay UNKNOWN or shapes untouched):
    `exactBoundaryTwoSegmentImportCollectsPrefixReason` (prefix
    `other` unresolvable as a type), 
    `whitespaceTolerantImportCollectsStrippedPrefixReason`
    (non-static member class ⇒ static-ineligible ⇒ UNKNOWN),
    `commentMaskedImportCollectsNoReason`,
    `nonMatchingStaticImportNameCollectsNoReason`,
    `keywordDotStaticImportShapeCollectsMalformedReason`,
    `duplicateAndPoisonReasonsCoexistInOrder` (malformed shape),
    `markerAndReasonRideOnlyTheAffectedFact` (malformed shape),
    T-3 `rungThreeShadowedFlippedByEntryGateUnknown` (the R18-7
    Grand shape ⇒ UNKNOWN — its javadoc already says "the cell
    survives T-5/T-6"), T-2 `canonicalBinaryIdentityIsNotAShadow`
    (no static imports in the fixture; the race-tolerant arm is
    untouched).

## 2. Design

### 2.1 The kind tri-state (`WildcardBindingSuppliers`, NEW class)

`enum StaticImportKind { TYPE, NON_TYPE, UNKNOWN }` (the reference's
`FIELD_OR_ERROR` renamed: NON_TYPE covers the FIELD case, the METHOD
case (methods are never scanned — a method of the name lands in the
"no member of the name" path, which is NON_TYPE: a method import
never displaces a type, P-k1c), and the names-nothing error case
(P-k8: javac errors at the import LINE only; the site's binding is
still verifiable — the ladder continues). javadoc states all three
populations).

`singleStaticImportKind(scanner, file, prefix, simpleName,
inProgress)` — the classification, per matching well-formed
single-static import `P.N`:

1. Resolve the PREFIX over the declared universe:
   `WildcardBindingUniverse.resolveDotted(scanner, prefix)` — the
   unique dotted-form match (zero or duplicate ⇒ UNKNOWN — the
   R11-2 count discipline, never a first-match). Yields the prefix's
   (file, `$`-declared).
2. DIRECT member types named N on the prefix's declared level
   (`typeContaining == declared + "$" + N`), count discipline:
   duplicates (illegal Java, scanned textually) ⇒ UNKNOWN — a
   fail-closed divergence from the reference's anyMatch, receipted
   like T-4's duplicate divergences.
3. A unique direct member type exists:
   - importable-to-importer (private never; public always;
     interface-enclosed implicit-public; otherwise same-package —
     cross-package protected/package-private NOT importable,
     P1/P7/P9) AND static-eligible (explicit `static`; an
     interface/enum/record/@interface member; interface-enclosed —
     JLS 8.10/9.5) ⇒ **TYPE**.
   - else: the import line errors (P-k6a/k6b: `cannot find symbol:
     static Path`) — unless the prefix declares an ACCESSIBLE STATIC
     FIELD of the name (the P7 cell shape: the field imports
     cleanly; the type namespace is unaffected) ⇒ **NON_TYPE**;
     else ⇒ **UNKNOWN**.
4. No direct member type:
   - An accessible static FIELD of the name on the prefix
     (`accessibleStaticFieldOnPrefix`: declarator grammar — R10-5
     per-declarator segment split at paren-depth-zero commas,
     trailing dimensions, `isDeclaratorName`; member-depth through
     the RESOLVED TypeInfo (`isAtMemberLevel` — a method-body local
     or static-initializer local never qualifies); modifiers read
     as TOKENS (R21-3/4: java-identifier lookarounds — `R$static`
     is one identifier, `publicType` is not `public`); public or
     same-package) ⇒ **NON_TYPE**.
   - A REJECTED field candidate (an instance field, an
     inaccessible cross-package field, a non-member-level local,
     a non-declarator assignment target) is treated as ABSENT for
     the classification — javac errors at the import LINE only
     (the P-k8 receipt class, EXTENDED by probes P-k20/P-k21 to
     the rejected-candidate-only shapes: an instance-field-only
     flat holder and a cross-package package-private-field-only
     flat holder each yield the single `cannot find symbol:
     static Path` error at the import line, no usage-site error)
     and the site's binding stays verifiable through the
     remaining rules; the §3 field-grammar
     cells carry a `private @interface Path` beside the boundary
     shape (the reference's own fixture pattern) so their UNKNOWN
     expectations hold through the MEMBER-TYPE branch (branch 3's
     failing-importable member type, no accessible static field
     escape) while the boundary shape remains the regression arm
     (a broken scan reads the pseudo-field as accessible ⇒
     NON_TYPE ⇒ PROVEN ⇒ the marker disappears ⇒ the cell fails).
   - No member of the name AT ALL (no member type and no
     member-level field-declarator candidate — bullet 2's ABSENT
     semantics govern: an instance or inaccessible field IS a
     candidate but is treated as ABSENT, so this guard reads "no
     member type and no field candidate at all"): consult the
     prefix's HIERARCHY
     (R4-3: the prefix's own hierarchy only — never the lexical
     enclosing walk):
     - no extends and no implements on the prefix's header ⇒
       **NON_TYPE** (the import names nothing; P-k8 — the site
       binding stays verifiable, the ladder continues).
     - implements (any) ⇒ **UNKNOWN** (unenumerable).
     - extends: multi-name slice, an implements co-presence, an
       empty/unparseable slice (the T-4 uniform empty-slice rule)
       ⇒ **UNKNOWN**; a single name resolved through
       `fullUniverseTypeFile` (the in-progress guard THREADED —
       the recursion edge becomes the abstention, R10-9's
       resolving variant); abstain/unresolvable ⇒ **UNKNOWN**.
     - the resolved superclass's direct member types of the name:
       inherited-into-the-PREFIX's-package (ISR reuse) AND
       importable-to-importer AND static-eligible ⇒ **TYPE**; a
       member exists but fails ⇒ fall back to the prefix's own
       accessible-static-field consult (NON_TYPE) else **UNKNOWN**
       (the P-k11 private-hides-inherited shape: javac errors at
       the import — `cannot find symbol` — the inherited public
       one is CUT by JLS 8.5 hiding, the binding unverifiable);
       no member ⇒ the resolved superclass's OWN extends/implements
       ⇒ **UNKNOWN** (R18-7 — never a NON_TYPE fall-through past a
       live second level), else **NON_TYPE**.

The P-k probe family is the ground truth for every branch (§4).

### 2.2 The entry-gate rewiring (`adjudicateRaw`)

Replace the unconditional reason collection for name-matched
well-formed imports with the kind-aware consult. The scan is
RESTRUCTURED into `wellFormedSingleStaticPrefixes(file, simpleName)`
— ONLY the DOTTED name-matched prefixes of the well-formed branch
(`import static P.N;` with N == simpleName and a dot present,
whitespace-stripped, identifier-class segments) — while the
one-segment and keyword-dot shapes STAY in the name-independent
malformed branches with the `malformed_static_import:` vocabulary
and the current collection order (main's T-1 discipline, kept
DELIBERATELY: the reference's converged form feeds a `""` prefix
for every one-segment shape into the kind loop — a vocabulary
change that would flip `malformedStaticImportAbstainsWithReason`,
`malformedStaticImportOfAnotherNameStillPoisons`, and the
`duplicateAndPoisonReasonsCoexistInOrder` order pin; receipted here
as a divergence from the reference's mechanism, round-1 review
finding 5). The malformed-single-type scan is unchanged.

The kind consult, per matching prefix (round-1 review, finding 15 —
the resolving/non-resolving split, the reference precedent): the
ENTRY-GATE consult is guard-less (4-arg); its recursion is bounded
by the first `fullUniverseTypeFile` guard entry — a revisit arrives
as UNKNOWN, never a crash.

```java
// UNKNOWN collects the kind reason (vocabulary UNCHANGED — the
// kind is still unresolved to the scanner); TYPE yields an
// EFFECTIVE single-type import; NON_TYPE collects nothing (a
// field/method/empty import never displaces a type).
List<String> effectiveTypeImports = new ArrayList<>();
for (String prefix : wellFormedSingleStaticPrefixes(file, simpleName)) {
  StaticImportKind kind = WildcardBindingSuppliers
      .singleStaticImportKind(scanner, file, prefix, simpleName);
  if (kind == StaticImportKind.UNKNOWN) {
    collect "static_import_kind_unresolved:" + prefix;   // existing vocabulary
  } else if (kind == StaticImportKind.TYPE) {
    effectiveTypeImports.add(prefix + "." + simpleName);
  }
}
```

`TypeImportView` carries TWO lists (round-1 review, findings 1/2 —
the string-identity hazards; the effective imports NEVER merge
string-wise into the scanned set):

- **The conflict check is STRING-INDEPENDENT with a RESOLUTION-
  BASED SAME-TYPE EXCEPTION** (round-2 review, finding 1): collect
  `duplicate_single_type_import:<N>` and abstain when (a) BOTH a
  scanned single-type import AND an effective import are present —
  UNLESS the two lists are the SAME single string AND
  `resolveDotted` resolves that string to a UNIQUE declaration
  (`import p.Holder.Path; import static p.Holder.Path;` — the
  same member type twice, LEGAL, javac exit 0, the site binds
  `p.Holder$Path` — probe P-k18): then the entries collapse into
  ONE EFFECTIVE entry (the arm answers SHADOWED, never PROVEN); the
  P-k16 shape (equal strings, DIFFERENT types — a package-qualified
  top-level vs a class-member) resolves to DUPLICATE matches ⇒
  null ⇒ the conflict fires, preserved; an unresolvable same-string
  pair ⇒ the single-type import names nothing (error CU) ⇒ the
  conflict fires fail-closed. Also: (b) the DISTINCT count of the
  scanned list exceeds one (today's rule), or (c) the DISTINCT
  count of the effective list exceeds one (two static-type imports
  of the name, P-k15's ambiguity). Identical same-flavor duplicates
  collapse (legal Java).
- **The ignored-self-import filter runs ONLY over the scanned
  single-type list** — byte-identical to today. An effective import
  NEVER enters it: the pathological same-STRING shape
  (`package demo` + a default-package class literally named `demo`
  + `import static demo.Path;` beside a top-level namesake `Path`)
  then keeps the effective import in the view and the
  namesake-conflict exit fires — javac errors that CU (P-k3's
  class), the fail-closed answer. A string-equal filter-drop would
  have minted a false definite SHADOWED (round-1 review, finding 1).
- **The namesake-conflict exit** fires when the top-level namesake
  is present and EITHER list is non-empty (P-k3 for the effective
  flavor; unchanged for the scanned flavor).
- **The arm (`namesakeOrArmVerdict`) never mints PROVEN_CANONICAL
  over an effective import** (round-1 review, finding 2): a view
  whose single entry is EFFECTIVE answers SHADOWED unconditionally
  — javac binds the MEMBER type (P-k1a), which a registry canonical
  never is; even the pathological `package jakarta.ws; class rs`
  shape (whose effective import string-equals
  `jakarta.ws.rs.Path`) answers SHADOWED, never a fabricated
  PROVEN. PROVEN stays reachable ONLY through a scanned single-type
  import — every PROVEN path on main is byte-identical. (This is
  the deliberate divergence from the reference's
  `NOT_WILDCARD_BOUND` exit for TYPE kinds: our seam's arm answers
  the binding question the reference's gate declines; both produce
  the same route observable — decline, no marker — for every
  reachable shape, and the SHADOWED form keeps the seam verdict
  informative for T-6/T-8.)
- NON_TYPE ⇒ the ladder runs unpoisoned — the PLAN-316 receipt-(3)
  interim cost removed (the field import beside a single-type
  import keeps the arm's PROVEN, P-k1b/k2b).

The `static_import_kind_unresolved:` vocabulary and its consumers
(`JavacAbstentionEvidence` javadoc, `WildcardSamePackageNamesakeTest`
cell 7, the skeleton boundary cells) are reconciled BY the
classification: the reason now fires only where the kind is
genuinely unresolvable to the scanner (unresolvable prefix,
inaccessible/static-ineligible declared member, unenumerable
hierarchy, binary-only prefix).

### 2.3 The extends-arm rewiring (`fullUniverseTypeFileInner`)

Replace the R10-9 interim check (arm iii) with the kind-aware
consult, placed where the reference puts it — AFTER the lexical
rung, BEFORE the single-type consult (JLS 6.4.1: a single-static
TYPE import ranks with single-type imports, above the same-package
decoy):

```java
TypeResolution staticImport =
    singleStaticTypeImportResolution(scanner, file, spelling, inProgress);
if (staticImport.abstain() || staticImport.resolved() != null) {
  return staticImport;
}
```

`singleStaticTypeImportResolution`:
- ANY malformed static import in the file (one-segment or
  keyword-dot — name-independent, the R18-5 discipline preserved
  from the interim check) ⇒ ABSTAIN (the error-typed CU).
- For each name-matched well-formed prefix (source order): consult
  the kind (inProgress threaded):
  - UNKNOWN ⇒ ABSTAIN (fail-closed even when a sibling import is
    TYPE — order-independent, a deliberate divergence from the
    reference's first-match form; the UNKNOWN sibling makes the CU
    unverifiable: either it names a field (legal) or its line
    errors (uncompilable) — the binding cannot be proven over it).
  - TYPE, and the file ALSO carries a single-type import of the
    spelling ⇒ ABSTAIN (P-k2a at the extends name: the compile
    error when the two name DIFFERENT types) — **with the SAME-TYPE
    EXCEPTION (round-3 review, finding 1, probe G): a scanned
    single-type import whose single entry string-equals
    `prefix.spelling` AND resolves through `resolveDotted` to the
    SAME unique declaration (`import p.Holder.Base; import static
    p.Holder.Base;` — javac exit 0, `super_class: p/Holder$Base`
    over the decoy) is a LEGAL duplicate: the member resolution
    proceeds** (the entry gate's §2.2 rule-(a) exception carried
    over; an unresolvable or ambiguous same-string pair abstains
    fail-closed). TYPE and a same-CU top-level namesake of the
    spelling ⇒ ABSTAIN (P-k3; a top-level namesake can never be
    the member type, so no exception exists here). **SENSOR MANDATE (round-2 review, finding
    2)**: both checks read the LADDER's whitespace-tolerant
    sensors — `WildcardBindingResolution.singleTypeImportFqns`
    (never the legacy space-blind
    `SourceMetadataScanner.importedTypes`, whose regex cannot span
    spaces around dots — a spaced `import demo . Base;` would be
    invisible to it and the TYPE hit would mint a definite over an
    uncompilable CU) and
    `RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake`.
    **Sibling fix, in-tier and receipted**: the arm's OWN
    single-type consult (WBU:840, `SourceMetadataScanner.importedTypes`)
    carries the same pre-existing space blindness — it is swapped
    to `singleTypeImportFqns` in this tier (fail-closed widening:
    the tolerant scan sees strictly more; no existing fixture
    carries spaced single-type imports of an extends name —
    verified by the flip sweep; the swap's blast radius is the
    extends arm alone).
  - Two distinct TYPE hits ⇒ ABSTAIN (the ambiguity — the same
    7.5.x class).
  - TYPE alone ⇒ `staticImportMemberResolution` — the member's
    ACTUAL declaring type (R11-6: a direct member resolves in the
    prefix's file; an INHERITED member resolves through the
    prefix's single-level superclass — never a fabricated
    `Holder$Base` when Base lives on Parent): direct members of
    the prefix, else the resolved superclass's direct members;
    unresolvable position ⇒ ABSTAIN. HIT returned.
  - NON_TYPE ⇒ continue; every import NON_TYPE ⇒ fall through
    (noneOf — the resolution proceeds to the single-type/same-
    package consults; P-k12: the extends decoy resolves normally).

The in-progress guard threads (file, level, spelling) keys as
today; the kind consult's own recursion rides the same set.

### 2.4 The static-on-demand arm (the guard consult)

T-5's charter arm of rung 6: `import static P.*;` — a competing
supplier of the name. Consulted ONLY at the abstention guard
(`definite == null`) — definite exits outrank on-demand suppliers
by JLS 6.4.1 (P-k13: a single-type import beside a static-on-demand
supplier compiles clean and binds the import), so the consult can
never degrade a definite exit by construction:

```java
if (definite == null) {
  // Rung 6's static-on-demand supplier consult (T-5's arm):
  // collect "static_on_demand_supplier:<P>" when the base type
  // supplies — or may supply — the name; the guard abstains with
  // the reason riding the marker (visibility, the #62 rule).
  scanner.wildcardEntryGateAbstentionReasons
      .addAll(WildcardBindingSuppliers.staticOnDemandSupplierReasons(
          scanner, file, simpleName));
  return Verdict.UNPROVABLE;
}
```

`staticOnDemandSupplierReasons` scans the masked source for
`import static P.*;` (whitespace-tolerant, identifier classes —
`*` never matches the single-member scans; the scan's boundary
probes are §4's P-k17 family). Per prefix P:
- unresolvable over the declared universe (binary-only, missing)
  ⇒ supplier-UNKNOWN ⇒ reason (fail-closed; T-6 owns the binary
  prefix tri-state consults).
- resolved: a DIRECT member TYPE of the name ⇒ the supply question
  is DETERMINATE (JLS 8.5 hiding is access-independent — the
  declared member cuts the inherited chain): supplier iff
  importable-to-importer AND static-eligible; a declared member
  that FAILS either ⇒ NO reason and the inherited consult NEVER
  RUNS (round-1 review, finding 6 — the reference's R7-12
  semantics, javac-determinate: the on-demand form errors nowhere,
  the inaccessible/non-static member supplies nothing; the plan's
  earlier "uncertainty rides the reason" model was wrong). NO
  direct member type ⇒ the SINGLE-LEVEL inherited consult, BOTH
  DIRECTIONS (round-1 review, finding 7): a member type on the
  resolved superclass counts as a supplier iff inherited-into-the-
  PREFIX's-package (ISR reuse) AND importable-to-the-importer AND
  static-eligible; unenumerable shapes (implements on the base,
  multi-name extends slice, unresolvable superclass, a resolved
  superclass with its own extends/implements — R18-7) ⇒ reason.
- A FIELD-only or member-free enumerable base ⇒ NO reason (fields
  never supply type names; P-k1b). A static METHOD member of the
  name ⇒ NO reason likewise (P-k1c).
- The reason detail is the prefix. The consult runs ONLY at the
  guard (§2.4's placement): supplier reasons therefore never ride
  the EARLIER UNPROVABLE exits (the 2b namesake, the conflict
  exits, rung-3/rung-5 abstentions) — verdict-safe (all already
  UNPROVABLE), and receipted here so a later round never reads the
  gap as an incompleteness bug (round-1 review, finding 16).
Until T-6's PROVEN baseline the arm's only observable is the
reason set (the guard abstains either way) — the cells pin reason
presence/absence.

### 2.5 Prose that rides the squash

- `WildcardBindingResolution` class javadoc: the entry-gate bullet
  gains the kind tri-state sentence (TYPE merges as an effective
  single-type import; NON_TYPE collects nothing; UNKNOWN keeps the
  reason); the ladder list notes rung 6's static-on-demand arm
  (T-5's charter arm; T-6 owns the remaining supplier consults and
  the PROVEN baseline).
- `singleStaticImportReasons` javadoc: the well-formed branch's
  "kind gate is T-5's consult" sentence becomes the tri-state
  description; the scan is RESTRUCTURED into
  `wellFormedSingleStaticPrefixes` (name-matched prefixes) plus the
  malformed branches — RECEIPT (round-2 review, finding 7): today
  the one-segment malformed reasons and the well-formed kind
  reasons interleave in SOURCE order inside one loop; the
  restructure splits the branches, so a file mixing
  `[one-segment line, well-formed line]` flips the INTRA-family
  reason order. No cell pins that order today (cell 3d —
  `duplicateAndPoisonReasonsCoexistInOrder` — pins
  CROSS-family — malformed-static before duplicate-single — and
  preserved: the static family is still collected before the
  single-type family).
- `TypeImportView` javadoc: the effective-import widening (the
  conflict/namesake/arm machinery now covers static-type imports —
  P-k2a/P-k3).
- `WildcardBindingUniverse.fullUniverseTypeFile` javadoc: the R10-9
  interim clause becomes the kind-aware resolution sentence (the
  P-k5/P-k12 receipts). `fileHasSingleStaticImportOf` is DELETED
  with arm iii (round-2 review, finding 5 — its semantics silently
  invert post-restructure: a NON_TYPE well-formed import collects
  no reason, so it would report "no single-static import" for a
  field import of the spelling; dead code and a live drift hazard
  otherwise).
- `JavacAbstentionEvidence` route-attributes javadoc: the reason
  vocabulary gains `static_on_demand_supplier:` beside the entry-gate
  vocabulary, and the `duplicate_single_type_import` entry gains
  its WIDENED classes (the static-type × single-type conflict and
  the static-type × static-type ambiguity — P-k2a/P-k15 — beside
  the single×single duplicate; round-1 review, finding 17).
- `EntrySurfaceCoverageLedger` entry 9: the T-5 sentence beside the
  T-3/T-4 ones.
- `AnnotationSurfaceWildcard.ladderTrustedArguments` javadoc: the
  T-4 NOTE stays; the rung-6 note gains the static-on-demand arm.
- The new `WildcardBindingSuppliers` class javadoc: the tri-state,
  the P-receipts, the fail-closed divergences from the reference
  (duplicate-member UNKNOWN; any-UNKNOWN-abstains at the extends
  arm).

## 3. Acceptance cells (RED first, then minimal GREEN)

New test class `WildcardStaticImportKindGateTest` (the
WildcardInheritedMemberRungTest seam/helper patterns; route cells
on the Skeleton patterns). Standard site: `package demo;` + the
jakarta import pair + simple `@Path` occurrences; kinds asserted
through the seam verdict AND the route observables where they
discriminate. Every cell deterministic (no chmod/mirror-race
shapes; the T-4 mirror-dominance registration applies — abstention
cells assert the SEAM verdict where the mirror lane can answer the
route).

**Entry gate — the NON_TYPE unblocking (the PLAN-316 receipt-3
removal):**
1. `fieldImportBesideSingleTypeImportKeepsTheArmProven` — canonical
   single-type import + `import static other.Consts.Path;` (public
   static final field) ⇒ seam PROVEN_CANONICAL, route `/api/items`,
   no marker, EMPTY diagnostics. RED (main abstains with the kind
   reason).
2. `methodImportBesideSingleTypeImportKeepsTheArmProven` — the P-k1c
   shape (public static method). RED.
3. `fieldOnlyStaticImportUnpoisonsTheGuardShape` (RED) — wildcard
   only + a field import ⇒ UNPROVABLE (guard), EMPTY diagnostics
   (the kind reason is gone — main's unconditional reason fails
   the assertion); the marker still rides (T-6's baseline
   pending).
4. `noMemberImportContinuesTheLadder` — member-free Holder ⇒
   NON_TYPE (P-k8): seam/route as cell 3 — EMPTY diagnostics. RED on
   the diagnostics (main carries the kind reason).

**Entry gate — the TYPE merge:**
5. `memberTypeImportAloneAnswersTheArmShadowed` — `other.Holder`
   declares `public @interface Path`, wildcard only ⇒ seam SHADOWED
   (the effective import is non-canonical), route `/api`, no
   marker. RED (main abstains).
5b. `memberTypeAndFieldImportsPairwiseInteract` (round-2 review,
   finding 3 — the pairwise pin): `import static other.Holder.Path;`
   (member type) + `import static third.Consts.Path;` (public
   static field), wildcard only ⇒ ONE effective entry ⇒ arm
   SHADOWED; a field import never displaces the member-type
   binding (javac-probed clean; the pair compiles and binds the
   member type). RED.
6. `staticTypeImportConflictsWithSingleTypeImport` (RED — the
   reason vocabulary flips from the kind reason main collects) —
   the P-k2a shape ⇒ UNPROVABLE +
   `duplicate_single_type_import:Path` riding.
6b. `sameTypeSingleAndStaticImportsLegallyCollapse` (RED —
   round-4 review, finding 2 — the entry-gate acceptance pin for
   §2.2 rule (a)'s exception): `import p.Holder.Path;` +
   `import static p.Holder.Path;` (the SAME member type through
   both flavors) ⇒ ONE effective entry ⇒ arm SHADOWED, route
   `/api`, no marker, no conflict reason. RED (an unconditional
   co-presence conflict fails it).
6c. `twoStaticTypeImportsConflict` (RED — round-4 review,
   finding 3 — the rule-(c) pin; main's kind reason is not the
   duplicate reason): `import static p.Holder.Path;` +
   `import static q.Other.Path;` (member types in both) ⇒
   UNPROVABLE + `duplicate_single_type_import:Path` riding (P-k15).
6d. `sameStringDifferentTypesConflict` (RED — round-4 review,
   finding 3 — the rule-(a) ambiguous same-string pin; main's
   kind reason is not the duplicate reason): the P-k16 shape
   (a default-package class `x` with member type Path, beside
   package `x` declaring top-level Path; `import x.Path;` +
   `import static x.Path;`) ⇒ UNPROVABLE + the duplicate reason
   (the resolution ambiguity, never the legal collapse).
7. `staticTypeImportConflictsWithTopLevelNamesake` (RED — main's
   kind reason is not the namesake-conflict reason: main's
   namesake exit is gated on the scanned single-type list only,
   empty in this shape) — the P-k3 shape
   ⇒ UNPROVABLE + `single_type_import_namesake_conflict:Path`.
8. `inheritedMemberTypeImportMergesAsEffectiveImport` — the P-k7
   shape (Holder extends Parent, Parent declares the member) ⇒ seam
   SHADOWED. RED.
9. `privateMemberTypeImportAbstains` — P-k6a ⇒ UNPROVABLE +
   `static_import_kind_unresolved:other.Holder` (vocabulary
   unchanged). GREEN-guard (born green, pins the classification).
10. `nonStaticMemberClassImportAbstains` — P-k6b ⇒ as cell 9.
11. `binaryOnlyPrefixStaysKindUnresolved` (GREEN-guard — the
    classification pin: main collects the reason unconditionally;
    the cell guards a wrongly-resolving prefix consult) —
    `import static java.util.Objects.Path;` ⇒ the reason rides
    (deterministic).
12. `dottedNestedPrefixResolvesThroughTheUniverse` (RED — main's
    kind reason poisons the arm's PROVEN) —
    `import static other.Holder.Child.Path;` with Child declaring a
    public static field ⇒ NON_TYPE ⇒ seam PROVEN (single-type
    import present) — the charter-divergence pin.
13. `literalDollarHolderIsItsOwnTypeInfo` (R10-5/6) — a top-level
    type LITERALLY named `Holder$Inner` in package other declaring
    a `public static final String Path = "";` FIELD; prefix
    `other.Holder$Inner` resolves to IT (never a nested
    Holder.Inner — the P18 receipt), member-depth through the
    resolved literal TypeInfo; beside the canonical single-type
    import ⇒ kind NON_TYPE ⇒ seam PROVEN_CANONICAL, route
    `/api/items`, EMPTY diagnostics (§0's PROVEN expectation).
    Control: a nested `other.Holder.Inner` member with the same
    import ⇒ prefix resolves to the nested dotted form — the
    kinds stay kind-correct per shape. RED.
14. `deeperHierarchyKindStaysUnknownSeam` (R18-7) — the T-3 cell-7
    Grand shape, asserted at the SEAM (UNPROVABLE + the kind
    reason). GREEN-guard.

**The field grammar family (R10-5/R21-3/4 — one cell per boundary
class; the UNKNOWN-expectation cells are GREEN-guards —
classification pins, born green on main's unconditional kind
reason — per the round-3 review, finding 3):**
15. `arrayTypedFieldIsNonType` (RED — round-4 review, finding 1:
    main's unconditional kind reason poisons the arm's PROVEN) —
    `public static final String[] Path;` ⇒ NON_TYPE ⇒ PROVEN +
    EMPTY diagnostics.
16. `multiDeclaratorFieldIsNonType` (RED) — `static int a, Path;`
    ⇒ NON_TYPE ⇒ PROVEN + EMPTY diagnostics (as cell 15).
17. `annotatedDeclaratorIsNonType` (RED) — `static
    @Deprecated String Path;` ⇒ NON_TYPE ⇒ PROVEN + EMPTY
    diagnostics (as cell 15).
18. `dollarInsideIdentifierIsNotStatic` (R21-3, GREEN-guard —
    the reference's own fixture shape) — the holder declares a
    `private @interface Path` beside `public R$static Path;`: the
    instance field never reads as a static field ⇒ no
    accessible-static-field escape from the failing member type ⇒
    UNKNOWN, the reason rides; a broken `\bstatic\b` match ⇒
    NON_TYPE ⇒ PROVEN ⇒ the marker disappears (the regression
    arm).
19. `modifierTokenBoundariesHoldCrossPackage` (RED cell — the
    same-package control is the main-failing arm; the
    cross-package arm is the born-green discriminator within;
    R21-4, round-1 review finding 8; the reference's fixture
    shape): a cross-package
    holder declaring a `private @interface Path` beside
    `static publicType Path;` (no real `public` modifier;
    package-private) ⇒ correct token reading ⇒ the field is
    inaccessible ⇒ no escape from the failing member type ⇒
    UNKNOWN, `static_import_kind_unresolved` riding; a broken
    `\b`-style match reads the type name as the modifier ⇒
    NON_TYPE ⇒ PROVEN + EMPTY diagnostics. The REASON channel is
    the discriminator; the same-package control (the accessible
    static field beside the failing member type — the reference's
    P7 shape) asserts NON_TYPE (the RED arm — round-4 review,
    finding 1).
20. `methodLocalNeverQualifiesAsTheField` (GREEN-guard — the
    reference's fixture shape) — a `private @interface Path`
    beside `public static void init() { int Path = 0; }` and a
    static-block local: the locals fail the member-depth rule ⇒
    UNKNOWN, reason rides (a broken depth rule ⇒ NON_TYPE ⇒
    PROVEN, the regression arm).
21. `staticInitializerLocalNeverQualifies` (GREEN-guard — folded
    into cell 20's fixture, the reference's own two-arm shape)
    ⇒ UNKNOWN, reason rides.
22. `assignmentInInitializerIsNotADeclarator` (GREEN-guard — the
    reference's fixture shape) — a `private @interface Path`
    beside `public static int other = (Path = 1);` ⇒ the
    assignment target fails isDeclaratorName ⇒ UNKNOWN, reason
    rides.
23. `uninitializedAndReorderedStaticFieldQualifies` (RED) —
    `static public String Path;` (order) and `static String
    Path;` (uninitialized), each PUBLIC cross-package (bullet 1's
    accessible shape, unambiguous) ⇒ NON_TYPE ⇒ PROVEN + EMPTY
    diagnostics beside the single-type import (main collects the
    kind reason and abstains — the flip is the red arm).
24. `crossPackagePackagePrivateFieldIsNotAccessible` (RED cell —
    the same-package control is the main-failing arm; the
    cross-package arm is the born-green discriminator within;
    P7; the reference's fixture shape): a cross-package holder declaring a
    `private @interface Path` beside a package-private
    `static String Path;` ⇒ the field is inaccessible cross-package
    ⇒ no escape from the failing member type ⇒ UNKNOWN, reason
    rides; the same-package control (the same static field
    same-package — accessible ⇒ NON_TYPE, the reference's P7
    shape) ⇒ PROVEN + EMPTY diagnostics (RED arm).
24b. `dollarIdentifierPrefixResolves` (RED — main's kind reason
    poisons the arm's PROVEN; P5 — round-1 review, finding 12): `import static other.$Holder.Path;` with a
    top-level type literally named `$Holder` declaring the member
    ⇒ the prefix resolves through its dotted form; the charter's
    P5 family pin (the same identifier classes as the scan).
24d. `rejectedCandidateOnlyHolderContinues` (round-7 review,
    finding 1 — the branch-4 rejected-candidate path's pin): a
    member-TYPE-free flat cross-package holder whose only
    name-bearing member is an instance field (`public R$static
    Path;`) ⇒ the candidate is ABSENT ⇒ NON_TYPE ⇒ PROVEN +
    EMPTY diagnostics beside the single-type import. RED (main's
    unconditional kind reason abstains).
24c. `privateMemberHidesInheritedAtTheKindGate` (P-k11's
    single-member shape — round-1 review, finding 12;
    GREEN-guard): Holder
    declares a PRIVATE member type of the name AND extends a
    Parent declaring the public one ⇒ UNKNOWN + the reason (an
    implementation that wrongly consults inherited members past a
    declared private one answers TYPE and fails the cell).

**The extends arm (the R10-9 retirement):**
25. `fieldImportDoesNotBlockTheExtendsResolution` (P-k12) —
    `import static other.Holder.Base;` (public static final Object
    Base) + the demo.Base decoy ⇒ the extends resolves the decoy,
    member-free ⇒ clear ⇒ seam PROVEN_CANONICAL. RED (main
    abstains at the interim).
26. `staticTypeImportResolvesTheExtendsNameOverTheDecoy` (P-k5,
    R10-9 — the ROUTE-OBSERVABLE complement to the re-labeled WIMR
    cell 22's seam pin, per the round-3 review, finding 6): the
    same fixture shape with explicit route-level assertions —
    route `/api` (the widened admission declined), NO marker, EMPTY
    diagnostics. RED.
26b. `sameTypeSingleAndStaticExtendsImportsResolve` (round-3
    review, finding 1, probe G): `import p.Holder.Base;` +
    `import static p.Holder.Base;` (the SAME member type through
    both flavors) + the same-package decoy ⇒ the exception fires:
    the extends resolution returns the member hit ⇒ rung 4 ⇒ seam
    SHADOWED, route `/api`, no marker. RED (an unconditional
    co-presence abstain fails it).
27. `inheritedStaticTypeImportResolvesTheDeclaringType` (RED —
    main abstains at the interim; R11-6) —
    the member lives on the PREFIX'S SUPERCLASS (Holder extends
    Parent; Parent declares `public static class Base` with the
    member) ⇒ the extends hit is Parent's file/declared name, never
    a fabricated `Holder$Base`.
28. `extendsNameStaticTypeImportConflictAbstains` (GREEN-GUARD —
    born green under the T-4 interim, labeled per the round-1
    review finding 14) — TYPE-kind at the extends name × a
    single-type import of the extends name ⇒ the extends
    resolution ABSTAINS (P-k2a class) ⇒ seam UNPROVABLE.
29. `extendsNameStaticTypeImportNamesakeAbstains` (GREEN-GUARD —
    born green under the T-4 interim) — TYPE-kind at the extends
    name × a same-CU top-level namesake ⇒ ABSTAIN (P-k3 class).
30. `malformedStaticImportStillPoisonsTheExtendsArm` — the
    interim's name-independent malformed discipline preserved
    (one-segment shape) ⇒ ABSTAIN. GREEN-guard.

**The static-on-demand arm:**
31. `staticOnDemandSupplierCollectsTheReason` — `import static
    other.Holder.*;` with Holder declaring the member type ⇒ guard
    abstention + `static_on_demand_supplier:other.Holder` riding.
    RED (main's diagnostics are empty).
31b-31e. **The on-demand scan's BOUNDARY family (round-3 review,
    finding 2 — the tier's one new regex, probed by run per
    AGENTS; the family's cells are labeled per the round-5
    finding-1 fold):** (31b, RED — main's diagnostics are empty)
    the single-char segment (`import static p.Q.*;` with a
    two-char class Q declaring the member ⇒ reason rides with
    prefix `p.Q`); (31c, RED — likewise) the `$`-segment
    (`import static other.$Holder.*;` with a top-level type
    literally named `$Holder` declaring the member ⇒ reason rides
    — cell 24b's on-demand twin); (31d, RED — likewise) whitespace
    around the dots and the `*` tail (`import static
    other . Holder . * ;` ⇒ the captured prefix is
    whitespace-stripped, reason rides) — the NEW
    `\s*\.\s*\*\s*;` tail slice no existing cell exercises;
    (31e, RED as a combined cell — the keyword-boundary half is
    born-green; the DISJOINTNESS half fails on main, whose
    unconditional kind reason rides the member-free-holder
    fixture; the RED-run receipt corrected the round-5 label)
    `import staticx.y.*;` never enters the on-demand scan — the
    fixture asserts EMPTY supplier reasons; the existing
    `staticxNonStatementExitsShadowedViaTheArm` cell pins only the
    single-member scan; plus the DISJOINTNESS control: a
    single-member `import static other.Holder.Path;` alone (Holder
    member-free ⇒ NON_TYPE under T-5, no kind reason) asserts
    EMPTY supplier reasons AND no kind reason — the on-demand
    regex never matches the single-member form (the fixture is its
    own control; cell 31's fixture cannot carry a single-member
    import of the name without answering the arm before the
    guard).
32. `staticOnDemandInheritedMemberSupplies` (RED — main's
    diagnostics are empty) — Holder extends Parent declaring the
    member ⇒ reason rides.
33. `staticOnDemandFieldOnlyNeverSupplies` (GREEN-guard — born
    green on main; the reason-absence assertion is the
    discriminator against a spurious-supplier regression) —
    Holder declares only the field ⇒ EMPTY diagnostics at the
    guard.
34. `staticOnDemandNeverDegradesADefiniteExit` (P-k13,
    GREEN-GUARD — born green: the consult does not exist on main)
    — the supplier present × the canonical single-type import ⇒
    seam PROVEN_CANONICAL, no marker, no supplier reason.
35. `staticOnDemandBinaryOnlyPrefixIsFailClosed` (RED — main's
    diagnostics are empty) — `import static
    java.util.Objects.*;` ⇒ reason rides (unenumerable).
36. `staticOnDemandPrivateMemberSuppliesNothing` (round-1 review,
    finding 6 — the REBASED model; GREEN-GUARD — green on main AND
    on a correct T-5, red only against the withdrawn uncertainty
    model): Holder declares a PRIVATE member type of the name
    (Parent's public one cut by JLS 8.5 hiding) ⇒ NO reason — the
    supply question is DETERMINATE (the on-demand form errors
    nowhere; the inaccessible member supplies nothing); EMPTY
    diagnostics at the guard.

**Sanctioned edits to EXISTING cells (§1's flip inventory):**
- Skeleton cell 3b: the reason assertion folds to
  `duplicate_single_type_import:Path`; the cell comment's "kind
  unresolved" prose folds to the conflict description (the cell's
  own round-4 comment anticipates the fold).
- `WildcardBindingSkeletonTest.classFirstSelectionPreservesThe
  MethodWildcardsReasons`: the reason assertion folds to
  `duplicate_single_type_import:Path`; the "kind-unresolved
  reason" prose folds; the class-first-selection pin untouched.
- `WildcardBindingSkeletonTest.mirrorAnswerBypassesTheFoldUnder
  EntryGateUnknown` (cell 3c): the fixture RE-BASED on
  `private @interface Path` (durably UNKNOWN — P-k6a's class) so
  the mirror-first-over-UNKNOWN residual keeps a live fixture;
  prose folds (the field fixture becomes NON_TYPE and loses the
  pin — round-1 review, finding 4).
- Skeleton `multipleMatchingStaticImportsCollectOneReasonEach`:
  the fixtures gain `private @interface Path` members (kinds stay
  UNKNOWN — P-k6a's class); assertions unchanged.
- WIMR cell 22: re-labeled `staticTypeImportResolvesTheExtendsName
  OverTheDecoy` (cell 26's twin at the WIMR seam — OR cell 26 lives
  in the new class and cell 22 is DELETED as subsumed; the plan
  review picks: PREFERRED — cell 22 stays in place, re-labeled, as
  the R10-9 pin beside its control half, and the new class's cell
  26 covers the route observable).
- WIMR cell 23: the reason assertion folds to
  `duplicate_single_type_import:Path`; the "compilable while the
  kind stays unresolved" prose folds to the conflict description.
- ZERO edits to any other existing cell; the full local suite at
  RED re-verifies the sweep (a flip outside the inventory is a
  finding, escalated, never edited).

## 4. Probes (empirical, never by inspection) — RUN, receipts below

Scratch javac probes (helios08, pinned Temurin 17.0.21.1+2,
`~/p264t5/probes/run.sh`, scratch dirs kept for the review rounds):

- **P-k1a — DONE**: `import static p.Holder.Path;` (public member
  @interface) + canonical wildcard ⇒ compiles CLEAN, javap binds
  `Lp/Holder$Path;`. TYPE binds the site.
- **P-k1b — DONE**: public static final Object field ⇒ CLEAN,
  binds `Ljakarta/ws/rs/Path;`. A field never displaces a type.
- **P-k1c — DONE**: public static method ⇒ CLEAN, binds the
  wildcard. A method never displaces a type.
- **P-k2a — DONE**: static TYPE import × single-type import ⇒
  COMPILE ERROR "a type with the same simple name is already
  defined by the single-type-import of Path". The conflict
  receipt (the CodeRabbit #343 cell-23 finding).
- **P-k2b — DONE**: static FIELD import × single-type import ⇒
  CLEAN (PLAN-316 receipt 3, now javac-probed directly).
- **P-k3 — DONE**: static TYPE import × same-CU top-level
  namesake ⇒ ERROR "Path is already defined in this compilation
  unit".
- **P-k5 — DONE (R10-9)**: `import static p.Holder.Base;` +
  `extends Base` + the same-package `demo.Base` decoy ⇒ CLEAN;
  `super_class: p/Holder$Base`; the body `@Path` binds
  `Lp/Holder$Base$Path;`. The static-type import BEATS the decoy.
- **P-k6a/k6b — DONE**: private member type / non-static member
  class ⇒ ERROR "cannot find symbol: static Path" at the import
  line. Error-typed ⇒ UNKNOWN.
- **P-k7 — DONE**: inherited member type (Holder extends Parent) ⇒
  CLEAN, binds `Lp/Parent$Path;`. TYPE through single-level
  inheritance.
- **P-k8 — DONE**: member-free Holder ⇒ ERROR at the import line
  ONLY (no usage-site error). The site binding stays verifiable ⇒
  NON_TYPE (continue).
- **P-k9 — DONE**: static-on-demand supplier × canonical wildcard
  ⇒ ERROR "reference to Path is ambiguous ... both ... match"
  (SPIKE-3). The supplier arm's ground truth.
- **P-k10 — DONE**: type-on-demand member supplier ⇒ the same
  ambiguity (T-6's consult, receipted for the arm boundary).
- **P-k11 — DONE**: private member type HIDES the inherited public
  one ⇒ ERROR "cannot find symbol: static Path" (JLS 8.5 hiding
  cuts the inheritance) ⇒ UNKNOWN.
- **P-k12 — DONE**: static FIELD import of the EXTENDS name ⇒
  CLEAN; `super_class: demo/Base` — the decoy resolves; the R10-9
  interim retirement's core case.
- **P-k13 — DONE**: static-on-demand supplier × single-type import
  ⇒ CLEAN, binds the import — a definite exit is never degraded by
  an on-demand supplier (JLS 6.4.1).
- **P-k14 — DONE (round-1 review, finding 11)**: an enum-enclosed
  and a record-enclosed PLAIN member `class Path` behind
  `import static p.Holder.Path;` ⇒ ERROR `cannot find symbol` —
  enum/record ENCLOSING does not make a nested class
  static-importable; the plan's staticEligible set (member-kind ∨
  interface-enclosed ∨ explicit static) matches javac EXACTLY. No
  residual — the branch is now probe-backed.
- **P-k15 — DONE**: two single-static TYPE imports of the same
  name from different prefixes ⇒ ERROR `reference to Path is
  ambiguous` — the effective×effective conflict class (§2.2's
  string-independent rule, case c).
- **P-k16 — DONE**: the same-STRING collision
  (`import x.Path; import static x.Path;` over a default-package
  class `x` and package `x`) ⇒ javac ERRORS (the package/type
  ambiguity resolves to errors) — the conflict fires regardless of
  string equality, receipting §2.2's rule and the self-filter
  exclusion.
- **P-k18 — DONE (round-2 review, finding 1)**:
  `import p.Holder.Path; import static p.Holder.Path;` — the SAME
  member type through both flavors ⇒ compiles CLEAN under the
  pinned 17, binds `Lp/Holder$Path;` — the SAME-TYPE exception to
  the co-presence conflict (legal collapse, §2.2 rule (a)'s
  resolution-based exemption).
- **P-k19 — DONE (round-2 review, finding 3)**: a single-static
  TYPE import and a single-static FIELD import of the same name
  from different prefixes ⇒ CLEAN, binds the member type — the
  pairwise interaction pin (cell 5b).
- **Round-3 probes A-G — DONE (the round-3 reviewer's own run;
  A–F re-verified the §4 receipts, G is NEW and load-bearing;
  enumerated per the round-5 review, finding 2)**: (A) the P-k18
  same-type pair re-verified CLEAN, binds `Lp/Holder$Path;`;
  (B) two IDENTICAL single-static TYPE imports ⇒ CLEAN (the
  distinct-count rule's collapse is javac-legal); (C) a member
  type and a static FIELD of one name in one class ⇒ LEGAL,
  binds the member type (the §2.1 TYPE-first branch order);
  (D) the P-k8 member-free holder re-verified (error at the
  import line only); (E) `import static p.Holder.*;` +
  `import static p.Holder.Path;` co-exist CLEAN; (F) the P-k2b
  field-import-beside-canonical re-verified, binds the canonical;
  (G) `import p.Holder.Base; import static p.Holder.Base;` +
  `extends Base` + the decoy ⇒ CLEAN, `super_class:
  p/Holder$Base` — the extends-arm same-type exception's ground
  truth, independently reproduced again in round 5.
- **P-k20/P-k21 — DONE (round-7 review, finding 1 — the
  rejected-candidate-only shapes)**: an instance-field-only flat
  holder (`public R$static Path;`) and a cross-package
  package-private-static-field-only flat holder each yield the
  SINGLE `cannot find symbol: static Path` error at the import
  line, no usage-site error — the P-k8 receipt class extended ⇒
  NON_TYPE (continue), never UNKNOWN.
- **P-k17 — the on-demand scan's regex boundary probes (round-1
  review, finding 13; made CELLS at the round-3 fold — §3 cells
  31b-31e + the disjointness discriminator)**: the single-char
  segment shape (`import static p.Q.*;` — cell 31b), the
  `$`-segment shape (`import static other.$Holder.*;` — cell
  31c, 24b's on-demand twin), whitespace around the dots and the
  NEW `\s*\.\s*\*\s*;` tail slice (cell 31d), the
  `import staticx.y.*;` keyword-boundary rejection (cell 31e),
  and the `*`-vs-single-member scan disjointness (the dedicated
  control fixture in §3 — a single-member import alone asserts
  EMPTY supplier reasons).

## 5. Gates (helios08, ~/p264t5, sequential lanes fine in parallel per the owner's capacity receipt)

`make adapter-test` (JAVA_HOME the pinned 17.0.21.1+2, maven
3.9.11, ADAPTER_TEST_PARALLELISM=8, zero failures) → `make
java-lint` (JDK_BOOTSTRAP the same; refresh ONLY this change's
lint-baseline entries — the NEW class WildcardBindingSuppliers needs
its OWN entry; WBR/WBU metrics may shift, fingerprint = sha256 of
sorted-key canonical JSON; PMD may force placement, behavior
identical, documented in the commit message) → `make
adapter-coverage` (JDK25_BOOTSTRAP the pinned 25.0.5.1+2; 85% floor;
the §3 cells cover the new surfaces).

TDD: RED_320 (the §3 cells, the red/green split as labeled; the
SIX sanctioned existing-cell edits (five folds + the WIMR-22
re-label — round-3 review, finding 4) ride the RED commit as
documented flips) → GREEN_320 (minimal: the WildcardBindingSuppliers
tri-state, the entry-gate/extends-arm/guard wiring, the prose) →
REFACTOR under green (the PMD-forced placement folds). ONE squashed
commit off main; PR references #320 and #264; the PR links to
issue #320.

Review discipline per the owner's standing prompt: adversarial
plan-review subagent (loop until >90% and no actionable findings);
post-implementation adversarial + fresh-eyes subagents over the
FULL cumulative diff (loop); the pre-push gates AND every promised
probe; `@coderabbitai full review` after push; the standing
CodeRabbit loop.

## 6. Residuals REGISTERED on parent #264 (never re-fixed here)

- The TYPE-on-demand and package-on-demand supplier consults, the
  binary-prefix tri-state consults, and the PROVEN baseline are
  T-6's (SPLIT-264-v2 T-6 charter; this tier lands only the
  static-on-demand arm).
- **The entry-gate TYPE-merge vs the reference's
  `NOT_WILDCARD_BOUND` exit** (round-1 review, finding 10b; the
  round-2 review, finding 4 carve-out): our seam answers SHADOWED
  through the arm (never PROVEN — §2.2); the reference declines
  the site as not-wildcard-bound. For the non-conflict shapes the
  route observable is identical (decline, no marker); for the
  CONFLICT shapes (TYPE × single-type, TYPE × namesake, TYPE ×
  TYPE — P-k2a/P-k3/P-k15) our seam is the MORE FAIL-CLOSED:
  UNPROVABLE + marker + reason where the reference declines
  unmarked at its earlier importedTypes gate (cells 3b/6/7 pin
  our form).
- **The extends-arm co-presence conflict abstains** (round-1
  review, finding 10a): TYPE-kind × single-type import of the
  extends name ⇒ ABSTAIN; TYPE-kind × same-CU top-level namesake
  ⇒ ABSTAIN — javac-correct (P-k2a/P-k3) except the SAME-TYPE
  shape, which is LEGAL (round-3 probe G) and handled by the §2.3
  exception — in every form a divergence from the
  reference's `singleStaticTypeImportResolution`, which returns
  the hit with no conflict checks.
- The on-demand arm's declared-member determinate model (a
  declared member that fails accessibility/eligibility ⇒ NO
  reason, inherited consult skipped) MATCHES the reference
  (R7-12) — the plan's earlier uncertainty model was withdrawn at
  the round-1 fold (finding 6); cell 36 pins the corrected model.
- A TYPE-kind single-static import never resolves the ANNOTATION
  site's binding to the member's ACTUAL declaring type (the merge
  carries `prefix + "." + simpleName`): sound because PROVEN is
  unreachable for effective imports (§2.2) and the answer is
  SHADOWED either way; the exact-declaring-type resolution exists
  only at the extends arm (R11-6).
- The enum/record-ENCLOSED member-class non-eligibility is
  javac-probed (P-k14) — the classification matches javac; the
  staticEligible set needs no widening.
- The extends arm's any-UNKNOWN-abstains divergence from the
  reference's first-match-TYPE form (order-independent fail-closed;
  the reference's shape is unreachable-identical for the
  single-import case and order-dependent for the multi-import case).
- The duplicate-member-type UNKNOWN divergence from the reference's
  anyMatch (illegal-Java shapes, the T-4 precedent).
- The kind consult's per-adjudication cost (the R7-2 memoization
  follow-up now covering the kind gate and the supplier consult).
- ~~The identifier-chain StackOverflow family~~ — RETIRED at the
  adversarial-round fold: every LADDER dotted-import scan is now
  possessive-quantified (the TextLayer06 REVIEW_300_01 precedent),
  and the round-2 probe confirms 5,000-segment chains at a 1 MB
  stack overflow in NEITHER direction; the registration was
  withdrawn before the #264 sync (the round-2 review, finding 2).
  The LEGACY `import` scans (TextLayer05/06/12) keep their
  bounded or non-possessive forms under the legacy-lane
  byte-identity receipt — the `$import`-boundary and
  deep-dotted hazards there are contrived (not valid Java, never
  ladder-consulted) and stay REGISTERED on #264 as the legacy
  lane's own follow-up (the round-2 review, finding 3).
- The supplier reasons' guard-only channel (they never ride the
  earlier UNPROVABLE exits — §2.4's receipt): a future rung that
  collects them earlier must re-derive the JLS 6.4.1
  definite-exit precedence first.
- The charter-divergence receipt (§0): dotted-nested/literal-$
  prefixes resolve (the reference's converged semantics) against
  the SPLIT record's "top-level only" interim clause.
- **The interface-FIELD implicit-static gap (the round-3 review,
  finding 2 — probe-verified legal Java, abstention-direction)**:
  a prefix INTERFACE's constant fields (`public interface Holder
  { String Path = "x"; }`) are implicitly static (JLS 9.3) but the
  field consult anchors on the literal `static` token and never
  sees them — the kind gate answers UNKNOWN where javac imports
  the field cleanly (NON_TYPE); the member-TYPE arm implements the
  interface rule (`declaringKind`), the FIELD arm does not. Safe
  direction (the kind-unresolved reason rides, never a definite);
  REGISTERED on parent #264 as the follow-up (the interface-field
  scan arm), never fixed in-tier.
- The WBU:840 sensor-swap ordering dependency (the adversarial
  round, finding 8): the legacy `importedTypes` also captured
  keyword-dot `static.`-prefixed pseudo-FQNs that
  `singleTypeImportFqns` excludes — outcome-equivalent ONLY
  because `singleStaticTypeImportResolution`'s malformed-static
  abstain fires first; a later reordering of those checks must
  re-derive the equivalence.
- The malformed-branch mechanism divergence from the reference
  (main's name-independent `malformed_static_import:` branches vs
  the reference's `""`-prefix kind-loop feed — §2.2, round-1
  review finding 5).
- **The on-demand scan's invisible malformed shapes** (round-4
  review, finding 4): `import static a.*.b.*;`, `import static ;`,
  and the empty-component family match no sensor (single-member,
  keyword-dot, malformed-type, on-demand) and emit no reason; the
  guard still abstains fail-closed (rungs 6–8 stub), so no
  false-definite risk — registered here in the same class as the
  T-1 non-ASCII-whitespace and unicode-escape invisibility shapes.
- The standing T-1..T-4 registrations (the mirror-lane dominance,
  the #336 loop-drop as defense-in-depth, MR-jar/zip shapes, the
  javac-delegation follow-up #297) — unchanged.

## 7. Risks / confidence

- The load-bearing changes are the entry-gate view-merge (every
  conflict shape is MACHINE-DERIVED from the merged view — probe
  receipts P-k2a/P-k3 pin each) and the extends-arm resolution
  (P-k5/P-k12 pin both directions). The kind classification's
  every branch is javac-probed (§4).
- The six sanctioned edits (five folds + the WIMR-22 re-label) are
  each receipted by a probe or the
  cell's own forward-looking comment; the full-suite RED run
  re-verifies the sweep.
- **PR-granularity (the honest estimate)**: prod ~750–850 lines
  (the new class ~500, wiring ~200, prose ~150) + tests ~1,100–1,300
  (49 new cells — 47 numbered plus the disjointness control plus
  cell 24d — + 6 edits; round-6 review, finding 3; round-7
  arithmetic correction) ⇒ **~1.9–2.2k lines** — AT the #280
  spiral threshold. The pre-agreed contingency: if the diff crosses
  ~2k at GREEN or the review loop shows the spiral shape, STOP and
  propose the owner the split along the clean seam — the entry-gate
  tier (the kind tri-state + the view-merge + the entry cells) vs
  the extends/supplier tier (the arm rewiring + the on-demand arm +
  their cells) — per the #280 lesson; never split mid-review-loop.
- The static-on-demand arm is reason-observable only until T-6
  (the guard abstains either way) — the cells pin the reason
  channel; T-6's baseline will exercise the arm's degrade path.
- **Confidence: 96% after the round-8 closure verification —
  READY-FOR-IMPLEMENTATION.** Eight adversarial rounds (38
  round-1..5 findings + the round-6..8 folds) have re-derived the
  §2.2 conflict matrix line-by-line, the extends-arm same-type
  exception (probe G independently reproduced in rounds 3, 4,
  and 5), the §2.1 branch-4 rule assignment (verified TOTAL and
  single-valued across every reachable shape in round 8), the
  flip inventory, and the boundary families without an open
  structural finding; every probe (P-k1..P-k21 + A-G, all under
  the pinned 17.0.21.1+2) has a cell or a run-receipt; all 49
  cells carry truthful RED/GREEN-guard labels with their
  discriminators; the six sanctioned existing-cell edits are
  enumerated identically across §1/§3e/§5/§7.
  Remaining deductions: the empirical-failure surfaces (field
  grammar, the new on-demand regex) are mitigated but not
  eliminated until the RED run proves the cells fail on main
  exactly as labeled; the diff estimate (~1.9–2.2k) sits at the
  spiral threshold (§7 contingency in force).

## 9b. The CodeRabbit ROUND 1 on PR #350 — the resolution rows

All six threads probe-verified under the pinned 17.0.21.1+2
(helios08, `~/p264t5/probes/cr`) before folding:

**R-k22 (4986101744, Minor — prefix accessibility). VALID, fixed.**
A package-private holder cross-package errors the import line
("Holder is not public in p") — the kind gate must abstain, never
classify the inaccessible prefix's members (JLS 7.5.3/7.5.4).
Fix: `prefixAccessibleToImporter` — the containment chain checked
per level through the `importableToImporter` discipline at the
consult entry (covers the direct AND inherited member arms; the
same-CU private-nesting shape abstains fail-closed, consistent
with the member-TYPE arm's own discipline); the on-demand consult
treats the inaccessible prefix as a supplier-UNKNOWN (the reason
rides — the fail-closed observable is identical at this tier).
Cell 9b.

**R-k23 (4986101746, Major — the field early-return skips the
inherited member types). VALID, fixed.** A field does NOT hide an
inherited member TYPE (separate namespaces): `Parent { public
@interface Path }` + `Holder extends Parent { public static int
Path }` imports BOTH and the TYPE binds (javap `Lp/Parent$Path`);
the early NON_TYPE return minted a false PROVEN path beside a
canonical single-type import. Fix: the branch-4 field consult
REMOVED — the hierarchy consult runs first (TYPE / UNKNOWN / the
flat NON_TYPE); the field consult remains only the branch-3 escape
(where the declared member type's JLS 8.5 hiding DETERMINATELY
cuts the chain). The `Holder extends BinaryOnly { public static
int Path }` shape now correctly abstains (an inherited member type
may exist — unverifiable). Cell 8b.

**R-k24 (4986101749, Minor — the static token and the candidate
must share one declaration). VALID, fixed.** `static class Foo {}
public int unused, Path;` rode Foo's braceless body onto the
instance field's comma declarator (the post-comma segment is
clean). Fix: the full-window brace CLASSIFICATION — a declaration
BODY's `{` never follows `=`, `{`, `,`, or `]`; an initializer's
array braces always do (`= {1}`, `{{1}}`, `{ {1}, {2} }`,
`new int[]{1}` — the `]{`-preceded array-creation form admitted;
a `{` preceded by any other char is a body). The window runs
through the annotation-group strip first (the round-3 discipline).
Cell 18c.

**R-k26 (4986101753, Minor — the modifier window loses `public`
before a brace-carrying annotation). VALID, fixed (and re-folded as
§9f/4987756561 — the round-1 fix stripped the WINDOW but still
found its BOUNDARY on raw text).** `public
@SuppressWarnings({"unused"}) static int Path = 1;` started its
window after the annotation's `}` and lost the `public` (javac
imports the field cleanly — lost precision). Fix (the §9f fold):
the boundary is found on the LENGTH-PRESERVING annotation mask
(`maskAnnotationGroups`), so the annotation's braces cannot
truncate the window. Cells 17c2/17d2 (before `static`) and
17b/17e2 (after-`static` positive and the argument negative
control); the 17c2/17d2/17e2 labels follow the 16f2/16g2
convention — the round-3 P-k31 cells own the 17c/17d/17e labels.

**R-k25 (4986101754, Minor — missed declarators leave UNKNOWN).**
VALID, fixed. `static int Path, other;` (the comma terminator) and
`static int Path [ ];` (spaced dimensions) are fields (javap
binds jakarta — NON_TYPE). Fix: `isDeclaratorName` accepts `,` as
a terminator and whitespace inside each dimension pair (the
paren/brace guards stay in the segment checks — a name inside an
initializer's parentheses carries `=`/`(` in its segment). Cell
16b. The type-argument comma concern is the round-4 INFO receipt
(`<>` untracked — the early split is harmless, verified on every
constructible shape).

**R-t6 (4986101764, Minor — the positive field-grammar cells'
negative controls). VALID, fixed.** The cells' holders carried no
member type, so a scanner regression that missed the field passed
through the flat-hierarchy fallback. Fix: a `private @interface
Path` beside each field (the reference's own fixture pattern) —
the field escape is the ONLY route to NON_TYPE; cell 23-pre2's
initializer made compilable (`int x = 1`). Cell 24d KEEPS its
member-type-free fixture BY DESIGN (its discriminator IS the
branch-4 flat-hierarchy fallback — receipted here per the
weakness-disposition law).

## 9c. The CodeRabbit ROUND 2 on PR #350 — the resolution plan

Three findings (one inline + two review-body rows from round 1 that
the round-1 triage missed — the loop's own coverage rule applied):

**A (inline 4988995621, Minor — "Compare resolved declarations, not
import spellings"). VALID, FIX.** Both fields verbatim: Issue —
"Java 17 permits duplicate imports when they identify the same
declaration. This includes mixed single-type/static imports and two
single-static imports. Let public p.Child extends Parent, where
public p.Parent declares public @interface Path. With
import p.Parent.Path; and import static p.Child.Path;, the
inherited-member classifier returns TYPE. These imports identify the
same annotation, but Line 280 compares different strings. The
conflict check then records duplicate_single_type_import:Path and
returns UNPROVABLE instead of the expected unmarked SHADOWED."
Prompt — "Resolve effective imports to declaration identities before
collapse and counting. Apply this correction to the
effective-import count at WBR:291-295 and the matching checks at
WBU:1067-1080. Two static imports through Parent and Child have the
same failure. Keep distinct or unresolved declarations abstaining."
Probes: P-k27 (mixed pair — CLEAN, binds Lp/Parent$Path), P-k28
(two statics — CLEAN, same), P-k29 (the extends-name mixed pair —
CLEAN, super_class p/Parent$Base). FIX: the kind consult returns a
KindDecision(kind, memberDeclaration) — the TYPE case carries the
member's ACTUAL declaring ResolvedType (direct:
prefix.declaredName+"$"+name; inherited: the resolved superclass's
declaredName+"$"+name — identity-equal to resolveDotted of the
declaration's dotted spelling); the entry gate's collapse/conflict
rules compare DECLARATION IDENTITIES (scanned via resolveDotted;
effective via the decision; null ⇒ conflict fail-closed; equal ⇒
collapse); the extends arm's same-type exception compares the
decision's declaration against every scanned import's resolved
identity; two TYPE decisions with equal identities collapse, with
distinct identities abstaining.

**B (round-1 body, Perf/Poor tradeoff — "Member recovery repeats the
superclass lookup that the kind check already ran"). VALID, FIX
(composes with A).** Both fields verbatim: Issue — "For an inherited
static import, the kind check resolves the prefix's superclass. The
extends arm then resolves the same superclass again to recover the
member. Each completed lookup repeats both steps... Carry the
declaring type from the kind decision into the extends arm so the
superclass is resolved once. Keep the UNKNOWN abstention and the
cycle handling unchanged." Prompt — same, "preserve UNKNOWN
abstention and existing cycle handling." FIX: the KindDecision's
carried declaration REPLACES staticImportMemberResolution (deleted;
the R11-6 actual-declaring-type semantics move into the consult:
the direct and inherited arms each build the declaration where they
classify); the extends arm consumes the decision directly — the
second lookup is gone, the guard threading unchanged (the consult
already threads inProgress).

**C (round-1 body, Functional/Poor tradeoff — "Same-file
superclasses are skipped in the inherited static-import
lookup"). VALID, RECEIPTED — the registered residual.** Both fields
verbatim: Issue — "Take p/Holder.java with public class Holder
extends Parent {} and a package-private class Parent { public
static class Base {} }. A class in p that uses import static
p.Holder.Base; cannot resolve Base through Parent... This is a
missed resolution. The import abstains. It does not resolve to a
wrong member... A top-level superclass declared in the searched file
must resolve. Do not remove the current-file exclusion at lines
1219-1220 without checking the other callers of
resolveSamePackageUnique... Keep duplicate detection and the
recursion guard unchanged." Prompt — "Update the same-package
superclass resolution used by fullUniverseTypeFile so a top-level
superclass declared in the searched file can resolve, while
preserving current-file exclusion for other callers... Apply the
correction to both the inherited static-import lookup and the
ordinary extends lookup." Probe P-k30 confirms the javac ground
truth (CLEAN; super_class p/Parent$Base). DISPOSITION: this is the
T-4-REGISTERED residual (PLAN-319 §6: "A same-CU top-level
superclass never resolves (the extends resolution's same-package
consult excludes the occurrence's own file): safe-direction;
registered on parent #264") — the split rule "residuals live on
parent #264, never fixed in-tier" governs; this tier's
inherited-member lookup is a NEW MANIFESTATION of the same
registered class, enumerated per the weakness-disposition law (both
manifestations named: the ordinary extends lookup, T-4's
registration; the inherited static-import member lookup, this
tier). The #264 enumeration comment is posted with the reply citing
the tracker link.

**Sibling sweep:** every import-string comparison site — WBR
adjudicateRaw (the collapse + conflict rules), WBU
singleStaticTypeImportResolution (the co-presence exception),
TypeImportView's self-filter (scanned-only, unchanged), the
scanned-import distinct-count (string-based — a single-type import's
spelling IS its dotted form, so distinct strings are distinct
declarations; whitespace-stripped duplicates already collapse), the
extends arm's importedNames consult (distinct-count on strings,
same argument), WBS's on-demand consult (no import-pair logic).
resolveDotted's null-on-duplicates keeps the P-k16 shape fail-closed.

**Coverage map (requirement | code | probe/evidence | observed):**
- A: same-declaration mixed pair collapses | WBR adjudicateRaw
  identity rules | cell mixedPairSameDeclarationCollapses + P-k27 |
  (filled at push)
- A: two statics same declaration collapse | WBR same | cell
  twoStaticsSameDeclarationCollapse + P-k28 | (filled)
- A: extends mixed pair proceeds | WBU same-type exception identity
  | cell extendsMixedPairSameDeclaration + P-k29 | (filled)
- A: distinct declarations still abstain | WBR/WBU | cell 6c (two
  distinct members) + cell 6d (same-string different-types) |
  already pinned
- A: unresolved scanned beside TYPE abstains | WBR null-identity
  rule | P-k16's cell 6d analog | (filled)
- B: single superclass lookup | KindDecision threading,
  staticImportMemberResolution deleted | cell 27 (the R11-6 pin)
  unchanged | (filled)
- C: same-file superclass receipt | no code change | P-k30 + the
  #264 registration link | (filled)

- A: two statics same declaration at the EXTENDS name | WBU
  two-TYPE identity collapse | cell extendsTwoStaticsSameDeclaration
  + P-k28-extends probe | (filled)
- A: the identity-collapse × top-level-namesake interaction (the
  collapsed pair still errors the CU against a same-CU top-level
  namesake) | WBR namesake-conflict exit | the cell-7 family's
  collapsed-pair companion | (filled)

**Data-shape spec (the plan-review fold):** the identity
dedup/comparison runs in `adjudicateRaw` (where the scanner is in
scope); `TypeImportView` carries the identity-deduped effective
SPELLINGS plus the parallel `KindDecision` list (or the view gains
the decisions — either shape, stated here); the self-filter STILL
never sees an effective entry (the P-k3 fail-closed shape depends
on it); the `StaticImportKind` enum javadoc grows its `KindDecision`
sibling.

**Stale prose:** the WBR collapse comments (string-based wording),
the WBU same-type-exception javadoc (P-k18's string form → the
identity form), PLAN-320 §2.2/§2.3 rules superseded by §9c, the
TypeImportView javadoc's string-merge note (the effective list is
now identity-deduped before the view), the §9b P-k18 receipts
(supersession noted, not rewritten — history).

## 9d. The CodeRabbit ROUND 3 on PR #350 — the resolution rows

**A (inline 4989468229, Minor — "Reject field candidates inside
annotation arguments"). VALID, FIX.** Both fields verbatim: Issue —
"With `public static @Flag(value = Path, other = 2) int x;`, `Path`
can refer to an imported constant. The trailing comma passes the
name check. Stripping the incomplete annotation then removes the
opening parenthesis that would reject the candidate. If the holder
also declares a private member type `Path`, the scanner invents a
static field and can return `PROVEN_CANONICAL` instead of
abstaining." Prompt — "Reject a candidate whose position is inside
an annotation group before stripping annotations from its prefix.
Keep annotations that end before the actual field name eligible."
Probe P-k31 (pinned 17.0.21.1+2): the shape errors the import line
(`cannot find symbol: static Path` — no static member of the name
exists; the annotation argument is irrelevant to the import) — the
P-k6a discipline requires UNKNOWN. FIX: in
`declaratorCandidateQualifies`, BEFORE the strip-based segment
checks, reject any candidate whose nameAt falls STRICTLY INSIDE an
annotation group: scan [statementStart, nameAt) for `@`, compute
each group's extent through the shared `annotationGroupEnd` on the
FULL masked source (the group may extend past nameAt — that is
exactly the reject case); a group ENDING before nameAt leaves the
candidate eligible (cell 17b's completed-annotation shape stays
green). Cell: the P-k31 shape with the private member type ⇒
UNKNOWN + the kind reason.

**B (inline 4989468235, Minor — "Assert that the mixed pair retains
the class route"). VALID, FIX.** Both fields verbatim: Issue —
"Both helpers return `""` when the scan emits no route for CALLEE.
A regression that drops the route for the collapsed pair would
pass both assertions and leave the separate seam assertion green."
Prompt — "Update the mixed-pair test to assert the emitted route
paths for CALLEE using assertRoutePaths, expecting the /api route
as in the single member-type control; keep the existing abstention
and diagnostics assertions." FIX: cell 6e gains
`assertRoutePaths(facts, CALLEE, List.of("/api"))` (the pin closes
the empty-route pass-through).

**C (nitpick, WBS:819 — "Reuse dotted prefix lookups across
sites"). RECEIPTED.** Both fields verbatim: Issue — "Each abstaining
site in a file with `import static java.lang.Math.*;` can scan the
entire declared source universe to get the same null result. The
single-static consult repeats the same lookup for matching imports
across sites." Prompt — "Cache dotted resolutions, including
misses, against the scanner's memoized universe. Keep
guard-dependent hierarchy decisions out of the cache." This is the
R7-2 memoization follow-up REGISTERED on parent #264 at the tier's
open (the #264 registration comment lists it: "the R7-2
memoization follow-up now covering the kind gate and the supplier
consult") — a nitpick-class performance residual, never fixed
in-tier per the split rule; the reply cites the tracker link.

**Coverage map (observed at the fold head):** A: the
annotation-argument candidate rejected | WBS
declaratorCandidateQualifies containment check | cell
annotationArgumentCandidateIsNotAField + P-k31 | green (66/66).
A: completed annotations stay eligible | same | cells 17/17b |
green. A: the masked-string boundary | same (the FULL-MASKED-SOURCE
extent) | cell maskedStringInAnnotationArgumentStaysEligible |
green. A: the nested-paren boundary | same (the balanced depth
walk) | cell nestedAnnotationGroupsWalkTheirDepth | green. B:
cell 6e's route pin | the cell | assertRoutePaths /api | green.
B: the sibling route pins (the plan-review fold — 6f/6h/28b/28c
never asserted routes at all) | all four cells |
assertRoutePaths /api each | green. C: the receipt | no code | the
#264 registration link (the R7-2 row, verified on the body) |
replied. The exact-boundary marker shape (`static @Flag Path;` —
an uncompilable holder, out of the P-k6a/P-k8 contract) receipted
per the plan-review INFO row: pre-existing, unchanged by the
fix.

**Stale prose:** the isDeclaratorName comment's qualifier note
gains the annotation-containment pointer; the §9b P-k25 receipt's
"neither reaches the modifier read" claim gains the annotation-
argument exception (the containment check is what keeps it true).

## 9e. The bot's analysis-chain follow-ups on the R-k24/R-k25 threads

**A (4987754701 — the static-METHOD hole in the brace
classification). VALID, FIX.** Verbatim: "The class-body case is
covered, but the same issue remains for a static method followed by
a comma declarator: `private @interface Path {} public static void
init() {} public int unused, Path;` — The comma split removes
`init()` from the candidate segment, so the `(` check does not see
it. The full-window check permits the method body's `{` because it
follows `)`. The instance field can therefore still produce
`NON_TYPE` instead of `UNKNOWN`. Please add this case to the
boundary check while retaining the anonymous-class initializer
control." Probe P-k32: the import errors (`cannot find symbol:
static Path`) ⇒ UNKNOWN. FIX: a `){`-preceded brace admits ONLY
when a DEPTH-ZERO `=` appeared earlier in the stripped window (the
initializer context — `= new Object(){}`); the method shape has no
`=` ⇒ reject. The anonymous-class control (cell 16e) keeps its `=`.
Cell 18d (the method shape ⇒ UNKNOWN + the reason).

**B (4987761433 — two parts). VALID, FIX both.** Verbatim: "At
Line 691, `isDeclaratorName` does not accept an annotation before a
dimension, such as `Path @Dim []`. ... At Line 609, the segment
walk splits on commas inside type arguments. For
`Triple<String, Path, String>`, the segment before `Path` contains
no angle bracket, so the check can classify the type argument as a
field and return a false `NON_TYPE`. Please add coverage for both
cases and keep the type-argument check fail-closed." Probes: P-k33
(`public static int Path @Dim [];` with a TYPE_USE `@Dim` — CLEAN,
binds the wildcard through the field ⇒ NON_TYPE); P-k34
(`public static Triple<String, Path, String> m;` — the import
errors ⇒ UNKNOWN). FIXES: (a) the dimension loop in
`isDeclaratorName` skips annotation groups (`@Name` + optional
balanced parens) before each `[` (JLS 8.3); (b) the segment walk
tracks ANGLE depth (only at paren==0 && brace==0, clamped ≥0 — at
declarator depth, `<`/`>` are generics; comparisons live inside
parens/braces or carry `=` and are guarded) and splits only at
angle==0 — the type-argument comma no longer splits, so the `<`
lands in the candidate's segment prefix and the existing angle
guard rejects (fail-closed preserved). Cells 16f2 (annotated dim ⇒
PROVEN) and 16g2 (middle type-arg ⇒ UNKNOWN + the reason).

**A-positional (the bot's analysis-chain follow-up on the fold,
P-k35). VALID, FIXED.** Verbatim: "The reported case is covered,
but the same boundary issue remains when the instance field has an
initializer: `private @interface Path {} public static void
init() {} public int unused = 0, Path;` — the check at Line 553
scans the whole window for `=`. It therefore accepts the method
body's brace even though `=` occurs after that body. ... Please
add this case while retaining the anonymous-class initializer
control." Probe P-k35: the import errors (cannot find symbol:
static Path) ⇒ UNKNOWN. FIX: the brace walk is POSITIONAL — the
`){`-admission test runs AT each brace against the
`sawInitializerEquals` state AS OF THAT POSITION; a later `=` (the
field's own initializer) never rescues an earlier method brace.
The anonymous-class control (cell 16e, `=` before its brace)
unchanged. Cell 18d gains the initialized-instance control arm.

**Coverage map (observed):** A: the method-body shape rejects |
WBS brace classification | cell 18d + P-k32 | green at push. A:
the anonymous-class control keeps its `=` | same | cell 16e |
green. B(a): the annotated dimension qualifies | isDeclaratorName
dimension loop | cell 16f2 + P-k33 | green. B(b): the middle
type-argument rejects | depthTrackedSegmentStart angle depth +
the angle guard | cell 16g2 + P-k34 | green. B(b): the
generics-typed-field fail-closed receipt unchanged | the angle
guard | cell 16d | green.

## 9f. The bot's analysis-chain follow-up on the R-k26 thread

**C (4987756561 — the BEFORE-`static` annotation defeats the
modifier window). VALID, FIXED (RED first: cell 17c2 failed at head
with UNPROVABLE over a javac-clean import).** Verbatim: "`@jordigilh`
The reported fix does not address the before-`static` case. In
`WildcardBindingSuppliers.java`, Line 523, the code selects the
modifier window **before** stripping annotation groups. The
annotation's `}` still truncates the window and removes `public`.
Cell 17b tests the annotation after `static`; it does not cover the
reported before-`static` form. Please find the declaration boundary
before selecting the modifier window, and add that regression case.
I could not run the tests in this environment. I am not marking the
finding as addressed." The bot's diagnosis held at head: the
boundary scan (`lastIndexOf(';','{','}')` before `staticAt` on RAW
text) stopped INSIDE `@SuppressWarnings({"unused"})` — the argument
list's `}` truncated the modifier window, and `public
@Deprecated`-style accessibility was lost (lost precision: probe
P-k26, already receipted, shows javac imports the field cleanly).
FIX: `maskAnnotationGroups` — a LENGTH-PRESERVING per-group space
mask; `statementStart`, the depth-tracked segment walk, the `){`
brace window, and the R7-14 modifier window all read the MASKED
text (indices aligned with `masked`, so `staticAt`/`nameAt`
address the same positions). The annotation-containment loop keeps
the RAW text (it needs the real `@` positions) with its
`statementStart` taken from the mask. Sibling sweep: all three
former `stripAnnotationGroups` window selections in
`declaratorCandidateQualifies` (segment prefix, brace window,
modifier window) now read the mask — the strip helper remains only
for the segment-prefix belt-and-braces pass; no other method in the
file selects a window by boundary scan.

**Coverage map (observed):** C: the bot's exact before-`static`
shape (with `= 1`) imports cleanly and now qualifies | WBS
`maskAnnotationGroups` + the modifier window on the mask | cell 17c2
+ P-k26 | green at push (RED at head: UNPROVABLE). C: the nested
before-`static` group, the string-literal `@` inside it, and the
no-arg marker on the previous member | same | cell 17d2 | green.
C: the candidate inside a BEFORE-`static` annotation argument still
rejects (the containment loop sees the group with the mask-moved
boundary) | the containment loop on raw text | cell 17e2 | green.
C: the annotation-AFTER-`static` arm unchanged | the mask is
position-preserving | cell 17b | green. C-fresh-eyes: an
UNTERMINATED group (`@Foo(` to EOF — reachable from a comment,
which the literal mask does not erase) reported past the source
and misaligned the mask | `annotationGroupEnd` clamped to the
source length | 192/192 wildcard lane at the clamp | green (the
group blanks to EOF, fail-closed — UNPROVABLE, same direction as
the strip). Baseline: the WBS class-CC entry 173→177 at the fold's
measurement; two pre-stale entries retired; entry count 42→40.

## 9g. The bot's resumed-pass finding on the angle-depth handling

**D (4991132760, Minor — initializer comparisons treated as type
arguments). VALID, FIXED (RED first: cell 16h failed at head with
UNPROVABLE over a javac-clean field import).** Verbatim: "For
`public static boolean earlier = 1 < 2, Path;`, `<` increases
`angleDepth`. The following comma cannot start the `Path` segment.
The retained `=` then rejects this valid static field. If the
holder also declares `private @interface Path {}`, classification
becomes `UNKNOWN` instead of `NON_TYPE`. A canonical single-type
import consequently loses its definite verdict. Distinguish
initializer expressions from type-argument scopes. Preserve
rejection of `Triple<String, Path, String>`." Prompt: "Update the
angle-depth handling in WildcardBindingSuppliers so a less-than
sign in a field initializer comparison does not open a
type-argument scope, allowing the following comma to start the
Path segment and preserve the NON_TYPE verdict for a canonical
single-type import. Keep treating commas inside genuine type
arguments, such as `Triple<String, Path, String>`, as non-segment
separators." The falsified round-3 claim ("Comparisons cannot
appear here at depth 0") is retired in the code comment. FIX: a
depth-zero `=` starts EXPRESSION context for the rest of the
statement; a later `<` opens a scope only when (a) already nested
(`angleDepth > 0` — `Foo<Bar<Baz>>`), (b) in type position (no
depth-zero `=` yet — the declared type's own arguments), or (c)
`opensTypeArgumentScopeInExpression`: the `<` follows a `.`
(explicit-type-argument invocation,
`Collections.<String>emptyList()`) or an identifier that follows
the `new` keyword (generic instance creation,
`new HashMap<String, Integer>()`); every other expression `<` is
a comparison and the following comma splits. Residual (re-receipted
at the 11b fold): an initializer's METHOD-ARGUMENT generics inside
parens were already paren-shielded; the QUALIFIED constructor's
type arguments open through the 11b backward walk (cell 16k — the
11-fold form was a run-verified FALSE DEFINITIVE, now closed); the
surviving ambiguity classes are METHOD REFERENCES
(`Holder<String, Path>::make` — the `::`-preceded argument list
never opens; both readings reject fail-closed, adversarially
probed) and the invalid-Java type-args-on-a-later-declarator shape
(unreachable in compiling code — JLS 8.3, one type per declarator
statement). [SUPERSEDED at §9h: the method-reference claim was
FALSE for the mid-list argument — see §9h F; the §9h fold opens
all four `::`/`new` forms.]

**Coverage map (observed):** D: the bot's exact shape (plus the
identifier-operand arm) — the comma after `1 < 2` starts Path's
segment, the field qualifies NON_TYPE | depthTrackedSegmentStart
expression-context rule | cell 16h + P-k36 (javac exit 0, javap
shows `public static boolean Path`) | green at push (RED at head:
UNPROVABLE). D: the initializer's GENUINE generic keeps its comma
shielded (no precision regression) | `opensTypeArgumentScopeInExpression`
(`new`-preceded identifier) | cell 16i | green at head and after.
D: `Triple<String, Path, String>` middle type-argument still
rejects | the type-position `<` opens as before + the angle guard |
cell 16g2 + P-k34 | green. D: nested type arguments (`Map<String, List<Integer>>`) still
open at angle>0 while the declarator-list comma splits | the
`angleDepth > 0` clause | cell 16j (EMPIRICALLY pinned: deleting
the clause turns the nested generic's mid-list sibling argument —
`new Triple<Foo<Object>, Path, String>(), unused;` — into a FALSE
DEFINITIVE, PROVEN_CANONICAL observed with the clause deleted;
ground truth P-k37: javac errors `cannot find symbol: static
Path`) | UNPROVABLE + the kind reason, green with the clause.
D-fresh-eyes-P24: the QUALIFIED generic constructor —
`new other.Triple<String, Path, String>(), unused` — its
type-argument `<` follows a dotted name the helper must walk back
to `new`, or the mid-list comma mis-splits and the TYPE ARGUMENT
reads as a declarator (a run-verified FALSE DEFINITE at the 11-fold
head) | the qualified-name backward walk in
`opensTypeArgumentScopeInExpression` | cell 16k + the 13-shape
jshell reflection probe (qualified, spaced-dot, simple ctor,
dot-preceded invocation open; every comparison operand class and
the `renew`/`x.renewer` keyword boundaries do not) | UNPROVABLE +
the kind reason, green at the fold. Residual, re-receipted: the
11-fold's "both readings reject" claim was FALSE for the P24
class before 11b — the surviving residual is METHOD REFERENCES
(`Holder<String, Path>::make` — the `::`-preceded argument list
never opens, both readings reject fail-closed per the adversarial
round's probes) and the invalid-Java type-args-on-a-later-
declarator shape (unreachable in compiling code — JLS 8.3, one
type per declarator statement). [SUPERSEDED at §9h (4991316023):
the method-reference claim was FALSE for the mid-list argument —
cell 16l's RED was a FALSE DEFINITE; the §9h fold opens all four
`::`/`new` forms, and the surviving residual is only the
invalid-Java shapes (JLS 8.3, and the bare-diamond `new <>(1)`
JLS 15.9 error form — both unreachable in compiling code,
decline-direction either way).]

## 9h. The bot's pass on the merged head (97e5f3a5) — two findings

**E (4991316015 — the modifier window reads initializer bodies).
VALID, FIXED (RED first: both cell-18e arms failed at head).**
Verbatim: "The window includes earlier declarators and their
initializer bodies. An anonymous-class method can therefore
supply a modifier that does not belong to the field. With
`private @interface Path {}` already declared, this
package-private field list passes the public check:
`static Object warm = new Object() { public void m() {} },
Path;` ... The gate returns `NON_TYPE` instead of `UNKNOWN`.
Limit the modifier window to the declaration modifiers. Check
the inverse case too: a `private` anonymous-class method must
not reject a genuinely `public static` field list." FIX: the
R7-14 window keeps only the DEPTH-0 text
(`outsideBraceBodies` — every brace body dropped); the
declaration's own modifiers sit at depth 0. Probes: P-k38 (the
package-private shape errors `cannot find symbol` ⇒ UNKNOWN),
P-k38b (the inverse compiles, javap shows
`public static java.lang.Object Path` ⇒ NON_TYPE).

**F (4991316023 — method-reference and explicit-constructor type
arguments). VALID, FIXED (RED first: cells 16l/16m failed at
head with PROVEN_CANONICAL over javac-erroring imports — the
9g/11b "method references reject fail-closed" receipt was FALSE
for the MID-LIST argument: its `,` follower passes
isDeclaratorName).** Verbatim: "Java 17 permits parameterized
constructor references and explicit constructor arguments
immediately after `new`. Neither form requires the type name to
follow `new` ... `Triple<String, Path, String>::new` ... The
helper returns `false` for `Triple<`. The comma before `Path`
then starts a clean segment ... Handle both this form and
`new <String, Path, String> Box()` before accepting declarator
commas. Keep `earlier = 1 < 2, Path` working. Also update the
method-reference safe-abstention claim in
`docs/plans/PLAN-320.md`." FIX: `opensTypeArgumentScopeInExpression`
gains (a) the forward `::` lookahead (the matching `>`,
paren-shielded and angle-depth-tracked, followed by `::` — the
scan stops at the statement's `;`/`{` and at a bare `)` so an
unclosed comparison or a paren-drift never misreads), (b)
`isNewKeywordEndingAt` (the `<` directly after the `new` keyword —
JLS 15.9 explicit constructor type arguments), and (c) the
`<`-after-`::` form (`Triple::<String, Path, String>make`). The
lookahead's probes are reproduced in-tree by the cells and the
independent 24-shape review probe. Probes: P-k39 (the
constructor-reference shape errors `cannot find symbol` ⇒
UNKNOWN), P-k40 (the explicit-args shape likewise).

**Coverage map (observed):** E: the anonymous `public` no longer
admits the package-private list | `outsideBraceBodies` on the
R7-14 window | cell 18e arm 1 + P-k38 | UNPROVABLE + the kind
reason, green. E: the anonymous `private` no longer rejects the
genuinely public list | same | cell 18e arm 2 + P-k38b |
PROVEN_CANONICAL, green. F: the parameterized constructor
reference's mid-list argument rejects |
`methodReferenceTypeArgumentsFollow` | cell 16l + P-k39 |
UNPROVABLE + the kind reason, green. F: the explicit constructor
type arguments reject | `isNewKeywordEndingAt` | cell 16m + P-k40
| UNPROVABLE + the kind reason, green. F: the `::`-explicit-args
form opens | the `<`-after-`::` entry check | the 21-shape
reflection probe | true. F: every comparison class stays closed
(digit, identifier, qualified, ternary, unclosed, the
`a < b, v = c > d` pair) | the lookahead's stop conditions | the
21-shape probe + cell 16h re-run | false, green. F: the 9g
method-reference residual claim retired (this row replaces it).
