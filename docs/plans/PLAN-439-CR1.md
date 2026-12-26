# PLAN-439-CR1 — the sentinel-drop class: five CodeRabbit findings + five sweep-found siblings

Plan of record for the PR #439 first CodeRabbit round (review 6512390167,
CHANGES_REQUESTED, 5 findings). Owner ruled 2026-12-26: fix all on this
PR, including finding 3 (the #436 receipt is superseded by the
position-coverage fix). Chartered by the AGENTS standing loop; the
sweep census is the sibling-sweep step of record.

## 0. The class and the per-family rule

An errorSentinel import fact silently dropped by a facts-lane consumer
converts a fail-closed abstention into a wrong definite (or a lost
veto) on a non-compiling unit. One choke point
(coveredImportFacts, FileExtracts:380) feeds 13 direct sites fanning to
~15 transitive consumers. BLANKET degradation is NOT uniformly
fail-closed: the veto sites need facts-lane folded-spelling exactness
the textual regex lacks. The rule is per-family:

- ADMIT/PROOF sites DEGRADE on sentinel-present (facts → textual
  fallback): the two roots (importedNames :424, onDemandImportPackages
  :442) + direct admits (RepositoryLayer.queryPackageImported :185,
  SourceMetadataScanner.staticForNameImportPresent :253 and
  staticProxyImportPresent :276, FrameworkMainMethodScanning :407).
  Two lines at the roots close all 15 transitive consumers.
- VETO sites KEEP facts + ADD a sentinel-veto (over-veto is
  fail-closed, the open-world-holder direction):
  MintArbitration.staticImportShadowsSimpleName :501
  (unresolvedShadows=true), MintArbitrationSuppliers.staticOnDemand-
  HolderSupplies :153 (return true), WildcardBindingSuppliers.static-
  OnDemandSupplierReasons :1188 (add sentinel-present reason),
  WildcardBindingResolution.singleTypeImportFqns :863 (force the
  duplicate/abstention guard).
- TL05.cdiProducerImportsFromFacts is CARVED OUT (already the
  reference: sentinel ⇒ refusal). ConfigurationLayer :117 is
  decline-direction (dropped facts only shrink the package set → more
  diagnostics) — receipted, no change.

