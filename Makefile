.PHONY: package adapter-test adapter-package java-lint java-lint-report java-lint-test manual-analysis spring-test e2e-test adapter-coverage supply-chain-sbom supply-chain-scan validator-test license-inventory license-inventory-write license-inventory-boms java25-e2e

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
ADAPTER_TEST_PARALLELISM ?= $(shell sh -c '\
	n=$$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 4); \
	p=$$n; [ "$$p" -gt 8 ] && p=8; \
	[ "$$p" -lt 1 ] && p=1; echo "$$p"')

JACOCO_VERSION ?= 0.8.13
CYCLONEDX_VERSION ?= 2.9.1
TRIVY_SEVERITIES ?= MEDIUM,HIGH,CRITICAL

adapter-test:
	rm -rf target/surefire-reports target/surefire-reports-large target/surefire-reports-sootup
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	JAVA_TOOL_OPTIONS="$${JAVA_TOOL_OPTIONS:-} -Djunit.jupiter.execution.parallel.config.fixed.parallelism=$(ADAPTER_TEST_PARALLELISM)" \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Dtest.heap=-Xmx$$(($(ADAPTER_TEST_PARALLELISM) * 1536))m
	JAVA_BIN="$${JAVA_BIN:-$${JAVA:-$${JAVA_HOME:+$${JAVA_HOME}/bin/}java}}" && \
	"$${JAVA_BIN:-$${JAVA:-$${JAVA_HOME:+$${JAVA_HOME}/bin/}java}}" -cp target/classes com.projectlightpath.analysis.java.SurefireTestCounter 1315
e2e-test:
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && "$${MAVEN_BIN}" -B -ntp -Dtest=E2eScenarioSuiteTest test -f pom.xml

# Issue #164: JDK 25 BEHAVIOR lane (never a measurement lane — make java-lint
# stays pinned to Temurin 17.0.21.1). Compiles AND RUNS real Java 25 fixtures
# (instance main, compact source files) and runs the javac CHA over the same
# sources under the digest-pinned Temurin 25, asserting the
# framework_entrypoint roots emit. The reports directory is cleaned first so
# the zero-test guard can never pass on a stale run, and the guard requires
# the exact expected test count (bump --expected-tests in the same change
# that adds or removes a @Test in Java25EndToEndTest).
java25-e2e:
	rm -rf target/surefire-reports-java25
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home "$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Djava25.skip=false \
	  -Dtest=Java25EndToEndTest && \
	python3 tools/gates/check_surefire_lane.py \
	  --reports target/surefire-reports-java25 --expected-tests 6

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

validator-test:
	python3 -m unittest tools/gates/test_validators.py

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
	python3 tools/gates/check_trivyignore.py --ignorefile .trivyignore.yaml; \
	TRIAGE_STATUS=$$?; \
	if [ "$$TRIAGE_STATUS" -ne 0 ]; then \
	  echo "supply-chain-scan: triage file validation failed (exit $$TRIAGE_STATUS)" >&2; \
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
	-Djacoco.agent="-javaagent:target/jacoco/org.jacoco.agent-$(JACOCO_VERSION)-runtime.jar=destfile=target/jacoco.exec"; \
	TEST_STATUS=$$?; \
	if [ "$$TEST_STATUS" -ne 0 ]; then \
	  echo "adapter-coverage: test run failed (exit $$TEST_STATUS); generating the coverage report anyway for diagnosis" >&2; \
	fi; \
	"$${MAVEN_BIN}" -B -ntp org.jacoco:jacoco-maven-plugin:$(JACOCO_VERSION):report -f pom.xml && \
	python3 tools/gates/check_coverage_floor.py --report target/site/jacoco/jacoco.xml --floor-config config/coverage-floor.json --evidence target/coverage-floor.json --repo-root . --jacoco-version $(JACOCO_VERSION); \
	GATE_STATUS=$$?; \
	if [ "$$TEST_STATUS" -ne 0 ] || [ "$$GATE_STATUS" -ne 0 ]; then \
	  echo "adapter-coverage: FAIL (test exit $$TEST_STATUS, report/floor exit $$GATE_STATUS)" >&2; \
	  exit 1; \
	fi

# License attribution inventory (#86): drift gate — regenerates in memory and
# compares against the COMMITTED THIRD-PARTY-NOTICES.md; never writes it.
license-inventory-boms:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home "$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f pom.xml -DskipTests -DincludeProvidedScope=false -DincludeSystemScope=false && \
	"$${MAVEN_BIN}" -B -ntp org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION):makeAggregateBom -f tools/java-lint-maven-plugin/pom.xml -DskipTests -DincludeProvidedScope=false -DincludeSystemScope=false

license-inventory: license-inventory-boms
	python3 tools/gates/generate_license_inventory.py target/bom.json tools/java-lint-maven-plugin/target/bom.json \
	  --annotations config/license-annotations.json --check THIRD-PARTY-NOTICES.md

license-inventory-write: license-inventory-boms
	python3 tools/gates/generate_license_inventory.py target/bom.json tools/java-lint-maven-plugin/target/bom.json \
	  --annotations config/license-annotations.json --write THIRD-PARTY-NOTICES.md
