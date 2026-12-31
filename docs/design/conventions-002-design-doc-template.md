# The Design-Document Template

Status: ACCEPTED (owner rulings 2026-12-30: the format convention,
the instrument rulings, the changelog mandate)
Deciders: @jordigilh
References: conventions-001 (the format), DD-001/DD-002 (the
decision-record shape), binding-001/binding-002 (the design-first
shape, and the failure receipts that forced each section below)

The template. Copy it; delete any section that genuinely has no
content, and say so in one line rather than silently dropping it.

```markdown
# <Title> (<issue or domain>)

Status: <DRAFT | ACCEPTED> (who ruled it, when)
  [— RETROACTIVE: written from decided receipts, not DD-first;
  where this doc and the code disagree, the doc is suspect.]
Deciders: <@owner>
References: <issues, prior docs, probe batteries, verbatim receipts>

## Changelog
One line per revision — what changed, when, and the ruling or
receipt that drove it. Amendment history ONLY: round transcripts
live in the PR threads, never here.

- rev <N> (<date>): <what changed> — <ruling/receipt>.

## Context
The subsystem this design governs; what exists around it; why
this design is needed. Facts only — no status of in-flight work.

## Terminology
The domain language defined once, each term with its one-line
definition. A reader never re-derives jargon.

## The design
The contracts, decision procedures, and invariants — written so
any implementation can be checked against them.
Revision-independent: no LANDED/OPEN language, no references to
a moving branch; everything states the target state.

## Non-goals
What this design deliberately does not touch (frozen surfaces,
out-of-scope subsystems). Explicit exclusions, not limitations.

## Interfaces
What this design exposes and consumes — the seams neighboring
slices contract against.

## Alternatives considered
What was rejected and why. An unrecorded rejection is a review
round waiting to happen.

## Requirements
Derived FROM the design, as consequences — never a bug list,
never a work order. Implementation status lives on the
commissioning issue.

## Acceptance cells
Probe receipt → expected verdict, one row per cell, each
citation naming its battery. The verifier of everything above.

## Open questions
Decision debt stated explicitly, each needing an owner ruling.
What the design cannot yet decide — distinct from Residuals,
which are what it rejects covering.

## Residuals
What the design deliberately does not cover, each with its
reason class.

## Budget, gates
The ceiling, the gate list, the stop condition.
```

Each section exists because of a paid failure: the Changelog
because binding-001's three revisions left no in-doc record;
Terminology because reviewers re-derived the supply-state
language; Non-goals because the frozen-surface boundary was lost
in restructuring; Interfaces because the consumer seam is the
coordination mechanism between slices; Alternatives because
unrecorded rejections get re-litigated; Requirements-as-
consequences because bug-list deltas drift against moving
branches; battery-qualified cells because of the p-id collision;
revision-independence because the LANDED ledger churned every
review round.
