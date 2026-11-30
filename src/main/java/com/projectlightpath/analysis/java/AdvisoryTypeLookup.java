package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;

/**
 * Issue #71: advisory-driven type visibility over every DECLARED root.
 *
 * <p><b>RED_71 compile stub</b> — behavior-neutral by design: every
 * lookup returns empty and the fact join returns false. The GREEN_71
 * commit replaces this with the declared-root walker, the scope-labeled
 * answers, and the mention join (see docs/plans/PLAN-71.md).
 *
 * <p>Standing contract (issue #71): exclusion governs what is PUBLISHED
 * as production facts (#68 unchanged); explicit selection governs what
 * we can SEE for investigation — and everything seen carries its
 * provenance/scope label. Answers from this lookup are investigation
 * facts: they are never admitted to the default fact set, and a
 * labeled answer must not be promotable to a production fact by a
 * downstream join.
 */
public final class AdvisoryTypeLookup {

  private AdvisoryTypeLookup() {}

  /** Returns an advisory lookup for one analysis context. */
  public static AdvisoryTypeLookup of(AnalysisContext context) {
    return new AdvisoryTypeLookup();
  }

  /**
   * Resolves a named type wherever it is declared under ANY declared
   * root (included or excluded, any scope). Empty when no declaration
   * is found.
   */
  public Optional<AdvisoryTypeAnswer> resolve(String canonicalOrBinaryName) {
    return Optional.empty();
  }

  /** Declared-root {@code .java} files the read layer could not parse. */
  public List<String> unparsedDeclaredFiles() {
    return List.of();
  }

  /** Declared roots whose directory was unavailable at walk time. */
  public List<String> missingDeclaredRoots() {
    return List.of();
  }

  /**
   * The CVE-shaped join: whether any emitted fact names the resolved
   * type (identity fields, list-valued evidence attributes, evidence
   * symbols — see PLAN-71 for the normalization).
   */
  public AdvisoryReachability namedByFacts(
      AdvisoryTypeAnswer answer, SemanticCallFacts facts) {
    return new AdvisoryReachability(false, List.of(), List.of());
  }

  /**
   * One advisory resolution: the declared top-level type, the nested
   * segment of the query when present, and EVERY declaration site with
   * its own provenance label (duplicate declarations are never
   * collapsed).
   */
  public record AdvisoryTypeAnswer(
      String requestedName,
      String typeName,
      String nestedTypeName,
      List<DeclarationSite> sites) {
    public AdvisoryTypeAnswer {
      sites = List.copyOf(sites == null ? List.of() : sites);
    }

    /**
     * One declaration site. The scope label is a REQUIRED, non-blank
     * component — the non-strippable provenance constraint: no
     * construction path exists without it.
     */
    public record DeclarationSite(
        String displayPath,
        String sourceRootDeclaredPath,
        boolean sourceRootGenerated,
        String scopeLabel,
        boolean admittedToDefaultFacts) {
      public DeclarationSite {
        if (scopeLabel == null || scopeLabel.isBlank()) {
          throw new IllegalArgumentException("scope label must not be blank");
        }
      }
    }
  }

  /** The fact-mention join outcome, with the answer's scope labels carried. */
  public record AdvisoryReachability(
      boolean namedByFacts,
      List<String> basis,
      List<String> scopeLabels) {
    public AdvisoryReachability {
      basis = List.copyOf(basis == null ? List.of() : basis);
      scopeLabels = List.copyOf(scopeLabels == null ? List.of() : scopeLabels);
    }
  }
}
