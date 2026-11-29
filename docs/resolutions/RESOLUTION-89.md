# RESOLUTION-89 — Proxy-target type matching via javac index shapes

Issue: project-lightpath/java-analysis-adapter#89 (filed by the #85
triage item 3; RESOLUTION-61 §Residuals named this "its own
follow-up").
Branch: `issue-89-proxy-target-javac-shapes` from `origin/main` @
`075c94d` (the PR #92 / #90 merge).
Commits: PLAN_89 `8a18f28` (+ rounds 1-3 amendments through
`140ab61`), RED_89 `7cf56f5`, GREEN_89 (this series), EVIDENCE_89
(this commit), REVIEW_89_n (implementation review rounds).

## What changed

The proxy-target type matching (metadata rows vs source proxy
targets) resolves the target's DECLARING TYPE through javac index
shapes behind `flpath.java.symbolindex` (default ON), with the
textual ladder preserved as both the flag-off path and the
decline-fallback:

- **`JavacProxyTargetTypeShapes`** (new seam, bare Optionals — NO
  evidence channel; the opt-out gate lives inside):
  `declaringType` (the unique usable index type in the target's file
  named by the #77/#90-normalized `ownerTypeFor` anchor — NEVER the
  raw `typeContaining(file, method.start())`; a misanchored,
  anonymous (`unknown`), duplicate, error-shaped, or LOCAL/ANONYMOUS
  owner declines) and `shapeMatches` (the qualified arm is EXACT and
  case-sensitive against the declaring type's canonical and binary
  spellings; the unqualified arm mirrors the textual arm-3 semantics
  — case-insensitive, uniqueness-required — at INDEX granularity,
  with the usable-simple-name counts memoized once per seam
  instance). A spelling with generic arguments declines: D1 is
  enforced by the PAIR of the `<` guard and the exact (non-erasing)
  comparisons — see the M7c receipt.
- **The ladder** (PLAN-89 §3.2, three adversarial plan rounds):
  repair-only — the textual TRUE arms (exact top-level equality,
  unique top-level simple name) return before any seam
  participation; the two textual FALSE vacuum arms consult the shape
  (`return shapes.shapeMatches(...)`), which can only produce TRUE
  or decline. Flag-off the seam is empty and the matcher is
  byte-identical. Threading: `matchingProxyMetadata` creates one
  seam instance and one lazily-memoized `LazySupplier` per target —
  no eager seam work on the textual-answer path.
- **Vacuum-fill promotions are the sanctioned behavior change**
  (flag-on only): nested-declaring-type spellings (binary
  `demo.Outer$Inner`, dotted `demo.Outer.Inner`, unique simple
  `Inner`) now match their rows (DEFINITE-eligible), and a Quarkus
  NON-normal-scoped target emits through a repaired exact row
  (`skipNonNormalQuarkusTarget` flips on `exactMetadataTarget` —
  external metadata naming the true target, the same evidence class
  that rescues non-normal targets with textual matches).

## Acceptance evidence (issue #89)

- 22 cells in the new `JavacProxyTargetMigrationTest` (the
  Javac*MigrationTest pattern; zero edits to existing tests; 19 at
  EVIDENCE_89 + A19 at REVIEW_89_1 + A20 at REVIEW_89_2 + A21 at
  CR-1): 9
  repair cells (nested binary/canonical/simple, the #90
  anchor-divergence pin, the accepted granularity divergence,
  overload descriptor composition, Quarkus normal + non-normal
  twins) and 10 abstention/parity/characterization cells (ambiguity
  at both granularities, divergent qualified spellings incl.
  case-divergent binary, generics, anonymous/local/cyclic owners,
  the candidateId-filter interaction, the A8 top-level
  over-approximation kept).
- **RED-discovered behavior fact**: an unmatched proxy row does NOT
  suppress the proxy fact — the model emits a POSSIBLE
  `potential_framework_proxy_target` fact for every non-skipped
  target. The flag-off golden is "the potential fact stays
  non-DEFINITE" (mirroring #61's UNRESOLVED goldens), not absence;
  the only fact-less flag-off cell is the Quarkus
  non-normal-scoped skip (Q2). The plan was amended at RED.
- Probe receipts: P1 (scratch, outside the tree — the vacuum
  inventory confirmed empirically: `typeName()` is top-level for a
  nested method's file; `textual(demo.Outer)=true`,
  `textual(demo.Outer$Inner)=textual(demo.Outer.Inner)=
  textual(Inner)=false`; the index carries both canonical and binary
  nested spellings, usable); P3 (plan-review round 2, run by the
  reviewer: `extends missing.B` does NOT set type-level errorType —
  only cyclic inheritance does; the A13/A16 fixtures use cyclic).
- Gates: `make adapter-test` **920 executions** (default=808,
  large=1, sootup=113; main's floor at rebase time **898** — #83's
  PR #96 merged mid-flight, exactly as PLAN-89 §7 anticipated —
  plus 22 cells, ZERO other churn), zero failures; the Makefile
  floor is raised to 920. (Pre-rebase measurements: 849 + 22 = 871
  on the un-rebased branch.)
  `make java-lint` PASS, zero findings outside the baseline (the
  FAIL line in the log is the lint plugin's own self-test fixture,
  not production code). `make evidence-validate` pass.
- No fabrication: every repair requires an actual usable indexed
  declaration of the method's declaring type (unique by name in the
  file) and an exact-or-unique spelling identity; ambiguity and
  error/local/anonymous shapes decline (M4/M5/M5b receipts).

