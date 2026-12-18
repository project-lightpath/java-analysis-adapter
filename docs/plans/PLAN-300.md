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
| S17 | `JavacAnnotationAccess.repairTriggered:64-88` (`maximalAsciiNameEnd:184-199`) | sits ON `parameterType` (S2) | interaction site, not a defect site (round-3 finding 7): the widened strip changes which ws-qualified parameters trigger javac repair (fact-source switch, outcome-equivalent); post-GREEN state pinned by R4 |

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
  starts on compact spellings (match-span superset, verified by the
  #250 differential method; divergences are confined to shapes
  containing ws-joins — previously stripped only partially — and
  trailing-dot/continuation shapes, which gain javac-correct
  consumption; declared in R14/R17, round-2 finding 5).
- `QUALIFIED_TARGET` — RESTRUCTURED after round-2 finding 2 (the
  in-regex qualifier-prefix design has a probe-proven catastrophic
  backtracking hang on tight dots: `@` + `a.`×2000 with no target
  killed at 25s; the possessive-tail "fix" probe broke compact
  multi-dot matching). The new design is ONE possessive full-name
  occurrence pattern plus POST-MATCH comparison in Java:
  `@\s*LEAD[\p{javaJavaIdentifierPart}]*+(?:\s*\.\s*[\p{javaJavaIdentifierPart}.]*+){0,64}`
  (LEAD = `\p{javaJavaIdentifierStart}`; every quantifier POSSESSIVE —
  no decomposition enumeration on failure, O(n) on hostile input).
  The matched region is the COMPLETE annotation name by construction:
  tight dots collapse into the `[...]++ ` tail class (one loop
  iteration), ws-joins each take one bounded iteration, and the
  possessive segments consume through `$`/digits/Unicode by
  identifier-part class. Post-match, the scanner NORMALIZES the match
  (strip ws around dots) and admits the occurrence iff
  `normalized.equals(target) || normalized.endsWith("." + target)` —
  `@demo.Vetoed.Other` and `@ jakarta . x . Vetoed . More` match as
  the FULL names `demo.Vetoed.Other`/`a.b.Vetoed.More`, which fail the
  comparison (round-1 finding 1's boundary is structural now — no
  lookahead needed); `@Vetoed$Other` matches `Vetoed$Other` ≠
  `Vetoed`. A trailing-dot match (`@Vetoed.` with no segment after)
  declines. A TRUNCATED match (bound hit: followed by
  `\s*\.\s*[\p{javaJavaIdentifierPart}]`) declines — pinned as
  "no fact", not "no match" (round-1 finding 3). An adversarial
  TIGHT-DOT no-target input is a mandatory R13 cell (the round-2
  hang receipt).
- Import bodies (S10): the same collapsing-tail possessive fragment
  for the qualified name; `.*` on-demand suffix tolerates
  `jakarta . inject . *`.
- CAPTURE fragment (S11/S12) — deliberately ASCII-IDENTIFIER and
  LEAD-preserving relative to today, cancelling round-1's delta (ii):
  `@([A-Za-z_][\w.]*+(?:\s*\.\s*[\w.]*+){0,64})` — the identifier
  class stays ASCII-word (`\w`, NO `$` gain, NO Unicode gain), so
  `@Named$k` still captures `Named` and flows through the
  `asciiPrefix` mirror correction exactly as today, `@Ωga` stays
  uncaptured (the remaining-mirror Unicode correction loop,
  JFQF:63-75, is untouched — round-2 finding 3's escalation
  disappears), and the ONLY gains are the bounded ws-joins and
  possessive no-backtracking segments. Post-match: normalize, decline
  truncated matches (`\s*\.\s*[\w]` following), decline
  trailing-dot captures (round-2 finding 8b: `@Named .` today
  captures `Named.` — garbled; now declined, a declared
  decline-direction divergence).

