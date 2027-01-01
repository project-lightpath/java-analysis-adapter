# The Supplier Rule Family (#470)

Status: DRAFT (owner ratification pending on issue #470) —
RETROACTIVE: written from the decided receipts (the owner rulings,
the probe batteries, the predecessor loop), not DD-first; where
this doc and the code disagree, the doc is suspect.
Deciders: @jordigilh (owner ruling 2026-12-30: the #462 fix batch
splits — the supplier rule family becomes its own slice, landing
after #462, before #463 opens)
References: issue #470 (the authoritative scope statement, as
corrected by its 2026-12-30 scope-correction comments),
PLAN-428-REBUILD §3.2/§7 (branch-current, as amended through the
#472 loop), the #472 routed-thread ledger, the probe batteries:
s2a-ar3/probes (p3-p8, p13-p15b, p21, p24, p25) and
s2a-review-459/probes/area3 (the A2 order pair p4/p4b — a SEPARATE
battery whose id space overlaps the ar3 battery's), DD-001 (the
degraded-results model — this family generalizes its abstention
discipline to supplier facts)

## Changelog

- rev 1 (2026-12-30): back-filled from the decided receipts — the
  owner's split ruling, the probe batteries, the predecessor loop
  (pull 474).
- rev 2 (2026-12-30): the corpus-fidelity audit's findings closed —
  the p25 receipt, the battery-collision correction, the
  stale-claim split (pull 476).
- rev 3 (2026-12-30): rewritten as a design document — the status
  ledger removed; requirements restated as consequences (pull 476).
- rev 4 (2026-12-31): superclass resolution restated for the
  sibling-clause and first-level-chain withhold; the p25 row marked
  javac-invalid; the `import java.lang.*` sentence corrected; the
  residuals updated (issue #470).
- rev 5 (2026-12-31): an unscanned same-package supertype withholds; a
  nested first-level supertype that declares the spelling claims; an
  unwalked on-demand package no longer withholds a name the JDK
  supplies; residuals added (issue #470, review round on pull 482).
- rev 6 (2026-01-01): the JDK-supply decided absence at the inherited
  rungs is removed — a simple supertype-clause name no walked scope
  supplies abstains unconditionally (a same-package type beats every
  on-demand supplier, JLS 6.4.1, and the scan cannot prove the
  package's membership; issue #483, the owner's A-prime ruling). The
  unwalked-package exemption in the on-demand consult dies with it;
  the a-priori java.lang/java.lang.annotation arm stays (live for
  qualified leads). The use-lane twins of the gap stay residual under
  the PR #472 split-package receipt.

## Context

The two-lane binding model resolves three provability names —
`Target`, the `ElementType` qualifier's leading name, the
`TYPE_USE` member — per compilation unit. Its supplier-side
consults decide those names from walked scan facts: the
same-package rung, the on-demand rung (plain and static), and the
single-level inherited rungs. This document is the DESIGN of those
consults: the contract every consult obeys, the decision procedure
that turns consult results into binding outcomes, the member
eligibility rules, and the index that feeds them.

## The design

### The consult contract

Every supplier lookup returns a three-state supply:

- `DECLARES` — the named supplier provably supplies the spelling
  (a walked declaration, a known enum constant); the result
  carries the CLAIMANT'S DECLARED IDENTITY — identical
  identities collapse (m07: repeated imports of one declaration
  resolve), distinct identities accumulate toward AMBIGUOUS;
- `NO_CLAIM` — the supplier provably does not supply it (walked,
  and the member is absent or ineligible);
- `UNWALKED` — the scan cannot establish the supply (the file is
  not walked, its parse failed, or its scope degraded).

Supply states, not claimants, flow between rungs. `NO_CLAIM` and
`UNWALKED` are different facts: the first is a decided absence,
the second an unestablished one — conflating them is the
false-DEFINITE direction this design exists to prevent.

### The decision procedure

Across every consult that participates in one name's resolution:

1. ≥2 distinct `DECLARES` → **AMBIGUOUS** (scan-decidable, javac
   rejects the source as ambiguous — the p4/p4b order pair
   (area-3), p8 (ar3)); identical identities collapse instead
   (m07).
2. Any `UNWALKED` → **UNPROVEN** — ranked BELOW ambiguity
   (scan-decidable beats unestablishable) and ABOVE a sole
   `DECLARES` (an invisible competitor can always be the one javac
   binds — the t30 rule: a walked claimant beside an unwalked
   competitor withholds).
3. A sole `DECLARES` → **RESOLVED**, with the real-identity flag
   exactly when the claimant IS the real `java.lang.annotation`
   binding.
4. All `NO_CLAIM` → the next rung proceeds; no rung ever falls
   through past an UNRESOLVED consult — an unfollowed
   extends/implements clause withholds the inherited rung (the E5
   default: the p3/p4/p14/p24 family (ar3) becomes honest
   abstention),
   and an unestablishable import supply withholds the unit.

The real-enum branch consults declared constants — a BOGUS
spelling never mints a real identity.

### Member eligibility (JLS 7.5.3/7.5.4)

A static import supplies a member only when the member is
accessible and static: the named type's static members — declared
AND inherited (p25: an inherited constant is a claimant) — are
eligible; members NESTED BELOW a member type of the named type
never are (p21); fields and types live in separate namespaces and
never compete across lanes (a single-static FIELD import never
claims a type position); interface members carry implicit
`public static` the parser does not report; private members are
never inherited; enum constants are accessible static members.

### Superclass resolution

The inherited rung resolves the owner's superclass name by
precedence: the entry-derived clean name (routed through the
never-admitted accessors — a wildcard-carrying entry still
establishes the binding by erasure; a generics-carrying raw
render is never regex-parsed), then package-qualified directly,
then the declaring unit's single-type imports, then the unit's own
package, then walked on-demand packages (an unwalked package
withholds — the JDK's `java.lang` and `java.lang.annotation` supply
nothing a priori, so their consult is a decided no-supply for the
IMPORT; a walked supplier beside a top-level JDK type of the same
simple name is javac-ambiguous and withholds). A simple name that no
walked scope supplies withholds, JDK-supplied names included — a
same-package type beats every on-demand supplier (JLS 6.4.1, the
implicit `java.lang` included) and the scan cannot prove the
package's membership, so a JDK-supplied reading never becomes a
decided absence (a nested JDK binary name is no JDK supply either:
the clause withholds). The
resolved type keys its own FQN — a
secondary top-level superclass is never keyed by its file's
primary type (p15b). Only the first-level supertype (the
extends-clause superclass, or an interface's first superinterface)
is followed. A first-level claim returns before any withholding
check (cr165); only when no first-level claim exists does every
other clause withhold (the E5 default) unless it provably supplies
nothing:

- a first-level supertype that names its own supertype and does
  not declare the spelling in the rung's namespace (hiding is per
  namespace: a field never hides a member type, nor the reverse);
- a sibling clause — a class, enum, or record `implements` entry,
  an interface's entry after the first — that is unestablishable
  (any JDK type outside `java.lang` and `java.lang.annotation`
  included), or walked and declaring the spelling or naming a
  supertype.

A `java.lang` or `java.lang.annotation` type, and a walked type
that declares nothing and names no supertype, supply nothing. The
member-type and field rungs share this decision (cells cr151-cr193).

### The recall cost of the JDK-supply abstention (rev 6)

An owner whose supertype clause names a JDK top-level type
(`Runnable`, `Thread`, `Exception`, `Annotation`, …) abstains at the
inherited rung — only when the clause spells the SIMPLE name and no
walked scope supplies it: an explicit single-type import and a
qualified `java.lang`/`java.lang.annotation` spelling keep their
decided absence (`noneForJdk`, `resolvedByFqn`), and a walked
same-package claimant resolves before the abstention is reached. The
same-package membership the abstention rests on
is unprovable, so the JDK-supplied reading can never decide. Cells
cr62/cr158/cr178/cr181/cr182/cr183/cr184/cr185 pin the abstention
(cr178/cr183 evidence-only movers); cr193 pins the walked bound and
cr75/cr88 the explicit-import bound.

### The index contract

Per-scanner memoization (weak-keyed): walked files, their type
declarations, their parsed unit facts. Duplicate top-level FQNs
poison the key — sticky at any count, never re-keyed. Thread
confinement is a contract, not an enforced guarantee. A
parse-failed or degraded supplier is `UNWALKED`, never a decided
absence.

## Requirements derived from the design

- **A2**: static-on-demand accumulation follows the decision
  procedure verbatim — no first-match, no import-order
  dependence, no dropped inherited claimant.
- **A3**: the type lane consults static-on-demand member TYPES
  under the same eligibility rules.
- **A4**: the inherited rung resolves superclasses per the
  precedence above and withholds on any unfollowed clause (E5).
- **A5**: parse-failed suppliers and superclasses abstain.
- The same-package rung applies the duplicate-abstain discipline
  to its claimants and withholds on an unwalked competitor;
  `import java.lang.*` supplies none of the three names (`java.lang`
  declares no such type), a decided absence; a spelling reaching the
  use-explicit seam matches one of the use's roles, or the seam says
  so (the seam's guard lands with its first caller, #464).

## Acceptance cells

One cell per probe receipt (the battery authors, runs, and
reports every cell under the pinned javac 17.0.21.1; each repo
fixture is a verbatim copy):

| cell | probe receipt (javac) | pins |
|------|-----------------------|------|
| p4/p4b (area-3 order pair) | both wildcard-static import orders ambiguous | the AMBIGUOUS rank |
| p25 (ar3) | an inherited static constant beside the real enum's wildcard-static claimant → AMBIGUOUS — `both variable TYPE_USE in ElementType and variable TYPE_USE in Parent match`, exit 1 (javac-invalid input; the holder's unfollowed supertype withholds UNPROVEN) | inherited-member eligibility |
| p21 (ar3) | nested-of-nested constant does not claim | members-of-members exclusion |
| p8 (ar3) | type lane AMBIGUOUS, not real | A3 false-DEFINITE |
| p8b/p13 (ar3) | sole-supply and qualifier arms resolve | A3 arms |
| p5 (ar3) | `extends Base<String>` resolves `p.Base` | the clean entry name |
| p6b (ar3) | `extends @Ann Base` resolves `p.Base` | the clean entry name |
| p7 (ar3) | the on-demand arm of superclass resolution | the precedence |
| p15b (ar3) | secondary top-level superclass keys its own FQN | the index contract |
| p3/p4/p14/p24 (ar3 battery) | unfollowed clause → UNPROVEN, never fall-through (repo cells cr151-cr178; cr179-cr182 pin the decided claims beside it, cr183 the type-parameter guard) | the E5 default |
| (A5) | parse-failed supplier/superclass → UNPROVEN | abstention |

The two batteries' ID spaces OVERLAP WIDELY (p3, p4, p5, p6, p7,
p8, p9, p10, p12, p13, p14, p15, p16, p17, p2b appear in both,
with DIFFERENT shapes): area-3's p4/p4b are the wildcard-static
accumulation pair; ar3's p4 is the two-level extends cell
(`Child extends Mid extends Grand`, Grand declaring the member
`Target`; javac rejects via the inherited member, single-level
cannot follow — the E5 default). Every citation above names its
battery; a bare id is never sufficient.

Discriminating cells are named `@Test` methods; agreeing pins are
parameterized rows (the ruled shape). Regression risks
cross-checked against the pinned 61 (t16, t08a, t23/e08, m03/m14
preserved — the synthesis's checked ledger): a fix that flips any
pinned cell's expectation mints a RED cell in that fix's batch,
never a silent expectation change.

## Residuals (slice register)

- Following clauses beyond the first level (instead of withholding
  on them) stays the FLPATH-5124 policy family; the withhold is
  pinned by cells cr151-cr178.
- A clause naming an unwalked type (a JDK type outside `java.lang`
  and `java.lang.annotation`, a third-party interface) withholds;
  the recall cost is limited to
  an `@interface` nested in an owner that names such a clause.
- The USE-LANE twins of the same unprovable-membership gap stay
  residual under the PR #472 split-package owner receipt (revisit
  under FLPATH-5124): an unscanned same-package `Target` beside
  `import java.lang.annotation.*` supplies the real annotation at the
  on-demand rung (the receipt's source form), and an unscanned
  same-package type of the name beats a WALKED on-demand claimant
  (the use lane's shape, and the inherited lane's cr110 — a walked
  `bases.*` claimant resolved while a same-package shadow binds).
- A qualified clause whose lead names an unscanned same-package type
  reads the lead as a package (#483's third shape): the miss case
  already withholds; the resolved case (a walked package of the same
  name) can mis-attribute. A name that only spells a public
  NESTED JDK binary type is not a JDK-supplied name: the clause
  withholds (a same-package type spelled that way is the only
  JLS-visible supplier — javac's binary-name fallback for the nested
  type loses to it).
- A clause naming a JDK nested type by its binary spelling
  (`Thread$State`) withholds even when javac binds the JDK type and
  the import alone supplies the spelling: a recall cost, the safe
  direction.
- The JDK-supplied test reads the running JDK's `java.lang` and
  `java.lang.annotation`: a name added after the input's release
  reads as JDK-supplied when the adapter runs on a newer JDK.
  Supported releases: 17 and above.
- A multi-element `@Target({A, B})` keeps only its first element
  in the use facts; the consumer (#464) owns the use shape.
- A Java 25 `import module X;` is read as an ordinary single-type
  import; module imports are not modeled.
- The class-`p` DECL-side twin (qualified-spelling bypass vs
  in-scope class shadowing) stays with the model slice's register.
- Binary `@Target` annotations (jakarta et al.) remain unprovable —
  retain (safe direction).
- Thread confinement remains a contract, not an enforced
  guarantee.

## Budget, gates

Ceiling ~+340 gross (the synthesis estimate; plan-stage and
pre-push checks enforced). The five AGENTS gates at this slice's
own hash; saga zero before any push; loop-shape stop per AGENTS.
