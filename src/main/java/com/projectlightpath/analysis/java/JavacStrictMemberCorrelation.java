package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The STRICT member correlation of the observer signature-key machinery
 * (#301, PLAN-301 D1/D2): the standard {@link JavacMemberCorrelation}
 * outcome plus the two bounded recovery arms. EXTRACTED from
 * {@code JavacMemberCorrelation} as a behavior-identical placement change
 * the PMD GodClass metric forced on the post-D1 tree (WMC=52 over the
 * threshold, measured under the digest-pinned Temurin 17; the
 * {@code JavacOverloadBijection} / {@code JavacMemberGroupIndex}
 * precedents — placement documented per AGENTS; every rule moved here
 * verdict-identical, the callers delegate through the package-private
 * forms).
 *
 * <p>Arm 1 (D1, the strict retry): tolerates ONLY the
 * {@code multi_type_file} abstention from a non-build-failed index — the
 * trigger is the ABSTENTION EVIDENCE CODE itself, so it structurally
 * cannot fire on a build-failed index ({@code withSilencedEvidence} has
 * already converted those abstentions to EMPTY before this class sees
 * them — cell C3 pins the chain) and cannot fire with the flag off (an
 * empty correlation carries no evidence — the K122 opt-out world is
 * untouched). The retry re-runs the group-scoped rule with the
 * {@code singleTypeFile} guard SKIPPED and everything else preserved: the
 * comment guard still FIRST (comment shapes are arm 2's, never the
 * retry's), the (file, owner)-scoped group unchanged, the bijection's
 * textual sibling list OWNER-SCOPED (an unrelated top-level type's
 * same-name method must not break the sibling-count bijection, cell C2),
 * and the declaration-window guard kept (the R19-1/D14-1 identity
 * discipline).
 *
 * <p>Consumer: the observer signature-key machinery ONLY
 * ({@code InheritedObserverScanning.observerSignatureKey}); every other
 * consumer keeps {@code JavacMemberCorrelation.correlatedMethod} — the
 * standard bijection's unscoped sibling list is the documented K155
 * baseline: the standard path only reaches the bijection in single-type
 * files (the {@code singleTypeFile} guard precedes it), where unscoped IS
 * owner-scoped because {@code typesIn} is fed from the index extractor's
 * {@code visitClass} over every class — nested, local and anonymous
 * included. A future cleanup unifying the lists must re-derive that
 * invariant. A decline keeps the caller's TEXT fallback (never a silent
 * loss).
 */
final class JavacStrictMemberCorrelation {
  private final SourceMetadataScanner scanner;
  private final AnalysisContext context;

  private JavacStrictMemberCorrelation(SourceMetadataScanner scanner) {
    this.scanner = scanner;
    this.context = scanner.context;
  }

  /** Returns the strict correlation bound to one scanner's context. */
  static JavacStrictMemberCorrelation of(SourceMetadataScanner scanner) {
    return new JavacStrictMemberCorrelation(scanner);
  }

  /**
   * The standard outcome when it correlates or abstains for any cause the
   * strict arms do not tolerate; otherwise the applicable recovery arm.
   */
  JavacCorrelation correlatedMethodStrict(
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      SourceMetadataScannerState.MethodInfo method) {
    JavacCorrelation standard =
        JavacMemberCorrelation.of(scanner).correlatedMethod(file, ownerType, method);
    if (standard.memberOptional().isPresent()) {
      return standard;
    }
    String abstentionCode = standard.abstentionOptional()
        .map(JavacAbstentionEvidence::code)
        .orElse("");
    if (JavacMemberCorrelation.ABSTENTION_MULTI_TYPE_FILE.equals(abstentionCode)) {
      return strictRetry(file, ownerType, method);
    }
    if (JavacMemberCorrelation.ABSTENTION_COMMENT_CORRUPTED_PARAMETERS
        .equals(abstentionCode)) {
      return identityRecovery(file, ownerType, method, standard);
    }
    return standard;
  }

  /**
   * Arm 2 (#301 D2 — the routed PR-#280 thread 4950954466's bounding
   * decision, receipted in PLAN-301 §2): the comment-corrupted
   * parameter split is untrustworthy, so the arity/group/bijection
   * cannot run — but the member's IDENTITY can be proven WITHOUT it:
   * the (same-file, owner, name, kind)-scoped index members filtered
   * by the DECLARATION-WINDOW position. Exactly ONE window-passing
   * survivor proves the declaration's own member (the R19-1 file
   * identity + the D14-1 window discipline), and the caller renders
   * its canonical shapes through the SAME \u0001-tagged branch as any
   * correlated member (a recovered key can never equal a cross-file
   * TEXT key — the K125 tag invariant). The WINDOW filter runs FIRST
   * (#301 CR round 2, thread 4972713154): an unrelated error-typed
   * same-name overload OUTSIDE the declaration's window cannot block a
   * PROVEN identity — abstaining the recovery there leaves a text key
   * and mints a spurious mixed-domain extra fact, the fabrication
   * direction. Only the SINGLE WINDOW SURVIVOR is error-checked: an
   * error-typed survivor abstains (rendering error types would be
   * fail-open fabrication); zero or multiple survivors abstain
   * (fail-closed, the residual bounded to shapes position cannot
   * prove). This is NOT the standard path's pre-uniqueness error
   * pre-count — there the group selection itself needs it; here the
   * window already proves identity. Cross-file
   * capable BY CONSTRUCTION: the identity checks are file, owner, and
   * window — no text is compared across files anywhere (the thread's
   * explicit requirement).
   */
  private JavacCorrelation identityRecovery(
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      SourceMetadataScannerState.MethodInfo method,
      JavacCorrelation standard) {
    Optional<JavacSourceSymbolIndex> index = JavacSourceSymbolIndex.of(context);
    if (index.isEmpty()) {
      return standard;
    }
    List<JavacSourceSymbolIndex.MemberInfo> candidates =
        JavacMemberCorrelation.sameFileOwnerMembers(file, ownerType, index.orElseThrow())
            .stream()
            .filter(member -> method.name().equals(member.name())
                && "method".equals(member.kind()))
            .toList();
    List<JavacSourceSymbolIndex.MemberInfo> inWindow = candidates.stream()
        .filter(member ->
            JavacMemberCorrelation.withinDeclarationWindow(member, method))
        .toList();
    if (inWindow.size() != 1) {
      return standard;
    }
    if (inWindow.get(0).errorType()) {
      return standard;
    }
    return JavacCorrelation.correlated(inWindow.get(0));
  }

  /** Arm 1: the multi_type_file-tolerant re-run of the group-scoped rule. */
  private JavacCorrelation strictRetry(
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      SourceMetadataScannerState.MethodInfo method) {
    Optional<JavacSourceSymbolIndex> index = JavacSourceSymbolIndex.of(context);
    if (index.isEmpty()) {
      return JavacCorrelation.empty();
    }
    int arity =
        SourceMetadataScanner.parameters(method.parameters()).size();
    return JavacMemberCorrelation.withSilencedEvidence(index.orElseThrow(),
        JavacMemberCorrelation.windowed(method,
            JavacAbstentionEvidence.memberIdentity(
                ownerType, method.name(), arity),
            JavacMemberCorrelation.of(scanner).correlatedWithIndex(
                file, ownerType, method,
                ownerScopedMethods(file, ownerType), "method",
                method.name(), index.orElseThrow(), true)));
  }

  /**
   * The owner-scoped textual methods of one file (#301 D1): the strict
   * retry's bijection sibling list. The owner is derived through the
   * SAME {@code ownerTypeFor} normalization the caller's ownerType uses,
   * so a sibling from an unrelated top-level type in the same
   * multi-type file is excluded by construction.
   */
  private List<SourceMetadataScannerState.MethodInfo> ownerScopedMethods(
      SourceMetadataScannerState.SourceFile file,
      String ownerType) {
    List<SourceMetadataScannerState.MethodInfo> result = new ArrayList<>();
    for (SourceMetadataScannerState.MethodInfo sibling
        : SourceMetadataScanner.methods(file)) {
      if (scanner.ownerTypeFor(file, sibling).equals(ownerType)) {
        result.add(sibling);
      }
    }
    return result;
  }
}
