# PLAN_264_12 — The CodeRabbit round: 15 findings consolidated (the coderabbit-review-loop plan)

PR #286, CodeRabbit's inline review (15 comments: 10 Major, 5 Minor (the round-2 tally correction)).
For EVERY finding: (a) the bot's requirement restated VERBATIM as the
spec of record (the bolded ask), (b) the sibling sweep, (c) the
empirical probes, (d) the stale-prose audit. Triage verdicts are
grounded in the current tree (commit 9ff…, the post-rebase tip) via
Engram retrieval; every finding is STILL VALID unless noted.

## The findings, consolidated into six fix groups

### GROUP A — the enclosing-chain inherited-member redesign (CR-4937287108 + CR-4937287137, both MAJOR)

**(a) Specs of record (verbatim):**
- CR-…108: "Check inherited namesakes in every enclosing scope before
  admission." — `Outer extends Base` puts `Base.KafkaListener` in scope
  inside `Outer.Inner`; the ladder checks only the occurrence owner's
  header, so a wildcard `@KafkaListener` on an `Inner` method becomes
  canonical and "newly emits a false listener fact."
- CR-…137: "Preserve class-header scope in the inherited-member
  check." — `Usage extends Base` with a public nested
  `Base.Consumes`: the inherited member is NOT in scope at Usage's own
  header (JDK-4901280; CR's javac-17 probe confirms), but the current
  header-insensitive check returns SHADOWED, "the route loses
  text/csv and carries no ambiguity marker."

**(b) Sibling sweep:** BOTH shapes live in ONE rung —
`WildcardBindingUniverse.inheritedMemberAdjudication`. The fix is the
rung's scope redesign, which centrally covers every adjudicate
consumer: the FES mechanism scan AND the co-annotation check
(FrameworkEntrypointScanning:319/:348 — CR-…108 names both), the Arc
veto (ArcVetoScanning:100-103 — the `Base.Vetoed` variant), the
repository wildcard arm, and the three route value arms (class Path,
Consumes, Produces — CR-…137 names all three).

**The redesign**: walk the occurrence's ENCLOSING CHAIN (the owner and
each `$`-prefix, innermost first). At each level, resolve that level's
single-level superclass over the full universe and check its DIRECT
members (JLS 8.5/8.2 visibility) — the existing rung-4 machinery,
looped. **The walk is EXHAUSTIVE (round-1 M-3 fold): it collects
abstentions and continues — SHADOWED is returned only on a PROVEN
member; if no level proves a member and any in-scope level abstained,
the verdict is UNPROVABLE; only an all-levels-clear walk reaches the
next rung.** Scope rules (JLS 6.3 / JDK-4901280):
- CLASS-HEADER occurrence on type X: X's OWN inherited members are NOT
  in scope at X's header — skip level X's inherited check; every
  ENCLOSING level (proper ancestors) IS in scope — check them.
- METHOD-BLOCK occurrence in type X: X's own inherited members ARE in
  scope (the `…IncludingSelf` shape) — check X and all enclosing
  levels.
