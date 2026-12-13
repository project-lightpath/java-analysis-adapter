# PLAN-250 — Annotation-value blindness and simple-name rigor: four probed scanner seams

Issue #250, carved from #246 at the owner's suggestion. Feature base: the
PR #248 branch tip `4315b6c6` (branch `issue-238-seed-dispositions`, NOT
merged) — the tree PLAN-248-review §1's HEAD probes describe. Branch:
`issue-250-seam-blindness`. Baseline comparison rule: `origin/main`
explicitly, never the local stale `main` pointer.

CONFIDENCE: 0.91 (preflight verified every site in code; probes receipted
in PLAN-248-review §1 lift directly; residual risk = interaction of the
shared-helper masking with javac-parity lanes the RED/GREEN receipts will
surface, and the E-add-3 deferral call for the owner to confirm).

## 0. Preflight facts (each verified in the tree, 2026-12-12)

- `hasInjectionAnnotation` (SourceMetadataScannerTextLayer13.java:153-157)
  delegates to `hasAnnotation` → `annotationOccurrences`
  (TextLayer09:21-46), which strips comments and masks STRING literals but
  NEVER masks ANNOTATION ARGUMENT interiors — `@Carrier(@Inject)` in an
  argument VALUE matches the `@Inject\b` name regex. Call sites: FIS:53
  (constructor explicit flag), FIS:56 (constructor per-site annotated),
  FIS:258 (field), FIS:293 (method). All four share the same blindness
  class; the issue names field/method, the constructor arms are the same
  weakness class (AGENTS fix-the-class mandate).
- The blocks passed to those checks flow RAW to value consumers:
  field group(1) → `JavacFrameworkQualifierFamilies.injectionQualifiers`
  (FIS:264-269), method annotationBlock → injectionQualifiers (FIS:309-316)
  + `injectionParameters` (FIS:302), constructor annotations → qualifiers
  (FIS:81-90). Any masking must be introduced ONLY inside the marker
  check, never on the blocks those consumers receive (issue constraint).
- The FACT path (BoundedFrameworkModel.injectionFacts, :103-157) mints
  directly from `scanner.injectionPoints` filtered by
  `memberGatewayAllows` (the BEAN gate). There is NO separate fact-side
  injection-annotation re-scan (verified by grep: the four FIS call sites
  are the only `hasInjectionAnnotation` consumers in main). The single
  marker check is therefore load-bearing for BOTH paths; the RED cells
  assert end-to-end FACT absence (the `Outer3$Nested#bogus` shape), not
  just observation absence.
- `cdiBean` (TextLayer13:146-150) is raw `hasAnnotation` over
  CDI_SCOPES/Stereotype/Named. Its ONLY callers are
  `cdiBeanDeclared`'s two arms (FES:592 file-level block, FES:596 nested
  block); `cdiBeanDeclared` in turn is called only by
  `isQuarkusBeanCandidateDeclared` (FES:577) and
  `InheritedObserverScanning:167`, with the #172 base arm deliberately
  shape/veto-blind (FES javadoc 557-570). A mask applied INSIDE `cdiBean`
  is one shared policy every call site inherits uniformly — no semantic
  forking between call sites (issue constraint), and shape/veto-blindness
  is untouched (masking is orthogonal to shape/veto policy).
- `maskAnnotationArguments` (TextLayer07:129-160) is 1:1
  length-preserving, blanks only paren interiors (annotation NAMES
  survive), and carries the internal stripComments + maskStringLiterals
  chain — safe to apply inside the two boolean helpers. KNOWN LEAK
  (pre-existing, false-positive i.e. decline-safe direction, pinned as
  a boundary in §2/§4 cells): the masker SKIPS malformed annotations
  (`closing < 0 → continue`, TextLayer07:147-149), so an unclosed
  `@Carrier(@Inject` stays unmasked and still matches the marker check.
- NO existing test fixture spells `(@Inject)` or `(@ApplicationScoped)`
  as an annotation VALUE (grep over src/test: zero hits) — no green cell
  pins the value-blind behavior; GREEN cannot break existing assertions.
- `anonymousConstructorOpening` (TextLayer13:125-143):
  `qualifiedIdentifierEnd` (TextLayer08:20-46) returns AT the `<` after
  `Outer` in `new Outer<String>.Inner<Integer>(){...}` (its dot-loop only
  continues on `.`), `skipConstructorTypeArguments` (TextLayer07:170-176)
  consumes `<String>`, and the final `(`-check fails at the `.` → -1, so
  extractAnonymousTypes (TextLayer15:139-163) records NO range.
  Probed controls (PLAN-248-review §1 T6): `Outer()`, `Outer<String>()`,
  `Outer.Inner()` all record 1 range today and must keep doing so.
  Consumers of the range list: `anonymousTypeContaining` (unknown-owner
  attribution), `isLocalType` (TextLayer13:114), the #159 enum-constant
  bodies, and memberGatewayAllows' anonymousPosition decline (FIS:201).

## 1. Scope decision — E-add-3 DEFERRED behind #246-B (owner-blessed)

E-add-3 (canonical `jakarta.ws.rs.Path`-only resolution for the nested
@Path arm FIS:237-248 and the file-level @Path disjunct FIS:141-146)
builds directly on `canonicalAnnotationOccurrences`
(TextLayer12:49-60) — the exact seam PR #247 item B (still OPEN, merged
into neither main nor #248) reworks: restoring the 5-arg
owner/member-shadow guard (`memberTypeShadowsImportFor`, JLS 6.4.1,
the K133 single-type-import false-DEFINITE window). Evidence for the
deferral call:

- The canonical-Path policy's hard case is PRECISELY the namesake
  shadow a user member `@interface Path` casts over the simple-name
  sites — the K133/K142 family #246-B's guard resolves. Landing E-add-3
  on the un-guarded 4-arg helper would mint two new consumers whose
  namesake-shadow semantics #246-B immediately redefines, forcing the
  twins' rigor to be re-derived under the new guard after the fact
  (rebase churn + policy divergence risk — the partial-fix class
  E-add-1/2 already record).
