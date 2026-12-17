# PLAN-300 — 243-A: Parser/annotation-name layer (whitespace-qualified annotation names + text-layer hardening)

Fresh TDD build off `main` @ 293b085b (owner ruling 2026-12-17). Nothing
is transplanted from #280/#309. The behavior inventory in issue #300 is
the contract; the file list below was discovered on main.

## 1. Contract (from issue #300, binding)

1. A WHITESPACE-QUALIFIED annotation name
   (`@jakarta . enterprise . context . ApplicationScoped` — legal Java,
   JLS 3.5 token separation + JLS 6.5.2 qualified names) parses,
   correlates, and decline-matches exactly like the compact spelling —
   across the occurrence matcher, the parameter strippers, and every
   composed pattern that consumes the shared qualified-name fragment.
2. Annotation-name boundaries are JAVA IDENTIFIER boundaries: `$` is an
   identifier part (`@Vetoed$Other` is a different annotation; never
   inner-match), a trailing `.` is a qualified continuation
   (`@demo.Vetoed.Other` never inner-matches `Vetoed`).
3. The argument cursor advances past identifier-ignorables after a
   matched name; `@RequestMapping ()` behaves like `@RequestMapping()`;
   the name-only form records no parentheses.
4. Constructor extraction accepts every whitespace spelling after
   `throws` (newline/tab/CRLF matrix); the javac-mirror half correlates
   the spaced qualified form through per-segment capture.
5. Parameter types split on tabs, tolerate `final`, and carry array
   dimensions through the key machinery.
6. Stack safety: every repeated regex segment group is BOUNDED
   (the `{1,127}` INJECT_FIELD precedent); an adversarial
   ~4000-segment qualified name completes the scan (SOE out of
   `analyze()` is a RED), a 100-segment control still parses.
7. Mirror identity: a QUALIFIED textual capture matches a javac mirror
   ONLY by its full canonical name. `@missing . Named("a")` never
   consumes a same-simple-named mirror, never fabricates its qualifier,
   never mints families from its simple suffix through the textual
   fallback. Abstention is the safe direction (AGENTS).

## 2. Current semantics (verified on main @ 293b085b, all by read of code; RED-ness pinned by run in §5)

The tight compact pattern `@[A-Za-z_][\w.]*` (or its capture form
`@([A-Za-z_][\w.]*)`) sits at every annotation-name site:

