package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.Model;
import org.apache.maven.model.building.DefaultModelBuilder;
import org.apache.maven.model.building.DefaultModelBuilderFactory;
import org.apache.maven.model.building.DefaultModelBuildingRequest;
import org.apache.maven.model.building.ModelBuildingException;
import org.apache.maven.model.building.ModelBuildingRequest;
import org.apache.maven.model.building.ModelProblem;
import org.w3c.dom.Document;

/**
 * Offline effective-model dependency extraction (PLAN-244 D9/D10/D11/D13,
 * the CR7/CR8/CR9 corrigible core): build the effective model of the raw
 * project POM against the seeded repository so dependencyManagement,
 * parent inheritance, property interpolation, exclusions, and typed
 * dependencies all follow real-Maven semantics (maven-model-builder 3.9.11,
 * digest-pinned by the pom; it needs no ServiceLookup and no settings.xml).
 *
 * <p>Profile policy (D10/D11/D13): the request's {@code activeProfiles} feed
 * {@code activeProfileIds} and its {@code properties} map feeds
 * {@code userProperties} - interpolation and property activation replay the
 * recorded invocation; SYSTEM properties stay EMPTY so nothing
 * host-dependent enters model building; real-Maven activeByDefault
 * suppression semantics apply; jdk/os/file activations fail closed (os and
 * file via the {@link MavenProjectPoms#rejectActivatorProfiles} pre-scan,
 * jdk via the version-pinned marker inside {@link #build}).
 *
 * <p>Pipeline position (K5, one order of record): hardened raw read →
 * repository policy → D13 raw pre-scan → model build (the seeded
 * {@link SeededModelResolver} handles lineage fetch, hardened reads,
 * pre-scans, jail whitelist, and coded failures) → dependency extraction.
 */
final class SeededEffectiveModel {

  /**
   * The version-pinned classifiers of jdk-activation failures
   * (maven-model-builder 3.9.11, JdkVersionProfileActivator; the
   * digest-pinned pom keeps 3.9.11 fixed; the e2 marker arm goes RED loudly
   * if a version bump ever rewords arm 1 - PLAN-244 H4. REVIEW_244_3
   * R2-F3: arm 2 (the invalid-range-spec message) is UNREACHABLE under the
   * D11 empty-system-properties policy - it only fires when java.version
   * is present, and as a WARNING it never throws - it stays as
   * defense-in-depth against a future policy change and is NOT
   * cell-pinned.
   */
  private static final List<String> JDK_ACTIVATION_MARKERS = List.of(
      "Failed to determine Java version for profile ",
      "Failed to determine JDK activation for profile ");

  private SeededEffectiveModel() {}

  /**
   * Extract the effective model's direct dependencies for the project POM.
   */
  static List<MavenProjectPoms.MavenDependency> extractDependencies(
      Path projectPom, Path seededRepository, List<String> activeProfiles,
      Map<String, String> userProperties) {
    // K5 chain, steps 1-4: ONE hardened read, then repository policy and
    // the raw-arm pre-scan over the SAME parsed document whose text the
    // builder consumes (REVIEW_244_3 R-F3 - no admit-vs-consume divergence).
    String text = MavenProjectPoms.readPomText(projectPom, "project POM");
    Document raw = MavenProjectPoms.readPomDocument(text, "project POM");
    MavenProjectPoms.validateProjectRepositories(raw, seededRepository);
    MavenProjectPoms.rejectActivatorProfiles(raw);

    Model effective = build(text, projectPom, seededRepository,
        activeProfiles, userProperties);

    List<MavenProjectPoms.MavenDependency> dependencies = new ArrayList<>();
    for (Dependency dependency : effective.getDependencies()) {
      dependencies.add(extract(dependency));
    }
    return List.copyOf(dependencies);
  }

