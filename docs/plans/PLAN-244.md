# PLAN-244 — Move Java/Maven coordinate evidence into the adapter

Issue: #244. Branch: `issue-244-maven-coordinate-evidence`, based on origin/main
`1b338df3`. Related-but-separate: #245 (LOADER adopts contract fields) — the
consumer/loader side is explicitly OUT of scope here; zero edits to
`AnalysisContextLoader*`, `AnalysisContext` model semantics, or any existing
test. PLAN-244 revision 6 (rev 5 + CodeRabbit CR1–CR12 fold, with
adversarial round-1 F1–F10/D7–D10, round-2 G1–G7/D11–D12, round-3
H1–H6/D13, round-4 K1–K7, and the round-5 verification fold).
Round-4 verified-sound list
retained.

## Problem and boundary

VPE PR #6 (squash-merged 917018f, 2026-12-12) reduced the Go repository to the
language-neutral `AnalysisContext` contract. The pinned Maven runner, the Maven
coordinate resolver protocol, effective-POM canonicalization (XML c14n), and
Maven invocation/replay parsing were deleted from the Go repository — this
issue is the sole tracker for producing that evidence in Java. The Java adapter
must provide a helper surface that VPE prepare can invoke, producing:

- resolved Maven coordinate rows for the runtime classpath,
- artifact SHA-256 fingerprints,
- effective-POM canonicalization/fingerprint,
- Maven invocation fingerprint and active-profile replay metadata,
- pinned/offline Maven execution (offline resolution; decision D2).

Boundary (issue): no Go code in this repo; VPE calls the helper, it does not
embed it; the helper produces evidence, VPE emits and validates the
`AnalysisContext`. Acceptance (owner comment, 2026-12-12T00:36Z): output must
satisfy `docs/analysis-context-dependency-coordinates.md` on VPE main; concrete
(non-wildcard) classpath entries; complete replay metadata; a manifest
fingerprint over the rows; no path-only fallback. Tests must cover success,
missing artifact, fingerprint mismatch, and replay mismatch. Existing
manual-analysis behavior stays intact.

**Round-1 BLOCKER resolution (F1) on "manifest fingerprint over the rows":**
the helper REQUEST carries neither the provenance `dependencyFingerprint`
(base) nor the context `repositoryRoot` that VPE's `coordinateFingerprint`
uses as preimage inputs (`vpe-context.go:157,221,445`;
`vpe-coordinates.go:546-564`), and current VPE main says the adapter "supplies
coordinate rows plus replay evidence" while VPE "constructs the VPE-owned
manifest, validates it, and computes its fingerprint" and a bare manifest "is
not an authoritative emission path and cannot enforce the root-dependent rule".
Therefore the helper does NOT emit a manifest envelope; it emits the recovered
protocol's 10-field response (rows + occurrences + replay), which is the shape
VPE consumes. The manifest-fingerprint ALGORITHM is ported as a pure function
(base and root explicit parameters) with Go-generated golden vectors, so the
Java side owns and proves the definition, and a future protocol extension (the
request gaining base+root fields) can expose it without redesign. If the owner
instead wants the helper to emit the envelope, the request protocol must gain
the two preimage fields — surfaced as an OPEN QUESTION on the PR and in
RESOLUTION-244; the pure-function port makes either answer a small additive
change.

## Preflight facts (verified 2026-12-12, this worktree)

### Contract state on VPE main (commit afa6151)

1. `docs/analysis-context-dependency-coordinates.md` on VPE **main now specifies
   manifest schema `0.2.0`** (updated by VPE PR #18 at 12:21Z — twelve hours
   AFTER the owner comment named `0.1.0`). VPE main code
   (`internal/analysiscontext/coordinates.go`,
   `DependencyCoordinateManifestSchemaVersion = "0.2.0"`; `context.go` decode
   rejects anything else). Row shape is unchanged 0.1.0→0.2.0
   (`classpathEntry`, `groupId`, `artifactId`, `version`, optional
   `classifier`, optional `fingerprint`). Because the helper no longer emits
   any versioned envelope (F1), this discrepancy does NOT block the helper
   output; it is recorded for #245's owner (the LOADER still pins 0.1.0) —
   see D4.
2. Manifest fingerprint definition (VPE `coordinateFingerprint`, ported as a
   pure function): `FingerprintValues(base, per-row: label, groupId,
   artifactId, version, classifier, fingerprint)` where `FingerprintValues`
   writes each string followed by one NUL, `base` = the context's provenance
   `dependencyFingerprint`, and rows are labeled by identity
   (`repo:<repo-relative>` for entries under the context repositoryRoot, else
   `external:<row fingerprint>` — an external row WITHOUT a fingerprint is an
   error), then stable-sorted by (label, coordinate tuple) byte-wise.
3. Replay metadata lives in `build`: `activeMavenProfiles` (must be sorted and
   unique), `mavenProfileActivationSources` (every entry must be `explicit`),
   `mavenInvocationFingerprint` and `effectivePomFingerprint` (lowercase 64-hex
   SHA-256). A Maven-tool context requires ALL replay fields present
   (`validateReplayMetadataPresence`); a non-Maven context must carry none.
4. Classpath occurrences: duplicate classpath entries are preserved and ordered;
   rows bind DISTINCT entries only; duplicate row `classpathEntry` values are
   rejected; wildcard entries are rejected, not expanded.
5. Current VPE main carries NO caller for the helper: the pinned runner was
   deleted inside PR #6 before merge. The Java side now OWNS the helper
   protocol (D5).

### Recovered reference implementations (deleted from the Go repo, recovered
read-only from VPE PR #6 commits — NOT copied into this repo, mirrored only to
ignored scratch)

- `tools/maven-coordinate-resolver/**` at fdf7444b (deleted ad18f45b): the Java
  helper — `Main.java` (1023 lines), 16-field strict request decode, canonical
  JSON stringify (byte-sorted keys), offline Maven Resolver 1.9.25
  runtime-classpath resolution from the seeded repository, artifact SHA-256
  rows with `firstOccurrenceIndex`, occurrence owner-index computation,
  invocation-fingerprint recompute-and-verify, effective-POM canonicalization
  + fingerprint verify, request-remote-repository prohibition and
  POM-declared-repository prohibition (file: under the seeded repo only).
- `analysiscontext/resolver.go` at ad18f45b (deleted 9370670): helper protocol
  — request/response schema (both `0.1.0`), helper version `0.1.0`, resolver
  `1.9.25`, the exact 10-field response (`schemaVersion`, `helperVersion`,
  `helperJarFingerprint`, `resolverVersion`, `effectivePomFingerprint`,
  `mavenInvocationFingerprint`, `activeMavenProfiles`,
  `mavenProfileActivationSources`, `classpathOccurrences`, `rows` — rows carry
  `firstOccurrenceIndex`), row + occurrence validation, canonical JSON,
  invocation-fingerprint preimage rule (fingerprint field emptied;
  activeProfiles sorted byte-wise; mount IDs sorted byte-wise with container
  paths `/external/<index>`).
- `analysiscontext/effective_pom.go` + `internal/c14n11/canonical.go` at
  ad18f45b (deleted 9370670): effective-POM fingerprint = SHA-256 over
  canonical bytes; c14n11-v1 byte rules (below); unstable-absolute-path
  rejection after replacement.
- `analysiscontext/pinned.go` at ad18f45b (deleted 9370670): the Docker pinned
  runner — Go, out of scope here (decision D2).

### Byte-rule divergences found in preflight/review (each pinned by vectors)

**XML c14n.** The deleted Go `c14n11.Canonicalize` and the deleted Java
`canonicalElement` are NOT byte-identical in general:

- Go preserves mixed content in document order; the Java DOM walk appends ALL
  text before ALL child elements.
- Go re-renders XMLSchema-instance attributes as `xsi:<local>` regardless of
  the document prefix; Java keeps the document spelling.
- Go renders NON-XSI namespaced attributes as the bare local name (verified by
  generated vector: `p:attr="v"` → `attr="v"`).
- Go rejects any XML directive and non-whitespace text outside the root.

Decision D1: this repo ports the **Go c14n11-v1 semantics** (the stricter,
order-preserving rules) as the owned byte rule, pins golden vectors, and keeps
the canonicalizer version `project-lightpath/c14n11-v1` unchanged. Golden
vectors are generated by RUNNING the recovered Go code (Go 1.26 on this host;
scratch module outside the tree) so the port is provably bit-equal to the
deleted reference on the probed constructs. Generated during review round 1
(scratch, to be committed as fixtures in RED):

- v1 (xsi:schemaLocation rendered `xsi:…` regardless of spelling; attributes
  byte-sorted; comment dropped; mixed content `text<child></child>after` in
  document order; CDATA counted as text):
  `bc6266a18582d693ca8a1189272139a1ab1f6ce42defcd99e9457c5297fac352`
- v2 (`&#13;` character reference in an attribute value and in text — converges
  in both implementations): 
  `cb8c0a59c03091d9e81f3b8e5c13420ea82bec658e2abea84097949f6bcdd1c3`
- v3 (xmlns declarations dropped; prefixed non-XSI attribute rendered bare;
  sorted after unprefixed): 
  `cb9686422cca4a3bb19b873af326adc835b380b9a9558fe53f5c7472d862dd43`
