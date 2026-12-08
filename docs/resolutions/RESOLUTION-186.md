# RESOLUTION-186 — same-package String shadowing in the classic main gate

Issue #186 (from #165 appendix D Residuals). Branch
`openchamber/issue-186-string-shadow`, plan `docs/plans/PLAN-186.md`
(2 session-dispatched adversarial plan review rounds, all findings
folded; r2 verdict "ships if folded", doc-only findings).

## What changed

1. **`FrameworkMainMethodScanning.samePackageDeclaresTopLevelString`**
   (new arm of `resolvesToJavaLangString`, issue #186's suggested
   route): scans the OTHER selected files of the same package
   (blank==blank unnamed-package equality included) for an UNENCLOSED
   `TypeInfo` named `String` of any declaration kind
   (class/interface/record/enum). JLS 6.4.1/6.5: a same-package
   top-level type in another compilation unit beats the implicit
   java.lang on-demand import, so `public static void main(String[]
   args)` whose `String` is the same-package type is NOT launchable
   (javac-probed under the pinned Temurin 25.0.5.1+2: "Main method not
   found").
2. **Placement**: AFTER the single-type-import branch — a canonical
   `import java.lang.String;` beats the same-package type (javac-probed:
   exit 0), the mirror image of j21 where the stronger same-CU shadow
   beats the import. The existing arms and their order are untouched.
3. **Deliberate divergence from the established pattern**: the
   `resolveContractType` same-package arm filters by
   `simpleTypeName` (the file's FIRST top-level type) — insufficient
   here, because a secondary top-level `enum String` in a
   `Holder.java` whose first type is Holder shadows identically
   (review r1 finding 1, javac-probed; pinned by j28e). The candidate
   scan iterates `typeDeclarations` and keeps unenclosed TypeInfos.

## Cells (FrameworkEntrypointFactsTest)

- **j28** (RED→GREEN): top-level same-package `demo.String` + classic
  main, no single-type import, with the LEGAL `other.String` +
  `import other.*;` complement in the fixture (JLS 6.5: same-package
  beats on-demand; javac-probed, it compiles — so the arm, not the
  compiler, is what declines) ⇒ no entrypoint fact at any mechanism
  (release 25, guard-free: the classic decline is lexical and the
  launch arm's descriptor truth rejects `demo.String[]`).
- **j28b** (PIN): canonical `import java.lang.String;` +
  same-package String ⇒ the classic fact EMITS (import precedence).
- **j28c** (PIN): a String nested in a same-package type is not in
  scope; a same-package type named something else is irrelevant ⇒
  EMITS.
- **j28e** (RED→GREEN): secondary top-level `enum String` ⇒ declines
  (kills the simpleTypeName pattern-copy mutant; pins the enum kind).
- **j28f** (RED→GREEN): compact receiver + no-package `String.java`
  (unnamed package) ⇒ declines. Runs at release 25, not the plan's
  17: compact-file scanning is release-25-gated in the scanner —
  deviation documented in the RED commit and the cell javadoc.
- **j28g** (CodeRabbit PR #189 round 1, RED→GREEN): a compact unit's
  member String AND a compact String.java's implicit-class-String do
  not shadow a sibling CU's classic main ⇒ the CLASSIC fact emits (the
  assertion pins the rule, not just the count — pre-fix the launch arm
  mis-attributed the fact).
- j20–j27 all stay green (the gate is shared).

## Recorded alongside (no fix)

- A single-static-import of a static FIELD named `String` also declines
  (textual type/field indistinguishability) — the safe direction;
  documented on `singleStaticImportNamesString` since #165 appendix D.
- A local `class String {}` declared inside the main's own body
  over-declines (the pre-existing #165 declaration-site check treats it
  as shadowing, though JLS 6.3 scopes a local class to the block, which
  the parameter site precedes — javac launches such a main): safe
  direction, pre-existing, untouched by this change (change-review
  finding 3).

## Residuals

- Same-package String in a file OUTSIDE the selected scan set (the
  TextLayer21 same-package arm's existing `files()` boundary).
- Pure on-demand ambiguity over-emission (review r2 finding 2,
  javac-probed illegal input): `import other.*;` supplying String with
  NO same-package String and no single-type import is a javac
  "reference to String is ambiguous" error, yet the gate emits the
  classic fact — another manifestation of the appendix D cell 3b
  illegal-input over-emission class; the same-package arm is not at
  fault.
- Two same-package CUs each declaring a top-level String (javac
  duplicate-class error): the gate declines — safe direction.
- Kind coverage: the arm matches any declaration kind through the
  shared `TYPE_DECLARATION` pattern (class/interface/record/enum/
  @interface); class (j28/j28f) and enum (j28e) are pinned, interface
  and record are covered by the same mechanism but not separately
  pinned (change-review finding 1).
- Blank==blank package equality folds a same-package file whose
  package statement failed to parse into the unnamed package,
  over-declining an unnamed-package main it shadows: safe direction
  (change-review finding 2).
- Multi-level inheritance outside the lexical machinery's followed set
  (unchanged, FLPATH-5124).

## Counter hygiene (fold-in): MOOT

The issue asked to set the Makefile adapter-test floor from 1293 to the
true count. PR #185 (merged after the issue was filed) removed
SurefireTestCounter entirely at the owner's direction — the
adapter-coverage lane (85% line floor) is the only test-adequacy
regression gate, and nothing on this head records 1293. The java25-e2e
lane's exact-count guard (`--expected-tests 6`) is untouched (no @Test
added to or removed from Java25EndToEndTest).

## TDD

RED_186_01 (58a86a9: j28/j28e/j28f failing on the fabricated
`jvm-main-entrypoint` fact; j28b/j28c pins green) → GREEN_186_01
(c007f15).

## Reviews

- Plan: 2 session-dispatched adversarial rounds (Engram-grounded), all
  findings folded (PLAN_186_02/PLAN_186_03).
- Change: 1 session-dispatched adversarial round (Engram-grounded),
  verdict SHIP — 5 NITs, none gating; findings 1-3 folded below and
  here, finding 4 (probe-receipt naming for the copied enclosure
  arithmetic — substantively met by j28c/j28e exercising both boundary
  outcomes end-to-end) and finding 5 (O(mains × files) scan cost,
  matching the established resolveContractType pattern) dispositioned
  as no-action.
- **CodeRabbit PR #189 round 1 (1 Minor, functional)**: a compact
  source file's textual types are MEMBERS of its implicitly declared
  class, not top-level package types — the same-package arm treated a
  compact Holder.java's member `class String {}` as a package-level
  shadow and declined a sibling App.java's launchable classic main
  (which the launch arm then mis-attributed as
  `jvm-launch-protocol-entrypoint` instead of the classic rule).
  FIXED: compact units are skipped entirely by the arm
  (`isCompactUnit`, the TextLayer07 routing conditions replicated
  exactly). The suggested blanket skip was probe-verified SAFE in the
  mirror direction too: a compact String.java whose IMPLICIT class is
  named String does not shadow a sibling CU (javac-probed, exit 0), so
  no per-shape carve-out was needed. TDD: RED_186_02 (7c7abb6, j28g —
  the assertion pins the CLASSIC rule specifically because a size-only
  assertion is vacuous when the launch arm substitutes its fact) →
  GREEN_186_02 (906b9b44). j28g carries both shapes in one fixture.

## Gates

Receipts (initial run at REFACTOR_186_01 head 0b86603 and re-run at
GREEN_186_02 head 906b9b44 after the CodeRabbit round-1 fix, 2026-12-07/08,
target/ cleaned first):

- `make adapter-test` under the pinned Temurin 17.0.21.1: BUILD
  SUCCESS, zero failures across the three lanes — initial 1178 + 1 +
  190 = 1369; after j28g, 1179 + 1 + 190 = 1370 (no SurefireTestCounter
  total to quote, #185; the per-lane "Tests run" lines are the count
  evidence).
- `make java-lint` under the pinned Temurin 17.0.21.1
  (JDK_BOOTSTRAP=/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2/
  Contents/Home): PASS, PMD new findings 0 (both runs). The reported
  "resolved baseline findings: 1" is PRE-EXISTING on main (validated
  against the pre-change PMD report: new=0, resolved=1, PASS) — a
  stale baseline entry, untouched here. The new method initially
  crossed the CognitiveComplexity threshold (20, the exact boundary)
  and was split into helpers at REFACTOR_186_01 per AGENTS
  PMD-placement discipline.
- `make adapter-coverage`: business-logic line coverage 13387/15410
  (86.8722%) at the initial head; 13393/15416 (86.8773%) after j28g —
  both ≥ floor 85.0.
- `make validator-test`: green (tests=3, failures=0, errors=0).