- The owner pre-blessed the sequencing: "E-add-3 should land after
  #246-B, not beside it" (session context; #246's scope-split comment
  issuecomment-7652867061 records the carve-out).
- PR #247 is open and item B is in flight; #250 landing beside it would
  put two PRs in review claiming the same seam's semantics.

ACTION: implement items 1, 2, 4 only. Reply on #250's task list item 3
with the deferral note + #246-B link; the twins' K127h/K121/K81
Interim rigor-parity cells stay green UNCHANGED (their fixtures do not
spell the user-@Path namesake — verified class below in §4 controls).
NOT a silent skip: PLAN-250 §1 (this section) IS the documentation, and
the PR description carries it.

## 2. Item 1 (E-add-1) — injection-marker value blindness, ONE policy

GREEN change: inside `hasInjectionAnnotation(String block)`
(TextLayer13:153-157), run the check over
`maskAnnotationArguments(block)`:

```java
static boolean hasInjectionAnnotation(String block) {
  String direct = maskAnnotationArguments(block);
  return hasAnnotation(direct, "Inject")
      || hasAnnotation(direct, "Autowired")
      || hasAnnotation(direct, "Resource");
}
```

- ONE shared policy inside the boolean helper — the four FIS call sites
  (field, method, constructor-explicit, constructor-annotated) inherit
  identically; no per-arm forking, no call-site duplication.
- The RAW blocks keep flowing to injectionQualifiers and
  injectionParameters (no call-site changes there) — the issue's
  ORIGINAL-block-preservation constraint holds by construction.
- Fact path inherits (no separate re-scan exists; §0).

