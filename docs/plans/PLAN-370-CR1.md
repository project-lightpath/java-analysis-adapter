# PLAN-370-CR1 — CodeRabbit round 1 on PR #370 (issue #353, branch split-s2a)

The bot's round-1 review (CHANGES_REQUESTED, 2 review bodies, 7 inline
threads). Revision 2 — adversarial plan-review folded (86% → target
>90%): accessibility filter on (g)'s type-on-demand flavor, mechanized
canonical-package exclusion, member-only static-on-demand resolution,
ASCII skip charset + three R4 boundary probes, double-ordinal probe,
canonical-vs-canonical receipt, R6 manifestation enumeration. Per the standing loop: both fields restated verbatim as the
spec of record, sibling sweeps, probes, coverage map. Findings are
verified against current code before acting.

## Dispositions at a glance

| # | Thread | Sev | Disposition |
|---|--------|-----|-------------|
| 1 | 5001512315 (IMS:50) | Min | FIX |
| 2 | 5001512333 (MA:286) | Maj | FIX (arbiter-local conjunct (g)) |
| 3 | 5001512340 (MA:298) | Min | RECEIPT (in-tree §7 residual) |
| 4 | 5001512352 (MA:447) | Min | FIX (closes the receipted residual) |
| 5 | 5001512362 (MA:489) | Min | FIX (linear parity scan) |
| 6 | 500151624689 (MA:562) | Min | RECEIPT (decline-direction, cross-slice) |
| 7 | 500151624704 (MA:645) | Min | FIX |

## R1 — 5001512315 (InjectionMemberScanning:50): local-class constructor ordinal

**Issue (verbatim):** "For a local class `Local` in `Outer`, the owner
is `Outer$1Local`. The guard compares the method name with the text
after the last `$`, which is `1Local`. The comparison therefore fails,
and a wildcard-bound constructor such as `@Inject public Local(Widget
value)` is not declined. It can be emitted as a `method` injection
point. For Spring, no later filter removes it. ... Strip the javac
ordinal digits before comparing names. Java identifiers cannot start
with a digit, so this removes only the ordinal."
**Prompt field:** "Update `wildcardAdmitsConstructorShape` ... to strip
leading javac ordinal digits from the owner's simple name before
comparing it with `methodName`. Preserve the `!declared` condition..."

**Verified valid.** The owner rendering `Outer$1Local` (TL16's
localTypeOrdinal) makes the K119 cut miss; a wildcard-admit
constructor-shaped method in a local class mints a METHOD injection on
Spring (false fact — Spring cannot inject a local-class constructor).

