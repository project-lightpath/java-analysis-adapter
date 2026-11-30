#!/usr/bin/env bash
# Demo runner: analyzes the demo fixture repository and answers the
# attestation-driven reachability question end-to-end.
#
#   ./run-demo.sh
#
# Outputs (in demo/out/):
#   facts.json          — the full SemanticCallFacts fact sets
#   reachability.json   — the reverse-chain answer per attested symbol,
#                         with per-edge certainty
#
# Requires: a JDK 17+ (javac + java on PATH) and the adapter built
# (this script runs `mvn package -DskipTests` if needed).
set -euo pipefail

cd "$(dirname "$0")/.."
REPO_ROOT=$(pwd)
DEMO="$REPO_ROOT/demo"
FIXTURE="$DEMO/fixture"
OUT="$DEMO/out"
mkdir -p "$OUT"

JAVA_BIN="${JAVA_BIN:-$(command -v java)}"
JAVAC_BIN="${JAVAC_BIN:-$(command -v javac)}"
MAVEN_BIN="${MAVEN_BIN:-$(bash spike/scripts/bootstrap-maven.sh)}"

echo "== building the adapter =="
"$MAVEN_BIN" -B -ntp package -DskipTests -f pom.xml -q
"$MAVEN_BIN" -B -ntp -q dependency:build-classpath \
    -Dmdep.outputFile=target/manual-analysis-classpath.txt \
    -DincludeScope=runtime -f pom.xml

echo "== compiling the demo fixture (stubs, then sources) =="
# The stubs live OUTSIDE the scanned source root (the #83 test recipe):
# inside it, the adapter would correctly treat the stub interfaces as
# repository candidates and emit an extra proxy branch for them.
STUB_CLASSES="$OUT/stub-classes"
APP_CLASSES="$OUT/classes"
rm -rf "$STUB_CLASSES" "$APP_CLASSES"
mkdir -p "$STUB_CLASSES" "$APP_CLASSES"
STUB_SOURCES=$(find "$FIXTURE/stubs/org" -name '*.java' | sort)
APP_SOURCES=$(find "$FIXTURE/src/main/java/demo" -name '*.java' | sort)
"$JAVAC_BIN" --release 17 -d "$STUB_CLASSES" $STUB_SOURCES
"$JAVAC_BIN" --release 17 -cp "$STUB_CLASSES" -d "$APP_CLASSES" $APP_SOURCES

echo "== rendering the analysis context =="
CONTEXT="$OUT/context.json"
sed -e "s|@REPOSITORY_ROOT@|$FIXTURE|g" \
    -e "s|@SOURCE_ROOT@|$FIXTURE/src/main/java|g" \
    -e "s|@APPLICATION_CLASSES@|$APP_CLASSES|g" \
    "$DEMO/context.template.json" > "$CONTEXT"

echo "== running the adapter =="
"$JAVA_BIN" -cp "target/classes:$(cat target/manual-analysis-classpath.txt)" \
    com.projectlightpath.analysis.java.ManualAnalysisMain \
    --context="$CONTEXT" \
    --output="$OUT/facts.json" \
    --attestation="$DEMO/attestation-manifest.json" \
    --attestation-output="$OUT/reachability.json"

echo
echo "== done =="
echo "  fact sets:        $OUT/facts.json"
echo "  reachability:     $OUT/reachability.json"
echo
echo "The reachability answer (per attested symbol, per-edge certainty):"
cat "$OUT/reachability.json"
