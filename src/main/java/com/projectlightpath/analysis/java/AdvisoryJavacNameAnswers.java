package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Issue #211 (PLAN-211 §3.3 + §13, the CodeRabbit rounds): the
 * advisory lane's javac-first NAME answers — extracted from
 * {@link AdvisoryTypeLookup} at PMD's direction (the #94 extraction
 * precedent — behavior identical, placement documented in the
 * REFACTOR_211_04 commit message). The walk stays the sole source of
 * site truth; every answer derives from the index hit's own
 * declaration hierarchy — never from the query's spelling.
 *
 * <p>The decision ladder: the exact TOP_LEVEL hit for the raw query
 * wins (deriveQuery's precedence, mirrored on the index side); then
 * the enclosing top-level hits with the canonical-chain verdict; then
 * the MEMBER-hit re-derivation through the index's declared owner
 * hierarchy. The whole-spelling verdict requires a MEMBER-nested hit
 * whose CANONICAL declaration chain equals the requested segments;
 * the sites come from the enclosing hits merged with the walked key
 * sites (duplicates never collapse); a coverage-degraded index never
 * refutes what it could not see; every recovered site must exist in
 * the CURRENT walk.
 */
final class AdvisoryJavacNameAnswers {
  private final AdvisoryDeclaredRootWalk walk;
  private final AnalysisContext context;

  AdvisoryJavacNameAnswers(
      AdvisoryDeclaredRootWalk walk, AnalysisContext context) {
    this.walk = walk;
    this.context = context;
  }

  /**
   * The javac-first answer for one query, or empty when the textual
   * verdict stands (a top-level miss the ladder could not re-derive,
   * a coverage-degraded miss, or a join with no current-walk site).
   */
  Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer(
      AdvisoryJavacIndex index,
      String query,
      String topLevel,
      String nested,
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    // PLAN-211 §19 F3 (CodeRabbit 7O5T, the owner-present open cell +
    // R19-3/R19-5/R20-4 + the implementation review's finding 1): the
    // exact TOP_LEVEL resolve of the RAW query answers FIRST — the
    // coherence principle (one precedence rule across both
    // authorities; the index-side exceeds the walk-keyed rule on
    // secondary literal top-levels — the A10 recovery direction,
    // cell 16). A MULTI-entry (duplicate-flagged) resolve falls
    // through to the enclosing branch — never get(0); an exact hit
    // whose current-walk join comes up empty (a stale-deleted file)
    // also falls through (the arm-scope class: never lose the
    // enclosing branch's answer). SITES (implementation review
    // finding 1): when the walk SPLIT the raw query (nested != null),
    // the walked sites belong to the split OWNER — the exact
    // declaration's sites come from the exact join ALONE (the walked
    // split-owner files do not declare the exact name and must not be
    // listed as its declaration sites); only an UNSPLIT query (the
    // walk keyed the raw whole) unions the walked sites, which then
    // are the query's own.
    List<JavacSourceSymbolIndex.TypeInfo> exact =
        topLevelHits(index, query);
    if (exact.size() == 1) {
      List<AdvisoryDeclaredRootWalk.WalkedFile> exactSites =
          joinedSites(exact);
      List<AdvisoryDeclaredRootWalk.WalkedFile> merged =
          nested == null ? mergeSites(sites, exactSites) : exactSites;
      if (!merged.isEmpty()) {
        return Optional.of(new AdvisoryTypeLookup.AdvisoryTypeAnswer(
            query, query, null, false, orderedSites(merged)));
      }
    }
    List<JavacSourceSymbolIndex.TypeInfo> enclosing =
        topLevelHits(index, topLevel);
    if (enclosing.isEmpty()) {
      return reDerivedAnswer(index, query, sites);
    }
    boolean chainConfirmed = nested == null
        || confirmChainGroundedInWalk(index, topLevel, nested,
            candidateSpellings(query), sites);
    List<AdvisoryDeclaredRootWalk.WalkedFile> siteFiles =
        mergeSites(sites, joinedSites(enclosing));
    if (!chainConfirmed && coverageDegraded(index)) {
      // A coverage degradation (a capped or duplicate-poisoned group
      // leaves members unrecorded) never REFUTES what the index could
      // not see — but it still OWNS the enclosing-declaration sites
      // it saw (CodeRabbit B-69a, PLAN-211 §16 T5): the answer keeps
      // the merged enclosing sites with the chain verdict computed
      // from the merged walked sites (the same check resolve applies —
      // a textual chain confirmation still verifies), and the textual
      // fallback keeps the chain verdict. A site-less join still
      // falls to the textual verdict.
      if (siteFiles.isEmpty()) {
        return Optional.empty();
      }
      return Optional.of(new AdvisoryTypeLookup.AdvisoryTypeAnswer(
          query, topLevel, nested, chainUnverified(siteFiles, topLevel, nested),
          orderedSites(siteFiles)));
    }
    if (siteFiles.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new AdvisoryTypeLookup.AdvisoryTypeAnswer(
        query, topLevel, nested, !chainConfirmed,
        orderedSites(siteFiles)));
  }

  /**
   * The re-derivation branch: the query's top-level spelling resolves
   * no TOP-LEVEL index type — either the index genuinely misses the
   * top level, or the spelling-derived shape went nowhere reachable
   * (a dotted nested query whose progressive cut had no textual key
   * to stop at — the A10 envelope). Exact-name-first on the raw
   * query; then a MEMBER whole-spelling hit re-derives the
   * decomposition from the hit's own binary name and the index's
   * declared owner hierarchy. Empty means the textual verdict stands.
   */
  private Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> reDerivedAnswer(
      AdvisoryJavacIndex index,
      String query,
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    if (!sites.isEmpty()) {
      return Optional.empty();
    }
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> byFile =
        walkedFileByPath();
    // (The answer()-level exact-first branch answers the raw query's
    // TOP_LEVEL hit before this arm is reached — PLAN-211 §19 R19-4:
    // the former exact check is deleted here; its multi-entry
    // fall-through and empty-join fall-through live in answer().)
    // PLAN-211 §17 T7 (CodeRabbit B-CCrLT): filter the candidates to
    // CURRENT hits BEFORE selecting — the get(0) hit may be a deleted
    // file's while a surviving duplicate still declares the chain;
    // rejection applies only when NO usable candidate remains.
    List<JavacSourceSymbolIndex.TypeInfo> currentHit =
        candidateSpellings(query).stream()
            .map(index::resolve)
            .flatMap(List::stream)
            .filter(type -> "MEMBER".equals(type.nestingKind()))
            .filter(type -> byFile.containsKey(type.file()))
            .toList();
    if (currentHit.isEmpty()) {
      return Optional.empty();
    }
    JavacSourceSymbolIndex.TypeInfo hit = currentHit.get(0);
    String owner = topLevelOwner(index, hit.binaryName());
    if (owner == null) {
      return Optional.empty();
    }
    List<AdvisoryDeclaredRootWalk.WalkedFile> ownerSites =
        joinedSites(topLevelHits(index, owner));
    if (ownerSites.isEmpty()) {
      return Optional.empty();
    }
    // PLAN-211 §17 T8 (CodeRabbit B-CCrLd + the round-1 F1 dual-arm):
    // the WALK is the site-truth source — the chain confirmation
    // grounds in the CURRENT WALKED SOURCE, not the cached hit (the
    // hardcoded false confirmed content-stale declarations). A
    // content-stale hit degrades to UNVERIFIED with the sites
    // retained (abstention is the safe direction); a healthy chain
    // retells through the same declaresNestedChain the resolve
    // fallback uses.
    String derivedNested = hit.binaryName().substring(owner.length() + 1);
    boolean unverified = ownerSites.stream().noneMatch(file ->
        AdvisoryTypeLookup.declaresNestedChain(
            file.source(), owner, derivedNested));
    return Optional.of(new AdvisoryTypeLookup.AdvisoryTypeAnswer(
        query, owner, derivedNested, unverified,
        orderedSites(ownerSites)));
  }

  /**
   * PLAN-211 §17 T8 (CodeRabbit B-CCrLd + the round-1 F1 dual-arm):
   * the chain confirmation grounds in the CURRENT WALKED SOURCE —
   * the walk is the site-truth source (the cached advisory index is
   * not content-invalidated). A `memberChainHits` record counts only
   * when at least one MERGED CURRENT SITE retells the chain through
   * the same `declaresNestedChain` the resolve fallback applies: a
   * file-current but content-stale hit degrades to UNVERIFIED (the
   * §16 T5 answer shape), never a fabricated confirmation. The
   * healthy path is byte-identical (a genuine index hit retells on
   * its own current declaration — corpus-verified, PLAN-211 §17 F3
   * records the retellability narrowing).
   */
  private boolean confirmChainGroundedInWalk(
      AdvisoryJavacIndex index,
      String topLevel,
      String nested,
      List<String> spellings,
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    if (memberChainHits(index, topLevel, nested, spellings).isEmpty()) {
      return false;
    }
    List<AdvisoryDeclaredRootWalk.WalkedFile> current =
        mergeSites(sites, joinedSites(topLevelHits(index, topLevel)));
    return !chainUnverified(current, topLevel, nested);
  }

  /**
   * The index's TOP-LEVEL hits for one name spelling: the enclosing
   * declarations for the sites — a MEMBER-nested hit (a nested type's
   * canonical spelling is dotted, so a mis-cut query can resolve only
   * the nested type) is not an enclosing declaration.
   */
  private static List<JavacSourceSymbolIndex.TypeInfo> topLevelHits(
      AdvisoryJavacIndex index, String name) {
    return index.resolve(name).stream()
        .filter(type -> "TOP_LEVEL".equals(type.nestingKind()))
        .toList();
  }

  /**
   * The whole-spelling hits that prove the queried nested chain: hits
   * whose INDEX-DECLARED nesting is MEMBER and whose CANONICAL
   * declaration chain equals the requested segments — the top-level,
   * then each {@code $}-separated nested segment as a direct member.
   * The canonical comparison cannot collide with a literal {@code $}
   * member name (`B$C` is not the chain [B, C] — its canonical name
   * keeps the {@code $}), and it preserves the pre-flip textual
   * verdict for the ambiguous binary spelling. Empty when the query
   * claims no nested remainder — the caller treats that as the
   * trivial confirm. PLAN-211 §16 T4 (CodeRabbit B-69Q, the main
   * arm): a hit confirms only when its FILE exists in THIS lookup's
   * current walk — a cached index's stale hit (its file deleted
   * between two lookups on the same context) never confirms a chain
   * the current walk does not declare.
   */
  private List<JavacSourceSymbolIndex.TypeInfo> memberChainHits(
      AdvisoryJavacIndex index,
      String topLevel,
      String nested,
      List<String> spellings) {
    if (nested == null) {
      return List.of();
    }
    String expectedCanonical = topLevel + "." + String.join(
        ".", nested.split("\\$", -1));
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> byFile =
        walkedFileByPath();
    return spellings.stream()
        .map(index::resolve)
        .flatMap(List::stream)
        .filter(type -> "MEMBER".equals(type.nestingKind()))
        .filter(type -> expectedCanonical.equals(type.canonicalName()))
        .filter(type -> byFile.containsKey(type.file()))
        .toList();
  }

  /**
   * PLAN-211 §16 T5 (F2): the chain verdict computed from the MERGED
   * WALKED SITES — the same check {@code resolve} applies. A textual
   * chain confirmation by a walked site still verifies (the flag is
   * NOT set unconditionally); the defensive branch covers the state
   * where the index omitted a duplicate group's member while a
   * current walked site declares the chain.
   */
  private static boolean chainUnverified(
      List<AdvisoryDeclaredRootWalk.WalkedFile> siteFiles,
      String topLevel,
      String nested) {
    return nested != null
        && siteFiles.stream().noneMatch(file ->
            AdvisoryTypeLookup.declaresNestedChain(
                file.source(), topLevel, nested));
  }

  /**
   * The candidate spellings one query resolves under (PLAN-211 §19 F4,
   * CodeRabbit 7O5t's multi-segment open cell): the raw spelling
   * FIRST, then for each boundary dot {@code i} (dots 1..i kept —
   * multi-segment packages keep their prefix dots) every later dot a
   * {@code $} — tried rightmost-boundary-BACKWARD so the
   * least-exotic, usually-correct spelling precedes. The index's
   * exact-map lookup safely discards wrong candidates (a {@code $} is
   * illegal in package spellings, so wrong-boundary candidates are
   * structurally non-keys, the one recorded default-package exception
   * being the §15 get(0) INFO note).
   */
  private static List<String> candidateSpellings(String query) {
    if (query.indexOf('.') < 0 || query.indexOf('$') < 0) {
      return List.of(query);
    }
    LinkedHashSet<String> spellings = new LinkedHashSet<>();
    spellings.add(query);
    List<Integer> dots = new ArrayList<>();
    for (int index = query.indexOf('.'); index >= 0;
        index = query.indexOf('.', index + 1)) {
      dots.add(index);
    }
    for (int position = dots.size() - 2; position >= 0; position--) {
      int boundary = dots.get(position);
      spellings.add(query.substring(0, boundary + 1)
          + query.substring(boundary + 1).replace('.', '$'));
    }
    return List.copyOf(spellings);
  }

  /**
   * The hit's top-level OWNER, derived from the index's own
   * declaration hierarchy: the longest {@code $}-prefix of the
   * member's binary name that resolves to a TOP-LEVEL index type —
   * a {@code $}-named top-level ({@code A$B}) wins over the
   * non-existent {@code demo.A}, and a nested type in the prefix
   * chain ({@code demo.A$B} when the owner is {@code demo.A}) is
   * MEMBER-kind and never matches. Null when no prefix is a declared
   * top-level type.
   */
  private static String topLevelOwner(
      AdvisoryJavacIndex index, String binaryName) {
    for (int position = binaryName.length() - 1; position > 0; position--) {
      if (binaryName.charAt(position) != '$') {
        continue;
      }
      String prefix = binaryName.substring(0, position);
      if (!topLevelHits(index, prefix).isEmpty()) {
        return prefix;
      }
    }
    return null;
  }

  /**
   * Whether the index's coverage is degraded (a group cap, a
   * duplicate-binary-name poisoning, or a failed group leaves
   * declarations unrecorded): such an index's nested MISSes never
   * override the textual verdict; its positive hits still confirm.
   */
  private static boolean coverageDegraded(AdvisoryJavacIndex index) {
    return index.diagnostics().stream().anyMatch(row ->
        "advisory_group_cap".equals(row.code())
            || "duplicate_binary_name".equals(row.code())
            || "advisory_group_failed".equals(row.code()));
  }

  /**
   * The walked sites for the keyed declarations merged with the index's
   * enclosing hits, deduplicated by walked-file identity — a nested
   * query retains every distinct enclosing site, including envelope-
   * hidden duplicates the walk's first-type key cannot see.
   */
  private static List<AdvisoryDeclaredRootWalk.WalkedFile> mergeSites(
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites,
      List<AdvisoryDeclaredRootWalk.WalkedFile> indexed) {
    LinkedHashSet<AdvisoryDeclaredRootWalk.WalkedFile> merged =
        new LinkedHashSet<>(sites);
    merged.addAll(indexed);
    return List.copyOf(merged);
  }

  /**
   * The walked files for the index's declarations, joined against
   * THIS lookup's current walk (its real-path identity map re-keyed
   * to the absolute-normalized spelling the extracted TypeInfo.file
   * carries — never the cached index's build-time site map, so a
   * file deleted between two lookups on the same context is never a
   * site): an index declaration with no walk site contributes no
   * site — a javac name answer never fabricates a site.
   */
  private List<AdvisoryDeclaredRootWalk.WalkedFile> joinedSites(
      List<JavacSourceSymbolIndex.TypeInfo> hits) {
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> byFile =
        walkedFileByPath();
    List<AdvisoryDeclaredRootWalk.WalkedFile> joined = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo hit : hits) {
      AdvisoryDeclaredRootWalk.WalkedFile site = byFile.get(hit.file());
      if (site != null) {
        joined.add(site);
      }
    }
    return joined.stream().distinct().toList();
  }

  /**
   * THIS lookup's current walk, keyed by the absolute-normalized file
   * spelling the extracted {@code TypeInfo.file()} carries — shared
   * by the site join and the PLAN-211 §16 T4 stale-hit validation.
   */
  private Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> walkedFileByPath() {
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> byFile =
        new LinkedHashMap<>();
    for (AdvisoryDeclaredRootWalk.WalkedFile file
        : walk.filesByIdentity().values()) {
      byFile.putIfAbsent(
          file.source().path().toAbsolutePath().normalize(), file);
    }
    return byFile;
  }

  /**
   * The declaration sites for one walked-file list, ordered by
   * governing-root specificity, then display path in natural String
   * order (Path.compareTo is segment-wise and can differ from
   * display-path string order) — the plan-pinned order, shared by the
   * walked key path and every index answer.
   */
  List<AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite> orderedSites(
      List<AdvisoryDeclaredRootWalk.WalkedFile> files) {
    List<AnalysisContext.SourceRoot> rootOrder =
        context.declaredRootsBySpecificity();
    Map<AnalysisContext.SourceRoot, Integer> rootIndex = new LinkedHashMap<>();
    for (int position = 0; position < rootOrder.size(); position++) {
      rootIndex.put(rootOrder.get(position), position);
    }
    record OrderedSite(
        int rootOrderIndex, AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site) {}
    List<OrderedSite> sites = new ArrayList<>();
    for (AdvisoryDeclaredRootWalk.WalkedFile file : files) {
      AnalysisContext.SourceRoot root = file.governingRoot();
      sites.add(new OrderedSite(
          rootIndex.getOrDefault(root, Integer.MAX_VALUE),
          new AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite(
              file.source().displayPath(),
              root.declaredPath(),
              root.generated(),
              root.scope().name().toLowerCase(Locale.ROOT)
                  + "/" + (root.included() ? "included" : "excluded"),
              file.admittedToDefaultFacts())));
    }
    sites.sort(java.util.Comparator
        .comparingInt((OrderedSite ordered) -> ordered.rootOrderIndex())
        .thenComparing(ordered -> ordered.site().displayPath()));
    return sites.stream().map(OrderedSite::site).toList();
  }
}