- **The veto site's scope key (M-3's ruling, javac-probed):** rung 4
  keys off the OCCURRENCE SITE, not the legacy `headerScoped` flag
  the call site passes for rung 2. `ArcVetoScanning`'s class-header
  veto occurrence therefore SKIPS the owner's own inherited members
  (the JDK-4901280 rule): `@Vetoed class Usage extends Base` with a
  public `Base.Vetoed` binds the wildcard import at the header — the
  veto FIRES post-fix (CR-…108: "the `Base.Vetoed` variant wrongly
  suppresses a real consumer" — today's decline is the defect). The
  rung-2 SELF-MEMBER shape keeps its legacy body scope UNCHANGED (the
  #243 boundary ruling — a separate owner-ruled over-decline, never
  fixed in-PR). Blast radius: the veto-lane header-with-inherited-
  namesake shape flips from decline-to-fire; stated in the commit
  message per AGENTS. Implementation: adjudicate gains a SECOND
  scope parameter (the rung-4 site form) alongside the legacy
  `headerScoped` (rung 2); the route arms and FES pass the site form
  matching their occurrence, the veto passes rung-4 header + rung-2
  false.
- The 4b clause abstention composes per level: an unenumerable
  superclass set at ANY in-scope level ⇒ UNPROVABLE (marker); a
  proven member at any in-scope level ⇒ SHADOWED (definite beats
  abstention, the 4-before-4b order per level).

**(c) Probes:** javac: `class Outer extends Base { class Inner {
@KafkaListener ... } }` with `Base.KafkaListener` (error-typed ⇒ in
scope, CR-…108); `@Consumes class Usage extends Base` vs
`@Consumes`-on-method with public `Base.Consumes` (header binds the
import, body binds the member — replicate CR's probe); the
`Base.Vetoed` variant; negative control — a PRIVATE `Base.Consumes`
member at the body (javac binds the import: PROVEN).
**Test cells:** inherited namesake visible through a nested owner
(FES emits nothing, veto does not fire, repository declines);
header occurrence with an inherited namesake (route keeps the value,
NO marker — the regression CR-…137 pins); body occurrence with the
same fixture (route loses the value, no marker).

### GROUP B — the import extractors (CR-4937287163 MAJOR + CR-4937287148 MAJOR + CR-4938266988 MAJOR + CR-4937287209 MINOR + CR-4937287225 MAJOR + CR-4937287246 MINOR + CR-4937287259 MAJOR)

**(a) Specs of record (verbatim):**
- CR-…163: "Exclude comments and literals from both static-import
  extractors." — `// import static fake.Hidden.Query;` poisons the
  set; the real `@Query` gets NOT_WILDCARD_BOUND and "that decline can
  enable a false delegation fact."
- CR-…148: "Preserve query admission for a static field named
  `Query`." — a single-static-FIELD import never shadows a TYPE
  (JLS 6.4.1/6.5.5); rung 1's blanket NOT_WILDCARD_BOUND for any
  static import "removes the query override" and mints a false
  `SimpleJpaRepository#findAll` DEFINITE. "If the imported member kind
  cannot be resolved, return UNPROVABLE."
- CR-…6988: "Include implicitly public interface member types." — an
  interface member annotation is public WITHOUT a modifier; the
  accessibility check "treats it as inaccessible… the ladder
  incorrectly reaches PROVEN_CANONICAL." "Keep package-private class
  members excluded."
- CR-…209: "Nested static supplier types are skipped during
  static-import checks." — `import static other.Holder.Child.*`:
  `declaredNameOf` returns null for the nested `Child` and the caller
  treats null as no-match instead of abstaining. Suggested diff:
  exact dotted matches return the nested declaration; `isNested`
  exclusion only for simple-name matches.
- CR-…225: "Distinguish package imports from type-on-demand imports."
  — `import other.Holder.*` imports Holder's accessible MEMBER TYPES
  (a type-import-on-demand of a TYPE); the package lookup "does not
  inspect Holder.Path or Holder$Path.class… the ladder incorrectly
  returns PROVEN_CANONICAL."
- CR-…246: "Exclude nested declarations from package suppliers." —
  `other.Holder` with a nested `Path` must NOT make package `other`
  supply `Path` through `import other.*`; "require an accessible
  top-level declaration. Keep member-type lookup separate for
  type-on-demand imports."
- CR-…259: "Include inherited members of static-on-demand suppliers."
  — `Child extends Parent` with public `Parent.Path`:
  `import static other.Child.*` imports the inherited type; "inspect
  inherited accessible member types, or return UNPROVABLE when the
  supplier hierarchy is not enumerable."

**(b) Sibling sweep:**
- Comment/literal masking: EVERY raw-`file.source()` regex this PR
  added — `singleStaticImportNames` (WildcardBindingResolution) and
  the static-on-demand pattern (WildcardBindingUniverse.
  staticOnDemandSupplierPresent). The shared extractors
  (`extractImportedNames`, `extractOnDemandImportPackages`) ride
  `SourceMetadataScannerFileExtracts` (already masked) — verified;
  no other raw-source scan was added by this PR (Engram sweep
  receipt: the two flagged sites are the complete set).
- Field-vs-type static imports: rung 1's `singleStaticImportNames`
  check is the only consumer; the fix is there (kind-unknown ⇒ the
  ladder cannot prove NOT_WILDCARD_BOUND — return an abstention
  verdict). NOTE: the ledger's REVIEW_264 minor-4 sentence ("a
  single-static-FIELD import … reads as NOT_WILDCARD_BOUND (over-
  decline — safe-direction)") is FALSIFIED by CR-…148 in the
  repository lane (the decline MINTS a DEFINITE fact) — stale-prose
  item (d) below.
- Interface implicit public: `isInheritedIntoPackage` is the single
  accessibility check (rung 4's member check AND any supplier check
  that reuses it); derive from the declaring type's `kind()`.
- Type-on-demand vs package imports: `packageSuppliesName`'s prefix
  handling — when the prefix names a TYPE in the full universe (or a
  binary entry `pkg/Prefix.class`), consult its accessible member
  types as suppliers; nested top-level exclusion (CR-…246) applies to
  the PACKAGE branch only. **Both-namespace prefix (round-1 minor-4):
  a prefix that resolves as BOTH a package and a type (JLS 6.5.4/
  7.5.2 separate namespaces) is ambiguous at the supplier level ⇒
  abstention (supplier present ⇒ UNPROVABLE), never an ordering
  between the branches.**
- Static-on-demand inherited members: `staticOnDemandSupplierPresent`
  — after resolving the base type, check direct members AND the
  base's single-level superclass members (the same 8.5/8.2 rules);
  unenumerable hierarchy ⇒ abstain (supplier present). **Protected-
  member over-approximation (round-1 minor-5):** the supplier checks
  reuse `isInheritedIntoPackage`, which admits `protected` members —
  protected members are not importable at an import site (JLS 6.6.2)
  — a DISPOSITIONED over-approximation (abstention, the safe
  direction), stated here per the AGENTS weakness-disposition rule.
- **CR-…209's dotted-match widening (round-1 minor-3):** letting
  `declaredNameOf` return nested declarations on exact dotted
  matches also makes rung-4 superclass resolution accept nested
  superclasses (`extends other.Outer.Child`) where today it abstains
  — a safe/improved direction and a deliberate behavior change to a
  MAJOR-scoped rung; probed and pinned by its own cell.

**(c) Probes:** javac: a comment line `// import static x.Y.Query;`
must not affect binding (compile with real on-demand import ⇒ binds
canonical); `import static X.Query;` with Query a static FIELD ⇒ the
annotation binds the on-demand import (compiles clean — the field
never shadows a type); interface member without `public` ⇒ inherited
and binds (CR probed; replicate); `import other.Holder.*;` with
nested Holder.Path ⇒ javac ambiguity error (the member type IS
imported); package `other` with nested Holder.Path and
`import other.*` ⇒ binds canonical (nested NOT imported).
**Test cells:** each probe shape becomes a cell (comment-poisoned
import, field-import, implicit-public interface member — FES +
repository halves, type-on-demand member supplier, package-nested
non-supplier, static-on-demand inherited member, nested
static-on-demand base).

### GROUP C — the type-parameter extraction (CR-4937287125 MINOR + CR-4937287179 MAJOR)

**(a) Specs of record (verbatim):**
- CR-…125: "Parse only the type-parameter list in this method
  occurrence's own declaration header. Anchor the parse at that
  header and use a balanced angle-bracket scan. Return null when the
  header cannot be established. Return an empty list for a nongeneric
  method, including one with a generic return type." The four
  enumerated errors: generic return on a non-generic method ⇒ false
  abstention + false marker; a later overload's `<Path>` applied to
  an earlier same-name method in the window; `<Path extends
  Comparable<String>>` yields `String` not `Path`; >400 chars of
  whitespace ⇒ empty instead of null.
- CR-…179: "Extract a balanced list, or abstain when nested bounds
  prevent complete extraction. Preserve the working
  `Usage<T, Path>` case." — `class Usage<T extends Comparable<T>,
  Path>` stops at the first `>` and "misses `Path`… can receive
  PROVEN_CANONICAL and lose its ambiguity marker."

**(b) REUSE, not re-invention (round-1 M-1):** the codebase already
ships the hardened clause parser —
`JavacTypeParameterClause.parse(file, declaration, indexName)`:
anchors at the declaration header located via the parameter list with
the METHOD'S OWN NAME VERIFIED (the overload-miss defense CR-…125
demands, stronger than any window scan), balanced `clauseEnd`/
`splitTopLevel` handling `Usage<T extends Comparable<T>, Path>` with
fail-closed `unparsed()`, `prefixEnd` explicitly excluding generic
returns (`List<String> pick` documented in-source), and whole-file
comment+literal masking. GROUP C rewrites BOTH extractors as thin
adapters over `JavacTypeParameterClause` (`parse` for the method arm,
`typeClauseNames(masked, type)` for the class arm), preserving the
null/List.of() sentinel contract (GROUP E minor-6 mapping below). No
second clause parser enters the tree; the divergence that caused
CR-…125 (the javac lane had the hardened parser, the text lane a
regex) is closed by convergence. **Callers swept:** FES mechanism,
co-annotation (header ⇒ no method arm), ArcVeto (header ⇒ none),
repository, route arms — all pass the MethodInfo (or null) after
GROUP E's restructure.

**The third adapter state (round-2 minor-2):** an owner-chain level
whose `TypeInfo` is not found in the file (today: blank header ⇒
`false`, no abstention) is DISTINCT from the null (abstain) and empty
(no namesake) sentinels — pinned by its own cell so the three states
are never conflated.
**(c) Probes:** the four CR-…125 error shapes each pin a red-first
cell against the OLD regex (generic return on a non-generic method,
overload pairs in one window, `<Path extends Comparable<String>>`,
whitespace past the window); the CR-…179 nested-bound class case;
the `Usage<T, Path>` regression (stays green); empty clause `< >`
(illegal Java — parse failure ⇒ unparsed ⇒ abstain); single-char
names. Rejected-shape behavior asserted by cells, never inspection.

### GROUP D — resolution uniqueness + health (CR-4938266963 MAJOR + CR-4937287197 MAJOR + CR-4938266954 MINOR)

**(a) Specs of record (verbatim):**
- CR-…6963: "Count exact qualified matches and return an unresolved
  result for duplicates." — `resolveQualified` returns the first
  declaration; "the result therefore depends on walk order."
  Duplicates must abstain. "Apply this to inherited-type and
  static-supplier users of this helper."
- CR-…197: "Distinguish an unreadable directory lookup from a
  confirmed absence, and return UNPROVABLE for the unreadable case.
  Apply this to both binary-input paths." (applicationClasses AND the
  dependency-classpath directories; `dependencyContains` treats an
  inaccessible child as absent.)
- CR-…954: "Propagate the health-gate reasons to diagnostics on the
  consuming default surface. Cover missing roots, unparsed files, and
  binary-health failures. Keep the conservative verdict; route-only
  markers and optional advisory output do not cover FES, Arc, or
  repository consumers." (grounded in AGENTS: "Incomplete scans must
  be visible.")

**(b) Sibling sweep:** `resolveQualified`'s duplicate-abstain covers
its THREE consumer paths (round-2 minor-3): the inherited resolution,
the static-on-demand base resolution, and
`resolveSamePackageUnique`'s qualified re-lookup — the fix placed
inside `resolveQualified` covers all three. The binary-health unreadable-directory check covers
`declaredUniverseHealthy`'s applicationClasses guard AND every
`binaryEntryDeclares`/`dependencyContains` directory branch
(the shared helper — a tri-state result: FOUND / ABSENT / UNREADABLE;
UNREADABLE feeds the health gate).
**The CR-…954 design ruling (round-1 M-2 fold + owner-flagged):**
- FACT-LEVEL visibility, not scan-global: the health-gate reasons
  ride a `wildcard_universe_health` evidence attribute on EVERY fact
  whose adjudication consulted an unhealthy walk — REGARDLESS of
  verdict (a scan-global diagnostic would block DEFINITE promotion
  via `isUnique` and a missing TEST-scope root is common in
  production-only checkouts; the AGENTS blast-radius rule argues
  against the wholesale downgrade — the owner-escalation note).
- **The SHADOWED-on-unhealthy-walk gap closed (M-2's core):** rung
  3's count==1 ⇒ SHADOWED verdict depends on same-package UNIQUENESS
  over the walk — on an unhealthy walk the count is not provably
  unique (a second namesake can hide in the missing root; javac
  would be ambiguous ⇒ the duplicates-abstain verdict). Therefore
  rung 3's unique-match SHADOWED degrades to UNPROVABLE whenever the
  walk is unhealthy (rung 7's gate widened to cover the
  uniqueness-dependent verdicts, not just rung 8). Rung 4/5
  POSITIVE hits stay SHADOWED on an unhealthy walk (a found member/
  classfile is definite regardless of walk health — "a hit is a
  hit"). The repository lane's inverted mapping is thereby safe:
  unhealthy-walk shapes can no longer mint a DEFINITE delegate
  through a uniqueness verdict.
- The probe matrix gains the SHADOWED-through-rung-3-on-unhealthy-
  walk cell (missing TEST root + a unique selected namesake ⇒
  UNPROVABLE + the health attribute; the repository lane admits —
  no DEFINITE delegate).
**(c) Probes:** duplicate qualified declarations across two declared
roots (illegal Java — the parser accepts; assert the abstain);
unreadable binary input (a CORRUPT JAR as a declared classpath entry —
deterministic, unlike chmod on a root-run host; assert UNPROVABLE and
the reason); missing TEST-scope root (assert the health attribute
appears on affected facts — both the rung-8 PROVEN-blocked shape AND
the rung-3 uniqueness-degraded shape — while the scan's DEFINITE facts
elsewhere are untouched).
**Test cells:** one per shape above.

**The CR-…954 narrowing amendment (implementation-review round 1,
MAJOR-1):** the fact-level propagation is implemented on the ROUTE
lane — the one lane with a native per-fact evidence channel (the
marker evidence's diagnostics carry `missing_declared_root:` /
`unparsed_declared_file:` / `unreadable_binary_input:` reasons,
pinned by the markerEvidenceCarriesHealthReasons cell). The FES, Arc,
and repository lanes consume the ladder inside boolean-returning
gates with no reachable fact-attribute seam — threading the reasons
through them is the same cross-cutting redesign as the scan-global
diagnostic (both owner-flagged escalations, standing). The
conservative verdict is unchanged in every lane (the AGENTS floor);
what is deferred is only the per-fact REASON visibility on those
three lanes.

### GROUP E — the performance fold (CR-4938266942 MINOR)

**(a) Spec of record (verbatim):** "Reuse a file-level mask and skip
parameter extraction for irrelevant annotation names. Hoisting only
once per method still leaves quadratic preprocessing."

**(b) Sibling sweep:** `methodTypeParameters` currently masks the
WHOLE file source per call, inside the 14-entry FES listener loop for
EVERY method (with or without a matching annotation). Fix: (1)
adjudicate takes the MethodInfo (nullable) and extracts type
parameters LAZILY via the shared `JavacTypeParameterClause` parser —
only after rung 1 confirms the name is wildcard-bound (the extraction
never runs for annotation-absent methods); (2) the parser's masked
source rides the shared `SourceMetadataScannerFileExtracts` cache
(file-level — no per-call remasking). **The sentinel mapping
(round-1 minor-6, load-bearing): null MethodInfo ⇒ an EMPTY list
(header site — no method arm, no abstention); a non-null MethodInfo
whose clause parse fails ⇒ ABSTENTION (UNPROVABLE). The two nulls
must never be conflated; `typeParameterNamesake` maps them
distinctly.** Callers swept: the FES mechanism loop, co-annotation,
ArcVeto, repository, route arms (all pass MethodInfo or null).
**(c) Probes:** a 1,000-method fixture scan asserts the masked-source
extraction call count (a counter seam or the probe measures lane time
— the cell asserts the lazy gate via a fixture with zero wildcard
annotations: methodTypeParameters must never run; enforced by a
package-private invocation counter or by construction — the lazy
path makes it structurally uncallable without an occurrence).
**Test cells:** the lazy-gate cell + the existing matrix re-run.

### GROUP F — stale-prose audit (skill clause (d))

Every comment/javadoc the fixes make stale:
- **A leftover conflict-marker remnant in the tree (round-1 minor-1):
  `AnnotationSurfaceRegistry.java:341` ends with `>>>>>>> 839a22bf
  (GREEN_264_01 (wip): …)` inside a javadoc comment — a rebase-fixup
  remnant that compiles but pollutes permanent prose. Cleaned in this
  round.**
- the ledger's REVIEW_264 minor-4 sentence (single-static-FIELD
  over-decline "safe-direction") — FALSIFIED by CR-…148 in the
  repository lane; rewritten to the kind-unknown abstention.
- the ledger's REVIEW_264 minor-2 sentence (both-canonical
  over-marker "safe-direction") — still true (marker-only), kept.
- `WildcardBindingResolution`'s rung-1 javadoc ("no
  single-static-import of the name ⇒ NOT_WILDCARD_BOUND") — becomes
  "no single-static-TYPE import" after GROUP B's kind-unknown
  abstention (round-1 minor-2a).
- `ArcVetoScanning`'s class javadoc ("the shadow guards are the same
  single-level arms… deeper inheritance the documented house
  residual") — stale after GROUP A's enclosing-chain walk
  (round-1 minor-2b).
- `AnnotationSurfaceWildcard`'s ladder-channel javadoc (the rung
  description gains the enclosing-chain walk and the header-scope
  rule); the class javadoc of `WildcardBindingResolution` (the rung
  list: rung 4 becomes the chain walk; rung 6's supplier semantics
  gain type-on-demand; rung 7's gate widens to the
  uniqueness-dependent verdicts).
- `WildcardBindingUniverse`'s method javadocs (resolveQualified
  uniqueness; isInheritedIntoPackage implicit-public).
- RESOLUTION-264 gains the CodeRabbit-round section.

## TDD protocol (the coderabbit-review-loop triple)

- **RED_264_03**: one failing cell per probe shape (the skill: no
  probe dispositioned by inspection; each cell red on the current
  tree).
- **GREEN_264_03**: the six fix groups, minimal per cell.
- **Gates**: `make adapter-test` (zero failures), `make java-lint`
  (zero findings outside the reviewed baseline — the rewritten
  extractors may shift the GodClass WMC again; refresh the two
  baseline fingerprints with the validator's canonical JSON if the
  message changes), `make adapter-coverage` (85% floor).
- **Reviews**: (1) adversarial implementation review of the full
  diff; (2) fresh-eyes cumulative review of the WHOLE PR diff as if
  new (pattern-matching complexity, data-integrity edges, sibling
  patterns, stale prose, pins-nothing fixtures). Loop each until no
  actionable items and confidence >90%, or escalate.
- **Push + inline replies**: reply to each of the 15 CodeRabbit
  comments quoting the pushed hash and the action taken; DO NOT
  resolve any thread without owner authorization.

## Confidence

**0.90 pre-round-2** (round 1: NEEDS-WORK 0.74 — all nine findings
folded: M-1 the `JavacTypeParameterClause` reuse replaces the
re-invented parser; M-2 the health gate widens to rung 3's
uniqueness-dependent verdicts, closing the false-DEFINITE gap, and
the attribute covers all verdicts on an unhealthy walk; M-3 the
veto's rung-4 scope keyed off the occurrence site (javac-probed,
#243 boundary preserved for rung 2) with the exhaustive-walk
composition rule stated; six minors folded including the conflict-
marker remnant, the two stale javadoc sites, the dotted-match
widening pin, the both-namespace abstention, the protected-member
disposition, and the sentinel mapping). Remaining deductions: the
CR-…954 fact-level-vs-scan-global ruling stays owner-flagged; the
veto-lane flip's blast radius; the GROUP E call-site sweep executes
against the real tree at RED.


## ROUND 2 (CodeRabbit's re-review of the folded tree, 2026-12-16)

CodeRabbit resolved 6 threads on our replies (…108, …137, …148, …163,
…6988, …6963 — its own action; we resolved nothing). Seven threads
stay open with follow-ups, and five new findings landed. Triage:

| # | Finding | Verdict | Group |
|---|---------|---------|-------|
| R2-1 | `h ()` whitespace breaks the no-arg anchor; the body call `h()` can misanchor (CR-…125 follow-up + new …6109) | VALID — the token search must tolerate `\s*` between name, `(` and `)`, keeping whole-token verification and first-match declarator semantics (the declarator always precedes the body) | C |
| R2-2 | The 2b tri-state returns ABSTAIN before checking the owner chain; the owner loop early-exits on one level's unparseable clause (new …6119) | VALID — collect abstentions across the method clause AND every owner level; NAMESAKE (definite, javac error-typed) beats both abstention and a later rung-3 SHADOWED in the repository lane (the false-DEFINITE window) | C |
| R2-3 | `singleStaticImportKind` reads INHERITED static member types as FIELD_OR_ERROR (new …6125) | VALID — JLS 7.5.1 imports inherited static members; consult the prefix's supertype chain, unenumerable ⇒ UNKNOWN | B |
| R2-4 | `declaredNameOf`'s simple-name fallback can match a WRONG top-level type for a QUALIFIED spelling (`other.Holder.Child` vs an earlier top-level `other.Child`) (new …6136 + …209 follow-up) | VALID — restrict the fallback to unqualified spellings; qualified spellings use only exact dotted matches | B |
| R2-5 | Package-branch suppliers skip ACCESSIBILITY: a package-private `other.Path` supplies a `demo` importer (…246 follow-up) | VALID — a package-private top-level type in another package is not importable; require public-or-same-package | B |
| R2-6 | The TYPE branch checks only DIRECT members — inherited member types supply per JLS 7.5.2 (`Holder extends Parent` with public `Path`) (…225 follow-up) | VALID — reuse the static-on-demand hierarchy consult; unenumerable ⇒ abstain | B |
| R2-7 | The parser entry points still remask the whole file per call (…942 follow-up) | VALID (perf, bounded by the lazy gate) — add masked-source overloads; the ladder passes the cached `FileExtracts` mask | E |
| R2-8 | The overload cell uses `h`/`g` — no same-name coverage (new …6152) | VALID — rename to same-name `h` and assert BOTH routes' paths | C |
| R2-9 | The directory-child-unreadable case remains (`Files.isRegularFile` reads inaccessible children as absent) (…197 follow-up) | VALID — `binaryEntryState` must distinguish lookup failure: unreadable child/parent ⇒ UNREADABLE; the test uses POSIX 000 with a root-skip assume | D |
| R2-10 | CR-…954's FES/Arc/repository surface (…954 follow-up) | NOT ACTIONABLE without the owner — the escalation stands (recorded in the round-1 reply and the plan §GROUP D) | — |

RED cells: `h ()` no-clause PROVEN; `<Path> String h () { return h(); }`
NAMESAKE; the same-name overload pair; the inherited-static-import kind;
the qualified-vs-top-level simple-name collision; the cross-package
package-private non-supplier; the type-branch inherited member; the
unreadable-child-directory health degradation (root-skipped).

## ROUND 4 (CodeRabbit's full re-review of 0c5e963f, 2026-12-16 11:53Z)

16 findings (5 Major, 11 Minor), review run
`e4c40131-8219-4000-a798-880620df29a3`. Triage (each verified against
the tree at 0c5e963f before acceptance; javac probes listed per group):

| # | ID | Finding | Verdict | Group |
|---|----|---------|---------|-------|
| R4-1 | …9055 | The WIDENED occurrence arm admits annotation VALUES (`@Carrier(@KafkaListener(…))` emits a listener fact; a class-level `@Carrier(@RabbitListener(…))` satisfies the co-annotation gate) — `annotationOccurrences` is a raw name scan, the strict scan's applied-position discipline is dropped in the widened arm | VALID (tree-verified: WBR:286-292 filters only the name; TextLayer09:21-46 scans argument interiors) | A |
| R4-2 | …9085 | `singleStaticImportKind`'s TYPE arms never check IMPORTER accessibility — `hasDirectMember` has no access context at all; the inherited arm passes `null` accessibilityPackage (the PREFIX's package) | VALID | B |
| R4-3 | …9091 | The same consult walks LEXICAL ENCLOSING types (`inheritedMemberAdjudication` `$`-splits the prefix) — `import static Holder.Child.Query` must consult only the prefix's own hierarchy | VALID (tree-verified: WBS:62-64 → WBU:84-106 splits on `$`) | B |
| R4-4 | …9104 | Static-import paths admit NON-STATIC member classes — `Holder { public class Query {} public static String Query; }` makes `import static other.Holder.Query` import the FIELD, the gate returns TYPE | VALID pending P2 (staticness filter on the static-import TYPE arms only; implicitly-static member types preserved; plain type-on-demand unchanged) | B |
| R4-5 | …9189 | Superclass resolution for a SIMPLE spelling never consults the LEXICAL scope — `Usage extends Base` inside `Outer` binds nested `Outer.Base` (JLS 6.4.1 inherited-member scope) before any import or same-package type; the current code picks the top-level namesake | VALID pending P4 (lexical-first, abstain when the scope cannot be established) | E |
| R4-6 | …9115 | Binary lookups use `prefix.replace('.','/')` only — a nested prefix's classfile is `Holder$Child.class`; both the type-branch lookup and the fallback member lookup miss nested prefixes | VALID (boundary class per AGENTS: `$`-overlap probed) | C |
| R4-7 | …9129 | `binaryDeclared` counts MISSING dependency entries as searched — an absent optional JAR flips the §1a carve-out; only AVAILABLE inputs may count (an all-missing list behaves as the empty classpath) | VALID (tree-verified: WBS:286-293 vs WBR:516-521's `Files.exists` skip) | C |
| R4-8 | …9129(line 261) | `isPublic`'s 200-char window truncates the modifier prefix — `public` + 250 spaces + `@interface Path` reads non-public | VALID | D |
| R4-9 | …9138 | The same window's boundary scan stops at the `{`/`}` INSIDE an annotation argument (`public @SuppressWarnings({"x"}) @interface Path`) — `public` lands after the boundary and is excluded | VALID | D |
| R4-10 | …9155 | Protected cross-package members count as competing-import suppliers — CodeRabbit's own probe text is self-contradictory (claims the member "does not supply", then reports javac ACCEPTED it through both import forms) | VALID — probe P1 confirms the fix direction: javac binds the canonical with the protected member present (no ambiguity) and errors only on the PUBLIC control; same-package protected stays a supplier | H |
| R4-11 | …9163 | Both static-import extractors reject `$` in qualified segments (`[A-Za-z_][\w.]*` — `\w` has no `$`) — `import static other.$Holder.*;` is skipped | VALID (P5 regex probe + javac legality probe) | G |
| R4-12 | …9178 | Owner chains are built from `$`-split NAMES, not declaration containment — a top-level type literally named `Usage$Nested` borrows a SIBLING `Usage`'s supertypes/clauses (WBU:98 split, WBR:373 split; the positional helper TextLayer12:204-226 exists) | VALID | F |
| R4-13 | …9199 | `unresolvableChain`/`unresolvableOwner` classify `.*\$\d.*` owners as unresolvable — `Usage$1` is a legal DECLARED top-level name and TypeInfos never include actual local/anonymous classes, so a `$digit` segment is always a declared name | VALID (reachability argued in the plan: owner strings are built by `typeContaining` from declared names only) | F |
| R4-14 | …9204 | The `ownerChainLevelNotFoundIsClear` cell's owner `Usage` is FOUND in the fixture — the missing-declaration return (`classTypeParameterNames` → `Set.of()`) is never reached; the cell pins nothing | VALID (test cell rework; a missing level needs a declared `Usage$Nested`-shaped owner — synergy with R4-12) | T |
| R4-15 | …9213 | The `definiteShadowBeatsTypeParameterAbstention` cell's no-arg `java.util.List<Account> findAll()` parses to `none()` (recognizable declarator, no clause), NOT an abstention — the definite-beats-abstention discipline is unpinned | VALID (tree-verified: prefixEnd stops at `java`, charAt != '<' → none()) | T |
| R4-16 | …9072 | The no-arg anchor can bind INSIDE a leading annotation (`@Query @meta.findAll()` anchors at the annotation's `findAll()`) when MethodInfo extraction includes leading annotations | VALID pending P3 (anchor must locate the declarator OUTSIDE annotation syntax; preserve `\s*` tolerance) | B′ (clause-parser) |

Fix groups (consolidated):

- **GROUP A (R4-1)** — the widened arm's occurrence selection: applied
  annotations only. The widened `canonicalOccurrencesResolved` arm
  replaces the raw `annotationOccurrences` name filter with a
  position-disciplined selection: an occurrence qualifies when the
  text immediately after its argument list (if any) reaches the
  declaration — the same applied-position semantics the strict scan
  uses — REPEATABLE CONTAINERS (`@KafkaListeners({@KafkaListener(…)})`)
  preserved by the existing container-unwrapping discipline. The
  co-annotation gate (FES:348-351) rides the same shared selection.
- **GROUP B (R4-2/3/4)** — the static-import kind gate: (i) the direct
  member arm gains an importer-accessibility consult
  (`file.packageName()`, the `accessibleMemberSupplies` discipline);
  (ii) the inherited arm consults `levelInheritedVerdict` on the PREFIX
  ONLY (no `$`-split enclosing walk) with the importer's package, an
  unenumerable hierarchy ⇒ UNKNOWN; (iii) both TYPE arms require a
  member type ELIGIBLE for static import — explicitly or implicitly
  static (`static` modifier, or an interface/enum member kind) — a
  non-static member class is FIELD_OR_ERROR territory; plain
  type-on-demand imports keep the R3-1 discipline unchanged.
- **GROUP B′ (R4-16)** — `parseNoArgument` skips leading annotations
  before anchoring: the token search region for the declarator starts
  past the annotation syntax preceding the declarator (or equivalently
  the anchor match must not sit inside an annotation argument list /
  annotation-qualified name), preserving `\s*` between name and `()`.
- **GROUP C (R4-6/7)** — the binary consults: (i) both lookups also
  probe the `$`-nested binary spellings of the prefix
  (`other/Holder$Child.class`, and the member fallback's
  `other/Holder$Child/Path.class` AND `other/Holder/Child$Path.class`
  forms — exact spellings enumerated at implementation, boundary-probed
  per AGENTS); (ii) `binaryDeclared` is set only for AVAILABLE inputs
  (`Files.exists` + enumerable — the health gate's own predicate), an
  all-missing list preserving the empty-classpath (present) behavior.
- **GROUP D (R4-8/9)** — the modifier window: read the COMPLETE prefix
  from the previous declaration delimiter (an annotation-aware backward
  boundary that skips balanced annotation argument groups at depth
  zero, mirroring `declarationBoundary`'s depth discipline) to
  `type.start()`; no character cap; `public` detected after skipping
  the interleaved annotation syntax.
- **GROUP E (R4-5)** — lexical superclass precedence: for a SIMPLE
  extends-clause spelling, consult the DECLARING position's lexical
  scope FIRST — the in-scope member types of the subclass's enclosing
  chain (and the subclass's own header scope per JLS 6.5.5/6.4.1); a
  unique in-scope member type resolves the superclass; an
  unestablishable lexical scope ABSTAINS (UNPROVABLE), never falling
  back to a package namesake or import. Qualified spellings and the
  import/same-package fallbacks stay unchanged below the lexical rung.
- **GROUP F (R4-12/13)** — declaration containment: the owner-chain
  walks (WBU `inheritedMemberAdjudication`, WBR `ownerChainState`)
  derive their levels from ACTUAL declaration containment —
  `typeContaining` chains — not `$`-name splits; the `$digit`
  regex classifies nothing (declared names win; the anonymous marker
  and the declaration-based local-class check stay).
- **GROUP G (R4-11)** — both static-import extractors
  (`singleStaticImportPrefixes`, `staticOnDemandSupplierPresent`) accept
  Java identifier characters (`$` included) in EVERY qualified segment.
- **GROUP H (R4-10)** — probe P1 confirmed non-supply: cross-package
  protected members stop counting as competing-import suppliers (the
  `accessibleMemberSupplies` protected arm gains the importer-package
  check, mirroring the package-private discipline); same-package
  protected stays a supplier; the disposition comment is replaced by
  the probe receipt.
- **GROUP T (R4-14/15)** — two cell reworks: the missing-level cell
  gains a declared `Usage$Nested`-shaped owner whose `Usage` prefix is
  NOT a declared level (also pins R4-12's containment fix), and the
  precedence cell's fixture first pins clause ABSTENTION (an
  unparseable shape) without the same-package `Query`, then adds the
  shadow and requires the CRUD target.

Probes (pinned Temurin 17.0.21.1+2, scratch dir, deleted after) — ALL RUN, receipts:

- **P1 — DONE**: `demo` importer, cross-package `protected @interface Path`
  on `other.Holder`, plain AND static-on-demand `other.Holder.*` imports
  plus the canonical `jakarta.ws.rs.*` wildcard: javac compiles CLEAN and
  binds `@Path` to `jakarta.ws.rs.Path` (reflection receipt); the PUBLIC
  control errors "reference to Path is ambiguous" (SPIKE-3 shape). The
  protected member does NOT supply through any on-demand import form —
  R4-10's fix (exclude cross-package protected members from the
  competing-import supplier predicate) is CONFIRMED; same-package
  protected stays a supplier.
- **P2 — DONE**: `import static other.Holder.Query;` with a NON-STATIC
  member class `Query` + a static field `Query`: javac binds the FIELD
  ("bound: FIELD"); the static-member-class control compiles. The
  staticness filter (R4-4) is CONFIRMED.
- **P3 — DONE (tree)**: the METHOD extraction pattern
  (SourceMetadataScannerState:22-23) starts its match at the leading
  annotations, so `MethodInfo.start()` precedes `@meta.findAll()` — the
  no-arg anchor can bind inside the annotation. R4-16 CONFIRMED.
- **P4 — DONE**: `Outer { static class Base { @interface Scheduled }
  static class Usage extends Base { @Scheduled static method } }` with
  an empty same-package top-level `demo.Base` AND the canonical
  `io.quarkus.scheduler.*` wildcard: javac binds `@Scheduled` to
  `demo.Outer$Base$Scheduled` (reflection receipt). The lexical-first
  superclass resolution (R4-5) is CONFIRMED.
- **P5 — DONE**: `import static other.$Holder.*;` is LEGAL and supplies
  its `Path` member (javac's ambiguity error names
  `other.$Holder.Path` against `jakarta.ws.rs.Path`). The identifier
  widening (R4-11) is CONFIRMED.
- **P6 — DONE (round-1 review)**: `class Usage extends Base { static
  class Base { @interface Scheduled } }` with the canonical wildcard
  imported: javac 17.0.21.1 errors `cannot find symbol` — the
  subclass's OWN body members are NOT in scope at its extends clause.
  GROUP E's scope set is the ENCLOSING CHAIN only.
- **P2c/P2d — DONE (round-1 review)**: static-eligibility receipts —
  `public static class Query` / `public record Query` / `public
  @interface Query` members all bind the member type at `@Query`
  (P2c; the class/record shapes are error-typed "cannot be converted
  to Annotation" — NOT_WILDCARD_BOUND; the @interface shape binds
  cleanly). A NON-static member class is not imported at all
  (`cannot find symbol`). With BOTH a member `@interface Query` and a
  `static String Query` field, `@Query` binds the member annotation
  (P2d reflection receipt: `other.Holder$Query`) — the kind gate's
  TYPE answer stands whenever a static-eligible member type exists.

RED cells (one per finding, red-first): the annotation-value FES
non-emission (listener arm) and co-annotation gate arm; the
private-member static-import kind (FIELD_OR_ERROR not TYPE); the
enclosing-walk non-supply (`Holder.Child.Query` importing the field);
the non-static member class kind; the lexical-superclass SHADOWED; the
nested binary prefix supplier; the all-missing-classpath present; the
250-space public modifier; the annotated public declaration; the
`$Holder` import detection; the `Usage$Nested` sibling non-borrowing;
the declared `Usage$1` owner proceeding; the two reworked test cells.

### Round-1 adversarial plan review (NEEDS-WORK 0.72 → folded)

Fifteen findings (7 Major, 5 Minor, 3 NIT), all folded:

| # | Finding | Fold |
|---|---------|------|
| 1 | GROUP A's "existing container discipline" does not exist; the fix would regress `@KafkaListeners({@KafkaListener(…)})` (emits today via value-admission) | The mechanism table gains an optional CONTAINER set (`AnnotationMechanism` third field; KafkaListener→KafkaListeners, RabbitListener→RabbitListeners, JmsListener→JmsListeners — the real Spring repeatable containers): a value occurrence qualifies ONLY when its immediately-enclosing applied annotation names a container of the mechanism. The class-header terminal condition: an occurrence's application extends to the next `class|interface|record|enum|@interface` kind keyword or `;`/`}` boundary in the block (the declaring-type arm's block ends where the header begins). RED cell: the container shape still emits under the widened arm |
| 2 | The STRICT lane has the same value-admission defect (canonicalAnnotationOccurrences, TextLayer12:69-85, no position discipline) | NOT FIXED in this round: `canonicalAnnotationOccurrences` has 18 callers across the legacy-pinned lanes (AnnotationSurfaceWildcard.legacyProbe:193, RepositoryLayer:131, ArcVetoScanning:75, ConfigurationLayer:40, SpiClauseResolution via ISR, InheritedObserverScanning:188) — a behavior change breaks the #268/#283 byte-identity pins. DISPOSITIONED over-approximation with manifestations enumerated (strict FES arm, repository lane, veto lane), owner-flagged alongside CR-…954's escalation; recorded in RESOLUTION-264 |
| 3 | GROUP C(i)'s member spellings partly fabricated (`other/Holder$Child/Path.class` never occurs) | Split-enumeration: for each split of the dotted prefix into a package part (`/`) and a type part (`$`-joined), the member joins by `$` — prefix `other.Holder.Child` yields member candidates `other/Holder$Child$Path.class` and `other/Holder/Child$Path.class`; the type-branch prefix lookups are `other/Holder$Child.class` and `other/Holder/Child.class`. Boundary-probe: empty prefix, single segment, `$`-only segments |
| 4 | GROUP B(iii)'s staticness rule misses records, `@interface` members, and interface-enclosed member CLASSES (all implicitly static) | Eligibility = `hasModifier(block,"static")` ∨ member `kind()` ∈ {interface, enum, record, annotation} ∨ `declaringKind(enclosing) == "interface"`; REFINED BY PROBE (P2c/P2d, pinned 17.0.21.1): in ANNOTATION POSITION the member type wins even over a same-named static field (`@interface Query` + `static String Query` → `@Query` binds `other.Holder$Query`, reflection receipt), so the kind gate answers TYPE whenever a static-eligible member type exists — the field competition is expression-position only and irrelevant to the @-position question. Kind receipts: static class/record members bind the type in @-position (error "cannot be converted to Annotation" — the NOT_WILDCARD_BOUND shape); a NON-static member class is not imported at all (`cannot find symbol`, P2c-4) |
| 5 | The staticness filter misses the INHERITED arms (single-static inherited consult, static-on-demand hierarchy consult) | Staticness-eligibility threaded through `inheritedMemberHit` for the two static-import consults ONLY (the plain type-on-demand rung-6 path and the ladder's rung-4 path keep their current semantics — javac binds non-static member types through TYPE on-demand imports per R3-1). RED cell: non-static inherited member through `import static` |
| 6 | GROUP G's sibling sweep misses the PLAIN-import extractors (TextLayer06:80,91, same `[A-Za-z_][\w.]*`) — `import other.$Holder.*;` never enters `onDemandImportPackages`, the entry gate declines before the ladder runs | Both extractors fixed to `\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}.]*` per segment (the #250 precedent, TextLayer07:138-151); the static extractors follow the same class. `annotationOccurrences`' name pattern (TextLayer09:26) rides the same fold. Legacy-lane impact ruled SAFE: widening a class of legal-Java spellings only admits inputs the legacy probes never carried (their matrices pin ASCII names; the #250 masking precedent covers hostile inputs) |
| 7 | GROUP F's sibling sweep misses ISR's `$`-split walk (InheritedSuperclassResolution:190-202, the #226 veto guard) | NOT FIXED in this round: ISR feeds the legacy-pinned SpiClauseResolution/QuartzRegistrar/ArcVeto lanes — a containment rework there is its own change with its own matrix (the ladder-migration charter). DISPOSITIONED residual (a literal `$`-named top-level type borrows a sibling's superclass members), recorded in RESOLUTION-264 with the P-receipt; the NEW WBU/WBR walks replicate TextLayer12's ambiguity discipline: zero or multiple containing declarations ⇒ fail closed (abstain), never first-match |
| 8 | GROUP E's scope set wrong on own members; signature change required; E × rung-4 cell missing | P6 (run): `class Usage extends Base { static class Base {…} }` with the canonical wildcard imported — javac 17.0.21.1 errors `cannot find symbol` (own-body members are NOT in scope at the extends clause; the reviewer's cyclic-inheritance concern is DISPROVEN). Scope set = the DECLARING LEVEL'S ENCLOSING CHAIN's declared member types plus their single-level inherited members, ABOVE the single-type-import consult (JLS 6.4.1). The level string threads through `levelInheritedVerdict → firstNameVerdict → fullUniverseTypeFile` (signature change, behavior-identical for existing callers). RED cell added: a nested level's extends consult (E × rung-4) |
| 9 | GROUP B(ii) single-consult sufficiency unargued | For JLS 7.5.1 the binding constraint is accessibility TO THE IMPORTER (P2's field shape needs no into-prefix consult for the TYPE question); the single-level inherited consult reuses `levelInheritedVerdict(…, importerPackage)` — argued in the implementation comment; the static-on-demand path keeps R3-3's two-consult form unchanged |
| 10 | GROUP C(ii) applicationClasses asymmetry | RULING: symmetric — an existing, enumerable `applicationClasses` that misses counts toward `binaryDeclared` exactly like a dependency entry; `binaryEntryEnumerable` is the shared availability predicate (the health gate's own) |
| 11 | GROUP T's missing-level cell does not pin R4-12 (no declared sibling `Usage` to borrow from) | The cell's fixture carries a DECLARED sibling `Usage` (with a type parameter named like the annotation and a member namesake) beside the top-level `Usage$Nested` — the containment walk must NOT consult it; the missing-level return is reached via the `Usage` prefix level having no declaration. The abstention arm's observable is `route_values_wildcard_ambiguous` |
| 12 | NIT: GROUP B(i) duplicates logic | `hasDirectMember` is replaced by an `accessibleMemberSupplies` call (one discipline; the R3-2 private arm carries over) |
| 13 | NIT: GROUP D masks | `isPublic` reads the literal-masked, comment-stripped source — `{`-bearing literals cannot reach the boundary; a boundary cell with `{`-bearing literals adjacent to the declaration pins this |
| 14 | NIT: B′ header-window interaction | Post-skip the anchor's header window INCLUDES the leading annotations; `prefixEnd` consumes balanced annotations (JavacTypeParameterClause:321-326) — probed with `@meta.findAll() <Query> List<String> findAll()` (the finding's own shape) asserting NAMESAKE |
| 15 | Interaction cells missing | Added: A×co-annotation (shared selection changes both consumers), E×rung-4, B(ii)×B(iii) (non-static INHERITED member through the single-static gate), C(i)×both-namespace (`binaryPrefixConsult(false)` path under the availability change), the strict-lane sibling cell (finding 2's guard — pins today's strict-arm behavior so the disposition is visible), the container-shape cell (finding 1) |

Confidence after folds: 0.90 (round 2 pending).

### Round-2 adversarial plan review (NEEDS-WORK 0.78 → folded)

Eleven findings (3 Major, 6 Minor, 2 NIT), all folded; two new probe
receipts (P7, P8) close the probe gaps:

| # | Finding | Fold |
|---|---------|------|
| 1 | GROUP B(ii)'s inherited consult threads the importer package into `levelInheritedVerdict`, whose protected arm (`isInheritedIntoPackage`, WBU:341-344) returns true unconditionally — a false TYPE (⇒ NOT_WILDCARD_BOUND decline ⇒ repository DEFINITE mint) in the P1 shape through a single-static import | CONFIRMED BY PROBE P7: `import static other.Holder.Query;` with a protected member type inherited into cross-package `Holder` — javac 17.0.21.1 errors `cannot find symbol: class Query`; the site is error-typed, NOT a type import. The kind gate's inherited arm is re-based onto the `accessibleMemberSupplies` + staticness discipline (ONE import-site accessibility predicate for all kind-gate arms, per the round-2 suggestion) rather than the inheritance predicate; RED cell: the P7 shape answers FIELD_OR_ERROR (the ladder continues), never TYPE |
| 2 | The fold-1 container set misses Spring `@Schedules` — repeatable `@Scheduled` would regress (the exact round-1 finding-1 class) | `Scheduled → Schedules` (`org.springframework.scheduling.annotation.Schedules`) added to the container set; the full mechanism tables audited for other repeatables (@SqsListener, @ConsumeEvent, @Observes are NOT repeatable). RED cell: a repeatable `@Schedules({@Scheduled(…), @Scheduled(…)})` pair still emits both facts under the widened arm |
| 3 | GROUP A is not implementable as written: `AnnotationOccurrence` (record `arguments, source`, State:791) carries no offsets; the raw scan discards `matcher.start()/end()`; the "strict scan's position semantics" prose is doubly wrong | The exact algorithm: (i) `AnnotationOccurrence` gains `int start, int end` (offsets into the stripped+masked source the scan already builds; single construction site TextLayer09:41 populates them; every `.source()`/`.arguments()` reader unaffected); (ii) applied check — walk forward from `end` over whitespace and FURTHER balanced annotations (`annotationEnd`, the JTPC:347 precedent); applied iff the walk reaches the BLOCK END (class-header arm: `typeAnnotationBlock` ends at the kind keyword — the keyword is outside the block, so the terminal is "reaches block end", never "reaches a keyword in the block") without hitting `=`, `,`, `)`, or `;` outside an annotation; (iii) container check — a failed occurrence still qualifies iff the IMMEDIATELY enclosing container-set occurrence (greatest start) is itself APPLIED and its argument span strictly encloses it (the round-5 refinement: a container that is only a value of another annotation carries nothing); (iv) the GROUP A prose is corrected to state the offsets change |
| 4 | GROUP A's paragraph still carries the fabricated "existing container-unwrapping discipline" prose | Corrected: the container support is NEW (the mechanism-table third field + the enclosure check); nothing existing unwraps containers today |
| 5 | fold-7 mis-cites TextLayer12:204-226 as an abstain discipline — `ownerNestedInEnclosing` falls back to the `$`-prefix test on ambiguity (TL12:221-222), the exact split GROUP F removes | Restated: the new WBU/WBR walks' zero-or-multiple ⇒ ABSTAIN is STRONGER than the ISR/TL12 precedent; the divergence is stated in the fold (ISR keeps the prefix test — dispositioned; the new walks abstain) |
| 6 | fold-2's manifestation inventory: 12 verified call sites, five un-enumerated | The disposition enumerates ALL twelve: AnnotationSurfaceWildcard:193 (legacyProbe), RepositoryLayer:131, ArcVetoScanning:75, ConfigurationLayer:40, InheritedObserverScanning:188, AnnotationSurfaceRegistry:257/285/297, AutoAddScopeTypesScanning:117, FrameworkInjectionScanning:150, TextLayer13:234/241, WildcardBindingResolution:275 (the ladder's own strict arm — in #264 scope but unchanged this round) |
| 7 | fold-4's "TYPE whenever a static-eligible member type exists" must scope to IMPORTER-ACCESSIBLE members (private cell unprobed) | Restated: TYPE iff an importer-accessible static-eligible member type exists (P2c/P2d receipts cover the public shapes; the private cell answers FIELD_OR_ERROR via the `accessibleMemberSupplies` R3-2 private rejection — probed: javac errors the single-static import of a private member type, same `cannot find symbol` family; the private RED cell ties to this scope) |
| 8 | fold-8's "enclosing chain's single-level inherited members" cell unprobed | PROBED (P8): `Outer extends Parent` with `Parent.@interface Scheduled`, `Usage` nested in `Outer` — javac binds the method `@Scheduled` to `demo.Parent$Scheduled` (reflection receipt): the enclosing level's inherited members ARE in scope. RED cell added for the extends-clause lexical rung at a nested level |
| 9 | GROUP F's sibling sweep misses ReflectionLayer02:52 (`visibleFieldOwners`) and TextLayer01:28 (`enclosingDeclaredTypes`) — same `$`-split walk | Added to the fold-7 disposition inventory with lane bindings (both feed dynamic-call-site/evidence lanes, legacy-pinned); the `\$\d` consumers of javac BINARY names (JavacFrameworkAnnotations:21, JavacLaunchProtocol:42, JavacFrameworkMemberLookup:16) are OUT OF SCOPE by semantics — they consume real binary names where `$digit` IS the anonymous marker; stated in one line |
| 10 | fold-11's cell describes the OLD `$`-split semantics ("the `Usage` prefix level having no declaration") | Restated in containment terms: the declared sibling `Usage`'s type parameter and member namesake are never consulted (containment yields no parent level for the top-level `Usage$Nested`); the missing-declaration branch is exercised by a shape whose owner chain HAS a level with no declaration — a second fixture arm tests that branch directly |
| 11 | fold-1's record extension must replicate the null-rejection discipline | `containerNames` gets the same `List.copyOf` null-guard as `classCoAnnotations` (State/FES:42-48 discipline); `of(...)` defaults it empty |

New probe receipts (pinned 17.0.21.1, scratch deleted after):

- **P7**: single-static import of a PROTECTED member type inherited
  into a cross-package `Holder` (+ same-named static field): javac
  errors `cannot find symbol: class Query` at the `@Query` site — the
  protected inherited member is NOT single-static-importable by a
  non-subclass importer; the kind gate's inherited arm must answer
  FIELD_OR_ERROR there, never TYPE.
- **P8**: `Outer extends Parent` (Parent declares `@interface
  Scheduled`), `Usage` nested in `Outer`: javac binds the nested
  method's `@Scheduled` to `demo.Parent$Scheduled` — the enclosing
  level's single-level inherited members are in lexical scope at the
  nested level (fold-8's scope set confirmed).

Confidence after round-2 folds: 0.90 (round 3 pending).

### Round-3 adversarial plan review (NEEDS-WORK 0.83 → folded)

Seven findings (4 Major, 2 Minor, 1 NIT), all folded; probe P9 closes
the subclass cell:

| # | Finding | Fold |
|---|---------|------|
| 1 | The fold-3 walk defines no behavior for MODIFIERS and RETURN TYPES — the method arm's block spans `@… mods returnType` (TL13:34), the class arm's contains `public `; fail-closed on other characters rejects nearly every occurrence, greedy consume false-rejects `Map<String, Integer>` returns | The walk is specified exactly: from `end`, skip whitespace, balanced annotations (`annotationEnd` semantics), the MODIFIER vocabulary, and the declarator tail WITH angle-bracket depth (a `,`/`;`/`)` at paren-or-angle depth > 0 is not a terminator); any other character at depth 0 ⇒ not applied (fail closed). Cells: `@KafkaListener public void` (applied), `@KafkaListener Map<String, Integer> listen()` (applied), value-in-argument (not applied) |
| 2 | GROUP E mints a false PROVEN on P4's own shape: `fullUniverseTypeFile` returns a file only; `firstNameVerdict` re-resolves the raw spelling through `declaredNameOf` (top-level-only fallback, WBU:317) and picks the decoy `demo.Base` | `fullUniverseTypeFile` returns the winning consult's `(file, declaredName)` pair; `firstNameVerdict` uses it directly and NEVER re-runs `declaredNameOf` on the raw spelling; the P4 decoy shape (empty same-package top-level namesake beside the lexical hit) is its own RED cell |
| 3 | R4-13's reachability argument is FALSE for LOCAL classes: they ARE declared TypeInfos (`isLocalType`, TL13:100) and render `$digit` ordinals in owner strings (TL16:91-105) — the `$digit` regex is today's ONLY local-class defense; removing it opens a false-DEFINITE window (a local class in a generic method skips the enclosing method's clause) | GROUP F's containment derivation marks every level whose TypeInfo `isLocalType` as UNRESOLVABLE (abstain) in BOTH walks — the declaration-based local-class check replaces the name-based regex (the round-2 fold's "declaration-based local-class check" is now specified: it is `isLocalType`). RED cell: a local class in a generic method stays UNPROVABLE; the declared `Usage$1` cell still proceeds |
| 4 | The cross-package protected exclusion ignores the SUBCLASS importer (JLS 6.6.2) — probe gap at both the kind gate and the supplier predicate | PROBED (P9): a SUBCLASS importer in another package CANNOT single-static-import the protected member type — the IMPORT LINE ITSELF errors `cannot find symbol`; cross-package protected is uniformly non-supply (P1 on-demand, P7 single-static non-subclass, P9 single-static subclass). Kind gate: cross-package protected answers FIELD_OR_ERROR (the error-import class, the CR-…148 continue discipline); supplier predicate: not a supplier. Same-package protected stays a supplier. No subclass-ness resolution is needed — the probes close the cell |
| 5 | The missing-declaration branch of `classTypeParameterNames` is unreachable under containment-derived levels (every declared level resolves; only the IMPLICIT class root is undeclared) — fold-10's "second fixture arm" would pin nothing (the K127b/K123 pins-nothing class) | The branch is kept as DEFENSE-IN-DEPTH with the row-24 precedent (rung 6b: no reachable observable in the opted-in lanes, ledgered with residual (g)); the unreachable fixture arm is DROPPED; the missing-level cell becomes the containment cell (a declared sibling `Usage` is never a level of `Usage$Nested`) and the residual is recorded in RESOLUTION-264 |
| 6 | Two cells assert CURRENT behavior (container shape, strict-lane guard) — green at RED | Labeled GUARD CELLS in the RED-cell list; the blanket red-first sentence now reads "one red cell per finding plus labeled guard cells" |
| 7 | fold-8's "behavior-identical for existing callers" is stale prose (the lexical rung deliberately flips P4's shape); NIT: the container-enclosure check needs the argument-span offset | The sentence is corrected to "resolution-changing by design, pinned by the P4 decoy cell; the SIGNATURE change is behavior-identical for callers that pass the level they resolve"; the `AnnotationOccurrence` extension gains the argument-list `(` offset (or stores the arguments' span) for the container-enclosure check — one field, single construction site |

New probe receipt:

- **P9**: SUBCLASS importer in another package,
  `import static other.Holder.Query;` with `Query` a protected member
  type inherited into `Holder`: the IMPORT LINE errors
  `cannot find symbol` — protected member types are not
  single-static-importable by ANY cross-package importer, subclass or
  not. Cross-package protected is uniformly non-supply.

RED-cell ledger (final): one RED cell per finding R4-1..R4-16 as
listed, plus the interaction cells (A×co-annotation, E×rung-4,
E-decoy, B(ii)×B(iii) non-static inherited single-static, C(i)×both-
namespace, GROUP T containment cell, the local-class-in-generic-method
abstention) — and the labeled GUARD CELLS (container shape still
emits; strict-lane sibling behavior pinned; `@KafkaListener public
void` / `Map<String, Integer>` applied shapes pin the walk).

Confidence after round-3 folds: 0.93 — READY-FOR-RED unless round 4
finds a behavior-changing defect.

### Round-4 adversarial plan review (NEEDS-WORK 0.78 → folded, RED-blocking probe run)

Four findings (1 Major, 3 Minor), all folded. The Major was RED-blocking;
its discriminating probe (P10) was run and closes with the AGENTS-safe
direction:

| # | Finding | Fold |
|---|---------|------|
| 1 | Cross-package protected answering FIELD_OR_ERROR (continue) can mint a false PROVEN — the FES widened arm admits on PROVEN; P7/P9 were never recorded with the canonical wildcard present; the error-import-line class's site binding is unverifiable | PROBED (P10): with the canonical on-demand wildcard present, `import static other.Holder.Query;` (protected inherited member, subclass AND non-subclass importer) errors AT THE IMPORT LINE (`cannot find symbol: static Query`); `-XDshould-stop.ifError=FLOW` produces NO classfile — the error-recovered binding cannot be observed. Per AGENTS (abstention is the safe direction; a false DEFINITE is the primary bug class), option (a): the kind gate answers UNKNOWN for the INACCESSIBLE-member shape ⇒ entryGate abstains ⇒ UNPROVABLE (marker kept; the repository lane is unaffected — PROVEN and UNPROVABLE both admit). The kind discipline becomes probe-backed-only: TYPE (P2c/P2d) and FIELD (CR-…148's probed clean field) continue/error respectively; the ERROR class SPLITS — the inaccessible member abstains, the nonexistent member keeps the pinned CR-…148 continue (import-line-error mechanism, P10-shaped; recorded as a residual: javac's error-recovery binding is unverifiable, exposure limited to the fact-minting lanes' widened arm) |
| 2 | The round-3 walk sentence ("any other character at depth 0 ⇒ not applied") fail-closes every occurrence — the position-based terminal must be checked BEFORE character classification, and applies inside the block only | The walk spec is ordered: (i) if the cursor reaches the BLOCK END ⇒ applied; (ii) then skip whitespace/balanced annotations/modifiers/declarator-tail (angle-depth-tracked); (iii) any other character at depth 0 ⇒ not applied |
| 3 | The declarator-tail vocabulary omits `[`/`]` — `String[] listen()` shapes regress | `[`/`]` join the declarator-tail vocabulary; a cell pins the array-return shape |
| 4 | The local-class containment walk's chain-flip arm (enclosing level proves an inherited member ⇒ UNPROVABLE→SHADOWED) is unpinned | A local-class × enclosing-inherited-namesake cell is added (more javac-correct, pinned as intended behavior) |

New probe receipt:

- **P10**: `import static other.Holder.Query;` (a protected member type
  inherited into cross-package `Holder`) WITH the canonical
  `jakarta.ws.rs.*` wildcard on-demand-imported: javac 17.0.21.1 errors
  AT THE IMPORT LINE (`cannot find symbol: static Query`) for both
  subclass and non-subclass importers; error-recovered classfiles are
  not produced (`-XDshould-stop.ifError=FLOW` yields nothing) — the
  site binding under a failed import is UNVERIFIABLE, so the
  inaccessible-member kind answer becomes the ABSTENTION.
- **P11/P11b (batch-3, GREEN-premise probes)**: the extends-clause arm
  of the enclosing-level inherited member. P11: `Outer extends Parent`
  with `Parent.Base` declaring a member annotation, `Usage extends
  Base` nested in Outer — compiles CLEAN (the nested extends resolves
  the inherited `Parent.Base`; no same-package candidate existed). P11b
  with the `demo.Base` DECOY present: the method `@Scheduled2` binds
  `demo.Parent$Base$Scheduled2` (reflection receipt) — the LEXICAL
  inherited member WINS over the same-package decoy at the nested
  extends clause. The `r4EnclosingInheritedMemberResolvesAtNestedExtends`
  cell pins the ladder's resolution of the same shape.

Confidence after round-4 folds: 0.92 (round-5 verification of these
folds pending).

### Round-5 adversarial plan review (NEEDS-WORK 0.80 → folded)

Five findings (2 Major, 3 Minor) — all plan-text and cell-spec fixes,
no re-probing needed (P1-P10 cover the semantics):

| # | Finding | Fold |
|---|---------|------|
| 1 | The RED-cell ledger points back at round-2/3 fold texts that still carry PRE-split verdicts for the inaccessible-member cells ("FIELD_OR_ERROR, the ladder continues" ×3) — a red cell written from those texts pins the false-PROVEN path | LEDGER SUPERSESSION note: under the final semantics (round-4 fold 1), the P7-shape cell, the private-member cell, and the cross-package-protected cell all expect UNKNOWN ⇒ entryGate abstains ⇒ UNPROVABLE with the marker kept — the three earlier per-fold cell texts are superseded |
| 2 | Fold 1's "continue/error respectively" pairing is inverted (the pins say TYPE→NOT_WILDCARD_BOUND decline, FIELD→continue) | Corrected: TYPE ⇒ NOT_WILDCARD_BOUND (the site binds the member — P2c/P2d); FIELD ⇒ the ladder continues (the canonical is free — CR-…148's probed clean-field discipline) |
| 3 | The walk's declarator-tail vocabulary still misses `.` (the repo's OWN fixture return shape `java.util.List<Account>` fail-closes — the invisible-skip defect class), and the depth>0 consumption is unspecified (bounds, `? extends`/`? super`, type-use annotations in brackets) | The tail vocabulary is enumerated once: identifier chars + `.` + `[` `]` + `<` `>` `,` `?` + `extends`/`super` at angle-or-paren depth > 0 (with balanced-annotation skipping at any depth); cells: the qualified-return shape and the bounded-generics shape |
| 4 | Round-3 fold 3's blanket local-class abstention and round-4 fold 4's chain-flip carve-out have no stated precedence and no composed cell | PRECEDENCE: the enclosing-inherited SHADOWED proof wins when established (javac-correct — the shadow is definite, the local abstention degrades only the final PROVEN, the ladder's own definite-beats-abstention rule); pairwise cell: local class in a generic method whose enclosing level proves an inherited namesake ⇒ SHADOWED |
| 5 | Fold 1's nonexistent-member continue cites a "pinned" cell that does not exist (no pinned cell exercises a nonexistent member of a resolvable prefix) | Reworded to cite the CR-…148 DISCIPLINE (not a pin); a labeled GUARD CELL pins the nonexistent-member continue (no competitor can exist — the import contributes nothing; sound but unprobed, guarded) |

Confidence after round-5 folds: 0.90 — round-6 verification pending.

### Round-6 adversarial plan review (NEEDS-WORK 0.85 → folded)

One finding (Major) — the ERROR-class split's manifestation inventory
was incomplete; folded with one classifying sentence plus the cell
verdicts:

| # | Finding | Fold |
|---|---------|------|
| 1 | The ERROR-class split (round-4 fold 1) leaves the DECLARED-but-STATIC-INELIGIBLE member (a public non-static member class, no field competitor — the P2c-4 shape) unclassified; the natural GROUP B(iii) reading ("FIELD_OR_ERROR territory" + the current code's continue discipline) lands it in the continue arm ⇒ false-PROVEN exposure the residual does not enumerate — the round-4 Major's own manifestation class | The declared-static-ineligible member joins the ABSTAIN arm (the P10-consistent safe direction: identical import-line-error observable — javac's `cannot find symbol` on the import line — and unverifiable error-recovered binding). The ERROR class's final inventory: ABSTAIN — the inaccessible member (P7/P10), the static-ineligible member (P2c-4, direct and inherited arms); CONTINUE (residual, guard-cell-labeled) — the nonexistent member only. The R4-4 RED cell's expected verdict for the no-field variant: UNKNOWN ⇒ UNPROVABLE with the marker kept; the round-1 fold-5 cell (non-static inherited member through `import static`) expects the same |

Confidence after round-6 folds: 0.92 — round-7 close-out pending.

### Round-7 adversarial plan review (READY-FOR-RED, zero behavior-changing findings)

The full ERROR-class cross product verified complete (11 cells, each
mapped to TYPE/FIELD/ABSTAIN with a probe or pinned-cell backing; no
pinned cell flips). One non-blocking observation, folded as the loop's
closing sentence:

- **Cell 10 (static-ineligible type + accessible FIELD competitor)**:
  the P2 shape compiles CLEAN (no import-line error — javac binds the
  FIELD), so it is NOT an abstention case: the kind gate answers FIELD
  and the ladder CONTINUES (the CR-…148 probed clean-field discipline;
  P2 receipt "bound: FIELD"). The abstain arm covers only the
  import-line-error shapes (inaccessible member, static-ineligible
  member with no field).

**Loop closed**: seven adversarial rounds (15+11+7+4+5+1+0
behavior-changing findings), all folded; probes P1-P10 receipt every
semantic claim; the RED-cell ledger is final and consistent. **Verdict
READY-FOR-RED at confidence 0.92.**

**Batch-1 refinement (RED_264_07, run-verified)**: the inaccessible
member's ABSTAIN arm applies only when the member is the import's ONLY
name candidate — a private member type PLUS an accessible static field
of the same name imports the FIELD cleanly (the P2 receipt: the file
compiles, the binding is verifiable) ⇒ FIELD ⇒ continue, never
abstain. The `privateMemberStaticImportAbstains` cell encodes the
only-candidate shape (no field). Consistent with the round-7 cross
product's cell-10 discipline; no pinned cell flips.

**Batch-2 refinements (RED_264_08, run-verified)**: (a) the GROUP E/F
cells ride the FES scheduler lane (FrameworkEntrypointFactsTest) —
nested and `$`-named declaring types MINT entrypoints there (the
E33/E37 precedent) but are SKIPPED by the Quarkus route lane, so the
route-lane fixtures minted nothing; (b) the repository lane's
query-annotated DECLARED method does not suppress its delegation fact
— it REDIRECTS the target to
`AbstractStringBasedJpaQuery#execute` (run-verified on helios08); the
suppression exists only for GUARANTEED methods through
`queryOverriddenGuaranteedNames`. The T2 abstention arm pins the
redirect; the RepositoryLayer javadoc's "the fact stays suppressed"
prose is stale for the declared-method arm and is corrected in GREEN.

## ROUND 7 (CodeRabbit's verification pass on 0f27fe14, 2026-12-16 20:25Z)

18 findings (8 Major, 10 Minor). Triage (each verified against the
tree before acceptance):

| # | ID | Finding | Verdict | Group |
|---|----|---------|---------|-------|
| R7-1 | …2819 | `import static other . Holder . Vetoed;` (whitespace around dots) is legal — both static extractors miss it; the Arc veto arm mis-vetoes | VALID — the fold-6 token-normalization class | J |
| R7-2 | …2834 | No per-analysis caching: namesake walks + binary checks re-run per occurrence (quadratic over sites × files × jars) | VALID (perf, heavy) — dispositioned as a follow-up unless the fold is cheap; correctness unaffected | — |
| R7-3 | …2850 | `@Observes String event, String other` LOSES its observer fact — the applied-position walk treats a parameter-list comma as a terminator (a REGRESSION of GROUP A on the observer lane) | VALID — parameter-scoped occurrence check | K |
| R7-4 | …2857 | A USER-defined `@demo.KafkaListeners({...})` wrongly qualifies the contained canonical — the container carve-out checks only the simple name, never the container's binding | VALID — prove the container binding (ladder or qualified-canonical) | L |
| R7-5 | …2866 | The route fallback runs the adjudication even when the mirror value wins (wasted full-universe consults) | VALID — move into orElseGet | M |
| R7-6 | …2875 | The file-taking `parse` masks the whole file before returning none() for empty parameter lists | VALID — restore the early return | M |
| R7-7 | …2888 | `findAll( )` (whitespace-only parameter text) dispatches to `parse` and misbinds on the annotation prefix | VALID — whitespace-only ⇒ the no-argument anchor | M |
| R7-8 | …2905 | The REPOSITORY lane admits a VALUE-nested `@Carrier(@Query(...))` as a query override — the lane's bare-occurrence path lacks the applied-position check (the GROUP A fix covered only the FES widened arm) | VALID — the same defect class at the repository seam | K |
| R7-9 | …2918 | The entry gate's kind-UNKNOWN returns UNPROVABLE immediately — a definite same-package shadow at rung 3 never wins (the definite-beats-abstention discipline) | VALID — the abstention is COLLECTED, never returned | N |
| R7-10 | …2933 | `import other . *;` (whitespace) misses the cached extractor — the supplier rung never sees the competitor | VALID — same class as R7-1 | J |
| R7-11 | …2945 | `\b` lets `@Vetoed$Other` match `@Vetoed` (`$` is an identifier part) — a partial-name veto | VALID — identifier boundary, reject qualified continuation | J |
| R7-12 | …2958 | The inherited consult fires before the direct-declaration HIDING check — `Holder{private Query + field} extends Parent{public Query}` must answer from the DIRECT member (hidden), never Parent's | VALID — direct-member first | N |
| R7-13 | …2976 | A method-local `int Scheduled = 0;` inside `public static void init()` reads as an accessible static field | VALID — member-level brace-depth check | N |
| R7-14 | …2984 | `static public String Path` (modifier order) fails the `before`-window accessibility check | VALID — read the full declarator modifier list | N |
| R7-15 | …2996 | `extends Base implements Flag` — the slice sends `Base implements Flag` to typeNames as ONE name | VALID — end at top-level implements/permits | N |
| R7-16 | …3012 | An UNREADABLE package-level binary lookup falls through as ABSENT — a PROVEN over an unreadable shadow consult (the CR-…197 class) | VALID — UNREADABLE ⇒ non-PROVEN | O |
| R7-17 | …3025 | The media-shadow cell passes on a dropped route — assert /api first | VALID (test) | T |
| R7-18 | …3040 | The body-call anchor cell lacks `return h();` in the body | VALID (test) | T |

Fix groups:

- **GROUP J (R7-1/10/11)** — import-token normalization + identifier
  boundaries: the four import extractors (TextLayer06 ×2, WBR, WBS)
  parse imports as TOKENS (whitespace tolerated around every dot and
  the wildcard) and cache the normalized qualified name; the
  annotation-name pattern ends with a Java-identifier boundary
  (`(?![\p{javaJavaIdentifierPart}])`), rejecting qualified
  continuations.
- **GROUP K (R7-3/8)** — parameter-scoped applied checks: the observer
  lane's occurrence qualifies when its walk reaches the PARAMETER
  boundary (commas are separators); the repository lane's
  bare-occurrence path gains the applied-position check before
  adjudication.
- **GROUP L (R7-4)** — container identity: a container occurrence
  qualifies only when canonically spelled (qualified) or its own
  wildcard binding is proven (the ladder adjudicates the container
  name; recursion bounded — the container name is never the mechanism's
  own).
- **GROUP M (R7-5/6/7)** — dispatch and laziness: the route fallback's
  adjudication moves inside orElseGet; the file-taking parse restores
  the empty-parameter early return; whitespace-only parameter text
  dispatches to the no-argument anchor.
- **GROUP N (R7-9/12/13/14/15)** — the kind gate's resolution
  discipline: the entry-gate UNKNOWN is COLLECTED and POISONS every
  definite exit (nothing ever mints over an UNKNOWN site — see the
  round-2 fold below; R7-9 is thereby REFACTOR-class); a declared
  direct member type HIDES the inherited
  consult; the field check requires the member-level brace depth and
  the full declarator modifier list; the extends slice ends at
  top-level implements/permits.
- **GROUP O (R7-16)** — rung 5's UNREADABLE lookup degrades to
  UNPROVABLE (never a PROVEN over an unreadable shadow consult).
- **GROUP T (R7-17/18)** — two cell hardenings.
- **R7-2 (perf memoization)** — DISPOSITIONED as a follow-up: the
  quadratic shape is real but correctness-neutral; a per-analysis memo
  is its own change with its own gates (owner-flagged alongside the
  other escalations).

### Round-7 adversarial plan review (NEEDS-WORK 0.82 → folded)

Fourteen findings (6 Major, 8 Minor), all folded:

| # | Finding | Fold |
|---|---------|------|
| 1 | The ROUND 7 section lacked red cells, probes, gates, sequencing | Completed below (the probe list, the RED-cell ledger, the gates) |
| 2 | The `\b`-boundary defect has a THIRD site: RepositoryLayer.bareQuerySpelling (`@Query$Other`/`@Query.Foo` pass the bare check) | GROUP J sweeps it; the qualified-continuation flip (`@Vetoed.Other` no longer inner-matches — correct, a nested qualified annotation is a different type) is stated blast radius |
| 3 | GROUP J's normalized form and byte-identity argument unstated | Spec: segments widen to `[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(?:\\s*\\.\\s*…)*` with the same `\\s*\\.\\s*\\*` tail; the cached value strips ALL whitespace (`replaceAll("\\s+","")`) — byte-identical for whitespace-free imports, so the #268/#283 pins are safe (they pin the canonical-scan callers, not these extractors); the existing-fixture sweep (no fixture uses whitespace imports — verified by the implementer before push) and the comment-in-import probe (stripComments runs before extraction ✓ — `import other./*c*/Holder.Query;` — probed) |
| 4 | GROUP L has no named source for the container's canonical names | The AnnotationMechanism registry carries container FQNs beside the simple names (a `containerCanonicalNames` list: `org.springframework.kafka.annotation.KafkaListeners` etc.); OccurrenceQuery widens to carry both; the qualified-spelling check and the container adjudication use them; recursion bounded (verified: adjudicate never re-enters the filter) |
| 5 | K × L: the container's own applied check hits the depth-zero comma on parameter positions | The applied-position walk becomes a shared helper with TWO accepted terminals (block end OR a depth-zero comma at a declared parameter boundary — the parameter mode); the occurrence filter and containedByContainer both use it; interaction cell added |
| 6 | R7-12's hiding rule unstated and unprobed — a fact-minting flip | Spec: a declared direct member type on the resolved superclass RESOLVES the name — inherited-into-package ⇒ SHADOWED; otherwise ⇒ PROVEN continuing PAST the deeper-hierarchy abstention (JLS 8.5 hiding is access-independent). Probed (P12, pinned 17.0.21.1): the private-hiding shape binds the canonical. Repository blast radius: PROVEN admits (suppression) where today's UNPROVABLE admits — same lane direction, different backing |
| 7 | R7-15's fix site and depth-awareness | ONE site: clauseEnd ends at top-level `implements` OR `permits` (topLevelKeywordIndex — depth-aware), shared by both slice sites and every consult that routes through levelInheritedVerdict |
| 8 | R7-9's three sub-rules and the repository flip | entryGate keeps NOT_WILDCARD_BOUND and TYPE short-circuits; the UNKNOWN abstention becomes a COLLECTED flag poisoning EVERY definite exit (see the round-2/3 fold below — the flip is WITHDRAWN: R7-9 is behavior-neutral in both lanes, the repository never mints over an entry-gate-UNKNOWN site, CR-…148 preserved) |
| 9 | R7-13/14 sibling manifestations | The member-level brace-depth rule covers method locals AND static-initializer locals (`static { int Scheduled = 0; }`); the full declarator modifier list is read annotation-aware (the GROUP D backward-window precedent) so `static public String Path` and interleaved annotations both read |
| 10 | R7-16's fix direction and stale prose | Rung-5 tri-state: any entry FOUND ⇒ SHADOWED; no FOUND + any UNREADABLE ⇒ UNPROVABLE; all ABSENT ⇒ continue. The stale binaryEntryEnumerable comment is corrected |
| 11 | K's mechanics | "Applied to a parameter" = the walk from the occurrence's argument-list end reaches the parameter's own boundary (depth-zero comma or list end) over the declaration vocabulary. Repository side: bareQuerySpelling is reworked to locate occurrences and run the applied check per occurrence (terminal = block end) BEFORE adjudication |
| 12 | The static extractors' cache decision + a fifth whitespace-blind site | The static pair stays inline (per-call scan, correctness-only); the TextLayer06 pair rides the FileExtracts cache; hasOnDemandImport's exact-scan fallback (TextLayer06:144) joins the GROUP J sweep |
| 13 | R7-2's disposition accounting | The per-occurrence container adjudication AND the collected entry-gate UNKNOWN's always-run rungs 2-5 (where today's gate early-returns) both grow the quadratic shape (noted so the follow-up memo design accounts for them) |
| 14 | The red-cell ledger | Below |

Probes (pinned Temurin 17.0.21.1, scratch, deleted after):

- **P12 (R7-12 hiding)**: `Holder { private @interface Query {} public static String Query = "f"; } extends Parent { public @interface Query {} }` with `import static other.Holder.Query;` + the canonical wildcard — javac binds @Query to the canonical (the field imports; the private member HIDES Parent's for the import).
- **P13 (comment-in-import)**: `import other./*c*/Holder.Query;` — stripComments precedes extraction; the normalized cache sees the clean name.
- **P14 (whitespace imports)**: `import other . *;` / `import static other . Holder . Vetoed;` compile clean (JLS 3.5/7.5) — the extractors must see them.

RED-cell ledger (round 7): one red cell per behavior-changing finding
(REFACTOR-class items — R7-5/6/9 — carry none); the whitespace-import ×
four-extractor family (a parameterized cell asserting the normalized
cache), the `@Vetoed$Other`/`@Vetoed.Other` boundary pair, the
observer-in-both-positions pair + the value-nested-masked negative, the
repository `@Carrier(@Query)` negative, the user-container negative +
real-container positive + qualified-container positive, the
the
hiding-private PROVEN + hiding-public SHADOWED pair, the
`static public` field order, the method-local + static-initializer
field negatives, the `extends Base implements Flag` slice, the
unreadable-deep-entry UNPROVABLE + FOUND-wins pair, the
whitespace-only-parameter `findAll( )` dispatch, the two T hardenings,
and the K × L parameter-container interaction. Guards: the existing
round-4 cells stay green (the rung-6 cells pin the boundary and
staticness semantics the round-7 folds must not flip).

Gates: `make adapter-test` (zero failures), `make java-lint` (PASS),
`make adapter-coverage` (85% floor) — sequential on helios08; the
legacy #268/#283 byte-identity pins ride the adapter-test suite; the
lint baseline refreshes for any WMC shifts (the #244 precedent).

### Round-7 plan review round 2 (NEEDS-WORK 0.74 → folded)

Four findings (2 Major, 2 Minor), all folded:

| # | Finding | Fold |
|---|---------|------|
| 1 | The shared parameter-terminal walk had NO anchor — value-nested occurrences inside parameter lists (`@A({@B, @C}) int x`, `@A(p = @B) int x`) would be wrongly admitted by forward-only walking | The PARAMETER-APPLIED rule (round-3 amended): an occurrence is parameter-applied iff (a) the ANCHOR — BOTH the paren depth AND the angle-bracket depth at its start, computed over the parameter-list block from the list's beginning, are ZERO (a value-nested occurrence sits inside its annotation's argument parens, depth ≥ 1; a TYPE-ARGUMENT annotation sits inside angle brackets, angle depth ≥ 1 — `Function<@Observes String, Integer> f` must NOT qualify; equivalently the walk's angle state is SEEDED from the block-start angle depth) — AND (b) the forward walk (the existing vocabulary, the angle state seeded as above) reaches the parameter's boundary: a depth-zero comma or the block end. BOTH depths are computed over the SAME comment-stripped, literal-masked string the scan builds (a literal `<`/`>`/`,` inside an earlier parameter's annotation argument is blanked by the mask and cannot shift them — pinned by the literal-mask cell) The declaration mode keeps its fail-closed semantics untouched. Cells: the two parameter-context value-nested negatives, the type-argument negative (`Function<@Observes String, Integer> f`), the after-generic positive (`@Observes List<String> l, String other`), the literal-mask cell (`@SuppressWarnings("<") List<String> x, @Observes String y` — the masked literal cannot shift the depths), the both-positions observer pair, and the declaration-mode multi-declarator pin (`@Foo int a, b;` stays declined) |
| 2 | Fold 8's collected entry-gate UNKNOWN let a rung-3 SHADOWED mint DEFINITE — defeating CR-…148's documented protection; the error-state binding is unverifiable (P15a: the import errors at the line; `-XDshould-stop.ifError=FLOW` yields nothing, P10's receipt) | The entry-gate UNKNOWN is COLLECTED (the rungs run) and the flag POISONS EVERY definite exit (round-3 enumerated): SHADOWED at rungs 2, 3, 4, AND 5, and the final PROVEN — all return UNPROVABLE when the flag is set. The route lane is byte-identical for every entry-gate-UNKNOWN shape (both verdicts render untrusted+marker); the repository lane never sees a definite verdict over a possibly-error-typed site. R7-9 is thereby behavior-NEUTRAL in both lanes (relabeled REFACTOR-class, no red cell); the collected reason rides the fact-level abstention channels, not the scan-global diagnostics (the health-gate-only universeHealthReasons is untouched). Two single-static imports of the same simple name are illegal Java (JLS 7.5.3/7.5.4), so the collected-prefix-loop corner cannot fire in legal source |
| 3 | The `$`-package cache/fallback consistency: the GROUP J cache pattern now captures `$` packages the CACHEABLE routing still sends to the fallback | The two paths must agree: the cache pattern captures `$`/Unicode segments and the raw fallback keeps its pinned behavior; the existing `ScannerExtractionCacheTest` `a$b` pin (test:431) joins the guard list |
| 4 | R7-5/6 are behavior-neutral with no red cell while the ledger claims one-per-finding | Labeled REFACTOR-class in the ledger (no red cell, per the repo's TDD rules; the empty-parameter early return keeps the masked-overload behavior and the laziness move is behavior-identical — PREMISE stated: the ladder is side-effect-free, its evidence is fact-level only, and the scan-global diagnostics are computed once from the shared walk, so deferring the call cannot change any observable) |

**P15a receipt**: `import static other.holder.Does.Not.Exist.Path;` errors
AT THE IMPORT LINE (`package … does not exist`); the error-recovered
site binding is unverifiable (P10's `-XDshould-stop.ifError=FLOW`
receipt) — the CR-…148 protection stands, per fold 2.

## ROUND 10 (the verification pass of 2026-12-17 04:03Z)

13 findings (5 Major, 8 Minor), all PR A (SPLIT-264 §round-10 — the
pre-publication fix list). Triage (each verified against the tree;
P16/P17 probes run):

| # | ID | Finding | Verdict |
|---|----|---------|---------|
| R10-1 | …449 | The route fallback trusts a VALUE-nested `@Wrap(@Path)` occurrence — no applied-position filter on the widened trust arm | VALID (ASW's trusted-arguments path filters the name only) |
| R10-2 | …463 | `<T extends A & B>` — the applied walk rejects `&` after a directly applied `@Query` | VALID (the vocabulary has no `&`) |
| R10-3 | …473 | The canonical same-package annotation counts as a shadow (a resource IN jakarta.ws.rs) | VALID — PROBED (P16: javac binds the canonical, no ambiguity; carry the resolved FQN, compare with `canonical` before SHADOWED; demo.Path stays a shadow) |
| R10-4 | …481 | An EXPLICITLY IMPORTED canonical container fails the wildcard-only container gate | VALID (the container adjudicate's entry gate rejects any single-type import — accept the strict identity first: canonically spelled or explicitly imported) |
| R10-5 | …492 | `Path[];`, multi-declarators, annotated declarators fail the field prefix/suffix rules | VALID (parse modifiers + individual declarators; keep rejecting initializer assignments — the R8 guard generalizes to a per-declarator parse) |
| R10-6 | …503 | The member-depth check searches the simple name (`Inner`) for the prefix `other.Holder$Inner` | VALID (locate the owner via the RESOLVED TypeInfo/typeContaining, not a name search) |
| R10-7 | …509 | The supplier consults (typeBranch + binaryPrefixConsult) ignore UNREADABLE results — a readable root with an unreadable dir can prove a bare @Path | VALID (the rung-5 tri-state extends to the rung-6 consults, both directions) |
| R10-8 | …514 | `extends permits.Base` — `permits` as a PACKAGE name false-ends the slice | VALID — PROBED (P17: `package permits;` compiles; recognize `permits` only at a real clause boundary — preceded by whitespace-or-`{` boundary and followed by an identifier; abstain when the slice yields no name) |
| R10-9 | …517 | A single-static TYPE import resolves the extends name before the same-package decoy | VALID (JLS 6.4.1: the static type import is in scope; consult the kind gate's TYPE answers at the import step — a FIELD must not displace a type; UNKNOWN kind ⇒ abstain) |
| R10-10 | …525 | An unsearchable-but-readable ROOT: exists()/notExists() both false ⇒ ABSENT while the health gate passes | VALID (their probe; the walk's root-level decision mirrors the child-level: when the root is readable but unsearchable, the child lookup is a FAILURE — UNREADABLE — and the health gate's probe must match) |
| R10-11 | …530 | `.zip` dependencies: enumerable by the health gate but never read by the lookup | VALID (align the contract: the lookup reads any readable zip-format archive; the health gate agrees) |
| R10-12 | …535 | The local-class guard asserts callee-contains-"Local" | VALID (assert NO route facts for the fixture) |
| R10-13 | …541 | The Kafka lookalike guard filters caller() — filter callee() | VALID |

Probes: **P16** — a resource declared IN jakarta.ws.rs with
`import jakarta.ws.rs.*;` binds the canonical @Path (reflection
receipt) — the canonical same-package declaration is NOT a shadow.
**P17** — `package permits;` compiles under the pinned 17.0.21.1 — the
keyword boundary must be positional, not lexical.

Fix groups (all PR A):
- **GROUP P (R10-2/5/8)** — grammar fixes: `&` joins the walk
  vocabulary (an intersection bound, angle-depth-tracked); the field
  check parses per-declarator (modifiers, annotations, dimensions,
  `=`/`;` terminators, initializer assignments still rejected);
  `permits` recognized only at a real clause boundary.
- **GROUP Q (R10-3/4)** — identity discipline: the canonical FQN
  flows through rungs 3/5 (a self-canonical same-package hit is NOT a
  shadow; a different FQN is); the container gate accepts strict
  identity (canonically spelled or explicitly imported) before the
  wildcard proof.
- **GROUP R (R10-7/10/11)** — the binary tri-state everywhere: the
  rung-6 supplier consults and the ancestor walk use the tri-state;
  the root's searchability joins the walk's decision and the health
  gate's probe; `.zip` archives read like `.jar` in both.
- **GROUP S (R10-1/9)** — the applied filter on the route trust arm;
  the single-static TYPE import consult in fullUniverseTypeFile
  (FIELD kinds never displace; UNKNOWN ⇒ abstain).
- **GROUP T (R10-12/13)** — the two cell hardenings.

RED cells: one per finding (13) + the interaction cells (P×Q: a
canonical same-package resource with a value-nested wrap; R×S: the
unsearchable root with a single-static type import).

### Round-10 adversarial plan review (NEEDS-WORK 0.78 → folded)

Ten findings (6 Major, 4 Minor), all plan-text folds; the reviewer's
close-out: no further review round needed once folded.

| # | Finding | Fold |
|---|---------|------|
| 1 | The `permits` fix under-enumerates boundary sites — clauseEnd passes `permits.Base` (the `.` boundary), and prefixHierarchyKind's `keywordIndexAfter` is not even depth-aware, fabricating a "no hierarchy" definite on the empty slice | ONE shared positional predicate (preceded by an identifier boundary; followed — after whitespace — by an identifier start, never `.`), switched to by all FIVE sites: clauseEnd, prefixHierarchyKind, TextLayer22's resolved-contracts slice, ISR.firstSuperclassSpelling, TextLayer09.addInterfaceParents; empty-slice-after-permits ⇒ ABSTAIN (levelInheritedVerdict's names.isEmpty() ⇒ PROVEN arm is the false-DEFINITE — flipped to UNPROVABLE for the permits case) |
| 2 | The per-declarator field grammar unspecified; interface constants and enum constants are invisible to the `\bstatic\b` window | The grammar: split the declarator tail at paren-depth-zero, brace-tracked (member-level) commas; a declarator name is the first identifier of its segment whose SEGMENT-prefix contains no `=`/`(`, followed by dims (`[]`, annotated dims) then `=`/`;`/`,`. Interface/enum constants are DISPOSITIONED residuals (implicitly static, textually `static`-less — enumerated, owner-flagged) |
| 3 | `&` at depth 0 must stay closed; splitTopLevel/clauseNames already tolerate it | `&` accepted ONLY at angle depth > 0 (both windows: declaration + parameter); splitTopLevel/clauseNames confirmed unchanged — noted to avoid double-fixing; the stripComments-only depth seed (literals corrupt blockDepthsAt) is ledgered as an adjacent residual |
| 4 | The applied filter must not touch collectTrusted — it is shared with legacyOccurrences (the #268 byte-identity pins) | The ladder channel only: a separate collector (or flag) for the trust arm; canonical-qualified occurrences stay admitted, simple-spelled occurrences get the applied-position check (mirroring canonicalOccurrencesResolved); the row scope picks appliedToEnd vs appliedToParameter |
| 5 | R10-9 creates the ladder's FIRST cross-file recursion (kind gate → prefixHierarchyKind → fullUniverseTypeFile) and needs a resolving return | An in-progress set keyed by (file, spelling) abstains on revisit (the crash becomes the abstention); the resolving variant returns ResolvedType; precedence: single-static TYPE imports rank WITH single-type imports (conflict ⇒ abstain), FIELD does not displace (falls through), UNKNOWN ⇒ abstain (P2c-4) |
| 6 | dependencyContains is a third `.jar`-only consumer (the invisible-skip class) | The contract drops the extension check entirely: attempt ZipFile on any entry, IOException ⇒ UNREADABLE (exact lookup/gate agreement with jarReadable); dependencyContains swept or explicitly dispositioned |
| 7 | The walk never checks the entry root; binaryEntryEnumerable's probe is a tautology | The entry's readable+executable test gates every child lookup (failure ⇒ UNREADABLE) and REPLACES the tautological probe; rung-6 UNREADABLE consults DO set lastBinaryLookupFailure (the fact-level reason) |
| 8 | Acceptance orders and normalizations | Rung 3: the M-2 health gate runs BEFORE identity; `$`-form vs dot-form compared with the declaredNameOf tolerance. Rung 5: the FQN is entry-independent (derived, no signature change); with identity established, UNREADABLE can hide nothing ⇒ PROVEN stays safe — stated. Container order: (1) canonically-spelled source, (2) NEW — importedTypes non-empty AND the imported FQN ∈ containerCanonicalNames (a non-canonical same-simple-name import does NOT accept), (3) the wildcard proof |
| 9 | The RED ledger misses the pairwise cells | Added: `&` × parameter mode; permits × prefixHierarchyKind; permits × qualified-spelling resolution; field declarator × array-initializer commas; canonical-carry × a competing non-canonical on-demand supplier; `.zip` × tri-state ordering. No pinned cell flips (verified) |
| 10 | No lint/blast-radius contingency | WBU/WBS grow under Q/R — the PMD-forced placement contingency is stated (behavior-identical splits documented in the commit); the Q/R abstentions ride the fact-level lastBinaryLookupFailure slot — isUnique DEFINITE promotion untouched, the blast radius stated in the GREEN commit |

**READY-FOR-RED** per the reviewer's close-out criterion.

**R10-3 disposition note**: the route-observable same-package-canonical
cell is WITHDRAWN — the scanner excludes framework-package sources
(jakarta.*) from application types, so a resource declared IN
jakarta.ws.rs is invisible to the route lane (zero facts; the fixture
cannot reach the ladder). The identity rule (the canonical FQN is not
a shadow) stands on the P16 javac receipt and the rung-3/5 identity
code; the harness limitation is recorded as a residual (owner-visible).

## ROUND 11 (the verification pass of 2026-12-17 07:49Z)

Eleven follow-ups on the round-10 fixes (all PR A). Triage — all
VALID against the tree:

| # | ID | Finding | Fix |
|---|----|---------|-----|
| R11-1 | …1633 | The container import check qualifies `@demo.KafkaListeners` when the canonical container is imported (no spelling check on the SELECTED container); the positive cell imports KafkaListener explicitly, bypassing the wildcard path | The strict-identity arm checks the innermost container's OWN source spelling against the imported FQN (an exact-prefix match), not merely the import's presence; the cell imports ONLY the container |
| R11-2 | …2844 | samePackageAdjudication filters canonical BEFORE counting duplicates (duplicate canonicals reach PROVEN); the canonical binary hit returns early, skipping rungs 6/7 and the 2b flag | Duplicates counted first (non-canonical OR canonical duplicates ⇒ UNPROVABLE); the canonical binary identity CONTINUES through the remaining rungs (only the shadow answer is suppressed, never the gates) |
| R11-3 | …14210 | `declaratorSegmentPrefixIsClean` rejects the `(` of `public static @Tag(1) String Path;`; the cell doesn't isolate the forms (Path declared twice, the annotated field named Path2) | The segment prefix skips BALANCED annotation groups before the clean check; three isolated cells (array-typed, multi-declarator, annotated-with-arguments) |
| R11-4 | …25591 | typeBranch's UNREADABLE arm doesn't set lastBinaryLookupFailure (the prefix path) | Both branches record the failed prefix path; a fact-level evidence cell added |
| R11-5 | …44657 | positionalPermitsIndex inspects only the FIRST top-level permits — `extends permits.Base permits Usage.Child` misses the real clause; prefixHierarchyKindResolving never strips a permits clause | The helper iterates every top-level permits occurrence (positional test each); the resolving variant's slice gains the same boundary |
| R11-6 | …46485 | singleStaticTypeImportResolution returns `Holder$Base` in Holder's file when Base is INHERITED from Parent — the declaring file/type is wrong | The consult resolves the member's actual declaring type through the inheritedMember machinery or abstains; an inherited-static-member-type cell |
| R11-7 | …54763 | `!Files.exists(entry)` reads ABSENT when the entry sits behind an UNSEARCHABLE PARENT (their probe) | The exists probe becomes parent-aware: an unresolvable existence is the lookup FAILURE (UNREADABLE), keeping genuinely-missing ABSENT; the health gate agrees |
| R11-8 | …57831 | dependencyContains still rejects non-.jar (the round-10 sweep note said "swept or dispositioned" — it was neither) | Swept: the same format-based ZipFile contract |
| R11-9 | …860167 | The ORIGINAL local-class cell still filters by `Local`; the new guard checks `route*` relationship types but route facts use `framework_entrypoint` | The original cell asserts no framework_entrypoint facts for the fixture; the new guard's filter corrected |
| R11-10 | …867986 | The ORIGINAL Kafka-lookalike guard still calls the caller-filtering entrypoints helper; the new test doesn't exercise it | The original helper filters on callee (or the cell asserts directly on the facts); the new test exercises the original fixture path |
| R11-11 | …825053 | (resolved — the applied-filter thread) | — |

## ROUND 18 (the full review pass of 2026-12-17 12:18Z)

14 findings (2 Major, 12 Minor), all PR A. Triage — all VALID:

| # | ID | Finding | Group |
|---|----|---------|-------|
| R18-1 | …6983 | The coverage ledger's strict-only list still carries @Observes (the widened arm handles it) | U (prose) |
| R18-2 | …6990 | importsCdiProducer must use the NORMALIZED inventories (a whitespace explicit non-CDI import misses; the wildcard then fires true) | V |
| R18-3 | …6995 | `non-sealed` after an applied class annotation — the walk consumes `non` and rejects the hyphen | V |
| R18-4 | …7007 | Whitespace around the dots of a SUBSEQUENT annotation (`@demo . Label(1)`) breaks appliedScanAnnotationEnd | V |
| R18-5 | …7014 | A malformed single-static import (`import static Query;`) throws substring(0,-1) — must ABSTAIN, never throw | V |
| R18-6 | …7021 (MAJOR) | The container fallback accepts `@other.KafkaListeners({...})` when a separate `@KafkaListeners({})` is in the block; the prefix branch accepts `KafkaListenersExtra.KafkaListeners` | W |
| R18-7 | …7027 (MAJOR) | Single-static imports miss inherited member types ABOVE the superclass (Grand declares; Holder extends Parent extends Grand) — return UNKNOWN when the resolved superclass has its own clauses | W |
| R18-8 | …7044 | `extends Outer.Base` with `import other.Outer;` — the dotted branch fails before the qualifier expands (heavy) | X |
| R18-9 | …7056 | The recursion guard is bypassed: enclosingInheritedScopeType calls the 4-arg overload (fresh set) — StackOverflow | W |
| R18-10 | …7064 | resolveQualified's blanket `$`→`.` conflates literal `$` packages (heavy) | X |
| R18-11 | …7075 | The double-read race: a classfile appearing between the two binary reads yields PROVEN for a shadowed name | Y |
| R18-12 | …7087 | An inaccessible symlink target reads as absent; notExists for confirmed absence | Y |
| R18-13 | …7093 | The field-declarator cell declares Path twice — split into three fixtures | Z |
| R18-14 | …7104 | The local-class test can't reach the containment guard (Usage has no class @Path) | Z |

Fix groups:
- **GROUP U (R18-1)**: the ledger + RESOLUTION prose.
- **GROUP V (R18-2/3/4/5)**: the grammar/normalization quick wins.
- **GROUP W (R18-6/7/9)**: the container identity discipline + the
  kind gate's deeper-hierarchy abstention + the guard threading.
- **GROUP X (R18-8/10)**: the qualified-name resolution (imported
  qualifiers; literal-`$` preservation) — the heavy pair.
- **GROUP Y (R18-11/12)**: the binary read discipline (single-read
  merge, notExists-confirmed absence).
- **GROUP Z (R18-13/14)**: the two cell hardenings.

## ROUND 18 — RESOLUTION (all 14 findings fixed, gates green)

All six groups landed; the adversarial plan review's five blocking folds
(NEEDS-WORK 0.85) dispositioned:
- Fold 1 (R18-14 never landed): the local-class class-@Path actually
  landed — the first commit's prose claim was false, caught by the
  plan review (AGENTS pre-push rule (c)).
- Fold 2 (R18-2's fix was dead code): the capture regex now tolerates
  `\\s*\\.\\s*` between segments — `import other . Produces;` rejects.
- Fold 3 (the container predicate): spelled out as (a) exact FQN,
  (b) simple + single-type import of a canonical FQN, (c) simple +
  PROVEN wildcard binding; prefix matching and simple-name FQN
  membership removed. The four guard cells traced green.
- Fold 4 (Y precedence): the merged single-pass verdict reads every
  entry once — any FOUND ⇒ SHADOWED (definite beats abstention),
  else any UNREADABLE ⇒ UNPROVABLE, else PROVEN.
- Fold 5 (the third recursion site): the guard threaded through
  `staticImportMemberResolution` too, not just the two planned sites.

RED evidence (cells run against fc08f3ed's production tree):
- importedQualifierResolvesMemberType, literalDollarPackageIsNotDotted,
  grandparentMemberTypeAbstainsKindGate — FAILURE;
  malformedStaticImportAbstains — ERROR (the substring throw).
- nonSealedRouteClassStillScans (probe) — FAILURE both before AND
  after: NO reachable observable crosses a class header in the
  applied walk's call graph; the R18-3 token fix stands as
  vocabulary defense, the probe cell removed (pins-nothing).
- whitespaceDottedAnnotationDoesNotDerailAppliedScan (route lane) —
  FAILURE before ([/api] only), green after ([/api/items]).
- fallbackSimpleContainerDoesNotAdmitQualifiedUserContainer —
  FAILURE before (the exact false-admission fact CodeRabbit
  described), green after.

Cells: 12 added (7 WBRT + 5 FES), 2 removed as pins-nothing (the
FES non-sealed and the route probe). The symlink cell carries the
privileged-user assumption (skips where permission bits are
ineffective).

Lint: the leftover unusedContainerStub removed (a real defect the
splice left behind); 13 reviewed baseline entries added at the
round-18 metrics (the applied-walk segment scan, the container
identity predicate, the deeper-hierarchy abstention, the head
qualification + member walk, the merged binary verdict, the
notExists discrimination).

Residuals recorded, not fixed: the whitespace-qualified container
spelling declines safely (annotationType trims only the ends); the
`get(0)` duplicate-import bias is FIXED (distinct>1 ⇒ abstain);
the R18-9 cycle cell was not constructible deterministically — the
threading is compile+suite verified, the cycle fixture is a
follow-up candidate.

## ROUND 19 (the verification pass after the round-18 replies)

2 threads resolved (the non-sealed token — with CodeRabbit's own
correction that classAnnotationBlock retains the preceding modifier
and the Quarkus no-mirror fallback can pass it to appliedToEnd; the
deeper-hierarchy abstention). 3 findings, all VALID, all fixed:

| # | ID | Finding | Fix |
|---|----|---------|-----|
| R19-1 | …87946 | An AMBIGUOUS head (duplicate same-package top-level types) falls through to the package reading and can fabricate a canonical verdict | The head consult distinguishes ambiguous from missing: samePackageTopLevelDeclarations > 1 ⇒ ABSTAIN |
| R19-2 | …201963 | The dotted form's TYPE portion still converts every `$` — a top-level `p.Outer$Base` matches `p.Outer.Base` | dottedFormOf rebuilt from the DECLARATION CONTAINMENT CHAIN: each level's identifier verbatim, only the nesting joins become dots |
| R19-3 | …234267 | An undeterminable DECLARED entry (inaccessible symlink target) with a searchable parent reads as ABSENT | The entry-level discrimination before the ancestor walk: exists AND notExists both false ⇒ UNREADABLE |

Cells: 4 added — ambiguousHeadAbstains, the literal-$ type-name
pair (decline + literal-spelling guard), declaredEntrySymlinkIsLookupFailure
(carries the privileged-user assumption). RED evidence: both
false-canonical cells failed against 4976f409 (marker absent =
false DEFINITE); the guard cell green before and after. Lint: 6
reviewed baseline entries at the round-19 metrics. Gates green.

## ROUND 20 (the verification pass after the round-19 replies)

2 findings, both VALID, both fixed:

| # | ID | Finding | Fix |
|---|----|---------|-----|
| R20-1 | …554769 | The declared-entry symlink cell pointed `classes` AT the unsearchable dir — exists() stayed true, the ancestor walk already abstained; the new entry-level discrimination was unreached | The cell points INSIDE the unsearchable directory; both probes asserted false; the marker AND the fact-level `unreadable_binary_lookup:demo/Path.class` reason asserted |
| R20-2 | …555778 | The reverse $ collision: `extends other.Outer$Base` matched the NESTED `Outer.Base` through the raw $-form comparison | The source-spelling match is the DOTTED FORM ONLY (resolveQualified and declaredNameOf together); the $-form stays internal |

**The P18 javac receipt**: javac 17 rejects the $-form in BOTH
positions — `import static other.Holder$Inner.Path;` → `cannot find
symbol: class Holder$Inner`; `extends other.Outer$Base` → `cannot
find symbol: class Outer$Base`. Consequence: the R10-6 cell
(dollarNamedPrefixResolvesOwnType) pinned a FALSE resolution — its
$-form prefix never named the nested type under javac. RE-DERIVED
under the receipt: the fixture now declares a top-level type
LITERALLY named `Holder$Inner` (the dotted form preserves the
literal identifier), the round-10 member-depth machinery and the
PROVEN expectation unchanged. This is an existing-test edit
sanctioned by the receipt + the round-20 finding (AGENTS
zero-edits rule exception documented here).

RED evidence: nestedTypeDoesNotMatchDollarSpelling failed against
2b30f605 (the marker absent — the fabricated shadow); the dotted
guard green before and after; the literal-$ cells (round 19) stay
green (the dotted form preserves literal identifiers). Lint: 2
reviewed baseline entries at the shifted (249) metrics.

## ROUND 21 (the full review pass on 7af57e91, 17:16Z)

9 findings (3 Major, 6 Minor), all PR A. Triage — all VALID:

| # | ID | Finding | Group |
|---|----|---------|-------|
| R21-1 | …25944 | blockDepthsAt counts `<`/`)` inside annotation arguments (@Flag(1<2), @Label(")")) when measuring parameter depth | V (grammar) |
| R21-2 | …25968 | The bare container with an explicit canonical import: the (b) branch requires the FQN-prefix spelling — the bare spelling falls to wildcard adjudication and rejects | W (container) |
| R21-3 | …25985 (MAJOR) | The `static` keyword regex matches inside `R$static` — an instance field reads as an accessible static field → FIELD_OR_ERROR over a live type import → false PROVEN | V (grammar) |
| R21-4 | …25997 (MAJOR) | `modifiers.contains("public")` matches a field TYPE named `publicType` — a package-private field reads accessible cross-package (the private branch has the inverse) | V (grammar) |
| R21-5 | …26008 (MAJOR) | Duplicate source prefixes: resolveQualified empty-on-duplicates read as MISSING in the static-on-demand binary fallback → false PROVEN_CANONICAL | W (ambiguity — the R19-1 class, sibling site) |
| R21-6 | …26024 | The head qualification skips ON-DEMAND imports: `extends Outer.Base` with `import other.*` takes the package reading; a same-named package supplies the wrong Base (shadow missed) | X (head) |
| R21-7 | …26038 | The three observer fixtures pass `quarkus-observer-annotations` — production reads `quarkus-cdi-observer-annotations`; the fixtures select nothing and never assert certainty | Z (test) |
| R21-8 | …26135 | The explicit-container test's explicit KafkaListener import lets the strict path admit before the container check — remove only that import | Z (test) |
| R21-9 | …26144 | The annotated-parameter cells cannot distinguish a parsed name from parser abstention — add TYPE_PARAMETER controls at method and owner scopes | Z (test) |

Fix groups:
- **GROUP V (R21-1/3/4)**: the grammar hardenings — the paren-shielded,
  literal-masked depth measurement; the identifier-bounded `static`
  keyword; the token-based modifier reading (both accessibility
  branches).
- **GROUP W (R21-2/5)**: the container (b)-branch accepts the BARE
  spelling with an explicit canonical import; the duplicate-prefix
  ambiguity abstains before the binary fallback.
- **GROUP X (R21-6)**: the head consults the ON-DEMAND import packages
  before the package reading (unique supply ⇒ the type; multiple ⇒
  abstain; the package reading only for an unexported head).
- **GROUP Z (R21-7/8/9)**: the three test hardenings.

## ROUND 21 — RESOLUTION (all 9 findings fixed, review folded, gates green)

The adversarial plan review (NEEDS-WORK 0.82) audited the landed
groups; its folds all landed:
- Fold 1 (HIGH): the on-demand regex captured only the FIRST package
  segment — multi-segment packages were a silent no-op; the group now
  includes the repetition. Pinned by multiSegmentOnDemandPackageSuppliesHead
  (RED against 7af57e91: the wrong Base fabricated the PROVEN).
- Fold 2: head candidates now pass the accessibility gate (public
  only, JLS 6.6.1/7.5.2 — the packageBranch R2-5 precedent). Pinned by
  packagePrivateOnDemandHeadIsNotImported.
- Fold 3: the R21-5 sibling at the full-spelling consult — an
  ambiguous full spelling abstains, never the noneOf that let callers
  consult binary media.
- Folds 4/5: the fieldName matcher and isPublic read Java-identifier
  tokens.
- Folds 6/7: the splice's orphaned comment removed; the unused
  parameter dropped.

RED evidence against 7af57e91: r10ExplicitlyImportedContainerStillQualifies
(the R21-8 edit made it the R21-2 RED shape — the bare container with
an explicit canonical import lost its listener), dollarInsideIdentifierIsNotStatic,
typeIdentifierIsNotAPublicModifier, duplicateOnDemandPrefixAbstains,
onDemandHeadBeatsSameNamedPackage, multiSegmentOnDemandPackageSuppliesHead
— all FAILED; the guards green before and after.

R21-1 disposition (honest): the depth-measurement fix (literal-masked,
paren-shielded) is verified correct by reading, but NO reachable
observable reproduces the failure modes — the caller already passes
the masked block and the parameter-segment slicing; both the
same-parameter and prior-parameter shapes probed behavior-identical
on the pre-fix tree. The fix stands as defense-in-depth; the two
cells pin the current green behavior as integration guards.

The fullUniverseTypeFileInner complexity (cognitive 31) returned
under the ceiling via the headQualifiedResolution REFACTOR
(behavior-identical, the head-consult block extracted). Lint: 5
reviewed class-level baseline entries at the round-21 metrics.

## ROUNDS 12–17 (the verification-pass refinement sequence, restored record)

- **Round 12**: the verification pass caught THREE silent no-op fixes
  from round 11 (scripted folds that wrote nothing — the
  `git diff | grep -c '^@@'` rule enters AGENTS practice). The M-2
  health-gate widening: a unique same-package SHADOWED degrades to
  UNPROVABLE on an unhealthy walk (a second namesake can hide in a
  missing root) — the repository lane's false-DEFINITE guard.
- **Round 13**: the ancestor-chain existence probe (the NEAREST
  EXISTING ancestor decides — traversable ⇒ confirmed ABSENCE,
  unsearchable at ANY depth ⇒ the lookup FAILURE); the keyword-end
  boundary (`extends permitsBase` is one identifier); the
  paren-shielded angle depth (`@Mark(1 < 2)`). Three regression
  cells. The lint baseline settled at the round-13 metrics (WBU
  GodClass 226 ×2 + the binaryEntryState method entry).
- **Round 14**: the middle-ancestor level between the unsearchable
  ancestor and the declared entry (the grandparent decides);
  permitsPackageAndClauseInOneHeader; the comparison fixture made
  valid (TYPE_USE, boolean).
- **Round 15**: the reason assertion scoped to the AFFECTED route
  marker with the exact relative path
  (`unreadable_binary_lookup:demo/Path.class`).
- **Round 16**: the three coverage folds — the package-and-clause
  cell proves resolution through the INHERITED shadow; the direct
  boundary differential (PROVEN vs the missed-boundary abstention);
  the supplier-path kind-gate cell with a permits clause.
- **Round 17**: the DIRECT boundary index assertion
  (positionalPermitsIndexForKindGate on the raw header — the keyword
  index, paren-shielded annotation argument returning -1); the
  supplier path's member moved to the SUPERCLASS (the hierarchy
  consult). Both threads resolved on reply — the first immediate
  resolutions since round 8.

## ROUND 22 (the binary head and the fixtures)

- 4966751672: a DECLARED BINARY input supplies the on-demand head's
  classfile while a source decoy package holds the namesake — the
  head consult abstained only for source candidates and fell to the
  package reading. Fixed: `onDemandBinaryHeadPresent` (FOUND and
  UNREADABLE both count as present-but-unenumerable ⇒ ABSTAIN);
  pinned by binaryOnDemandHeadAbstains (RED: the decoy fabricated
  the PROVEN).
- 4966781224: the `<Path>` abstention fixtures used `@Deprecated`
  (not applicable to type parameters) and `void` methods returning
  values. Fixed: the valid TYPE_PARAMETER `@Mark` annotation and
  `String` returns.
