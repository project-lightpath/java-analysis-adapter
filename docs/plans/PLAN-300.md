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
| S2 | `SourceMetadataScannerTextLayer02.parameterType:80` | `replaceAll("@[A-Za-z_][\\w.]*", "")` (replaces with EMPTY string) | ws-qualified annotation leaks text into the type; `@Vetoed$Other String x` leaves `$Other String x` (probe P6a) → fabricated type |
| S3 | `SourceMetadataScannerTextLayer19.parameters:181-183` | same strip + final-strip + dimension folding | same |
| S4 | `SourceMetadataScannerTextLayer12.returnType:23` | same strip | same |
| S5 | `SourceMetadataScannerState.METHOD:23`, `INJECT_FIELD:157` | `@[A-Za-z_][\w.]*(…)?` arms; METHOD's `throws [^{;]+` uses a LITERAL space | ws-qualified annotations on members invisible; `throws\n`/`throws\t` invisible (same literal-space defect class as S6 — round-1 finding 4) |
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
| S16 | `SourceMetadataScannerState.CLASS_LITERAL:84` | `([A-Za-z_][\w.]*)\.class` | sibling of the qualified-name-joining family (round-1 finding 9): the SPACED `jakarta . x . Foo . class` is invisible today (decline-direction miss, same class as S10); compact tight spelling parses — the widening is in scope so the family closes in one change per AGENTS |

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

- `ANNOTATION_NAME` — masker-style collapsing tail (#250-proven shape,
  TextLayer07:171): `@\s*\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}]*`
  + `(?:\s*\.\s*[\p{javaJavaIdentifierPart}.]*){0,64}` — for the
  strip/replaceAll sites (S2/S3/S4/S14) and the discovery arms (S5-S9)
  where no capture is needed. The bound counts **ws-joins** (a tight
  dotted run collapses into the `[...]* ` tail class — probe P4b), so a
  compact 100-segment name PARSES (probe P4a falsified the
  dot-join-counted variant). Length-preserving is NOT required at strip
  sites (S3/S4/S14 replace with a space; S2 replaces with the EMPTY
  string — kept as-is, its own historical behavior), but masked-source
  offset arithmetic at S6 (`annotationBlock = file.source().substring(...)`,
  TextLayer11:38) runs on `file.source()` (raw), so the pattern only
  gates where a match STARTS — widening never shifts existing match
  starts on compact spellings (strict superset, verified by the #250
  differential method).
- `QUALIFIED_TARGET(name)` — for the occurrence matcher (S1):
  `@\s*(?:PRE(?:\s*\.\s*[\p{javaJavaIdentifierPart}.]*){0,63}\s*\.\s*)?`
  + quote(name) + `(?![\p{javaJavaIdentifierPart}]|\s*\.\s*[\p{javaJavaIdentifierPart}])`
  (PRE = `[A-Za-z_$][\p{javaJavaIdentifierPart}]*` — the ASCII-lead
  class; `\p{javaJavaIdentifierPart}` includes `$`, probe P1). The
  boundary lookahead REPLACES `\b` and blocks BOTH continuation forms
  (probe P3e falsified the simple `(?![…$.])` form: the qualifier group
  backtracked around a spaced continuation): an identifier part (so
  `$`/letter/digit end the match) AND a spaced-or-tight
  `\s*\.\s*` + identifier-part tail (so `@demo.Vetoed.Other` AND
  `@ jakarta . x . Vetoed . More` never inner-match `Vetoed`). With the
  boundary in place, backtracking cannot rescue an inner-match: any
  candidate split leaves the boundary check failing.
- Import bodies (S10): the same collapsing-tail fragment for the
  qualified name; `.*` on-demand suffix tolerates `jakarta . inject . *`.
