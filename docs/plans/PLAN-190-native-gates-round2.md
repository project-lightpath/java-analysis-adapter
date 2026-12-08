# PLAN-190-native-gates-round2 — Per-entry expiry-presence guard (v7)

CodeRabbit round 2 on PR #199 (comment 4847641217, unresolved): the
REVIEW_01 expiry-presence check counts `id:` and `expired_at:` lines
independently, so an `expired_at:` inside a `statement: |` block scalar
inflates the expiry count and an entry with no real expiry passes.
Plan-review rounds 1–6 (subagents, 35+ probed YAML shapes, PyYAML and
yaml.v3 in agreement) hardened the design; their findings are folded in
here.

## Design (owner constraints: bash only, no Python, fail-closed)

**A strict line-grammar allowlist plus sibling-indent entry pairing.**
The guard does NOT try to detect entries; it rejects every line it
cannot validate. awk normalizes each line ONCE at read time: strip one
trailing `\r` (CRLF files are valid YAML — probed) and strip a leading
UTF-8 BOM on the first line (BOM files are valid YAML and the deleted
validator accepted them — probed). After skipping blank lines and
full-line comments (`^[[:space:]]*#`), every remaining line is tested
IN THIS PRECEDENCE ORDER:

1. **Header**: `vulnerabilities:` or `vulnerabilities: []` at indent 0.
   Exactly one header must appear before the first entry start; a
   second header or any other top-level key (`misconfig:` etc.) is
   non-canonical → FAIL. A file whose entries appear with no header →
   FAIL (Trivy would not apply it; the guard must not pass it).
2. **Entry start**: `- id: <non-empty>` where the dash sits at the
   FIRST entry-start line's dash offset (sibling indent). This check
   runs for a `- id:` shape at ANY indent (evaluated BEFORE rule 4):
   at the pinned indent it opens an entry; at any other indent it is
   non-canonical → FAIL (kills phantom decoy `- id:` lines inside
   scalars, `-  id:`, `- id :`, anchors, `- {…}`).
3. **Entry keys**: exactly `^(id|expired_at|statement|paths|purls):`
   at exactly the entry key indent (dash offset + the `id:` column),
   followed by a literal space and, for SCALAR-valued keys (`id`,
   `expired_at`, `statement`), a NON-EMPTY value (a colon with zero
   following space is not a YAML key separator; an empty value after
   comment stripping — including `statement: #124 …` — is
   non-canonical → FAIL, because an empty key value lets a quoted
   scalar open DEFERRED on a later line). `paths:`/`purls:` MAY have an empty key-line value; item
   indentation is enforced by the same-indent rejection (cell 20) and
   rule 4 — no lookahead condition. The leading-quote value-form
   check applies to EVERY key line, `paths:`/`purls:` included (a
   `paths: "` opening quote swallows a key-indent decoy
   `expired_at:` — probed); rule 4 closes only the deferred
   continuation-line vectors. Near-miss tokens (`ids:`,
   `expired_atx:`, `expires:`, `expired_at :` with a space before the
   colon) are non-canonical → FAIL — anchored match, never substring.
   - **Value forms**: a single-line value must not BEGIN with a quote
     character (`"` or `'`) — an opening quote can continue onto later
     lines, and quoted-scalar continuation ignores block indentation
     (probed: a continuation can sit at exactly the key indent and
     smuggle a decoy `expired_at:`). Mid-value apostrophes and `|`/`>`
     characters are inert plain-scalar content (probed in PyYAML AND
     yaml.v3): `owner's call` and `a | b > c` are legitimate. Block
     scalars use the AUTO-detected forms `|`, `|-`, `|+` only — digit
     indentation indicators (`|2`, `>-2`) are non-canonical (auto-forms
     cover all legitimate use; their content is strictly deeper, but
     rejecting them is simpler and fail-closed).
   - **Trailing comments**: after the leading-quote check, strip an
     unquoted trailing comment (`[[:space:]]#.*$`) at read time —
     `expired_at: 2030-01-01 # near-term` is valid YAML and must PASS.
     (A value-less `statement: #124 …` decodes to null — warned about
     in the `.trivyignore.yaml` header, not guarded.)
   - **`expired_at` value shape (local, no reliance on scanner
     behavior)**: `^expired_at: [0-9]{4}-[0-9]{2}-[0-9]{2}[[:space:]]*$`
     after \r- and trailing-comment-stripping — an UNQUOTED bare date
     (at least one space after the colon; zero-space colons are not
     YAML). Quoted dates, block scalars, garbage → FAIL. Restores the
     #74 quoted-date defense-in-depth.
   - **`paths:`/`purls:` sequence items** must be indented strictly
     deeper than their key (same-indent sequence items are valid YAML
     but non-canonical here — documented in the `.trivyignore.yaml`
     header so a triager is not surprised).
4. **Continuation**: any line strictly deeper than the entry key
   indent — scalar/block-scalar content, deeper sequence items;
   permitted and ignored for presence. EXCEPT: a continuation line
   (including a sequence item) whose first non-space character, after
   an optional `- `, is `"` or `'` → FAIL — that is a quoted scalar
   opening DEFERRED to a later line, which can swallow a key-indent
   `expired_at:` as content (probed in both parsers). This also
   rejects block-scalar CONTENT that begins with a quote character
   (`statement: |` + `"quoted-looking" text`) — accepted
   fail-closed cost, documented in the `.trivyignore.yaml` header
   (block-scalar content must not begin with a quote). Together with
   rule 3's non-empty-value requirement, every flow-scalar opening
   site is closed: key line, deferred key value, deferred sequence
   item, deferred header value. Before the first entry start (whether
   or not the header has appeared), only blank and full-line-comment
   lines are permitted; anything else → FAIL (catch-all).

