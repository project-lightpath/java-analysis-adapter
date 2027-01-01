# The Javac Mirror's Per-File Compiled-State Consult (#420)

Status: RETROACTIVE — the slice predates the DD-first rule
(conventions-001 rev 2); written from decided receipts (PLAN-420 and
its §0 amendment, PR #486's cells and round receipts). Where this doc
and the code disagree, the doc is suspect.
Deciders: @jordigilh
References: issues #420, #354 (parent), #419 (1b's DECLINE
CORRECTION), #425 (the parallel import-resolution consult and its §9
rebase contract), #410 (the snapshot fence), PLAN-420, PR #486;
DD-001 (javac-first resolution), DD-002 (the fallback lane declines
on blindness — the lineage this extends); admission-002 (the
non-compiling-input extension — the sibling sealed lane);
conventions-001, conventions-002

## Changelog

- rev 1 (2026-01-01): the retroactive transcription — the slice's
  design decisions extracted from PLAN-420, the CR round receipts,
  and the pushed cells (PR #486).
- rev 2 (2026-01-01): the CR 15:04 round's design deltas, per the
  amendment flow — the alias association gains the
  package-annotations clause (a symlinked package-info alias returns
  the same annotations as the compiled path); the acceptance
  condition gains lane-uniformity (every expected fact holds on the
  pinned JDK 17 lanes AND on an unclamped JDK 21+ runtime); the
  acceptance table gains the veto no-occurrence control, the k-family
  lane-uniform rows, and the package-info alias arm.
- rev 3 (2026-01-01): Open questions gains the battery-wide
  lane-uniformity inventory (the empirical JDK-25 sweep: 43 cells,
  five closed in this slice, the owner ruling on the ~38 remaining)
  and the packageAnnotations accessor's non-fenced status;
  Residuals gains the differently-named package-info alias corner.
- rev 4 (2026-01-01): the inventory's attribution corrected per the
  CR follow-up comment — the ~38-cell failure mode is THIS design's
  consult (a regression on unclamped runtimes), not pre-existing
  lane dependence; the owner ruling is framed against the
  PR-granularity hard-threshold rule (stop-and-escalate, never
  fix-through in-round).
- rev 5 (2026-01-01): three qualifications from the CR round-4
  pass — the degradation-lanes clamp bullet scoped to the usable
  gate (the escape lift stays clamp-tolerant); the
  package-annotation alias guarantee and Requirement 7 qualified to
  spellings that collect (the differently-named corner); the veto's
  armed null-fallback gains the proven-foreign-binding exception.

## Context

The javac mirror (`JavacSourceSymbolIndex`) compiles the selected
source set in one in-JVM task and answers name-resolution and
member-shape questions from the parsed and attributed elements.
Before this design, its per-file surface answered from empty-map
lookups: a javac-CLEAN file and a file the mirror never saw were
indistinguishable (`errorCodesFor` reads empty for both), and a
failed build served present-with-empty-maps that read as "clean".
Wildcard-import-dependent admits consequently minted facts on
non-compiling files — the false-DEFINITE class this codebase names
as its primary bug. 1b (DD-002's family) added the always-run escape
declines; #425 landed the decoded-view import-resolution consult
beside it. This design is the per-file verdict those lanes consume.

## Terminology

- **The mirror** — `JavacSourceSymbolIndex`, one build per analysis
  context, cached per context instance.
- **Compiled-state verdict** — the tri-state per file:
  `NOT_COMPILED` (absent from the compile, or unprovable),
  `COMPILED_ERRORS` (compiled with recorded error codes),
  `COMPILED_CLEAN` (compiled, no recorded errors).
- **The snapshot fence** (#410) — the verdict is valid only for the
  bytes the mirror actually compiled: each unit is read once at build
  time, served to javac as in-memory content, its digest recorded; a
  scan capture whose digest differs degrades to `NOT_COMPILED`.
- **Degradation lanes** — the conditions under which the
  usable-gate consumers' verdicts degrade: mirror-unavailable
  (flag-off), failed build (`buildFailed`), release clamp, unseen
  file, null scanner, null capture. The clamp lane is scoped to the
  usable gate alone: the escape lift reads `compiledStateOf`
  directly and stays clamp-tolerant (see The design, the seam).
- **The truncation belt** — past the raised reporting bound
  (10,000 captured errors) the per-file capture is incomplete; a
  no-error file's CLEAN verdict is unprovable.
- **The skip-set** — the ONLY guard family a `COMPILED_CLEAN`
  verdict skips: the malformed-import predicates behind
  `unparsedImportMentions`.
- **Wholesale decline** — the admit-side answer on
  `COMPILED_ERRORS`: the import set of a non-compiling file is
  unprovable; the whole wildcard-dependent admit declines.
- **The armed veto** — the veto-side answer on `COMPILED_ERRORS`:
  a disarm would keep a wildcard-dependent producer fact on an
  un-compilable file; the veto stays armed (a lost genuine veto
  fabricates a bean).
- **Canonical-alias group** — walk spellings (symlinked aliases)
  resolving to one real file; the group's **compiled snapshot** is
  the first walk spelling's single build-time read.

## The design

### The verdict

`compiledStateOf(sourceFile, scanCapturedContent)` classifies from
the compiled-unit membership set (the ONLY clean-vs-absent
discriminator — a CLEAN-but-type-less unit such as `package-info`
reads empty from both `errorCodesFor` and `typesIn`), the per-file
error codes, and the fence: membership first, then errors, then the
digest comparison. A `buildFailed` index serves the verdict from
empty maps (everything `NOT_COMPILED`). The accessor never encodes
unusability itself; the consumers gate (b9, b17).

### The seam

`MintArbitration.mirrorCompiledStateOf(scanner, file)` is the one
package-visible predicate every admit-side consumer consults:
- the usable gate — `buildFailed` and `releaseClamped` degrade the
  whole index to `NOT_COMPILED` (degrade to today's textual
  behavior, never to fact loss, #211);
- the null mapping — a null scanner maps to `NOT_COMPILED` at the
  seam itself (defense-in-depth; the shared predicate's own top
  guard declines null wholesale because its namesake arms prove
  shadows through the scanner and a null scanner proves nothing);
- the truncation belt — a truncated capture degrades EVERY verdict
  to the wholesale-decline arm for the admit sites (an unprovable
  clean must never admit; over-decline is the safe direction on
  this pathological lane — b18);
- the fence — rides `compiledStateOf` unchanged.

The escape-resolution LIFT consults `compiledStateOf` directly and
is clamp-tolerant by its own design (the decoded views are
release-independent; the clamp lane stays on the decline consults
only — FIX_420_14, receipted by 13 of #425's own cells reading zero
facts under the first re-point's clamp-in-lift).

### The consumers' fail-closed directions

- The injection mint and the producer arm decline wholesale on
  `COMPILED_ERRORS` (explicit-import producer admits stay ungated —
  a canonical single-type import is textually provable, m2b).
- `COMPILED_CLEAN` skips ONLY the skip-set; the unicode-escape
  guard is never skipped (a clean mirror verdict proves the DECODED
  semantics, never the textual layer's sight — b16 pins the
  totality invariant that makes the skip sound).
- The veto site consults the seam BEFORE the shared predicate and
  stays ARMED on `COMPILED_ERRORS` (b8); on the null +
  wildcard-occurrence residual it stays armed too, occurrence-gated
  so the no-occurrence and canonical/qualified shapes keep their
  textual answers (b8b, b8c). The armed fallback has ONE proven
  exception (rev 5): an explicit single-type import resolving
  `VetoedProducer` to a FOREIGN type owns the simple name (JLS
  6.4.1: single-type beats on-demand), so the occurrence is
  provably not the ArC veto — a different type with the same simple
  name must not veto the producer. Only when no explicit import
  owns the name does the wildcard binding stay unprovable and the
  veto stay armed (fail-closed).

### The degradation channel

The scan-level sweep (`JavacCompileErrorDegradation`) runs once
after the mint pass over the mirror's error map; its rows ride
their own conditional `javacCompileErrorDegradedFiles` JSON
section, never `diagnostics()` — the scan-global `isUnique`
DEFINITE-promotion blast radius stays nil (b5). The sweep
deliberately runs under truncation: its rows report what was
captured, the belt keeps every admit declined, and skipping would
only reduce visibility.

### The canonical-alias association

One canonical resolution per walk key, BEFORE the compile — the
sole grouping input to both associations (a mid-compile symlink race
cannot regroup it). One read per canonical group (the first walk
spelling's read IS the compiled snapshot; an alias's own second
read does not exist). javac receives ONE unit object per real file.
Every alias keeps: its membership (walk key), the compiled
snapshot's digest as its fence basis (a divergent capture through
any spelling degrades to `NOT_COMPILED`), the unit's error rows,
and file-swapped copies of the unit's declared types added after
the name-keyed maps (an alias spelling never reads a false CLEAN
and never loses a shadow the first spelling sees — b20). Distinct
files declaring the same class still parse twice and produce the
duplicate-class error, attributed at the redeclaration site (b20's
control). A same-basename symlinked `package-info.java` alias returns the SAME
package annotations as the compiled path — one result per
package-info unit, every spelling THAT COLLECTS: the association
copies what the ONE parsed unit collected, and collection runs only
when the compiled unit's filename ends in `package-info.java` (a
differently-named alias compiled first collects nothing and BOTH
spellings read empty — the Residuals corner; rev 2 added the
association, rev 5 qualified its scope).

## Non-goals

- The sibling admission surfaces (the TextLayer09/14/21 on-demand
  admits, the QCR contains-arm, the repository-layer wildcard
  `@Query` admission) — the same bug class remains live there;
  PLAN-420 §7 receipts them to the follow-up ticket.
- The class-level veto's mirror consult — it consults no mirror
  today; the wiring (and the stub surgery its fixture will then
  need) belongs to #356's consumer.
- Per-unit degradation on unreadable units — one unreadable unit
  fails the whole build (`index_build_error`, fail-visible); the
  per-unit-degrade refinement is a follow-up.
- A textual JLS 3.3 decoder — never; the escape-formed-comment
  class is why the consult consumes javac's own views.

## Interfaces

- `MintArbitration.mirrorCompiledStateOf` — the admit-side seam
  (the mint, the producer arm, the veto site).
- `JavacSourceSymbolIndex.compiledStateOf` / `CompiledState` — the
  raw accessor for consumers that own their own belts (the escape
  lift).
- `javacCompileErrorDegradedFiles` — the conditional JSON section
  the scan consumer reads.
- #356's consumer wiring inherits: the veto's armed direction on
  every degradation lane (the rev-5 proven-foreign exception
  excepted — an explicit single-type import owning the simple name
  is provably not the ArC veto), and the no-occurrence
  short-circuit contract (kept AHEAD of the consult).

## Alternatives considered

- **`NOT_COMPILED` for everything under truncation** — rejected: it
  re-opens the textual-admit window the wholesale decline closes;
  the belt's ERRORS-arm degradation was chosen instead
  (GREEN_420_19, b18's RED pinned both hosts minting on the
  unprovable clean).
- **Null-decline at the veto site** — rejected: the predicate's
  false would disarm a veto whose evidence is merely unprovable;
  the armed direction wins (b8c).
- **Per-spelling reads for aliases** — rejected: the alias's own
  read can diverge from the compiled bytes (the mid-scan-edit
  class); the compiled snapshot's single read is every spelling's
  fence basis (PR #486's synthesis round).
- **Re-resolving canonical identity in aggregation** — rejected: a
  mid-compile symlink race silently drops the association; the
  loop's pre-parse grouping is the sole input (PR #486's synthesis
  round).
- **Baselining the GodClass/lint findings** — rejected: the
  extraction precedent (behavior-identical placement, receipted in
  the commit) is the sanctioned pattern.

## Requirements

1. A file never handed to javac classifies `NOT_COMPILED` — never
   clean (b9's type-less-unit arm).
2. A compiled unit with recorded errors classifies
   `COMPILED_ERRORS` at every spelling (b1, b20's error-alias arm).
3. A capture whose digest differs from the compiled snapshot
   degrades to `NOT_COMPILED` through every spelling (b17, b20's
   divergent-capture arm).
4. A truncated capture never admits through the wildcard-dependent
   arms (b18).
5. A null scanner never throws on any consult lane and never admits
   through the shared predicate (b8b, b8c, m2e).
6. The escape guard is never skipped by a clean verdict (b16's
   totality tripwire).
7. A scan capture of an alias spelling receives the group's
   compiled verdict — state, types, AND package annotations
   (b20's alias, error-alias, different-basename, and package-info
   arms); the package-annotation copy holds only where collection
   runs — a differently-named alias compiled first collects nothing
   and both spellings read empty (the Residuals corner).
8. Distinct files declaring the same class still error (b20's
   control).
9. Degradation rows never enter `diagnostics()` (b5).
10. Lane-uniformity: every expected fact holds on the pinned JDK-17
    lanes AND on an unclamped JDK 21+ runtime — a fixture whose
    verdict depends on the release clamp is a defect of its cell,
    not a lane property (the veto no-occurrence control and the
    k222/k348/k349/k353c cells hold their admits on both).

## Acceptance cells

Battery: `FrameworkEntrypointFactsTest` (the b/m2 families) and
`MirrorCompileErrorDegradationFlagOffTest` (the relocated arms),
unless a row names its own battery.

| Cell | Probe receipt → expected verdict |
|---|---|
| b1 | error host declines the wildcard inject; clean sibling keeps its admit |
| b5 | degradation rows render in the conditional section; clean root keeps the key absent |
| b6 | escape battery declines carry mirror errors |
| b7 | same-CU namesake still declines on a clean file |
| b8/b8b/b8c | the armed veto on errors; the null shapes keep their textual answers; the wildcard-occurrence null residual stays armed EXCEPT the proven-foreign single-type import (contiguous and spaced spellings both pinned) |
| b9 | type-less and collapsed units degrade per file |
| b10 | clamp degrades admits, never estate-wide declines |
| b11 | the dependency-gap decline emits its row |
| b12/b13/b14 | parse-error and unresolvable-implements shapes decline flag-on |
| b15 | the decoded explicit-import arm keeps its decline |
| b16 | legal import spellings stay silent on a clean file (the totality tripwire) |
| b17 | the fence degrades a mutated capture to `NOT_COMPILED` |
| b18 | the truncated capture fail-closes both hosts |
| b19 | the delegated `isNameCompatible` accepts the macOS NFD/NFC pair; the mismatch control rejects (`FrameworkEntrypointFactsTest`, OS-gated arm) |
| b20 | clean alias, error-alias inheritance, divergent-capture fence, different-basename association, distinct-duplicates-still-error, and the package-info alias returning the compiled path's annotations |
| k222/k348/k349/k353c | the wildcard-positive admits hold on BOTH the clamped JDK-17 lane and an unclamped runtime (in-scan stubs for every imported annotation type; the intentional dependency-gap and flag-off fixtures unchanged) |
| veto no-occurrence control | the no-occurrence assertFalse holds on an unclamped runtime (fixture gains the VetoedProducer/Produces stubs; the intentional compile-error over-veto unchanged) |
| m2a/m2b | the producer wildcard arm declines on errors; the explicit-import admit stays ungated |
| m2e | the null-lane discriminator (decline) vs the lifted twin (admit) |
| producerVetoReArms… | the unresolved root re-arms (release 21, clamped lane); the proven root keeps the decline through a live mirror (release 17, stub-surgered fixture) |

## Open questions

- The digest cost: the consult recomputes the scan capture's
  SHA-256 per consult (memoized per (file, name) at the arbiter; per
  method block at the producer arm). Accepted, bounded — the
  memoization follow-up rides the consumer slice (PR #486's
  accepted-costs receipt). Needs an owner ruling when that slice
  opens.
- A macOS gate lane: b19's acceptance arm is macOS-only (javac's
  own tolerance gate); today the local macOS runs are the evidence
  lane. Needs an owner ruling on whether CI gains a macOS lane.
- The sibling surfaces' closure order (the Non-goals list) — the
  follow-up ticket's sequencing.
- **The battery-wide lane-uniformity inventory (rev 3, corrected in
  rev 4):** Requirement 10 states the target battery-wide; the
  empirical JDK-25 sweep (2027-01-01, the full FEFT battery)
  enumerates 43 cells whose fixtures import unresolvable annotation
  types and whose positive admits die on an unclamped runtime. The
  five cells the CR round named are lane-uniform in this slice.
  **ATTRIBUTION CORRECTED (rev 4, per the CR follow-up comment):** the
  ~38 remaining are pre-existing FIXTURES, but the failure mode is
  THIS design's — the wholesale-decline consult is what declines
  their admits on an unclamped runtime; pre-slice no consult existed
  and the admits passed on every runtime. The class is therefore a
  regression of this slice on unclamped runtimes (no CI lane executes
  the battery above JDK 17; the exposure is local JDK 21+ runs).
  **Owner ruling needed — the CR comment asks for the in-PR stub
  sweep (a heavy lift of ~40 test hunks); the PR-granularity default
  is the follow-up issue (the PR already carries ~2.6k net and three
  review rounds — the hard-threshold rule makes the growth a
  stop-and-escalate, never a fix-through). The fix pattern is the
  round-2 surgery.**
- **The packageAnnotations accessor is not fence-gated:** it reads
  the build-time capture without a digest comparison (unlike
  `compiledStateOf`). Latent today — no production consumer — but
  any future consult consuming package annotations (the planned
  package-level `@Vetoed` consumer) must add its own gate or accept
  the TOCTOU hole. Owner ruling rides that consumer's slice.

## Residuals

- The digest cost (accepted, above).
- Eager unit reads: one unreadable unit fails the whole build
  (fail-visible; per-unit degrade is a follow-up).
- The mixed-key fallback edge: a target vanishing between two
  aliases' canonicalizations parses twice — a spurious
  duplicate-class verdict, decline-direction, pathological timing.
- The pre-fence `typesIn` delta: alias spellings read file-swapped
  copies sharing MemberInfo instances (immutable,
  content-relative).
- The class-level veto twin's latent trap (its fixture's empty
  `jakarta` stub) — breaks only when #356 wires the consumer.
- The k351 release-21 cells' hypothetical JDK≥21 exposure — no CI
  lane executes that battery above JDK 17 (pom-verified).
- The differently-named package-info alias corner: a `b/Other.java`
  symlink to `z/package-info.java` compiles under the
  non-package-info spelling and the annotation collection never
  fires — BOTH spellings read empty. No production consumer exists;
  the corner rides the package-annotations consumer's slice.
- The 43-cell lane-uniformity inventory beyond the five named cells
  — see Open questions (the owner ruling pending).
- `JavacRegistrationCallSiteResolver.TextSource` — the pre-existing
  sibling exposed to both the name-compatibility and alias classes;
  out of this slice's diff, follow-up candidate.

## Budget, gates

Net code+test ceiling: the harness family's ~2k bare figure, the
slice's overage receipted in the PR body (the rebase contract's
convergence cost). Gates: `make adapter-test`, `make java-lint`,
`make adapter-coverage` (85% floor), `make java25-e2e`, `make
supply-chain-scan`, `make license-inventory` — zero failures each,
run at the exact push HEAD. Stop condition: CodeRabbit approval;
the owner merges.
