package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The #109 advisory index's assembly step (extracted from
 * {@link AdvisoryJavacIndex} for the GodClass lint boundary; behavior
 * identical): post-merge duplicate flagging and the lookup maps.
 *
 * <p>Post-merge duplicate flagging (REVIEW_109_1 finding 1): the
 * per-group extraction never sees a collision (the partition
 * guarantees it), so the ASSEMBLY groups the merged declarations by
 * binary name and flags every colliding entry — a FLAGGING LOOKUP
 * ONLY: entries are flagged IN PLACE (stable order), never
 * re-flattened; the answer order is the extraction order (group
 * index, then per-file order).
 */
final class AdvisoryJavacAssembly {

  private AdvisoryJavacAssembly() {}

  static AdvisoryJavacIndex assemble(
      List<JavacSourceSymbolIndex.TypeInfo> extracted,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, List<String>> errorCodesByFile,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile,
      Path repositoryRoot) {
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinary = new LinkedHashMap<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : extracted) {
      byBinary.computeIfAbsent(entry.binaryName(), ignored -> new ArrayList<>())
          .add(entry);
    }
    recordDuplicateRows(byBinary, diagnostics, sitesByFile, repositoryRoot);
    List<JavacSourceSymbolIndex.TypeInfo> declarations = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : extracted) {
      boolean duplicate = byBinary.get(entry.binaryName()).size() > 1;
      declarations.add(duplicate ? flaggedCopy(entry) : entry);
    }
    // The lookup maps key the SAME instances the declarations list
    // holds (the flagged copies): records compare by value, and a
    // flagged copy is not equal to its unflagged original — keying
    // the maps by the originals would silently drop binary-spelling
    // hits for duplicate declarations.
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byCanonical = new LinkedHashMap<>();
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinaryFlagged = new LinkedHashMap<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : declarations) {
      if (!"LOCAL".equals(entry.nestingKind())
          && !"ANONYMOUS".equals(entry.nestingKind())
          && !entry.canonicalName().isEmpty()) {
        byCanonical.computeIfAbsent(entry.canonicalName(), ignored -> new ArrayList<>())
            .add(entry);
      }
      byBinaryFlagged.computeIfAbsent(entry.binaryName(), ignored -> new ArrayList<>())
          .add(entry);
    }
    return new AdvisoryJavacIndex(List.copyOf(declarations),
        copyOfLists(byCanonical), copyOfLists(byBinaryFlagged),
        copyOfCodeLists(errorCodesByFile), List.copyOf(diagnostics),
        sitesByFile);
  }

  /**
   * One merged {@code duplicate_binary_name} row per colliding binary
   * name (deliberately expressed with a plain loop and
   * {@code String.join}, differently from the default build's
   * stream-rendered row — same information, no shared tile).
   */
  private static void recordDuplicateRows(
      Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinary,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile,
      Path repositoryRoot) {
    for (Map.Entry<String, List<JavacSourceSymbolIndex.TypeInfo>> group
        : byBinary.entrySet()) {
      List<JavacSourceSymbolIndex.TypeInfo> collisions = group.getValue();
      if (collisions.size() < 2) {
        continue;
      }
      // CodeRabbit round 3 on PR #115: each declaration is identified
      // by its SITE spelling (the walked file's display path, rendered
      // safely when absolute), not by an ambiguous basename.
      List<String> files = new ArrayList<>();
      for (JavacSourceSymbolIndex.TypeInfo entry : collisions) {
        files.add(siteSpelling(entry, sitesByFile, repositoryRoot));
      }
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "duplicate_binary_name",
          "binary name " + group.getKey() + " is declared in "
              + collisions.size() + " files: " + String.join(", ", files),
          files.get(0), 0, 0));
    }
  }

  /**
   * One declaration's site spelling for attribution: the walked file's
   * display path when it is relative, repository-relative when
   * absolute, and the basename when no walked site exists.
   */
  private static String siteSpelling(
      JavacSourceSymbolIndex.TypeInfo entry,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile,
      Path repositoryRoot) {
    AdvisoryDeclaredRootWalk.WalkedFile file = sitesByFile.get(entry.file());
    if (file == null) {
      return entry.file().getFileName().toString();
    }
    String display = file.source().displayPath();
    try {
      if (java.nio.file.Path.of(display).isAbsolute()) {
        return JavacSourceSymbolIndex.IndexRenderer.repositoryRelative(
            repositoryRoot, java.nio.file.Path.of(display));
      }
    } catch (java.nio.file.InvalidPathException error) {
      return entry.file().getFileName().toString();
    }
    return display;
  }

  private static JavacSourceSymbolIndex.TypeInfo flaggedCopy(
      JavacSourceSymbolIndex.TypeInfo entry) {
    return new JavacSourceSymbolIndex.TypeInfo(
        entry.canonicalName(), entry.binaryName(), entry.nestingKind(),
        entry.file(), entry.annotations(), entry.members(),
        new JavacSourceSymbolIndex.TypeShape(
            entry.shape().declarationKind(), entry.shape().errorType(), true,
            entry.shape().staticType(), entry.shape().publicType(),
            entry.shape().abstractType()),
        entry.supertypes());
  }

  private static <K, V> Map<K, List<V>> copyOfLists(Map<K, List<V>> source) {
    Map<K, List<V>> result = new LinkedHashMap<>();
    source.forEach((key, value) -> result.put(key, List.copyOf(value)));
    return Collections.unmodifiableMap(result);
  }

  private static Map<Path, List<String>> copyOfCodeLists(
      Map<Path, List<String>> codes) {
    Map<Path, List<String>> result = new LinkedHashMap<>();
    for (Map.Entry<Path, List<String>> entry : codes.entrySet()) {
      result.put(entry.getKey(), List.copyOf(entry.getValue()));
    }
    return Collections.unmodifiableMap(result);
  }
}
