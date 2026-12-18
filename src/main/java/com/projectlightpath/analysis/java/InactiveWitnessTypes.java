package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The inactive-candidate-type set of the observer witness channel
 * (#301, PLAN-301 D6 — thread 4923679865's observer-side sibling, the
 * DEFAULT disposition). EXTRACTED from
 * {@code BoundedFrameworkModelEntrypointFacts} as a behavior-identical
 * placement change the PMD GodClass metric forced on the post-D6 tree
 * (measured under the digest-pinned Temurin 17; the
 * {@code JavacStrictMemberCorrelation} / {@code JavacOverloadBijection}
 * precedents — placement documented per AGENTS).
 *
 * <p>A type is INACTIVE iff it has at least one matching candidate row
 * and EVERY matching row is {@code active == FALSE} — the DROP choice,
 * never POSSIBLE-retention, mirroring the injection channel's
 * fail-open ruling 4925229439: absent rows, null-active rows, and any
 * active row keep the child witnessing (a type with no matching row
 * never enters the set). Matching: {@code candidateType} ONLY (never
 * contracts), resolved through {@code canonicalType} against the
 * type's own file, generics-gated; an unresolvable or ambiguous
 * spelling matches NOTHING (fail-open — a DROP path must over-match
 * nothing, the decline-direction rule). A CROSS-FILE-AMBIGUOUS
 * spelling — an unqualified name that resolves against more than one
 * same-simple-named type in the scan — abstains when the row would
 * vote FALSE (an ambiguous FALSE row deactivates NOTHING; an ACTIVE
 * row keeps its veto regardless of ambiguity, so active children are
 * unchanged — the #301 CR-round-1 narrowed rule, PLAN-301 §8 F1).
 *
 * <p>Divergence receipts (PLAN-301 D6): the injection channel's
 * {@code inactiveOwner} ALSO treats profile mismatch as inactive; this
 * set is {@code active == FALSE} only (the routed thread's binding
 * contract) — profile-inactive children still witness here, bounded
 * follow-up scope. {@code candidateMetadataActive} is not reusable at
 * this granularity (it keys on a scanned {@code BeanCandidate}; the
 * witness walk holds type names) — the row-level all-rows-FALSE rule
 * mirrors its state combination exactly.
 */
final class InactiveWitnessTypes {
  private InactiveWitnessTypes() {}

  /**
   * The inactive witness types for one scan: empty on the non-Quarkus
   * arm (the observer channel is Quarkus-only) and when the context
   * carries no candidate rows.
   */
  static Set<String> inactiveWitnessTypes(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework) {
    if (framework != AnalysisContext.Framework.QUARKUS) {
      return Set.of();
    }
    List<AnalysisContext.BindingCandidateMetadata> rows =
        context.bindingCandidates();
    if (rows.isEmpty()) {
      return Set.of();
    }
    List<TypeSite> sites = new java.util.ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        sites.add(new TypeSite(file, scanner.typeContaining(file, type.start())));
      }
    }
    // Pass 1: each row's GLOBAL match count — an unqualified spelling
    // ("Child") resolves against every site's own file, so the same
    // row can match same-simple-named children across packages
    // (#301 CR round 1, thread 4972623824).
    int[] matchCounts = new int[rows.size()];
    for (TypeSite site : sites) {
      for (int i = 0; i < rows.size(); i++) {
        if (matches(rows.get(i), site, scanner)) {
          matchCounts[i]++;
        }
      }
    }
    // Pass 2: the narrowed abstain-on-ambiguity rule.
    Set<String> result = new HashSet<>();
    for (TypeSite site : sites) {
      if (typeInactive(rows, site, matchCounts, scanner)) {
        result.add(site.typeName());
      }
    }
    return Set.copyOf(result);
  }

  /** One type site of the matcher's two passes. */
  private record TypeSite(
      SourceMetadataScannerState.SourceFile file, String typeName) {}

  /**
   * One row's match against one type site: candidateType only, resolved
   * through {@code canonicalType} against the type's own file,
   * generics-gated; an unresolvable spelling matches NOTHING
   * (fail-open). The comparison is {@code $}-NORMALIZED on both sides
   * (#301 CR round 3, thread 4973039323): the loader accepts DOTTED
   * nested spellings ({@code demo.Outer.Child}) while the witness
   * walk's site names are BINARY forms ({@code demo.Outer$Child}) —
   * either spelling now matches. Boundary receipt: a package literally
   * containing {@code $} (legal, pathological) can collide with a
   * nested spelling — the over-match drops a witness, the
   * decline/lost-fact direction, never a false DEFINITE; the mirror
   * ACTIVE-row case wrongly keeps a witness, the admit-safe direction.
   */
  private static boolean matches(
      AnalysisContext.BindingCandidateMetadata row,
      TypeSite site,
      SourceMetadataScanner scanner) {
    if (BoundedFrameworkModelTypeParsing.hasGenericArguments(row.candidateType())) {
      return false;
    }
    Optional<String> canonical = BoundedFrameworkModelTypeParsing.canonicalType(
        row.candidateType(), site.file(), scanner);
    return canonical.isPresent()
        && canonical.orElseThrow().replace('$', '.')
            .equals(site.typeName().replace('$', '.'));
  }

  /**
   * One type's inactivity under the NARROWED abstain-on-ambiguity rule
   * (#301 CR round 1, thread 4972623824 — the review round's finding-1
   * fold): an ACTIVE row vetoes regardless of its own ambiguity
   * (exactly today's behavior — active children unchanged); an
   * AMBIGUOUS FALSE row (globally matching more than one type)
   * abstains entirely (the bot's requirement — a DROP path must
   * over-match nothing); an UNAMBIGUOUS FALSE row participates. A type
   * is inactive iff ≥1 participating FALSE row and every participating
   * row is FALSE.
   */
  private static boolean typeInactive(
      List<AnalysisContext.BindingCandidateMetadata> rows,
      TypeSite site,
      int[] matchCounts,
      SourceMetadataScanner scanner) {
    boolean anyRow = false;
    for (int i = 0; i < rows.size(); i++) {
      AnalysisContext.BindingCandidateMetadata row = rows.get(i);
      if (!matches(row, site, scanner)) {
        continue;
      }
      if (row.active() != Boolean.FALSE) {
        return false;
      }
      if (matchCounts[i] > 1) {
        continue;
      }
      anyRow = true;
    }
    return anyRow;
  }
}
