package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The once-per-scan javac member group index (#246 item D, DFTIz).
 *
 * <p>Extracted from {@link JavacMemberCorrelation} as a behavior-identical
 * placement change the PMD GodClass metric forced (the metric diverges
 * across JVM majors and the lint lane is measured under the digest-pinned
 * Temurin 17; AGENTS): every method moved here verbatim, no behavioral
 * edit — receipts in RESOLUTION-246 §D.
 *
 * <p>Pre-refactor, {@code correlatedWithIndex} copied the same-file member
 * list PER CORRELATED METHOD (the observer-key walk's order-of-magnitude
 * waste at 1,000+ observers). The index builds one grouped map per
 * (file identity, owner type) per {@link JavacSourceSymbolIndex} and the
 * group lookup is a map get. RECORD-shaped composite keys (no string-join
 * separators — a path can contain any separator character): the owner key
 * is the absolute-normalized file identity (the R19-1 same-file
 * discipline, {@code JavacMainMethodAuthority.ownerResolvedInOwnFile}
 * precedent) plus the owner type; the group key is the name+kind+arity
 * triple the correlation loop filters on. The memo is keyed by the
 * {@code JavacSourceSymbolIndex} instance (the scan-scoped identity served
 * from the shared synchronized WeakHashMap in
 * {@code JavacSourceSymbolIndex.of} — the memo dies with its index);
 * the outer map follows the index's own synchronized-WeakHashMap pattern
 * and the inner map is a {@link ConcurrentHashMap} populated under
 * {@code computeIfAbsent} (JUnit parallel scheduling). Each group list is
 * built ONCE in the pre-refactor stream order and frozen — the
 * error-type pre-count, the unique-owner ambiguity guards, the
 * declaration-window discipline, the overload bijection, and the
 * build-failure suppression consume byte-identical lists.
 */
final class JavacMemberGroupIndex {

  /** The R19-1 same-file owner identity plus the owner type. */
  private record OwnerKey(java.nio.file.Path fileIdentity, String ownerType) {}

  /** The name+kind+arity group the correlation loop selects on. */
  private record GroupKey(String name, String kind, int arity) {}

  private static final Map<JavacSourceSymbolIndex,
      ConcurrentHashMap<OwnerKey, Map<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>>>>
      GROUPS_BY_INDEX = Collections.synchronizedMap(
          new java.util.WeakHashMap<>());

  private JavacMemberGroupIndex() {}

  /**
   * The name+kind+arity group from the once-per-scan index: the group
   * membership equals the pre-refactor inline stream
   * {@code sameFileOwnerMembers(...).filter(name).filter(kind&&arity)}
   * with identical ordering; an absent group returns the same empty list
   * the inline stream produced.
   */
  static List<JavacSourceSymbolIndex.MemberInfo> memberGroup(
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String indexName,
      String kind,
      int arity,
      JavacSourceSymbolIndex index) {
    java.nio.file.Path identity = file.path().toAbsolutePath().normalize();
    OwnerKey ownerKey = new OwnerKey(identity, ownerType);
    ConcurrentHashMap<OwnerKey, Map<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>>> byOwner =
        GROUPS_BY_INDEX.computeIfAbsent(index, key -> new ConcurrentHashMap<>());
    Map<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>> grouped =
        byOwner.computeIfAbsent(ownerKey, key -> buildOwnerGroupMap(file, ownerType, index));
    return grouped.getOrDefault(
        new GroupKey(indexName, kind, arity), List.of());
  }

  /**
   * Builds one owner's full group map ONCE: every same-file member of the
   * owner type, grouped by the name+kind+arity triple, in the
   * sameFileOwnerMembers stream order. The lists are frozen after the
   * single pass — subsequent correlated methods of the same owner (the
   * observer-key walk shapes) reuse the map without copying the member
   * list again.
   */
  private static Map<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>> buildOwnerGroupMap(
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      JavacSourceSymbolIndex index) {
    Map<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>> grouped =
        new LinkedHashMap<>();
    for (JavacSourceSymbolIndex.MemberInfo member
        : JavacMemberCorrelation.sameFileOwnerMembers(file, ownerType, index)) {
      grouped.computeIfAbsent(
              new GroupKey(member.name(), member.kind(),
                  member.parameterTypes().size()),
              key -> new ArrayList<>())
          .add(member);
    }
    for (Map.Entry<GroupKey, List<JavacSourceSymbolIndex.MemberInfo>> entry
        : grouped.entrySet()) {
      entry.setValue(List.copyOf(entry.getValue()));
    }
    return Collections.unmodifiableMap(grouped);
  }
}
