# PLAN-243 — The four heavy lifts from #238 (PR #242's review loop)

Issue: project-lightpath/java-analysis-adapter#243. Branch
`issue-243-heavy-lifts` from `origin/main` (1b338df3). The four
findings are CodeRabbit Minor threads from PR #242's review history
(round-13 "Heavy lifts" table in `docs/plans/PLAN-238.md` on branch
`issue-238-entrypoint-followups`, HEAD c0ad6dc3 of
`issue-242-reference-material` carries the code they were filed
against).

## 0. Preflight facts (first-hand, 2026-12-11)

### 0.1 The dependency on the seed graft (blocking for ALL FOUR items)

All four findings target PR-242-era machinery that is NOT on
origin/main at 1b338df3 — verified by grep on this tree:

| Item | Target seam | On main? |
|------|-------------|----------|
| 1 (C7vu-) | per-signature witness channel (`inheritedObserverSignatures`, `witnessedFor`, `QuarkusGateEvidence`), `memberGatewayAllows` | NO — main has only the #214 type-granular `inheritedObserverBases` witness |
| 2 (C7vvC) | `memberGatewayAllows` member gate + producer-channel evidence (`addProducerCandidates`) | NO — `memberGatewayAllows` does not exist on main |
| 3 (C7vvL) | `observerSignatureKey` with the \u0001 domain tag, `JavacMemberCorrelation.multi_type_file` abstention | NO — main's `observerSignatureKey` predates the tag; the tag lives only on the reference branch |
| 4 (C7vvU) | `skipInlineTypeUseAnnotations` (TextLayer08's own inline type-use skip, behind the PMD-extracted `segmentAfterDot`) | NO — main's `qualifiedIdentifierEnd` is already whitespace-tolerant around the dot; the seed graft REPLACES it with the segmented version, and the segmented version loses tolerance |

The seed session (ses_d9878b553ffek4IGf6shQaPpfg, worktree
`238-seed-dispositions`, branch `issue-238-seed-dispositions`) is
grafting the validated items 1-4 core onto origin/main; at preflight
it has ZERO commits beyond main. Sequencing options were put to the
owner (item-4-first is VOID: item 4 also depends on the graft — see
the table above). Default per the issue text: rebase from origin/main
when the seed lands pieces we need; everything below is designed to
compose on top of the grafted state.

### 0.2 Item-3 seam map (the hardest, spiked first — spike status below)

- `JavacMemberCorrelation.correlatedWithIndex` abstains with
  `multi_type_file` when `singleTypeFile(file)` is false.
  `singleTypeFile` counts ALL index types in the file — nested types
  included — so BOTH the K125 child (nested `java/lang/String`) and
  the C7vvL child (unrelated top-level `Helper243L`) abstain.
- After the multi_type_file guard, the lookup is already tightly
  bound: `sameFileOwnerMembers` (absolute-normalized path identity +
  owner type), name + kind + arity filter, `error_type_member`
  abstention, unique-member correlation or the `JavacOverloadBijection`
  with the `withinDeclarationWindow` offset-window identity check.
- K125 under correlation: the child's `onEvt(java.lang.String)`
  canonicalizes to the NESTED `demo.Child125.java.lang.String` —
  which does NOT equal the base's canonical `java.lang.String`.
  Therefore a STRICT variant that tolerates multi_type_file leaves
  K125's no-collision assertion intact (obscured overload stays an
  overload), while the C7vvL genuine override (canonical ==
  canonical) finally collides and suppresses. The K125 protection
  never depended on the tag staying the ONLY mechanism — it depends
  on the two keys being GENUINELY different types, which correlation
  preserves.

### 0.3 Spike (item 3) — SCRATCH, outside the tree

Worktree `/private/var/folders/.../T/opencode/spike-243-c7vvl`
(detached at c0ad6dc3, reference branch — not for merge, scratch
only): cell `spike243LOneSideCorrelatedOverrideSuppresses` (the
C7vvL shape exactly) + a one-guard removal of the multi_type_file
abstention at the observer-key seam. RED first (the extra base fact
on the unmodified reference tree), then patched, then K125 re-run
for the preserved-cell check. Receipt lands here when run.

### 0.4 #246 interactions (port, do not re-derive)

- `maskAnnotationArguments` / `ownerNestedInEnclosing` working
  internal-chain versions live on branch
  `issue-242-reference-material` (the round-16/18 sweep state). Port
  from there; note any #246 checklist item closed by reference in
  the PR body.
- Items that may close by reference: none identified at preflight
  that are not ALREADY part of the seed graft (the mask chains ride
  the graft). Re-audit after the seed lands.

## 1. The four items (design + confidence)

### Item 1 — C7vu-: inherited injection sites (confidence 0.7)

Shape: `@ApplicationScoped abstract Base` with `@Inject` members; a
single-level concrete BEAN subclass makes them real (ArC injects
inherited members). Retain the injection fact when a bean-evidence
subclass witness exists — mirror of the seed's item-1 witness
channel (`witnessedFor` / `QuarkusGateEvidence`), applied to the
injection member gate (`memberGatewayAllows`) instead of the
@Observes gate. Boundaries: single level of extends resolution (the
`InheritedSuperclassResolution` precedent); subclass bean evidence
per the unified `isQuarkusBeanCandidateDeclared` predicate
(non-static-member / vetoed subclass witnesses nothing — K57/K50
discipline); facts at the SAME certainty the witness channel emits
for observers; decline when no witness. TDD cells: the C7vu- shape
RED (inherited @Inject retained through bean child), the
no-witness decline, the non-candidate witness decline, the veto
decline, one-level bound (grandchild does not witness through
middle), pairwise with the K115 per-member gate cells.

