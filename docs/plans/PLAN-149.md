# PLAN-149 — Rename the attestation manifest to the analysis manifest (AttestationManifest → AnalysisManifest)

Issue: project-lightpath/java-analysis-adapter#149.
Branch: `issue-149-analysis-manifest-rename` from `origin/main` @ `57a7506`.

## 1. Provenance and honesty note

The trigger was read as architecture MR
lightwell/architecture!154 (ADR-0057, signed public symbol
attestations). Verified against that MR (head `ca96b1b`, reviewed by
the session managing it): **!154 is docs-only and names nothing** —
zero occurrences of `AttestationManifest` or `AnalysisManifest`; it
explicitly defers predicate type/URI, envelope, field names, and
schema versioning. The rename is therefore NOT mandated by !154. It
is an adapter-side naming decision (2026-12-04) consistent with the
ADR's framing of the manifest as a standalone per-artifact document:
the artifact we produce and ingest is called the **analysis
manifest**. The attestation vocabulary stays for the things that are
still attestations (`AttestationSymbol`, `AttestationAnalysis`,
`AttestationReverseChain`, the `attestation/` fixture directory, the
`--attestation-output` CLI surface — none renamed; separate decision
if ever).

## 2. Current state (verified by grep, whole tree)

`AttestationManifest` appears in exactly:

- `src/main/java/.../AttestationManifest.java` — the record, loader,
  validator. Javadoc says "attestation manifest dialect". The
  empty-symbols error message says "attestation manifest must carry
  at least one symbol". The per-symbol messages say "attestation
  symbol ..." — these describe the attested symbols and STAY.
- `src/main/java/.../AttestationManifestAnalysis.java` — the join
  driver; javadoc says "attestation manifest".
- `src/main/java/.../ManualAnalysisMain.java` — local variable +
  two type references.
- `src/test/java/.../AttestationManifestTest.java` — test class for
  the loader.
- `src/test/java/.../AttestationReverseChainSootupTest.java` — loads
  `attestation/example-attestation-manifest.json`.
- `src/test/resources/attestation/example-attestation-manifest.json`
  — `"artifact" : "AttestationManifest"` (line 3). The loader is
  `@JsonIgnoreProperties(ignoreUnknown = true)` and never reads an
  `artifact` field: the string is documentation-of-intent for the
  dialect, not load-bearing.
- `src/main/java/.../AttestationReverseChain.java` :6 — javadoc says
  "attestation-manifest to start-node join" (vocabulary follows in
  GREEN_149).
- `docs/user-guide.md` :49-50, :101, :103 — prose calls the artifact
  "an optional attestation manifest" and "methods in an attestation
  manifest"; the `ATTESTATION=attestation-manifest.json` filename is
  the DEMO REPO's (external, unchanged). Prose phrases update in
  GREEN_149; the demo-repo filename stays and is a documented
  residual.
- Historical docs (`PLAN-83`, `PLAN-100`, `RESOLUTION-75`,
  `RESOLUTION-83`): frozen records of past work. NOT edited — they
  describe the name as it was.

## 3. Changes

1. `AttestationManifest` (record) → `AnalysisManifest`; file renamed
   by `git mv`. Javadoc: "attestation manifest dialect" → "analysis
   manifest dialect". Empty-symbols message: "attestation manifest
   must carry" → "analysis manifest must carry" (the ONE
   user-observable behavior change; everything else compiles
   identically).
2. `AttestationManifestAnalysis` → `AnalysisManifestAnalysis`; file
   renamed; javadoc wording follows.
3. `AttestationManifestTest` → `AnalysisManifestTest`; file renamed;
   all references follow.
4. Fixture: `example-attestation-manifest.json` →
   `example-analysis-manifest.json` (`git mv`, keeps the
   shared `attestation/` directory), artifact string
   `"AttestationManifest"` → `"AnalysisManifest"`, and the one
   resource-path reference in `AttestationReverseChainSootupTest`
   follows. Other fixtures (`expected-attestation-analysis.json`
   with its `AttestationAnalysis` / `AttestationReverseChain`
   artifact strings) are untouched.
5. `ManualAnalysisMain` references follow.
6. Javadoc wording follows where it names the manifest:
   `AnalysisManifestTest`'s class javadoc ("adapter-owned attestation
   manifest dialect" → analysis) and `AttestationReverseChain` :6
   ("attestation-manifest to start-node join" → "analysis-manifest").
   The test helper id `"attestation-manifest-test"` stays (cosmetic
   internal string).
7. `docs/user-guide.md` :50 and :101 prose: "attestation manifest" →
   "analysis manifest". The `ATTESTATION=attestation-manifest.json`
   example and the demo-repo filename stay (external surface,
   residual).
8. Sanctioned test edits (AGENTS "zero edits" rule): the rename of
   the test class and its references, plus the RED-phase message
   assertion below. No test logic otherwise changes.

## 4. TDD sequencing

- **RED_149**: in the (renamed-later) manifest test, strengthen the
  empty-symbols case to assert the exception message contains
  "analysis manifest must carry at least one symbol". Fails against
  the current "attestation manifest" message. Plan doc committed
  here.
- **GREEN_149**: the full rename of §3, no other behavior. The RED
  assertion goes green; the rest of the suite is the regression net
  for the mechanical rename.
- **EVIDENCE_149**: `make adapter-test` (execution count must not
  decrease vs. the pre-change run on this branch) and
  `make java-lint` (zero findings), receipts in the commit message.

## 5. Residuals (documented, not done)

- The `artifact` envelope field remains unread by the loader
  (dialect is adapter-owned pending the RFE). If the RFE later pins
  the envelope, alignment is the loader alone.
- The demo repo's `attestation-manifest.json` filename and the
  user-guide's `ATTESTATION=` example keep the old vocabulary
  (external CLI/demo surface; renaming the CLI flag is a separate
  decision).
- `AttestationSymbol` / `AttestationAnalysis` / `AttestationReverseChain`
  names and the `--attestation-output` CLI flag keep the attestation
  vocabulary by design (they ARE attestations in ADR-0057 terms).
