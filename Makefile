.PHONY: package adapter-test adapter-package java-lint java-lint-report java-lint-test manual-analysis spring-test e2e-test adapter-coverage supply-chain-sbom supply-chain-scan trivyignore-guard-test license-inventory license-inventory-write license-inventory-generate java25-e2e deslop

# JUnit runs the tests; this target only sizes the pool and heap from the host.
# The default lane is lightweight: SootUp scene tests are tagged 'sootup' and
# run in their own bounded execution (like large-archive) with a fixed 6 GB
# heap and parallelism 2, sized for the 16 GB CI runner. The default pool is
# capped by CPU count and at 8; the heap is 1.5 GB per slot (the lane runs
# in-JVM javac compilations; re-measured 2026-11 after issue #41 grew the
# suite past 590 executions with more concurrent javac-backed analyses:
# 1 GB per slot OOMs intermittently at four parallel slots, 512 MB per slot
# OOMs under four parallel javac initializations). Override with
# ADAPTER_TEST_PARALLELISM=N (heap follows at 1.5 GB per slot).
# The suite runs under the digest-pinned Temurin 17 (issue #515): a PATH
# JDK 21+ runs the in-process javac mirror unclamped and fails 43
# wildcard-admit cells CI never shows.
ADAPTER_TEST_PARALLELISM ?= $(shell sh -c '\
	n=$$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 4); \
	p=$$n; [ "$$p" -gt 8 ] && p=8; \
	[ "$$p" -lt 1 ] && p=1; echo "$$p"')

JACOCO_VERSION ?= 0.8.13
CYCLONEDX_VERSION ?= 2.9.1
TRIVY_SEVERITIES ?= MEDIUM,HIGH,CRITICAL

adapter-test:
	rm -rf target/surefire-reports target/surefire-reports-large target/surefire-reports-sootup
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	JAVA_TOOL_OPTIONS="$${JAVA_TOOL_OPTIONS:-} -Djunit.jupiter.execution.parallel.config.fixed.parallelism=$(ADAPTER_TEST_PARALLELISM)" \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Dtest.heap=-Xmx$$(($(ADAPTER_TEST_PARALLELISM) * 1536))m
# e2e-test runs the same suite cells as adapter-test, so it carries the same
# digest-pinned JDK 17 (issue #515): a PATH JDK 21+ runs them unclamped.
e2e-test:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && "$${MAVEN_BIN}" -B -ntp -Dtest=E2eScenarioSuiteTest test -f pom.xml

# Issue #164: JDK 25 BEHAVIOR lane. Unlike every other lane it compiles AND
# RUNS real Java 25 fixtures
# (instance main, compact source files) and runs the javac CHA over the same
# sources under the digest-pinned Temurin 25, asserting the
# framework_entrypoint roots emit. The reports directory is cleaned first so
# no stale run can influence anything. The visibility guard is Surefire-native
# (#190 native-gates): failIfNoTests is pinned in the pom's java25-test
# execution and failIfNoSpecifiedTests (native default) fails a -Dtest=
# filter matching nothing. RESIDUAL, closed in-recipe (gap documented on
# PR #393, thread 5026458994): those Surefire-native pins guard the
# java25-test execution itself, but a green zero-test standalone run was
# still reachable, so the recipe carries the SAME executed-tests check as
# adapter-coverage's java25 phase (republished TEST-*.xml required; a
# zero-test or all-skipped run fails the lane). The NUMBER of
# tests is not a quality measure (owner direction 2026-12-08); coverage is
# the adequacy gate. Since #230 this lane IS inside the coverage
# denominator when armed by make adapter-coverage (second JDK-25
# invocation, agent appending to the shared jacoco.exec); standalone
# java25-e2e runs remain behavior checks (the pom-declared
# ${jacoco.agent} property is empty outside adapter-coverage).
java25-e2e:
	rm -rf target/surefire-reports-java25
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home "$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Djava25.skip=false \
	  -Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest,PermitsIndexCompactUnitTest \
	  -DskipTests=false -Dmaven.test.skip=false; \
	TEST_STATUS=$$?; \
	if [ "$$TEST_STATUS" -ne 0 ]; then \
	  echo "java25-e2e: test run failed (exit $$TEST_STATUS)" >&2; \
	  exit 1; \
	fi; \
	if ! ls target/surefire-reports-java25/TEST-*.xml >/dev/null 2>&1; then \
	  echo "java25-e2e: no surefire reports were produced (execution skipped or never ran) — a zero-test run must not pass the lane" >&2; \
	  exit 1; \
	fi; \
	JAVA25_TESTS="$$(sed -n 's/^.* tests="\([0-9][0-9]*\)".*$$/\1/p' target/surefire-reports-java25/TEST-*.xml | awk '{s+=$$1} END {print s+0}')" && \
	JAVA25_SKIPPED="$$(sed -n 's/^.* skipped="\([0-9][0-9]*\)".*$$/\1/p' target/surefire-reports-java25/TEST-*.xml | awk '{s+=$$1} END {print s+0}')" && \
	if [ "$$JAVA25_TESTS" -eq 0 ] || [ "$$JAVA25_TESTS" -le "$$JAVA25_SKIPPED" ]; then \
	  echo "java25-e2e: ran $$JAVA25_TESTS tests ($$JAVA25_SKIPPED skipped) — a zero-test or all-skipped run must not pass the lane" >&2; \
	  exit 1; \
	fi

