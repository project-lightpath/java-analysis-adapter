# RESOLUTION-515 — adapter-test gate does not pin its JDK

Issue: #515. Branch `s2b-515-jdk-pin`, base `596ee971`.

## Defect

`make adapter-test` pinned Maven (digest-verified `bootstrap-maven.sh`) but
not its JDK. On a machine whose PATH `java` is JDK 21+ (this host: Homebrew
OpenJDK 27), the suite ran unclamped: the release-21 javac mirror became
usable, jakarta-stubless wildcard-admit fixtures became COMPILED_ERRORS, and
their admits declined — 43 failures in `FrameworkEntrypointFactsTest`
(parallel AND serial) that CI never showed. PR #509's round-2 session burned
hours misdiagnosing the failure signature as a code regression.

## Fix (owner rulings in-chat, 2027-01-02)

1. `adapter-test` and `e2e-test` (ruling: pin BOTH — the e2e lane runs the
   same suite cells) resolve their JDK through
   `bootstrap-jdk17.sh --verify-home "${JDK_BOOTSTRAP:-…}"` and export
   `JAVA_HOME`/`PATH` `&&`-chained into the mvn invocation in the same
   shell. No PATH fallback exists by construction: a failed bootstrap fails
   the target before any test runs.
2. `bootstrap-jdk17.sh` failure texts generalized (ruling: option a) — the
   header enumerates all seven lanes resolving through the script; the two
   runtime messages are non-enumerative ("the JDK-pinned make lanes").
   `JavaLintValidator`'s own toolchain messages untouched.
3. `JdkPinnedMakeRecipeTest` (structural recipe lock, precedent
   `ManualAnalysisMakeRecipeTest`): pins the JDK resolution, export shape,
   ordering, and — the load-bearing part — that the pin is ONE continuation
   chain into the mvn invocation (each recipe line is its own shell; a
   non-chained pin silently drops the export and falls back to PATH java).

## Probes (verbatim receipts, this machine, PATH java = OpenJDK 27.0.1.1, JAVA_HOME unset)

- RED at main: `no JDK_HOME resolution line in the adapter-test: recipe —
  the suite runs under whatever java is on PATH (issue #515)` — Tests run:
  2, Failures: 2.
- GREEN at 51e88c78: 2/2, zero failures.
- P1 missing pinned JDK (`JDK_BOOTSTRAP=/nonexistent/jdk-home`): make exit
  2, `usage: bootstrap-jdk17.sh --verify-home <jdk-home>`, no test executed.
- P1a wrong JDK (`JDK_BOOTSTRAP` → cached jdk-21.0.13+9): exit nonzero,
  `JDK_BOOTSTRAP home … does not report the pinned Temurin 17.0.21.1; the
  JDK-pinned make lanes run only under the pinned JDK`.
- P1b download arm (dead proxy, fresh `SPIKE_CACHE_DIR`): make exit 2,
  `unable to download Temurin jdk-17.0.21.1+2 for aarch64_mac` then the
  usage line, no test executed.
- P3 acceptance probe (no JAVA_HOME, no JDK_BOOTSTRAP, PATH java 27):
  `make adapter-test` exit 0 — 3511 + 1 + 341 executions across the three
  surefire executions, 0 failures; `FrameworkEntrypointFactsTest` 612/0
  (the 43-failure class).
- Mutation probes on the lock: broken export chain → exactly the
  adapter-test cell fails with the chain-violation message (e2e cell
  unaffected — correct discrimination).
