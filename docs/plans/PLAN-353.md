# PLAN-353 — 243-C split S2a: mint-site arbiter core + marker wiring

Parent #302, issue #353 (slice 2 of 5 of the PR #340 re-split). ONE
squash-commit PR onto merged S1 (main @ d2f2b7fa), under ~2.2k lines.
Landing order: PR-D → S1 (#366, merged) → **S2a (this)** → S2b (#354) →
S3b (#355) → S3a (#356).

Reference tree for every fact: `javac-ctor-gate` @ 1cfc22a3 (the
all-green #340 branch). ALWAYS diff the reference file against current
main per file before transplanting any hunk.

Revision 2 — adversarial plan-review round 1 folded (9 findings: 3
Major — cross-file `\u` residual enumerated + receipted, the
`wildcardResourceAdmitted` coverage made explicit, three missed
stale-prose sites; 4 Minor — convenience-ctor arg, JAE method-level
add, line-budget receipt, detector probe cells; 2 Nits — citations,
pre-decided prose dispositions).
Revision 3 — round 2 folded (88% → target >90%): the guard's
`\b`-left-boundary transplanted as the presence arm's fixed
lookbehind (thread-4995031241 class, a third MintArbitration
deviation); the :57/:73 rewrite directions corrected to the actual
post-S2a mechanics; TL19 pre-decided production-dead (unit-only
seam); BFM citation tree-labeled; 10-arg wording; zero-hex-digit
semantics aligned between §2.1 and §5.

## 0. Spec of record

- Issue #353 body (production hunks, cell list, pitfalls, acceptance).
- Issue #353 comments 7888918042 (round-4 comment-stripping),
  7890304236 (round-5 unicode escapes), 7890497180 (round-6
  translation-before-strip ordering), 7890618721 (round-7 detection
  rule) — routed NEW WORK for this slice, spec'd in PLAN-302 §(e).
- CodeRabbit round-5 thread 4983804708 (verbatim subject: "Do not use
  file start when the boundary search exceeds 500 characters.") — the
  k366 boundary-scan fix, receipts this issue.
- AGENTS.md parser-selection ruling: import-line matching is EXEMPT
  from the javac-first ruling (a boundary scan over MASKED text needs
  no Java-syntax parsing).

## 1. Preflight census (verified on main @ d2f2b7fa)

- `MintArbitration.java` does NOT exist on main; exists whole (516
  lines) at 1cfc22a3. Every symbol it consults exists on main with the
  S1-shaped signatures: `canonicalAmbiguity` set-parameterized
  (AnnotationSurfaceWildcard:299), `InheritedMemberNames
  .inheritedMemberTypeNames`, `samePackageTypeCandidates` (TL17:256),
  `typeDeclarations`, `typeContaining`, `enclosingType` (TL11:76),
  `hasModifier`, `annotationOccurrences`, `maskAnnotationArguments`,
  `normalizeAnnotationText`, `isAnonymousOwner` (Scanner:113),
  `SourceMetadataScannerFileExtracts.literalMaskedSource`.
- MAIN-DELTA the reference tree lacked: `canonicalAmbiguity` now has
  the #283-freeze INHERITED arm (ASW:357, IncludingSelf for BODY) —
  the reference arbiter's separate conjunct (c) is SUBSUMED. Keep the
  conjunct byte-faithful (decline-idempotent defense-in-depth) and
  javadoc the subsumption.
- Citation note (review finding 8): `typeDeclarations` lives in
  TextLayer08, `typeContaining` in TextLayer16, `enclosingType` in
  TL11:76 — all exist on main.
- `literalMaskedSource = maskStringLiterals(stripComments(raw))` —
  ALREADY comment-stripped (TextLayer07:59, FileExtracts:91): the
  round-4 "comment-stripped view" requirement is satisfied BY
  CONSTRUCTION on this tree; pin it with the named decline cell (§4).
- `structuralSource` is length-preserving (CommentMasker blanks to
  spaces) — offset arithmetic in `staticImportableMemberType` stays
  valid on the S2a tree.
- `injectionQualifiers` (JavacFrameworkQualifierFamilies) has exactly
  TWO callers on main — both this slice's InjectionMemberScanning
  sites (TL19:143 is a different legacy method, not a caller).
- S1's k366 cell (malformed-import, FrameworkEntrypointFactsTest:18481)
  is a CDI-PRODUCER-path cell — unaffected by the arbiter. The NEW
  boundary-scan cell (also named k366 in the issue body) gets the
  distinct method name `k366BoundaryScanFindsTheBoundaryPastLargeArguments`
  and a distinct fixture dir — both k366 cells stay.
- S1 wrote stale-slice banners that this slice makes FALSE (§6).

## 2. Production hunks (hunk-level ownership)

1. **MintArbitration.java — the WHOLE file**, transplanted from
   1cfc22a3 with THREE deviations, each javadoc'd in place:
   - **k366 boundary fix** (thread 4983804708): in
     `staticImportableMemberType`, delete the `floor = max(0,
     type.start()-500)` / `boundary = 0` fallback; scan back over the
     masked view to the ACTUAL `{};` boundary exactly as
     `TextLayer11.typeAnnotationBlock` (:102-109) does
     (`boundary` from `type.start()-1` down to 0, header =
     `source.substring(boundary+1, type.start())`). No floor, no
     file-start fallback.
   - **Fail-closed `\u`-drop** (rounds 5-7): a new final conjunct in
     `wildcardSimpleNameAdmitted` — when the RAW source
     (`file.source()`) of the REQUESTING compilation unit contains a
     JLS 3.3 unicode escape, the wildcard path DECLINES (the file's
     import lines are unmatchable-raw: escaped keywords
     `\u0069mport` and escaped bodies `x.Outer.\u0049nject` are
     invisible to every matcher, and escape-formed comments
     `\u002f\u002ac\u002a\u002f` would reintroduce comments after the
     strip pass — translation precedes comment recognition, javac's
     own order; not decoding at all covers the whole class,
     fail-closed). Detection: a backslash run of ODD length whose
     last `\` is followed by one-or-more `u` and then ZERO-OR-MORE
     hex digits (an empty digit run COUNTS — a `\`+`u` with no
     digits is a non-compiling file; malformed escapes count — a
     non-compiling file's bindings are unprovable). PLACEMENT IS LOAD-BEARING (review finding 2): the
     conjunct lives in `wildcardSimpleNameAdmitted` — the shared core
     that BOTH arbiter entries delegate to
     (`arbitratedSimpleInjectAdmit` → `wildcardMarkerAdmitted` → it,
     AND `wildcardResourceAdmitted` → `wildcardMarkerAdmitted` → it),
     so the Resource marker's binding decision gets the same drop by
     construction — a wildcard-bound `@Resource` in an escaped file
     cannot fabricate a `ResourceDefault:` enrichment. Scope: the
     arbiter's wildcard path ONLY — explicit-import-required paths
     decline anyway when escapes drop their lines; the S2b producer
     consult wiring rides #354. CROSS-FILE RESIDUAL (review finding
     1, receipted in §7): the drop covers the REQUESTING file only;
     escaped DECLARATIONS in consulted sibling files (same-package
     candidate files via TL17, inherited-member chain files,
     single-static holder files) are invisible to the tree's
     declared-type extraction — a PRE-EXISTING tree-wide blindness
     (extractTypeDeclarations never decodes) that affects every
     name-resolution consumer, not newly introduced here; receipted
     with the full manifestation enumeration. Same-file residual:
     over-declines a file with a `\u` anywhere (even in a string
     literal, even `\\u`-spelled) — decline-direction, receipted.
   - **Guard left-boundary deviation** (round-2 review finding 1): the
     reference guard's loose matcher opens with `\bimport` — `\b`
     matches INSIDE `$import` (`$` is a non-word char), so a legal
     `int $import = a.b.Inject;` line yields body `= a.b.Inject`,
     `endsWith(".Inject")` fires a SPURIOUS veto on a compiling file —
     the exact thread-4995031241 class the in-tree presence arm
     (MalformedImportScanning:66-80) already fixed with the
     identifier-part lookbehind. Transplant the guard's loose matcher
     with the lookbehind form
     `(?<![\p{javaJavaIdentifierPart}])import` (the sibling's fixed
     left boundary — one more lane of the same discipline), NOT the
     reference's `\b`; receipt the divergence in the guard's javadoc
     (main-parity with the presence arm; the reference's `\b` was the
     pre-fix shape). A DOT-preceded `foo.import a.b.Inject;` still
     matches (a dot is not an identifier part) and declines
     fail-closed — same as the presence arm.
   - **Javadoc re-audits for THIS tree** (stale-prose class): the
     `wildcardSimpleNameAdmitted` consumers list (veto + gate consults
     ride S2b/S3b); `witnessPointDefensesDecline`'s caller
     (memberGatewayAllows D2/D3) rides S3a — interim deadness
     receipted (the explicitCdiProducerImport precedent); conjunct
     (c) subsumption note (§1).
2. **InjectionMemberScanning** — full #340 hunks: the registry ∨
   arbiter disjunction at the field and method mints, the
   `wildcardResourceAdmitted` consults at both sites, the
   `wildcardAdmitsConstructorShape` helper (its javadoc REWRITTEN to
   cite the K119 identification cut WITHOUT the
   `ArcVetoScanning.arcConstructorEligible` forward reference — S3b),
   and the `wildcardMint` marker args on both constructions (10-arg
   after the §2.4 canonical-ctor growth).
3. **JavacFrameworkQualifierFamilies** — the
   `wildcardResourceAdmit` flag hunk (8th param, javadoc from the
   reference; both callers updated, no other callers exist).
4. **SourceMetadataScannerState.InjectionPoint** — the
   `wildcardMint` component hunks (:804-821: record component, compact
   constructor NONE, null-default, AND the 3-arg convenience
   constructor's positional `NONE` — the canonical constructor grows
   to 10 args, so the convenience delegate at :808-811 gains the extra
   `JavacAbstentionEvidence.NONE` or it will not compile; that compile
   break in RED-phase is EXPECTED, not a transplant error).
5. **FrameworkInjectionScanning — hunk A ONLY**: the constructor
   mint's 10-arg `InjectionPoint` construction with the K119
   registry-only ruling comment. Hunk B (`memberGatewayAllows`
   producerEvidenceOwners/witness supplier) is S3a — DO NOT TOUCH the
   6-arg signature or the filter call in BoundedFrameworkModel:133-146.
6. **BoundedFrameworkModel** (REFERENCE-tree cite: :841-846) — the
   `siteAttributes.putAll(injection.wildcardMint()
   .injectionWildcardAttributes())` hunk (the ONLY publication path of
   `injection_wildcard_ambiguous` that k222 asserts; on main the
   putAll sits in `siteAttributes` around the same region — locate by
   content, not line). The producerEvidenceOwners filter block is
   S3a — not this slice.
7. **JavacAbstentionEvidence** — a METHOD-LEVEL ADD of
   `injectionWildcardAttributes()` (its only caller is the putAll).
   Do NOT restore the reference javadoc block around it: main's
   surrounding javadoc carries the T-5/#320 prose
   (`duplicate_single_type_import` static-flavor coverage, rung-6)
   that the reference predates — keep main's, add the method with its
   own reference-derived javadoc.
8. **TextLayer16 javadoc re-audit** — `hasCanonicalResourceAnnotation`
   (:339-364): the S1 "rides the S2b slice" prose becomes FALSE (the
   wildcardResourceAdmit flag lands HERE); restore the reference's
   "retired by that flag" wording, adjusted to name
   `MintArbitration.wildcardResourceAdmitted` as the in-tree flag
   source landing in this slice.

## 3. TDD order (RED → GREEN → REFACTOR per item; gates after every item)

Slices are squashed, but commits follow the repo's RED_nn / GREEN_nn /
REFACTOR_nn / EVIDENCE_nn discipline on the branch:

1. RED: transplant the 17 reference cells + write the 5 NEW cells
   (k366 boundary-scan, comment-form decline, escaped-body decline,
   escaped-keyword decline, escape-formed-comment decline). Cells land
   in FrameworkEntrypointFactsTest after the K206 region, preserving
   the reference's section banner (re-audited, §6). RED receipts
   quoted per cell (no MintArbitration on the tree ⇒ wildcard-admit
   cells fail with the fact missing; k366 boundary cell is RED only
   against the BUGGY transplant shape — sequence it RED inside the
   MintArbitration transplant step).
2. GREEN: the §2 hunks, minimal per item, in compile-dependency
   order: State.InjectionPoint → JavacAbstentionEvidence →
   MintArbitration (with the three deviations) →
   JavacFrameworkQualifierFamilies → InjectionMemberScanning →
   FrameworkInjectionScanning hunk A → BoundedFrameworkModel →
   TextLayer16 javadoc.
3. REFACTOR: none expected (transplant); any PMD-forced placement
   change is behavior-identical and receipted in the commit message.

## 4. Cell inventory (by method name)

From the reference tree (transplant; audit each cell's assertion
prose against THIS tree — fixtures' `\u0040` text-block spellings
decode at TEST-compile time, so written fixtures contain real `@` and
do NOT trip the `\u`-drop):

k202, k202b (static vacuity), k203b, k204, k207, k209, k209Unit, k210,
k210Unit, k222 (head cell — the D1 arbiter banner), k225, k230, k344,
k348, k349, k350, k355.

NEW cells (named decline cases + the thread's repro):

- `k366BoundaryScanFindsTheBoundaryPastLargeArguments` — a
  600-char `@SuppressWarnings`-argument fixture where the member
  annotation type is PRIVATE and must NOT pass the access check
  (boundary > 500 chars back; the buggy floor falls to file start and
  sees an enclosing `public`); control: the sub-500-char shape
  unchanged (a k349/k350-style admit/veto pair already pins it — do
  not duplicate).
- comment-form decline: `import static x.Outer./*c*/Inject;` +
  `import jakarta.inject.*;` + simple `@Inject` → DECLINE (captured
  on the comment-stripped view → unresolved holder vetoes).
- escaped-body decline: `import static x.Outer.\u0049nject;` + wildcard
  + simple `@Inject` → DECLINE (the `\u`-drop fires).
- escaped-keyword decline: `\u0069mport static x.Outer.Inject;` +
  wildcard + simple `@Inject` → DECLINE.
- escape-formed-comment decline:
  `import static x.Outer.\u002f\u002ac\u002a\u002fInject;` + wildcard +
  simple `@Inject` → DECLINE (would reintroduce a comment post-strip
  if decoded late; the drop covers it).

Fixture naming: `quarkus-k366b`, `quarkus-k367`… distinct roots per
cell; write `\\u0049` inside text blocks so the WRITTEN file carries
the literal backslash-u bytes.

## 5. Probes (empirical, no inspection dispositions)

- `\u`-detector boundary probes (scratch, not committed): `A\u0041B`
  (escape), `A\\u0041B` (escaped backslash — NOT an escape by JLS 3.3,
  but the conservative detector may fire: record which and receipt),
  `\uu0041` (multi-u legal escape), `\\u0041` at run-start,
  `\\\u0041` (odd run of 3 — eligible by JLS 3.3, MUST fire), `\u00`
  truncated (malformed — counts), `\u004` at EOF (counts), `\u` with
  ZERO hex digits at EOF (decide the empty-hex-run semantics and pin:
  a `\`+`u` with no hex digits is not a well-formed escape but IS a
  non-compiling file — count it), a lone `\` as the file's LAST
  character (run of 1, no `u` — must NOT fire), a lone `\` as the ONLY
  character (empty-file cell), escape at position 0
  (`\u0041` alone), and the no-`\u` control.
- Boundary-scan probes: exact-boundary length (the `{};` at
  type.start()-1), boundary at file start, 500/501/600-char argument
  spans, prefix-suffix overlap shapes.
- RED receipts: quote each new cell's failing output pre-GREEN
  (including the k366 boundary cell against the buggy transplant).
- Timing/rejected-shape probes: the SINGLE_STATIC_IMPORT pattern is
  unchanged from the reference (its tightDot receipts stand); the new
  detector is a linear char scan (no regex backtracking). Guard
  lookbehind probes (the §2.1 third deviation): `int $import =
  a.b.Inject;` must NOT fire the guard (lookbehind blocks);
  `foo.import a.b.Inject;` must fire (dot is not an identifier part);
  a well-formed `import static x.Outer.Inject;` must still fire
  (lookbehind is about the LEFT boundary only).

## 6. Stale-prose re-audit list (this slice makes these TRUE→FALSE or FALSE→TRUE)

- AnnotationSurfaceWildcard:294-297 — "the two bare-pair consumers
  … ride the S2b slice": the ARBITER's consult lands HERE; only the
  @VetoedProducer veto consult still rides S2b. Rewrite.
- SourceMetadataScannerTextLayer05:96-97 — "the arbiter's
  unparsedImportMentions guard … rides the S2b slice": lands HERE.
- SourceMetadataScannerTextLayer05:145-147 —
  `explicitCdiProducerImport`'s cross-file consumer still rides S2b:
  verify unchanged (no edit unless now wrong).
- SourceMetadataScannerTextLayer06:104 — "the count-mint resolver
  surfaces stay the S2b arbiter's …": read and verify.
- FrameworkEntrypointFactsTest:18303-18304 — "(S1 slice #352: the D1
  wildcard-path ARBITER section — the K222 head cell onward — rides
  the S2b slice.)": FALSE now — the section lands HERE. Rewrite the
  banner.
- FrameworkEntrypointFactsTest:18311-18315 (K205 javadoc) — "the
  {@code javacInjectionWildcard} marker mint itself rides the S2b
  slice (no production site mints the attribute in this tree)": FALSE
  now — BoundedFrameworkModel mints it here. Rewrite.
- SourceMetadataScannerMalformedImportScanning — FOUR stale "S2b"
  attributions (review finding 3): :44-45 "stays the S2b
  unparsedImportMentions arbiter's territory" → the guard lands
  in-tree here (#353); the count-mint residual itself STAYS open —
  rewrite to name the in-tree guard and keep the tracker receipt.
  :57 "a receipted S2b-arbiter residual" → rewrite with the ACTUAL
  post-S2a mechanism (round-2 finding 2): the guard's loose body
  class `[^;]*` CROSSES newlines (unlike the presence arm's
  line-bounded `[^;\n]*`), so a missing-semicolon import DOES match —
  but the body swallows the following code and the
  `endsWith(".<simpleName>")` veto practically never fires on the
  intended line (and may fire spuriously on a far-away `.Name;` —
  decline-direction). State the body-pollution mechanism, not "same
  blindness".
  :63-64 "receipted S2b/T-5 territory" (malformed STATIC lines
  invisible to THIS producer-path presence arm by main-parity
  design) → the #353 guard's loose matcher DOES see static lines;
  the producer-path blindness stays — rewrite to cite T-5/#350 for
  the kind gate and keep the main-parity receipt, dropping the
  "S2b" attribution.
  :73 "the same S2b-arbiter lane as the static shapes" → rewrite to
  state the DIVERGENCE (round-2 finding 1): the presence arm uses the
  identifier-part lookbehind and does NOT fire on `$import a..b;`;
  the #353 guard (transplanted WITH the same lookbehind, §2.1's
  third deviation) now matches that neither — the two lanes share the
  left boundary by the same discipline; a DOT-preceded shape still
  fires both, fail-closed.
- SourceMetadataScannerTextLayer19:163-170 (in the LEGACY
  `injectionQualifiers` method) — FALSE on two counts after S2a: a
  wildcard-bound simple spelling ADMITS (via the arbiter) and the
  per-marker Resource binding decision lands HERE. PRE-DECIDED fact
  (round-2 finding 3, verified by the reviewer): the legacy method
  has ZERO production callers on main — its only callers are six
  unit sites in WsQualifiedAnnotationNameTest:1343-1378; it is a
  production-dead, unit-test-only seam. Rewrite to say: wildcard-
  bound spellings admit only through the S2a arbiter's mint path
  (`JavacFrameworkQualifierFamilies.injectionQualifiers`, the
  `wildcardResourceAdmit` flag); THIS production-dead legacy seam
  keeps the declining textual predicate (unit-lane only).
- SourceMetadataScannerTextLayer17:248-249 — "the k225 pin cell rides
  the S2b slice of the #352 split": FALSE — k225 lands HERE. Rewrite
  to "(pinned in-tree by the S2a slice's k225 cell, #353)".
- SourceMetadataScannerTextLayer06:104 — "charset-rejected bodies and
  the count-mint resolver surfaces stay the S2b arbiter's lane
  (receipted)": the count-mint (TL14/TL21 `size()==1`) surfaces stay
  a receipted residual after S2a (the in-tree guard owns the
  injection mint's fail-closure, not the count-mint) — rewrite to
  name the in-tree #353 guard and keep the tracker receipt; drop the
  "S2b" attribution.
- TextLayer16:339-364 — §2.8 above.
- PRE-DECIDED no-edits (review finding 9): TextLayer05:145-147
  (`explicitCdiProducerImport`'s cross-file consumer
  QualifiedCanonicalResolution still rides S2b) — the prose REMAINS
  TRUE after S2a; no edit. AnnotationSurfaceWildcard:294-297 and
  TextLayer05:96-97 DO get edits (above).
- Every transplanted hunk's own comments audited against this tree
  (the reference's "K158"/"#301 D5" receipts stay; the
  arcConstructorEligible forward reference goes).

## 7. Residuals (receipted, cited by tracker link)

- Same-package scan-coverage residual (PLAN-302 Residuals; #302) —
  unchanged by this slice; k225 keeps pinning the compact-unit vacuity
  ON THIS TREE (re-probe: main's samePackageTypeCandidates may have
  moved since 1cfc22a3; pin the probed outcome, do not assume).
- CROSS-FILE unicode-escape blindness (review finding 1): the
  `\u`-drop fires on the REQUESTING file only. A sibling file whose
  DECLARED type names are escape-spelled (`class \u0049nject`) is
  invisible to `extractTypeDeclarations` — a pre-existing, tree-wide
  blindness (no decoder anywhere in the scan pipeline) that this
  slice neither introduces nor uniquely exposes. Full manifestation
  enumeration against the arbiter's consults: (i) conjunct (d)
  `samePackageTypeCandidates` (TL17) can miss an escaped same-package
  top-level namesake that legally outranks the on-demand import
  (JLS 6.4.1) → wildcard admit on a shadowed marker (false DEFINITE);
  (ii) conjunct (c) `inheritedMemberTypeNames` chain files — same
  miss; (iii) conjunct (e) holder files — an escaped member-type
  declaration mis-resolves as FIELD form → no veto → admit. All
  three also afflict the CANONICAL path's shadow machinery on main
  today (the same extractors feed it). NOT fixed in this slice
  because the fix requires threading a decline predicate through
  three consults owned by shared machinery outside the issue's hunk
  charter (TL17/InheritedMemberNames/typeDeclarations) — the
  tree-wide decoder decision belongs to the owner (candidate
  follow-up under #302, same class as the scan-coverage residual).
  Receipted in the `wildcardSimpleNameAdmitted` javadoc with the
  tracker link.
- The same-file `\u`-drop over-decline (§2.1) — decline-direction;
  receipted in the MintArbitration javadoc and this plan.
- Unresolved-holder veto (decline-direction, PLAN-302 (e)) —
  unchanged.
- Producer-evidence residuals: NONE — S3a carries them; this slice
  touches no producer machinery.

## 8. Gates (after every item; pinned Temurin 17.0.21.1 via
`spike/scripts/bootstrap-jdk17.sh`; never two concurrent maven builds)

- `make adapter-test` — zero failures (the lint self-test lane's
  "FAIL (Fixture.java…)" lines are noise; surefire verdict is
  authoritative).
- `make java-lint` — zero new findings.
- `make adapter-coverage` — 85% line floor (MintArbitration is new
  business logic; the 17+5 cells measure it).
- Pre-push: guarantee line-trace + fan-out area reviews + chained
  synthesis (kubernaut Tier-2 fix-batch topology) over the cumulative
  diff; then push, PR onto main, `@coderabbitai full review`, reply
  with requirement→location→probe→hash receipts, NEVER resolve bot
  threads, never merge.
- Post-push receipts to Engram (tags: issue-353, split-s2a,
  issue-302, split-executed).

## 9. Acceptance (per #353)

One commit onto merged S1; under ~2.2k lines. LINE-BUDGET RECEIPT
(review finding 6): measured arithmetic lands ≈2.2k — production
≈690 + 17 transplanted reference cells ≈1,200 + 5 new cells ≈300 +
banner/javadoc. The AGENTS.md ~2k HARD WARNING is acknowledged; the
owner's own issue body sets this slice's acceptance ceiling at "~2.2k"
(the spec of record, adversarially reviewed twice), and the cell bulk
is TRANSPLANTED REVIEW-REVIEWED reference material — trimming reviewed
fixtures would create NEW unreviewed diff, the worse trade. The
review-loop guard stays armed: if CodeRabbit rounds exceed ~10 or
findings stop decaying, STOP and escalate the split further per
AGENTS.md.
adapter-test + java-lint + adapter-coverage EXIT 0 under pinned JDKs;
no false DEFINITE; no scan-global certainty change (the
`injection_wildcard_ambiguous` marker is a DEDICATED visibility-only
family — never the fail-closed qualifierAbstention slot, no
diagnostics, no #202 cap touch — so the blast radius is nil; stated
here per AGENTS.md).
