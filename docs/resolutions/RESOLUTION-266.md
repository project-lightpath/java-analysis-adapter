# RESOLUTION-266 — Registry-b: SPI super-type rows

Issue #266, carved from the #262 close-out (ledger entry 1,
`spi-super-type-surfaces`, FALSE_SILENCE). Plan:
`docs/plans/PLAN-266.md` (PLAN_266_01..09 — the plan loop ran EIGHT
adversarial rounds: 0.88 → 0.82 → 0.78 → 0.90 → 0.82 → 0.80 → 0.86 →
READY-FOR-RED 0.93; round 8's confirmation re-verified ~25 line
pointers, the three round-7 folds mechanically, and RED-readiness
with zero open decisions).

## What landed (in TDD order)

**PLAN_266_01-09** — the plan with its eight review rounds: the
fixed-FQN `SpiSuperTypeRow` schema (the gRPC pattern selector was
DERIVED OUT — the generated base's only stable member `bindService()`
is `final`, so an own-method selector can never mint; the honest
evidence shape is #267's call-site rows), the HEADER/LEGACY
guard-mode split, the arm-A fabrication-direction relabel, the
enum/record derived cells, the offset-aware family-bound member
selector, the private/static modifier gate, the wildcard exclusion
(clause-scoped), and the six-family string pinning.

**RED_266_01** — `SpiSuperTypeMatrixSupport` (test-declared row specs)
+ `GeneratedSpiSuperTypeMatrixTest` (the four fact-minting rows × the
§2 JLS matrix). RED receipt (helios08, digest-pinned JDK): Tests run
90, Failures 40 — EXACTLY the predicted ADMIT-shaped set,
index-for-index (servlet 9, websocket-endpoint 9, websocket-handler 7,
jms-listener 15); Errors 0 (every fixture compiled, including the
dual-stub cross-spelling and the enum/record shapes). The empirical
probe receipts (a)-(d) recorded in the commit message: (b) the
member-parameter chain has the standing in-tree receipt
FrameworkEntrypointFactsTest:4792; (c) the depth-aware
`topLevelKeywordIndex` is in production use since #172; (d)
`resolveOwnerType`'s `imported.size() > 1` fall-through is unreachable
via a legal CU (JLS 7.5.1); (a) the implements reader's probes are the
GREEN-stage matrix cells themselves.

**GREEN_266_01** — `SpiSuperTypeRegistry` (six rows, six families:
servlet, websocket-endpoint, websocket-handler, jms-listener — the
four fact-minting surfaces with jakarta/javax canonical sets — plus
the two LEGACY-consult quartz rows); `SpiClauseResolution` (the
HEADER-mode clause resolution: the importedTypes-only WILDCARD
EXCLUSION at entry gates — the #264 strict-gate policy transplanted to
type references — with `memberTypeShadowsImportForHeader` alone
covering the self-member ADMIT (JDK-4901280) and the
enclosing-chain/inherited DECLINEs, and canonical-equality for
qualified spellings); `SpiSuperTypeScanning` (the type loop with the
shape gates — anonymous/local/abstract declines, the enum/record kind
gate with implicit staticity — and the member selector with the
private/static modifier gate, the family binding, and the
offset-aware parameter resolution); the
`SourceMetadataScanner.spiSuperTypeEntrypoints` facade;
`spiSuperTypeFacts` on the metadata-gated ladder (evidence kind
`spi_super_type`, four new #160 ceiling-table rows, never DEFINITE);
the ledger flip (entry 1 → `spi-super-type-hybrid-surfaces` with the
gRPC/#267, RouterFunction/#267, @ApplicationPath/registry-a,
@ServerEndpoint/registry-a routing grounds) + the sanctioned
required-surface inventory move;
`SpiSuperTypeConsistencyTest` (the independent six-row identity
inventory, well-formedness + the POSSIBLE ceiling machine-check, the
SPI facts-never-exceed-ceiling parallel cell — the annotation-side
inventories untouched); `docs/entry-surface-coverage.md`. GREEN
receipt: 101/101 (90 matrix + 3 consistency + 8 ledger);
`make adapter-test` zero failures (default 1827 + sootup 321 +
large-archive 1); `make java-lint` PASS after the PMD folds (the
engine method split, the `firstSuperclassSpelling` extraction shared
with `InheritedSuperclassResolution`, the nesting predicates shared
with `QuartzJobRegistrationScanning` — all behavior-identical,
placement documented per AGENTS).

**REFACTOR_266_01** — the quartz arm-A/B gate consults the registry
rows in LEGACY guard mode (`SpiClauseResolution.legacyExtends` /
`legacyImplements`): behavior-identical to the pre-#266 inline forms
(the literal→spelling guard-input change is outcome-identical — the
only simple spelling that can admit is `QuartzJobBean` itself);
arm precedence stays in the scanner; the registrar-site DISCOVERY
(`QuartzRegistrarSiteScanning`), the registrar matching, and the
`quartzFacts` evidence shape untouched (#267's seam). Ledger entry 7's
rationale moved with the migration. `QuartzSpiMigrationPinTest` pins
BOTH preserved gate gaps so closing either fails loudly: the arm-A
ADMIT-direction no-guard gap (a member namesake `Job` binds the clause
under javac while the gate admits org.quartz.Job — fact-level
fabrication bounded by the registrar seam) and the arm-B self-member
FALSE-SILENCE over-decline (javac binds the import at the header per
JDK-4901280; the body-scoped guard declines; positive control
included). Behavior-identity receipt: pins 2/2,
FrameworkEntrypointFactsTest 420/420 zero-edit, matrix 90/90,
consistency 3/3, ledger 8/8; full gates PASS on the final tree.

**REVIEW_266_01-04** — four adversarial implementation rounds (fresh
reviewers; full-diff reads, full-tree sibling-site re-hunts of the
clause-resolution class, prose-claim audits, pins-nothing audits,
javac probes of every fixture shape): round 1 IMPL-SOUND 0.86 (the
implements reader moved to the depth-aware index; the
same-CU-top-level pin cell added; the row-4b mechanism corrected —
the top-level/same-package declines come from the wildcard-exclusion
arm); round 2 NEEDS-WORK 0.88 (the same-CU namesake made
package-private — JLS 7.6, javac-probed; the RED-tense collapse
started); round 3 NEEDS-WORK 0.74 (the RED-vantage prose fully
collapsed to past-tense receipts); round 4 **IMPL-SOUND 0.92, zero
addressable findings** — the cell count (94), the RED receipt (40),
the REFACTOR behavior-identity, the family-bound arithmetic, the
pins-nothing audits, and the charter items all independently
re-derived from scratch; one LOW doc-only fold (the coverage doc's
ledger-table row 7) applied as REVIEW_266_04.

**EVIDENCE_266** — `make adapter-coverage` (85% line floor, the
merge-blocking JaCoCo check across the JDK-17 and JDK-25 lanes):
receipt below.

## Residuals (never fixed in-PR)

- The CodeRabbit-fold residuals (impl-review of RED/GREEN_266_02):
  (a) CR-4's same-package first-segment binding sees only SELECTED
  files — a same-package `jakarta` namesake outside the selected set
  is missed and the qualified clause admits (fabrication direction;
  the same selected-file-set residual family as inherited
  superclasses, #264/FLPATH-5124); (a2) BOTH delegated same-package
  arms (TextLayer21.resolveContractType:62-70 and the TL14 resolver's
  own same-package arm :70-81) match a compact unit's undotted
  implicit-class name at release 25 — benign for the #266 rows (the
  dotted-canonical filters + the no-import decl-anyway shape) but
  live for the unfiltered consumers: the TL22 contract sets,
  resolveParentType's parent names, and the dynamic-proxy interface
  qualification (SourceMetadataScanner:281-285); (b) CR-6's constructor hole — a
  type-parameterized constructor's sites admit the import (the method
  extraction cannot see constructors; bounded by the landed rows and
  the reflection lanes); (c) CR-6 re-masks the whole file per 3-arg
  resolution (quadratic-ish on large files; no runtime gate covers
  it); (d) CR-3's future double-mint — a future member whose
  parameters are all pass-through would admit the same method under
  both matched FQNs and collide on the method.start() fact id
  (unreachable with the landed rows; future row authors must not
  declare all-pass-through members on a paired row).

- The four new metadata family ids (servlet-entrypoints etc.) are
  observed only when the handoff producer declares them — until the
  VPE producer learns the ids, real-world scans observe none and every
  SPI fact stays UNRESOLVED (the ladder's safe direction). The
  producer update is the follow-up.
- The two quartz LEGACY gaps are PINNED, not closed (owner's call):
  the arm-A no-guard ADMIT-direction gap and the arm-B self-member
  over-decline (`QuartzSpiMigrationPinTest`).
- The member-selector residuals: abstract bases, inherited members,
  the one-level clause reading (the FLPATH-5124-family documented
  misses); the wildcard gate decline family-wide (ledger 9); the
  Spring-Kafka/AWSSQS MessageListener, GenericServlet/Filter, and
  service() surfaces bounded out; the gRPC/#267, RouterFunction/#267,
  @ApplicationPath/registry-a, @ServerEndpoint/registry-a hybrid
  dispositions (the revised ledger entry 1 carries the grounds).
- Engram unavailability was a recorded session deviation throughout
  (the tool catalog proof is in PLAN-266 §0); all reviewers used
  native retrieval under the same proof.

## The CodeRabbit re-review round-2 folds (RED/GREEN_266_03)

CodeRabbit's re-review produced 5 findings (tabs/newlines in the
parameter split, the `String []args` boundary corruption, the
innermost-method comparator, compact sibling units, the ledger's
remaining line-70 contradiction) — all triaged VALID, folded through
the same plan → adversarial-loop → RED/GREEN → review protocol
(PLAN_266 §6, rounds 0.84/0.87/0.90), and closed: the split reads the
last JAVA WHITESPACE with boundary re-inserts for `[]`/`...`; the
binding selects the greatest declarationStart (innermost by lexical
nesting); `isCompactUnit` hoisted into CompactSourceFileDetection
with the skip applied at FOUR package-level scans (the planned three
plus JvmDeclarationChains.fileSetBinaries — the impl review's fifth
manifestation, a DEFINITE-lane fabrication the ServiceLoader lane
would have proven); the ledger contradiction eliminated. Receipts:
RED 3 failures exactly as predicted (the tab-main and compact-sibling
retain/admit pins + the nested-binder fabrication cell); GREEN 119
matrix + 5 consistency + 2 pins + 8 ledger + 420 entrypoint-facts;
full adapter-test 1883 + 1 + 332 zero failures; java25-e2e 14/14;
lint PASS.

## Evidence (EVIDENCE_266 receipts)

- `make adapter-test` (final tree, helios08, digest-pinned JDK):
  zero failures — default 1883 + large-archive 1 + sootup 332; the
  java25-e2e lane 14/14 under the pinned JDK 25.
- `make java-lint` (final tree): PASS — "no findings outside the
  reviewed baseline".
- `make adapter-coverage`: PASS — jacoco `check@coverage-floor` "All
  coverage checks have been met" across the JDK-17 and JDK-25 lanes
  on the FINAL tree (the close-out re-run: GREEN_266_01, re-run after
  the CodeRabbit-phase folds; the new compact-skip branch in
  JvmDeclarationChains rides the fold cells).
- Generated-matrix receipts: RED 40 failures exactly as predicted;
  GREEN 101/101; the CodeRabbit-fold rounds: RED_266_02 19
  index-exact → GREEN 118/118; RED_266_03 3 index-exact → GREEN
  119/119 + 5 consistency + 2 pins.
- Dedication: the plan loops (8 rounds + the CodeRabbit-phase rounds
  §5 six / §6 three), the implementation review loops (four rounds +
  the fold rounds, IMPL-SOUND 0.92-0.93), and every lane receipt are
  recorded above and in the commit messages.
