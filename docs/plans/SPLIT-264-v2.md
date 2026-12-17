# SPLIT-264-v2 — issue #264 broken into atomic sub-issues (FROM SCRATCH)

Owner direction (2026-12-17): the sub-issues are built ANEW against
main. PR #286's tree is NOT sliced, carried, or cherry-picked — it is
SPECIFICATION. Its 22 CodeRabbit rounds, 18 javac probes (P1–P18),
and ~120 cells are the acceptance matrix: every finding the rounds
exposed becomes an acceptance cell in the sub-issue that owns that
surface, so the new implementation lands with the edges already
pinned instead of rediscovering them through review rounds.

Receipts of record: `docs/plans/PLAN-264-coderabbit.md` (rounds
4–22, including the round 12–17 and 22 records committed alongside
this document) and `docs/resolutions/RESOLUTION-264.md`.

## The atomicity principle

The adapter's contract makes rungs independently deliverable: a
name-resolution rung that is NOT yet implemented ABSTAINS (the
wildcard stays untrusted, the marker `route_values_wildcard_ambiguous`
rides the fact, nothing definite is fabricated). Over-decline is
always the safe direction. Two refinements make each increment
landable alone:

- **The interim-abstention rule**: a rung consulting a not-yet-landed
  consult ABSTAINS on that consult's input shapes (stated per body
  below).
- **The one exception**: T-8 (the lane arms) FLIPS pinned assertions
  (k53, the e2e rename) — a decline-to-fire widening that is its own
  stated blast radius, per AGENTS.

Sub-issues merge SEQUENTIALLY in the order below; each one's cells
keep passing after its successors land (successors only narrow
abstentions — T-8's flips excepted, and only for its own named
cells).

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

