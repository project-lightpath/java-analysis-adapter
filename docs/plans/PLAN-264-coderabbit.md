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
