# RESOLUTION-434-S1a — the ImportTree carrier and the matcher migration

The S1a record: what landed, what was deferred, what was learned.
History lives here; rules live in AGENTS; the spec lives in the
merged PLAN-434-S1 (93799a7f).

## What landed

The carrier, the Authority extension, the FileExtracts wiring, the
16-site matcher census, the fallback-retirement-by-coverage — all per
the merged PLAN-434-S1 (93799a7f §1.1, §2.1-2.4), with the r2
amendments
(the frozen surface, the four-component ImportFact record).

## The deferred

1. The malformed-reason family (the owner vocabulary gate): the tree
   swallows the misspelled spelling (probed: `import static;` renders
   `<error>.<error>` — the keyword token unrecoverable; five of seven
   shapes lose their detail). Three options staged; hybrid REUSE
   recommended (the facts lane fires on the sentinel; the retained
   regex re-derives the detail; the vocabulary delta confined to two
   shapes that had NO reason today — net-new fail-closed visibility).
2. The balanced-shortfall residual (#436): the contrived
   recovery-drop-plus-folded-keyword shape; closes via the parse-error
   channel when the ruling lands. Receipt: the GREEN_s1a_5d
   carrier-hardening commit.
3. The lambda×switch pairwise cell (merged PLAN-434-S1, 93799a7f §4.3)
   exists because
   an earlier N/A receipt was a premise error — pattern variables were
   conflated with switch statements; the cell is a classic-switch JLS
   6.3 scope interaction, Java-8-parseable.

## Review-loop receipts (the transferable lessons)

1. **The OCR gate's context file is the receipt channel.** Rounds
   re-derived receipted findings because the reviewer has no memory —
   dispositions must ride `.opencodereview/review-context.md` (the
   designed mechanism), not commit messages alone. Populated from
   round 3 onward; future PRs populate it as part of the loop.
2. **Receipts that fight the evidence are wrong dispositions.** The
   count-guard rescan was receipted per receipts-not-implementations;
   three review generations re-flagged it. When a receipt keeps
   resurfacing, the fix is cheaper than the receipt.
3. **New code is new review surface.** A cell added as a round-1 fix
   produced a round-2 finding. The pre-emptive fresh-eyes pass over
   each round's delta (run before the gate does) closed the pattern.
4. **The ensemble's false-premise rate is high — and so is your own.**
   The 96-cluster union's top HIGH was refuted by a two-line probe;
   but so was our own round-4 "fix" — the canonical-static ADMIT was
   pinned on an impossible program until probe B caught it. Probe
   BEFORE fixing, probe BEFORE receipting, and probe your OWN fixes
   too: implementation and a test written from the same premise are
   circular until the premise is compiled. The shadowing probe set
   (member-type capture / impossible top-level / static-on-demand
   capture) is the template.
5. **Findings that name a class beat findings that name a site.** The
   gate's most valuable finding was not the missing guard but "the
   predicate is hand-copied in four lanes" — the shared
   `typeOnDemandPackageFact()` predicate removed the entire drift
   class, and the loop's fix-induced generation stopped with it.
6. **The concurrent-maven edit race** (twice): no maven invocation
   while a gate runs — the gate owns target/. The jacoco class-id
   taint is the same class: clean-state coverage runs after any race.
7. **The plugin self-update race**: the gate plugin rewrote its own
   directory mid-run once; bash reads scripts by byte offset, so the
   run died with a nonsense `o: command not found`. If a gate crashes
   with an impossible error, check the plugin files' mtimes against
   the run's start before debugging the findings.
8. **The baseline discipline**: metric MOVES re-derive in place with
   the justification core preserved and the move chain appended;
   extensions are defects. The sorted-key canonical-JSON fingerprint
   recipe is the only hand-computation path that matches the plugin.

## The degradation-lane contract

Confirmed with S6 with no delta; S1a's instantiation is stated in
PLAN-434-S1 (Status; the strictly-more-exact enumeration at 93799a7f
§3). The contract is the cross-slice checkpoint for S6a.
