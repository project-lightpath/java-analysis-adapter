# PLAN-439-CR1 — the sentinel-drop class: five CodeRabbit findings + five sweep-found siblings

Plan of record for the PR #439 first CodeRabbit round (review 6512390167,
CHANGES_REQUESTED, 5 findings). Owner ruled 2026-12-26: fix all on this
PR, including finding 3 (the #436 receipt is superseded by the
position-coverage fix). Chartered by the AGENTS standing loop; the
sweep census is the sibling-sweep step of record.

## 0.0 Blame-based classification (the loop skill's RCA step)

All six flagged lines are THIS PR's own S1a commits (git blame at the
reviewed head e4dc8fab): findings 1, 2, 4, 5, 6 are NEW (defects in
the PR's own new code — full loop treatment); finding 3 is NEW by the blame rule (round-1 finding on this PR's
own code) whose CONSTRUCT carries the #436 balanced-shortfall
receipt — the reviewer rejected the receipt and the owner ruled
2026-12-26 to fix it on this PR (the owner override the receipt
mechanism defers to; recorded here so the next pass does not
re-litigate, and labeled NEW so the convergence signal stays
calibrated). Zero findings pre-date the PR's base.

## 0. The class and the per-family rule

An errorSentinel import fact silently dropped by a facts-lane consumer
converts a fail-closed abstention into a wrong definite (or a lost
veto) on a non-compiling unit. One choke point
(coveredImportFacts, FileExtracts:380) feeds 13 direct sites fanning to
~15 transitive consumers. BLANKET degradation is NOT uniformly
fail-closed: the veto sites need facts-lane folded-spelling exactness
the textual regex lacks. The rule is per-family:

- ADMIT/PROOF sites UNION on sentinel-present (r1 review finding 2 —
  replacement is NOT decline-or-equal: a compound unit with one
  sentinel import + one folded import would LOSE the folded fact the
  facts arm catches, flipping a NEW wrong definite). Union =
  facts-lane result ∪ textual-lane result, computed once when
  sentinel-present: the textual arm's malformed retains (foreign.Query)
  restore the declines, the facts arm's folded admits survive, and the
  union never exceeds facts ∪ the receipted pre-S1a baseline. Sites:
  the two roots (importedNames :424, onDemandImportPackages :442)
  — the importedNames union is ORDER-PRESERVING and DEDUPED
  (LinkedHashSet semantics; the List-equality pins at
  ScannerExtractionCacheTest:455 must hold) — +
  direct admits (RepositoryLayer.queryPackageImported :185,
  SourceMetadataScanner.staticForNameImportPresent :253 and
  staticProxyImportPresent :276, FrameworkMainMethodScanning :407).
  Two unions at the roots close all 15 transitive consumers. The
  isEmpty-as-proof consumers get STRICTLY fewer empties (decline-safe,
  receipted at the AnnotationSurfaceWildcard cell).