## Mutation checks (executed, all red under exactly their own mutation)

1. Remove the shape arm (matcher vacuum arms return false) ⇒ 7
   repair cells.
2. Raw anchor (`typeContaining(file, method.start())`) ⇒ A15 ONLY
   (the #90 divergence pin: the raw anchor resolves
   `demo.Outer$Inner$First`, itself a usable index type, so the
   qualified arm declines — exactly one cell moves).
3. Force `enabled()` true ⇒ 9 flag-off twins red (the shared `of()`
   cache gate is the real flag-off protection; the seam's own checks
   are the #61-pattern belt-and-suspenders).
4. Remove the unqualified uniqueness filter ⇒ A4/A5 (ambiguity at
   nested and top-level granularity).
5. Remove the usable filter in `declaringType` ⇒ A13 + A10 (cyclic
   error type; LOCAL nesting kind).
5b. Remove the usable filter in the simple-name counts ⇒ A16 ONLY
   (the cyclic duplicate becomes a counted referent).
6. Simple-name the qualified arm ⇒ 5 cells (the exact
   canonical-or-binary identity is load-bearing).
7. (M7 and M7b were run separately and were BOTH vacuous — recorded
   per the #61 B5 rule.) M7c, the combined erasing implementation
   (drop the `<` guard AND erase the normalization — what an
   implementer reusing the textual `simpleName()` would write) ⇒
   A11/A11b ONLY. D1 is enforced by the PAIR: the `<` guard holds
   the unqualified generic spelling, the exact comparisons hold the
   qualified one.
8. M8 (REVIEW_89_1): raw anchor WITH the member-membership
   confirmation ⇒ A15 ONLY (the misattribution declines); raw anchor
   WITHOUT the confirmation ⇒ A19 ALSO red — a row naming the
   misattributed usable sibling FABRICATES a repair. The
   member-membership filter in `declaringType` is load-bearing.
9. M9 (REVIEW_89_2): raw anchor WITH the METHOD-kind check ⇒ A15
   ONLY; WITHOUT the kind check ⇒ A20 ALSO red — a sibling class
   NAMED like the method satisfies a kind-less name test through its
   implicit constructor and FABRICATES the repair. The kind check is
   load-bearing.
10. M10 (CR-1): revert the counts map to lowercased
    `Locale.ROOT` keys ⇒ A21 ONLY — `Inner` vs dotless-ı `ınner`
    under-declares as unambiguous and repairs a row the arm-3
    semantics refuse. The `String.CASE_INSENSITIVE_ORDER` equivalence
    (the SAME relation as `equalsIgnoreCase`) is load-bearing.

## Review record

- **Plan review**: 3 adversarial rounds + 1 confirmation round
  (Engram-grounded subagents): 6 → 6 → 2 → CLEAN findings. Material
  corrections: the structural LOCAL decline (A10 — the local-class
  anchor probe was withdrawn); D1's specification (the shape arm's
  no-erasure, A11b); the index-granularity divergence accepted and
  cell-pinned (A16); the interaction cells (A17 candidateId filter,
  A18 overloads, Q2 Quarkus skip-flip); the probe-disproven
  error-type premise (round 2: `extends missing.B` is NOT type-level
  errorType — cyclic inheritance is, P3); the A15 fixture shape
  (First nested INSIDE Inner) and A16's second-package duplicate
  (round 3: same-package trips `flagDuplicates`). Loop closed at
  confidence **0.91**.
- **Implementation review** (fresh Engram-grounded adversarial
  subagent): round 1, 6 findings — 1 MAJOR (the name-keyed
  `declaringType` lookup never confirmed the resolved shape DECLARES
  the method; an anchor misattribution to a same-named usable
  sibling would fabricate a repair — fixed with a
  member-membership filter, pinned by A19 + the M8 receipt pair),
  2 MINOR (the LazySupplier single-threaded contract, now
  documented; the per-target counts rescan, documented as accepted
  O(targets x files) with the lazy scan), 3 NIT (the dotless
  default-package `$`-spelling vacuum documented; the stale
  candidateId line reference removed; the Supplier import cleanup).
  All addressed in REVIEW_89_1; A19 added (20 cells, floor 868 →
  869). Round 2 verified every incorporation semantically correct
  and found 1 MINOR (constructors are indexed under the owner's
  simple name, so a kind-less member test passes on a sibling class
  NAMED like the method — fixed with a METHOD-kind requirement,
  pinned by A20 + the M9 receipt pair) and 1 NIT (the acceptance
  section's stale cell/floor counts, updated); addressed in
  REVIEW_89_2 (21 cells, floor 869 → 870). Round 3 verified both
  fixes and closed the loop CLEAN (one non-blocking trim()
  divergence, recorded as a residual). CodeRabbit CR-1 (the PR-stage
  backstop): 1 Minor — the uniqueness counts' `toLowerCase(
  Locale.ROOT)` keys diverge from the `equalsIgnoreCase` relation
  for case-fold variants (`Inner` vs dotless-ı `ınner`), under-
  declaring ambiguity; fixed with a `String.CASE_INSENSITIVE_ORDER`
  map (the same relation the counts feed), pinned by A21 + receipt
  M10 (22 cells). Post-CR rebase onto the #96 merge: floor
  re-measured 898 → 920, no code conflict (#83's surface was
  disjoint, as planned).

## Residuals

- The candidateId filter in `matchingProxyMetadata` still
  compares TOP-LEVEL simple names — a row whose targetType is
  shape-repaired but whose candidateId names the nested owner is
  dropped (A17 characterization). Follow-up candidate, out of scope.
- The A8 top-level over-approximation (a row naming the top-level
  type of a nested-method target matches via arm 1) is kept by
  repair-only.
- Generic-spelled rows stay unmatched (D1); metadata-side C6
  spellings stay textual (external spellings, per RESOLUTION-61).
- Fact-identity spellings (`callee` keeps `file.typeName()` —
  top-level even for nested methods) are unchanged: the matcher
  change does not touch fact IDs.
- The shape arm compares `metadataType.trim()` while the textual
  arms compare the raw string (implementation-review round 3): a
  whitespace-padded row spelling can repair where the textual ladder
  would not. Inside the vacuum-fill sanction (the repair still
  requires the exact canonical/binary spelling of the actual
  declaring type); accepted.

Confidence score: **0.90** — the ladder design survived four
adversarial plan rounds; the flag-off path is byte-identical by
construction (the shared `of()` gate, receipt M3b) and pinned in
every cell; nine mutation receipts hold, each red under exactly its
own mutation (including the two initially-vacuous receipts reworked
per the #61 B5 rule); the residual surface (candidateId filter,
top-level over-approximation, generics) is enumerated with reasons.