Mechanism: one memoized `importSentinelPresent()` on FileExtracts
(anyMatch errorSentinel, computed under coveredImportFacts' guard),
consulted by the family gates. ~10 one-line insertions.

## 1. The five findings (verbatim spec of record)

1.1 CR#1 MintArbitration:491: a malformed `import static other.int.Inject;`
skipped as sentinel loses the @Inject veto; `jakarta.inject.*` admits.
Fix: the sentinel-veto (§0) — do NOT take CR's suggested blanket
`noneMatch(sentinel)` degradation of the facts arm (it would also lose
the folded-spelling vetoes); the sentinel-veto after the loop preserves
them and adds the veto.

1.2 CR#2 PermitsAstIndex:260: an error STARTING at the import's end
offset marks a completed import sentinel (`import p.Holder;#class C {}`).
Fix: the SLICE DISTINGUISHER — boundary errors (pos == end) are in-span
IFF the source slice [start,end) does not end with `;` (backward
whitespace skip; comments NOT skipped — a completed import whose slice
ends with a comment over-sentinels → degrade → decline-safe, receipted
over-approximation). In-span errors (pos < end) unchanged. Probed
under the pinned Temurin 17.0.21.1: 5 boundary + 10 edge shapes; the
plain `<=`→`<` variant is REFUTED by the EOF shape (error at 15 == end
15 on an incomplete tree — fail-open). Requires threading `source`
into importFact (one param).

1.3 CR#3 FileExtracts:397 (#436 superseded): position-based coverage —
every counted import token must be covered by a fact span; any
uncovered token → textual fallback. ImportFact grows start/end (the
values exist as locals in importFact :247-248; the record is S1a's own
surface — check k202b/k202c pins and the AssemblyLaneTest seam before
landing). countImportTokens → collectImportTokenPositions (int[],
memoized in the same slot). Folded-keyword imports have no counted
token and no coverage requirement (facts may exceed tokens — no false
degrade; CR's "retaining support for escaped import keywords" clause).
Masking is length-preserving (TL07:129 receipt) — masked positions
align with raw spans. Probed: `\u0069mport p.A;` parses as a real fact;
`import q.B;` after `class C {}` is discarded (facts=1=tokens=1 today,
position check catches it).

1.4 CR#4 FileExtracts:427/RepositoryLayer:147-171: malformed
`import foreign..Query;` dropped → bare @Query falls to
queryPackageImported → classified on a broken unit. Fix: the §0
degrade gate at queryPackageImported :185 (sentinel-present → textual
fallback, which retains the malformed line and declines).

1.5 CR#5 WildcardBindingResolution:858: `import other.int.Path;`
dropped → duplicate-import conflict vanishes → PROVEN_CANONICAL, no
abstention reason, on a compile-error unit. Fix: the §0 sentinel-veto
at singleTypeImportFqns :863 (the sentinel forces the abstention
guard; the duplicate_single_type_import abstention must hold). The
malformed-import REASON vocabulary stays FROZEN — no new reason is
minted; the sentinel-present abstention rides the existing
unresolved/sentinel vocabulary already used by the mint channel.

## 2. Sweep-found siblings (same class, not flagged — fix in this PR)

2.1 AnnotationSurfaceWildcard :321 — importedNames().isEmpty() as
PROOF of "no explicit import" on a sentinel unit (the sharpest
wrong-definite). Closed by the root degrade (§0).
2.2 staticForNameImportPresent/staticProxyImportPresent
(SourceMetadataScanner :253/:276) — admit-direction, sentinel-skipped.
Closed by §0 direct gates.
2.3 The lost duplicate_single_type_import abstention (with 1.5).
2.4 FrameworkMainMethodScanning :252/:604 proof consumers — closed by
the root degrade.
2.5 unparsedImportMentions gap (MintArbitration :594): a NAMED
recovered import (no `<error>`, sentinel by span only) escapes both
the facts filters and the loose-terminated regex. Closed for the
facts lane by the sentinel-veto (§0); receipted residual for the
textual lane (pre-existing).

## 3. RED cells

Per finding: CR#1 (the malformed static Inject + wildcard admits →
must veto), CR#2 (F2a completed+trailing-# is NOT sentinel; EOF shape
IS sentinel; comment-trailing completed over-sentinels → decline-safe
receipt), CR#3 (the folded+post-type fixture → fallback serves both),
CR#4 (foreign..Query + jpa wildcard → NOT classified), CR#5 (the
three-import unit → UNPROVABLE not PROVEN_CANONICAL). Siblings: the
isEmpty-as-proof control, the staticForName/proxy controls, the
duplicate abstention pin. Lane: default JUnit; no SootUp scenes.

## 4. Sequencing

RED_1 (all cells fail) → GREEN_1 = CR#2 (the slice distinguisher —
changes sentinel MARKING; lands first so later cells' fixtures are
stable) → GREEN_2 = the accessor + the §0 family gates → GREEN_3 =
CR#3 coverage (the ImportFact extend last — largest surface) →
REFACTOR if the accessor triggers PMD → EVIDENCE: gates (adapter-test,
java-lint with baseline re-derivation if GodClass moves, coverage),
every probe re-run at head, before/after receipts for the four-pin
hold (#264 pins unchanged — none traverse imports), the saga detector
at zero. Push, then inline replies to the five CR comments quoting
pushed hashes ≥65s apart; threads are NOT resolved without owner
authorization.

## 5. Owner gates

The #436 receipt supersession (ruled: fix here). The ImportFact record
extend (S1a's own surface, but a cross-file contract — flagged for
the AssemblyLaneTest seam check). The over-sentinel receipt for
comment-trailing completed imports (decline-safe). Any GREEN-phase
misfit escalates before new helpers.
