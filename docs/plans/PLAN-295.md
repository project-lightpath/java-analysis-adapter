# PLAN-295 — AnalysisManifest: per-language kind vocabulary (accept `kind: "constructor"` for Java)

Issue: #295. Branch: `issue-295-constructor-kind` (from origin/main 6fe54ecd).

## 0. Confidence score

**0.93 after revision R3** (round 1: PLAN-UNSOUND 0.90; round 2:
PLAN-UNSOUND 0.88; round 3: PLAN-UNSOUND 0.91 with one internal
contradiction — the D5a template defeated M13's ordering pin — plus three
one-line fixes, all addressed in this revision. The original 0.93 was
overstated because it missed the S17/golden coupling, which round 1
caught). Validation-only change, single validation site, downstream
consumers proven not to read `kind` (preflight via Engram
`find_referencing_symbols` + `zvec_grep_search` on 2026-12-15). Residual
uncertainty: (a) whether the review loop demands a `LanguageProfile` type
rather than a map constant (already addressed — see design ruling D3),
(b) VPE-side mirror is out of scope (vulnerability-prioritization-engine#53,
blocked on this issue).

## 1. Problem

`AnalysisManifest.validate()` accepts exactly one `kind` value, `"method"`.
A Java constructor cannot be represented, contradicting ADR-0058 `SYM-02`.
Concrete case: CVE-2022-1471, `org.yaml.snakeyaml.Yaml#<init>()V`.

## 2. Design rulings

