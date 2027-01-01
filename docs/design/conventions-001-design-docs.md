# Design-Document Conventions

Status: ACCEPTED (owner ruling, 2026-12-30 — the naming chain ruled
in the #462 slice session: area prefixes over a global kind prefix,
per-area sequence numbers, issue linkage internal to the header)
Deciders: @jordigilh
References: DD-001, DD-002 (the pre-existing root docs, names
retained), the #462/#470/#463 slice chain, docs/design/binding-001
and binding-002 (the first docs named under this convention)

## Changelog

- rev 1 (2026-12-30): the format ruled — area prefix, per-area
  sequence, issue linkage in the header (pull 473).
- rev 2 (2026-12-30): the DD-first rule + the retroactive
  exception (pull 476).
- rev 3 (2026-12-30): the changelog mandate + the template's
  section list folded into the content rule (pull 476).
- rev 4 (2026-12-30): the numbering ledger gains `admission` 001
  (the sealed-admission area: the production-code core) (pull 478).
- rev 5 (2026-12-31): the numbering ledger gains `admission` 002
  (the sealed-admission extension for non-compiling input) (pull 481).
- rev 6 (2027-01-01): the numbering ledger gains `producer` 001 (the
  producer-evidence admission and qualified-canonical consult — the
  243-C/D lane).
- rev 7 (2027-01-01): the numbering ledger gains `mirror` 001 (the
  javac mirror's per-file compiled-state consult — a RETROACTIVE
  DD, the slice predating the DD-first rule) (pull 486).
- rev 8 (2027-01-01): the amendment flow ruled — design changes
  land in the DD first; the plan and code adjust after; the DD is
  never back-filled from a landed implementation change (owner
  ruling in the PR 486 session).
- rev 9 (2027-01-01): the numbering ledger gains `harness` 001 (the
  capture-harness delegation-first design — the Spring/Quarkus harness
  lane).

## The format

A design document lives at:

    docs/design/<area>-<NNN>-<slug>.md

- **`<area>`** — the prefix names the subsystem or domain the design
  governs. It must capture the essence of the design, never a
  generic kind label: `binding` (the @Target binding model),
  `admission` (the sealed-admission / supplier-predicate lane),
  `conventions` (this document's domain). A new area is minted when
  a design genuinely fits no existing one — never one area per
  document.
- **`<NNN>`** — sequential WITHIN the area, zero-padded to three
  digits (`001`, `002`, …). The sequence is allocated at the
  document's creation and never reused; a superseding document takes
  the next number, it does not renumber its predecessor.
- **`<slug>`** — kebab-case, names the design (what it decides or
  specifies), not the issue that commissioned it.

## Issue linkage

The commissioning issue lives in the document's header
(`References:`), never in the filename — unless the owner rules a
specific reason to promote it (e.g. two competing designs for one
issue). Issue numbers in filenames are the exception, not the
default.

## The header shape

Every design document opens with:

    # <Title>
    Status: <DRAFT | ACCEPTED> (who ruled it, when)
    Deciders: <@owner>
    References: <issues, PRs, prior docs, receipts>

`DRAFT` flips to `ACCEPTED` when the owner ratifies (on the
commissioning issue, or in chat for cross-cutting docs). A ratified
document is amended IN PLACE; an amendment of a ratified spec posts
to its ratifying venue.

## DD-first, and the retroactive exception

A design document is written BEFORE its slice's implementation:
derive → adversarial review → owner ratification → implement
against the ratified text. A RETROACTIVE DD — back-filled from
already-decided receipts (owner rulings, probe batteries, a
predecessor loop) — is a marked exception, never the default: its
Status line says RETROACTIVE, its verification bar is transcription
fidelity (every claim traces to a corpus fact), and where the doc
and the code disagree, the doc is suspect.

**The amendment flow (owner ruling, 2027-01-01):** a change to a
slice's DESIGN lands in the DD FIRST — the plan and the code adjust
after, in that order. A design delta discovered mid-implementation
re-enters through the DD (amend → plan adjusts → implement); the DD
is never back-filled from a landed implementation change. The plan
derives from the DD and holds only what a DD excludes; the reading
order is DD first, plan second.

## Content rules

Requirements, design, acceptance cells, probes, gates, residuals —
plus the template's sections (conventions-002): the Changelog
(amendment history, one line per revision), Terminology,
Non-goals, Interfaces, Alternatives considered, and Open
questions — and NOTHING else. Sequencing prose, round ledgers,
and per-cell execution inventories are process artifacts: they
live in commit messages and the working session's ephemeral
documents, never here. A design document is bounded to its slice;
a cross-slice decision is its own document.

## Legacy

`DD-001-javac-first-resolution.md` and
`DD-002-fallback-lane-declines-on-blindness.md` predate this
convention and keep their names; retroactive renaming is out of
scope. They count as the root's cross-cutting decisions; their
successors follow this format.

## Where the numbering stands

- `admission`: 001 (the Universe's supplier-edge admission, the
  production-code core), 002 (the extension for non-compiling
  input).
- `binding`: 001 (the supplier rule family), 002 (the
  whole-argument-list validator + verdict).
- `producer`: 001 (the producer-evidence admission and the
  qualified-canonical consult, the 243-C/D lane).
- `harness`: 001 (the capture-harness delegation-first design, the
  Spring/Quarkus harness lane).
- `conventions`: 001 (this document), 002 (the design-doc
  template).
- `mirror`: 001 (the javac mirror's per-file compiled-state
  consult — RETROACTIVE).