- v4 (round 2, F15 — the prefix-RENAME path and `xml:*`, neither touched by
  v1–v3: `foo:schemaLocation` with `foo` bound to the XSI NAMESPACE URI
  renders `xsi:schemaLocation`; `xml:space` renders bare `space`; sort is by
  RENDERED name — `plain`, `q`, `space`, `xsi:schemaLocation`):
  `<r><e plain="v" q="1" space="preserve" xsi:schemaLocation="urn:a loc">t</e></r>`
  with SHA-256 `f6ef6efc720ffa991aa20c18034a412d944ecff229dee0095beb5c090248de47`.
  A DOM port that keyed off the document prefix instead of the namespace URI
  would pass v1–v3 and fail v4 — this vector closes that cell.

**F6 — literal line breaks and TAB in attribute values (review round 1,
extended by round 2 F13).** XML 1.0 §3.3.3 attribute-value normalization
converts literal #x9, #xA, #xD to a single space in any conforming Java DOM
parse; Go's `encoding/xml` does not normalize (which is why the Go code
re-normalizes CR/CRLF→LF itself). The COMPLETE divergence set between a
conforming DOM and Go-raw is exactly {TAB, LF, CR} (space is identity on both
sides). Each construct digests differently under a DOM port — probed by
Go-generated vectors and handled fail-closed in Java: `XmlC14n` rejects the
input (coded failure) via a raw-lexical guard — a STATE MACHINE, not a regex
(round-2 design verdict: states CONTENT / COMMENT / PI / CDATA / TAG with
independent single/double-quote substates; `>` exits TAG only outside quotes;
run on the exact string handed to the parser, i.e. AFTER CRLF normalization —
literal CR has already become LF and is still caught) that rejects literal
TAB, CR, and LF inside attribute-value quote regions. Character references
(`&#9;`, `&#13;`, `&#10;`) bypass normalization and converge in both — pinned
convergent by vector v2 (plus a `&#9;` cell). Go-generated fixture: a literal
TAB and LF in attribute values — Go canonicalizes it to SHA-256
`d4e0c230d2ff50a7bf8365fd33754b3a114ae2bb3d6a8e1145ac5bc89faf42f7`; the
Java port REJECTS it with the coded guard. The Go reference ACCEPTS these
constructs while this port rejects them: direction of safety is fail-closed
(AGENTS: no fabricated equivalence); recorded in RESOLUTION-244.

**F16 — duplicate rendered attribute names (round 2).** Go sorts attributes
with an UNSTABLE sort by rendered name; two attributes collapsing to the same
rendered name (`p:attr` + `attr`; probed — Go emits
`<e attr="v" attr="w">t</e>`, malformed canonical XML in an
implementation-determined order). The port REJECTS duplicate rendered
attribute names (coded failure, cell C8) rather than mirroring the unstable
permutation.

**F17 — BOM / encoding declaration (round 2, corrected by round 3 F-3.2).**
Leading U+FEFF: Go's decoder ACCEPTS the BOM — the rejection comes from the
canonicalizer's non-whitespace-text-outside-root rule; the Java port rejects
it at the raw-lexical guard with the same net effect (fix the mechanism
sentence: it is the one-root/text rule, not the decoder). Encoding
declaration: probed — Go accepts the case-insensitive token `utf-8` with no
padding in either quote style (`UTF-8`, `utf-8`, `Utf-8` all canonicalize;
`probed via the recovered c14ngen`), and REJECTS `UTF8`, `utf8`, padded,
`UTF-16`, `ISO-8859-1`; Xerces/DOM would accept the `utf8` alias, so the
lexical guard is load-bearing in BOTH directions and its ACCEPT set is
exactly the case-insensitive `utf-8` token, no padding. Cell family C9.

**Canonical JSON (F2).** The deleted Go `CanonicalJSON` re-encodes strings via
`json.Marshal`, which by default HTML-escapes `<`, `>`, `&` and ALWAYS escapes
U+2028/U+2029; the recovered Java `Json.escapeJson` does neither. The two
references therefore already disagreed on requests containing those
characters. Decision D6 (new): this repo pins the **Java/no-escape rule**
(plain `\"`/`\`/control-char escaping only) as the owned canonical-JSON byte
rule; U+2028/U+2029 pass through raw; W9/I-cell vectors pin it; RESOLUTION-244
must tell any future Go caller to use a custom encoder (`SetEscapeHTML(false)`
is NOT sufficient — U+2028/2029 remain escaped) or the protocol forks.

**F14 — canonical-JSON number rule (round 2, tightened by round 3 F-3.3).**
The three references diverge on numbers: Go re-emits the verbatim token text
(`json.Number.String()` — probe: `-0` renders `-0`); the recovered Java
helper parsed `BigDecimal` and rendered `BigDecimal.toString()` (`"1e2"` →
`"1E+2"`); Jackson loses token text entirely (Double renders `100.0`). The
only numeric slot in a legitimate request is `occurrenceIndex`. Pin the
fail-closed rule: the ACCEPTED token grammar is the canonical nonnegative
integer form **`0|[1-9][0-9]*`** — reject fraction, exponent, any `+`/`-`
sign (`-0` included — a position is never negative and `-0` renders `0` under
`BigInteger.toString()`, a verbatim fork), leading zeros. The accepted set is
then EXACTLY the tokens whose `BigInteger.toString()` equals their text —
verbatim round-trip by construction. **F-3.4 (round 3): generated-step empty
optional containers fork the preimage** — the deleted Go caller marshaled
typed structs whose `omitempty` drops `"properties":{}`/`"argv":[]`, while
map-over-decoded-map keeps them (probe digests differ). Decode REJECTS empty
optional containers in generated steps (fail-closed), and the D5 ledger tells
future Go callers to build request JSON from generic maps, never the omitempty
structs.

### Existing adapter state

- `AnalysisContext.DependencyCoordinateManifest` / entries model
  (`SUPPORTED_SCHEMA_VERSION = "0.1.0"`) and
  `DependencyCoordinateManifestValidator` are the CONSUMER side (#245's).
  Sequencing note (F11): this change does not modify the consumer, so the
  repo keeps decoding 0.1.0 contexts regardless of #244; the 0.1.0→0.2.0
  envelope bump is #245's call, flagged there.
- `SerializedDependencyCoordinateHandoffTest` (774 lines) exercises the
  consumer model; untouched.
- `ManualAnalysisMain` is the manual CLI; untouched. Acceptance "manual
  analysis intact" = the full `make adapter-test` suite stays green (it
  contains `ManualAnalysisAdvisoryTest` etc.).
- Jackson (`jackson-databind`) is an existing runtime dep; the loader's strict
  MAPPER pattern (`STRICT_DUPLICATE_DETECTION`, `FAIL_ON_TRAILING_TOKENS`) is
  the house style for strict decode.
- Flat single package `com.projectlightpath.analysis.java`; coverage lane
  excludes only `ManualAnalysisMain.class`; JaCoCo line floor 0.85 bundle-wide.

### Dependency-set probe (run 2026-12-12, repo's pinned Maven 3.9.11)

Runtime deps `maven-resolver-{api,util,impl,connector-basic,transport-file}`
1.9.25 resolve to exactly **7 jars**: those five plus
`maven-resolver-spi` and `maven-resolver-named-locks` 1.9.25 and
`slf4j-api` 1.7.36 (transitive via impl). No HTTP transporter, no embedder,
no model-builder, no xmlsec. `MavenRepositorySystemUtils` lives in
`maven-resolver-impl` (verified by the resolved classpath and the recovered
import). Dropping `maven-resolver-transport-http` is behavior-safe: the
recovered helper registered the HTTP transporter but the remote list is
hard-empty and remotes are rejected before any resolver machinery exists.

## Design

### New classes (all in `com.projectlightpath.analysis.java`, PMD-sized)

1. `MavenEvidenceWire` — helper protocol constants: request/response schema
   `0.1.0`, helper version `0.1.0`, resolver version `1.9.25`, canonicalizer
   version `project-lightpath/c14n11-v1`, the **16-field** request set (exact
   match to the recovered protocol — count verified against
   `Main.java:72-77` and `resolver.go:23-40`), the **10-field** response set
   and row shape (row adds `firstOccurrenceIndex`), occurrence keys,
   generated-step rules.
2. `MavenEvidenceJson` — strict JSON→`Map<String,Object>` decode (Jackson
   strict mapper with `USE_BIG_INTEGER_FOR_INTS` so plain integer tokens
   survive as `BigInteger`, plus explicit field-kind validation: strings
   nonblank, integer occurrence indices exactly per F14's plain-decimal rule,
   arrays of nonblank strings, scalar-string maps with nonblank keys,
   no unknown/missing fields, no nulls) and canonical JSON stringify per D6
   and F14 (byte-sorted object keys via UTF-8 byte comparison;
   Java-reference escaping — `"`/`\`/control chars only, NO HTML escaping,
   U+2028/U+2029 raw; integers via `BigInteger.toString()`). Duplicate-key
   and trailing-token rejection ride the strict mapper.
3. `MavenInvocationFingerprint` — preimage rule: canonical stringify of the
   request object with `mavenInvocationFingerprint` forced to `""`; also
   validates that the request's `activeProfiles` are sorted+unique byte-wise
   and `mountMap` is sorted by ID with container paths exactly
   `/external/<index>`. Golden vector generated by running the recovered Go
   `MavenInvocationFingerprintFor` in the scratch module (request fixture free
   of `<`,`>`,`&`,U+2028/29 so both encoders agree) — committed fixture; a
   second vector documents the D6 divergence for a request containing `<`.
