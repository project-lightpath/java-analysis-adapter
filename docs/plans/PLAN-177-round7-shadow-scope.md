# PLAN-177-round7 — Scope the classic-arm String-shadow check to the parameter site

Issue: PR #177 (#165), CodeRabbit round 7 — two Minor findings on the
j20 classic-protocol lookalike gate in `FrameworkMainMethodScanning`
(threads 4828876355, 4828876380). Amended after plan-review rounds
1-4 (see §5). The predicate is now SIX arms: T (CU top-level), C
(compact implicit), E (enclosing chain), P (method type parameter),
I (inherited — extends AND implements, same-file AND cross-file
selected-file, single level), S (static import).

## 0. Triage (Engram-grounded; both findings verified against 9b06a04)

- **Finding 1 (4828876355)** — `resolvesToJavaLangString`'s
  import-acceptance arm (`9b06a04:167-170`) accepts
  `import java.lang.String;` as canonical with NO shadow check. With a
  visible member `String`, the parameter is `<Owner>.String[]`, not
  `java.lang.String[]` — the classic fact is fabricated. REAL.
- **Finding 2 (4828876380)** — the existing j20 gate
  (`9b06a04:171-172`) is FILE-WIDE (`typeDeclarations(file)`):
  `class Other { class String {} }` in an unrelated top-level class
  declines `App.main(String[])`, and at release ≤21 the classic arm
  is the ONLY arm (`launchProtocolMain: < 25 → null`) — a false
  decline that disables the fallback for pre-25 estates. REAL.
- **JLS basis** (6.4.1, the corrected AGENTS chain): a single-type
  import is shadowed by same-CU member types visible at the use site
  AND by same-CU TOP-LEVEL types (for every declaring type in the CU);
  the implicit `java.lang` on-demand import is shadowed by any same-CU
  declaration.

## 1. The predicate (THREE arms, per plan-review round 1 findings 1/3)

A member-or-top-level type named `String` shadows at the parameter
site iff:

- **Arm T (CU top-level, regular file)**: the candidate is a TOP-LEVEL
  type of the CU (no enclosing TypeInfo) and the file is NOT compact
  ⇒ shadows EVERY declaring type in the file (JLS 6.4.1 same-CU
  top-level vs both the single-type and the implicit java.lang
  on-demand import).
- **Arm C (compact implicit class)**: the file is compact (discriminate
  via `CompactSourceFileDetection`, NOT `typeDeclarationStart == 0`
  alone — that is ambiguous with a package-less regular file whose
  type starts at offset 0) and the candidate's enclosing is null ⇒
  the owner is the implicit class = `file.typeName()`; a candidate
  with enclosing == the implicit class's name (derived via
  `typeContaining` on BOTH sides so the naming derivation cancels —
  the missing `Compact$` prefix on nested-in-compact names must not
  break the equality) ⇒ shadows.
- **Arm E (enclosing chain)**: the candidate's enclosing type E
  satisfies `declaringType == E || declaringType.startsWith(E + "$")`
  (equality-or-ancestor — the #161 round-5 pattern; the DESCENDANT
  prefix is the wrong implementation and the sibling-nested cell
  j21f kills it).
- **Arm S (single-static-import, plan-review round 4 finding 1;
  semantics corrected round 5 finding 1)**: `import static
  other.Holder.String;` (a public static member TYPE) shadows the
  implicit `java.lang` on-demand import per JLS 6.4.1 —
  `main(String[])` takes `Holder.String[]`, not a classic main
  (javac-probed: the single-static spelling DOES shadow). But
  `extractImportedNames`' regex cannot match static imports, so the
  import arm sees nothing and the head emits a false DEFINITE. Detect
  a SINGLE-STATIC import naming `String` and decline. **The
  static-ON-DEMAND spelling (`import static other.Holder.*;`) never
  shadows** — javac-probed: when Holder declares a String, the
  parameter is an AMBIGUITY COMPILE ERROR ("both other.Holder.String
  and java.lang.String match"); when it does not (e.g.
  `import static java.lang.Math.*;`), the main stays classic. In a
  compilable estate, static-on-demand can never produce a valid
  non-classic main — the arm deliberately does NOT decline on-demand
  static imports (declining on any `import static ...*;` would
  false-decline the ubiquitous Math.* estate with no diagnostic —
  the CodeRabbit-finding-2 defect class in the opposite direction).
  **Residual (round 5 finding 2)**: a single-static-import of a
  non-TYPE member named String (a static field) also declines —
  textual detection cannot distinguish; safe over-approximation,
  enumerated per the weakness-disposition rule.
  **Arm P detection route (corrected per round 4 finding 2; masking
  added round 5 finding 4)**: the METHOD regex's generic section is
  NON-CAPTURING and `MethodInfo` carries no header field — arm P
  re-scans the header span from `method.start()` against the
  structural source with ANNOTATION-ARGUMENT AND STRING-LITERAL
  MASKING applied first (the header span includes the annotation
  block; a `<String>` inside an annotation argument or literal would
  false-positive — the `maskAnnotationArguments` precedent is already
  applied to parameters in the same gate). Adding a capture group to
  METHOD would renumber its groups for other consumers — do not.
  **Cross-file arm machinery (corrected per round 4 finding 3)**: the
  JLS-6.4.1-precedence resolution against selected files is
  `TextLayer21.resolveContractType` (single-type import filtered to
  files(), then same-package over files(), then on-demand), composed
  with the #161 single-level extends pattern in
  `QuartzJobRegistrationScanning.extendsQuartzJobBean` (member-shadows
  guard + depth-aware `topLevelKeywordIndex`) — NOT
  JvmDeclarationChains/TextLayer17.