Bounds rationale: `{0,64}` counts **ws-joins** only (tight dots
collapse into the possessive tail class, #250 precedent; probe P4b).
SOE onset for the Loop node is ~650-900 iterations on a 1 MB stack
(#250 probe); the bound sits ≥5x below. Above-bound shapes STOP
MID-NAME (probe P5c: the match is truncated, NOT absent) — so every
site that CONSUMES a match as a NAME (S1, S11/S12) carries the
POST-MATCH truncation-decline rule of §3 (skip when the match is
followed by `\s*\.\s*` + identifier-part). Discovery/strip arms need
no such rule: a truncated annotation-name match still consumes the
whole `@`-token region they gate on, fail-closed. The adversarial
4000-ws-join input completes the scan with NO fact minted (R13 pins
"no fact", not "no match"); the adversarial TIGHT-DOT no-target input
completes in bounded time (round-2 finding 2's hang receipt — the
possessive segments make failure O(n)); a tight 100-segment control
parses; the 64/65 **ws-join** edge is the bound boundary. Every
repeated-group site is probed by run (§5 R-class cells), never by
inspection. Round-2 finding 6 is moot in the restructured design: S1
declines truncations in its own post-match step, same rule as S11/S12.

Capture sites (S11/S12) additionally NORMALIZE the capture: strip
whitespace around the dots (`capture.replaceAll("\\s+", "")` — safe
because a capture's whitespace is always DOT-ADJACENT, probed round-3
finding 5: `@a .\n b` captures `a .\n b`, every ws run hugs a dot, so
the whole-capture strip equals strip-around-dots). The normalized
value feeds `captureMatches` AND the trigger tables (§4).

## 4. Mirror identity and qualified-keying (contract item 7)

CORRECTED after round-2 finding 1: `parseAnnotation`
(TextLayer08:167-168) builds `ParsedAnnotation.name()` as
`simpleName(capture)` — the `lastIndexOf('.')` SUFFIX — so every guard
in `TextLayer16.annotationQualifiers:238-257` (`NON_QUALIFIER_ANNOTATIONS.contains`,
`SPRING_BEAN_ANNOTATION_TYPES.containsKey`, `equals("Named")`,
`equals("Resource")`, …) keys on the SIMPLE name today, and the
unknown-annotation arm (`:257`) mints the simple-suffix name. Today's
compact facts, therefore: `@jakarta.inject.Named("a")` mints
`Named:<value>`; `@missing.Named("a")` mints `Named:<value>` (the
simple-suffix mint that contract item 7 explicitly forbids);
`@jakarta.enterprise.context.ApplicationScoped` mints NOTHING (the
simple name hits NON_QUALIFIER).

### 4.1 The qualified-keying rule

Split on whether the NORMALIZED capture contains a `.`:

- SIMPLE capture: EVERY existing behavior unchanged — trigger tables,
  mirror pairing (`equals` + `endsWith(".")` + `asciiPrefix`
  argument-less correction), the `:257` unknown-annotation mint.
- QUALIFIED capture: keys on the FULL normalized name.
  - Mirror pairing (`JavacFrameworkQualifierFamilies.captureMatches:195`):
    matches ONLY on full canonical-name equality —
    `canonicalName(mirror).equals(capture)` (the canonical name is
    plumbed in GREEN; `JavacAnnotationAccess:208` exposes it;
    `simpleName(mirror)` is what the method receives today). No
    `endsWith`, no `asciiPrefix` fallback. A qualified capture that
    matches no mirror leaves the mirror in `remaining` — and an
    unconsumed ASCII-simple-named mirror makes
    `JFQF.qualifiers` return `Optional.empty()` (JFQF:63-75): the
    WHOLE SITE declines, not just the occurrence. That is the
    intended abstention (round-2 finding 3 declared): a foreign
    qualified occurrence next to a same-simple-named mirror is an
    untrustworthy correlation, and the site-level decline is the
    codebase's existing one-correlation-verdict-per-block boundary.
  - Textual trigger tables (`annotationQualifiers`,
    TextLayer16:234-257) — a THREE-TIER rule for qualified captures
    (round-3 finding 1 supersedes the round-2 canonical-lookup-only
    sketch, which cited CDI-scope FQN tables that do not exist on
    main and silently dropped the `:257` unknown-annotation mint —
    an ADMIT-direction loss for user-defined qualified qualifiers):
    1. simpleSuffix ∈ `NON_QUALIFIER_ANNOTATIONS` → NO family.
       Parity with today (today `name()` is the simple suffix, which
       hits the set for qualified spellings of scopes,
       `@jakarta.ws.rs.GET`, etc.). This tier makes the missing
       scope/rs FQN tables irrelevant for the no-family outcome —
       no new jakarta-vs-javax canonicality decision is fabricated.
    2. FULL name is canonical-known → behave EXACTLY like the simple
       form (`@jakarta.inject.Named("a")` → `Named:a`). Data sources,
       enumerated (all verified on main): the
       `SPRING_BEAN_ANNOTATION_TYPES` values,
       `CDI_PRODUCER_ANNOTATIONS`, and `ArcVetoScanning:26`
       (`jakarta.enterprise.inject.Vetoed`) — the FQN families
       reachable at this site (round-4 MINOR-4: SPRING_PROXY /
       SPRING_ROUTE values are preempted by tier 1 — every one of
       their simple suffixes sits in NON_QUALIFIER — listed for
       completeness only). The lookup REUSES the canonical predicate
       of `canonicalAnnotationOccurrences` (TextLayer12:48-85, whose
       arm 1 admits fully-qualified canonical spellings without
       imports) rather than a parallel table (round-4 NIT-5: the
       reuse is the arm-1 canonical predicate plus the :238 guard;
       the #246 member-shadow guard is irrelevant to arm-1 — no
       import binding — and the null-owner wrapper residual covers
       the rest); the simple KEY for the table-driven arms is
       recovered as the canonical-known name's simple suffix, and the
       textual guard at TextLayer16:238 plus `mirrorFamilies`'
       `occurrenceCanonicalFqn` (JavacFrameworkQualifierTable:71-81)
       consume it the same way.
    3. otherwise (foreign/unknown qualified) → mint the FULL
       normalized name as the family (`:257` with full identity, not
       the simple suffix). `@missing.Named("a")` mints
       `missing.Named` (bare — no `Named:a` fabrication, contract
       item 7); a user qualifier `@com.acme.Qual` KEEPS its qualifier
       family, spelled `com.acme.Qual`. The `:251` Qualifier/Named
       VALUE arms are SKIPPED for unknown-qualified captures
       (`@demo.Qualifier("custom")` → bare `demo.Qualifier`, never
       `demo.Qualifier:custom` — round-4 MINOR-2).
    ORDERING (round-4 MAJOR-1, load-bearing for §4.4): the GUARDED
    arm's `:238` Spring-bean check runs on the recovered simple key
    BEFORE tier dispatch — on the guarded arm
    (`TextLayer18.qualifierNames` with a non-null file),
    `@demo.Qualifier("custom")` mints NOTHING today (the
    `canonicalSpringAnnotation` guard fails for the lookalike), and
    tier dispatch must preserve that. Tier 3's full-name mint is the
    UNGUARDED arm's behavior (JFQF:104 passes `guarded ? file :
    null`); delta (ii)'s direction claim is scoped per arm — decline
    (fabrication removed) on the unguarded arm, unchanged-guard on
    the guarded arm.

### 4.2 Declared compact deltas (complete list — round-2 finding 1
### supersedes round-1's two-delta list)

- (i) QUALIFIED captures take the canonical-equality mirror rule:
  today `capture=example.Named` consumes a mirror with canonical
  `jakarta.inject.Named` through `endsWith(".Named")` (fabricating
  the qualifier); after the change the site declines. Decline
  direction.
- (ii) QUALIFIED captures take the three-tier textual rule (§4.1):
  today `@missing.Named("a")` (compact or spaced) mints `Named:<value>`
  — the simple-suffix fabrication the contract forbids; after the
  change it mints the bare full name `missing.Named`. Unknown
  qualified annotations keep their `:257` family but spelled FULLY
  (`@com.acme.Qual` → `com.acme.Qual`, was `Qual`) — an
  identity-precision change to the family string, not a family loss
  (round-3 finding 1's admit-direction hole is closed by tier 3).
  Decline/fabrication-removal direction; every existing cell pinning
  a qualified-qualified family string is run in RED and dispositioned
  per §4.4.
- (iii) `$`-capture widening is CANCELLED (round-2 finding 3): the
  capture fragment keeps the ASCII-word class, so `@Named$k` /
  `@ApplicationScoped$k` keep today's truncated capture and the
  `asciiPrefix` correction path; no delta.
- (iv) The trailing-dot/continuation shapes (`@Vetoed. other`,
  `@Vetoed . More`) decline instead of inner-matching (round-2
  finding 5): javac-correct per contract item 2, decline direction,
  pinned by R17.
- (v) The S1 strip/`parameterType` family: ws-qualified and
  continuation shapes strip javac-correctly (`@demo . Named String x`
  → type `String`); tight compact behavior unchanged. Side effect
  pinned by R4 (round-3 finding 7): the javac parameter-repair seam
  `JavacAnnotationAccess.repairTriggered` (:64-88,
  `maximalAsciiNameEnd` :184-199) sits on `parameterType` —
  pre-GREEN a ws-qualified annotation's strip residue triggers
  repair, post-GREEN the strip consumes it and repair stops
  (fact-source switch, outcome-equivalent; the post-GREEN state is
  the pinned behavior).

Compact SIMPLE spellings are otherwise byte-identical (R14 twins).

### 4.3 javac-mirror constructor half (contract item 4)

The round-2 sweep found NO javac-side textual `throws` consumer
(`JavacReflectionConstructors` is the reflection path; the Trees API
tokenizes ws-qualified names natively). The "per-segment capture"
clause of the contract is therefore read as: the javac half
correlates ws-spelled constructors BECAUSE the trees are ws-agnostic;
R7's javac half is a CONTROL cell pinning that correlation already
holds under ws spellings, verified by run in RED. If the run shows a
textual-side seam feeding the correlation, that seam joins S6/S7 and
is named in the RED commit.

## 4.4 Existing-test disposition (round-2 finding 4)

Zero edits to existing tests without a sanctioned disposition. Cells
that pin current behavior in the delta classes, each RUN in RED_300_01
and dispositioned by name in the RED commit message:

- `JavacSymbolIndexDefaultOnTest:131/144/158/176` — qualified
  lookalike exclusions (asserting `Named:custom`/etc. absent): must
  stay green (delta (ii) is the same direction).
- `JavacSymbolIndexDefaultOnTest:201` (`unguardedInjectionSites…`):
  its spellings are QUALIFIED — `@demo.Qualifier("custom")` (:221) and
  `@demo.Named("custom")` (:244) — with the lookalike annotations
  DECLARED in the fixtures (demo/Qualifier.java:214-215,
  demo/Named.java:237-238), so the cell stays green through the
  canonical-equality MIRROR arm (round-3 finding 2). The RED run must
  pin that mechanism, and the declared-annotation precondition is
  part of the pin.
- `JavaAnalysisAdapterTest:3630-3664` — `@demo.Qualifier("custom")`
  lookalike + fully-qualified
  `@org.springframework.beans.factory.annotation.Value("@Qualifier(literal)")`
  decoy through the TEXTUAL scanner, asserting `Qualifier:fast`:
  pins S2/S3 strips + per-occurrence guard + string-literal masking
  under qualified spellings.
- `JavaAnalysisAdapterTest:563-651` — `@demo.Component`,
  `@demo.Configuration`, `@demo.RestController`, `@demo.GetMapping`,
  `@demo.Transactional`, `@org.springframework.context.annotation.Bean`
  lookalike cells beyond the :517-529 window.
- `JavaAnalysisAdapterTest:3258/3266/3674/3682/4009` — compact
  `@jakarta.enterprise.context.ApplicationScoped` /
  `@jakarta.inject.Named("service")` e2e cells: the delta-(i)/(ii)
  surface (canonical-equality mirror pairing, three-tier textual
  rule, cdiBean gate).
- `JavacResolverFixtureCatalog:98` (`@demo.Outer.Inner`) and `:106`
  (`@missing.Route`) — continuation and foreign-qualified shapes
  feeding the javac resolver shape matrix.
- `JavacSourceSymbolIndexTest:248` (`@demo.Marker.Inner` rendered
  value).
- Five e2e scenario fixtures (`consume-event-lookalikes`,
  `transactional-event-listener-coexistence`,
  `message-mapping-controller-gate`, `handler-lookalike-class-listener`,
  `sqs-listener-lookalike`) using `@demo.X` compact-qualified
  lookalikes.
- `JavacFrameworkAnnotationMigrationTest:1014-1030` (`@Named$k`,
  spelling at :1027 — round-3 finding 8 line correction): must stay
  green (delta (iii) cancelled).
- Full-suite RED run surfaces any further pinning cell; each is
  dispositioned in the same RED commit.

## 4.5 Round-1 residue

Round-1 finding 5c is resolved by the ASCII-lead CAPTURE fragment
(§3): the Unicode mirror-correction loop (JFQF:63-75) sees exactly the
occurrences it sees today; a Unicode-lead occurrence never enters the
textual capture, so no double-family path opens.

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
| R3 argumentCursorSkipsIgnorables | S1 | name-side red half: `@ RequestMapping` matches (post-`@` ws); `@RequestMapping ()` argument extraction is GREEN on main today (TextLayer09:29-31 already skips ws before `(`) — pinned as a CONTROL half, not a red half (round-1 finding 8); name-only form records empty args; comment cursor (`@RequestMapping /* c */ ()`) pinned by R18 |
| R4 parameterStripHandlesQualifiedAndDollar | S2/S3 | `@demo . Named String x`, `@Vetoed$Other String x` → type `String`; post-GREEN repair-seam state pinned (delta (v), `JavacAnnotationAccess.repairTriggered:64-88`) |
| R5 returnTypeStripQualified | S4 | qualified annotation stripped from return-type extraction |
| R6 methodFieldDiscoveryWsQualified | S5/S8/S9 | method/field/inject/field-candidate discovery sees ws-qualified annotations; `void m() throws\nE {}` extracts through METHOD (S5b sibling) |
| R7 constructorThrowsWhitespaceMatrix | S6+S7 | `throws\n`, `throws\t`, `throws\r\n`, `throws   ` all extract; javac-mirror half is a CONTROL cell per §4.3 (trees are ws-agnostic; any textual seam feeding the correlation joins S6/S7 and is named in RED) |
| R8 parameterTabsFinalDimensions | S5/S6/S7 key machinery | tabs/final/dimensions are GREEN on main today (TextLayer19:183-209, CR2-1/CR2-2/CR-5) — CONTROL cells pinning the key machinery stays green under the widened strips; the red half is the ws-qualified annotation ON a parameter (folded into R4) |
| R9 wsQualifiedImportResolves | S10 | `import jakarta . enterprise . inject . Produces;` resolves canonical import (importsCdiProducer + importedTypes) |
| R10 qualifiedCaptureMatchesMirrorByCanonicalNameOnly | S11/S12 | `@jakarta . inject . Named("a")` takes mirror families by canonical equality; `@missing . Named("a")` consumes NO mirror (canonical mismatch → mirror stays in `remaining` → whole-site decline, §4.1) and mints ONLY the bare full name `missing.Named` — never the simple-suffix `Named:<value>` (delta (ii), tier 3); tier 1 parity (`@jakarta.enterprise.context.ApplicationScoped` → no family, `@jakarta.ws.rs.GET` → no family); tier 2 parity (`@jakarta.inject.Named("a")` → `Named:a`); compact-qualified `example.Named` vs canonical `jakarta.inject.Named` mirror declines (delta (i)); user qualifier `@com.acme.Qual` keeps its family spelled fully; spaced/compact parity pinned |
| R11 repositoryBareSpellingQualifiedParity | S13 | bare `@Query` gate treats qualified/compact spellings identically |
| R12 clauseStripQualifiedTypeUse | S14 | type-parameter clause strip handles `@demo . Foo Bar` |
| R13 stackSafetyBoundedJoins | all `{0,64}` sites | 4000-ws-join adversarial name completes `analyze()` with NO fact minted (post-match truncation-decline, probe P5c) and NO SOE; adversarial TIGHT-DOT no-target input (`@` + `a.`×2000, round-2 finding 2's hang receipt) completes in bounded time; tight 100-segment control parses; 64-ws-join edge parses, 65-ws-join edge mints no fact |
| R14 compactBehaviorByteIdentical | all sites | every R-class cell has a compact twin asserting unchanged facts; scope per §4.2: compact-unchanged holds for SIMPLE spellings; the declared deltas (i), (ii), (iv), (v) are pinned explicitly, each with its own compact twin cell |
| R15 malformedSegmentsDecline | S1/S11 | `@a..b`, `@a.1b` accepted by the tail class (masker precedent) but mint no fact from a truncated/garbled capture; no crash |
| R16 classLiteralSpacedQualified | S16 | `jakarta . x . Foo . class` correlates like `jakarta.x.Foo.class` |
| R17 trailingDotAndSpacedTrailingDecline | S1/S11 | `@Vetoed. other`, `@Vetoed . More`, `@Named .` (trailing dot, capture garble) decline / capture-decline — never inner-match, never mint a garbled family (delta (iv); round-2 findings 5/8b) |
| R18 commentCursorAfterName | S1 | `@RequestMapping /* c */ ()` extracts arguments — contract item 3 includes COMMENTS as identifier-ignorables (round-3 finding 4); S1's input is `stripComments`-fed (comments become offset-preserving whitespace), so the cell is expected GREEN — if RED, the cursor gains a comment-skip and the cell documents it |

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
- The textual fallback's UNKNOWN-ANNOTATION mint (`:257`) is
  unchanged for SIMPLE captures; qualified captures take the
  three-tier rule of §4.1 — tier 1 parity for NON_QUALIFIER suffixes,
  tier 2 canonical parity, tier 3 full-name identity (fabrication
  removed, family kept).
- Mixed-spelling qualifier joins (round-4 MINOR-3): tier 3 spells
  unknown-qualified families FULLY while mirror-side and
  simple-spelling families mint SIMPLE names
  (`qualifierEquals` is String equality,
  BoundedFrameworkModelQualifierSupport:172-174) — an injection point
  `@com.acme.Qual` no longer joins a candidate spelled `@Qual` /
  mirror-derived. Decline-direction and consistent with contract
  item 7's abstention; recorded here so the implementation review
  does not re-litigate it. Re-joining mixed spellings is follow-up
  scope, not #300.
- Declared compact deltas are exactly (i), (ii), (iv), (v) of §4.2
  (delta (iii) cancelled) — all decline/fabrication-removal direction
  or identity-precision; SIMPLE spellings are byte-identical (R14
  twins).

## 9. GREEN-run and REVIEW_300_01 corrections (the plan follows the code)

The GREEN run and the first adversarial implementation review
(REVIEW_300_01, findings 1-9) corrected four §3/§4 designs; the code
is authoritative, this section records the deltas:

1. **The strip/discovery arms keep the pre-#300 ASCII identifier
   classes** (`WS_QUALIFIED_NAME_ASCII`: lead `[A-Za-z_]`, word `\w` —
   no `$`, no Unicode), NOT the JLS classes §3 sketched. The suite
   pins `$`-truncated strip semantics as load-bearing
   (`JavacResolverAccuracyTest:202` keeps `String@$Ann[]`;
   `JavacFrameworkAnnotationMigrationTest:1014-1030` keeps
   `@Named$k("y")` fields undiscoverable through INJECT_FIELD). The
   `$`-boundary contract item is carried by the OCCURRENCE matcher
   alone (full-name matching, JLS classes) — §8 gains this residual:
   strips truncate at `$`, the javac path is authoritative for
   `$`-shapes.
2. **The tier dispatch preserves main's arm ORDER** (§4.1's
   "tier dispatch" sketch returned before the Resource/bean-name value
   arms, an undeclared delta): the guarded `:238` check runs
   unconditionally at main's exact position; the ONLY qualified
   special-case is `qualified && !canonical-known` → tier 1
   (NON_QUALIFIER suffix → nothing) or tier 3 (full-name mint);
   canonical-known qualified falls through to main's arms unchanged.
   REVIEW_300_01 finding 2 extended delta (ii): foreign-qualified
   `@demo.Resource("x")` / `@com.acme.Bean("x")` now decline (on main
   the simple-suffix key minted `Resource:x`/bean-name families) —
   same fabrication-removal class, pinned by its own cell.
3. **Imports and CLASS_LITERAL are MAXIMAL-POSSESSIVE with post-match
   checks**, not §3's "same collapsing-tail possessive fragment" with
   required suffixes (a required dotted suffix cannot combine with
   possessive tails — the tail eats the dot; the non-possessive copies
   HUNG on tight-dot failure input, probe-killed at 20s, REVIEW_300_01
   finding 1). The explicit-import extractor keeps the required `;`
   (on-demand `.*` lines fail at `*` exactly as pre-#300); the
   on-demand and CDI extractors fold `*` into the tail class and
   post-check the `.*` suffix; CLASS_LITERAL matches maximal names and
   `classLiteralName` post-checks `.class` (malformed names decline).
4. **The capture family admits `@\s*`** (REVIEW_300_01 finding 3):
   `@ Named("a")` is legal token separation and mints like
   `@Named("a")`.
5. The REFACTOR fold (finding 6) ran inside REVIEW_300_01: METHOD and
   INJECT_FIELD splice `STRIP_ANNOTATION_NAME`; the import and class
   literal sites document their own maximal patterns. The §4.4 census
   disposition is recorded in RESOLUTION-300 (finding 8) rather than
   the RED commit body; `canonicalQualifiedAnnotationName` is table
   membership over the three FQN families (finding 5's javadoc
   correction, in-code).

## 10. CodeRabbit PR-#325 folds (round 1 on the PR, all four findings)

1. **(major) Accumulated ws-join stack depth**: the discovery arms sit
   inside repetition loops whose iterations stay resident on the
   matcher stack, so the depth is annotations × joins — 20
   annotations × 60 joins SOE'd at 1MB worker stacks (bot + own
   probes; onset ~1200 total joins). Fix: `WS_QUALIFIED_NAME_DISCOVERY`
   caps the discovery arms' ws-joins at {0,7} (deepest real FQN is 6)
   and the outer annotation loops at {0,31}/{1,31} — worst case 217
   joins, 5.5x below onset; above-cap shapes fail closed
   (undiscoverable, the documented residual). Single-shot sites
   (strips, occurrence matcher, imports) keep {0,64} — each match is
   independent. The k167 lead-cap cell keeps minting through the
   restart mechanism (bound-generic, re-anchoring on the 31-window);
   its message prose updated (plan-sanctioned, behavior-neutral).
2. **(major) Foreign-qualified Resource default enrichment**: the
   tier rule removed `@demo.Resource("x")`'s value family, and the
   suffix-matching `hasAnnotation` guard would compensate by adding
   `ResourceDefault:` — a fabricated family the base never minted.
   Fix: both enrichment guards (TL19 `injectionQualifiers`, JFQF)
   admit only canonical Resource occurrences via
   `hasCanonicalResourceAnnotation` (simple spellings keep the base
   import-binding semantics; the delta is qualified-spelling only).
3. **(minor) U+0000 — round-1 disposition RETRACTED by the round-2
   fold (CR-6)**: the round-1 reply argued ignorable control chars make
   a distinct identifier; a javac receipt disproved that (JLS
   identifiers are equal after removing identifier-ignorable
   characters — `int a\u0000` and `int a` collide). The names now
   normalize ignorables away (see §11/CR-6); the round-1 inline reply
   is superseded by the round-2 reply on the same thread.
4. **(minor) The e2e hostile fixture now discriminates**: the target
   sits exactly at join 64 with more joins behind it — without the
   truncation-decline the bounded match would suffix-match the scope
   and mint the hostile class; with it, nothing. The earlier flat
   ` . b` run glued to `public` pinned only scan-completion.

## 11. CodeRabbit PR-#325 round-2 folds — the open findings' coverage map

Per the coderabbit-review-loop discipline: both bot fields triaged, every
sibling site swept, every use case a named probe with an observed result.
The two round-2 re-anchored findings (stack-depth accumulation, e2e
fixture) closed in §10 at `d908c6e5` with their inline replies.

| # | Requirement (both fields, condensed) | Code location | Probe / evidence | Observed result |
|---|--------------------------------------|---------------|------------------|-----------------|
| CR-1 | Preserve dots followed by whitespace: `@a.b. Named("x")`, `import java. util.List;` must join; fix both shared variants, CAPTURE, TL05/TL06 imports, CLASS_LITERAL; keep stack safety and compact behavior | `SourceMetadataScannerState` — all five fragments gain the join alternative `(?:\s*\.\s*\|(?<=\.)\s*)seg` | `dotBeforeWhitespaceStillJoinsTheName` (all five sites) + hang-class probes at 1MB thread stacks | green: qualifierNames `@a.b. Named("a")` → `[a.b.Named]` (foreign-qualified tier 3); occurrence source `@jakarta.enterprise.context.ApplicationScoped`; `import java. util.List;` → `[java.util.List]`; on-demand → `[java.util]`; CDI → `true`; class literal → `jakarta.x.Foo`; hang probes 0-13ms, INJECT 128×60 298ms |
| CR-2 | Rejected annotation names must not silently drop a qualifier when mirrors are absent — return an abstention | `JavacFrameworkQualifierFamilies.qualifiers` walk: `continue` → `return Optional.empty()` | the mirror-cells in `mirrorMatchesQualifiedCaptureByCanonicalNameOnly` + the malformed cells' JFQF path | green: malformed/past-bound captures decline the whole site (the sentinel/unreadable precedent), matching the in-code comment |
| CR-3 | A suffix of an over-bound class-literal name must never mint independently; skip the complete continued span | `SourceMetadataScanner` proxy-interfaces loop: region-controlled skip over the continued span | `classLiteralOverBoundSuffixNeverMintsIndependently` (the bot's exact 64-join + `.Foo.class` shape) | green: the suffix is skipped whole; nothing inside the span mints |
| CR-4 | A dangling dot after the join limit still continues the name — reject `\s*\.` even with no identifier behind it; a complete 64-join name stays valid | `DOT_JOIN_CONTINUATION` drops the trailing identifier-part requirement | `danglingDotAfterTheBoundContinuesTheName` (the bot's exact `.repeat(63)` + `. Named .` shape) + the 64/65 edges in `stackSafetyBoundedJoinsComplete` | green: the dangling dot declines via the continuation check; the 64-join edge still parses |
| CR-5 | A spaced wildcard import must arm the top-level-Produces shadow term exactly like the compact one | `SourceMetadataScannerTextLayer12.cdiProducerAnnotation` wildcard guard takes ws-tolerant dots | the guard's own k142/k143/k154 suite cells (green in the full lane) + the ws-join probes | green: `import jakarta . enterprise . inject . *;` arms and disarms symmetrically with the compact spelling |
| CR-6 | U+0000 does NOT make a different identifier — JLS identifiers are equal after removing identifier-ignorable characters; handle them in matcher, cursor, plan, and test | `normalizeAnnotationText` (whitespace + `\p{javaIdentifierIgnorable}` stripped) at every name comparison; `parseAnnotation`'s cursor skips ignorables; PLAN-300 §9/§10 corrected | javac receipt (`int a\u0000` vs `int a` collide) + `ignorableControlCharactersNormalizeIntoTheName` | green: `@RequestMapping\u0000(path)` extracts args; `@Named\u0000("a")` → `[Named:a]`; FF control pinned alongside — the round-1 decline disposition is RETRACTED with the owner-visible correction recorded here |
| CR-7 | Preserve declarations that exceed the annotation-prefix cap | DISPOSITION (surface to the owner): newline-separated annotations restart anchor-generically (the k167 mechanism — pinned); the SAME-LINE >31 shape is the fail-closed residual | `annotationPrefixCapIsFailClosedAboveThirtyOne` (40 newline-separated restart; 31 same-line at-cap; 32 same-line above-cap) | green: restart works across lines; same-line 32 declines. The Issue field asks to preserve; the decline is the documented {0,31} residual (decline-direction, beyond real-world Java; the anchored prefix cannot restart inside a header line). OWNER RULING 2026-12-17 (PR #325 thread 4969695889): WAIVED — the iterative-locator improvement is tracked in #330 |

Probes were run, never dispositioned by inspection: all receipts above are
command outputs (the 1MB-thread probe class) or green test cells in
`WsQualifiedAnnotationNameTest`; the push hash lands in the inline
replies.

## 12. CodeRabbit PR-#325 round-3 folds — coverage map

| # | Requirement (both fields, condensed) | Code location | Probe / evidence | Observed result |
|---|--------------------------------------|---------------|------------------|-----------------|
| CR-8 | A qualified capture truncated at an identifier-part char (`@jakarta . inject . Named$Other` → captures `jakarta.inject.Named`) must pair ONLY with a mirror whose canonical name equals the COMPLETE source name; the pairing must not steal the mirror from a later genuine occurrence | `JavacFrameworkQualifierFamilies.qualifiers` walk: qualified capture + identifier-part char after the match → `return Optional.empty()` (site decline; SIMPLE captures keep the designed `$`-truncation + asciiPrefix path) | `qualifiedDollarCaptureNeverStealsTheMirror` (theft case declines, complete-spelling control pairs) + pre-fix probe `Optional[[Named:a]]` proving the theft | green: theft → empty; control → `Named:a`; hostile `$`-run probes 0-22ms |
| CR-9 | The class-literal match and the rejected-name skip consume COMPLETE Java identifiers (including `$`); a restart inside an identifier (`demo . Foo$Bar . class` emitting `Bar`) never happens | `SourceMetadataScannerState.CLASS_LITERAL` classes gain `$`; the skip tail gains `$` | `classLiteralConsumesCompleteIdentifiersAndSkipsConsumedDots` ($ case → `demo.Foo$Bar`) + pre-fix probe `[Bar]` | green: `demo.Foo$Bar` resolves; hang probes 0-13ms |
| CR-10 | A rejected match that ENDED with a consumed dot is a continuation too (skip the suffix whole), and the skip STOPS at a comma so a separate later array element stays discoverable | `SourceMetadataScanner.proxyInterfaceNames` loop: `consumedDot` guard on the skip | the same cell (tight `". Foo.class, Bar.class"` after the bound: no Foo, Bar discoverable) + pre-fix probe `[Foo, Bar]` | green: `[Bar]` only |
| CR-11 | The return-type parity assertion must fail when spaced stripping regresses (the last-token form was insensitive) | `returnTypeStripParity` rewritten as a direct STRIP_ANNOTATION_NAME pin (spaced and compact strip to identical text + explicit stripped residue) | the cell itself (a compact-only regression leaves ` . Named ` residue and fails) | green |
| CR-12 | `@` followed by a non-name character (`@.Broken`) must not disturb the walk (prompt-field fragment, verified by run) | existing behavior: no occurrence ever matches; with a mirror present the site declines (unconsumed-mirror rule); beside a genuine occurrence it is inert | `malformedAtTokenNeverDisturbsTheWalk` (both shapes) + probes | green: decline-safe, pre-#300 parity |

## 13. CodeRabbit PR-#325 round-4 folds — coverage map

| # | Requirement (both fields, condensed) | Code location | Probe / evidence | Observed result |
|---|--------------------------------------|---------------|------------------|-----------------|
| CR-15 | The qualified-name boundary check must skip identifier-IGNORABLE characters after the capture, then decline only if a non-ignorable identifier part or dot continuation follows; the same skip in normalizedAnnotationCapture's dot-continuation check; preserve `$Other` and `\u0000Other` rejection while `\u0000(args)` normalizes into the name | `JavacFrameworkQualifierFamilies` walk: ignorable-skip loop then the part/dot boundary; `DOT_JOIN_CONTINUATION` gains `[\p{javaIdentifierIgnorable}]` to its leading class | the three qualified cases in `qualifiedDollarCaptureNeverStealsTheMirror` (`$Other` → decline, `\u0000("a")` → `Named:a`, `\u0000Other` → decline) | green: all three |
| CR-16 | The class-literal continuation skip applies to ACCEPTED literals too (not gated on `name == null`); complete literals without a continuation keep resolving; later comma-separated elements stay discoverable | `SourceMetadataScanner.proxyInterfaceNames`: the skip runs before the add | the accepted-truncated arm of `classLiteralConsumesCompleteIdentifiersAndSkipsConsumedDots` (`... . class . More . class, Bar.class` after the bound) | green: no `a.s…` prefix, no `More`, `Bar` present |

## 14. CodeRabbit PR-#325 round-5 folds — coverage map

| # | Requirement (both fields, condensed) | Code location | Probe / evidence | Observed result |
|---|--------------------------------------|---------------|------------------|-----------------|
| CR-17 | CLASS_LITERAL and the rejected-name skip use ASCII `\w` — `demo . FooéBar . class` restarts inside the identifier and emits `Bar`; consume or decline COMPLETE Java identifiers (Unicode parts included) in both patterns; add over-bound regression cases for `FooéBar.class` and `Foo$Bar.class` | `SourceMetadataScannerState.CLASS_LITERAL` widens to `\p{javaJavaIdentifierStart}` / `[\p{javaJavaIdentifierPart}.]` classes; the proxy-interfaces skip tail gains `[\p{javaJavaIdentifierPart}]` | `classLiteralConsumesUnicodeIdentifiersWhole` — under-bound `demo . FooéBar . class` → `[demo.FooéBar]` (never `Bar`); over-bound `FooéBar.class` and `Foo$Bar.class` → no suffix, no prefix | green: all four shapes; the boundary family is already JLS-aware at the JFQF qualified-capture check (`isJavaIdentifierPart('é')` → decline), bringing CLASS_LITERAL to the same standard |
| CR-18 | Both Resource guards must accept only canonical occurrences: the qualified spellings `jakarta.annotation.Resource` / `javax.annotation.Resource`, or a SIMPLE `Resource` **bound to one of those imports**; pass the file/import information into the guards | `SourceMetadataScannerTextLayer16.hasCanonicalResourceAnnotation(SourceFile, String)` — the simple spelling counts only when `importedTypes("Resource", file)` contains a canonical FQN; `TL19.injectionQualifiers` plumbs the file (its only callers are the round's own cells); the JFQF guard passes its existing file; no file → the simple spelling declines (fail-closed) | `foreignQualifiedResourceDoesNotMintDefaultFamily` (rewritten): import-bound simple → `ResourceDefault:service`; lookalike-import-bound and unbound simple → nothing; the qualified canonical arms unchanged | green: bound/lookalike/unbound/qualified all as specified. Sibling receipts: the ANNOTATION_NAME_CAPTURE simple-capture truncation at Unicode parts is the suite-pinned `@Named$k` class (unchanged); the import extractors' ASCII `\w` family is the pre-#300 `hasOnDemandImport` cached/fallback split precedent (receipted, same class); a WILDCARD-bound simple spelling also declines (single-type-import rule mirrors the Spring guard family's arm-2 semantics — documented residual) |

## 15. CodeRabbit PR-#325 round-6 folds — coverage map

| # | Requirement (both fields, condensed) | Code location | Probe / evidence | Observed result |
|---|--------------------------------------|---------------|------------------|-----------------|
| CR-19 | The capture-boundary check must read the COMPLETE code point — the Java 17 `char` overloads read only the high surrogate of a supplementary character (`@missing.Named\uD801\uDC00` returned a present `missing.Named` family instead of declining); keep the simple-capture exception and the trailing-ignorable handling | `JavacFrameworkQualifierFamilies.qualifiedCaptureContinues`: the ignorable-skip loop and the part check both go code-point-based (`codePointAt` / `charCount`) | `supplementaryCharacterAtTheCaptureBoundaryDeclines` — no-mirror variant declines (never a present truncated family), mirror-present variant declines (the mirror never stolen), complete-spelling control pairs | green: all three |
| CR-21 | The k167 lead-cap fixture spelled `Ann1(1)` without `@` and the `@interface` members had no `value()` — the claimed 31-annotation restart was unverified (the bot's resolved-thread fixture note, sanctioned by its own instruction) | `FrameworkEntrypointFactsTest.k167BoundedArgumentAlternation` — real `@AnnN(1)` annotations with `int value() default 1;` members | the cell itself, green by run (the lead-cap arm now restarts over real annotation tokens; the ABSTRACT `int value();` spelling is extracted as 128 spurious METHOD matches and crashed the proxy identity with duplicate fact IDs — the pre-existing over-approximation is receipted in #331, the default-member workaround keeps the fixture on the restart mechanism) | green at HEAD |
| CR-22 | The `$`-truncated strips/discovery arms vs #300's identifier-boundary item — the pre-merge Linked-Issues check demands a fix or an explicit owner waiver | OWNER RULING 2026-12-18: DEFERRED — the decision turns on real-world frequency; source-level `$`-named annotations are vanishingly rare in Spring Boot/Quarkus application code (`$` marks binary names; source spellings use `Outer.Inner`), so support is deferred to #332 rather than taken in-PR; the boundary is carried by the occurrence matcher (documented RESOLUTION-300 §3) | the two suite-pinned cells stay green unchanged; the waiver receipt cites #332 | waived-with-deferral |
| CR-20 | Do not count the first compact dot against the ws-join limit — `@a.b` + 64 ws-joins must parse (the CAPTURE variant accepts the same name); include dots in the initial Unicode tail as the ASCII and class-literal variants do; keep the possessive tails, disjoint joins, and final validation | `SourceMetadataScannerState.WS_QUALIFIED_NAME` — the lead tail gains `.` (`[\p{javaJavaIdentifierPart}.]*+`), aligning the code with its own "tight dots collapse" invariant | `compactDotDoesNotCountAgainstTheWsJoinLimit` — `@a.b` + 63 ws-joins + ` . Named` parses (64 ws-joins, the compact `.b` free); the 65-ws-join shape still declines | green: both edges |
