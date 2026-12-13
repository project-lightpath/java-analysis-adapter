package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The effective-model cells of PLAN-244 REV 6 (D9/D10/D11/D13): the
 * dependency extraction follows real-Maven semantics - dependencyManagement,
 * parent inheritance, property interpolation, exclusions, typed
 * dependencies - and every profile-activation form the helper cannot replay
 * deterministically fails closed coded. Each cell runs an ISOLATED fixture
 * environment (the JUnit lane is parallel). REVIEW_244_3.
 */
class MavenEffectiveModelTest {

  /** Resolve an environment whose request carries the given fingerprints. */
  private static Map<String, Object> resolve(
      MavenEvidenceTestEnvironment env, String requestJson) throws IOException {
    return MavenEvidenceService.resolve(
        MavenEvidenceRequests.withFingerprintsFor(requestJson, env));
  }

  private static String successRequest(
      MavenEvidenceTestEnvironment env, List<String> occurrences) throws IOException {
    return MavenEvidenceRequests.validFor(env, occurrences);
  }

  private static String occurrencePath(
      MavenEvidenceTestEnvironment env, String artifact, String classifier)
      throws IOException {
    String filename = artifact + "-1.0.0" + (classifier.isEmpty() ? "" : "-" + classifier);
    return MavenEvidenceTestEnvironment.canonical(env.seededRepository()
        .resolve("com/example").resolve(artifact).resolve("1.0.0").resolve(filename + ".jar"));
  }

  private static List<Map<String, Object>> rows(Map<String, Object> response) {
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> rows =
        (List<Map<String, Object>>) response.get("rows");
    return rows;
  }

  private static List<String> rowArtifactIds(Map<String, Object> response) {
    return rows(response).stream().map(row -> (String) row.get("artifactId")).toList();
  }

  private static void assertRowIds(Map<String, Object> response, String... expected) {
    List<String> actual = rowArtifactIds(response);
    // Compare as sets-with-multiplicity-permissive: order is path-sorted.
    assertEquals(List.of(expected).stream().sorted().toList(),
        actual.stream().sorted().toList(), String.valueOf(actual));
  }