manual-analysis:
	@test -n "$(CONTEXT)" || (echo 'CONTEXT is required' >&2; exit 2)
	@test -n "$(OUTPUT)" || (echo 'OUTPUT is required' >&2; exit 2)
	@test -z "$(ATTESTATION)" || test -n "$(ATTESTATION_OUTPUT)" || { echo 'ATTESTATION and ATTESTATION_OUTPUT must be passed together' >&2; exit 2; }
	@test -z "$(ATTESTATION_OUTPUT)" || test -n "$(ATTESTATION)" || { echo 'ATTESTATION and ATTESTATION_OUTPUT must be passed together' >&2; exit 2; }
	@# ADVISORY (#108) is read from the shell ENVIRONMENT only
	@# (ADVISORY='demo.Outer$Inner' make manual-analysis): make expands
	@# $$(ADVISORY)/$${ADVISORY} recursively, which silently mangles
	@# $-containing names (probe-verified); the recipe's $$ADVISORY shell
	@# expansion passes them verbatim. Arguments are built positionally
	@# (set --) so values containing spaces survive as one argv token.
	@# The ATTESTATION pairing guards (#119) sit on their own recipe
	@# lines BEFORE the build: each line runs in its own shell, so the
	@# non-subshell '|| { …; exit 2; }' group fails the line and aborts
	@# make — a half-set pair fails fast with a single message and no
	@# wasted Maven build (pre-#119 the guard ran in a subshell AFTER
	@# the build and did not abort the recipe). Both directions are
	@# covered (#118): the recipe below only forwards
	@# --attestation-output inside the ATTESTATION branch, so an orphan
	@# ATTESTATION_OUTPUT would otherwise be silently dropped.
	@# The build chain is fail-fast through to the java invocation
	@# (#112): every depth-0 separator below is '&&', so a failed
	@# bootstrap, package, or classpath step aborts the recipe BEFORE
	@# the if/java tail can run (pre-#112 a ';' after the classpath
	@# chain let java run against stale target/classes and make exited
	@# 0). Locked by ManualAnalysisMakeRecipeTest.
	MAVEN_BIN="$${MAVEN_BIN:-$$(bash spike/scripts/bootstrap-maven.sh)}" && \
	JAVA_BIN="$${JAVA_BIN:-$${JAVA:-$${JAVA_HOME:+$${JAVA_HOME}/bin/}java}}" && \
	"$${MAVEN_BIN}" -B -ntp package -DskipTests -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp -q dependency:build-classpath -Dmdep.outputFile=target/manual-analysis-classpath.txt -DincludeScope=runtime -f pom.xml && \
	set -- --context="$(CONTEXT)" --output="$(OUTPUT)" && \
	if [ -n "$(ATTESTATION)" ]; then \
	  set -- "$$@" "--attestation=$(ATTESTATION)" "--attestation-output=$(ATTESTATION_OUTPUT)"; \
	fi && \
	if [ -n "$$ADVISORY" ]; then \
	  set -- "$$@" "--advisory=$$ADVISORY"; \
	fi && \
	"$${JAVA_BIN}" -cp "target/classes:$$(cat target/manual-analysis-classpath.txt)" com.projectlightpath.analysis.java.ManualAnalysisMain "$$@"

adapter-package package:
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && "$${MAVEN_BIN}" -B -ntp package -DskipTests -f pom.xml

java-lint-test:
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp test -f tools/java-lint-maven-plugin/pom.xml

