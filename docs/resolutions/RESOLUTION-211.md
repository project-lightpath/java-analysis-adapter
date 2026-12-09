# RESOLUTION-211 — TextLayer core endgame (slice 5 of #197) review dispositions

Issue: project-lightpath/java-analysis-adapter#211. Branch
`openchamber/textlayer-core-211-neon-forest`, implemented on
post-slice-3/4 main (rebased through aa0210b3 = PR #215 slice 4,
8a06f913 = PR #216 slice 3).

Commits: PLAN_211_01 (a7db1722 post-rebase), REVIEW_211_plan_01..04
(plan-review rounds 1-4 folded; round 5 converged with NO NEW
ADDRESSABLE FINDINGS), RED_211_01 (9255f1ed), GREEN_211_01 (3e0c0a80),
REFACTOR_211_01 (bdac7aa5), GREEN_211_02 (409364b0), EVIDENCE_211_01
(69ba4ae7), REVIEW_211_01 + RED_211_02 (2cf7f0f3), GREEN_211_03
(ef4b6e7d), REVIEW_211_02 (this record).

## Plan-review rounds (findings folded into PLAN-211)

1. **Round 1 (4 findings).** BLOCKER: the member_absent local-class
   premise was false (local classes carry ordinal `$N` spellings and
   the index records local ClassTrees, so `multi_type_file` abstains
   before the group lookup) → §3.2 redesignated owner-conditioned and
   protective; R3a records the local-class boundary. MAJOR:
   `member_absent` fires on owner-key misses (no owner-resolution
   check in `correlatedWithIndex`) → the launch-arm owner discipline
   precondition + the owner-miss protection cell. MAJOR: the R1
   harm-direction derivation ("a wrong match is not constructible")
   was falsified for textual renderings (a wrong rendering can equal
   a sibling's true descriptor; metadata rows are user-supplied) →
   defect class corrected, descriptor-cap recorded as follow-up
   candidate. MINOR: cell-2 fixture file layout.
2. **Round 2 (2 findings).** BLOCKER: the in-file-set multi-level
   String-shadow retire premise was FALSIFIED by probe — the ladder's
   `inheritedMemberTypeCandidates` is a transitive BFS with no depth
   escape (S4 receipts P1/P1b/Q1/Q2) → §1 re-scoped (the classic flip
   is javac-primary/protective; the fact-level repair is the advisory
   lane), cell 2 re-targeted at the out-of-file-set classpath
   superclass escape. MINOR: §3.3 nested-chain verification made
   per-answer fallback against the advisory index's degradation-code
   model. Confidence re-scored 0.82 → 0.80 → 0.78.
3. **Round 3 (5 findings, word-level).** Cell-8 ID-stability
   reworded to surviving-facts semantics (the flag-off golden emits
   what flag-on declines); R3 re-worded to the one surviving escape;
   cross-references fixed; constructibility notes added to cells 3
   and 6. Also verified: the classpath fixture is constructible in
   the existing scaffolding (`AnalysisContext.Builder` application
   classes + the JavacInjectionContractMigrationTest D8 precedent).
4. **Round 4 (2 findings, word-level).** RESOLUTION_211_01 added to
   §10 (AC-5); §3.4 citation fix. Round 5: NO NEW ADDRESSABLE
   FINDINGS — the plan converged.

## Implementation and implementation-review rounds

**RED_211_01.** 8 cells, 4 failing exactly as predicted: the
classpath-superclass String shadow EMITTED a wrong classic main
flag-on (the retire premise probe-confirmed at business level), the
escape-spelled parameter main was LOST (recovery), the advisory
lookup silently missed the escape-packaged type, and the
escape-spelled nested chain read unverified. Controls green
(plain-main byte-identity, owner-miss protection, local-class R3a
attribution, fact-ID stability). Measured addition per §7 cell-4's
degradation note: no owner-resolved member_absent false attribution
is constructible, so §3.2 stayed protective-only and the
escape-parameter recovery cell carries the correlated-shape
channel's fact-level delta.

**GREEN_211_01.** The classic-main gate (correlated member's
canonical shape decides; javac-not-classic routes straight to the
launch arm without consulting the #186 ladder — the first GREEN
draft fell through to the ladder on correlated-not-classic and was
corrected WITHIN GREEN before commit, disclosed in the message) and
the advisory javac-first lookup. ONE sanctioned pin edit
(AdvisoryTypeLookupTest A10, `secondaryTopLevelTypeIsInvisible` →
`secondaryTopLevelTypeResolvesFromTheIndex`): the envelope pin
recorded the walk's one-key-per-file LIMITATION; the javac-first
lookup deliberately denotes secondary top-level types — the same
silent-miss class the escape-package recovery repairs — with site
truth still walk-supplied.

**REFACTOR_211_01.** The orphaned `SourceMetadataScannerState
.ConstructorInfo` deleted (zero references; the #62-era leftover).
PMD-forced extraction (the GREEN head carried GodClass +
CognitiveComplexity=20, disclosed): `JavacMainMethodGate` with the
`Verdict` enum; `mainMethods` reduced to the loop with
`addMainCandidate`/`addLaunchProtocolMain` — behavior identical,
placement per the #94 precedent. Post-slice-3/4 deletion audit: no
other dead textual arms (slices 3-4 left no stranded callers on
this slice's scoped seams).

**GREEN_211_02 (the coverage-lane defect).** The adapter-coverage
lane (pinned Temurin 17.0.21.1) exposed what the ambient-JDK
adapter-test lane could not: `Inputs.clampedRelease` compiles a
release-25 estate with `--release 17` when the runtime feature is
lower, and the CLAMPED javac resolves names differently than the
estate's release — on j28g (probe-instrumented), the clamp made the
compact unit's implicit `String` class shadow `App.main`'s parameter
(`parameterTypes=[String[]]`) where javac-25, the pin's probed
truth, resolves `java.lang.String[]` — so the gate's NOT_CLASSIC
verdict fired on a release-divergent canonical answer. RED evidence:
the existing j28g pin failed deterministically under the coverage
lane and passed in isolation under the ambient JDK. Fix: a
release-clamped index carries no provable opinion for the shape
verdict — UNDECIDED, ladder keeps the authority (the safe direction
per AGENTS).

**Implementation-review round 1 (REVIEW_211_01 / RED_211_02 /
GREEN_211_03).** The round verified clean: the TDD chain (no RED-cell
rewrites; the A10 edit within sanction), the clamp-guard ordering,
the member_absent conditioning (every abstention path re-derived),
byte-stability (verbatim fact-record moves), the deletion. ONE
addressable MINOR: the release-clamp abstention was not applied to
the advisory lane's javac-first answers (`AdvisoryTypeLookup` gated
only on `buildFailed()`; `release_clamped` is a degradation, not a
failure). Fixed red-first: cell 9
(`releaseClampedAdvisoryIndexKeepsTheTextualLookup`,
assumption-gated on runtime < 25 so it executes under the pinned-JDK
coverage lane and skips under a runtime that compiles the estate
natively) measured red under Temurin 17, then GREEN_211_03 skips the
javac-first block on a clamp row. Three INFO residuals recorded:

- **INFO-1:** the LAUNCH arm consumes clamped-index shapes today
  (pre-existing, pinned green under the JDK-17 coverage lane, out of
  this slice's scope — recorded here to avoid rediscovery; the gate
  is the first consumer where a clamped shape would FLIP a ladder
  emission, hence the guard there).
- **INFO-2 (theoretical):** a DECLINE returns before the launch arm;
  constructible only via an arity divergence that
  `comment_corrupted_parameters` abstains before `member_absent` —
  not constructible (RED-measured).
- **INFO-3 (defensive):** `resolveFromIndex` can shape-wise return a
  zero-site answer if every entry's walked join missed; not
  constructible (the site map keys exactly the extraction's unit
  paths).

**Implementation-review round 2.** Verdict: NO NEW ADDRESSABLE
FINDINGS — the round-1 fix verified (the skip covers
failed-index-with-clamp; the assumption-gated cell executes under
JDK-17 runs and skips under newer runtimes; the index-wide clamp
skip is broader than a per-group check but is the safe direction —
it degrades to the pre-#211 textual path), and a fresh full pass
(Verdict consumers, addMainCandidate control-flow parity,
resolveFromIndex branches, slice-3/4 interaction surfaces,
AGENTS contract) produced no findings.

## Deliberate decisions recorded

- **The descriptor-ladder textual completions are NOT flipped**
  (PLAN-211 §5-R1): the S1 crude fail-close broke 12 pins across 5
  classes INCLUDING the #62 evidence pins (by candidate LOSS), and
  the completions are the pinned fail-closed alternative to wrong
  canonical attribution. The corrected defect class (wrong-row
  attribution via sibling-overload rendering collisions on
  user-supplied metadata rows) is recorded with the targeted cure —
  an exact-selection certainty cap when the selection rested on a
  textual-on-decline descriptor match — as a FOLLOW-UP CANDIDATE
  (the PLAN-202 §5-R3 → slice-3 precedent; needs its own
  blast-radius measurement).
- **`JvmBinaryNames` and the textual discovery pipeline stay**
  (R2/R5): index-first where the index speaks, abstention-heavy
  where it cannot; discovery is candidate generation, not an answer.
- **The retained boundary is untouched:**
  `ServiceLoaderSourceMasker`/`ServiceLoaderCallSiteSource` are
  position correlation only (FLPATH-5142), verified decoupled.
- **Byte-stable fact IDs:** no fact identity changed — the classic
  gate decides eligibility only, the `classicMain` record is verbatim,
  and producer/proxy identities stay textual-dialect-derived (the
  #41 dedicated-namespace rationale; no new namespace needed because
  no spelling changed). Pinned by cells 1 and 8.
- **Local-class classic mains keep today's attribution** (R3a):
  whether the launcher can run `pkg.Outer$NLocal` is unproven; no
  flip without a wrongness proof.

## Gates

Final head (GREEN_211_03, ef4b6e7d): `make adapter-test` BUILD
SUCCESS (1246 default + 1 large-archive + 213 sootup executions,
zero failures, e2e 86/86 inside; `JavacResolverAccuracyTest` green —
the frozen record and its guard untouched); `make java-lint` PASS
(0 new findings, 1 baseline resolved); `make e2e-test` BUILD
SUCCESS; `make adapter-coverage` PASS under the pinned Temurin
17.0.21.1 — test run zero failures (cell 9 executes there) AND the
JaCoCo-native 85.0 line floor met; bundle line coverage 87.33%
(config/coverage-floor.json unchanged). Changed-class line coverage:
JavacMainMethodGate 94.4%, AdvisoryTypeLookup 95.4%,
FrameworkMainMethodScanning 92.9%.
