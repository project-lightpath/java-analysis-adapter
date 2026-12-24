# PLAN-370-CR12 — CodeRabbit follow-up 5018916905 (thread 5010699464): enclosing-owner interface consult

The bot's latest pass on thread 5010699464 (reply 5018916905) re-derives
the one residual of the round-10 finding: the owner-side conjunct (c)
consult checks `owner` but not its enclosing owners' implemented
interfaces. Per the standing loop: the finding restated verbatim as the
spec of record, sibling sweep, probes, coverage map.

## Spec of record (verbatim, bot reply 5018916905)

> One part of the original finding remains: the consult at
> `MintArbitration.java` Line 344 checks `owner`, but not its enclosing
> owners' implemented interfaces. For example:
>
> ```java
> class Host implements foreign.Markers {
>   class Inner {
>     @Inject Widget widget;
>   }
> }
> ```
>
> Here, `foreign.Markers.Inject` is in scope in `Inner`, but the
> interface consult checks `Inner` rather than `Host`. The superclass
> check does not cover `Host`'s `implements` clause.
>
> Please add a regression for this enclosing-owner case and preserve
> unshadowed admission. I'm not marking the finding as addressed yet. I
> did not run the tests.

## Verification

VALID, by JLS trace. Member types inherited by a class from its direct
superinterfaces (JLS 8.1.5, members of an interface are implicitly
public static, JLS §9) are in scope throughout the class body INCLUDING
nested class bodies (JLS 6.3/6.5 — the inherited members of an
enclosing class are visible to inner classes by the same scoping that
the extends arm already trusts at each enclosing level). Current code:

- `wildcardSimpleNameAdmitted` conjunct (c) (MintArbitration.java:342-347):
  the extends arm `InheritedMemberNames.inheritedMemberTypeNames(...,
  owner, true)` ALREADY chain-walks every positionally-enclosing
  `$`-level's single-level superclass (InheritedMemberNames.java:80-91),
  but the implements arm `directSuperinterfaceMemberTypeBinds(scanner,
  file, file, owner, simpleName, false)` consults ONLY the owner's own
  implements clause. The bot's shape (field on `Host$Inner`, implements
  on `Host`) admits a wildcard binding that Java cannot make (the
  inherited `foreign.Markers.Inject` wins the binding, JLS 6.4.1
  precedence) — a false-DEFINITE class defect.

## Fix

Arbiter-local, minimal blast radius: a new package-private helper in
`MintArbitrationInterfaces`,

```java
static boolean ownerChainSuperinterfaceMemberTypeBinds(
    SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    String owner, String simpleName)
```

