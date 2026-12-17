# SPLIT-264-v2 — issue #264 broken into atomic sub-issues (FROM SCRATCH)

Owner direction (2026-12-17): the sub-issues are built ANEW against
main. PR #286's tree is NOT sliced, carried, or cherry-picked — it is
SPECIFICATION. Its 22 CodeRabbit rounds, 17 javac probes (P1–P18),
and ~120 cells are the acceptance matrix: every finding the rounds
exposed becomes an acceptance cell in the sub-issue that owns that
surface, so the new implementation lands with the edges already
pinned instead of rediscovering them through review rounds.

## The atomicity principle

The adapter's contract makes rungs independently deliverable: a
name-resolution rung that is NOT yet implemented ABSTAINS (the
wildcard stays untrusted, the marker `route_values_wildcard_ambiguous`
rides the fact, nothing definite is fabricated). Over-decline is
always the safe direction. So each sub-issue lands green on main
alone: it converts a slice of abstentions into definite verdicts and
pins exactly that slice. Sub-issues merge SEQUENTIALLY; each one's
cells keep passing after its successors land (a successor only
narrows abstentions, never widens definite exits).

## Spec basis (shared, cited by every body)

- JLS 6.4.1 name shadowing precedence, weakest→strongest: on-demand
  import < same-package type in another CU < single-type import <
  same-CU type and inherited member types < local class < in-scope
  variable < lambda parameter < catch parameter < pattern variable.
  A type-import-on-demand NEVER shadows anything.
- JLS 6.5.2: in a qualified name `Q.I`, Q resolves as a TYPE in scope
  first; only a type-less head takes the package reading.
- JLS 6.3 scoping for every in-scope category (fields span the type
  body; lambda parameters span only the lambda body; etc.).
- JLS 6.6.1/7.5.2/7.5.4: accessibility gates every import form.
- The adapter's own law (AGENTS): a false DEFINITE is the primary bug
  class; abstention is the safe direction; incomplete scans are
  visible (diagnostics), never silent.

## The sub-issues (merge order = dependency order)

### S-1 — The adjudication skeleton and the abstention marker
**Goal**: the `Verdict` trichotomy (PROVEN_CANONICAL / SHADOWED /
UNPROVABLE) behind one `adjudicate(simpleName, canonicalFqns)` seam;
the entry-gate UNKNOWN-poison discipline (an entry-gate abstention
poisons every definite exit — the CR-…148 no-false-DEFINITE rule);
the fact-level `javacRouteAbstentionDiagnostics` slot; the route
lane's marker emission.
**Surface (fresh)**: the resolution class + the scanner-state slot +
the route-lane marker wiring. All rungs stub ABSTAIN.
**Acceptance cells**: the proven baseline (no competitor anywhere →
the wildcard trusted, `/api/items`, no marker); one cell per poison
entry (an entry-gate UNKNOWN flips a would-be definite exit to the
marker); the k53 veto consequence (a wildcard-imported veto
annotation suppresses the route — the one cross-lane contract).
**Dependencies**: none. **Pitfalls**: the marker must ride the
AFFECTED fact's evidence (callee-scoped assertions, never a global
findFirst); the poison is collected at the entry gate, not re-derived
per rung.

### S-2 — Rung 3: same-package namesakes
**Goal**: a same-package top-level type of the simple name beats the
on-demand import (SHADOWED, no marker — the shadow is definite); the
CANONICAL same-package type (a resource declared in `jakarta.ws.rs`
itself) is NOT a shadow; duplicate same-package top-level types
ABSTAIN.
**Acceptance cells**: the namesake shadow; the canonical same-package
non-shadow (R10-3); the duplicate-roots abstention (R19-1); the
same-package+single-type-import precedence.
**Dependencies**: S-1. **Pitfalls**: uniqueness is a COUNT, never a
first-match (the walk-order ambiguity discipline).

### S-3 — Rung 4: single-level inherited member types and the clause machinery
**Goal**: the extends-clause reader — positional, depth-aware keyword
boundaries (`permits` only at a real clause boundary; `permits.Base`
is a package name; `@Mark(1 < 2)` never poisons depth;
`non-sealed`/`extends permitsBase` are single identifiers) — plus the
one-level inherited-member walk and the deeper-hierarchy abstention
(a superclass with its own extends/implements clause keeps
level-two-plus UNENUMERABLE ⇒ abstain).
**Acceptance cells**: the permits-boundary family (P17, R10-8,
R13/R14 cells); the inherited shadow; the Grand-hierarchy abstention
(R18-7); the enclosing-chain lexical rung (P4/P8/P11b);
`implements`-clause unenumerability.
**Dependencies**: S-1, S-2 (the ladder consults rung 3 first).
**Pitfalls**: clause-slice grammar is probed empirically for the
boundary classes (prefix/suffix overlap) per AGENTS — never by
inspection.

### S-4 — Rung 5: the binary universe
**Goal**: the tri-state lookup (FOUND / UNREADABLE / ABSENT) over the
declared binary inputs, with: the single-pass merged verdict (any
FOUND ⇒ SHADOWED — definite beats abstention; else any UNREADABLE ⇒
UNPROVABLE; else PROVEN); confirmed absence = `notExists` (exists AND
notExists both false is the lookup FAILURE) at the entry, the
ancestor walk, and the child probe; the nearest-existing-ancestor
discipline; the format-based archive contract (a readable .zip is
consulted like a .jar).
**Acceptance cells**: the classfile shadow; the unsearchable-root /
higher-ancestor / symlink-target / declared-entry-symlink family
(R10-10, R13–R15, R19-3, R20-1, R22 follow-ups); the .zip parity
(R10-11); the double-read race discipline (R18-11).
**Dependencies**: S-1. **Pitfalls**: permission-gated cells carry the
privileged-user assumption; the reason evidence asserts the EXACT
relative path (`unreadable_binary_lookup:demo/Path.class`) on the
affected marker.

