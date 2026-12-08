# PLAN-186 — Classic-arm String lookalike residual: same-package shadowing

Issue #186 (from #165 appendix D Residuals; PR #177). This plan closes
the last open cell of the classic arm's String shadow space, plus the
fold-in counter-hygiene item (dispositioned MOOT — see below).

## Control objectives

The adapter's accuracy contract is the load-bearing control: a false
DEFINITE `jvm-main-entrypoint` fact fabricates a reachability root that
does not exist, which corrupts every downstream FedRAMP (CM-8 /
inventory attribution), SOC2 (change-management evidence), and OWASP
ASVS V1/V5 (verifiable supply-chain and architecture evidence) consumer
of the call graph. The decline direction (abstention) is always safe.
This change removes one fabrication class; it adds no new fact emission.

## The residual

A same-package type named `String` declared in ANOTHER compilation unit,
with no explicit import, shadows `java.lang.String` at a classic main's
parameter site (JLS 6.4.1: same-package types beat the implicit
java.lang on-demand import, which never shadows anything). The classic
arm currently emits `jvm-main-entrypoint` for such a main — a false
root.

## Probe receipts (pinned Temurin 25.0.5.1+2, scratch dir, 2026-12-07)

| Shape | Launcher | Gate must |
|---|---|---|
| `demo/String.java` top-level `public class String {}` + `demo/App.java` classic main, no import | "Main method not found", exit 1 | decline |
| Same + `import java.lang.String;` in the main's file | launchable, exit 0 | emit |
| `demo/Holder.java` with only a NESTED `class String {}` (no top-level String anywhere), classic main in sibling CU | launchable, exit 0 | emit |
| Same-package type named something else | launchable | emit |

The second row is the JLS 6.4.1 precedence pin: a single-type import
shadows same-package top-level types, so the canonical import RESCUES
the main — the same-package arm must sit AFTER the import branch, never
before it (mirror image of j21, where the stronger same-CU shadow beats
the import).

## Design

`FrameworkMainMethodScanning.resolvesToJavaLangString` gains one arm,
between the existing `imported` non-empty branch and the final
`return true` (i.e. it fires only when no single-type import named
String exists):

- **Same-package top-level String over `files()`** (the
  `resolveContractType` same-package arm in SourceMetadataScannerTextLayer21
  is the established pattern): any OTHER selected file in the same
  package that declares a TOP-LEVEL type named `String` (a TypeInfo not
  enclosed by any other declared type in that file — nested String in a
  sibling CU's type is NOT in scope, the cross-file j21b/j27 analogue).
  Only top-level types of the package's CUs are in scope per JLS 6.5;
  the same-file case is already declined by
  `stringShadowedAtDeclarationSite` (j26), so the declaring file itself
  is excluded from the scan for clarity, not for correctness.

The existing arms and their order are untouched: qualified spelling →
method type parameter → single-static-import → declaration-site shadow
→ single-type import → **same-package (new)** → implicit java.lang.

## Cells (FrameworkEntrypointFactsTest, j-series continuation)

- **j28** (the residual): `demo/String.java` + `demo/App.java` classic
  main, no import ⇒ no `jvm-main-entrypoint` fact. RED.
- **j28b** (import-precedence interaction): same fixture plus
  `import java.lang.String;` in App ⇒ the classic fact EMITS (probe exit
  0; JLS 6.4.1 single-type import beats same-package). RED (today's
  code already emits here — this cell PINS the ordering so the new arm
  cannot be mis-placed before the import branch; verified green
  pre-change and must stay green post-change).
- **j28c** (nesting complement): `demo/Holder.java` with a nested
  `class String {}` and NO top-level String in the package ⇒ the
  classic fact EMITS (probe exit 0). PIN (green pre- and post-change;
  kills a file-wide "any String in any same-package file" mutant).
- **j28d** (name complement): same-package `demo/Other.java` (no String
  at all) ⇒ emits. Folded into j28c's fixture to keep the cell count
  down (one scan, one assertion set) — the issue's "named something
  else" pin.

All j20–j27 cells stay green (the gate is shared; j21's
canonical-import-rescues pin is the ordering hazard and j28b is its
same-package mirror).

## Recorded alongside (no fix)

A single-static-import of a static FIELD named `String` also declines
(textual type/field indistinguishability) — already documented on
`singleStaticImportNamesString`; safe direction; restated in
RESOLUTION-186.

## Residuals after this change

- Same-package String declared in a file OUTSIDE the selected scan set
  (the TextLayer21 same-package arm's existing boundary — bounded to
  `files()`).
- The static-field single-static-import over-approximation (above).
- Multi-level inheritance outside the lexical machinery's followed set
  (unchanged, FLPATH-5124).

## Counter hygiene (fold-in): MOOT

The issue asks to set the Makefile adapter-test floor from 1293 to the
true measured count. PR #185 (merged after this issue was filed)
REMOVED SurefireTestCounter entirely at the owner's direction — the
coverage lane (85% line floor) is the only test-adequacy regression
gate, and `make adapter-test` is now just the surefire run (zero
failures is the pass condition). Nothing on this head records 1293; the
java25-e2e lane's exact-count guard (`--expected-tests 6`) is untouched
by this change (no @Test added to or removed from Java25EndToEndTest).
Disposition: nothing to do; recorded in RESOLUTION-186.

## TDD and gates

- RED_186_01: j28 failing (plus j28b/j28c/j28d pins, verified
  green pre-change where they pin current behavior).
- GREEN_186_01: the same-package arm, minimal.
- EVIDENCE_186_01: `make adapter-test` (zero failures, all three lanes),
  `make java-lint` under JDK_BOOTSTRAP=
  /Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2/Contents/Home,
  `make adapter-coverage` (floor 85.0 must hold — the new arm and cells
  are inside the measured denominator), `make validator-test`.
- Coverage: the new helper is fully exercised by j28 (true branch,
  top-level hit), j28c (nested hit, enclosed branch), j28b (import
  short-circuit), j28d (package-complement loop iterations); the
  business-level behavior is the decline/emit contract, not line
  coverage for its own sake.
- Review: session-dispatched adversarial plan review and change review
  (Engram-grounded) per the owner's workflow; CodeRabbit on the PR,
  findings dispositioned with commit-anchored receipts; PR stays lean
  (≈4 files: gate, test, plan, resolution).

## Confidence

0.86 — the residual is javac-probed (both directions), the fix route is
the issue's own suggestion plus an established codebase pattern, and
the cell matrix is derived from JLS 6.4.1/6.5 precedence with the
precedence hazard (import rescues) explicitly pinned. Residual risk:
interaction with the release-25 launch-protocol arm (none expected —
the index arm has its own javac shape truth) and PMD placement pressure
on the growing gate class.
