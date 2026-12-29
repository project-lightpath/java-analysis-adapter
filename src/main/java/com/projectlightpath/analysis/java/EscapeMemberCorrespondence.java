package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The consult's member-correspondence family — the mirror's
 * member/annotation view behind the repository lane's closure rule
 * and the comment-ghost guard (one half of the lint budget's consult
 * split; the folds stay in {@link EscapeResolutionConsult}, the
 * namesake probes in {@link EscapeDecodedNamesakes} and
 * {@link EscapeInheritedNamesakes}). Empty/FALSE on any unlifted
 * file; the {@link MintArbitrationImportGuards#fileScoped} memo key
 * literals move verbatim with their predicates.
 */
final class EscapeMemberCorrespondence {

  private EscapeMemberCorrespondence() {}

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
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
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
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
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
   * The file's mirror members of ANY kind carrying the name — the
   * ghost guard's anchor (a FIELD site's parsed annotations live on
   * the field-kind member; a method site's on the method-kind one;
   * a same-named field-and-method pair is an ambiguity that
   * declines, fail-closed).
   */
  private static List<JavacSourceSymbolIndex.MemberInfo> uniqueMemberNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String memberName) {
    List<JavacSourceSymbolIndex.MemberInfo> result = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (member.name().equals(memberName)) {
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
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
      return false;
    }
    List<String> rawNames = new ArrayList<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScannerTextLayer13.methods(file)) {
      rawNames.add(method.name());
    }
    List<String> mirrorNames = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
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
    // overload's annotations; the correspondence FAILS and the reach
    // keeps its raw decline (the abstention, never a DEFINITE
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
   * The MEMBER's parsed annotations of the simple name — the
   * member-anchored guard's own count, shared with the mixed-shape
   * discriminator (a ghost-gated decline that coexists with a
   * parse-backed occurrence). Zero on ambiguity, absence, or any
   * unlifted file.
   */
  static long parsedAnnotationCountOnMember(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String memberName, String simpleName) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || memberName == null) {
      return 0;
    }
    List<JavacSourceSymbolIndex.MemberInfo> candidates =
        uniqueMemberNamed(scanner, file, memberName);
    if (candidates.size() != 1) {
      return 0;
    }
    return candidates.get(0).annotations().stream()
        .filter(annotation -> EscapeDecodedNamesakes
            .canonicalSimpleNameOf(annotation.canonicalName())
            .equals(simpleName))
        .count();
  }

  /**
   * The parse-backed occurrence
   * correspondence (the comment-ghost guard): TRUE when the mirror's
   * PARSED annotation view backs the raw occurrence. MEMBER-ANCHORED
   * ({@code memberName} non-null): exactly-one mirror method member
   * named {@code memberName} — its parsed annotations' simple-name
   * matches must cover the raw occurrence count (ambiguity or
   * absence = unbacked, fail-closed; a ghost in one member's block
   * never borrows a sibling member's parsed annotation).
   * OWNER-ANCHORED ({@code memberName} null — the class-header lane,
   * the 2b sentinel rule: a method is never in scope at a class
   * header): the owner-chain types' OWN type-level annotations only,
   * COUNT-compared — the parsed count must cover the raw occurrence
   * count (a ghost beside a real annotation has no counterpart; a
   * live method's annotation is never in scope at the header). The
   * INVERTED wiring (the consumers' {@code !backed} declines)
   * declines on unlifted files too — the deliberate degradation-lane
   * direction; only consulted on the facts-gated escape lane,
   * so escape-free files never pay it.
   */
  static boolean parsedAnnotationBacksOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String simpleName, int rawOccurrenceCount) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || rawOccurrenceCount <= 0) {
      return false;
    }
    if (memberName != null) {
      return parsedAnnotationCountOnMember(
              scanner, file, memberName, simpleName)
          >= rawOccurrenceCount;
    }
    long typeLevelParsed = 0;
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (!matchesOwnerExactly(type, ownerTypeName)) {
        continue;
      }
      typeLevelParsed += type.annotations().stream()
          .filter(annotation -> EscapeDecodedNamesakes
              .canonicalSimpleNameOf(annotation.canonicalName())
              .equals(simpleName))
          .count();
    }
    return typeLevelParsed >= rawOccurrenceCount;
  }

  /**
   * The MEMOIZED backing (the fileScoped key — the mirror walk is
   * O(file); the per-occurrence consumers pay one map lookup after
   * the first). The key carries the OCCURRENCE COUNT: the masked-block
   * counter (the arbiter rows) and the raw-block counter (the WBR
   * seam) legitimately differ for the same member — each count gets
   * its own entry, never one caller's verdict for another's.
   */
  static boolean parsedAnnotationBacksOccurrenceMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String simpleName, int rawOccurrenceCount) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (memberName == null ? "" : memberName)
            + ":" + (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + rawOccurrenceCount,
        "consultOccurrenceBacking",
        () -> parsedAnnotationBacksOccurrence(
            scanner, file, ownerTypeName, memberName,
            simpleName, rawOccurrenceCount));
  }

  /**
   * The QUALIFIED-CANONICAL occurrence backing (the comment-ghost
   * guard for qualified spellings): TRUE when the mirror's parsed
   * view backs the raw qualified occurrence — the parsed annotation's
   * FULL canonical name must EQUAL the qualified occurrence's name (a
   * simple-name match is not enough: a local same-named annotation is
   * a different annotation), count-compared (a ghost beside a real
   * qualified occurrence has no counterpart). MEMBER-ANCHORED
   * ({@code memberName} non-null): exactly-one member named
   * {@code memberName} — its parsed annotations. OWNER-ANCHORED
   * ({@code memberName} null, the class-header lane): the owner
   * TYPE's OWN type-level annotations — the header occurrence's
   * backing surface is its type's annotations, never a member's and
   * never an enclosing level's (the single-type anchor). FALSE on
   * unlifted files.
   */
  static boolean parsedQualifiedAnnotationBacksOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String qualifiedName, int rawQualifiedCount) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || rawQualifiedCount <= 0) {
      return false;
    }
    if (memberName != null) {
      List<JavacSourceSymbolIndex.MemberInfo> candidates =
          uniqueMemberNamed(scanner, file, memberName);
      if (candidates.size() != 1) {
        return false;
      }
      long parsed = candidates.get(0).annotations().stream()
          .filter(annotation -> annotation.canonicalName().equals(qualifiedName))
          .count();
      return parsed >= rawQualifiedCount;
    }
    if (ownerTypeName == null) {
      return false;
    }
    long parsed = 0;
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (matchesOwnerExactly(type, ownerTypeName)) {
        parsed += type.annotations().stream()
            .filter(annotation -> annotation.canonicalName().equals(qualifiedName))
            .count();
      }
    }
    return parsed >= rawQualifiedCount;
  }

  /**
   * The MEMOIZED qualified backing (the fileScoped key — the same
   * entry-per-count discipline the simple guard rides).
   */
  static boolean parsedQualifiedAnnotationBacksOccurrenceMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      String qualifiedName, int rawQualifiedCount) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        qualifiedName + ":" + (memberName == null ? "" : memberName)
            + ":" + (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + rawQualifiedCount,
        "consultQualifiedOccurrenceBacking",
        () -> parsedQualifiedAnnotationBacksOccurrence(
            scanner, file, ownerTypeName, memberName,
            qualifiedName, rawQualifiedCount));
  }

  /**
   * TRUE when the type IS the site's owner — the EXACT identity (all
   * three spellings), never the enclosing chain. The owner-anchored
   * lanes' backing surface is the site owner's OWN annotations: a
   * header occurrence's backing can never come from an enclosing
   * level (JLS 6.3 — the enclosing type's annotations are not the
   * nested header's) or from a member.
   */
  private static boolean matchesOwnerExactly(
      JavacSourceSymbolIndex.TypeInfo type, String ownerTypeName) {
    return type.binaryName().equals(ownerTypeName)
        || type.canonicalName().equals(ownerTypeName)
        || type.canonicalName().equals(ownerTypeName.replace('$', '.'));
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
}
