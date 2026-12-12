package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Parameter;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Responsibility layer for bounded framework source scanning. */
final class FrameworkInjectionScanning {
  private FrameworkInjectionScanning() {}

    static List<InjectionPoint> injectionPoints(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
      List<InjectionPoint> result = new ArrayList<>();
      for (SourceFile file : scanner.files()) {
        result.addAll(constructorInjectionPoints(scanner, framework, file, javac));
        // #238 seed S5 (K118): for Quarkus the field/method observation
        // is COMPLETE — the file-level componentOrPath gate
        // short-circuited the whole block, so a CANDIDATE nested type
        // inside a NON-candidate outer (an @ApplicationScoped static
        // nested class in an abstract outer) was never even observed,
        // losing its real injection facts. Eligibility stays a
        // FACT-layer concept (memberGatewayAllows, including the
        // top-level arm); the SPRING path keeps its file-level
        // springComponent gate, and the constructor arm is
        // annotated-only and untouched (K119 pins its
        // over-approximation — it is load-bearing in the e2e
        // late-loading/cdi-injection expectation).
        if (framework != AnalysisContext.Framework.QUARKUS
            && !componentOrPath(scanner, framework, file)) {
          continue;
        }
        result.addAll(fieldInjectionPoints(scanner, framework, file, javac));
        result.addAll(methodInjectionPoints(scanner, framework, file, javac));
      }
      return List.copyOf(result);
    }

    private static List<InjectionPoint> constructorInjectionPoints(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
        JavacFrameworkAnnotations javac) {
      List<ConstructorInfo> constructors = constructorInfos(scanner, file);
      boolean explicit = constructors.stream()
          .anyMatch(item -> scanner.hasInjectionAnnotation(item.annotations()));
      List<InjectionPoint> result = new ArrayList<>();
      for (ConstructorInfo constructorInfo : constructors) {
        boolean annotated = scanner.hasInjectionAnnotation(constructorInfo.annotations());
        boolean selected = framework == AnalysisContext.Framework.QUARKUS
            ? annotated
            : componentOrPath(scanner, framework, file)
                && (annotated || (!explicit && constructors.size() == 1));
        if (!selected) {
          continue;
        }
        String owner = scanner.typeContaining(file, constructorInfo.start());
        if (SourceMetadataScanner.isAnonymousOwner(owner)) {
          // #246 item A: an anonymous class is never a bean — a
          // constructor in an anonymous body is not an injection
          // point (also declined by the constructor extractor's own
          // shape rules; this mark is the mint-side belt).
          continue;
        }
        // The unanchored constructor regex also matches void methods spelled
        // like the class: when the textual site count exceeds the index's
        // constructor count, correlating would attribute the wrong member's
        // mirrors to the phantom site — decline for the whole file.
        boolean countsMatch = javac.memberCount(owner, file.simpleTypeName(), "constructor")
            == constructors.size();
        InjectionSite site = new InjectionSite(
            file, owner, file.simpleTypeName(), "constructor");
        ParametersOutcome outcome = injectionParameters(
            scanner, javac, framework, site, constructorInfo.parameters(), countsMatch);
        List<Parameter> parameters = outcome.parameters();
        if (!parameters.isEmpty()) {
          // Issue #197 slice 1: the seam's decline is authoritative —
          // no textual re-guess; the site fails closed with abstention
          // evidence (member identity owner#name(arity)). Member- and
          // parameter-level declines both attach, member-level first.
          Optional<List<String>> families = JavacFrameworkQualifierFamilies
              .qualifiers(
                  file, constructorInfo.annotations(),
                  countsMatch
                      ? javac.memberAnnotations(
                          site.owner(), site.memberName(), site.kind(),
                          JavacFrameworkAnnotations.parameterArity(constructorInfo.parameters()))
                          .orElse(List.of())
                      : List.of(),
                  false);
          JavacAbstentionEvidence memberAbstention = qualifierAbstention(
              families, JavacAbstentionEvidence.memberIdentity(
                  owner, site.memberName(), parameters.size()));
          result.add(new InjectionPoint(
              file,
              parameters,
              file.lineAt(constructorInfo.start()),
              constructorInfo.start(),
              owner,
              "<init>",
              "constructor",
              families.orElse(List.of()),
              memberAbstention.present() ? memberAbstention
                  : outcome.abstention()));
        }
      }
      return result;
    }