- **Inherited member types, CROSS-FILE (plan-review round 3 finding
  2 — AGENTS FOLLOWS this, it is NOT a house residual)**: the
  extending type's extends-clause (and implements-clause) reference is
  resolved by JLS 6.4.1 precedence (single-type import, then same
  package, then on-demand import) against the SELECTED FILES —
  cross-file single-level is the FOLLOWED set per AGENTS's own
  review-scope rule. The inherited arm therefore resolves the
  extends/implements names against same-CU top-level types AND
  selected-file types (the JvmDeclarationChains/TextLayer17
  machinery), checking direct members named `String`. The residual is
  superclasses OUTSIDE the selected file set (and multi-level chains,
  nested-type-qualified references — the true house residuals).
- **Private / not-inherited member** `String` of a resolved
  superclass (the arm checks direct members by name with no
  visibility filter) declines — safe over-approximation, enumerated
  in the javadoc per the weakness-disposition rule. A local `String`
  in an ENCLOSING method that hosts a nested class declaring main is
  in scope at the parameter site; whether arm E over- or under-matches
  depends on `typeContaining`'s `$`-chain naming for method-local
  classes — probed empirically during implementation and dispositioned
  (decline recorded if over-matching; the sibling-METHOD local class
  stays the documented safe-direction residual).

**Implementation route (plan-review round 1 finding 4)**: LOCAL
re-expression in `FrameworkMainMethodScanning` — do NOT extract or
share `memberTypeShadowsImport` (its two Quartz consumers treat
enclosing == null as no-shadow in the single-type-import context;
sharing would silently change their behavior for the new T/C arms).
The divergence is documented in both files' javadoc.

**Separate follow-up finding, recorded NOT fixed here (plan-review
round 2 finding 3)**: the Quartz `memberTypeShadowsImport`'s own
null-enclosing skip is a LIVE fabrication in the Quartz context — a
same-CU TOP-LEVEL `class JobBuilder` shadows the single-type import
`import org.quartz.JobBuilder;` per JLS 6.4.1, but the predicate
returns false and the simple arm collects the local JobBuilder's
sites as canonical facts (false DEFINITE, symmetric to CodeRabbit
finding 1). Out of this plan's scope; recorded for the owner as a
follow-up on the Quartz seam.

**Residuals recorded in the javadoc** (plan-review round 1 finding 5):
a local class `String` in a SIBLING METHOD of the declaring type
(enclosing TypeInfo == declaringType, method-scoped in reality)
declines — safe direction, same class as the existing same-package
residual.

## 2. Cells (red-first; j21c re-pins j20's shape, noted)

- **j21a** (red): compact file, `import java.lang.String;` +
  implicit-class member `class String {}` + `main(String[])` ⇒ NO
  classic fact (today: emits — the fabrication of finding 1).
- **j21b** (red): regular file, `class Other { class String {} }` in
  an unrelated top-level class + `App.main(String[])` ⇒ classic fact
  EMITS at BOTH the default release (17 — pins the classic-only arm,
  the pre-25 regression) and 25 (coexistence).
- **j21c** (green, ADDITIONAL @Test — j20's `Shadow.java` shape stays
  untouched in j20, zero edits to existing cells): member `String` of
  the declaring type itself ⇒ NO fact.
- **j21d**: qualified `java.lang.String[]` parameter with the member
  shadow present ⇒ fact EMITS (qualified spelling is unambiguous).
- **j21e** (mutant-pin, green at head — the file-wide check declines
  it today; the pin guards arm T against the scoped predicate):
  regular file, TOP-LEVEL `class String {}` in the same CU (no
  import) + `App.main(String[])` ⇒ NO fact.
