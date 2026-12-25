# RESOLUTION-367 round 23 — the resumed fix round and the OCR-improvements arc

Owner-visible record of the round-23 work on PR #367 (issue #321,
T-6 of the #264 decomposition). Internal documentation — the GitHub
comment stream carries only direct finding responses (the owner
ruling, 2026-12-24).

## The resumed fix batch (all committed, 769/769 across nineteen
suites, lint 0/0 at every hop)

| Item | Commit | What |
|---|---|---|
| T6 | d0af4691 | `containsUnicodeEscapeInLiteral` gained the `isEscapedBackslashRun` parity check (an escaped backslash + the text u0041 is legal Java, no escape); the stale "two sites share the helper" comment repaired. RED cell `inLiteralEscapedBackslashNeverDeclines`, revert-traced. |
| T2 | d0af4691 | The consult's render descends `AssignmentTree.getExpression()` and `NewArrayTree.getInitializers()` — the annotation-argument grammar derived by javac probe (the review's suggested `instanceof` was one case; the probe is the matrix). RED cell `namedArgumentNestedHeadDisagreementDeclines` + the 6q-i control. |
| T5 | d0af4691 | The string+apostrophe kind legality rides its own row. TWO STRUCTURAL RECEIPTS: char cannot be an annotation value; TEXT-BLOCK route values are channel-unreachable (a plain text-block value mints no route — probed; a real channel limitation, follow-up candidate). |
| Render | cc9b402f | `visitVariable` — field/enum-constant/record-component annotations join the structural signature. |
| T3 | 91898449 → b915b02d → 4fc42ce8 | The four inherited-member clause sites migrated facts-first (`clauseOfFactsOrTextual`: parsedFactsAt + parseErrorsInHeader retention + kind-paired entries; the textual read as the facts==null fallback). Three cells RED-verified (the escaped-`\u0065xtends` inherited member flips PROVEN_CANONICAL → SHADOWED; the parse-error cell flips to UNPROVABLE). The sibling sweep dispositioned every `parseExtendsClause` caller and the four Universe `topLevelKeywordIndex` readers. |
| T4 | df55e32d → 2716a288 → 19194bf6 | The binary-FOUND carve-out's scoped pre-guard (`scopedAbstentionTracesTypeParameter`) at all three carve-out sites — the bot's type-parameter fixture flips SHADOWED → UNPROVABLE; the planted-binary control stays SHADOWED. The reason-carrying abstention (60 `abstainOf()` sites) was enumerated and rejected as a mid-review contract change; receipted as a follow-up candidate in the helper's javadoc. |
| G2-twin HIGH | 1fc4d2f1 | The cross-file permits branch gained the plan-§4 uniform parse-error gate its same-file twin carries (the F5 empty-slice + the sealed-flag drop — both fail-open directions closed). |
| Arm-2 | d3f87dd8 | `binaryMediaMightHoldPackage` — the arm-2 abstain's javac-error justification now requires the package absent from the BINARY inputs too. The split-package cell (the finding's exact shape) HITS where the old arm terminated the whole resolution; the media control keeps the abstain. |

## The receipts and replies

- T1 (the R3 file-wide decline): receipted as CORRECT (fail-closed over
  an error-typed CU; the pre-B3 minting was the fail-open; the
  OPTION-A ruling's whole-unit comparison stands) — replied on the
  thread.
- T7 (the whole-file policy question): confirmed as the owner-ruled
  design, replied with the javadoc citations.
- The `\u002a` lookalike fold gap: REGISTERED FOLLOW-UP — the
  pad-first-char-last design passed the paper probe but failed its
  probe cell against the live pipeline (the masked-view match position
  and the folded classification view are evidently not built from the
  same input — the data-flow lens applied to the fix attempt; the
  debug starts there). The unverified change was reverted, not kept.

## The OCR-improvements arc (the parallel validation work)

- The read-based reviewer's ceiling is triple-receipted (0/8 twice
  controlled, pointer-to-precomputed-file ignored, three prose
  mechanisms across three runs): lenses 1/2/4/5/6 work locally; the
  cross-file census work (lenses 3/7, the index-6 EXTEND sections)
  requires an execution harness with the mechanical enumeration
  pre-pass as a prerequisite input. The execution pass joins the loop
  as a standing layer — recorded in the rules repo's README and the
  methodology skill.
