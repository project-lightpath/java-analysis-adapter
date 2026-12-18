# RESOLUTION-300 — 243-A: Parser/annotation-name layer (whitespace-qualified annotation names + text-layer hardening)

Fresh TDD build off `main` @ 293b085b, per the owner's clean-slate
ruling (2026-12-17). Nothing transplanted from #280/#309. Branch
`243-a-parser-fresh`; commits:

- `72f1fcf9`..`b779be03` — PLAN-300 written and folded through four
  adversarial plan-review rounds (10 + 8 + 9 + 6 findings; round-4
  convergence at 92%, no undeclared outcome class in the probe
  differential).
- `9ace827e` — RED_300_01: 22 fresh cells in
  `WsQualifiedAnnotationNameTest` (17 RED for their intended defect
  classes, 5 GREEN controls), plus two behavior-neutral visibility
  stubs (private→package-private: `bareQuerySpelling`,
  `clauseNames`), documented in-body.
- `4f6e7c57` — GREEN_300_01: the minimal per-site fixes.
- `39510148` — GREEN_300_02: the two e2e cells.
- `a381d210` — REVIEW_300_01: implementation-review round-1 folds
  (9 findings: 1 probe-proven BLOCKER, 2 MAJOR, 6 MINOR/NIT).

## 1. What landed

One shared fragment family in `SourceMetadataScannerState`:

- `WS_QUALIFIED_NAME` — JLS identifier classes, possessive segments,
  ws-joins bounded `{0,64}` (the `{1,127}` INJECT_FIELD precedent;
  tight dots collapse into the tail class so compact names of any
  legal length parse). Consumed by the OCCURRENCE matcher.
- `WS_QUALIFIED_NAME_ASCII` — the pre-#300 ASCII identifier classes
  with only the ws-joins and possessive segments gained. Consumed by
  the strips and every discovery arm (METHOD, INJECT_FIELD, TL11
  constructor, TL15 initializer, FIS, RL02/RL03, the clause strip).
- `ANNOTATION_OCCURRENCE` + post-match normalized comparison —
  `TextLayer09.annotationOccurrences` matches the COMPLETE annotation
  name and admits iff `normalized.equals(target) ||
  normalized.endsWith("." + target)`: the boundary is STRUCTURAL
  (`@demo.Vetoed.Other`, `@ jakarta . x . Vetoed . More`,
  `@Vetoed$Other`, `@Vetoed. other` never inner-match), truncated
  (past-bound), malformed (`a..b`, `a.1b`), and dangling-dot
  (`@Named .`) matches decline.
- `ANNOTATION_NAME_CAPTURE` — ASCII lead/word class kept (the
  `$`-truncated and Unicode-lead captures keep their pre-#300 shapes
  and the JFQF `asciiPrefix` correction), `@\s*` gained
  (REVIEW_300_01 finding 3).
- `normalizedAnnotationCapture` — the validity (every
  dot-separated segment starts with an identifier start character) +
  continuation (past-bound `\s*\.\s*` + identifier-part) decline rule
  shared by every name-consuming site.
- `classLiteralName` — the maximal-possessive CLASS_LITERAL
  post-check (`endswith .class`, malformed names decline).

Mirror identity (contract item 7): `captureMatches` pairs QUALIFIED
captures by full canonical name only (no `endsWith`, no `asciiPrefix`
fallback; the dead simple-arm `endsWith` removed in REVIEW_300_01);
a declined occurrence leaves its mirror in `remaining`, which
declines the whole site — the codebase's existing
one-correlation-verdict-per-block boundary (JFQF:63-75).

The three-tier qualified keying (PLAN-300 §4.1 as corrected by §9):
the guarded Spring-bean check runs on the recovered simple key at
main's exact position for EVERY capture; a foreign/unknown qualified
capture mints NOTHING for a NON_QUALIFIER simple suffix (tier 1,
parity) and otherwise its FULL normalized name (tier 3 — the
simple-suffix fabrication `@missing.Named("a")` → `Named:a` is
forbidden); a canonical-known qualified spelling falls through to
main's arms unchanged (tier 2). `parseAnnotation` normalizes the
capture before `simpleName` keying (spaced suffixes carried a leading
space pre-fix).

