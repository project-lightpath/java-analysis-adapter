# RESOLUTION-165 — JEP 512 entrypoint recognition via the javac index

Issue #165 (from #155 part 2). Branch `issue-165-jep512-recognition`,
plan `docs/plans/PLAN-165.md` (shipped after 4 adversarial review rounds,
r1-r4, all findings folded; r4 verdict PLAN-SHIP).

## What changed

1. **`JavacSourceSymbolIndex.MemberInfo.staticMember`** (additive): the
   static/instance distinction for members, populated from
   `Modifier.STATIC` at the single construction site — the
   `TypeShape.staticType` precedent.
2. **`JavacLaunchProtocol`** (new seam): correlates a textual main
   candidate against the index through `JavacFrameworkMemberLookup`
   (owner+name+kind+arity, silent decline on absent/ambiguous/error-type;
   flag and index gates come free through `lookup`), then applies the JEP
   512 launch-shape test to the CANONICAL member shape: `void` return,
   zero or one `java.lang.String[]` parameter, non-private access.
   Private mains are rejected by the 25 launcher (probe-verified under
   the pinned Temurin 25.0.5.1+2: `private void main()` → "Main method
   not found"; package/protected instance mains and `static void main()`
   launch; inherited instance mains launch).
3. **`FrameworkMainMethodScanning`**: a shared textual precondition
   (`name == "main"` && `returnType == "void"`) gates BOTH arms; the
   classic arm is unchanged; the launch-protocol arm fires only for
   classic-rejected shapes under `javaRelease >= 25`, emitting mechanism
   `jep512` / `jep512-quarkus` with index-derived shape symbols
   (`"void main()"`, `"static void main(String[])"` — no access modifier
   in the spelling).
4. **`BoundedFrameworkModelEntrypointFacts.mainFacts`**: mechanism→rule
   mapping (`jvm-launch-protocol-entrypoint`,
   `quarkus-main-runner`); certainty ladder unchanged (always POSSIBLE
   bounded candidates).
5. **`SourceMetadataScannerTextLayer07.read`**: compact source files
   (JEP 512) route to the implicitly declared class name derived from the
   file base name. Detection = an unenclosed method declaration: a
   METHOD-pattern match over the annotation-argument-masked source that
   is body-terminated, not control-flow-named, whose type token is not a
   declaration/allocation keyword (`new`, `class`, `interface`, `record`,
   `enum`, `return`, `throw`), at brace depth 0 measured at the captured
   NAME position. Gates: `javaRelease >= 25`, no package declaration,
   non-empty non-keyword identifier file base. Everything else keeps
   today's behavior, including the loud `IllegalStateException` for
   type-less non-compact units (imports-only, `;`-only, garbage,
   anonymous allocations, field-only — javac itself rejects field-only
   implicit classes).

## The preflight question (answered, not forced)

No port of entrypoint extraction to the javac seam was required: the
textual scanner → `FrameworkEntrypointMethod` →
`BoundedFrameworkModelEntrypointFacts` path stayed canonical, and the
index joined as a correlation seam — exactly the
`JavacFrameworkAnnotations`/`JavacInjectionTypeShapes` pattern the issue
named.

## Evidence

- Probe receipts: launch-protocol behavior under the pinned Temurin
  25.0.5.1+2 (private rejection, access/static/no-arg acceptance,
  inherited mains); the real `JavacSourceSymbolIndex` modeling implicit
  classes and top-level mains under 25; the 42-cell compact-detection
  probe (r3/r4, patterns verbatim from `SourceMetadataScannerState`).
- Plan review: 4 adversarial rounds (session-dispatched, Engram-grounded),
  findings folded at PLAN commits 2d78ea9 → e25f592 → 9f2d45b → f0b3caa →
  903cf82; r4 verdict PLAN-SHIP.
- TDD: RED_165_01 (24868f3, 9 failing cells) → GREEN_165_01 (b704023).

## Review rounds

- **Plan review (4 rounds, session-dispatched, Engram-grounded)**: r1
  (textual name gate BLOCKER; read() positive content gate), r2 (nested-
  first TYPE match; flag-off test isolation; body-terminator gate), r3
  (unenclosed-member detection; type-token discriminator — both probed),
  r4 (minors; verdict PLAN-SHIP). All folded at PLAN commits through
  903cf82.
- **Implementation review round 1 (REVIEW_165_01)**: contextual keywords
  (var/record/sealed/permits/yield) are VALID implicit class names
  (probe-verified under the pinned 25) — removed from the reject set,
  which had reopened the #164 crash for legal compact files; new
  scanner-level boundary cells j11f/j11g/j11h; flag-off test switched to
  @TempDir; the reserved underscore added to the reject set.
