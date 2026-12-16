# PLAN-243-CR3-R18 — the call-site discrimination conjunct (bot 4950762814 on 4935586428)

Branch `issue-243-heavy-lifts-v2` (head `07a8d609`, pushed, gates green).
The bot's third escalation on the extraction-completeness thread,
verbatim:

"At Line 1538, a call-site phantom can satisfy the indexed member's
name-and-line match. Without a disqualifying error, classifyRetention
can then treat the missed override as certainly absent. K235b tests
that shape with a parse error, but not without one. ... An
error-free regression for the same-line case would verify a fix that
distinguishes declarations from call sites or abstains."

This is the residual R17's fresh-eyes probed and the oracle javadoc
receipted as contrived follow-up scope: a missed override whose OWN
BODY mints a same-name phantom AT THE DECLARATION LINE
(`@Override public <T> @Ann235 String init(Helper235 h) { return
init(h); }` — all on one line) satisfies the {name, line} match on
an ERROR-FREE file. The bot demands it closed in-PR.

## The fix — the ARITY conjunct (call-site discrimination)

Add to the member match: an extracted declaration counts toward an
index member ONLY if its receiver-tolerant metadata arity equals the
index member's javac parameter count —
`receiverTolerantArity(file, method, member.parameterTypes().size())`
(the existing helper, InheritedInjectionKeys:1815 — raw extractor
parameter count == effective arity, or == effective+1 with a leading
`this` receiver; javac excludes receivers, the extractor counts
them — K188/K199/K200's pinned class).

THE DISCRIMINATION (probed R17, re-probe at RED): the phantom's
captured "parameters" are the CALL ARGUMENTS — `init(h)` /
`init(null)` are single-token arguments DROPPED by the
`SourceMetadataScannerTextLayer19.parameters` separator rule
(`separator < 0 → continue`, :212-221) — so the phantom's raw arity
is 0, while the index member's javac arity is 1; 0 ≠ 1 and 0 ≠ 2
(the receiver arm) → NO tolerant match → abstain. A REAL
declaration (`init(Helper235 h)`) captures arity 1 == the index
member's 1 → attested.

MATCH FORM: per-INDEX-MEMBER greedy matching (each index METHOD
member of a base name must find one UNCONSUMED extracted declaration
with the same line AND a tolerant-arity match; a consumed declaration
cannot satisfy two index members). Direction is fail-safe: a greedy
miss where a perfect matching exists over-abstains (safe); a greedy
match is always a real edge (each asserted edge is checked
individually). The former multiset per (name, line) is the arity-
less special case; K235a/K234's kills carry over (their abstention
paths do not depend on the arity conjunct — re-verify at GREEN).

RECEIPTED RESIDUAL (smaller, still admit-direction, contrived): a
phantom whose call-argument count HAPPENS to equal the missed
declaration's formal count (`init(helper)` — two-token argument →
arity 1 == 1). Single-token arguments are dropped; a COMMA-separated
multi-token argument list mints real arity. The K236 fixture pins the
DROPPED class (the R17-probed `init(h)` shape); the equal-arity
phantom class is receipted as the standing contrived residual (the
same-line shape + an arity-colliding call — closing it needs
declaration-formal SHAPE discrimination, e.g. parameter type-text
matching, follow-up scope). PROBE at plan review: exactly which
argument spellings mint which arities (`init(a)` vs `init(a.b)` vs
`init(a, b)` vs `init(x[0])`).

## TDD cells

- K236 (RED, the error-free same-line composite): the K235b shape
  WITHOUT the parse error — child
  `@Override public <T> @Ann235 String init(Helper235 h) { return init(h); }`
  on ONE line, fresh k236 root, Helper236 present (the wiring
  discipline), Ann236 top-level. Pre-fix: the phantom satisfies the
  {name, line} match → DEFINITE (run-observed); the arity conjunct
  abstains → POSSIBLE + the witness-cap limitation. This is the
  bot's demanded "error-free regression".
- K236b (control, born-green): the SAME shape with a REAL extracted
  declaration — annotation BEFORE the type-parameter clause
  (`@Override public @Ann236 <T> String init(Helper236 h) { return
  init(h); }`) — the header is extractor-VISIBLE (arity 1 == 1, the
  self-call phantom is an EXTRA extractor declaration, harmless),
  the point is CLAIMED (leg 2, suppressed — 0 facts). Pins that the
  arity conjunct does not break the claim path.
- Controls re-run green: K234 a-e, K235 a-b, K184/K185/K188/K188b/
  K199/K200/K213/K226 (the full neighborhood — the arity conjunct
  must not over-abstain any existing attestation; K188b/K199/K200
  are the receiver-bearing discriminators).
- Mutations: M61 (remove the arity conjunct — revert to the R17
  multiset) → K236 reds (its only expected kill); M59/M60/M57/M58
  re-verified (K235b/K235a/K234+K235/K184/K185/K234c-d).

## Probes (before RED)

(a) Arity capture: phantom `init(h)` → raw 0 (dropped single-token);
  real `init(Helper236 h)` → raw 1; `init(a, b)` → raw 2;
  `init(a.b)` → raw 1? (the separator splits on comma — a dot does
  not; PROBE — this decides the receipted-residual wording).
(b) The receiver arm on the conjunct: a receiver-bearing REAL
  declaration (`Child236 this` first param) with index arity A —
  tolerant match A+1-with-this (the K188b shape, by suite run).
(c) Varargs: `init(String... a)` — index parameterTypes size 1
  (erased array), extractor raw arity 1 (PROBE the captured
  parameters text).
(d) javac legality of the K236 fixtures on the pinned JDKs (the
  self-call overload resolution inside the missed override).

## Blast radius

Every attestation-consuming cell (the K184-K235 neighborhood + the
full suite): the conjunct narrows the extractor-side match set, so
the failure direction is OVER-abstention of existing DEFINITEs —
the full suite is the pin; the neighborhood runs per item. The
receiver-tolerance arm is mandatory (without it every
receiver-bearing child over-abstains — K188b/K199/K200 red).

## Stale prose

- extractionAttestedByIndex's javadoc: the RECEIPTED RESIDUALS (ii)
  paragraph — the same-line body phantom moves from "the one
  standing shape" to CLOSED-by-K236; the new standing shape (the
  arity-colliding phantom) receipted.
- classifyRetention's javadoc residual paragraph: same update.
- The R17 plan's residual receipts: superseded-note (the
  follow-up-scope pointer now points at R18's landed fix).

## Sibling sweep

The conjunct lives in the existing member match
(extractorLineCounts / its replacement) — no new consumers of
absence-as-certainty; the R16/R17 sibling-sweep receipt carries.
The arity machinery (receiverTolerantArity) is REUSED, not copied
(single-sourced at its existing site).

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K236 red by run),
GREEN, mutation M61 (+ M57-M60 re-verified), full gates; impl review
+ fresh-eyes; push; receipt on the bot's 4950762814 reply;
@coderabbitai full review; never resolve the thread ourselves.

## Revision log

- REV 1 (2026-12-16): consolidated from the bot's 4950762814 reply,
  the R17 fresh-eyes probe receipts (the phantom arity-0 rule), and
  the receiverTolerantArity read (:1815-1829, its three-site
  precedent javadoc).
