# PLAN-243-CR3-R15 — the ten CodeRabbit round-15 full-review threads

Branch `issue-243-heavy-lifts-v2` (a7ffbc00, the plan head; 29a3f624 pushed, CI green). All ten
threads are Minor Quick-wins on the round-13/14 seams. The same
standing loop applies (plan review > 90, RED-first, gates, impl
review > 90, push, inline receipts, no thread resolution without
authorization).

## Item order (dependency-driven; each item RED → GREEN unless marked)

1. **T1 (4935586322)** — exclude producer candidates from the
   inactive-child set. A producer row's `candidateType` is its
   RETURN type, so an inactive `Factory#make()` returning `Child`
   poisons the class-witness set and drops the ACTIVE class Child's
   witness (the false-decline). FIX: filter `!candidate.producer()`
   in the set build (the bot's diff). RED (K223): an active class
   Child row + an inactive producer row returning Child → the
   inherited fact stays (pre-fix lost); the inactive-class-row
   control keeps the removal.
2. **T2 (4935586388)** — exclude QUALIFIED constructor receivers
   (`Outer.this`) from the count and fact loop. The R13 receipted
   this as the fact-side residual; the bot now requires the fix.
   FIX: extend `receiverFreeParameters` to drop a first-position
   parameter whose name is `this` OR ends in `.this` (the JLS 8.8.1
   qualified form; the shape guard's own predicate,
   JavacInjectionTypeShapes:78). RED (K224): the bot's shape
   `@Inject Bean(Outer Outer.this, Helper h)` → one fact, helper at
   index 0 (pre-fix two facts, h at 1). Control: receiver-free
   constructors unchanged; the bare-`this` K216 cell stays green.
   Boundary probe receipt required per AGENTS: `"this".endsWith(".this")`
   is FALSE (no overlap — the bare predicate must stay a DISJUNCT);
   pin by a unit probe. JAVADOC REPS: the two load-bearing residuals
   receipted at BoundedFrameworkModel:283-288 and
   InheritedInjectionKeys:1433-1437 become FALSE after this fix —
   both re-worded (the qualified receiver is now EXCLUDED; no
   fact-side receiver residual remains).
3. **T3 (4935586401)** — the @Produces occurrence short-circuit
   (perf). Reuse the masked occurrences: none → return false;
   qualified canonical → true; import/namesake arbitration only for
   a simple occurrence. REV 2 disposition (round-1 finding 5): my
   walk says the behavior window is EMPTY (empty-occurrence → the
   final admit is false either way via cdiProducerAnnotation;
   qualified-canonical is immune to every skipped conjunct at
   FrameworkBeanScanning:444-450) — PROBE-RECEIPT the identity by a
   scratch equivalence run over the K220/K209p/K209p2 producer
   fixtures (the pre/post witness+admit outputs byte-identical) and
   land as REFACTOR under the green suite. If the probe finds ANY
   divergence, the divergent shape gets a RED cell before the
   reorder lands (a naive early-true on qualified-canonical +
   foreign-single-type would fabricate producer evidence).
4. **T4 (4935586411)** — exclude compact source units from the
   package-level namesake scan (samePackageTopLevelTypeNamesake's
   walk): a compact sibling's members belong to the implicit class,
   never package scope (the #284 CR2-4 precedent —
   CompactSourceFileDetection.isCompactUnit). RED (K225): a Java-25
   compact sibling App.java declaring `@interface Inject` + an
   ordinary bean with the wildcard → the bean's fact stays (pre-fix
   the false veto); the ordinary-sibling-namesake control (K207-era)
   keeps the veto. NOTE: compact-unit cells need the release-25
   lane (the K116b/compact precedent shapes) — the cell runs
   javaRelease(25).
