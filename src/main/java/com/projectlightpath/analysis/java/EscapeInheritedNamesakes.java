package com.projectlightpath.analysis.java;

/**
 * The consult's DECODED inherited-member walk — the mirror's
 * supertype view behind the shared fold (one half of the lint
 * budget's consult split; the folds stay in
 * {@link EscapeResolutionConsult}, the same-file namesake probes in
 * {@link EscapeDecodedNamesakes}, the member-annotation
 * correspondence in {@link EscapeMemberCorrespondence}). Fail-closed
 * on unlifted supertype files; FALSE on any unlifted requesting file.
 */
final class EscapeInheritedNamesakes {

  private EscapeInheritedNamesakes() {}

  /**
   * The decoded INHERITED-member namesake (the owner chain's direct
   * supertypes, single level per the AGENTS site-filter rule): the
   * mirror records each type's DIRECT SUPERTYPES javac-truth — the
   * walk sees through escape-spelled extends clauses and escape-
   * spelled member declarations alike; each supertype's declaring
   * file is consulted for a decoded member type of the name in the
   * supertype's own scope. An unlifted supertype file fails closed.
   */
  static boolean decodedInheritedNamesake(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (ownerTypeName != null
          && !type.binaryName().equals(ownerTypeName)
          && !type.canonicalName().equals(ownerTypeName)) {
        continue;
      }
      for (String supertype : type.supertypes()) {
        if (supertype == null || supertype.isBlank()
            || JavacSourceSymbolIndex.isImplicitSupertype(supertype)) {
          continue;
        }
        if (supertypesDeclareDecoded(scanner, supertype, simpleName)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * One file's MEMBER-ONLY decoded namesake: TRUE when the file's
   * mirror declares a member type of the given name in the named
   * owner's own scope (a TOP-LEVEL type in the file is NOT the
   * owner's member — JLS 6.4.1/8.1.5). Shared by the inherited walk
   * and the repository lane's super-file decision.
   */
  static boolean decodedMemberNamesakeOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    for (JavacSourceSymbolIndex.TypeInfo entry
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (!entry.nestingKind().equals("MEMBER")) {
        continue;
      }
      if (!EscapeDecodedNamesakes.simpleNameOf(entry.binaryName())
          .equals(simpleName)) {
        continue;
      }
      if (EscapeDecodedNamesakes.inEnclosingChain(entry, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * One supertype's decoded member namesake: the mirror entry for the
   * supertype's binary/canonical name, its declaring file's decoded
   * view (fail-closed when that file is unlifted escape-bearing).
   */
  private static boolean supertypesDeclareDecoded(
      SourceMetadataScanner scanner, String supertype, String simpleName) {
    // No mirror-empty fail-close here: every caller sits behind
    // blindnessLifted (mirror present) — the walk is unreachable
    // without one.
    for (JavacSourceSymbolIndex.TypeInfo entry :
        EscapeDecodedNamesakes.mirrorTypesNamed(scanner, supertype)) {
      java.nio.file.Path entryPath =
          entry.file().toAbsolutePath().normalize();
      SourceMetadataScannerState.SourceFile superFile =
          scanner.files().stream()
              .filter(candidate -> candidate.path().toAbsolutePath()
                  .normalize().equals(entryPath))
              .findFirst().orElse(null);
      if (superFile == null) {
        // An out-of-scan declaring file is the pre-existing
        // open-world residual (the raw arms share it).
        continue;
      }
      // The walk's REASON: the raw arms are blind only to
      // ESCAPE-BEARING supertype files — an escape-free super's
      // members are raw-visible and the arms resolve them (the
      // inherited binding BINDS, never abstains; consulting here
      // would preempt the arms' own resolution with an abstention).
      if (!MintArbitrationImportGuards.unicodeEscapePresent(
              scanner, superFile)) {
        continue;
      }
      if (!EscapeResolutionConsult.blindnessLifted(scanner, superFile)) {
        return true;
      }
      // MEMBER-ONLY scope: a TOP-LEVEL type in the super's file is
      // NOT inherited into the requesting unit — only the
      // supertype's own member types (the chain check) shadow via
      // inheritance (JLS 6.4.1/8.1.5); the loop skips TOP_LEVEL
      // entries so the claim holds by construction.
      for (JavacSourceSymbolIndex.TypeInfo superTypeEntry
          : EscapeDecodedNamesakes.mirrorTypes(scanner, superFile)) {
        if (!superTypeEntry.nestingKind().equals("MEMBER")
            || !EscapeDecodedNamesakes.simpleNameOf(
                    superTypeEntry.binaryName()).equals(simpleName)) {
          continue;
        }
        if (EscapeDecodedNamesakes.inEnclosingChain(
                superTypeEntry, supertype)) {
          return true;
        }
      }
    }
    return false;
  }
}
