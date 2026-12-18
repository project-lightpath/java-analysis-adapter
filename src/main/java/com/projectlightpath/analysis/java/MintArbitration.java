package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;

import java.util.List;
import java.util.Optional;

/**
 * The mint-arbitration seam of the #302 fresh build: the witness-point
 * defenses consulted by the member gate's producer-evidence arm (D3),
 * and — landing with D1 — the wildcard-path simple-admit arbitration
 * (the registry ∨ arbiter disjunction at the field/method mint sites).
 *
 * <p>FRESH-BUILD NOTE (#302, the owner ruling): the reference tree's
 * {@code InheritedInjectionKeys} hoist is superseded — this class is the
 * one seam home; nothing is transplanted from the closed PR #280 tree.
 */
final class MintArbitration {

  /**
   * The witness-point defenses of the producer-evidence arm (#302 D3,
   * K158): the ANONYMOUS-OWNER belt (the K134 class). The gateway's
   * position arm already declined anonymous POSITIONS (the
   * declaration-start-normalized probe); this supplier is the second,
   * independent belt for the NAME form — a gateway consumer that ever
   * loses the position input still declines the anonymous owner.
   *
   * <p>The member static/final defenses and the kind exclusions STAY at
   * their owning layers, consulted never transcribed (the drift rule):
   * the mint keeps InjectionMemberScanning's modifier checks verbatim,
   * and {@code isArcBeanClassShape} carries the shape/kind exclusions in
   * the same conjunction that admits the arm. This supplier VETOES, it
   * never admits.
   */
  static boolean witnessPointDefensesDecline(String ownerType) {
    return SourceMetadataScanner.isAnonymousOwner(ownerType);
  }

  // ------------------------------------------------------------------
  // #302 D1 — the wildcard-path simple-admit arbiter (the registry ∨
  // arbiter disjunction at the field/method mint sites).
  // ------------------------------------------------------------------

  /** The three injection-marker simple names, the registry's consult order. */
  private static final List<String> INJECTION_MARKERS =
      List.of("Inject", "Autowired", "Resource");

  /**
   * The SINGLE-STATIC import probe (#302 D1 conjunct (e),
   * REVIEW_302_2 finding 1 — CRITICAL): {@code extractImportedNames} is
   * INVISIBLE to every {@code import static ...} form (the capture CAN
   * begin at the literal {@code static} — it is a valid identifier —
   * but the inter-word space between {@code static} and the package
   * name matches neither a segment class nor the {@code \s*;} tail, so
   * the line never completes a capture — verified by run against the
   * exact widened pattern), so the type-form shadow needs its OWN
   * probe. The pattern adopts the family's inter-segment
   * {@code \s*\.\s*} alternation (REVIEW_302_3 finding 3: the spaced
   * {@code import static x . Outer . Inject ;} is legal Java and must
   * decline like the compact form) and, since #340 CR3, the ONE
   * forward token scan — Java's own identifier classes, unbounded
   * repetitions, the rejected-shape timing probes re-run there (the
   * tightDot spaced twins). The segment classes DELIBERATELY exclude
   * {@code *}: the static-on-demand form {@code import static
   * x.Inject.*;} fails the {@code \s*;} tail exactly like the on-demand
   * single-type form and ADMITS VACUOUSLY (JLS 6.4.1: an on-demand
   * static import never shadows); the member-static form
   * {@code import static x.Inject.REGION;} imports the NAME REGION and
   * is excluded by the final-segment check (k202/k202b pin the
   * vacuity). NEVER widen extractImportedNames itself — every
   * importedTypes consumer rides it.
   */
  private static final java.util.regex.Pattern SINGLE_STATIC_IMPORT =
      java.util.regex.Pattern.compile(
          // #340 CR3 (thread 4981861849, both sub-findings): the forward
          // token scan, the extractImportedNames twin — the segment
          // classes ARE Java's own identifier classes
          // (\p{javaJavaIdentifierStart}/\p{javaJavaIdentifierPart}:
          // connector punctuation U+203F and letter numbers U+2163
          // included), dot- and star-free, joined by a possessive
          // `\s*\.\s*` alternation, UNBOUNDED: compact, spaced, and
          // first-dot-spaced holder names of ANY dot count parse
          // whole (the bot's 65-dot compact AND first-dot-spaced
          // asks), and the failing match is a single linear pass
          // (disjoint classes, the tightDot probes). `*` stays OUT of
          // the segments so the static-on-demand form
          // `import static x.Inject.*;` fails the `\s*;` tail — it
          // ADMITS VACUOUSLY, JLS 6.4.1; k202/k202b pin the vacuity,
          // and the unparsedImportMentions fail-closed guard still
          // declines a genuinely dropped relevant line. NEVER widen
          // extractImportedNames itself — every importedTypes
          // consumer rides it.
          "(?m)\\bimport\\s+static\\s+"
              + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+"
              + "(?:\\s*+\\.\\s*+"
              + "[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)"
              + "\\s*;");