5. **T5 (4935586428)** — the METHOD pattern's `throws ` literal:
   accept any Java whitespace after `throws` (`throws\s+`). RED
   (K226): a child override `void init(Helper h) throws\n
   RuntimeException {` suppresses the base initializer (pre-fix the
   split-line child is unextracted and the base rides CERTAIN — the
   bot's step-by-step); the one-line control unchanged. REV 2
   (round-1 finding 4): the K226 matrix ADDS the tab spelling
   (`throws	RuntimeException`) and CRLF — the old literal missed
   them too, same cell. RESIDUAL DISPOSITION (the bot's own stated
   residual, the receiverDropped precedent at
   InheritedInjectionKeys:1410-1437): ANY declaration the extractor
   still misses reads as certain absence in classifyRetention — a
   false CERTAIN retention, the false-DEFINITE class. The
   `throws\s+` fix closes the whitespace family ONLY; every other
   extractor miss (contrived shapes beyond the METHOD pattern's
   grammar) remains the DECLINE-direction documented residual,
   follow-up scope (a per-declaration extractor-parity guard is
   heavy-lift work beyond this round).
6. **T6 (4935586439)** — the @Observes shadow rejection must use
   the same occurrence boundary as canonical admission: a suffixed
   `@Observes<U+200C>` under an inherited namesake must stay
   rejected (the ignorable-tail normalization now ADMITS it through
   the shadow-blind scan). FIX: the shadow-rejection path
   (simpleObservesBlanked's scan) applies the same ignorable-
   tolerant boundary so the namesake rejection sees the occurrence.
   RED (K227): the K190b shape + the U+200C suffix → no entrypoint
   (pre-fix the false entrypoint emits); the qualified positive
   control stays.
7. **T7 (4935586449)** — spaced annotation residue in observer
   TEXT keys: `@jakarta . enterprise . event . Observes String e`
   leaves `. enterprise . event . Observes String` as the parameter
   TYPE (the parameter cleaner strips only `@jakarta`), so the text
   key never matches the child's override. FIX (REV 2, round-1
   findings 1+2): the strip pattern uses T8's PER-SEGMENT LINEAR
   form — `@[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*` — NEVER the
   bot's suggested `[\w.]*` form (it re-introduces the T8
   backtracking class on a HOTTER path; T8 lands FIRST, T7 rides
   its form). SIBLING SWEEP (round-1 finding 2): the compact-only
   strip class exists at FOUR sites — TextLayer19:182 (the thread's
   site), TextLayer12:23 (returnType — feeds the producer
   candidateType; the same residue corrupts producer return types),
   TextLayer02:98 (parameterType — feeds the javac-descriptor repair
   paths), JavacTypeParameterClause:103 — ALL FOUR fixed in this
   item (the class-closure rule) or receipted exempt (read each by
   fact: any site feeding a type/name comparison must be fixed).
   RED (K228): the bot's shape index-off → the child override
   suppresses the base observer (pre-fix the false inherited
   entrypoint).
8. **T8 (4935586465)** — the dotted-prefix regex backtracking:
   `[\w.]*` and the repeated `\s*\.\s*[\w$][\w.]*` both match dots
   → 2^k splits on a rejected k-dot annotation. FIX: the bot's
   per-segment form `[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*\s*\.\s*`
   (each dot one owner; empty segments `a..b` rejected — illegal
   Java anyway). REFACTOR (behavior-identical on all legal names);
   the K218/K219 cells pin; a scratch probe receipts the
   backtracking collapse (a 40-dot REJECTED shape — the tail not the
   name, e.g. `@a.a.….a.$X` — completes in bounded time; the
   backtracking fires on the failing match, not an accepted one).
9. **T9 (4935586479)** — the argument cursor after an ignorable
   suffix: `matcher.end()` stops before the U+200C, so
   `("/x")` is skipped and empty arguments recorded. FIX (REV 2,
   round-1 finding 3 — the naive separate-cursor breaks the
   identity invariant: the recorded source spans name AND
   arguments, and annotationType does NOT strip ignorables, so the
   U+200C would survive inside `RequestMapping\u200C` and every
   canonical comparison false-declines): the recording SPLICES —
   `substring(start, matcher.end())` (the clean name) +
   `substring(argumentCursorPastIgnorables, end)` (the arguments
   onward) — so the recorded source carries the ignorable NOWHERE;
   alternatively extend annotationType with the ignorable strip and
   sweep its consumers (heavier). The SPLICE is the plan's chosen
   form. RED (K229): a Spring `@RequestMapping<U+200C>("/x")`-shaped
   cell pins the argument capture AND the clean identity (the
   K201y family precedent).
10. **T10 (4935586493)** — the index-off test class's restore():
    save the previous property value; restore it (clear only if
    initially absent). SIBLING SWEEP (round-1 finding 6):
    Jep512LaunchProtocolFlagOffTest:37-45 carries the IDENTICAL bug
    — both classes fixed (the save/restore precedent:
    ObserverSignatureKeyFlagStateTest:77-97). PIN (round-1 finding
    9): the C7vvk-style leak check — a cell asserting restore
    returns the INCOMING value (unset/false/true alike), run with
    an incoming "false" to reproduce the bug shape; tests-only, no
    production RED.

## Gates/loop

Per AGENTS the sequence runs after every item: the per-item
`make adapter-test` + `make java-lint` runs are recorded in the
EVIDENCE head (the standing R13/R14 cadence receipt — the
targeted-neighborhood runs per item commit plus the full sequence
on the head; adapter-coverage on the head). Plan-review loop > 90
BEFORE implementation; impl review > 90 after; push; inline
receipts on all ten threads; never resolve without authorization.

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