Throws arms: `State.METHOD` and `TextLayer11` constructor extraction
accept every whitespace spelling after `throws` (`\s+`);
`FrameworkInjectionScanning` already did. Import extractors
(TL05/TL06) are maximal-possessive with post-checked suffixes
(REVIEW_300_01 finding 1's redesign: a required dotted suffix cannot
combine with possessive tails). `bareQuerySpelling` rides the
occurrence matcher (`@ Query` admits like `@Query`; qualified
spellings never equal the bare key).

## 2. Declared compact deltas (complete list)

Per PLAN-300 §4.2 as extended by §9/REVIEW_300_01:

- (i) QUALIFIED captures pair mirrors by canonical equality only —
  `example.Named` no longer consumes a `jakarta.inject.Named` mirror
  through `endsWith` (decline where it used to fabricate).
- (ii) Foreign/unknown qualified captures abstain from the
  simple-suffix trigger tables: `@missing.Named("a")` mints only
  `missing.Named`; user-defined qualified qualifiers keep their
  family spelled FULLY (`@com.acme.Qual` → `com.acme.Qual`, was
  `Qual`); foreign-qualified `Resource`/`Bean` value arms decline
  (on main the simple-suffix key minted `Resource:x` / bean-name
  families — REVIEW_300_01 finding 2, pinned by its own cell).
  Round-5 extension (CR-18, the bot's own rule): a SIMPLE `@Resource`
  counts for the default-name enrichment only when its single-type
  import binds it to `jakarta.annotation.Resource` /
  `javax.annotation.Resource` — unbound and lookalike-bound simple
  spellings decline (decline-direction; a wildcard-bound simple
  spelling also declines — the single-type rule mirrors the Spring
  guard family's arm-2 semantics, documented residual).
- (iv) Trailing-dot/continuation shapes decline instead of
  inner-matching.
- (v) ws-qualified and continuation shapes strip javac-correctly; the
  javac parameter-repair seam's post-GREEN state (ws-qualified
  annotations consumed by the strip → no repair) is pinned.
- (iii) CANCELLED — `$`-captures stay truncated everywhere except the
  occurrence matcher, which carries the identifier-boundary contract
  item by full-name matching.

SIMPLE spellings are byte-identical (R14 twins); every delta is
decline/fabrication-removal direction or identity-precision.

## 3. The $-split residual (GREEN-run discovery)

The strips and discovery arms keep the pre-#309 ASCII identifier
classes because the suite pins `$`-truncated strip semantics as
load-bearing: `JavacResolverAccuracyTest:202` keeps `String@$Ann[]`
(a `$`-lead annotation must NOT be stripped from a parameter type —
the javac path is authoritative for `$`-shapes) and
`JavacFrameworkAnnotationMigrationTest:1014-1030` keeps
`@Named$k("y")` fields undiscoverable through INJECT_FIELD. The
`$`-boundary contract item ("never inner-match") is therefore carried
by the OCCURRENCE matcher alone; the strips' truncation is the
documented residual (PLAN-300 §9.1).

## 4. PLAN-300 §4.4 census disposition (REVIEW_300_01 finding 8)

Every existing cell the deltas touch was exercised by the full-suite
green runs (adapter-test zero failures after GREEN_300_01 and after
REVIEW_300_01) and each stayed green through the mechanism the plan
predicted:

- `JavacSymbolIndexDefaultOnTest:131/144/158/176` — qualified
  lookalike exclusions: green through the guarded `:238` check at
  main's position (simple key).
- `JavacSymbolIndexDefaultOnTest:201` — QUALIFIED spellings
  (`@demo.Qualifier("custom")`, `@demo.Named("custom")`) with
  DECLARED fixture annotations: green through the canonical-equality
  mirror arm.
- `JavaAnalysisAdapterTest:3630-3664` — the textual-scanner lookalike
  + fully-qualified Value decoy asserting `Qualifier:fast`: green
  (the guarded arm suppresses the lookalike; the decoy stays masked).
- `JavaAnalysisAdapterTest:563-651`, `:3258-4009` — the compact
  `@demo.X` / `@jakarta.*` lookalike and canonical e2e cells: green
  (tier-2 fall-through preserves main's compact-qualified behavior).
- `JavacResolverFixtureCatalog:98/:106` (`@demo.Outer.Inner`,
  `@missing.Route`), `JavacSourceSymbolIndexTest:248`
  (`@demo.Marker.Inner`), and the five e2e lookalike fixtures
  (`consume-event-lookalikes`,
  `transactional-event-listener-coexistence`,
  `message-mapping-controller-gate`,
  `handler-lookalike-class-listener`, `sqs-listener-lookalike`):
  green — continuation shapes decline at the occurrence arm;
  foreign-qualified shapes abstain by the tier rule.
- `JavacFrameworkAnnotationMigrationTest:1014-1030` (`@Named$k`):
  green (delta (iii) cancelled).

No existing test was edited.

## 5. Adversarial review loop

- Plan: four rounds (fresh subagent each), folded to convergence —
  round 4: internal consistency clean, no undeclared outcome class,
  census spot-checks pass, confidence 92%.
- Implementation: round 1 (9 findings: the probe-proven tight-dot
  hang in the four non-possessive widened patterns — killed at 20s,
  the fix probe-verified at 0ms; the capture `@\s*` gap; the
  foreign-qualified Resource/Bean delta; plan/javadoc/refactor/
  repair-seam/census/typo minors), all folded in `a381d210`; round 2
  convergence pass verified EVERY fold by run (hang probes 1-17ms,
  correctness matrix, REFACTOR behavioral probes, proxy-interfaces
  outcome-equivalence, §9-vs-code audit) — READY, confidence 95%,
  no BLOCKER, no MAJOR; two NITs folded (line-cite drift, an
  over-loose hang-probe disjunction tightened). One declared
  decline-direction delta the round-2 probes surfaced: `a..class`
  now mints nothing (main's old pattern minted the malformed
  `a.`) — the R15 malformed-decline class.
- One e2e sizing correction: the 4000-ws-join hostile file makes the
  ADVISORY JAVAC compile need ~4-6GB (green at -Xmx6g in 15s, OOM at
  the parallel lane's 1.5GB slot budget) — a javac lane-budget
  property, not a property of the regex layer under test; the e2e
  cell right-sized to 200 ws-joins (3x above the `{0,64}` bound, the
  truncation-decline still runs through the full scan) and the
  contract's ~4000-segment probe stays pinned at the pattern level
  (3ms, `stackSafetyBoundedJoinsComplete`).
- One CI fold (first push): the validity check was a regex whose
  `(?:\.Y[\p*]*)*` group recurses ~6 frames per segment — the
  collapsing-tail design admits arbitrarily many TIGHT segments, so
  a 2000-dot name StackOverflowError'd CI's 1MB parallel-worker
  stacks (green locally on big-stack threads). Replaced with an
  ITERATIVE segment walker (`isValidQualifiedName`); the
  stack-safety cell gained the direct 4000-segment regression pin.

## 6. Gates (EVIDENCE)

- `make adapter-test`: zero failures across all three executions
  (default + large + sootup) — run green after GREEN_300_01 and again
  after REVIEW_300_01 (2232 + large + 334).
- `make java-lint`: PASS (0 new findings; 2 baseline findings
  resolved by the change).
- `make adapter-coverage`: met the floor after the final folds — "All
  coverage checks have been met" (479-class bundle under JDK 17, the
  java25 execution appending to the same exec with the class-id
  digest guards clean; run at HEAD `3449a830`). The merge-blocking CI
  lane re-runs it on push.

## 7. Residuals

- Whitespace inside a simple name is not (and cannot be) a join
  (`@Fo o` is two tokens; the #250 probe stands).
- Non-ASCII-LEAD annotation names stay outside the textual CAPTURE
  family (the mirror `asciiPrefix` correction is the only path);
  strips/discovery arms stay ASCII for suite-pinned `$`/Unicode
  parity (§3 above) — Unicode-named annotations gain nothing at the
  strips, exactly as pre-#300.
- The tail classes accept malformed segments (`a..b`, `a.1b`) as
  matches; they mint no fact (R15) — the textual layer is not a
  parser.
- Above-bound legal shapes (>64 ws-joins) stop mid-name and are
  declined at the name-consuming sites — fail closed, pinned by R13.
- Mixed-spelling qualifier joins: tier 3 spells unknown-qualified
  families FULLY while mirror-side and simple-spelling families mint
  SIMPLE names (`qualifierEquals` is String equality) — an injection
  point `@com.acme.Qual` no longer joins a candidate spelled `@Qual`
  / mirror-derived. Decline-direction, consistent with contract item
  7's abstention; re-joining mixed spellings is follow-up scope.
- `TextLayer06.CACHEABLE_PACKAGE` and the `hasOnDemandImport`
  non-cached fallback arm stay as-is (the fallback already handles
  `$`/Unicode exactly).
- The ws-qualified IMPORT family (`import demo . Carrier;`) is now
  visible to canonical import resolution; import-ON-DEMAND consumers
  that build package-name strings by concatenation (e.g.
  `queryAnnotated`'s `masked.contains("import " + packageName + ".*;")`
  at SourceMetadataScannerRepositoryLayer:164) still see only compact
  wildcard spellings — the ws-qualified wildcard import is invisible
  to that exact-text check (decline-direction miss, the pre-#300
  behavior preserved; same class as the family ledger, follow-up
  candidate).
- **CodeRabbit PR-#325 round-2 fresh-eyes receipts (pre-existing
  sibling family, NOT #300 scope)**: the dot-before-whitespace join
  defect class also sits in the RECEIVER-join patterns —
  `CHAINED_CLASS_LITERAL_RECEIVER` (State) and the
  `RegistrationCallSiteTextualScanning.CLASS_LITERAL_ARGUMENT` /
  `JavacReflectionArguments` family eat a trailing dot into their name
  classes, so `Foo. class`-shaped spaced receivers are invisible
  (decline-direction, pre-#300, receipted to the family ledger per the
  RESOLUTION-250 §10.3 convention; the #300 fix family covers
  ANNOTATION names, not receivers).
- **Identifier-ignorable placement residual (CR-6)**: the ASCII capture
  class stops at a mid-name ignorable control (`@Na\u0000med` captures
  `Na` — under-mint, safe direction); trailing placement is handled
  everywhere (normalize + cursor skip), and the occurrence matcher's
  JLS classes consume mid-name ignorables whole.
- **The `$`-truncated strips residual (CR-22, owner ruling 2026-12-18
  on the CodeRabbit pre-merge Linked-Issues check): WAIVED WITH
  DEFERRAL** — the owner's rule turns on real-world frequency;
  source-level `$`-named annotations are vanishingly rare in Spring
  Boot/Quarkus application code (`$` marks binary names; source
  spellings use `Outer.Inner`), so full identifier-boundary support in
  the strips/discovery arms is deferred to #332. The boundary is
  carried by the occurrence matcher; the two suite-pinned cells
  (`String@$Ann[]` retention, `@Named$k("y")` undiscoverability) stay
  green unchanged.
- **The >31 same-line annotation prefix residual (CR-7, owner ruling
  2026-12-17 on PR #325 thread 4969695889): WAIVED** — the
  {0,31}/{1,31} caps keep the accumulated ws-join stack bounded (the
  bot's own 20×60 probe); above the cap the declaration is
  undiscoverable, fail-closed, decline-direction. Newline-separated
  shapes restart anchor-generically (pinned, 40-annotation). The
  iterative-locator improvement is tracked in #330.
- **Textual-path rejected captures (CR-2 sibling)**:
  `TextLayer18.qualifierNames` keeps the per-occurrence `continue` (the
  textual path has no site-abstention channel); the JFQF path — the
  seam the finding named — declines the site.
