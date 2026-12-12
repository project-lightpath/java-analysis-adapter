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
    Matcher matcher = SourceMetadataScanner.INJECT_FIELD.matcher(file.structuralSource());
    while (matcher.find()) {
      // #246 §CR1 P2: annotations come from the MIXED lead group (1)
      // (interleaved with modifier words; annotation occurrence scanning
      // keys on @-tokens and the §F chain masks arguments — k146's
      // arms and the 22-shape probe pin the language).
      String annotations = matcher.group(1);
      if (!scanner.hasInjectionAnnotation(annotations)) {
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
      if (SourceMetadataScanner.hasModifier(matcher.group(1), "static")
          || SourceMetadataScanner.hasModifier(matcher.group(2), "static")
          || (framework == AnalysisContext.Framework.QUARKUS
              && (SourceMetadataScanner.hasModifier(matcher.group(1), "final")
                  || SourceMetadataScanner.hasModifier(matcher.group(2), "final")))) {
        continue;
      }
      // #246 §CR1 P9 (CR-11): an interface-owned field is implicitly
      // public static final (JLS 9.3) — annotation-type members render
      // kind "interface" too (the TYPE_DECLARATION kind group), so the
      // single kind check covers them; enum-constant bodies are already
      // declined by the §A anonymous gate; records cannot declare
      // instance fields.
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
      String owner = scanner.typeContaining(file, matcher.start());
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
              javac.memberAnnotations(owner, matcher.group(4), "field", -1)
                  .orElse(List.of()),
              matcher.group(4), framework == AnalysisContext.Framework.QUARKUS, false);
      List<String> qualifiers = families.orElse(List.of());
      result.add(new InjectionPoint(
          file,
          List.of(new Parameter(matcher.group(3), matcher.group(4), qualifiers)),
          file.lineAt(matcher.start()),
          matcher.start(),
          owner,
          matcher.group(4),
          "field",
          qualifiers,
          FrameworkInjectionScanning.qualifierAbstention(families,
              JavacAbstentionEvidence.memberIdentity(
                  owner, matcher.group(4), -1))));
    }
    return result;
  }

  static List<InjectionPoint> methodInjectionPoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
      JavacFrameworkAnnotations javac) {
    List<InjectionPoint> result = new ArrayList<>();
    for (MethodInfo method : SourceMetadataScanner.methods(file)) {
      if (method.name().equals(file.simpleTypeName())
          || !scanner.hasInjectionAnnotation(method.annotationBlock())) {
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
      String owner = scanner.ownerTypeFor(file, method);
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
