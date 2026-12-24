# DD-001 — Javac-First Resolution and the Degraded-Results Model

Status: ACCEPTED (owner ruling, 2026-12-23)
Deciders: @jordigilh
References: issue #302 (comment 7996173073), PR #370 review rounds,
PLAN-353 §7, PLAN-302, AGENTS.md parser-selection ruling (2026-12-18)

## Context

The adapter analyzes Java source code to produce call facts with
explicit certainty. Its name-resolution layer — the machinery that
determines which type a name refers to, which imports shadow which
bindings, and which members are in scope — was built as hand-rolled
textual logic: regex patterns over masked source text, approximating
the Java Language Specification's scoping, shadowing, and precedence
rules (JLS 6.3, 6.4.1, 6.5, 7.5).

PR #370's review loop (15+ CodeRabbit/OCR rounds, ~25 findings)
produced empirical evidence that this approach does not converge:
every fix reveals a new edge case of the textual approximation.
The findings — lexical scope, shadowing precedence, whitespace
spellings, `$`-in-names, duplicates, unicode escapes, import
malformations — are all things the Java compiler handles correctly
by construction. The textual layer re-implements the compiler's
semantics in regex, and the residual ledger grows every round.

Meanwhile, the codebase already has a javac mirror
(`JavacSourceSymbolIndex`): an in-process javac compilation of the
scanned sources, producing a parallel index of resolved types,
members, imports, and annotations. The mirror is flag-gated
(`flpath.java.symbolindex`, default ON since #66) and advisory.

## Decision

### 1. Javac-first (mirror-primary resolution)

Wherever the adapter needs to understand Java semantics — name
resolution, type hierarchies, imports, annotations, modifiers,
inheritance chains, scoping — the FIRST and PRIMARY authority is
javac (or another established tool that implements the language
correctly by construction). Hand-rolled textual approximations are
the degradation fallback, not the authority.

When the mirror is enabled (default ON):
- The mirror provides the primary answer for resolution consults.
- The textual paths remain as the degradation mode for flag-off,
  mirror-unavailable, and shapes the mirror's filters reject.
- The drift rule inverts: instead of patching textual lookups one
  finding at a time, the mirror provides the complete answer.

We do not re-implement the Java compiler's semantics in regex.
We use the compiler.

### 2. The degraded-results model (not discard)

A file that javac cannot compile is NOT discarded from the scan.
Instead, its results are DEGRADED with explicit visibility:

- Facts provable from the textual layer (bean discovery, explicit
  imports, qualified annotations) are kept and confirmed.
- Facts that depend on the un-compilable parts (wildcard-import
  resolution, inherited-member chains) are declined — the import
  set is unreliable and the binding cannot be proven.
- A fact-level limitation notes the compilation error where it
  affects the fact's certainty.
- A scan-level flag makes the compilation errors visible — never
  a silent degradation.

This follows the adapter's existing principle: "incomplete scans
must be visible." Degradation is not failure. The adapter's job is
accurate facts with explicit certainty — "this fact is confirmable,
but the source had compilation errors" is a valid and useful answer.

### 3. The three-layer architecture

```
Layer 1: javac mirror (primary)
  └─ The compiler's own resolution, native and correct by
     construction. Handles: JLS 6.3/6.4.1/6.5 precedence,
     inheritance chains, import sets, annotations, modifiers,
     lexical scope, unicode escapes (JLS 3.3), $-in-names,
     duplicates, whitespace spellings.

Layer 2: textual extraction (degradation)
  └─ The existing regex/pattern machinery. Remains for flag-off,
     mirror-unavailable, and non-compiling input shapes the
     mirror's shapeIsUsable filters reject. Its residual ledger
     is documented and accepted, not actively closed.

Layer 3: fail-closed guards (last resort)
  └─ For shapes neither layer can resolve (malformed imports,
     unicode-escaped requesting files). These decline — never
     admit — and exist precisely because the input does not
     compile and neither layer can prove the binding.
```

The layers are strictly ordered: consult the mirror first; fall
back to textual when the mirror is unavailable; apply fail-closed
guards when neither can resolve.

## Implementation roadmap

| Phase | Scope | Vehicle |
|---|---|---|
| Arbiter-level mirror check | Wildcard admits from compilation-error files are declined | S2b (#354) — LANDED (the compiled-state consult, the R1 skip-set, and the R2 veto-site design; receipts in PLAN-354 §5.1/§5.6) |
| Mirror-primary generalization | Each textual conjunct gains its mirror-primary counterpart | S2b (#354) — PARTIALLY LANDED: the injection mint, the Resource binding, the @VetoedProducer veto site, the producer admit (FIX batch M2), the member table (W4's three mint-path consumers), and the Phase-D scope consult carry the consult; the remaining textual conjuncts keep the textual layer as their DEGRADATION-and-primary layer with receipted residuals (PLAN-354 §5.2.1's W4 census; the site-3 and bandMethodParamsShadow owner follow-ups) |
| Degraded-results model | Fact-level limitations, scan-level flags, per-file error reporting | S2b (#354) — LANDED (the javacCompileErrorDegradedFiles non-blocking channel, R8; the R9 dependency-gap receipt) |
| Guard-family retirement | Malformed-import textual guards become degradation-only | S2b (#354) — LANDED (skipped on COMPILED_CLEAN at BOTH consult sites — the injection arbiter and the producer admit; guards consulted only where the compiled-state verdict is unavailable) |

## Consequences

### Positive
- The residual ledger collapses: multi-level inheritance, super-
  interface chains, lexical scope, unicode escapes, `$`-in-names,
  import malformations, duplicates — all "javac already knows."
- Future edge cases of JLS precedence are prevented, not patched.
- Non-compiling input is handled with explicit degradation, not
  silent processing or wholesale discard.
- The textual path's maintenance burden shrinks (it's the fallback,
  not the authority).

### Negative (accepted)
- The mirror adds compilation cost (in-process javac, cached per
  scan — amortized).
- Flag-off deployments get the textual path's residual ledger
  (documented, accepted, not actively closed).
- The degraded-results model requires new diagnostic plumbing
  (fact-level limitations, scan-level flags) — S2b scope.

### Neutral
- The existing test fixtures that use non-compiling input continue
  to work — they test the degradation path, which is still the
  documented behavior for those shapes.

## Related decisions

- AGENTS.md parser-selection ruling (2026-12-18): javac-first for
  Java SYNTAX parsing. This decision extends it to SEMANTICS
  (name resolution, binding, inheritance).
- AGENTS.md "incomplete scans must be visible": the degraded-
  results model is the application of this principle to
  compilation errors.
- Issue #302 comment 7996173073: the owner's ruling that started
  this decision.
