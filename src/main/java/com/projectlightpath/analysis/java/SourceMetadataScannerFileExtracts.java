package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.AnonymousType;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;

/**
 * Per-file extracts reused across one analysis run (issue #11).
 * Contract: reuse requires raw-source equality AND the same
 * implicit-class routing flag (#191 — {@code typeContaining} is
 * mode-dependent); the value holds no {@link SourceFile} and no
 * {@link Path} (weak-key retention — derived data plus the
 * raw-source identity reference only); the map is static, path-keyed,
 * and parallel-safe (synchronized fill; different content replaces
 * the entry).
 */
final class SourceMetadataScannerFileExtracts {
  private static final Map<Path, SourceMetadataScannerFileExtracts> CACHE =
      Collections.synchronizedMap(new WeakHashMap<>());

  /** Field declaration captured once per file for visibility lookups. */
  record FieldCandidate(
      int fieldOffset,
      String sharedType,
      String declarators,
      String declaration,
      String fieldOwner) {}

  /** Field declaration captured once per file for initializer attribution. */
  record InitializerField(
      int matchStart, int equalsOffset, int end, int line, String name, String declaration) {}

  private final String rawSource;
  private final boolean implicitClass;
  private final String unitName;
  private final String structuralSource;
  private final String literalMaskedSource;
  private final int[] bracePositions;
  private final int[] braceDepths;
  private final Map<Integer, Integer> fieldInitializerEnds = new HashMap<>();
  private String declarationMaskedSource;
  private List<TypeInfo> typeDeclarations;
  private PermitsTypeDeclarations.Authority typeDeclarationAuthority;
  private List<MethodInfo> methods;
  private List<MethodInfo> constructors;
  private List<AnonymousType> anonymousTypes;
  private List<InitializerField> initializerFields;
  private List<FieldCandidate> fieldCandidates;
  private List<String> importedNames;
  private Set<String> onDemandImportPackages;
  private final Map<Integer, SourceMetadataScannerTextLayer16.ContainingName> typeContaining =
      new HashMap<>();
  private final Map<Integer, MethodInfo> methodContaining = new HashMap<>();
  private Map<Integer, Integer> localOrdinals;

  private SourceMetadataScannerFileExtracts(SourceFile file) {
    this.rawSource = file.source();
    this.implicitClass = file.implicitClass();
    this.unitName = unitNameOf(file.path());
    this.structuralSource = file.structuralSource();
    this.literalMaskedSource = JavaSourceText.maskStringLiterals(structuralSource);
    List<Integer> positions = new ArrayList<>();
    List<Integer> depths = new ArrayList<>();
    int depth = 0;
    for (int index = 0; index < literalMaskedSource.length(); index++) {
      char character = literalMaskedSource.charAt(index);
      if (character == '{') {
        depth++;
      } else if (character == '}') {
        depth = Math.max(0, depth - 1);
      } else {
        continue;
      }
      positions.add(index);
      depths.add(depth);
    }
    bracePositions = positions.stream().mapToInt(Integer::intValue).toArray();
    braceDepths = depths.stream().mapToInt(Integer::intValue).toArray();
  }

  /**
   * Returns the extracts for one file, reusing the entry for this run.
   * Raw text equality subsumes every derived component EXCEPT the
   * implicit-class routing flag (#191, CodeRabbit PR #198): the same
   * bytes route compact at release 25 and normal below it, so the flag
   * is part of the reuse contract.
   */
  static SourceMetadataScannerFileExtracts of(SourceFile file) {
    synchronized (CACHE) {
      SourceMetadataScannerFileExtracts cached = CACHE.get(file.path());
      if (cached != null
          && cached.implicitClass == file.implicitClass()
          && cached.rawSource.equals(file.source())) {
        return cached;
      }
      SourceMetadataScannerFileExtracts created = new SourceMetadataScannerFileExtracts(file);
      CACHE.put(file.path(), created);
      return created;
    }
  }

  /** Whole-file structural source with string, char and text-block contents blanked. */
  String literalMaskedSource() {
    return literalMaskedSource;
  }

  /** Whole-file source with annotation arguments and literal contents blanked. */
  synchronized String declarationMaskedSource() {
    if (declarationMaskedSource == null) {
      // #246 item F (K131/K136): the literal mask runs BEFORE the
      // argument mask — a literal containing "@c(" could otherwise
      // desync the argument masker's delimiter walk through the rest
      // of the file (up to a later ")" inside a literal) and swallow
      // REAL method and constructor declarations (fabricated absence,
      // the incomplete-scan defect class).
      declarationMaskedSource = SourceMetadataScannerTextLayer07.maskAnnotationArguments(
          JavaSourceText.maskStringLiterals(structuralSource));
    }
    return declarationMaskedSource;
  }

  /** Brace depth over the literal-masked source before {@code index}. */
  int braceDepthAt(int index) {
    int limit = Math.min(index, literalMaskedSource.length());
    int low = 0;
    int high = bracePositions.length - 1;
    int selected = -1;
    while (low <= high) {
      int middle = (low + high) >>> 1;
      if (bracePositions[middle] < limit) {
        selected = middle;
        low = middle + 1;
      } else {
        high = middle - 1;
      }
    }
    return selected < 0 ? 0 : braceDepths[selected];
  }

  /** Memoized extent of the field initializer starting at {@code start}. */
  synchronized int fieldInitializerEnd(int start) {
    Integer cached = fieldInitializerEnds.get(start);
    if (cached != null) {
      return cached;
    }
    int end = SourceMetadataScannerTextLayer03.fieldInitializerEnd(literalMaskedSource, start);
    fieldInitializerEnds.put(start, end);
    return end;
  }

