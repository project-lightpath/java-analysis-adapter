# PLAN-316 — T-1: the wildcard adjudication skeleton and the abstention marker

Status: the T-1 tier plan (owner directive 2026-12-17; the permanent
receipts land with T-9). Issue #316 is the first tier of the
from-scratch #264 decomposition (`docs/plans/SPLIT-264-v2.md`, on the
PR-286 branch — specification only). PR #286's tree (head 477aa3f1) is
SPECIFICATION: its seam shape is read, its code is not reused.

## 0. Spec basis

- JLS 6.4.1: single-type import is the strongest import rung — it binds
  the simple name at the site over any on-demand form; a
  type-import-on-demand never shadows anything.
- JLS 6.3 scoping (in-file member namesakes, scope-aware).
- The adapter law (AGENTS): a false DEFINITE is the primary bug class;
  abstention is the safe direction; incomplete abstentions are VISIBLE
  (fact-level evidence, never scan-global diagnostics).
- The atomicity principle (SPLIT-264-v2): a not-yet-implemented rung
  ABSTAINS — the wildcard stays untrusted, the marker rides the fact,
  nothing definite is fabricated. Over-decline is safe.
- The CR-…148 rule (PLAN-264-coderabbit GROUP B / round-8 fold 2): an
  entry-gate UNKNOWN is COLLECTED and POISONS every definite exit —
  never a definite verdict over a possibly-error-typed site.
- P-receipts (round-3/4 javac probes, run 2026-12-17):
  (1) a single-type import SHADOWS a static-import-on-demand supplier —
  `import jakarta.ws.rs.Path; import static other.Holder.*;` with
  Holder declaring a member `@interface Path` compiles clean and binds
  `jakarta.ws.rs.Path` (JLS 6.4.1: a single-type-import declaration
  shadows on-demand declarations of both flavors). The single-type
  arm's PROVEN exit is sound WITHOUT an interim degrade for the
  on-demand form; the static-on-demand supplier competes only on
  wildcard-bound sites, which fall through to the T-1 abstention
  guard (UNPROVABLE, the safe direction) until T-5/T-6 land.
  (2) a name-matching single-STATIC-TYPE import beside a single-type
  import is a COMPILE ERROR ("a type with the same simple name is
  already defined by the single-type-import") — the site is
  error-typed, so the §2 gate's UNKNOWN collection over the arm's
  definite exits is CORRECT and DURABLE (even T-5's TYPE resolution
  keeps the error-typed site abstaining, the P10/CR-…148 discipline);
  the §0 no-degrade rationale covers the ON-DEMAND form only.
  (3) a single-static-FIELD import beside a single-type import
  compiles and binds the type import (a field never shadows a type) —
  T-1 over-declines this shape (kind unresolved) and T-5's FIELD
  refinement removes the degrade: the stated interim cost.

## 1. What exists on main (preflight receipts)

- `AnnotationSurfaceWildcard` (the #263/#268 trust-and-mark fold): the
  file-scoped probe `canonicalAmbiguity` + `trustedArguments` (the
  route value arms AND the profile lane) +
  `trustedSources`/`ambiguityEvidence` (condition/profile lanes).
- `JavacAbstentionEvidence.routeAttributes()` already renders the
  fact-level `javacRouteAbstention` family, including
  `javacRouteAbstentionDiagnostics` (from `indexDiagnostics`) — the
  slot EXISTS; the route lane never feeds it today.
- Route-lane trust call sites: `FrameworkRouteScanning` (the QUARKUS
  method-@Path arm), `FrameworkRouteValues.classValues` (QUARKUS class
  @Path), `FrameworkRouteValues.mediaValues` (QUARKUS class/method
  media). Condition/profile callers (`FrameworkConditionProfileValues`)
  use the legacy probe and MUST stay byte-identical (the #283 rebase
  fold ruling: ladder migration for those lanes is a follow-up charter;
  their generated matrices pin the legacy probe).
- `importedTypes` parses single-type imports only — the SPACED static
  form (`import static X;`) is invisible to it (probed by run, the
  implementation-review round-1 receipt: the extractor regex requires
  the `;` right after the dotted name), but the KEYWORD-DOT form
  (`import static.Path;`) is captured as a `static.`-prefixed
  pseudo-FQN — the ladder's import view FILTERS those (`static` is a
  keyword, never a package; the static scan is the only
  static-import sensor). The legacy probe keeps its own
  byte-identical view; its pseudo-FQN over-approximation declines
  trust (the safe direction) and is REGISTERED on the parent #264
  residual register.
- Helpers the ladder reuses (all on main):
  `SourceMetadataScanner.annotationOccurrences`,
  `onDemandImportPackages`, `importedTypes`,
  `memberTypeShadowsImportFor`/`...ForHeader`,
  `RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake`,
  `SourceMetadataScannerFileExtracts.literalMaskedSource`.

## 2. The T-1 skeleton (fresh class `WildcardBindingResolution`)

Package-private, `com.projectlightpath.analysis.java`. One seam:

```java
enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }
record Site(SourceMetadataScanner scanner, SourceFile file, String owner,
            String rawBlock, boolean headerScoped) {}
record Adjudication(Verdict verdict, List<String> reasons) {}
static Adjudication adjudicate(Site site, String simpleName, Set<String> canonicalFqns)
```

The TRICHOTOMY is the adjudication answer set for a wildcard-bound
site (PROVEN_CANONICAL / SHADOWED / UNPROVABLE); `NOT_WILDCARD_BOUND`
is the entry gate's fourth state — the site is provably not bound by
the wildcard (no simple occurrence, or no canonical on-demand import)
and the ladder declines without a marker (the #288 seam shape: the
plain decline is expressed, never null). `Adjudication` carries the
per-adjudication REASON SNAPSHOT (see the slot contract below).

Ladder (each step returns on a definite answer; the trichotomy only):
the entry gate runs its checks in a fixed order — the UNKNOWN
collection runs BEFORE the single-type arm's definite exits, and the
in-file namesake rung runs BEFORE the arm's PROVEN exit (JLS 6.4.1:
same-CU types and inherited member types rank ABOVE the single-type
import — the arm must never mint PROVEN trust over a namesake site;
the CR-…148 rule: a definite verdict must never escape over an
uncollected UNKNOWN):

