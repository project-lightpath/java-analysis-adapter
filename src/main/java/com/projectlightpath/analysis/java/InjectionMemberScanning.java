package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Parameter;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
/**
 * The FIELD- and METHOD-ARM injection scanning, extracted VERBATIM from
 * {@link FrameworkInjectionScanning} as a behavior-identical placement
 * change the PMD GodClass metric forced on the post-#248 rebased tree
 * (the seed merge and the #246 gates pushed one class past the metric's
 * threshold; measured under the digest-pinned Temurin 17; the AGENTS
 * placement rule). Every declaration moved unchanged -- comments,
 * gates, and group arithmetic included; the callers delegate through
 * the package-private static forms.
 */
final class InjectionMemberScanning {

  private InjectionMemberScanning() {}

  /**
   * #340 CR2 (thread 4981606948): whether the WILDCARD-admission
   * branch sees a CONSTRUCTOR-SHAPED member — its name equals the
   * innermost owner's simple name (the K119 identification cut —
   * owner simple-name equality, the same expression the S3b
   * constructor gate's arc-eligibility machinery will use). A
   * PMD-forced helper (behavior-identical inline extraction:
   * methodInjectionPoints crossed the CognitiveComplexity threshold
   * when the guard landed — receipted in the commit message).
   * CodeRabbit round 1 (thread 5001512315): the owner's simple-name
   * segment carries the javac LOCAL-CLASS ORDINAL prefix
   * ({@code Host$1Local} renders segment {@code 1Local}) — the
   * leading digits are STRIPPED before the comparison (identifiers
   * cannot start with a digit, so the strip removes only the
   * ordinal; nested-local double ordinals
   * {@code Outer$1Inner$2Deep} render segment {@code 2Deep} and
   * strip the same way).
   *
   * <p>PLAN-354 §5.2 Phase C (probe W3, the k424 coupling): the raw
   * single-segment split ({@code Math.max(lastIndexOf('$'),
   * lastIndexOf('.'))}) mis-segments a {@code $}-in-name owner — the
   * nested class {@code A$B} in {@code Dollar} renders
   * {@code demo.Dollar$A$B} and the raw split yields {@code "B"}, so
   * once the mirror-primary member table surfaces the
   * {@code $}-name constructor the guard would NOT cut it. The fix is
   * JOIN-AWARE in the guard's receipted OVER-APPROXIMATION direction:
   * a rendering's true nesting joins are not recoverable from the
   * string alone (a top-level class literally named
   * {@code Dollar$A$B} renders the same string as Dollar's nested
   * {@code A$B}), so EVERY {@code $}-boundary suffix of the
   * post-package tail is admitted as a possible simple name — the
   * plain nested cut ({@code Inner352c} of
   * {@code demo.Outer352c$Inner352c}) and today's raw last-segment
   * answer ({@code "B"}) stay inside the set, the literal-{@code $}
   * constructor shapes ({@code Dollar$A$B} and its nested
   * {@code A$B}) are now cut too, and a genuine method named like any
   * possible simple-name segment declines the WILDCARD arm only —
   * the same K119 over-approximation receipted above (the registry
   * path is unaffected; the decline direction is the safe direction:
   * a false DEFINITE is the primary bug class). The string-only shape
   * is pinned by the c2 predicate arm: the owner rendering arrives
   * without its declaring file, so the
   * {@link DeclaringFileResolution#joinNormalized} position-indexed
   * form (the WBU sites' fix) cannot apply here.
   *
   * <p>#340 CR3 (thread 4981861813): the mint sites' per-marker
   * Resource binding decision moved to MintArbitration
   * ({@link MintArbitration#wildcardResourceAdmitted}) — computed FOR
   * the Resource marker itself, independent of which marker admitted
   * the point (the former row-derived helper lived here and dropped
   * the default name whenever Inject or Autowired admitted first).
   */
  private static boolean wildcardAdmitsConstructorShape(
      boolean declared, String methodName, String owner) {
    if (declared || methodName.isEmpty()) {
      // An empty member name is never constructor-shaped (the boundary
      // probe: a trailing-$ tail renders an empty final segment that
      // must not match).
      return false;
    }
    // PLAN-354 §5.2 Phase C (W3): the JOIN-AWARE candidate set — the
    // post-package tail and every $-boundary suffix of it (the K119
    // local-ordinal strip preserved per segment). See the javadoc for
    // the over-approximation receipt.
    String tail = owner.substring(owner.lastIndexOf('.') + 1);
    int cut = -1;
    while (cut < tail.length()) {
      if (methodName.equals(tail.substring(cut + 1).replaceFirst("^\\d+", ""))) {
        return true;
      }
      cut = tail.indexOf('$', cut + 1);
      if (cut < 0) {
        return false;
      }
    }
    return false;
  }