- Vacuous-pass edge (adversarial review HIGH, probe-verified): pre-fix, a
  recipe with NO `&& \` anywhere before mvn passed the lock (2/0 on a
  silently broken recipe). Fixed in REVIEW_01: the chain loop is inclusive
  of the JDK_HOME line and the export line must itself be chained
  (`lastChainIndex >= exportIndex`). Post-fix probe on the same shape: 1
  failure, `the export line must itself be &&-chained`.

## CI receipts

Per-run ~190 MB JDK download is the existing java-lint-job precedent (that
job completes in ~32 s total on the same runner image, run 53233364773);
the Adapter tests job uses 8m16s of its 15-min budget — the download fits
with >5 min headroom. The setup-java steps keep serving the maven cache
(same decorative-for-Java role as in the java-lint job, receipted by
ci.yml:121-125's java25-e2e comment pattern).

## Deliberate exclusions

`java-lint-test` and `spring-test` keep running on the host JVM
(pre-existing; plugin unit tests / other repo). `adapter-package` is
compile-only. `manual-analysis` deliberately uses the user JVM
(`JAVA_BIN` escape). `java25-e2e` already pins JDK 25.

## Residuals

- LOW (future-edit hazard): the lock cannot see env-prefix semantics — if
  `JAVA_TOOL_OPTIONS=…` ever changes from a plain continuation to `&& \`,
  parallelism silently reverts to JUnit defaults while the lock stays
  green. Note it if that line is ever touched.
- When `JDK_BOOTSTRAP` is unset and the inner resolution fails, the outer
  `--verify-home ""` prints a usage line AFTER the inner root-cause error;
  both are on screen and the gate exits nonzero.
- Matcher-breadth family (OCR rounds 3-5, receipted; every member is a
  fails-closed or hypothetical-future-content edge of a content heuristic,
  none present in the current recipes): mvnInvocationIndex requires
  `"$${MAVEN_BIN}"` and `test -f pom.xml` on one line (flag reorders or
  splits fail the lock loudly); pre-pin detection matches two spellings
  (other invocation surfaces like a bare `mvn`/`./mvnw` are invisible to
  it); the separator ban and the substitution ban are content-blind (a
  quoted `;`/`||` data value or a `&& `-containing non-chained line would
  false-flag or false-pass); `recipeLines()` truncates at non-tab lines
  (GNU make tolerates blank/comment lines inside recipes). Refine any of
  these when a legitimate recipe shape ever trips them — the lock message
  names the offending line.
- `rm -rf` precedes the bootstrap (pre-existing order, unchanged by this
  diff).

## OCR gate ledger (pre-push)

Five ensemble rounds at 4/4 clean runs each: r1 7 clusters (2 fixed, 2
declined → #520, 2 convention-rejected, 1 probe-refuted); r2 3 (1 absorbed
#520, 1 residual, cluster B fixed as REVIEW_03); r3 5 (2 absorbed, 2 fixed
REVIEW_04, tail receipted); r4 5 (HIGH + MEDIUM probe-verified and fixed
REVIEW_05, 3 absorbed/residual); r5 11 raw, 0 new actionable after
dispositions (all absorbed standing dispositions or matcher-breadth
residual family). Post-disposition trend 2 → 2 → 2 → 0, falling; rounds
4-5 zero feature-surface findings — terminal state per the gate's
exit criteria, surfaced to the owner with this record.

## Gates

Final HEAD 51e88c78, offloaded to helios08 (Linux x86_64, 40 cores; branch
delivered by git bundle, `git bundle verify` clean, diff shape 4 files
+198/−7 recorded; PATH java unpinned on the runner, `JAVA_HOME`/`JDK_BOOTSTRAP`
unset per gate invocation — the pin exercised end to end):

- `make adapter-test` exit 0 — 3511 (default) + 1 (large-archive) + 341
  (sootup), 0 failures; `FrameworkEntrypointFactsTest` 612/0.
- `make java-lint` exit 0 — zero findings.
- `make adapter-coverage` exit 0 — `All coverage checks have been met`
  (85% floor, BUNDLE 574 classes, java25 phase appended under the pinned
  JDK 25, class-id digest guards passed).
- `make e2e-test` exit 0 — `E2eScenarioSuiteTest` 100/0.

Skip delta receipt: helios08 ran 11 skipped cells vs the local run's 4 —
the skipped cells are `Assumptions.assumeTrue(!Files.isReadable(...))`
permission-bit probes (e.g. `WildcardBinaryUniverseTest` 5/30), and helios08
runs as root: root reads everything, so the assumption cells self-skip.
Zero failures is the gate condition; skips are platform-conditional by
construction.

Local pre-offload receipts at the same content: adapter-test exit 0 at
GREEN (3511 + 1 + 341, 0 failures) before the host was declared
resource-constrained; the interrupted g3 partial logs were discarded, never
used as receipts.
