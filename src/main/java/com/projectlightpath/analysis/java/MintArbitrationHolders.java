package com.projectlightpath.analysis.java;

  /**
 * The mint arbiter's HOLDER-RESOLUTION arms, extracted from
 * {@link MintArbitration} as a PMD-forced placement change (PR #370
 * round-7 gates: MintArbitration crossed the GodClass metric —
 * WMC/ATFD/TCC; the holder/member-type family is a cohesive unit and
 * moves VERBATIM, behavior identical, receipted in the commit message
 * per the AGENTS placement rule).
 *
 * <p>The family answers ONE question: what IN-SCAN member type can a
 * single-static import from a given holder actually BIND — the
 * own-member loop with hiding (JLS 8.1), the single-level inherited
 * arm with the declaration-level staticness/accessibility recheck,
 * and the direct-superinterface arm with same-CU resolution and
 * fail-closed unknowns.
 */
final class MintArbitrationHolders {

  private MintArbitrationHolders() {}

  /**
   * True when the holder's file declares — or INHERITS — a member TYPE
   * of the simple name that a single-static import from the REQUESTING
   * compilation unit can bind (#340 CR1, threads 4980952594/4980952609):
   * <ul>
   * <li>OWN declarations: the matched member type must be ACCESSIBLE
   *     from the requesting unit (public — explicit, or implicit when
   *     immediately owned by an interface, JLS §9 — or
   *     package-private/protected within the same package, JLS 6.6.1)
   *     and STATIC (declared static, a nested interface — annotation
   *     interfaces included — or interface-owned, all implicitly
   *     static, JLS §9). A private or non-static class-owned member
   *     annotation is INACCESSIBLE to the import —
   *     the import binds the accessible FIELD instead and never
   *     vetoes.
   * <li>INHERITED member types: the #301 D5 machinery
   *     ({@link InheritedMemberNames#inheritedMemberTypeNames}) — a
   *     holder extending a parent that declares the type resolves the
   *     importable type and vetoes; deeper chains are the documented
   *     house residual. An accessible FIELD-only import (no type
   *     member, own or inherited) stays non-shadowing (JLS 6.5.2).
   * </ul>
   */
  static boolean holderMemberTypeCanBind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      String holder, String simpleName) {
    // OCR round 6 (finding 1): the holder spelling resolves
    // CONTEXTUALLY from the requesting unit (JLS 6.5.5.1 — a simple
    // "Holder" binds the same-package type or an on-demand-imported
    // one, not whatever a raw-name walk hits first); an ambiguous or
    // unresolvable spelling leaves holderMemberTypeCanBind with no
    // match, and the CALLER's typeResolvesInScan veto owns the
    // fail-closed decline. A duplicate match on the RESOLVED name is
    // illegal input — fail-closed veto (the reviewer's guard).
    java.util.Optional<String> resolvedHolder =
        scanner.resolveReferenceType(holder, requestingFile);
    String matchName = resolvedHolder.isEmpty() ? holder : resolvedHolder.orElseThrow();
    SourceMetadataScannerState.SourceFile matched = null;
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      // OCR round 2 (findings 7+8): COMPACT units are skipped like
      // every sibling resolution arm (the selectedTypeFile CR2-4/#266
      // receipt) — the implicit class's file-derived name is not
      // source-referenceable (probe P16), so it can never be the
      // import's holder; matching it would kill the fail-closed
      // unresolved-holder veto.
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      if (!candidate.typeName().equals(matchName)) {
        continue;
      }
      if (matched != null) {
        return true;
      }
      matched = candidate;
    }
    if (matched == null) {
      return false;
    }
    {
      SourceMetadataScannerState.SourceFile candidate = matched;
      OwnMemberOutcome ownOutcome = ownMemberBindOutcome(
          scanner, requestingFile, candidate, matchName, simpleName);
      if (ownOutcome == OwnMemberOutcome.BINDS) {
        return true;
      }
      // #340 CR1 (thread 4980952594): the inherited arm — a resolved
      // holder inheriting the member type from its (single-level)
      // superclass binds the import the same way. CodeRabbit round 1
      // (thread 500151624689): the memoized NAME-SET consult is the
      // cheap gate, but a single-static import binds only ACCESSIBLE
      // STATIC members — the inherited DECLARATION is re-checked
      // (inheritedMemberTypeBindsFromHolder): a non-static inherited
      // member type or a protected one inaccessible from the
      // requesting unit binds nothing, so the wildcard admit stands;
      // public inherited annotation types (implicitly static, k349)
      // keep vetoing. CodeRabbit round 5 (thread 5004921034): the
      // holder's OWN member type of the name HIDES the inherited one
      // (JLS 8.1) — an own declaration seen above (bindable or not)
      // makes the own result FINAL; the inherited arm is not
      // consulted past it. CodeRabbit round 5 (thread 5005062225):
      // DIRECT SUPERINTERFACES bind the same way (JLS 8.1.5 — member
      // types are inherited from implemented interfaces; interface
      // members are implicitly public static) — the extends-only
      // name-set gate cannot see them, so the superinterface arm
      // runs independently (single-level, direct clauses only — the
      // AGENTS-documented house residual for deeper chains).
      if (ownOutcome == OwnMemberOutcome.SEEN_NOT_BINDABLE) {
        return false;
      }
      // OCR round 4 (finding 1): the extends arm's fail-closed
      // unknown-superclass veto (the helper's javadoc carries the
      // receipts).
      if (superclassUnknownToScan(scanner, candidate, matchName)) {
        return true;
      }
      if (InheritedMemberNames.inheritedMemberTypeNames(
              scanner, candidate, matchName, true).contains(simpleName)
          && inheritedMemberTypeBindsFromHolder(
              scanner, requestingFile, candidate, matchName, simpleName)) {
        return true;
      }
      return MintArbitrationInterfaces.directSuperinterfaceMemberTypeBinds(
          scanner, requestingFile, candidate, matchName, simpleName);
    }
  }

  /** The own-member loop's tri-state (the PMD-forced extraction). */
  private enum OwnMemberOutcome { BINDS, SEEN_NOT_BINDABLE, NONE }

  /**
   * The holder's OWN member-type outcome for the simple name: BINDS
   * (a declaration passes staticImportableMemberType — the import
   * binds it, veto), SEEN_NOT_BINDABLE (a declaration exists but
   * fails the check — it HIDES any inherited namesake, JLS 8.1, and
   * the import binds nothing), or NONE (no own declaration — the
   * inherited arms run).
   */
  private static OwnMemberOutcome ownMemberBindOutcome(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile candidate,
      String holder, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(candidate)) {
      if (!simpleName.equals(type.name())
          || !(holder + "$" + simpleName)
              .equals(scanner.typeContaining(candidate, type.start()))) {
        continue;
      }
      return MintArbitrationSuppliers.staticImportableMemberType(
          requestingFile, candidate, type)
              ? OwnMemberOutcome.BINDS
              : OwnMemberOutcome.SEEN_NOT_BINDABLE;
    }
    return OwnMemberOutcome.NONE;
  }

  /**
   * OCR round 4 (finding 1): TRUE when the holder's SUPERCLASS is
   * declared but UNRESOLVABLE or OUT-OF-SCAN — the inherited members
   * are UNKNOWN, and the extends arm vetoes fail-closed (the same
   * treatment the direct-superinterface arm applies: a legal import
   * may bind an accessible static member type inherited from the
   * unseen superclass; treating the holder as field-form would admit
   * a provable shadow — a false DEFINITE). The clause read
   * distinguishes "no superclass" (FALSE — nothing to see) from "a
   * superclass that cannot be seen" (TRUE); the receipted
   * over-decline covers the classpath-superclass shape (the
   * Serializable precedent).
   */
  private static boolean superclassUnknownToScan(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder) {
    if (InheritedSuperclassResolution
            .firstSuperclassSpelling(holderFile, holder) == null) {
      return false;
    }
    java.util.Optional<String> resolved = InheritedSuperclassResolution
        .extendedSuperclass(scanner, holderFile, holder);
    return resolved.isEmpty()
        || InheritedSuperclassResolution
            .selectedTypeFile(scanner, resolved.orElseThrow()).isEmpty();
  }

  /**
   * CodeRabbit round 1 (thread 500151624689): whether the holder's
   * INHERITED member type of the simple name is an ACCESSIBLE STATIC
   * member from the requesting unit — the declaration-level recheck
   * the memoized name-set walk cannot do (it returns NAMES only,
   * including non-static and protected members a single-static import
   * can never bind). The single-level superclass resolution follows
   * the shared {@code extendedSuperclass}/{@code selectedTypeFile}
   * machinery (the drift rule); the member check is the SAME
   * {@link #staticImportableMemberType} the holder's OWN member types
   * consult. The single-level walk keeps the documented house
   * residual (multi-level superclass chains, PLAN-302).
   */
  private static boolean inheritedMemberTypeBindsFromHolder(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String simpleName) {
    return InheritedSuperclassResolution.extendedSuperclass(
            scanner, holderFile, holder)
        .flatMap(superTypeName -> InheritedSuperclassResolution
            .selectedTypeFile(scanner, superTypeName)
            .filter(superFile -> inheritedMemberDeclarationBinds(
                scanner, requestingFile, superFile, superTypeName, simpleName)))
        .isPresent();
  }

  /**
   * Whether the superclass's IMMEDIATELY-OWNED member type of the
   * simple name passes the static-importable check (the same
   * member-owner arithmetic the shared {@code
   * levelInheritedMemberNames} walk applies).
   */
  static boolean inheritedMemberDeclarationBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile superFile,
      String superTypeName, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superFile)) {
      if (simpleName.equals(member.name())
          && (superTypeName + "$" + simpleName).equals(
              scanner.typeContaining(superFile, member.start()))
          && MintArbitrationSuppliers.staticImportableMemberType(requestingFile, superFile, member)) {
        return true;
      }
    }
    return false;
  }

/** True when a scanned file's top-level type IS the holder. */
  static boolean typeResolvesInScan(
      SourceMetadataScanner scanner, String holder) {
    // OCR round 2 (findings 7+8): compact units' implicit names are
    // never resolvable holders (not source-referenceable, P16).
    return scanner.files().stream()
        .anyMatch(candidate -> !CompactSourceFileDetection
                .isCompactUnit(scanner.context, candidate)
            && candidate.typeName().equals(holder));
  }

}