  // X-model-a (CR8): a version supplied ONLY by dependencyManagement
  // resolves - the raw extractor silently dropped the dependency.
  @Test
  void xModelAManagedVersionResolves() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencyManagement>
            <dependencies>
              <dependency><groupId>com.example</groupId><artifactId>managed</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
            </dependencies>
          </dependencyManagement>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>managed</artifactId><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "managed", "1.0.0", "", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "managed", ""))));
    assertRowIds(response, "managed");
  }

  // X-model-b (CR8): a dependency declared ONLY in a seeded PARENT POM
  // resolves through inheritance.
  @Test
  void xModelBParentDependenciesInherited() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <parent>
            <groupId>com.example</groupId>
            <artifactId>fixture-parent</artifactId>
            <version>1.0.0</version>
            <relativePath/>
          </parent>
          <artifactId>fixture</artifactId>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedPom(env.seededRepository(),
        "com.example", "fixture-parent", "1.0.0", """
            <packaging>pom</packaging>
            <dependencies>
              <dependency><groupId>com.example</groupId><artifactId>parentdep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
            </dependencies>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "parentdep", "1.0.0", "", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "parentdep", ""))));
    assertRowIds(response, "parentdep");
  }

  // X-model-c (CR8): a ${property} dependency version interpolates from the
  // project's own properties.
  @Test
  void xModelCPropertyInterpolation() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <properties><dep.version>1.0.0</dep.version></properties>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>interp</artifactId><version>${dep.version}</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "interp", "1.0.0", "", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "interp", ""))));
    assertRowIds(response, "interp");
  }

  // X-model-d (D10/G7): an activeByDefault profile's dependency IS
  // resolved (real-Maven semantics, fires because no explicit sibling
  // activates), while the response stays REQUEST-derived - the implicit
  // profile never appears in activeMavenProfiles.
  @Test
  void xModelDActiveByDefaultFiresAndEchoIsRequestDerived() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>bydefault</id>
              <activation><activeByDefault>true</activeByDefault></activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>abddep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "abddep", "1.0.0", "", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "abddep", ""))));
    assertRowIds(response, "abddep");
    // G7: the response profile fields stay REQUEST-DERIVED - the implicitly
    // activated profile never appears in activeMavenProfiles.
    assertEquals("[prod]",
        String.valueOf(response.get("activeMavenProfiles")));
  }

  // d2 (H5): activeByDefault is SUPPRESSED when an explicit sibling
  // activates - the bydefault dependency is absent from the rows.
  @Test
  void xModelD2ActiveByDefaultSuppressedByExplicitSibling() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>byname</id>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>namedep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
            <profile>
              <id>bydefault</id>
              <activation><activeByDefault>true</activeByDefault></activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>abddep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "namedep", "1.0.0", "", "<dependencies/>");
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "abddep", "1.0.0", "", "<dependencies/>");
    String request = successRequest(env, List.of(occurrencePath(env, "namedep", "")))
        .replace("\"activeProfiles\": [\"prod\"]", "\"activeProfiles\": [\"byname\"]");
    Map<String, Object> response = resolve(env, request);
    assertRowIds(response, "namedep");
    assertFalse(rowArtifactIds(response).contains("abddep"),
        "activeByDefault must be suppressed by the explicit sibling");
  }

  // d3 (H5): the same suppression under a PROPERTY-activated sibling fired
  // from the request's userProperties.
  @Test
  void xModelD3ActiveByDefaultSuppressedByPropertySibling() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>propfired</id>
              <activation>
                <property><name>flag</name><value>on</value></property>
              </activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>propdep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
            <profile>
              <id>bydefault</id>
              <activation><activeByDefault>true</activeByDefault></activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>abddep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "propdep", "1.0.0", "", "<dependencies/>");
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "abddep", "1.0.0", "", "<dependencies/>");
    String request = successRequest(env, List.of(occurrencePath(env, "propdep", "")))
        .replace("\"properties\": {\"profile\": \"prod\"}",
            "\"properties\": {\"flag\": \"on\", \"profile\": \"prod\"}");
    Map<String, Object> response = resolve(env, request);
    assertRowIds(response, "propdep");
    assertFalse(rowArtifactIds(response).contains("abddep"),
        "activeByDefault must be suppressed by the property-activated sibling");
  }

  // e1 (D10): a property-activated profile FIRES off the request's
  // properties (userProperties).
  @Test
  void xModelE1PropertyProfileFires() throws IOException {
    MavenEvidenceTestEnvironment env = propprofileEnv();
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "propdep", "1.0.0", "", "<dependencies/>");
    String request = successRequest(env, List.of(occurrencePath(env, "propdep", "")))
        .replace("\"properties\": {\"profile\": \"prod\"}",
            "\"properties\": {\"flag\": \"on\", \"profile\": \"prod\"}");
    Map<String, Object> response = resolve(env, request);
    assertRowIds(response, "propdep");
  }

  // e1-negative (H5): the same POM with NO matching request property does
  // NOT fire, SILENTLY - a zero-row success, no error (pins the silent
  // direction).
  @Test
  void xModelE1NegativePropertyAbsentSilent() throws IOException {
    MavenEvidenceTestEnvironment env = propprofileEnv();
    Map<String, Object> response = resolve(env,
        MavenEvidenceRequests.validForNoOccurrences(env));
    assertRowIds(response);
    assertEquals("[]", String.valueOf(response.get("rows")));
  }

  private static MavenEvidenceTestEnvironment propprofileEnv() {
    return MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>propfired</id>
              <activation>
                <property><name>flag</name><value>on</value></property>
              </activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>propdep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """);
  }

  // e2 (D11/H4): a jdk-activated profile fails CLOSED with the classified
  // code - never a host-dependent decision. The message assertion is the
  // H4 marker-reword arm: the classification rides the version-pinned
  // 3.9.11 activator message, and a version bump that rewords it fails
  // THIS cell loudly (K7 RED set), never silently in production.
  @Test
  void xModelE2JdkActivationCoded() throws IOException {
    MavenEvidenceTestEnvironment env = activatorEnv("<jdk>17</jdk>", "jdkdep");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/jdkdep.jar"))));
    assertEquals("profile_activation_unsupported", failure.code());
    assertTrue(failure.getMessage().startsWith(
            "Failed to determine Java version for profile "),
        failure.getMessage());
  }

  // e3 (D13/H2): an os-activated profile is caught by the PRE-SCAN - the
  // activator would otherwise decide from the HOST's Os.OS_NAME constants.
  @Test
  void xModelE3OsActivationCoded() throws IOException {
    MavenEvidenceTestEnvironment env = activatorEnv(
        "<os><name>Linux</name></os>", "osdep");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/osdep.jar"))));
    assertEquals("profile_activation_unsupported", failure.code());
    assertTrue(failure.getMessage().contains("os activation"), failure.getMessage());
  }

  // e4 (D13/H3): file activation - BOTH the exists and the missing arms
  // reach the same coded rejection; the activator would otherwise read the
  // host filesystem (an absolute exists path was probed to FIRE).
  @Test
  void xModelE4FileActivationCodedBothArms() throws IOException {
    MavenEvidenceTestEnvironment exists =
        activatorEnv("<file><exists>/etc/hosts</exists></file>", "filedep1");
    MavenEvidenceFailure existsFailure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(exists, successRequest(exists, List.of("/nonexistent/f1.jar"))));
    assertEquals("profile_activation_unsupported", existsFailure.code());
    MavenEvidenceTestEnvironment missing =
        activatorEnv("<file><missing>/nonexistent/probe</missing></file>", "filedep2");
    MavenEvidenceFailure missingFailure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(missing, successRequest(missing, List.of("/nonexistent/f2.jar"))));
    assertEquals("profile_activation_unsupported", missingFailure.code());
  }

  private static MavenEvidenceTestEnvironment activatorEnv(
      String activationXml, String depArtifact) {
    return MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>activator</id>
              <activation>ACTIVATION</activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>DEP</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """.replace("ACTIVATION", activationXml).replace("DEP", depArtifact));
  }

  // f' (F2/H4): an absent PARENT is a coded effective-model failure.
  @Test
  void xModelFAbsentParentCoded() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <parent>
            <groupId>com.example</groupId>
            <artifactId>absent-parent</artifactId>
            <version>1.0.0</version>
            <relativePath/>
          </parent>
          <artifactId>fixture</artifactId>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/x.jar"))));
    assertEquals("effective_model_unresolved", failure.code());
  }

  // g' (F2/H4): a version-less dependency that dependencyManagement does
  // NOT manage is a CODED rejection - the raw extractor silently dropped
  // it (the old wrong-acceptance arm becomes a wrong-rejection NEVER).
  @Test
  void xModelGVersionlessDependencyCoded() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>versionless</artifactId><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/v.jar"))));
    assertEquals("effective_model_unresolved", failure.code());
  }

  // X-model-h (F2): an import-scope BOM from the seeded repository manages
  // the dependency version (concrete-version import; ranges are the coded
  // boundary in SeededModelResolver).
  @Test
  void xModelHImportScopeBomManagedVersion() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencyManagement>
            <dependencies>
              <dependency>
                <groupId>com.example</groupId><artifactId>deps-bom</artifactId><version>1.0.0</version>
                <type>pom</type><scope>import</scope>
              </dependency>
            </dependencies>
          </dependencyManagement>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>bomdep</artifactId><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedPom(env.seededRepository(),
        "com.example", "deps-bom", "1.0.0", """
            <packaging>pom</packaging>
            <dependencyManagement>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>bomdep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </dependencyManagement>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "bomdep", "1.0.0", "", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "bomdep", ""))));
    assertRowIds(response, "bomdep");
  }

  // X-model-i (F3): a repository declared ONLY in a seeded PARENT is
  // rejected during model building - the raw-POM check never saw it.
  @Test
  void xModelIParentNetworkRepositoryRejected() throws IOException {
    MavenEvidenceTestEnvironment env = parentRepoEnv("""
        <repositories>
          <repository><id>parent-remote</id><url>https://198.51.100.9/m2</url></repository>
        </repositories>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/x.jar"))));
    assertEquals("remote_repository_forbidden", failure.code());
    assertTrue(failure.getMessage().contains("parent-remote"), failure.getMessage());
  }

  // X-model-i' (H1/K2): the (id,url) discrimination - a parent re-declares
  // the id `central` with a foreign URL and is still rejected; only the
  // EXACT super-POM pair passes the whitelist.
  @Test
  void xModelICentralIdForeignUrlRejected() throws IOException {
    MavenEvidenceTestEnvironment env = parentRepoEnv("""
        <repositories>
          <repository><id>central</id><url>https://evil.example.com/maven2</url></repository>
        </repositories>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/x.jar"))));
    assertEquals("remote_repository_forbidden", failure.code());
    assertTrue(failure.getMessage().contains("central"), failure.getMessage());
  }

  private static MavenEvidenceTestEnvironment parentRepoEnv(String repositoryXml) {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <parent>
            <groupId>com.example</groupId>
            <artifactId>repo-parent</artifactId>
            <version>1.0.0</version>
            <relativePath/>
          </parent>
          <artifactId>fixture</artifactId>
        </project>
        """);
    try {
      MavenEvidenceTestEnvironment.seedPom(env.seededRepository(),
          "com.example", "repo-parent", "1.0.0", repositoryXml);
    } catch (IOException error) {
      throw new IllegalStateException(error);
    }
    return env;
  }

  // P7c (H5): explicitly naming the activeByDefault profile's OWN id keeps
  // IT active - the selector switches from the suppressed-default branch to
  // the activated-ids branch.
  @Test
  void xModelDP7cExplicitSelfIdKeepsDefaultProfileActive() throws IOException {
    MavenEvidenceTestEnvironment env = abProfilesEnv();
    String request = successRequest(env, List.of(occurrencePath(env, "abddep", "")))
        .replace("\"activeProfiles\": [\"prod\"]", "\"activeProfiles\": [\"bydefault\"]");
    Map<String, Object> response = resolve(env, request);
    assertRowIds(response, "abddep");
  }

  // X-model-identity (F7/G3): the continuity arm - rebuilding the
  // UNMODIFIED standard fixture's effective model extracts exactly the
  // dependency list the raw extractor produced before the fold (order,
  // versions, types, scopes, no exclusions); no feature cell regressions
  // can hide behind extraction changes.
  @Test
  void xModelIdentityStandardFixtureExtractionUnchanged() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.instance();
    List<MavenProjectPoms.MavenDependency> extracted =
        SeededEffectiveModel.extractDependencies(env.projectPom(),
            Path.of(MavenEvidenceTestEnvironment.canonical(env.seededRepository())),
            List.of(), Map.of());
    List<String> expected = List.of(
        "com.example:classifier:1.0.0:tests:jar:runtime",
        "com.example:direct:1.0.0::jar:runtime",
        "com.example:provided-only:1.0.0::jar:provided",
        "com.example:test-only:1.0.0::jar:test");
    List<String> actual = extracted.stream().map(MavenEffectiveModelTest::keyOf).sorted().toList();
    assertEquals(expected, actual, String.valueOf(actual));
    assertTrue(extracted.stream().allMatch(d -> d.exclusions().isEmpty()));
  }

  // R-F1 (REVIEW_244_3 implementation review, probed): a lineage parent
  // that DefaultModelBuilder could consume via <relativePath> from the
  // HOST filesystem (FileModelSource implements ModelSource2) must never
  // be consumed - every lineage parent goes through the jailed resolver
  // and its D13 pre-scan. The host-decoy file at the relative path is
  // silently benign; the SEEDED parent carries an os-activated profile,
  // so only the resolver path produces the coded rejection.
  @Test
  void xModelRelativePathHostDecoyNeverConsumed() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <parent>
            <groupId>com.example</groupId>
            <artifactId>repo-parent</artifactId>
            <version>1.0.0</version>
            <relativePath>../decoy-pom.xml</relativePath>
          </parent>
          <artifactId>fixture</artifactId>
        </project>
        """);
    // The host decoy at the relative path: a VALID, benign POM that the
    // ModelSource2 path would consume and never report.
    Files.writeString(env.root().resolve("decoy-pom.xml"), """
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>repo-parent</artifactId>
          <version>1.0.0</version>
        </project>
        """);
    // The seeded parent the jail must reach: os-activated profile inside.
    MavenEvidenceTestEnvironment.seedPom(env.seededRepository(),
        "com.example", "repo-parent", "1.0.0", """
            <packaging>pom</packaging>
            <profiles>
              <profile>
                <id>hostguard</id>
                <activation><os><name>Linux</name></os></activation>
                <dependencies>
                  <dependency><groupId>com.example</groupId><artifactId>dependent</artifactId><version>1.0.0</version></dependency>
                </dependencies>
              </profile>
            </profiles>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/x.jar"))));
    assertEquals("profile_activation_unsupported", failure.code());
    assertTrue(failure.getMessage().contains("os activation"), failure.getMessage());
  }

  // R-F2 (REVIEW_244_3, probed): the exclusion selector must COMPOSE with
  // the default scope/optional pruning, never replace it - one root with
  // an exclusion, a sibling subtree whose POM declares an OPTIONAL
  // transitive that the seed deliberately omits (real classpaths never
  // carried it): resolution must succeed and the optional artifact must
  // be absent.
  @Test
  void exclusionSelectorComposesWithOptionalPruning() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency>
              <groupId>com.example</groupId><artifactId>neverpresent</artifactId><version>1.0.0</version><scope>runtime</scope>
              <exclusions><exclusion><groupId>com.example</groupId><artifactId>neverlisted</artifactId></exclusion></exclusions>
            </dependency>
            <dependency><groupId>com.example</groupId><artifactId>optroot</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "neverpresent", "1.0.0", "", "<dependencies/>");
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "optroot", "1.0.0", "", """
            <dependencies>
              <dependency>
                <groupId>com.example</groupId><artifactId>hidden-optional</artifactId><version>1.0.0</version>
                <optional>true</optional>
              </dependency>
            </dependencies>
        """);
    Map<String, Object> response = resolve(env, successRequest(env, List.of(
        occurrencePath(env, "neverpresent", ""),
        occurrencePath(env, "optroot", ""))));
    assertRowIds(response, "neverpresent", "optroot");
    assertFalse(rowArtifactIds(response).contains("hidden-optional"));
  }

  // R3-F1 (round-3 implementation review): every folded fix ships WITH
  // its regression cell - except the R2-F2 strict decode, whose revert to
  // lenient decoding would re-silence the U+FFFD mutation and pass the
  // whole suite. A project POM with a malformed UTF-8 tail (lone 0xC3) is
  // a coded invalid_pom naming the invalid encoding, never a silently
  // mutated preimage.
  @Test
  void strictUtf8ProjectPomCoded() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    Files.write(env.projectPom(), new byte[] {
        0x3C, 0x70, 0x72, 0x6F, 0x6A, 0x65, 0x63, 0x74, 0x3E, 0x63, (byte) 0xC3});
    Path seeded = Path.of(MavenEvidenceTestEnvironment.canonical(env.seededRepository()));
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> SeededEffectiveModel.extractDependencies(env.projectPom(),
            seeded, List.of(), Map.of()));
    assertEquals("invalid_pom", failure.code());
    assertTrue(failure.getMessage().contains("not valid UTF-8"), failure.getMessage());
  }

  private static String keyOf(MavenProjectPoms.MavenDependency dependency) {
    return dependency.groupId() + ":" + dependency.artifactId() + ":"
        + dependency.version() + ":" + dependency.classifier() + ":"
        + dependency.type() + ":" + dependency.scope();
  }

  private static MavenEvidenceTestEnvironment abProfilesEnv() {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <profiles>
            <profile>
              <id>byname</id>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>namedep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
            <profile>
              <id>bydefault</id>
              <activation><activeByDefault>true</activeByDefault></activation>
              <dependencies>
                <dependency><groupId>com.example</groupId><artifactId>abddep</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
              </dependencies>
            </profile>
          </profiles>
        </project>
        """);
    try {
      MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
          "com.example", "namedep", "1.0.0", "", "<dependencies/>");
      MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
          "com.example", "abddep", "1.0.0", "", "<dependencies/>");
    } catch (IOException error) {
      throw new IllegalStateException(error);
    }
    return env;
  }

  // X-model-j (G2/G4): an activeProfile id that exists in NO POM and in no
  // external profile is ACCEPTED and ECHOED (replay fidelity: the response
  // attests the recorded command line), with rows deriving only from real
  // profile activation.
  @Test
  void xModelJPhantomProfileAcceptedAndEchoed() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    String request = successRequest(env, List.of(
        MavenEvidenceTestEnvironment.canonical(env.directJar())))
        .replace("\"activeProfiles\": [\"prod\"]", "\"activeProfiles\": [\"no-such\"]");
    Map<String, Object> response = resolve(env, request);
    assertRowIds(response, "direct");
    assertTrue(String.valueOf(response.get("activeMavenProfiles")).contains("no-such"),
        String.valueOf(response.get("activeMavenProfiles")));
    assertDoesNotThrow(() -> MavenEvidenceJson.stringify(response));
  }

  // R10 (CR9): a test-jar typed dependency selects the classifier `tests`
  // through the resolver's artifact-type registry (Maven 3.9.11 default
  // handler) - the raw extractor dropped the type and requested the
  // unclassified jar.
  @Test
  void r10TestJarTypeSelectsTestsClassifier() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency>
              <groupId>com.example</groupId><artifactId>typed</artifactId><version>1.0.0</version>
              <type>test-jar</type><scope>runtime</scope>
            </dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "typed", "1.0.0", "tests", "<dependencies/>");
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "typed", "tests"))));
    assertRowIds(response, "typed");
    assertEquals("tests", rows(response).get(0).get("classifier"));
  }

  // R10d (F5): an UNKNOWN dependency type is a coded rejection - the
  // registry degrades it to null (probed) and the old path would have
  // silently requested an unclassified jar.
  @Test
  void r10dUnknownTypeCoded() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency>
              <groupId>com.example</groupId><artifactId>bundledep</artifactId><version>1.0.0</version>
              <type>bundle</type><scope>runtime</scope>
            </dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> resolve(env, successRequest(env, List.of("/nonexistent/b.jar"))));
    assertEquals("invalid_project_dependency", failure.code());
    assertTrue(failure.getMessage().contains("bundle"), failure.getMessage());
  }

  // S' (CR7): project-level dependency EXCLUSIONS reach the resolver - the
  // excluded transitive artifact is never requested, even though it is
  // absent from the seed (the old path failed missing_seeded_artifact).
  @Test
  void sPrimeExclusionsHonored() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency>
              <groupId>com.example</groupId><artifactId>excl</artifactId><version>1.0.0</version>
              <scope>runtime</scope>
              <exclusions>
                <exclusion><groupId>com.example</groupId><artifactId>hidden-transitive</artifactId></exclusion>
              </exclusions>
            </dependency>
          </dependencies>
        </project>
        """);
    // excl's POM descriptor pulls hidden-transitive, which is NOT seeded;
    // the exclusion must keep the resolver from ever asking for it.
    MavenEvidenceTestEnvironment.seedArtifact(env.seededRepository(),
        "com.example", "excl", "1.0.0", "", """
            <dependencies><dependency><groupId>com.example</groupId><artifactId>hidden-transitive</artifactId><version>1.0.0</version></dependency></dependencies>
            """);
    Map<String, Object> response = resolve(env,
        successRequest(env, List.of(occurrencePath(env, "excl", ""))));
    assertRowIds(response, "excl");
    assertFalse(rowArtifactIds(response).contains("hidden-transitive"));
  }
}
