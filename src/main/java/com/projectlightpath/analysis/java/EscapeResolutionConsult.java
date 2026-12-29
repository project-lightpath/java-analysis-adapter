package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The consult — the DECLINE's proper closure: an escape-bearing file
 * the javac mirror PROVABLY
 * compiled clean resolves through the mirror's DECODED views instead
 * of the always-run declines; the decline survives exactly the
 * degradation lanes (mirror-unavailable, failed index, unseen file,
 * null facts, COMPILED_ERRORS, null scanner). NO DECODER: javac's
 * own two views — the parse facts (imports, already consumed by the
 * facts-first arms) and the compiled elements (declarations, member
 * annotations) — are the consult's only inputs; a textual JLS 3.3
 * decode would reintroduce escape-formed comments (the
 * {@link MintArbitration} javadoc's own record).
 *
 * <p>Every predicate is EMPTY/FALSE on an unlifted file, so wiring
 * them beside a raw guard never changes the degradation lanes'
 * behavior. The degradation lanes are: mirror-unavailable, failed
 * index, unseen file, null facts, COMPILED_ERRORS (any recorded
 * error — the capture is complete by the raised reporting bound and
 * the forced flow stop), truncated diagnostics (the belt), null
 * scanner. All mirror lookups are map reads after the one per-context
 * build; the file-scoped verdicts memoize under the
 * {@link MintArbitrationImportGuards#fileScoped} pattern — use the
 * *Memoized wrappers (the lift gate, the same-package probe, the
 * correspondence) or the fileScoped key directly; the unwrapped
 * probes are for single-shot diagnostics.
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
   * unseen file's errorCodesFor also reads empty); the compile's
   * captured diagnostics did not reach the reporting bound (past it
   * the per-file capture is truncated and emptiness proves nothing); the unit compiled CLEAN — every
   * error recorded, flow included (the -Xmaxerrs /
   * -XDshould-stop.ifError=FLOW options make the capture complete);
   * the parse facts are authoritative (non-null — the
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
    if (index.buildFailed() || !index.compiledUnit(file.path())) {
      return false;
    }
    // the truncation belt — a
    // compile whose captured errors reached the reporting bound has
    // incomplete per-file diagnostics again; emptiness no longer
    // proves the unit clean.
    if (index.diagnosticsTruncated()) {
      return false;
    }
    if (!index.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty()) {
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
    return decodedShadowOrBlindSibling(scanner, file, ownerTypeName, simpleName);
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
   * and same-package probes decide.
   */
  static boolean decodedShadowOrBlindSibling(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName) {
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
    // (decline-direction over-approximation).
    if (escapeSpelledParentPresent(file)) {
      return true;
    }
    if (!blindnessLifted(scanner, file)) {
      return true;
    }
    if (decodedFileDeclaresTypeNamed(scanner, file, ownerTypeName, simpleName)
        || decodedInheritedNamesake(scanner, file, ownerTypeName, simpleName)) {
      return true;
    }
    return RepositoryEscapeResolution.unliftedEscapeSiblingPresent(
               scanner, file)
        || decodedSamePackageNamesake(scanner, file, simpleName);
  }

  /**
   * TRUE when some type declaration in the file
   * carries a RAW parent spelling containing a backslash — the raw
   * parent lookup's escape guard rejects it, so the requesting
   * type's supertype never resolves raw-side. Reads the SAME
   * literal-masked view and the SAME helpers the raw walk reads
   * (parentSpellings over the masked header), so the two views
   * cannot disagree about resolvability.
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
      for (String parent : SourceMetadataScannerTextLayer12.parentSpellings(
          type, header)) {
        if (parent != null && parent.indexOf('\\') >= 0) {
          return true;
        }
      }
    }
    return false;
  }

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
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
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
    for (JavacSourceSymbolIndex.TypeInfo entry : mirrorTypes(scanner, file)) {
      if (!entry.nestingKind().equals("MEMBER")) {
        continue;
      }
      if (!simpleNameOf(entry.binaryName()).equals(simpleName)) {
        continue;
      }
      if (inEnclosingChain(entry, ownerTypeName)) {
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
        mirrorTypesNamed(scanner, supertype)) {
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
      if (!blindnessLifted(scanner, superFile)) {
        return true;
      }
      // MEMBER-ONLY scope: a TOP-LEVEL type in the super's file is
      // NOT inherited into the requesting unit — only the
      // supertype's own member types (the chain check) shadow via
      // inheritance (JLS 6.4.1/8.1.5); the loop skips TOP_LEVEL
      // entries so the claim holds by construction.
      for (JavacSourceSymbolIndex.TypeInfo superTypeEntry
          : mirrorTypes(scanner, superFile)) {
        if (!superTypeEntry.nestingKind().equals("MEMBER")
            || !simpleNameOf(superTypeEntry.binaryName()).equals(simpleName)) {
          continue;
        }
        if (inEnclosingChain(superTypeEntry, supertype)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * One decoded namesake probe: TRUE when the mirror declares a type
   * named {@code simpleName} in the file, matched on BOTH owner
   * spellings (the BINARY name against the {@code $}-built candidate,
   * the CANONICAL name against the dot-joined candidate). Scope per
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
    if (!blindnessLifted(scanner, file)) {
      return false;
    }
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
      if (!simpleNameOf(type.binaryName()).equals(simpleName)) {
        continue;
      }
      if (type.nestingKind().equals("TOP_LEVEL")) {
        return true;
      }
      if (ownerTypeName == null || inEnclosingChain(type, ownerTypeName)) {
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
      if (!blindnessLifted(scanner, candidate)) {
        continue;
      }
      for (JavacSourceSymbolIndex.TypeInfo type
          : mirrorTypes(scanner, candidate)) {
        if (!type.nestingKind().equals("TOP_LEVEL")) {
          continue;
        }
        if (simpleNameOf(type.binaryName()).equals(simpleName)) {
          return true;
        }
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
    return decodedShadowOrBlindSibling(scanner, file, ownerTypeName, simpleName);
  }

  /**
   * The decoded MEMBER-ANNOTATION probe (family 4): the mirror's
   * rendered annotations for the member matching the raw method.
   * MATCHING KEY: NAME ONLY, with an exactly-one requirement — the
   * raw extractor's start offsets sit in the leading trivia outside
   * javac's member spans (probed on the twin-3 fixture: raw starts
   * land 2-4 chars before the mirror spans), so NO span
   * correspondence exists and a span disambiguator would be a dead
   * branch (the ensemble finding). MULTIPLE same-named
   * members (overloads, same-named members of nested types) ⇒ empty
   * (ambiguity = unprovable surface = the abstention, never a
   * DEFINITE default backing — the RepositoryLayer :139-146 probed
   * shape; the abstention carries through the reach's correspondence
   * conjunct). Empty on any unlifted file.
   */
  static Optional<List<String>> decodedMemberAnnotationNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String memberName) {
    if (!blindnessLifted(scanner, file)) {
      return Optional.empty();
    }
    List<JavacSourceSymbolIndex.MemberInfo> candidates =
        methodMembersNamed(scanner, file, memberName);
    if (candidates.size() != 1) {
      return Optional.empty();
    }
    JavacSourceSymbolIndex.MemberInfo matched = candidates.get(0);
    if (matched == null || matched.annotations().isEmpty()) {
      return Optional.of(List.of());
    }
    List<String> names = new ArrayList<>();
    for (JavacSourceSymbolIndex.AnnotationInfo annotation
        : matched.annotations()) {
      names.add(annotation.canonicalName());
    }
    return Optional.of(names);
  }

  /** The file's mirror "method"-kind members carrying the name. */
  private static List<JavacSourceSymbolIndex.MemberInfo> methodMembersNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String memberName) {
    List<JavacSourceSymbolIndex.MemberInfo> result = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (member.name().equals(memberName)
            && member.kind().equals("method")) {
          result.add(member);
        }
      }
    }
    return result;
  }

  /**
   * The REQUESTING file's member correspondence (family 4's
   * probe-matched conjunct): the raw methods' NAME MULTISET equals
   * the mirror's method-kind member NAME MULTISET — the raw and
   * decoded views see the same member set (up to the extractors'
   * offset conventions and nesting attribution, probed on the twin-3
   * fixture: the escaped member-type declaration's methods parse as
   * raw methods of the outer type while the mirror records them on
   * the nested type — the multiset is invariant to both). A MISSING
   * mirror method (an escape-spelled method declaration — a hidden
   * surface) or a missing raw method breaks the equality — the reach
   * keeps its raw decline and the abstention carries. FALSE on any
   * unlifted file.
   */
  static boolean memberCorrespondenceHolds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    if (!blindnessLifted(scanner, file)) {
      return false;
    }
    List<String> rawNames = new ArrayList<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScannerTextLayer13.methods(file)) {
      rawNames.add(method.name());
    }
    List<String> mirrorNames = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (member.kind().equals("method")) {
          mirrorNames.add(member.name());
        }
      }
    }
    java.util.Collections.sort(rawNames);
    java.util.Collections.sort(mirrorNames);
    // OVERLOAD AMBIGUITY: duplicate names (an overloaded pair) have
    // no reliable raw-offset-to-member correspondence (the raw
    // starts sit outside the mirror spans — probed), so the decoded
    // member-annotation probe cannot unambiguously assign either
    // overload's annotations; the correspondence FAILS and the
    // reach keeps its raw decline (the abstention, never a DEFINITE
    // default backing over an ambiguous assignment).
    boolean uniqueNames =
        new java.util.HashSet<>(rawNames).size() == rawNames.size();
    return rawNames.equals(mirrorNames) && uniqueNames;
  }

  /**
   * The MEMOIZED correspondence (the fileScoped key — the raw-method
   * walk is O(file); the per-occurrence consumers pay one map lookup
   * after the first).
   */
  static boolean memberCorrespondenceHoldsMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, "", "consultCorrespondence",
        () -> memberCorrespondenceHolds(scanner, file));
  }

  /**
   * The parse-backed occurrence
   * correspondence (the comment-ghost guard): TRUE when the mirror's
   * PARSED annotation view backs the raw occurrence. MEMBER-ANCHORED
   * ({@code memberName} non-null): exactly-one mirror method member
   * named {@code memberName} — its parsed annotations' simple-name
   * matches must cover the raw occurrence count (ambiguity or
   * absence = unbacked, fail-closed). OWNER-ANCHORED ({@code
   * memberName} null): ANY parsed annotation of the simple name on
   * the owner-chain types' own annotations or their direct members'
   * annotations — nested types' members, second top-level types, and
   * local-variable annotations are NOT under the anchor (false-decline
   * residuals, decline-direction). Only meaningful on a file
   * whose facts-gated escape lane is open AND lifted; escape-free
   * files (no ghosts possible) never consult it.
   */
  static boolean parsedAnnotationBacksOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String simpleName, int rawOccurrenceCount) {
    if (!blindnessLifted(scanner, file) || rawOccurrenceCount <= 0) {
      return false;
    }
    if (memberName != null) {
      List<JavacSourceSymbolIndex.MemberInfo> candidates =
          methodMembersNamed(scanner, file, memberName);
      if (candidates.size() != 1) {
        return false;
      }
      long parsed = candidates.get(0).annotations().stream()
          .filter(annotation -> simpleNameOf(annotation.canonicalName())
              .equals(simpleName))
          .count();
      return parsed >= rawOccurrenceCount;
    }
    for (JavacSourceSymbolIndex.TypeInfo type : mirrorTypes(scanner, file)) {
      if (!matchesOwnerChainLevel(type, ownerTypeName)) {
        continue;
      }
      boolean backed = type.annotations().stream()
          .anyMatch(annotation -> simpleNameOf(annotation.canonicalName())
              .equals(simpleName));
      if (backed) {
        return true;
      }
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (member.annotations().stream()
            .anyMatch(annotation -> simpleNameOf(annotation.canonicalName())
                .equals(simpleName))) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The MEMOIZED backing (the fileScoped key — the mirror walk is
   * O(file); the per-occurrence consumers pay one map lookup after
   * the first).
   */
  static boolean parsedAnnotationBacksOccurrenceMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String simpleName, int rawOccurrenceCount) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (memberName == null ? "" : memberName),
        "consultOccurrenceBacking",
        () -> parsedAnnotationBacksOccurrence(
            scanner, file, ownerTypeName, memberName,
            simpleName, rawOccurrenceCount));
  }

  /**
   * TRUE when the type is the owner itself or a member of the
   * owner's lexical enclosing chain — matched on BOTH spellings plus
   * the dotted-canonical form (canonical names separate nesting with
   * dots; the inEnclosingChain precedent). A null/blank owner
   * matches every type (the any-scope fold, the
   * decodedFileDeclaresTypeNamed precedent).
   */
  private static boolean matchesOwnerChainLevel(
      JavacSourceSymbolIndex.TypeInfo type, String ownerTypeName) {
    if (ownerTypeName == null || ownerTypeName.isBlank()) {
      return true;
    }
    String chain = ownerTypeName;
    while (!chain.isBlank()) {
      if (type.binaryName().equals(chain)
          || type.canonicalName().equals(chain)
          || type.canonicalName().equals(chain.replace('$', '.'))) {
        return true;
      }
      int cut = Math.max(chain.lastIndexOf('$'), chain.lastIndexOf('.'));
      if (cut < 0) {
        break;
      }
      chain = chain.substring(0, cut);
    }
    return false;
  }

  private static List<JavacSourceSymbolIndex.TypeInfo> mirrorTypes(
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
  private static List<JavacSourceSymbolIndex.TypeInfo> mirrorTypesNamed(
      SourceMetadataScanner scanner, String typeName) {
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      return List.of();
    }
    return mirror.get().type(typeName);
  }

  /** The binary name's simple segment (after the last {@code $} or dot). */
  private static String simpleNameOf(String binaryName) {
    int cut = Math.max(binaryName.lastIndexOf('$'),
        binaryName.lastIndexOf('.'));
    return cut < 0 ? binaryName : binaryName.substring(cut + 1);
  }

  /**
   * TRUE when the type is a member of the owner's enclosing chain (in
   * scope at the owner's body, JLS 6.3) — matched on BOTH spellings:
   * the BINARY name against the {@code $}-built candidate (binary-form
   * owners) and the CANONICAL name against the dot-joined candidate
   * (canonical-form owners; canonical names separate nesting with
   * dots). Top-level types are handled by the caller.
   */
  private static boolean inEnclosingChain(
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