1. **Entry gate**:
   - no simple-spelling occurrence in the raw block ⇒ NOT_WILDCARD_BOUND
     (plain decline, no marker);
   - no canonical-package on-demand import ⇒ NOT_WILDCARD_BOUND;
   - **single-static-import scan** (masked source, whitespace-tolerant,
     identifier-class segments; the well-formed branch matches only
     imports whose LAST segment equals the simpleName — `import
     static P.*;` never matches a type name and is out of T-1
     scope, T-5's consult): every match is an entry-gate UNKNOWN at
     T-1 (the kind gate is T-5's consult — interim-abstention rule):
     COLLECTED with reason `static_import_kind_unresolved:<prefix>`,
     one reason per matching import; a ONE-SEGMENT name (`import
     static Path;` — the R18-5 malformed shape, non-compilable,
     durably unknown: no rung can ever resolve it) is collected with
     reason `malformed_static_import:<name>`; the KEYWORD-DOT form
     (`import static.other.X;` — `static` is a keyword, never a
     package, so the statement is a compile error) is collected as
     malformed in a DISJOINT branch firing BEFORE the final-name
     check, whatever name it carries (CodeRabbit round 2 on PR
     #329). The scan never throws (no `substring(0,-1)` — the
     malformed shape carries no prefix by construction). Collection
     NEVER exits the gate — the rungs continue for the abstention's
     precision;
   - **in-file namesake rung** (already implemented on main; carried
     into the gate so nothing regresses, and hoisted above the
     single-type arm per JLS 6.4.1): same-CU top-level namesake or
     scope-aware member namesake (`headerScoped` ⇒ header form,
     JDK-4901280):
     - namesake present AND a single-type import of the name also
       present: for a TOP-LEVEL namesake the import line itself is a
       compile error (JLS 7.5.1 conflict) ⇒ UNPROVABLE with reason
       `single_type_import_namesake_conflict:<name>`; for a MEMBER
       namesake the member legally shadows the import (JLS 6.4.1) ⇒
       SHADOWED (definite: the binding is the member, not canonical);
     - namesake present, no single-type import ⇒ SHADOWED (definite:
       the namesake wins over the on-demand import);
   - **single-type-import arm** (runs only on a namesake-free site):
     the LADDER'S OWN whitespace-tolerant type-import scan of the
     masked source (CodeRabbit round 2 on PR #329: the shared legacy
     extractor cannot span spaces around dots, so a spaced distinct
     duplicate beside a canonical import escaped the abstention —
     the ladder's view is now independent of it; the legacy
     condition/profile probe keeps its own view byte-identical).
     IDENTICAL re-imports collapse (legal Java, JLS 7.5.1); the
     SPACED static form never matches the scan; the KEYWORD-DOT form
     yields a `static.`-prefixed pseudo-FQN that is excluded (the
     static scan classifies the shape); a ONE-SEGMENT name (an
     illegal type import) is excluded and falls to the abstention
     guard — exactly one import, canonical FQN ⇒ PROVEN_CANONICAL;
     exactly one, non-canonical ⇒ SHADOWED (JLS 6.4.1: the
     single-type import binds the site; the canonical binding is
     disproven); MORE THAN ONE distinct import of the name (illegal
     duplicate — including the all-canonical jakarta+javax pair the
     route rows' parity sets make reachable) ⇒ UNPROVABLE with
     reason `duplicate_single_type_import:<name>` (never a definite
     verdict over an error-typed site).
2. **Stubbed rungs 3–8** (T-2..T-6): NOT materialized as dead code —
   the class javadoc lists them and names the owning tier; the code
   falls through to the T-1 abstention guard.
3. **The abstention guard**: fall-through ⇒ UNPROVABLE (the PROVEN
   no-competitor baseline is T-6's rung 8; at T-1 every
   wildcard-bound shape with no single-type import abstains).

**Poison wrapper**: the entry gate's UNKNOWN is COLLECTED (flag +
reasons) and degrades every definite exit — the single-type arm's
PROVEN_CANONICAL/SHADOWED AND the in-file namesake rung's SHADOWED
alike (implementation-review round 1, MAJOR 1: a single hoisted check
at the ladder's definite exit; the duplicate reason is collected
BEFORE the namesake rung so a namesake site never hides it) — never a
definite verdict over a possibly-error-typed site. The collected
reasons (all of them, in collection order — duplicate and poison
reasons co-exist in one list; cell 3d pins the mix).
NOT_WILDCARD_BOUND declines stay unpainted — by construction, the
collection runs after the gate's two decline checks, so no collected
UNKNOWN can coexist with a NOT_WILDCARD_BOUND exit. The poison is collected ONCE at the entry gate,
never re-derived per rung (T-1 pitfall).

**The slot contract (the scanner-state slot)**: a package-private
mutable field on `SourceMetadataScanner`,
`List<String> wildcardEntryGateAbstentionReasons = List.of()`,
RESET at every `adjudicate` entry, APPENDED to only by the entry
gate's UNKNOWN consults (T-2+ rungs will append theirs), and
SNAPSHOTTED into the returned `Adjudication` at adjudicate return —
callers consume the snapshot and NEVER read the field directly. The
snapshot is what makes the media lane's interleaved class/method arms
safe (both arms' marker evidence is built after both adjudications —
a live field would be clobbered; the snapshot cannot be). The reasons
ride the marker evidence's `indexDiagnostics` ⇒
`JavacAbstentionEvidence.routeAttributes()` renders
`javacRouteAbstentionDiagnostics` with the exact reasons. EMPTY
reasons ⇒ the attribute stays absent (a shape abstention is not a
gap).

## 3. Reason vocabulary (the fact-level channel)

`kind:detail` like T-2's `unreadable_binary_lookup:<path>`:
- `malformed_static_import:<imported-name>` — the R18-5 durable-UNKNOWN,
  collected for ANY one-segment static import (the grammar error types
  the whole compilation unit, whatever the imported name — the
  implementation-review round-2 javac probe) and for the keyword-dot
  shape (`import static.Path;`);
- `malformed_single_type_import:<name>` — the one-segment TYPE import
  (`import Path;` — the grammar requires a qualified name), collected
  NAME-INDEPENDENTLY before the definite exits (CodeRabbit round 4 on
  PR #329);
- `static_import_kind_unresolved:<prefix>` — the T-5 interim abstention;
- `duplicate_single_type_import:<SimpleName>` — the illegal distinct
  duplicate (identical re-imports collapse via `distinct()` and are
  legal — do not "fix" this);
- `single_type_import_namesake_conflict:<SimpleName>` — the top-level
  namesake × single-type-import compile error.
All collected reasons co-exist in one snapshot list, in collection
order; EMPTY reasons ⇒ `javacRouteAbstentionDiagnostics` stays absent
(a shape abstention is not a gap). The attribute key is SHARED with
the #209 mirror evidence (`route_values_mirror_unattributed`); the
vocabularies stay disjoint because the mirror-first bypass means the
two producers never fire on the same evidence object — pin that
invariant in the javadoc (§6).

## 4. Route-lane wiring (the ladder channel)

`AnnotationSurfaceWildcard` gains the LADDER channel beside the LEGACY
channel (the #288 two-channel shape):
- `ladderTrustedArguments(row, scanner, file, owner, rawBlock)` /
  `ladderAmbiguityEvidence(row, scanner, file, owner, rawBlock,
  memberIdentity)`: PROVEN_CANONICAL ⇒ trust the wildcard-bound simple
  occurrences (arguments), NO marker; SHADOWED and
  NOT_WILDCARD_BOUND ⇒ keep the canonical fallback, NO marker;
  UNPROVABLE ⇒ keep the fallback, fire the per-kind marker
  (`route_values_wildcard_ambiguous`), carry the collected reasons.
  The verdict→behavior mapping and the marker code reuse the existing
  pieces. Adjudicate is DETERMINISTIC in the site inputs (the slot
  resets per entry), so the two variants each calling `adjudicate` is
  safe; the load-bearing invariant is NEVER a live-field read — only
  the returned `Adjudication` snapshot is consumed (round-3 finding 3).
- LEGACY channel untouched — ALL FIVE legacy call sites keep their
  bodies byte-identical, enumerated by run (round-3 receipt:
  `FrameworkConditionProfileValues` `trustedSources` at :122
  (condition lane), `trustedArguments` at :175 (profile lane),
  `ambiguityEvidence` at :215 and :255, `trustedSources` at :277
  (profile lane); converting `trustedArguments` in place would shift
  the profile matrix axis-9 cells, the exact invariant this section
  swears to keep). The legacy methods (`trustedArguments`,
  `trustedSources`, `ambiguityEvidence`) keep their current
  signatures and bodies; the ladder variants are NEW methods.
- Route call sites switch to the ladder variants:
  `FrameworkRouteScanning` (method @Path), `FrameworkRouteValues`
  (classValues QUARKUS class @Path; mediaValues QUARKUS class/method
  media arms). The mirror-first discipline is unchanged: an
  authoritative mirror answer bypasses the fold entirely (no marker);
  at every arm the `firstPresent(routeAbstention(...), wildcard)`
  ordering stays (the mirror evidence carries `List.of()` diagnostics,
  so the shared `javacRouteAbstentionDiagnostics` key receives wildcard
  reasons only while mirror-first holds — pin BOTH facts in the §6
  javadoc).
- LEAK-UNDER-WILDCARD FLIP CLASS (round-3 finding 1, the full sweep of
  round-2's finding 3): the leak shape is live in ALL FOUR arms, not
  just classValues — a value-nested simple occurrence under
  `import jakarta.ws.rs.*;` passes the raw name scan and main's probe
  today (the R4-1 receipt; the row-10 leak cells pin it under EXPLICIT
  imports). At T-1 every one of them flips to declined + marker:
  the classValues arm (cell 6a), the method @Path arm (6b), and both
  media arms (6c/6d below pin the flips).
- CLASS-ARM LIVENESS RECEIPT (round-2 corrected): the classValues arm
  is inert for a DIRECT wildcard-bound class `@Path` (the class GATE
  declines it first — `GeneratedRouteClassSurfaceMatrixTest` axis 9,
  the CR-m6 note) but LIVE in the wildcard-leak shape: a QUALIFIED
  canonical class `@jakarta.ws.rs.Path("/api")` + wildcard import +
  a value-nested simple `@Path("/leak")` in the class-header block
  passes the gate and reaches the fold, which today extracts `/leak`.
  At T-1 this flips to declined + marker — pinned by the wildcard-leak
  cell below.

## 5. Acceptance cells (RED first, then minimal GREEN)

New test class `WildcardBindingSkeletonTest` (route-observable, the
`quarkusRoutes` harness; fixtures follow the #288 R18-5 shape):

1. **The abstention guard (durable-UNKNOWN)** — `import static Path;`
   (malformed) + `import jakarta.ws.rs.*;` + qualified class
   `@jakarta.ws.rs.Path("/api")` + simple method `@Path("/items")`:
   route carries `/api` ONLY (values untrusted), marker
   `route_values_wildcard_ambiguous` present,
   `javacRouteAbstentionDiagnostics` contains
   `malformed_static_import:Path`. Never a throw.
2. **The single-type-import pair** — each fixture carries the
   wildcard import BESIDE the single-type import, so the arm is
   discriminating (a missing or mis-ordered arm falls through to the
   T-1 abstention guard: marker + declined value): (a) `import
   jakarta.ws.rs.Path; import jakarta.ws.rs.*;` ⇒ the simple method
   value is trusted, NO marker, NO diagnostics; (b) `import
   other.Path; import jakarta.ws.rs.*;` (non-canonical) ⇒ declined,
   NO marker.
2b. **(renumbered — see cell 7)**
3. **The poison wiring** — `import other.Path; import static Path;
   import jakarta.ws.rs.*;` + the simple method occurrence: the
   definite SHADOWED is degraded ⇒ declined WITH the marker +
   `malformed_static_import:Path` reason; the control without the
   malformed import has NO marker (the flip is observable).
   3b. **The PROVEN-poisoned exit** (round-4 finding 1, P-receipt 2):
   `import jakarta.ws.rs.Path; import static other.Holder.Path;
   import jakarta.ws.rs.*;` (canonical single-type + a name-matching
   single-static import — a compile error at the import line) ⇒
   declined WITH the marker +
   `static_import_kind_unresolved:other.Holder` reason (main EXTRACTS
   `/api/items` today via the canonical channel — a value flip, the
   deliberate over-decline blast radius; the shape stays abstaining
   after T-5 too, the error-typed site).
   GREEN-run amendment (the canonicalSimple receipt): the VALUE keeps
   the canonical policy's `canonicalSimple` admission — upstream of
   the fold (`canonicalImport` is anyMatch, TextLayer12:55; the #288
   specification's shape: its `canonicalOccurrencesResolved` also
   returns the strict set on canonicalSimple without consulting the
   ladder). The cells pin `/api/items` + marker + reason: the
   visibility-only contract keeps the marked fact's textual value,
   and the poison discriminates on the MARKER + reason (a ladder
   without the poison wrapper mints no marker). Applies to cells
   3b, 3d, 7, and 8-top-level.
   3c. **The mirror-first precedence** (round-4 finding 3): a
   value-bearing canonical stub present (the mirror answers
   authoritatively) + a well-formed static field import naming the
   simple name + wildcard ⇒ NO marker, NO wildcard reason (the
   mirror-first bypass, a GREEN regression pin). The
   mirror-UNATTRIBUTABLE combination (a unique covering mirror that
   cannot answer beside an entry-gate UNKNOWN) keeps the mirror
   evidence winning firstPresent, dropping the wildcard reason —
   REGISTERED on the parent #264 residual register (single evidence
   slot per fact-arm, mirror-first; the vocabularies stay disjoint
   per §6), not pinned at T-1: the unrenderable-mirror trigger is
   the JVM-sensitive quoted-value machinery outside this tier's
   harness (round-1 implementation review, MINOR 3).
   3d. **Reason co-existence** — `import jakarta.ws.rs.Path; import
   javax.ws.rs.Path; import static Path; import jakarta.ws.rs.*;` +
   the simple occurrence ⇒ diagnostics carries BOTH
   `malformed_static_import:Path` and
   `duplicate_single_type_import:Path`, in collection order (the
   static scan precedes the arm).
4. **Callee-scoped evidence** — the malformed-import Usage file beside
   a clean second file (qualified spellings only): the marker + reason
   ride ONLY the affected callee's fact; the clean callee has neither.
5. **Boundary family for the static-import scan** (AGENTS: probe by
   run, never by inspection): the EXACT-BOUNDARY two-segment shape
   `import static other.Path;` ⇒ `static_import_kind_unresolved:other`
   (the minimum well-formed prefix — the boundary against
   `malformed_static_import`); whitespace (`import static other .
   Holder . Path ;` ⇒ the SAME reason
   `static_import_kind_unresolved:other.Holder`, the prefix captured
   whitespace-stripped); comment-masked (`// import static
   other.Holder.Path;` ⇒ NO entry-gate reason — plain-wildcard
   abstention, empty diagnostics); well-formed three-segment
   (`import static other.Holder.Path;` ⇒
   `static_import_kind_unresolved:other.Holder`); MULTIPLE matching
   imports (one reason each, both in the list); non-matching name
   (`import static other.Holder.Get;` ⇒ no reason of ours); a
   `import staticx.y.Path;` non-statement ⇒ no reason (and
   `importedTypes` DOES match `staticx.y.Path` as a single-type
   import, so this site exits SHADOWED via the arm — declined, no
   marker — unlike the sibling sub-cells' plain abstention).
   Round-1 implementation-review additions: the KEYWORD-DOT shape
   (`import static.Path;`) collects the malformed reason (the widened
   scan; the ladder's filtered import view refuses the pseudo-FQN);
   MULTIPLE matching imports (one reason each); the namesake × poison
   cells (member and top-level namesakes beside the malformed static
   import abstain with the reason; the member namesake beside the
   duplicate pair collects the duplicate reason — the value declines
   there because the member namesake vetoes the canonical policy too,
   the axis-5 mechanism). Round-2 addition: a one-segment static
   import of a DIFFERENT name (`import static Get;` beside the
   canonical pair) still poisons — the reason detail carries the
   imported name, the value keeps its canonicalSimple admission.
   CodeRabbit round 2 on PR #329 additions: the SPACED distinct
   duplicate (`import other . Path;` beside the canonical import —
   invisible to the legacy extractor, seen by the ladder's own
   whitespace-tolerant scan) abstains with the duplicate reason; the
   KEYWORD-DOT shape of a different final name
   (`import static.other.Holder.Get;`) poisons via the disjoint
   malformed branch; the matrix top-level-namesake control gains the
   marker-absent pin; the single-type pair cells gain the seam-level
   verdict assertions. CodeRabbit round 3 on PR #329: the IGNORED
   SELF-IMPORT (JLS 7.5.1 — a single-type import naming the
   compilation unit's own top-level type is redundant, not erroneous)
   leaves the arm's view and the namesake rung answers SHADOWED
   unmarked, pinned by its own cell (main's observable); the
   CROSS-FILE INHERITED MEMBER SHADOW over a single-type import is
   the registered parent-#264 residual (FLPATH-5124, ADMIT direction
   — probed byte-identical on main and this tree: both trust the
   canonicalSimple admission unmarked; the inherited-member walk is
   the clause tier's rung, never re-fixed here).
6. **The leak-under-wildcard family** (round-3 finding 1 — the full
   sweep of the round-2 classValues finding across every arm; each
   fixture: `import jakarta.ws.rs.*;` + qualified canonical
   `@jakarta.ws.rs.Path("/api")` + a value-nested simple occurrence,
   with the wrapper annotation — same-package `WrapPath` /
   `Wrap<Name>` carrying a canonical-typed member, its own file so its
   explicit import never perturbs Usage's adjudication — exactly as
   the row-10 leak cells shape it, but under the wildcard):
   - 6a classValues: `@WrapPath(@Path("/leak"))` in the class-header
     block ⇒ today `/api,/leak`; at T-1 `/api` only + marker
     (RED-by-run);
   - 6b the method @Path arm: `@WrapPath(@Path("/leak"))` on the
     method block ⇒ same flip;
   - 6c/6d both media arms: `@WrapProduces(@Produces("text/csv"))` at
     the class header and on the method ⇒ the media value flips
     `text/csv` → empty + marker (RED-by-run).
7. **The duplicate-import abstention** — `import
   jakarta.ws.rs.Path; import javax.ws.rs.Path; import
   jakarta.ws.rs.*;` + the simple method occurrence (the all-canonical
   parity pair, an illegal JLS 7.5.1 duplicate) ⇒ declined WITH the
   marker + `duplicate_single_type_import:Path` reason; the mixed
   canonical/non-canonical pair likewise (RED-by-run: main EXTRACTS
   the value via the canonical channel — `canonicalImport` is anyMatch
   at TextLayer12:55 — so RED fires on the VALUE assertion, not the
   marker).
8. **The import × namesake pairwise cell** (AGENTS interaction law;
   the false-PROVEN guard for round-2 finding 1):
   - MEMBER half (GREEN regression pin — main's probe already
     declines via the importedTypes check): `import
     jakarta.ws.rs.Path; import jakarta.ws.rs.*;` + a MEMBER
     `@interface Path` namesake in the occurrence owner + the simple
     method occurrence ⇒ declined, NO marker, NO fabricated value —
     the arm must not mint PROVEN over a namesake site;
   - TOP-LEVEL half (RED-by-run): a same-CU top-level `@interface
     Path` + a single-type import of the name + `import
     jakarta.ws.rs.*;` (the on-demand import keeps the gate past its
     decline checks so the conflict reason fires) ⇒ UNPROVABLE with
     the `single_type_import_namesake_conflict:Path` reason (the
     import line is a compile error).

Sanctioned edits to EXISTING cells (the §4 sanction — the atomicity
principle makes T-1 a decline-to-fire interim on the route lane; T-6's
PROVEN baseline restores the trust, T-8 owns k53/e2e which are NOT
touched here):
- `GeneratedRouteMethodValueSurfaceMatrixTest.wildcard-ambiguity-visibility`:
  paths flip `/api/items` → `/api` (marker assertion unchanged);
- `GeneratedRouteMediaSurfaceMatrixTest.wildcard-ambiguity-visibility`
  (each row × block arm): values flip `text/csv` → empty (marker
  assertion unchanged);
- both cells' comments rewritten to state the T-1 interim (the seam
  abstains until the PROVEN baseline; the marker stays).
The mirrored control, the explicit-noncanonical controls, and the
namesake controls keep passing unchanged (SHADOWED and the in-file rung
preserve their observables; the mirror answer bypasses the fold).
RED-receipt note (round-3 corrected): cell 2(a)/2(b) — the
single-type pair — and cell 8's MEMBER half are GREEN on main (they
pin the legacy probe's existing observables — regression pins against
a wrong ladder, not against main); every other new/edited cell is red
by run. THREE non-compilable SHAPES exist BY CONSTRUCTION (the
malformed static import, the distinct duplicate pair, the
top-level-namesake×import conflict), appearing across SEVEN fixtures
(cells 1, 3, 3b, 3c, 3d, 7, 8-top-level) — the RED run receipts the
harness scanning textually past each compile error.

## 6. Prose that rides the squash

- `AnnotationSurfaceWildcard` javadoc: the two channels (ladder = the
  route arms, #316; legacy = the condition/profile lanes, byte-identical
  by the #283 ruling).
- `WildcardBindingResolution` javadoc: the ladder with the stubbed
  rungs named per owning tier (T-2..T-6), the poison discipline, the
  reason vocabulary.
- `JavacAbstentionEvidence` javadoc: the route family gains the
  abstention-reason contract (`javacRouteAbstentionDiagnostics`) —
  pin BOTH load-bearing facts (round-3 finding 9): the mirror
  evidence always carries `List.of()` diagnostics, and the
  mirror-first `firstPresent(routeAbstention(...), wildcard)`
  ordering at every arm keeps the two vocabularies (javac/index error
  codes vs entry-gate abstention reasons) from ever meeting on one
  evidence object.
- `EntrySurfaceCoverageLedger` entry 9 (`canonical-family-residuals`):
  the route-value-arm prose is STALE after T-1 (it claims the arms
  TRUST wildcard-bound spellings) — rewritten to the T-1 interim.
- The trust-fold comments at the three route call sites.

## 7. Gates (helios08, ~/p264t1, sequential)

`mvn clean test` on helios08 (the owner-specified invocation of the
adapter-test lane: pinned JDK 17,
`JAVA_HOME=/root/.cache/project-lightpath/jdk-17.0.21.1+2`,
`ADAPTER_TEST_PARALLELISM=8`, zero failures) → `make java-lint`
(refresh ONLY the entries my change shifts, with rationale) → `make
adapter-coverage` (JDK25_BOOTSTRAP; 85% floor; my own cells must cover
my own surfaces — grep for later-tier-only exercisers before publish).

TDD discipline: RED_316 (new cells + the sanctioned matrix-cell edits,
red by run; cells 2(a)/2(b) and cell 8's MEMBER half recorded as green
regression pins) → GREEN_316 (minimal: the skeleton + slot + wiring) →
REFACTOR under green. The PR squashes to ONE commit off main.

## 8. Risks / confidence

- The matrix-cell flips are the deliberate T-1 blast radius (stated in
  the commit message; the atomicity principle). T-6 restores trust; the
  T-8 flips (k53, e2e rename) are NOT touched. The SAME blast-radius
  class covers the value flips main extracts through the canonical
  channel that T-1 declines on error-typed sites: cell 3b (the
  name-matching single-static × single-type compile error) and cell 7
  (the distinct duplicate pair) — deliberate over-decline on
  non-compilable input, the safe direction. GREEN-run amendment: the
  value declines proved UNREACHABLE for the canonicalSimple-admitted
  shapes (the canonical policy extracts upstream of the fold, the #288
  specification's own shape) — those cells pin the MARKER + reason
  instead; the value-decline blast radius is the leak-under-wildcard
  family (6a-6d) and the two sanctioned matrix cells, both verified
  red-by-run.
- The non-compilable shapes (THREE by construction, across SEVEN
  fixtures: the malformed `import static Path;`, the distinct
  duplicate pair, and the top-level-namesake×import conflict): the
  harness must scan textually past the compile error (the #288 R18-5
  fixture and main's axis-9 class cell are the precedents; verified
  by the RED run).
- PMD may force helper placement; keep behavior identical and document.
- Confidence: 94% after the implementation-review round-2 fold (1
  MAJOR + 1 MINOR + 3 INFO addressed: the one-segment static import
  of a DIFFERENT name now poisons — the grammar error types the whole
  CU, the reason detail carries the imported name, pinned by its own
  cell; the unicode-escape-dot invisibility registered on the parent
  beside the NBSP entry (the exposed exit named: the arm's PROVEN);
  the unreachable `static`-equals filter arm dropped; the ledger
  parenthetical completed with the namesake-conflict reason). The
  round-2 sweep verified clean: the verdict lattice path-by-path,
  27 regex shapes by run, the pins-nothing audit, the slot's zero
  live-field readers, the legacy byte-identity, and the §2/§3/§5
  cross-check. Residuals registered on parent #264: the
  mirror-unattributable reason loss, the NBSP/unicode-escape
  invisibility family, the legacy probe's pseudo-FQN
  over-approximation. Remaining risk: the helios08 gates
  (adapter-coverage floor, lint baseline).

## 9. The CodeRabbit round-3 resolution rows (the coderabbit-review-loop
coverage map — both fields triaged per finding)

**Finding 1 (Major, functional): "Abstain when an inherited member type
can shadow the import."** Issue field: an inherited member type from a
superclass in another file shadows a single-type import in the subclass
body; `memberTypeShadowsImportFor` is file-scoped, so the arm returns
PROVEN_CANONICAL with no marker and an inherited annotation is trusted
as canonical. Prompt field: return UNPROVABLE when the owner's
superclass chain can declare the simple name and the lookup cannot
exclude it; keep the inheritance-free canonical-import case PROVEN.
The two fields DISAGREE with the decomposition record, and the
disagreement is surfaced to the owner in the PR reply: the
cross-file inherited-member shadow is the REGISTERED parent-#264
residual (FLPATH-5124, ADMIT direction — AGENTS documents the
residual class; the split record assigns the inherited-member walk to
the clause tier T-4; the owner directive: residuals live on the
parent, never re-fixed here).

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| Return UNPROVABLE when the superclass chain may declare the name | n/a at T-1 — T-4's inherited-member rung (the register) | run probes on BOTH trees: the inherited-shadow fixture (other.Base declaring a member @interface Path; Usage extends Base + canonical import + simple @Path) | main: /api/items, NO marker; this tree: /api/items, NO marker — byte-identical, the exposure is pre-existing main behavior carried by the canonicalSimple admission, not introduced by T-1 |
| Keep the inheritance-free canonical case PROVEN | the arm (WildcardBindingResolution.adjudicateRaw) | canonicalSingleTypeImportProvesTrusted + the seam assertion | green by run (PROVEN_CANONICAL at the seam, /api/items unmarked) |
| The residual named (mitigation row) | EntrySurfaceCoverageLedger entry 9 | the rewritten FLPATH-5124 line | names the inherited-member walk's tier and the register, with the both-trees probe receipt |

**Finding 2 (Minor, functional): "Exclude ignored self-imports from the
namesake conflict."** Issue field: `import demo.Path;` beside a same-CU
top-level `Path` is redundant, not erroneous (JLS 7.5.1 ignores it);
the code emits the conflict reason and the marker instead of letting
the non-canonical namesake return SHADOWED. Prompt field: exclude
imports of the same declared type from the conflict check; let the
non-canonical namesake return SHADOWED; preserve the conflict for an
import of a different type.

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| Exclude the same-CU self-import from the conflict | WildcardBindingResolution.adjudicateRaw (the JLS 7.5.1 self-FQN filter, engaged only when sameFileTopLevelNamesake holds) | ignoredSelfImportBesideTopLevelNamesakeShadowsUnmarked | green by run: /api, NO marker, empty diagnostics (main's observable, probed on both trees) |
| The non-canonical namesake returns SHADOWED | the namesake rung (unmarked decline) | same cell | green by run |
| Preserve the conflict for an import of a different type | the conflict branch | topLevelNamesakeBesideSingleTypeImportAbstainsWithReason | green by run: /api/items + marker + single_type_import_namesake_conflict:Path |
| Sibling sweep: the duplicate check shares the view | singleTypeImportFqns' only caller is adjudicateRaw; the filter is upstream of BOTH the duplicate collection and the conflict branch; identical re-imports still collapse (distinct) | fact-cited: the filter removes at most the ONE self FQN; `import demo.Path; import other.Path;` beside a top-level namesake keeps other.Path in the view and still conflicts | n/a — no sibling site outside adjudicateRaw consults the view |
| Edge: a self-import WITHOUT the CU namesake (`import demo.Path;` + wildcard, no declaration) | the filter does not engage (sameFileTopLevelNamesake false) | fact-cited: the import is then a plain non-canonical single-type import — the arm's SHADOWED, the cell-2b observable | n/a — no new mechanism |

**Finding 3 (Nitpick, round 2 — the marker-absent pin):** single row, no
map: the demo.Named#h control pins the marker absent — green by run.

**The fresh-eyes pass folds (round 3, all by run):**

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| The ladder javadoc's JLS 7.5.1 conflict line states the ignored-self-import exception | the class javadoc (stale-prose audit, skill (d)) | prose fix only | folded |
| The duplicate×conflict reason interaction pinned | selfImportBesideOtherImportKeepsOnlyTheConflictReason | green by run | /api + marker + conflict reason ONLY; the duplicate reason absent (the ignored import never enters the duplicate count) |
| The self-import cell gains the seam-level SHADOWED assertion | ignoredSelfImportBesideTopLevelNamesakeShadowsUnmarked | green by run | SHADOWED at the seam |
| T-4 precedent machinery noted for the owner | InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf (the fresh-eyes receipt) | fact-cited | the clause tier has precedent machinery, not a from-scratch build |
| The PMD-forced refactor of adjudicateRaw (CC 16, NPath 552 → the entryDecline / namesakeOrArmVerdict / TypeImportView extraction) | WildcardBindingResolution (behavior identical, placement documented per AGENTS) | the full local matrix run + the helios08 gate re-run | green by run |

**The CodeRabbit round-4 resolution rows:**

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| Collect a malformed-import UNKNOWN for the one-segment TYPE import before discarding it; let it poison both definite exits | malformedSingleTypeImportReasons (collected beside the static scan) | malformedSingleTypeImportPoisonsTheProvenExit | green by run (was RED: PROVEN escaped with no marker) |
| Keep the valid canonical-import control PROVEN | the arm | canonicalSingleTypeImportProvesTrusted + the seam assertion | green by run |
| Preserve class-first marker identity while combining wildcard reason snapshots in the slot merges and the final selection; mirror-first unchanged | FrameworkRouteValues.firstPresentMerged (same-code union; different codes keep plain firstPresent — the mirror evidence's empty diagnostics never mix) | classFirstSelectionPreservesTheMethodWildcardsReasons | green by run (was RED: the method arm's kind-unresolved reason was dropped by the class-first pick) |
| Sibling sweep of the merge sites | the ten firstPresent sites at FrameworkRouteScanning:355-368 switched to firstPresentMerged; the within-arm mirror-vs-wildcard firstPresent calls UNCHANGED (the registered mirror-unattributable residual keeps its disposition) | fact-cited | the mirror evidence flows through the same-code guard unchanged (empty diagnostics, different code) |

**The fresh-eyes round-4 folds (all by run):**

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| The class-first IDENTITY pinned | the new routeAbstentionMember helper asserts javacRouteAbstentionMember = demo.Usage in the class-first cell | classFirstSelectionPreservesTheMethodWildcardsReasons | green by run (a method-first flip would render demo.Usage#h(1)) |
| The vocabulary prose completed (malformed_single_type_import) | EntrySurfaceCoverageLedger entry 9 + JavacAbstentionEvidence.routeAttributes javadoc | stale-prose audit, skill (d) | folded |
| Within-snapshot duplicate reasons deduplicated | addDeduplicated across all three collectors | fact-cited: the multiple-match cell keeps its two DISTINCT reasons green | the reason set is kind:detail; identical lines repeat no information |
| The degenerate `import static;` shape claimed in prose | the malformedSingleTypeImportReasons javadoc | fact-cited: neither static branch can see a bare keyword; the shape poisons via this collector, detail = the keyword token | folded |