4. `XmlC14n` — c14n11-v1 port over a namespace-aware, secure DocumentBuilder
   (disallow-doctype-decl, no external entities, XInclude off): local names,
   xmlns declarations dropped, XSI-namespace attributes rendered
   `xsi:<local>`, NON-XSI namespaced attributes rendered as bare local names,
   attributes byte-sorted, CRLF/CR→LF normalization, document-order children
   (elements + non-whitespace text, CDATA counted as text), one root
   required, comments/PIs/directives excluded, `& < > "` escaping, plus the
   F6 fail-closed raw-lexical guard for literal line breaks inside attribute
   values. Golden vectors v1–v3 (above) committed as fixtures.
5. `EffectivePomCanonicalizer` — effective-POM → canonical bytes: read,
   CRLF/CR→LF, replace seeded-repository spelling with `${seeded-repository}`,
   workspace dir (project POM parent) with `${workspace}`, project POM
   spelling with `${workspace}/pom.xml` (in that order), then `XmlC14n`; then
   reject unstable absolute paths (ported pattern
   `(?:^|[\x20\t\r\n="'(])/[A-Za-z0-9._-]+(?:/[A-Za-z0-9._-]+)+`); fingerprint
   = SHA-256 of the canonical bytes; verify against the request's
   `effectivePomFingerprint` (mismatch = coded failure). The replacements are
   plain substring replacement, exactly as both references — but the two
   references replace DIFFERENT spellings (F18, round 2): `Main.java`
   replaced RAW request strings, Go replaced `Clean`/`ToSlash`-NORMALIZED
   spellings. The port follows the GO semantics (normalized, forward-slash
   spellings), per D1's rule of preferring the stricter reference; recorded
   in D5's ledger. Prefix-overlap behavior (a seeded path that is a strict
   prefix of a longer differing path) is PINNED by a boundary cell, not
   "fixed" (any residual corruption is caught by the unstable-path rejection
   downstream in the common case and documented as a residual).
6. `MavenProjectPoms` — secure namespace-aware POM reader; direct +
   active-profile dependency extraction (scope default `compile`); file-only
   repository validation for POM-DECLARED repositories (any declared URL must
   be `file:` under the seeded repository; `http:`/`https:` rejected BEFORE
   any resolver machinery is constructed).
7. `SeededRuntimeResolver` — offline Maven Resolver runtime resolution:
   `session.setOffline(true)`, `ignoreArtifactDescriptorRepositories(true)`,
   update policy NEVER, checksum policy FAIL, local repository manager over
   the seeded repository, remote list EMPTY, file transport only; runtime
   classpath filter (`JavaScopes.RUNTIME`); every unresolved artifact or
   resolution exception → coded `missing_seeded_artifact` failure (no
   silent skip). Defensive GAV guards on coordinates entering row building
   (groupId/artifactId/version/classifier must be nonblank and
   path-component-safe; an empty groupId path component — e.g. a leading dot —
   is rejected fail-closed rather than silently resolved to a `//`-joined
   artifact path; reference trusted resolver output, this guard is a
   documented additive deviation, F10).
8. `MavenArtifactDigests` — lowercase-hex SHA-256 of artifact files
   (NOFOLLOW open, regular-file check).
9. `MavenEvidenceRows` — occurrence loop with the recovered semantics:
   position-stable occurrence indices; concrete paths (wildcard → coded
   failure); **F-3.1 (round 3) spelling rule: decode admits an
   `orderedClasspathOccurrences[].classpathEntry` only if it is SELF-CANONICAL
   — `normalize(entry).equals(entry)` (absolute, no `.`/`..`/redundant
   components, no trailing separator, no backslash on POSIX) — and the
   response occurrences and rows ECHO THE REQUEST SPELLING VERBATIM;
   normalization exists only for coordinate lookup and the self-canonical
   admission check. Response == request by construction, so VPE's
   string-equality occurrence validation (`validateClasspathOccurrences`)
   trivially holds, and two distinct spellings can never merge into one row.
   The reference's `replace('\\','/')` is a Windows artifact — a POSIX entry
   containing a backslash is a legal filename and is REJECTED by the
   self-canonical check instead of silently mangled**; missing coordinate →
   coded `classpath_coordinate_mismatch`; first-occurrence owner tracking
   (`putIfAbsent`, row created on first sighting with the first index —
   exactly `Main.java:117-135`); duplicates in the classpath preserved as
   occurrences but bound by one row; rows byte-sorted by path AFTER the walk;
   response occurrence list unsorted (classpath order); rows carry
   `firstOccurrenceIndex`.
10. `MavenEvidenceService` — orchestration (`resolve(request)`) in the
    REFERENCE validation order (F9, completed by round 3 F-3.5 — the exact
    chain, each step coded and fail-closed): decode → REQUEST-remote
    validation (F5) → invocation-fingerprint verify (replay mismatch) →
    effective-POM canonicalize + verify (fingerprint mismatch) → read project
    POM + POM-DECLARED-repository validation (`validateProjectRepositories`,
    still BEFORE any resolver machinery is constructed — S2's "before
    construction" pin now has a POSITION in the chain) → offline runtime
    resolution (missing artifact) → rows/artifact digests → response
    (10-field set: identity fields echoed, `helperJarFingerprint` COMPUTED,
    `activeMavenProfiles` echoed, `mavenProfileActivationSources` = every
    active profile → `"explicit"`, occurrences VERBATIM (F-3.1), rows). All
    failures are coded, fail-closed exceptions (`MavenEvidenceFailure` with a
    stable code and message); NOTHING is skipped silently (AGENTS: incomplete
    scan visibility — the helper fails the whole invocation instead of
    emitting partial evidence).
11. `DependencyCoordinateFingerprints` (F1 rescoping) — a PURE static port of
    VPE's `coordinateFingerprint`: inputs are the base fingerprint
    (`String`), the rows, and the context root (`Path`), all explicit
    parameters; identity labels `repo:<relative>` (root-relative, slash
    separators) / `external:<row fingerprint>`; external rows without a
    fingerprint rejected; no envelope emission, no I/O. Callers: tests and
    any future protocol extension. Golden vector generated by a scratch Go
    run of the recovered VPE algorithm, committed as fixture (already
    produced: `559eac410c98062f5940b3955165878059e9806eb4306a4b9cc39d42522336c7`
    for the two-external-row fixture defined in RESOLUTION-244's vector
    appendix).
12. `MavenEvidenceMain` — thin CLI (`--request=<path> --response=<path>` in
    the house `--name=value` form — a deliberate D5 protocol-ownership change
    from the recovered `--request <path>` form, recorded in RESOLUTION-244),
    mirroring `ManualAnalysisMain`'s `run()` testable-main pattern (no
    process-level exit in `run`; atomic response write). No fixed
    `/out`,`/evidence` admission (decision D3).

### pom.xml

Add the five runtime dependencies from the probe (versions as properties,
`1.9.25` pinned — RESOLVER_VERSION was pinned on both deleted sides). Gate
consequences run in GREEN: `make supply-chain-scan`, `make license-inventory`
(+ `make license-inventory-write`, committed THIRD-PARTY-NOTICES diff).

### Decisions of record (to be restated in RESOLUTION-244)

- **D1 — canonical XML byte rules**: port Go c14n11-v1 semantics; golden
  vectors v1–v3 prove bit equality; the deleted Java DOM-walk variant
  (mixed-content reordering, document-spelling xsi attributes) is rejected as
  weaker.
- **D2 — "pinned/offline Maven execution"**: satisfied by the helper's
  OFFLINE resolution contract (offline session, empty remote list,
  file-transport-only, seeded-repository confinement, checksum FAIL). The
  DELETED Docker pinned runner is NOT re-implemented: VPE main is
  contract-only, has no runner to consume one, and the issue marks the item
  "if still required". Recorded as a residual with the owner.
- **D3 — path admission**: hardcoded container roots
  (`/workspace`, `/seeded-repo`, `/out`, `/evidence`) are NOT kept: the
  pinned container that guaranteed those mounts no longer exists, and
  hardcoded `/`-roots make the helper untestable on the host lanes. The
  request keeps container paths as DATA; admission is: absolute, concrete
  (no `*`), non-symlink wherever the filesystem is inspected.
- **D4 — manifest schema version**: NOT emitted by the helper (see F1
  resolution); the 0.1.0 (issue comment) → 0.2.0 (VPE main) envelope movement
  is #245's consumer-side concern, flagged for the owner there. The row and
  replay field shapes are identical under both.