java-lint: java-lint-test
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp install -DskipTests -f tools/java-lint-maven-plugin/pom.xml && \
	"$${MAVEN_BIN}" -B -ntp help:effective-pom -Doutput=target/java-lint-effective-pom.xml -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp pmd:pmd pmd:cpd -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp org.projectlightpath:java-lint-maven-plugin:0.1.0:validate -DjavaLint.enforce=true -f pom.xml

java-lint-report:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp install -DskipTests -f tools/java-lint-maven-plugin/pom.xml && \
	"$${MAVEN_BIN}" -B -ntp help:effective-pom -Doutput=target/java-lint-effective-pom.xml -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp pmd:pmd pmd:cpd -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp org.projectlightpath:java-lint-maven-plugin:0.1.0:validate -DjavaLint.enforce=false -f pom.xml

spring-test:
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && "$${MAVEN_BIN}" -B -ntp test -f ../spring-boot-example-application/pom.xml

# Triage-guard matrix runner (#199 RED_02/GREEN_02): the 44-cell probe
# matrix for tools/gates/trivyignore_guard.awk. Manual + EVIDENCE-receipted;
# wiring it into CI is an owner decision (no lane added unilaterally).
trivyignore-guard-test:
	bash tools/gates/test_trivyignore_guard.sh

# deslop: ADVISORY structural-lint lane (deslop-please, tree-sitter-based,
# no build wiring). NOT a gate: LINT FINDINGS are printed and never fail
# the target — the mandatory gates stay adapter-test and java-lint. The
# tool version is pinned (DESLOP_VERSION); a mismatched or missing binary
# fails the target with exit 2 (like supply-chain-scan's trivy check) so
# the printed findings are always from the pinned version, and a tool
# EXECUTION error (exit status other than 0=clean and 1=findings — the
# deslop-please 0.3.0 status contract, kept valid by the version pin)
# fails the target the same way: a failed scan is not advisory. The
# tool's own status is named in the message because make normalizes any
# recipe failure to exit 2. Existing findings are triaged in issues
# #487-#491 (tangle, field-leak, wide-directory, long-file,
# time-in-test); per the tool's own philosophy they must be
# fixed from first principles, not hidden with --allow/--ignore.
DESLOP_VERSION ?= 0.3.0

deslop:
	DESLOP_BIN="$${DESLOP_BIN:-deslop-please}" && \
	command -v "$$DESLOP_BIN" >/dev/null 2>&1 || { \
	  echo "deslop: deslop-please is not installed (or DESLOP_BIN is wrong); install the pinned version: cargo install deslop-please --version $(DESLOP_VERSION)" >&2; exit 2; } && \
	INSTALLED="$$("$$DESLOP_BIN" --version 2>&1)"; \
	VERSION_STATUS=$$?; \
	if [ "$$VERSION_STATUS" -ne 0 ]; then \
	  echo "deslop: TOOL FAILURE — --version exited $$VERSION_STATUS (output: $$INSTALLED); the pinned-version check could not run" >&2; exit 2; \
	fi; \
	INSTALLED="$$(printf '%s\n' "$$INSTALLED" | awk '{print $$2}')" && \
	if [ "$$INSTALLED" != "$(DESLOP_VERSION)" ]; then \
	  echo "deslop: version mismatch — installed $$INSTALLED, pinned $(DESLOP_VERSION); reinstall: cargo install deslop-please --version $(DESLOP_VERSION)" >&2; exit 2; \
	fi; \
	"$$DESLOP_BIN" --lang java; \
	STATUS=$$?; \
	if [ "$$STATUS" -eq 0 ]; then \
	  exit 0; \
	fi; \
	if [ "$$STATUS" -eq 1 ]; then \
	  echo 'deslop: ADVISORY lane — the findings above do not fail the build (see AGENTS.md)' >&2; \
	  exit 0; \
	fi; \
	echo "deslop: TOOL FAILURE (exit $$STATUS) — the scan did not complete; this is not lint findings, and the target fails" >&2; \
	exit 2

supply-chain-sbom:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f pom.xml -DskipTests \
	  -DincludeProvidedScope=false -DincludeSystemScope=false && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f tools/java-lint-maven-plugin/pom.xml -DskipTests \
	  -DincludeProvidedScope=false -DincludeSystemScope=false && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f pom.xml -DskipTests \
	  -DincludeTestScope=true -DoutputName=bom-with-tests && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f tools/java-lint-maven-plugin/pom.xml -DskipTests \
	  -DincludeTestScope=true -DoutputName=bom-with-tests

