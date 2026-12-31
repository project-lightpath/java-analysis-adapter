package com.projectlightpath.analysis.java;

import java.util.ArrayList;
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
 * scanner releases its index. A dotted holder (nested included) is
 * found through {@link #fileDeclaring}: the textual top-level keys name
 * the containing file, and only the file's javac facts decide that it
 * declares the name.
 */
final class TargetBindingScanIndex {

  private static final
      WeakHashMap<SourceMetadataScanner, TargetBindingScanIndex>
          SCAN_INDEX = new WeakHashMap<>();

  final List<SourceMetadataScannerState.SourceFile> walkedFiles;
  final Map<SourceMetadataScannerState.SourceFile,
      List<SourceMetadataScannerState.TypeInfo>> typeDeclarations =
          new HashMap<>();
  /**
   * The scanner's TEXTUAL top-level keys: read a holder through
   * fileDeclaring/holderFacts, never directly.
   */
  final Map<String, SourceMetadataScannerState.SourceFile>
      topLevelFiles = new HashMap<>();
  final Set<String> poisonedFqns = new HashSet<>();
  final Map<java.nio.file.Path, PermitsAstIndex.UnitFacts> unitFacts =
      new ConcurrentHashMap<>();
  private final Map<String, Placement> placements =
      new ConcurrentHashMap<>();

  /** One package's walked files: the placed ones, and the candidates javac may place there that cannot be read. */
  private record Placement(
      List<SourceMetadataScannerState.SourceFile> files,
      List<SourceMetadataScannerState.SourceFile> unplaceable) {}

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

  /**
   * The walked file whose javac facts declare the dotted type, top-level
   * or nested: the longest keyed prefix names the containing file, and
   * the key is the scanner's textual capture, so the file is accepted
   * only when its facts declare the FULL name. A duplicated key is
   * absent (poisoned), so it never resolves.
   */
  SourceMetadataScannerState.SourceFile fileDeclaring(String dotted) {
    for (String name = dotted; !name.isEmpty();
        name = TargetBindingSources.trailingParent(name)) {
      SourceMetadataScannerState.SourceFile file = topLevelFiles.get(name);
      if (file != null) {
        return TargetBindingSources.declaresType(
            unitFactsOf(file).types(), dotted) ? file : null;
      }
    }
    return null;
  }

  /**
   * The facts of the file declaring the dotted type; null when it is
   * unwalked or its unit does not parse cleanly.
   */
  PermitsAstIndex.UnitFacts holderFacts(String dotted) {
    SourceMetadataScannerState.SourceFile file = fileDeclaring(dotted);
    if (file == null) {
      return null;
    }
    PermitsAstIndex.UnitFacts facts = unitFactsOf(file);
    return TargetBindingSources.untrusted(facts) ? null : facts;
  }

  /**
   * The walked files javac places in the package. The scanner's package
   * is a textual capture that never decodes a unicode escape (JLS 3.3):
   * it misses an escaped package clause or keyword, an identifier-
   * ignorable character, and an escaped comment delimiter that hides the
   * real clause behind a decoy (or the decoy behind the real one). A
   * file whose textual package is not a plain ASCII dotted path — or is
   * empty while the package is not — or whose source contains a
   * backslash-u (a conservative substring test, never a parse of Java
   * syntax) is placed by its javac facts instead, never by its textual
   * package. A candidate that does not parse cleanly is not placed: its
   * package is unknowable, and javac rejects the unit. It is not dropped
   * either — {@link #unplaceableSiblings} lists it, so a lookup can
   * withhold.
   */
  List<SourceMetadataScannerState.SourceFile> filesInPackage(
      String packageName) {
    return placementOf(packageName).files();
  }

  /**
   * The walked files that do not parse cleanly and whose package javac
   * may place in the named one — the textual package may be folded by an
   * escape or an ignorable character, or the source carries an escape at
   * all: the package's supply cannot be read as complete without them.
   */
  List<SourceMetadataScannerState.SourceFile> unplaceableSiblings(
      String packageName) {
    return placementOf(packageName).unplaceable();
  }

  private Placement placementOf(String packageName) {
    return placements.computeIfAbsent(packageName, name -> {
      List<SourceMetadataScannerState.SourceFile> files =
          new ArrayList<>();
      List<SourceMetadataScannerState.SourceFile> unplaceable =
          new ArrayList<>();
      for (SourceMetadataScannerState.SourceFile file : walkedFiles) {
        String textual = file.packageName();
        boolean escaped = file.source().contains("\\u");
        if (!escaped && textual.equals(name)) {
          files.add(file);
        } else if (escaped || textualMayMisplace(textual, name)) {
          PermitsAstIndex.UnitFacts facts = unitFactsOf(file);
          if (TargetBindingSources.untrusted(facts)) {
            unplaceable.add(file);
          } else if (facts.scope().packageName().equals(name)) {
            files.add(file);
          }
        }
      }
      return new Placement(List.copyOf(files), List.copyOf(unplaceable));
    });
  }

  private static boolean textualMayMisplace(
      String textual, String packageName) {
    if (textual.isEmpty()) {
      return !packageName.isEmpty();
    }
    for (int i = 0; i < textual.length(); i++) {
      char c = textual.charAt(i);
      if (c >= 128 || !(Character.isLetterOrDigit(c)
          || c == '_' || c == '$' || c == '.')) {
        return true;
      }
    }
    return false;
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
