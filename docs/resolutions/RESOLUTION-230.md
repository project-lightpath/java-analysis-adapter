# RESOLUTION-230 — java25 execution in the coverage denominator

Issue: #230. Plan: `docs/plans/PLAN-230.md`. Commits on
`issue-230-coverage-java25`: GREEN_1 (pom agent + comments), GREEN_2
(Makefile armed phase + guards; script comments), DOCS_1 (AGENTS + plan),
EVIDENCE_1 (this record).

## What changed

- `pom.xml`: `java25-test` argLine carries `${jacoco.agent}` (empty property
  in plain runs — `make adapter-test` / `make java25-e2e` behavior
  unchanged, sootup-test precedent). Execution and jacoco-plugin comments
  rewritten in the same change.
- `Makefile`, `make adapter-coverage`: after the 17-pinned `mvn test`, a
  subshell bootstraps the digest-pinned JDK 25 and runs the java25
  execution with the same `-Djacoco.agent=...destfile=target/jacoco.exec`
  (append-merge). Fail-closed guards: `-Dmaven.main.skip=true` (log shows
  "Not compiling main sources") plus a before/after cksum digest of
  `target/classes` (a JDK-25 recompile changes class-ids, orphans the
  17-pinned sessions, and exits 1). Skip pins mirror `make java25-e2e`
  (RESOLUTION-190 probe E). The phase exit folds into the final gate.