supply-chain-scan:
	TRIVY_BIN="$${TRIVY_BIN:-trivy}" && \
	command -v "$$TRIVY_BIN" >/dev/null 2>&1 || { \
	  echo 'supply-chain-scan: trivy is not installed (or TRIVY_BIN is wrong); the scan is CI-authoritative — install trivy or set TRIVY_BIN to reproduce locally' >&2; exit 2; } && \
	LC_ALL=C awk -f tools/gates/trivyignore_guard.awk .trivyignore.yaml; \
	TRIAGE_STATUS=$$?; \
	if [ "$$TRIAGE_STATUS" -ne 0 ]; then \
	  echo "supply-chain-scan: triage file guard failed (exit $$TRIAGE_STATUS) — every entry must carry an unquoted yyyy-mm-dd expired_at (see .trivyignore.yaml header)" >&2; \
	  exit 1; \
	fi; \
	$(MAKE) supply-chain-sbom; \
	SBOM_STATUS=$$?; \
	if [ "$$SBOM_STATUS" -ne 0 ]; then \
	  echo "supply-chain-scan: SBOM generation failed (exit $$SBOM_STATUS); skipping scans" >&2; \
	  exit 1; \
	fi; \
	"$$TRIVY_BIN" sbom target/bom-with-tests.json \
	  --scanners vuln --severity $(TRIVY_SEVERITIES) --exit-code 1 \
	  --ignorefile .trivyignore.yaml --format json --output target/trivy-report.json \
	  --skip-version-check; \
	SCAN_ROOT=$$?; \
	if [ "$$SCAN_ROOT" -ne 0 ]; then \
	  echo "supply-chain-scan: adapter scan failed (exit $$SCAN_ROOT); scanning the lint-plugin tree anyway for diagnosis" >&2; \
	fi; \
	"$$TRIVY_BIN" sbom tools/java-lint-maven-plugin/target/bom-with-tests.json \
	  --scanners vuln --severity $(TRIVY_SEVERITIES) --exit-code 1 \
	  --ignorefile .trivyignore.yaml --format json --output target/trivy-report-lint-plugin.json \
	  --skip-version-check; \
	SCAN_TOOLS=$$?; \
	if [ "$$SCAN_ROOT" -ne 0 ] || [ "$$SCAN_TOOLS" -ne 0 ]; then \
	  echo "supply-chain-scan: FAIL (adapter exit $$SCAN_ROOT, lint-plugin exit $$SCAN_TOOLS)" >&2; \
	  exit 1; \
	fi