- **Implementation review round 2 (REVIEW_165_02)**: two remaining dirty
  pyc blobs restored to main bytes; this record updated (stale gate
  numbers); the plan-promised certainty pin added as J12 (a release-25
  default-lane scan keeps its Class.forName reflection fact DEFINITE
  while the launch-protocol main is POSSIBLE — the pinned channel is the
  index integrity fail-close: {@code release_clamped} sits in the index
  diagnostics on a pre-25 runtime but outside INTEGRITY_CODES; a
  regression that added it there would set the reflection-target ladder
  to disabled/UNRESOLVED and fail J12); the duplicated main limitation
  string hoisted.
- **Implementation review round 3**: gates independently re-verified
  (adapter-test total=1316, lint PASS on the 17 pin, lane 6/6,
  validator-test green); this record's receipt corrected to the final
  numbers; verdict SHIP with no further round needed.
- **CodeRabbit PR #177 round 1 (REVIEW_165_04)**: 2 MAJOR + 4 MINOR,
  all dispositioned — (1) source-identity/borrowing: adjudicated
  impossible (name+erasure is unique per owner in legal Java — javac
  rejects same-erasure duplicates and the index drops them, probe
  `line-probe-repo` — and cross-owner borrowing is closed by the
  unique-usable-owner gate); (2) same-arity overload false decline: FIXED
  for SEPARATE-LINE declarations by position-based member correlation
  (the textual declaration line within the indexed member's inclusive
  line span, probe-verified aligned including annotated declarations),
  replacing the arity-only lookup — j13 pins it non-vacuously (0 facts
  pre-fix, 1 post-fix). The SAME-LINE same-arity shape remains declined
  by design (Residuals manifestation 1, pinned by j17); (3)
  comment-corrupted parameter text: subsumed by position correlation on
  SEPARATE lines (j13b — the corrupted declaration correlates by
  position); on ONE line the corrupted declaration declines (j14b, the
  #62 uncountable-text discipline); (4) the jep512-quarkus limitation now keeps the
  launch-protocol text; (5) the read() detection loop uses a single
  advancing depth cursor (was quadratic); (6) the implicit-name
  identifier check is code-point based (supplementary-plane names valid,
  j13c). Counter 1316 -> 1319; CodeRabbit round 2 (REVIEW_165_05): source-file identity added to the seam (a flat-named nested type in a compact file can no longer validate its shape against a same-named top-level type in another file — the borrowing was REAL, reproduced by j15 pre-fix), same-line overloads disambiguated by arity after position correlation (j14), both cells verified non-vacuous. Counter 1319 -> 1321; CodeRabbit round 3 (REVIEW_165_06): the commented same-line overload decline pinned as contract (j14b — uncountable text declines, the #62 discipline). Counter 1321 -> 1322; CodeRabbit round 4 (REVIEW_165_07): error-type members stay available during position/arity correlation and are rejected only after selection — an unresolved-parameter same-line declaration now declines on its OWN error member instead of borrowing the no-arg sibling's shape (j16, probed pre-fix as a real mis-attribution). Counter 1322 -> 1323; CodeRabbit round 5 (REVIEW_165_08/09/10): the AGENTS weakness-disposition enumeration added (five manifestations), the overclaiming FIXED statements and the two same-class wording hazards qualified. Counter 1323 -> 1324; CodeRabbit final round (appendix B, PLAN-165-appendix-b): the same-line same-arity decline — the original FUNCTIONAL finding — FIXED by the offset discriminator (MemberPosition gains startOffset/endOffset from offsets JavacMemberDiagnostics already computed; the seam's ambiguity branch selects the unique member with the smallest start offset at or after the textual anchor — probe-verified: javac starts 41/67 vs textual anchors 37/65). j17 and j14b renamed and rewritten to pin resolution (RED-first: both failed against the prior head); j16/j14 outcomes unchanged; Residuals manifestations 1-2 updated to RESOLVED. Counter stays 1324 (cell rewrites, no new @Test); CodeRabbit round 6 (appendix C): the comment-@ line-shift mis-attribution FIXED by the offset-window correlation (j18) and the compact-file member-interface repository fabrication FIXED by name-resolved typeHeader (j19); finding 2 adjudicated not-reproducible with probe receipts; the review-summary finding 4 (classic-protocol lookalike String in compact files) FIXED by the isClassicMain lookalike gate (j20); round 7 refined the gate — the shadow check runs before the import acceptance (a canonical import does not rescue a shadowed member type, j21) and is scoped to the declaration site per JLS 6.3/6.4.1 (a sibling nested String is not visible, j21b); the @$A fixture verified end-to-end (one fact, no borrowing). Counter 1324 -> 1329; the parent's shadow-space loop (appendix D, PLAN-177-round7-shadow-scope): the classic arm's String shadow space closed exhaustively — interface-inherited members (j22), method type parameters (j23, javac-verified fabrication), cross-file superclass members via the TextLayer21 lexical machinery (j24), single-static-imports with the on-demand complement (j25), plus the CU-top-level and sibling-nested mutant pins (j26/j27); class type parameters excluded by compile rule (javac rejects the static-context reference). Counter 1329 -> 1361.

## Gates (receipts, final run at REVIEW_165_02, 2026-12-06)

- `make adapter-test` under Temurin 17.0.21.1: BUILD SUCCESS, total=1361
  (recorded baseline 1361) — the post-#175/#176 true main count 1319
  (1293 + 26 sootup scenario tests from the merged #167 follow-ups; main
  records the floor 1293) + 42 new default-lane @Test (40 J-cells + 2
  flag-off cells), no reduction.
- `make java-lint` (JDK_BOOTSTRAP at the pinned Temurin 17.0.21.1):
  `java lint gate: PASS (no findings outside the reviewed baseline)`.
  One new CognitiveComplexity finding on `mainMethods` was resolved by
  the behavior-identical `classicMain` extraction (REFACTOR_165_01).
- `make java25-e2e`: `check_surefire_lane: OK: tests=6 failures=0
  errors=0 skipped=0` under the digest-pinned Temurin 25.0.5.1+2.
- `make validator-test`: green (lane guard + triage validators).

## Residuals (documented, deliberately unfixed)

- **The correlation ambiguity's manifestation set** (the AGENTS
  weakness-disposition enumeration, CodeRabbit round 5, updated by
  appendix B). The launch seam declines when correlation leaves zero or
  multiple members; every manifestation, each pinned:
  1. Same-line SAME-ARITY different-erasure overloads
     ({@code void main(String[] a) { } void main(int[] b) { }} on one
     line): RESOLVED by the offset discriminator (appendix B) — each
     declaration correlates to the unique member with the smallest start
     offset at or after its textual anchor; the launchable
     {@code main(String[])} emits, the {@code main(int[])} overload
     declines on canonical shape (j17, renamed
     j17SameAritySameLineOverloadsResolveByOffset). Formerly declined
     under the line-only positions; the offset fields were added to
     MemberPosition from offsets JavacMemberDiagnostics already computed.
  2. Same-line overloads with a comment-corrupted textual arity (-1):
     RESOLVED by the offset discriminator — the corrupted declaration's
     identity is pinned by offset, not arity, and its INDEX shape is the
     truth; both launchable shapes emit (j14b, renamed
     j14bCommentedSameLineOverloadResolvesByOffset). The #62
     uncountable-text discipline is unchanged elsewhere
     (parameterArity's -1 contract is untouched).
  3. Same-line DIFFERENT-arity overloads: resolved by the arity fallback
     — both launchable shapes emit (j14, not a decline).
  4. UNKNOWN member positions (null or non-positive line, synthetic
     members only): positionContains declines; real declarations always
     carry positions (probe-verified).
  5. Same-erasure duplicates: illegal Java — javac rejects them and the
     index drops the duplicate, so they never reach correlation
     (probe-verified).
  6. RESOLVED by appendix C (the round-6 finding 1): the comment-{@code @}
     line shift is closed by the offset-window correlation (the textual
     line is no longer consulted).
  7. Same-package shadowing of {@code String} (a same-package type named
     String with no explicit import) is not checked by the classic arm's
     lookalike gate — the annotation lookalike discipline's residual
     class, recorded.
  The arity fallback in the ambiguity branch is DEFENSIVE-ONLY:
  position() collapses a negative start offset to null, so every
  candidate carries a real offset and the fallback is unreachable for
  real declarations.
  Callers audited: the seam is consumed solely by
  {@code FrameworkMainMethodScanning.launchProtocolMain} (single caller,
  verified); no other path reaches the weak correlation.

- Inherited mains launch but extraction is declaration-based (the classic
  arm's residual class).
- Interface-declared mains over-emit POSSIBLE (symmetric with the classic
  arm, which has no declaring-type-kind gate either).
- Index off/unavailable under release 25: launch-protocol shapes silently
  decline (the shared flag-off bisection contract).
- Launcher preference order (String[] over no-arg) and the instance-main
  non-private no-arg constructor requirement are not modeled (stated in
  the fact limitation text).
- `typeHeader` renders junk for a fabricated implicit type start; no
  crashing consumer (full-lane analyze covers it).
- Default-lane compact recognition is runtime-JVM-dependent through the
  pre-existing `release_clamped` design: a 25+ runtime javac recognizes
  the implicit class, an older one declines. Both sides are pinned by
  J10; the pinned-25 lane asserts recognition.
- A member type of an implicit class (e.g. `Helper` in a compact file)
  keeps the flat textual name (`Helper`, not `Compact$Helper`) for any
  classic-arm facts declared inside it; the implicit class itself owns
  the launch-protocol root (L4 pins this).