RED cells (new, GREEN-ready shape lifted from PLAN-248-review §1 T3 +
relaxation-window generalization — both populations covered: one cell in
a plain gate-passing bean (merge-base population), one in the
#248-relaxed nested-owner window):

- R1a field: `@interface Carrier { Inject value(); }` +
  `@ApplicationScoped class Bean { @Carrier(@Inject) String bogus; }` →
  NO quarkus injection fact for `Bean#bogus` (RED: mints today).
- R1b method: same carrier value on a setter-shaped method → NO fact
  (RED: mints today).
- R1c constructor (weakness-class sibling, audited per AGENTS):
  constructors mint ONLY when `!parameters.isEmpty()` (FIS:76) and are
  EXEMPT from the member gateway (BoundedFrameworkModel:137) — so every
  R1c fixture's constructor takes ≥1 PARAMETER, or the cell is
  green-on-arrival (round-2 finding 1). Quarkus: the sole constructor
  (with a parameter) carries `@Carrier(@Inject)` → NO fact (RED:
  selected today). Spring — CORRECTED BY THE RED-PROBE RUN (the original
  single-constructor decline-then-ADMIT narrative here was WRONG: the
  carrier-annotated constructor adMITS via the `annotated` disjunct
  BOTH pre- and post-GREEN, so nothing observable flips): the
  discriminating shape is a component with TWO constructors (both with
  parameters), ONE carrying only `@Carrier(@Autowired)` — today
  `annotated=true` selects it and the fact mints (RED); post-GREEN
  annotated=false AND explicit=false, the implicit arm needs size==1,
  so NEITHER selects and the fabricated fact disappears.
- R1d relaxation-window: the PLAN-248 `Outer3$Nested#bogus` shape
  (candidate nested in abstract outer) → NO fact (RED: mints on this
  tree, did not at merge-base).
- Controls (GREEN from the start, pin no-regression): direct `@Inject`
  field/method still fires; direct `@Inject` WITH arguments still fires
  (name token survives the mask — the inverse boundary); `@Named("x")
  @Inject` field still yields INDIRECT qualifier value "x" from the RAW
  block (pins the original-preservation constraint end-to-end).

## 3. Item 2 (E-add-2) — cdiBean value blindness, ONE policy

GREEN change: inside `cdiBean(String block)` (TextLayer13:146-150), same
shape as item 1:

```java
static boolean cdiBean(String block) {
  String direct = maskAnnotationArguments(block);
  return CDI_SCOPES.stream().anyMatch(name -> hasAnnotation(direct, name))
      || hasAnnotation(direct, "Stereotype")
      || hasAnnotation(direct, "Named");
}
```

- Both `cdiBeanDeclared` arms (FES:592/:596) and both ITS callers
  (`isQuarkusBeanCandidateDeclared`, `InheritedObserverScanning`) share
  the identical policy — no call-site forking (issue constraint).
- Shape/veto-blindness of the #172 base arm is untouched: the mask only
  distinguishes annotation-VALUE occurrences from DIRECT ones; the
  local-class filter (FES:595) and Arc shape policy are not on this
  path.

RED cells (lifted from PLAN-248-review §1 T4 + merge-base population):

- R2a: `@interface Carrier { ApplicationScoped value(); }` +
  `@Carrier(@ApplicationScoped) class Bean` top-level → NOT a candidate:
  an `@Inject` member of it declines at the file gate AND the member
  gateway (RED: admits today; merge-base population).
- R2b nested (round-3 NIT: re-use the EXACT T4 probe fixture — the
  nested type's ONLY bean-defining evidence is
  `@Carrier(@ApplicationScoped)`; an extra DIRECT scope on the nested
  would keep the fact minting after GREEN and pin nothing): the
  `Outer4$Nested#real` relaxation-window shape → the resolved-callee
  injection fact NO LONGER mints (RED: mints on this tree; traced
  round-3: FIS:223 → FES:572-578 → cdiBeanDeclared:594-597 → cdiBean,
  after GREEN falls through to the @Path arm FIS:237-248 → false →
  BFM:137-138 drops the fact).
- R2c inherited-observer arm (InheritedObserverScanning:167 consumer —
  inside `isAbstractObservesBeanBase`, IOS:154-168): the fixture's base
  must satisfy EVERY conjunct the gate requires before consulting
  `cdiBeanDeclared`, or the cell pins nothing: kind `class` (IOS:159),
  NOT vetoed (IOS:162-163 returns true for a vetoed base BEFORE the
  `cdiBeanDeclared` call), `abstract` (IOS:165 `hasModifier(block,
  "abstract")`), an `@Observes` method on the base, and the base's ONLY
  bean-defining evidence being `@Carrier(@ApplicationScoped)` → no
  observer fact (RED: fires today).
- Controls: direct `@ApplicationScoped`, direct `@Named("custom")`
  (name survives mask), direct `@Stereotype` all still admit; an
  `@ApplicationScoped` spelled inside a STRING literal keeps declining
  (maskStringLiterals already in the internal chain — boundary pin);
  an UNCLOSED `@Carrier(@ApplicationScoped` argument still admits
  (the masker skips malformed annotations, TextLayer07:147-149 —
  §0's recorded leak, deliberately pinned so the fix's fail direction
  stays visible).

## 4. Item 4 (A-add) — qualified anonymous allocations

GREEN change: rewrite the tail of `anonymousConstructorOpening`
(TextLayer13:125-143) to iterate segments:

```java
static int anonymousConstructorOpening(String source, int start) {
  int position = skipExplicitTypeArguments(source, skipWhitespace(source, start));
  if (position < 0) return -1;
  position = skipTypeUseAnnotations(source, position);
  if (position < 0) return -1;
  position = qualifiedIdentifierEnd(source, position);
  while (position >= 0) {
    // Round-1 review finding 1: the OLD code skipped whitespace here
    // (TextLayer13:138) — `new Outer ()` is legal and must keep
    // working. skipWhitespace at the TOP of every iteration covers
    // whitespace before '(', '<', and '.' alike.
    position = skipWhitespace(source, position);
    if (position >= source.length()) return -1;
    char c = source.charAt(position);
    if (c == '<') {
      position = skipConstructorTypeArguments(source, position);
      if (position < 0 || position >= source.length()) return -1;
      c = source.charAt(position);
    }
    if (c == '(') return position;
    if (c != '.') return -1;
    position = segmentAfterDot(source, position + 1);
    if (position < 0) return -1;
    while (position < source.length()
        && Character.isJavaIdentifierPart(source.charAt(position))) {
      position++;
    }
  }
  return -1;
}
```

(skipConstructorTypeArguments internally skips whitespace after `>`;
  `qualifiedIdentifierEnd`/`segmentAfterDot` handle whitespace around
  dots; whitespace before '('/'<'/'.' is now handled at the loop head.)

- Controls that already work and MUST keep working (probed receipt):
  `Outer()`, `Outer<String>()`, `Outer.Inner()` — 1 range each.
- Newly working: `Outer<String>.Inner<Integer>(){}`, `Outer<String>.Inner()`,
  `Outer.Inner<Integer>(){}` (the last already worked via the
  qualifiedIdentifierEnd dot-loop — pin it so the rewrite cannot lose
  it), `new java.lang.@Mark Outer()` K129 pin (segmentAfterDot handles
  type-use annotations after dots).
- Boundary discipline (AGENTS): scratch-probe BEFORE GREEN — empty
  trailing segment (`Outer<String>.` at EOF), single-char segments,
  `<`-overlapping eof, unclosed generic (fail-safe -1, no range),
  `new Outer<>(` (diamond: `<>` consumed as constructor type args —
  javac-legal for anonymous classes since 9), whitespace between
  segments AND whitespace BEFORE `(`/`<` (`new Outer () {...}`,
  `new Outer <String>(){...}`, `new Outer<String>.Inner (){...}` —
  round-1 finding 1's regression shapes; the first is legal Java and
  works today via the old TextLayer13:138 skipWhitespace, so it is a
  CONTROL), and the exact-boundary tail lengths. Fail direction:
  undetected range preserves today's emission (decline-safe).
- Cells assert the world AS IT IS (the #246-A note): the new range
  feeds the anonymousPosition decline and unknown-owner attribution —
  RED asserts the range list gains the qualified shape (0 → 1 via the
  extract), GREEN keeps the controls; a fact-level cell asserts the
  qualified anonymous allocation's BODY positions take anonymous
  treatment (decline), matching how plain anonymous bodies behave
  today. #246's own rebase owns the arm-guard deletions.

## 5. TDD / commits / gates

- RED_250_02 (items 1+2 RED cells; GREEN_250_02 = the two helper
  maskings, one mutation class, one receipt) and RED_250_04 /
  GREEN_250_04 for item 4 SEPARATELY (round-2 finding 5: item 4 is an
  unrelated seam — parsing, not annotation masking; the live convention
  is per-item RED/GREEN, cf. RED_246_A/B/C/F) → probe receipts in
  commit messages; REFACTOR_250 only if a Green diff wants
  restructuring (behavior identical). EVIDENCE_250: adapter-test (all
  three executions, zero failures), java-lint (pinned Temurin 17),
  adapter-coverage (85% floor, mixed-JVM union); mutation receipts
  red/green by run, disclosed per the mv10 corrected-run precedent.
- Both populations re-verified: merge-base population cells (R1a/R1c/
  R2a) and relaxation-window cells (R1d/R2b) in the same suite.
- Heavy-slot protocol for every lane run (OpenChamber helper wait →
  claim ticket, foreground for the whole run).
- Zero edits to existing tests. PLAN-250/RESOLUTION-250 under docs/;
  PLAN-238-seed/RESOLUTION-238-seed untouched.

## 6. Review protocol

Adversarial CodeRabbit-style plan-review subagent (Engram-grounded,
fact-checking every §0-§5 claim against the tree) → fold → loop fresh
reviewers until no addressable finding and confidence >90% or escalate
to owner. After implementation: same-style full-tree DIFF review (the
fixed bug's CLASS re-hunted across every sibling site, every prose
claim checked against code, fixtures probed for pins-nothing defects),
looped the same way. Then: PR base `issue-238-seed-dispositions` (our
feature base; retarget main after #248 merges — stated in the PR
description), push, `@coderabbitai full review`, disposition with the
boundary sentence + issue link for pre-existing seams BEYOND the four
items. NOT merging without the owner's word. Round-1 review NIT 5: the
PR description carries the E-add-3 sequencing evidence verbatim
(#246's scope-split comment issuecomment-7652867061 + PR #247 item B's
open state) so the deferral claim is auditable outside this tree.
Round-2 finding 6, stacked-base guards: open the PR as a DRAFT
while #248 is unmerged (a main-based PR is worse: it would show #248's
stacked commits plus non-compiling intermediate states); when #248
merges with branch deletion GitHub auto-retargets to main and the diff
would then contain ALL of #248's foreign commits — so before invoking
CodeRabbit: rebase onto main, retarget, and push, and only then post
`@coderabbitai full review`.

## 7. Residual ledger — the raw-marker-predicate class (round-1 review
finding 3; AGENTS weak-code audit of EVERY manifestation)