**Header terminality**: `vulnerabilities: []` is terminal — any later
non-comment, non-blank line → FAIL (both parsers hard-error on it
followed by entries; the guard fails first with a clear message).

Anything else → `supply-chain-scan: non-canonical triage file` + FAIL.

**Per-entry expiry presence**: every pinned-indent `- id:` must be
paired with an `expired_at:` at the entry key indent (rule 3, value
shape checked) before the next entry start or EOF. Decoy
`expired_at:` lines can only exist as rule-4 continuations (strictly
deeper) or inside rejected quoted scalars — never satisfying the
pairing.

## Probe matrix (committed runner: `tools/gates/test_trivyignore_guard.sh`)

RED_02 commits the runner failing against the current count check;
GREEN_02 makes it pass. Bash only (no-Python constraint).

| # | Cell | Expect |
|---|------|--------|
| 1 | empty file / `vulnerabilities: []` / comment-only | PASS |
| 2 | valid entry (id + expired_at + statement) | PASS |
| 3 | real expiry + decoy `expired_at:` in `statement: \|` block | PASS |
| 4 | decoy expiry in another entry's statement; second entry bare | FAIL |
| 5 | entry with no `expired_at` | FAIL |
| 6 | inline flow `vulnerabilities: [{id: a}]` | FAIL |
| 7 | multi-line flow mapping | FAIL |
| 8 | `-  id:` / `- id :` / anchor forms | FAIL |
| 9 | decoy `- id:` inside a block scalar | FAIL (rule-2 precedence) |
| 10 | decoy `- id:` at pinned dash indent inside a QUOTED scalar | FAIL (quotes rejected) |
| 11 | smuggled `expired_at:` at key indent inside a quoted multi-line scalar | FAIL (quotes rejected) |
| 12 | `expired_at: "2027-01-01"` quoted | FAIL (value shape) |
| 12b | statement `owner's call` / `a \| b > c` (mid-value chars) | PASS |
| 12c | `statement: 'unclosed` (leading quote) | FAIL |
| 12d | trailing comment on `id:`/`expired_at:`/block header | PASS |
| 12e | block scalar with digit indicator `\|2` | FAIL (non-canonical) |
| 12f | folded scalar `statement: >` | FAIL (non-canonical) |
| 12g | empty key value `statement:` + deferred opening quote swallowing a key-indent `expired_at:` | FAIL |
| 12h | `paths:` item opening a deferred quote | FAIL |
| 12i | empty key value alone (`statement: #124 …`) | FAIL |
| 12j | `expired_at:2030-01-01` (zero space after colon) | FAIL |
| 12k | block-scalar content beginning with `"` or `'` | FAIL (fail-closed cost) |
| 12l | `vulnerabilities:` + deeper plain/quoted line before any entry | FAIL (catch-all) |
| 12m | `paths: "` opening quote + key-indent decoy `expired_at:` | FAIL |
| 13 | `expired_at: \|` block scalar | FAIL (value shape) |
| 14 | `misconfig:` section / second `vulnerabilities:` header (incl. `[]` variant) | FAIL |
| 14c2 | second `vulnerabilities:` header BEFORE any entry | FAIL |
| 14b | `vulnerabilities: []` followed by entries | FAIL (terminal) |
| 15 | entries with NO header | FAIL |
| 16 | duplicate `expired_at:` keys in one entry | PASS (presence-only; a duplicate key is yaml.v3's hard error at scan time — fail-visible at the scanner, no claim about last-wins) |
| 17 | CRLF line endings, valid entries | PASS |
| 18 | UTF-8 BOM + valid entries | PASS |
| 19 | near-miss keys: `ids:` / `expired_atx:` / `expires:` / `expired_at :` | FAIL |
| 20 | `paths:` with strictly-deeper items | PASS; same-indent items | FAIL |
| 21 | `expired_at:` at top-level indent | FAIL for its entry |
| 22 | unicode statement, URL-with-colons in a block statement | PASS |

## Steps

1. RED_02: commit the matrix runner (failing cells vs the current
   count check demonstrate the bug class).
2. GREEN_02: implement the allowlist guard in the `supply-chain-scan`
   recipe, in the slot the count check held — AFTER the trivy
   availability check (fail-fast on a missing tool first), BEFORE
   `supply-chain-sbom`; all cells pass. Add `trivyignore-guard-test`
   to the `.PHONY` line and as a make target invoking the runner
   (manual + EVIDENCE receipted; wiring it into CI is an owner
   decision recorded in the resolution — no new lane added
   unilaterally). Amend AGENTS.md's native-gates paragraph:
   `tools/gates/` holds the license generator PLUS the bash
   triage-guard matrix runner (a test harness, not a validator
   replacement).
3. Docs: REWRITE the `.trivyignore.yaml` header (its "a bash count"
   line describes the retired REVIEW_01 check): canonical form —
   unquoted values, block scalars `|`/`|-`/`|+` only, sequence items
   strictly deeper than their key, one header, non-empty values,
   don't quote statements; resolution round-2 disposition.
4. Plan review loop until no actionable findings (rounds 1–6 folded;
   converged at round 7 with one textual disposition folded here).
5. Implementation review loop until no actionable findings.
6. Commit, push, reply inline to comment 4847641217 with the
   commit-anchored receipt and matrix.

## Constraints honored

- Bash only (owner: no Python in the gate layer).
- Not a count-based quality gate: presence/schema pairing, never a
  test-count gate.
- java-lint pin, java25 behavior-lane policy, coverage denominator
  untouched. `make adapter-test` / `make java-lint` unaffected but run
  and receipted.
