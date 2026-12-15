# RESOLUTION-268 — The Quarkus condition/profile lane migrates to registry rows

Issue #268 (charter: a #259/#262-pattern row migration of an existing
seam). Branch `issue-268-quarkus-condition-profile-rows`. This record
closes the implementation and enumerates every residual by direction,
per the AGENTS weakness-disposition discipline.

## What landed

- **Sixteen registry rows** (`AnnotationSurfaceRegistry`, 17 → 33 rows):
  `PROFILE_CLASS`/`PROFILE_METHOD` + the seven condition names ×
  `CONDITION_CLASS`/`CONDITION_METHOD`, Spring-only FQNs (no jakarta or
  javax spelling exists for any of the eight names), ceiling DEFINITE
  (the injection-kind precedent: the identity rides `bean_candidate`
  evidence of `dependency_injection` facts that legitimately reach
  DEFINITE; the per-kind ceiling machine-check extended with them).
- **The Quarkus arm consults rows** (`FrameworkConditionProfileValues`):
  canonical presence (the RAW VALUES channel — deliberately NOT the
  masked `surfaceDeclared` adapter; a VALUE-nested canonical occurrence
  counts, the leak pin's before-half requires it, the route VALUE rows
  carry the same deviation), canonical parity sets, canonical mirror
  identity, and the trust-and-mark re-guess. The Spring arm keeps its
  merged-set delegation BYTE-IDENTICAL (the JFCV:96 receipt; the
  boolean `conditionName` delegates to the shared per-name
  (name, textual, canonicalSet) core and the shared CR-1 controller).
- **Trust-and-mark** (`AnnotationSurfaceWildcard`): the wildcard probe,
  the trusted argument/source collectors (deduped into one shared
  collector), and the per-kind visibility-only markers
  `profile_values_wildcard_ambiguous` /
  `condition_values_wildcard_ambiguous` under their own
  `javacProfileWildcard`/`javacConditionWildcard` attribute families.
  They NEVER enter `profileAbstention`/`conditionAbstention`, so the
  #202 caps (BoundedFrameworkModel certainty:469-473) fire exactly as
  before — the migration changed IDENTITY, not the abstention ladder.
  The #202-cap survival pin (made JVM-hermetic at REVIEW_268_02) and
  the whole Spring-side #202/#209/#216 suite back this empirically.
- **The flip**: ledger entry 11 REMOVED (the surface became rows);
  both independent inventories moved (33 exact row identities; the
  required-surface list drops the entry); the ceiling ternary, the
  row count, every "seventeen" prose site, and
  `docs/entry-surface-coverage.md` moved with it.