# adapter-coverage (#75, #230): the 85.0 line floor. One mixed-JVM bundle
# (#230 owner decision): the 17-pinned suite runs first, then the java25
# execution is armed in a SECOND maven invocation under the digest-pinned
# JDK 25 whose agent appends to the same target/jacoco.exec; one report
# and one native check@coverage-floor read the merged file. Guards:
# -Dmaven.main.skip plus a before/after digest of target/classes make the
# class-id taint fail-closed (a JDK-25 recompile would orphan the
# 17-pinned sessions and silently lose coverage; JaCoCo's union merge
# over unchanged class-ids makes the armed ratio monotone vs the unarmed
# one). Known residual (RESOLUTION-190:57-61): the lock below serializes
# adapter-builds but make java25-e2e holds no lock and shares target/ —
# since #230 the coverage lane occupies target/ through the java25 phase
# too; CI is unaffected (separate jobs), local runs must not overlap the
# two lanes. Visibility guard (#230 impl review round 1): surefire exits
# green on a group-filtered zero-test or all-skipped execution (probed:
# the phase-1 executions print "Tests run: 0" and succeed under the same
# -Dtest= filter), so the recipe requires repopulated TEST-*.xml with
# executed tests after the java25 phase — absence is fatal, count is not.
adapter-coverage:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	unset PREP && \
	LOCK_DIR="$$(mktemp -d "$${TMPDIR:-/tmp}/adapter-build.XXXXXX")" && \
	rmdir "$$LOCK_DIR" && \
	until mkdir "$$LOCK_DIR" 2>/dev/null; do \
	  if [ -f "$$LOCK_DIR/pid" ]; then \
	    LOCK_PID=$$(cat "$$LOCK_DIR/pid" 2>/dev/null || true); \
	    if [ -n "$$LOCK_PID" ] && ! kill -0 "$$LOCK_PID" 2>/dev/null; then \
	      echo "adapter-coverage: removing stale lock $$LOCK_DIR (holder $$LOCK_PID dead)" >&2; \
	      rm -rf "$$LOCK_DIR"; \
	    fi; \
	  fi; \
	  sleep 1; \
	done && \
	printf '%s\n' "$$$$" > "$$LOCK_DIR/pid" && \
	trap 'rm -rf "$$LOCK_DIR" 2>/dev/null || true' EXIT INT TERM HUP && \
	"$${MAVEN_BIN}" -B -ntp clean dependency:copy -Dartifact=org.jacoco:org.jacoco.agent:$(JACOCO_VERSION):jar:runtime -DoutputDirectory=target/jacoco -f pom.xml && \
	rm -f target/jacoco.exec && PREP="ok"; \
	if [ "$$PREP" != "ok" ]; then echo "adapter-coverage: preparation failed (bootstrap, agent copy, or clean)" >&2; exit 2; fi; \
	JAVA_TOOL_OPTIONS="$${JAVA_TOOL_OPTIONS:-} -Djunit.jupiter.execution.parallel.config.fixed.parallelism=$(ADAPTER_TEST_PARALLELISM)" \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Dtest.heap=-Xmx$$(($(ADAPTER_TEST_PARALLELISM) * 1536))m \
	-Djacoco.agent="-javaagent:target/jacoco/org.jacoco.agent-$(JACOCO_VERSION)-runtime.jar=destfile=target/jacoco.exec" \
	-DskipTests=false -Dmaven.test.skip=false; \
	TEST_STATUS=$$?; \
	if [ "$$TEST_STATUS" -ne 0 ]; then \
	  echo "adapter-coverage: test run failed (exit $$TEST_STATUS); generating the coverage report anyway for diagnosis" >&2; \
	fi; \
	CLASSES_DIGEST_BEFORE="" && \
	if ! find target/classes -type f -name '*.class' -print -quit 2>/dev/null | grep -q .; then \
	  echo "adapter-coverage: target/classes missing or has no class files — the phase-1 build failed to leave compiled classes behind, so the java25 phase cannot be guarded against class-id taint" >&2; \
	  exit 1; \
	fi && \
	CLASSES_DIGEST_BEFORE="$$(find target/classes -type f -name '*.class' -print0 | sort -z | xargs -0 cksum | cksum)" && \
	rm -rf target/surefire-reports-java25 && \
	( JDK25_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home "$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")" && \
	  export JAVA_HOME="$$JDK25_HOME" PATH="$$JDK25_HOME/bin:$$PATH" && \
	  "$${MAVEN_BIN}" -B -ntp test -f pom.xml -Djava25.skip=false \
	    -Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest,PermitsIndexCompactUnitTest \
	    -DskipTests=false -Dmaven.test.skip=false \
	    -Dmaven.main.skip=true \
	    -Djacoco.agent="-javaagent:target/jacoco/org.jacoco.agent-$(JACOCO_VERSION)-runtime.jar=destfile=target/jacoco.exec" ); \
	JAVA25_STATUS=$$?; \
	CLASSES_DIGEST_AFTER="$$(find target/classes -type f -name '*.class' -print0 | sort -z | xargs -0 cksum | cksum)"; \
	if [ "$$CLASSES_DIGEST_BEFORE" != "$$CLASSES_DIGEST_AFTER" ]; then \
	  echo "adapter-coverage: target/classes changed under the JDK-25 phase (class-id taint: the merged exec would silently orphan the 17-pinned sessions) — the floor cannot be enforced" >&2; \
	  exit 1; \
	fi; \
	if [ "$$JAVA25_STATUS" -ne 0 ]; then \
	  echo "adapter-coverage: java25 phase failed (exit $$JAVA25_STATUS); any session data written before the failure is retained in the merged target/jacoco.exec for diagnosis (the report below is generated only if the visibility and digest guards pass)" >&2; \
	fi; \
	if ! ls target/surefire-reports-java25/TEST-*.xml >/dev/null 2>&1; then \
	  echo "adapter-coverage: java25 phase produced no surefire reports (execution skipped or never ran) — the lane's java25 cells are silently out of the coverage denominator" >&2; \
	  exit 1; \
	fi; \
	JAVA25_TESTS="$$(sed -n 's/^.* tests="\([0-9][0-9]*\)".*$$/\1/p' target/surefire-reports-java25/TEST-*.xml | awk '{s+=$$1} END {print s+0}')" && \
	JAVA25_SKIPPED="$$(sed -n 's/^.* skipped="\([0-9][0-9]*\)".*$$/\1/p' target/surefire-reports-java25/TEST-*.xml | awk '{s+=$$1} END {print s+0}')" && \
	if [ "$$JAVA25_TESTS" -eq 0 ] || [ "$$JAVA25_TESTS" -le "$$JAVA25_SKIPPED" ]; then \
	  echo "adapter-coverage: java25 phase ran $$JAVA25_TESTS tests ($$JAVA25_SKIPPED skipped) — a zero-test or all-skipped java25 run leaves the lane's cells out of the denominator" >&2; \
	  exit 1; \
	fi; \
	if [ ! -s target/jacoco.exec ]; then \
	  echo "adapter-coverage: no execution data (target/jacoco.exec missing or empty) — tests were skipped or the agent never wrote data; the floor cannot be enforced" >&2; \
	  exit 1; \
	fi; \
	"$${MAVEN_BIN}" -B -ntp org.jacoco:jacoco-maven-plugin:$(JACOCO_VERSION):report -f pom.xml && \
	"$${MAVEN_BIN}" -B -ntp org.jacoco:jacoco-maven-plugin:$(JACOCO_VERSION):check@coverage-floor -f pom.xml; \
	GATE_STATUS=$$?; \
	if [ "$$TEST_STATUS" -ne 0 ] || [ "$$JAVA25_STATUS" -ne 0 ] || [ "$$GATE_STATUS" -ne 0 ]; then \
	  echo "adapter-coverage: FAIL (test exit $$TEST_STATUS, java25 exit $$JAVA25_STATUS, report/floor exit $$GATE_STATUS)" >&2; \
	  exit 1; \
	fi