**Fix:** strip leading `\d+` from the owner's simple-name segment
(identifiers cannot start with a digit — the strip is rendering
arithmetic, not Java-syntax parsing; the javac-first ruling is
unaffected). **Sibling sweep:** the SAME K119 expression family —
(a) main's REGISTRY path compares `method.name()` with
`file.simpleTypeName()` (the FILE's type, not the owner) — a local
class inside another file region has the same miss, PRE-EXISTING on
main, untouched by this slice's hunks (receipt: main-parity, decline
of a constructor-shaped method never fabricates; the mint is the same
registry mint main had). (b) `ArcVetoScanning.arcConstructorEligible`
does not exist on this tree (S3b #355) — note for that slice. (c)
`$`-in-name renderings (`A$B` simple names) mis-segment for BOTH the
old and new expression — unchanged residual, receipt (JLS-legal
`$`-in-identifier, pre-existing K119 cut class, tracker #302).

**Cell:** k372 — a local class with a wildcard-bound
constructor-shaped method under SPRING_BOOT → DECLINE (mutation:
without the strip, the method mints). **RED-reading note (rev 2):**
if the RED run passes immediately, the fixture failed to mint pre-fix
(a MethodInfo-extraction or owner-rendering bug in the fixture) —
investigate, never read as green. **Probes:** `$1Local`, `$12X`,
nested-local double ordinal `Outer$1Inner$2Deep` (strip yields
`Deep`), digits-only tail.

## R2 — 5001512333 (MintArbitration:286): competing wildcard supplier (MAJOR)

**Issue (verbatim):** "If the file imports both `jakarta.inject.*` and
`foreignmarkers.*`, and a selected `foreignmarkers.Inject` exists,
`canonicalAmbiguity` still returns true. It checks whether any
canonical package is imported. None of the following guards checks the
competing wildcard supplier. This admits an ambiguous annotation as an
injection marker. Java requires a unique declaration for the simple
type name."
**Prompt field:** "Update the shared AnnotationSurfaceWildcard
.canonicalAmbiguity helper to reject admission when type-on-demand or
static-on-demand imports provide an accessible competing declaration
of the marker's simple name. Ignore wildcard imports that cannot
supply that name, and preserve the same ambiguity check for Resource
admission."

**Verified valid, SCOPE ADJUSTED (blast radius).** The bot asks for
the SHARED probe — but that probe feeds the route/condition/profile
value lanes (S1's reviewed surface); changing its semantics here
ripples far beyond this slice's charter. The slice's own precedent is
the other way: the ARBITER adds conjuncts the value-lane probe lacks
((c)/(d)/(e) are arbiter-local for exactly this reason). The fix lands
as arbiter-local conjunct (g) in `wildcardSimpleNameAdmitted` —
covering the injection arbiter AND the Resource binding decision by
the shared-core placement (the prompt's "preserve the same ambiguity
check for Resource admission" holds by construction).

**Semantics:** a NON-canonical on-demand import (type or static form)
whose package/holder can SUPPLY an accessible type of the simple name
→ decline (JLS 6.5.5: two on-demand suppliers of one simple name at a
use site is an ambiguity/compile error — the file does not compile,
bindings unprovable, PLAN-302 :513-521). "Can supply": (i)
type-on-demand `import p.*` — a scanned CU in package `p` declares a
TOP-LEVEL type of the simple name **PUBLIC from the requesting unit
(rev 2, finding 1 — a package-private foreign namesake cannot be
supplied cross-package, JLS 6.5.5.1/6.6.1; same-package namesakes
already decline via (d), so effectively public-only)**; (ii)
static-on-demand `import static p.Holder.*` — the holder (top-level,
in scan) declares an ACCESSIBLE STATIC MEMBER type of the simple name
(the `staticImportableMemberType` machinery reused; **member-only,
rev 2 finding 3 — k202b is the live guard: a holder whose own simple
name equals the marker with NO member type of that name still
ADMITs**). **The candidate set subtracts the canonicalFqns' packages
before any supplier check (rev 2, finding 2 — k222/k230/k202/k202b/
k203b are the named regression guards). RESIDUAL (finding 4):**
canonical-vs-canonical double supply (`jakarta.inject.*` +
`javax.inject.*`) is the same JLS 6.5.5.1 ambiguity class on a
non-compiling file — receipt in the (g) javadoc under the
PLAN-302 :513-521 fail-closed policy, out of the bot's ask. A wildcard whose
package/holder is NOT in the scan cannot be proven to supply — the
open-world residual (the marker stays; receipt, tracker #302 — same
class as the same-package scan-coverage residual). IGNORE wildcard
imports that cannot supply the name (the prompt's own constraint):
a foreign wildcard with no in-scan same-named type does not veto.

**Cell:** k373 — `jakarta.inject.*` + `foreignmarkers.*` + a scanned
`foreignmarkers.Inject` top-level type + simple `@Inject` → DECLINE.
Control arm: `jakarta.inject.*` + `foreignmarkers.*` with NO
same-named type → ADMIT (k222's shape plus an inert extra wildcard).

## R3 — 5001512340 (MintArbitration:298): escape-spelled sibling

**Issue (verbatim):** "The wildcard path admits `@Inject` when no
consulted same-package declaration matches the simple name. The
lookup does not decode Unicode escapes in sibling declarations. ...
The granularity of the decline is a policy choice for the owner."

**RECEIPT (pre-existing, in-tree).** This is PLAN-353 §7's cross-file
unicode-escape blindness residual, receipted in
`wildcardSimpleNameAdmitted`'s javadoc at landing: no decoder exists
ANYWHERE in the scan pipeline (`extractTypeDeclarations` and every
name-resolution consumer are equally blind — a pre-existing tree-wide
condition, not introduced by this slice); the tree-wide decoder
decision is an owner policy question (candidate follow-up under #302,
same class as the scan-coverage residual). The bot's own prompt defers
the granularity to the owner. Reply with the in-tree receipt
citation; escalate to the owner if the bot re-raises.

## R4 — 5001512352 (MintArbitration:447): unterminated import hides a dropped line

**Issue (verbatim):** "When an import has no `;`, the match continues
into the next import and ends at that import's `;`. The combined body
ends in `.*`, so the guard at line 452 skips it. ... The guard must
decline when a relevant import lacks its terminator and its last name
segment is the simple name. Legal multiline imports must still admit."
**Prompt field:** "Update the loose import matcher ... so an
unterminated import cannot consume a following import and hide a
dropped relevant import. Make the arbiter decline when an
unterminated declaration's last name segment is the simple name,
while continuing to admit legal multiline imports."

**Verified valid — the landing receipt (MISSING-SEMICOLON MECHANICS)
called this decline-direction and the bot rejects the receipt for the
RELEVANT case (the #353 fail-closed requirement: a dropped relevant
line is never proof of unshadowed). FIX, and update the receipt
prose in MintArbitration + MalformedImportScanning:57 accordingly.

**Fix:** after the existing loose-matcher loop, a second
LINE-BOUNDED pass over the same masked view:
`(?m)(?<![\p{javaJavaIdentifierPart}])import\s+(?:static\s+)?([^\n;]*[^\s;\n])`
matches every import-start whose line-captured body ends at a
non-`;` char. For each such UNterminated body: skip forward over
whitespace (newlines included); if the next char is `;` it is the
legal cross-line terminator (`import a.B\n;` is legal Java) → no
veto; otherwise the body is UNterminated — if its normalized last
name segment equals the simple name (endsWith `.simpleName` or the
whole body IS `simpleName`), veto. The next import being consumed is
exactly what the line bound prevents. **Sibling sweep:** the
MalformedImportScanning presence arm is already line-bounded (its
residual prose at :57 must be REWRITTEN — the injection guard now
declines the unterminated-relevant shape; the producer path stays
blind, main-parity). **Probes:** unterminated ordinary
(`import a.b.Inject` + newline + `import jakarta.inject.*;`),
unterminated static (the bot's exact repro), legal cross-line
terminator (`import static x.Outer.Inject\n;` — must NOT veto),
keyword-line-only (`import\njakarta.inject.*;` — must not veto),
EOF-truncated body (must veto), unterminated IRRELEVANT body (must
not veto). **Rev 2 (finding 5):** the forward whitespace skip uses
ASCII `\s` semantics ONLY (the thread-4995031244 class —
`Character.isWhitespace` would accept U+2028/U+0085). Added boundary
probes: suffix-overlap (`...XInject` — no veto), empty segment
(`import ..Inject` unterminated — veto, fail-closed), U+2028 before
the terminator (illegal file — veto acceptable, pin the behavior),
dot-preceded left boundary (`foo.import a.B` — matches;
decline-direction, the thread-4995031241 receipt). **Cell:** k374 — the bot's repro shape → DECLINE.

## R5 — 5001512362 (MintArbitration:489): quadratic backslash-run rescan

**Issue (verbatim):** "For a run of `n` backslashes, this loop
performs `n(n-1)/2` backward iterations. ... Track the current run
length or parity during the forward scan. Preserve the existing
odd/even-run and EOF behavior."
**Prompt field:** "...track the current backslash-run length or
parity, replacing the backward rescan at `runStart`; preserve the
existing odd/even-run handling and EOF behavior while keeping
detection linear."

**Verified valid.** The backward `runStart` walk is quadratic on long
backslash runs. **Fix:** forward parity tracking — count consecutive
backslashes as the scan proceeds; when the run ends (current char is
not `\`), the run's parity is (count % 2 == 1); if odd and the char
is `u`, consume the u-run and return true. The plain-escape
step-past (`index = after`) generalizes to `index += run` + 1 (skip
the whole run plus the escape char). **All 20 detector probes must
still pass** (rerun; they pin odd/even, multi-u, truncated/empty hex,
lone-backslash EOF, position 0) plus a NEW timing probe: a 100k
backslash run must complete in bounded time (linear). **Cell:** none
existing pins timing — the timing probe is the receipt (a wall-clock
assertion is not added; the probes measure once per interval per the
S1 lesson).

## R6 — 500151624689 (MintArbitration:562): inherited-member staticness/accessibility

**Issue (verbatim):** "The inherited-name helper checks inheritance
into the holder. It does not check staticness or accessibility from
`requestingFile`. ... Check the inherited declaration's staticness
and accessibility from `requestingFile`. Keep public inherited
annotation types vetoing, and keep field-only imports non-shadowing."

**RECEIPT (decline-direction, cross-slice machinery).** The inherited
arm consults `InheritedMemberNames.inheritedMemberTypeNames` — the
#301 D5 machinery SHARED by canonicalAmbiguity's inherited arm, the
canonical engine, and the ladder; it returns NAME SETS, not
declarations, so an arbiter-local staticness/accessibility recheck
requires declaration-level plumbing through
InheritedSuperclassResolution (shared, outside the slice's hunk
charter). Manifestations (both FALSE-DECLINE — the safe direction):
(i) a non-static inherited member type vetoes a wildcard admit it
cannot shadow; (ii) a protected inherited type cross-package vetoes
likewise; (iii) conjunct (c) (the REQUESTING file's own inherited
members) has the same shape. **Full manifestation enumeration (rev
2, finding 7):** the shared helper also feeds `canonicalAmbiguity`'s
inherited arm and the ladder's per-occurrence drop
(AnnotationSurfaceWildcard :113) — every manifestation is a veto or
a drop, never a mint. No false DEFINITE is reachable (the
over-veto never fabricates). Receipt with tracker #302, named as
candidate follow-up for S2b/#354 (which wires the producer-arm
consults over the same machinery).

## R7 — 500151624704 (MintArbitration:645): enums/records implicitly static

**Issue (verbatim):** "Member enums and records are implicitly
static, even without a `static` token. This fallback recognizes only
interfaces and interface-owned types. With `public enum Inject { A }`
inside `x.Holder`, `import static x.Holder.Inject` imports the
namesake type. The code instead treats the resolved holder as
field-only and admits a wildcard-bound injection point."
**Prompt field:** "Update the implicit-static type check ... to also
recognize member enums and records as static, while continuing to
exclude ordinary non-static member classes."

**Verified valid.** TYPE_DECLARATION renders kinds
`class|interface|record|enum` (SourceMetadataScannerState:150) —
annotation interfaces render `interface` (covered); `enum` and
`record` are the gaps (JLS 8.9, 9.1/16: member enums and records are
implicitly static). **Fix:** the implicit-static fallback becomes
`"interface".equals(kind) || "enum".equals(kind) ||
"record".equals(kind) || enclosingTypeIsInterface(...)`. **Cell:**
k375 — `public enum Inject` member of a cross-package holder +
`import static x.Holder.Inject;` + `jakarta.inject.*` + `@Inject` →
DECLINE (the static import binds the enum type, shadowing the
wildcard).

## Order and gates

R5 → R7 → R1 → R4 → R2 (detector linearization first — its probes
gate everything downstream; then the quick wins; then the Major).
New cells k372-k375 land RED-first where the fix is a bug fix (R1,
R2, R4, R7 each get a RED receipt quoted pre-fix). Gates after every
item (adapter-test zero failures; java-lint zero new findings;
adapter-coverage 85% floor). Pre-push: fresh-eyes subagent over the
round-1 fix batch on the cumulative diff; then push, reply on each
thread with requirement → location → probe → pushed-hash receipts,
>=65s apart, NEVER resolving bot threads, then `@coderabbitai full
review` for the next pass (rev 2, finding 9).

## Coverage map

| Req | Location | Probe/evidence | Result |
|-----|----------|----------------|--------|
| R1 ordinal strip | InjectionMemberScanning.wildcardAdmitsConstructorShape | k372 RED→GREEN; ordinal boundary probes ($1Local, $12X, digits-only) | pending |
| R1 sibling registry-path | (no change; receipt) | main-parity comparison file.simpleTypeName vs owner | fact-cited NA |
| R2 conjunct (g) type-on-demand | MintArbitration.wildcardSimpleNameAdmitted | k373 RED→GREEN | pending |
| R2 conjunct (g) static-on-demand | same | probe: static-wildcard holder with accessible member type → decline | pending |
| R2 inert wildcard ignored | same | k373 control arm ADMITS | pending |
| R2 open-world | javadoc receipt | tracker #302 | fact-cited NA |
| R3 cross-file escapes | (no change; receipt) | PLAN-353 §7 + javadoc | fact-cited NA |
| R4 unterminated veto | MintArbitration.unparsedImportMentions + new line-bounded pass | k374 RED→GREEN; 5 legal/illegal probes | pending |
| R5 linear scan | MintArbitration.unicodeEscapePresent | 20/20 detector probes rerun + 100k-run timing probe | pending |
| R6 inherited over-veto | (no change; receipt) | decline-direction enumeration, tracker #302 | fact-cited NA |
| R7 enum/record kinds | MintArbitration.staticImportableMemberType | k375 RED→GREEN | pending |
| Stale prose from fixes | MintArbitration MISSING-SEMICOLON javadoc; MalformedImportScanning :57 | prose audit | pending |
