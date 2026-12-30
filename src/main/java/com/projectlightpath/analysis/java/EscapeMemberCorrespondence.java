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
   * MATCHING KEY: NAME ONLY, scoped to the OWNER's own types, with
   * an exactly-one requirement — the raw extractor's start offsets
   * sit in the leading trivia outside javac's member spans (probed
   * on the twin-3 fixture: raw starts land 2-4 chars before the
   * mirror spans), so NO span correspondence exists and a span
   * disambiguator would be a dead branch (the ensemble finding).
   * MULTIPLE same-named method members under the owner (overloads)
   * or a null owner ⇒ empty (ambiguity = unprovable surface = the
   * abstention, never a DEFINITE default backing — the
   * RepositoryLayer :139-146 probed shape; the abstention carries
   * through the reach's correspondence conjunct). A same-named
   * method of ANOTHER type in the file is out of scope (the
   * round-21 owner anchor: a ghost in one bean never borrows
   * another bean's parsed annotation). Empty on any unlifted file.
   */
  static Optional<List<String>> decodedMemberAnnotationNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName,
      String memberName) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
      return Optional.empty();
    }
    List<JavacSourceSymbolIndex.MemberInfo> candidates =
        methodMembersNamed(scanner, file, ownerTypeName, memberName);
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

  /** The owner's own mirror "method"-kind members carrying the name. */
  private static List<JavacSourceSymbolIndex.MemberInfo> methodMembersNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName,
      String memberName) {
    if (ownerTypeName == null) {
      return List.of();
    }
    List<JavacSourceSymbolIndex.MemberInfo> result = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (!matchesOwnerExactly(type, ownerTypeName)) {
        continue;
      }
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
   * The site's OWN mirror members — the round-21 ANCHOR (the
   * kind/owner threading r5092670690 demanded): the candidate set is
   * the members of the EXACT owner whose kind EQUALS the site's
   * expected member kind (the mirror's own kind strings — "method",
   * "field", "constructor", "enum_constant"; an enum-constant
   * namesake never backs a field site, an exact-match receipt). A
   * ghost field never borrows a same-named method's parsed
   * annotation, and a ghost in one bean never borrows another bean's
   * member. Fails closed on a null owner or kind (the member-anchored
   * lanes require both; the null-owner path is unreachable through
   * ownerTypeFor today — the CdiProducer null-guard receipt).
   */
  private static List<JavacSourceSymbolIndex.MemberInfo> uniqueMemberNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberKind, String memberName) {
    if (ownerTypeName == null || memberKind == null) {
      return List.of();
    }
    List<JavacSourceSymbolIndex.MemberInfo> result = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type
        : EscapeDecodedNamesakes.mirrorTypes(scanner, file)) {
      if (!matchesOwnerExactly(type, ownerTypeName)) {
        continue;
      }
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (member.name().equals(memberName)
            && member.kind().equals(memberKind)) {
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
   * parse-backed occurrence). The round-21 anchor applies: the
   * count reads the site's OWN (owner, kind)-matched member's
   * annotations, simple-name-matched (any canonical — the count
   * CORRESPONDENCE's parsed side; the binding arms own
   * set-membership). Zero on ambiguity, absence, a null owner/kind,
   * or any unlifted file.
   */
  static long parsedAnnotationCountOnMember(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberKind, String memberName,
      String simpleName) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || memberName == null) {
      return 0;
    }
    List<JavacSourceSymbolIndex.MemberInfo> candidates =
        uniqueMemberNamed(scanner, file, ownerTypeName, memberKind,
            memberName);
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
   * ({@code memberName} non-null — the round-21 anchor requires the
   * owner and the expected kind too, failing closed on either):
   * exactly-one mirror member of the site's own owner and kind named
   * {@code memberName} — its parsed annotations' simple-name matches
   * must cover the raw occurrence count (ambiguity or absence =
   * unbacked, fail-closed; a ghost in one member's block never
   * borrows a sibling member's parsed annotation, and a ghost field
   * never borrows a same-named method's).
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
      String ownerTypeName, String memberName, String memberKind,
      String simpleName, int rawOccurrenceCount) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || rawOccurrenceCount <= 0) {
      return false;
    }
    if (memberName != null) {
      return parsedAnnotationCountOnMember(
              scanner, file, ownerTypeName, memberKind, memberName,
              simpleName)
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
   * the first). The key carries the OCCURRENCE COUNT and the MEMBER
   * KIND (a verdict input since the round-21 anchor): the
   * masked-block counter (the arbiter rows) and the raw-block
   * counter (the WBR seam) legitimately differ for the same member —
   * each count gets its own entry, never one caller's verdict for
   * another's, and the kind-partitioned anchor never shares a
   * field-site verdict with a method-site one.
   */
  static boolean parsedAnnotationBacksOccurrenceMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName, String memberKind,
      String simpleName, int rawOccurrenceCount) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (memberName == null ? "" : memberName)
            + ":" + (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + (memberKind == null ? "" : memberKind)
            + ":" + rawOccurrenceCount,
        "consultOccurrenceBacking",
        () -> parsedAnnotationBacksOccurrence(
            scanner, file, ownerTypeName, memberName, memberKind,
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
   * ({@code memberName} non-null — the round-21 anchor requires the
   * owner and the expected kind too, failing closed on either):
   * exactly-one member of the site's own owner and kind named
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
      String ownerTypeName, String memberName, String memberKind,
      String qualifiedName, int rawQualifiedCount) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)
        || rawQualifiedCount <= 0) {
      return false;
    }
    if (memberName != null) {
      List<JavacSourceSymbolIndex.MemberInfo> candidates =
          uniqueMemberNamed(scanner, file, ownerTypeName, memberKind,
              memberName);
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
   * entry-per-count discipline the simple guard rides; the kind
   * segment mirrors the simple guard's round-21 anchor).
   */
  static boolean parsedQualifiedAnnotationBacksOccurrenceMemoized(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName, String memberKind,
      String qualifiedName, int rawQualifiedCount) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        qualifiedName + ":" + (memberName == null ? "" : memberName)
            + ":" + (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + (memberKind == null ? "" : memberKind)
            + ":" + rawQualifiedCount,
        "consultQualifiedOccurrenceBacking",
        () -> parsedQualifiedAnnotationBacksOccurrence(
            scanner, file, ownerTypeName, memberName, memberKind,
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
}