  static List<InjectionPoint> fieldInjectionPoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
      JavacFrameworkAnnotations javac) {
    List<InjectionPoint> result = new ArrayList<>();
    // #246 §CR5 V2 (CR 4902920333): the field scanner matches the
    // LITERAL-MASKED structural source — string contents (a ')' or
    // ';' or '()' pairs inside a quoted argument) never reach the
    // arg scan, so a nested annotation arg keeps parsing and a
    // 4000-pair string cannot drive the arg alternation into a
    // StackOverflowError. maskStringLiterals is LENGTH- AND
    // OFFSET-PRESERVING (it blanks the source's own char[] copy:
    // contents to spaces, delimiters kept), so every captured
    // group's ORIGINAL text is recovered by slicing the RAW source
    // at matcher.start(n)/end(n) — downstream
    // (hasInjectionAnnotation, hasModifier, the §F chain) sees
    // byte-identical text for every match that existed before. This
    // is the extractInitializerFields precedent (TextLayer15 matches
    // FileExtracts.literalMaskedSource); the in-body in-literal mint
    // (a field declaration spelled inside a string literal — the
    // ghost arm) dies with the same change: the false-positive class
    // the raw matcher could not see. Probed residuals (R5-F6,
    // #243-linked): the masker's text-block divergence
    // ('""'-before-closer) blanks some post-block code — fields
    // after such a block flip mint->vanish; the masker-level fix is
    // #243 scope.
    String raw = file.structuralSource();
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    Matcher matcher = SourceMetadataScanner.INJECT_FIELD.matcher(masked);
    while (matcher.find()) {
      // #246 §CR1 P2: annotations come from the MIXED lead group (1)
      // (interleaved with modifier words; annotation occurrence scanning
      // keys on @-tokens and the §F chain masks arguments — k146's
      // arms and the 22-shape probe pin the language). §CR5: sliced
      // from the RAW source by the masked match's offsets (group
      // texts on the masked input carry blanked literal contents).
      String annotations = raw.substring(matcher.start(1), matcher.end(1));
      String trailingModifiers = raw.substring(matcher.start(2), matcher.end(2));
      // #262 registry pilot: the marker consult gains canonical identity
      // (the three INJECTION_MARKER rows; the E-add-1 mask lives inside
      // the adapter). The owner hoist is behavior-neutral (a pure
      // function; the in-header-literal shape still dies at the
      // innermost check below).
      String owner = scanner.typeContaining(file, matcher.start());
      // #302 D1: the mint consult is the registry ∨ arbiter
      // disjunction — the registry consult (canonical single-type path,
      // the #262 pilot) stays FIRST; only when it declines does the
      // WILDCARD-path arbiter run (the six-conjunct shadow matrix; a
      // wildcard-bound simple spelling is a REAL binding when nothing
      // shadows it — JLS 6.4.1 — and the lost fact is the decline the
      // bot's thread named). The wildcard-admit mint carries the
      // DEDICATED visibility marker (MintArbitration's evidence), never
      // the fail-closed qualifierAbstention slot.
      // OCR fold (PR #370): the CHEAP declines (static/final modifier
      // surface) run BEFORE the arbiter — the expensive consult must
      // not fire for members the modifier checks decline anyway
      // (behavior-identical: the declines are pure conjunctions).
      boolean declared = AnnotationSurfaceRegistry.injectionAnnotationDeclared(
          scanner, file, owner, annotations);
      // #246 item C (CDI 4.1 §3.6) + §CR1 P2/P8: an injected field is
      // a NON-STATIC, NON-FINAL field of a bean class. The modifier text
      // sits in the mixed lead (1) and the trailing group (2) — either
      // side carrying the keyword declares the member out of the
      // injection surface. §CR1 P8 (CR-10) splits by framework: STATIC
      // declines under BOTH (Spring's own contract skips @Autowired
      // static fields); FINAL declines only under QUARKUS — Spring
      // field-injects final instance fields (reflective setter;
      // merge-base parity restored), CDI forbids them.
      if (SourceMetadataScanner.hasModifier(annotations, "static")
          || SourceMetadataScanner.hasModifier(trailingModifiers, "static")
          || (framework == AnalysisContext.Framework.QUARKUS
              && (SourceMetadataScanner.hasModifier(annotations, "final")
                  || SourceMetadataScanner.hasModifier(trailingModifiers, "final")))) {
        continue;
      }
      // #246 §CR1 P9 (CR-11): an interface-owned field is implicitly
      // public static final (JLS 9.3) — annotation-type members render
      // kind "interface" too (the TYPE_DECLARATION kind group), so the
      // single kind check covers them; enum-constant bodies are already
      // declined by the §A anonymous gate; records cannot declare
      // instance fields.
      // §CR5: type and name sliced from the RAW source by the masked
      // match's offsets (identifiers cannot contain literal contents;
      // the slice is uniform with group 1 for the pathological spans).
      String memberType = raw.substring(matcher.start(3), matcher.end(3));
      String memberName = raw.substring(matcher.start(4), matcher.end(4));
      SourceMetadataScannerState.TypeInfo innermost =
          SourceMetadataScanner.innermostType(file, matcher.start());
      // #246 §CR1 P9 + §CR2 Q1 (CR 4898901346): NULL innermost type
      // (a match BEFORE any type body — the in-header-literal shape
      // `@Note("@Inject H f;")` in the class annotation block;
      // structuralSource strips comments but NOT literals) first
      // CRASHED the whole injectionPoints() pass. Declined — a match
      // before any class body is the documented §C in-literal class,
      // never an injection point. In-body verdicts are unchanged; the
      // containing-empty branch of the former typeContaining call is
      // left as defensive dead code at this site (fold F11) and the
      // vs-merge-base delta (the shape MINTED at merge base) is
      // recorded in RESOLUTION-246 §CR2.
      if (innermost == null
          || "interface".equals(innermost.kind())) {
        continue;
      }
      if (SourceMetadataScanner.isAnonymousOwner(owner)) {
        // #246 item A: an anonymous class is never a bean — its
        // members are not injection points in ANY framework's
        // bounded model. Pre-fix the colliding "unknown" owner
        // fabricated attribution to a real class of that name
        // (K134). Declined, never rendered.
        continue;
      }
      // OCR fold follow-through (PR #370): ALL the cheap declines now
      // precede the arbiter consult (the anonymous-owner and kind
      // gates are pure conjunctions — the expensive consult must not
      // fire for members they decline anyway).
      boolean wildcardAdmitted =
          !declared && MintArbitration.arbitratedSimpleInjectAdmit(
              scanner, file, owner, annotations);
      // The registry ∨ arbiter disjunction: a REGISTRY-declared member
      // is never skipped here (wildcardAdmitted is false by
      // construction when declared holds).
      if (!declared && !wildcardAdmitted) {
        continue;
      }
      // Issue #197 slice 1: the decline is authoritative (fail closed,
      // no textual re-guess); the field arity is unknown (*).
      // #340 CR1 (thread 4980952563): the per-marker Resource binding
      // decision rides to the qualifier enrichment. #340 CR3 (thread
      // 4981861813): computed FOR the Resource marker itself
      // (wildcardResourceAdmitted) — never derived from the admitting
      // row, so a mixed @Inject @Resource field keeps the default
      // resource name under dual wildcards.
      Optional<List<String>> families = JavacFrameworkQualifierFamilies
          .injectionQualifiers(
              new JavacFrameworkQualifierFamilies.InjectionSiteContext(
                  scanner, owner, file),
              annotations,
              javac.memberAnnotations(owner, memberName, "field", -1)
                  .orElse(List.of()),
              memberName, framework == AnalysisContext.Framework.QUARKUS, false,
              // OCR neutral-charter passes (ba73f9bb R6-2,
              // 2e56ab9d R7-1): the LAZY consult — fires only inside
              // the enrichment when the qualifier table is non-empty
              // AND the owner-aware canonical check cannot satisfy
              // the Resource conjunct (the OR evaluates the registry
              // FIRST, so a canonical unshadowed @Resource never
              // reaches this supplier). The CR3 per-marker contract
              // unchanged. Round 17 (thread 5039303628): the OR's
              // left operand is the OWNER-AWARE registry consult
              // (a member-declared @interface Resource shadows the
              // canonical import and adds no default name).
              () -> MintArbitration.wildcardResourceAdmitted(
                  scanner, file, owner, annotations));
      List<String> qualifiers = families.orElse(List.of());
      result.add(new InjectionPoint(
          file,
          List.of(new Parameter(memberType, memberName, qualifiers)),
          file.lineAt(matcher.start()),
          matcher.start(),
          owner,
          memberName,
          "field",
          qualifiers,
          FrameworkInjectionScanning.qualifierAbstention(families,
              JavacAbstentionEvidence.memberIdentity(
                  owner, memberName, -1)),
          // #302 D1: the wildcard-admit mint's DEDICATED visibility
          // marker (coexists with the qualifier decline by construction
          // — separate components; never enters the #202 cap slot).
          wildcardAdmitted ? MintArbitration.injectionWildcardEvidence(
              owner, memberName, -1) : JavacAbstentionEvidence.NONE));
    }
    return result;
  }

  static List<InjectionPoint> methodInjectionPoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
      JavacFrameworkAnnotations javac) {
    List<InjectionPoint> result = new ArrayList<>();
    for (MethodInfo method : MirrorMemberExtraction.methods(scanner, file)) {
      // #262 registry pilot: the owner is hoisted (behavior-neutral —
      // the #77/#90 declarationStart normalization is a pure function)
      // for the canonical marker consult.
      String owner = scanner.ownerTypeFor(file, method);
      // #302 D1: the registry ∨ arbiter disjunction (the field site's
      // twin — the K119 constructor exemption does NOT extend here).
      // #340 CR2 (thread 4981606948): the WILDCARD branch declines a
      // CONSTRUCTOR-SHAPED member (wildcardAdmitsConstructorShape
      // below — the K119 identification rule; the constructor mint
      // stays REGISTRY-ONLY, and a genuine method sharing the owner's
      // simple name declines on the wildcard path only — the
      // decline-direction over-approximation receipted in the plan).
      // OCR round 3 (finding 6): the constructor-NAME cut runs before
      // the registry consult (the merge-base order — the consult must
      // not fire for constructor-named members it used to skip); the
      // remaining cheap declines (the #340 CR2 constructor-shape cut
      // — the K119 rule, the constructor mint stays REGISTRY-ONLY;
      // the #246 item C NON-STATIC rule, CDI 4.1 §3.6; the #246 item
      // A anonymous-owner gate, the K134 mint discipline) then gate
      // the expensive arbiter consult.
      if (method.name().equals(file.simpleTypeName())) {
        continue;
      }
      boolean declared = AnnotationSurfaceRegistry.injectionAnnotationDeclared(
          scanner, file, owner, method.annotationBlock());
      if (wildcardAdmitsConstructorShape(declared, method.name(), owner)
          || SourceMetadataScanner.hasModifier(method.annotationBlock(), "static")
          || SourceMetadataScanner.isAnonymousOwner(owner)) {
        continue;
      }
      boolean wildcardAdmitted =
          !declared && MintArbitration.arbitratedSimpleInjectAdmit(
              scanner, file, owner, method.annotationBlock());
      // The registry ∨ arbiter disjunction (the field site's note).
      if (!declared && !wildcardAdmitted) {
        continue;
      }
      FrameworkInjectionScanning.InjectionSite site = new FrameworkInjectionScanning.InjectionSite(file, owner, method.name(), "method");
      FrameworkInjectionScanning.ParametersOutcome outcome = FrameworkInjectionScanning.injectionParameters(
          scanner, javac, framework, site, method.parameters(), true);
      List<Parameter> parameters = outcome.parameters();
      if (!parameters.isEmpty()) {
        // Issue #197 slice 1: the decline is authoritative (fail
        // closed, no textual re-guess); member- and parameter-level
        // declines both attach to the point, member-level first.
        // #340 CR1 (thread 4980952563): the per-marker Resource
        // binding decision (the field site's twin). #340 CR3 (thread
        // 4981861813): computed FOR the Resource marker itself —
        // never derived from the admitting row.
        Optional<List<String>> families = JavacFrameworkQualifierFamilies
            .injectionQualifiers(
                new JavacFrameworkQualifierFamilies.InjectionSiteContext(
                    scanner, owner, file),
                method.annotationBlock(),
                javac.memberAnnotations(
                    owner, method.name(), "method",
                    JavacFrameworkAnnotations.parameterArity(method.parameters()))
                    .orElse(List.of()),
                method.name(), framework == AnalysisContext.Framework.QUARKUS, true,
                // OCR neutral-charter passes (ba73f9bb R6-2,
                // 2e56ab9d R7-1): the LAZY consult — the field
                // site's twin (see its comment; round 17: the
                // owner-aware canonical consult on the OR's left).
                () -> MintArbitration.wildcardResourceAdmitted(
                    scanner, file, owner, method.annotationBlock()));
        JavacAbstentionEvidence memberAbstention = FrameworkInjectionScanning.qualifierAbstention(
            families, JavacAbstentionEvidence.memberIdentity(
                owner, method.name(), parameters.size()));
        result.add(new InjectionPoint(
            file,
            parameters,
            method.line(),
            method.start(),
            owner,
            method.name(),
            "method",
            families.orElse(List.of()),
            memberAbstention.present() ? memberAbstention
                : outcome.abstention(),
            // #302 D1: the wildcard-admit mint's DEDICATED visibility
            // marker (separate component from the qualifier decline).
            wildcardAdmitted ? MintArbitration.injectionWildcardEvidence(
                owner, method.name(), parameters.size())
                : JavacAbstentionEvidence.NONE));
      }
    }
    return result;
  }
}