  private static MavenProjectPoms.MavenDependency extract(Dependency dependency) {
    String groupId = nullSafe(dependency.getGroupId());
    String artifactId = nullSafe(dependency.getArtifactId());
    String version = nullSafe(dependency.getVersion());
    // X-model-g': a dependency the raw extractor silently DROPPED is a
    // coded reject here - a missing version that no dependencyManagement
    // supplied can never resolve.
    if (version.isEmpty() || version.startsWith("${")) {
      throw new MavenEvidenceFailure("effective_model_unresolved",
          "dependency " + groupId + ":" + artifactId
              + " has no resolvable version in the effective model"
              + (version.isEmpty() ? " (no version, dependencyManagement does not "
                  + "manage it)" : " (uninterpolated property " + version + ")"));
    }
    String classifier = dependency.getClassifier() == null
        ? "" : dependency.getClassifier();
    String type = dependency.getType() == null || dependency.getType().isEmpty()
        ? "jar" : dependency.getType();
    String scope = dependency.getScope() == null || dependency.getScope().isEmpty()
        ? "compile" : dependency.getScope();
    List<MavenProjectPoms.Exclusion> exclusions = new ArrayList<>();
    for (org.apache.maven.model.Exclusion exclusion :
        dependency.getExclusions()) {
      exclusions.add(new MavenProjectPoms.Exclusion(
          nullSafe(exclusion.getGroupId()), nullSafe(exclusion.getArtifactId())));
    }
    return new MavenProjectPoms.MavenDependency(
        groupId, artifactId, version, classifier, type, scope,
        List.copyOf(exclusions));
  }

  private static Model build(
      String text, Path projectPom, Path seededRepository,
      List<String> activeProfiles, Map<String, String> userProperties) {
    DefaultModelBuilder builder = new DefaultModelBuilderFactory().newInstance();
    DefaultModelBuildingRequest request = new DefaultModelBuildingRequest();
    request.setModelSource(new org.apache.maven.model.building.StringModelSource(text));
    request.setActiveProfileIds(new ArrayList<>(activeProfiles));
    Properties userProps = new Properties();
    userProps.putAll(userProperties);
    request.setUserProperties(userProps);
    // D11: system properties stay EMPTY - the os activator's Os.OS_NAME
    // fallback and file activation are pre-scanned away; a jdk-activated
    // profile surfaces as a coded failure through the marker below.
    request.setSystemProperties(new Properties());
    // #328: maven-model-builder 3.10.x hardening (#12948/#12953, sandboxed
    // activation #13112/#13114, issue apache/maven#13347): a model built
    // at VALIDATION_LEVEL_MINIMAL is treated as a REPOSITORY-resolved POM,
    // which kills property-activated profiles (the request's userProperties
    // no longer fire them). The 3.9.11 semantics return at
    // VALIDATION_LEVEL_MAVEN_2_0 - the upstream-recommended embedder
    // workaround until an explicit request flag is public API.
    request.setValidationLevel(ModelBuildingRequest.VALIDATION_LEVEL_MAVEN_2_0);
    request.setModelResolver(new SeededModelResolver(seededRepository));
    try {
      return builder.build(request).getEffectiveModel();
    } catch (ModelBuildingException error) {
      throw classify(error);
    }
  }

  /**
   * H4 taxonomy: jdk-activation problems map to
   * {@code profile_activation_unsupported} via the version-pinned markers;
   * every other model failure maps to {@code effective_model_unresolved}.
   */
  private static MavenEvidenceFailure classify(ModelBuildingException error) {
    for (ModelProblem problem : error.getProblems()) {
      String message = problem.getMessage();
      if (message != null && JDK_ACTIVATION_MARKERS.stream().anyMatch(message::startsWith)) {
        return new MavenEvidenceFailure("profile_activation_unsupported",
            message, error);
      }
    }
    return new MavenEvidenceFailure("effective_model_unresolved",
        "cannot build the effective model: " + error.getMessage(), error);
  }

  private static String nullSafe(String value) {
    return value == null ? "" : value.trim();
  }
}
