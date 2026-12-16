# PLAN-295 — AnalysisManifest: per-language kind vocabulary (accept `kind: "constructor"` for Java)

Issue: #295. Branch: `issue-295-constructor-kind` (from origin/main 6fe54ecd).

## 0. Confidence score

**0.93.** Validation-only change, single validation site, downstream consumers
proven not to read `kind` (preflight via Engram `find_referencing_symbols` +
`zvec_grep_search` on 2026-12-15). Residual uncertainty: (a) whether the
review loop demands a `LanguageProfile` type rather than a map constant
(already addressed — see design ruling D3), (b) VPE-side mirror is out of
scope (vulnerability-prioritization-engine#53, blocked on this issue).

## 1. Problem

`AnalysisManifest.validate()` accepts exactly one `kind` value, `"method"`.
A Java constructor cannot be represented, contradicting ADR-0058 `SYM-02`.
Concrete case: CVE-2022-1471, `org.yaml.snakeyaml.Yaml#<init>()V`.

## 2. Design rulings

- **D1 — vocabulary is a property of the language profile.** One map
  constant, `KINDS_BY_LANGUAGE: Map<String, Set<String>>`, keyed by the
  symbol's *effective* language. Adding a language later adds a profile
  entry, not a new `if` (issue's own note, mirrored in VPE#53).
- **D2 — effective language.** `symbol.language() == null` resolves to the
  consumer's target language, `java`, unchanged (acceptance bullet 3). The
  existing language check (non-java rejected, message contains "language")
  runs BEFORE the kind check, so the profile lookup always hits a known
  profile. Ordering change (kind was checked first) is behavior-neutral for
  every currently-rejected input: all kind values that were rejected remain
  rejected, and the language rejection for e.g. `language: "python"` fires
  before the kind error instead of after — the pinned message content
  (`contains("language")` in M5) still holds.
- **D3 — no new `LanguageProfile` type.** A single-class validation change
  does not warrant a new abstraction; the map IS the profile registry. A
  future second language (python, VPE consumer) may promote the map to a
  type — recorded as residual R2.
- **D4 — `kind: null`** falls out of the vocabulary lookup as a rejection
  (null is not in any Set), same class of error as today's message; the
  error text names the profile and its vocabulary per acceptance bullet 2.
- **D5 — join triple unchanged.** `Symbol.toAttestationSymbol()` builds
  from `className`/`methodName`/`descriptor` only; constructors carry
  `methodName: "<init>"` (no `'#'`, no blank — passes `AttestationSymbol`'s
  grammar guards unchanged).
- **D6 — out of scope.** `relationship` enum, R2 coverage/attestation
  envelope (FLPATH-5202), the VPE mirror (VPE#53, linked, blocked on us).

## 3. Test matrix (derived from the acceptance list, not from examples)

Cell numbering continues the M-series of `AnalysisManifestTest` (last is M8).

| Cell | Input | Expected |
|------|-------|----------|
| M9  | `kind: "constructor"`, `language: "java"` | loads; `kind` preserved |
| M10 | `kind: "constructor"`, no `language` | loads (defaults to java target) |
| M11 | `kind: "function"` (python-only), `language: "java"` | rejected; error names the java profile and its vocabulary |
| M12 | `kind: "class"`, `language: "java"` (M4 today) | still rejected; error names profile + vocabulary |
| M13 | `kind: "constructor"`, `language: "python"` | rejected by the language check (M5 unchanged) |
| M14 | `kind: null` | rejected (vocabulary miss, not NPE) |
| —   | existing `kind: "method"` manifests | parse unchanged (M1–M3, M6–M8 untouched) |

Fixture: `src/test/resources/attestation/example-analysis-manifest.json`
gains one constructor entry
(`org.yaml.snakeyaml.Yaml`, `<init>`, `()V`, `public_entry_point`) — the
SootUp e2e cell `exampleManifestIsIngestedAndTriggersTheAnalysis` proves it
ingests end-to-end (acceptance bullet 1's real-world case).

Existing-test edits: M4's error assertion (`contains("kind")`) stays valid
with the new message; M4/M5 are NOT edited — the plan sanctions only
ADDING cells M9–M14 and the fixture entry. If the new message text breaks
M4's assertion, the sanctioned fallback is to keep the substring "kind" in
the new error message (it naturally contains it).

## 4. TDD steps

1. **RED_295_01** — add M9–M14 to `AnalysisManifestTest` + constructor
   entry to the example fixture. Failing: M9, M10 (rejection today), M11
   message content. M12–M14 already green (pin the new message shape).
2. **GREEN_295_01** — minimal `validate()` change: language check first,
   then `KINDS_BY_LANGUAGE` lookup with a profile-naming error message.
3. **REFACTOR_295_01** (only if PMD forces) — keep behavior identical,
   document placement in the commit message.
4. **EVIDENCE_295_01** — gates: `make adapter-test`, `make java-lint`;
   receipt in `docs/resolutions/RESOLUTION-295.md`.

## 5. Review loop (front-loaded)

Adversarial plan review subagent (engram-grounded) before implementation;
loop until no new addressable findings and confidence > 0.90. Same loop
post-implementation. Then PR + `@coderabbitai full review` + pipeline watch.

## 6. Residuals (documented, not done)

- R1: no second language profile exists yet; the map is exercised against
  `java` only (M11 proves vocabulary scoping with a python-only kind).
- R2: `LanguageProfile` type promotion deferred (D3).
- R3: VPE mirror is VPE#53, explicitly out of scope here.