# License attribution inventory (#86, native-tool direction #205): the
# MojoHaus license-maven-plugin generates the third-party list directly
# from each pom's resolved dependency tree (runtime scopes) — no
# repo-owned generator. The missing-file (config/license-missing.properties)
# is the triage escape hatch for dependencies whose POM omits <licenses>;
# failOnMissing keeps the gate fail-closed. Drift gate: regenerate and
# compare against the COMMITTED THIRD-PARTY-NOTICES.md; never write it.
LICENSE_PLUGIN_VERSION ?= 2.10.1

license-inventory-generate:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp org.codehaus.mojo:license-maven-plugin:$(LICENSE_PLUGIN_VERSION):add-third-party -f pom.xml -DskipTests \
	  -Dlicense.thirdPartyFilename=third-party-adapter.txt \
	  -Dlicense.excludedScopes=test,provided,system \
	  -Dlicense.failOnMissing=true \
	  -Dlicense.useMissingFile=true \
	  -Dlicense.missingFile=config/license-missing.properties && \
	"$${MAVEN_BIN}" -B -ntp org.codehaus.mojo:license-maven-plugin:$(LICENSE_PLUGIN_VERSION):add-third-party -f tools/java-lint-maven-plugin/pom.xml -DskipTests \
	  -Dlicense.thirdPartyFilename=third-party-lint-plugin.txt \
	  -Dlicense.excludedScopes=test,provided,system \
	  -Dlicense.failOnMissing=true \
	  -Dlicense.useMissingFile=true \
	  -Dlicense.missingFile=config/license-missing.properties && \
	{ \
	  printf '<!-- GENERATED by the MojoHaus license-maven-plugin (make license-inventory-write). Do not edit by hand: regenerate with `make license-inventory-write` after dependency changes. The CI lane `make license-inventory` fails when this file drifts from the dependency tree. -->\n\n'; \
	  printf '# Third-party notices\n\nAttribution inventory for the runtime dependencies redistributed by this repository'"'"'s artifacts. License data is self-reported by upstream POMs.\n\n## adapter artifact\n\n'; \
	  cat target/generated-sources/license/third-party-adapter.txt; \
	  printf '\n## java-lint gate tool\n\n'; \
	  cat tools/java-lint-maven-plugin/target/generated-sources/license/third-party-lint-plugin.txt; \
	} > THIRD-PARTY-NOTICES.md.generated

license-inventory: license-inventory-generate
	cmp -s THIRD-PARTY-NOTICES.md THIRD-PARTY-NOTICES.md.generated || { \
	  echo 'license inventory: THIRD-PARTY-NOTICES.md is missing or drifted from the dependency tree; run `make license-inventory-write` and commit the result' >&2; \
	  exit 1; }
	@echo 'license inventory: THIRD-PARTY-NOTICES.md is current'

license-inventory-write: license-inventory-generate
	mv THIRD-PARTY-NOTICES.md.generated THIRD-PARTY-NOTICES.md
	@echo 'license inventory: wrote THIRD-PARTY-NOTICES.md'
