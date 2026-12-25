# RESOLUTION-418 — slice 1a (#418): the OCR ensemble loop register

The pre-push OCR loop for `split-s2b-1a` (base f33d3858, issue #418).
Full plan of record: `docs/plans/PLAN-418.md`. This document is the
per-round disposition ledger the ocr-gate-loop skill requires
(GitHub threads carry only direct responses, never this register).

## Round trend (the class lens governs)

| Round | Union | HIGH | Shape |
|-------|-------|------|-------|
| 1 (9e20bc36) | 25 | 1 (probe-verified bug) | architecture/grammar findings live |
| 2 (19e8f094) | 19 | 2 (both refuted) | test-hygiene/prose |
| 3 (58ba9883) | 14 | 1 (refuted) | prose/hygiene tail |
| 4 (6bb567dc) | 18 | 2 (1 real revert + 1 standing) | tail + the character-class dispute |
| 5 (014e0a5d) | 14 | 2 (both the same dispute) | the dispute + re-derivations |
| 6 | pending | — | the exit pass |

## Fix commits

- **FIX_01 (09d5e131)**: re-entrancy-safe fileScoped memo — the
  coverage gate's parallel run caught k373's "Recursive update" (the
  new escape guards nest a computeIfAbsent inside the arbiter's
  memo lambda). ThreadLocal sentinel; verdicts identical.
- **FIX_02 (1ffe9e81)**: the four area reviews' batch — k353u
  fixture, k353 direct pin, ten javadoc honesty fixes, per-site #419
  receipts, the TL12 owner-null guard.
- **FIX_03 (f7829c75)**: the synthesis round — the LOST-VETO
  regression (the QCR escape decline broke the veto class's own
  "qualified always applies" contract; 1a-introduced, pre-slice the
  qualified veto held) fixed with fail-armed RAW fallbacks at both
  veto consumers; k44c RED→GREEN.
- **FIX_04 (9e20bc36)**: the fixture-pass receipts (three
  pre-existing decline-direction gaps, all closure #409/#417).
- **FIX_05 (e1d0a3ac)**: ensemble round 1 — the probe-verified HIGH
  (TL14 same-package fabrication) hoisted; sibling sweep (TL21, TL09);
  MAIG/QCR/ArcVeto polish; cells.
- **FIX_06 (19e8f094)**: the TL14 hoist REVERTED — the blanket
  same-package decline regressed the escape-hybrid matrix cells
  (legitimate resolutions through escape-bearing candidate files);
  the issue's own #409 pitfall rule governs (pin current, don't fix);
  the cell inverted to pin CURRENT behavior.
- **FIX_07 (274fa426)**: round 2 — both HIGHs refuted by probes; the
  asw cell's premise corrected against a probe (the class-header
  value declines too — the whole route family drops); in-fixture
  positive controls for k44b/k44c.
- **FIX_08 (58ba9883)**: round 3 — the sentinel "not re-entrant"
  HIGH refuted (the nested early return has no finally); hygiene
  tail; the TL09 baseline entry re-keyed at CC 17.
- **FIX_09 (6bb567dc)**: round 4 — the NULL-SCANNER MEMOIZATION
  REVERT (the FIX_05 routing had removed caching the WeakHashMap
  provided all along); the character-class javac precision (v1).
- **FIX_10 (014e0a5d)**: round 5 — the definitive four-case javac
  battery (ISO-control ignorables dropped anywhere in an identifier;
  format ignorables dropped only at token start, kept mid-identifier;
  JLS 3.8's text predicts the opposite — k198's collide probe and
  this battery are the receipts); com/other.Foo stub added so the
  same-package counterfactual compiles; the '@ interface' boundary
  shapes probed declining (refuted).

## Standing dispositions (re-derive every pass, by construction)

- **The #419 decline twins**: the slice contract assigns the
  escape-consumed cells to #419 (the issue's own boundary: "no
  stubs, no escapes"); the tracker's cell list names them; every
  guard site carries the in-tree receipt. Owner-anchored in the
  issue text — the phase-boundary case, never re-fixed in-loop.
- **arcMethodVeto interim deadness**: #356 wires the consumer; the
  receipt is at the method; the pin cell covers all three arms.
- **The mid-identifier FORMAT tolerance**: k353u's parser-recognition
  PIN is the spec's deliberate boundary (the ONE-parser discipline).
- **The MAIG blanket sentinel's caching cost**: the one-line
  invariant over mid-compute-unknown maps; nested consults are rare.
- **The ignorable-blind shadow lookups / same-package escape admit /
  silent escape declines**: pre-existing main classes, decline-
  direction or pinned-current, closure #409/#403/#417.

## Probes of record

- Fifteen fixture-compile probes (pinned JDK 17.0.21.1) + the FIX_46
  regex boundary/timing matrix (Java probe, linear).
- The Recursive-update repro (k373 stack); the lost-veto repro
  (k44c RED); the TL14 same-package fabrication repro (HIGH round 1);
  the hoist-regression bisection (escape-hybrid lane).
- The four-case ignorable battery (C1 NUL segment-leading exit 0;
  C2 NUL mid-segment exit 0; C3 ZWNJ segment-leading exit 0;
  C4 ZWNJ mid-segment "package does not exist").
- The '@ interface' boundary probes (all decline).
- isJavaIdentifierPart/isIdentifierIgnorable probes for \u200C.

## Gates

Six gates EXIT 0 at every fix HEAD (adapter-test, java-lint with the
re-derived baseline, adapter-coverage floor met, java25-e2e,
supply-chain-scan, license-inventory). Coverage floor notes: the
java25 lane joins the denominator under the digest guards; the lint
baseline is RE-DERIVED per round (never extended): WBR GodClass
WMC=97, adjudicateRaw NPath 30625/cognitive 39/CC 28, TL21 GodClass
WMC=49, TL09 knownOwnerType CC 17, TL14 resolveReferenceType CC 15.
