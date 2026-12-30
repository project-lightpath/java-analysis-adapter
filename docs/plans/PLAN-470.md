# PLAN-470 — S2a-1b-prime (#462b): the on-demand/inherited supplier rule family

DD for #470; sub-issue of #428. DRAFT for owner ratification — the
authoritative scope statement is issue #470's body (owner ruling
2026-12-30); this document binds it into the repo's DD shape. Merge
order: #462 → **#470** → #463 → #464 → #465 → #466. The branch cuts
off #462's merged head (stacked: the supplier consults exist only
there); it lands BEFORE #463 opens and BEFORE #464 wires the
consumers (the consumer-less receipt covers every routed finding
until then).

## 1. Requirements (the four rules + the routed ensemble ledger)

The family owns the supplier-side consults of the binding ladder
(`TargetBindingSources`). Nothing outside the supplier rungs and
their index changes.

- **A2 — staticOnDemandClaim accumulates**: claimants across ALL
  wildcard-static imports (≥2 distinct → AMBIGUOUS; javac p4/p4b
  receipts — both import orders ambiguous today); the binaryName
  guard (JLS 7.5.4 — DIRECT members only; p21: a nested-of-nested
  constant must not claim); unwalked supplier → UNPROVEN; no
  constant-existence check omitted in the real-enum branch (a BOGUS
  spelling must not mint a real identity); failed supply → UNPROVEN,
  never decided-absent; no import-order dependence.
- **A3 — the type lane sees static-on-demand member TYPES**: p8
  (javac AMBIGUOUS where the model mints real — a false DEFINITE);
  p8b/p13 (sole-supply and qualifier arms resolve cleanly where the
  model lies UNRESOLVED).
- **A4 — the inherited rung's three layers + the RULED default**:
  consume `TypeFacts.extendsEntries` through the never-admitted
  accessors (the clean tree-descended name; p5 `Base<String>` / p6b
  `@Ann Base` poison the raw render); key `topLevelFiles` by every
  non-nested top-level type (p15b: a secondary top-level
  superclass); add the on-demand arm to superclass resolution per
  the AGENTS site-filter precedence (p7); the RULED default
  threshold (E5): any unfollowed extends/implements clause →
  UNPROVEN, never a silent fall-through to the import rung (the
  p3/p4/p14/p24 FLPATH-5124 family becomes honest abstention).
- **A5 — parseFailed suppliers/superclasses abstain** (UNPROVEN),
  never read as established absence (the parse failure's facts are
  cached with no marker today).

**The routed ensemble ledger** (owner-ruled to this slice,
2026-12-30; none is a live false DEFINITE while consumer-less):

- The import rungs' KIND blindness: a single-static FIELD import of
  `Target` mints a RESOLVED type claim — the JLS namespace
  distinction (types vs fields) is not consulted
  (`TargetBindingLadder.importClaimants`).
- The qualified-spelling bypass's real-flag: a fully-qualified
  `java.lang.annotation.ElementType.TYPE` (any non-TYPE_USE
  constant) bypasses to real=true — the identity gate checks
  TYPE_USE only.
- The same-package/on-demand poison-blindness:
  `packageTopLevelDeclarations` collapses duplicate-FQN claimants
  via the typeContaining rendering (the duplicate-abstain discipline
  not applied at this rung); `samePackageClaim` lacks the
  unwalked-competitor discipline.
- The `java.lang` on-demand skip: `import java.lang.*` is skipped
  without setting unwalked=true — an unestablishable supply
  silently dropped.
- Thread safety: `unitFactsOf`'s HashMap mutation outside the
  synchronized block (corroborated 4/4).
- `firstValueExpression` edge cases (TargetScopeCollector): empty
  array `@Target({})` → memberSpelling junk `{}`; non-value first
  arguments (a user @Target with a different attribute name);
  multi-element arrays captured only to the first element.
- The use-explicit overload's missing role guard: a spelling that
  matches none of the use's roles is silently classified.

Out of scope (stays with the model slice / its own register): the
class-`p` DECL-side twin; binary @Target annotations; the
multi-level inherited rungs (FLPATH-5124 policy work beyond E5's
honest abstention).

## 2. Cells

One cell per probe receipt (area 3's battery at s2a-ar3/probes):
p3-p8, p8b, p13, p14, p15b, p21, p24, plus A2's p4/p4b — each
becomes a battery cell + a repo fixture + a truth-table row per the
plan's conventions. Discriminating cells named; agreeing pins as
parameterized rows (the ruled shape). Regression risks cross-checked
against the pinned 61 (t16, t08a, t23/e08, m03/m14 all preserved —
the synthesis's checked ledger): every cell whose expectation flips
under a fix is a RED cell in that fix's batch, never a silent
expectation change.

## 3. Design constraints

- The two-lane ladder's structure, the verdict vocabulary, and the
  consumer seams are FROZEN (they ride #462/#463) — this slice only
  corrects supplier-side decisions and adds the E5 default.
- The routing invariant is enforced: extends/implements reads route
  through the never-admitted accessors (the #472 merge receipts the
  pattern at `0e2ac3c9`).
- Degrade-the-supply, never decide-absent: every unestablishable
  supplier fact maps to UNPROVEN (the t09 discipline generalized to
  A2/A5 and the E5 default).

## 4. Size, gates, stop condition

- Ceiling ~+340 gross (the synthesis estimate; plan-stage and
  pre-push checks enforced).
- Five gates per AGENTS at this slice's own hash; saga zero before
  any push; loop-shape stop per AGENTS.