- **Generated trust**: 194 cells at the #268-CR close (175 condition +
  19 profile) across `GeneratedProfileSurfaceMatrixTest` (2 rows + the
  cap pin + the no-arg-wildcard pin) and
  `GeneratedConditionSurfaceMatrixTest` (14 rows): the JLS matrix per
  row — lookalike decline, canonical/qualified admit, namesake-shadow
  decline (method rows), header-scope + sibling pins (class rows),
  mixed-occurrence values, the VALUE-nested leak pin, wildcard
  trust-and-mark with the explicit-import and namesake controls, the
  mixed-set sibling-answer stub cells (10a/10b, re-baselined at
  #268-CR), the wildcard-plus-qualified parity pin (axis 11), the
  no-arg wildcard stub pin (axis 12), the mixed resolved+unresolved
  wildcard completeness pin (axis 13), and the trusted-arm ×
  declined-sibling fail-close pin (axis 14).

## The intended behavior changes (all visibility-marked, none fabricated)

1. **Lookalike exclusion** (the charter's FABRICATION closure): a
   `demo.Profile`/`demo.ConditionalOnProperty` on a Quarkus bean no
   longer mints `profiles`/`conditions` evidence — canonical identity
   declines it in presence, parity, mirror, and re-guess alike.
2. **The decline→skip reachability change** (axis 10b, plan-review
   round 3): a lookalike-only name now SKIPS where the raw arm
   DECLINED, so a mirror-answered canonical sibling set no longer
   fails closed — the false abstention the charter intended to remove;
   pinned so a revert of the canonical presence fails loudly.
3. **The parity-set identity change** (axis 11, impl-review round 2):
   the textual parity sets are the canonical occurrence sets — the
   pre-migration simple-name parity read is gone. Its
   wildcard-simple + qualified-canonical manifestation (raw parity 2 =
   a fail-closed count conflict pre-migration; canonical parity 1 +
   both trusted values + the marker post-migration) is pinned per row,
   the #262/#263 route-fold precedent applied to this lane.
4. **The all-skip reachability exception** (impl-review round 2,
   finding 2): the condition controller ANSWERS empty when every name
   skips (unlike the @Profile arm's DECLINED), so the Quarkus re-guess
   gates on an empty-or-absent answer — the wildcard-bound occurrence's
   reachability preserved. Output-equal on the clean path (canonical
   presence empty ⇒ re-guess empty ⇒ no marker).

## Residuals (decline-direction unless noted; boundary sentences per AGENTS)

- **The cross-file same-package/inherited shadow** (#264, the fragment
  boundary): a wildcard-bound value is TRUSTED when the probe's in-file
  checks pass and carries the visibility marker — the cross-file shadow
  can still flip the binding. Ledger entry 9's family; the marker is
  the loud boundary.
- **The VALUE-nested extraction leak** (ADMIT-direction): the arms need
  RAW arguments and `AnnotationOccurrence` carries no positions — a
  `@Wrap(@Name("leak"))` under a canonical import still extracts
  (axis 8 pins it per row, green before and after). Ledger entry 10's
  family; the raw-slicing redesign is the follow-up shape.
- **Mixed-set sibling-answer marker silence** (axis 10a, FALSE_SILENCE
  of the MARKER only): when a condition name's MIRROR answers, that
  row carries no marker (the FRS:319-322 rule). The #268-CR trusted
  arm closes the EVIDENCE-loss half (an unresolved wildcard name
  beside answered siblings keeps its evidence via the probe-gated
  trusted arm, axis 13); the mirror-answered row itself stays
  marker-free by design. Pinned by axis 10a/13.
- **The producer's wildcard marker identity** (#268-CR F2, superseding
  the impl-review round-2 residual): the marker's member identity now
  derives from the OWNER-NORMALIZED owner (`ownerTypeFor`) — the
  producer method's true owner — while the #202 abstention identity
  keeps its historical `file.typeName()` spelling (byte-identity).
  The firstPresent class/method merge itself stands (the route-slot
  precedent).
- **The Spring arm's owner-null guard skip** (the recorded wrapper
  residual, TextLayer13:246): the Spring arm passes owner null to the
  guard; the Quarkus arm passes the owner (strictly stricter). The
  asymmetry is the route-seam precedent and is recorded here as the
  lane's form of it.
- **The trusted-arm × declined-sibling composition** (#268-CR
  impl-review round 1, finding 1 — SUPERSEDED by the pass-2 N2 fix):
  the trusted arm now tags its sources ORDINARY evidence (no mirror
  answered them), so the composition flows the normal DECLINED path —
  the re-guess recovers the evidence and the marker fires, no
  abstention. The axis-14 cell pins the RECOVERY expectation (the
  fail-close pin was the pre-N2 behavior; the historical entry read
  "(answeredConflict state) ... fails the whole block closed" —
  correct for its time, wrong post-N2).
- **The escape-conflict JVM-major sensitivity** (REVIEW_268_02): the
  UNPROVABLE-conflict manifestation for unresolved imports is
  JVM-major-sensitive (newer JDKs render the mirror with the written
  FQN → adopted value-less → conflict → the #202 cap; the pinned 17
  does not adopt → the decline path governs). Both directions
  fail-closed; the cap-survival pin asserts the JDK-agnostic
  invariants (the escape value never mints; an abstention-bearing fact
  is never DEFINITE). The #64 JVM-divergence lesson, values edition.
- **Untouched sibling sites** (the family-audit dispositions, the
  #262 §3 list): `cdiBean`/`beanKind` (documented over-approximation),
  Alternative/Primary (`hasAnnotation` under Quarkus, the §3
  chartered residue), the qualifier-enrichment residual (ledger entry
  12, NOT_COVERED), and `sourceAnnotations` (no condition/profile
  names in its lists).
- **The pre-existing PMD baseline staleness**: the 2 resolved baseline
  findings PRE-DATE this change (verified on a clean origin/main
  worktree: allowed 23, resolved 2 — the same numbers). Not this lane's
  debt; left for the owner's baseline sweep. (The GREEN commit message
  mis-attributed them to the JFCV refactor; corrected at
  REVIEW_268_01.)

## Gates and receipts

- `make adapter-test`: zero failures across the three surefire
  executions. The measured totals MOVE with every sibling lane that
  lands: 2207 at REVIEW_268_03 (default 1885 + large-archive 1 +
  sootup 321; the impl-review round 3 measured count — the earlier
  messages' bare '1885' is the default execution alone), 2283 at
  CR_268_02, and 2077 default-execution cells at the post-#266 main
  merge (416f7cde). This record is the canonical receipt; a bare
  default-execution number is never the three-execution total (the
  CR_268_01/02 commit messages repeat the scope error this record
  already corrected once — they stand as history).
- `make java-lint`: zero findings (the two PMD-forced extractions —
  `AnnotationSurfaceWildcard`, `FrameworkConditionProfileValues` with
  the `ValuesSite` record — kept every touched class under the GodClass
  threshold and killed the CPD duplication; placement documented in the
  GREEN commit per AGENTS).
- `make adapter-coverage` (helios08, pinned Temurin 17.0.21.1): the
  JaCoCo `check@coverage-floor` bundle gate — all coverage checks met
  (the receipt lives in the CI run of the merge-blocking
  `adapter-coverage` job; the escape-pin fold REVIEW_268_02 is what
  made the pinned-17 lane green — the first helios08 run failed exactly
  that pin, the JVM-sensitivity receipt above).
- Plan review: five fold rounds (3 blockers r1; 9 minors r2; 4 minors
  r3; 1 blocker r4; 1 blocker r5 — the axis-10 stub attribute,
  empirically probed — committed as PLAN_268_02..06, the plan's §6
  records 0.92); the round-6 convergence check reported zero new
  addressable findings at 0.93 — a no-op fold, hence no PLAN_268_07.
  Implementation review: round 1 (1 blocker — the Conditional-row
  substring assertion; 5 minors), round 2 (0 blockers; 3 minors → the
  axis-11 pin and this record's sentences), round 3 (0 blockers, 2
  minor prose corrections folded here — the test-execution count and
  this plan-review sentence; convergence at 0.90).