| # | Site | Current pattern | Defect class |
|---|------|-----------------|--------------|
| S1 | `SourceMetadataScannerTextLayer09.annotationOccurrences` (the occurrence matcher; all `hasAnnotation`/`annotationArguments`/`canonicalSpringAnnotationOccurrences` consumers sit on it) | `@(?:[A-Za-z_][\w.]*\.)?` + quote(name) + `\b` | ws-qualified names never match (decline); `\b` inner-matches `.`-continuation (`@demo.Vetoed.Other` matches `Vetoed`); `$` not matched (miss + `@Foo$Bar` inner-matches `Foo` since `\b` holds at `$`) |
| S2 | `SourceMetadataScannerTextLayer02.parameterType:80` | `replaceAll("@[A-Za-z_][\\w.]*", "")` | ws-qualified annotation leaks text into the type; `@Vetoed$Other String x` leaves `Other String x` → fabricated type |
| S3 | `SourceMetadataScannerTextLayer19.parameters:181-183` | same strip + final-strip + dimension folding | same |
| S4 | `SourceMetadataScannerTextLayer12.returnType:23` | same strip | same |
| S5 | `SourceMetadataScannerState.METHOD:23`, `INJECT_FIELD:157` | `@[A-Za-z_][\w.]*(…)?` arms | ws-qualified annotations on members invisible to discovery |
| S6 | `SourceMetadataScannerTextLayer11.extractConstructors:31` (annotation arm) `:34` (throws arm) | `@[A-Za-z_][\w.]*(…)?` ; `throws [^{;]+` (literal space after `throws`) | ws-qualified annotation invisible; `throws\n`/`throws\t` not accepted |
| S7 | `FrameworkInjectionScanning.constructorInfos:419` | `@[A-Za-z_][\w.]*(…)?` arm; throws arm already `\s*`-tolerant | ws-qualified annotation invisible — pair inconsistency with S6 |
| S8 | `SourceMetadataScannerTextLayer15.INITIALIZER_FIELD:23` | `@[A-Za-z_][\w.]*(…)?` arm | ws-qualified annotations on fields invisible to initializer attribution |
| S9 | `SourceMetadataScannerReflectionLayer02.FIELD_START:21`, `ReflectionLayer03.SHARED_DECLARATION:23` / `BASIC_FOR_SHARED_DECLARATION:28` | `@[A-Za-z_][\w.]*(…)?` arms | same |
| S10 | `SourceMetadataScannerTextLayer05.importsCdiProducer:22`, `TextLayer06.extractImportedNames:80` / `extractOnDemandImportPackages:91` | `[A-Za-z_][\w.]*` import bodies | `import jakarta . enterprise . inject . Produces;` invisible — canonical import resolution (the deepest of the family, per PLAN-250 §10.3) |
| S11 | `SourceMetadataScannerTextLayer18.qualifierNames:134` (capture) | `@([A-Za-z_][\w.]*)` | ws-qualified occurrence never captured → no qualifier families; `$`/Unicode names partially handled by the mirror-side `asciiPrefix` correction |
| S12 | `JavacFrameworkQualifierFamilies.TEXTUAL_ANNOTATION_NAME:34` + `captureMatches:195` | capture `@([A-Za-z_][\w.]*)`; `mirrorName.equals(capture) || capture.endsWith("." + mirrorName)` | ws-qualified capture impossible today; **after** widening, a naive `endsWith` would let `missing.Named` consume a same-simple-named mirror — contract item 7 forbids |
| S13 | `SourceMetadataScannerRepositoryLayer.bareQuerySpelling:197` | `@Query\b` | bare-spelling gate must treat `@ org . springframework … . Query` and compact qualified spellings with the same decline semantics as the compact pair |
| S14 | `JavacTypeParameterClause.clauseNames:103` | `replaceAll("@[A-Za-z_][\\w.]*\\s+", "")` | ws-qualified type-use annotations break the strip |
| S15 | `SourceMetadataScannerState.PACKAGE:15-16` | ALREADY ws-tolerant | control: the precedent shape the layer converges on |