  /**
   * The wildcard-path simple-admit arbitration (#302 D1): the marker row
   * that admits through the WILDCARD path, or empty. Called ONLY after
   * the registry consult declined — the disjunction is the mint site's
   * (registry ∨ arbiter); the CONSTRUCTOR mint stays registry-only (the
   * K119 ruling: its over-approximation is load-bearing in the e2e
   * late-loading/cdi-injection expectation).
   *
   * <p>MASKING DISCIPLINE (the K127h class): the arbiter consults the
   * SAME {@code maskAnnotationArguments(rawBlock)} view the registry
   * adapter uses — a {@code @Wrap(@Inject("x"))} VALUE occurrence never
   * arms the arbiter.
   *
   * <p>The wildcard path admits a simple marker occurrence ONLY when the
   * row's canonical on-demand import is present AND no conjunct of the
   * full six shadows it. The base probe consults
   * {@link AnnotationSurfaceWildcard#canonicalAmbiguity} DIRECTLY — its
   * arms already own the on-demand membership, the explicit-import
   * no-ambiguity (a foreign single-type import provably wins the
   * binding, JLS 6.4.1 — conjunct (f)), the same-CU top-level namesake
   * (conjunct (b)), and the enclosing-chain member shadow (conjunct
   * (a), BODY-scoped for the METHOD_BLOCK rows) — never a transcribed
   * copy (the drift rule). The arbiter adds the three conjuncts the
   * value-lane probe does not carry:
   * <ul>
   * <li>(c) the INHERITED member namesake (BODY/IncludingSelf — the
   *     #301 D5 machinery; the canonical engine's own occurrences
   *     exclude the shadowed simple spelling, so the probe's
   *     canonicalSimple arm cannot see it);
   * <li>(d) the same-package namesake in another SCANNED compilation
   *     unit (JLS 6.4.1/6.5.5: a same-package top-level type beats an
   *     on-demand import) — the walk sees only scanned CUs, the
   *     receipted scan-coverage residual (PLAN-302 Residuals); compact
   *     units are missed vacuously (the implicit class is not textually
   *     declared — the javac-probed mirror precedent, #266 CR2-4; the
   *     k225 probe pins it);
   * <li>(e) the single-static TYPE-form import (the dedicated probe
   *     above, with the in-scan member-kind resolution: a resolved
   *     holder declaring NO type member of the name is a FIELD-form
   *     import — it never binds the type context, JLS 6.5.2 — and does
   *     not veto; an UNRESOLVED holder is textually indistinguishable
   *     from the type form and vetoes — the receipted decline-direction
   *     residual).
   * </ul>
   *
   * <p>Per-marker disjunction (the K222 discipline):
   * qualifiedCanonical ∨ surfaceDeclared∧¬shadow ∨ arbiter∧¬shadow —
   * the qualified spelling is the registry's business (k230: the
   * arbiter's simple-occurrence probe short-circuits before any import
   * machinery when the block carries no simple occurrence).
   */
  static Optional<AnnotationSurfaceRegistry.AnnotationSurfaceRow>
      arbitratedSimpleInjectAdmit(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String owner, String rawBlock) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    for (String marker : INJECTION_MARKERS) {
      if (wildcardMarkerAdmitted(scanner, file, owner, masked, marker)) {
        return Optional.of(AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker));
      }
    }
    return Optional.empty();
  }

  /**
   * One marker's wildcard-admit arms, evaluated INDEPENDENTLY of the
   * other markers (#340 CR3, thread 4981861813 — extracted from the
   * arbiter loop, behavior-identical for the admit order). The
   * occurrence short-circuit (k230) stays FIRST — before any import
   * machinery; the conjunct order and receipts are the loop's own
   * (see {@link #arbitratedSimpleInjectAdmit}'s javadoc above).
   * #340 CR4 (threads 4983002729 + 4983002778): the row lookup folds
   * into the SHARED set-parameterized
   * {@link #wildcardSimpleNameAdmitted} (the drift rule: the
   * {@code @VetoedProducer} veto and the gate's jakarta-only
   * {@code @Inject} eligibility consult ride the same arms) —
   * byte-identical for both existing callers.
   */
  private static boolean wildcardMarkerAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String masked, String marker) {
    return wildcardSimpleNameAdmitted(scanner, file, owner, masked, marker,
        AnnotationSurfaceRegistry.canonicalSet(
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker)));
  }

  /**
   * #340 CR4 (threads 4983002729 + 4983002778): whether one simple
   * annotation occurrence binds its CANONICAL name through an
   * on-demand import — the wildcard-binding decision for a bare
   * (simpleName, canonical FQNs) pair, sharing the arbiter's exact
   * arms with every row consumer: the occurrence short-circuit (k230),
   * the ambiguity probe's on-demand-membership / explicit-import /
   * same-CU-top-level / member-shadow / inherited-shadow conjuncts
   * (BODY-scoped — method-block sites), the same-package cross-file
   * candidates, the single-static TYPE-form shadow, and the
   * parser-limit fail-closed. Consumers: the injection arbiter (row
   * form), the {@code @VetoedProducer} producer veto, and the
   * eligibility gate's jakarta {@code @Inject} consult.
   */
  static boolean wildcardSimpleNameAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String masked,
      String simpleName, java.util.Set<String> canonicalFqns) {
    // The occurrence short-circuit (k230): FIRST conjunct, before any
    // import machinery — no simple occurrence of THIS name, no admit.
    boolean simplePresent =
        SourceMetadataScanner.annotationOccurrences(masked, simpleName).stream()
            .anyMatch(occurrence -> SourceMetadataScanner.annotationType(
                    occurrence.source()).equals(simpleName));
    if (!simplePresent) {
      return false;
    }
    // The base probe's arms: on-demand membership, (f) explicit
    // import, (b) same-CU top-level, (a) enclosing-chain member
    // shadow — consulted directly, never transcribed.
    if (!AnnotationSurfaceWildcard.canonicalAmbiguity(
            scanner, simpleName, canonicalFqns, false, file, owner, masked)) {
      return false;
    }
    // (c) the inherited member namesake, BODY/IncludingSelf.
    if (InheritedMemberNames.inheritedMemberTypeNames(
            scanner, file, owner, true).contains(simpleName)) {
      return false;
    }
    // (d) the same-package namesake in another SCANNED CU (the walk
    // includes the requesting CU's own top-level type — already
    // declined by (b); compact units are missed vacuously, k225).
    if (!scanner.samePackageTypeCandidates(simpleName, file).isEmpty()) {
      return false;
    }
    // (e) the single-static TYPE-form import.
    if (staticImportShadowsSimpleName(scanner, file, simpleName)) {
      return false;
    }
    // #340 CR1 (thread 4980952571): the parser-limit fail-closed — a
    // potentially relevant import line that the bounded parsers
    // DROPPED is never proof the marker is unshadowed (an unparsable
    // import mentions the marker and ends in `;`). Decline, never
    // admit (the receipted over-approximation: any relevant dropped
    // line vetoes).
    return !unparsedImportMentions(file, simpleName);
  }

  /**
   * #340 CR3 (thread 4981861813): the per-marker Resource binding
   * decision computed FOR the Resource marker itself — never derived
   * from the admitting row (a mixed {@code @Inject @Resource} or
   * {@code @Autowired @Resource} site admits through the EARLIER
   * marker, but the wildcard-bound {@code @Resource} still binds
   * canonically and keeps its default resource name). Shares the
   * arbiter's exact arms (the drift rule) over the SAME masked view.
   */
  static boolean wildcardResourceAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    return wildcardMarkerAdmitted(scanner, file, owner,
        SourceMetadataScanner.maskAnnotationArguments(rawBlock), "Resource");
  }

  /**
   * The wildcard-admit mint's DEDICATED visibility-only marker evidence
   * (#302 D1 marker): code {@code injection_wildcard_ambiguous}, the
   * member identity, no diagnostics. NEVER the fail-closed
   * qualifierAbstention slot (BoundedFrameworkModel:446-457 caps any
   * evidence there to UNRESOLVED) — the marker follows the
   * BeanCandidate.profileWildcard dedicated-field precedent and rides
   * the InjectionPoint's own wildcardMint component under the
   * javacInjectionWildcard attribute family; a site with BOTH a
   * qualifier decline and the marker carries BOTH (coexistence by
   * construction).
   */
  static JavacAbstentionEvidence injectionWildcardEvidence(
      String owner, String member, int arity) {
    return new JavacAbstentionEvidence(
        "injection_wildcard_ambiguous",
        JavacAbstentionEvidence.memberIdentity(owner, member, arity),
        List.of());
  }

  /**
   * Conjunct (e): TRUE when a single-static TYPE-form import of a type
   * named {@code simpleName} shadows the on-demand binding. The
   * in-scan member-kind resolution (k210): a holder that resolves and
   * declares no type member of the name is a FIELD-form import — no
   * veto; an unresolved holder is textually indistinguishable from the
   * type form — veto (the receipted decline-direction residual). The
   * holder resolution is TOP-LEVEL, first-position-biased like
   * selectedTypeFile — a nested holder name does not resolve and
   * vetoes (the same receipted bias).
   */
  static boolean staticImportShadowsSimpleName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    java.util.regex.Matcher matcher = SINGLE_STATIC_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    boolean unresolvedShadows = false;
    while (matcher.find()) {
      String imported = SourceMetadataScannerState.normalizeAnnotationText(
          matcher.group(1));
      if (!imported.endsWith("." + simpleName)) {
        // The member-static form imports a member NAME — vacuous.
        continue;
      }
      String holder =
          imported.substring(0, imported.length() - simpleName.length() - 1);
      if (holderMemberTypeCanBind(scanner, file, holder, simpleName)) {
        return true;
      }
      if (!typeResolvesInScan(scanner, holder)) {
        unresolvedShadows = true;
      }
      // A resolved holder with no type member of the name is the
      // FIELD form — no veto from this line.
    }
    return unresolvedShadows;
  }

  /**
   * #340 CR1 (thread 4980952571): the parser-limit fail-closed — true
   * when a {@code ;}-terminated import line (static or ordinary) whose
   * normalized body ends in {@code .<simpleName>} was DROPPED by the
   * bounded parsers (over the literal-masked source both parse over).
   * #340 CR3 (thread 4981861849): the forward token scan recognizes
   * every WELL-FORMED line regardless of dot count or whitespace
   * placement, so a drop now means the body is MALFORMED (empty
   * segment, dangling dot) — never proof the marker is unshadowed.
   * The captured-set comparison re-runs the SAME parsers (the drift
   * rule); the loose body scan is newline-tolerant like the parsers
   * themselves. Decline-direction residual: the guard vetoes on ANY
   * relevant dropped line, however contrived.
   */
  static boolean unparsedImportMentions(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    String source = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    java.util.Set<String> explicit = new java.util.HashSet<>(
        SourceMetadataScannerTextLayer06.extractImportedNames(source));
    java.util.Set<String> statics = new java.util.HashSet<>();
    java.util.regex.Matcher staticMatcher =
        SINGLE_STATIC_IMPORT.matcher(source);
    while (staticMatcher.find()) {
      statics.add(SourceMetadataScannerState.normalizeAnnotationText(
          staticMatcher.group(1)));
    }
    java.util.regex.Matcher lines = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+(?:static\\s+)?([^;]*);")
        .matcher(source);
    while (lines.find()) {
      String body = SourceMetadataScannerState.normalizeAnnotationText(
          lines.group(1));
      if (!body.endsWith("." + simpleName)
          || explicit.contains(body)
          || statics.contains(body)) {
        continue;
      }
      return true;
    }
    return false;
  }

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
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (!candidate.typeName().equals(holder)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (!simpleName.equals(type.name())
            || !(holder + "$" + simpleName)
                .equals(scanner.typeContaining(candidate, type.start()))) {
          continue;
        }
        if (!staticImportableMemberType(
                requestingFile, candidate, type)) {
          continue;
        }
        return true;
      }
      // #340 CR1 (thread 4980952594): the inherited arm — a resolved
      // holder inheriting the member type from its (single-level)
      // superclass chain binds the import the same way.
      return InheritedMemberNames.inheritedMemberTypeNames(
              scanner, candidate, holder, true).contains(simpleName);
    }
    return false;
  }

  /**
   * #340 CR1 (thread 4980952609): whether one matched member TYPE is
   * accessible and static from the requesting compilation unit. The
   * modifier text sits BEFORE the declaration keyword
   * ({@code TypeInfo.start()} anchors there), so the header is the
   * backward slice to the preceding statement boundary.
   * <ul>
   * <li>#340 CR3 (thread 4981861818): a member type IMMEDIATELY owned
   *     by an interface is implicitly PUBLIC (JLS §9) — the access
   *     decision applies it before the modifier arithmetic.
   * <li>#340 CR3 (thread 4981861823): a PROTECTED member type is
   *     accessible within the declaring package (JLS 6.6.1) — the
   *     same-package branch excludes only PRIVATE; cross-package
   *     package-private and protected stay inaccessible.
   * <li>#340 CR3 (thread 4981861837): a nested interface — annotation
   *     interfaces included, which render kind "interface" in the
   *     TYPE_DECLARATION kind group — is implicitly STATIC (JLS §9)
   *     with no static token; the matched type's own kind decides
   *     first, then the IMMEDIATE owner's (an enclosing interface
   *     makes its member types implicitly static too — the former
   *     any-containing probe over-accepted staticness for deeper
   *     nesting, an over-veto in the safe direction, now exact).
   * <li>Class-owned private members stay inaccessible in every
   *     package (the k350 negative control).
   * </ul>
   */
  private static boolean staticImportableMemberType(
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      SourceMetadataScannerState.TypeInfo type) {
    String source = holderFile.structuralSource();
    // #340 CR4 (thread 4983002782): the boundary scan runs over the
    // ANNOTATION-ARGUMENT-MASKED view — the mask is 1:1
    // length-preserving (comments, string-literal interiors, and
    // annotation argument interiors blanked; annotation NAME tokens
    // survive), so an annotation argument's braces ({@code
    // @SuppressWarnings({"unused"}) @interface ...}) never terminate
    // the modifier prefix, and the header keeps its access modifiers
    // for BOTH directions (losing {@code public} false-declines a
    // cross-package import; losing {@code private} false-vetoes a
    // same-package one). The same composition the
    // TextLayer11.typeAnnotationBlock sibling scan already uses; the
    // header text itself stays the ORIGINAL source at the same
    // offsets.
    String masked = SourceMetadataScanner.maskAnnotationArguments(source);
    int floor = Math.max(0, type.start() - 500);
    int boundary = 0;
    for (int index = type.start() - 1; index >= floor; index--) {
      char character = masked.charAt(index);
      if (character == ';' || character == '{' || character == '}') {
        boundary = index + 1;
        break;
      }
    }
    String header = source.substring(boundary, type.start());
    boolean samePackage = holderFile.packageName()
        .equals(requestingFile.packageName());
    boolean accessible = enclosingTypeIsInterface(holderFile, type)
        || SourceMetadataScanner.hasModifier(header, "public")
        || (samePackage
            && !SourceMetadataScanner.hasModifier(header, "private"));
    if (!accessible) {
      return false;
    }
    if (SourceMetadataScanner.hasModifier(header, "static")) {
      return true;
    }
    // A nested interface (annotation interfaces included — they render
    // kind "interface") is implicitly static (JLS §9); an immediately
    // interface-owned member type is too.
    return "interface".equals(type.kind())
        || enclosingTypeIsInterface(holderFile, type);
  }

  /**
   * Whether the member type's IMMEDIATE enclosing type is an
   * interface kind (#340 CR3, thread 4981861818 — "immediate
   * interface ownership"; annotation interfaces render kind
   * "interface" in the TYPE_DECLARATION kind group, so one kind check
   * covers both).
   */
  private static boolean enclosingTypeIsInterface(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    SourceMetadataScannerState.TypeInfo enclosing =
        SourceMetadataScanner.enclosingType(file, type);
    return enclosing != null && "interface".equals(enclosing.kind());
  }

  /** True when a scanned file's top-level type IS the holder. */
  private static boolean typeResolvesInScan(
      SourceMetadataScanner scanner, String holder) {
    return scanner.files().stream()
        .anyMatch(candidate -> candidate.typeName().equals(holder));
  }

  private MintArbitration() {}
}
