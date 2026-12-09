package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** One compiler-vs-textual accuracy cell for the javac resolver spike. */
record JavacResolverCell(
    String id,
    Family family,
    String siteFile,
    String owner,
    String method,
    int release,
    Map<String, String> sources,
    List<Map<String, String>> extraUnits,
    BaselineMode baselineMode,
    List<ExpectedSite> expectedSites) {

  JavacResolverCell {
    sources = Map.copyOf(sources);
    extraUnits = List.copyOf(extraUnits);
    expectedSites = List.copyOf(expectedSites);
  }

  /**
   * Pins each expected site to the javac site at the same ordinal. javac is the
   * authority; the textual baseline is then scored at those source positions.
   */
  JavacResolverCell alignedTo(JavacResolverResult result) {
    List<Object> sites = new ArrayList<>();
    sites.addAll(result.facts());
    sites.addAll(result.abstentions());
    sites.sort(Comparator.comparingInt(JavacResolverCell::offset));
    List<ExpectedSite> aligned = new ArrayList<>();
    for (int index = 0; index < expectedSites.size(); index++) {
      ExpectedSite site = expectedSites.get(index);
      int offset = site.offset() >= 0
          ? site.offset()
          : (index < sites.size() ? offset(sites.get(index)) : -1);
      aligned.add(new ExpectedSite(site.expectation(), site.serviceType(), offset));
    }
    return new JavacResolverCell(
        id, family, siteFile, owner, method, release, sources, extraUnits,
        baselineMode, aligned);
  }

  private static int offset(Object site) {
    if (site instanceof JavacResolverFact fact) {
      return fact.offset();
    }
    return ((JavacResolverAbstention) site).offset();
  }

  enum Family {
    PRECEDENCE, STATIC_OWNER, DOLLAR_OWNER, INCOMPLETE,
    ANNOTATION_NAME, ANNOTATION_ARGUMENT, TYPE_USE, TYPE_SHAPE, REFLECTION_SOURCE_BOUND
  }

  /**
   * How the textual baseline is measured for one cell. FROZEN reads the
   * pre-removal JSON capture; NONE records that no textual measurement
   * exists. (The LIVE_TEXTUAL mode — re-running the production textual
   * heuristics for the annotation/type-shape families — was removed with
   * issue #152; the frozen record keeps those cells' historical textual
   * facts, and the committed-record guard compares the javac path only.)
   */
  enum BaselineMode { FROZEN, NONE }

  boolean baselineAvailable() {
    return baselineMode != BaselineMode.NONE;
  }

  enum Expectation {
    DEFINITE, POSSIBLE, AMBIGUOUS, MISSING_INPUT, SHADOWED, NO_FACT,
    NON_LITERAL_FORNAME, UNRESOLVED_FORNAME
  }

  /** One expected load site. An offset of -1 is filled from the javac result. */
  record ExpectedSite(Expectation expectation, String serviceType, int offset) {
    ExpectedSite(Expectation expectation, String serviceType) {
      this(expectation, serviceType, -1);
    }
  }
}
