# PLAN-434 — The #367 split (umbrella)

Owner ruling 2026-12-25: #367 closed unmerged. Successors rebuild FRESH
OFF MAIN (the #300-#3 precedent — not sliced from the reference branch).
The reference branch (t6-qualified-name-resolution) and its audits are
the content map; commits are cherry-picked as content, not rebased.

## The binding rule

Every successor PR follows AGENTS.md's line-level economy section:
demand-traced lines, one-line receipts in code, ADHD comment style,
de-bloat as its own REFACTOR commit. A PR whose review delta exceeds
1/3 process-artifact lines stops and routes new findings to issues.

## The cut

```
PR    Scope (production)                    Tests (audited clean)      Depends on
─────────────────────────────────────────────────────────────────────────────────
S1    Qualified-name resolution ladder:     WildcardQualifiedName-     —
      WildcardBindingUniverse's resolution  ResolutionTest (77 cells,
      machinery (uniqueRenderDeclaration,   zero filler)
      firstNameVerdict, tailWalk, the
      facts-first/textual-fallback frame,
      the parsedFactsAt index plumbing)
S2    Sealed/permits kind gates: the        WildcardOnDemandSupplier-  S1
      modifier-gate family + the            RungTest Q17 matrix
      binary/supplier consults              (~30 cells) +
      (WildcardBindingSuppliers)            WildcardSameCompilation-
                                           UnitExtendsTest
S3    Unicode-escape consult: the           WildcardBindingSkeleton-   S1
      consult + sentinel + JavaSourceText   Test boundary-condition
      transforms (de-bloated: the dead      cells + PermitsAstIndexTest
      masker family is already deleted)
S4    Route/annotation surface:             GeneratedRoute* surface     S2, S3
      FrameworkRoute*, AnnotationSurface-   matrices, the route
      Wildcard, SourceMetadataScanner       assertion cells
      text layers
S5    Capture-harness touches:              the six capture lanes'      —
      tools/capture (S6, ~200 lines)        cells (untouched by #367's
                                           slop — carry as-is)
```

Sizes: each successor lands ≤ ~2k lines total diff (the AGENTS spiral
threshold's safe side). Content above the threshold defers to follow-up
PRs — no successor inherits the whole.

## What each successor seeds from

- The reference branch's audited files (post-de-bloat working tree,
  including the in-flight comment economy).
- The round-26/27 fixes: the sealed kind matrix (5048972771/2788
  family, 5052243161), the plan marker (5052243153), the fixture
  hygiene (5051057319), the assertion tightenings.
- The test cells verbatim (audited: zero removable).

## Thread disposition

Verified-fixed threads carry with their code into the owning successor.
Deferral-receipted threads live at: #383 (escaped permits/annotation
seam), #399 (wildcard-present flag), #400 (duplicate-supertype sibling
shapes), #401 (structural-signature blindness — incl. the type-use and
literal-boundary cases), #402 (marker plumbing + probe specs),
#404-#407 (permits-on-ordinary, prefix accessibility, E2 inheritance,
binary-FOUND abstention), #408 (archive memoization), #413-#416 (the
four round-27 resolution-logic findings).

## Process per successor

1. Subagent expands this umbrella's section into a full PLAN
   (verbatim requirements, sibling sweeps, probes, RED cells).
2. Lead validates the plan against this cut + the audits.
3. TDD build fresh off main; the ocr-gate-loop ensemble is the
   pre-push gate; one CodeRabbit loop per PR.
4. Findings beyond scope route to new issues, never in-tree receipts.
