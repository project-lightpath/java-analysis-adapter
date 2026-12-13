# PLAN-259 — E-add-3: canonical @Path identity for BOTH twins (jakarta/javax-only)

Issue #259, carved from #250 (task 3, deferred behind #246-B; deferred in
PLAN-250 §1, RESOLUTION-250). Branch: `issue-259-path-rigor`, based on
origin/main `a50d820e` (verified: origin/main IS an ancestor of HEAD,
2026-12-13). Baseline rule: `origin/main` explicitly, never the local
stale `main` pointer.

CONFIDENCE: 0.92 (preflight verified every site in the tree; the guarded
form, the header-scoped precedent, and the positive-control cells all
read in code; residual risk = fixture-shape surprises the RED run will
surface, and the headerScoped=true choice, which is reasoned from the
FES:342 class-co-annotation precedent + the guard's own javac-probed
JDK-4901280 receipt, not yet pinned by run at the twin sites).

## 0. Preflight facts (each verified in the tree, 2026-12-13)

- **The hard dependency is satisfied.** PR #247 (the #246 A-F track) is
  MERGED into origin/main at `a50d820e` (2026-12-13T18:32:38Z), and the
  item-B guard is present in main: `memberTypeShadowsImportFor` /
  `memberTypeShadowsImportForHeader` (TextLayer12:100/:170) with the
  enclosing-chain scoping (`ownerNestedInEnclosing`, TextLayer12:204)
  and the header/body split (#246 §CR1 P1, JDK-4901280). Build on the
  guarded 6-arg `canonicalAnnotationOccurrences` — the preflight
  condition of #259 and of PLAN-250 §1.
- **The twins (both read in code, current tree):**
  - File-level: `FrameworkInjectionScanning.componentOrPath`
    (FIS:145-154) — `scanner.hasAnnotation(mask⁡(file.classAnnotationBlock()), "Path")`
    on the `QUARKUS` arm. Its @Path disjunct has exactly ONE consumer:
    the fact-level top-level arm of `memberGatewayAllows` (FIS:222-228
    calls it back; the Quarkus scanner-layer file pre-gate was removed
    in S5). The Spring paths (`injectionPoints:38` guards
    `framework != QUARKUS`; `constructorInjectionPoints:57-60` is
    annotated-only for Quarkus) consume only the `springComponent` arm,
    never the @Path disjunct — one change here covers the file-level
    twin at its single consumer; no call-site edits.
  - Nested arm: `memberGatewayAllows` (FIS:244-255) —
    `isArcBeanClassShape(...) && scanner.hasAnnotation(mask⁡(declaringTypeAnnotationBlock(scanner, file, owner)), "Path")`.
  - Both pass the FULL mask chain today (stripComments →
    maskStringLiterals → maskAnnotationArguments; the K127h/K121
    discipline — a `@Wrap(@Path("/unused"))` VALUE does not match; only
    paren interiors are blanked, names survive). The chain stays; the
    canonical identity check is ADDED, not substituted for masking.
- **The guarded form** (TextLayer12:49-86):
  `canonicalAnnotationOccurrences(file, ownerTypeName, block, simpleName, canonical, headerScoped)`.
  Admits an occurrence when (a) the extracted annotation type IS in the
  canonical set (qualified spellings, shadow-proof — the K81 precedent),
  or (b) the simple spelling binds to a canonical SINGLE-TYPE import
  (`importedTypes(simpleName, file)`, explicit imports only, JLS 6.4.1:
  import beats same-package) AND the member-namesake guard does not
  shadow it (`ownerTypeName != null`; null-owner SKIPS the guard — the
  recorded wrapper residual; the twins have the owner in hand and must
  NOT use the null-owner wrappers at TextLayer13:232-236).
- **headerScoped precedent:** FES `coAnnotationsSatisfied` (:331-349)
  passes `headerScoped=true` for CLASS-HEADER occurrences with the
  declaring type as owner. Both twins check a type's own annotation
  header (classAnnotationBlock / declaringTypeAnnotationBlock) →
  `headerScoped=true`, `ownerTypeName` = the type being admitted
  (`file.typeName()` file-level, `owner` nested). Consequence (javac-
  probed in the guard itself, JDK-4901280): a SELF-member namesake does
  NOT shadow at its own class header (the class body's scope does not
  cover the header) — admits; only PROPER-ANCESTOR member namesakes
  shadow — declines. K259d pins this at the twin sites.
- **No existing canonical set for ws.rs.Path exists in src/main**
  (grep: zero `jakarta.ws.rs`/`javax.ws.rs` in src/main). The twins mint
  the set: `Set.of("jakarta.ws.rs.Path", "javax.ws.rs.Path")` (the
  issue's "incl. the javax spelling"). One shared constant + one shared
  private helper in FIS — the literal no-per-arm-forking shape.
- **Positive controls (zero-edit):** K121 `FrameworkEntrypointFactsTest:13999`
  (nested jakarta @Path → 2 injection facts) and K127h `:14721`
  (file-level two-literal masked chain → RealTop127 admits,
  PhantomTop127 declines) both declare no member namesake — they stay
  green UNCHANGED under the policy (canonicalImport arm admits;
  `Wrap127h`'s `Path value();` is a USE of the imported canonical, not a
  namesake declaration). `RealTop127` carries the explicit
  `jakarta.ws.rs.Path` import; `PhantomTop127` does not (it declines
  via the mask chain today and additionally via no-import under the
  new policy). Their fixtures never spell the user-@Path namesake
  (verified in code, the PLAN-250 §1 checklist condition).

## 1. The GREEN change (one policy, both twins)

In `FrameworkInjectionScanning`:

```java
// canonical jakarta/javax.ws.rs.Path identity — the ONLY @Path set the
// bean-gate twins admit (#259, the K81 lookalike family; PLAN-238
// round 8 rigor parity: seam-wide, never per-arm).
private static final java.util.Set<String> CANONICAL_PATH_ANNOTATIONS =
    java.util.Set.of("jakarta.ws.rs.Path", "javax.ws.rs.Path");

/** True when the type's own (masked) annotation header declares a REAL jakarta/javax @Path. */
private static boolean canonicalPathDeclared(SourceFile file, String owner, String maskedBlock) {
  return !SourceMetadataScanner.canonicalAnnotationOccurrences(
      file, owner, maskedBlock, "Path", CANONICAL_PATH_ANNOTATIONS, true).isEmpty();
}
```

- File-level twin (FIS:145-154): the `|| scanner.hasAnnotation(...)` arm
  becomes `|| canonicalPathDeclared(file, file.typeName(), maskedBlock)`
  where maskedBlock is the SAME full chain output (K127h discipline).
- Nested twin (FIS:244-255): the `scanner.hasAnnotation(...)` arm becomes
  `canonicalPathDeclared(file, owner, maskedBlock)`; the
  `isArcBeanClassShape` conjunction and everything else unchanged.
- ONE helper, ONE canonical set, both arms call it — per-arm divergence
  is structurally impossible (the E-add-1/2 class).
- The Spring arms untouched; `isQuarkusBeanCandidateDeclared` untouched.

## 2. Equivalence-class matrix (JLS 6.5/6.4.1/6.3, not example-derived)

Decision at a twin's class-header occurrence of the SIMPLE spelling
`@Path`, weakest-to-strongest binding:

| # | Binding form in force | javac binds | Policy result | Cell |
|---|---|---|---|---|
| 1 | On-demand import (`import jakarta.ws.rs.*;` / `import demo.*;`) | package member | DECLINE (canonicalImport reads explicit imports only — the shared helper's family-wide behavior) | boundary §3, no cell |
| 2 | Same-package type (`demo.Path`, no import) | the same-package type | DECLINE (not canonical) | K259a file-level (RED), K259b nested (RED). Same-CU TOP-LEVEL namesake, no import (the one `6.5` form the matrix otherwise omits, round-3 finding 2): javac binds the same-CU type, mechanism and result identical to this row — DECLINE, no cell needed; WITH a canonical import the shape cannot compile (single-type import conflicts with the same-CU type) — moot |
| 3 | Same-package type + explicit canonical import | the IMPORT (import beats same-package, JLS 6.4.1) | ADMIT | **K259g (PIN)** — an open cell finding 1 of round 1: the existing controls pin row 4 only (no same-package competitor in either fixture) |
| 4 | Single-type canonical import, no namesake | jakarta/javax.ws.rs.Path | ADMIT | K121/K127h controls, K259e javax control |
| 5 | Single-type import + MEMBER namesake, proper-ancestor scope (outer declares `@interface Path`; occurrence at nested header inside outer's body) | the MEMBER (shadows the import in the enclosing body) | DECLINE (the #246-B guard, header form) | K259c (RED — the hard case the guard exists for) |
| 5b | Single-type import + MEMBER namesake in a SIBLING top-level type (occurrence at the admitted type's own header) | the IMPORT (sibling body out of scope, z23c10) | ADMIT | **K259h (PIN)** — an open cell, finding 2 of round 1: guards the header form against a future file-wide widening |
| 6 | Single-type import + SELF-member namesake (occurrence at the namesake-declaring type's OWN header) | the IMPORT (JDK-4901280: body scope does not cover the own header) | ADMIT | K259d (PIN — discriminates headerScoped=true) |
| 7 | Method-local namesake + import | the import (locals out of scope at headers, K90) | ADMIT (guard excludes locals by construction) | no cell (guard's own family, receipted) |
| 8 | Qualified spelling `@jakarta.ws.rs.Path(...)` | the named type | ADMIT regardless of any shadow | K259f (PIN, the K81 qualified-is-shadow-proof precedent) |
| 9 | javax spelling (import javax.ws.rs.Path) | javax.ws.rs.Path | ADMIT | K259e (PIN) |

Pairwise interactions probed by cells: lookalike × file-level/nested
(K259a/b), lookalike × qualified (K259f), lookalike × import (K259g),
namesake × import × header scope, ancestor vs self vs sibling
(K259c/d/h), spelling-variant × mask chain (K259f keeps the masked
chain — its arguments are paren-interior text). TWIN-SITE ×
SCOPE-VARIANT crosses (rows 3/5b/6 at the NESTED site) are covered by
the shared-helper disposition (round-2 finding 3): both arms call the
ONE `canonicalPathDeclared` — identical owner semantics, identical
guard — and K259c already exercises the nested site's runtime `$`-form
owner through the header guard (positional resolution verified;
K259d's self-cancel is the equals fast-path, name-form-insensitive),
so a nested-site K259d/K259g/K259h twin would probe the same code path
twice; the cross cells are recorded here rather than duplicated.

### 2.1 Cells (all NEW, in FrameworkEntrypointFactsTest, quarkus-cdi-annotations
metadata, fact-level `/dependency_injection` assertions mirroring
K121/K127h; ZERO edits to existing tests)

- **K259a (RED)** file-level same-package lookalike:
  `demo/Path.java` (`package demo; public @interface Path { String value() default ""; }`),
  `demo/H259a.java` plain, `demo/Look259a.java` =
  `@Path("/x") public class Look259a { @Inject H259a h; }` with NO
  jakarta import → 0 facts (RED: `Look259a#h` mints today through the
  single top-level member arm — both the file-level twin and the
  top-level member arm ride the one `componentOrPath` call at
  memberGatewayAllows:228).
- **K259b (RED)** nested-arm same-package lookalike, the K121 shape
  with the import swapped for the same-package type:
  RestOuter KEEPS `@ApplicationScoped` (the exact K121 fixture modulo
  the Path import swap — pinned to avoid fixture-shape churn; either
  choice resolves identically because the nested arm reads only the
  nested type's own block/shape), nested `@Path("/nested") public
  static class NestedResource { @Inject Helper; @Inject setter }` → 0
  facts (RED: 2 mint today through the SINGLE member-arm path — the
  scanner-layer file pre-gate was removed in S5). The cell WRITES ITS
  OWN per-root `demo/Path.java` lookalike (round-2 finding 2: every
  cell writes a fresh `quarkusRoot(...)`, so no cross-cell fixture
  sharing exists to lean on).
- **K259c (RED)** the #246-B hard case: RestOuter IMPORTS
  `jakarta.ws.rs.Path` AND declares member `public @interface Path
  { String value(); }`; nested `@Path("/nested") public static class
  NestedResource { @Inject Helper }` → 0 facts (javac: the member
  shadows the import in RestOuter's body, which covers the nested
  header; RED today: the simple-name check mints).
- **K259d (PIN)** self-header namesake, file-level: Look259d =
  `import jakarta.ws.rs.Path;` + `@Path("/x") public class Look259d
  { public @interface Path { String value(); } @Inject H h; }` →
  1 fact (JDK-4901280: binds the import at its own header; green today
  AND after — pins headerScoped=true against the body-scoped variant).
- **K259e (PIN)** javax spelling, both twins in one fixture:
  `import javax.ws.rs.Path;` on a top-level class and a nested resource
  → facts EMIT for both (green today and after; pins that the canonical
  set does not drop the javax spelling).
- **K259f (PIN)** qualified spelling beats the same-package lookalike:
  the cell writes its own per-root `demo/Path.java` (identical content
  to K259a's); Qual259f =
  `@jakarta.ws.rs.Path("/x") public class Qual259f { @Inject H h; }`
  (no import) → 1 fact (green today and after; the qualified arm of the
  shared helper).
- **K259g (PIN, round-1 finding 1)** same-package lookalike LOSES to an
  explicit canonical import (JLS 6.4.1, matrix row 3): the cell writes
  its own per-root `demo/Path.java` (identical content); Imp259g =
  `import jakarta.ws.rs.Path; @Path("/x") public class Imp259g { @Inject H h; }`
  → 1 fact (green today and after; pins that the other-CU same-package
  competitor — invisible to the same-file guard — does not disarm the
  canonical import).
- **K259h (PIN, round-1 finding 2)** sibling-top-level namesake does
  NOT shadow at another type's own header (z23c10, matrix row 5b): two
  top-level types in one CU,
  `demo/Sib259h.java` = `import jakarta.ws.rs.Path;`
  + `@Path("/x") public class Sib259h { @Inject H h; }`
  + `class Sibling259h { public @interface Path { String value(); } }`
  → 1 fact (green today and after; the sibling's body is out of scope
  at Sib259h's own header — pins the header guard's proper-ancestor
  boundary against a future file-wide widening).

RED commit = K259a/b/c (+K259d/e/f/g/h present, all green pre-change);
GREEN commit = the §1 change. The RED run itself is the empirical probe
of every RED claim (run the eight cells only, then full gates at GREEN).

## 3. Boundary / residual ledger (decline-direction unless noted; never fixed in-PR)

- **On-demand-import blindness** (matrix row 1): `import
  jakarta.ws.rs.*;` + simple `@Path` DECLINES — the shared helper reads
  explicit imports only. Family-wide for EVERY
  canonicalAnnotationOccurrences consumer (Observes, ConsumeEvent,
  Scheduled, veto, entrypoint mechanisms — none admit wildcard-imported
  canonicals via the simple spelling; the qualified spelling is the
  user's workaround). The twins inherit, deliberately — a twins-only
  wildcard arm would fork the canonical family's rigor (the E-add-1/2
  class). The one consumer that DOES read wildcards
  (`cdiProducerAnnotation`, K143) is a different seam's policy.
- **Same-package-canonical files** (`package jakarta.ws.rs;` declaring
  `@Path` with no self-import): declines — no explicit import, canonical
  binding invisible to the helper. Pathological shape; identical for the
  whole canonical family.
- **Whitespace-qualified imports** (`import demo . Carrier;` /
  `import jakarta . ws . rs . Path;`): invisible to
  `importedTypes` (TextLayer06:80) — the §10.3 family residual from
  PLAN-250, decline-direction here (the real @Path would decline).
- **Whitespace-qualified annotation NAMES**
  (`@jakarta . ws . rs . Path(...)`, legal Java): the twin occurrence
  regex is tight (`TextLayer09:25-26` — qualified spellings without
  internal whitespace) and produces NO occurrence at all for the spaced
  spelling, so the twins DECLINE it (round-2 finding 1: the earlier
  "matches but mistypes" mechanism was wrong; TextLayer07:152-160 is
  the MASKER's tolerance, not the occurrence scanner's). Same §10.3
  family, decline-direction; boundary sentence in RESOLUTION-259.
- **Cross-file inherited member namesake**: a superclass in the selected
  file set declaring member `@interface Path` shadows the import for a
  subclass's nested headers; the guard reads same-FILE declarations
  only (`namesakeDeclarations`) — ADMIT-direction at the twins (javac
  binds the superclass member; the twins would admit — the
  false-DEFINITE direction, the ONE admit-direction entry on this
  ledger; the #246 guard family's own recorded residual scope, PLAN-246
  §B, the FLPATH-5124 policy-work family; InheritedSuperclassResolution
  consults it for its own arms, not the twins'). Boundary sentence in
  the twin javadoc.
- **K127h masker leak** (malformed/unclosed annotation arguments stay
  unmasked): unchanged, false-positive direction, pre-existing, pinned
  by the K127 family.

## 4. Family audit — the OTHER simple-name "Path" sites (NO changes, boundary only)

The canonical rigor is deliberately scoped to the TWO bean-gate twins
(the issue's bounded scope). Sibling simple-name sites stay simple-name,
each gets the boundary sentence + E-family link in RESOLUTION-259 (none
are bean-gate admissions, so no rigor is forked WITHIN a seam):

- `FrameworkRouteScanning:75` (`quarkusClassPath` class-block probe),
  `:276-278`/`:344` (method-level route mirrors) and
  `FrameworkRouteValues:72-75` — route-VALUE extraction, not bean
  admission; the javac mirror is authoritative when present.
- `SourceMetadataScannerState:170` (`NON_QUALIFIER_ANNOTATIONS`) and
  `TextLayer16:175-176` (symbol adds) — name-classification lists.
- Method-level entrypoint @Path route mechanisms run through
  `AnnotationMechanism.canonicalNames` (FES:316) ONLY for the registered
  frameworks (consume-event/scheduled/observes metadata) — the plain
  Jakarta-REST route lane has no such mechanism registry; a follow-up
  family candidate, not in-PR.

## 5. TDD protocol and gates

- **PLAN_259_01**: this plan (documentation-only commit).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  Engram-grounded), full fact-check of every row against the tree; loop
  fresh reviewers until zero addressable findings and confidence >90%,
  else escalate.
- **RED_259_01**: the eight cells, run against the unchanged tree —
  K259a/b/c MUST fail (receipt), K259d/e/f/g/h MUST pass (control pin).
  Cells-first, zero production edits.
- **GREEN_259_01**: the §1 change only. Gates AFTER: `make adapter-test`
  (zero failures; heavy-slot protocol — wait helper FIRST, claim ticket,
  lane in the foreground of that shell for its whole lifetime),
  `make java-lint` (zero findings, digest-pinned Temurin 17).
- **REVIEW**: fresh adversarial implementation review of the full diff
  (alignment + probe receipts + full-tree re-hunt of the @Path
  simple-name class + prose-claim audit + fixture pins-nothing audit);
  loop to IMPL-SOUND >90% or escalate.
- **EVIDENCE_259**: `make adapter-coverage` (85% floor, merge-blocking)
  receipt + evidence in RESOLUTION-259; commit the resolution record.
- Push, `@coderabbitai full review`, disposition findings (precision-
  matched timer retries on the rate-limit window), PR stays open — NOT
  merging without the owner's word.
- Labels per-item; docs land as ordinary commits alongside the items
  they document.
