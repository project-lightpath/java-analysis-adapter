package com.projectlightpath.analysis.java;

import java.util.Optional;

/**
 * The consult — the DECLINE's proper closure: an escape-bearing file
 * the javac mirror PROVABLY
 * compiled clean resolves through the mirror's DECODED views instead
 * of the always-run declines; the decline survives exactly the
 * degradation lanes (mirror-unavailable, failed index, unseen file,
 * null facts, COMPILED_ERRORS (any recorded
 * error — the capture is complete by the raised reporting bound and
 * the forced flow stop), truncated diagnostics (the belt), a
 * snapshot-fence mismatch (the scan capture is not the mirror's
 * compiled content — the #410 TOCTOU fence degrades it to
 * NOT_COMPILED), null
 * scanner). CLAMP-TOLERANT: the lift never consults
 * {@code releaseClamped} — the decoded views are release-independent
 * and the JDK-17 lanes clamp every harness-default compile (the
 * clamp lane stays on the DECLINE consults only). NO DECODER: javac's
 * own two views — the parse facts (imports, already consumed by the
 * facts-first arms) and the compiled elements (declarations, member
 * annotations) — are the consult's only inputs; a textual JLS 3.3
 * decode would reintroduce escape-formed comments (the
 * {@link MintArbitration} javadoc's own record).
 *
 * <p>Every predicate is EMPTY/FALSE on an unlifted file, so wiring
 * them beside a raw guard never changes the degradation lanes'
 * behavior; the ghost guards are INVERTED wiring ({@code !backed}
 * declines) and deliberately decline on unlifted files too — the
 * safe direction. All mirror lookups are map reads after the one per-context
 * build; the file-scoped verdicts memoize under the
 * {@link MintArbitrationImportGuards#fileScoped} pattern — use the
 * *Memoized wrappers (the lift gate, the same-package probe, the
 * correspondence) or the fileScoped key directly; the unwrapped
 * probes are for single-shot diagnostics. The decoded namesake
 * probes live in {@link EscapeDecodedNamesakes} and
 * {@link EscapeInheritedNamesakes}; the member-annotation
 * correspondence in {@link EscapeMemberCorrespondence} (the lint
 * budget's consult split).
 */
final class EscapeResolutionConsult {

  private EscapeResolutionConsult() {}

