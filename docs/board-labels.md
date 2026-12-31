# Issue board labels

Every open issue carries an urgency (`urgency:*`), an area (`area:*`) and a
milestone (`v1.0 — MVP` or `v1.1`). MVP issues also carry a size and, once
schedulable, a critical-path class. The old `P0`-`P3` labels are retired;
priority now means urgency.

## Urgency

Urgency is intrinsic and timeless: it follows the defect class, never the
calendar. The purpose criterion is that the analyzed input already compiles
and a false DEFINITE is the primary bug class.

- `urgency:critical` — fabricates certainty on production-compiling code.
- `urgency:high` — loses real entrypoints on realistic code, or fabricates on
  contrived-but-legal shapes.
- `urgency:normal` — degrades precision safely on realistic code; unmarked
  visibility gaps.
- `urgency:low` — trigger absent from production code, or changes no facts
  (javac-invalid input, performance, docs, tooling).

Mapping (class and direction come from each issue's triage receipt comment):

| Class | false-DEFINITE | FALSE-SILENCE | OVER-DECLINE / MARKER |
|---|---|---|---|
| COMPILING_PRIMARY | critical | high | normal |
| LEGAL_EXOTIC | high | normal | low |
| JAVAC_INVALID | low | low | low |

A marker-only issue is normal when its trigger is realistic code and low
when its trigger is exotic.

PERFORMANCE, docs, process, umbrella, and tooling or machinery that delivers
no adapter-fact fix are low. A delivery slice whose work lands adapter-fact
fixes (for example over-decline fixes) and fails in the safe direction is
normal. Where both readings fit, the slice that lands a fact fix is normal.
An extension issue with FALSE-SILENCE on a realistic entrypoint surface is
high. A work-split slice takes the class of the defects it guards; a slice that
guards defects but lands no adapter-fact fix is low. The
milestone, not urgency, carries the charter question (v1.0 versus v1.1).

## Critical-path classes (v1.0 only)

- `critical-path:spine` — serial chain work that gates downstream MVP work.
  Spine A: #470, #463, #464, #465, #466. Spine B: #354, #355, #356, #303,
  #278.
- `critical-path:gate` — a gate, feeder, rider or owner-decision item that
  unblocks or feeds spine work. The receipt comment states its timing.
- `critical-path:parallel` — independent MVP work, safe in spare slots.

The class is criticality, not execution order: #478 was a gate and had to
merge before #464, which is a spine item. A gated item stays unlabeled until its
gate merges. v1.1 issues carry no critical-path label.

## Size

`size:S` below 0.3k lines, `size:M` from 0.3k to below 1k, `size:L` from 1k to
below 2k (the PR ceiling), `size:XL` 2k and above. An estimate exactly on a
boundary takes the larger size. A range in an estimate is labeled at its upper
bound. An XL issue must be split into S/M slices before it is scheduled.

## Dependencies and what is next

Ordering is stored as GitHub "blocked by" edges. Nothing else decays: what
to work on next is always derived, never stored. Next = open issues in
milestone `v1.0 — MVP` whose blockers are all CLOSED, excluding `size:XL`
(split it first), ordered by size (smallest first, unsized last), then spine
order. A reader or agent applies this rule with judgment.

A pull request cannot be a blocker (the mutation rejects it). A PR that gates
an issue is documented in that issue's receipt comment (the #478 precedent),
and the dispatching session checks it manually.

Gate before dispatching work on issue N: refuse if any blocker is not CLOSED
(set `N`; the query follows every page):

```bash
( N=464
  out=$(gh api graphql --paginate --slurp -F n=$N -f query='query($n:Int!,$endCursor:String){repository(owner:"project-lightpath",name:"java-analysis-adapter"){issue(number:$n){blockedBy(first:100,after:$endCursor){pageInfo{hasNextPage endCursor} nodes{number state}}}}}') &&
    [ -n "$out" ] || { echo "REFUSE #$N: blocker query failed"; exit 1; }
  jq -e '[.[].data.repository.issue.blockedBy.nodes[]|select(.state!="CLOSED")]|length==0' <<<"$out" >/dev/null ||
    { echo "REFUSE #$N: open blockers"; exit 1; } )
```
