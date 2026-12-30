# The Supplier Rule Family (#470)

Status: DRAFT (owner ratification pending on issue #470) —
RETROACTIVE: written from the decided receipts (the owner rulings,
the probe batteries, the #472 loop), not DD-first; where this doc
and the code disagree, the doc is suspect.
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
degraded-results model — this slice generalizes its abstention
discipline to supplier facts)

## Requirements

The family owns the supplier-side consults of the binding ladder
(`TargetBindingSources`) and their index. Nothing outside the
supplier rungs changes; the two-lane ladder's structure, the verdict
vocabulary, and the consumer seams are FROZEN (they ride
#462/#463).

### A2 — staticOnDemandClaim accumulates

Claimants across ALL wildcard-static imports: ≥2 distinct →
AMBIGUOUS (javac p4/p4b — the wildcard-static order pair, both
import orders ambiguous today); the binaryName guard (JLS 7.5.4: a
static-import-on-demand makes accessible the named type's static
members — declared AND inherited, so an inherited static constant
REMAINS an eligible claimant — this supersedes the issue's original
"direct members only" wording, refuted by the p25 javac receipt;
the rule never imports members NESTED BELOW a member type of the
named type — p21: a nested-of-nested constant must not claim);
unwalked supplier → UNPROVEN; the real-enum branch checks constant
existence (a BOGUS spelling must not mint a real identity); failed
supply → UNPROVEN, never decided-absent; no import-order
dependence.

### A3 — the type lane sees static-on-demand member TYPES

p8: javac AMBIGUOUS where the model mints real — a false DEFINITE.
p8b/p13: sole-supply and qualifier arms resolve cleanly where the
model lies UNRESOLVED.

### A4 — the inherited rung's three layers + the RULED default

- Consume `TypeFacts.extendsEntries` through the never-admitted
  accessors (the clean tree-descended name; p5 `Base<String>` and
  p6b `@Ann Base` poison the raw render). The routing invariant is
  enforced — the #472 merge receipts the accessors pattern at
  `0e2ac3c9`.
- Key `topLevelFiles` by every non-nested top-level type (p15b: a
  secondary top-level superclass).
- Add the on-demand arm to superclass resolution per the AGENTS
  site-filter precedence (p7).
- The RULED default threshold (E5): any unfollowed extends/implements
  clause → UNPROVEN, never a silent fall-through to the import rung —
  the p3/p4/p14/p24 FLPATH-5124 family becomes honest abstention.

### A5 — parseFailed suppliers abstain

A parse-failed supplier or superclass is UNPROVEN, never read as
established absence (the cached facts carry no marker today).

### The routed ensemble ledger (owner-ruled here 2026-12-30)

None is a live false DEFINITE while the ladder is consumer-less.
Items marked LANDED were fixed in the predecessor loop and stay
here as regression-cell receipts; the unmarked items are this
slice's work.

- Same-package/on-demand poison-blindness (STILL OPEN):
  `packageTopLevelDeclarations` collapses duplicate-FQN claimants
  (the duplicate-abstain discipline not applied at this rung);
  `samePackageClaim` lacks the unwalked-competitor discipline.
- The `java.lang` on-demand skip (STILL OPEN): `import java.lang.*`
  dropped without unwalked=true — an unestablishable supply
  silently discarded.
- `firstValueExpression` (STILL OPEN, one edge): multi-element
  arrays captured only to the first element (javadoc'd as
  intended); the empty-array and non-value-first-argument edges
  were LANDED fixed in the #472 loop.
- The use-explicit overload's missing role guard (STILL OPEN): a
  spelling that matches none of the use's roles is silently
  classified.
- Import-rung KIND blindness — LANDED (a single-static FIELD
  import never supplies a type-position claim;
  `TargetBindingLadder.singleStaticTypeSupply`).
- The qualified-spelling bypass's real-flag — LANDED (the bypass
  gates on full-spelling equality; a non-TYPE_USE constant yields
  real=false).
- Thread safety — LANDED (`TargetBindingScanIndex.unitFacts` is a
  ConcurrentHashMap; `unitFactsOf`'s `computeIfAbsent` is atomic).

**Landed status of the A2/A4/A5 arms**: LANDED everywhere below
means AT THE BINDING-MODEL BRANCH HEAD (the predecessor PR,
unmerged at this writing — the reviewed main does not yet contain
these symbols); the claimant
accumulation, the real-enum constant-existence check, the UNPROVEN
arms on unestablishable supply, the `topLevelFiles` keying by every
non-nested top-level type, the on-demand superclass arm, and the
parseFailed abstention are ALREADY at the branch head (the
cr-receipts in the #472 loop). NOT landed: the INHERITED-static
arm of A2 — the branch consult matches the holder's OWN
public-static fields only (`binaryName().equals(holderType)`), so
an inherited static constant adds no claimant and the p25 AMBIGUOUS
result is not yet produced. This slice's remaining work: the
inherited-static arm, the acceptance cells pinning the landed arms
as regression guards, the E5 default remainder, and the still-open
ledger above.

## Acceptance cells

One cell per probe receipt (the battery authors, runs, and reports
every cell under the pinned javac 17.0.21.1; each repo fixture is a
verbatim copy):

| cell | probe receipt (javac) | pins |
|------|-----------------------|------|
| p4/p4b (area-3 order pair) | both wildcard-static import orders ambiguous | A2 accumulation |
| (A2-inherited) | p25 (ar3): an inherited static constant beside the real enum's wildcard-static claimant → AMBIGUOUS — `both variable TYPE_USE in ElementType and variable TYPE_USE in Parent match`, exit 1 | A2 inherited eligibility (JLS 7.5.4) — pins NOT-YET-IMPLEMENTED behavior (this slice's work) |
| p21 (ar3) | nested-of-nested constant does not claim | A2 binaryName guard (7.5.4) |
| p8 (ar3) | type lane AMBIGUOUS, not real | A3 false-DEFINITE |
| p8b/p13 (ar3) | sole-supply and qualifier arms resolve | A3 arms |
| p5 (ar3) | `extends Base<String>` resolves `p.Base` | A4 clean name |
| p6b (ar3) | `extends @Ann Base` resolves `p.Base` | A4 clean name |
| p7 (ar3) | the on-demand arm of superclass resolution | A4 site filter |
| p15b (ar3) | secondary top-level superclass keys its own FQN | A4 index |
| p3/p4/p14/p24 (ar3 battery) | unfollowed clause → UNPROVEN, never fall-through | A4 E5 default |
| (A5) | parse-failed supplier/superclass → UNPROVEN | A5 |

The two batteries' ID spaces OVERLAP WIDELY (p3, p4, p5, p6, p7,
p8, p9, p10, p12, p13, p14, p15, p16, p17, p2b appear in both,
with DIFFERENT shapes): area-3's p4/p4b are the wildcard-static
accumulation pair; ar3's p4 is the two-level extends cell
(`Child extends Mid extends Grand`, Grand declaring the member
`Target`; javac rejects via the inherited member, single-level
cannot follow — E5's honest abstention). Every citation above
names its battery; a bare id is never sufficient.

Discriminating cells are named `@Test` methods; agreeing pins are
parameterized rows (the ruled shape). Regression risks cross-checked
against the pinned 61 (t16, t08a, t23/e08, m03/m14 preserved — the
synthesis's checked ledger): a fix that flips any pinned cell's
expectation mints a RED cell in that fix's batch, never a silent
expectation change.

## Design constraints

- Degrade-the-supply, never decide-absent: every unestablishable
  supplier fact maps to UNPROVEN (t09's discipline generalized).
- The routing invariant holds: extends/implements reads route through
  the never-admitted accessors.

## Residuals (slice register)

- Multi-level inherited rungs beyond E5's honest abstention stay
  unpinned (the FLPATH-5124 policy family).
- The class-`p` DECL-side twin (qualified-spelling bypass vs in-scope
  class shadowing) stays with the model slice's register.
- Binary `@Target` annotations (jakarta et al.) remain unprovable —
  retain (safe direction).
- Thread-confined per scanner remains a CONTRACT, not an enforced
  guarantee, beyond the `unitFactsOf` fix.

## Budget, gates

Ceiling ~+340 gross (the synthesis estimate; plan-stage and pre-push
checks enforced). The five AGENTS gates at this slice's own hash;
saga zero before any push; loop-shape stop per AGENTS.
