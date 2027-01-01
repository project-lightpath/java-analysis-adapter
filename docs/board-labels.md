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
  (javac-invalid input, performance, docs, tooling). The class mapping
  decides first: a fabrication or silence keeps its table tier even when
  its trigger is rare; the trigger-absent clause applies only to issues
  that change no facts.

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

Gate before dispatching work on issue N. The command prints `dispatch OK`
or refuses, printing every reason that applies: N is a pull request rather
than an issue, the issue is not OPEN, its milestone is not `v1.0 — MVP`, it
carries `size:XL` (split it first), a blocker is not CLOSED (the query
follows every page), its labels reach the query cap or it cannot be found
(check manually), or the query fails or its output cannot be parsed. It does
not check PR
gates: a PR that gates an issue is recorded in that issue's receipt comment;
check that by hand (the #478 precedent). Set `N`; the example, #464,
currently refuses (it is `size:XL` and blocked by #463):

```bash
( N=464
  out=$(gh api graphql --paginate --slurp -F n=$N -f query='query($n:Int!,$endCursor:String){repository(owner:"project-lightpath",name:"java-analysis-adapter"){issueOrPullRequest(number:$n){__typename ... on Issue{state milestone{title} labels(first:100){nodes{name}} blockedBy(first:100,after:$endCursor){pageInfo{hasNextPage endCursor} nodes{number state}}}}}}') &&
    [ -n "$out" ] || { echo "REFUSE #$N: query failed"; exit 1; }
  why=$(jq -r '.[0].data.repository.issueOrPullRequest as $i
      | if $i == null then ["check manually: issue not found"]
        elif $i.__typename != "Issue" then ["N is a pull request, not an issue"]
        else ($i.milestone.title // "none") as $ms
          | [ ($i.__typename != "Issue") | select(.) | "N is a pull request, not an issue" ]
            + [ ($i.state != "OPEN") | select(.) | "issue is \($i.state)" ]
            + [ ($ms != "v1.0 — MVP") | select(.) | "milestone is \($ms)" ]
            + [ ([$i.labels.nodes[].name | select(. == "size:XL")] | length > 0) | select(.) | "size:XL, split it first" ]
            + [ (($i.labels.nodes | length) >= 100) | select(.) | "labels at the 100 cap, check manually" ]
            + [ .[].data.repository.issueOrPullRequest.blockedBy.nodes[] | select(.state != "CLOSED") | "open blocker #\(.number)" ]
        end
      | if length == 0 then empty else .[] end' <<<"$out") ||
    { echo "REFUSE #$N: parse failed"; exit 1; }
  if [ -n "$why" ]; then echo "REFUSE #$N:"; echo "$why"; exit 1; fi
  echo "dispatch OK #$N" )
```
