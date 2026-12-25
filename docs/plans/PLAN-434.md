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

## The cut (with the follow-up issues baked in — they LAND here)

Every follow-up issue filed from #367 lands in the successor that owns
its code, implemented as part of that PR (not deferred again):

```
PR    Scope (production)                    Follow-up issues that LAND   Depends on
─────────────────────────────────────────────────────────────────────────────────────────
S1    Qualified-name resolution ladder:     #403 import-matchers          —
      Universe's resolution machinery       migration (ImportTree)
      (uniqueRenderDeclaration,             #405 prefix accessibility
      firstNameVerdict, tailWalk,           #406 E2 inherited-member
      facts-first/textual-fallback,         package-access check
      parsedFactsAt plumbing)               #413 head's own-superclass
                                           check (tailWalk owner check)
                                           Tests: QNR matrix (77 cells,
                                           zero filler)
S2    Sealed/permits kind gates +           #383 PermitsAstIndex          S1
      supplier/binary consults              javac-parse seam migration
      (WildcardBindingSuppliers,            #399 wildcard-present flag
      modifier-gate family)                 #400 duplicate-supertype
                                           sibling shapes
                                           #404 permits-on-ordinary
                                           interface arm
                                           #407 binary-FOUND abstention
                                           preservation
                                           #408 archive-entry memoization
                                           #414 canonical kind check
                                           #415 one-segment binary probe
                                           Tests: rung Q17 matrix,
                                           same-CU extends
S3    Unicode-escape consult:               #401 structural-signature      S1
      consult + sentinel + JavaSource-      blindness (type-use heads,
      Text transforms (dead masker          literal-boundary,
      family already deleted)               chained-escape false decline)
                                           Tests: skeleton boundary
                                           cells + PermitsAstIndexTest
S4    Route/annotation surface:             #402 marker plumbing +        S2, S3
      FrameworkRoute*, AnnotationSurface-   probe specs (incl. the
      Wildcard, text layers                 accessibility pair, the
                                           qualified in-literal escape)
                                           #416 placeholder media values
                                           Tests: route surface matrices
S5    Capture-harness touches:              (none — untouched by the      —
      tools/capture (S6, ~200 lines)        #367 findings)
                                           Tests: six capture lanes
```

Sequencing rationale: S1 first (the substrate); S2 and S3 parallelize
after it; S4 needs both. Each issue's own charter text (the probe
specs, fixture demands, and fix shapes already receipted in the issue
bodies) is the successor plan's input — the expanding subagent reads
the issue, not just the umbrella line.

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