  /**
   * The #368 item-3 authority view: the declaration list actually
   * served (identical to {@link #typeDeclarations()}), whether the
   * parse-only index was made authoritative, and the parsed facts
   * keyed by declaration start. Memoized WITH the list in one pass.
   */
  synchronized PermitsTypeDeclarations.Authority typeDeclarationAuthority() {
    if (typeDeclarationAuthority == null) {
      // #368 item 2: the parse-only index is the kind/name authority,
      // fail-closed to the regex extraction (PermitsTypeDeclarations).
      // #368 item 6: the in-memory parse unit is named after the FILE
      // (the phantom-wrapper defect fix — a 25+ JVM's compact-unit
      // implicit class is named after the unit).
      typeDeclarationAuthority = PermitsTypeDeclarations.authority(
          rawSource, literalMaskedSource, implicitClass, unitName);
    }
    return typeDeclarationAuthority;
  }

  /**
   * The parse unit name of one file path: the file base name when it
   * is a valid ASCII identifier (the implicit wrapper a 25+ JVM
   * synthesizes for compact units is named after it; non-ASCII
   * identifiers would break {@code URI.create} in the in-memory file
   * object — the fresh-eyes Minor 7 receipt — so they fall back to
   * the fixed name and keep the R3 routing), never the retained
   * {@link Path} (the retention contract).
   */
  private static String unitNameOf(Path path) {
    Path fileName = path == null ? null : path.getFileName();
    // The recall pass's shared sanitization (JavaSourceText
    // .parseUnitName — the consult's divergent rule unified).
    return JavaSourceText.parseUnitName(
        fileName == null ? "" : fileName.toString(), "PermitsAstIndex");
  }

  synchronized List<TypeInfo> typeDeclarations() {
    if (typeDeclarations == null) {
      typeDeclarations = typeDeclarationAuthority().declarations();
    }
    return typeDeclarations;
  }

  synchronized List<MethodInfo> methods(SourceFile file) {
    if (methods == null) {
      methods = SourceMetadataScannerTextLayer13.extractMethods(file, declarationMaskedSource());
    }
    return methods;
  }

  synchronized List<MethodInfo> constructors(SourceFile file) {
    if (constructors == null) {
      constructors =
          SourceMetadataScannerTextLayer11.extractConstructors(file, declarationMaskedSource());
    }
    return constructors;
  }

  synchronized List<AnonymousType> anonymousTypes() {
    if (anonymousTypes == null) {
      anonymousTypes = SourceMetadataScannerTextLayer15.extractAnonymousTypes(
          literalMaskedSource, typeDeclarations());
    }
    return anonymousTypes;
  }

  synchronized List<InitializerField> initializerFields(SourceFile file) {
    if (initializerFields == null) {
      initializerFields =
          SourceMetadataScannerTextLayer15.extractInitializerFields(file, literalMaskedSource);
    }
    return initializerFields;
  }

  synchronized List<FieldCandidate> fieldCandidates(SourceFile file) {
    if (fieldCandidates == null) {
      fieldCandidates =
          SourceMetadataScannerReflectionLayer02.extractFieldCandidates(file, literalMaskedSource);
    }
    return fieldCandidates;
  }

  /** Memoized {@code typeContaining} for one offset; the computation is file-local. */
  String typeContaining(SourceFile file, int index) {
    return containingName(file, index).name();
  }

  /**
   * Memoized true nesting-join indexes of the containing type's
   * rendering (CR-2, PLAN-342 §9) — the positions the construction
   * APPENDS a {@code $}; EMPTY for the implicit-class branch (P16).
   */
  Set<Integer> typeContainingJoins(SourceFile file, int index) {
    return containingName(file, index).joinIndexes();
  }

  /** The memoized rendering+joins record for one offset. */
  private SourceMetadataScannerTextLayer16.ContainingName containingName(
      SourceFile file, int index) {
    synchronized (this) {
      SourceMetadataScannerTextLayer16.ContainingName cached = typeContaining.get(index);
      if (cached != null) {
        return cached;
      }
    }
    SourceMetadataScannerTextLayer16.ContainingName value =
        SourceMetadataScannerTextLayer16.computeContainingName(file, index);
    synchronized (this) {
      SourceMetadataScannerTextLayer16.ContainingName previous =
          typeContaining.putIfAbsent(index, value);
      return previous != null ? previous : value;
    }
  }

  /**
   * Memoized local-type ordinal lookup (PLAN-191 §8.1): the table is
   * built ONCE per file in a single declaration-order pass
   * (O(D²) total, one enclosingType scan per declaration), replacing
   * the former per-request rescans; a missing key is 1 (member types
   * and other non-locals).
   */
  synchronized int localTypeOrdinal(SourceFile file, int start) {
    if (localOrdinals == null) {
      localOrdinals = SourceMetadataScannerTextLayer15.buildLocalOrdinals(file);
    }
    return localOrdinals.getOrDefault(start, 1);
  }

  /** Memoized {@code methodContaining} for one offset; the computation is file-local. */
  MethodInfo methodContaining(SourceFile file, int index) {
    synchronized (this) {
      MethodInfo cached = methodContaining.get(index);
      if (cached != null) {
        return cached;
      }
    }
    MethodInfo value = SourceMetadataScannerTextLayer18.computeMethodContaining(file, index);
    synchronized (this) {
      MethodInfo previous = methodContaining.putIfAbsent(index, value);
      return previous != null ? previous : value;
    }
  }

  synchronized List<String> importedNames() {
    if (importedNames == null) {
      importedNames = SourceMetadataScannerTextLayer06.extractImportedNames(literalMaskedSource);
    }
    return importedNames;
  }

  synchronized Set<String> onDemandImportPackages() {
    if (onDemandImportPackages == null) {
      onDemandImportPackages =
          SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(literalMaskedSource);
    }
    return onDemandImportPackages;
  }
}