- VETO sites KEEP facts + ADD a SHAPE-SCOPED sentinel-veto (r1
  review finding 1 — the unscoped veto kills the k202c pin
  FrameworkEntrypointFactsTest:18813: `import static.other.*;` is a
  sentinel that must NOT veto the wildcard admit). Scope: a sentinel
  vetoes IFF its SOURCE SLICE (start/end from the extend) is
  single-static/single-type-shaped — trailing-whitespace-stripped,
  ends with `.*;` ⇒ on-demand-shaped ⇒ no veto. The record zeroes the
  structural flags for sentinels (PermitsAstIndex:274-280), so the
  slice is the only shape witness — the extend must land FIRST
  (sequencing §4 amended). Sites:
  MintArbitration.staticImportShadowsSimpleName :501
  (unresolvedShadows=true), MintArbitrationSuppliers.staticOnDemand-
  HolderSupplies :153 (return true), WildcardBindingSuppliers.static-
  OnDemandSupplierReasons :1188 (add sentinel-present reason),
  WildcardBindingResolution.singleTypeImportFqns :863 (force the
  duplicate/abstention guard). THE SHAPE PREDICATE IS PER-SITE (r2
  finding A — one universal scope makes the veto INERT at the two
  on-demand sites, whose only relevant shape the `.*;` rule excludes):
  the sentinel vetoes IFF its slice matches the site's OWN facts
  filter — staticImportShadowsSimpleName (single-static shapes) and
  singleTypeImportFqns (single-type shapes) veto non-`.*;` slices; the
  two static-on-demand supplier sites veto `.*;` slices (their filter
  is staticImport && onDemand; a single-shaped sentinel is not their
  concern). The slice shape check strips ALL whitespace before the
  `.*;` test (r2 finding B — `import static other.Holder . * ;` is
  legal Java and must classify on-demand-shaped, matching the
  codebase's spaced-dot precedent at :873/:1203). Each site gets a
  probe cell for its OWN counter-shape (r1 finding 8: the shadow
  site's k202c on-demand counter must NOT veto; the supplier sites'
  on-demand-shaped sentinel MUST veto — the inverted counter).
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
A SENTINEL fact's span SATISFIES its token's coverage (r1 finding 5 —
a sentinel is still an import fact; the sentinel handling is
per-consumer, never at the coverage gate). PLAN-SANCTIONED TEST EDITS
(r1 finding 3): PermitsAstIndexTest:49-56's four 4-arg ImportFact
constructors extend to 6 args — behavior-identical, compile-required;
the AssemblyLaneTest concern is PHANTOM (the envelope is the frozen
CaptureMain schema; no ImportFact).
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
veto lives at the ADJUDICATION (r1 finding 4 — singleTypeImportFqns
returns List<String> and cannot carry it): TypeImportView.of / the
conflict block :298-305, mirroring the mint channel's BOOLEAN sentinel
handling (no reason string). REASON VOCABULARY OWNER GATE: main has
zero existing "sentinel" reason strings; reusing
duplicate_single_type_import:<name> would mislabel (empty name);
minting a truthful sentinel reason MAY touch the frozen family.
RECOMMENDED: the boolean no-reason abstention (the mint channel's own
precedent); ruled at implementation if the abstention contract demands
a reason.

1.6 CR#6 WildcardBindingResolution:860 (the sixth inline comment,
id 5058854797): "Migrate the single-static view with the single-type
view. This change recognizes folded single-type imports, but
wellFormedSingleStaticPrefixes still reads raw text. A conflicting
folded static import can therefore disappear while the canonical
import becomes authoritative." Prompt-field fix: "Read single-static
prefixes from the same covered facts before constructing
effectiveTypeImports. Preserve the existing malformed-import reason
rules. Without the competing static import, the folded canonical
import must remain accepted." Fixture: `import jakarta.ws.rs.*;`
+ `import jakarta.ws.rs.P\u0061th;` + `import static
other.Holder.P\u0061th;` + `@Path("/") class Usage {}` where
other.Holder declares a public member annotation named Path →
UNPROVABLE, never PROVEN_CANONICAL. Fix (r3 amendment — the sentinel interaction): wellFormedSingle-
StaticPrefixes (:718-745) becomes facts ∪ textual (the §0 union
rationale verbatim): the covered facts arm contributes
(staticImport && !onDemand && !errorSentinel, name CONTAINS a dot and
ends with the simpleName → prefix — the explicit dot guard, r3 nit);
the textual arm runs UNCHANGED beside it (not as the fallback lane —
it is the malformed-retain arm: a single-static-shaped sentinel like
`import static other.int.Path;` is MATCHED by today's textual regex
(`int` is identifier-chars) and must stay in the view, else the
kind consult's UNKNOWN → static_import_kind_unresolved → UNPROVABLE
chain is LOST and the fix re-creates the very wrong-definite class
this plan closes). Dedup by addDeduplicated. THE GATE DIFFERENCE IS DELIBERATE:
§0's root unions fire only when a sentinel is present (degradation
semantics); CR#6's union is UNCONDITIONAL (the view itself migrates —
its own fixture has no sentinel, and the "never exceeds the
receipted baseline" scoping is the roots', not this view's). Dedup
by addDeduplicated. The R18-5 malformed
REASON rules (:747+) stay untouched (frozen family); without the
competing static import the folded canonical must remain accepted
(the control cell). RED cell + coverage row added for the sentinel
retain. SIBLING SWEEP RECEIPT (inverse census): the
OTHER raw-text import matchers in main are the receipted degradation
lanes (TL05/TL06/ConfigurationLayer/FrameworkMainMethodScanning/
MalformedImportScanning) or always-textual by receipt
(MintArbitration guards) — wellFormedSingleStaticPrefixes is the
ONLY un-migrated non-fallback reader.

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
must veto; PLUS the k202c counter-shape — on-demand-shaped sentinel
must NOT veto), CR#2 — the FULL boundary set (r1 finding 6):
completed+trailing-# is NOT sentinel; EOF no-semicolon IS sentinel;
EOF-bare-name; EOF-empty-body; comment-trailing completed
over-sentinels → decline-safe receipt; single-char name + boundary
error; `import p..A;class C{}` mid-span error stays sentinel; exact
boundary `import p.A` + error at the offset past the name; missing
semi then clean import (the second import NEVER sentinels);
`import p.A.;` trailing-dot family, the ZERO-LENGTH slice
(start==end — empty slice → not `.*;` → conservative veto, probed),
the SPACED-DOT sentinel (`import static other.Holder . * ;` —
on-demand-shaped after whitespace-strip), CR#3 (the folded+post-type fixture
→ union serves BOTH p.A and q.B), CR#4 (foreign..Query + jpa wildcard
→ NOT classified; the compound sentinel+folded unit keeps the folded
admit — the union cell), CR#5 (the three-import unit → UNPROVABLE not
PROVEN_CANONICAL; the on-demand-shaped sentinel counter). Siblings:
the isEmpty-as-proof control, the staticForName/proxy controls, the
duplicate abstention pin. Lane: default JUnit; no SootUp scenes.

## 4. Sequencing

