# PLAN-243-CR3-R15 — the ten CodeRabbit round-14 full-review threads

Branch `issue-243-heavy-lifts-v2` (29a3f624, pushed; CI green). All ten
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
   parameter whose name ends in `.this` (the JLS 8.8.1 qualified
   form; the bare-`this` predicate stays). RED (K224): a witnessed
   base with an `Outer.this` receiver constructor... wait — the
   receiver sits on a CONSTRUCTOR (the bean's own ctor), not the
   witnessed base; the bot's shape: `@Inject Bean(Outer Outer.this,
   Helper h)` → one fact, helper at index 0 (pre-fix two facts, h at
   1). Control: receiver-free constructors unchanged.
3. **T3 (4935586401)** — the @Produces occurrence short-circuit
   (perf). Reuse the masked occurrences: none → return false;
   qualified canonical → true; import/namesake arbitration only for
   a simple occurrence. REFACTOR-shaped but with a behavior window
   (the arbitration order changes) — land as GREEN with the existing
   K220/K209p producer cells as the pin plus a no-@Produces perf
   note; no RED (a pure gating reorder the green suite pins).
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
   bot's step-by-step); the one-line control unchanged.
6. **T6 (4935586439)** — the @Observes shadow rejection must use
   the same occurrence boundary as canonical admission: a suffixed
   `@Observes<U+200C>` under an inherited namesake must stay
   rejected (the ignorable-tail normalization now ADMI TS it through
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
   key never matches the child's override. FIX: the parameter
   cleaning normalizes spaced qualified annotations (the
   annotationType normalization composed into the parameter type
   strip — strip the WHOLE qualified annotation, whitespace-
   tolerant). RED (K228): the bot's shape index-off → the child
   override suppresses the base observer (pre-fix the false
   inherited entrypoint).
8. **T8 (4935586465)** — the dotted-prefix regex backtracking:
   `[\w.]*` and the repeated `\s*\.\s*[\w$][\w.]*` both match dots
   → 2^k splits on a rejected k-dot annotation. FIX: the bot's
   per-segment form `[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*\s*\.\s*`
   (each dot one owner; empty segments `a..b` rejected — illegal
   Java anyway). REFACTOR (behavior-identical on all legal names);
   the K218/K219 cells pin; a scratch probe receipts the
   backtracking collapse (a 40-dot annotation completes fast).
9. **T9 (4935586479)** — the argument cursor after an ignorable
   suffix: `matcher.end()` stops before the U+200C, so
   `("/x")` is skipped and empty arguments recorded. FIX: advance
   the argument cursor past the ignorable run WITHOUT recording it
   in the name (keep the zero-width tail for the NAME; a separate
   cursor for the ARGUMENT scan). RED (K229): a Spring
   `@RequestMapping<U+200C>("/x")`-shaped cell pins the argument
   capture (the K201y family precedent).
10. **T10 (4935586493)** — the index-off test class's restore():
    save the previous property value; restore it (clear only if
    initially absent). Tests-only, no RED (a harness-hygiene fix);
    the existing K211o cells pass either way.

## Gates/loop

Full gates after the batch (the standing cadence receipt); the
EVIDENCE head carries the sequence. Plan-review loop > 90 BEFORE
implementation; impl review > 90 after; push; inline receipts on
all ten threads; never resolve without authorization.

## Revision log

- REV 1 (2026-12-15): consolidated from the ten bot round-14
  full-review thread bodies (fetched by ID, full text) and the
  29a3f624 seam reads.
