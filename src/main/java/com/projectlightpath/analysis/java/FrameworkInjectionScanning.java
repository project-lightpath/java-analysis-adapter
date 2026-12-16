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
        result.addAll(InjectionMemberScanning.fieldInjectionPoints(scanner, framework, file, javac));
        result.addAll(InjectionMemberScanning.methodInjectionPoints(scanner, framework, file, javac));
      }
      return List.copyOf(result);
    }

    private static List<InjectionPoint> constructorInjectionPoints(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework, SourceFile file,
        JavacFrameworkAnnotations javac) {
      List<ConstructorInfo> constructors = constructorInfos(scanner, file);
      // #262 registry pilot: the constructor marker consults gain
      // canonical identity (the three INJECTION_MARKER rows; the
      // per-item owner is the constructor's declaring type — a pure
      // hoist of the :64 computation, behavior-neutral).
      // MERGE_FIX (#253, the #263 reconciliation): the consult is
      // composed with the #243 arbitrated wildcard/spaced fallback
      // (constructor points carry NO witness-lane arbitration
      // downstream — BoundedFrameworkModel exempts the kind — so
      // the fallback IS the final identity word here, and it is the
      // exact leg set the field/method arbiter enforces).
      boolean explicit = constructors.stream()
          .anyMatch(item -> markerDeclared(
              scanner, file, scanner.typeContaining(file, item.start()),
              item.annotations()));
      List<InjectionPoint> result = new ArrayList<>();
      for (ConstructorInfo constructorInfo : constructors) {
        String owner = scanner.typeContaining(file, constructorInfo.start());
        boolean annotated = markerDeclared(
            scanner, file, owner, constructorInfo.annotations());
        boolean selected = framework == AnalysisContext.Framework.QUARKUS
            ? annotated
            : componentOrPath(scanner, framework, file)
                && (annotated || (!explicit && constructors.size() == 1));
        if (!selected) {
          continue;
        }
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

    /**
     * MERGE_FIX (#253, the #263 reconciliation): the constructor
     * marker consult — the sibling registry's canonical-strict rows
     * (single-type imports only) composed with the #243 arbitrated
     * wildcard/spaced fallback, so the plain @Inject shapes the
     * witness-lane arbiter has admitted since round 7 keep minting
     * (k191/k194/k197/k203/k204/k205b/k206/k207). The masking
     * mirrors the arbiter's canonical chain (comments, then
     * literals, then annotation args) so a nested-VALUE or
     * literal-carried token never feeds the fallback's occurrence
     * conjunct.
     */
    private static boolean markerDeclared(
        SourceMetadataScanner scanner, SourceFile file, String owner, String annotations) {
      // PLAN-243-CR3-R13 item F: the per-marker inherited-namesake
      // gate before the disjunction (constructors bypass the witness
      // lookup entirely — the gate is their ONLY inherited defense).
      if (InheritedInjectionKeys.inheritedNamesakeBlocksMint(
          scanner, file, owner,
          SourceMetadataScanner.maskAnnotationArguments(
              SourceMetadataScanner.maskStringLiterals(
                  SourceMetadataScanner.stripComments(annotations))))){
        return false;
      }
      return AnnotationSurfaceRegistry.injectionAnnotationDeclared(file, owner, annotations)
          || InheritedInjectionKeys.arbitratedSimpleInjectAdmit(
              scanner, file, owner,
              SourceMetadataScanner.maskAnnotationArguments(
                  SourceMetadataScanner.maskStringLiterals(
                      SourceMetadataScanner.stripComments(annotations))));
    }

    /**
   * Canonical jakarta/javax.ws.rs.Path identity — the ONLY @Path set the
   * bean-gate twins admit (#259, the K81 lookalike family lifted from
   * PLAN-248-review §1 T5; PLAN-238 round 8 rigor parity: seam-wide,
   * never per-arm).
   */
  private static final java.util.Set<String> CANONICAL_PATH_ANNOTATIONS =
      java.util.Set.of("jakarta.ws.rs.Path", "javax.ws.rs.Path");

  /**
   * True when the type's own (masked) annotation header declares a REAL
   * jakarta/javax {@code @Path} — the one shared identity policy for
   * BOTH bean-gate twins (the file-level {@code componentOrPath}
   * disjunct and the {@code memberGatewayAllows} nested arm; #259).
   * The guarded {@code canonicalAnnotationOccurrences} form (#246 item
   * B): a qualified spelling always names the real annotation; a simple
   * spelling binds only an explicit canonical import the member
   * namesake guard does not shadow (header occurrence, JDK-4901280 —
   * only PROPER-ANCESTOR member namesakes shadow at the own header).
   * Residuals (decline-direction unless noted): on-demand-import
   * blindness and whitespace-qualified spellings (the canonical
   * family's shared residuals, PLAN-250 §10.3); cross-file inherited
   * member namesakes stay invisible to the same-file guard
   * (admit-direction, PLAN-246 §B / FLPATH-5124 family).
   */
  private static boolean canonicalPathDeclared(
      SourceFile file, String owner, String maskedBlock) {
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, maskedBlock, "Path", CANONICAL_PATH_ANNOTATIONS, true)
        .isEmpty();
  }

  /**
   * The unified Quarkus find-beans predicate: a bean candidate OR a
   * REST resource. The #238 item-3 rule, plus the K127h masked chain
   * and the #259 canonical identity.
   */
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
      // @Path. Since #259 the check is CANONICAL-identity (E-add-3,
      // canonicalPathDeclared): the same-package user @Path lookalike
      // (the K81 family, PLAN-248-review §1 T5) and a member namesake
      // shadowing the canonical import no longer admit — only
      // jakarta/javax.ws.rs.Path, simple-with-import or qualified.
      // The arm stays member-kind-blind (interfaces CAN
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
              || canonicalPathDeclared(
                  file,
                  file.typeName(),
                  SourceMetadataScanner.maskAnnotationArguments(
                      SourceMetadataScanner.maskStringLiterals(
                          SourceMetadataScanner.stripComments(
                              file.classAnnotationBlock()))))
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
        java.util.Set<String> producerEvidenceOwners,
        java.util.function.BooleanSupplier witnessDefensesDecline,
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
      // the block is F1-masked before the identity check so a
      // nested @Wrapper(@Path("/unused")) VALUE does not match (only
      // paren interiors are blanked — a direct @Path("/nested") keeps
      // its name token), and the file-level arm carries the SAME
      // chain (K127h) and the SAME canonical policy (one shared
      // canonicalPathDeclared, never per-arm rigor — the nested
      // decline cells K259b/c and the file-level lookalike cell
      // K259a cover it; an ordinary top-level type has no proper
      // in-file ancestor, so the header guard's decline branch at
      // the file level is reachable only for compact-file shapes).
      //
      // #243 item 2 (C7vvC): the PRODUCER-EVIDENCE arm — a
      // shape-eligible owner in the producer-evidence set (an
      // INSTANCE @Produces declarer that survived the anonymous
      // gate, FrameworkBeanScanning.producerEvidenceOwners) is an
      // ArC @Dependent bean with real injection sites. The set is
      // keyed on the DECLARING owner (never candidateId/factOwner —
      // that names the file-top-level and would admit the OUTER
      // type's own members, the r2-review outer-never-admitted
      // defect). REACHABILITY (K176's receipt, implementation-
      // review round-1 finding 4): the members of the FILE'S OWN
      // top-level typeName return at the top-level arm above, so
      // the owners that reach this arm are NESTED owners AND
      // second-or-later TOP-LEVEL types of a multi-type file
      // (owner != file.typeName() — K176's post-outer Factory
      // admits here; the FILE-TYPE-NAME producer-declaring half
      // stays declined, the residual as originally worded). ArC
      // receipt: findBeans registers the unscoped producer declarer
      // AS @Dependent; producers are not inherited (PLAN-243 §1
      // item 2).
      // CodeRabbit round-1 CR-3 + CR2 §6 (4905615057): the arm
      // carries the witness point defenses (witnessDefensesDecline,
      // the LAZY supplier — pure predicate, verdict-identical to the
      // former eager boolean, but evaluated ONLY when the cheap set
      // containment passes: the branch must not admit a STATIC or
      // phantom member the candidate arms would fabricate through
      // the #246 seam — the same @Inject static members the
      // brand-new witness arm defends against, K158). The defenses
      // gate THIS arm only — the other arms keep their pre-existing
      // behavior (the bean-owner static fabrication is the #246
      // seam's, reply-with-issue-link scope).
      // MERGE (main af2993a9, #260 E-add-3): the @Path leg adopts
      // the shared canonical policy (canonicalPathDeclared — the
      // union with the branch's producer arm; the producer arm has
      // no @Path involvement, so the canonical @Path policy does
      // not reach it).
      return FrameworkEntrypointScanning.isArcBeanClassShape(
              scanner, file, owner)
          && (canonicalPathDeclared(
                  file,
                  owner,
                  // comments FIRST, then literals, then the mask (the
                  // full discipline — a two-literal shape no longer
                  // blanks the real @Path; K127/K124b).
                  SourceMetadataScanner.maskAnnotationArguments(
                      SourceMetadataScanner.maskStringLiterals(
                          SourceMetadataScanner.stripComments(
                              FrameworkEntrypointScanning.declaringTypeAnnotationBlock(
                                  scanner, file, owner)))))
              || (producerEvidenceOwners.contains(owner)
                  && !witnessDefensesDecline.getAsBoolean()));
    }



    /** One injection member site for index correlation. */
    record InjectionSite(
        SourceFile file, String owner, String memberName, String kind) {}

    /** Injection parameters plus any parameter-site qualifier decline. */
    record ParametersOutcome(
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
    static JavacAbstentionEvidence qualifierAbstention(
        Optional<List<String>> families, String member) {
      return families.isPresent()
          ? JavacAbstentionEvidence.NONE
          : new JavacAbstentionEvidence(
              "qualifier_mirror_unattributed", member, List.of());
    }

    /** Parses injection parameters, repairing qualifiers from the index. */
    static ParametersOutcome injectionParameters(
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
      // #280 R15 T7 (4935586449): the per-segment LINEAR annotation
      // arm — the TextLayer11 arm's form, ONE shared extraction rule.
      // Probed pre-fix: a spaced qualified constructor annotation
      // (@jakarta . inject . Inject Bean(...)) broke the quoted-name
      // continuation and g1 captured an EMPTY annotation block (the
      // constructor's injection fact silently lost — the
      // incomplete-scan defect class); the fix restores g1 AND the
      // match offset (the empty-block match's start had shifted to
      // the space before the constructor name, moving the
      // ConstructorInfo offset the phantom-site guard consumes).
      Pattern constructor = Pattern.compile(
          "(?s)((?:(?:@" + SourceMetadataScannerTextLayer09.ANNOTATION_QUALIFIED_NAME + "(?:\\([^)]*\\))?\\s*)*))"
              + "(?:public|protected|private)?\\s*"
              + Pattern.quote(file.simpleTypeName())
              + "\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[^{;]+)?\\s*\\{");
      // #280 R15 (fresh-eyes round-3 finding 2, K233d): the throws tail
      // is UNIFIED with TextLayer11.extractConstructors' [^{;]+ form —
      // the former [^\\{]+ spanned `A; void bar()' into bar's brace on
      // malformed input and the two extractors disagreed on the same
      // file (the ONE-extraction-class invariant; identity on every
      // compilable shape — a throws list cannot contain ';' before '{').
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
