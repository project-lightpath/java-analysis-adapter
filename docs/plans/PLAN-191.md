# PLAN-191 — Member types of implicit classes keep flat names in classic-arm facts (ic3 residual)

Issue #191 (residual from #165 L4 / #187, documented in
RESOLUTION-187.md "Residuals"). Branch
`issue-191-implicit-member-names`.

## 1. Preflight (verified on this head, 2026-12-08)

### Mechanism (source-derived)

- `SourceMetadataScannerTextLayer07.read` routes a compact source file
  (JEP 512, `javaRelease >= 25`, no package, unenclosed method) to the
  implicit class name derived from the file base. The routed `SourceFile`
  has `typeName == simpleTypeName == implicitName` and
  `typeDeclarationStart == 0`; the implicit class has NO textual type
  declaration.
- `typeDeclarations(file)` (TextLayer08) therefore lists only the file's
  TEXTUAL types: a member type `Helper` of the implicit class appears as
  a depth-0 `TypeInfo` with NO enclosing textual type.
- `computeTypeContaining` (TextLayer16:54) builds the owner chain from
  that list: for an offset inside `Helper` the chain is `[Helper]`, and
  the result is the FLAT name `Helper` — a spelling that is not a real
  top-level type (javac's binary is `Nested$Helper`; the index already
  pins this — `Java25ResolverAccuracyTest` ic3: MEMBER entry with binary
  name `Nested$Helper`).
- Every classic-arm fact owner flows through this ONE choke point
  (`typeContaining`/`computeTypeContaining`, memoized in
  `SourceMetadataScannerFileExtracts`): classic main facts
  (`FrameworkMainMethodScanning:46` → callee `declaringType + "#main"`),
  reflection/proxy site types (ReflectionLayer02/03, TextLayer18,
  SourceMetadataScanner:175), injection/bean/route/repository/quartz
  owners, and the name-resolution candidate sets
  (`declaredTypeNames`, `allDeclaredTypeNames`,
  `directMemberTypeCandidates`, `samePackageTypeCandidates` —
  TextLayer17). A single fix at the choke point requalifies all of them.

### Why the flat name is a defect (the issue's primary bug class)

- Wrong-owner attribution: a classic-arm fact names `Helper` — a type
  that does not exist at that spelling.
- Collision: a real top-level `Helper` in another selected file is
  falsely matched by name. Concrete pre-fix manifestations found in the
  audit (all through the flat spelling):
  1. `samePackageTypeCandidates` (TextLayer17:204) filters
     `!candidate.contains("$")` — the compact file contributes FLAT
     `Helper` to that set, so a simple-name lookup for `Helper` from any
     file in the unnamed package returns both the real top-level
     `Helper` AND the compact member — a cross-file false join.
  2. Classic main facts: `Helper#main` (compact member) and `Helper#main`
     (real top-level) become indistinguishable callees.
  3. `FrameworkMainMethodScanning.chainTypeNames` (line 403) renders the
     shadow-scope chain FLAT for compact files
     (`chain.get(0).name()`), so `inheritedMemberTypeCandidates("Helper",
     …)` resolves the REAL top-level Helper's supertypes — a false
     shadow decline for a classic main inside the compact member.

### Guard already in place (why correlation does not borrow)

`JavacMemberCorrelation.correlatedWithIndex` abstains on
`multi_type_file` BEFORE any member lookup: a compact file with member
types has ≥2 indexed types (implicit TOP_LEVEL + MEMBER entries), so the
javac seam cannot borrow a same-named type's shape. The defect is purely
the classic-arm (textual, index-independent) fact spelling.

### Local classes in implicit-class methods (same weakness family)