- **j21f** (red): SIBLING nested class —
  `class App { class Inner { class String {} } public static void
  main(String[] a) {} }` ⇒ fact EMITS (kills the descendant-prefix
  mutant; j21b's `Other` does not exercise the $-chain comparison).
- **j21g** (mutant-pin, green at head — guards the extends arm):
  same-file SUPERCLASS member — `class Base { class String {} }
  class App extends Base { public static void main(String[] a) {} }`
  ⇒ NO fact.
- **j21h** (mutant-pin, green at head — guards the implements arm):
  same-file INTERFACE member via implements — `interface I { class
  String {} } class App implements I { public static void
  main(String[] a) {} }` ⇒ NO fact.
- **j21i** (pairwise pins, THREE fixtures in one @Test; fixtures 1-2
  red at head — the import arm accepts the canonical import today —
  fixture 3 pins CodeRabbit finding 1's canonical repro): (1)
  `import java.lang.String;` + same-CU top-level `String` (regular
  file) ⇒ NO fact; (2) `import java.lang.String;` + same-file
  superclass member ⇒ NO fact; (3) `import java.lang.String;` +
  member `String` of the DECLARING TYPE (regular file — CodeRabbit
  finding 1's exact shape) ⇒ NO fact.
- **j21j** (red, plan-review round 3 finding 1): method type
  parameter — `public static <String> void main(String[] args)` ⇒ NO
  fact (the parameter is the type variable, erasing to `Object[]`;
  today the classic arm emits — fabrication). NOTE (round 4 finding
  7): an ENCLOSING-CLASS type parameter `class App<String>` cannot
  shadow at a static main's parameter site — javac rejects it
  ("non-static type variable String cannot be referenced from a
  static context", JLS 8.1.2) — no arm needed; derivation recorded.
- **j21k** (red, plan-review round 3 finding 2): CROSS-FILE
  selected-file superclass — `import other.Base;` +
  `class App extends Base { public static void main(String[] a) {} }`
  with a selected `other/Base.java` containing `class Base { class
  String {} }` ⇒ NO fact (AGENTS's followed set; today the file-wide
  check on App.java never sees Base.java's String — fabrication).
- **j21l** (red, plan-review round 4 finding 1; semantics corrected
  round 5): single-static-import — `import static other.Holder.String;`
  (Holder declares a public static member class String) +
  `main(String[])` ⇒ NO fact (today the import arm sees nothing —
  fabrication). **Complement cell (round 5 finding 1, same @Test)**:
  `import static java.lang.Math.*;` + `main(String[])` ⇒ fact EMITS
  (the must-EMIT pin that kills the over-declining on-demand mutant —
  without it, an implementation that declines all static imports
  survives the matrix and false-declines the ubiquitous Math.*
  estate).

Floor: 1327 + 12 @Test methods (j21a-l) = **1339**. Gates:
`make adapter-test`, `make java-lint`, `make java25-e2e`, coverage
floor holds. RED-commit disposition per plan-review round 3 finding
4: truly red at head are j21a, j21b, j21f, j21i (fixtures 1-2),
j21j, j21k, j21l; j21c/j21d are green pins; j21e/g/h are mutant-pins
that land in the GREEN commit. **j21i fixture 1 note (round 4
finding 4)**: `import java.lang.String;` + same-CU top-level
`String` is a COMPILE ERROR ("String is already defined in this
compilation unit") — the fixture is an arm-T × import mutant-guard,
not a live estate shape (unlike fixture 3, CodeRabbit's real repro).

**Residual dispositions made explicit (round 4 findings 5 and 8)**:
(a) same-package another-CU `String` (`package p; class String {}` +
`p/App.java`, no import — compiles; the parameter is `p.String[]`)
remains a RECORDED residual: the selected-file set cannot bound the
package, so `files()`-based closure is partial and full abstention
would over-decline every site; the existing j20 javadoc reference is
kept and this rationale stated beside it. (b) Arm E's `$`-prefix
over-match: a top-level class literally named `App$Inner` with an
unrelated `class App { class String {} }` in the CU falsely declines
(`"App$Inner".startsWith("App$")`) — safe direction, same accepted
#161 over-approximation class, enumerated here per the
weakness-disposition rule.

## 3. Execution route

Via the #165 session (owns the branch); this plan is validated by
adversarial review before handoff; independent verification of the
pushed head by this session afterward.

## 4. Risks

- The compact-implicit naming derivation (arm C) must use
  `typeContaining`-derived names on BOTH sides of the equality —
  probe empirically before trusting.
- The extends arm must be SINGLE-LEVEL only (multi-level remains the
  house residual) — the j21g cell plus the javadoc bound it.

Confidence: 0.88 — three-arm predicate with pinned precedent per arm;
the residual risk is the compact naming derivation, now specified
concretely per plan-review finding 3.

## 5. Review record

- Round 5 (fresh subagent): 1 MAJOR + 3 MINOR, all addressed — (1)
  MAJOR j21l's static-ON-DEMAND semantics were factually wrong
  (javac-probed: ambiguity compile error, not a shadow — the arm now
  covers ONLY the single-static spelling, the on-demand variant
  dropped with the derivation recorded, and the must-EMIT Math.*
  complement cell added to kill the over-declining mutant); (2) the
  single-static field-named-String over-decline residual enumerated;
  (3) the stale three-arm headers fixed (six arms, all labeled as
  bullets); (4) arm P's re-scan mandates annotation-argument/literal
  masking. The reviewer's final shadow-space sweep confirmed the
  space exhausted (the implicit class's own name probed and needs no
  arm; labels/annotations/variables are not type-shadows). All six
  arms' machinery routes verified byte-level against 9b06a04.
- Round 4 (fresh subagent): 1 MAJOR + 4 MINOR + 3 NIT, all addressed —
  (1) MAJOR the single-static-import `String` cell (extractImportedNames
  cannot match static imports — fabrication): arm S added, cell j21l
  (both spellings); (2) arm P's route corrected (the generic section is
  NON-capturing; re-scan the header span from method.start() against
  structuralSource — no capture-group renumbering); (3) the cross-file
  arm's machinery citation corrected to TextLayer21.resolveContractType
  + the extendsQuartzJobBean pattern; (4) j21i fixture 1 noted as a
  compile-error mutant-guard, not a live estate shape; (5) the
  same-package another-CU residual disposition made explicit with its
  rationale; (6) arm-count headers fixed (six arms, I labeled);
  (7) the enclosing-class type parameter excluded by the static-context
  rule (javac-probed, derivation recorded); (8) the `$`-prefix
  over-match manifestation enumerated. Floor recomputed 1327+12=1339.
  The reviewer probed all boundary shapes empirically with javac.
- Round 3 (fresh subagent): 2 MAJOR + 2 MINOR + 2 NIT, all addressed —
  (1) MAJOR the METHOD TYPE PARAMETER `<String>` shadow (JLS 6.3/6.4.1,
  fabrication — the parameter is the type variable erasing to
  Object[]): arm P added (bounded read of the METHOD regex's captured
  generic section), cell j21j; (2) MAJOR the CROSS-FILE selected-file
  superclass is AGENTS's FOLLOWED set, not a house residual (the plan
  had misquoted AGENTS): the inherited arm widened to selected-file
  resolution by JLS 6.4.1 precedence, cell j21k; (3) MINOR CodeRabbit
  finding 1's canonical repro (import × arm E) pinned as j21i fixture
  3; (4) MINOR j21e/g/h relabeled mutant-pins with the RED/GREEN
  commit disposition stated; (5) NITs: the enclosing-method local
  class probe added, the inapplicable superinterfaces-after-first
  clause dropped. Floor recomputed 1327+11=1338. The reviewer
  verified both findings, the arms, the compact-file JLS 25 §7.3
  validity, and confirmed `@interface String` is accidentally covered.
- Round 2 (fresh subagent): 1 MAJOR + 3 MINOR + 1 NIT, all addressed —
  (1) MAJOR the implements-clause inherited member gap (JLS 8.1.5/9.5,
  fabrication regression): the inherited arm widened symmetrically to
  extends AND implements names, cell j21h added; (2) residual
  enumeration completed (implements shapes covered; different-file
  superclass; private/not-inherited superclass member as safe
  over-approximation; multi-level/superinterfaces-after-first/
  nested-qualified as house residuals); (3) the Quartz
  memberTypeShadowsImport null-enclosing skip recorded as a LIVE
  separate fabrication follow-up (same-CU top-level JobBuilder),
  out of scope; (4) j21c clarified as an ADDITIONAL @Test (j20
  untouched, zero-edits rule honored); (5) pairwise import×shadow
  pins added as j21i. Floor recomputed 1327+9=1336. The reviewer
  re-verified both CodeRabbit findings line-by-line, the arms T/C/E,
  the default-release-17 claim, and the baseline 1327.
- Round 1 (adversarial subagent): 2 MAJOR + 2 MINOR + 2 NIT, all
  addressed — (1) MAJOR the CU-top-level arm (T) was missing
  (fabrication regression vs the file-wide check's accidental
  coverage); (2) MAJOR the matrix lacked the sibling-nested
  (mutant-killing) and same-file-superclass (fabrication) shapes —
  extends arm FOLLOWED per AGENTS, cells j21e/f/g added; (3) MINOR
  the compact-implicit discrimination specified (CompactSourceFileDetection,
  not typeDeclarationStart==0; typeContaining-derived names both
  sides); (4) MINOR local re-expression mandated (sharing would
  change the Quartz consumers' null-enclosing semantics); (5) NIT
  sibling-method local-class String recorded as residual; (6) NIT
  j21c documented as a re-pin, floor recomputed 1327+7=1334. The
  reviewer verified both CodeRabbit findings against 9b06a04's code
  line-by-line.