- **D1 — vocabulary is a property of the language profile.** One map
  constant, `KINDS_BY_LANGUAGE: Map<String, List<String>>` (ordered lists
  per D5a, not Sets, so the message is deterministic), keyed by the
  symbol's *effective* language. Adding a language later adds a profile
  entry, not a new `if` (issue's own note, mirrored in VPE#53).
- **D2 — effective language.** `symbol.language() == null` resolves to the
  consumer's target language, `java`, unchanged (acceptance bullet 3). The
  existing language check (non-java rejected, message contains "language")
  runs BEFORE the kind check, so the profile lookup always hits a known
  profile. The ordering swap ALONE is behavior-neutral; the vocabulary
  widening accepts exactly `{"constructor"}` for java and changes nothing
  else — the language rejection for e.g. `language: "python"` now fires
  before the kind error instead of after, and M5's pinned message content
  still holds (round 3, finding 3).
- **D3 — no new `LanguageProfile` type.** A single-class validation change
  does not warrant a new abstraction; the map IS the profile registry. A
  future second language (python, VPE consumer) may promote the map to a
  type — recorded as residual R2.
- **D4 — `kind: null` or empty is null-checked BEFORE the vocabulary
  `contains` because `List.of`'s immutable `ListN` null-rejects in
  `contains` — the same hazard class as `Set.of` (empirically probed on
  the pinned Temurin 17.0.21.1: `List.of("method","constructor")
  .contains(null)` throws NPE; impl-review round 3, finding 1). The
  explicit null-check keeps the rejection a validation error, mirroring
  the relationship guard at `AnalysisManifest.java:82-88`. Same class
  audit: every collection lookup in this validation
  (`RELATIONSHIPS.contains`, the vocabulary `contains`) is null-guarded
  first; `KINDS_BY_LANGUAGE.get(effectiveLanguage)` cannot miss because
  D2 validates the language before the lookup.
- **D5a — new kind error message template** (review round 2, finding 4;
  ordering pinned in round 3, finding 4), satisfying M11/M12's assertions
  and M4's `contains("kind")`:

  > `attestation symbol kind must be one of the <profile> profile vocabulary
  > [<vocabulary joined by ", ">] (kind is a profile-scoped property):
  > <offending kind>`

  For java: `"attestation symbol kind must be one of the java profile
  vocabulary [method, constructor] (kind is a profile-scoped property):
  function"`. Contains: "kind", "java", "method", "constructor", the
  offending value. The vocabulary backing store is an ORDERED
  `List.of("method", "constructor")` (not `Set.of`) so the joined message
  is deterministic across the JDK 17/25 lanes; the null-guard of D4 applies
  to the `contains` regardless.
- **D5 — join triple unchanged.** `Symbol.toAttestationSymbol()` builds
  from `className`/`methodName`/`descriptor` only; constructors carry
  `methodName: "<init>"` (no `'#'`, no blank — passes `AttestationSymbol`'s
  grammar guards unchanged).
- **D6 — out of scope.** `relationship` enum, R2 coverage/attestation
  envelope (FLPATH-5202), the VPE mirror (VPE#53, linked, blocked on us).

## 3. Test matrix (derived from the acceptance list, not from examples)

Cell numbering continues the M-series of `AnalysisManifestTest` (last is M8).

| Cell | Input | Expected (assertions) | RED state |
|------|-------|----------------------|-----------|
| M9  | `kind: "constructor"`, `language: "java"` | loads; `kind` preserved | FAILS |
| M10 | `kind: "constructor"`, no `language` | loads (defaults to java target) | FAILS |
| M11 | `kind: "function"` (python-only), `language: "java"` | rejected; message contains `"java"`, `"method"`, `"constructor"`, `"function"` (D5a template) | FAILS (message) |
| M12 | `kind: "class"`, `language: "java"` (M4's input plus an explicit java language; M4's fixture itself has no `language` field) | rejected; same D5a message assertions (M4's `contains("kind")` also still holds) | FAILS (message; rejection itself already green) |
| M13 | `kind: "function"`, `language: "python"` (doubly invalid — impl-review round 1, finding 1: a single-invalid input would reject under either ordering and pin nothing) | rejected with message containing `"attestation symbol language must be 'java'"` — the language error's distinctive text (`AnalysisManifest.java:80`), pinning that the LANGUAGE check fires first post-GREEN. A plain `contains("language")` pin would not distinguish the two checks if either message ever gains that substring; the distinctive text pins which check fired (round 3, finding 1; prose corrected round 4) | FAILS (today's rejection comes from the kind check, whose message lacks that text) |
| M14 | `kind: null` | rejected with a validation error (never an NPE from the vocabulary `contains` — List.of's ListN null-rejects, same class as Set.of) | green pre-GREEN (today's `"method".equals(null)` is false → kind error) |
| M15 | `kind: "function"`, no `language` | rejected; message contains `"java"` and `"function"` — proves the vocabulary is profile-scoped under the DEFAULTING path (acceptance bullet 4, strongest form) | FAILS (message) |
| M16 | `kind: ""`, and case variants `"Method"` / `"CONSTRUCTOR"` (one cell, three rejection assertions) | rejected as vocabulary misses (boundary-condition rule; no message pins) | green pre-GREEN |
| —   | existing `kind: "method"` manifests | parse unchanged (M1–M3, M6–M8 untouched) | green |

Fixture: `src/test/resources/attestation/example-analysis-manifest.json`
gains one constructor entry
(`org.yaml.snakeyaml.Yaml`, `<init>`, `()V`, `public_entry_point`) — the
SootUp e2e cell `exampleManifestIsIngestedAndTriggersTheAnalysis` proves it
ingests end-to-end (acceptance bullet 1's real-world case).

**Sanctioned existing-test edits** (review round 1, finding 1 — the
acceptance list itself requires the example fixture to gain the entry, so
its two pinned consumers must follow):

- `AttestationReverseChainSootupTest.java:92` —
  `assertEquals(2, manifest.symbols().size())` becomes `3`.
- `src/test/resources/attestation/expected-attestation-analysis.json` —
  regenerated: GREEN runs the cell,
  `AttestationReverseChainJsonWriter.toJson(...)` output is captured and
  reviewed (expected: a third result object for
  `org.yaml.snakeyaml.Yaml#<init>` with no matching facts — a no-match
  result, since `chainFacts()` has no snakeyaml facts), then committed.
  The regeneration is a deliberate golden update, documented in the GREEN
  commit message. Expected third-result shape (review round 2, finding 5 —
  makes the review step mechanical): the results are sorted by displayName
  (`AnalysisManifestAnalysis.java:28-31`), so `org.yaml.snakeyaml.Yaml#<init>`
  sorts LAST (after `org.springframework...`); it must carry
  `mappingStatus: "no_match"` with detail naming the symbol
  (`AttestationReverseChainQuery.java:162-164,179-183`) and empty
  chains/entrypoints/unterminated; the two existing results are unchanged.

## 4. TDD steps

1. **RED_295_01** — add M9–M16 to `AnalysisManifestTest` + constructor
   entry to the example fixture. Failing per the table: M9, M10, M11, M12
   (message), M13 (message ordering pin), M15 (message). M14 and M16 are
   green pre-GREEN but pin the null-guard and boundary behavior. The S17
   sootup cell also fails in RED — `AnalysisManifest.load` itself throws
   the kind rejection for the constructor entry (`AnalysisManifest.java:73`)
   before the pinned `assertEquals` is reached; the golden can only be
   regenerated after GREEN.
2. **GREEN_295_01** — minimal `validate()` change: language check first,
   then null-guarded `KINDS_BY_LANGUAGE` lookup with the D5a message;
   S17 `assertEquals(2→3)`; regenerate the golden (shape above).
3. **REFACTOR_295_01** (only if PMD forces) — keep behavior identical,
   document placement in the commit message.
4. **EVIDENCE_295_01** — gates: `make adapter-test`, `make java-lint`;
   plus confirm the CI `adapter-coverage` lane (merge-blocking, 85% floor —
   new `validate()` branch is measured). Receipt in
   `docs/resolutions/RESOLUTION-295.md`.

## 5. Review loop (front-loaded)

Adversarial plan review subagent (engram-grounded) before implementation;
loop until no new addressable findings and confidence > 0.90. Same loop
post-implementation. Then PR + `@coderabbitai full review` + pipeline watch.

## 6. Residuals (documented, not done)

- R1: no second language profile exists yet; the map is exercised against
  `java` only (M11 proves vocabulary scoping with a python-only kind).
- R2: `LanguageProfile` type promotion deferred (D3).
- R3: VPE mirror is VPE#53, explicitly out of scope here.
