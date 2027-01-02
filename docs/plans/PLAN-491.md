# PLAN-491 — deslop time-in-test: disposition the four flagged clock uses

Issue: #491 (size S, technical debt). Base: origin/main at 028a64b1 (verified merge-base; the branch was cut after #497 landed).
Spec source: deslop-please 0.3.0 `time-in-test` findings on main (4 sites).

## Requirements

For every flagged site, decide: is the clock the thing under test
(by-design measurement) or a timing guess waiting on an interface the
code lacks (fix)? Every site gets a verdict with an empirical receipt;
verdicts close this issue, they do not mutate the adapter's behavior.

## Site verdicts

### S1 — `AnalysisManifestTest::write` (AnalysisManifestTest.java:405)
`System.nanoTime()` is a unique-name generator for a temp manifest
file, not a timing guess. Verdict: FIX. Replace with
`Files.createTempFile(temp, "manifest-", ".json")` — same directory,
same `.json` suffix, and GUARANTEED uniqueness (the current nanoTime
scheme can collide on coarse clocks; `bothR1Relationships` calls
write() four times in one cell). Receipt: all 19 call sites
(AnalysisManifestTest.java:33,63,84,95,105,112,126,141,156,165,178,
206,226,246,264,287,304,322,339) pass the returned path straight to
`AnalysisManifest.load` / assert throws; none depend on the filename
shape; no test globs or counts files in the @TempDir; @TempDir
cleanup is recursive (find_referencing_symbols enumeration +
plan-review sweep, 2027-01-01).

### S2 — `JavacResolverAccuracyHarness::measure` (:161,:168,:180)
Elapsed-time and peak-heap measurement of the resolver — the clock IS
the thing under measurement (the harness compares fresh runs against
the committed `JavacResolverAccuracyTest` baseline). The `Thread.sleep`
is the heap-sampler's 5ms cadence, not a wait-for-condition; the
awaited work is synchronous (`action.get()` at :179). Verdict:
BY-DESIGN, no change.

### S3 — `SeekableZipBoundednessProbe::main` (:35,:44,:49)
A CLI probe printing scanMs and peakUsed for boundedness evidence.
Same measurement-harness shape as S2; the scan is synchronous and
inline (`scan(...)` at :47). Verdict: BY-DESIGN, no change.

### S4 — `WsQualifiedAnnotationNameTest::malformedImportLinesFailClosedAndStayVisible` (:984,:988,:994,:997)
`trimDuration + collapseDuration < 5_000_000_000L` is a
complexity-class guard pinning the manual-linear-scan fix for the
quadratic regex (in-thread receipt: round-3 thread 4995333739);
`@Timeout(30)` independently guards hangs. Probe receipt (scratch program, same package, outside the tree,
2027-01-01; inputs are the cell's own 100k-space constructions —
`import a` + 100_000 spaces + `@;` (trim) and `import a` +
100_000 spaces + `z;` (collapse); a=entry-count of the trim input
(0 — fail-closed empty), b=entry-count of the collapse input
(1 — retained whole), matching the cell's exact-entry asserts):

```
round 1: trimMs=42.94 collapseMs=10.88 sumMs=53.82 (bound=5000ms, sizes a=0 b=1)
round 2: trimMs=18.09 collapseMs= 4.67 sumMs=22.76
round 3: trimMs= 3.35 collapseMs= 3.24 sumMs= 6.60
```

92x headroom at the cold/JIT-cold worst; the real cell runs warm, so
CI variance only shrinks the number; a quadratic re-introduction at
100k would be seconds-to-minutes and trip either the 5s bound or
`@Timeout(30)`. Probe source retained in RESOLUTION-491.
Verdict: BY-DESIGN guard, keep.

## Acceptance cells

1. S1 edit compiles and `AnalysisManifestTest` passes (16 cells).
2. `make adapter-test` — zero failures.
3. `make java-lint` — gate PASS: zero findings outside the reviewed
   baseline (the gate's own pass condition; the baseline itself is
   re-derived, never extended).
4. `make adapter-coverage` — 85% floor met (merge-blocking required
   CI check; runs locally before the PR).
5. `deslop-please --lang java` — time-in-test count drops 4 → 3
   (S1 cleared); other lint kinds unchanged.
6. Site verdicts for S2–S4 recorded in `docs/resolutions/RESOLUTION-491.md`.

Not-applicable rows (fact-cited): `make supply-chain-scan` and `make
license-inventory` gate the dependency tree and third-party license
inventory — this diff touches one test helper and docs only, no pom
or dependency changes (diff-verified pre-push), so their verdicts
cannot change; both lanes run in CI regardless.

## Probes

- P-HEADROOM (run, receipted above): the S4 5s bound vs measured cost.
- P-CALLERS (run, receipted above): S1 write() consumer enumeration.
- P-DESLOP-DELTA (pre-push): `deslop-please --lang java` finding
  delta 4 → 3.

## Residuals

- S2/S3/S4 keep their deslop findings: the tool cannot see
  by-design measurement. This is the AGENTS.md false-positive class;
  any lane-level `--ignore time-in-test` decision is owner-gated and
  belongs with #488's field-leak policy track, not this slice.
- No production code changes in this slice; the S1 edit is a
  test-harness change sanctioned by this plan (AGENTS zero-edits rule).

## Budget

One test-helper line replaced plus its three-line receipt comment
(net +4 in the test file), two docs added (plan + resolution record).
No production lines.
