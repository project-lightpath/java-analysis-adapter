# PLAN-243-CR3-R15 — the ten CodeRabbit round-15 full-review threads

Branch `issue-243-heavy-lifts-v2` (a20a4165, the plan head; 29a3f624 pushed, CI green). All ten
threads are Minor Quick-wins on the round-13/14 seams. The same
standing loop applies (plan review > 90, RED-first, gates, impl
review > 90, push, inline receipts, no thread resolution without
authorization), now codified as the AGENTS "Standing CodeRabbit
resolution loop" prompt of record (a20a4165): per-finding sibling
sweeps, empirical probes, stale-prose audit, fresh-eyes pre-push pass.

## Item order (dependency-driven; each item RED → GREEN unless marked)

REV 3 re-order (round-2 finding 1, both reviewers): T8 → T9 → T7.
T8 and T9 both edit the same `annotationOccurrences` body in
TextLayer09, so they land adjacent; T7 rides T8's FORM only and is
SELF-CONTAINED — its strips inline the per-segment pattern, so any
order lands, but the numbered order below is the implementation order.

1. **T1 (4935586322)** — exclude producer candidates from the
   inactive-child set. A producer row's `candidateType` is its
   RETURN type, so an inactive `Factory#make()` returning `Child`
   poisons the class-witness set and drops the ACTIVE class Child's
   witness (the false-decline). FIX: filter `!candidate.producer()`
   in the set build (the bot's diff). RED (K223): an active class
   Child row + an inactive producer row returning Child → the
   inherited fact stays (pre-fix lost); the inactive-class-row
   control keeps the removal. MUTATION (M47, REV 3 round-2 finding
   6): drop `!candidate.producer()` → K223a reds, K223b unaffected.
2. **T2 (4935586388)** — exclude QUALIFIED constructor receivers
   (`Outer.this`) from the count and fact loop. The R13 receipted
   this as the fact-side residual; the bot now requires the fix.
   FIX: extend `receiverFreeParameters` to drop a first-position
   parameter whose name is `this` OR ends in `.this` (the JLS 8.8.1
   qualified form; the shape guard's own predicate,
   JavacInjectionTypeShapes:78). RED (K224): the bot's shape
   `@Inject Bean(Outer Outer.this, Helper h)` → one fact, helper at
   index 0 (pre-fix two facts, h at 1). REV 3 (round-2 finding 9):
   K224's FIXTURE TOPOLOGY is pinned — a separate `Outer` top-level
   class containing the inner `Bean` (legal only as an inner-class
   constructor), with the wildcard marker import route stated in the
   fixture's import block (the K222 pins-nothing lesson). Control:
   receiver-free constructors unchanged; the bare-`this` K216 cell
   stays green. Boundary probe receipt required per AGENTS:
   `"this".endsWith(".this")` is FALSE (no overlap — the bare
   predicate must stay a DISJUNCT); pin by a unit probe. MUTATION
   (M48): drop the `.this` disjunct → K224 reds, K216 unaffected.
   JAVADOC REPS: the FACT-side residuals at
   BoundedFrameworkModel:283-288 and InheritedInjectionKeys:1433-1437
   become FALSE after this fix — both re-worded (the qualified
   receiver is now EXCLUDED). The KEY-side residual (ii) at
   InheritedInjectionKeys:1414-1419 REMAINS TRUE and its receipt
   must NOT be deleted — only the fact-side sentences change.
3. **T3 (4935586401)** — the @Produces occurrence short-circuit
   (perf). Reuse the masked occurrences: none → return false;
   qualified canonical → true; import/namesake arbitration only for
   a simple occurrence. REV 2 disposition (round-1 finding 5): my
   walk says the behavior window is EMPTY (empty-occurrence → the
   final admit is false either way via cdiProducerAnnotation;
   qualified-canonical is immune to every skipped conjunct at
   FrameworkBeanScanning:444-450) — PROBE-RECEIPT the identity by a
   scratch equivalence run (REV 3 round-2 finding 11 extends the
   probe set) over the K220/K209p/K209p2 producer fixtures PLUS two
   divergent-direction scratch shapes: (a) a qualified-canonical-ONLY
   block (no simple occurrence, no admitting imports) and (b) a
   foreign-single-type + qualified-canonical block — pre/post
   witness+admit outputs byte-identical — and land as REFACTOR under
   the green suite. If the probe finds ANY divergence, the divergent
   shape gets a RED cell before the reorder lands (a naive
   early-true on qualified-canonical + foreign-single-type would
   fabricate producer evidence).
4. **T4 (4935586411)** — exclude compact source units from the
   package-level namesake scan (samePackageTopLevelTypeNamesake's
   walk): a compact sibling's members belong to the implicit class,
   never package scope (the #284 CR2-4 precedent —
   CompactSourceFileDetection.isCompactUnit). REV 3 BLAST RADIUS
   (round-2 finding 2): the fix lands in the SHARED
   samePackageTopLevelTypeNamesake, so it changes BOTH callers —
   samePackageTopLevelInject (InheritedInjectionKeys:729) AND the
   FrameworkBeanScanning:397 Produces arm. The thread names both
   arms; K225 pins both. RED (K225a, Inject arm): a Java-25 compact
   sibling App.java declaring `@interface Inject` + an ordinary bean
   with the wildcard → the bean's fact stays (pre-fix the false
   veto); RED (K225b, Produces arm, REV 3): a Java-25 compact
   sibling declaring a member `@interface Produces` + a genuine
   wildcard-admitted producer in an ordinary file → producer
   evidence stays (pre-fix the false veto). The ordinary-sibling-
   namesake control (K207-era) keeps the veto. NOTE: compact-unit
   cells need the release-25 lane (the K116b/compact precedent
   shapes) — the cells run javaRelease(25). MUTATION (M49): revert
   the compact-skip → both K225 arms red.
