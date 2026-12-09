package com.projectlightpath.analysis.java;

import java.util.Optional;

/**
 * Issue #211 (slice 5 of the #197 umbrella): the javac-authority
 * decision for one classic-main candidate. Extracted from
 * {@link FrameworkMainMethodScanning} at PMD's direction (the #94
 * extraction precedent — behavior identical, placement documented in
 * the REFACTOR_211_02 commit message).
 *
 * <p>The decision ladder, in order:
 * <ol>
 * <li>The index must compile at the estate's {@code javaRelease} (no
 *     {@code release_clamped} degradation) — a clamped compilation's
 *     member shapes are not provable at the estate's language level,
 *     so the textual ladder decides (a degraded index degrades to
 *     today's behavior, never to fact loss).
 * <li>A positively correlated member's canonical shape decides
 *     classic eligibility ({@code public static} with the canonical
 *     parameter vector {@code java.lang.String[]}); a non-classic
 *     correlated shape goes straight to the launch arm exactly as a
 *     textual-ladder rejection does.
 * <li>A {@code member_absent} abstention declines the candidate only
 *     when the owner key resolves to exactly one shape-usable index
 *     type declared in the candidate's own file (the launch-arm owner
 *     discipline) AND the owner's name-level member list is empty —
 *     otherwise the textual ladder decides.
 * <li>Every other correlation outcome (flag off, no index, silenced
 *     build failure, multi-type files, comment-corrupted parameters,
 *     error-typed members, overload-group conflicts) keeps the #186
 *     textual ladder.
 * </ol>
 *
 * <p>The {@code member_absent} decline is measured VACUOUS on
 * constructible business input (PLAN-211 §9-S5) and silent (no fact,
 * no diagnostic — R4, the launch-arm precedent); the
 * {@code withSilencedEvidence} guard in the correlation already
 * protects build-failed indexes.
 */
final class JavacMainMethodAuthority {
  private JavacMainMethodAuthority() {}

  /** The gate outcome for one classic-main candidate. */
  enum Decision {
    /** The correlated member's shape is classic — emit the unchanged record. */
    CLASSIC,
    /** The correlated member's shape is not classic — the launch arm only. */
    LAUNCH_ONLY,
    /** The owner-resolved member_absent false attribution — no fact. */
    DECLINE,
    /** Javac has no provable opinion — the #186 textual ladder decides. */
    LADDER
  }

  /**
   * The javac-authority decision for one classic-main candidate whose
   * correlation was computed through the shared owner normalization.
   * The CLASSIC/LAUNCH_ONLY authority additionally requires the
   * correlated member to BE the candidate's own declaration — the
   * launch-arm offset window ({@link JavacLaunchProtocol}'s
   * {@code withinDeclarationWindow} semantics): name+arity correlation
   * alone is not declaration identity (the CodeRabbit round: a
   * unicode-escape comment hides a {@code void main(int n)} from
   * javac but not from the textual scanner, and the group-scoped rule
   * would let the fake candidate borrow the real member's shape). An
   * identity miss keeps the textual ladder — never a borrowed shape.
   */
  static Decision decide(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      JavacCorrelation correlation,
      SourceMetadataScannerState.MethodInfo method) {
    if (!indexCompilesAtEstateRelease(scanner)) {
      return Decision.LADDER;
    }
    Optional<JavacSourceSymbolIndex.MemberInfo> member =
        correlation.memberOptional();
    if (member.isPresent()) {
      if (!withinDeclarationWindow(member.orElseThrow(), method)) {
        return Decision.LADDER;
      }
      return isClassicShape(member.orElseThrow())
          ? Decision.CLASSIC
          : Decision.LAUNCH_ONLY;
    }
    return declinesOnMemberAbsence(scanner, file, ownerType, correlation)
        ? Decision.DECLINE
        : Decision.LADDER;
  }

  /**
   * The launch-arm offset window: the correlated member's declaration
   * starts within the textual candidate's own window
   * {@code [method.start(), method.end())} — the same identity
   * discipline {@link JavacLaunchProtocol#launchableMain} applies. An
   * UNKNOWN position (null or a non-positive start offset) declines —
   * identity not proven, the ladder decides.
   */
  private static boolean withinDeclarationWindow(
      JavacSourceSymbolIndex.MemberInfo member,
      SourceMetadataScannerState.MethodInfo method) {
    if (member.position() == null || member.position().startOffset() < 0) {
      return false;
    }
    long start = member.position().startOffset();
    return start >= method.start() && start < method.end();
  }

  /**
   * The classic-protocol shape on the index's canonical spellings:
   * {@code public static void main(java.lang.String[])} (the varargs
   * spelling agrees — javac erases it to the array type).
   */
  private static boolean isClassicShape(
      JavacSourceSymbolIndex.MemberInfo member) {
    return member.publicMember()
        && member.staticMember()
        && member.parameterTypes().equals(java.util.List.of("java.lang.String[]"));
  }

  /**
   * Whether the index compiled at the estate's java release (no
   * {@code release_clamped} degradation): a clamped compilation's
   * member shapes are not provable at the estate's language level —
   * newer-syntax units (compact source files at a runtime below 25)
   * poison sibling name resolution — so the classic gate declines to
   * the ladder. A degraded index degrades to today's behavior, never
   * to fact loss (the #211 coverage-lane lesson: JDK 17 lane,
   * release-25 estate).
   */
  private static boolean indexCompilesAtEstateRelease(
      SourceMetadataScanner scanner) {
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> !index.releaseClamped())
        .orElse(false);
  }

  /**
   * The owner-conditioned, name-level-conditioned
   * {@code member_absent} decline (PLAN-211 §3.2): the correlation
   * abstains member_absent (the name+kind+arity group is empty), the
   * owner key resolves to exactly one shape-usable index type
   * declared in the candidate's OWN file (an owner-key miss keeps the
   * ladder: javac has no provable opinion about THIS declaration),
   * AND the owner's name-level member list is empty ({@code main}
   * under ANY kind or arity — a member existing outside the
   * correlation group means an arity/kind disagreement, where the
   * false-attribution derivation does not hold and the ladder
   * decides).
   */
  private static boolean declinesOnMemberAbsence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      JavacCorrelation correlation) {
    if (correlation.abstentionOptional()
        .filter(evidence -> "member_absent".equals(evidence.code()))
        .isEmpty()) {
      return false;
    }
    return indexCompilesAtEstateRelease(scanner)
        && ownerResolvedInOwnFile(scanner, file, ownerType)
        && nameLevelMemberAbsent(scanner, ownerType);
  }

  /**
   * The launch-arm owner discipline: the owner key resolves to exactly
   * one shape-usable index type declared in the candidate's own file.
   */
  private static boolean ownerResolvedInOwnFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType) {
    if (ownerType == null || ownerType.isEmpty()) {
      return false;
    }
    java.nio.file.Path declarationFile =
        file.path().toAbsolutePath().normalize();
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> index.type(ownerType).stream()
            .filter(JavacFrameworkAnnotations::shapeIsUsable)
            .filter(type -> declarationFile.equals(type.file()))
            .count() == 1)
        .orElse(false);
  }

  /**
   * The name-level condition (round 6, finding 1): no index member
   * named {@code main} exists for the owner under any kind or arity.
   */
  private static boolean nameLevelMemberAbsent(
      SourceMetadataScanner scanner, String ownerType) {
    return JavacSourceSymbolIndex.of(scanner.context)
        .map(index -> index.members(ownerType, "main").isEmpty())
        .orElse(false);
  }
}
