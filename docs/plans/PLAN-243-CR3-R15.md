# PLAN-243-CR3-R15 — the ten CodeRabbit round-15 full-review threads

Branch `issue-243-heavy-lifts-v2` (the plan head; 29a4165-class lineage:
29a3f624 pushed, CI green). All ten threads are Minor Quick-wins on the
round-13/14 seams. The same standing loop applies (plan review > 90,
RED-first, gates, impl review > 90, push, inline receipts, no thread
resolution without authorization), now codified as the AGENTS "Standing
CodeRabbit resolution loop" prompt of record (a20a4165): per-finding
sibling sweeps, empirical probes, stale-prose audit, fresh-eyes
pre-push pass.

## Item order (dependency-driven; each item RED → GREEN unless marked)

REV 3 re-order (round-2 finding 1, both reviewers): T8 → T9 → T7.
T8 and T9 both edit the same `annotationOccurrences` body in
TextLayer09, so they land adjacent; T7 rides T8's FORM only and is
SELF-CONTAINED — its strips inline the per-segment pattern, so any
order lands, but the numbered order below is the implementation order.
REV 4 (round-3 finding 8) — WHICH FRAGMENTS ARE SHARED VS INLINED: the
IGNORABLE-TAIL fragment is a shared named constant consulted by every
arm that needs it (T6's rule: never hand-copied); the PER-SEGMENT
DOTTED-PREFIX fragment is shape-inlined per site, because its
terminal-dot requirement differs between match sites (T8: the dotted
prefix must be PRESENT, ending in a dot) and strip sites (T7: the
prefix is stripped, no terminal dot demanded). These are different
fragments with different rules; the inlined strips are not
transposed-copy drift.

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
   STALE-PROSE AUDIT (REV 4 round-3 finding 6): the set's own
   comment (BoundedFrameworkModel:156-165, "the candidates whose
   binding rows are INACTIVE … keyed by candidate type") and the
   consumer comment (InheritedInjectionKeys:1259-1267, "an INACTIVE
   binding row means … the child witnesses NOTHING") both become
   imprecise — only the child's CLASS row removes it now; a producer
   row's candidateType is its return type, exactly the poison being
   excluded. Both re-worded.
2. **T2 (4935586388)** — exclude QUALIFIED constructor receivers
   (`Outer.this`) from the count and fact loop. The R13 receipted
   this as the fact-side residual; the bot now requires the fix.
   FIX: extend `receiverFreeParameters` to drop a first-position
   parameter whose name is `this` OR ends in `.this` (the JLS 8.8.1
   qualified form; the shape guard's own predicate,
   JavacInjectionTypeShapes:78). RED (K224): the bot's
   probe-confirmed dual-class shape replicated VERBATIM (REV 4
   round-3 finding 7): a top-level `Bean` in `Bean.java` PLUS a
   separate `Outer` containing the inner `@Inject Bean(Outer
   Outer.this, Helper h)` — the reachability receipt the bot cites
   was run on this exact topology. `@Inject Bean(Outer Outer.this,
   Helper h)` → one fact, helper at index 0 (pre-fix two facts, h
   at 1), and the cell is RED-VERIFIED BY RUN pre-fix with the
   pre-fix facts' ownerType ASSERTED (`Outer.Bean` vs `Bean`) so a
   non-emitting fixture cannot pass silently (the K127b/K123
   pins-nothing lesson). REV 6 (round-5 finding 3): the
   fixture keeps the COMPACT `@Inject` spelling — the
   spaced-qualified constructor spellings belong to T7's
   K-cells (K224 runs before T7; a spaced-qualified constructor
   would hit the pre-T7 extractor defect and pin nothing).
   Control: receiver-free constructors unchanged; the bare-`this` K216 cell stays green. Boundary probe
   receipt required per AGENTS: `"this".endsWith(".this")` is FALSE
   (no overlap — the bare predicate must stay a DISJUNCT); pin by a
   unit probe. MUTATION (M48): drop the `.this` disjunct → K224
   reds, K216 unaffected. JAVADOC REPS: the FACT-side residuals at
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
   CompactSourceFileDetection.isCompactUnit). REV 4 BLAST RADIUS
   (round-3 finding 2, corrected): the shared helper has THREE call
   sites — samePackageTopLevelInject (InheritedInjectionKeys:729),
   FrameworkBeanScanning:397 (compact Produces arm), AND
   FrameworkBeanScanning:543 inside `spacedWildcardProducerAdmits`
   (the spaced admit arm — R13's own ":530-534 the spaced path").
   All three arms' behavior changes; K225b pins the shared helper
   with BOTH Produces spellings (compact sibling + spaced producer)
   plus the Inject arm in K225a. FIXTURE PACKAGE PIN (REV 4): the
   compact sibling AND the ordinary file sit in the SAME (default,
   unnamed) package — the walk compares `packagePrefixOf`, so a
   `demo`-package bean never sees an unnamed-package sibling and a
   mis-packaged cell would pin nothing. RED (K225a, Inject arm): a
   Java-25 compact sibling App.java declaring `@interface Inject` +
   an ordinary bean with the wildcard → the bean's fact stays
   (pre-fix the false veto); RED (K225b, Produces arm, REV 3): a
   Java-25 compact sibling declaring a member `@interface Produces`
   + a genuine wildcard-admitted producer in an ordinary file →
   producer evidence stays (pre-fix the false veto); K225c (REV 4):
   the spaced-producer spelling of the same shape. The
   ordinary-sibling-namesake control (K207-era) keeps the veto.
   NOTE: compact-unit cells need the release-25 lane — REV 7
   (round-6 finding 2) re-points the precedent citation to the
   #266 CR2-4 compact-sibling cells:
   JavacBinaryNameMigrationTest.compactSiblingUnitDoesNotProveDeclarationChainBinaries
   (:759-792) and SpiSuperTypeConsistencyTest (:171-220) — the
   former "K116b" label was a dangling citation (no such cell
   exists). The cells run javaRelease(25).
   MUTATION (M49): revert the compact-skip → all K225 arms red.
   STALE-PROSE (REV 4): the shared helper's javadoc
   (InheritedInjectionKeys:732-737) gains the compact-skip note,
   mirroring InheritedSuperclassResolution:126-132.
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
   K218/K219 cells pin. SIBLING SWEEP (REV 4 round-3 finding 3 —
   the backtracking CLASS, not just the flagged site):
   - TextLayer07:172 (`maskAnnotationArguments`) — REV 5
     (round-4 finding 2, disposition CORRECTED): probed — the
     pattern has NO failing continuation (it ends after the
     bounded group, so `find()` always succeeds greedily at
     every `@`+identifier-start and the dot-ownership ambiguity
     is never explored; measured 2,000 spaced joins → 0 ms,
     3,000 all-fail positions → 0 ms). There is no 2^k
     failed-match time at this site; the EXEMPT receipt is the
     timing probe itself, and the {0,64} StackOverflow receipt
     (:164-165) stands. NO fix — the proposed per-segment tail
     form would be behavior-affecting on >64-join tight names,
     and the bound64/bound65/hostile-9k cells pin the current
     dot-admitting tail class as the masking mechanism.
   - InheritedInjectionKeys:564
     (`((?:[\p{javaJavaIdentifierPart}\s]*\.\s*)+)`) —
     whitespace-run splits BETWEEN iterations: POLYNOMIAL, not
     exponential → RECEIPT by a timing probe, disposition by
     fact. (REV 5: the round-4 probe CONFIRMED — flat through
     k=32 on late-failure, near-miss, and wide-gap shapes; the
     mandatory per-iteration `\.` pins iteration boundaries so
     the whitespace splits never compose.)
   PROBE (REV 4 round-3 finding 4 — a growth-curve receipt, not a
   40-dot wall): the old pattern's 40-dot rejected shape explores
   ~2^40 partitions and would not complete. The scratch harness
   times a GROWTH CURVE under a watchdog (k = 16, 20, 24 dots;
   the receipt is the MEASURED curve — REV 5 round-4 finding 4:
   the probe measured 19 ms -> 216 ms -> 3,455 ms at k=16/20/24,
   an 11-16x rate per +4 dots, not "doubling"; the new pattern
   flat at 0 ms at all k), on the rejected tail shape (`@a.a.….a.$X` —
   the backtracking fires on the failing match, not an accepted
   one). The curve IS the exponential contrast receipt; a
   steeper-than-doubling curve is the expected signature, not a
   failed probe.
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
   space delta). REV 7 (round-6 finding 1 — the no-argument-list
   branch specified): on an ignorable-tail annotation with NO `(`
   (the common shape, e.g. `@RequestMapping\u200C String x;`),
   `argumentCursorPastIgnorables` (16) > `matcher.end()` (15) and
   the literal two-substring formula THROWS
   StringIndexOutOfBoundsException — probed. The branch is
   pinned: record the NAME ONLY through `matcher.end()`,
   arguments EMPTY, the ignorable NOWHERE — byte-identical to
   today's recording for this shape. K229's matrix ADDS the
   no-args ignorable-tail arm and (exact-boundary spelling) the
   empty-args `()` form; every prior K229 arm carried an
   argument list, so this boundary was in no probe — reachable
   the moment T9 lands via T6's own K227 fixture
   (`@Observes\u200C`, no args) flowing through
   annotationOccurrences. M52's revert target covers the branch
   too. RED (K229): a Spring `@RequestMapping<U+200C>("/x")`-shaped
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
   backtracking class on a HOTTER path). RENDERING COMPANION
   (REV 4 round-3 finding 1): the TextLayer18:134 /
   JavacFrameworkQualifierFamilies:34 captures flow into
   `parseAnnotation` → `simpleName(matcher.group(1))`
   (TextLayer08:217-218, TextLayer06:24-27), and `simpleName` is
   `substring(lastIndexOf('.')+1)` with NO whitespace
   normalization — a spaced capture renders the qualifier name
   `" Observes"` (leading space), every annotationQualifiers check
   (TextLayer16:238-257) misses, and the fallback emits a bogus
   ` Observes` qualifier: a NEW corruption the fix itself would
   introduce. The capture is NORMALIZED at the
   parseAnnotation/simpleName seam (strip internal whitespace /
   trim the last segment), and the TextLayer18-site cell pins the
   QUALIFIER OUTCOME for a spaced qualified annotation
   (`@jakarta . enterprise . event . Observes` yields the correct
   family, no bogus qualifier) — not just observer suppression;
   K228 alone (the TextLayer19 type-strip path via
   textSignatureKey/parameter.type()) cannot catch this.
   SIBLING SWEEP (REV 3 round-2 finding 7, six-plus sites, each
   dispositioned BY FACT — fix or explicit exemption receipt, never
   silently omitted):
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
     class as TextLayer19) + the rendering companion above.
   - JavacFrameworkQualifierFamilies:34 (`TEXTUAL_ANNOTATION_NAME`,
     documented as qualifierNames' own textual pattern) → FIX to
     match the TextLayer18 change (they are a pair).
   - SourceMetadataScannerState:23 METHOD annotation arm
     (`@[A-Za-z_][\w.]*`) — different behavior: the return-type
     class absorbs the residue → RECEIPT exempt by fact (verify
     while editing the adjacent T5 line).
   - SourceMetadataScannerRepositoryLayer:198 (`@Query\b`) —
     REV 4 (round-3 finding 9): `@Query\b` also matches
     `@Query\u200C` (U+200C is outside ASCII `\w`, so the `\b`
     fires between `y` and the ignorable) — a T6-CLASS
     ignorable-boundary sibling, not only a T7 strip sibling.
     Disposition BY FACT: check whether the §11.1 receipt covers
     this boundary shape; if not, fix-or-receipt it in T6's
     boundary work, never leave "re-sweep" unresolved.
   REV 5 (round-4 finding 1) — the sweep extends beyond the
   annotation-strip sites to the FULL compact-only
   `@[A-Za-z_][\w.]*` class, each fix-or-exempt receipted BY
   FACT, RED cells for any live manifestation:
   - FrameworkInjectionScanning:498 (`constructorInfos` — the
     SHARED extraction rule the javac shape guard re-applies):
     annotation arm followed by
     `Pattern.quote(file.simpleTypeName())`; a spaced qualified
     annotation (`@jakarta . inject . Inject Bean(…)`, legal
     Java, admitted by the TextLayer09 seam per R13 item D)
     breaks the quoted-name continuation → the constructor's
     annotation block is captured EMPTY (probed pre-fix:
     g1=`<>`, params=`Helper h`; compact control
     g1=`@jakarta.inject.Inject `) → the `@Inject` constructor
     mints no injection point — a false DECLINE, the
     "incomplete scans must be visible" defect class per AGENTS
     → FIX + RED cell asserting the constructor injection FACT
     (absent pre-fix, present post-fix), NOT extraction absence
     (extraction still happens pre-fix). Second-order receipt:
     the empty-block match's `matcher.start()` shifts to the
     space before `Bean`, moving the `ConstructorInfo` offset
     the phantom-site guard consumes; the fix restores it.
   - TextLayer11:31 (`extractConstructors`) — same quoted-name
     continuation; here the constructor is GENUINELY unextracted
     (probed pre-fix: no match at all) → FIX + RED cell
     asserting extraction/the injection fact.
   - State:157 (`INJECT_FIELD`, consumed at
     InjectionMemberScanning:53) — the residue is absorbed into
     the CAPTURED type group (3) (`[\w.$<>?,\[\] ]+` admits dots
     and spaces): the exact TextLayer19 corruption class, NOT
     the State:23 exempt shape (State:23's residue lands in an
     uncaptured region) → FIX + RED cell.
   - ReflectionLayer02:21 (`FIELD_START`) and ReflectionLayer03:23/28
     (shared-declaration patterns) — REV 6 (round-5 finding 1,
     disposition CORRECTED): the declarations are NOT missed —
     the annotation arm's greedy `[\w.]*` backtracks one
     character, so the type capture starts INSIDE the first
     segment: probed, `@jakarta . inject . Inject Helper dep;`
     MATCHES with captured type `a` (compact control: `Helper`)
     — the State:157 captured-group CORRUPTION class, and a
     corrupted type feeding visibleFieldOwners /
     sharedLocalDeclaration can collide with a real short type
     name (false attribution), not merely decline. FIX + RED
     cell; the probe must assert the captured group's VALUE
     equals the declared type, NOT extraction-presence (a
     presence probe would return a false exemption).
   - TextLayer15:23 (`INITIALIZER_FIELD`) — residue absorbed by
     an uncaptured-type class → likely EXEMPT; the exemption
     receipt is owed by fact.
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
    JavacValuesDeclineAuthorityTest:56,
    JavacQualifierDeclineAuthorityTest:57. REV 5 (round-4
    finding 3): TWO former members are ALREADY CORRECT —
    JavacInjectionContractMigrationTest (the `initialFlag`
    save/restore with the CodeRabbit 4724438578 receipt) and
    JavacProxyTargetMigrationTest both implement the exact
    null-safe pattern prescribed here. They are PRECEDENTS
    (like ObserverSignatureKeyFlagStateTest), not defects: the
    buggy family is 18 (+ the 2 thread-named classes), and
    M54's revert target must point at a fixed sibling, never
    already-correct code. Disposition per class BY
    FACT: fix, or receipt "backstop-only — cells restore in
    finally / assert their own flag writes" explicitly. A JVM
    started with `-Dflpth.java.symbolindex=false` loses the operator
    setting after the first `@AfterEach` in any unfixed member — the
    same harm the thread describes. PIN (the C7vvk-style leak
    check): a cell asserting restore returns the INCOMING value
    (unset/false/true alike), run with an incoming "false" to
    reproduce the bug shape. REV 4 (round-3 finding 5) — PIN HOME
    AND NULL-SAFE CLEANUP SPELLED: the pin cell lives in one of the
    FIXED `@Isolated` classes; the planted-"false" re-drive is
    NULL-SAFE per the cited precedent's helper form
    (ObserverSignatureKeyFlagStateTest:161-167: `saved == null ?
    clearProperty : setProperty`), and the class's own restore
    returns the ACTUAL incoming value — the pin cannot clobber an
    incoming "false"/unset to "true" JVM-wide, and cannot NPE in
    the default unset state. Tests-only, no production RED.
    MUTATION (M54): revert one fixed sibling's restore → the leak
    pin reds.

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
- REV 4 (2026-12-15): adversarial plan-review round 3 folded
  (10 actionable, confidence 86 — the loop continues):
  1. (MAJOR) T7: rendering companion added — the TextLayer18/
     QualifierFamilies captures flow into simpleName
     (substring(lastIndexOf('.')+1), no whitespace normalization),
     so a spaced capture would render the qualifier `" Observes"`
     and emit a bogus fallback qualifier: the capture is
     normalized at the parseAnnotation/simpleName seam and the
     TextLayer18-site cell pins the QUALIFIER OUTCOME, not just
     observer suppression (K228 cannot catch this).
  2. (MAJOR) T4: blast radius corrected to THREE call sites (the
     spacedWildcardProducerAdmits:543 arm was missing); K225c
     (spaced-producer spelling) added; the fixture PACKAGE pin
     spelled (compact sibling and ordinary file in the same
     default package — packagePrefixOf comparison).
  3. (MAJOR) T8: sibling sweep added — TextLayer07:172
     (maskAnnotationArguments: dot in the bracket class AND the
     repeated group — same 2^k class, {0,64} caps StackOverflow
     not time) fix-or-probe-receipted; InheritedInjectionKeys:564
     receipted as POLYNOMIAL by a timing probe.
  4. (MAJOR) T8 probe: replaced the 40-dot wall with a GROWTH-CURVE
     probe (k=16/20/24, watchdog-bounded; old ~doubling per +4
     dots, new flat) — the curve is the exponential contrast
     receipt.
  5. (MAJOR) T10: the pin cell's HOME (a fixed @Isolated class)
     and NULL-SAFE cleanup spelled (the precedent's
     saved==null ? clearProperty : setProperty form; the class
     restore returns the actual incoming) — no NPE in the unset
     state, no planted-"false" leak.
  6. (Minor) T1: stale-prose audit added — the set's comment
     (BoundedFrameworkModel:156-165) and the consumer comment
     (InheritedInjectionKeys:1259-1267) re-worded; the shared
     helper's javadoc (:732-737) gains the compact-skip note.
  7. (Minor) T2: K224 replicates the bot's probe-confirmed
     dual-class shape VERBATIM (top-level Bean.java PLUS Outer
     with inner Bean) and asserts the pre-fix facts' ownerType,
     RED-verified by run pre-fix.
  8. (Nit) The T6/T7 shared-vs-inlined discipline sentence added
     (ignorable tail = shared constant; per-segment dotted
     prefix = shape-inlined, terminal-dot requirements differ).
  9. (Nit) T7/RepositoryLayer:198 disposition resolved BY FACT —
     `@Query\b` matches `@Query\u200C` (a T6-class
     ignorable-boundary sibling); fix-or-receipt within T6's
     boundary work, never "re-sweep."
  10. (Nit) Header SHA discipline restated (the plan head is
       this revision's commit; 29a3f624 remains the pushed base).
- REV 5 (2026-12-15): adversarial plan-review round 4 folded
  (4 actionable, confidence 92 — two Majors forced the round):
  1. (MAJOR) T7 sweep extended to the FULL compact-only
     `@[A-Za-z_][\w.]*` class: FrameworkInjectionScanning:498 and
     TextLayer11:31 (quoted-name continuation breaks — silent
     constructor-site unextraction, false declines, the
     incomplete-scan defect class) FIXED with RED cells;
     State:157 INJECT_FIELD (residue absorbed into the CAPTURED
     type group — the TextLayer19 corruption class, not the
     State:23 exempt shape) FIXED with a RED cell;
     ReflectionLayer02:21 / ReflectionLayer03:23/28 fix-or-probe;
     TextLayer15:23 exemption receipt owed.
  2. (MAJOR) T8/TextLayer07:172 disposition CORRECTED — the site
     has NO failing continuation (probed: find() always succeeds
     greedily; 2,000 spaced joins and 3,000 all-fail positions
     both 0 ms), so there is no 2^k failed-match time; the timing
     probe IS the exempt receipt, no fix (the per-segment tail
     would be behavior-affecting on >64-join tight names and the
     bound64/bound65/hostile-9k cells pin the current masking
     mechanism). The InheritedInjectionKeys:564 polynomial
     receipt CONFIRMED by the round-4 probe.
  3. (Minor) T10: JavacInjectionContractMigrationTest and
     JavacProxyTargetMigrationTest are ALREADY CORRECT — moved
     from the buggy family to the precedent list (buggy family
     18 + 2 thread-named); M54's revert target guarded.
  4. (Nit) T8 probe rate restated as MEASURED (19 ms -> 216 ms ->
     3,455 ms at k=16/20/24 — 11-16x per +4 dots, new pattern
     flat at 0 ms); a steeper-than-doubling curve is the expected
     signature.
- REV 6 (2026-12-15): adversarial plan-review round 5 folded
  (3 actionable, confidence 91 — one Major forced the round):
  1. (MAJOR) ReflectionLayer02:21 / ReflectionLayer03:23/28
     disposition CORRECTED by probe — the declarations are NOT
     missed; the greedy [\w.]* gives back one character so the
     type capture starts inside the first segment (probed:
     `@jakarta . inject . Inject Helper dep;` matches with
     captured type `a`) — the State:157 captured-group
     corruption class with false-attribution potential. FIX +
     RED cell; the probe asserts the captured group's VALUE,
     not extraction-presence (a presence probe would return a
     false exemption).
  2. (Minor) FIS:498 pre-fix state split from TL11:31 — probed,
     FIS:498 extracts with a silently-EMPTY annotation block
     (g1=`<>`), so its RED cell asserts the constructor
     injection FACT, not extraction absence; the empty-block
     matcher.start() offset shift (phantom-site guard input)
     receipted. TL11:31 is genuinely unextracted (no match).
  3. (Nit) The dangling T2-cross-reference parenthetical
     replaced with the pin itself: K224 keeps the COMPACT
     `@Inject` spelling (spaced-qualified constructor spellings
     belong to T7's K-cells — K224 runs before T7).
- REV 7 (2026-12-15): adversarial plan-review round 6 folded
  (2 actionable, confidence 93 — one more fold to the zero bar):
  1. (Minor) T9's no-argument-list branch specified — an
     ignorable-tail annotation with NO `(` (e.g.
     `@RequestMapping\u200C String x;`) makes
     argumentCursorPastIgnorables > matcher.end() and the
     literal SPLICE formula THROWS (probed). The branch records
     the NAME ONLY (arguments empty, ignorable nowhere,
     byte-identical to today); K229's matrix gains the no-args
     ignorable-tail arm and the empty-args `()` spelling;
     M52's revert target covers the branch. Reachable the
     moment T9 lands via T6's K227 fixture.
  2. (Nit) T4's release-25 lane citation re-pointed — "K116b"
     was a dangling label (no such cell exists); the real
     compact-sibling precedents are the #266 CR2-4 cells
     (JavacBinaryNameMigrationTest:759-792,
     SpiSuperTypeConsistencyTest:171-220).

## EVIDENCE (2026-12-15, head 8d6a5241)

All ten items delivered. Per-item neighborhood runs in the RED/GREEN
commit messages; the full gates on the head:

- `make adapter-test`: 2,308 tests, ZERO failures (1,975 default —
  up from 1,966 with K223-K232 + their arms — + 1 large-archive + 332
  sootup).
- `make java-lint`: PASS, no findings outside the reviewed baseline
  (one NEW GodClass finding on FrameworkBeanScanning from the T3
  short-circuit — suppressed at class level with the receipt
  precedent, commit 8d6a5241).
- `make adapter-coverage`: PASS — all JaCoCo coverage checks met
  (the 85% line floor, ManualAnalysisMain excluded, java25 execution
  appended under the digest-pinned JDK 25).

Commit trail: RED_223 d81f7130 / GREEN_223 483aaf6e (M47 killed) /
RED_224 1fb1ea56 / GREEN_224 a692b417 (M48) / REFACTOR_230 f8bd2462
(K230 pre/post identity probe) / RED_225 41e38653 / GREEN_225
6d0a15a8 (M49) / RED_226 ebe0c456 / GREEN_226 1e34adbd (M50) /
RED_227 594efe6f / GREEN_227 67bcc680 (M51) / REFACTOR_218 00c482e7
(growth-curve probe 18ms->3,201ms vs flat 0ms; TextLayer07:172 probed
exempt; IIK:564 probed polynomial) / RED_229 dd391304 / GREEN_229
4ae22e57 (M52 — the kill run doubled as the final-shape RED proof:
default path /x instead of /api/x) / RED_231 836b7ca9 / GREEN_231
bbe54fbd (M54; 20 test classes; the pin's first draft's own leak
probe-observed and fixed in-cell) / RED_228 f22274c4 / GREEN_228
a600a78f (M53; the stash run proved K228+K232a RED against the
pre-fix tree).

Probe receipts (run, never inspection): the T2 endsWith boundary
(K224), the T6 seam-vs-shadow divergence (U+200C both ignorable and
identifier-part), the T8 growth curve, the T8 sibling exemptions
(TextLayer07:172 no failing continuation; IIK:564 flat through k=32),
the T9 no-args branch (StringIndexOutOfBoundsException on the literal
splice), the T10 pin leak (the @BeforeEach write hides the true
incoming), the T7 captured-value corruptions (ReflectionLayer `a',
State:157 `. inject . Inject Helper', FIS:498 empty block).
