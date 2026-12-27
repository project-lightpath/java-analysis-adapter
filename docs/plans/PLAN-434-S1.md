# PLAN-434-S1 — the qualified-name resolution ladder (S1)

Chartered by PLAN-434 row S1. Anchor by symbol, never by line number —
the reference branch and the build base have different coordinates.

## Status

S1a landed in PR #439. Record: RESOLUTION-434-S1a. The degradation-lane
contract (the S6a cross-slice checkpoint), instantiated for S1: the
guards are the malformed-import parse-error channel and the ladder's
fail-closed abstentions; the <error>-import decline rides the existing
ABSTENTION-REASON family, never a new scan-global diagnostic; the
textual arms (the eleven matchers' regex forms + MalformedImport-
Scanning) are retained verbatim.

## S1b build order

1. S1b1 (~1.8k): rebuild the ladder fresh off main —
   uniqueRenderDeclaration, firstNameVerdict, tailWalk, the (a)/(b)/(c)
   head-resolution stages, inheritedHeadSpelling, resolveDotted-
   Resolution, fullUniverseTypeFile, the E2 arm-1 inherited-head half.
2. #413: validate the head's hierarchy before the tail walk, and each
   owner before its member lookup (REUSE hierarchyEdgesValid; tailWalk
   reuses the ladder's live inProgress set and mints no fresh sets
   mid-walk — a fresh set loses cycle detection and overflows the
   stack, the R1-6 receipt; the cyclic-owner RED cell pins it).
   Purely subtractive.
3. #405: prefixAccessibleToImporter at the E2 inherited head, after
   hierarchyEdgesValid and before inheritedHeadSpelling collects.
   Inaccessible prefix → abstain.
4. #406: isInheritedIntoPackage inside inheritedHeadSpelling after the
   unique member. Not inherited → INCONCLUSIVE.
5. S1b2 (~1.6k, after S1b1): the four #264 residuals + the 75-cell QNR
   matrix port + the #264 pin flips.

Spec detail lives in the issue bodies (#405, #406, #413); #264
carries the four pinned expectations — the residual conditions are
stated above. The
JLS precedence matrix lives in AGENTS; RED cells derive from those at
S1b's plan-expansion — do not restate them here.

## The four residuals (S1b2)

1. Single-type-import head check: abstain when the qualified token's
   first segment matches a single-type import's simple name in the
   candidate file — before the package walk, as an extension of the
   landed in-file head check. Both spellings (annotated and plain)
   abstain; the no-import-head control admits. Trigger of record:
   `import decoy.demo;` + `Top.Other extends demo.@A Base`, sealed
   demo.Base permits Top.Other (PR #381 discussion 5021599071).
2. matchedClauseToken computed from the RESOLVED superclass kind. A
   qualified matched token resolves through the ladder with a pinned
   cell per flip (JLS 6.5.2), never an unconditional fail-closed flip.
3. Interface-occurrence over-decline: a non-sealed interface
   occurrence extending a sealed interface over-declines (the facts
   arm reads List.of() to mirror the textual arm's keyword read —
   PARITY, not emptiness — and over-declines the non-sealed spelling).
   Probe
   implementsEntries (an interface's supertypes ride the implements
   lane); probe holds → remove the over-decline; not → stays
   receipted. State the probe outcome either way.
4. JLS 6.5.2/6.4.1 cross-file rungs. The FLPATH-5124 residuals
   (multi-level inheritance, implements clauses after the first extends
   name, nested-qualified superclass references, superclasses outside
   the selected set) stay receipted, not fixed.

## Standing rules

1. JavacTask.parse() only — never task.analyze() or Trees.instance.
   A violation is a review blocker.
2. JDK pinned Temurin 17.0.21.1+2 on every gate run; in-memory units
   named after the FILE.
3. Representation probes BEFORE GREEN: implementsEntries for
   interfaces; the Authority extension fit; the sentinel's
   getQualifiedIdentifier shape; the four fixture families
   javac-verified.
4. <error> imports decline, never mint.