- **D5 — protocol ownership**: the helper protocol (request/response schema
  `0.1.0`) is now owned by THIS repository. The canonical-JSON,
  invocation-fingerprint, and c14n byte rules are pinned here by committed
  vector tests so any future Go caller can align. Recorded protocol changes
  vs the deleted reference (the reconcile ledger — F19, round 2; every entry
  is fail-closed): CLI argument form (`--request=<path>` house style, was
  `--request <path>`); the helper-JAR fingerprint fallback constant renamed
  to `sha256("java-analysis-adapter-maven-evidence-0.1.0")` (the old constant
  names the deleted VRE-side artifact); D6 (no-escape canonical JSON);
  F6/F13 (attribute-value literal TAB/CR/LF rejected — Go accepted); F14
  (plain-decimal-integer-only numbers — the recovered helper tolerated
  exponent tokens); F16 (duplicate rendered attribute names rejected);
  F17 (BOM and non-`utf-8`-token declarations rejected; BOM mechanism =
  one-root/text rule, not the decoder — corrected F-3.2); F18 (replacement
  spellings normalized, Go semantics — the recovered helper replaced raw
  spellings); **F-3.1 (self-canonical classpath spelling admission +
  verbatim echo — the reference's backslash rewriting and silent merges are
  gone); F-3.3 (`0|[1-9][0-9]*` integer token grammar — `-0` and signed
  tokens rejected); F-3.4 (empty optional generated-step containers
  rejected)**; unstable-absolute-path rejection EXISTS ONLY IN GO — the
  recovered Java helper lacked it, and the port keeps it (additive here);
  W11 mountMap shape validation (sorted-by-ID, `/external/<index>`) is
  ADDITIVE — the recovered helper validated no mountMap elements; R7
  relative-entry rejection is STRICTER — the recovered helper
  CWD-absolutized relative entries (practical outcome equivalent: the
  coordinate lookup then missed), the port rejects them. **Future Go
  callers must build request JSON from generic maps, never the omitempty
  structs (F-3.4), and must use a custom no-escape encoder (D6).**
- **D6 — canonical JSON bytes**: Java/no-escape rule pinned (see divergence
  section above); future Go callers need a custom encoder.

### Blast radius

- New runtime dependencies change `make supply-chain-scan` and license
  inventory inputs. Both gates run in GREEN; failures block. Probe shows a
  7-jar surface.
- Coverage denominator grows (new classes in the default lane; no SootUp
  scene constructed by any new test → no `sootup` tag, no 6 GB lane).
- No existing production class, test, fixture, or diagnostic is modified:
  consumer/loader surface is #245's. `ManualAnalysisMain` untouched.
- `ServiceLoaderDescriptorScanner.isUnique` blast radius (AGENTS) is NOT
  involved: the helper is not part of the adapter scan pipeline and emits no
  scan diagnostics; it is a separate evidence surface with fail-closed coded
  errors.
- The consumer side (0.1.0) is untouched by design (F11): #244's output is
  rows/replay evidence, not a versioned context envelope.

## TDD cells (RED first; NEW files only; zero edits to existing tests)

`MavenEvidenceJsonTest` (wire):
- W1 parse→stringify round trip preserves scalars/arrays/maps; W2 canonical
  key ordering is UTF-8 BYTE order (cell with non-ASCII keys where UTF-16
  code-unit order differs — kills a `String.compareTo` regression); W3
  duplicate JSON key rejected; W4 trailing tokens rejected; W5 unknown /
  missing request fields rejected by name (16-field exact set); **W5b
  occurrence-object key set is exactly {classpathEntry, occurrenceIndex} — a
  response-shaped request carrying `ownerIndex` is rejected (F-3.7)**; W6
  nulls for required fields rejected; **W7 F14/F-3.3 numeric cells:
  `occurrenceIndex` given `1e2`, `1.0`, `+1`, `-1`, `-0`, `01` each rejected
  by name; a plain integer round trips verbatim through canonical stringify
  (`BigInteger.toString()` equals token text by construction)**; W8 pins
  canonical bytes' SHA-256 (committed fixture); W9 D6 escaping: control
  chars, `"`/`\`, NO HTML escaping of `<`,`>`,`&` (pins the owned rule — the
  Go reference's default `json.Marshal` behavior is the documented
  divergence), U+2028/U+2029 raw; **W9b blank map keys rejected
  (properties/step-properties) — carried from the recovered helper's
  `scalarMap` blank-key check (F21)**.
- **W10 generated steps (F8, extended by F-3.4 and round 4)**: kind not in
  `maven`/`non_maven` rejected; maven step with `argv` or `tool` rejected;
  maven step `goal` must match the GOAL token pattern; maven-step optional
  `properties` scalar-validated AND NON-EMPTY when present (empty optional
  containers rejected — preimage fork vs the omitempty struct reference);
  **EMPTY `outputRoots` rejected for the same preimage-fork reason (round 4;
  the round-3 wire probe itself carries `"outputRoots":[]` and the
  omitempty fork applies identically)**; non_maven step with `tool` not in
  `javac`/`jar`/`copy` rejected; non_maven step without `argv`, with an
  EMPTY `argv`, or with `goal` rejected; unknown step key rejected;
  **`id`/`required` are admitted untyped, exactly as the recovered
  reference validated none of them (their bytes enter the preimage via
  stringify either way — round 4 choice)**.
- **W11 mountMap (F5/I5)**: not sorted by ID byte-wise, or containerPath not
  exactly `/external/<index>` → rejected.

`MavenInvocationFingerprintTest`:
- I1 SUCCESS: canonical request → **Go-reference golden fixture** (generated
  by running the recovered `MavenInvocationFingerprintFor` in scratch; the
  fixture and its digest
  `1a03e7e931bc8dfc6e1756b7279839bc406f345364dbf6d0c687748f9fd9b1ea` are
  pinned here for tamper evidence, F20);
- I2 REPLAY MISMATCH: tampered fingerprint → coded failure naming both
  values; I3 preimage excludes the fingerprint field (changing ONLY it does
  not change the digest); I4 non-sorted/duplicate profiles rejected; I5
  covered by W11; **I6 D6 divergence cell: a request containing `<` produces
  a digest DIFFERENT from the Go encoder's — the Go-comparison value is
  computed INLINE in the test by HTML-escaping the canonical form and
  hashing it (no committed Go fixture needed; round 4 closure)**.

`XmlC14nTest` (c14n11-v1 port):
- C1 golden vectors v1–v4 (committed fixtures with the digests above; v4 —
  round 2, F15 — pins the XSI-namespace-URI rename and bare `xml:*` rendering
  that v1–v3 leave untouched);
  **C1b the F6/F13 attribute-literal-TAB/LF/CR vectors: Go canonicalizes the
  fixture (committed, digest
  `d4e0c230d2ff50a7bf8365fd33754b3a114ae2bb3d6a8e1145ac5bc89faf42f7`), the
  Java port REJECTS it with the coded raw-lexical guard — TAB arm covered**;
  C2 xmlns declarations omitted; C3 comments/PIs/DOCTYPE excluded or
  rejected; C4 `&#9;`/`&#13;`/`&#10;` character references converge and
  literal-CR text normalizes; C5 non-whitespace text outside root rejected;
  C6 multiple roots/trailing garbage rejected; C7 CDATA counted as text
  (golden v1); **C8 F16: duplicate rendered attribute names
  (`p:attr` + `attr`, and an `xml:space` + `space` pair) rejected**;
  **C9 F-3.2 encoding-declaration family: accept `UTF-8`/`utf-8`/`Utf-8` in
  either quote style; reject `UTF8`, `utf8`, padded, `UTF-16`, `ISO-8859-1`;
  leading BOM rejected**;
  **C10 F-3.6 raw-lexical scanner boundary family (Go oracle outputs
  captured in round-3 probes; accept unless noted): empty/zero-root document
  (reject); lone `<` and `<r` at EOF (reject); unterminated attribute quote
  at EOF (reject); `>` inside quotes `<r a="1 > 0">` (ACCEPT — pins the
  `>`-exits-TAG-only-outside-quotes rule); quote mixing `a="it's"
  b='say "hi"'` (accept); comment containing `>` and quotes (accept),
  unterminated comment (reject); CDATA containing `>`/quotes/`]` (accept),
  unterminated CDATA (reject); PI containing `>` (accept); TAB in ELEMENT
  TEXT (ACCEPT — pins that the guard rejects TAB only inside quote regions;
  a total-TAB-rejecting implementation passes every other vector and breaks
  real POMs); single-quoted XML declaration (accept)**.

`EffectivePomCanonicalizerTest`:
- E1 SUCCESS → pinned fingerprint; E2 seeded-repo/workspace/pom replacements
  applied in order, over NORMALIZED forward-slash spellings (F18 — a request
  spelling with a trailing slash or doubled separator still matches the
  cleaned form, Go semantics); E2-occurrence-overlap probe: a path that is
  both workspace and seeded-repo spelled one way; **E2b F10 prefix-overlap
  boundary: a seeded-repo path that is a strict prefix of a longer differing
  path — plain-substring replacement semantics pinned exactly (documented
  corruption), not normalized away; E2c single-character path component
  cell**; E3 UNSTABLE PATH: a leftover host absolute path → coded failure;
  E4 FINGERPRINT MISMATCH: wrong request fingerprint → coded failure; E5
  CRLF-only effective POM equals LF twin's digest.

`MavenEvidenceRowsTest` (with a small seeded test repository fixture builder
in-test, port of the recovered `MainTest` harness):
- R1 SUCCESS: direct + transitive + classifier artifacts resolved,
  test/provided excluded; R2 rows cover every DISTINCT classpath entry with
  correct coordinates, 64-hex digests, AND `firstOccurrenceIndex` pointing at
  the first occurrence; R3 duplicate classpath occurrences preserved in the
  occurrences list with ownerIndex = first occurrence, one row per distinct
  entry; R4 MISSING ARTIFACT (`missing_seeded_artifact`); R5 classpath entry
  not a resolved artifact (`classpath_coordinate_mismatch`); R6 wildcard
  entry rejected; R7 relative entry rejected; R8 occurrence index not
  position-stable rejected; **R7b F-3.1 spelling cells: a non-self-canonical
  entry (`…/./x.jar`, a `..` component, a trailing separator, a POSIX
  backslash) rejected by name; the response echoes the request spelling
  VERBATIM (also pinned in X1 and R2)**; **R9 F10: a coordinate with an empty
  groupId path component (leading-dot groupId) is rejected fail-closed by the
  defensive GAV guard**.

