# PLAN-458-CR1 — CodeRabbit round 1: the per-root occurrence tie

Finding 5088653093 (Minor · Functional Correctness · Quick win) on PR
#458. Both fields restated verbatim as the working spec (the skill's
(a)); the full text is in the CR thread — the Issue field names the
cross-root mismatch, the Prompt field names the per-root fix, the
PROVEN-control fixture, and the media-predicate sweep.

## (a) The spec of record

- **Issue**: "The new unresolved-root term declines when any root in
  the canonical set is unresolved. It then accepts an occurrence in
  any root of that set. For Quarkus `Path`, the set holds
  `jakarta.ws.rs.Path` and `javax.ws.rs.Path`. An unresolved `javax`
  root can therefore suppress a route whose only qualified occurrence
  is `@jakarta.ws.rs.Path`. ... Before this change, this gate checked
  only the escape, so the same input emitted the route."
- **Prompt**: "Update the unresolved-root decline in
  FrameworkRoutePathDeclines so each root declines only when that same
  root is unresolved and occurs in the annotation; preserve routes
  when a different canonical root is unresolved. Apply the same
  per-root matching to the media predicates in
  FrameworkRouteMediaDeclines that call canonicalSetRootUnresolved,
  while continuing to suppress routes when the occurring root itself
  is unresolved. For example, add `import static lib.Missing.javax;`
  to the PROVEN control ... The `jakarta` root stays proven shadowed.
  The `/api` route is still expected, but the new decline can drop
  it."

Fields agree (the Prompt operationalizes the Issue). No conflict to
surface.

## (b) Sibling sweep — every consumer of the any-root fold

| Site | Disposition |
|---|---|
| `FrameworkRoutePathDeclines.methodPathEscapeDeclined` (:147-155) | FIX — the flagged site |
| `FrameworkRouteMediaDeclines.classMediaEscapeDeclined` (Quarkus + Spring branches) | FIX — the reviewer names :76/:97 |
| `FrameworkRouteMediaDeclines.methodMediaEscapeDeclined` | FIX — same pattern (:146 region) |
| `FrameworkRouteMediaDeclines.escapeDeclinedMediaEvidence` (marker) | FIX — same pattern (:201 region) |
| `FrameworkConditionProfileValues` (the declined-rows trigger) | FIX for construction-exactness — the fold must tie per declined ROW's own set (today every row is single-root `org`, so the mismatch is unreachable — but the union fold has the same latent shape; the per-row tie makes it correct by construction) |
| `MintArbitration.rowsCanonicalRootUnresolved` | DELETE — subsumed by the per-row tie (net-negative) |
| `ArcVetoScanning.vetoDeclinedByUnresolvedRoot` | NA by fact — the veto side's cross-root over-re-arm is the receipted FAIL-ARMED residual (decline direction: a kept veto abstains, never fabricates; QCR's own javadoc carries the receipt). Pre-existing, unchanged by this PR. |
| `QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict` | NA by fact — the verdict is computed PER OCCURRENCE spelling (the root of the occurrence itself); root-matched by construction. |
| `RepositoryLayer` @Query reach (:211) | NA by fact — a SINGLE-NAME consult (the member name "Query" IS the root); root-matched by construction. |

Upstream input audit (the k424 lesson): the fold's inputs are the
canonical sets (registry constants — probe-verified:
`[javax.ws.rs.Path, jakarta.ws.rs.Path]` for the Path row) and the
occurrence probe's block view (masked for path/marker, raw for
media/method — the mask-divergence residual is pre-existing and
unchanged).

## The fix

One new MintArbitration helper (beside `canonicalSetRootUnresolved`,
reusing its root-dedup + memo machinery):

```java
/** True when SOME canonical FQN's root is unresolved AND the block
 *  carries a qualified occurrence of that same root's FQN(s) — the
 *  per-root tie: a javax blindness never declines a jakarta-only
 *  block. */
static boolean occurrenceRootUnresolved(
    SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    String block, String name, Set<String> canonicalNames) {
  // group FQNs by root; per group: unresolved(root) && carries(group)
}
```

Each gate restructures from
`(escape || fold(canonical)) && carries(block, name, canonical)`
to
`escape ? carries(block, name, canonical) : occurrenceRootUnresolved(...)`.
The escape arm is UNCHANGED (the blanket over-decline is by design);
only the unresolved arm gets the tie. FCPV: the trigger's fold
becomes per-declined-row `occurrenceRootUnresolved(scanner, file,
site.block(), row.simpleName(), canonicalSet(row))`; the union fold
helper deleted.

## (c) Probes

1. **The reviewer's RED fixture** (the discriminating cell): the
   method-path PROVEN control + `import static lib.Missing.javax;` →
   `/api` mints (RED at HEAD: the route drops). Named
   `unresolvedForeignRootNeverSuppressesTheProvenRoute` (WBS).
2. **The media twin**: the method-media proven control + the same
   javax import → the route keeps its media.
3. **Regression**: the existing unresolved cells (jakarta-rooted)
   still suppress post-fix (root-matched both directions); the full
   suite green.
4. **Boundary**: single-FQN sets (Spring RequestMapping) — the
   per-root group degenerates to the current shape (behavior
   unchanged); the empty-set shape (unreachable per the existing
   receipt).

## (d) Stale prose

The gate javadocs at FRP (:135-146), the three FRM sites, the FCPV
trigger comment, and the MintArbitration helper javadocs describe the
any-root fold — all reworded to the per-root tie. The plan-amended
residual rows in PLAN-426 that describe the fold shape get a one-line
in-place amendment.

## (e) Coverage map

| Requirement | Code location | Probe/evidence | Result |
|---|---|---|---|
| Per-root decline (path gate) | FRP.methodPathEscapeDeclined | the RED cell (probe 1) | (fill at push) |
| Per-root decline (media class/method/marker) | FRM three sites | the media twin (probe 2) + suite | (fill) |
| Per-row tie (condition/profile) | FCPV trigger | suite (the existing cells) | (fill) |
| Escape arm unchanged | all gates | suite (the escape cells) | (fill) |
| Veto side NA | ArcVeto (unchanged) | fact: the fail-armed receipt | (fact-cited) |
| QCR/reach NA | unchanged | fact: per-occurrence / single-name | (fact-cited) |
