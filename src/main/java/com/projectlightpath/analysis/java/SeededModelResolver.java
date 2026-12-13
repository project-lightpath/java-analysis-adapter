package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.Parent;
import org.apache.maven.model.Repository;
import org.apache.maven.model.building.ModelSource;
import org.apache.maven.model.resolution.ModelResolver;
import org.w3c.dom.Document;

/**
 * The jailed model source of the effective-model build (PLAN-244 D9/F2/F3/
 * H1/K4): every parent, BOM, and import the model builder resolves comes
 * from the seeded repository through the hardened POM reader and the D13
 * pre-scan; every repository the builder tries to register is the pinned
 * super-POM {@code central} pair or a coded jail rejection. The natural
 * implementation choice ({@code org.apache.maven.repository.internal.
 * DefaultModelResolver}) is package-private in 3.9.11, so this class is the
 * hand-written five-member surface the plan requires.
 */
final class SeededModelResolver implements ModelResolver {

  /** The super-POM's exact central declaration (pom-4.0.0.xml, 3.9.11). */
  private static final String CENTRAL_ID = "central";
  private static final String CENTRAL_URL = "https://repo.maven.apache.org/maven2";

  private final Path seededRepository;

  SeededModelResolver(Path seededRepository) {
    this.seededRepository = seededRepository.toAbsolutePath().normalize();
  }

  @Override
  public ModelSource resolveModel(String groupId, String artifactId, String version) {
    return fetch(groupId, artifactId, version);
  }

  @Override
  public ModelSource resolveModel(Parent parent) {
    return fetch(parent.getGroupId(), parent.getArtifactId(), parent.getVersion());
  }

  @Override
  public ModelSource resolveModel(Dependency dependency) {
    String version = dependency.getVersion();
    if (version == null
        || !(version.startsWith("[") || version.startsWith("("))) {
      // Concrete version: a direct seeded-repository fetch.
      return fetch(dependency.getGroupId(), dependency.getArtifactId(), version);
    }
    // Import-scope BOM with a version RANGE: range resolution requires
    // version-range machinery against the repository, which the offline
    // jail does not carry; fail closed rather than guess (X-model-h
    // boundary; concrete-version imports ARE supported through the branch
    // above).
    throw new MavenEvidenceFailure("effective_model_unresolved",
        "an import-scope dependency with a version range cannot be resolved "
            + "offline: " + dependency.getGroupId() + ":" + dependency.getArtifactId()
            + ":" + version);
  }

  @Override
  public void addRepository(Repository repository) {
    admitRepository(repository);
  }

  @Override
  public void addRepository(Repository repository, boolean replace) {
    admitRepository(repository);
  }

  @Override
  public ModelResolver newCopy() {
    return this;
  }

  /**
   * Every repository the model builder registers must be the exact super-POM
   * central pair (H1; inert under the file-only/offline resolution session)
   * - the membership is checked on BOTH the id and the url, because a
   * prepared POM can re-declare the id {@code central} with a foreign URL.
   * The rejection throws the UNCHECKED coded {@link MavenEvidenceFailure}
   * directly (K4): it escapes the model builder's narrow
   * InvalidRepositoryException catch and never joins the ModelBuildingException
   * taxonomy, so {@code remote_repository_forbidden} survives intact.
   */
  private void admitRepository(Repository repository) {
    if (repository == null) {
      return;
    }
    if (CENTRAL_ID.equals(repository.getId()) && CENTRAL_URL.equals(repository.getUrl())) {
      return;
    }
    throw new MavenEvidenceFailure("remote_repository_forbidden",
        "model building declared a repository outside the seeded jail: "
            + repository.getId() + " " + repository.getUrl());
  }

  private ModelSource fetch(String groupId, String artifactId, String version) {
    if (groupId == null || artifactId == null || version == null) {
      throw new MavenEvidenceFailure("effective_model_unresolved",
          "a model reference carries a null coordinate: " + groupId + ":"
              + artifactId + ":" + version);
    }
    Path directory = seededRepository;
    for (String component : groupId.split("\\.", -1)) {
      directory = directory.resolve(component);
    }
    Path pom = directory.resolve(artifactId).resolve(version)
        .resolve(artifactId + "-" + version + ".pom").normalize();
    if (!pom.startsWith(seededRepository)) {
      throw new MavenEvidenceFailure("effective_model_unresolved",
          "a model reference escapes the seeded repository: " + groupId + ":"
              + artifactId + ":" + version);
    }
    if (!java.nio.file.Files.isRegularFile(pom, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      // X-model-f': an absent parent/BOM is a coded failure of the model
      // layer, not an invalid POM and not a silently-dropped reference.
      throw new MavenEvidenceFailure("effective_model_unresolved",
          "model reference is absent from the seeded repository: " + groupId
              + ":" + artifactId + ":" + version);
    }
    // K5 lineage arm: the hardened admission+read and the D13 pre-scan run
    // BEFORE the model source is handed over, so no os/file-activated
    // profile in any lineage POM is ever evaluated pre-scan. The source is
    // a STRING source of the same hardened bytes on purpose
    // (REVIEW_244_3 R-F1, probed): FileModelSource implements ModelSource2,
    // and DefaultModelBuilder.readParentLocally resolves a child POM's
    // <relativePath> against the HOST filesystem and consumes that file
    // BEFORE consulting this resolver - a jail and pre-scan bypass. A
    // non-ModelSource2 source forces every lineage parent through this
    // fetch() (the builder's getParentPomFile returns null), and the builder
    // consumes exactly the bytes the hardened reader approved (R-F3:
    // one physical read, no admit-vs-consume divergence).
    String text = MavenProjectPoms.readPomText(pom, "seeded model POM");
    Document document = MavenProjectPoms.readPomDocument(text, "seeded model POM");
    MavenProjectPoms.rejectActivatorProfiles(document);
    return new org.apache.maven.model.building.StringModelSource(
        text, pom.toUri().toString());
  }
}
