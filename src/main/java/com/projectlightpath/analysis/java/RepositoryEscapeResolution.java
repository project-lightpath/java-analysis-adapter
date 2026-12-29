package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * The repository lane's consult folds — the family-4 composition of
 * {@link EscapeResolutionConsult}'s generic decoded predicates. A
 * separate class by the lint budget's demand (the GodClass WMC gate):
 * the generic predicates stay in the consult, the lane's arm-parity
 * folds live here, and the layer keeps thin one-line call sites.
 */
final class RepositoryEscapeResolution {

  private RepositoryEscapeResolution() {}

  /**
   * The requesting file's escape-blindness term (family 4's closure
   * rule): the facts-gated blindness stands UNLESS the mirror lifted
   * the file AND the member correspondence holds — the SAME term the
   * abstention reach and the admission's same-package arm ride (the
   * arm-parity drift rule, one predicate two consumers).
   */
  static boolean requestingEscapeBlind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
        && !(EscapeResolutionConsult.blindnessLifted(scanner, file)
            && EscapeResolutionConsult.memberCorrespondenceHolds(scanner, file));
  }

  /**
   * The own-requesting decline: the facts-gated blindness stands
   * UNLESS the mirror lifted the file AND no decoded same-file
   * namesake exists (none — the admit proceeds; a decoded namesake —
   * the PROVEN shadow declines).
   */
  static boolean ownRequestingDecline(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    return MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
        && !(EscapeResolutionConsult.blindnessLifted(scanner, file)
            && !EscapeResolutionConsult.decodedFileDeclaresTypeNamed(
                    scanner, file, null, simpleName));
  }

  /**
   * The occurrence veto's decoded Query-namesake fold: a decoded
   * same-CU/enclosing member, same-package top-level, or
   * inherited-member namesake (through the extended interfaces) owns
   * the visible occurrence. The supers loop FAILS CLOSED on unlifted
   * escape-bearing super files — the sibling folds' own discipline
   * (an unlifted super's declarations are invisible to every view;
   * the reach's super term carries the abstention either way, this
   * is the defense-in-depth consistency fold). Inert on unlifted
   * files.
   */
  static boolean decodedQueryNamesakeShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName,
      List<String> superTypes) {
    // IMPORT PRECEDENCE: an explicit single-type import of the name
    // outranks the same-package namesake (JLS 6.4.1) — the
    // same-package arm yields; the same-CU arm STANDS (a same-CU or
    // inherited type outranks the import, so it must fire even with
    // the import present).
    boolean importWins =
        !scanner.importedTypes(simpleName, file).isEmpty();
    if (EscapeResolutionConsult.decodedFileDeclaresTypeNamed(
            scanner, file, ownerTypeName, simpleName)) {
      return true;
    }
    if (!importWins
        && EscapeResolutionConsult.decodedSamePackageNamesake(
               scanner, file, simpleName)) {
      return true;
    }
    for (String superType : superTypes) {
      SourceMetadataScannerState.SourceFile superFile = sourceFileNamed(
          scanner, superType);
      if (superFile == null) {
        continue;
      }
      if (unliftedEscapePresent(scanner, superFile)) {
        return true;
      }
      if (EscapeResolutionConsult.decodedFileDeclaresTypeNamed(
              scanner, superFile, superType, simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The same-package namesake shadow: a visible namesake, or a
   * sibling whose escape lane decides — an UNLIFTED escape-bearing
   * sibling keeps the raw decline; a LIFTED sibling's decoded
   * top-level view carries the namesake (or its absence — the
   * benign-escape admit resumes). Per-deciding-file; PACKAGE-WIDE by
   * design.
   */
  static boolean samePackageQueryShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    // The per-sibling fold hoisted: the package-wide decoded probe
    // (decodedSamePackageNamesake) does not depend on WHICH sibling
    // invokes it — one call under the requesting file's memo key
    // (the per-sibling invocation was O(n^2) in package size; the
    // per-sibling terms left in the stream are the cheap raw ones).
    boolean decodedNamesake =
        EscapeResolutionConsult.decodedSamePackageNamesake(
            scanner, file, simpleName);
    return decodedNamesake
        || scanner.files().stream()
            .filter(c -> c.packageName().equals(file.packageName()))
            .filter(c -> !c.typeName().equals(file.typeName()))
            .anyMatch(c -> c.simpleTypeName().equals(simpleName)
                || (MintArbitrationImportGuards.unicodeEscapePresent(scanner, c)
                    && !EscapeResolutionConsult.blindnessLifted(scanner, c)));
  }

  /** One same-package sibling's escape-shadow decision (see above). */
  static boolean siblingEscapeDecidesShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidate,
      String simpleName) {
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, candidate)
        && !EscapeResolutionConsult.blindnessLifted(scanner, candidate)) {
      return true;
    }
    return EscapeResolutionConsult.decodedSamePackageNamesake(
        scanner, candidate, simpleName);
  }

  /**
   * An UNLIFTED escape-bearing same-package sibling keeps the reach
   * term open (the per-deciding-file closure).
   */
  static boolean unliftedEscapeSiblingPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return scanner.files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .filter(candidate -> !candidate.typeName().equals(file.typeName()))
        .anyMatch(candidate -> MintArbitrationImportGuards
            .unicodeEscapePresent(scanner, candidate)
            && !EscapeResolutionConsult.blindnessLifted(scanner, candidate));
  }

  /**
   * TRUE when some same-package sibling carries a raw eligible
   * escape (lifted or not — the VETO lane opens for lifted siblings
   * too: their decoded views are exactly what the veto serves).
   */
  static boolean escapeSiblingPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return scanner.files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .filter(candidate -> !candidate.typeName().equals(file.typeName()))
        .anyMatch(candidate -> MintArbitrationImportGuards
            .unicodeEscapePresent(scanner, candidate));
  }

  /** An UNLIFTED escape-bearing file keeps its reach term open. */
  static boolean unliftedEscapePresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
        && !EscapeResolutionConsult.blindnessLifted(scanner, file);
  }

  /**
   * One extended interface's Query-shadow decision (the per-deciding-
   * file fold): an UNLIFTED escape-bearing super file keeps the raw
   * fail-close; a LIFTED one resolves through the decoded member view
   * (an escaped Query member type PROVES the inherited shadow; none —
   * this super file does not decline); an escape-free super keeps the
   * raw scan's answer.
   */
  static boolean superFileQueryShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superFile,
      String superType, boolean rawShadow) {
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, superFile)) {
      return !EscapeResolutionConsult.blindnessLifted(scanner, superFile)
          || EscapeResolutionConsult.decodedFileDeclaresTypeNamed(
              scanner, superFile, superType, "Query");
    }
    return rawShadow;
  }

  /**
   * The decoded occurrence arm of the @Query admission: the matched
   * mirror member's rendered annotations carry one of the canonical
   * names — the escape-spelled annotation shape the raw probes
   * cannot see (the layer's own fabrication guard). Ambiguity
   * returns FALSE here and the abstention carries through the
   * reach's correspondence conjunct (never a DEFINITE default
   * backing over an unprovable surface).
   */
  static boolean decodedOccurrenceAnnotated(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String memberName,
      java.util.Set<String> canonicalNames) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
      return false;
    }
    java.util.Optional<List<String>> annotations =
        EscapeResolutionConsult.decodedMemberAnnotationNames(
            scanner, file, memberName);
    if (annotations.isEmpty()) {
      return false;
    }
    return annotations.get().stream().anyMatch(canonicalNames::contains);
  }

  private static SourceMetadataScannerState.SourceFile sourceFileNamed(
      SourceMetadataScanner scanner, String typeName) {
    return scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals(typeName))
        .findFirst().orElse(null);
  }
}