    private static boolean componentOrPath(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file) {
      // #238 item 3: the Quarkus disjunct is the unified findBeans
      // predicate — an @Inject member of a non-candidate kind is never
      // injected (no bean, no instance). Since #238 seed S5 this is
      // the FILE-level gate serving the SPRING scanner path and the
      // TOP-LEVEL arm of the fact-level memberGatewayAllows — Quarkus
      // field/method observation is complete (observations were never
      // the fabrication; K118). The @Path disjunct is FAITHFUL: the
      // arm admits the @Path-annotated TYPE ITSELF as a Quarkus REST
      // resource (its own annotation block — implementor inheritance
      // is no part of the admission rationale; Jakarta REST 3.1 §3.6
      // scopes annotation inheritance to METHOD annotations on
      // superclasses/interfaces); a @Path resource IS a Quarkus bean,
      // and its @Inject members are real injections. K127h: the
      // file-level @Path disjunct carries the full masked chain —
      // maskAnnotationArguments(maskStringLiterals(stripComments()))
      // — a nested @Wrap(@Path("/unused")) VALUE no longer
      // false-admits, and a two-literal shape does not void the real
      // @Path. The arm stays member-kind-blind (interfaces CAN
      // syntactically declare @Inject FIELDS — implicitly public
      // static final, JLS 9.3; never an injected field under CDI 4.1
      // §3.6, which requires a NON-STATIC, NON-FINAL field of a BEAN
      // CLASS — a documented over-approximation, observed by the
      // kind-blind INJECT_FIELD scanner and admitted only through
      // these textual arms; default METHODS are the real member-side
      // surface — injected through the implementors that inherit them
      // UN-OVERRIDDEN).
      return framework == AnalysisContext.Framework.QUARKUS
          ? FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
              scanner, file, file.typeName())
              || scanner.hasAnnotation(
                  SourceMetadataScanner.maskAnnotationArguments(
                      SourceMetadataScanner.maskStringLiterals(
                          SourceMetadataScanner.stripComments(
                              file.classAnnotationBlock()))),
                  "Path")
          : scanner.springComponent(file);
    }

    /**
     * The #238 seed S5 member's bean gate, applied at the FACT level
     * (BoundedFrameworkModel; the scanner's injection-point
     * observations stay COMPLETE for Quarkus — they feed the
     * javac-parity lanes and the #62 evidence channels; the
     * FABRICATION is the bounded-model fact, so the member's bean
     * gate lives here): for the Quarkus arm, a TOP-LEVEL injection
     * member's eligibility is decided HERE — the exact file-level
     * componentOrPath decision (candidacy ∨ @Path), enforced at the
     * member arm since the scanner's Quarkus file pre-gate was
     * removed — and a NAMED NESTED owner is admitted only when THAT
     * type is an Arc bean candidate (the unified predicate against
     * the nested type's own annotation block; an abstract member
     * class, an enum, a local class, or a vetoed member nested inside
     * a bean file is never a bean itself, so its @Inject members
     * never inject — K115; a candidate nested inside a
     * NON-candidate outer ADMITS — K118). A PROMOTED type
     * (scheduler- or ConsumeEvent-auto-promoted, top-level or
     * nested) is a real Arc bean admitted BEFORE the top-level/nested
     * split (K128), and an anonymous-range owner resolves to no
     * declaration and declines (K134). A nested declaration annotated
     * only with @Path is a Quarkus REST resource — a real bean whose
     * @Inject members are real injections (K121). The Spring arms are
     * unchanged. The constructor KIND is exempt at the fact layer
     * (annotated-only arms; K119).
     */
    static boolean memberGatewayAllows(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String owner,
        java.util.Set<String> promotedTypes,
        boolean anonymousPosition) {
      if (framework != AnalysisContext.Framework.QUARKUS) {
        return true;
      }
      // #238 seed S5 (K134), hoisted above ALL three admission arms:
      // anonymous injection positions report owner "unknown", which
      // collides with a REAL default-package class named unknown
      // (promotion entry, top-level file-typeName equality, nested
      // name resolution all matched the sentinel and fabricated
      // quarkus:injection:unknown#... attributions). An anonymous
      // class is never a bean, so the decline is ArC-faithful; the
      // probe is DECLARATION-START-NORMALIZED like the owner it
      // protects (a raw method.start() can anchor on a preceding
      // anonymous body's closing brace and false-positive a real
      // member of a real bean). Mint-side siblings (the entrypoint
      // bean-evidence and witnessedFor lookups admitting an
      // anonymous-body @Observes when a real unknown is promoted) are
      // a different pipeline and a recorded #243-class residual, not
      // silently skipped.
      if (anonymousPosition) {
        return false;
      }
      // #238 seed S5 (K128): an auto-add-scope PROMOTED type
      // (scheduler- or ConsumeEvent-auto-promoted, whether top-level
      // or nested) is a real Arc bean whose @Inject members are real
      // injections — admitted BEFORE the top-level/nested split (the
      // same evidence at both positions; a partial fix would be the
      // AGENTS weakness-disposition violation). The promotions are
      // computed ONCE per model build (BoundedFrameworkModel), never
      // here (O(points×files)).
      if (promotedTypes.contains(owner)) {
        return true;
      }
      if (owner.equals(file.typeName())) {
        // #238 seed S5 (K118): with the Quarkus file pre-gate
        // removed, the top-level member's eligibility is enforced
        // HERE (candidacy ∨ @Path, the exact componentOrPath
        // decision) instead of trusting the absent pre-gate — K118's
        // outer-decline half rides this arm, and mv11 proved it.
        return componentOrPath(scanner, framework, file);
      }
      if (FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
          scanner, file, owner)) {
        return true;
      }
      // #238 seed S5 (K121): a NESTED declaration annotated only
      // with @Path is a Quarkus REST resource — a real bean whose
      // @Inject members are real injections the pre-S5 file-level
      // @Path disjunct kept. The shape exclusions stand
      // (abstract/local/vetoed/non-static via isArcBeanClassShape);
      // the block is F1-masked before the hasAnnotation check so a
      // nested @Wrapper(@Path("/unused")) VALUE does not match (only
      // paren interiors are blanked — a direct @Path("/nested") keeps
      // its name token), and the file-level arm carries the SAME
      // chain (K127h: the file-level twin declines too).
      return FrameworkEntrypointScanning.isArcBeanClassShape(
              scanner, file, owner)
          && scanner.hasAnnotation(
              // comments FIRST, then literals, then the mask (the
              // full discipline — a two-literal shape no longer
              // blanks the real @Path; K127/K124b).
              SourceMetadataScanner.maskAnnotationArguments(
                  SourceMetadataScanner.maskStringLiterals(
                      SourceMetadataScanner.stripComments(
                          FrameworkEntrypointScanning.declaringTypeAnnotationBlock(
                              scanner, file, owner)))),
              "Path");
    }

    private static List<InjectionPoint> fieldInjectionPoints(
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
            qualifierAbstention(families,
                JavacAbstentionEvidence.memberIdentity(
                    owner, matcher.group(4), -1))));
      }
      return result;
    }

    private static List<InjectionPoint> methodInjectionPoints(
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
        InjectionSite site = new InjectionSite(file, owner, method.name(), "method");
        ParametersOutcome outcome = injectionParameters(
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
          JavacAbstentionEvidence memberAbstention = qualifierAbstention(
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

    /** One injection member site for index correlation. */
    private record InjectionSite(
        SourceFile file, String owner, String memberName, String kind) {}

    /** Injection parameters plus any parameter-site qualifier decline. */
    private record ParametersOutcome(
        List<Parameter> parameters, JavacAbstentionEvidence abstention) {

      static ParametersOutcome textual(List<Parameter> parameters) {
        return new ParametersOutcome(parameters, JavacAbstentionEvidence.NONE);
      }
    }

    /**
     * The evidence for one declined qualifier site (issue #197 slice 1):
     * the seam's {@code Optional.empty()} is the authoritative decline;
     * the caller fails closed instead of re-guessing textually.
     */
    private static JavacAbstentionEvidence qualifierAbstention(
        Optional<List<String>> families, String member) {
      return families.isPresent()
          ? JavacAbstentionEvidence.NONE
          : new JavacAbstentionEvidence(
              "qualifier_mirror_unattributed", member, List.of());
    }

    /** Parses injection parameters, repairing qualifiers from the index. */
    private static ParametersOutcome injectionParameters(
        SourceMetadataScanner scanner,
        JavacFrameworkAnnotations javac,
        AnalysisContext.Framework framework,
        InjectionSite site,
        String rawParameters,
        boolean allowIndex) {
      List<Parameter> textual =
          scanner.parameters(framework, site.file(), rawParameters);
      if (textual.isEmpty() || !allowIndex) {
        return ParametersOutcome.textual(textual);
      }
      boolean spring = framework == AnalysisContext.Framework.SPRING_BOOT;
      List<String> raws = SourceMetadataScanner.splitArguments(rawParameters.trim());
      Optional<List<List<JavacSourceSymbolIndex.AnnotationInfo>>> perParameter =
          javac.parameterAnnotations(
              site.owner(), site.memberName(), site.kind(),
              JavacFrameworkAnnotations.parameterArity(rawParameters), textual.size());
      if (perParameter.isEmpty() || raws.size() != textual.size()) {
        return ParametersOutcome.textual(textual);
      }
      List<Parameter> result = new ArrayList<>();
      // Issue #209 rider (RESOLUTION-197 finding 2): the aggregated
      // identity carries EVERY declined parameter index — two declined
      // parameters of one member are distinguishable
      // (owner#name(arity)[0,1]); member-level sites keep the plain
      // spelling (one site per member).
      List<Integer> declinedIndexes = new ArrayList<>();
      for (int index = 0; index < textual.size(); index++) {
        Parameter parameter = textual.get(index);
        String raw = raws.get(index);
        // Issue #197 slice 1: a parameter-site decline is authoritative
        // (no textual re-guess) and aggregates onto the enclosing point
        // (plan review round 1, finding 1) — an uncapped empty requested
        // set would RELAX Spring matching.
        Optional<List<String>> families = JavacFrameworkQualifierFamilies
            .qualifiers(site.file(), raw, perParameter.orElseThrow().get(index), spring);
        if (families.isEmpty()) {
          declinedIndexes.add(index);
        }
        result.add(new Parameter(
            parameter.type(), parameter.name(), families.orElse(List.of())));
      }
      JavacAbstentionEvidence abstention = JavacAbstentionEvidence.NONE;
      if (!declinedIndexes.isEmpty()) {
        String indexes = declinedIndexes.stream()
            .map(String::valueOf)
            .collect(java.util.stream.Collectors.joining(","));
        abstention = qualifierAbstention(Optional.empty(),
            JavacAbstentionEvidence.memberIdentity(
                site.owner(), site.memberName(), textual.size()) + "[" + indexes + "]");
      }
      return new ParametersOutcome(List.copyOf(result), abstention);
    }

    /** One constructor site; package-private for the shape seam's guard. */
    record ConstructorInfo(String annotations, String parameters, int start) {}

    /** Memoized constructor sites per file (review round 1, finding 4). */
    private static final Map<SourceFile, List<ConstructorInfo>> CONSTRUCTOR_SITES =
        java.util.Collections.synchronizedMap(
            new java.util.WeakHashMap<>());

    /**
     * The constructor sites of one file through the ONE extraction rule
     * (issue #61): the injection extractor and the shape seam's
     * phantom-site guard share this implementation so the counts they
     * compare can never drift. Memoized per file — the seam recomputes the
     * guard per injection parameter.
     */
    static List<ConstructorInfo> constructorInfos(
        SourceMetadataScanner scanner, SourceFile file) {
      List<ConstructorInfo> cached = CONSTRUCTOR_SITES.get(file);
      if (cached != null) {
        return cached;
      }
      Pattern constructor = Pattern.compile(
          "(?s)((?:(?:@[A-Za-z_][\\w.]*(?:\\([^)]*\\))?\\s*)*))"
              + "(?:public|protected|private)?\\s*"
              + Pattern.quote(file.simpleTypeName())
              + "\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[^\\{]+)?\\s*\\{");
      String maskedSource = scanner.maskAnnotationArguments(file.structuralSource());
      Matcher matcher = constructor.matcher(maskedSource);
      List<ConstructorInfo> constructors = new ArrayList<>();
      while (matcher.find()) {
        constructors.add(new ConstructorInfo(
            file.source().substring(matcher.start(1), matcher.end(1)),
            file.source().substring(matcher.start(2), matcher.end(2)),
            matcher.start()));
      }
      List<ConstructorInfo> frozen = List.copyOf(constructors);
      CONSTRUCTOR_SITES.put(file, frozen);
      return frozen;
    }

}
