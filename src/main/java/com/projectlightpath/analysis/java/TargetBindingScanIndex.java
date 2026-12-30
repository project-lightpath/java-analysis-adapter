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
      String fqn = file.packageName().isEmpty()
          ? file.simpleTypeName()
          : file.packageName() + "." + file.simpleTypeName();
      topLevelFiles.put(fqn, file);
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

  /** The file's parsed unit facts, parsed once per scanner. */
  PermitsAstIndex.UnitFacts unitFactsOf(
      SourceMetadataScannerState.SourceFile file) {
    return unitFacts.computeIfAbsent(file.path(),
        path -> PermitsAstIndex.parse(file.source()));
  }
}
