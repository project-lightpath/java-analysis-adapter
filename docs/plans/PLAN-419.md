# PLAN-419 — S2b slice 1b: the escape-guard family's consuming cells

Parent #354. Issue #419 is the spec of record (scope, pitfalls, acceptance);
this plan carries the re-derived delta against merged main plus sequencing.
The B-arm of the staged decline-first A/B trial; the A-baseline is
RESOLUTION-418 (`docs/resolutions/RESOLUTION-418.md`, 12-round register).
The frozen reference tree `split-s2b @ 2232bdbe` is the SPECIFICATION
(behaviors, fixture shapes, assertion targets), never a cherry-pick source;
its comment style is not.

## 0. Re-derived delta (the issue's figures predate 1a — measured at a2786c07)

1a already landed: MintArbitration's blanket escape conjunct
(MintArbitration.java:416), QCR's escape decline (QualifiedCanonicalResolution
:118, now riding `unicodeEscapeOutsideImports`), the RepositoryLayer arms
(:157 requesting — outside-imports; :218 sibling and :228/:329 super —
blanket), the TL09 (:133/:143/:153), TL14 (:165), TL21 (:64/:111/:148/:214)
guards, the WBR import-arm decline (WildcardBindingResolution:426,
outside-imports), and the canonical `unicodeEscapePresent` javadoc (MAIG).
The MME javadoc citation is VOID here — `MirrorMemberExtraction` does not
exist on main (3a's file; 3a inherits the one-line citation).

Remaining main-code delta (this slice):

1. **TL12 escape conjunct** — the producer admit's wildcard arm
   (`cdiProducerAnnotation`, appended after the `unparsedImportMentions`
   conjunct at SourceMetadataScannerTextLayer12:481; the open-ledger comment
   at :466-481 names this fix and closes here). Reference form (ref TL12:559):
   `&& !(wildcardDependentAdmit && MAIG.unicodeEscapePresent(scanner, file))`
   with `wildcardDependentAdmit = importsCdiProducer(file) && !TL05
   .explicitCdiProducerImport(file)`. ALWAYS-RUN, no compiled-state parts
   (2a's surface), NO scanner-null gate (the null degradation shape
   fail-closes; m2e is the pin).
2. **MintArbitration always-run javadoc sentence** — the DECLINE-CORRECTION
   contract on `wildcardSimpleNameAdmitted`: the conjunct is unconditional,
   never skip-set-gated. Scope boundary (flagged at ratification): the
   sentence that references the COMPILED_CLEAN skip-set narrowing describes
   2a's surface and rides #420; this slice's sentence stays true before and
   after 2a. The consumer-relative scoping of the "never a false DEFINITE"
   claim (1a round-15) is kept untouched.

**Predicate choice (the one new consumer; lead-confirmed):** blanket
`unicodeEscapePresent`, mirroring MintArbitration:416 — the arbiter the
admit's wildcard path shares its arm family with. The outside-imports view
cannot cover this arm's threat: an escape-folded single-type import naming
Produces shadows the wildcard admit (JLS 6.4.1) and is invisible to every
raw conjunct of this arm even though the ImportTree facts resolve it — the
arm consumes no facts. The over-decline (benign import-position escapes
also decline) is BY DESIGN per the issue's own pitfall rule; closure #409.
The one-blindness-view choke-point question is owner-escalated policy work
(#444 row set) — out of scope here; this plan's receipt is the deliberate
choice above.

## 1. Cells (TDD; every cell's discrimination PROBED, never assumed)

Sabotage-RED discipline: cells pinning guards already on main (1a's
interim-dead arms made discriminating) are GREEN pins whose discrimination
is probed by guard-sabotage (stash the named guard, observe the flip,
restore) — receipt in the commit message. Cells whose production change
lands here are true RED (fail at main HEAD). No cell lands without its
probe.

| Cell | File | Named defect | Status at main HEAD |
|------|------|--------------|---------------------|
| m2cWildcardProducesOnEscapeBearingFileDeclinesTheAdmit | FEFT | escape-bearing file's wildcard-bound producer admit stands (a false CDI producer fact) | RED (conjunct absent) |
| m2eNullScannerEscapeBearingProducerAdmitDeclines | FEFT | the null-scanner degradation shape admits the escape-bearing wildcard producer | RED (conjunct absent) |
| m2dQualifiedProducesOnEscapeBearingFileDeclinesViaQcr | FEFT | qualified contains arm mints a producer over QCR's declined root consult | GREEN pin; sabotage-RED (QCR:118 armed) |
| b3BenignEscapeNowDeclinesTheWildcardAdmit | FEFT | benign local-variable escape keeps the wildcard @Inject admit (over-decline direction un-pinned) | GREEN pin; sabotage-RED |
| k432 escape twin (derived cell) | FEFT | escaped file fabricates a ResourceDefault enrichment (explicit @Inject import + wildcard jakarta.annotation.* + plain @Resource + raw-escaped local var; assert fact present, no Resource family in qualifiers; escape-free control keeps it) | GREEN pin; sabotage-RED — see dedupe risk below |
| escapeShadowedBareProxyOnDemandOwnerResolutionDeclines | DeclaredCandidate | escaped single-type import shadows the wildcard; the Proxy owner admit mints java.lang.reflect.Proxy | GREEN pin; sabotage-RED (TL09/TL21 armed) |
| escapeShadowedOnDemandReferenceResolutionDeclines (+ escape-free twin in-cell) | DeclaredCandidate | same class at resolveReferenceType (lib.Proxy minted) | GREEN pin; sabotage-RED (TL14 armed) |
| escapedSameCompilationUnitQueryTypeDeclinesTheWildcardImport | SpringDataLadder | AbstractStringBasedJpaQuery delegation minted over the invisible escaped Query namesake | GREEN pin; sabotage-RED |
| escapedInheritedQueryMemberTypeDeclinesTheWildcardImport | SpringDataLadder | same class through the escape-bearing super-file (requesting file escape-free) | GREEN pin; sabotage-RED |
| escapedSamePackageQueryTypeDeclinesTheWildcardImport (+ benign-escape control in-cell) | SpringDataLadder | same class through the escape-bearing same-package sibling; benign-escape control pins the unconditional over-decline | GREEN pin; sabotage-RED |
| escapedStaticImportBesideSingleTypeDeclinesAtTheSeam | WildcardBindingSkeleton | the seam mints a verdict over a CU javac rejects (escaped static import beside the single-type import) | RE-DERIVE AT RED (see below) |
| qualifiedCanonicalConsultDeclinesEscapeBearingFiles | WsQANT | escape-bearing file's qualified capture takes the simple-key mint instead of tier-3's full-name family | GREEN pin; sabotage-RED |

**Re-derivation flags (the 1a handoff deltas; never copy the reference
assertion blindly):**

- **WBS seam cell:** the reference's `unicode_escape_present` reason CANNOT
  fire on main — the escape sits inside import territory and WBR:426 rides
  `unicodeEscapeOutsideImports`. Probe the seam's actual verdict and reason
  channel at RED. Expected per main's design: the decline rides the
  competing-import abstention (the sentinel static prefix stays in the kind
  consult; dedupe against `foldedStaticStaysInTheLaneWhileThePlainFormsDiscard`
  and `foldedStaticImportCompetesAndAbstainsTheCanonicalProof` — pin the
  channel, never a sibling re-derivation). If the seam instead MINTS a
  verdict, that is a fabricated DEFINITE over an errored CU — a defect this
  slice fixes (fail-close restored at the arm, consistent with the
  facts-gated design). The `seamVerdict`/`seamAdjudication`/`seamMirror`/
  `seamContext` helper extraction rides with the cell (behavior-identical
  for existing cells; the helpers carry the escape cell's reason snapshot).
- **SpringDataLadder cells:** all three transplant with UNCHANGED expected
  outcomes — the escapes sit in declarations (outside import territory for
  the requesting-file term) and the sibling/super arms ride the blanket
  predicate (escape presence, any position). Verified against
  RepositoryLayer :157/:199/:218/:228.
- **DeclaredCandidate / WsQANT / FEFT QCR-enrichment cells:** guards ride
  the blanket predicate; escapes in import lines and annotations still
  fire. Unchanged outcomes.
- **b3's mirror pin:** re-derived off 2a's `mirrorFor` surface to
  `JavacSourceSymbolIndex.of(context)` (on main); ONE line of
  compile-health premise per the issue's pitfall rule (discrimination
  depends on the file compiling CLEAN — the decline must read as the
  guard's, never a compile-failure artifact). Same rule for the
  DeclaredCandidate mirror pins and the WBS seam pin.
- **k432 escape twin dedupe risk:** the ResourceDefault enrichment is
  guarded at BOTH the arbiter core (MintArbitration:416) and the
  qualifier-family consult (JavacFrameworkQualifierFamilies:235, blanket).
  The sabotage probe must isolate: if removing the arbiter conjunct leaves
  the cell green, the cell pins the JFF guard instead — re-target the
  assertion to the guard that actually carries the flip, or drop the cell
  as a duplicate (the enrichment lane is then pinned by the JFF-family
  cells). Probed at RED; no vacuous twin lands (the issue's own
  interim-deadness line).

**Text-block escape discipline (derived, binding for every cell):** single
`\u0040` in test-source text blocks DECODES to `@` at test-compile time
(JLS 3.3 runs before text-block lexing) — main's k432 fixtures are plain,
not escape-bearing. Genuinely escape-bearing fixtures use raw spellings
(`\\u0061`, `\\u0050`) so the escape text lands on disk. Every cell's
fixture is probe-compiled AS JAVA under the pinned JDK (javac exit-0
receipts for the CLEAN-premise fixtures; the WBS seam pin receipts the
ERROR codes).

## 2. Probes (empirical, none by inspection)

1. Fixture compile probes: every positive-control fixture javac-compiled
   under the pinned 17.0.21.1; the CLEAN-premise cells' exit-0 receipts and
   the WBS seam's expected error code quoted in the commit message.
2. Sabotage matrix: one stash-run per GREEN pin (the named guard disabled,
   cell observed failing, guard restored) — the discrimination receipt.
3. TL12 conjunct boundary probes: explicit-import admit stays ALIVE on an
   escape-bearing file (k353c's lane); wildcard admit declines; the
   qualified contains arm's coverage via QCR unchanged; null-scanner shape
   declines (m2e); escape-free wildcard admit stays ALIVE (k353c/k353u
   regression watch).
4. WBS seam probe: verdict + reason channel at main HEAD, before and after
   the cell lands; dedupe read against the two folded* cells.
5. No scan-global diagnostic rides this slice (per-file guards only; the
   ServiceLoaderDescriptorScanner.isUnique blast radius stays nil).

## 3. Gates and loop (acceptance per the issue)

Six gates EXIT 0 (`make adapter-test`, `make java-lint` with the baseline
re-derived, `make adapter-coverage` 85% floor, `make java25-e2e`,
`make supply-chain-scan`, `make license-inventory`) — the #437 round-15
gate waiver was per-push-only and does NOT carry here. Saga-detector clean
pre-push (`saga-detector.py --diff <merge-base>..HEAD`, zero src hits
outside one-line pointers). Pre-push topology: guarantee line-trace →
parallel area reviews (fresh-context subagents: data-integrity,
scope-identity/wiring, test hygiene, finding-grounded fresh eyes) →
chained synthesis → the concurrent OCR ensemble + dedup → preemption
charter + fixture pass → push at zero NEW actionable findings
(corroboration-scoped; every HIGH probe-verified). Monotonicity keyed on
findings_new; 12-round cap; R10 per-GREEN REFACTOR gate; D2
probe-receipt dispositions. Paced bot replies (>=65s apart), never resolve
threads, never force-push, never merge.

**B-arm trial measurements** (recorded in the ephemeral iteration document,
graduated as receipt rows): owner pings (1 lead-confirmation exchange so
far), token spend per round, prose-finding rate, findings caught/missed
against the RESOLUTION-418 register.

Budget: main delta ≈15 lines; cells ≈420-480 lines — inside the issue's
~0.53k.

## 4. Residuals (receipted)

- Over-decline (benign escape declines a file's admits): BY DESIGN, never a
  false DEFINITE; closure #409. The bot re-finds the contrived-shape family
  every round — reply with the receipt, never re-litigate.
- The COMPILED_CLEAN skip-set javadoc sentence: rides #420 with the surface
  it describes (boundary receipt; flagged at ratification).
- The MME javadoc citation: 3a's (file absent on main).
- The choke-point predicate question: owner-escalated policy work (#444 row
  set), out of scope per the owner's ruling.
- The escaped-import simple-@Produces trace (unverified in 1a's harness):
  m2c is its discriminating cell; if RED contradicts the trace's premise,
  the cell wins and the trace's row is answered empirically.