- CAPTURE fragment (S11/S12) — deliberately DIFFERENT lead from the
  strip family: `@([A-Za-z_][\p{javaJavaIdentifierPart}]*(?:\s*\.\s*[\p{javaJavaIdentifierPart}.]*){0,64})`.
  The ASCII lead is load-bearing: it keeps the Unicode-lead residual
  (§8) and the mirror-side `asciiPrefix` correction loop
  (JavacFrameworkQualifierFamilies:63-75) EXACTLY as they are — a
  Unicode-lead occurrence must keep flowing through the remaining-mirror
  correction arm, not into the textual capture (round-1 finding 5c).
  The identifier-correct tail (`\p{javaJavaIdentifierPart}`, `$`
  included) is a declared compact delta: `@ApplicationScoped$k`
  captures FULLY today-as-truncated → mints as an unknown-annotation
  family instead of silently clearing the NON_QUALIFIER check —
  javac-correct direction, pinned in R14.

Bounds rationale: `{0,64}` counts **ws-joins** only (tight dots
collapse, #250 precedent; probe P4b). SOE onset for the Loop node is
~650-900 iterations on a 1 MB stack (#250 probe); the bound sits ≥5x
below. Above-bound shapes STOP MID-NAME (probe P5c: the match is
truncated, NOT absent) — so every site that CONSUMES a match as a NAME
(occurrence matcher S1, capture sites S11/S12) needs a POST-MATCH
decline rule: skip the occurrence when the match is followed by
`\s*\.\s*[\p{javaJavaIdentifierPart}]` (the name continues beyond the
bound — the capture would be a fabricated truncated name, round-1
finding 3). Discovery/strip arms need no such rule: a truncated
annotation-name match still consumes the whole `@`-token region they
gate on, fail-closed. The adversarial 4000-segment input therefore
completes the scan with NO fact minted (R13 pins "no fact", not "no
match"); a tight 100-segment control parses; the 64/65 **ws-join**
edge is the bound boundary. Every repeated-group site is probed by run
(§5 R-class cells), never by inspection.

Capture sites (S11/S12) additionally NORMALIZE the capture: strip
whitespace around the dots (`capture.replaceAll("\\s+", "")` is safe —
a capture cannot contain interior whitespace once the regex ends at an
identifier boundary, probe P10). The normalized value feeds
`captureMatches`.

## 4. Mirror identity (contract item 7)

`JavacFrameworkQualifierFamilies.captureMatches:195` gains a split rule
keyed on whether the NORMALIZED capture contains a `.`:

- SIMPLE capture: unchanged semantics (`equals` + `endsWith("."
  + mirrorName)` + the `asciiPrefix` argument-less correction).
- QUALIFIED capture: matches ONLY on full canonical-name equality —
  `canonicalName(mirror).equals(capture)`. This requires plumbing the
  mirror's canonical name into the comparison
  (`JavacAnnotationAccess:208` exposes it; `simpleName(mirror)` is what
  the method receives today — the call-site change is part of GREEN).
  No `endsWith`, no `asciiPrefix` fallback for qualified captures.

Declared compact delta (round-1 finding 5a): the strict qualified arm
applies to COMPACT qualified captures too — today
`capture=example.Named` consumes a mirror whose canonical name is
`jakarta.inject.Named` through `endsWith(".Named")` (fabricating the
qualifier); after the change it declines to the textual answer.
Safe direction (decline), declared here, and R14 is scoped
accordingly: compact-unchanged holds for SIMPLE spellings;
compact QUALIFIED spellings gain the stricter mirror rule.

The textual fallback's actual mechanism (round-1 finding 5b — the
trigger tables key on the FULL captured name, not the simple suffix):
`TextLayer16.annotationQualifiers:238-257` compares
`annotation.name()` by equality (`NON_QUALIFIER_ANNOTATIONS.contains`,
`SPRING_BEAN_ANNOTATION_TYPES.containsKey`, `equals("Named")`), and
unknown annotations intentionally mint their full name as a qualifier
family (`:257`). Consequences, accepted as parse-like-compact (the
same things happen for compact qualified spellings TODAY, and
contract item 1 demands the spaced form behave like the compact
form):

- `@jakarta . inject . Named("a")` (no mirror) mints family
  `jakarta.inject.Named` — the same family the compact spelling mints.
- `@missing . Named("a")` mints family `missing.Named` (the FULL
  normalized foreign name, never the bare simple suffix `Named`), and
  consumes NO mirror (the qualified arm above declines it). The
  contract's "never mint families from its simple suffix" is satisfied
  by the full-name mint; the contract's "never consume a
  same-simple-named mirror and fabricate its qualifier" is satisfied
  by the canonical-equality rule.
- `@jakarta . enterprise . context . ApplicationScoped` mints the
  full name as a family — identical to today's compact behavior for
  that spelling (the simple-name NON_QUALIFIER guard was ALREADY
  bypassed by qualified spellings pre-change; the canonical-Spring
  guard at :238 is likewise keyed by simple name today). No new
  mechanism is built for these; the parity cell R10 pins the
  equivalence, and any tightening of qualified-suffix family minting
  is out of scope (recorded residual).

Round-1 finding 5c is resolved by the ASCII-lead CAPTURE fragment
(§3): the Unicode mirror-correction loop (JFQF:63-75) sees exactly the
occurrences it sees today; a Unicode-lead occurrence never enters the
textual capture, so no double-family path opens.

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
`;`, `}`, end-of-block, `$`, `.` (tight), ` . ` + identifier (spaced
continuation), identifier char; (d) name shape — simple, one
qualifier, three qualifiers, `$`-bearing, Unicode-letter lead
(control: out of the ASCII capture family, mirror-corrected only),
malformed (`a..b` empty component, `a.1b` digit-lead segment —
accepted by the tail class per masker precedent, pinned decline);
(e) adversarial — 4000-segment (SOE probe), 64/65 **ws-join** bound
edge, tight 100-segment control (parses, probe P4a/P4b).

Cells (fresh names; each is a distinct behavior from the contract):

| Cell | Site class | Pins |
|------|-----------|------|
| R1 wsQualifiedAnnotationNameParsesLikeCompact | S1 e2e | occurrence matcher correlates a ws-qualified @ApplicationScoped carrier end-to-end |
| R2 qualifiedContinuationNeverInnerMatches | S1 | `@demo.Vetoed.Other` AND `@ jakarta . x . Vetoed . More` (spaced continuation) never match `Vetoed`; `@Vetoed$Other` never matches `Vetoed` |
| R3 argumentCursorSkipsIgnorables | S1 | name-side red half: `@ RequestMapping` matches (post-`@` ws); `@RequestMapping ()` argument extraction is GREEN on main today (TextLayer09:29-31 already skips ws before `(`) — pinned as a CONTROL half, not a red half (round-1 finding 8); name-only form records empty args |
| R4 parameterStripHandlesQualifiedAndDollar | S2/S3 | `@demo . Named String x`, `@Vetoed$Other String x` → type `String` |
| R5 returnTypeStripQualified | S4 | qualified annotation stripped from return-type extraction |
| R6 methodFieldDiscoveryWsQualified | S5/S8/S9 | method/field/inject/field-candidate discovery sees ws-qualified annotations; `void m() throws\nE {}` extracts through METHOD (S5b sibling) |
| R7 constructorThrowsWhitespaceMatrix | S6+S7 | `throws\n`, `throws\t`, `throws\r\n`, `throws   ` all extract; javac-mirror half correlates the spaced qualified form (per-segment capture) |
| R8 parameterTabsFinalDimensions | S5/S6/S7 key machinery | tabs/final/dimensions are GREEN on main today (TextLayer19:183-209, CR2-1/CR2-2/CR-5) — CONTROL cells pinning the key machinery stays green under the widened strips; the red half is the ws-qualified annotation ON a parameter (folded into R4) |
| R9 wsQualifiedImportResolves | S10 | `import jakarta . enterprise . inject . Produces;` resolves canonical import (importsCdiProducer + importedTypes) |
| R10 qualifiedCaptureMatchesMirrorByCanonicalNameOnly | S11/S12 | `@jakarta . inject . Named("a")` takes mirror families by canonical equality; `@missing . Named("a")` consumes NO mirror (canonical mismatch → decline) and mints ONLY the full normalized foreign name — never the bare simple suffix; compact-qualified `example.Named` vs canonical `jakarta.inject.Named` mirror likewise declines (declared §4 delta); spaced/compact parity pinned |
| R11 repositoryBareSpellingQualifiedParity | S13 | bare `@Query` gate treats qualified/compact spellings identically |
| R12 clauseStripQualifiedTypeUse | S14 | type-parameter clause strip handles `@demo . Foo Bar` |
| R13 stackSafetyBoundedJoins | all `{0,64}` sites | 4000-segment adversarial name completes `analyze()` with NO fact minted (post-match truncation-decline rule, probe P5c) and NO SOE; tight 100-segment control parses; 64-ws-join edge parses, 65-ws-join edge mints no fact |
| R14 compactBehaviorByteIdentical | all sites | every R-class cell has a compact twin asserting unchanged facts; scope per §4: compact-unchanged holds for SIMPLE spellings; two declared deltas are pinned explicitly — (i) compact QUALIFIED captures take the stricter canonical-equality mirror rule (decline where `endsWith` used to fabricate), (ii) `$`-bearing captures complete fully (`@ApplicationScoped$k` mints as an unknown-annotation family instead of silently clearing the NON_QUALIFIER check — javac-correct direction) |
| R15 malformedSegmentsDecline | S1/S11 | `@a..b`, `@a.1b` accepted by the tail class (masker precedent) but mint no fact from a truncated/garbled capture; no crash |
| R16 classLiteralSpacedQualified | S16 | `jakarta . x . Foo . class` correlates like `jakarta.x.Foo.class` |

Pairwise interactions (AGENTS minimum): ws-qualified × occurrence-gate
(R1×canonical import resolution), ws-qualified × mirror-correlation
(R10), `$`-boundary × qualified continuation (R2), ws × `throws`
matrix (R7), ws-qualified × string-literal masker (the S15-family
existing mask chain), bound-edge × SOE probe (R13), malformed ×
bound-edge (R15×R13).

Cell placement: e2e cells in `FrameworkEntrypointFactsTest` (per issue);
unit-level cells in the harness class each site already owns (e.g.
`AnnotationMarkerPolicyTest`-style policy cells where the seams' tests
live — discovered in RED, following each seam's existing test class).

## 6. TDD sequence

1. RED_300_01 — all R-class cells, run, confirm failures of the exact
   defect classes (a failing-for-the-wrong-reason cell is fixed before
   GREEN).
2. GREEN_300_01..N — minimal per-site fixes in dependency order:
   shared fragment (State) → S1 occurrence matcher + post-match
   truncation-decline → S2/S3/S4/S14 strips → S5-S9 composed arms
   (incl. S5b METHOD throws arm) → S10 imports → S11/S12 capture +
   normalization + mirror identity (canonical plumb) → S13 → S16.
   Each site green before the next.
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
- Non-ASCII-LEAD annotation names stay outside the textual CAPTURE
  family (the capture fragment keeps the `[A-Za-z_]` lead, round-1
  finding 5c); the mirror `asciiPrefix` correction loop is unchanged.
  Strip/discovery arms use the JLS lead (`javaJavaIdentifierStart`,
  masker precedent) — Unicode-named annotations gain stripping there,
  decline/admit per the #250 strict-superset audit.
- The tail class accepts malformed segments (`a..b`, `a.1b` — masker
  precedent); they mint no fact (R15) but are not syntax-rejected —
  the textual layer is not a parser.
- Above-bound legal shapes (>64 **ws-joins** in one qualified name; a
  ~4000-segment adversarial probe) stop mid-name and are declined by
  the post-match rule at name-consuming sites (S1/S11/S12) — fail
  closed, pinned by R13.
- `TextLayer06.CACHEABLE_PACKAGE:132` exact-match gate and the
  `hasOnDemandImport` non-cached fallback arm stay as-is (the fallback
  already handles `$`/Unicode exactly; widening the cached arm is a
  pure-cache tradeoff with no behavior change — audited in review).
- Qualified-suffix family minting through the textual fallback keeps
  today's compact-qualified semantics (full-name mint, §4) — any
  tightening is out of #300 scope, recorded for the family ledger.
- Declared compact deltas are exactly two (R14): the
  canonical-equality mirror rule for qualified captures and the full
  `$`-bearing capture — both decline/javac-correct direction.
