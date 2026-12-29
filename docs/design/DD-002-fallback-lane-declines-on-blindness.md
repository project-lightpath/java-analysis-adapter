# DD-002 — The Fallback Lane Declines on Blindness (the Parameter-Path Escape Contract)

Status: ACCEPTED (slice ratification, issue #444; owner-question audit 2026-12-28)
Deciders: @jordigilh (the standing decline-first option ladder), the
implementation session
References: issue #444 row 1, PLAN-444 (§2.2, §8 R2), PR #437's GREEN_05
design (CR-R11 5064147775, the FIX_36 census amendment), DD-001 (the
degraded-results model), JavacFrameworkQualifierFamilies.java:178-240
(the conjunct and its recorded residual), MintArbitrationImportGuards
.java:68-89 (the null-scanner retention trade), issue #425 (the named
closure)

## Context

A Spring injection parameter carrying a QUALIFIED CANONICAL qualifier
(`@jakarta.inject.Named("special")`) on a file bearing a JLS 3.3 unicode
escape lost its family silently on every lane the javac index could not
attribute (flag off; an ambiguous or absent index lookup; the
`countsMatch=false` phantom arm). The emptied request then bound the
injected bean at POSSIBLE — the empty-relaxation class: a match built on
a disproven premise, invisible as a loss (probed, PLAN-444 §2.1).

The fix (issue #444 row 1) routes those uncorrelated-but-aligned lanes
through the correlated lane's own per-parameter JFQF consult and decline
aggregation. That consult's escape conjunct uses the BLANKET
`unicodeEscapePresent` detector, not the facts-gated
`unicodeEscapeOutsideImports` — and the difference is observable: on a
file whose ONLY escape sits inside an import statement (javac decodes
it; the facts-gated predicate admits), the pre-fix tree minted
`[Named:special]` while the fixed tree declines (two-sided probe,
PLAN-444 §8 R2).

## Decision

1. The parameter fallback lane RIDES the correlated lane's consult
   verbatim — one decline contract for every lane (the arm-parity drift
   rule), inheriting GREEN_05's blanket-detector trade rather than
   re-deriving a per-lane predicate.
2. On lanes the index cannot attribute, blindness DECLINES: the two
   escape positions (import territory vs out of it) are textually
   indistinguishable without the ImportTree facts, and admitting on
   blindness re-opens the false-certainty class (AGENTS's primary bug
   class). Decline is the safe direction; the import-position shape's
   over-decline is the price.
3. The over-decline is RECEIPTED, not hidden: PLAN-444 §8 R2 carries the
   two-sided probe, and the pre-fix "correct mint" on that shape is
   recorded as an artifact of the unguarded path (the same path that
   minted the wrong-POSSIBLE defect), not as a capability the fix
   removed.

## Consequences

- The R2 shape (import-position escape + qualified canonical parameter
  qualifier, uncorrelated lane) declines where it admitted before — a
  narrow, contrived-shape capability delta, uniform with the bean and
  producer arms' standing trade.
- The closure is the javac-first import-resolution consult (the #425
  family): swapping the blanket detector for the facts-gated one at the
  conjunct — a cross-arm contract change (four consumers), each needing
  its own probe matrix, and the round-15 "one-blindness-view predicate"
  choke-point question. NOT this slice's scope; the ledger names it.
- The matched fact keeps forming under the decline (UNRESOLVED, with
  `qualifier_mirror_unattributed` evidence) — the binding is reported,
  never trusted, per DD-001's degraded-results model.

## Receipts

- Two-sided R2 probe: pre-fix `a2786c07` minted `[Named:special]`;
  the fixed tree declines with `demo.ImportEscapeConsumer#
  ImportEscapeConsumer(1)[0]` (scratch probes, outside the tree).
- The suite (~3,000 executions) flips nothing on covered shapes.
- The full reasoning chain: owner-question audit, 2026-12-28 (the
  capability-delta interrogation on PLAN-444's push path).