Confidence 0.7: the machinery template exists (seed item-1) and the
ArC receipt class exists (RESOLUTION-159/172 javap receipts for the
observer analog; the INJECTION analog needs its own receipt —
first-hand javap or ArC source walk BEFORE the GREEN commit).

### Item 2 — C7vvC: producer-declaring nested beans (confidence 0.75)

Shape: shape-eligible nested owner (the nested Arc bean candidate /
nested @Path arms of `memberGatewayAllows`) declaring an instance
`@Produces` method is a dependent bean with real injection sites —
admit at the member gate via producer-channel evidence (the
`addProducerCandidates` → candidateId pipeline, already
position-checked by #242's item-4 anonymous gate). Design: extend
`memberGatewayAllows`'s evidence inputs with the producer-candidate
set (same wiring style as `observerBeanEvidence`); a nested owner in
that set passes the member gate. Keep the K112/K113 anonymous
abstention intact; producers inside anonymous bodies must keep
declining. TDD cells: the C7vvC shape RED, anonymous-producer
decline (existing K112 regression), promoted-owner interplay,
non-producer nested decline.

Confidence 0.75: bounded, the evidence channel pattern exists;
risk is in ArC's dependent-bean discovery detail (receipt first).

### Item 3 — C7vvL: one-side-correlated override suppression (confidence 0.55 pre-spike)

Design: a STRICT correlation variant for the observer key only —
when the standard `correlatedMethod` abstains with `multi_type_file`
evidence, retry a strict lookup that REMOVES only that guard and
keeps `comment_corrupted_parameters`, `error_type_member`,
`member_absent`, the bijection ambiguity handling, and the
`withinDeclarationWindow` offset validation. Key invariant
(§0.2): K125 stays green because correlation preserves the genuine
type difference; the tag stays as defense-in-depth for the case the
strict retry ALSO abstains (then the key falls back to text and the
K125 pin's one-side-correlated residual applies, POSSIBLE-graded).
Abstention visibility: the strict retry's multi_type_file tolerance
must NOT suppress the #62 abstention evidence the standard path
records (the diagnostics channel is untouched — the retry is a
key-rendering concern, not a scan concern).

Hazards to probe in the spike (and in RED/GREEN): (a) same child
file with the override in one top-level type and a same-name
same-arity member in the OTHER top-level type — the bijection must
disambiguate by offset window, else abstain (fail-open to text);
(b) a multi-type file PLUS a comment-corrupted parameter text —
comment guard fires first, stays abstained; (c) error-typed members
in the group keep abstaining; (d) opt-out (`flpath.java.symbolindex
=false`) keeps the whole text residual (K122).

Confidence 0.55 pre-spike (hardest; the \u0001 tag's recorded
purpose is exactly "no cross-domain collisions" — relaxing at the
seam must not reintroduce the false collision the tag closed).
Spike receipt updates this number.

### Item 4 — C7vvU: whitespace-aware qualified annotation names (confidence 0.85)

JLS 3.5 permits whitespace around the dot in `@demo . Mark`. The
seed's `skipInlineTypeUseAnnotations` scans bare identifier/dot
characters and BREAKS on whitespace before the dot (consumed set is
identifier-part ∪ {'.'}), so the post-dot segment parser
(`segmentAfterDot` → qualifiedIdentifierEnd's segmented form) sees a
spurious `-1`/misparse and the K129 type-use anonymous gate
degrades. Fix: make the inline scan whitespace-aware in the same
style as main's current `qualifiedIdentifierEnd` (skipWhitespace
between segments; a whitespace-separated dot is a SEGMENT SEPARATOR,
not an identifier character). Boundary probes per AGENTS: empty
segment after dot, single-char segment, `@ .` (dot immediately after
@ with whitespace), newlines and tabs around the dot, trailing dot
at EOF. TDD cell: the K129-shape anonymous gate with `@demo . Mark`
type-use annotation (RED on the grafted state), plus the
ordinary-text control.

Confidence 0.85: small, local, main's own pre-graft
`qualifiedIdentifierEnd` is the working template.

## 2. TDD sequence (per item, per AGENTS)

RED_n (failing cell, exactly-expected red set) -> GREEN_n (minimal
fix, `make adapter-test` zero failures + `make java-lint` zero
findings) -> REFACTOR if needed -> EVIDENCE (receipts: mvN mutation
red-set, coverage floor via `make adapter-coverage`). Order item 4
→ 2 → 1 → 3 (risk-ascending), or as the seed's landing dictates —
all after the seed graft is on main and this branch is rebased.
Adversarial plan review (subagent, glm-5-3#high, full-tree) on THIS
plan before any RED; post-implementation full review loops until no
new addressable findings; `@coderabbitai full review` after push.

## 3. Boundary (verbatim)

"Findings on pre-existing seams or on review-loop-added code outside
THIS issue's four items are #246 scope — reply with the issue link,
never fix in-PR."

Declared in the PR body up front with the four-item scope list.
