package com.projectlightpath.analysis.java;

import java.util.Optional;

/**
 * Issue #211 (slice 5, PLAN-211 §3.1/§3.2): the javac verdict on one
 * textual classic-main candidate. Extracted from
 * {@link FrameworkMainMethodScanning} per the PMD GodClass measurement
 * (the #94 extraction precedent — behavior identical, placement
 * documented in the REFACTOR commit).
 *
 * <p>When the candidate correlates to a {@link JavacSourceSymbolIndex}
 * member, the member's CANONICAL shape decides: {@code CLASSIC} (the
 * correlated member is public, static, with one {@code
 * java.lang.String[]} parameter), or {@code NOT_CLASSIC} (the #186
 * String-shadow ladder is not consulted — the launch arm sees the
 * reject). A {@code member_absent} abstention declines the candidate
 * ({@code DECLINE}) only under the launch arm's owner discipline —
 * the owner must resolve to a unique, shape-usable index type
 * declared in the candidate's own file, so owner-key misses (e.g. an
 * escape-spelled package directive defeating the textual
 * {@code packageName} read) never silently drop a legitimate main.
 * Everything else — flag off, index absent, build-failed-silenced,
 * multi-type files, comment corruption, error members, overload-group
 * conflicts — is {@code UNDECIDED}: the textual ladder keeps the
 * authority (the slice-1-R4 no-opinion class).
 */
final class JavacMainMethodGate {
  private JavacMainMethodGate() {}

  /** The javac verdict on one textual classic-main candidate. */
  enum Verdict {
    /** The correlated member has the classic shape — emit the classic fact. */
    CLASSIC,
    /** The correlated member lacks the shape — the launch arm only; no ladder. */
    NOT_CLASSIC,
    /** A false attribution the index disproves — no fact, no diagnostic. */
    DECLINE,
    /** javac has no provable opinion — the textual ladder decides. */
    UNDECIDED
  }

  /** The verdict for one candidate, through the shared owner normalization. */
  static Verdict verdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return Verdict.UNDECIDED;
    }
    // A release-clamped index compiled the estate under an OLDER
    // Java's name resolution (Inputs.clampedRelease: context release
    // above the runtime feature): its member shapes are not the
    // estate's truth — e.g. a compact unit's implicit class shadows
    // differently under the clamped release than under the estate's
    // release (j28g, probe-measured under the pinned Temurin 17
    // coverage lane) — so the gate abstains and the textual ladder
    // (javac-probed on the estate's release shapes) keeps the
    // authority. The safe direction per AGENTS: abstention over a
    // release-divergent canonical answer.
    Optional<JavacSourceSymbolIndex> index =
        JavacSourceSymbolIndex.of(scanner.context);
    if (index.isEmpty()
        || index.orElseThrow().diagnostics().stream()
            .anyMatch(diagnostic -> "release_clamped".equals(diagnostic.code()))) {
      return Verdict.UNDECIDED;
    }
    String ownerType = scanner.ownerTypeFor(file, method);
    if (ownerType == null || ownerType.isEmpty()) {
      return Verdict.UNDECIDED;
    }
    JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
        .correlatedMethod(file, ownerType, method);
    if (correlation.memberOptional().isPresent()) {
      return classicShape(correlation.memberOptional().orElseThrow())
          ? Verdict.CLASSIC
          : Verdict.NOT_CLASSIC;
    }
    return declinesOnMemberAbsence(scanner, file, ownerType, correlation)
        ? Verdict.DECLINE
        : Verdict.UNDECIDED;
  }

  /**
   * The classic-protocol shape from the index member's canonical
   * vectors — the exact spelling {@code MemberTypeShapes.canonicalType}
   * renders for an erased {@code java.lang.String[]} parameter
   * (varargs erase to the same spelling, matching the ladder's
   * {@code ...}-normalization).
   */
  private static boolean classicShape(
      JavacSourceSymbolIndex.MemberInfo member) {
    return member.publicMember()
        && member.staticMember()
        && member.parameterTypes().size() == 1
        && member.parameterTypes().get(0).equals("java.lang.String[]");
  }

  /**
   * A {@code member_absent} abstention declines the candidate only
   * when the owner resolves to a unique, shape-usable index type
   * declared in the candidate's own file (the launch arm's owner
   * discipline, {@code JavacLaunchProtocol.launchableMain}): the
   * abstention fires on owner-key MISSES too (the correlation checks
   * no owner resolution before the empty-group return), so an
   * unconditioned decline would drop legitimate mains on any
   * owner-spelling divergence between the textual dialect and the
   * index. Protective-only by measurement: no wrong emission is known
   * to ride this path today (the local-class shape abstains
   * multi_type_file before the group lookup).
   */
  private static boolean declinesOnMemberAbsence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      JavacCorrelation correlation) {
    if (!correlation.abstentionOptional()
        .map(evidence -> "member_absent".equals(evidence.code()))
        .orElse(false)) {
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
}
