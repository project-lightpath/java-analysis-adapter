# The Supplier Rule Family (#470)

Status: DRAFT (owner ratification pending on issue #470)
Deciders: @jordigilh (owner ruling 2026-12-30: the #462 fix batch
splits — the supplier rule family becomes its own slice, landing
after #462, before #463 opens)
References: issue #470 (the authoritative scope statement),
PLAN-428-REBUILD §3.2/§7 (branch-current, as amended through the
#472 loop), the #472 routed-thread ledger, the area-3 probe battery
at s2a-ar3/probes, DD-001 (the degraded-results model — this slice
generalizes its abstention discipline to supplier facts)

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
REMAINS an eligible claimant; the rule never imports members
NESTED BELOW a member type of the named type — p21: a
nested-of-nested constant must not claim); unwalked supplier →
UNPROVEN; the real-enum branch checks constant existence (a BOGUS
spelling must not mint a real identity); failed supply → UNPROVEN,
never decided-absent; no import-order dependence.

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

- Import-rung KIND blindness: a single-static FIELD import of
  `Target` mints a RESOLVED type claim — the JLS namespace
  distinction (types vs fields) is not consulted
  (`TargetBindingLadder.importClaimants`).
- The qualified-spelling bypass's real-flag: a fully-qualified
  `java.lang.annotation.ElementType.TYPE` (any non-TYPE_USE
  constant) bypasses to real=true — the identity gate checks
  TYPE_USE only.
- Same-package/on-demand poison-blindness:
  `packageTopLevelDeclarations` collapses duplicate-FQN claimants
  (the duplicate-abstain discipline not applied at this rung);
  `samePackageClaim` lacks the unwalked-competitor discipline.
- The `java.lang` on-demand skip: `import java.lang.*` dropped
  without unwalked=true — an unestablishable supply silently
  discarded.
- Thread safety: `unitFactsOf`'s HashMap mutation outside the
  synchronized block (corroborated 4/4).
- `firstValueExpression` edge cases (TargetScopeCollector): empty
  array `@Target({})` → memberSpelling junk `{}`; non-value first
  arguments; multi-element arrays captured only to the first
  element.
- The use-explicit overload's missing role guard: a spelling that
  matches none of the use's roles is silently classified.

## Acceptance cells

One cell per probe receipt (the battery authors, runs, and reports
every cell under the pinned javac 17.0.21.1; each repo fixture is a
verbatim copy):

| cell | probe receipt (javac) | pins |
|------|-----------------------|------|
| p4/p4b (area-3 order pair) | both wildcard-static import orders ambiguous | A2 accumulation |
| (A2-inherited) | an inherited static constant beside a second wildcard-static claimant → AMBIGUOUS | A2 inherited eligibility (JLS 7.5.4; new battery cell at RED) |
| p21 | nested-of-nested constant does not claim | A2 binaryName guard (7.5.4) |
| p8 | type lane AMBIGUOUS, not real | A3 false-DEFINITE |
| p8b/p13 | sole-supply and qualifier arms resolve | A3 arms |
| p5 | `extends Base<String>` resolves `p.Base` | A4 clean name |
| p6b | `extends @Ann Base` resolves `p.Base` | A4 clean name |
| p7 | the on-demand arm of superclass resolution | A4 site filter |
| p15b | secondary top-level superclass keys its own FQN | A4 index |
| p3/p4/p14/p24 (ar3 battery) | unfollowed clause → UNPROVEN, never fall-through | A4 E5 default |
| (A5) | parse-failed supplier/superclass → UNPROVEN | A5 |

The two batteries' ID spaces are disjoint and COLLIDE at p4: the
area-3 order pair (A2's p4/p4b — the wildcard-static accumulation
cells) and the ar3 battery's p4 (the two-level extends cell:
`Child extends Mid extends Grand`, Grand declaring the member
`Target`; javac rejects via the inherited member, single-level
cannot follow — E5's honest abstention). Each row names its
battery; a bare id never spans both.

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
