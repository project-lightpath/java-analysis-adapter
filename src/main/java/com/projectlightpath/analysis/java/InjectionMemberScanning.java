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
      // MERGE_FIX (#253, the #263 reconciliation): the registry
      // consult is canonical-strict (single-type imports only —
      // importedTypes has no wildcard arm); the #243 arbitrated
      // fallback re-admits the wildcard-bound and spaced-canonical
      // simple spellings the witness-lane arbiter adjudicates
      // (InheritedInjectionKeys.arbitratedSimpleInjectAdmit — the
      // exact round-7..10 leg set). Masking mirrors the arbiter's
      // canonical chain (comments, then literals, then annotation
      // args) so a nested-VALUE or literal-carried token never
      // feeds the occurrence conjunct.
      // PLAN-243-CR3-R13 item F (thread 4920879856): the per-marker
      // inherited-namesake gate BEFORE the registry/arbiter
      // disjunction (the qualified-canonical pre-gate rides inside).
      if (InheritedInjectionKeys.inheritedNamesakeBlocksMint(
          scanner, file, owner,
          SourceMetadataScanner.maskAnnotationArguments(
              SourceMetadataScanner.maskStringLiterals(
                  SourceMetadataScanner.stripComments(annotations))))){
        continue;
      }
      boolean registryDeclared = AnnotationSurfaceRegistry.injectionAnnotationDeclared(
          file, owner, annotations);
      boolean arbitratedAdmit = InheritedInjectionKeys.arbitratedSimpleInjectAdmit(
          scanner, file, owner,
          SourceMetadataScanner.maskAnnotationArguments(
              SourceMetadataScanner.maskStringLiterals(
                  SourceMetadataScanner.stripComments(annotations))));
      if (!registryDeclared && !arbitratedAdmit) {
        continue;
      }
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
      // Issue #197 slice 1: the decline is authoritative (fail closed,
      // no textual re-guess); the field arity is unknown (*).
      Optional<List<String>> families = JavacFrameworkQualifierFamilies
          .injectionQualifiers(
              file, annotations,
              javac.memberAnnotations(owner, memberName, "field", -1)
                  .orElse(List.of()),
              memberName, framework == AnalysisContext.Framework.QUARKUS, false);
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
                  owner, memberName, -1))));
    }
    return result;
  }

  static List<InjectionPoint> methodInjectionPoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
      JavacFrameworkAnnotations javac) {
    List<InjectionPoint> result = new ArrayList<>();
    for (MethodInfo method : SourceMetadataScanner.methods(file)) {
      // #262 registry pilot: the owner is hoisted (behavior-neutral —
      // the #77/#90 declarationStart normalization is a pure function)
      // for the canonical marker consult.
      String owner = scanner.ownerTypeFor(file, method);
      // PLAN-243-CR3-R13 item F: the per-marker inherited-namesake
      // gate before the disjunction (same masked window).
      boolean namesakeBlocksMint = InheritedInjectionKeys.inheritedNamesakeBlocksMint(
          scanner, file, owner,
          SourceMetadataScanner.maskAnnotationArguments(
              SourceMetadataScanner.maskStringLiterals(
                  SourceMetadataScanner.stripComments(method.annotationBlock()))));
      if (method.name().equals(file.simpleTypeName())
          || namesakeBlocksMint
          || !AnnotationSurfaceRegistry.injectionAnnotationDeclared(
              file, owner, method.annotationBlock())
          // MERGE_FIX (#253, the #263 reconciliation): the #243
          // arbitrated wildcard/spaced fallback beside the
          // canonical-strict registry consult — see the field arm's
          // note for the masking rationale.
          && !InheritedInjectionKeys.arbitratedSimpleInjectAdmit(
              scanner, file, owner,
              SourceMetadataScanner.maskAnnotationArguments(
                  SourceMetadataScanner.maskStringLiterals(
                      SourceMetadataScanner.stripComments(method.annotationBlock()))))) {
        continue;
      }
      // #246 item C (CDI 4.1 §3.6): only a NON-STATIC method can be an
      // initializer — the probe is the same helper the promotion
      // builders use.
      if (SourceMetadataScanner.hasModifier(method.annotationBlock(), "static")) {
        continue;
      }
      // The owner keeps the #77/#90 declarationStart normalization:
      // a member declared after a nested type is owned by its true
      // declaring type, not the nested type the raw extraction
      // start anchored on.
      if (SourceMetadataScanner.isAnonymousOwner(owner)) {
        // #246 item A: an anonymous class is never a bean — an
        // initializer method in an anonymous body is not an
        // injection point in any bounded model (the K134 mint
        // discipline). Declined, never rendered.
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
        Optional<List<String>> families = JavacFrameworkQualifierFamilies
            .injectionQualifiers(
                file, method.annotationBlock(),
                javac.memberAnnotations(
                    owner, method.name(), "method",
                    JavacFrameworkAnnotations.parameterArity(method.parameters()))
                    .orElse(List.of()),
                method.name(), framework == AnalysisContext.Framework.QUARKUS, true);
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
                 : outcome.abstention()));
      }
    }
    return result;
  }
}
