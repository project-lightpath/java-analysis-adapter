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
 *
 * <p>S2A SLICE NOTE (#353): this file lands whole with the S2a slice
 * (mint-site arbiter core + marker wiring). Two of its consumers are
 * NOT yet in this tree: the member gate's producer-evidence arm
 * ({@code memberGatewayAllows} D2/D3 — rides S3a, #356) and the
 * cross-file wildcard-shadow consults (QualifiedCanonicalResolution
 * and the eligibility gate's jakarta consult — ride S2b, #354). The
 * interim deadness of the D3 supplier is receipted in its javadoc
 * below (the {@code explicitCdiProducerImport} precedent).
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
   *
   * <p>S2A INTERIM-DEADNESS RECEIPT (#353): its caller — the member
   * gate's producer-evidence arm — rides the S3a slice (#356); in THIS
   * tree the method is dead code by construction, carried for
   * compile-dependency closure with the arm's landing (the
   * {@code explicitCdiProducerImport} interim-deadness precedent, TL05).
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
   *
   * <p>COMMENT FORM (#357 round-4, thread 4993529245; PLAN-302 (e)):
   * the probe runs over the COMMENT-STRIPPED view
   * ({@code literalMaskedSource} = maskStringLiterals(stripComments(raw))
   * by construction), so a comment between tokens — the static-import
   * body with an interleaved line comment — is
   * captured with the comment blanked to spaces and vetoes like the
   * compact form (k367 pins the decline).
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
   * byte-identical for both existing callers. IN THIS TREE the
   * injection arbiter (row form) and the Resource binding decision
   * below are the live consumers; the veto's and the gate's consults
   * ride the S2b/S3b slices (#354/#355).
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
   * candidates, the single-static TYPE-form shadow, the parser-limit
   * fail-closed, and the unicode-escape fail-closed. Consumers: the
   * injection arbiter (row form), the per-marker Resource binding
   * decision ({@link #wildcardResourceAdmitted} — both in this tree
   * via the S2a slice), and — riding S2b/S3b (#354/#355) — the
   * {@code @VetoedProducer} producer veto and the eligibility gate's
   * jakarta {@code @Inject} consult.
   *
   * <p>CONJUNCT (c) SUBSUMPTION NOTE (S2a, #353): main's
   * {@code canonicalAmbiguity} gained the #283-freeze INHERITED arm
   * (the superclass-inherited member namesake, BODY/IncludingSelf for
   * method-block sites) that the reference tree's probe lacked — the
   * explicit conjunct (c) below re-consults the same
   * {@link InheritedMemberNames#inheritedMemberTypeNames} machinery
   * the probe already applied, so it can never flip an admit that the
   * probe passed. It stays as decline-idempotent defense-in-depth (a
   * probe-arm scope drift cannot silently re-open the shadow) and is
   * receipted here rather than deleted.
   *
   * <p>UNICODE-ESCAPE FAIL-CLOSED (#357 rounds 5-7, threads 4993905309 /
   * 4993956518 / 4993985597; PLAN-302 (e)): Java translates
   * backslash-u-hex escapes BEFORE tokenization (JLS 3.3) — an escaped
   * KEYWORD (the import keyword spelled with an escaped lowercase i)
   * or an escaped BODY (the imported simple name spelled with an
   * escaped capital I) decodes to a legal shadow that every
   * raw-text matcher is blind to, and an ESCAPE-FORMED COMMENT
   * (escaped slash and star sequences) would reintroduce a comment after
   * any strip-first decode order (translation precedes comment
   * recognition — javac's own order). This arbiter does NOT decode; it
   * DECLINES the whole wildcard path for a requesting file whose RAW
   * source contains any eligible escape (fail-closed — the drop covers
   * all three shapes at once, k368/k369/k370 pin the declines).
   * Residuals, both decline-direction and receipted (PLAN-353 §7):
   * (a) the drop over-declines a file with an escape ANYWHERE (a string
   * literal, an even-backslash-escaped spelling) — a missed wildcard
   * admit, never a false DEFINITE; (b) CROSS-FILE blindness: an
   * escape-spelled DECLARATION in a consulted sibling file (a
   * same-package candidate, an inherited-member chain file, a
   * single-static holder) is invisible to the tree's declared-type
   * extraction — a PRE-EXISTING tree-wide blindness (no decoder in the
   * scan pipeline, every name-resolution consumer shares it); the
   * tree-wide decoder decision belongs to the owner (candidate
   * follow-up under #302).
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
    // (c) the inherited member namesake, BODY/IncludingSelf (see the
    // class javadoc's subsumption note — defense-in-depth).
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
    // (g) the COMPETING WILDCARD SUPPLIER (CodeRabbit round 1, thread
    // 5001512333 — MAJOR): a NON-canonical on-demand import (type or
    // static form) whose package/holder SUPPLIES an accessible type of
    // the simple name makes the binding ambiguous (JLS 6.5.5.1: two
    // on-demand suppliers of one simple name at a use site is a
    // compile error) — the file does not compile, bindings
    // unprovable, decline (PLAN-302 :513-521). Inert wildcards (no
    // in-scan same-named supplier) do not veto; the canonical
    // packages are EXCLUDED from the candidate set (k222/k230/k202/
    // k202b/k203b regression guards). Open-world residual: a wildcard
    // whose package/holder is not in the scan cannot be proven to
    // supply — the marker stays (tracker #302, the scan-coverage
    // class). Canonical-vs-canonical double supply
    // (jakarta.inject.* + javax.inject.*) is the same ambiguity class
    // and is NOT caught here — receipted under the PLAN-302 :513-521
    // policy, out of the round-1 ask.
    if (competingWildcardSupplierPresent(scanner, file, simpleName, canonicalFqns)) {
      return false;
    }
    // #340 CR1 (thread 4980952571): the parser-limit fail-closed — a
    // potentially relevant import line that the bounded parsers
    // DROPPED is never proof the marker is unshadowed (an unparsable
    // import mentions the marker and ends in `;`). Decline, never
    // admit (the receipted over-approximation: any relevant dropped
    // line vetoes).
    if (unparsedImportMentions(file, simpleName)) {
      return false;
    }
    // The unicode-escape fail-closed (the class javadoc's drop): a
    // requesting file whose raw source carries an eligible escape has
    // unmatchable-raw import lines — decline the whole wildcard path.
    return !unicodeEscapePresent(file);
  }

  /**
   * #340 CR3 (thread 4981861813): the per-marker Resource binding
   * decision computed FOR the Resource marker itself — never derived
   * from the admitting row (a mixed {@code @Inject @Resource} or
   * {@code @Autowired @Resource} site admits through the EARLIER
   * marker, but the wildcard-bound {@code @Resource} still binds
   * canonically and keeps its default resource name). Shares the
   * arbiter's exact arms (the drift rule) over the SAME masked view —
   * INCLUDING the unicode-escape fail-closed (the shared
   * {@link #wildcardSimpleNameAdmitted} core applies it), so an
   * escaped file never fabricates a {@code ResourceDefault:}
   * enrichment either.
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
   * veto; an unresolved holder is textually indistinguishable from
   * the type form — veto (the receipted decline-direction residual). The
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
   *
   * <p>MISSING-SEMICOLON MECHANICS (CodeRabbit round 1, thread
   * 5001512352 — the landing's receipt is superseded by the fix): the
   * loose body class {@code [^;]*} crosses newlines (UNLIKE the
   * producer path's line-bounded presence arm), so a missing-semicolon
   * import's body swallows the following code — the dedicated
   * LINE-BOUNDED pass below ({@link
   * #unterminatedRelevantImportPresent}) declines the unterminated
   * RELEVANT shape instead; the spurious far-away {@code .Name;}
   * veto side stays decline-direction and receipted with the
   * MalformedImportScanning javadoc.
   *
   * <p>LEFT BOUNDARY (S2a deviation, #353 — the thread-4995031241
   * class): the reference's {@code \bimport} matched INSIDE a legal
   * {@code $import} identifier ({@code $} is a non-word char for
   * {@code \b}), firing a spurious veto on a compiling file. The
   * matcher transplants with the identifier-part LOOKBEHIND the
   * producer path's presence arm already fixed
   * (MalformedImportScanning:80): {@code $import = a.b.Inject;} fires
   * NOTHING here either; a dot-preceded {@code foo.import a.b.Inject;}
   * still matches (a dot is not an identifier part — no legal Java
   * line contains it, decline-direction fail-closed).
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
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s+(?:static\\s+)?([^;]*);")
        .matcher(source);
    while (lines.find()) {
      String body = SourceMetadataScannerState.normalizeAnnotationText(
          lines.group(1));
      // CodeRabbit round 3 (thread 5003797677): a TRAILING DOT stays
      // in an unparsable body (import x.Inject newline .5;) and the
      // suffix check misses it — strip trailing dots for the
      // relevance check ONLY; the captured-set exclusions stay on the
      // RAW body (a stripped body must never masquerade as a line the
      // bounded parsers actually captured).
      if (!body.replaceAll("\\.+$", "").endsWith("." + simpleName)
          || explicit.contains(body)
          || statics.contains(body)) {
        continue;
      }
      return true;
    }
    return unterminatedRelevantImportPresent(source, simpleName);
  }

  /**
   * CodeRabbit round 1 (thread 5001512352): the UNTERMINATED-relevant
   * pass — a {@code ;}-less import line is invisible to every bounded
   * parser, and the loose matcher above swallows it into the NEXT
   * import's body (its cross-newline {@code [^;]*} ends at the next
   * line's semicolon), so a relevant dropped line could hide. This
   * LINE-BOUNDED pass finds every import-start whose line-captured
   * body ends without its own terminator: the LEGAL cross-line
   * terminator ({@code import a.B} newline {@code ;} — whitespace
   * between tokens) is honored by skipping ASCII whitespace
   * (newlines included — ASCII only, the thread-4995031244 class)
   * after the body and accepting a following {@code ;}; anything
   * else (EOF included) is UNTERMINATED, and a body whose last name
   * segment is the simple name vetoes — a dropped relevant line is
   * never proof the marker is unshadowed (#353's fail-closed
   * requirement; the file does not compile, bindings unprovable,
   * PLAN-302 :513-521). Irrelevant unterminated bodies do not veto
   * (same relevance predicate as the terminated pass — suffix
   * overlaps like {@code XInject} stay out). DANGLING-DOT
   * continuations ({@code import x.} newline {@code Inject}, no
   * terminator) are JOINED before the relevance check — the body
   * spans lines with no semicolon and both bounded passes are blind
   * to it (the fresh-eyes fold; the join stops at a fresh identifier
   * start after a COMPLETE segment — a new statement, e.g. the
   * {@code import} keyword).
   */
  private static boolean unterminatedRelevantImportPresent(
      String source, String simpleName) {
    java.util.regex.Matcher lines = java.util.regex.Pattern
        // CodeRabbit round 5 (thread 5005062208): CR is a Java line
        // terminator (JLS 3.4) and the masked source keeps it — a
        // CR-only file's body must stop at CR exactly like LF, or
        // the next line's semicolon masquerades as the terminator.
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s+(?:static\\s+)?([^\\r\\n;]*[^\\s;\\n])")
        .matcher(source);
    while (lines.find()) {
      String body = unterminatedBodyOf(source, lines);
      if (body == null) {
        continue;
      }
      // Round 3 (thread 5003797677): the same trailing-dot tolerance
      // for the joined body (the dangling-dot join stops before a
      // non-identifier char, leaving the dot in the body).
      if (SourceMetadataScannerState.normalizeAnnotationText(body)
          .replaceAll("\\.+$", "")
          .endsWith("." + simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The joined UNTERMINATED body of one import-start match — the
   * line-captured body with the COMPLETE continued qualified name
   * (dangling-dot and post-segment-dot continuations alike:
   * {@code import x.} newline {@code Inject.REGION;} is a legal
   * TERMINATED static import — the join must reach its semicolon, or
   * a mid-name body would falsely veto) — or NULL when the import
   * turns out to be terminated (any semicolon the continuation
   * reaches; the legal cross-line form {@code import a.B} newline
   * {@code ;} included). A fresh IDENTIFIER start after a COMPLETE
   * segment (no dot) is a NEW statement (the {@code import} keyword
   * or code) and stops the join.
   */
  private static String unterminatedBodyOf(
      String source, java.util.regex.Matcher lines) {
    StringBuilder body = new StringBuilder(lines.group(1));
    int after = lines.end();
    while (true) {
      after = skipAsciiWhitespace(source, after);
      if (after < source.length() && source.charAt(after) == ';') {
        return null;
      }

      if (after < source.length() && source.charAt(after) == '.') {
        // A DOT always continues the qualified name (a dot never
        // starts a statement) - including the post-segment form
        // (import x.Inject newline .REGION;).
        body.append('.');
        after++;
        continue;
      }
      if (after < source.length()
          && body.charAt(body.length() - 1) == '.'
          && Character.isJavaIdentifierStart(source.charAt(after))) {
        while (after < source.length()
            && Character.isJavaIdentifierPart(source.charAt(after))) {
          body.append(source.charAt(after));
          after++;
        }
        continue;
      }
      return body.toString();
    }
  }

  /**
   * Skips ASCII whitespace only (space, tab, newline, CR, form feed) —
   * the thread-4995031244 class: the broader
   * {@code Character.isWhitespace} would silently accept U+2028/U+0085
   * and the terminator probe would mis-classify an illegal file.
   */
  private static int skipAsciiWhitespace(String source, int index) {
    while (index < source.length()
        && (source.charAt(index) == ' '
            || source.charAt(index) == '\t'
            || source.charAt(index) == '\n'
            || source.charAt(index) == '\r'
            || source.charAt(index) == '\f')) {
      index++;
    }
    return index;
  }

  /**
   * The unicode-escape fail-closed detector (#357 rounds 5-7; PLAN-302
   * (e)): TRUE when the RAW source contains an eligible JLS 3.3
   * unicode escape — a backslash run of ODD length whose last
   * {@code \} is followed by one-or-more {@code u} and ZERO-OR-MORE
   * hex digits (an empty digit run COUNTS: a {@code \}+{@code u} with
   * no digits is a non-compiling file whose bindings are unprovable).
   * A single left-to-right pass — no regex, no backtracking; each
   * character is visited once (a 100k-backslash run scans in ~2ms,
   * probed). Probed boundaries
   * (PLAN-353 §5): position 0, lone-{@code \} EOF, odd/even backslash
   * runs, multi-{@code u}, truncated and empty digit runs.
   */
  static boolean unicodeEscapePresent(
      SourceMetadataScannerState.SourceFile file) {
    String source = file.source();
    // CodeRabbit round 1 (thread 5001512362): the forward scan TRACKS
    // the current backslash-run parity — no backward re-walk (the
    // former runStart loop was quadratic on long backslash runs). A
    // run of even length is all escaped-backslash pairs; a run of odd
    // length leaves one plain escape whose char sits at the run's end.
    int index = 0;
    while (index < source.length()) {
      int run = 0;
      while (index < source.length() && source.charAt(index) == '\\') {
        run++;
        index++;
      }
      if (run == 0) {
        index++;
        continue;
      }
      if (run % 2 == 1) {
        int us = index;
        while (us < source.length() && source.charAt(us) == 'u') {
          us++;
        }
        if (us > index) {
          // One-or-more u consumed; ANY trailing hex run (including
          // empty) keeps the escape eligible.
          return true;
        }
        // An odd run NOT followed by u is a plain escape (\n, \\,
        // ...) — step past the escaped char (the char after a plain
        // escape can never complete an eligible escape itself).
        if (index < source.length()) {
          index++;
        }
      }
      // An even run is all pairs; the char at index is fresh.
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
      boolean ownMemberTypeSeen = false;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (!simpleName.equals(type.name())
            || !(holder + "$" + simpleName)
                .equals(scanner.typeContaining(candidate, type.start()))) {
          continue;
        }
        ownMemberTypeSeen = true;
        if (staticImportableMemberType(
            requestingFile, candidate, type)) {
          return true;
        }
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
      if (ownMemberTypeSeen) {
        return false;
      }
      if (InheritedMemberNames.inheritedMemberTypeNames(
              scanner, candidate, holder, true).contains(simpleName)
          && inheritedMemberTypeBindsFromHolder(
              scanner, requestingFile, candidate, holder, simpleName)) {
        return true;
      }
      return directSuperinterfaceMemberTypeBinds(
          scanner, requestingFile, candidate, holder, simpleName);
    }
    return false;
  }

  /**
   * CodeRabbit round 5 (thread 5005062225): whether a DIRECT
   * SUPERINTERFACE of the holder declares an ACCESSIBLE STATIC member
   * type of the simple name that a single-static import binds (JLS
   * 8.1.5 — member types are inherited from implemented interfaces;
   * interface members are implicitly public static, JLS §9). DIRECT
   * clauses only, one level — the AGENTS-documented house residual
   * (multi-level chains, the clause tail after the first name)
   * stands; an UNRESOLVABLE interface contributes nothing (the
   * open-world residual, same class as the extends arm's).
   */
  private static boolean directSuperinterfaceMemberTypeBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String simpleName) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(holderFile, holder));
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    if (implementsIndex < 0) {
      return false;
    }
    int from = implementsIndex + "implements".length();
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = permitsIndex >= 0 ? permitsIndex : header.length();
    for (String spelling : SourceMetadataScanner.typeNames(
        header.substring(from, end))) {
      java.util.Optional<String> interfaceTypeName =
          scanner.resolveReferenceType(spelling, holderFile);
      if (interfaceTypeName.isEmpty()) {
        continue;
      }
      String typeName = interfaceTypeName.orElseThrow();
      boolean binds = InheritedSuperclassResolution
          .selectedTypeFile(scanner, typeName)
          .filter(interfaceFile -> inheritedMemberDeclarationBinds(
              scanner, requestingFile, interfaceFile, typeName, simpleName))
          .isPresent();
      if (binds) {
        return true;
      }
    }
    return false;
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
  private static boolean inheritedMemberDeclarationBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile superFile,
      String superTypeName, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superFile)) {
      if (simpleName.equals(member.name())
          && (superTypeName + "$" + simpleName).equals(
              scanner.typeContaining(superFile, member.start()))
          && staticImportableMemberType(requestingFile, superFile, member)) {
        return true;
      }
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
   *
   * <p>#340 CR4 (thread 4983002782): the boundary scan runs over the
   * ANNOTATION-ARGUMENT-MASKED view — the mask is 1:1
   * length-preserving (comments, string-literal interiors, and
   * annotation argument interiors blanked; annotation NAME tokens
   * survive), so an annotation argument's braces ({@code
   * @SuppressWarnings({"unused"}) @interface ...}) never terminate
   * the modifier prefix, and the header keeps its access modifiers
   * for BOTH directions (losing {@code public} false-declines a
   * cross-package import; losing {@code private} false-vetoes a
   * same-package one). The same composition the
   * TextLayer11.typeAnnotationBlock sibling scan already uses; the
   * header text itself stays the ORIGINAL source at the same
   * offsets.
   *
   * <p>BOUNDARY SHAPE (S2a, #353 — CodeRabbit round-5 thread
   * 4983804708, verbatim: "Do not use file start when the boundary
   * search exceeds 500 characters."): the scan walks back to the
   * ACTUAL {@code {};} boundary in the masked view with NO floor and
   * NO file-start fallback — the reference's 500-char floor fell to
   * {@code boundary = 0} on long argument spans, and the resulting
   * header (everything from file start) carried ENCLOSING modifiers:
   * a private member type behind a 600-char {@code @SuppressWarnings}
   * argument false-vetoed a compiling import (k366 pins the fixed
   * admit). Identical to the {@code typeAnnotationBlock} shape.
   */
  private static boolean staticImportableMemberType(
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      SourceMetadataScannerState.TypeInfo type) {
    String source = holderFile.structuralSource();
    String masked = SourceMetadataScanner.maskAnnotationArguments(source);
    int boundary = type.start() - 1;
    while (boundary >= 0 && "{};".indexOf(masked.charAt(boundary)) < 0) {
      boundary--;
    }
    String header = source.substring(boundary + 1, type.start());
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
    // kind "interface"), a nested ENUM, and a nested RECORD are
    // implicitly static (JLS §9 / 8.9 — CodeRabbit round 1, thread
    // 500151624704); an immediately interface-owned member type is
    // too. Ordinary non-static member classes stay excluded.
    return "interface".equals(type.kind())
        || "enum".equals(type.kind())
        || "record".equals(type.kind())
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

  /**
   * The static-on-demand import probe (CodeRabbit round 1, thread
   * 5001512333 — conjunct (g)): the HOLDERS named by
   * {@code import static p.Holder.*;} lines. Same identifier classes
   * and inter-segment alternation as SINGLE_STATIC_IMPORT; the tail
   * is the on-demand star (an on-demand static import never SHADOWS
   * — JLS 6.4.1 — but its holder's MEMBER TYPES supply the simple
   * name, which conjunct (g) treats as a competing wildcard
   * supplier).
   */
  private static final java.util.regex.Pattern STATIC_ON_DEMAND_IMPORT =
      java.util.regex.Pattern.compile(
          "(?m)\\bimport\\s+static\\s+"
              + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+"
              + "(?:\\s*+\\.\\s*+"
              + "[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)"
              + "\\s*+\\.\\s*+\\*\\s*+;");

  /**
   * Conjunct (g) — the competing wildcard supplier (CodeRabbit round
   * 1, thread 5001512333 — MAJOR): TRUE when a NON-canonical
   * on-demand import can SUPPLY an accessible type of the simple name
   * from the scan. Two flavors:
   * <ul>
   * <li>type-on-demand {@code import p.*;} — a scanned CU in package
   *     {@code p} declares a TOP-LEVEL type of the simple name that
   *     is PUBLIC (a package-private namesake cannot be supplied
   *     cross-package, JLS 6.5.5.1/6.6.1 — vetoing it would false-
   *     decline a compiling file; same-package namesakes already
   *     decline via conjunct (d));
   * <li>static-on-demand {@code import static p.Holder.*;} — the
   *     holder declares an ACCESSIBLE STATIC MEMBER type of the
   *     simple name (the {@link #holderMemberTypeCanBind} machinery;
   *     MEMBER-ONLY — a holder whose own simple name equals the
   *     marker with no member type of that name supplies nothing,
   *     the k202b guard).
   * </ul>
   * The canonical FQNs' packages are EXCLUDED before any supplier
   * check (k222/k230/k202/k202b/k203b regression guards). Open-world
   * residual: a wildcard whose package/holder is not in the scan
   * cannot be proven to supply — the marker stays (tracker #302).
   */
  private static boolean competingWildcardSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName, java.util.Set<String> canonicalFqns) {
    java.util.Set<String> canonicalPackages = new java.util.HashSet<>();
    for (String fqn : canonicalFqns) {
      canonicalPackages.add(fqn.substring(0, fqn.lastIndexOf('.')));
    }
    // Fresh-eyes hardening: the scanned package names as a Set — an
    // import whose package has NO scanned file cannot supply anything
    // (skip before the files() pass; the O(W x F) shape dies for the
    // no-supplier case, the common one).
    java.util.Set<String> scannedPackages = new java.util.HashSet<>();
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      scannedPackages.add(candidate.packageName());
    }
    for (String imported : SourceMetadataScanner.onDemandImportPackages(file)) {
      if (canonicalPackages.contains(imported)
          || !scannedPackages.contains(imported)) {
        continue;
      }
      for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
        if (candidate.packageName().equals(imported)
            && simpleName.equals(candidate.simpleTypeName())
            && publicTopLevelNamesakePresent(scanner, candidate, simpleName)) {
          return true;
        }
      }
    }
    java.util.regex.Matcher matcher = STATIC_ON_DEMAND_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    while (matcher.find()) {
      String holder = SourceMetadataScannerState.normalizeAnnotationText(
          matcher.group(1));
      if (holderMemberTypeCanBind(scanner, file, holder, simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the candidate file's TOP-LEVEL type named simpleName is
   * PUBLIC — the accessibility filter of conjunct (g)'s type-on-demand
   * arm (a package-private namesake cannot be supplied cross-package,
   * JLS 6.5.5.1/6.6.1 — vetoing it would false-decline a compiling
   * file). The modifier header is the backward slice to the ACTUAL
   * {@code {};} boundary in the annotation-argument-masked view (the
   * k366-fixed shape: no floor, no file-start fallback).
   */
  private static boolean publicTopLevelNamesakePresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidate,
      String simpleName) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(
        candidate.structuralSource());
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(candidate)) {
      if (simpleName.equals(type.name())
          && candidate.typeName().equals(
              scanner.typeContaining(candidate, type.start()))) {
        int boundary = type.start() - 1;
        while (boundary >= 0 && "{};".indexOf(masked.charAt(boundary)) < 0) {
          boundary--;
        }
        return SourceMetadataScanner.hasModifier(
            masked.substring(boundary + 1, type.start()), "public");
      }
    }
    return false;
  }

  private MintArbitration() {}
}