The fixed weakness class is "boolean marker predicates over RAW
`hasAnnotation`/`annotationOccurrences` that match annotation-VALUE
occurrences." Every sibling site in main /src, enumerated:

| Site | Status |
|---|---|
| `hasInjectionAnnotation` (TextLayer13:153) | FIXED here (item 1) |
| `cdiBean` (TextLayer13:146) | FIXED here (item 2) |
| FIS @Path arms (FIS:141-146, 237-248) | value-masked already (K127h/K127); the canonical-rigor half is E-add-3 (§1 deferral) |
| `FrameworkRouteScanning:75,344` (`Path`) | residual — receipted, boundary sentence + issue link, NOT fixed in-PR |
| `FrameworkBeanScanning:91,186,302-303,409-410` (`Alternative`/`Primary`) | residual — same |
| `SourceMetadataScannerFrameworkLayer00:195` (raw CDI scope scan) | residual — same |
| `cdiProducerAnnotation` (TextLayer12:77-83, raw `Produces` marker half) | residual marker half — same; the occurrence SPELLING-reading half (qualified name + import guard — not annotation arguments; round-5 informational note folded) is load-bearing (exempt) |
| `TextLayer17:27` | residual — same |
| `JavacFrameworkQualifierFamilies:122-123,131-132` (raw `Named`/`Resource` ENRICHMENT GATES) | residual — raw marker predicates of the same class (round-2 finding 3); manifestation audited: a false-positive gate only re-enriches a bare `Named:`/adds `ResourceDefault:` for entries the already-exempt annotationQualifiers VALUE path produced — a residual, not a new fabrication channel |
| `TextLayer16:110` `routeAnnotations` Quarkus arms | residual (round-3 finding 1) — a `@Carrier(@GET)` VALUE fabricates ROUTE evidence — **false-DEFINITE direction** (verified round-4: consumed FRS:180, verb defaults at FRS:255-256, class @Path gate masked-input) |
| `JavacFrameworkConditionValues.conditionName` :94 (raw `Conditional/ConditionalOn*`, via FBS:154-156) | residual (round-3 finding 1, precision round-4) — **false-DEFINITE direction**, but the fabrication route is the DECLINE→textual reguess (JFCV:119-120 declines a VALUE-only spelling that no mirror matches, then FBS:161→FBS:178 `conditionAnnotations(block)` fabricates the evidence string) — a future fix must target BOTH sites (:94 present-check AND the FBS:178 raw collector); masking :94 alone closes nothing |

Outside the "boolean marker predicate" class by definition (stated so
the enumeration claim's boundary is explicit, round-3/4): the raw
occurrence-EVIDENCE collectors (`addSymbols` TextLayer11:102-108,
`conditionAnnotations` TextLayer11:121-131 / TextLayer16 — the FBS:178
condition reguess named in the conditionName row, `annotationSources`
TextLayer12:35-43 → TL17 `sourceAnnotations` candidate/proxy
registration evidence — a `@Carrier(@ApplicationScoped)` VALUE renders
as `@ApplicationScoped` registration evidence, same blindness,
collector manifestation), the raw-argument VALUE consumers
(`annotationArguments` TextLayer12:94-96, `values` TextLayer17:88-96,
`profileValues` TextLayer18:122-124, `hasTextualArguments`
JFQF:159-164), the CANONICAL resolver family (TextLayer12:49-60 +
`canonicalSpringAnnotation` arms — #246-B territory per the scope
sentence), the MASKED-INPUT callers (FIS:141-146, FIS:237-248 — the
full stripComments→maskStringLiterals→maskAnnotationArguments chain
verified in-code, round-4), and the DEAD code: `MethodInfo.hasAnnotation`
(SourceMetadataScannerState:517-518) and
`TextLayer19.injectionQualifiers` (:143, whose :149/:156 gates round-4
finding 1 proved DEAD — zero callers in src/main; FIS's
injectionQualifiers calls go to JavacFrameworkQualifierFamilies. The
round-1/2 table rows calling these "EXEMPT deliberate VALUE consumers"
were a MISCLASSIFICATION — they are dead raw marker gates; if ever
revived they are residuals, not exemptions. Never deleted in-PR; the
§6 diff review confirms still-dead.)

SCOPE sentence (round-2 finding 4): this ledger enumerates the RAW
simple-name marker class only. The SAME value-blindness manifestation
exists behind the CANONICAL resolver — `canonicalAnnotationOccurrences`
(TextLayer12:49-60) is built on unmasked `annotationOccurrences` +
import filtering, so `@Wrap(@Component)` class VALUEs "resolve
canonically" too (`springComponentAnnotations` TextLayer15:277-287,
`springController` FrameworkRouteScanning:76-77, the Spring `Primary`
arms FrameworkBeanScanning:187/412-413, `ArcVetoScanning:71` — whose
false-VETO direction is fact-LOSING, not decline-safe). The canonical
seam's resolution policy is exactly #246-B's rework territory (E-add-3
deferral, §1) — recorded here so the class claim's boundary is
explicit, NOT fixed or audited cell-by-cell in this PR.

