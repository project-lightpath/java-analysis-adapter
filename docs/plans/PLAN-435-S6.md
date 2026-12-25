# PLAN-435-S6 — the C-class javac migration

Plan of record (validated 2026-12-25; final version — design changes amend in place, history goes to resolutions). Chartered by #435 / PLAN-434.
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

## RED-cell matrix (24 cells, JLS-derived)

S6a — mirror check:
1. Clean file + otherwise-admitting marker -> admit; no diagnostic.
2. Erroring file + otherwise-admitting marker -> ALL that file's
   wildcard admits decline wholesale (not just the malformed one).
3. Erroring file -> scan.diagnostics() carries (name, path, reason).
4. Compile-wide failure -> degradation: textual guards govern;
   resolver failure() diagnostic only.
5. Flag-off -> the existing k-cells govern unchanged (the current
   suite re-run flag-off IS this lane's suite).
6. Compiling file with an eligible unicode escape anywhere -> still
   declined (the retained escape guard; over-decline re-pinned).
7. Erroring file with a relevant unterminated import -> ONE decline
   (no double-count); k421/k425/k426 shapes become degradation cells.
8. Path-key boundary probes: empty source, single-char file,
   prefix/suffix-overlapping paths (a/b.java vs a/b.java.orig
   excluded by extension), exact-boundary lengths.

S6b — parse-only correlation:
9. Lambda-param namesake shadows INSIDE the body -> decline; OUTSIDE
   (sibling block, post-lambda) -> ADMITS (superset removed; the
   plan-sanctioned expectation edit, JLS 6.3 cited in the cell).
10. Switch labels / record deconstruction -> never match (node kinds).
11. Bare single-param lambda (x -> ...) shadows (CR5-3).
12. For-header local: scope ends with the loop; body/update writes
    count (Major 4/5); braceless body -> abstain.
13. Local class AFTER the call in a non-containing nested block ->
    ADMITS (superset removed; the second plan-sanctioned edit);
    in-scope declaration -> decline.
14. Inherited member namesake -> still declines (the inherited
    consult stays textual; S1's #406 lane; pinned unchanged).
15. Anonymous class in lambda: inner same-named param is a different
    variable -> no ownership.
16. Value-preserving chain (findFirst) retains ownership; replacing
    calls per the existing sets; no fabricated attribution.
17. Method-reference targets abstain (both lanes).
18. Same-line: >1 target without bytecode receiver -> false; receiver
    tolerance unchanged.
19. Quartz arms re-pinned against the tree path: qualified, simple
    with canonical import, captured-dot decline, axis-6 top-level
    conflict, local-class-in-body, lambda-param shadow, decoy in
    sibling method, $-package namesake, two-registrars-one-fact.
20. Offset bridge: exact-boundary line, empty file, single-line file,
    multi-line invocation (SourcePositions/LineMap agreement), CRLF.

S6c — mirror text helpers:
21. Class-literal shapes: simple, dotted, array dims with whitespace,
    primitives, non-literal -> null (runtime path).
22. forName: literal first arg -> owner; non-constant -> nothing
    (fail-closed); Class.forName spellings only.
23. Quoted-first-argument wrong-literal class (the leading-whitespace
    receipt) -> eliminated structurally; cell pins the tree answer.
24. REQUEST_METHOD: absent -> all supported; single; array; qualified
    RequestMethod.GET; non-RequestMethod token -> not collected;
    <error> sentinel -> mirrorReadable decline unchanged.

## Sibling sweeps (7 consumers enumerated: the mint/resource/eligibility
admits, the S1-lane javadoc cross-reference, the ImportTree conjuncts,
the provider DEFINITE ladder, the quartz facts lane, the Spring
route-facts chain [cross-slice contract review with S4c before S6c
lands], the reflection correlation lane)

## Option-selection audit (REUSE > EXTEND > NEW > owner-gated-DECLINE)

1. S6a: REUSE — the mirror conjunct reuses errors()/failure() and
   FILE_SCOPED_MEMO verbatim; no new machinery. The retained textual
   guards and unicodeEscapePresent are REUSE of the degradation layer.
2. S6b: the textual machinery PROVABLY CANNOT express tree-exact
   scope (its own receipts: whole-body supersets, braceless-body
   abstentions, switch/lambda token conflation). Tree facts are
   required. Carrier analysis BEFORE new machinery: EXTEND
   PermitsAstIndex (the existing parse-only facts index) with
   correlation record types (expression sites, lambda ownership
   spans, for-header extents) IF its unit-keying/memoization/
   error-attribution fits expression-level facts; NEW
   ParseTreeCorrelationIndex only on a stated misfit (its index is
   scoped per-type-declaration, not per-unit expression traversal).
   The extend-first probe: sketch the record types against
   PermitsAstIndex's shape at plan-review; misfit = the why, stated.
3. S6c: EXTEND — the mirror's index-build tree scan already visits
   every MethodInvocationTree; recording the reflection argument/
   receiver facts extends that scan, not a new pass. The
   REQUEST_METHOD change extends the annotation-values schema
   (split c1/c2 if the schema ripples past AnnotationInfo's
   consumers).
4. No declines are autonomous: the quartz JAVAC_BOUND migration
   question and any exceeds-cap finding escalate to the owner in
   the PR thread.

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
