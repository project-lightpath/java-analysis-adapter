# PLAN-444 — the escape-decline residual arms (issue #444)

Branch `escape-residuals-444`, cut from origin/main @ `a2786c07` (PR
#437's squash head). Spec of record for issue #444's six rows, ratified
on the issue. This slice implements ROW 1 ONLY; rows 2 and 6 are
owner-gated designs (§6) escalated on the issue, never implemented past
owner authorization (the task directive's row triage); row 5 is
retracted by the owner's amendment (§6.3).

## 1. Row triage (the issue's decline-first ladder)

| Row | Finding | Disposition |
|-----|---------|-------------|
| 1 | parameter-path qualifier drop | IMPLEMENT (§2–§4) |
| 2 | beanKind precedence imprecision | owner-gated design (§6.1) |
| 3 | @Primary marker loss | COVERED — fixed on main (§5) |
| 4 | sourceAnnotations miss | COVERED — receipted miss-direction (§5) |
| 5 | value-less ignorable over-decline | RETRACTED by the owner's amendment (§6.3) |
| 6 | route-scan escape diagnostic | owner-gated design (§6.2) |

## 2. Row 1 — the signal-path design

### 2.1 The defect (probe receipts, scratch probes at a2786c07)

The Spring parameter consult `parameters(file, source)`
(SourceMetadataScannerTextLayer19:195-198) parses each raw argument
through `qualifierNames` (TextLayer18:131-146) into `annotationQualifiers`
(TextLayer16:272-326), whose guarded Spring-bean check (TextLayer16:290-294)
quietly empties a QUALIFIED CANONICAL spelling of a
`SPRING_BEAN_ANNOTATION_TYPES`-listed name when the canonical consult
escape-declines it. `@jakarta.inject.Named("special")` on a parameter of
a file bearing an escape outside import territory drops the
`Named:special` family with no signal.

Probe ground truth (scratch probes, FLAG=`flpath.java.symbolindex`):

- escape file, flag off: parameter families `[]`; the injection fact
  `spring:injection:demo.NamedConsumer#<init>(Greeter) ->
  demo.Greeter#<init>` mints at **POSSIBLE** with an empty qualifier
  request — the empty-relaxation class: the dropped qualifier silently
  binds a match the escape-free semantics rejects;
- escape-free twin, flag off: families `[Named:special]`; the fact is
  `Greeter#<unresolved-bean>` at UNRESOLVED (the qualified request
  matches no candidate);
- escape file, flag on: the index repairs `[Named:special]`; no
  residual.

The correlated lane already detects this decline
(FrameworkInjectionScanning.injectionParameters:385-409): each raw
parameter consults `JavacFrameworkQualifierFamilies.qualifiers`, whose
CR-R11 escape conjunct (JFQF:189-192, the
`escapeDeclinedQualifiedQualifierName` predicate at :216-240) declines
the dropped-name shape; declined indexes aggregate into
`qualifier_mirror_unattributed` evidence (member `owner#member(arity)[i]`)
that flows `ParametersOutcome` → `InjectionPoint.qualifierAbstention`
(both arms, member-level-first precedence) → the #197 slice-1
qualifier-abstention certainty cap
(BoundedFrameworkModel:444-448) → `javacQualifierAbstention` fact
attributes (:826). The TEXTUAL-FALLBACK exits (flag off; uncorrelated
member; `countsMatch=false`) return `ParametersOutcome.textual` BEFORE
that loop — the decline never runs there. That is the residual's entire
habitat.

Sibling sweep (the guarded parameter consult's other consumers):
QuartzJobRegistrationScanning:144, SpiSuperTypeScanning:192, and
InheritedObserverScanning:657 read `parameter.type()` only — no
qualifier consumption; not affected. The member-block consults already
carry the GREEN_05 decline; field sites have no parameters.

### 2.2 The fix (REUSE — the correlated lane's own machinery)

One production seam: `FrameworkInjectionScanning.injectionParameters`
(:368-428 at HEAD). On the uncorrelated-but-aligned exits, synthesize EMPTY
per-parameter mirror lists and fall through into the existing
correlated loop, unchanged. The consult itself is unchanged; the
fallback lane is ROUTED THROUGH it (the arm-parity drift rule — the
fallback lane's families were the laxer walk's):

- `textual.isEmpty()` keeps `ParametersOutcome.textual` (no parameters
  exist; nothing to detect).
- `perParameter.isEmpty() && raws.size() == textual.size()` (flag off;
  flag on with an UNCORRELATABLE member — two probed triggers: the
  AMBIGUOUS member lookup (`matches.size() > 1` → empty,
  JavacFrameworkMemberLookup:96-100; a same-arity constructor overload
  pair) and the PARSEDCOUNT DIVERGENCE (JavacFrameworkAnnotations:133 —
  javac and the textual splitter disagree, e.g. a comma inside a
  comment; probed: the split is comment-blind, JavaSourceText:9-27).
  NOTE: comment-corrupted arity (−1) does NOT uncorrelate a unique
  member — the lookup bypasses the arity filter for −1
  (JavacFrameworkMemberLookup:88-89), probed: the mirror repairs;
  `countsMatch=false`): `perParameter := nCopies(textual.size(),
  List.of())` — the SAME per-parameter JFQF consult the correlated lane
  runs, with no mirrors; declines aggregate through the existing
  `declinedIndexes` block; families come from the consult exactly as
  the correlated lane's do. `allowIndex=false` now skips the
  `javac.parameterAnnotations` call (the ternary) instead of exiting —
  the phantom-constructor arm (K119 registry-only) gets the same
  detection; decline-direction, harmless there.
- `raws.size() != textual.size()` (misaligned malformed-parameter text,
  the `(*)` arity family): keeps `ParametersOutcome.textual` — RECEIPTED
  RESIDUAL R1 (§8): the aggregation identity requires index alignment.
  [SUPERSEDED by §9.6/§9.7/§9.8 — see §9.9: the implemented design
  voices the site-level decline; R1's remainder is R9.]
- Quarkus (`guarded=false`): the consult's unguarded arm keeps the
  receipted null-file mint on the parameter lane — pinned by C9 (the
  existing `quarkusArmKeepsTheQualifiedNamedMintOnEscapeFiles`, JQDAT:596,
  asserts the BEAN pipeline, not this seam). The conjunct cannot arm
  (JFQF:189 requires `guarded`); the malformed-capture and
  `qualifiedCaptureContinues` whole-site declines DO apply — the
  uniform JFQF contract, receipted with C9's lane axis (§4).

No consult semantics change (§2.2's headline): the consult the
correlated lane runs is reused verbatim; what changes is the fallback
lane's ANSWER SOURCE — it was the laxer textual walk's, now the JFQF
consult's. Designed consequences, probed and pinned (§3, §4):

- the escape-declined qualified canonical qualifier declines the WHOLE
  parameter (fail-closed, one verdict per raw, the JFQF block contract):
  a surviving simple family beside the dropped qualified one no longer
  masks the drop;
- malformed/truncated captures the textual walk SKIPPED now decline the
  parameter (the JFQF whole-site contract, uniform across lanes). The
  truncated ($-continuation) class is PROBED and pinned by C11: today
  the textual walk mints the WRONG family `Named:` from
  `@jakarta.inject.Named$Other` — the fix removes a fabricated family,
  decline-direction. The malformed-null class (JFQF:76-80) and the
  Quarkus lane's exposure are receipted (R5, §8); the full suite is the
  regression probe for expectation flips;
- the JFQF escape conjunct's BLANKET detector (`unicodeEscapePresent`)
  over-declines import-position escapes for qualified canonical
  spellings — the receipted threading-family residual (JFQF:202-205),
  inherited unchanged (R2, §8).

Cost: one JFQF consult per parameter on uncorrelated sites — the
flag-on lane already pays it. The escape predicate the consult rides
(`unicodeEscapePresent(null, file)`, the null-scanner path) computes
UNCACHED (MintArbitrationImportGuards:87-89 — the retention trade at
:68-81): one linear whole-file scan per qualified canonical
occurrence; no regex, no backtracking, so no timing-degradation class
exists (probed per the fresh-eyes round).

### 2.3 Option ladder (why this shape)

DECLINE (silent) cannot serve: AGENTS — incomplete scans must be
visible; the decline IS the answer and must reach the fact. REUSE
serves: the consult, the aggregation, the cap, and the attribute channel
all exist; the fix only routes the fallback lane through them. No
`Parameter`/`InjectionPoint` signature changes; no new evidence family —
`qualifier_mirror_unattributed` is the qualifier-occurrence correlation's
own code, the same lookup kind this decline is (the family-separation
discipline, JavacAbstentionEvidence's contract javadoc :24-46 and the
qualifier family's :152-158, keeps it out of every other family).

## 3. Acceptance cells

Home: `JavacQualifierDeclineAuthorityTest` (the issue-named pin's home;
@Isolated @SAME_THREAD; the qualifier-decline authority lane). No
existing cell is edited except C1 (the issue-named pin; plan-sanctioned).
[SUPERSEDED by §9.7.1 — see §9.9: the misaligned cell is also amended
in place under the retry.]

- **C1 RED — AMEND `parameterPathPinsTheSilentQualifiedDrop`**: keep the
  fail-closed family assertion and the twin control; ADD the signal:
  `point.qualifierAbstention()` present, code
  `qualifier_mirror_unattributed`, member
  `demo.NamedConsumer#NamedConsumer(1)[0]`. (Constructor arm, flag off
  — the `allowIndex=false` exit: no index → `memberCount` −1 →
  `countsMatch=false`.)
- **C2 RED — NEW `parameterPathDeclineCapsTheFallbackLaneFact`**
  (@Tag("sootup"); the correlated cell's `injectionFact` pattern): the
  escape file's injection fact certainty UNRESOLVED (today POSSIBLE —
  the empty-relaxation flip), `javacQualifierAbstention` +
  `javacQualifierAbstentionMember` attributes present; twin control:
  no `javacQualifierAbstention` attribute.
- **C3 RED — NEW mixed-supply, two parameters**: parameter 0 carries
  the qualified canonical escape-dropped `@jakarta.inject.Named` beside
  an admitting simple `@Qualifier("q")` (the WHOLE parameter declines —
  today `[Qualifier:q]` masks the drop); parameter 1 is clean
  (`@Qualifier("other")` simple, imported) and keeps its consult
  families. Asserts the aggregation identity `demo.X#X(2)[0]` and the
  neighbor's survival — the per-parameter isolation
  (FrameworkInjectionScanning:403-417 at HEAD) is pinned, not assumed.
- **C4 RED — NEW argument-less qualified canonical**: bare
  `@jakarta.inject.Named` (no argument) on the escape file declines —
  its ADMITTING answer is non-empty (`Named:` — the null-file consult's
  simple-key arm, TextLayer16:320-323), the class the JFQF conjunct
  requires; distinct from the javadoc's "value-less shapes keep the
  designed suppressions" (JFQF:185-186), which names the
  ADMITTING-EMPTY class spelled out at JFQF:210-214. Today: quiet
  empty, no evidence.
- **C11 RED — NEW truncated-capture lookalike (no escape needed)**:
  `@jakarta.inject.Named$Other` on a parameter, flag off — today the
  textual walk mints the WRONG family `Named:` (probed); after the fix
  the JFQF `qualifiedCaptureContinues` decline empties it with the
  abstention attached. Pins the malformed/truncated class's lane
  unification (the escape class's sibling consequence).
- **C5 KEEPER — NEW foreign-qualified control**: `@missing.Named("a")`
  keeps the lookalike suppression (the guard at TextLayer16:290-294
  empties it — families empty, NO abstention) — the decline is reserved
  for canonical spellings whose escape-free answer is non-empty.
- **C6 KEEPER — NEW flag-on control**: the escape fixture with FLAG=true
  keeps the mirror repair (`[Named:special]`, no abstention) — the
  synthesis never runs beside an authoritative mirror answer.
- **C7 KEEPER — NEW misalignment residual**: a raw that parses to zero
  parameters (a trailing `@Deprecated` raw) keeps the textual outcome
  (no abstention) — R1's boundary pin. [SUPERSEDED by §9.7.1 — see
  §9.9: the cell is amended to the VOICED expectations under the
  retry; R1's remainder is R9.]
- **C8 RED — NEW method arm**: `@Autowired` setter with the qualified
  canonical parameter on the escape file, flag off — the method arm
  hardcodes `allowIndex=true` (InjectionMemberScanning:279-280), so
  this exercises the `parameterAnnotations`-empty synthesis exit, and
  the member-first precedence against the method arm's UNGUARDED
  member consult (InjectionMemberScanning:290-299): assert the decline
  + identity `demo.X#setGreeter(1)[0]`.
- **C9 KEEPER — NEW Quarkus parameter lane**: `@ApplicationScoped` bean,
  `@Inject` constructor with the qualified canonical
  `@jakarta.inject.Named("special")` parameter on an escape file, flag
  off — the mint survives (`[Named:special]`, no abstention): the
  parameter-lane null-file mint this seam must keep (the existing
  `quarkusArmKeepsTheQualifiedNamedMintOnEscapeFiles` pins the BEAN
  pipeline, not this seam).
- **C10 RED — NEW flag-on uncorrelated (member-ambiguous)**: two
  same-arity constructors (one unannotated, one `@Autowired` carrying
  the qualified canonical parameter) on the escape file, flag ON — the
  ambiguous member lookup empties `parameterAnnotations`
  (JavacFrameworkMemberLookup:96-100) while `countsMatch` holds: the
  second habitat arm. The synthesis fires, the decline attaches
  (probed pre-fix: silent `[]` at the pre-fix exit; at HEAD the
  synthesis guard sits at FrameworkInjectionScanning:389-395). A
  comment-corrupted arity (−1) is NOT the trigger — the lookup
  bypasses the arity filter for −1 (:88-89) and the mirror repairs
  (probed).

KEEPERs verified passing pre-fix per the TDD rule; they ride GREEN
atomically.

## 4. Probes (empirical; scratch probes live outside the tree)

- P1 ground truth — run at plan time (§2.1's receipts); re-run at the
  RED commit to quote the pre-fix facts.
- P2 C1–C4, C8, C10, C11 RED observations at the RED commit (`surefire
  -Dtest`, failures quoted in the commit message).
- P3 boundary matrix per AGENTS: escape position (body — declines;
  import-position — over-decline receipted; annotation-position —
  VACUOUS on the parameter lane, probed: the valued escaped spelling
  loses the site at extraction, the PLAN-197 §10 probe-2 family,
  identical pre- and post-fix) × capture class (qualified canonical — declines; foreign
  qualified — lookalike-suppressed; simple — untouched; truncated
  $-continuation — declines, C11; malformed-null — receipted R5) ×
  value class (valued; argument-less) × lane (constructor flag off;
  method flag off; flag-on member-ambiguous; flag-on parsedCount
  divergence — receipted; `countsMatch=false`; misaligned; QUARKUS
  parameter lane). Every cell probed by C1–C11 or receipted; the two
  axis cells that ride already-pinned paths without their own cell —
  the flag-on `countsMatch=false` phantom arm (§2.2's prose
  disposition; scratch-probed post-fix: the synthesis fires,
  decline `(1)[0]`) and the annotation-position escape (probed VACUOUS:
  the site is lost at extraction before any consult runs) — are
  scratch-probed at the RED commit alongside P1.
- P4 timing: the synthesized consult adds one JFQF walk per
  uncorrelated parameter; quote the suite timing delta at EVIDENCE.

## 5. Rows 3–4 verification receipts (never re-implemented)

- **Row 3 (@Primary)**: FIXED on main — `FrameworkBeanScanning.primary`
  (:141-157) ORs `escapeDeclinedQualifiedPrimary`: an escape-declined
  qualified @Primary KEEPS its candidate primary; the in-code comment
  carries the facts-gated blindness and the escape+proven-shadow
  residual (round-14 row 3). Receipt: the FIX_36 census amendment (PR
  #437 squash message) + the comment.
- **Row 4 (sourceAnnotations)**: COVERED — miss-direction receipted in
  the same census amendment ("primary and sourceAnnotations are
  miss-direction (receipted)"); `canonicalAnnotationSources`
  (TextLayer17:42-65) consults the filtered canonical view by design;
  the qualified canonical @Bean's empty source annotations are the
  escape decline's designed miss. The census row is the receipt of
  record.

## 6. Owner-gated designs (escalated on the issue; NOT implemented)

### 6.1 Row 2 — the beanKind kind-decline channel (an ADDITION)

Defect: `beanKind`'s Service-first precedence loop (TextLayer17:32-37)
consults the escape-filtered `canonicalSpringAnnotation`; a qualified
canonical `@Service` beside a simple `@Component` on an escape file
reads kind `Component` (miss-direction — the candidate still forms; the
wrong-kind `repository_interface` shape is UNREACHABLE, probed: the
candidate gate shares the filtered view).

Why decline/reuse cannot serve: the kind is a scalar `String` on the
`BeanCandidate` record; a declined kind has no channel. Reusing an
existing slot (`qualifierAbstention`/`mirrorAbstention`) would
misattribute the lookup kind — the family-separation discipline
(JavacAbstentionEvidence's contract javadoc :24-46, :152-158). A
sentinel kind string would change every kind consumer's contract (the
`repository_interface` gate at FrameworkBeanScanning:89, candidate
metadata rows, fact rendering) — a dropped promised behavior. The fix
therefore ADDS:

1. an eighth evidence slot `kindAbstention` on `BeanCandidate` (compact
   constructor null-normalization; the 3-arg convenience constructor);
2. a `javacKindAbstention` key family (`keyedAttributes`) — fail-closed;
3. detection: a table-listed qualified canonical spelling of a
   beanKind name whose canonical consult escape-declined while its
   null-file consult admits (the
   `escapeDeclinedQualifiedQualifierName` shape over the beanKind name
   set);
4. a candidate-side certainty cap (the BoundedFrameworkModel:457-459
   symmetric-cap precedent) and attribute attachment (the :867
   pattern).

Blast radius: SourceMetadataScannerState (the record),
JavacAbstentionEvidence (one family), FrameworkBeanScanning/TL17
(detection), BoundedFrameworkModel (cap + attributes), cells. ~5 files.

### 6.2 Row 6 — the route-scan escape diagnostic (CR 5064110499)

Defect: the class-lane and method-lane escape suppressions emit NO scan
diagnostic; the silence is pinned (WildcardBindingSkeletonTest:502-541,
687-735). The ratified wholesale-decline design propagates abstentions
through per-fact channels only; a suppression emits NO fact, so no
per-fact channel can carry it. Options:

- **(a) ACCEPT** the pinned silence — the per-fact design stands; the
  incompleteness is visible only through the pins (the status quo).
- **(b) SCAN-LEVEL diagnostic** (`AdapterScanDiagnostics`, one code per
  file, e.g. `escape_declined_route_suppressed`): BLAST RADIUS —
  `ServiceLoaderDescriptorScanner.isUnique` requires empty
  `scan.diagnostics()`, so ONE escaped route file caps certainty below
  DEFINITE for the WHOLE scan (every archive, every entry — the AGENTS
  scan-global law). The incompleteness becomes runtime-visible at the
  cost of a global downgrade any contrived file can trigger.
- **(c) A NON-blocking visibility channel**: the facts-side Diagnostic
  list is flat (code/path/detail; every entry blocks) — a non-blocking
  variant is a NEW channel and a contract change for every diagnostics
  consumer (a cross-slice review).

The owner arbitrates (a)/(b)/(c).

### 6.3 Row 5 — verification only (the owner's amendment retracts the row)

The owner's amendment (issue #444 comment, the `e3688e12` boundary-probe
correction): javac 17.0.21.1 drops the whole `isIdentifierIgnorable`
class mid-token uniformly (probed against guaranteed-present packages);
the mid-token FORMAT guard from FIX_36 was an over-decline against a
confounded probe and is REVERTED; the normalization is javac-faithful
for every ignorable shape. Verified at a2786c07:
`carriesJavacKeptFormatIgnorable` absent from the tree;
WildcardBindingResolution:830-851 carries the corrected receipt. Nothing
to design or implement; rows 1–4 and 6 stand per the amendment.

## 7. Gates

`make adapter-test` (zero failures, three lanes), `make java-lint`
(zero findings), `make adapter-coverage` (85% floor) after every item —
all three live in the repo's Makefile. External tooling (not in this
tree): the saga-gate reads zero before any push
(`python3 ~/.config/opencode/plugins/saga-gate/saga-detector.py --diff
$(git merge-base HEAD origin/main)..HEAD`); the OCR pass and the
corroboration-scoped ensemble
(`.../ocr-rules-clone/ocr-gate-plugin/ensemble-concurrent.sh` + its
`dedup.py`) must read zero actionable findings before push. RED/GREEN/
REFACTOR/EVIDENCE commits per AGENTS TDD.

## 8. Residuals ledger (this slice)

- **R1** misaligned raws (C7): the aggregation identity requires index
  alignment; the malformed-parameter family keeps the textual answer.
  [SUPERSEDED — see §9.9: the implemented design voices the site-level
  decline for every declining shape; the no-decline remainder is R9.]
- **R2** import-position-escape over-decline: inherited from the JFQF
  blanket detector (JFQF:202-205), now also on the parameter fallback
  lane. CONFIRMED by a two-sided probe: a file whose ONLY escape sits
  inside an import statement (`import jakarta.inject.Nam\u0065d;` —
  javac decodes it; the facts-gated predicate admits) beside a
  qualified canonical parameter qualifier minted `[Named:special]` at
  the pre-fix tree and DECLINES post-fix (the conjunct's blanket
  detector fires). A narrow, contrived-shape capability delta — the
  lane-parity trade the bean/producer arms already carry; the closure
  is the javac-first import-resolution consult (the escape family's
  policy successor), which would swap the blanket detector for the
  facts-gated one at every conjunct site.
- **R3** member-level decline precedence: a member-block decline
  subsumes the parameter decline (one evidence slot per point; the site
  is already capped) — the existing member-first contract.
- **R4** the #419 parallel lane owns the adjacent test homes (TL12
  conjunct, javadoc corrections); merge-order friction receipted —
  whoever merges second rebases. This slice's cells are scoped to the
  pins the issue names.
- **R5** the malformed-null capture class (JFQF:76-80) and the QUARKUS
  parameter lane's malformed/truncated exposure: the C11 mechanism
  (the JFQF whole-site contract reaching the fallback lanes) applies
  uniformly; pinned once on the Spring lane, receipted here for the
  remaining shapes/lanes. The full suite is the regression probe; an
  expectation flip on a malformed-capture fixture is a sanctioned
  GREEN edit, never a mid-review surprise.
- **R6** the parsedCount-divergence trigger (comma-in-comment, probed):
  the textual splitter is comment-blind (JavaSourceText:9-27), so the
  parameter list parses CORRUPTED (`type=*/`) — the pre-existing
  comment-blind split family, out of this slice's scope; the flag-on
  synthesis still fires for the readable raw (the C10 mechanism covers
  the arm; the corrupted parse itself stays as-is).
- **R7** the member-block consults keep the parameter lane's pre-fix
  residual shape (NAMED by the fresh-eyes sweep — follow-up
  candidates, outside this slice's issue-named scope): the constructor
  member-block consult (FrameworkInjectionScanning:99-104,
  `guarded=false`) and the field/method member-block consults
  (InjectionMemberScanning:198-199, :295-298) mint fail-open and
  unvoiced when the index cannot attribute a qualified canonical
  member-block spelling on an escape file — the parameter lane's
  twins.
- **R8** the point-level aggregation (the #197 contract) caps the CLEAN
  neighbor parameter's fact too in a mixed-decline shape (C3):
  decline-direction, pre-existing, informational.

## 9. The misaligned-lane retry (rule-11 revert+retry; supersedes the
GREEN_02 lineage, owner order 2026-12-28)

The misaligned-voice fix as first delivered grew patch-on-patch through
five review rounds and was REVERTED (9 unpushed commits); this section
is the corrected delivery under the full resolution-loop discipline.

### 9.1 The findings of record (ensemble r4 at c73abc5a, restated)

1. (2/4) "This cell deliberately pins a SILENT drop (empty qualifiers,
   `qualifierAbstention().present()` false) as the expected outcome on
   both flag arms, and its comment acknowledges 'the misalignment
   residual's quiet drop persists…'" — the silent drop contradicts the
   incomplete-scans-must-be-visible law.
2. (1/4) "The truncated-capture decline cell is one-directional within
   its own shape family. Every escape-spelled decline cell in this
   suite carries a counterfactual twin (the escape-free parameter mints
   the family…)".

### 9.2 The design (all claims probed; no prose beyond what is observed)

`misalignedOutcome` — the misaligned raw split's site-level voice:

- Trigger: `raws.size() != textual.size()` (the aggregation identity
  cannot index-align). Producer enumeration: raws come from
  splitArguments (comment-blind, generic-aware, quote/paren/brace
  balanced); textual skips blank-parsing raws. The input space is TWO
  shapes: (P1) the LEGAL comment-comma shape — `Greeter a, /* , */
  Greeter b` — where the comment-only `/*` segment blank-parses
  (PROBED: 3 raws, 2 textual, the fixture COMPILES, the arity −1
  wildcard lookup SUCCEEDS beside the misaligned split; the corrupted
  `*/`-prefixed second parameter is the pre-existing comment-blind
  parse family, R6); (P2) the trailing annotation-only raw
  (`@Deprecated)`) — ILLEGAL Java, the degradation-lane control.
  Fewer-raws-than-textual is unreachable (the parser never exceeds
  raws).
- Voice: the first declining raw (the JFQF consult, empty mirrors, the
  lane's own guard) attaches the SITE-level abstention under
  `qualifier_split_misaligned` (the plain member identity,
  `textual.size()` as the arity — PROBED equal to the true count on
  P1). The code names the decisive gate: this exit is reached only
  when the split failed, in every subcase (the lookup may succeed —
  probed on P1 — so the mirror-unattribution code would misattribute).
- Families: the TEXTUAL families stand (the site-level form; no
  re-guess); the fact caps via the #197 cap; the
  `javacQualifierAbstention` attributes carry the code.
- Quarkus: the escape conjunct cannot arm (guarded=false); the
  GUARD-INDEPENDENT capture declines voice on the misaligned lane
  exactly as they do on the aligned lane (PROBED).

### 9.3 The cells

- `misalignedParameterTextVoicesTheSiteDecline` (REPLACES the silent-
  drop cell; RED first): the LEGAL P1 fixture, both flags, FRESH
  context per arm; the flag-on arm PINS the present lookup via
  `JavacFrameworkAnnotations.parameterAnnotations(...)` (same-package
  API) and asserts the site voice beside it; the flag-off arm asserts
  the fallback-lane voice. The illegal P2 shape is DROPPED (the legal
  shape covers both lanes; the uncompilable-source degradation path is
  a follow-up row). [SUPERSEDED by §9.6.2/§9.7.1 — see §9.9: the P2
  cell is RETAINED and amended in place; the degradation-lane flip is
  pinned, not dropped.]
- `quarkusMisalignedLaneVoicesTheGuardIndependentDecline`: the LEGAL P1
  shape with the declared `Named$Other` (the guard-independent
  truncated capture) — the site voice on the unguarded lane, the
  wrong `Named:` mint standing as the textual-family receipt.
- The truncated-capture cell's COUNTERFACTUAL TWIN (finding 2): the
  same clean file with the well-formed spelling mints
  `[Named:special]` — the decline is the truncation's alone.

### 9.4 Prose audit (the (d) discipline — no overclaims)

The javadocs state only probed facts: the split is the decisive gate
(the exit's defining condition, tautological); the lookup MAY succeed
(probed, P1); the families stand; the site-level form's distinction in
the family contract; the class javadoc's Spring/Quarkus scoping names
the escape-conjunct vs capture-decline classes; MAIG's volume clause
counts every per-parameter consult. No "by construction" claims beyond
the tautology; no "probed" citations without a probe receipt.

### 9.5 The coverage map (the (e) discipline — observed results filled
at the push gate; a cell without an observed result is blank)

| # | Requirement (verbatim anchor) | Code location | Probe | Observed |
|---|-------------------------------|---------------|-------|----------|
| 1 | No silent drop on the misaligned lane (finding 1) | FIS misalignedOutcome | The P1 cell, both flags | (blank until push) |
| 2 | The code names the decisive gate, every subcase | the split_misaligned mint | The cell's code assertion + the P1 present-lookup arm | |
| 3 | The present-lookup discriminator is pinned | the parameterAnnotations assertion | The flag-on arm | |
| 4 | Fresh context per flag arm | both flag-loop cells | structural (the loop builds per arm) | |
| 5 | The Quarkus misaligned voice | the Quarkus cell | both assertions | |
| 6 | The truncated twin (finding 2) | the control arm | the twin's assertions | |
| 7 | No overclaiming prose | every javadoc the change touches | the round-10 finding classes' absence | |
| 8 | The arity identity holds on P1 | the member assertion | the cell's (2) member | |

### 9.6 The plan-review amendments (round 1, ten findings folded)

1. **The twins (HIGH)**: every NEW decline cell carries its
   counterfactual twin — the escape-free P1 twin (the same fixture,
   clean file → `[Named:special]` mints, no abstention) for the Spring
   misaligned cell; the well-formed-spelling twin for the Quarkus
   capture-decline cell. Two coverage-map rows added.
2. **The P2 flip pinned (MEDIUM-HIGH)**: the illegal-fixture cell is
   RETAINED (not dropped) with the VOICED expectations — the escape
   conjunct is file-based (unicodeEscapePresent(null, file)) and fires
   on build-failed files, so the P2 degradation-lane outcome FLIPS
   from silent to voiced under this design; the cell pins the flip on
   both flags. No follow-up row needed.
3. **R1 superseded (MEDIUM)**: §8 R1 is amended by this section — the
   misaligned lane VOICES for every declining shape; the successor
   residual is the NO-DECLINE remainder (all raws admit → the silent
   textual outcome stands — benign, nothing was dropped; the corrupted
   parameter's families parse empty on P1, traced at
   SourceMetadataScannerTextLayer19:195-250). Receipted as R9 below.
4. **The construction seam (MEDIUM)**: the site voice is minted by
   DIRECT construction — `new JavacAbstentionEvidence(
   "qualifier_split_misaligned", memberIdentity(...), List.of())` —
   NOT the `qualifierAbstention` factory, which drops evidence beside
   standing families (the factory's present()-gate returns NONE when
   the consult did not decline; the Quarkus shape REQUIRES the voice
   beside the standing `Named:` mint).
5. **The first-only rule (MEDIUM)**: the site voice reports the FIRST
   declining raw and stops — the per-index suffixes are unattributable
   without alignment (the aggregation identity's requirement), so a
   two-decline misaligned shape carries one coarse site signal, not a
   `[0,1]` list. PROBED at RED (a two-decline P1 variant); the
   information loss is receipted as the site-level form's design.
6. **P2 is a FAMILY (LOW-MEDIUM)**: the wording — "the legal
   comment-comma shape (P1) and the illegal blank-parse family (P2
   exemplar: the trailing annotation-only raw; single-token raws,
   modifier-only raws, and unterminated fragments reach the same
   exit)". P1's sub-shapes (between-parameter, trailing, inside-one)
   behave identically (the splitter has no comment handling;
   generics/quotes/brackets are depth-guarded, JavaSourceText:485-543).
7. **The Quarkus escape-class control (LOW-MEDIUM)**: a third Quarkus
   misaligned cell — an ESCAPE-BEARING P1 shape with the WELL-FORMED
   qualified canonical spelling → NO decline (the conjunct cannot arm
   at guarded=false; a miswired guard escapes this cell). KEEPER.
8. **The cost receipt (LOW)**: extended — the misaligned exit consults
   up to `raws.size()` raws per site (both flag arms), each
   qualified-canonical occurrence paying the uncached whole-file
   escape scan (the §2.2 MAIG receipt); P4's timing probe covers the
   per-RAW volume.
9. **The precedence subsumption (LOW)**: a member-level decline
   (plain identity, qualifier_mirror_unattributed) subsumes the
   misaligned voice in the single slot — the R3 shape; verified benign
   on P1 (the constructor member-block consult runs guarded=false and
   admits). No identity collision: no production consumer
   pattern-matches the qualifier family's code (verified — the only
   `.code()` string-matches in main are other families).
10. **The fact-level row (LOW)**: the Spring P1 cell gains a
    fact-level arm (the C2 pattern): the misaligned fact's UNRESOLVED
    certainty and the `javacQualifierAbstention` attribute rendering
    (@Tag sootup — the analyze() scene).

**The cell roster (RED unless noted)**: the Spring P1 cell (both
flags, fresh contexts, the present-lookup pin, the fact-level arm);
its escape-free twin (KEEPER); the retained P2 degradation-lane cell
(both flags, the flip pinned); the Quarkus P1+$Other capture-decline
cell; its well-formed twin (KEEPER); the Quarkus escape-class control
(KEEPER); the truncated twin (KEEPER). RED receipts observed at the
RED commit; KEEPERs verified passing pre-change per the TDD rule.

**Coverage map additions**:

| # | Requirement | Code location | Probe | Observed |
|---|-------------|---------------|-------|----------|
| 9 | The Spring twin (no escape → mint, no abstention) | the twin arm | the twin's assertions | |
| 10 | The Quarkus well-formed twin | the twin arm | the twin's assertions | |
| 11 | The P2 flip (degradation lane voices) | the P2 cell | both-flag assertions | |
| 12 | The no-decline remainder stays silent (R9) | the remainder shape | the escape-free twin's present()-false assertion | |
| 13 | The Quarkus escape-class non-firing | the escape control cell | the control's assertions | |
| 14 | The fact-level cap + attributes | the P1 cell's fact arm | UNRESOLVED + attribute assertions | |
| 15 | The first-only rule's rationale | §9.6.5 + the composition cell | the composition cell's plain-member assertion | |
| 16 | The composition: two declines, one coarse signal | the composition cell | the plain (2) member + code assertions | |
| 17 | The method-arm merge flows the voice | the method-arm cell | `demo.MethodArmConsumer#setGreeter(2)` member assertion | |

**R9 (supersedes R1's remainder)**: a misaligned shape with NO
declining raw keeps the silent textual outcome — benign (nothing was
dropped); receipted here, pinned by the escape-free twin's
present()-false assertion.

### 9.7 The plan-review round-2 amendments (seven findings folded)

1. **The P2 cell's fixture spec (MEDIUM)**: the retained cell AMENDS
   `misalignedParameterTextKeepsTheTextualOutcome` IN PLACE — new name
   (`misalignedParameterTextVoicesTheDegradationLane`), new comment;
   the fixture STAYS escape-bearing (`\u0061ux`) with the
   qualified-canonical raw beside the trailing `@Deprecated)` (a bare
   P2 fixture has no declining raw — that is R9's shape, not the
   flip); the family assertion STAYS `qualifiers().isEmpty()` (the
   guarded textual consult empties it, §2.1's mechanism) with the
   voice asserted beside it. §3's "no existing cell is edited except
   C1" is superseded for this cell (and §9.3's roster's amendments).
2. **The composition cell (MEDIUM)**: ONE new cell covers three gaps —
   `misalignedCompositionVoicesOneCoarseSiteSignal`: the P1 shape with
   the qualified canonical + escape on parameter 0 AND the truncated
   `Named$Other` capture on the mis-split parameter 1
   (`@jakarta.inject.Named("special") Greeter greeter, /* , */
   @jakarta.inject.Named$Other Greeter other`) — TWO declining raws on
   the Spring misaligned lane. Pins: the FIRST-ONLY rule (one site
   voice, the plain `(2)` member, never a `[0,1]` list — the durable
   pin, replacing the scratch probe), the Spring×truncated×misaligned
   matrix cell, and the two-decline behavior. The scratch probe
   remains the RED-time receipt only.
3. **Quarkus×P2 receipted (MEDIUM)**: the composition is the Quarkus
   P1 capture-decline mechanism (pinned) + the P2 degradation path
   (pinned by the Spring P2 cell); the lanes' mechanics are
   individually pinned and the composition adds no new mechanism —
   receipted as R11 rather than cell'd.
4. **Stale-in-place annotations**: §2.2's misaligned bullet, §3's C7
   entry, §8 R1, and §9.3's "P2 is DROPPED" sentence are SUPERSEDED by
   §9.6/§9.7 (annotated at each site at implementation time, not
   rewritten here — the git history carries the layering); P4's
   per-parameter volume unit reads per-RAW (§9.6.8).
5. **The method-arm misaligned cell (LOW-MEDIUM)**:
   `methodArmMisalignedVoicesTheSiteDecline` — a setter with the P1
   comment-comma shape; the voice must flow the method arm's own merge
   (InjectionMemberScanning:318-319, member-first), the C8 precedent's
   reason.
6. **R10**: flag-on misaligned sites BYPASS the available mirrors (the
   lookup succeeds; the site-level form declines where the aligned
   lane repairs) — the designed information loss of the site-level
   form, decline-direction, pinned as expected by the P1 cell's
   present-lookup arm.
7. **Discipline rows and the contract javadoc**: coverage-map rows 4
   and 7 are DISCIPLINE rows (their receipts are the review-round
   verdicts, not quoted probe output — marked as such); §9.4's audit
   list includes JavacAbstentionEvidence's contract javadoc (:24-46),
   whose qualifier_* enumeration gains qualifier_split_misaligned.

**The final roster (11 cells + 1 scratch probe)**: the Spring P1 cell
(both flags, fresh contexts, present-lookup pin, fact-level arm) [RED];
its escape-free twin [KEEPER]; the retained P2 degradation-lane cell
(amended in place) [RED]; the composition cell [RED]; the method-arm
misaligned cell [RED]; the Quarkus P1+$Other capture-decline cell
[RED]; its well-formed twin [KEEPER]; the Quarkus escape-class control
[KEEPER]; the truncated twin [KEEPER]; plus the pre-existing suite.
[The roster arithmetic is corrected by §9.8 F4: NINE misaligned-slice
cells — 5 RED, 4 KEEPER — plus one scratch probe.]
Coverage-map rows 16 (the composition cell) and 17 (the method-arm
cell) added — written into the §9.8 table below per F3.

### 9.8 The round-3 amendments (six findings folded; the final spec)

1. **F1 (the overclaim)**: the composition cell does NOT pin the
   Spring×truncated×misaligned matrix cell — under first-only
   semantics raw0's escape conjunct shadows raw2's truncated decline.
   That cross is RECEIPTED by composition (R11 extended): C11 pins the
   aligned Spring truncated decline; the consult is lane-uniform (the
   `guarded` flag gates only the escape conjunct,
   qualifiedCaptureContinues runs before it); the Quarkus P1+$Other
   cell pins the truncated decline on the misaligned lane. The pin
   claim is withdrawn from §9.7.2's list.
2. **F2 (the sketch)**: the composition fixture is
   `int \u0061ux = 1;` +
   `@jakarta.inject.Named("special") Greeter greeter, /* , */
   @jakarta.inject.Named$Other Greeter other` with the DECLARED
   `jakarta/inject/Named$Other.java` (compilable; the flag-on arm
   exercises the present lookup); BOTH flags, fresh contexts per arm;
   the family assertion (probed at RED and quoted): the guarded
   Spring-bean check empties BOTH raws' textual families (the
   truncated capture IS the canonical spelling), so
   `qualifiers().isEmpty()` on both parameters beside the one voice.
3. **F3 (the map rows)**: rows 16 and 17 written; row 15 repointed:
   | 15 | The first-only rule's rationale | §9.6.5 + the composition cell | the composition cell's plain-member assertion | |
   | 16 | The composition: two declines, one coarse signal | the composition cell | the plain `(2)` member + code assertions | |
   | 17 | The method-arm merge flows the voice | the method-arm cell | `demo.X#setGreeter(2)` member assertion | |
4. **F4 (the roster)**: NINE misaligned-slice cells — 5 RED (the
   Spring P1 cell, the amended P2 cell, the composition cell, the
   method-arm cell, the Quarkus P1+$Other cell) and 4 KEEPER (the
   Spring escape-free twin, the Quarkus well-formed twin, the Quarkus
   escape-class control, the truncated twin) — plus one scratch probe,
   beside the pre-existing aligned-lane suite.
5. **F5 (the twin exemptions, receipted)**: the composition cell's
   clean counterfactual still voices via raw2's guard-independent
   decline (a twin is vacuous — receipted); the amended P2 cell's
   clean twin IS R9's no-decline remainder (pinned by the escape-free
   P1 twin, durably); method×P2, method×truncated, and Quarkus×method
   are composed through the shared `injectionParameters` seam + the
   method-arm merge pin (R11).
6. **F6 (the method member string)**: the method-arm cell asserts
   `point.qualifierAbstention().member()` equals
   `demo.MethodArmConsumer#setGreeter(2)` — the plain site-level
   spelling, arity `textual.size()`, no `[i]` suffix — beside the
   `p.member().equals("setGreeter")` filter (the C8 pattern).

### 9.9 The pre-push synthesis fold (fan-out union) and the stale-site
annotations

The fan-out's union (conformance 90%, fresh-eyes 88%) folded:
the composition cell gained the both-flags loop with fresh contexts,
the flag-on present-lookup pin, and the parameter-1 family assertion
(the corrupted parse carries no other annotation — the guarded consult
drops the truncated capture's canonical spelling and the corrupted
prefix admits nothing else); the FOUR aligned-lane decline cells from
the earlier batch gained their counterfactual twins (mixedSupply,
argumentLess, methodArm, flagOnMemberAmbiguous — each KEEPER: the
clean shape mints, no abstention; finding 2's rule now binds every
decline cell in the suite); the misaligned-split javadoc no longer
conflates the misalignment family with the −1-arity family (two
overlapping, non-nesting families); the fresh-eyes' spurious-@Tag
finding was REFUTED (the degradation cell carries no tag — the pattern
search shows plain @Test at the site).

**Stale-site annotations (§9.7.4 applied)**: §2.2's misaligned bullet,
§3's C7 entry and its "no existing cell is edited except C1" sentence,
§8 R1, and §9.3's "P2 is DROPPED" sentence are SUPERSEDED by §9.6/§9.7/
§9.8; §9.7.2's Spring×truncated pin claim is withdrawn by §9.8 F1.

**R12**: the countsMatch=false phantom arm of the "every uncorrelated
Spring lane" claim is probe-receipted only (the scratch axis probe at
the reverted head; the synthesis fires, decline (1)[0]) — a phantom-
shape cell is a follow-up.

**R13**: the zero-parse early return (FrameworkInjectionScanning's
textual.isEmpty() exit): a shape whose raws are non-empty but ALL
blank-parse (the ZERO-PARSE family — distinct from P2's some-raws
blank-parse, which fires the misaligned voice) bypasses the voice
entirely and the arms' !parameters.isEmpty() guards drop the point —
no fact, no channel. The row-6 problem class (no fact → no per-fact
channel); named for the follow-up ledger, out of this slice's scope.

### 9.10 The coverage map's observed-results closure (the push gate)

Every row's Observed cell, filled at the push gate (the receipts quoted
in EVIDENCE_02 4774b9c9 and the run-and-diff commit messages):

| Row | Observed (the receipt) |
|-----|------------------------|
| 1 | The P2 + P1 cells green on both flags (25+9 over the class, zero failures) |
| 2 | The split_misaligned code + member assertions green; the present-lookup arm pins the beside-lookup subcase |
| 3 | parameterAnnotations(...).isPresent() asserted green on the flag-on arm |
| 4 | Discipline row: the fresh-context loop verified by the synthesis re-pass (round 2) |
| 5 | The Quarkus cell green: the voice + the standing Named: mint |
| 6 | The truncated twin green: the well-formed control mints, no abstention |
| 7 | Discipline row: the review rounds' verdicts (the round-10 classes absent from the final ensemble at >=2/4) |
| 8 | The (2) member assertion green (== the true count; the HIGH's premise refuted) |
| 9 | The escape-free twin green: the mint + present()-false |
| 10 | The Quarkus well-formed twin green |
| 11 | The P2 cell green on both flags (the degradation-lane flip) |
| 12 | The escape-free twin's present()-false assertion green (R9's pin) |
| 13 | The escape-class control green (the mint stands, no abstention) |
| 14 | The P1 fact arm green: UNRESOLVED + javacQualifierAbstention + Member attributes |
| 15 | The composition cell's plain-member assertion green (one coarse signal) |
| 16 | The composition cell green: both flags, both family assertions, the present-lookup pin |
| 17 | The method-arm cell green: demo.MethodArmConsumer#setGreeter(2) |

The gates: adapter-test / java-lint (49 baseline unchanged, 0 new) /
adapter-coverage (floor met) all exit 0 at d5f5d35e, uncontended. The
OCR pass: 0 findings. The ensemble: 6 clusters all at 1/4 — zero new
actionable at the corroboration bar; the HIGH refuted by rows 8/11's
pinned observations. saga-detector: 0 hits.