Receipt vehicle: RESOLUTION-250's residual section + the PR
description's boundary sentences, linking #246's E-family "audit
rather than sweep" note as the adoption path.

## 8. Disposition log (filled per round)

- **Round 1** (fresh subagent, full-tree fact-check of §0-§5): NEEDS-WORK
  at 0.78 — 5 findings, all folded: (1) MAJOR the §4 sketch's dropped
  skipWhitespace regressed `new Outer ()`-class shapes and its note
  falsely claimed parity — loop-head skipWhitespace added, regression
  shapes listed as controls; (2) R2c conjuncts spelled out (class kind,
  non-vetoed, abstract) so the cell cannot be pins-nothing; (3) §7
  residual ledger added (every raw-marker sibling enumerated); (4) §0
  unclosed-paren mask-leak recorded + §3 boundary pin; (5) §6
  auditability rider (PR description carries the E-add-3 sequencing
  evidence). Confidence after fold: 0.93 — the reviewer verified the
  core design (mask inside the two boolean helpers; one shared policy;
  original-block preservation; deferral rebase-churn argument) clean
  against code, and every defect was plan-local.
- **RED-probe fold (implementation round, disclosed per the mv10
  corrected-run precedent and recorded in the RED_250_02 commit)**:
  three cell defects caught by the RED runs themselves, all corrected:
  (a) K250d's single-constructor Spring form was GREEN-ON-ARRIVAL (the
  carrier-annotated constructor admits via the `annotated` disjunct
  BOTH pre- and post-GREEN) — reshaped to the TWO-constructor
  discriminating shape (+§2 R1c narrative corrected in place above);
  (b) K250i's carrier first sat on the METHOD, but cdiBeanDeclared
  reads the CLASS-level annotation block (FES:592) — moved to the
  class; now RED; (c) K250f asserted evidence `symbols` for the
  qualifier; the VALUE renders in the attributes (§2's
  qualifiers=Named:custom observable), assertion corrected. Also
  implementation-time (AGENTS PMD rule): the java-lint cognitive-
  complexity threshold rejected the rewritten anonymousConstructorOpening
  — the segment walk extracted to a private helper, behavior
  identical, placement documented in the GREEN_250_04 message.
- **Round 2** (fresh subagent, full re-trace of the revised §4 sketch +
  RED-grounding + §7 table): NEEDS-WORK, narrowly — 7 findings, all
  plan-local, all folded: (1) MAJOR R1c constructors take ≥1 parameter
  (FIS:76 mint guard + BoundedFrameworkModel:137 gateway exemption;
  a parameterless fixture would be green-on-arrival — the K127b/K123
  pins-nothing class); (2) the R1c Spring half's post-GREEN
  decline→ADMIT flip (explicit=false → the `!explicit && size==1` arm
  admits) is now a named GREEN expectation, not an unpinned mint;
  (3) §7 gains the JavacFrameworkQualifierFamilies:122-123/131-132 raw
  enrichment-gate rows (manifestation audited: residual, not a new
  fabrication channel); (4) §7 gains the canonical-resolver scope
  sentence (#246-B territory, incl. ArcVetoScanning's fact-losing
  false-veto direction); (5) §5 splits RED_250_04/GREEN_250_04 from
  the items-1+2 pair (per-item convention); (6) §6 gains the
  stacked-base guards (draft until #248 merges; rebase + retarget +
  push before CodeRabbit so it never re-reviews foreign commits);
  (7) IOS:156 → IOS:159 citation fix. Confidence after fold: 0.94.
- **Round 3** (fresh subagent, closure check — verified all 12 prior
  folds landed, re-traced K119 (direct @Inject, no values — safe),
  swept the e2e fixture trees for value-spellings of the masked names
  (zero hits), traced R2b end-to-end (fact genuinely disappears)):
  NEEDS-WORK, one addressable MINOR + one informational NIT, both
  folded: §7 gained the `routeAnnotations` TextLayer16:110 and
  `conditionName` JavacFrameworkConditionValues:94 residual rows (both
  FALSE-DEFINITE direction, disclosed) and the out-of-class boundary
  sentence (evidence collectors; dead MethodInfo.hasAnnotation); R2b
  now mandates the exact T4 probe fixture. Reviewer confidence 0.92.
  Confidence after fold: 0.94.
- **Round 4** (fresh subagent, exhaustive §7 enumeration mandate — all
  43 grep hits classified (a)-(f)): class-(a) enumeration COMPLETE
  (no missing live boolean raw-marker site; no undisclosed
  false-DEFINITE channel) — 3 MINOR row-precision findings, all
  folded: (1) TextLayer19:149/:156 reclassified from "EXEMPT value
  consumer" to DEAD raw marker gates (zero callers — FIS's calls go
  to JavacFrameworkQualifierFamilies; row moved to the dead carve-out);
  (2) carve-out list completed (annotationSources collector; the raw
  argument value consumers annotationArguments/values/profileValues);
  (3) the conditionName row now names the BOTH-sites fabrication route
  (:94 AND the FBS:178 decline→textual reguess). Reviewer confidence
  0.86. Confidence after fold: 0.94 — the ledger is complete per the
  exhaustive classification; reviewer rounds 1-4 converge with no
  defect in the code-change design.

## 9. CodeRabbit round 1 on PR #252 — the E-add-1/2 completeness finding (plan addendum, 2026-12-12)