`SeededRuntimeResolverTest`:
- S1 runtime-scope transitives included, test/provided/system excluded;
  S2 offline: a POM declaring an `https:` repository is rejected BEFORE any
  resolver construction AND AFTER the effective-POM verify (`remote_repository_forbidden`,
  F-3.5 ordering cell: a POM with an `https:` repository AND a tampered
  invocation fingerprint reports `invocation_fingerprint_mismatch` first);
  S3 `file:` repository
  outside the seeded repository rejected; S4 unresolved artifact → coded
  failure (no partial row set); **S5 request-declared remote repository
  cells (F5): blank; `http:`; `https:`; non-`file:` scheme; `file:` escaping
  the seeded repository — each → `remote_repository_forbidden`, validated
  BEFORE the invocation fingerprint (reference order, F9 — a multi-defect
  request with BOTH a forbidden remote and a bad fingerprint reports the
  remote, pinned).**

`DependencyCoordinateFingerprintsTest` (pure function, F1 rescope):
- M2 golden vector (Go-generated, digest above): fixture defined INLINE here
  (F20) — base `1111…1` (64 ones), two rows: (com.example, direct, 1.0.0,
  empty classifier, fingerprint `2222…2` (64 twos), external label
  `external:2222…2`) and (com.example, transitive, 1.0.0, empty classifier,
  fingerprint `3333…3` (64 threes), external label `external:3333…3`) →
  manifest fingerprint
  `559eac410c98062f5940b3955165878059e9806eb4306a4b9cc39d42522336c7`;
  M-label rules: `repo:<relative>` labels use slash-separated root-relative
  paths; an external row without a fingerprint is rejected; ordering is
  (label, tuple) byte-wise (cell with rows supplied out of order).

`MavenEvidenceServiceTest` (end-to-end cells demanded by the issue):
- X1 SUCCESS (full happy path over the seeded fixture: 10-field response with
  rows + digests + occurrences + `firstOccurrenceIndex` + replay fields,
  activation sources all `explicit`, `helperJarFingerprint` computed); X2
  MISSING ARTIFACT → `missing_seeded_artifact`; X3 FINGERPRINT MISMATCH
  (tampered effective-POM bytes) → `effective_pom_fingerprint_mismatch`; X4
  REPLAY MISMATCH (tampered invocation fingerprint) →
  `invocation_fingerprint_mismatch`; X5 unsupported schema/helper version
  rejected; X6 canonical-JSON request with shuffled keys → accepted (decode
  is order-insensitive, fingerprint over canonical form).

