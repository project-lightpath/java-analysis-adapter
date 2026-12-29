package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;

/**
 * The consult's DECODED same-file namesake probes — the mirror's
 * per-file type view behind the shared fold (one half of the lint
 * budget's consult split; the folds stay in
 * {@link EscapeResolutionConsult}, the inherited walk in
 * {@link EscapeInheritedNamesakes}, the member-annotation
 * correspondence in {@link EscapeMemberCorrespondence}). Every
 * predicate is FALSE on an unlifted file, so wiring them beside a raw
 * guard never changes the degradation lanes' behavior; the
 * {@link MintArbitrationImportGuards#fileScoped} memo key literals
 * move verbatim with their predicates.
 */
final class EscapeDecodedNamesakes {

  private EscapeDecodedNamesakes() {}

  /**
   * One decoded namesake probe: TRUE when the mirror declares a type
   * named {@code simpleName} in the file, matched on the DECLARED
   * simple name (the last canonical-name DOT segment — a literal
   * {@code $} inside a type NAME stays in the segment, JLS 3.8: a
   * top-level {@code Unrelated$Inject} is a DIFFERENT name from
   * {@code Inject}, never its namesake; the binary-name {@code $}-cut
   * would false-match it) and BOTH owner spellings (the BINARY name
   * against the {@code $}-built candidate, the CANONICAL name against
   * the dot-joined candidate). Scope per
   * path: an ANY-SCOPE fold when {@code ownerTypeName} is null
   * (top-level, member, LOCAL/ANONYMOUS alike — a same-named local
   * class in any method can own a body-position reference, JLS 6.3;
   * the over-veto from an unrelated method's local is
   * decline-direction, the accepted residual); the OWNER-SCOPED fold
   * when non-null (top-level or the {@code $}-enclosing chain —
   * JLS 6.3 scope at the owner's positions, where an unrelated
   * method's local class is NOT in scope and does not match). FALSE
   * on any unlifted file.
   */
  static boolean decodedFileDeclaresTypeNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
      return false;
    }
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
      if (!declaredSimpleNameOf(type).equals(simpleName)) {
        continue;
      }
      if (type.nestingKind().equals("TOP_LEVEL")) {
        return true;
      }
      if (ownerTypeName == null) {
        return true;
      }
      if ("LOCAL".equals(type.nestingKind())
          || "ANONYMOUS".equals(type.nestingKind())) {
        // A local/anonymous class's scope is its block (JLS 6.3) — it
        // is NEVER in scope at member-annotation positions (field and
        // method annotations sit outside the body block). The
        // owner-scoped fold holds it out; the any-scope (null-owner)
        // fold keeps body coverage (its javadoc'd purpose). The $N
        // synthetic segment of the binary name defeats the chain
        // reconstruction below — the filter is the guard.
        continue;
      }
      if (inEnclosingChain(type, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The decoded SAME-PACKAGE namesake probe: TRUE when some
   * same-package file's decoded view declares a TOP-LEVEL type named
   * {@code simpleName} (the raw same-package arm includes the
   * requesting CU's own top-level type; so does this). Per-deciding-
   * file: an unlifted sibling contributes nothing and its raw
   * reach term keeps the decline (the wiring's lockstep).
   */
  static boolean decodedSamePackageNamesake(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    if (scanner == null) {
      return false;
    }
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, simpleName, "consultSamePackage",
        () -> samePackageUncached(scanner, file, simpleName));
  }

  private static boolean samePackageUncached(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (!candidate.packageName().equals(file.packageName())) {
        continue;
      }
      if (!EscapeResolutionConsult.blindnessLifted(scanner, candidate)) {
        continue;
      }
      for (JavacSourceSymbolIndex.TypeInfo type
          : mirrorTypes(scanner, candidate)) {
        if (!type.nestingKind().equals("TOP_LEVEL")) {
          continue;
        }
        if (declaredSimpleNameOf(type).equals(simpleName)) {
          return true;
        }
      }
    }
    return false;
  }

  /** The mirror's types declared in one source file. */
  static List<JavacSourceSymbolIndex.TypeInfo> mirrorTypes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      return List.of();
    }
    return mirror.get().typesIn(file.path());
  }

  /** The mirror's entries for a type's binary or canonical name. */
  static List<JavacSourceSymbolIndex.TypeInfo> mirrorTypesNamed(
      SourceMetadataScanner scanner, String typeName) {
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      return List.of();
    }
    return mirror.get().type(typeName);
  }

  /** The binary name's simple segment (after the last {@code $} or dot). */
  static String simpleNameOf(String binaryName) {
    int cut = Math.max(binaryName.lastIndexOf('$'),
        binaryName.lastIndexOf('.'));
    return cut < 0 ? binaryName : binaryName.substring(cut + 1);
  }

  /**
   * The type's DECLARED simple name — the last DOT segment of the
   * canonical name (canonical names encode nesting with dots only; a
   * literal {@code $} inside a type NAME stays inside the segment,
   * JLS 3.8 — a top-level {@code Unrelated$Inject} is a DIFFERENT
   * name from {@code Inject}, never its namesake). LOCAL types carry
   * a bare dot-free qualified name (the last segment IS the declared
   * name); the binary fallback serves only ANONYMOUS classes (empty
   * canonical names — the synthetic segment matches nothing).
   */
  static String declaredSimpleNameOf(
      JavacSourceSymbolIndex.TypeInfo type) {
    String canonical = type.canonicalName();
    if (!canonical.isEmpty()) {
      return canonicalSimpleNameOf(canonical);
    }
    return simpleNameOf(type.binaryName());
  }

  /**
   * The canonical name's declared segment — the last DOT (a literal
   * {@code $} inside the declared name stays in the segment; the
   * annotation-name matches ride this cut).
   */
  static String canonicalSimpleNameOf(String canonicalName) {
    int cut = canonicalName.lastIndexOf('.');
    return cut < 0 ? canonicalName : canonicalName.substring(cut + 1);
  }

  /**
   * TRUE when the type is a member of the owner's enclosing chain (in
   * scope at the owner's body, JLS 6.3) — matched on BOTH spellings:
   * the BINARY name against the {@code $}-built candidate (binary-form
   * owners) and the CANONICAL name against the dot-joined candidate
   * (canonical-form owners; canonical names separate nesting with
   * dots). Top-level types are handled by the caller.
   */
  static boolean inEnclosingChain(
      JavacSourceSymbolIndex.TypeInfo type, String ownerTypeName) {
    String chain = ownerTypeName;
    while (chain != null && !chain.isBlank()) {
      if (type.binaryName().equals(
              chain + "$" + simpleNameOf(type.binaryName()))
          || type.canonicalName().equals(
              chain.replace('$', '.') + "." + simpleNameOf(type.binaryName()))) {
        return true;
      }
      int cut = Math.max(chain.lastIndexOf('$'), chain.lastIndexOf('.'));
      chain = cut < 0 ? null : chain.substring(0, cut);
    }
    return false;
  }
}
