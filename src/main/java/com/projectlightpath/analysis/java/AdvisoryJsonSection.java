package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Issue #108: renders the {@code --advisory} answer section of the
 * manual-analysis output document.
 *
 * <p>The section is INVESTIGATION output only (the #71 constraint
 * rides the schema): every declaration site carries its
 * non-strippable scope label, and the advisory-named type is never
 * admitted to the default fact set — the section is rendered FROM the
 * finished scan, never into it, so the fact set and diagnostics are
 * byte-identical with and without {@code --advisory} (pinned by the
 * E1(iv)-extension cell at the CLI path).
 *
 * <p>An unresolved query renders exactly {@code requestedName},
 * {@code resolved=false} and empty sites — no type name and no
 * fact-mention claim (the join needs an answer; nothing is fabricated
 * for a miss). Queries preserve CLI order, duplicates preserved.
 */
final class AdvisoryJsonSection {
  private AdvisoryJsonSection() {}

  /**
   * Renders the advisory answer section for the queried names against
   * one finished fact set: one query entry per name, plus the
   * advisory-local visibility lists ({@code unparsedDeclaredFiles},
   * {@code missingDeclaredRoots} — never {@code scan.diagnostics()},
   * which stays untouched).
   */
  static Map<String, Object> section(
      AdvisoryTypeLookup lookup, List<String> names, SemanticCallFacts facts) {
    List<Object> queries = new ArrayList<>();
    for (String name : names) {
      queries.add(query(lookup, name, facts));
    }
    Map<String, Object> section = new LinkedHashMap<>();
    section.put("queries", queries);
    section.put("unparsedDeclaredFiles", lookup.unparsedDeclaredFiles());
    section.put("missingDeclaredRoots", lookup.missingDeclaredRoots());
    return section;
  }

  /**
   * RED-stage stub for the review round-2 cells: the resolved-query
   * count for the stderr summary; not implemented yet.
   */
  static int resolvedCount(Map<String, Object> section) {
    return 0;
  }

  private static Map<String, Object> query(
      AdvisoryTypeLookup lookup, String name, SemanticCallFacts facts) {
    Map<String, Object> query = new LinkedHashMap<>();
    query.put("requestedName", name);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer = lookup.resolve(name);
    if (answer.isEmpty()) {
      query.put("resolved", false);
      query.put("sites", List.of());
      return query;
    }
    AdvisoryTypeLookup.AdvisoryTypeAnswer resolved = answer.get();
    query.put("resolved", true);
    query.put("typeName", resolved.typeName());
    if (resolved.nestedTypeName() != null) {
      query.put("nestedTypeName", resolved.nestedTypeName());
      query.put("nestedTypeUnverified", resolved.nestedTypeUnverified());
    }
    List<Object> sites = new ArrayList<>();
    for (AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site
        : resolved.sites()) {
      Map<String, Object> rendered = new LinkedHashMap<>();
      rendered.put("displayPath", site.displayPath());
      rendered.put("sourceRootDeclaredPath", site.sourceRootDeclaredPath());
      rendered.put("sourceRootGenerated", site.sourceRootGenerated());
      rendered.put("scopeLabel", site.scopeLabel());
      rendered.put("admittedToDefaultFacts", site.admittedToDefaultFacts());
      sites.add(rendered);
    }
    query.put("sites", sites);
    AdvisoryTypeLookup.AdvisoryReachability reachability =
        lookup.namedByFacts(resolved, facts);
    query.put("namedByFacts", reachability.namedByFacts());
    query.put("basis", reachability.basis());
    return query;
  }
}
