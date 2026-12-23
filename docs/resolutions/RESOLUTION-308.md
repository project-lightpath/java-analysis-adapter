# RESOLUTION-308 — Capture harness rebuild: six slices, envelope/loader round-trip, close-out

Parent issue: project-lightpath/java-analysis-adapter#308 (the #269
successor split's irreducible core, item 4/4 — the original split PR
was #315). Resolution record for the S1–S6 rebuild executed as
sub-issues #371–#376.

## What was resolved

The Spring binding-metadata capture harness was rebuilt from the closed
PR #315 tree (`split-258-capture-harness` branch) as six stacked slices,
each landing on main with its own plan, TDD receipts, adversarial
review loop, OCR gate, and ONE CodeRabbit round:

| Slice | Issue | Merge (main) | PR |
|---|---|---|---|
| S1 — container surface + lane machinery | #371 | 641c5dd3 | #377 |
| S2 — headless boot + candidate pass | #372 | a74a7c42 | #378 |
| S3 — binding pass, Rules A–D + constructor selection | #373 | 980a4a4c | #379 |
| S4-PR1 — Rule E generic-qualifier matcher core | #374 | 440129e0 | #380 |
| S4-PR2 — Rule E producer generic identity + arrays | #374 | 36fb10b0 | #382 |
| S5 — factory-product observability + partial-observation guard | #375 | d8668ee2 | #384 |
| S6 — assembly, envelope/loader round-trip, close-out | #376 | (this PR) | (this PR) |

Receipt corpus: PR #315's review threads — semantics and thread
citations only; no code was copied wholesale. The S2 plan receipts the
explicit deviations from the corpus (the real NullBean FQN; the
cache-read product evidence replacing `getBean`; the merged-definition
reads), and each slice plan enumerates its own.

## The contract that survived the rebuild

- The envelope schema is FROZEN by S2's writer: the bare
  `{schemaVersion: "0.1.0", candidates, resolvedBindings}` output file,
  loader-primary key spellings only, atomic write, no file on failure.
  S6's `h12EnvelopeRoundTripsThroughTheContextLoader` proves the landed
  envelope satisfies the adapter-side `AnalysisContextLoader` WITHOUT
  adapter changes — embedded verbatim into a full 0.2.0 context
  document and materialized as `FrameworkBindingMetadata`, with the
  binding-id digest round-tripping byte-for-byte.
- The harness lives in `tools/capture/` (six files: `CaptureMain`,
  `ContainerSurface`, `CandidateScanner`, `BindingScanner`,
  `GenericQualifierMatcher`, `FactoryProductRules`), Java 8, default
  package, reflection-only, compiled by the lanes under
  `--release 8` with an empty classpath — never compiled by Maven, so
  the JaCoCo bundle denominator is unaffected (BUNDLE-wide line floor
  stays >=0.85; never stated per-module).
- The lane machinery (`CaptureLaneSupport` + the behavioral stub tree)
  boots the mini container headlessly and observes
  `TYPE_LOOKUP_INITIALIZED`, `GET_BEAN_CALLS`, boot counts, and close
  flags; the whole-envelope guarantee (`h41`) asserts both passes never
  initialize, never `getBean`, and never run a lazy bean's static
  initializer over a FULL capture.
- Six test lanes carry the behavior: S1 smoke (1 cell),
  BootAndCandidate (49), BindingRules (44), GenericMatcher (85),
  FactoryProduct (32), Assembly (5) — all inside `make adapter-test`
  (zero failures) with `make java-lint` (zero findings) as the paired
  gate.

## Consolidated residual ledger (every owner-tracked residual)