Thread discussion_r4901749612 (Minor, Functional Correctness, anchored
TextLayer13:206), fact-checked against the tree before acceptance:

- VERIFIED: `maskAnnotationArguments`'s name pattern
  `@[A-Za-z_][\w.]*` (TextLayer07:152-153 (pre-GREEN tree :138)) is ASCII-only and admits
  no `$`. JLS 3.8 identifiers are Unicode letters, digits, currency
  and connecting punctuation — `@\u03a9x250m(@ApplicationScoped)` is
  legal Java, the masker's regex does not match the name, the argument
  interior stays visible, and `cdiBean`/`hasInjectionAnnotation` see
  the nested scope/inject occurrence THROUGH the mask (the exact
  E-add-1/2 blindness, surviving the fix for exotic-but-legal
  carriers). SAME direction at merge-base and at the #248 tip
  (pre-existing pattern), but the FINDING's blast radius is OUR fix's
  completeness claim — the fix is in-diff for this PR.
- The javac mirror side ALREADY knows the shape: JavacAnnotationAccess:76
  carries a live `'@' not followed by [A-Za-z_]: Unicode or $ name`
  handling comment — the textual masker is the laggard.

### 9.1 The fix (GREEN, one shared policy again)

Widen the ONE name pattern inside the shared masker
(TextLayer07:152-153 (pre-GREEN tree :138)) to the JLS-faithful classes:

`@\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}.]*`

- `\p{javaJavaIdentifierStart}`/`\p{javaJavaIdentifierPart}` map
  exactly to `Character.isJavaIdentifierStart/Part` — Unicode letters,
  `$`, and every JLS 3.8 continuation char. STRICT SUPERSET of the old
  ASCII pattern (plan-review round 1 probes: a full code-point sweep
  found ZERO old-first chars outside isJavaIdentifierStart and ZERO
  old `\w` continuation chars outside isJavaIdentifierPart; an
  adversarial regex differential over `@Fo$o(x)`, `@A\u03a9(b)`,
  `@Foo@Bar(y)`, `@ Foo(z)` etc. found ZERO cases the old pattern
  matched and the new one does not — every delta is a masking GAIN).
  SAFETY CLAIM, stated precisely (round-1 finding 1): behavior is
  byte-identical EXCEPT `$`/Unicode in annotation-NAME position, which
  GAIN masking — `$` IS ASCII, so "ASCII byte-identical" would be
  false as first drafted. The AUDITED manifestation set (AGENTS
  weakness-disposition rule): the ONLY `$`/Unicode-named annotation
  WITH ARGUMENTS in the whole test suite is
  JavacFrameworkAnnotationMigrationTest:1021's `@Named$k("y")` (annotation line JFAMT:1021;
  `:1020` is the class line), and
  its pinned UNDISCOVERABLE outcome is caused by INJECT_FIELD's own
  ASCII arm (State:99) matching the RAW structuralSource (FIS:255) —
  a regex this fix does not touch — never by the masker; the ten-plus
  remaining `$`/Unicode spellings (`@Mar$k`, `@\u03a9mega`, `@\u00dcber`,
  `@Ma\u03a9ga`, `@\U00010400mega`, ...) are argument-less and the
  masker only acts when `(` follows the name — no-ops. The
  RED/GREEN full-suite run is the final receipt. 1:1
  length-preserving unchanged; the stripComments/maskStringLiterals
  internal chain unchanged; RAW blocks still never masked for value
  consumers (single-site change inside the masker both helpers share).
- Every mask consumer inherits (the 19 call sites enumerated by the
  reviewers; cites are token lines, round-2: TextLayer13:206/225/259,
  TL11:112, TL12:22/71, TL19:181, FIS:142/243/444, FES:290, FMS:182/361,
  ArcVeto:65, AutoAddScope:115, InheritedObserverScanning:199, FL00:45,
  TextExtracts:147, CompactSourceFileDetection:57) —
  direction: MORE occurrences masked = strictly decline-safe.

### 9.2 RED cells (K250m + unit additions)

