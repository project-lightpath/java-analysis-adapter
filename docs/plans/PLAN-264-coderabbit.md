# PLAN_264_12 — The CodeRabbit round: 15 findings consolidated (the coderabbit-review-loop plan)

PR #286, CodeRabbit's inline review (15 comments: 8 Major, 7 Minor).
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
looped. Scope rules (JLS 6.3 / JDK-4901280):
- CLASS-HEADER occurrence on type X: X's OWN inherited members are NOT
  in scope at X's header — skip level X's inherited check; every
  ENCLOSING level (proper ancestors) IS in scope — check them.
- METHOD-BLOCK occurrence in type X: X's own inherited members ARE in
  scope (the `…IncludingSelf` shape) — check X and all enclosing
  levels.
- The 4b clause abstention composes per level: an unenumerable
  superclass set at ANY in-scope level ⇒ UNPROVABLE (marker); a SHADOW
  found at any in-scope level ⇒ SHADOWED (definite, order-free since
  SHADOWED and UNPROVABLE differ only in the marker for the value
  arms — but the repository mapping makes the distinction load-bearing:
  SHADOWED declines, UNPROVABLE admits — so the walk must return
  SHADOWED only when a member is PROVEN; enumeration-abstention at a
  deeper level after a shadow at a shallower one keeps the SHADOW
  (definite beats abstention, the 4-before-4b order per level)).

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
  the PACKAGE branch only.
- Static-on-demand inherited members: `staticOnDemandSupplierPresent`
  — after resolving the base type, check direct members AND the
  base's single-level superclass members (the same 8.5/8.2 rules);
  unenumerable hierarchy ⇒ abstain (supplier present).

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

**(b) Sibling sweep:** the METHOD extractor
(`WildcardBindingResolution.methodTypeParameters`) and the CLASS
extractor (`declaresTypeParameterNamed`) — both rewritten to balanced
angle-bracket scans anchored at the declaration. The method extractor
must anchor at the OCCURRENCE'S OWN method declarator: the caller
passes the MethodInfo (not the pre-extracted list — see GROUP E's
lazy-extraction restructure), and the extractor scans backward from
the method's declared start to its annotation block boundary.
**Callers swept:** FES mechanism, co-annotation (header ⇒ no method
arm), ArcVeto (header ⇒ none), repository (MethodInfo in hand),
route arms (MethodInfo in hand). The header-site `List.of()` contract
is unchanged.

**(c) Probes (boundary conditions per the skill):** javac/regex-probe
the matrix {generic return, non-generic method} × {type params
present/absent} × {nested bounds, `Usage<T extends Comparable<T>,
Path>`} × {overload pairs in one window} × {whitespace past the
window} × {empty list `< >`(illegal — parse failure ⇒ null)} ×
{single-char names}. Regex behavior on REJECTED shapes asserted by
test cells (the four CR-…125 errors each pin a red cell first).
**Test cells:** the four method-extraction errors; the nested-bound
class case; `Usage<T, Path>` regression (stays green).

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
its two callers (the inherited resolution, the static-on-demand base
resolution). The binary-health unreadable-directory check covers
`declaredUniverseHealthy`'s applicationClasses guard AND every
`binaryEntryDeclares`/`dependencyContains` directory branch
(the shared helper — a tri-state result: FOUND / ABSENT / UNREADABLE;
UNREADABLE feeds the health gate).
**The CR-…954 design decision (owner-flagged):** scan-global
diagnostics block DEFINITE promotion (`isUnique`) — an out-of-scope
declared root missing (a production-only checkout with no
`src/test/java`) is COMMON and pre-#264 was never a diagnostic;
making it one now would downgrade every such scan to POSSIBLE. The
narrow design: the health-gate reasons ride the FACT-level attributes
of affected facts (a `wildcard_universe_health` evidence attribute on
every fact whose adjudication returned UNPROVABLE through rung 7) —
visible per-fact, no scan-global blast. If the plan review or owner
contests this and rules scan-global visibility required, the
diagnostic lands with its blast radius stated in the commit message
(the AGENTS rule).
**(c) Probes:** duplicate qualified declarations across two declared
roots (illegal Java — the parser accepts; assert the abstain);
unreadable directory (chmod 000 in a scratch probe — assert UNPROVABLE
and the attribute); missing TEST-scope root (assert the health
attribute appears on affected facts while the scan's DEFINITE facts
elsewhere are untouched).
**Test cells:** one per shape above.

### GROUP E — the performance fold (CR-4938266942 MINOR)

**(a) Spec of record (verbatim):** "Reuse a file-level mask and skip
parameter extraction for irrelevant annotation names. Hoisting only
once per method still leaves quadratic preprocessing."

**(b) Sibling sweep:** `methodTypeParameters` currently masks the
WHOLE file source per call, inside the 14-entry FES listener loop for
EVERY method (with or without a matching annotation). Fix: (1)
adjudicate takes the MethodInfo (nullable) and extracts type
parameters LAZILY — only after rung 1 confirms the name is
wildcard-bound (the extraction never runs for annotation-absent
methods); (2) the masked-source slice is computed from the
`SourceMetadataScannerFileExtracts` cached literal-masked source
(shared, file-level — no per-call remasking). Callers swept: the FES
mechanism loop, co-annotation, ArcVeto, repository, route arms (all
pass MethodInfo or null).
**(c) Probes:** a 1,000-method fixture scan asserts the masked-source
extraction call count (a counter seam or the probe measures lane time
— the cell asserts the lazy gate via a fixture with zero wildcard
annotations: methodTypeParameters must never run; enforced by a
package-private invocation counter or by construction — the lazy
path makes it structurally uncallable without an occurrence).
**Test cells:** the lazy-gate cell + the existing matrix re-run.

### GROUP F — stale-prose audit (skill clause (d))

Every comment/javadoc the fixes make stale:
- the ledger's REVIEW_264 minor-4 sentence (single-static-FIELD
  over-decline "safe-direction") — FALSIFIED by CR-…148 in the
  repository lane; rewritten to the kind-unknown abstention.
- the ledger's REVIEW_264 minor-2 sentence (both-canonical
  over-marker "safe-direction") — still true (marker-only), kept.
- `AnnotationSurfaceWildcard`'s ladder-channel javadoc (the rung
  description gains the enclosing-chain walk and the header-scope
  rule); the class javadoc of `WildcardBindingResolution` (the rung
  list: rung 4 becomes the chain walk; rung 6's supplier semantics
  gain type-on-demand).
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

0.87 pre-review. Deductions: the CR-…954 visibility design (the
scan-global vs fact-level diagnostic ruling is a policy judgment —
owner-flagged); the CR-…125 method-header anchoring requires the
MethodInfo threading (GROUP E) whose lazy-extraction restructure
touches every adjudicate call site; the enclosing-chain walk (GROUP A)
re-derives rung 4's scope table and must preserve the four green
contract pins and #283's byte-identical legacy lane.
