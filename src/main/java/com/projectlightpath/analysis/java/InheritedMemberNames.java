package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The inherited member-type NAMES machinery of the shadow guards
 * (#301, PLAN-301 D5/F2): the memoized per-(scanner, file, chain type)
 * name sets both shadow predicates consult, the positional-enclosure
 * test, and the per-level superclass member enumeration. EXTRACTED
 * from {@code InheritedSuperclassResolution} as a behavior-identical
 * placement change the PMD GodClass metric forced on the post-F2 tree
 * (WMC=51 over the threshold, measured under the digest-pinned
 * Temurin 17; the {@code JavacMemberGroupIndex} /
 * {@code JavacStrictMemberCorrelation} precedents — placement
 * documented per AGENTS; every rule moved here verdict-identical, the
 * predicates delegate through the package-private static forms).
 */
final class InheritedMemberNames {
  private InheritedMemberNames() {}

  /**
   * The MEMBER TYPE NAMES inherited into the chain of {@code typeName}'s
   * lexical enclosing scopes from EACH level's single-level superclass
   * (#301, PLAN-301 D5 — the shared admit decision's memoized inherited
   * arm). One memoized computation per (scanner, file, typeName,
   * includingSelf) serves every annotation name: the per-name match is a
   * live set-membership test, so one annotation's answer can never
   * contaminate another's. With {@code includingSelf} the ZEROTH level
   * (the type itself) is consulted — the JLS 6.3 body-scope rule
   * (inherited member types are in scope throughout the class body,
   * including method headers); without it only the {@code $}-enclosing
   * chain is consulted (the header-scope rule, JDK-4901280).
   *
   * <p>#301 CR round 1 (thread 4972623834, the K147 discipline): each
   * {@code $}-prefix is consulted ONLY when it names a type DECLARED in
   * the same file whose [start, end) POSITIONALLY contains the owner
   * type's start — never a bare {@code $}-name prefix ("a real
   * top-level type named {@code Repo$X} is not nested inside
   * {@code Repo}"). The INCLUDINGSELF zeroth level needs no such check:
   * it resolves the level name by FULL name through
   * typeHeader/typeDeclaration, so a {@code $}-named top-level type
   * reads its own header. {@code typeDeclaration}'s findFirst
   * ambiguity (a top-level {@code A$B} coexisting with a nested
   * {@code A→B}) is PRE-EXISTING in {@code typeHeader}; neither this
   * class nor its callers worsen or inherit it.
   *
   * <p>Fail direction: an unresolvable level contributes NO names —
   * decline, never fabrication. NO computeIfAbsent on the inner map:
   * the computation legitimately RE-ENTERS the memo for other keys
   * (resolving an enclosing prefix's superclass consults the chain
   * computation for that prefix), and CHM's bin locks turn same-bin
   * re-entry into "Recursive update" — the get/compute/putIfAbsent flow
   * allows benign duplicate computation instead (the LazySupplier
   * precedent). The memo is keyed by the scanner instance and dies
   * with it (the {@code JavacMemberGroupIndex} WeakHashMap pattern;
   * JUnit parallel scheduling).
   */
  static Set<String> inheritedMemberTypeNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      boolean includingSelf) {
    MemoKey key = new MemoKey(
        file.path().toAbsolutePath().normalize(), typeName, includingSelf);
    Map<MemoKey, Set<String>> byFile =
        INHERITED_MEMBER_NAMES.computeIfAbsent(
            scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    Set<String> cached = byFile.get(key);
    if (cached != null) {
      return cached;
    }
    Set<String> names = new HashSet<>();
    if (includingSelf) {
      addLevelMemberNames(scanner, file, typeName, names);
    }
    int cursor = typeName.length();
    while (true) {
      int dollar = typeName.lastIndexOf('$', cursor - 1);
      if (dollar < 0) {
        break;
      }
      String enclosing = typeName.substring(0, dollar);
      if (positionallyEncloses(scanner, file, typeName, enclosing)) {
        addLevelMemberNames(scanner, file, enclosing, names);
      }
      cursor = dollar;
    }
    Set<String> frozen = Set.copyOf(names);
    Set<String> winner = byFile.putIfAbsent(key, frozen);
    return winner != null ? winner : frozen;
  }

  /**
   * The positional-enclosure test: {@code enclosing} names a type
   * DECLARED in {@code file} whose [start, end) contains the owner
   * type's start — the {@code isImmediatelyEnclosedByInterface}
   * strict-containment arithmetic. Package-private (the
   * {@code levelInheritedMemberNames} widening precedent): the mint
   * arbiter's owner-chain superinterface walk (PLAN-370-CR12) reuses
   * the same guard so a top-level type merely NAMED with a
   * {@code $}-spelling is never treated as nested (the K147
   * discipline, one guard for every walk).
   */
  static boolean positionallyEncloses(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String enclosing) {
    Optional<SourceMetadataScannerState.TypeInfo> owner =
        scanner.typeDeclaration(file, typeName);
    Optional<SourceMetadataScannerState.TypeInfo> outer =
        scanner.typeDeclaration(file, enclosing);
    if (owner.isEmpty() || outer.isEmpty()) {
      return false;
    }
    return outer.orElseThrow().start() <= owner.orElseThrow().start()
        && owner.orElseThrow().start() < outer.orElseThrow().end();
  }

  /**
   * One level's inherited member-type names, fail-open on unresolvable.
   * Delegates to {@link InheritedSuperclassResolution}'s level
   * resolution (the AGENTS site-filter precedent and the JLS 8.2/8.5
   * accessibility discipline, K39/K40).
   */
  private static void addLevelMemberNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      Set<String> names) {
    InheritedSuperclassResolution.levelInheritedMemberNames(
        scanner, file, level, names);
  }

  /** The memo key: the file identity, the chain type, and the scope arm. */
  private record MemoKey(
      java.nio.file.Path fileIdentity, String typeName, boolean includingSelf) {}

  /** The per-scanner inherited-member-names memo (dies with the scanner). */
  private static final Map<SourceMetadataScanner,
      Map<MemoKey, Set<String>>> INHERITED_MEMBER_NAMES =
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
}
