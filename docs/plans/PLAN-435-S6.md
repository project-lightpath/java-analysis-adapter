# PLAN-435-S6 — the C-class javac migration

Status: VALIDATED (lead pass 2026-12-25). Chartered by #435 / PLAN-434.
The size guard invokes the option-(b) split: S6 = S6a + S6b + S6c,
one PR each, fresh off main.

## Slices

- S6a (~800-1k): MintArbitration mirror compile-error check +
  import-set wiring. A file the mirror fails declines ALL its wildcard
  admits wholesale (one conjunct replacing the malformed-import guard
  family; memoized under FILE_SCOPED_MEMO; errors() reused verbatim —
  wiring, not parsing). The textual guards STAY as the degradation
  layer; unicodeEscapePresent stays unconditionally (B-class).
- S6b (~1.5-2k): ServiceLoader/Registration parse-only correlation.
  PARSE-only discipline (JavacTask.parse(), NEVER task.analyze() —
  the resolver is the COMPILE-discipline lane; this lane is not).
  ParseTreeCorrelationIndex maps bytecode (line, receiver, method)
  facts to tree nodes via LineMap + SourcePositions; the JLS 6.3
  scope rules replace the whole-body supersets; ALL textual arms
  deleted from the primary path, retained verbatim flag-off. Splits
  again (SL-correlation vs quartz-registrar) if its own expansion
  breaches ~2k.
- S6c (~600-800): the mirror's own text helpers read tree facts
  (reflection argument/receiver shapes from MethodInvocationTree
  parentage; REQUEST_METHOD from structured annotation values).
  DOLLAR_DIGIT and friends stay receipted (name algebra, not syntax).

## Dependencies

S6a's mirror conjunct is S1-independent; its ImportTree consumption
conjuncts follow S1. S6b and S6c are S1-independent. Order:
S6a -> S6c -> S6b (largest last, re-runs the size guard).

## The degradation-lane contract (shared with S1 — the checkpoint)

1. Guards fire ONLY as diagnostic + decline signals, never silent
   drops; the diagnostic names the file (router_scan_source_error
   precedent).
2. Diagnostics are scan-global: isUnique blocks DEFINITE promotion
   while non-empty — blast radius stated in each commit message.
3. Flag-off / javac_unavailable / compile-wide failure: the textual
   arms run unchanged, byte-identical; NO mirror diagnostic fires.
4. A mirror-clean file changes outcome only where tree facts are
   STRICTLY more exact than the textual approximation — each such
   change carries a pinned cell with its JLS citation.

## RED-cell matrix (24 cells, JLS-derived; full derivation in the
plan-of-record session output — the receipted residuals become
degradation-lane cells; superset-removal cells (9, 13) are the two
plan-sanctioned expectation edits, one per cell, JLS-cited)

## Sibling sweeps (7 consumers enumerated: the mint/resource/eligibility
admits, the S1-lane javadoc cross-reference, the ImportTree conjuncts,
the provider DEFINITE ladder, the quartz facts lane, the Spring
route-facts chain [cross-slice contract review with S4c before S6c
lands], the reflection correlation lane)

## Gates + probes

Per AGENTS on every slice (JDK pinned 17.0.21.1+2; sorted-key
fingerprint recipe). Offset-fidelity probes (both channels, four
boundary shapes); 25+ JVM unit-naming; parse-only import-list check
(Trees.instance/getElements in new classes = review blocker);
rejected-shape timing re-runs on retained degradation regexes;
memo-discipline and path-key normalization probes.

## Test lanes

Existing suites own the cells (FrameworkEntrypointFactsTest,
GeneratedServiceLoaderMatrixTest, JavacRegistrationCallSiteResolver-
Test, ServiceLoader*/Quartz*/JavacReflection*/JavacFramework*,
WsQualifiedAnnotationNameTest). No SootUp scenes — default lane, no
@Tag. New cells join the owning suite; heap observation receipted in
EVIDENCE after one full-suite probe.
