package com.projectlightpath.analysis.java;


import java.util.List;
import java.util.Map;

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
 * <p>Interim-dead consult sites: the member gate's producer-evidence
 * arm ({@code memberGatewayAllows} D2/D3) and the eligibility gate's
 * jakarta consult — neither consumer is in this tree yet. The
 * {@code @VetoedProducer} veto consult (ArcVetoScanning) is live;
 * its consumer is not yet wired. The D3 supplier's interim deadness
 * is noted in its javadoc below.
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
   * The per-scanner wildcard-admit memo (OpenCodeReview round 1,
   * findings 1+2: the arbiter is comparatively expensive and the
   * field/method sites consult it more than once over the same
   * annotation block — the admit consult and the per-marker Resource
   * binding decision share the masked view; the memo makes the second
   * consult a map hit). The scanner-keyed WeakHashMap dies with the
   * scanner instance (the InheritedMemberNames memo precedent; JUnit
   * parallel scheduling) — no cross-test state. The verdict depends
   * ONLY on (scanner, file, owner, member, member KIND, masked
   * block, marker): the canonical FQN set derives deterministically
   * from the marker, and the member plus its kind are the ghost
   * guard's anchor (two sibling members can carry IDENTICAL masked
   * blocks, and a same-named field and method are DIFFERENT sites
   * — the kind-partitioned anchor). The mirror compiled-state
   * consult is a deterministic function of
   * the scanner's context (same key ⇒ same scanner ⇒ same mirror
   * state — the consult adds no memo-key state; memo-safe).
   */
  private static final Map<SourceMetadataScanner,
      Map<MemoKey, Boolean>> WILDCARD_ADMIT_MEMO =
          java.util.Collections.synchronizedMap(
              new java.util.WeakHashMap<>());

  /** The wildcard-admit memo key: file identity, owner, member, kind, masked block, marker. */
  private record MemoKey(
      java.nio.file.Path file, String owner, String memberName,
      String memberKind, String masked, String marker) {}

  /**
   * The loose TERMINATED import-line matcher (OCR round 2, finding 2:
   * hoisted to a precompiled constant like its SINGLE_STATIC_IMPORT
   * sibling — the per-call recompile repeated for every declined
   * candidate consult).
   */
  private static final java.util.regex.Pattern LOOSE_TERMINATED_IMPORT =
      java.util.regex.Pattern.compile(
          "(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s++(?:static\\s++)?([^;]*);");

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
          "(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s+static\\s+"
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
  static boolean arbitratedSimpleInjectAdmit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String memberName, String memberKind,
      String rawBlock) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    for (String marker : INJECTION_MARKERS) {
      if (wildcardMarkerAdmitted(
              scanner, file, owner, memberName, memberKind, masked,
              marker)) {
        return true;
      }
    }
    return false;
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
   * byte-identical for both existing callers. Live consults in this
   * tree: the injection arbiter (row form), the Resource binding
   * decision below, and the {@code @VetoedProducer} producer veto
   * (ArcVetoScanning — its consumer not yet wired); the
   * eligibility consult is likewise interim-dead.
   */
  private static boolean wildcardMarkerAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String memberName, String memberKind,
      String masked, String marker) {
    Map<MemoKey, Boolean> byScanner = WILDCARD_ADMIT_MEMO.computeIfAbsent(
        scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    // The memo key: the verdict's ONLY inputs (the canonical set
    // derives from the marker; the scanner is fixed per map; the
    // member AND ITS KIND are verdict inputs — the ghost guard's
    // kind-partitioned anchor differs per site, and two sibling
    // members can carry IDENTICAL masked blocks). No re-entry —
    // wildcardSimpleNameAdmitted never consults the memo.
    return byScanner.computeIfAbsent(
        new MemoKey(
            file.path().toAbsolutePath().normalize(), owner, memberName,
            memberKind, masked, marker),
        ignored -> wildcardSimpleNameAdmitted(
            scanner, file, owner, memberName, memberKind, masked, marker,
            AnnotationSurfaceRegistry.canonicalSet(
                AnnotationSurfaceRegistry.row(
                    AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker))));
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
   * via the S2a slice), the {@code @VetoedProducer} producer veto
   * (ArcVetoScanning; its consumer not yet wired), and the
   * eligibility gate's jakarta {@code @Inject} consult (likewise
   * interim-dead).
   *
   * <p>CONJUNCT (c) SUBSUMPTION NOTE (S2a, #353): main's
   * {@code canonicalAmbiguity} gained the #283-freeze INHERITED arm
   * (the superclass-inherited member namesake, BODY/IncludingSelf for
   * method-block sites) that the reference tree's probe lacked — the
   * explicit conjunct (c) below re-consults the same
   * {@link InheritedMemberNames#inheritedMemberTypeNames} machinery
   * the probe already applied, so THAT arm can never flip an admit
   * the probe passed (decline-idempotent defense-in-depth, receipted
   * here rather than deleted). OCR round 3 (finding 1) ADDED the
   * owner-side direct-superinterface consult (JLS 8.1.5 — the probe
   * has NO interface arm), which CAN flip an admit the probe passed:
   * an in-scan resolved interface declaring the namesake member type
   * provably wins the binding. CodeRabbit reply 5018916905 (thread
   * 5010699464): the consult CHAIN-WALKS the owner's positionally
   * enclosing {@code $}-levels — a member type an ENCLOSING class
   * inherits from its superinterfaces is in scope in the nested
   * owner's body (JLS 6.3) and wins the same way. OCR round 8
   * (finding 2): the owner-side consult is NOT fail-closed on unknown interfaces (a
   * classpath-implements owner keeps its admits — the
   * Serializable-everywhere shape); only RESOLVED in-scan interfaces
   * contribute. The HOLDER-side arms keep the fail-closed veto.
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
   * Residuals, each scoped by consumer direction:
   * (a) the drop over-declines a file with an escape ANYWHERE (a string
   * literal, an even-backslash-escaped spelling) — for the
   * ADMISSION consumers a missed wildcard admit, never a false
   * DEFINITE; the VETO consumers invert the direction (a declined
   * admit drops a veto and MINTS bean evidence), which is why
   * ArcVetoScanning re-arms its vetoes through its own escape
   * fallback; (b) CROSS-FILE blindness: an
   * escape-spelled DECLARATION in a consulted sibling file (a
   * same-package candidate, an inherited-member chain file) is
   * invisible to the tree's declared-type extraction — the consult's
   * decoded views close the lifted lane for both; the SINGLE-STATIC
   * HOLDER arm is closed by the holder-file fail-close (an
   * escape-bearing holder maps the member-kind verdict to the
   * AMBIGUOUS decline, never the field-form guess), and the holder's
   * SINGLE-LEVEL SUPERCLASS and DIRECT-SUPERINTERFACE arms carry the
   * same fail-close at their own declaring files (FALSE at the
   * tri-state; the VETO at the boolean on-demand lane; UNKNOWN at the
   * kind gate; the interface arm's cross-file tail); the
   * tree-wide decoder decision belongs to the owner (candidate
   * follow-up under #302).
   *
   * <p>DECLINE CORRECTION, CLOSED BY THE CONSULT: the drop is
   * ALWAYS-RUN for the degradation lanes only — a file the javac
   * mirror cannot prove (mirror-unavailable, failed build, unseen
   * unit, any recorded compile error — the capture is complete by
   * the raised reporting bound and the forced flow stop — truncated
   * diagnostics, null facts, a null scanner) keeps the
   * whole-wildcard decline; a file the mirror PROVABLY
   * compiled clean resolves through the consult's DECODED views (a
   * decoded same-CU/enclosing member, inherited-member, or
   * same-package namesake still vetoes — the shadow is real; none —
   * the admit proceeds; and the lift is EARNED — a raw occurrence
   * with no javac-parsed backing, escape-formed comment text, never
   * admits). The consult never decodes the raw text itself (the
   * escape-formed-comment class stands); it consumes javac's own
   * two views — the parse facts (imports) and the compiled
   * elements (declarations, member annotations). The family's
   * other escape-sensitive consult sites ride the consult's SHARED
   * fold under their own entries: the producer admit's
   * wildcard-dependent arm ({@code cdiProducerAnnotation}) and the
   * on-demand admits (TextLayer09/14/21) on the blanket entry;
   * the qualified-canonical root-shadow consult
   * (QualifiedCanonicalResolution) and the repository layer's
   * wildcard {@code @Query} admission on the facts-gated entry
   * (an import-position escape is javac-grounded and admits
   * there) with the cross-file reach under the closure-rule
   * gates. An escape-bearing requesting file resolves or declines
   * by the decoded evidence at each, under its own entry. THE
   * COMPILED_CLEAN SKIP SET is ONLY the malformed-import
   * predicates (the terminated/unterminated passes behind
   * {@code unparsedImportMentions}): a clean mirror verdict proves
   * javac parsed the file, so the parser-limit fail-closes are
   * moot; the shadowing conjuncts and the decoded-view resolution
   * are NEVER skipped. The
   * mirror-member table's wholesale escape decline will join the
   * family (3a's slice — not yet in this tree).
   */
  static boolean wildcardSimpleNameAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String memberName, String memberKind, String masked,
      String simpleName, java.util.Set<String> canonicalFqns) {
    // The NULL-scanner degradation lane declines the admit WHOLESALE
    // (the m2e twin's contract): the namesake arms below PROVE
    // shadows through the scanner, and a null scanner can prove
    // NOTHING — fail-closed for the admit sites, never the fail-open
    // window an unprovable admit would be. The veto site guards its
    // own fall-through AHEAD of this contract (its fail-closed
    // direction is the ARMED veto, never this decline).
    if (scanner == null) {
      return false;
    }
    // The occurrence short-circuit (k230): FIRST conjunct, before any
    // import machinery — no simple occurrence of THIS name, no admit.
    boolean simplePresent =
        SourceMetadataScanner.annotationOccurrences(masked, simpleName).stream()
            .anyMatch(occurrence -> SourceMetadataScanner.annotationType(
                    occurrence.source()).equals(simpleName));
    if (!simplePresent) {
      return false;
    }
    // The mirror compiled-state consult: placed
    // AFTER the occurrence short-circuit and BEFORE every import
    // conjunct. COMPILED_ERRORS declines the admit WHOLESALE (the
    // import set of a non-compiling file is unprovable); COMPILED_CLEAN
    // skips ONLY the malformed-import guard family (the terminated/
    // unterminated passes behind unparsedImportMentions — javac parsed
    // the file, so those parser-limit fail-closes are moot; the
    // UNICODE-ESCAPE guard is NEVER skipped — the always-run conjunct
    // at the tail); NOT_COMPILED / an unusable mirror (buildFailed,
    // releaseClamped — the usable gate inside mirrorCompiledStateOf)
    // DEGRADES to the textual guards, exactly today's behavior.
    // Per-FILE, never scan-global (a clean sibling file keeps its
    // admit). The snapshot fence rides compiledStateOf: a verdict whose
    // scan capture is not the mirror's content degrades to NOT_COMPILED.
    JavacSourceSymbolIndex.CompiledState state =
        mirrorCompiledStateOf(scanner, file);
    if (state == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS) {
      return false;
    }
    boolean mirrorClean =
        state == JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN;
    // The base probe's arms: on-demand membership, (f) explicit
    // import, (b) same-CU top-level, (a) enclosing-chain member
    // shadow — consulted directly, never transcribed.
    if (!AnnotationSurfaceWildcard.canonicalAmbiguity(
            scanner, simpleName, canonicalFqns, false, file, owner, masked)) {
      return false;
    }
    // The NAMESAKE SHADOW arms (c)/(d)/(e)/(g) live in one helper
    // (the lint gate's CyclomaticComplexity threshold forced the
    // split — behavior-identical, same arm order).
    if (namesakeShadowPresent(scanner, file, owner, simpleName, canonicalFqns)) {
      return false;
    }
    // #340 CR1 (thread 4980952571): the parser-limit fail-closed — a
    // potentially relevant import line that the bounded parsers
    // DROPPED is never proof the marker is unshadowed (an unparsable
    // import mentions the marker and ends in `;`). Decline, never
    // admit (the receipted over-approximation: any relevant dropped
    // line vetoes). DEGRADATION LAYER: skipped
    // on a COMPILED_CLEAN mirror verdict — javac parsed the file, so
    // the parser-limit fail-close is moot; consulted only when that
    // verdict is unavailable (flag-off, mirror-unavailable,
    // NOT_COMPILED). The guard is PROVABLY silent on clean files
    // today (the b16 vacuity receipt: the matchers are total over
    // legal Java, and every firing shape is a compile error) — the
    // skip-set documents the contract against a future parser
    // narrowing.
    if (!mirrorClean && unparsedImportMentions(scanner, file, simpleName)) {
      return false;
    }
    // An escape-bearing requesting file declines the whole wildcard
    // path UNLESS the consult lifts the blindness: a file the
    // mirror provably compiled clean resolves through the decoded
    // views (a decoded same-CU/enclosing-chain member or same-package
    // namesake still vetoes — the declineStands fold); the
    // degradation lanes (mirror-unavailable, failed index, unseen
    // file, null facts, any recorded compile error — the capture is
    // complete by the raised reporting bound and the forced flow
    // stop) keep the interim decline.
    if (EscapeResolutionConsult.declineStands(
        scanner, file, owner, simpleName)) {
      return false;
    }
    // the lift is EARNED — a raw
    // occurrence with no javac-parsed backing (escape-formed comment
    // text) never admits. MEMBER-ANCHORED where the site carries the
    // member (a ghost in one member's block never borrows a sibling
    // member's parsed annotation, never a same-named other-KIND
    // member's — the kind anchor); owner-anchored only at
    // member-less sites (the header lane's type-annotation
    // granularity). Fires only on the facts-gated escape lane; a
    // live occurrence is parse-backed and the admit stands.
    if (MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
        && !EscapeMemberCorrespondence.parsedAnnotationBacksOccurrenceMemoized(
            scanner, file, owner, memberName, memberKind, canonicalFqns,
            simpleName,
            simpleOccurrenceCount(masked, simpleName))) {
      return false;
    }
    return true;
  }

  /**
   * The NAMESAKE SHADOW arms of the wildcard admit, one helper (the
   * lint gate's CyclomaticComplexity threshold forced the split out
   * of {@link #wildcardSimpleNameAdmitted} — behavior-identical,
   * same arm order, same memoized probes): (c) the inherited member
   * namesake (BODY/IncludingSelf; member types inherited from
   * IMPLEMENTED INTERFACES of the requesting owner also provably win
   * the binding over the on-demand import, JLS 8.1.5/6.4.1 — the
   * consult CHAIN-WALKS the owner's positionally-enclosing
   * $-levels, JLS 6.3); (d) the same-package namesake in another
   * SCANNED CU (compact units are missed vacuously, k225); (e) the
   * single-static TYPE-form import; (g) the COMPETING WILDCARD
   * SUPPLIER — a NON-canonical on-demand import whose package/holder
   * SUPPLIES an accessible type of the simple name makes the binding
   * ambiguous (JLS 6.5.5.1) — the file does not compile, bindings
   * unprovable, decline. The memo key is the
   * SORTED JOINED canonical set — collision-free for distinct sets.
   */
  private static boolean namesakeShadowPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String simpleName, java.util.Set<String> canonicalFqns) {
    if (InheritedMemberNames.inheritedMemberTypeNames(
            scanner, file, owner, true).contains(simpleName)
        || MintArbitrationInterfaces.ownerChainSuperinterfaceMemberTypeBinds(
            scanner, file, owner, simpleName)) {
      return true;
    }
    if (MintArbitrationImportGuards.fileScoped(scanner, file, simpleName,
        "samePackage",
        () -> !scanner.samePackageTypeCandidates(simpleName, file).isEmpty())) {
      return true;
    }
    if (MintArbitrationImportGuards.fileScoped(scanner, file, simpleName,
        "staticImport",
        () -> staticImportShadowsSimpleName(scanner, file, simpleName))) {
      return true;
    }
    String supplierKey = canonicalFqns.stream().sorted()
        .collect(java.util.stream.Collectors.joining("|"));
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, simpleName, "supplier:" + supplierKey,
        () -> MintArbitrationSuppliers.competingWildcardSupplierPresent(
            scanner, file, simpleName, canonicalFqns));
  }

  /**
   * TRUE when an explicit single-type import resolves the simple name
   * to a FOREIGN type — a binding provable from the file's own text
   * through the SAME loose terminated-import grammar the guard family
   * uses (spacing-tolerant, identifier-class-anchored; JLS 6.4.1: a
   * single-type import beats the on-demand import for the simple
   * name), so the occurrence is provably NOT the canonical annotation
   * and an armed null-fallback must not fire: a different type with
   * the same simple name must not veto the producer. The CANONICAL
   * single-type import does not count — it IS the canonical binding.
   *
   * <p>RESIDUALS (both armed-direction, the safe decline): single-
   * STATIC imports are excluded — a static FIELD import never shadows
   * a type name and type-vs-field is unprovable from the file's own
   * text; escape-formed import spellings are invisible to the textual
   * layer (the decoder Non-goal class) — such files arm the escape
   * family's own earlier arm regardless.
   */
  static boolean explicitForeignImportPresent(
      SourceMetadataScannerState.SourceFile file,
      String simpleName, java.util.Set<String> canonicalFqns) {
    String source = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    java.util.regex.Matcher lines = LOOSE_TERMINATED_IMPORT.matcher(source);
    while (lines.find()) {
      if (lines.group(0).matches("(?s)import\\s++static\\b.*")) {
        continue;
      }
      String body = SourceMetadataScannerState.normalizeAnnotationText(
          lines.group(1));
      if (body.endsWith("." + simpleName) && !canonicalFqns.contains(body)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The raw occurrences of the simple name in the block — the ghost
   * guard's coverage count (the count correspondence,
   * r5092670701: EVERY occurrence whose simple name matches counts,
   * bare AND qualified, any qualifier — a live foreign qualified
   * occurrence consumes its own parsed annotation, so a comment
   * ghost beside it has no counterpart left and the count reads
   * raw > parsed; the same helper derives both sides' simple names,
   * so the derivations cannot diverge).
   */
  private static int simpleOccurrenceCount(String block, String simpleName) {
    return (int) SourceMetadataScanner
        .annotationOccurrences(block, simpleName).stream()
        .filter(occurrence -> EscapeDecodedNamesakes.canonicalSimpleNameOf(
                SourceMetadataScanner.annotationType(occurrence.source()))
            .equals(simpleName))
        .count();
  }

  /**
   * The mirror compiled-state consult behind the shared seam: the
   * USABLE gate plus the per-file verdict in one package-visible
   * helper — buildFailed and releaseClamped make the WHOLE index
   * unusable (every verdict from it degrades to the textual path,
   * never to fact loss), and an absent/disabled mirror is the same
   * degradation. Shared by the admit consult here, the
   * {@code @VetoedProducer} veto site (ArcVetoScanning), and the
   * TL12 producer arm (cdiProducerAnnotation) — ONE seam, no
   * tri-state fork at the verdict itself; the NULL degradation shape
   * maps to NOT_COMPILED at the seam itself — the admit-family
   * callers (the veto site's wildcard-occurrence fall-through, the
   * producer arm) pass the degradation shape straight through, and
   * the shared predicate's own top guard declines null BEFORE the
   * arms (one mapping per depth, each documented at its site). Memo-safe: {@code JSSI.of} is the per-context
   * memoized build; this adds no state to the WILDCARD_ADMIT_MEMO key
   * (same scanner ⇒ same mirror state). The snapshot fence rides
   * compiledStateOf (the scan capture vs the mirror's recorded
   * digest; a mismatch degrades to NOT_COMPILED). The TRUNCATION
   * BELT is fail-closed for the admit sites: a capture past the
   * reporting bound degrades every verdict to the wholesale-decline
   * arm (an unprovable clean must never admit through the
   * wildcard-dependent arms).
   */
  static JavacSourceSymbolIndex.CompiledState mirrorCompiledStateOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    // The null-scanner degradation lane maps to NOT_COMPILED AT THE
    // SEAM: the veto site guards its OWN consult against null but
    // its shared-predicate fall-through does not (the
    // wildcard-occurrence residual its javadoc names). The
    // documented mapping holds INSIDE the seam, never as an NPE on a
    // lane the callers describe as valid.
    if (scanner == null) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    java.util.Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    JavacSourceSymbolIndex index = mirror.get();
    if (index.buildFailed() || index.releaseClamped()) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    // The truncation belt (the escape lift's own belt, fail-closed
    // here for the ADMIT sites): past the reporting bound the
    // per-file capture was cut at the tail — a no-error file's CLEAN
    // verdict is UNPROVABLE (its own errors may sit past the bound)
    // and would bypass BOTH the wholesale decline and the skip-set's
    // premise (the pre-Phase-B mint window reopened through the
    // false clean). Every verdict degrades to the wholesale-decline
    // arm: captured errors are real (the decline is already right),
    // and an unknowable file never admits through the
    // wildcard-dependent arms. Over-decline is the safe direction on
    // this pathological lane (10k+ errors; never a realistic scan
    // per the MAXERRS receipt).
    if (index.diagnosticsTruncated()) {
      return JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS;
    }
    return index.compiledStateOf(file.path(), file.source());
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
   * enrichment either. OCR loop continuation (revision 4): both mint
   * sites guard this consult with the canonical pre-check
   * ({@code !hasCanonicalResourceAnnotation && wildcardResourceAdmitted}
   * — behavior-identical for the enrichment's OR); the CR3
   * per-marker contract is unchanged.
   */
  static boolean wildcardResourceAdmitted(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String memberName, String memberKind,
      String rawBlock) {
    return wildcardMarkerAdmitted(scanner, file, owner, memberName,
        memberKind,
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
   * the type form — veto (the receipted decline-direction residual).
   * The holder resolves to its DECLARING FILE by the typeContaining
   * rendering (nested and secondary top-level holders included, round
   * 9 — DeclaringFileResolution.declaringFilesOfType); a holder
   * outside the scan does not resolve and vetoes (the receipted
   * open-world residual).
   */
  static boolean staticImportShadowsSimpleName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    Boolean triState = staticImportTriState(scanner, file, simpleName);
    if (triState == Boolean.TRUE || triState == Boolean.FALSE) {
      return true;
    }
    // The BINDING lane's sentinel veto (a single-static-shaped parse
    // sentinel types the whole compilation unit error-side, so the
    // definite-mint seams decline file-wide); the deleted value-lane
    // entry was the malformed-tolerant consumer - the qualified
    // consult reads the tri-state directly and never passes here.
    return staticImportSentinelPresent(file);
  }

  /**
   * TRUE when some single-static import ending {@code .simpleName} has
   * an UNRESOLVED holder (the open-world veto: the holder does not
   * resolve in scan, so the import could supply a type member
   * shadowing the consulted name, or a field beside it - the binding
   * is unprovable). FALSE for the PROVEN type form (the holder
   * resolves and declares the member - javac-truth shadow, never
   * re-armed by the veto fallbacks) and the field form. The fold is
   * sentinel-excluding (the value-lane contract; the binding lane's
   * sentinel veto lives in staticImportShadowsSimpleName's tail). TRUE
   * PRIORITY: a PROVEN shadow of
   * the same name wins regardless of import order (the boolean
   * mapping's original priority), so a proven-and-unresolved pair -
   * an illegal file shape; two imports ending .simpleName cannot
   * legally coexist - keeps the consult's javac-truth decline, never
   * the re-arm.
   */
  static boolean staticImportRootUnresolved(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return staticImportTriState(scanner, file, simpleName) == Boolean.FALSE;
  }

  /**
   * TRUE when some canonical FQN's ROOT segment has a single-static
   * import with an UNRESOLVED holder (the open-world blindness: a
   * dependency-gap holder is textually indistinguishable from the
   * type form, so the qualified spelling's canonicality is unprovable
   * either way). The per-canonical-set fold the veto fallback
   * (ArcVetoScanning.vetoDeclinedByUnresolvedRoot) delegates to (it
   * formerly hand-inlined it); BOTH veto canonical families are
   * SINGLE-FQN (jakarta.enterprise.inject.Vetoed,
   * io.quarkus.arc.VetoedProducer), so the fold is trivially
   * root-matched there — the per-root occurrence tie the route gates
   * consume is unnecessary on this site, and the out-of-scan TYPE
   * member re-arm stays the fail-armed decline-direction residual;
   * the @Query reach is the same consult
   * family's SINGLE-NAME precedent (it probes the member name "Query"
   * guarding the BARE spelling, never a canonical set - it does NOT
   * delegate and stays no-diff). The {@code dot <= 0} guard is a
   * defensive behavior CHANGE: the replaced ArcVetoScanning inline
   * THREW on a no-dot entry (substring(0, -1)); both veto canonical
   * families are dotted FQNs, so the guard is unreachable on the
   * current domain - it exists for the widened caller set, never for
   * the delegating fallback. ROOTS ARE DEDUPED before the probe: the condition rows'
   * FQNs all share the root segment 'org', so the open-world veto runs
   * once per DISTINCT root, never once per canonical entry.
   */
  static boolean canonicalSetRootUnresolved(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      java.util.Set<String> canonicalNames) {
    java.util.Set<String> roots = new java.util.LinkedHashSet<>();
    for (String canonical : canonicalNames) {
      int dot = canonical.indexOf('.');
      if (dot <= 0) {
        continue;
      }
      roots.add(canonical.substring(0, dot));
    }
    for (String root : roots) {
      // The per-file memo (the MintArbitrationImportGuards caching
      // precedent): the fold sits on the route/condition hot paths
      // where it runs per method, per annotation, and per bean block -
      // ONE import-facts walk per file per distinct root, never one
      // per call site. The verdict consults scanner-wide state (the
      // holder's declaring file), same as the memo's samePackage
      // consumers - deterministic because the scanner's file set is
      // fixed at construction; no file registers into the scan
      // mid-pass, so no stale verdict is reachable.
      if (MintArbitrationImportGuards.fileScoped(
          scanner, file, root, "rootUnresolved",
          () -> staticImportRootUnresolved(scanner, file, root))) {
        return true;
      }
    }
    return false;
  }

  /**
   * The per-root occurrence tie for the unresolved-root decline: TRUE
   * when SOME canonical FQN's root is unresolved AND the block carries
   * a qualified occurrence of that SAME root's FQN(s) — a javax
   * blindness never declines a jakarta-only block (the cross-root
   * mismatch the any-root fold allowed). The block/name parameters
   * carry each caller's own view (masked or raw — the caller's
   * mask-divergence residual governs); the roots dedupe before the
   * probe and ride the same per-file memo as
   * {@link #canonicalSetRootUnresolved}.
   */
  static boolean occurrenceRootUnresolved(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String block, String name,
      java.util.Set<String> canonicalNames) {
    java.util.Map<String, java.util.Set<String>> byRoot =
        new java.util.LinkedHashMap<>();
    for (String canonical : canonicalNames) {
      int dot = canonical.indexOf('.');
      if (dot <= 0) {
        continue; // boundary: no-dot entries are never qualified spellings
      }
      byRoot.computeIfAbsent(canonical.substring(0, dot),
          root -> new java.util.LinkedHashSet<>()).add(canonical);
    }
    for (java.util.Map.Entry<String, java.util.Set<String>> group
        : byRoot.entrySet()) {
      if (MintArbitrationImportGuards.fileScoped(
              scanner, file, group.getKey(), "rootUnresolved",
              () -> staticImportRootUnresolved(scanner, file, group.getKey()))
          && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
              block, name, group.getValue())) {
        return true;
      }
    }
    return false;
  }

  /** TRUE when a single-static-shaped parse sentinel is present. */
  private static boolean staticImportSentinelPresent(
      SourceMetadataScannerState.SourceFile file) {
    java.util.List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      return false;
    }
    return facts.stream().anyMatch(fact -> fact.staticImport()
        && fact.errorSentinel()
        && !fact.onDemandShapedSentinel(file.source()));
  }

  /**
   * The single-static shadow tri-state: TRUE when some import resolves
   * to a type member of the name (a PROVEN shadow), FALSE when some
   * import's holder does not resolve in scan (the open-world veto),
   * null when every matching import is vacuous or the field form.
   * Facts-first (folded spellings exact; the tail shapes excluded
   * like the capture's); the verdict is shared with the textual arm
   * below (parity is the contract). TRUE-priority: a PROVEN shadow
   * returns regardless of import order. VALUE-LANE CONTRACT (the
   * qualified-canonical ROOT consult's own): parse sentinels are
   * excluded — a single-static-shaped sentinel types the whole
   * compilation unit error-side, but a malformed import's member name
   * is unprovable, never a PROVEN shadow; the BINDING lane's entry
   * (staticImportShadowsSimpleName's sentinel tail) keeps the
   * sentinel veto, and the binding seam's own abstention
   * ({@code malformed_static_import}) degrades the affected binding. RESIDUAL, decline-direction: the
   * degradation lane's textual arm can still capture a KEYWORD-LED
   * body ({@code import static static.a.B;} — the identifier classes
   * do not exclude keywords) and veto through the unresolved holder;
   * the facts lane never does. Package-private for the
   * qualified-canonical root consult (the UNRESOLVED-holder class maps
   * its Verdict.UNRESOLVED; the PROVEN type form its PROVEN_SHADOW) -
   * the SAME fold the value-lane semantics always ran, never a copy
   * (the drift rule).
   */
  static Boolean staticImportTriState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    java.util.List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      // TRUE-priority: a PROVEN shadow wins regardless of import
      // order (the boolean mapping's original fold); FALSE
      // (unresolved) accumulates behind it.
      boolean unresolved = false;
      for (PermitsAstIndex.ImportFact fact : facts) {
        if (!fact.staticImport() || fact.onDemand() || fact.errorSentinel()) {
          continue;
        }
        Boolean verdict = MintArbitrationHolders.singleStaticImportVerdict(
            scanner, file, fact.qualifiedName(), simpleName);
        if (verdict == Boolean.TRUE) {
          return Boolean.TRUE;
        }
        unresolved |= verdict == Boolean.FALSE;
      }
      return unresolved ? Boolean.FALSE : null;
    }
    java.util.regex.Matcher matcher = SINGLE_STATIC_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    boolean unresolved = false;
    while (matcher.find()) {
      String imported = SourceMetadataScannerState.normalizeAnnotationText(
          matcher.group(1));
      Boolean verdict = MintArbitrationHolders.singleStaticImportVerdict(
          scanner, file, imported, simpleName);
      if (verdict == Boolean.TRUE) {
        return Boolean.TRUE;
      }
      unresolved |= verdict == Boolean.FALSE;
    }
    return unresolved ? Boolean.FALSE : null;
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
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    // OCR round 2 (finding 1): the whole-file pass is file-scoped —
    // memoized under (file, simpleName), shared across every
    // annotation-block consult.
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, simpleName, "unparsed",
        () -> unparsedImportMentionsUncached(file, simpleName));
  }

  private static boolean unparsedImportMentionsUncached(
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
    java.util.regex.Matcher lines = LOOSE_TERMINATED_IMPORT.matcher(source);
    while (lines.find()) {
      String body = SourceMetadataScannerState.normalizeAnnotationText(
          lines.group(1));
      // CodeRabbit round 3 (thread 5003797677): a TRAILING DOT stays
      // in an unparsable body (import x.Inject newline .5;) and the
      // suffix check misses it — strip trailing dots for the
      // relevance check ONLY; the captured-set exclusions stay on the
      // RAW body (a stripped body must never masquerade as a line the
      // bounded parsers actually captured). CodeRabbit round 9
      // (thread 5010699472): the strip is a BACKWARD SCAN — the
      // former regex was quadratic on adversarial dot runs.
      if (!stripTrailingDots(body).endsWith("." + simpleName)
          || explicit.contains(body)
          || statics.contains(body)) {
        continue;
      }
      return true;
    }
    return MintArbitrationImportGuards.unterminatedRelevantImportPresent(
        source, simpleName);
  }

  /**
   * Strips TRAILING DOTS (the backward scan — CodeRabbit round 9,
   * thread 5010699472: the former trailing-dot REGEX was quadratic
   * on adversarial dot runs; this is one linear pass). Shared by the
   * terminated pass here and the guards' unterminated pass.
   */
  static String stripTrailingDots(String body) {
    int end = body.length();
    while (end > 0 && body.charAt(end - 1) == '.') {
      end--;
    }
    return end == body.length() ? body : body.substring(0, end);
  }

  private MintArbitration() {}
}
