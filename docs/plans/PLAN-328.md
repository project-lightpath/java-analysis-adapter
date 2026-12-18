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
- D3 (session lifecycle): try-with-resources `CloseableSession`; the
  `RepositorySystem` is created per call and `shutdown()` in a finally
  block, mirroring the current create-per-call `repositorySystem()` shape
  (the helper is not hot-path; correctness over pooling).
- D4 (exclusion selector): keep the exact And composition from
  REVIEW_244_3 R-F2 (Scope("test","provided") + Optional + Exclusion),
  swapping only the Exclusion member's payload to the root exclusions.
  The mvn3 session's default chain (P4) has the same members, so the
  composed replacement is a like-for-like member swap, not a semantic
  change. The composition is set via `SessionBuilder.setDependencySelector`
  BEFORE `build()` (CloseableSession is immutable), which requires the
  roots/exclusions to be computed before the session exists. Ordering:
  see D5.
- D5 (registry-before-session ordering): the current code reads the
  session's `ArtifactTypeRegistry` to build root `Dependency` objects,
  then mutates the session's selector. CloseableSession cannot be
  mutated, so the order inverts: build a FIRST throwaway CloseableSession
  (or a `DefaultRepositorySystemSession` copy) solely to obtain the
  registry, compute roots + exclusions, build the REAL session with the
  composed selector, resolve, close both. The throwaway session is
  short-lived and offline; probe which is cheaper (a second builder
  build vs. a DefaultRepositorySystemSession copy constructor — the
  upgrade guide blesses the copy constructor for alteration). Record the
  chosen path in the commit message.
- D6 (File→Path): replace `artifact.getFile().toPath()` with
  `artifact.getPath()`, `new LocalRepository(File)` with `LocalRepository(Path)`
  where it survives, per the upgrade-guide rename table. No behavior
  change; the deprecated File methods still work, but the plan does not
  leave new deprecation surface behind.
- D7 (update/checksum policies): `RepositoryPolicy.UPDATE_POLICY_NEVER`
  maps to `setArtifactUpdatePolicy(NEVER)` + `setMetadataUpdatePolicy(NEVER)`
  (2.x split the policies; setting only the artifact one silently leaves
  metadata policy at default). `setChecksumPolicy(FAIL)` unchanged.
- D8 (dependency set): resolver artifacts move 1.9.25 → 2.0.27 as a SET
  (api/spi/util/impl/connector-basic/transport-file all resolve together,
  P1 tree), plus NEW direct dependency `maven-resolver-supplier-mvn3`.
  maven.version 3.9.11 → 3.10.3 moves model/provider/model-builder
  together. dependencyManagement: plexus-utils 3.6.1 → 4.3.0 AND new
  managed/direct entry `plexus-xml` 4.2.0 (P6 — required for the 4.x
  plexus-utils line; the pull-parser package moved there).
- D9 (supply chain): the new tree (httpclient, gson, commons-codec —
  see P1 classpath if D2 keeps Apache transport) must pass
  `make supply-chain-scan` clean or carry reviewed triage entries with
  expiry + statement per the lane convention. Any new CVE hit is a
  plan-stop, not a merge-time surprise.
- D10 (notices): `make license-inventory-write` after the tree settles;
  the drift gate is red until then.

## 3. TDD sequence

- RED_328_01: pom.xml dependency set moves to the 2.0.27/3.10.3/4.3.0
  (+plexus-xml) combination; NEW test cells pinning migration-sensitive
  behavior added to SeededRuntimeResolverTest: (a) offline safety — the
  built session reports offline and an EMPTY repository list end-to-end
  (a fixture POM whose descriptor declares a remote repository must NOT
  be consulted; already-covered cells assert `missing_seeded_artifact`
  on absent artifacts, keep them green); (b) a root-exclusion cell
  (excluded transitive absent from resolved set, sibling artifacts
  present) — this is the cell that fails if the D4 member swap is wrong.
  The commit does NOT migrate the bootstrap, so compilation fails: this
  is the unavoidable behavior-neutral red (documented in the commit
  message per the TDD section of AGENTS.md — the pom bump IS the failing
  test harness, matching the #311 CI failure).
- GREEN_328_01: minimal bootstrap migration (D2–D7) making every
  adapter-test cell pass under the new dependency set. No refactor
  mixed in.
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
- R2: level-order class-path order vs pre/post-order (2.x default) —
  our byArtifactPath map is keyed by path and returned unordered, so
  node-list order must not leak into behavior; grep for order-sensitive
  consumers before GREEN (MavenEvidenceMain writes the classpath — probe
  whether its output order is contract; if it is, pin level order).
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