per-phase RED→GREEN (each green's cells land red first): RED_1 → GREEN_1 = the ImportFact EXTEND + the
slice distinguisher (one commit: both live in importFact; the extend
is FIRST because the shape-scoped veto and the coverage check consume
the spans — r1 finding 1's sequencing correction) → GREEN_2 = CR#3
coverage (spans consumed) → GREEN_3 = the accessor + the §0 family
gates (union at admits, shape-scoped veto at veto sites) →
REFACTOR_1 (its own commit, behavior-identical, under the green
tests — the TDD discipline's standing phase, not a PMD contingency):
extract the slice-shape check (`onDemandShapedSentinel(fact, source)`
or an ImportFact method over the span) — it will be duplicated at
four veto sites; extract the union combine — six admit sites; PMD
placement rules apply as usual → EVIDENCE: gates (adapter-test,
java-lint with baseline re-derivation if GodClass moves, coverage),
every probe re-run at head, the boundary-fix blast-radius receipt =
the FULL adapter-test green run (r1 finding 7 — the #264 four-pin
check alone under-receipts; any existing fixture relying on
pos==end over-sentinel flips and the suite is the detector), the saga
detector at zero. PRE-PUSH TOPOLOGY: the fan-out area subagents over the CUMULATIVE
diff (fresh context, narrow charters): plan-conformance,
finding-grounded fresh-eyes, AND the test-hygiene charter
(pins-nothing fixtures, save/restore correctness, leak pins, plus
the repo risk-surface lenses); then ONE chained synthesis subagent
(dedupe + second-order interactions), LOOPED with any area whose
surface changed until no actionable items and per-finding
confidence >90% per the coderabbit-review-loop definition; then the
OCR GATE
re-run (the marker is stale at 7c48bf9d) — ensemble form for the
exit pass (4 config-verified runs; a single zero is weak). The
round's dispositions land in docs/resolutions/ (GitHub is not the
ledger). Push, then inline replies to the six CR comments quoting
pushed hashes ≥65s apart, one line per requirement: requirement →
code location → observed probe result and pushed hash; threads are
NOT resolved without owner authorization.

## 4b. Producer-input audits (the plan-prompt's (b) second half)

The family gates consume three producers, each probed end-to-end:
PermitsAstIndex.parse (the span/sentinel producer — 15 probed shapes
under the pinned JDK; the sentinel zeroing at :274-280 receipted),
the literal-masked source (length-preserving, TL07:129 receipt —
masked positions align with raw spans), countImportTokens (the token
producer — becomes collectImportTokenPositions; its identifier-bound
discipline unchanged). A guard whose safety rests on an upstream
blindness is not verified: the folded-keyword blindness of the TOKEN
counter is the load-bearing one — the coverage check requires every
COUNTED token to be covered, and folded spellings are deliberately
not counted (their facts exist without tokens), probed.

## 4c. Coverage map (one row per requirement; results filled at push)

| Req | Code location | Probe/evidence | Observed |
|---|---|---|---|
| CR#1 veto restored | MintArbitration:501 | the malformed static Inject cell | |
| CR#1 k202c counter | same | the on-demand-shaped sentinel cell | |
| CR#2 boundary exclusion | PermitsAstIndex importFact | 9-cell boundary set | |
| CR#2 fail-closed EOF | same | the EOF cells | |
| CR#3 position coverage | FileExtracts coveredImportFacts | the folded+post-type fixture | |
| CR#3 escaped-keyword support | same | folded keywords uncounted, facts still served | |
| CR#4 package-fallback decline | RepositoryLayer:185 | the foreign..Query cell | |
| CR#4 union keeps folded admit | FileExtracts roots | the compound sentinel+folded cell | |
| CR#5 duplicate abstention holds | WBR adjudication | the three-import unit cell | |
| CR#5 no new reason minted | WBR conflict block | the frozen-vocabulary receipt | |
| CR#6 static-prefix migration | WBR:718-745 | the folded Path conflict cell | |
| CR#6 canonical-alone accepted | same | the control cell | |
| CR#6 sentinel retained in view | same | the `other.int.Path` sentinel cell (union) | |
| CR#6 malformed rules untouched | WBR:747+ | fact-cited NA: the frozen family is not edited | |
| CR#1 no-sentinel behavior preserved | MintArbitration:486-501 | the no-sentinel control cell | |
| r2-B spaced-dot classification | the slice check | the `Holder . * ;` sentinel cell | |
| Sibling 2.1 isEmpty-no-proof | AnnotationSurfaceWildcard:321 | the control cell | |
| Siblings 2.2/2.4 admits | SourceMetadataScanner:253/:276 | the staticForName/proxy cells | |
| Producer: spans valid | PermitsAstIndex | 15-shape probe set (pinned JDK) | |
| Producer: masking aligned | TL07 | the :129 length-preservation receipt | |

## 5. Owner gates

The #436 receipt supersession (ruled: fix here). The CR#5 reason
choice (§1.5 — boolean no-reason abstention recommended, minting a
reason may touch the frozen family). The over-sentinel receipt for
comment-trailing completed imports (decline-safe). The sanctioned
PermitsAstIndexTest constructor edits (compile-required, 4 sites).
Any GREEN-phase misfit escalates before new helpers. The k202c pin is
NOT amended — the fix scopes around it.
