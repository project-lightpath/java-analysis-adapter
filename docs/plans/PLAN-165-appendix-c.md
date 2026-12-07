# PLAN-165 appendix C — CodeRabbit round 6: boundary probes of the offset discriminator

Four findings against 163d2e4. Disposition (each probed under the pinned
Temurin 25.0.5.1+2 before any change):

## Finding 1 (4827954797) — CONFIRMED, FIXED

A comment containing `@` before a declaration shifts the textual method
line (the annotation-position heuristic reads raw source:
`void main() {} // @note` gives the NEXT declaration line 1). The
line-span correlation then matched the wrong member and the `main(int[])`
declaration EMITTED a fact with `["void main()"]` evidence — reproduced
pre-fix (two identical facts).

**Fix**: the correlation identity becomes the OFFSET WINDOW — the member
whose start offset lies in [textual match start, textual match end).
The window contains exactly the declaration's own header tokens (the
anchor is structurally <= the declaration's first token, where javac
starts the member; the match end is the body brace or semicolon), so no
declaration can borrow another's shape and the corruptible textual LINE
is no longer consulted at all. The appendix-B min-offset and arity
branches remain as defensive-only disambiguation. The line-span filter
(`positionContains`) is removed. Pinned by
`j18CommentAtShiftedLineDoesNotBorrowSiblingShape` (RED pre-fix: 2 facts;
post-fix: exactly 1).

## Finding 2 (4827954813) — NOT REPRODUCED; STRUCTURALLY CLOSED

Claim: an annotation on the line before two same-line mains makes the
METHOD pattern start AFTER the annotation, dropping the annotated member
and selecting the sibling. Probed in three variants (plain `@Deprecated`,
`@SuppressWarnings("x")`, `@SuppressWarnings({"a","b"})`, plus a same-line
placement): every variant correlates correctly (the annotated declaration
declines on its own shape, the sibling emits). The premise contradicts
the regex's leftmost-match property: the METHOD pattern anchors at or
before the annotation and consumes it. Additionally, the appendix-C
offset window makes the claimed mis-attribution structurally impossible:
a sibling member cannot start inside another declaration's header window
(it starts after that declaration's body brace, which is the window's
end), so any window mismatch DECLINES rather than borrowing. Adjudicated
with probe receipts.

## Finding 3 (4827954829) — CONFIRMED, FIXED

A compact source file with a member interface extending a Spring Data
contract (`interface Helper extends CrudRepository {}` + `void main()`)
fabricated a full repository for the IMPLICIT class: `typeHeader(file)`
read the member type's header as the implicit class's header (the compact
routing's fabricated `typeDeclarationStart=0` + the first body brace),
`springRepositoryContracts` accepted it, and the model emitted 13+
`generated_implementation`/`delegated_implementation` facts for `Rich#…`
(including `Rich#main()` as a derived query). Reproduced pre-fix.

**Fix**: `typeHeader` resolves the declaration by NAME through
`typeDeclaration(file, typeName)` — for a normal file identical to the
old fast path (the file's type is a real declaration), for a compact file
the implicit class has no declaration, so the header is `""` and every
header-driven scan declines for it. Pinned by
`j19CompactMemberInterfaceDoesNotFabricateRepository` (RED pre-fix: the
full fabricated repository; post-fix: zero `Rich#` repository facts on
every runtime, the launch-protocol root still emitting on a 25+ runtime —
the J10 dual-sided contract).

## Finding 4 (review summary, no inline thread) — CONFIRMED, FIXED

The classic arm's `String[]` parameter check is textual, so a lookalike
`String` emits a classic `jvm-main-entrypoint` fact for a parameter that
is NOT `java.lang.String[]` (not launchable). Reachable shapes (probed
RED): an explicit single-type import (`import demo.String;` +
`public static void main(String[] args)` in a compact file — newly
reachable since the #165 crash fix made compact files scannable) and a
same-file declared type named `String` (JLS 6.4.1: both beat the implicit
java.lang on-demand import).

**Fix**: `isClassicMain` now applies the established lookalike discipline
to the simple `String` spelling: the qualified `java.lang.String`
spelling stays self-identifying; an explicit single-type import must be
the canonical `java.lang.String` (any other, or an ambiguous set,
declines); with no explicit import, a same-file declared type named
`String` shadows and declines. Same-package shadowing is a recorded
residual (the annotation lookalike discipline's residual class). Pinned
by `j20LookalikeStringClassicMainDeclines` (RED pre-fix: two classic
facts; post-fix: none, and the no-arg launch-protocol main still emits on
a 25+ runtime).

## Gates

adapter-test (counter 1324 + 2 new cells = 1326, verified at gate),
java-lint on the 17 pin, java25-e2e 6/6, validator-test. j18/j19 written
RED-first (both failed against 163d2e4).

## Round 7 follow-ups (two findings against the j20 gate + finding 2's
clarified fixture)

- **Finding 5 (4828876355) — CONFIRMED, FIXED**: a canonical
  `import java.lang.String;` does not rescue a shadowed member type —
  in a compact file, `class String {}` (a member of the implicit class)
  shadows the import, so the unenclosed classic main's parameter is
  `Compact.String[]`. The shadow check now runs BEFORE the import
  acceptance. Pinned by `j21CanonicalImportDoesNotRescueShadowedMemberString`.
- **Finding 6 (4828876380) — CONFIRMED, FIXED**: the shadow check was
  file-wide and false-declined a SIBLING type's nested String
  (`class Other { class String {} }` is not visible at `App.main`,
  compiler-verified). The check is now scoped to the declaration site
  (JLS 6.3/6.4.1): a type enclosing the declaration; a MEMBER type of
  any enclosing type (a sibling nested String of the declaring type
  shadows); or a top-level type of the unit (in a compact file, an
  implicit-class member). A member of a sibling nested type, or of a
  member (`Inner.String`), is not in scope. Pinned by
  `j21bSiblingNestedStringDoesNotShadow` (the classic fact restored).
- **Finding 2 fixture (`@$A`, 4828767189) — VERIFIED**: the METHOD regex
  cannot consume an annotation name starting with `$` (its annotation
  group is `[A-Za-z_]`), so the anchor lands after the annotation. At
  the current head the exact fixture (`@interface $A {}` +
  `@$A`-annotated same-line pair) yields exactly ONE fact: the `int[]`
  declaration declines (its member starts before the anchor, outside the
  window; the sibling cannot start inside another declaration's header
  window), the `String[]` declaration emits. No borrowing — the safe
  direction, empirically confirmed end-to-end.