### T-1 — The adjudication skeleton and the abstention marker
**Goal**: the `Verdict` trichotomy (PROVEN_CANONICAL / SHADOWED /
UNPROVABLE) behind one `adjudicate(simpleName, canonicalFqns)` seam;
the entry-gate UNKNOWN-poison discipline (an entry-gate abstention
poisons every definite exit — the CR-…148 no-false-DEFINITE rule);
the fact-level `javacRouteAbstentionDiagnostics` slot; the route
lane's marker emission.
**Surface (fresh)**: the resolution class + the scanner-state slot +
the route-lane marker wiring. All rungs stub ABSTAIN.
**Goal (adds the plain single-type-import entry-gate arm)**: the
entry gate reads the site's import state — a SINGLE-TYPE import of
the name binds it at the site (JLS 6.4.1's strongest import rung): a
canonical FQN import ⇒ PROVEN_CANONICAL, a non-canonical one ⇒
SHADOWED. This arm is definite at T-1 and needs no rung.
**Acceptance cells** (pinnable at T-1): the abstention guard — a
wildcard-bound simple name with no import and no implemented rung
NEVER mints a trusted route (marker present, route values
untrusted), pinned through a DURABLY-UNKNOWN fixture (the R18-5
malformed import — never the stub, so the cell survives T-5/T-6);
the single-type-import pair (canonical ⇒ trusted, non-canonical ⇒
shadowed, no marker); the poison wiring — an entry-gate UNKNOWN
reaches the fact-level diagnostics slot with the exact reason; the
marker rides the AFFECTED fact's evidence (callee-scoped assertion).
The PROVEN-no-competitor baseline lands with T-6 (needs every rung);
the rung poison-flip cell lands in T-3.
**Dependencies**: none. **Pitfalls**: the marker must ride the
affected fact (never a global findFirst); the poison is collected at
the entry gate, not re-derived per rung.

### T-2 — Rung 5: the binary universe
**Goal**: the tri-state lookup (FOUND / UNREADABLE / ABSENT) over the
declared binary inputs, with: the single-pass merged verdict (any
FOUND ⇒ SHADOWED — definite beats abstention; else any UNREADABLE ⇒
UNPROVABLE; else PROVEN); confirmed absence = `notExists` (exists AND
notExists both false is the lookup FAILURE) at the entry, the
ancestor walk, and the child probe; the nearest-existing-ancestor
discipline; the format-based archive contract (a readable .zip is
consulted like a .jar); the UNIVERSE HEALTH GATE (a walk that cannot
prove uniqueness — an unsearchable root can hide a second namesake —
degrades UNIQUENESS-DEPENDENT definite verdicts (rung-3 SHADOWED, the
final PROVEN) to UNPROVABLE: the M-2 rule every later
definite-emitting rung consults; POSITIVE rung-4/5 hits never
degrade — a hit is a hit, the GROUP D ruling).
**Acceptance cells**: the classfile shadow; the unsearchable-root /
higher-ancestor / symlink-target / declared-entry-symlink family
(R10-10, the round-13/14/15 records, R19-3, R20-1); the .zip parity
(R10-11); the double-read race discipline (R18-11); the
health-gate cells T-2 can pin at its own merge — the rung-5 UNREADABLE
degrade (the R7-16/GROUP O shape) and the rung-8 PROVEN block. (The
M-2 rung-3 interaction shape lives solely in T-3.)
**Dependencies**: T-1. **Pitfalls**: permission-gated cells carry the
privileged-user assumption; the reason evidence asserts the EXACT
relative path (`unreadable_binary_lookup:demo/Path.class`) on the
affected marker.

### T-3 — Rung 3: same-package namesakes
**Goal**: a same-package top-level type of the simple name beats the
on-demand import (SHADOWED, no marker — the shadow is definite); the
CANONICAL same-package type is NOT a shadow (identity compared by
resolved FQN against the canonical set — the P16 receipt; pinned at
the LADDER SEAM with a non-framework canonical, the route-observable
cell being withdrawn with the harness limitation recorded on the
parent: the scanner excludes framework-package sources); duplicate
same-package top-level types ABSTAIN (the R11-2 walk-order ambiguity
discipline). A rung-3 SHADOWED consults T-2's health gate: on an
unhealthy walk it degrades to UNPROVABLE (the M-2 interaction cell).
**Acceptance cells**: the namesake shadow; the ladder-seam canonical
identity cell; the duplicate-roots abstention (R11-2); the
health-gate interaction; same-package vs single-type-import
precedence; the poison flip (a rung-3 SHADOWED flipped to UNPROVABLE
by an entry-gate UNKNOWN, pinned through a DURABLY-UNKNOWN gate
fixture — the R18-7 Grand shape — so the cell survives T-5/T-6).
**Dependencies**: T-1, T-2. **Pitfalls**: uniqueness is a COUNT,
never a first-match.

### T-4 — The clause-parsing rung: extends clause, type-parameter clauses, and one-level inherited members
**Goal**: the TYPE-PARAMETER clause machinery first — the
`JavacTypeParameterClause` adapter discipline (the load-bearing
round-1 M-1 rewrite): the sentinel mapping (no clause ⇒ empty;
failed parse ⇒ ABSTAIN, never empty), the lazy-extraction gate, the
`h ()`/overload anchor hardenings (R2-1/R2-8), the third adapter
state (round-2), and the `<@Mark Path>` abstention fixtures with the
valid TYPE_PARAMETER annotation and compilable shapes (the R22
discipline) — then the extends-clause reader — positional, depth-aware keyword
boundaries (`permits` only at a real clause boundary; `permits.Base`
is a package name; `@Mark(1 < 2)` never poisons depth;
`non-sealed`/`extends permitsBase` are single identifiers) — plus the
one-level inherited-member walk and the deeper-hierarchy abstention
(a superclass with its own extends/implements clause keeps
level-two-plus UNENUMERABLE ⇒ abstain — the AGENTS-documented
multi-level residual, pinned by its own cell, distinct from the
kind-gate R18-7 shape that T-5 owns).
**Interim-abstention clause**: an extends SIMPLE name with any
single-static import of that name ⇒ ABSTAIN until T-5 lands (the
R10-9 decoy hazard: resolving the same-package decoy would mint a
false SHADOWED on main for the interim).
**Acceptance cells**: the permits-boundary family (P17, R10-8, the
round-13/14 permits cells); the inherited shadow; the
unenumerable-superclass abstention; the enclosing-chain lexical rung
(P4/P8/P11b); `implements`-clause unenumerability; the R10-2
intersection-bound cell's CLAUSE side (`<T extends A & B>` — the
type-parameter clause tolerates `&`; T-7 owns the applied-walk side);
the JDK-4901280 header-scope rule and the occurrence-site rung keying
(the inherited walk's scope rules — the machinery T-8's asymmetry
sits on top of).
**Dependencies**: T-1, T-2, T-3. **Pitfalls**: clause-slice grammar
is probed empirically for the boundary classes (prefix/suffix
overlap) per AGENTS — never by inspection.