`MavenEvidenceMainTest`: CLI `--name=value` parsing success/rejection
(required, unknown, duplicate — #97/#108 house fail-loud pattern), `run()`
writes the response atomically.

## Commit sequence (TDD)

1. `PLAN_244` — this document (documentation commit; rev 6 folds review
   rounds 1–4 plus the post-CodeRabbit fold rounds 1–4 F/G/H/K and the
   round-5 verification pass).
2. `RED_244` — all test classes above + pom dependency additions
   (behavior-neutral compile inputs; the recovered helper is NOT copied) +
   committed golden fixtures (c14n v1–v4, the F6/F13 TAB/LF rejection
   fixture with its Go digest, the Go invocation-fingerprint fixture with
   digest `1a03e7e9…`, and the M2 fingerprint golden fixture) + minimal
   compile stubs if needed to satisfy javac, documented in the message.
   Tests failing red for the right reason. **F21 implementation note (round 2,
   extended by round 3 F-3.8): the
   production code is written FRESH in house idioms, not translated from
   the recovered `Main.java` — no `catch (Exception)` (required PMD rule;
   the recovered top-level and helper-fingerprint-fallback catches are
   unportable: use a narrow multi-catch per the `ManualAnalysisMain`
   pattern, and the fallback catch must contain a return);
   NO wide request record (the recovered 15-component `Request` record
   trips `ExcessiveParameterList` min 8 — model the request as the decoded
   map plus typed accessor methods);
   no dead recursive walk; the raw-lexical guard decomposed into per-state
   methods up front (CognitiveComplexity ceiling 20, reportLevel config
   `config/pmd-production.xml:16-19`).**
3. `GREEN_244` — the implementation, one commit. Message states: new runtime
   dependencies (7-jar probe surface), no scan-diagnostic blast radius
   (helper is outside the scan pipeline), decisions D1–D13, F1 rescoping.
   Gates: `make adapter-test` (zero failures), `make java-lint` (zero
   findings), `make adapter-coverage` (floor met), `make supply-chain-scan`,
   `make license-inventory` + `make license-inventory-write` + committed
   THIRD-PARTY-NOTICES diff.
4. `REFACTOR_244` — only if PMD forces placement; behavior-identical; own
   commit.
5. `REVIEW_244_<n>` per adversarial review rounds (fold before EVIDENCE).
6. `EVIDENCE_244` — gate receipts (adapter-test, java-lint, coverage floor,
   supply-chain, license inventory).
7. `docs/resolutions/RESOLUTION-244.md` — decisions D1–D13 (fold ledger per
   the K6 list), the F1 open
   question for the owner (envelope vs rows+pure-function), residuals (D2
   pinned-runner reintroduction, F6 fail-closed vs reference acceptance, D6
   Go-caller alignment, prefix-overlap replacement residual), boundary with
   #245.
8. Push, open PR against main referencing #244, post `@coderabbitai full
   review`, monitor pipeline + comments, disposition findings.

## Residuals (record in RESOLUTION-244)

- Pinned Docker runner not re-implemented (D2).
- F1 open question: owner may want the helper to emit the manifest
  fingerprint; that requires two new request fields (base + root) — pure
  function is ready either way.
- F6: literal line breaks in attribute values are REJECTED here, ACCEPTED by
  the deleted Go reference (divergent capability, fail-closed direction).
- D6: future Go callers need a custom canonical-JSON encoder
  (`SetEscapeHTML(false)` insufficient for U+2028/2029).
- Plain-substring replacement prefix-overlap (F10) kept as reference
  behavior, pinned by cell; common-case safety net is the unstable-path
  rejection.
- Directory classpath entries: runtime resolution produces JAR artifacts
  only; the VPE 0.2.0 contract's tree-digest directory rows are supported by
  the label rules in the pure fingerprint port, but the helper never EMITS
  directory rows. Recorded, not implemented (no caller need identified).

## Review gates

- Adversarial plan review BEFORE RED — round 1 done (findings 1–12 folded);
  loop with FRESH reviewers until no new addressable findings.
- Adversarial full-implementation review AFTER EVIDENCE with a fresh
  subagent — loop until no new addressable findings.
- `@coderabbitai full review` on the PR; monitor + disposition.

Confidence: **0.93** (up from 0.92): round 3 found no blocker and no
architectural defect; its four majors (F-3.1 spelling rule, F-3.2 encoding
token accept-set, F-3.3 `-0` token, F-3.4 empty-container preimage fork)
are all fenced now — each previously allowed a fingerprint fork or a
wrongly-rejected legitimate input, i.e. the primary bug class, and each is
closed by a grammar rule plus cells, with Go-oracle probe outputs already
captured.

# REV 6 — Post-CodeRabbit fold (CR1–CR12)

The PR-level `@coderabbitai full review` (review 6315806464, 2026-12-12)
returned 12 actionable comments: 3 Major, 9 Minor. Every finding was
triaged against the worktree and PROBED where reasoning alone could not
settle it (probe class W13Probe, this worktree, JDK default + pinned
Jackson 2.23.0; heavy-lane receipt `cbffecf6`). None is a duplicate of an
earlier round. All 12 are ADOPTED; disposition table and design below.

## Dispositions (all adopted; facts verified, not trusted)

| # | sev | file | finding (verified) | fix |
|---|-----|------|--------------------|----|
| CR1 | Minor | EffectivePomCanonicalizer | UNSTABLE_PATH misses `>`-preceded element text (`<directory>/opt/build</directory>`) and single-segment `/opt` | see D7 |
| CR2 | Minor | EffectivePomCanonicalizer | `admit()` checks one spelling, `read()` follows the NORMALIZED path — a symlinked ancestor makes the fingerprinted file differ from the admitted file | see D8 |
| CR3 | Minor | MavenEvidenceFields | `List.copyOf` NPEs uncoded on `[null]` (PROBED: NullPointerException, no code) | `array()` rejects null ELEMENTS with `invalid_request_field` before the copy |
| CR4 | Minor | MavenEvidenceJson | lone surrogates admitted (PROBED: parses OK); UTF-8 byte `3f` makes `"\uD800"` fingerprint-collide with `"?"` | both string branches reject unpaired surrogates with a CODED error naming the field; valid pairs unchanged |
| CR5 | Minor | MavenEvidenceMain | failed publication leaves `*.tmp-<pid>` sibling (no try/finally, no deleteIfExists) | try/finally `deleteIfExists` on every failure path; cell: response path = directory leaves no tmp |
| CR6 | Minor | MavenEvidenceSteps | `properties: {}` on a non_maven step bypasses the F-3.4 empty-container check (preimage fork vs omitted) | empty-container check shared by BOTH kinds; absent properties stays valid; cell: non_maven + `properties:{}` → `invalid_generated_step` |
| CR7 | Major | MavenProjectPoms | dependency `<exclusions>` discarded — jailed-seeded repo then falsely fails `missing_seeded_artifact` | exclusions carried from the effective model into the resolver `Dependency` (1.9.25 `Exclusion`; wildcards preserved) |
| CR8 | Major | MavenProjectPoms | dependency extraction reads the RAW POM: versions from `dependencyManagement`, parent inheritance, and `${property}` interpolation are silently dropped → false `classpath_coordinate_mismatch` (the wrong-rejection form of the primary bug class) | see D9 |
| CR9 | Minor | SeededRuntimeResolver | dependency `<type>` dropped (`test-jar` must select classifier `tests` per Maven 3.9.11 artifact handlers) | type resolved through the resolver session's `ArtifactTypeRegistry` (Maven default mappings); explicit classifier overrides; cells both directions |
| CR10 | Major | MavenEvidenceJsonTest | W13's assertion passes for the WRONG reason: PROBED, the mutated JSON dies in the lexical number-grammar guard (`settingsPath: number tokens must match 0|[1-9][0-9]*, was -e`), not the Go-blankness check; the positive arm leaves nonblank text so neither blankness rule is discriminated | W13 rebuilt: settingsPath JSON value replaced WHOLESALE with NBSP-alone (expect `invalid_request_field` AND message mentions blankness) and with `\u001F`-alone (parses) |
| CR11 | Minor | MavenEvidenceJsonTest | empty-outputRoots cell masked: `mavenStep` appends a second `outputRoots` so `duplicate_json_key` fires instead of the W10 empty-array check | a raw-step helper builds a step with EXACTLY ONE `outputRoots: []`; assert `invalid_generated_step` |
| CR12 | Minor | MavenEvidenceRequests | fixture paths interpolated unescaped; a tmpdir containing `"` builds invalid JSON | `jsonEscape` helper applied to every interpolated path (fixture class only); members ordered as before |

## New decisions beyond rev 5 (numbered past D6)

**D7 — unstable-path detection over canonical XML (CR1).** The delimiter
set gains `>` (element-text position; `"`/`'` attribute positions were
already covered) and the path requires ≥1 segment (single `/opt`)
instead of ≥2. False-positive arms probed in cells: self-closing `/>`
(no segment chars after the delimiter `/`), URLs in attribute/text
(`http://x` — the `//` is not delimiter-led), and placeholder text. The
check still runs on the CANONICAL bytes after replacement (D5 ledger:
beyond-reference hardening — the reference regex had the same `>` gap; a
`<directory>/opt/build</directory>` cell RED-first proves the gap, the
new pattern + negative arms hold the line).

**D8 — admit == read (CR2).** `admit()` REJECTS non-canonical spellings
(`!path.equals(path.normalize())` → `invalid_path`, message naming the
non-canonical spelling) instead of returning a different path than the
one checked. Fail-closed direction, reference behavior not applicable
(the reference runner containerized paths; the ledger records the
adoption). Cell: `link/../effective.xml` where `link` is a symlinked
ancestor → `invalid_path`, never a fingerprint of an unadmitted file.

**D9 — effective-model dependency extraction (CR7+CR8, the heavy lift).**
`MavenEvidenceService` stops extracting dependencies from the raw
`projectPom`. A `DefaultModelBuilderFactory` `ModelBuilder` builds the
effective model OFFLINE: `ModelBuildingRequest` with the raw POM as the
model source, a resolver-backed `ModelResolver` over the seeded
repository (file transport only — no new remote reach; the
offline/remote-forbidden rules unchanged), profile policy per
D10/D11/D13 (explicit ids, request-derived userProperties activation,
activeByDefault per real-Maven suppression semantics, jdk/os/file
fail-closed pre-scans). Extraction reads the effective model's
dependency list (managed versions injected, parent inheritance and
property interpolation applied by the builder), carrying `type`,
`classifier` (explicit override only, else the type's default),
`scope`, and `exclusions` (wildcards preserved). `validateProjectRepositories`
still runs over the RAW POM (F9 ordering cell unchanged: a network
repository is rejected before any model/resolver machinery moves).
Alternative rejected: reading the separately verified effective POM
(effectivePomPath) — that file is an INPUT we fingerprint, not a model
we parsed; reusing it couples evidence verification to dependency
extraction and drags c14n concerns into resolution.

**Cell matrix for the fold (RED first in the #244 test classes — all
#244-introduced, never-released; the plan sanctions these edits):**
W14 (null element, coded), W15 (lone high/low surrogate rejected, valid
pair accepted, per branch), W13′ (CR10 rewrite), W10′ (CR11 raw-step
arm), step-cells (CR6 non_maven empty properties), E6 (CR1 RED: `>`
element-text gap; E6b single-segment `/opt`; E6c `/>` negative;
E6d URL negative), E7 (CR2 non-canonical spelling; E7b controls, now two separate
arms: (b1) final-component symlink on a canonical spelling — still
REJECTED as a symlink, control asserting the admission contract;
(b2) ancestor symlink with a regular final component on a canonical
spelling — FOLLOWED, accepted, the documented G5 residual arm), R10
(CR9 `test-jar`→`tests`
classifier; R10b unclassified default; R10c explicit classifier
override), S′ (CR7 exclusion: excluded transitive absent from seed →
resolution succeeds; S′b un-excluded control unchanged), X-model (CR8:
managed version resolves; X-model-b parent-packaged inheritance;
X-model-c `${property}` interpolation; each previously RED on the raw
POM extraction), X9 (CR5: response path = directory → coded error, no
tmp leftover), fixture-escape (CR12: fixture builder with an escaped
`"`-bearing path round-trips).

## D5 ledger additions (adopted divergences/corrections, recorded in RESOLUTION-244)

- D7 `>`/single-segment unstable-path hardening (the deleted reference had
  the same gap — beyond-reference correction).
- D8 non-canonical spelling rejection (reference N/A).
- D9 effective-model extraction (+type/exclusions/classifier fidelity)
  — beyond-reference correction; the reference consumed VPE-prepared POMs
  that were already effective, the recovered runner ran INSIDE the
  prepared build. The helper's contract (VPE hands a prepared app) makes
  the effective model the correct input semantics; D2's reintroduced
  pinned runner (#245 follow-up) reproduces the reference environment.
- Coded rejection of unpaired surrogates (reference accepted them into
  the preimage; fail-closed direction, same family as F6).

## Gates for the fold

`make adapter-test` (zero failures), `make java-lint` (baseline: the two
#244 GodClass entries are decodable through the collector — fingerprints
recomputed after the fold and re-baselined with rationale, same reviewed
precedent), `make adapter-coverage` (85% floor), `make supply-chain-scan`
(NO new dependencies — maven-model-builder/maven-model already in the
runtime tree), `make license-inventory` (no THIRD-PARTY drift expected;
regenerate if the tree shifts).

## Commit sequence for the fold

`REVIEW_244_3` (RED cells verified red for the right reason, then the
minimal GREEN + fold, gates re-run — same commit shape as REVIEW_244_1/2
on this never-released branch), `EVIDENCE_244_3` receipts appended,
RESOLUTION-244 CR-disposition table. Then inline replies on each
CodeRabbit thread naming the action taken, and `@coderabbitai review` for
the follow-up pass.

## Round-1 adversarial amendments (folded; fresh reviewer mandated F1–F10)

- **F1 (BLOCKER, D9 profile policy reset).** The named machinery cannot be
  told "ID-only": `DefaultModelBuilderFactory` always runs the profile
  selector, and `activeByDefault=true` profiles activate whenever no other
  profile activates in the same POM; jdk/property activators evaluate
  against request system/user properties. DECISION (D10): adopt REAL-Maven
  profile semantics — that IS the reference environment (the recovered
  runner executed inside prepared builds), so it is the fidelity direction,
  not a divergence to suppress. The request's `activeProfiles` feed
  `activeProfileIds`; the request's `properties` map feeds `userProperties`
  (interpolation and activation both replay the recorded invocation). Cells:
  X-model-d `activeByDefault` profile dependency IS resolved (RED today);
  X-model-e per the G1/H4 corrected e-matrix (superseding this bullet's
  original silent-expectation wording): e1 property-activated profile
  FIRES off userProperties; e1-negative property profile with empty
  request properties does NOT fire and NO error is raised;
  e2 jdk-activated → coded `profile_activation_unsupported`;
  e3 os-activated → coded (D13 pre-scan); e4 file-activated → coded
  (D13 pre-scan).
- **F2 (MAJOR, D9 ModelResolver surface).** `DefaultModelResolver` is
  package-private — adapter code cannot instantiate it. D9 ships a
  hand-written `ModelResolver` implementing all five members
  (`resolveModel(String,String,String)`, `resolveModel(Parent)`,
  `resolveModel(Dependency)` — import-scope BOM path —, `addRepository` ×2,
  `newCopy()`), reusing the `RepositorySystem`/session that
  `SeededRuntimeResolver.repositorySystem()`/`session()` build. Every
  `ModelBuildingException`/`UnresolvableModelException` path wraps to a
  CODED error. Cells: X-model-f parent absent from the seed → coded;
  X-model-g version-less dependency without management → coded (never
  silently dropped, never uncoded); X-model-h import-scope BOM seeded →
  managed versions applied (probe BOM wiring offline at RED; if import
  resolution needs machinery beyond the jailed repo, record a D5 ledger
  exclusion and drop the cell — escalation if it becomes structural).
- **F3 (MAJOR, D9 jail escape).** Model building reads parents/BOMs from
  the seed, and `DefaultModelBuilder` feeds inheritance-chain repositories
  to `ModelResolver.addRepository`. The custom resolver's `addRepository`
  enforces the same policy as the raw path: only `file:` URLs under the
  seeded repository; anything else → `remote_repository_forbidden`. Cell
  X-model-i: parent POM inside the seed declares a network repository →
  coded rejection during model building.
- **F4 (MAJOR, CR4 completeness).** Surrogate rejection extends to every
  string reaching a fingerprint preimage: ONE predicate
  (`hasUnpairedSurrogate`) applied at decode time to string tokens AND
  object member names (`parseObjectTree`), and to map keys inside
  `scalarMap`/step properties; PLUS a write-side fail-closed check in
  `escapeJson` (the canonical writer aborts on an unpaired surrogate),
  which closes the response/self-admission side. Cells: `properties` key
  `"\uD800"` → coded; canonical-writer write of a lone surrogate → coded.
- **F5 (MEDIUM, CR9).** Unknown `<type>` (registry `get` → null, probed
  with `bundle`) is a coded rejection, never silent degradation; artifact
  path derivation uses the type's extension instead of the hardcoded
  `.jar`, and admitted types are bounded to those in the session's
  `ArtifactTypeRegistry` (Maven default handlers). Cell: `<type>bundle</type>`
  → coded (R10d).
- **F6 (MEDIUM, CR12).** The fixture builders stop using `.formatted` for
  path slots (a `%`-bearing tmpdir breaks `UnknownFormatConversionException`
  before escaping matters): text-block templates switch to sentinel
  replacement for the path slots, `jsonEscape` covers EVERY interpolated
  value including the raw `StringBuilder.append` occurrence entries. Cell:
  workspace and seeded paths containing `"` and `%` round-trip through
  `valid()`.
- **F7 (MEDIUM, D9 wrong-rejection guard).** The request pins
  `setValidationLevel(VALIDATION_LEVEL_MINIMAL)` with rationale (STRICT
  would wrongly reject VPE-prepared minimal POMs the raw extractor accepts:
  the standard fixture has no `<name>`/`<packaging>`). The hardened
  `readPom` (doctype/XXE rejection) stays FIRST over the same bytes before
  the builder's own reader sees them. X-model-identity: rebuild the
  UNMODIFIED standard fixture's model → byte-identical rows to today's raw
  extraction (continuity arm, guards the acceptance form of the primary
  bug class).
- **F8 (MINOR, D7).** E6b gains an attribute-position arm
  (`value="/opt"`); CDATA `/opt` is a true positive post-fix (canonical
  output flattens CDATA to text — `c7CdataIsText`); comments/PIs are
  stripped (c3), no false positives from them.
- **F9 (MINOR, prose).** The stale "round 3 … → this rev 4" history
  paragraph below is corrected: rounds 1–4 made revs 2–5; the
  implementation + REVIEW_244_1/REVIEW_244_2 (adversarial implementation
  review; full-tree sweep) followed; REV 6 is this CodeRabbit fold, now
  amended by its own round-1 adversarial review (F1–F10 here).
- **F10 (MINOR, gates).** maven-model and maven-model-builder become
  EXPLICIT direct declarations at 3.9.11 (match maven-resolver-provider;
  transitive-only reliance was the gap) — no tree change, SBOM/licenses
  unchanged; the new hand-written `ModelResolver` implementation class
  must itself survive `make java-lint` with zero NEW findings
  (complexity/imports/CPD budgeted in RED design: per-resolve-method
  decomposition).

Pins-nothing audit accepted (F-round dimension d): R10b/R10c/S′b/E7b are
CONTROLS, not RED arms; the RED set is W14/W15/W13′/W10′/CR6-cell/E6/E6b/
attr-arm/E7/S′/X-model a-e + identity/R10/R10d/X9/fixture-escape.

## Round-2 adversarial amendments (folded; fresh reviewer mandated G1–G7)

- **G1 (MAJOR, jdk/os activation policy — D11).** DECISION: system
  properties stay EMPTY — nothing host-dependent enters model
  building. JDK-ACTIVATED profiles fail model building and wrap to the
  CODED error `profile_activation_unsupported` (probe on record: empty
  system properties + `<jdk>17</jdk>` profile → ModelBuildingException).
  OS-activated profiles do NOT fail the build: superseded by H2/K3 —
  the activator falls back to the host's `Os.OS_NAME`, making os
  activation silent HOST-DEPENDENT activation, handled by the D13
  pre-scan before this path can be reached. This is the AGENTS abstention
  direction:
  the helper refuses to guess an environment decision the recorded
  invocation made under an unpinned JVM; the reintroduced pinned runner
  (D2 residual owner) is the future supplier, and VPE can also stop
  emitting such profiles in prepared POMs. X-model-e rewritten: (e1)
  property-activated profile FIRES off request-derived userProperties —
  greens; (e2) jdk-activated profile → coded `profile_activation_unsupported`.
  `ModelBuildingResult.getProblems()` severities are not otherwise
  inspected; a completed build with WARNING problems is accepted (real
  Maven warns only) — ledgered with G4's rationale.
- **G2 (MAJOR, settings.xml profiles — D12).** DECISION: LEDGER EXCLUSION
  with a fenced boundary. External (settings) profiles are NOT injected:
  maven-settings(-builder) is absent from the runtime tree and adding it
  widens the supply-chain surface for a cargo that is mostly repositories
  (already jail-fenced by F3) and properties (conveyable through the
  request's `properties` map — the protocol already carries the replay
  channel). A settings-activated dependency list is a wrong-rejection
  boundary `classpath_coordinate_mismatch` — recorded in the D5 ledger;
  cell X-model-j pins the accepted side: `activeProfileIds` naming a
  profile absent from every POM and from external space → build OK, rows
  unchanged, and the response echoes the id (G4's choice below).
- **G3 (MEDIUM, F7 rationale false).** The false STRICT-rejects-minimal-POMs
  claim is dropped (probe on record: the standard fixture builds clean at
  STRICT). MINIMAL is retained with the true rationale: least-rejection
  consistent with replay — every validation the raw extractor never
  performed stays unperformed; STRICT's extra rules are a wrong-rejection
  vector for prepared-POM shapes we do not enumerate. X-model-identity
  remains the sole continuity pin.
- **G4 (MEDIUM, phantom profile ids).** Accepted-and-echoed, per replay
  fidelity: real Maven warns only, and the response attests the RECORDED
  invocation's command line, not a re-derivation. Pinned by the X-model-j
  arm (echo asserted) + D5 ledger line.
- **G5 (MEDIUM, sibling admit/read paths — weakness-disposition sweep).**
  Enumerated residual, per AGENTS: the non-symlink admission contract is
  FINAL-COMPONENT-ONLY everywhere (`admit()`, `readPom`); ancestor
  symlinks are followed by every read (effective POM, POMs, parents);
  `validateRemoteRepositories` confines LEXICALLY (`normalize().startsWith`)
  — a symlink inside the seed pointing outside the seed passes, read
  stays inside the resolver's jailed root, so the reach is the artifact
  file the resolver opens; `artifactPath` is test-only. None fabricates
  evidence (the effective-POM fingerprint is verified against the
  request's declared expectation). Ledgered as the documented
  over-approximation; E7b's conflating text fixed (final-component arm
  and ancestor-follow arm separated).
- **G6 (MINOR, F9 was itself never applied).** The stale history paragraph
  and the header revision label are NOW actually edited (see below).
- **G7 (MINOR, response profile fields under implicit activation).**
  Pinned: the response's `activeMavenProfiles`/`mavenProfileActivationSources`
  stay REQUEST-DERIVED; implicit activation (activeByDefault, property
  activation) affects ROWS only. X-model-d gains the arm: implicit
  profile's dependency resolves AND `activeMavenProfiles` still equals
  the request list with every source `explicit`.

## Round-3 adversarial amendments (folded; fresh reviewer mandated H1–H6, D13)

- **H1 (BLOCKER, super-POM `central` exemption).** Probed: `DefaultModelBuilder`
  pushes `(id=central, url=https://repo.maven.apache.org/maven2)` into
  `ModelResolver.addRepository` on EVERY build (no-repository, no-parent
  POM, MINIMAL level) — F3's rule as written rejects every POM and
  X-model-identity can never green. DECISION: the custom resolver's
  `addRepository` whitelists EXACTLY the `(id=central,
  url=https://repo.maven.apache.org/maven2)` pair (both components — id-only
  matching cannot be used: a prepared POM can re-declare id `central` with
  a foreign URL); the whitelisted super-POM repository is INERT by
  construction (the session's file-only/offline_transport means no request
  ever reaches it). Cells: X-model-identity greens THROUGH the exemption;
  X-model-i′ a POM-declared `central` id with a foreign URL still rejects
  `remote_repository_forbidden`; X-model-i (parent-declared network repo)
  unchanged. D5 ledger line for the exemption.
- **H2 (MAJOR, os activation is silently HOST-DEPENDENT — D13
  pre-scan; receipt corrected by K3).** Probed on a macOS host:
  `<os><name>Linux</name></os>` with empty system properties →
  BUILD-OK, profile dependency ABSENT — but the activator reads
  `systemProperties.getOrDefault("os.name", Os.OS_NAME)`, so the same
  profile silently FIRES on a Linux host and injects its dependency:
  host-dependent row decisions, not a fixed deactivation. DECISION: a
  PRE-SCAN over the raw POM plus every seeded-lineage POM reads
  `activation/os` and rejects `profile_activation_unsupported` BEFORE
  model building — empty-by-policy system properties mean an os decision
  can never legitimately replay, so silent deactivation (wrong rows) is
  the unacceptable arm and coded abstention is spent instead. Cell
  X-model-e3 (os activation → coded).
- **H3 (MAJOR, `<file>` activation is host/CWD-dependent).** Probed:
  relative `<exists>` never fires (both present and missing arms);
  ABSOLUTE `<exists>/etc/hosts</exists>` FIRES and injects its dependency.
  DECISION: same D13 pre-scan family — `activation/file` anywhere in the
  lineage rejects `profile_activation_unsupported`; the helper never lets
  host-filesystem state make a row decision. Cell X-model-e4 (file
  activation → coded; both exists/missing fixture arms must reach the
  same code). Lineage POMs for the pre-scan are exactly the ones the
  custom ModelResolver resolves (recorded as they are fetched; the
  pre-scan reads them from disk under the same policy).
- **H4 (MAJOR, error-code taxonomy pinned).** With H2/H3 pre-scanned,
  the model-building catch path classifies its failures EXPLICITLY:
  `profile_activation_unresolved`?? no — `profile_activation_unsupported`
  covers jdk-activation problems DETECTED IN THE BUILT RESULT; the
  discriminator is the version-pinned problem message marker
  "Failed to determine Java version for profile" (maven-model-builder
  3.9.11 is digest-pinned by the pom; the marker is cell-pinned so
  a version bump that rewords it fails loudly at RED, not silently in
  production); EVERY other `ModelBuildingException` /
  `UnresolvableModelException` failure wraps to `effective_model_unresolved`.
  Cells: X-model-e2 (jdk → profile_activation_unsupported), X-model-f′
  (parent absent → effective_model_unresolved), X-model-g′ (version-less
  dependency without management → effective_model_unresolved), plus the
  marker cell (reword the pinned message → the classification cell goes
  RED).
- **H5 (MEDIUM, profile-matrix interaction cells).** Probed real-Maven
  semantics now pinned pairwise per AGENTS: X-model-d fires-alone stays;
  d2: activeByDefault profile SUPPRESSED when an explicit sibling id
  activates (abd dependency absent); d3: the same suppression under a
  property-activated sibling; P7c arm: explicitly naming the
  activeByDefault profile's own id keeps IT active; e1-negative: a
  property profile with empty request properties does NOT fire, NO
  error (pins the silent direction the G1 rewrite dropped).
- **H6 (MEDIUM, in-place reconciliation).** The D9 sentence "no profile
  activation beyond the request's `activeProfiles`" is corrected to
  "profile policy per D10/D11/D13: explicit ids, request-derived
  userProperties activation, activeByDefault per real-Maven suppression
  semantics, jdk/os/file fail-closed pre-scans"; F1's X-model-e bullet
  is corrected to the G1/H matrix (e1 property fires off userProperties,
  e2 jdk coded, e3 os coded, e4 file coded, e1-negative silent).

## Round-4 adversarial amendments (folded; fresh reviewer mandated K1–K7; implementation-gate round)

- **K1 (HIGH, H6's F1 bullet edit applied FOR REAL this time).** The F1
  X-model-e bullet now carries the corrected e-matrix in place. Sweep
  receipt: every other "corrected in place" claim re-checked against the
  earlier-round text — D9 policy sentence applied (line-level checked by
  the round-4 reviewer), E7b split applied in the CR table, the G6
  history/header edits applied and re-verified this round.
- **K2 (MEDIUM, X-model-i′ repositioned).** The foreign-URL `central`
  re-declaration arm is declared in a SEEDED PARENT POM (raw
  `validateProjectRepositories` shields the project-POM layer with the
  same code before the builder runs — duplicate coverage, noted not
  cell-pinned there); the whitelist discrimination cell therefore rides
  the lineage layer where `DefaultModelBuilder` pushes lineage models
  through `addRepository` (line 334 receipt) and where the resolver
  layer's decision actually binds.
- **K3 (MEDIUM, H2's os mechanism corrected).** `OperatingSystemProfileActivator`
  reads `systemProperties.getOrDefault("os.name", Os.OS_NAME)` — with the
  empty-system-props policy os activation decides from the HOST's
  constants: silent HOST-DEPENDENT activation (deactivates on a macOS
  host, fires on the Linux CI lane), not the "silently deactivates" the
  round-3 probe arm observed. Receipt corrected; the D13 pre-scan stands
  and is now MORE load-bearing.
- **K4 (MEDIUM, the coded rejection channel).** The custom resolver's
  `addRepository` rejects by throwing the CODED UNCHECKED
  `MavenEvidenceFailure` directly — it escapes `configureResolver`'s
  narrow `InvalidRepositoryException` catch and therefore never enters
  the `ModelBuildingException` taxonomy; H4's blanket
  `effective_model_unresolved` wrap and F3/H1's
  `remote_repository_forbidden` code stay mutually consistent.
- **K5 (MEDIUM, D13 two-arm pre-scan pinned; end-to-end chain restated).**
  (a) Raw-POM arm: runs after `validateProjectRepositories`, before the
  model builder — scans `activation/os` and `activation/file` in the raw
  project POM. (b) Lineage arm: the pre-scan never fetches anything
  itself — it rides the custom `ModelResolver`, scanning each fetched
  lineage POM via the hardened `MavenProjectPoms.readPom` BEFORE the
  model source is handed to the builder, so no os/file profile in any
  lineage POM is ever evaluated pre-scan. Full chain (one order of
  record): readPom-hardened raw POM → F9 `validateProjectRepositories`
  → pre-scan raw arm → effective-model build (custom ModelResolver:
  per-fetch hardened read + lineage pre-scan + H1 whitelist
  addRepository + H4 coded failures) → dependency extraction
  (type/classifier/exclusions per F5/CR7/CR8) → offline resolution →
  rows/response (F-3.5 order onward unchanged).
- **K6 (MINOR, the D5 Ledger list is written, not referenced).** Ledger
  lines of record (RESOLUTION-244 carries these verbatim): (1) D7
  unstable-path delimiter/segment hardening; (2) D8 non-canonical
  spelling rejection; (3) D9 effective-model extraction + CR7/CR8
  fidelity; (4) CR9 typed-dependency registry-bound admission; (5)
  coded rejection of unpaired surrogates incl. member names/map keys +
  write-side guard; (6) H1 super-POM central (id,url) whitelist
  exemption; (7) G2 settings external-profiles exclusion (boundary
  cell-pinned); (8) G4 phantom-profile accept-and-echo; (9) D13
  os/file fail-closed pre-scan family. Stale "decisions D1–D6"
  references in the commit-sequence/gates text now read D1–D13.
- **K7 (MINOR, ID hygiene + RED-vs-control ledger extended).** `f′`/`g′`
  SUPERSEDE F2's `f`/`g`. RED set: W14, W15, W13′, W10′, CR6-cell,
  E6/E6b/E6c/E6d(+attr arm), E7, S′, R10, R10d, X9, fixture-escape,
  e2, e3, e4, d, d2, d3, i, i′, f′, g′, the H4 marker-reword arm,
  X-model a–c, X-model-h (or its pre-agreed ledger exit) — where
  X-model-d (fires-alone, RED on raw extraction) and X-model-i
  (parent-declared network repository) are RED cells of their own, not
  aliases. Controls (green both sides,
  never counted as RED evidence): R10b, R10c, S′b, E7b1, E7b2, P7c,
  X-model-j, X-model-identity, e1; e1-negative is RED-adjacent (pins the silent
  direction — a revert to loud rejection breaks it).

Confidence after folding round 4: **0.91** — round 4 was a doc-integrity
and cell-pinning pass; every architectural and policy decision survived
two fresh adversarial rounds with source-verified receipts, all K items
are now applied in-file, and no reviewer touched the pinned goldens or
the surviving wire layers. The loop's exit condition is met subject to
a fold-application verification pass (K1's own precedent demands it):
the verification pass checks THIS round's in-place edits landed and
that no new addressable findings emerged; on a clean verification the
fold exits the review loop (confidence > 0.90, no new addressable
findings) and REVIEW_244_3 RED begins.

Review-round history: rounds 1–4 (12 → 9 → 8 → 3 findings) produced
revs 2–5; implementation, REVIEW_244_1 (implementation review folds
1–5) and REVIEW_244_2 (full-tree sweep folds 1–6 + owner ruling)
followed; REV 6 is the CodeRabbit CR1–CR12 fold, amended by its own
round-1 (F1–F10, D7–D10), round-2 (G1–G7, D11–D12), round-3
(H1–H6, D13) and round-4 (K1–K7) adversarial reviews, plus the
round-5 fold-application verification pass.