that consults `directSuperinterfaceMemberTypeBinds(scanner, file, file,
level, simpleName, false)` for the ZEROTH level (the owner itself —
today's exact call, verdict-identical for every top-level owner) and
then for each `$`-prefix of `owner` that PPOSITIONALLY ENCLOSES it —
the SAME guard and walk shape `InheritedMemberNames
.inheritedMemberTypeNames` uses (InheritedMemberNames.java:80-91):
`positionallyEncloses` (private → package-private, a behavior-identical
widening with the `levelInheritedMemberNames` extraction precedent).
Any level's true veto short-circuits; unknown interfaces under the
owner-side consult keep the round-8 policy (`failClosedOnUnknown=false`
— a classpath-implements ENCLOSING owner keeps its admits; only
RESOLVED in-scan interfaces contribute).

Call-site change: `MintArbitration.java:344-345` swaps
`directSuperinterfaceMemberTypeBinds(scanner, file, file, owner,
simpleName, false)` for the new helper. No other call sites change.

## Sibling sweep (whole-codebase, same pattern)

1. `MintArbitration.java:342-343` — the extends arm of the SAME
   conjunct: chain-walked already (InheritedMemberNames walk). Covered,
   no change.
2. `MintArbitrationHolders.holderMemberTypeCanBind:134` — the other
   `directSuperinterfaceMemberTypeBinds` caller (holder-side,
   single-static-import binding). NOT a sibling: JLS 7.5.4 imports
   members OF THE NAMED TYPE; members inherited by the holder's
   ENCLOSING class are not members of the holder and are not
   importable through it. Single-level is correct there. Receipt, no
   change.
3. `AnnotationSurfaceWildcard.canonicalAmbiguity` (~line 357) — the
   value-lane probe has NO implements arm at all; that is the reviewed
   arbiter-local-conjunct scope decision (PLAN-370-CR1 R2, blast
   radius / drift rule), receipted. No change.
4. `MintArbitrationInterfaces.enclosingMemberTypeName` — the round-10
   enclosing-scope resolution for the clause SPELLING: already
   chain-walks. Covered.
5. `InjectionMemberScanning` mint sites — pass `owner` through
   opaquely; the fix rides the shared `wildcardSimpleNameAdmitted`.
6. `wildcardResourceAdmitted` — delegates to the same core; covered by
   construction.
7. `AnnotationSurfaceWildcard.java:113` (`ladderTrustedArguments` —
   the ladder trust loop drops shadowed occurrences consulting ONLY
   the superclass arm) — same gap class, receipted under the CR1 R2
   value-lane scope ruling (PLAN-370-CR1.md:83-92: the ARBITER adds
   conjuncts the value-lane probe lacks; changing the shared probe
   ripples into S1's reviewed surface). No change.
8. `SourceMetadataScannerTextLayer12.java:127`
   (`inheritedMemberShadows`, the #301 D5 / #246-B shadow machinery
   behind `memberTypeShadowsImportFor`) — same gap class, same CR1 R2
   receipt (value-lane scope). No change.
   Out-of-pattern by inspection of their charters:
   `SpiClauseResolution` / `implementsNamedInterface` /
   `WildcardBindingSuppliers` enumerate SUPPLIERS (SPI interfaces,
   wildcard imports), they do not resolve owner-scope NAME SHADOWS —
   the implements consult there is enumeration, not shadow
   resolution.

## Probes / empirical requirements

- P1 (the bot's exact shape, cross-package): enclosing class
  implements an in-scan foreign interface declaring the member
  `@interface Inject`; the wildcard-bound field sits on the NESTED
  declaring class (bean annotation + wildcard import on the nested
  class's own file, the k402 discipline) → DECLINE.
- P2 (unshadowed admission control, the bot's explicit ask): the same
  nesting with the enclosing class implementing an INERT interface →
  ADMIT (count 1).
- P3 (walk-guard boundary): top-level-owner cells k392-k401b/k403/k404
  pin zeroth-level identity (no `$` in owner → zeroth level only);
  k402 pins a NESTED owner whose enclosing level is implements-free —
  verdict unchanged by the walk (regression guard, not vacuous).
- P4 (`$`-named non-nested decoy): a top-level type literally named
  `A$B` is not nested in `A` — the `positionallyEncloses` guard rejects
  it; the K147 discipline already pinned for the shared guard in the
  inherited-names walk. Each walk iteration calls
  `positionallyEncloses(scanner, file, OWNER, level)` with the FULL
  owner (matching InheritedMemberNames.java:87), never the
  previously-visited level. Fact-cited NA for a new cell (same guard,
  same loop class as the pinned inherited-names walk); a k405c depth
  cell (`Host$Mid$Inner`) is the fallback if the bot pushes back.
- P5 (depth): multi-level chains (`Host$Mid$Inner`) — the walk is the
  uniform `lastIndexOf('$')` loop identical in shape to the pinned
  inherited-names walk. Fact-cited NA (same loop class, K147/K148
  discipline); the k405c fallback above covers this too.
- P2 control discipline: the inert interface is IN-SCAN and
  CROSS-PACKAGE (like P1's), declaring NO member named `Inject` — so
  the admit pins the RESOLVED-and-declined path, not the round-8
  `failClosedOnUnknown=false` fail-open.
- k405 assertion filter: `.contains("Inner405")` (the k402 discipline
  at FrameworkEntrypointFactsTest.java:21632 — never assert an exact
  nested render in prose).
- RED run: the new cell must FAIL against the pre-fix tree (it mints
  1 fact, expects 0) — a pass at RED means the fixture is not
  arbitration-eligible (k402's lesson), investigate before GREEN.

## Cells

- k405 — P1 + P2 in one cell (decline + inert control, the k399
  two-assertion shape), fixture uses RAW `@` (the 5021377776 ruling —
  no escape spellings in non-escape fixtures).

## Stale-prose audit (d)

- MintArbitration.java:333-341 — conjunct (c)'s inline comment says
  the machinery "runs for the owner (same-compilation-unit owners;
  an owner declared elsewhere stays the receipted house residual)":
  extend to name the ENCLOSING-CHAIN walk (each positionally-enclosing
  `$`-level's implements clause).
- MintArbitration.java:280-285 class-javadoc region (the conjunct (c)
  description) — same update.
- MintArbitration.java:277-279 — "OCR round 3 … ADDED the owner-side
  direct-superinterface consult … CAN flip an admit the probe passed"
  becomes incomplete prose once the consult chain-walks; extend that
  sentence too.
- MintArbitrationInterfaces.java:10-16 — the class javadoc's
  "DIRECT SUPERINTERFACE of the holder" family description gains the
  chain-walking owner-side helper; one sentence naming it.
- New helper's javadoc states: per-level DIRECT clauses only, one
  level, the multi-level/superinterface-chain house residual stands;
  `failClosedOnUnknown=false` at every level (the round-8 policy
  extends to enclosing levels); no new stated invariant beyond what
  the walk backs.
- Commit messages: the `positionallyEncloses` widening is a
  placement/restructuring note per the AGENTS PMD rule; the new
  method lands in a class extracted for the GodClass WMC threshold —
  `make java-lint` re-verifies.

## Coverage map

| Requirement | Location | Probe | Result |
|---|---|---|---|
| Consult enclosing owners' implemented interfaces | MintArbitrationInterfaces.ownerChainSuperinterfaceMemberTypeBinds + MintArbitration.java:344 | P1 (k405 RED→GREEN) | pending |
| Regression for the enclosing-owner case | FrameworkEntrypointFactsTest k405 | P5 RED run fails pre-fix | pending |
| Preserve unshadowed admission | k405 inert control | P2 (count 1) | pending |
| No behavior change for top-level owners | zeroth-level delegation | P3 (full suite green) | pending |
| Sibling sites dispositioned | CR12 §Sibling sweep | items 1-6 above | fact-cited |
| Stale prose updated | CR12 §Stale-prose audit | grep + review | pending |
