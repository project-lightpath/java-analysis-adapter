# RESOLUTION-426 — slice #426: the OCR ensemble loop register

The pre-push OCR loop for `qcr-tristate-426` (base `3f49b034`, issue #426
— the #412 QCR tri-state consult + the five census consumers' veto
policy). Plan of record: `docs/plans/PLAN-426.md` (committed `fbafca20`;
amended in-place by `bb038d86` — the probed liveness receipts). This
document is the per-round disposition ledger (GitHub threads carry only
direct responses, never this register).

## Round trend (the class lens governs; post-disposition counts)

| Round | Head | Union | >=2/4 | Post-disposition | Shape |
|-------|------|-------|-------|------------------|-------|
| 1 | (pending) | | | | |

## Fix commits

(pending — recorded per round)

## Standing dispositions (re-derive every pass, by construction)

(pending)

## Probes of record

- **The classification run** (RED_01, `84c3fbed`): all five cells RED at
  `3f49b034`, quoted in the commit message — the wrong class-prefix
  routes mint (`[/api]`, `[/api/items]`-no-media) and the
  conditioned/profiled beans mint (the fabricated DEFINITE class); the
  only failures in the full suite.
- **GREEN verification** (`f8ffce6c`): full-suite BUILD SUCCESS on
  helios08 — all six cells green, zero regressions. The first run's
  three failures were the cells' PROVEN-control expectations,
  re-derived per the pre-registered contingency (c): the media cell's
  fixture isolates the media lane (the qualified Path also bound
  through the member type); the condition/profile PROVEN controls pin
  the term's SILENCE plus the wrapper-admitted carry (the missed-shadow
  residual).
- **The sabotage matrix** (`bb038d86`'s message): all six cells fail
  with their named term disabled — cell 1 → the method-lane term; cell
  2 → methodMediaEscapeDeclined's; cell 3 → classMediaEscapeDeclined's
  (redone via the empty-set sabotage after a paren defect invalidated
  the first probe); cells 4-5 → the FCPV trigger's; cell 6 → the
  tri-state's UNRESOLVED mapping. Terms restored byte-identical
  (md5-verified against the local tree).
- **The boundary probe** (scratch, deleted before commit): the fold's
  substring arithmetic — empty set (vacuous false), no-dot entry (the
  `dot <= 0` guard, no exception), single-char root (fires),
  root==whole-name (guarded), trailing-dot (no exception, the consult
  runs), mixed set (the no-dot entry never masks the firing one). All
  held.
- **The fixture compile probes** (with stub annotations on the
  classpath): the UNRESOLVED fixtures error ONLY on the missing holder
  import; the PROVEN fixtures error ONLY at the annotation line with
  the through-the-member bind — `cannot find symbol: class ws,
  location: class jakarta` / `class springframework, location: class
  org` — the javac-truth decline's compile receipt.
- **The liveness negative controls** (scratch, deleted): every probed
  Spring route shape SELF-SUPPRESSES on the unresolved class
  (both-qualified → no routes; qualified-class + simple-method → no
  routes) — the scanner-backed enumeration drops the qualified mapping
  upstream of the value chains. The traced wrapper-admit mechanism for
  the Spring inertness was FALSIFIED; the inertness conclusions stand;
  the plan and the two in-tree comments amended (`bb038d86`).
- **saga-detector**: clean on the committed range and the worktree
  (tracker refs re-worded to the mechanism-only convention; the plan
  file carries no Java-comment-shaped lines).

## Gates

Six gates EXIT 0 at the terminal head (`93d6f2a1`), all on helios08
(clean-build runs; the adapter-coverage recipe reaching the default,
large-archive, AND sootup executions under the pinned JDKs):

- `make adapter-test` EXIT 0 — the full suite green; the last execution
  reports 337 tests zero-failure (the lane totals across the three
  report directories sum with the coverage run's 6,928 executed).
- `make java-lint` EXIT 0 — zero new findings, zero resolved (the
  re-derived baseline: the FRS GodClass entry at WMC=48, the QCR CC
  finding cleared by the REFACTOR extraction).
- `make adapter-coverage` EXIT 0 — `jacoco:check (coverage-floor)`:
  "All coverage checks have been met" (the 85% floor).
- `make java25-e2e` EXIT 0.
- `make supply-chain-scan` EXIT 0.
- `make license-inventory` EXIT 0.

(The bb038d86 chain's five green lanes + the java-lint failure that
opened the R10 Form A restructuring are receipted in REFACTOR_01's
commit message.)