- `FrameworkEntrypointFactsTest` K250m (e2e, K250g's shape with a
  Unicode carrier): `@interface \u03a9Carrier250m { ApplicationScoped
  value(); }` + `@\u03a9Carrier250m(@ApplicationScoped) class
  Bean250m { @Inject String real; }` -> today the file gate admits and
  the member's injection fact mints (RED asserting 0). ENCODING
  (round-1 finding 3, load-bearing): the fixture must carry the
  LITERAL U+03A9 character as UTF-8 bytes — a "hardened" raw
  `\u03a9` six-character escape TEXT produces a name starting with
  `\` that NEITHER pattern matches and the cell stays RED through
  GREEN. The route is encoding-safe end-to-end: `Files.writeString`
  (UTF-8) → the adapter's `Files.readString` (UTF-8 by spec)
  → the advisory javac pins `-encoding UTF-8`
  (AdvisoryJavacPartitioner:103, GroupCompiler:379, JavacSourceSymbolIndex:351);
  the null-charset path (E2eFixtureSupport.compileFixture) is NOT on
  this cell's route — FrameworkEntrypointFactsTest drives
  `new JavaAnalysisAdapter().analyze(...)` directly (:10555).
- `AnnotationMarkerPolicyTest` additions: cdiBean("@\u03a9x250m
  (@ApplicationScoped)") FALSE (RED: true today);
  cdiBean("@W$x250m(@Named)") FALSE (the `$` spelling);
  hasInjectionAnnotation("@\u03a9x250m(@Inject)") FALSE; a
  DIRECT Unicode-named non-marker stays FALSE both worlds
  (control); the unclosed-argument leak pin EXTENDED to a Unicode
  carrier (still admits post-fix — the masker's malformed-annotation
  skip is name-independent). WHITESPACE VARIANT (round-1 finding 5,
  intentional, not a typo): one cell spells `@\u03a9x250m
  (@ApplicationScoped)` with a newline between name and paren — the
  masker's post-match whitespace skip (TextLayer07:157-159 post-GREEN) handles it,
  and the cell pins that it does for the widened name class too.

### 9.3 The ASCII-annotation-name regex FAMILY (weakness-class audit, AGENTS rule)

The exhaustive grep of `A-Za-z_` patterns in src/main enumerates the
family (annotation-NAME-shaped regexes that would mis-handle a legal
Unicode/`$` annotation name). Disposition per site — the finding
requires ONLY the masker; the siblings are pre-existing seams with
their directions recorded, boundary-sentenced (never fixed in-PR):

| Site | Role | Disposition |
|---|---|---|
| TextLayer07:152-153 (pre-GREEN tree :138) (the shared masker) | marker-argument mask | FIXED here (\u00a79.1) |
| TextLayer09:26 (annotationOccurrences target prefix) | target-name scanner | EXEMPT-adjacent: the TARGET names are the fixed ASCII framework names; the optional qualified prefix only matches ASCII-qualified spellings — a Unicode-package-qualified spelling of an ASCII target is astral-edge; residual, receipted |
| TextLayer12:23 (`returnType`'s mask-and-strip, TextLayer12:21-25), TextLayer02:80, TextLayer19:182, TextLayer18:134, TL11:31, TL15:23 (METHOD regex), State:23 (METHOD regex) | extraction/strip/name-capture regexes | pre-existing extraction-accuracy seams, various directions (miss/misparse a Unicode-annotated member) — residual family, receipted |
| State:99 (INJECT_FIELD's annotation arm) | field-site extraction | residual — the very ASCII arm that PINS JavacFrameworkAnnotationMigrationTest:1020's `@Named$k` UNDISCOVERABLE golden (it matches RAW structuralSource, FIS:255, never the masker) — fixing it would flip that golden cell; receipted (round-1 finding 2) |
| ReflectionLayer03:23 (SHARED_DECLARATION's annotation arm) and :28 (BASIC_FOR_SHARED_DECLARATION's second arm) and RL02:21 | reflection declaration extraction | residual family, receipted (round-1 finding 2) |
| JavacFrameworkQualifierFamilies:34 (TEXTUAL_ANNOTATION_NAME), JavacTypeParameterClause:103 | name-capture | residual family, receipted |
| FrameworkInjectionScanning:440 (constructorInfos regex) | constructor-site extraction | residual — a `@\u03a9(...)`-annotated constructor site may be captured with the annotation adrift; extraction accuracy, not marker blindness; receipted |
| JavacAnnotationAccess:76 | javac mirror side | ALREADY Unicode/`$`-aware (the comment); population parity reference |

BOUNDARY-CLASS DISPOSITION (round-1 finding 4): the widened
continuation class also admits `isIdentifierIgnorable` characters
(U+0000, U+200B — probed: the name extends and the arguments mask) —
unreachable in compilable source outside already-stripped comments and
already-masked literals; direction more-masking (decline-safe).

The `A-Za-z_$` simple-identifier patterns (State:27+, ReflectionLayer
family, FrameworkLayer00:36 etc.) already include `$` and handle
Unicode IDENTIFIERS only via ASCII-first-char gap — those are
reflection/classname regexes, NOT annotation masks: out of the
fixed-class, receipted once here.

### 9.4 Review protocol (round instructions)

CITE-SHIFT NOTE (impl-review round 1, finding 2): the GREEN_250_03
comment insert shifted the masker's tokens — the name pattern now at
TextLayer07:152-153 (pre-GREEN tree :138, where section 9 drafted it)
and the whitespace skip at :157-159 (pre-GREEN :141-143); the cites
below carry post-GREEN numbers with pre-GREEN provenance.
Adversarial plan-review subagent on THIS section (fact-check the
triage table, the superset-safety claim, the RED cells' RED-ness,
JLS citations via the Character-class mapping), loop to zero
addressable findings and confidence >90% or escalate. Implement
RED_250_03 -> GREEN_250_03 -> full gates (adapter-test, java-lint,
adapter-coverage at evidence time). Then a fresh adversarial
implementation-review of the delta (plus alignment against this plan),
loop the same way. Commit, push, reply inline on
discussion_r4901749612 with the fix receipt, resolve.

## 10. CodeRabbit round 2 on PR #252 — whitespace in qualified annotation names (plan addendum 2, 2026-12-13)

Thread (Minor, Functional Correctness, anchored TextLayer07:153 — the
widened name pattern), triaged with facts before acceptance:

- INDEPENDENTLY VERIFIED (own probe, pinned Temurin 17.0.21.1, not the
  reviewer's): all four claimed spellings COMPILE —
  `@ demo . Carrier(@Scope)`, `@demo . Carrier(@Scope)`,
  `@ demo.Carrier(@Scope)`, and the tight `@demo.Carrier(@Scope)`.
  JLS 3.5 makes `@` a token (whitespace after it legal) and JLS 3.8/6.5
  qualified names may carry whitespace around their dots. The route
  holds: `SourceFile.classAnnotationBlock()` (State:487-489) preserves
  the raw spelling and the file-level `cdiBeanDeclared` arm (FES:591-592)
  hands it to cdiBean.
- MECHANISM: the current pattern
  `@\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}.]*` matches
  only up to the FIRST whitespace (`@demo` in the probe shapes); the
  post-match paren scan then sees `.`/`Carrier`, not `(`, so the mask
  loop CONTINUES and the argument interior survives — the same
  E-add-1/2 value-blindness for whitespace-qualified carrier spellings.
  In-diff for this PR (the fix's completeness class).

### 10.1 The fix (GREEN, one shared site again)

Widen the ONE pattern in the shared masker (TextLayer07:152-153) to

`@\s*\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}]*(?:\s*\.\s*[\p{javaJavaIdentifierPart}.]*){0,64}`

- `@\s*` covers whitespace after the `@`; the BOUNDED group
  `...{0,64}` covers whitespace around qualified-name dots. BOUND
  RATIONALE (plan-review round 1, finding 1 — PROBED): the unbounded
  group's recursive `Loop.match` costs ~6 stack frames per iteration —
  a hostile `@a` + 8,000 `" ."` segments (16 KB) throws
  StackOverflowError in java.util.regex and CRASHES the whole adapter
  run through any of the masker's call sites (the textual scanner
  reads files that fail advisory javac, so hostile input is REACHABLE
  — an AGENTS incomplete-scan-visibility regression). The current
  single-star pattern is SOE-immune at every size; the fix must not
  regress that. The bound is behavior-neutral on every realistic input
  (probed byte-identical spans), far beyond any legal JLS name; a shape
  exceeding 64 WHITESPACE-JOINS stops mid-name (impl-review round
  1's NIT: the bound counts ws-joins, not segments — tight dots
  collapse into one iteration), the paren scan sees `.` not `(` →
  no mask → fail-DECLINE, boundary pinned. STRICT SUPERSET of the
  current pattern (round-1 reviewer's 38-cell differential + paren-scan
  simulation: anyViolation=false — the feared `@a. (x)` edge masks under
  BOTH patterns; every divergence is whitespace-in-join positions,
  pure masking GAINS).
- Whitespace INSIDE a simple name is deliberately NOT covered
  (round-1 finding 3's corrected rationale: the pattern requires a DOT
  at every join — `\s*\.\s*` — so extending a name across whitespace
  without a dot is not even expressible; `@Fo o` is two tokens in JLS
  3.5 and javac indeed attaches `@Fo` to the following declaration,
  probed; the proposed pattern on `@Deprecated int o = foo();` ends at
  `Deprecated` and leaves `foo()` untouched, probed).
- `@\s*` swallows at most token separation: in compilable source a
  bare `@` followed by whitespace-then-identifier IS an
  annotation/annotation-use (any other bare `@` is uncompilable), and
  the masker's inputs are compilable-source-derived slices. The
  malformed-annotation skip (closing < 0 → continue) is untouched:
  the unclosed-argument leak pin extends to the whitespace spelling AND
  STAYS OPEN (pre-fix behavior, decline-safe direction).
- 1:1 length-preserving, internal stripComments/maskStringLiterals chain
  unchanged, RAW blocks still raw for the value consumers — all
  constraints of section 2/3 carry over.

### 10.2 RED cells (K250n + unit additions)

- `AnnotationMarkerPolicyTest` wsd cells: cdiBean("@ demo .
  Carrier(@ApplicationScoped)") FALSE (RED today: admits);
  cdiBean("@demo . Carrier(@Named)") FALSE (token-side-of-dot
  variant); hasInjectionAnnotation("@ demo . Carrier250n(@Inject)")
  FALSE; the unclosed leak pin, ws-qualified variant
  ("@ demo . Carrier(@ApplicationScoped" — the malformed-annotation skip
  STILL ADMITS both worlds); control: a ws-qualified name with NO
  arguments cannot fool the paren scan anyway (no-arg shapes are
  no-ops).
- BOUND-REGRESSION cells (plan-review round 2, finding 2 — the
  section 10.1 "boundary pinned" claim now has cells): (i) the exact
  edge — 64 ws-joins (65 segments) fully consume the name and MASK
  (cdiBean FALSE), 65 ws-joins stop mid-name, the paren scan sees the
  65th join's dot, NO mask, the VALUE stays visible (cdiBean TRUE —
  GREEN both worlds, the decline-direction boundary); (ii) an
  SOE-regression pin — a hostile ~9,000-ws-join shape (~16 KB)
  completes under the shipped helper with NO exception (and admits,
  the unmasked value visible — fail-open decline; if a future
  "simplification" removes {0,64} the helper StackOverflowErrors and
  the cell ERRORS — per the round-1/round-2 probes).
- `FrameworkEntrypointFactsTest` K250n (e2e): package demo's carrier
  spelled `@ demo . Carrier250n(@ApplicationScoped)` on a top-level
  class with a REAL @Inject member — 0 facts expected (RED today: the
  file gate admits and Bean250n#real's fact mints). The fixture
  compiles (probe receipt); the analyze route is the same UTF-8-safe
  path as K250m.

### 10.3 Family audit — whitespace-qualified-name joins

The same class (regexes joining qualified names/imports WITHOUT
whitespace tolerance) extends beyond the masker; all pre-existing,
decline-direction (they MISS evidence, never fabricate), receipted to
the residual ledger, never fixed in-PR: the occurrence scanner's
qualified-target prefix (TextLayer09:26), the IMPORT patterns
(TextLayer06:80/:91 tokens — `import demo . Carrier;` AND
  `import static java . util . Arrays . asList;` both COMPILE, probed
  by the round-1 reviewer; ws-qualified imports are invisible to
  canonical import resolution — the deepest of the family),
the constructor/method/declaration annotation arms (State:23, TL11:31,
TL15:23, FIS:440, ReflectionLayer02/03), the qualifier textual capture
(JFQF:34), profile/value name captures (TL18:134). The masker fix is
the only one required by the finding (it closes the FALSE-DEFINITE
direction).

### 10.4 Review protocol

Same loop as section 9: adversarial plan review of THIS section (fact
checks: the strict-superset sketch, the `@Fo o` non-coverage argument,
the family dispositions, RED-ness vs the shipped tree), fold to
zero findings and confidence >90% or escalate; implement RED_250_05 ->
  GREEN_250_05 -> full gates (round-1 finding 2: the _04 labels are
  TAKEN by item 4/A-add — per-item labeling is the convention); fresh adversarial implementation review of
the delta (alignment + probes), loop to IMPL-SOUND >90%; commit, push,
reply inline on the thread with the receipt, resolve.