| # | Residual | Slice / receipt | Tracker |
|---|---|---|---|
| 1 | Most-specific repository-interface selection when the repository gate is absent and the type carries multiple app-package interfaces (multi-interface abstention is the owner-ratified D2/F5 semantics) | S2, CodeRabbit thread 5009793615 (PR #378) | #388 |
| 2 | Assignable-raw owner-identity conservative abstention (owners not carried through `genericArgumentsOf`; the heavy-lift alternative seeds owner arguments into the BFS — also covers the supertype-owner false-abstention) | S4, thread 5019427502 (PR #382), cell h40j; synthesis-pass finding 5 | #389 |
| 3 | Spring's definition-level type-match cache ordering is unobservable for producer-bound parameterized members (the producer abstention guard is the conservative stand-in) | S4, thread 5011872505 (PR #380), cell h51b | #390 (delegation program owned by #297) |
| 4 | preInstantiateSingletons late-registration false-active trust assumption (an eager flag on a factory registered AFTER the definition snapshot) | S5, PLAN-375; tracker links in code | #287 / #297 |
| 5 | The partial-observation guard's abstain-all scope for null predicted types (the enumerated-overload alternative) | S5, thread 5021624651 (PR #384), cell h94j | #385 |
| 6 | A hostile `EnvironmentPostProcessor` with `addFirst` can outrank the headless run argument | S2, `CaptureMain` javadoc; #315 threads 4962696365/4962696371 | #386 |
| 7 | Deliberate multi-hop token-substitution bounds (single-pass is the contract; a chained-substitution feature would be a new contract) | S2/S6, #315 rounds 13 and 20; cells h55c + h12c | #387 |
| 8 | `declaringType` omitted when the CGLIB walk reaches Object (no source ancestor; never serialize a generated name) | S2, #315 h33c thread; cell h33c | #391 |
| 9 | OCR corpus waivers (gitignored `.opencodereview/waivers.json`, quoted here so the record survives the file): two re-derivations of corpus-settled BFS semantics in `GenericQualifierMatcher` — (a) diamond-path dedup, (b) raw-vs-parameterized path order — waived with corpus receipts (PR #315 lines 1574–1636, area-1 conformance), owner-tracked under #374 | S4, OCR gate round 2 | #374 |
| 10 | Branch/worktree cleanup (OWNER's call, listed not executed): branch `split-258-capture-harness` and any remaining `../jaa-*` S2–S5 worktrees are deletable once the owner confirms the receipt harvest from PR #315's tree is complete | close checklist | — |

## Close checklist for #308

- [x] All six slices merged to main (S1–S5 merged; S6 is this PR — the
      owner merges, per the standing discipline).
- [x] The envelope/loader round-trip proven without adapter changes
      (h12) and the whole-envelope non-initialization guarantee pinned
      (h41).
- [x] Every receipted residual owner-tracked (#385–#391, #287, #297,
      #374) — this ledger is posted as a comment on #308 and linked
      from the PR.
- [x] Gates: `make adapter-test` zero failures (all six lanes),
      `make java-lint` zero findings, BUNDLE-wide JaCoCo line floor
      >=0.85.
- [ ] Owner deletes branch `split-258-capture-harness` and the retained
      worktrees after confirming the receipt harvest (item 10 above).
- [ ] Owner closes sub-issues still open on their own slices' merges
      (#371, #374 — their PRs #377/#380/#382 are merged; noted here so
      the checklist is complete).

## Receipts

- The per-slice receipts (RED/GREEN/REFACTOR/EVIDENCE commits,
  adversarial review loops, OCR gate rounds, CodeRabbit thread
  dispositions) live in `docs/plans/PLAN-371.md` … `PLAN-376.md`, each
  with its loop ledger.
- PR #315's threads are the semantic receipt corpus for every carried
  contract; the deviations are enumerated per slice plan (S2's
  NullBean-FQN correction, the cache-read product evidence, the
  merged-definition reads, S5's abstract-exclusion and product-class
  producer keying, the h89 singleton-cache-sentinel correction from
  PR #377's body-correction comment).
- S6 discrimination probes (EVIDENCE_376): the sequential-replace
  substitution probe and the `jsonString` escaping mutation probe —
  receipts in the EVIDENCE commit message and PLAN-376.
