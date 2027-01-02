# PLAN-417 — sequencing (S2b-0, #417)

The SPEC OF RECORD is the DD: `docs/design/imports-001-parse-only-
import-facts.md` (the `imports` area, 001). This plan holds only
what the DD excludes: sequencing, the re-derivation obligations,
and the lane discipline. The reading order is DD first, plan
second (conventions-001).

## Sequencing

1. Owner ratification of the DD (Status: DRAFT → ACCEPTED) on the
   commissioning issue.
2. Rebase onto current main. The DD was derived against a main that
   has since advanced (the mirror/DD-002 slices landed; the arbiter
   gained the mirrorClean skip-set and the escape-resolution
   consult; the producer arm moved to CdiProducerAdmission; the
   repository query consult to RepositoryEscapeResolution) — none of
   it touches the DD's contracts, all of it moves the line cites.
3. RED_01 obligations (before any GREEN):
   - re-derive the census line-cites and the guard-table arm-head
     placements against the rebased head (the DD's consumer table
     is revision-independent; the placements are this plan's sweep
     inventory);
   - run the mandatory pin-classification sweep across the pin
     homes (the DD's Requirements #4 classes; the per-test-file
     inventories live in the classification run's receipts, never
     here);
   - verify the frozen-view consumer list against the rebased head
     (the two escape readers named in the DD's Interfaces).
4. The TDD lane: RED holds the failing cells (the DD's acceptance
   families as the cell homes) plus, if unavoidable, a
   behavior-neutral compile stub, documented; GREEN the minimal
   fix; REFACTOR per the staged gate; EVIDENCE the gates and probe
   receipts. Doc commits land as ordinary commits.
5. The landing amends the two convention surfaces (the DD's
   Requirements #6): conventions-001's numbering ledger gains
   `imports` 001; AGENTS.md's parser-selection exemption sentence
   drops the import-line carve-out.

## Pointers

- Commissioning issue: #417 (absorbing #403). Parent: #354, the
  DD-001 javac-first line.
- The DD: `docs/design/imports-001-parse-only-import-facts.md`.
- Corpus: DD-001, DD-002, mirror-001, mirror-002,
  conventions-001/002.
- The probe battery: the pinned Temurin 17.0.21.1+2 scratch run
  (raw-render receipts in the session's ephemeral documents and the
  PR record; never the tree).
- Decision debt: view unification, the choke-point predicate
  (#444), the blanket escape narrowing (#302) — the DD's Open
  questions.
- Sibling slices: the #425 re-cut re-derives against THIS slice's
  facts (its PR closed unmerged; the cross-slice ack — zero direct
  matcher calls, zero divergence shapes — is receipted on the
  issue); tracker #302 (the count-mint residual family).