A local class `L` directly inside a method of the implicit class has NO
textual enclosing type: today it also renders FLAT (`L`); the javac
binary is `Nested$1L` (`Elements.getBinaryName`, the index's spelling).
`isLocalType` returns false (its depth test needs a textual enclosing
type) and `localTypeOrdinal` returns 1 for the null-enclosing branch.
Closed in the same change (AGENTS: close the remaining cells of the
weakness class).

## 2. Design

### 2.1 `SourceFile.implicitClass` (additive record component)

`SourceMetadataScannerState.SourceFile` gains `boolean implicitClass`,
set `true` ONLY in the compact branch of `TextLayer07.read` (the routed
outcome — exactly the condition every downstream consumer needs; release
gating already applied there). The normal branch passes `false`.
Construction sites: TextLayer07 (2) + `ScannerExtractionCacheTest` (3).
No accessor collisions; the record is not serialized.

### 2.2 `computeTypeContaining`: the implicit class is the chain root

For an implicit-class file, the chain renders as
`implicitName('$'(localOrdinal)? memberName)*` — the implicit class
behaves exactly like a normal file's top-level type:

- member type: `Nested$Helper`
- nested-in-nested: `Nested$Helper$Inner`
- local class inside a member type: `Nested$Helper$1L` (existing
  enclosing-aware machinery, unchanged)
- offset inside no textual type: `file.typeName()` (the implicit name —
  today's behavior, already correct)

Non-implicit files keep the existing rendering byte-for-byte.

### 2.3 `isLocalType` / `localTypeOrdinal`: null-enclosing locals in implicit files

- `isLocalType`: a type with NO textual enclosing type in an
  implicit-class file is LOCAL iff `braceDepthAt(file, type.start()) > 0`
  (depth 0 = member of the implicit class; depth > 0 = inside a
  method/initializer body of it).
- `localTypeOrdinal` (null-enclosing branch): count same-named
  null-enclosing local types declared earlier in the file + 1 — the
  javac `$1L, $2L` discipline within the implicit class scope.

### 2.4 `FrameworkMainMethodScanning.chainTypeNames` joins the choke point

The shadow-scope chain names are derived through
`scanner.typeContaining(file, chain.get(i).start())` instead of the flat
`chain.get(0).name()` fold, so `inheritedMemberTypeCandidates` receives
`Nested$Helper` (resolves nothing cross-file) instead of the flat
`Helper` (resolves the real top-level Helper's supertypes). Closes
manifestation 3.

### 2.5 What does NOT change

- The javac index (no baseline re-record; ic3 already pins the MEMBER
  binary name — the textual fix JOINS to it, the issue's framing).
- `singleTypeFile` correlation guard, launch-protocol arm, #186
  String-shadow space (chain membership, not spelling, drives those
  gates), `typeHeader`'s name-resolved lookup (resolves `Nested$Helper`
  to Helper's own header — strictly more precise than today's flat
  match), anonymous-class `"unknown"`, pre-25 routing (flag false).
- `FrameworkMainMethodScanning.isCompactUnit` keeps its own derivation
  (documented equivalent of the routing conditions; not on the
  `typeContaining` path).

## 3. Test matrix (pyramid: business-level fact assertions)

Default lane (`FrameworkEntrypointFactsTest`, release 25, textual arm —
runs under any lane JVM):

| Cell | Fixture shape | Assertion (RED pre-fix) |
|---|---|---|
| j29 | `Nested.java`: member `class Helper { public static void main(String[] a) {} }` + unenclosed `void main()` | exactly 1 classic fact callee `Nested$Helper#main`; ZERO facts with flat `Helper#main` |
| j29b | nested-in-nested `Helper.Inner` classic main | callee `Nested$Helper$Inner#main` |
| j29c | member type NAMED like the implicit class (`class Nested {}` in `Nested.java`, javac-invalid duplicate) | no crash; callee `Nested$Nested#main` (chain must not collapse) |
| j29d | j29 + sibling real top-level `Helper.java` with its own classic main | BOTH facts present, distinct callees `Nested$Helper#main` / `Helper#main`, each exactly once |
| j29e | annotated member main (`@Deprecated`) | callee `Nested$Helper#main` (declarationStart/annotation-block interplay) |
| j29f | local class in the implicit main: `void main() { class L { public static void main(String[] a) {} } }` | callee `Nested$1L#main` (the javac binary discipline) |
| j29g | second fact family through the choke point: reflection `Class.forName` inside `Helper.go()` | reflection fact's caller/site carries `Nested$Helper#go`, never flat `Helper` |
| j29h | j29 shape where the REAL top-level `Helper` extends a type declaring a member `String` | the compact member's classic main is NOT shadow-declined by the sibling's supertype (manifestation 3; pre-fix false decline) |

java25 lane (`Java25EndToEndTest`, new fixture `compact-member-classic`,
pinned Temurin 25.0.5.1+2): `Nested.java` (member Helper classic main +
implicit no-arg main) + sibling `Helper.java` classic main. Asserts the
compiled binary `Nested$Helper.class` exists (the wrong-owner risk is
real) and the analyze output carries `Nested$Helper#main` as
`jvm-main-entrypoint` distinct from `Helper#main`. No observation-record
change (index side untouched).

No new count gates anywhere (owner policy 2026-12-08).

## 4. TDD

- PLAN_191: this document.
- RED_191_01: all cells above, failing against this head (j29/d/f/h fail
  on spelling or presence; j29b/c/e/g fail on spelling).
- GREEN_191_01: §2.1–2.4, minimal.
- REFACTOR_191_01 if the fold admits one (behavior-identical only).
- EVIDENCE_191_01: `make adapter-test` (zero failures), `make java-lint`
  (JDK_BOOTSTRAP at Temurin 17.0.21.1), `make adapter-coverage` (85%
  floor; new branches covered by the cells), `make java25-e2e`
  (JDK25_BOOTSTRAP at Temurin 25.0.5.1+2), `make validator-test`.
- Adversarial plan review (session-dispatched, Engram-grounded) before
  RED; implementation review loop after GREEN until no new addressable
  findings; CodeRabbit on the PR with commit-anchored receipts.

## 5. Residuals (to document in RESOLUTION-191)

- Local classes directly in implicit-class methods stay outside
  `localTypeCandidatesForOwner` (its filter requires a textual enclosing
  type) — they resolve through the general arms only; their fact owners
  are now correctly spelled `Nested$1L`, and index correlation declines
  on `multi_type_file` either way. Not the flat-name defect; recorded.
- Multi-level textual chains under a member of an implicit class keep
  the existing single-file textual limits (same as normal files).

## 6. Control objectives

Classic-arm fact identity is the reachability evidence FedRAMP
(CM-2/CM-4 lineage), SOC2 (CC-8) and OWASP ASVS V14.2 consumers rely
on: a fact naming a nonexistent flat type is a wrong-owner attribution
that can silently wire an uninspected type into an entrypoint chain.
The fix makes the textual arm emit the same binary identity javac
compiles (`Nested$Helper`), verified against the pinned 25 record's
ic3 cell. No runtime attack surface; production change is
name-derivation only.
