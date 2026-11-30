#!/usr/bin/env bash
# In-container entrypoint: render the analysis context, run the adapter,
# print the attestation-driven reachability answer.
set -euo pipefail
cd /work

echo "== rendering the analysis context =="
sed -e "s|@REPOSITORY_ROOT@|/work/fixture|g" \
    -e "s|@SOURCE_ROOT@|/work/fixture/src/main/java|g" \
    -e "s|@APPLICATION_CLASSES@|/work/fixture-classes|g" \
    context.template.json > /out/context.json

echo "== running the adapter =="
java -cp "adapter-classes:libs/*" \
    com.projectlightpath.analysis.java.ManualAnalysisMain \
    --context=/out/context.json \
    --output=/out/facts.json \
    --attestation=/work/attestation-manifest.json \
    --attestation-output=/out/reachability.json

echo
echo "== the reachability answer (per attested symbol, per-edge certainty) =="
cat /out/reachability.json
