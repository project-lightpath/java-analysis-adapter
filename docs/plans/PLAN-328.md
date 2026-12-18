# PLAN-328 — Migrate SeededRuntimeResolver to the Maven Resolver 2.x supplier APIs

Issue: #328. Branch: `issue-328-resolver2` (based on `split-311-compatible-bumps`,
PR #327's head). All probe receipts below were produced against the actual
2.0.27 / 3.10.3 artifacts in a scratch directory outside the tree, per the
boundary-condition rule (never verify API arithmetic by inspection).

## 0. Goal and non-goals

Goal: land the three #311 bumps held back by #327 — Resolver 2.0.27,
Maven 3.10.3, plexus-utils 4.3.0 — by migrating the offline resolver
bootstrap in `SeededRuntimeResolver` off the removed 1.x service locator.

Non-goals: no change to the seeded-repository contract (#244): offline
session, EMPTY remote list, file transport only, checksums FAIL, coded
`missing_seeded_artifact` failures. No change to `SeededEffectiveModel` /
`SeededModelResolver` beyond what the dependency set forces.

## 1. Probe receipts (empirical, 2026-12-17, resolver 2.0.27 / maven 3.10.3)

- P1: Resolver 2.x coordinates — `maven-resolver-supplier-mvn3`
  (groupId `org.apache.maven.resolver`) is the Maven-3-semantics supplier;
  the 1.9.x single `maven-resolver-supplier` module no longer exists under
  that coordinate at 2.0.27. Confirmed by resolution failure then success.
- P2: `org.apache.maven.repository.internal.MavenRepositorySystemUtils`
  still exists in maven-resolver-provider 3.10.3 but exposes ONLY
  `newSession()`; `newServiceLocator()` is gone (matches the CI error).
- P3: supplier API — `org.eclipse.aether.supplier.RepositorySystemSupplier`
  (plain subclassable class, `Supplier<RepositorySystem>` with protected
  `create*` factory methods) and `SessionBuilderSupplier(RepositorySystem)`
  whose `get()` yields a `RepositorySystemSession.SessionBuilder` with
  `setOffline`, `setIgnoreArtifactDescriptorRepositories`, `setChecksumPolicy`,
  `setArtifactUpdatePolicy`/`setMetadataUpdatePolicy`, `setLocalRepositoryManager`,
  `setDependencySelector`, `withLocalRepositoryBaseDirectories(Path...)`.
  `build()` yields a `CloseableSession` (try-with-resources); `RepositorySystem`
  gains `shutdown()` (must be called once per system).
- P4: default selector chain of an mvn3-supplier-built session is
  `AndDependencySelector(ScopeDependencySelector(excluded: [test, provided])
  && OptionalDependencySelector() && ExclusionDependencySelector())` — the
  SAME three util-selector family members the current code composes with
  (the class comment's REVIEW_244_3 R-F2 chain), with an empty
  ExclusionDependencySelector already present. Our root-exclusion
  composition therefore keeps its exact current shape: replace only the
  final member's payload (root exclusions), keep the other two members
  and the And composition.
- P5: `withLocalRepositoryBaseDirectories(path)` wires
  `EnhancedLocalRepositoryManager` — the same LRM implementation the
  current `system.newLocalRepositoryManager(session, new LocalRepository(file))`
  path selects (default enhanced factory), so seeded-repository layout
  semantics do not change.
- P6: plexus-utils 4.3.0 contains ZERO `org/codehaus/plexus/util/xml/pull`
  classes (unzip listing), while `maven-model-builder:3.10.3`'s
  `DefaultModelReader`/`DefaultModelBuilderFactory` classes still reference
  `org/codehaus/plexus/util/xml/pull/XmlPullParserException`. Maven 3.10.3's
  own distribution pins plexus-utils 3.7.0 (super-POM), which still carries
  the package. Therefore taking plexus-utils 4.3.0 REQUIRES adding
  `org.codehaus.plexus:plexus-xml` (4.2.0 carries the
  `org.codehaus.plexus.util.xml.pull` package — unzip-verified) to the
  runtime classpath, else model reading dies with NoClassDefFoundError
  (observed live in the #311 CI and reproduced in the probe).
- P7: scratch program compiled and ran end-to-end against supplier-mvn3
  2.0.27 + provider 3.10.3 + model-builder 3.10.3 + plexus-utils 4.3.0
  + plexus-xml 4.2.0 (session build, selector dump, close, shutdown) —
  the combination is self-consistent.

## 2. Design decisions

- D0 (RESOLVER_VERSION contract — owner-approved 2026-12-17, amendment
  round 1): `MavenEvidenceWire.RESOLVER_VERSION` moves `"1.9.25"` →
  `"2.0.27"` in GREEN. This is a response-contract change: the field
  reports the resolver the helper actually runs, and keeping the old
  value would emit a fabricated fact (the primary bug class). The PR
  body flags the change for the VPE consumer side. `MavenEvidenceServiceTest`'s
  literal pin is a SANCTIONED test edit (the plan sanctions exactly this
  one edit; it is the red signal for the contract change).
- D1 (supplier flavor): `maven-resolver-supplier-mvn3`, NOT mvn4. The
  helper must resolve exactly like Maven 3 (it feeds the
  coordinate-evidence contract recorded from Maven 3 consumers), and
  SeededEffectiveModel builds models with the Maven 3.x model-builder.
- D2 (transports): the mvn3 supplier registers the Apache HTTP transport
  alongside file. The current code registers file ONLY, deliberately
  (class comment: dropping HTTP was behavior-safe BECAUSE the remote list
  is empty; dropping it shrank the dependency surface). Under Resolver 2
  the offline+empty-remote invariant is unchanged, but HTTP on the
  classpath pulls httpclient+commons-codec into the SBOM (supply-chain
  surface) for machinery that can never be reached. Probe the supplier's
  overridable factory methods; if the transporter-factory set is
  subclassable in one protected method, subclass to file-only (preserves
  the structural no-HTTP guarantee). If not, accept the supplier's set
  and record the invariant as emergent (offline flag + empty remote list
  + ignoreArtifactDescriptorRepositories), documenting the trade-off in
  the class comment and the commit message.
- D3 (session lifecycle — owner-approved 2026-12-17, amendment round 1):
  MINIMAL SWAP. GREEN changes only `repositorySystem()` (service locator
  → `new RepositorySystemSupplier().get()`), plus `system.shutdown()` in
  a finally block (required by Resolver 2; the system stays
  create-per-call). The existing mutable `DefaultRepositorySystemSession`
  shape STAYS: adversarial-review probe (Probe3, scratch `plan328-probe`)
  verified the exact current shape — `MavenRepositorySystemUtils.newSession()`,
  registry read before selector set, mutable `setDependencySelector`,
  `newLocalRepositoryManager` — resolves the seeded layout end-to-end
  under 2.0.27 with the composed selector honored. The upstream-recommended
  CloseableSession migration is OPTIONAL follow-up REFACTOR under green
  tests, not part of GREEN (minimal-GREEN rule). D5's two-session dance
  is therefore VOID — the ordering problem never arises.
- D4 (exclusion selector): keep the exact And composition from
  REVIEW_244_3 R-F2 (Scope("test","provided") + Optional + Exclusion),
  swapping only the Exclusion member's payload to the root exclusions.
  The mvn3 session's default chain (P4) has the same members, so the
  composed replacement is a like-for-like member swap, not a semantic
  change. The composition is set via `SessionBuilder.setDependencySelector`
  BEFORE `build()` (CloseableSession is immutable), which requires the
  roots/exclusions to be computed before the session exists. Ordering:
  see D5.
- D5 (VOID — amendment round 1): the registry-before-selector ordering
  works unchanged under the mutable session (see D3); no restructuring.
- D6 (File→Path): replace `artifact.getFile().toPath()` with
  `artifact.getPath()`, `new LocalRepository(File)` with `LocalRepository(Path)`
  where it survives, per the upgrade-guide rename table. No behavior
  change; the deprecated File methods still work, but the plan does not
  leave new deprecation surface behind. (Applies only to lines the GREEN
  diff already touches; no drive-by rewrite of untouched call sites.)
- D7 (update/checksum policies): with the mutable session, replace the
  deprecated `setUpdatePolicy(NEVER)` with explicit
  `setArtifactUpdatePolicy(NEVER)` + `setMetadataUpdatePolicy(NEVER)`
  (2.x split the policies; offline makes the metadata one moot today,
  but leaving it default is silent-degradation surface).
  `setChecksumPolicy(FAIL)` unchanged.
- D8 (dependency set — owner-approved 2026-12-17, amendment round 1):
  resolver artifacts move 1.9.25 → 2.0.27 as a SET (api/spi/util/impl/
  connector-basic/transport-file resolve together, P1 tree), plus NEW
  DIRECT dependency `maven-resolver-supplier-mvn3` (direct, not
  management-only: nothing pulls it transitively — review probe
  `plan328-probe` showed management-only leaves the supplier off the
  classpath). maven.version 3.9.11 → 3.10.3 moves model/provider/
  model-builder together. **plexus-utils STAYS managed at 3.6.1** (owner
  decision): 3.6.1 already carries the CVE-2025-67030 fix; the 4.3.0
  bump adds no security gain and would force plexus-xml, dragging
  maven-api-xml/maven-xml 4.0.0-rc-6 + woodstox + stax2 into the runtime
  SBOM. Compatibility receipt (P8): scratch probe with supplier-mvn3
  2.0.27 + provider 3.10.3 + model-builder 3.10.3 + managed plexus-utils
  3.6.1 — session built AND a POM read through DefaultModelBuilder
  (`MODEL-OK deps=1`); the pull-parser package is in 3.6.1, no plexus-xml
  needed.
- D9 (supply chain): the new tree (httpclient, gson, commons-codec —
  see P1 classpath if D2 keeps Apache transport) must pass
  `make supply-chain-scan` clean or carry reviewed triage entries with
  expiry + statement per the lane convention. Any new CVE hit is a
  plan-stop, not a merge-time surprise.
- D10 (notices): `make license-inventory-write` after the tree settles;
  the drift gate is red until then.

## 2a. Amendment round 1 (adversarial review 2026-12-17, verdict PLAN-UNSOUND → amended)

- F1 (MAJOR, fixed by D0): RESOLVER_VERSION contract addressed; owner
  approved the truthful bump.
- F2 (MAJOR, fixed by D8): supplier must be a DIRECT dependency;
  management-only verified failing.
- F3 (MAJOR, fixed by D8): plexus-xml/Maven4-RC subtree avoided by
  staying on the 3.6.1 line (owner decision); P8 receipt.
- F4 (MAJOR, fixed by D3): migration shrunk to the minimal swap;
  D5 voided.
- F5 (MINOR, fixes the RED shape): RED splits into
  RED_328_00 — characterization cells landing GREEN under the OLD
  dependency set (verified harness): (a) optional-transitive pruning
  cell (open cell: s1 pins scope pruning, sPrime pins exclusions,
  optional was unpinned), (b) descriptor-repository-ignored cell (a
  fixture whose POM declares a remote <repositories> entry resolves
  purely offline — pins setIgnoreArtifactDescriptorRepositories);
  then RED_328_01 — the pom bump alone (compile-breaking red, the
  #311 CI failure reproduced; documented per AGENTS TDD).
- F6 (MINOR, closed): R2 resolved — audited: `MavenEvidenceRows.build`
  keys artifacts by path and byte-sorts rows; occurrences come from
  request order; no consumer of the resolver list order exists
  (MavenEvidenceService/MavenEvidenceMain only wire/serialize; the
  SootUp boundary test builds its own fixtures). No order risk.
- F7 (NIT, folded into EVIDENCE): full class-reference sweep of
  maven-model-builder/provider/model 3.10.3 against plexus-utils 3.6.1
  (Xpp3Dom*, ReaderFactory, StringUtils, WriterFactory all present) —
  receipt goes into EVIDENCE_328_01.
- F8 (NIT, folded into EVIDENCE): run `dependency:tree` on the REAL pom
  once under the new set; receipt in EVIDENCE_328_01.
- Coverage-lane (Q5): no interaction; mixed-JVM union instruments only
  our classes (JDK-25 invocation skips main compile).

## 2b. Amendment round 2 (GREEN execution, 2026-12-17)

- F9 (discovered at GREEN, not predicted by review): the full suite
  failed on the profile-activation cells — maven-model-builder 3.10.x
  hardening (#12948/#12953, sandboxed activation #13112/#13114, issue
  apache/maven#13347) treats a model built at VALIDATION_LEVEL_MINIMAL
  as a repository-resolved POM and silently disables property-activated
  profiles (probe: identical POM + userProperties yields deps=0 at
  MINIMAL, deps=1 at MAVEN_2_0 under 3.10.3; the 3.9.11 behavior was
  deps=1 at MINIMAL). No public request flag exists on the 3.10.3 API
  to opt out (javap receipt), so the upstream-recommended embedder
  workaround applies: SeededEffectiveModel pins
  VALIDATION_LEVEL_MAVEN_2_0. Blast radius of the raised level: full
  adapter suite zero failures (the coded-failure cells kept their
  taxonomy; fixture corpus unaffected). R1 gains a sibling: the
  model-builder line is now the OTHER semantic-delta surface of this
  migration, and its cells are the guard.

## 3. TDD sequence

- RED_328_00 (characterization, lands GREEN under the old dependency
  set): new cells in SeededRuntimeResolverTest / MavenEffectiveModelTest
  pinning migration-sensitive behavior BEFORE the bump, so the harness
  is verified: (a) optional-transitive pruning cell; (b) descriptor-
  repository-ignored cell (fixture POM declaring a remote repository
  resolves purely offline). Gates run green on this commit.
- RED_328_01: pom.xml dependency set moves to the 2.0.27/3.10.3
  combination (+ direct supplier-mvn3; plexus-utils stays 3.6.1 per D8).
  The commit does NOT migrate the bootstrap, so compilation fails: the
  behavior-neutral red (documented in the commit message per the TDD
  section of AGENTS.md — the pom bump IS the failing test harness,
  matching the #311 CI failure).
- GREEN_328_01: minimal bootstrap migration (D0, D3, D6, D7) making
  every adapter-test cell pass under the new dependency set: swap
  `repositorySystem()` to `RepositorySystemSupplier` + `shutdown()` in
  finally, bump `RESOLVER_VERSION` to "2.0.27" (sanctioned edit of the
  MavenEvidenceServiceTest literal pin), File→Path on touched lines,
  split update policies. No refactor mixed in.
- REFACTOR_328_01 (if needed): behavior-identical cleanup only (e.g.,
  collapsing the two-session dance from D5 if a cheaper equivalent
  emerges from the probe), under green tests.
- EVIDENCE_328_01: gates + receipts — `make adapter-test` (zero
  failures), `make java-lint` (zero findings), `make adapter-coverage`
  (85% floor; the supplier classes are exercised through the existing
  SeededRuntimeResolverTest cells), `make supply-chain-scan` (D9),
  `make license-inventory` (post-write), java25 lane unchanged
  (`Java25EndToEndTest` fixtures untouched by this change — verify the
  lane still arms under pinned JDK 25 in CI).
- PR: targets `main`, stacked on #327 (which must merge first; if #327
  is still open, note the dependency in the PR body and rebase on merge).
  `@coderabbitai full review` posted after push; findings dispositioned
  before merge. NOT merging per owner direction.

## 4. Residual risks and dispositions

- R1: BF collector default and `versioned` skipper (2.0.27) can change
  transitive-graph CONTENT vs 1.9.25 for version ranges/cycles. Our
  fixtures use fixed versions; existing classpath-equality cells
  (r-series) pin the resolved set and fail loudly on drift. If a cell
  fails on a semantic change (not a bug), stop and consult the owner —
  the recorded classpath is contract.
- R2 (CLOSED — amendment round 1): audit found no order-sensitive
  consumer of the resolved list (F6); recorded, no action.
- R3: the supplier's Apache HTTP transport (if D2 lands on the accept
  branch) enlarges the SBOM; Trivy verdict decides (D9).
- R4: `session.getScopeManager()` printed null on the supplier-built
  session in probe P4/P7 (raw accessor; the InternalScopeManager is
  present per SessionBuilderSupplier internals) — if any code path we
  touch depends on the public ScopeManager, re-probe; none does today.
- R5: java25-e2e lane arms the same resolver code under JDK 25 — the
  supplier is Java-8 bytecode (mvn3 flavor), no new module system
  surface; the CI lane is the guard.

## 5. Sequencing note

#327 (the compatible subset) merges first; this branch already contains
its head, so the PR diff shows only the #328 delta once #327 lands. If
#327 is reverted or changed instead, re-derive this plan's base.