### T-5 — Rung 6: the single-static import kind gate
**Goal**: the TYPE / FIELD / UNKNOWN tri-state for
`import static p.Holder.Name;` — the field grammar (declarators,
array types, multi-declarators, annotated declarators), modifiers and
keywords read as TOKENS (Java-identifier boundaries: `R$static` is
one identifier, `publicType` is not `public`), the member-depth check
through the RESOLVED TypeInfo, static-eligibility, the private-member
hides-inherited rule (JLS 8.5), the malformed-import abstention, the
static-on-demand arm (inherited members supply ⇒ abstain), the
normalized-import inventory contract (`importsCdiProducer` reads the
whitespace-normalized capture — R18-2, this body's sibling-lane
assignment), and the deeper-hierarchy kind abstention (R18-7: the
Grand shape ⇒ UNKNOWN, never a FIELD fall-through).
**Interim-abstention clause**: the kind gate resolves its PREFIX only
for plain package-qualified top-level spellings; every other prefix
shape (literal-`$` forms, dotted-nested, on-demand) ⇒ UNKNOWN until
T-6 lands.
**Acceptance cells**: the P2/P5/P7/P10 families; R10-5/6
(the fixture declares a top-level type LITERALLY named `Holder$Inner`
FROM THE START — the P18 javac receipt is the SPEC EVIDENCE that the
$-form never names the nested type; the PROVEN expectation is the
member-depth check through the resolved literal TypeInfo);
R10-9 (the static-type import beats the same-package decoy —
removing T-4's interim abstention); R21-3/4.
**Dependencies**: T-1..T-4. **Pitfalls**: a FIELD never displaces a
type; an UNKNOWN kind abstains, never a FIELD fall-through.

### T-6 — Qualified-name resolution: the head qualification
**Goal**: JLS 6.5.2 for dotted spellings — the first segment resolves
as a type in scope (standard precedence, then the same-package
ambiguity abstention, then the TYPE-IMPORT-ON-DEMAND candidates with
the accessibility gate, the WHOLE dotted package captured (the
round-21 fold-1 regex discipline — T-6 owns the on-demand package
extraction), and a declared-binary head ABSTAINING as
present-but-unenumerable); the
tail walks DIRECT member types; the dotted form is STRUCTURAL (the
package verbatim, only nesting joins convert; a literal `$` in one
identifier never converts; the `$`-form is the internal binary name —
a source `Outer$Base` never names the nested `Outer.Base`, per the
P18 javac receipt); duplicate full spellings and duplicate on-demand
prefixes abstain BEFORE any binary consult (R19-1, R21-5); the
supplier consults consume the T-2 tri-state (R10-7 — UNREADABLE
prefix/member probes abstain, never prove).
**Acceptance cells**: the imported-qualifier pair; the literal-`$`
family (package `a$b`, type `Outer$Base`, the dotted/spelled guards,
the R20-2 reverse-collision pair); the on-demand head family
(multi-segment, package-private, binary, ambiguous); the
duplicate-prefix and duplicate-full-spelling abstentions; the
PROVEN BASELINE (no competitor anywhere → the wildcard trusted —
the ladder's first fully-definite exit, landed here because it needs
every rung).
**Dependencies**: T-1..T-5 (the head consult is the unqualified
ladder). **Pitfalls**: the source-spelling match is the DOTTED FORM
ONLY — internal binary-name lookups never route through it.

### T-7 — The container identity and the applied-position selection
**Goal**: which annotation occurrence a wildcard-bound value comes
from: the applied-position filter (declaration vs parameter modes),
the repeatable-container carve-out (the IMMEDIATELY enclosing
container must itself be applied), the exact-identity predicate —
(a) the selected type IS a canonical FQN; (b) the simple name with a
single-type import of the canonical FQN (BOTH spellings); (c) the
simple name with a PROVEN wildcard binding — and the applied-walk
vocabulary (`&` intersection bounds after an applied annotation —
R10-2's walk side; the whitespace-dot segment scan; the `non-sealed`
token).
**Acceptance cells**: the r4/r7/r10 guard quartet; the prefix,
qualified-user, and fallback (both-containers) declines (R18-6); the
value-nested listener decline (R10-1); the R21-2 bare+import shape;
the observer parameter family (comparison/literal shapes, anchor
guards, the F1 mask, the production-read metadata key with POSSIBLE
certainty — R21-7 discipline: fixtures bind the key production
reads).
**Dependencies**: T-1..T-6. **Pitfalls**: occurrence offsets are
relative to the caller's stripped/masked string — depth machinery
stays masked and paren-shielded even where the current slicing makes
a shape unreachable (defense-in-depth, the R21-1 disposition carried
on the parent); fixtures use valid annotations and compilable
shapes.

### T-8 — The lane arms: veto, repository, and the coverage ledger
**Goal**: the ArcVeto wildcard arm (BODY scope at the class-header
site, occurrence-site rung keying — the #243 ruling's documented
asymmetry), the repository ladder seam, the strict-scan
value-admission list, and the EntrySurfaceCoverageLedger rows
describing the widened lanes.
**Blast radius (the assertion flips this body owns)**: k53 flips
`k53VetoedWildcardImportEmits` → `...Suppresses` (test + route-side
marker evidence — the veto consequence lives WHOLLY here); the e2e
scenario rename `wildcard-import-decline` → `wildcard-import-resolution`
(5-path fixture + expected-facts flip, discovery-safe post-#231).
**Acceptance cells**: k53 (post-flip); the repository cells; the
ledger-prose-matches-code audit (no stale strict-only entries — the
R18-1 class).
**Dependencies**: T-7. **Pitfalls**: the ledger is scan-global prose
— every widened lane must be reflected; the #263/#268
condition-profile lanes keep the LEGACY fragment-scoped probe
byte-identical.

### T-9 — The documentation
**Goal**: `PLAN-264.md`, `PLAN-264-coderabbit.md` (the full round
4–22 record), `RESOLUTION-264.md`, and this split record —
receipting the MERGED trees of T-1..T-8.
**Dependencies**: merges LAST. Documentation-only — no red-first cell
per AGENTS. The RESIDUAL REGISTER lives on PARENT #264 (see below),
not in this body; T-9 links to it.

## The parent-issue residual register (#264 body carries this)

CR-…954's three-lane diagnostic surface · §1a declared-universe
admission · the ISR `$`-split walk · the R7-2 perf memoization · the
javac-delegation follow-up (#297) · the static-on-demand form as a
head supplier (T-6 residual) · the R21-1 defense-in-depth depth
machinery note · the strict-lane `canonicalAnnotationOccurrences`
over-approximation (12 legacy-pinned call sites) · the multi-level
inheritance residual (AGENTS) · the route-observable canonical
same-package harness limitation (T-3's withdrawal).

## Cross-cutting rules

- Residuals live on PARENT #264, never on a sub-issue body.
- Every sub-issue's PR is ONE squashed commit off
  main-after-predecessor; gates sequential on helios08 (`mvn clean
  test`, `make java-lint` under the pinned JDK, `make
  adapter-coverage`).
- **Lint baseline**: each T-n refreshes ITS OWN reviewed
  `config/java-lint-baseline.json` entries in its squash (metrics
  shift with every rung); a PMD-forced helper placement keeps
  behavior identical and documents the placement in the commit
  message.
- **Coverage floor**: each T-n's own cells must cover its own
  surfaces to the 85% floor — grep for later-T-n-only exercisers
  before publish (an intermediate dip is itself a finding).
- **Supply-chain/license**: both poms are untouched by every T-n —
  the lanes' omission is a decision, not an oversight; CI runs them.
- TDD per AGENTS: RED cell → minimal GREEN → REFACTOR; javac probes
  (P1–P18 receipts) re-run where the spec is in doubt; verify folds
  by `git diff | grep -c '^@@'`, never a script's success message.
- **CodeRabbit behavior** (every body bakes this in): it re-finds
  receipted residuals unless a reply cites the carrying issue; it
  probes its own examples by run — never disposition by inspection;
  "bounded by contrivedness" never survives its verify step; it
  reads assertion messages and javadocs for stale prose — each T-n's
  javadoc updates ride its own squash.
- PR #286 closes UNMERGED once CI-green; each of its open threads is
  answered by a reply citing the sub-issue that carries the surface.
- Cell ownership by METHOD NAME (the T-n that owns a cell's mechanism
  owns the cell; the k53 flip is the only cross-file contract and it
  lives wholly in T-8).