### S-5 — Rung 6: the single-static import kind gate
**Goal**: the TYPE / FIELD / UNKNOWN tri-state for
`import static p.Holder.Name;` — the field grammar (declarators,
array types, multi-declarators, annotated declarators), modifiers and
keywords read as TOKENS (Java-identifier boundaries: `R$static` is
one identifier, `publicType` is not `public`), the member-depth check
through the RESOLVED TypeInfo, static-eligibility, the private-member
hides-inherited rule (JLS 8.5), the malformed-import abstention, and
the static-on-demand arm (inherited members supply ⇒ abstain).
**Acceptance cells**: the P2/P5/P7/P10 families; R10-5/6;
R21-3/4; the R10-9 static-type-import precedence over the
same-package decoy.
**Dependencies**: S-1, S-3 (the hierarchy consult is shared).
**Pitfalls**: a FIELD never displaces a type; an UNKNOWN kind
abstains, never a FIELD fall-through (the R18-7 class).

### S-6 — Qualified-name resolution: the head qualification
**Goal**: JLS 6.5.2 for dotted spellings — the first segment resolves
as a type in scope (standard precedence, then the same-package
ambiguity abstention, then the TYPE-IMPORT-ON-DEMAND candidates with
the accessibility gate, the WHOLE dotted package captured, and a
declared-binary head ABSTAINING as present-but-unenumerable); the
tail walks DIRECT member types; the dotted form is STRUCTURAL (the
package verbatim, only nesting joins convert; a literal `$` in one
identifier never converts; the `$`-form is the internal binary name —
a source `Outer$Base` never names the nested `Outer.Base`, per the
P18 javac receipt); duplicate full spellings abstain before any
binary consult.
**Acceptance cells**: the imported-qualifier pair; the literal-`$`
family (package `a$b`, type `Outer$Base`, the dotted/spelled guards);
the on-demand head family (multi-segment, package-private, binary,
ambiguous); the R20-2 reverse-collision pair.
**Dependencies**: S-2..S-5 (the head consult is the unqualified
ladder).
**Pitfalls**: the source-spelling match is the DOTTED FORM ONLY —
internal binary-name lookups never route through it.

### S-7 — The container identity and the applied-position selection
**Goal**: which annotation occurrence a wildcard-bound value comes
from: the applied-position filter (declaration vs parameter modes),
the repeatable-container carve-out (the IMMEDIATELY enclosing
container must itself be applied), and the exact-identity predicate —
(a) the selected type IS a canonical FQN; (b) the simple name with a
single-type import of the canonical FQN (BOTH spellings); (c) the
simple name with a PROVEN wildcard binding. Prefix matches and
simple-name membership never qualify.
**Acceptance cells**: the r4/r7/r10 guard quartet; the prefix and
qualified-user and fallback (both-containers) declines (R18-6);
the value-nested listener decline (R10-1); the R21-2 bare+import
shape; the observer parameter family (comparison/literal shapes,
anchor guards, the F1 mask, the production-read metadata key with
POSSIBLE certainty).
**Dependencies**: S-1..S-6. **Pitfalls**: occurrence offsets are
relative to the caller's stripped/masked string — depth machinery
stays masked and paren-shielded even if the current slicing makes
some shapes unreachable (defense-in-depth, R21-1 disposition);
fixtures use valid annotations and compilable shapes.

### S-8 — The lane arms: veto, repository, and the coverage ledger
**Goal**: the ArcVeto wildcard arm (BODY scope at the class-header
site, occurrence-site rung keying — the #243 ruling's asymmetry),
the repository ladder seam, the strict-scan value-admission list,
and the EntrySurfaceCoverageLedger rows that describe the widened
lanes.
**Acceptance cells**: k53 (the veto consequence — S-1 carries its
route-side flip, this carries the veto side); the repository cells;
the ledger prose matches the code (no stale @Observes-style entries).
**Dependencies**: S-7.
**Pitfalls**: the ledger is scan-global prose — every widened lane
must be reflected; the #263/#268 condition-profile lanes keep the
LEGACY fragment-scoped probe byte-identical.

### S-9 — The documentation and the residual register
**Goal**: PLAN-264, the resolution record, and the parent-issue
residual register: CR-…954's three-lane diagnostic surface, §1a
declared-universe admission, the ISR `$`-split walk, the R7-2 perf
memoization, the javac-delegation follow-up (#297), the
static-on-demand head supplier, the R21-1 defense-in-depth note.
**Dependencies**: merges LAST; receipts describe the MERGED trees.

## Cross-cutting rules

- Residuals live on PARENT #264, never on a sub-issue.
- Every sub-issue's PR is ONE squashed commit off main-after-
  predecessor; gates sequential on helios08 (`mvn clean test`,
  `make java-lint` under the pinned JDK, `make adapter-coverage`).
- TDD per AGENTS: RED cell → minimal GREEN → REFACTOR; javac probes
  (P1–P18 receipts) re-run where the spec is in doubt.
- PR #286 closes UNMERGED once CI-green; each of its open threads is
  answered by a reply citing the sub-issue that carries the surface.
- Cell ownership by METHOD NAME (the S-n that owns a cell's mechanism
  owns the cell; the k53 contract is the only cross-file hunk).