  /**
   * TRUE when the file's escape blindness is LIFTED. ALL conjuncts:
   * the scanner is non-null (a null scanner has no context — the
   * null-scanner lanes keep the decline); the mirror is present
   * (flag-on); the index build did not fail (a failed build serves
   * present-with-empty-maps and would read as "clean"); the file IS
   * one of the mirror's compiled units (positive membership — an
   * unseen file's errorCodesFor also reads empty); the scan capture
   * matches the mirror's compiled content (the #410 fence — a
   * mismatch degrades the verdict to NOT_COMPILED, fail-closed
   * toward the decline); the compile's
   * captured diagnostics did not reach the reporting bound (past it
   * the per-file capture is truncated and emptiness proves nothing); the
   * unit compiled CLEAN — every error recorded, flow included (the
   * -Xmaxerrs / -XDshould-stop.ifError=FLOW options make the capture
   * complete); the parse facts are authoritative (non-null — the
   * coverage-guarded parse, an index INDEPENDENT of the mirror).
   */
  static boolean blindnessLifted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    if (scanner == null) {
      return false;
    }
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, "", "consultLift",
        () -> liftedUncached(scanner, file));
  }

  private static boolean liftedUncached(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      return false;
    }
    JavacSourceSymbolIndex index = mirror.get();
    if (index.buildFailed()) {
      return false;
    }
    // The rebase contract's gate re-point: the compiled-state verdict
    // (unit membership + per-file error codes + the snapshot fence — a
    // scan capture that is not the mirror's content degrades to
    // NOT_COMPILED) owns the lift's cleanliness predicate.
    // CLAMP-TOLERANT by the consult's own design: the decoded views
    // are release-independent, and the releaseClamped lane belongs to
    // the DECLINE consults only (never to the lift — the pinned lanes
    // run the harness at release 21 under a JDK-17 lane JVM; a clamp
    // gate here would kill every earned admit on those lanes).
    if (index.compiledStateOf(file.path(), file.source())
            != JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN) {
      return false;
    }
    // the truncation belt — a
    // compile whose captured errors reached the reporting bound has
    // incomplete per-file diagnostics again; emptiness no longer
    // proves the unit clean.
    if (index.diagnosticsTruncated()) {
      return false;
    }
    return SourceMetadataScannerFileExtracts.importFacts(file) != null;
  }

  /**
   * TRUE when the escape-blind decline must STAND at a blanket-view
   * admit site (the arbiter tail, the producer admit, the on-demand
   * owner/reference admits, the java.lang known-shape admits): the
   * file is not lifted, or a decoded same-CU/enclosing-chain member
   * or same-package top-level namesake owns the binding the raw arms
   * cannot see (JLS 6.4.1 — the decoded namesake PROVES the shadow;
   * decline-direction on every fold).
   */
  static boolean declineStands(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (ownerTypeName == null ? "" : ownerTypeName),
        "declineStands",
        () -> declineStandsUncached(scanner, file, ownerTypeName, simpleName));
  }

  private static boolean declineStandsUncached(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    if (!MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
      return false;
    }
    return decodedShadowOrBlindSibling(
        scanner, file, ownerTypeName, simpleName, false);
  }

  /**
   * The SHARED decoded-shadow fold both consults ride after their
   * own escape/lift gating: unmatchable argument spellings (a
   * QUALIFIED name's shadow surface is the QUALIFIER lane, outside
   * the simple-name probes; an ESCAPE-SPELLED argument — a raw
   * backslash — or a {@code $}-bearing binary spelling can never
   * match the decoded mirror names) keep the decline; an unlifted
   * escape-bearing same-package sibling has an unprovable namesake
   * set and fails closed; otherwise the decoded same-CU/enclosing
   * and same-package probes decide. The {@code
   * suppressCrossFileNamesakeTerms} arm serves the import-precedence
   * consumers: when a canonical single-type import binds the name
   * (JLS 6.4.1 — the import outranks any same-package type in
   * another compilation unit), the CROSS-FILE same-package family
   * terms (the decoded same-package namesake and the unlifted
   * sibling fail-close) are inert — the same-CU and inherited-member
   * terms stay (those member types DO shadow single-type imports).
   * The flag is a pure function of (file, name); the existing
   * consumers pass false (behavior-identical).
   */
  static boolean decodedShadowOrBlindSibling(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName,
      boolean suppressCrossFileNamesakeTerms) {
    if (simpleName == null || simpleName.indexOf('.') >= 0
        || simpleName.indexOf('\\') >= 0 || simpleName.indexOf('$') >= 0) {
      return true;
    }
    // an escape-spelled PARENT
    // spelling defeats the raw parent lookup (the escape guard
    // rejects backslash-bearing spellings), so the requesting type's
    // inherited member surface is raw-unprovable — the decline stands
    // even on a lifted file (the decoded supertype walk's escape-free
    // skip presumes the raw arms resolved the parent). File-scoped
    // granularity: any type declaration in the file with an escaped
    // parent spelling fires; the implements-clause spellings fire too
    // (decline-direction over-approximation). Memoized per file: the
    // scan is name- and owner-independent, so the per-name fold keys
    // share one computation.
    if (MintArbitrationImportGuards.fileScoped(
            scanner, file, "", "consultParentSpelling",
            () -> escapeSpelledParentPresent(file))) {
      return true;
    }
    if (!blindnessLifted(scanner, file)) {
      return true;
    }
    if (EscapeDecodedNamesakes.decodedFileDeclaresTypeNamed(
            scanner, file, ownerTypeName, simpleName)
        || EscapeInheritedNamesakes.decodedInheritedNamesake(
            scanner, file, ownerTypeName, simpleName)) {
      return true;
    }
    if (suppressCrossFileNamesakeTerms) {
      return false;
    }
    return RepositoryEscapeResolution.unliftedEscapeSiblingPresent(
               scanner, file)
        || EscapeDecodedNamesakes.decodedSamePackageNamesake(
            scanner, file, simpleName);
  }

  /**
   * TRUE when some type declaration in the file
   * carries a backslash in its HEADER — the escaped KEYWORD
   * ({@code ext\u0065nds}), escaped generics in the extends clause,
   * and the escaped parent NAME defeat the raw parent extraction
   * (the keyword index and the spelling walk read the same
   * un-decoded header). Reads the SAME literal-masked view and the
   * SAME span the raw walk reads, so the two views cannot disagree
   * about extractability. The type-start begins at the KIND KEYWORD
   * (both lanes: the parse authority's modifiersEnd skip and the
   * text lane's regex) — annotations AND modifiers above the class
   * sit OUTSIDE the header and never fire (an escaped modifier is
   * harmless: modifiers never feed the parent walk). The
   * over-approximation: escaped TYPE NAMES or bounds — where the
   * parent extraction is NOT defeated — also fire, and a NESTED
   * type's header fires the fold file-wide — decline-direction (the
   * twin-same-cu and enclosing-superclass cells pin declines for
   * those shapes).
   */
  private static boolean escapeSpelledParentPresent(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() < 0) {
        continue;
      }
      int opening = JavaSourceText.typeBodyOpening(masked, type.start());
      if (opening < 0 || type.start() >= masked.length()) {
        continue;
      }
      String header = masked.substring(type.start(), opening);
      // The parent-spelling walk is subsumed: every parent spelling is
      // a substring of the same header, so a backslash-bearing parent
      // implies the header term above already fired.
      if (header.indexOf('\\') >= 0) {
        return true;
      }
    }
    return false;
  }

  /**
   * The FACTS-GATED decline fold (the QCR lane and the WBR PROVEN
   * gate): TRUE when the facts-gated escape blindness stands after
   * the consult — the escape is outside import territory AND (the
   * mirror did not lift the file, or a decoded same-CU/enclosing
   * member or same-package top-level namesake PROVES the shadow).
   */
  static boolean factsGatedDeclineStands(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (ownerTypeName == null ? "" : ownerTypeName),
        "factsGatedDecline",
        () -> factsGatedDeclineStandsUncached(
            scanner, file, ownerTypeName, simpleName));
  }

  private static boolean factsGatedDeclineStandsUncached(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
    if (!MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, file)) {
      return false;
    }
    if (scanner == null) {
      return true;
    }
    return decodedShadowOrBlindSibling(
        scanner, file, ownerTypeName, simpleName, false);
  }
}