The masker `SourceMetadataScannerTextLayer07.maskAnnotationArguments:171`
is ALREADY ws-tolerant and bounded `{0,64}` (#250) — it is the style
anchor, not a defect site. `PACKAGE` (S15) proves ws-qualified joins are
the established compact-equivalent in this codebase.

## 3. Design — one shared fragment

New package-private constant(s) in `SourceMetadataScannerState` (the
STATE layer every Text layer inherits):

```
// one identifier segment (JLS 3.8: javaJavaIdentifierPart includes '$')
// lead segment:  \p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}]*
// qualified join, BOUNDED (Loop cost ~6 stack frames/iteration, #250 probe):
//   (?:\s*\.\s*[\p{javaJavaIdentifierPart}]+){0,64}
```

Named constants (approximate spellings; exact compile-checked forms land
in GREEN):

- `ANNOTATION_NAME` — `@\s*` + lead segment + bounded join — for the
  strip/replaceAll sites (S2/S3/S4/S14) and the discovery arms (S5-S9)
  where no capture is needed. Length-preserving is NOT required at strip
  sites (they replace with a space), but masked-source offset arithmetic
  at S6 (`annotationBlock = file.source().substring(start, …)`) runs on
  `file.source()` (raw), so the pattern only gates where a match STARTS
  — widening never shifts existing match starts on compact spellings
  (strict superset, verified by the #250 differential method).
- `QUALIFIED_TARGET(name)` — for the occurrence matcher (S1):
  `@\s*(?:SEG(?:\s*\.\s*SEG){0,64}\s*\.\s*)?` + quote(name) +
  `(?![\p{javaJavaIdentifierPart}$.])` — the boundary replaces `\b`:
  identifier parts (`$` included) and a trailing `.` both end the match
  (contract item 2). The negative lookahead is a boundary probe, no new
  capture.
- Import bodies (S10): `(?:SEG(?:\s*\.\s*SEG){0,64})` with the same
  bound; `.*` on-demand suffix tolerates `jakarta . inject . *`.

Bounds rationale: `{0,64}` matches the #250 measured margin (SOE onset
~650-900 loop iterations on a 1 MB stack; bound ≥5x below onset;
4000-segment adversarial input then fails DECLINED — no match, no crash
— which is the safe direction; a 100-segment control parses). Every
repeated-group site is probed by run (§5 R-class cells), never by
inspection.

Capture sites (S11/S12) additionally NORMALIZE the capture: strip
whitespace around the dots (`capture.replaceAll("\\s+", "")` is safe —
a capture cannot contain interior whitespace once the regex ends at an
identifier boundary). The normalized value feeds `captureMatches`.

## 4. Mirror identity (contract item 7)

`JavacFrameworkQualifierFamilies.captureMatches` gains a split rule:

- SIMPLE capture (no `.` after normalization): unchanged semantics
  (`equals` + `endsWith("." + mirrorName)` + the `asciiPrefix`
  argument-less correction).
- QUALIFIED capture: matches ONLY on full canonical-name equality with
  the mirror (`mirrorName.equals(capture)`). No `endsWith`, no
  `asciiPrefix` fallback. A qualified capture that matches no mirror
  keeps the TEXTUAL occurrence answer — and the textual answer for a
  qualified trigger must not mint simple-suffix families: the
  simple-name trigger tables (NON_QUALIFIER_ANNOTATIONS,
  SPRING_*_ANNOTATION_TYPES lookups in `annotationQualifiers`) fire on
  the SIMPLE SUFFIX today; a qualified occurrence whose full name is
  NOT a known-canonical qualified spelling takes the DECLINE path
  (no families from a foreign qualifier). Concretely
  `@missing . Named("a")` yields NO families and consumes NO mirror;
  `@jakarta . inject . Named("a")` yields the canonical `Named`
  families.

The javac-mirror constructor half (contract item 4): the constructor
correlation pair (S6/S7 textual + the javac index constructor
correlation) must accept the spaced qualified `throws` spellings and
per-segment qualified capture; the exact javac-side site is discovered
in RED (whichever `Javac*` constructor index consumes the source
`throws` clause / parameter spellings).

## 5. Equivalence-class matrix (derived from JLS 3.5/3.8/6.5.2 + AGENTS boundary conditions)

Axes: (a) ws placement — after `@`, around each dot, none (compact
control), all; (b) ws kind — space, tab, newline, CRLF, form-feed;
(c) boundary after name — `(`, ws then `(`, ws then ident-ignorable,
`;`, `}` , end-of-block, `$`, `.`, identifier char; (d) name shape —
simple, one qualifier, three qualifiers, `$`-bearing, Unicode-letter
lead (control: out of the ASCII family, mirror-corrected only);
(e) adversarial — 4000-segment (SOE probe), 65/64 ws-joins (bound
edge), 100-segment control.

Cells (fresh names; each is a distinct behavior from the contract):

| Cell | Site class | Pins |
|------|-----------|------|
| R1 wsQualifiedAnnotationNameParsesLikeCompact | S1 e2e | occurrence matcher correlates a ws-qualified @ApplicationScoped carrier end-to-end |
| R2 qualifiedContinuationNeverInnerMatches | S1 | `@demo.Vetoed.Other` never matches `Vetoed`; `@Vetoed$Other` never matches `Vetoed` |
| R3 argumentCursorSkipsIgnorables | S1 | `@RequestMapping ()` args extracted; `@ RequestMapping` matches; name-only records empty args |
| R4 parameterStripHandlesQualifiedAndDollar | S2/S3 | `@demo . Named String x`, `@Vetoed$Other String x` → type `String` |
| R5 returnTypeStripQualified | S4 | qualified annotation stripped from return-type extraction |
| R6 methodFieldDiscoveryWsQualified | S5/S8/S9 | method/field/inject/field-candidate discovery sees ws-qualified annotations |
| R7 constructorThrowsWhitespaceMatrix | S6+S7 | `throws\n`, `throws\t`, `throws\r\n`, `throws   ` all extract; javac-mirror half correlates the spaced qualified form (per-segment capture) |
| R8 parameterTabsFinalDimensions | S5/S6/S7 key machinery | `main(String\targs[])`, `final String[]args`, `String...args`, name-side dims — through constructor/injection keys |
| R9 wsQualifiedImportResolves | S10 | `import jakarta . enterprise . inject . Produces;` resolves canonical import (importsCdiProducer + importedTypes) |
| R10 qualifiedCaptureMatchesMirrorByCanonicalNameOnly | S11/S12 | `@jakarta . inject . Named("a")` takes mirror families; `@missing . Named("a")` consumes NO mirror, mints NO families (abstention), declines |
| R11 repositoryBareSpellingQualifiedParity | S13 | bare `@Query` gate treats qualified/compact spellings identically |
| R12 clauseStripQualifiedTypeUse | S14 | type-parameter clause strip handles `@demo . Foo Bar` |
| R13 stackSafetyBoundedJoins | all `{0,64}` sites | 4000-segment adversarial name completes `analyze()` (no SOE); 100-segment control parses; 65-join bound edge declines, 64-join parses |
| R14 compactBehaviorByteIdentical | all sites | every R-class cell has a compact twin asserting unchanged facts (strict-superset discipline: divergences are ws-join positions only) |

Pairwise interactions (AGENTS minimum): ws-qualified × occurrence-gate
(R1×canonical import resolution), ws-qualified × mirror-correlation
(R10), `$`-boundary × qualified continuation (R2), ws × `throws`
matrix (R7), ws-qualified × string-literal masker (the S15-family
existing mask chain), bound-edge × SOE probe (R13).

Cell placement: e2e cells in `FrameworkEntrypointFactsTest` (per issue);
unit-level cells in the harness class each site already owns (e.g.
`AnnotationMarkerPolicyTest`-style policy cells where the seams' tests
live — discovered in RED, following each seam's existing test class).

## 6. TDD sequence

1. RED_300_01 — all R-class cells, run, confirm failures of the exact
   defect classes (a failing-for-the-wrong-reason cell is fixed before
   GREEN).
2. GREEN_300_01..N — minimal per-site fixes in dependency order:
   shared fragment (State) → S1 occurrence matcher → S2/S3/S4/S14
   strips → S5-S9 composed arms → S10 imports → S11/S12 capture +
   mirror identity → S13. Each site green before the next.
3. REFACTOR_300_01 — fold duplicated fragment spellings into the shared
   constants; behavior-identical under green tests.
4. EVIDENCE_300_01 — gates: `make adapter-test` (zero failures),
   `make java-lint` (zero findings), `make adapter-coverage` (85%
   floor); probe receipts for R13 (SOE/100-segment/bound-edge).

Gates after every item (AGENTS). Fold → COMMIT → mutate discipline for
all regex folds. No scan-global diagnostic is planned — the fixes are
admit-direction (they GAIN evidence from previously-invisible legal
spellings) or decline-direction (boundary/mirror-identity); neither
needs a new diagnostic, and adding one would downgrade DEFINITE
promotion scan-wide (isUnique blast radius). If a review round shows a
site genuinely needs one, escalate to the owner with the blast-radius
statement before landing.

## 7. Review protocol

- Adversarial plan review (fresh subagent, Engram-grounded, full-tree
  sweep): fact-check every site/pattern claim in §2 against main, the
  bound rationale, the strict-superset claim, the mirror-identity rule
  against every `captureMatches`/`asciiPrefix` caller, and the
  equivalence matrix completeness. Loop to zero new addressable
  findings and confidence >90%, else escalate to the parent session.
- Implement; then fresh adversarial implementation review subagent
  (full-tree sweep per AGENTS: verify rounds, re-hunt the fixed bug
  CLASS across every sibling site, audit prose claims against code,
  probe fixtures for pins-nothing defects). Loop to zero new
  addressable findings and confidence >90%, else escalate.
- PR: `@coderabbitai full review` after push; reply inline to bot
  threads quoting pushed hashes ≥65s apart; never resolve bot threads
  manually; re-request reviews across quota windows (wait.start
  source "pr"); never merge without owner approval.

## 8. Residual disposition (declared up front)

- Whitespace INSIDE a simple name is not (and cannot be) a join
  (`@Fo o` is two tokens; the #250 probe stands).
- Non-ASCII-lead annotation names stay outside the textual capture
  family (mirror `asciiPrefix` correction is the only path) — the
  widened fragment keeps `javaJavaIdentifierStart` lead semantics,
  unchanged from S1's JLS-correct masker sibling.
- Above-bound legal shapes (>64 ws-joins in one qualified name, the
  ~4000-segment adversarial probe) decline — fail-closed, pinned by
  R13.
- `TextLayer06.CACHEABLE_PACKAGE:132` exact-match gate and the
  `hasOnDemandImport` non-cached fallback arm stay as-is (the fallback
  already handles `$`/Unicode exactly; widening the cached arm is a
  pure-cache tradeoff with no behavior change — audited in review).
