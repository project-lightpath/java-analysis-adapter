package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The per-scanner memoized scan index (the WeakHashMap transplant):
 * the walked files, their type declarations, and their parsed unit
 * facts are computed once per scanner — the {@link TargetBindingSources}
 * consults read the index, never re-walk. Weak-keyed so a discarded
 * scanner releases its index.
 */
final class TargetBindingScanIndex {

  private static final
      WeakHashMap<SourceMetadataScanner, TargetBindingScanIndex>
          SCAN_INDEX = new WeakHashMap<>();

  final List<SourceMetadataScannerState.SourceFile> walkedFiles;
  final Map<SourceMetadataScannerState.SourceFile,
      List<SourceMetadataScannerState.TypeInfo>> typeDeclarations =
          new HashMap<>();
  final Map<String, SourceMetadataScannerState.SourceFile>
      topLevelFiles = new HashMap<>();
  final Set<String> poisonedFqns = new HashSet<>();
  final Map<java.nio.file.Path, PermitsAstIndex.UnitFacts> unitFacts =
      new ConcurrentHashMap<>();

  private TargetBindingScanIndex(SourceMetadataScanner scanner) {
    walkedFiles = WildcardBindingUniverse.walkedSources(scanner);
    for (SourceMetadataScannerState.SourceFile file : walkedFiles) {
      typeDeclarations.put(file,
          SourceMetadataScanner.typeDeclarations(file));
      for (SourceMetadataScannerState.TypeInfo type
          : typeDeclarations.get(file)) {
        if (WildcardBindingUniverse.isNested(file, type)) {
          continue;
        }
        // Every non-nested top-level type keys the map (a secondary
        // top-level type is findable); a duplicate FQN POISONS the
        // key — sticky at any count (the R11-2 duplicate-abstain
        // discipline: three files never re-key the third, m22).
        String fqn = file.packageName().isEmpty()
            ? type.name()
            : file.packageName() + "." + type.name();
        if (topLevelFiles.containsKey(fqn)
            || poisonedFqns.contains(fqn)) {
          topLevelFiles.remove(fqn);
          poisonedFqns.add(fqn);
        } else {
          topLevelFiles.put(fqn, file);
        }
      }
    }
  }

  /** The scanner's index, built once and cached (weak-keyed). */
  static TargetBindingScanIndex indexOf(SourceMetadataScanner scanner) {
    synchronized (SCAN_INDEX) {
      TargetBindingScanIndex cached = SCAN_INDEX.get(scanner);
      if (cached == null) {
        cached = new TargetBindingScanIndex(scanner);
        SCAN_INDEX.put(scanner, cached);
      }
      return cached;
    }
  }

  /** The file's parsed unit facts, parsed once per scanner under the file's OWN unit name — a compact unit's wrapper must never be phantom-named. */
  PermitsAstIndex.UnitFacts unitFactsOf(
      SourceMetadataScannerState.SourceFile file) {
    return unitFacts.computeIfAbsent(file.path(),
        path -> PermitsAstIndex.parse(file.source(),
            file.simpleTypeName()));
  }

  /**
   * True when any walked unit declares the dotted type name — the
   * qualifier-consult's establishment check (an unwalked external
   * qualifier's member supply withholds, never a decided claim).
   * Parses every walked file on first call (memoized per scanner).
   */
  boolean typeWalked(String dottedName) {
    for (SourceMetadataScannerState.SourceFile file : walkedFiles) {
      for (PermitsAstIndex.TypeFacts type
          : unitFactsOf(file).types()) {
        if (dottedName.equals(type.dottedName())) {
          return true;
        }
      }
    }
    return false;
  }
}