- The composed package (nine rules + the enumeration pre-pass) lives
  in jordigilh/kubernaut-ocr-review-rules (`594532f`); the skills in
  jordigilh/agent-skills (`6f74417`).
- The waiver-mechanism redesign (the #2923 residuals session's
  handoff): the signature-keyed waiver flow is replaced with a
  DD-keyed owner-accepted-residual ledger; the two existing entries
  convert with their DD-AA-KA-001 Amendment #2923 /
  docs/testing/2923/TEST_PLAN.md citations as the provenance. QUEUED
  behind this round.

## Follow-ups registered by this round

1. The `\u002a` lookalike fold (the construction-alignment debug).
2. The text-block route-value channel limitation (probed unreachable).
3. The reason-carrying abstention (T4's principled alternative).
4. The census per-section budgets (the S2b scorecard's bounding RCA —
   the tuple census needs caller-site tuples and §3 a
   caller-set-proportional budget).

## Round 24 (c6349b7a..51250ffe) — the five bot findings + the A/B cycle

All five dispositioned under the in-loop scope rule (RCA first,
surgical, new logic last): four FIXED-minimal (the fixture plant, the
inline duplicate-supertype dedup, the one-line type-variable gate
reusing T4's predicate, the contained neutralize fix), one
RECEIPTED-and-registered (the wildcard-present flag — the new-
machinery shape, issue filed). Eight new cells, all RED-verified where
the discipline applies. The neutralize deviation receipt: the
suggested two-char replacement double-counts the source's trailing n;
the empirically correct form is ONE backslash (probed across the
full interaction matrix r24-5a-f; fail-closed holds via the folded
view's own errors).

The two NPE HIGHs from the A/B validation run: NOT REPRODUCED — the
probes (harness sources compiled --release 8, driven reflectively)
show the recall-8 fallback's != null short-circuit already guarantees
a non-null Boolean at the fallback's own point. The A/B findings were
stale against the actual code; the incidental NoSuchMethodException
observation (a stub factory lacking getType entirely) is noted in the
batch report — a crash outside the container contract, not the
finding class.

The A/B receipt itself: 0/5 read-based on the round-24 findings (the
ceiling quadruple-receipted; the amendments' home is the execution
pass — recorded in the rules repo's README at d78d393).

Registered follow-ups: the wildcard-present flag on SupertypeEntry
(issue filed), the declaration-identity duplicate-supertype family
(issue filed).

## Rounds 24-27 — rescued receipts (the plan-trim rescue scan)

Items load-bearing at the PLAN-321 trim (2026-12-25) and not carried
by the git history, the PR thread, or a code comment — one line each:

1. The withdrawn private-head pin cell (Q3k): the self-nested
   private-head shape never REACHES the (a) head gate (JLS 6.3 — the
   class header is outside its members' scope; javac's own reading is
   "package Hidden does not exist"); the gate's private arm is
   defense-in-depth for imported-head shapes only (cited by
   WildcardQualifiedNameResolutionTest:1109).
2. The block-local sensor's `@Name` token scan is a hand-rolled
   Java-syntax probe on the javac-first ruling's spirit-border; a
   parse-based occurrence-scope subsumes its shapes by construction —
   owner flag, joins #383's scope.
3. #383's migration-scope enumeration of comment-stripped readers:
   TextLayer16.hasExplicitMappingPath, JavacFrameworkQualifier
   Families.qualifiers, TextLayer18.qualifierNames, the Universe
   extends-header window; method-block comment escapes (the class
   header got the raw threading, the method block did not).
4. The hierarchy-admission rewrite's GREEN gate was RUN-AND-DIFF:
   the 371 wildcard cells rerun, every verdict flip receipted; the
   four deliberate flips were the composition (5023297648), the
   same-file permits-on-ordinary reject (5023133773), the
   permits-bounded implements slice (5023133790), and the
   walkedSources scope (5023133723).
5. The self-nested `@Path(value = @Path("/x"))` shape is a non-cell:
   javac rejects it at compile time for a String-valued Path —
   error-typed input, outside the adapter's compilable-site contract
   (the wrapper-family hygiene receipt).