- Comments: `java25-e2e` header, `adapter-coverage` recipe comment
  (incl. the widened local `target/` occupancy — RESOLUTION-190:57-61
  residual, CI unaffected: separate jobs), `bootstrap-jdk25.sh` header
  (the pin is measurement-relevant since #230).
- `AGENTS.md`: adapter-coverage paragraph — mixed-JVM bundle, both JDK
  digests pinned (#64), guards, union-merge monotonicity.

## Owner decisions (2026-12-10)

Mixed bundle (append to one exec; no separate java25 gate) · keep 0.85,
investigate any drop (analytically safe: union merge is monotone) ·
measure CI wall-time, bump only if needed.

## Evidence receipts (all on `ef49c44a`+GREEN, 2026-12-10, local arm64)

- **E2 unarmed baseline** (pre-change recipe, same HEAD): BUILD SUCCESS.
  Bundle LINE: covered 15,182 / missed 1,170 = **92.8449%**; floor check
  PASS. exec 415,373 bytes.
- **Spike (C3)**: JaCoCo 0.8.13 agent as javaagent on Temurin 25.0.5.1+2,
  14 java25 tests, 0 failures, standalone exec 231,815 bytes.
- **E1 armed run** (new recipe): BUILD SUCCESS in 578 s wall vs 574 s
  unarmed. Bundle LINE: covered 15,182 / missed 1,170 = **92.8449%**,
  floor check PASS. exec **647,253 bytes** (+231,880, matching the
  standalone spike exec size to 0.03% — an empty session header would be
  a few hundred bytes; the java25 probe data demonstrably merged).
  `surefire-reports-java25/` repopulated in-lane (14 tests). Guards:
  "Not compiling main sources" logged; classes digest unchanged; phase
  exit 0.
- **Contribution disposition:** armed CSV totals are byte-identical to
  unarmed. This is the expected union outcome — the java25 tests
  exercise production lines the 17-pinned lanes already cover (the issue
  itself: "nothing in the denominator is dark today"). NOT treated as
  silent-inert; the merge chain is closed by three receipts:
  1. the exec-byte delta (E1: 415,373 → 647,253 bytes, ≈ the full
     standalone spike probe size for the same tests);
  2. the repopulated in-lane reports (14 tests) and the classes digest
     guard (unchanged class-ids → the report consumed the merged exec,
     and armed < unarmed is impossible);
  3. **the java25 session's own probe data, dumped with the pinned
     JaCoCo 0.8.13 CLI (`execinfo`) on the E1″ exec** (CodeRabbit PR
     finding, addressed in EVIDENCE_4): the final session
     (`jgil-mac-ffb8c098`, 09:47:20–09:47:31 — the java25 fork's
     duration in the log timeline, after the phase-1 sessions) records
     **186 production classes with 3,852 probe hits of 13,750 probes**,
     including `Java25ResolverObservationHarness` 189/241,
     `CompactSourceFileDetection` 32/45,
     `SourceMetadataScannerReflectionLayer04` 1/79. Production probe
     data recorded by the JDK-25 agent is therefore present in the same
     `target/jacoco.exec` the report step read (receipt:
     `/tmp/execinfo-230.txt` excerpt below); with unchanged class-ids
     the BUNDLE counter unions it, which is why the totals could only
     stay equal or grow — they stayed equal, consistent with the issue's
     "nothing dark today" prediction, not with data loss.
- **E1′ (GREEN_3 re-run, after impl review round 1):** BUILD SUCCESS,
  593 s wall; identical bundle totals (92.8449%) and exec 647,254 bytes
  (E1: 647,253 — ±1-byte session-stamp variance) — the added visibility
  and digest-prefix guards are inert on the pass path, as designed.
  Measured on the pre-rebase tree (844312ef); post-rebase validation is
  E1″ below. Log: `/tmp/adapter-coverage-armed2-230.log`.
- **E1″ (post-rebase, final tree):** BUILD SUCCESS, 441 s wall; bundle
  LINE covered 15,202 / missed 1,168 = **92.8650%**, floor check PASS
  (totals moved from E1′'s 15,182/1,170 because #225's scan-global
  diagnostic added production code — different denominator, not a
  measurement drift; both run far above the 0.85 floor). exec 647,459
  bytes; `surefire-reports-java25/` repopulated in-lane, 14 tests / 0
  failures / 0 skipped; guards inert on the pass path. This is the
  receipt measured on the tree CI will actually merge.
- **E4″ (post-rebase, final tree):** `make adapter-test` exit 0, zero
  failures; `make java-lint` exit 0, production run under pinned
  Temurin 17.0.21.1, "java lint gate: PASS".
- **E4 no-regression:** `make adapter-test` exit 0 (zero failures);
  `make java-lint` exit 0 — production run under pinned Temurin
  17.0.21.1, "java lint gate: PASS", no findings outside baseline.
  (Measured pre-GREEN_3/pre-rebase; revalidated on the final tree — see
  E1″/E4″.)
- **E3 CI wall-time:** local delta +4 s on an 9-minute CI job with a
  30-minute timeout; no timeout change made. Watch the PR's
  adapter-coverage job; revisit only if it approaches the limit.

## Floor disposition

0.85 retained. Both measurements sit at 92.84%, far above the floor; the
union-monotonicity argument (armed ≥ unarmed, given the guards) means
adding java25 data cannot lower the ratio, so the pre-change floor
derivation stays valid. No re-baseline needed (owner decision
consistency: no drop to investigate).

## Review dispositions (adversarial plan review round 1)

- F1 (pom comments false in tree): addressed — both rewritten in the same
  change-set; the pom comment and the armed-lane wiring landed together
  (GREEN_1 comment describes GREEN_2's recipe; deliberate two-commit
  sequence within one merged change, so no post-merge state is false).
- F2 (missing doc rewrites): addressed — `java25-e2e` header and
  `bootstrap-jdk25.sh` header added to the change set (GREEN_2).
- F3 (passive taint mitigation): addressed — mechanical guard
  (`-Dmaven.main.skip` + digest) in GREEN_2; E1 shows it live.
- F4 (skip pins omitted from plan command): addressed in PLAN and Makefile.
- F5 (target/ race widened): recorded in the recipe comment and here;
  shared-lock follow-up is an owner decision, not this change.

## Measurement convention (round-3 review)

Appendix — java25-session excerpt from `jacococli execinfo target/jacoco.exec`
(E1″ exec, pinned JaCoCo 0.8.13 CLI, run under the pinned JDK 17):

```
Session "jgil-mac-ffb8c098": Thu Dec 10 09:47:20 EST 2026 - Thu Dec 10 09:47:31 EST 2026
49e4eb9bb6f36169   236 of  277   com/projectlightpath/analysis/java/Java25EndToEndTest
5a6ff9267d3a94a5     3 of    6   com/projectlightpath/analysis/java/Java25EndToEndTest$Launch
db9971f6838262c6   189 of  241   com/projectlightpath/analysis/java/Java25ResolverObservationHarness
141d1220314e9c8c    32 of   45   com/projectlightpath/analysis/java/CompactSourceFileDetection
f38fa129b9777bd5     1 of   79   com/projectlightpath/analysis/java/SourceMetadataScannerReflectionLayer04
```

Session totals over its class table: 186 `com/projectlightpath/analysis/java/`
classes, 3,852 probe hits of 13,750 probes. The session dump begins after the
phase-1 sessions in the file (append order) and its wall-clock window matches
the java25 fork in the lane log.


The totals recorded in E1/E1′/E1″/E2 are the all-classes REPORT bundle
from `jacoco.csv` (every class row), the same convention as prior floor
receipts (#75, #224's 92.69%). The floor-enforced BUNDLE differs by the
check goal's `ManualAnalysisMain` exclusion (CSV row: 15 missed / 57
covered): on the final tree the enforced ratio is (15,202−57) covered /
((15,202−57)+(1,168−15)) missed = 15,145/16,298 = **92.9255%**. Both sit far above 0.85; the recorded
numbers are the report-denominator convention, so a future drop
analyzed against them reads ~0.06 pt low relative to the enforced ratio
— noted here rather than re-baselining the convention mid-issue.

## Residuals / follow-ups

- `make java25-e2e` still holds no build lock (pre-existing,
  RESOLUTION-190); its overlap window with `adapter-coverage` is now
  longer. CI unaffected (ci.yml runs them as separate jobs).
- The digest guard protects `target/classes` only; `target/test-classes`
  may recompile under the JDK-25 phase (probe: harmless — the report
  scope is main classes only; verified: zero `*Test` entries in
  jacoco.csv, 407 class rows).
- CI wall-time to be confirmed on the PR pipeline before merge (E3).

## Implementation review round 1 — dispositions

- **F1 (MAJOR) — no zero-visibility guard on the armed java25 phase:**
  accepted. The recipe now requires, after the phase, fresh
  `TEST-*.xml` under `target/surefire-reports-java25` with
  `tests > skipped > 0`-style execution (tests > 0 AND tests > skipped);
  a skipped/zero-test/inert phase fails the lane with a diagnostic. The
  pom's visibility-guard comment (pom:149) was corrected in the same
  change: E1's log proves surefire exits green on a group-filtered
  zero-test execution, so the native `failIfNoTests` pin does not carry
  the skipped/all-skipped case — the Makefile check does.
- **F2 (MINOR) — digest-before `&&` aborts unprefixed:** accepted. The
  recipe now fail-closes with a lane-prefixed diagnostic when
  `target/classes` is absent or empty (which also removes a
  GNU-vs-BSD `xargs` empty-input hazard: GNU xargs would run a bare
  `cksum` reading stdin), and only then computes the digest.
- **F3 (MINOR) — resolution F1 wording overstated:** accepted, reworded
  above (GREEN_1's comment described GREEN_2's recipe — same change-set,
  two commits).
- **F6 (INFO, optional strengthening):** recorded here — per-class CSV
  diff and an exec session dump by name would be a still-stronger
  receipt than the exec-byte-delta + in-lane-reports proof E1 uses; not
  run (the unarmed CSV was overwritten by the armed run in the one
  worktree; regenerating it costs a full lane run and E1's evidence
  already disambiguates: the digest guard eliminates the orphaning
  explanation, leaving union-no-new-lines as the only reading).
