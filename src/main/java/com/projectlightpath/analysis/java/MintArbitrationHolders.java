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

  /**
   * One single-static import's shadow verdict: TRUE when the holder
   * binds a type member of the name, FALSE when textually
   * indistinguishable (decline direction), null when vacuous or the
   * FIELD form.
   */
  static java.lang.Boolean singleStaticImportVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String imported, String simpleName) {
    if (!imported.endsWith("." + simpleName)) {
      // The member-static form imports a member NAME — vacuous.
      return null;
    }
    String holder =
        imported.substring(0, imported.length() - simpleName.length() - 1);
    // The holder resolves CONTEXTUALLY from the requesting unit (JLS
    // 6.5.5.1) — the resolved name feeds BOTH the bind walk and the
    // resolution check.
    java.util.Optional<String> resolvedHolder =
        scanner.resolveReferenceType(holder, file);
    String matchName = resolvedHolder.isEmpty()
        ? holder : resolvedHolder.orElseThrow();
    if (MintArbitrationHolders.holderMemberTypeCanBind(
            scanner, file, matchName, simpleName)) {
      return true;
    }
    if (!MintArbitrationHolders.typeResolvesInScan(scanner, matchName)) {
      return false;
    }
    // The holder-file fail-close (the escape-blind member view): a
    // body-escape-bearing holder file blinds the raw member-kind
    // consult — the FIELD-form conclusion below is a guess, so the
    // verdict maps to the AMBIGUOUS decline (FALSE here; the
    // consumers' fail-closed lanes veto/abstain, never a PROVEN
    // anything over an unprovable member view). An import-position
    // escape leaves plain body members raw-readable — the
    // facts-gated detector is the precise condition.
    java.util.Optional<SourceMetadataScannerState.SourceFile> holderFile =
        DeclaringFileResolution.selectedTypeFile(scanner, matchName);
    if (holderFile.isPresent()
        && MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, holderFile.orElseThrow())) {
      return false;
    }
    // The holder's SUPERCLASS fail-close: the single-level
    // superclass's declaring file, resolved through the inherited
    // arm's own machinery — an escape-bearing super file blinds the
    // raw inherited walk, so the FIELD-form conclusion is a guess
    // there too. The belt is inert-or-decline when the parse
    // authority covers the super file (over-abstention,
    // decline-direction). Direct SUPERINTERFACES carry their own
    // check at the boolean arm's cross-file tail (a veto there is
    // decline-direction everywhere it lands).
    if (holderSuperclassEscapeBlind(scanner, matchName)) {
      return false;
    }
    // A resolved holder with no type member of the name is the
    // FIELD form — no veto from this line.
    return null;
  }

  /**
   * TRUE when the holder's SINGLE-LEVEL superclass's declaring file is
   * escape-bearing outside imports — the raw inherited member walk is
   * blind there, so any FIELD-form conclusion over the holder's
   * inherited surface is a guess. The resolution reuses the inherited
   * arm's own machinery (firstSuperclassSpelling / extendedSuperclass
   * / selectedTypeFile — the superclassUnknownToScan path); a holder
   * with no extends clause, an unresolvable superclass, or an
   * out-of-scan one contributes NOTHING (those lanes keep their own
   * fail-closes). Multi-level chains stay the FLPATH-5124 house
   * residual.
   */
  static boolean holderSuperclassEscapeBlind(
      SourceMetadataScanner scanner, String holder) {
    // The RENDERING (the $-built declaring-file identity) feeds the
    // header machinery — the contextually resolved spelling is
    // DOT-qualified for nested holders and matches nothing there (the
    // oneSuperinterfaceSpellingBinds receipt, MintArbitrationInterfaces).
    java.util.List<DeclaringFileResolution.DeclaringFileMatch> matches =
        DeclaringFileResolution.declaringFilesOfType(scanner, holder);
    if (matches.size() != 1) {
      // A duplicate declaring file is illegal input — fail-closed
      // (the family standard); an unresolvable holder keeps the
      // callers' own fail-closes.
      return matches.size() > 1;
    }
    DeclaringFileResolution.DeclaringFileMatch match = matches.get(0);
    if (InheritedSuperclassResolution
            .firstSuperclassSpelling(match.file(), match.rendering()) == null) {
      return false;
    }
    java.util.Optional<String> resolved = InheritedSuperclassResolution
        .extendedSuperclass(scanner, match.file(), match.rendering());
    if (resolved.isEmpty()) {
      return false;
    }
    java.util.Optional<SourceMetadataScannerState.SourceFile> superFile =
        DeclaringFileResolution.selectedTypeFile(scanner, resolved.orElseThrow());
    return superFile.isPresent()
        && MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, superFile.orElseThrow());
  }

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
    return holderMemberTypeCanBind(
        scanner, requestingFile, holder, simpleName, true);
  }

  /**
   * CodeRabbit reply 5018904416 (thread 5009133096 follow-up): the
   * {@code requireStatic} variant — JLS 7.5.2 (type-on-demand NAMING
   * a type) supplies the named type's OWN DECLARED accessible member
   * types REGARDLESS of staticness ({@code false}; javac-probed P1/P2
   * — a public inner class member resolves through
   * {@code import p.Holder.*;}); JLS 7.5.4 static imports keep the
   * static-only predicate ({@code true}, every pre-R4 caller). P4
   * javac probe: 7.5.2 supplies NOTHING INHERITED ({@code import
   * p.Holder.*;} with {@code Inject} inherited from a parent fails
   * "cannot find symbol" — "declared in" excludes inherited members),
   * so the {@code false} variant SKIPS the inherited arms and the
   * unknown-superclass veto entirely (a holder with an unknown
   * superclass cannot hide what 7.5.2 never supplied — the k403
   * false-veto class). Both forms share the declaring-file scan,
   * the duplicate-match fail-closed, and the own-member HIDING
   * finality (JLS 8.1) — the static-import behavior and
   * holder-owned hiding rule the bot asked to preserve.
   */
  static boolean holderMemberTypeCanBind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      String holder, String simpleName,
      boolean requireStatic) {
    // OCR round 7 (finding 3): the caller passes the CONTEXTUALLY
    // RESOLVED holder (round 6, finding 1 — the single-static caller
    // resolves per JLS 6.5.5.1; the static-on-demand caller's
    // qualified spellings resolve absolutely); no second resolution
    // here. A duplicate match on the resolved name is illegal input
    // — fail-closed veto (the round-6 reviewer's guard).
    String matchName = holder;
    // CodeRabbit round 9 (thread 5012615001): the holder resolves to
    // its DECLARING FILE by the typeContaining rendering — a NESTED
    // holder (import static p.Outer.Holder.*, JLS 7.5.4) or a
    // SECONDARY top-level holder never equals the file's primary
    // typeName, so the former typeName-only match missed both (the
    // on-demand arm's false DEFINITE). The rendering $-joins NESTING
    // levels while the import spelling dots them. CodeRabbit thread
    // 5021480179: the SHARED declaring-file rule (raw-or-join-
    // normalized, DeclaringFileResolution.declaringFilesOfType)
    // — a $-named top-level holder matches VERBATIM (the blanket
    // $->. normalization could never match it), a nested holder's
    // dotted spelling through the JOIN conversion. The RAW rendering
    // ($-joined) becomes the member-identity name the own/inherited
    // arithmetic expects. A duplicate declaring file is illegal
    // input — fail-closed veto (the round-6 reviewer's guard).
    java.util.List<DeclaringFileResolution.DeclaringFileMatch> matches =
        DeclaringFileResolution.declaringFilesOfType(scanner, matchName);
    if (matches.size() > 1) {
      return true;
    }
    if (matches.isEmpty()) {
      return false;
    }
    matchName = matches.get(0).rendering();
    {
      SourceMetadataScannerState.SourceFile candidate = matches.get(0).file();
      OwnMemberOutcome ownOutcome = ownMemberBindOutcome(
          scanner, requestingFile, candidate, matchName, simpleName,
          requireStatic);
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
      // receipts). R4 (5018904416, javac-probed P4): the 7.5.2
      // variant supplies nothing inherited, so its arms end here.
      if (!requireStatic) {
        return false;
      }
      if (superclassUnknownToScan(scanner, candidate, matchName)) {
        return true;
      }
      if (InheritedMemberNames.inheritedMemberTypeNames(
              scanner, candidate, matchName, true).contains(simpleName)
          && inheritedMemberTypeBindsFromHolder(
              scanner, requestingFile, candidate, matchName, simpleName,
              requireStatic)) {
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
   * (a declaration passes memberTypeSuppliableToImport — the import
   * binds it, veto), SEEN_NOT_BINDABLE (a declaration exists but
   * fails the check — it HIDES any inherited namesake, JLS 8.1, and
   * the import binds nothing), or NONE (no own declaration — the
   * inherited arms run).
   */
  private static OwnMemberOutcome ownMemberBindOutcome(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile candidate,
      String holder, String simpleName, boolean requireStatic) {
    boolean seenOwnNamesake = false;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(candidate)) {
      if (!simpleName.equals(type.name())
          || !(holder + "$" + simpleName)
              .equals(scanner.typeContaining(candidate, type.start()))) {
        continue;
      }
      // OCR neutral-charter pass (7aec4baa) + the rev-5 pre-push
      // review (finding F1): a BINDABLE namesake short-circuits
      // (BINDS — the veto); a DUPLICATE (illegal input, the k417
      // family) also returns BINDS — the family fail-closed standard
      // (the former first-match take let a non-bindable first
      // suppress a bindable second and false-ADMIT). Only a SINGLE
      // non-bindable namesake falls through to the k381 FINAL
      // SEEN_NOT_BINDABLE at the loop's end.
      if (seenOwnNamesake) {
        return OwnMemberOutcome.BINDS;
      }
      seenOwnNamesake = true;
      if (MintArbitrationSuppliers.memberTypeSuppliableToImport(
          requestingFile, candidate, type, requireStatic)) {
        return OwnMemberOutcome.BINDS;
      }
    }
    return seenOwnNamesake
        ? OwnMemberOutcome.SEEN_NOT_BINDABLE
        : OwnMemberOutcome.NONE;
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
        || DeclaringFileResolution
            .selectedTypeFile(scanner, resolved.orElseThrow()).isEmpty();
  }

  /**
   * CodeRabbit round 1 (thread 500151624689): whether the holder's
   * INHERITED member type of the simple name is an ACCESSIBLE STATIC
   * member from the requesting unit — the declaration-level recheck
   * the memoized name-set walk cannot do (it returns NAMES only,
   * including non-static and protected members a single-static import
   * can never bind). The single-level superclass resolution follows
   * the shared {@code extendedSuperclass}/
   * {@code DeclaringFileResolution.declaringFilesOfType} machinery,
   * carrying the matched RENDERING into the member arithmetic
   * (CodeRabbit round 14, thread 5026446848 — the drift rule); the
   * member check is the SAME
   * {@link MintArbitrationSuppliers#memberTypeSuppliableToImport} the holder's OWN member types
   * consult. The single-level walk keeps the documented house
   * residual (multi-level superclass chains, PLAN-302).
   */
  private static boolean inheritedMemberTypeBindsFromHolder(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String simpleName, boolean requireStatic) {
    // CodeRabbit round 14 (thread 5026446848): carry the matched
    // rendering into the member arithmetic — the resolved spelling is
    // DOTTED for a nested superclass while typeContaining renders
    // $-joined (the levelInheritedMemberNames twin). OCR regression
    // pass (2026-12-23): a DUPLICATE declaring file (illegal input)
    // vetoes fail-closed — the holder arm's round-6 guard mirrored (a
    // first-match take could skip a bindable member in the second
    // file and false-ADMIT).
    java.util.Optional<String> superTypeName =
        InheritedSuperclassResolution.extendedSuperclass(
            scanner, holderFile, holder);
    if (superTypeName.isEmpty()) {
      return false;
    }
    java.util.List<DeclaringFileResolution.DeclaringFileMatch> matches =
        DeclaringFileResolution.declaringFilesOfType(
            scanner, superTypeName.orElseThrow());
    if (matches.size() > 1) {
      return true;
    }
    return matches.stream()
        .anyMatch(match -> inheritedMemberDeclarationBinds(
            scanner, requestingFile, match.file(),
            match.rendering(), simpleName, requireStatic));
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
    return inheritedMemberDeclarationBinds(
        scanner, requestingFile, superFile, superTypeName, simpleName, true);
  }

  static boolean inheritedMemberDeclarationBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile superFile,
      String superTypeName, String simpleName, boolean requireStatic) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superFile)) {
      if (simpleName.equals(member.name())
          && (superTypeName + "$" + simpleName).equals(
              scanner.typeContaining(superFile, member.start()))
          && MintArbitrationSuppliers.memberTypeSuppliableToImport(
              requestingFile, superFile, member, requireStatic)) {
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
    // CodeRabbit round 9 (thread 5012615001): the SAME declaration
    // identity as holderMemberTypeCanBind — the typeContaining
    // rendering, so nested and secondary-top-level holders resolve
    // identically in both checks. CodeRabbit thread 5021480179: the
    // SHARED declaring-file rule (raw-or-join-normalized), the same
    // single "$ rule" the holder arm consults.
    return !DeclaringFileResolution
        .declaringFilesOfType(scanner, holder).isEmpty();
  }

}
