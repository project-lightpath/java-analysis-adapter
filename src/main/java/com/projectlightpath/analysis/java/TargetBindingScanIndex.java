package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The per-scanner memoized scan index (#462, the §3.2 WeakHashMap
 * transplant): the walked files, their type declarations, and their
 * parsed unit facts are computed once per scanner — the
 * {@link TargetBindingSources} consults read the index, never
 * re-walk. Weak-keyed so a discarded scanner releases its index.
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
  final Map<java.nio.file.Path, PermitsAstIndex.UnitFacts> unitFacts =
      new HashMap<>();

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
        // top-level type is findable; a duplicate FQN across files
        // removes the key — the R11-2 duplicate-abstain discipline).
        String fqn = file.packageName().isEmpty()
            ? type.name()
            : file.packageName() + "." + type.name();
        if (topLevelFiles.put(fqn, file) != null) {
          topLevelFiles.remove(fqn);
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

  /** The file's parsed unit facts, parsed once per scanner (under the file's own unit name — the #368 item-6 phantom-wrapper receipt). */
  PermitsAstIndex.UnitFacts unitFactsOf(
      SourceMetadataScannerState.SourceFile file) {
    return unitFacts.computeIfAbsent(file.path(),
        path -> PermitsAstIndex.parse(file.source(),
            file.simpleTypeName()));
  }
}