5. **T5 (4935586428)** — the METHOD pattern's `throws ` literal:
   accept any Java whitespace after `throws` (`throws\s+`). RED
   (K226): a child override `void init(Helper h) throws\n
   RuntimeException {` suppresses the base initializer (pre-fix the
   split-line child is unextracted and the base rides CERTAIN — the
   bot's step-by-step); the one-line control unchanged. REV 2
   (round-1 finding 4): the K226 matrix ADDS the tab spelling
   (`throws	RuntimeException`) and CRLF — the old literal missed
   them too, same cell. MUTATION (M50): revert to `throws ` literal
   → all three K226 spellings red. RESIDUAL DISPOSITION (REV 3
   round-2 finding 5, direction corrected): ANY declaration the
   extractor still misses reads as certain absence in
   classifyRetention — a false CERTAIN retention, the false-DEFINITE
   (fabrication/admit-direction) class, the PRIMARY bug class per
   AGENTS — NOT the decline direction; the bot's own text: "an
   unmatched declaration must not count as a certain absence." The
   `throws\s+` fix closes the whitespace family ONLY; every other
   extractor miss (contrived shapes beyond the METHOD pattern's
   grammar) remains the documented fabrication-direction residual,
   follow-up scope (a per-declaration extractor-parity guard is
   heavy-lift work beyond this round). The in-tree javadoc receipt
   is worded with the fabrication direction.
6. **T6 (4935586439)** — the @Observes shadow rejection must use
   the same occurrence boundary as canonical admission: a suffixed
   `@Observes<U+200C>` under an inherited namesake must stay
   rejected (the ignorable-tail normalization now ADMITS it through
   the shadow-blind scan). FIX (REV 3 round-2 finding 10a): the
   ignorable-tolerant boundary is EXTRACTED as a named shared
   constant on the TextLayer09 seam and CONSULTED by the
   shadow-rejection path (simpleObservesBlanked's scan) — never
   hand-copied into a second regex (the R14 REV 3 transposed-copy
   drift rule: the arms are consulted directly, never transposed).
   RED (K227): the K190b shape + the U+200C suffix → no entrypoint
   (pre-fix the false entrypoint emits); the qualified positive
   control stays. MUTATION (M51): revert the shared-constant
   consult → K227 reds.
7. **T8 (4935586465)** — the dotted-prefix regex backtracking:
   `[\w.]*` and the repeated `\s*\.\s*[\w$][\w.]*` both match dots
   → 2^k splits on a rejected k-dot annotation. FIX: the bot's
   per-segment form `[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*\s*\.\s*`
   (each dot one owner; empty segments `a..b` rejected — illegal
   Java anyway; REV 3 receipts the illegal-input delta explicitly:
   `a..b` is now rejected, unreachable from compilable selected
   files). REFACTOR (behavior-identical on all legal names); the
   K218/K219 cells pin; a scratch probe receipts the CONTRAST
   (REV 3 round-2 finding 8): BOTH the old pattern and the new form
   are timed on the same rejected 40-dot shape — the tail not the
   name, e.g. `@a.a.….a.$X` — old diverges/blows up, new completes
   in bounded time (the backtracking fires on the failing match,
   not an accepted one).
8. **T9 (4935586479)** — the argument cursor after an ignorable
   suffix: `matcher.end()` stops before the U+200C, so
   `("/x")` is skipped and empty arguments recorded. FIX (REV 2
   round-1 finding 3 — the naive separate-cursor breaks the identity
   invariant: the recorded source spans name AND arguments, and
   annotationType does NOT strip ignorables, so the U+200C would
   survive inside `RequestMapping\u200C` and every canonical
   comparison false-declines): the recording SPLICES —
   `substring(start, matcher.end())` (the clean name) +
   `substring(argumentCursorPastIgnorables, end)` (the arguments
   onward) — so the recorded source carries the ignorable NOWHERE.
   REV 3 (round-2 finding 4): the cursor predicate is pinned to
   `\p{javaIdentifierIgnorable}*` ONLY — it does NOT skip
   whitespace, so spaced legal spellings (`@A (x)`) record
   byte-identically to today (the whitespace skip stays on the
   `(`-detection path only). This is strictly safer than sweeping
   every `AnnotationOccurrence.source()` consumer for a dropped-
   space delta. RED (K229): a Spring `@RequestMapping<U+200C>("/x")`-shaped
   cell pins the argument capture AND the clean identity (the
   K201y family precedent); a spaced-legal-spelling control arm
   pins `@RequestMapping ("/x")` records unchanged. MUTATION (M52):
   naive separate-cursor revert → K229's identity arm reds.
9. **T7 (4935586449)** — spaced annotation residue in observer
   TEXT keys: `@jakarta . enterprise . event . Observes String e`
   leaves `. enterprise . event . Observes String` as the parameter
   TYPE (the parameter cleaner strips only `@jakarta`), so the text
   key never matches the child's override. FIX (REV 3, self-contained
   per the re-order): the strip pattern inlines the PER-SEGMENT
   LINEAR form — `@[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*` — NEVER the
   bot's suggested `[\w.]*` form (it re-introduces the T8
   backtracking class on a HOTTER path). SIBLING SWEEP (REV 3
   round-2 finding 7, six-plus sites, each dispositioned BY FACT —
   fix or explicit exemption receipt, never silently omitted):
   - TextLayer19:182 (the thread's site) — CORRUPTS the parameter
     type in the text key → FIX.
   - TextLayer02:98 (parameterType) — CORRUPTS the javac-descriptor
     repair rendering (`.enterprise.event.ObservesString`) → FIX.
   - TextLayer12:23 (returnType) — VACUOUS for this class: it
     returns the TRAILING token (`parts[parts.length-1]`), and an
     annotation residue strictly precedes the return type in the
     Java grammar, so the trailing token is unaffected → RECEIPT
     exempt (with a probe cell if cheap).
   - JavacTypeParameterClause:103 — the failure mode is ABSTAIN
     (residue → non-identifier first token → clauseNames null →
     `unparsed()`), the SAFE direction per AGENTS, feeding name
     comparisons via abstention only → RECEIPT exempt by fact.
   - TextLayer18:134 (`qualifierNames` — feeds
     `Parameter.qualifiers` via TextLayer19:180, which runs BEFORE
     the fixed strip on the raw parameter) → FIX (same corruption
     class as TextLayer19).
   - JavacFrameworkQualifierFamilies:34 (`TEXTUAL_ANNOTATION_NAME`,
     documented as qualifierNames' own textual pattern) → FIX to
     match the TextLayer18 change (they are a pair).
   - SourceMetadataScannerState:23 METHOD annotation arm
     (`@[A-Za-z_][\w.]*`) — different behavior: the return-type
     class absorbs the residue → RECEIPT exempt by fact (verify
     while editing the adjacent T5 line).
   - SourceMetadataScannerRepositoryLayer:198 (`@Query\b`) — the
     §11.1 ASCII-`\b` tail class → reference the prior receipt or
     re-sweep; disposition by fact.
   Each FIXED site gets a RED-or-exemption-receipt cell (REV 3
   round-2 finding 2 of the first reviewer: fixing TextLayer02
   without its own red-first cell would violate TDD). RED (K228):
   the bot's shape index-off → the child override suppresses the
   base observer (pre-fix the false inherited entrypoint).
   REV 3 hygiene (round-2 finding 10b): K228's dedicated
   `@Isolated` class (the K211o precedent) uses the T10-CORRECT
   save/restore pattern — writing it with the buggy unconditional
   clear would reintroduce the T10 class in the same round — and
   carries a NON-VACUITY control (the base entrypoint EMITS when
   the child does not override; count==1 pin). MUTATION (M53):
   revert the TextLayer19 strip → K228 reds.
10. **T10 (4935586493)** — the index-off test class's restore():
    save the previous property value; restore it (clear only if
    initially absent). REV 3 SWEEP BREADTH (round-2 finding 3): the
    bug class is "unconditional `clearProperty` of the process-global
    flag in `@AfterEach` without restoring the incoming value." The
    sweep covers the FULL family, each fix-or-receipted per the
    standing loop (b) — fix the two thread-named classes
    (ObserverTabArrayDimensionsIndexOffTest, Jep512LaunchProtocol-
    FlagOffTest:37-45, the save/restore precedent:
    ObserverSignatureKeyFlagStateTest:77-97), then enumerate and
    disposition the `clearFlag()`-only family:
    JavacTypeShapeMigrationTest:39, JavacQualifierSentinelTest:56,
    JavacMainMethodAuthorityTest:53, JavacBinaryNameMigrationTest:43,
    JavacParameterAnnotationTest:38, JavacReflectionTargetMigrationTest:44,
    AdvisoryJavacMemberLookupTest:43, JavacFrameworkAnnotationMigrationTest:37,
    JavacTypeShapeAuthorityTest:52, JavacProducerSignatureCapTest:40,
    NestedSourceRootScopeTest:40, JavacSymbolIndexDefaultOnTest:41,
    JavacValuesMirrorAnswerTest:53, JavacAnnotationMigrationTest:38,
    JavacSourceSymbolIndexTest:52, JavacAbstentionEvidenceTest:51,
    JavacValuesDeclineAuthorityTest:56, JavacProxyTargetMigrationTest:52,
    JavacInjectionContractMigrationTest:50,
    JavacQualifierDeclineAuthorityTest:57. Disposition per class BY
    FACT: fix, or receipt "backstop-only — cells restore in
    finally / assert their own flag writes" explicitly. A JVM
    started with `-Dflpth.java.symbolindex=false` loses the operator
    setting after the first `@AfterEach` in any unfixed member — the
    same harm the thread describes. PIN (the C7vvk-style leak
    check): a cell asserting restore returns the INCOMING value
    (unset/false/true alike), run with an incoming "false" to
    reproduce the bug shape; CLEANUP SPELLED (round-2 finding 4 of
    the first reviewer): the pin cell re-drives the pair with the
    TRUE incoming before returning
    (`setProperty(trueIncoming); optOut(); restore();`) so the pin
    cannot leak the planted "false" JVM-wide — the exact leak class
    it guards. Tests-only, no production RED. MUTATION (M54):
    revert one fixed sibling's restore → the leak pin reds.

## Gates/loop

Per AGENTS the sequence runs after every item: the per-item
`make adapter-test` + `make java-lint` runs are recorded in the
EVIDENCE head (the standing R13/R14 cadence receipt — the
targeted-neighborhood runs per item commit plus the full sequence
on the head; adapter-coverage on the head). Plan-review loop > 90
BEFORE implementation; impl review > 90 after — including the
fresh-eyes cumulative-diff pass (the AGENTS prompt of record);
push; inline receipts on all ten threads; never resolve without
authorization.

## Revision log

- REV 1 (2026-12-15): consolidated from the ten bot round-15
  full-review thread bodies (fetched by ID, full text) and the
  29a3f624 seam reads.
- REV 2 (2026-12-15): adversarial plan-review round 1 folded (verdict
  12 actionable, confidence 92; all ten defects verified real on
  the tree):
  1. (MAJOR) T7's strip pattern pinned to T8's per-segment linear
     form (the bot's [\w.]* suggestion re-introduces the
     backtracking class on a hotter path); T8-before-T7 dependency
     explicit.
  2. (MAJOR) T7's sibling sweep: the compact-only strip class at
     FOUR sites (TextLayer19/TextLayer12/TextLayer02/
     JavacTypeParameterClause) — fix-or-receipt each.
  3. (MAJOR) T9's naive separate-cursor breaks the identity
     invariant (the U+200C survives inside annotationType) — the
     SPLICE form pinned.
  4. (MAJOR) T5's residual disposition added (the bot's stated
     certain-absence class, decline-direction, follow-up scope);
     the tab/CRLF spellings added to K226.
  5. (MAJOR) T3 re-labeled REFACTOR-with-probe (the behavior window
     walked empty; the probe receipts the identity; a divergence
     would force a RED first).
  6. (MAJOR) T10's sibling: Jep512LaunchProtocolFlagOffTest carries
     the identical bug — both fixed; the leak-check pin added.
  7. (Minor) T4's fixture spelled to satisfy all three isCompactUnit
     gates (unnamed package, unenclosed method, release 25).
  8. (Minor) T2's javadoc re-words + the endsWith boundary probe.
  9. (Minor) T10's pin (the leak check with an incoming "false").
  10. (Minor) The gates cadence restated per-item per AGENTS.
  11-12. (Nit) T8's probe timed on the REJECTED shape; the prose
       fixes (title round number, head SHA, the leftover
       self-correction, the typo).
- REV 3 (2026-12-15): adversarial plan-review round 2 folded (the
  relaunched full review: 11 actionable, confidence 88 — the
  earlier partial re-run's 5 findings subsumed; the plan-review
  loop continues past this revision):
  1. (MAJOR) Item order re-sequenced T8 → T9 → T7 (T7/T9 share the
     TextLayer09 seam with T8; T7 declared self-contained: its
     strips inline the per-segment form, order-independent).
  2. (MAJOR) T4: the Produces arm pinned (K225b) — the shared
     samePackageTopLevelTypeNamesake changes BOTH callers
     (InheritedInjectionKeys:729 and FrameworkBeanScanning:397);
     blast radius stated.
  3. (MAJOR) T10: sweep breadth extended to the full ~20-member
     `clearFlag()`-only family, each fix-or-receipted by fact.
  4. (MAJOR) T9: the splice cursor pinned to ignorables ONLY
     (no whitespace skip) — byte-identical outside
     ignorable-carrying inputs; a spaced-legal-spelling control
     arm added.
  5. (MAJOR) T5: residual direction label corrected —
     fabrication/admit-direction (false CERTAIN retention), never
     "decline-direction."
  6. (MAJOR) Mutation plan added (M47-M54): one revert-mutant per
     GREEN commit, kill-attributed to the discriminating cell.
  7. (MAJOR) T7: sweep extended to six-plus sites — TextLayer18:134
     and JavacFrameworkQualifierFamilies:34 (a pair, both FIXED),
     the State:23 METHOD arm and RepositoryLayer:198 receipted by
     fact; each fixed site gets a RED-or-exemption-receipt cell.
  8. (Minor) T8: the probe times BOTH old and new patterns on the
     rejected 40-dot shape (the contrast is the receipt); the
     illegal-input delta (`a..b` now rejected) receipted.
  9. (Minor) T2: K224 fixture topology spelled (inner-class Bean
     in a separate Outer, wildcard marker import route); the
     key-side residual (:1414-1419) explicitly REMAINS — the
     re-word deletes nothing.
  10. (Minor) T6: the ignorable-tolerant boundary EXTRACTED as a
      named shared constant consulted by both arms (the
      transposed-copy drift rule); K228's @Isolated class uses
      the T10-correct save/restore and gains a non-vacuity
      control (count==1 when the child does not override).
  11. (Nit) T3: two divergent-direction scratch shapes added to
      the probe set (qualified-canonical-only; foreign-single-type
      + qualified-canonical).
