package com.projectlightpath.analysis.java;

import java.io.IOException;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.BeanCandidate;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Parameter;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Route;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for bounded framework source scanning. */
final class FrameworkBeanScanning {
  private FrameworkBeanScanning() {}

    static List<BeanCandidate> beanCandidates(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
      List<BeanCandidate> result = new ArrayList<>();
      for (SourceFile file : scanner.files()) {
        addTypeCandidate(result, scanner, framework, file, javac);
        addProducerCandidates(result, scanner, framework, file, javac);
      }
      return List.copyOf(result);
    }

    private static void addTypeCandidate(
        List<BeanCandidate> result,
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        JavacFrameworkAnnotations javac) {
      String block = file.classAnnotationBlock();
      boolean repository = framework == AnalysisContext.Framework.SPRING_BOOT
          && scanner.springRepositoryContract(file).isPresent();
      boolean bean = framework == AnalysisContext.Framework.QUARKUS
          // #238 item 3: the Quarkus candidate gate is the unified findBeans
          // predicate — a BeanCandidate for a non-candidate kind (enum,
          // abstract, interface, vetoed, local, non-static member) is a
          // fabricated bounded-model match target. Spring arm untouched
          // (repository contracts, the recorded Spring over-approximations).
          ? FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
              scanner, file, file.typeName())
          : scanner.springComponent(file) || repository;
      if (!bean) {
        return;
      }
      Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> mirrors =
          javac.typeAnnotations(file);
      // Issue #197 slice 1: the class-level qualifier decline is
      // authoritative — fail closed, no textual re-guess; the evidence
      // rides the candidate (member identity is the type, the
      // mirror_type_absent precedent).
      QualifierOutcome outcome = qualifierOutcome(framework, file, block, mirrors);
      // Issue #202 slice 2: the values declines are authoritative too
      // — fail closed per kind, evidence under the values_* family
      // (member identity is the type, the qualifierOutcome precedent).
      FrameworkConditionProfileValues.BlockValues profiles =
          FrameworkConditionProfileValues.beanValues(
              scanner, framework, mirrors, "profile",
              new FrameworkConditionProfileValues.ValuesSite(
                  file, block, file.typeName(), false, file.typeName(),
                  file.typeName()));
      FrameworkConditionProfileValues.BlockValues conditions =
          FrameworkConditionProfileValues.beanValues(
              scanner, framework, mirrors, "condition",
              new FrameworkConditionProfileValues.ValuesSite(
                  file, block, file.typeName(), false, file.typeName(),
                  file.typeName()));
      result.add(new BeanCandidate(
          file,
          scanner.contracts(file),
          repository ? "repository_interface" : scanner.beanKind(file, block, framework),
          file.typeName(),
          file.typeName(),
          outcome.qualifiers(),
          profiles.values(),
          conditions.values(),
          scanner.hasAnnotation(block, "Alternative"),
          primary(scanner, framework, file, block),
          null,
          null,
          null,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          outcome.abstention(),
          FrameworkConditionProfileValues.valuesAbstention(
              profiles, "profile_mirror_unattributed", file.typeName()),
          FrameworkConditionProfileValues.valuesAbstention(
              conditions, "condition_mirror_unattributed", file.typeName()),
          profiles.wildcard(),
          conditions.wildcard(),
          file.typeName()));
    }

    /** Qualifier families plus the decline evidence (issue #197 slice 1). */
    private record QualifierOutcome(
        List<String> qualifiers, JavacAbstentionEvidence abstention) {}

    /** The fail-closed qualifier outcome for one annotation block. */
    private static QualifierOutcome qualifierOutcome(
        AnalysisContext.Framework framework,
        SourceFile file,
        String block,
        Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> mirrors) {
      boolean quarkus = framework == AnalysisContext.Framework.QUARKUS;
      Optional<List<String>> families =
          JavacFrameworkQualifierFamilies.qualifiers(
              file, block, mirrors.orElse(List.of()), !quarkus);
      if (families.isPresent()) {
        return new QualifierOutcome(families.orElseThrow(), JavacAbstentionEvidence.NONE);
      }
      return new QualifierOutcome(List.of(), new JavacAbstentionEvidence(
          "qualifier_mirror_unattributed", file.typeName(), List.of()));
    }

    // #268: the bean-values seam (the BlockValues outcome with the
    // trust-and-mark wildcard field, the values abstention, both
    // framework arms, and the Quarkus registry-row consults) lives in
    // {@link FrameworkConditionProfileValues} — a PMD-forced,
    // behavior-identical extraction (FrameworkBeanScanning's WMC
    // crossed the GodClass threshold when the lane's Quarkus arm
    // landed; placement documented per AGENTS).

    private static boolean primary(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework,
        SourceFile file, String block) {
      return framework == AnalysisContext.Framework.QUARKUS
          ? scanner.hasAnnotation(block, "Primary")
          : scanner.canonicalSpringAnnotation(file, block, "Primary");
    }

    private static void addProducerCandidates(
        List<BeanCandidate> result,
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        JavacFrameworkAnnotations javac) {
      String block = file.classAnnotationBlock();
      for (MethodInfo method : SourceMetadataScanner.methods(file)) {
        // #238 item 4: a producer declared inside an anonymous class
        // (or an enum constant body — the anonymous range list covers
        // both) has an unnameable binary owner (Outer$1 / E$1); the
        // file-level factOwner would fabricate the top-level class as
        // the producer's owner through candidateId when an injection
        // consumer materializes the fact. The EXACT position gate the
        // proxy/route sites carry (#159 item 3): inclusive bounds are
        // load-bearing (the METHOD regex's leading token is [;{}\n], so
        // the first method inside a body starts AT the opening brace).
        // Skipping abstains the candidate (and every fact it would
        // materialize) — the safe direction.
        if (SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                file, SourceMetadataScanner.declarationStart(file, method.start()))
            != null) {
          continue;
        }
        if (isProducer(scanner, framework, file, method) && !method.returnType().isBlank()) {
          // #246 item A: the FV11-style positional gate (the route
          // precedent, FrameworkRouteScanning): a producer candidate
          // in an ANONYMOUS body is never a bean producer — the
          // declaration-START-normalized anonymous probe, because a
          // raw method.start() can anchor inside the anonymous body
          // itself. Pre-fix: implicit files minted the colliding
          // unknown#produce candidate (ownerTypeFor chain) and
          // explicit files fabricated a member candidate on the real
          // type (the GenNon#hopAnon class — both directions died at
          // round-3's k148 design); the position is anonymous either
          // way, so ONE positional gate covers both.
          if (SourceMetadataScanner.anonymousTypeContaining(
                  file, SourceMetadataScanner.declarationStart(
                      file, method.start()))
              != null) {
            continue;
          }
          result.add(producerCandidate(scanner, framework, file, block, method, javac));
        }
      }
    }

    private static boolean isProducer(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework,
        SourceFile file, MethodInfo method) {
      return framework == AnalysisContext.Framework.QUARKUS
          ? SourceMetadataScannerTextLayer12.cdiProducerAnnotation(
              scanner, file, scanner.ownerTypeFor(file, method), method.annotationBlock())
          : scanner.springBeanAnnotation(file, method.annotationBlock());
    }

    /**
     * The producer-EVIDENCE owner set of the #302 C7vvC channel: the
     * ownerTypeFor-keyed names of every type declaring an INSTANCE
     * canonical producer. ArC non-strict mode registers such a class as
     * a {@code @Dependent} bean even with NO bean-defining annotation
     * (the first-hand arc-processor 3.40.1 receipt,
     * BeanDeployment.findBeans: "Producer method found but %s has no
     * bean defining annotation - using @Dependent") — so its
     * {@code @Inject} members are real injections, and the member gate
     * admits a NESTED owner in this set. Computed ONCE per model build
     * (the promotionsFor precedent — a full files×methods pass, never
     * per point). DECLARATION-SIDE granularity: the key is the
     * method's TRUE declaring owner through the same
     * {@code ownerTypeFor} normalization {@code injection.ownerType()}
     * uses — never the outer file type (producers are non-inherited;
     * the set is keyed by the declaring class, never candidateId).
     * #340 CR1 (thread 4980952549): ArC 3.40.1's findBeans registers
     * the declaring class for a non-vetoed producer method WITHOUT
     * testing staticness — a STATIC producer ADMITS its owner (the
     * STATIC INJECTION MEMBER rejection stays at its own mint check,
     * InjectionMemberScanning — untouched). ANONYMOUS positions never
     * enter (the K112 gate pair from {@link #addProducerCandidates},
     * consulted directly). #340 CR1 (thread 4980952557): a method
     * canonically vetoed with {@code @io.quarkus.arc.VetoedProducer}
     * grants no evidence, and the owner must carry an ELIGIBLE bean
     * constructor (ArC skips NO_BEAN_CONSTRUCTOR classes BEFORE
     * producer discovery — {@link #arcConstructorEligible}).
     * The producer predicate is the SAME
     * {@link #isProducer} the candidate pass uses — never a transcribed
     * copy (the drift rule).
     */
    static java.util.Set<String> producerEvidenceOwners(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      if (framework != AnalysisContext.Framework.QUARKUS) {
        return java.util.Set.of();
      }
      java.util.Set<String> owners = new java.util.HashSet<>();
      for (SourceFile file : scanner.files()) {
        for (MethodInfo method : SourceMetadataScanner.methods(file)) {
          // The K112 anon gate pair, consulted directly (the candidate
          // pass's own expressions — the drift rule).
          if (SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                  file, SourceMetadataScanner.declarationStart(file, method.start()))
              != null
              || SourceMetadataScanner.anonymousTypeContaining(
                  file, SourceMetadataScanner.declarationStart(
                      file, method.start()))
                  != null) {
            continue;
          }
          // CodeRabbit round 1 (thread 4980952549): ArC 3.40.1's
          // non-strict discovery adds the declaring class for a
          // non-vetoed producer method WITHOUT testing staticness —
          // the static-producer exclusion here dropped an otherwise
          // eligible nested class's only admission evidence. The
          // STATIC INJECTION MEMBER rejection stays (its own mint
          // check, InjectionMemberScanning — untouched).
          // CodeRabbit round 1 (thread 4980952557): a producer
          // canonically vetoed at the METHOD level (@io.quarkus.arc
          // .VetoedProducer) grants no bean evidence — ArC excludes
          // the method before the findBeans add. The CLASS-level veto
          // is already covered by the shape gate downstream; this is
          // the method-level half, consulted on the annotation block.
          if (ArcVetoScanning.isArcVetoedProducerMethod(
                  scanner, file,
                  scanner.ownerTypeFor(file, method),
                  method.annotationBlock())) {
            continue;
          }
          if (isProducer(scanner, framework, file, method)
              && !method.returnType().isBlank()
              // #340 CR1 (thread 4980952557, the constructor half):
              // ArC skips a NO_BEAN_CONSTRUCTOR class BEFORE producer
              // discovery — such an owner grants no evidence.
              && arcConstructorEligible(
                  scanner, file, scanner.ownerTypeFor(file, method))) {
            owners.add(scanner.ownerTypeFor(file, method));
          }
        }
      }
      return java.util.Set.copyOf(owners);
    }

    private static BeanCandidate producerCandidate(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String block,
        MethodInfo method,
        JavacFrameworkAnnotations javac) {
      // Issue #191 (plan review r1 finding 1): the producer's identity
      // names its TRUE owner. For a member type of an implicit class
      // that is the implicit-class-qualified binary name
      // (Nested$Helper), derived through the same ownerTypeFor
      // normalization the correlation below applies; for every other
      // file factOwner is exactly file.typeName(), so only implicit
      // files change behavior.
      String ownerType = scanner.factOwner(file, method);
      String candidateId = ownerType + "#" + method.name() + "("
          + method.parameters().replaceAll("\\s+", " ").trim() + ")";
      String producerType = scanner.resolveReferenceType(method.returnType(), file).orElse("");
      JavacAbstentionEvidence producerTypeAbstention = JavacAbstentionEvidence.NONE;
      if (JavacSourceSymbolIndex.enabled()) {
        // Flag-on: the correlated member's canonical return type is the
        // producer bean type; a non-correlating declaration keeps textual
        // — and #62 records WHY on the candidate (never scan.diagnostics()).
        // The owner derives through the shared ownerTypeFor helper (#77):
        // the declarationStart normalization every correlation consumer
        // applies, so a member declared after a nested type correlates
        // against its true owner, not the nested type the raw extraction
        // start anchored on.
        JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
            .correlatedMethod(file, scanner.ownerTypeFor(file, method), method);
        producerType = correlation.memberOptional()
            .map(member -> member.returnType())
            .filter(returnType -> !returnType.isBlank() && !returnType.equals("void"))
            .orElse(producerType);
        producerTypeAbstention =
            correlation.abstentionOptional().orElse(JavacAbstentionEvidence.NONE);
      }
      JavacFrameworkAnnotations.MirrorLookup classMirrors =
          javac.typeAnnotationsLookup(file);
      JavacFrameworkMemberLookup.MemberLookup methodMirrors = javac.memberLookup(
          // The mirror lookup shares the #77/#90 ownerTypeFor
          // normalization: a member declared after a nested type
          // looks up its mirrors against the true owner, not the
          // nested type the raw extraction start anchored on.
          scanner.ownerTypeFor(file, method), method.name(), "method",
          JavacFrameworkAnnotations.parameterArity(method.parameters()));
      JavacAbstentionEvidence mirrorAbstention = methodMirrors.abstention()
          .or(() -> classMirrors.abstention())
          .orElse(JavacAbstentionEvidence.NONE);
      ProducerSite site = new ProducerSite(
          file, block, method, classMirrors.mirrors(),
          methodMirrors.member()
              .map(member -> Optional.of(member.annotations()))
              .orElse(Optional.empty()));
      QualifierOutcome qualifierOutcome =
          producerQualifiers(scanner, javac, framework, site);
      // Issue #202 slice 2: producer values fail closed per BLOCK — a
      // class-block conflict keeps the TYPE identity, a method-block
      // conflict is re-identified on the producer method with its
      // KNOWN arity (the producerQualifiers spelling); a clean sibling
      // block's mirror values survive the merge under the cap.
      ProducerValues profiles = producerValues(
          scanner, framework, site, "profile", "profile_mirror_unattributed");
      ProducerValues conditions = producerValues(
          scanner, framework, site, "condition", "condition_mirror_unattributed");
      return new BeanCandidate(
          file,
          Set.of(),
          "producer",
          candidateId,
          producerType,
          qualifierOutcome.qualifiers(),
          profiles.values(),
          conditions.values(),
          scanner.hasAnnotation(block, "Alternative")
              || scanner.hasAnnotation(method.annotationBlock(), "Alternative"),
          producerPrimary(scanner, framework, file, block, method),
          method.name(),
          method.returnType(),
          method.parameters(),
          producerTypeAbstention,
          mirrorAbstention,
          qualifierOutcome.abstention(),
          profiles.abstention(),
          conditions.abstention(),
          profiles.wildcard(),
          conditions.wildcard(),
          ownerType);
    }

    /** One producer-method site and its class- and method-level mirrors. */
    private record ProducerSite(
        SourceFile file,
        String classBlock,
        MethodInfo method,
        Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> classMirrors,
        Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> methodMirrors) {}

    /** Keeps a configuration class's bean name separate from its produced bean. */
    private static QualifierOutcome producerQualifiers(
        SourceMetadataScanner scanner,
        JavacFrameworkAnnotations javac,
        AnalysisContext.Framework framework,
        ProducerSite site) {
      QualifierOutcome classOutcome = qualifierOutcome(
          framework, site.file(), site.classBlock(), site.classMirrors());
      QualifierOutcome methodOutcome = qualifierOutcome(
          framework, site.file(), site.method().annotationBlock(),
          site.methodMirrors());
      List<String> factoryQualifiers = classOutcome.qualifiers().stream()
          .filter(value -> !value.startsWith("BeanName:"))
          .toList();
      // Issue #197 slice 1: a decline at either the class- or the
      // method-level block is authoritative for the producer candidate
      // (fail closed). The class-level decline keeps the TYPE identity
      // (the qualifierOutcome spelling); the method-level decline is
      // re-identified on the producer method with its KNOWN arity.
      JavacAbstentionEvidence abstention = classOutcome.abstention().present()
          ? classOutcome.abstention()
          : methodOutcome.abstention().present()
              ? new JavacAbstentionEvidence(
                  methodOutcome.abstention().code(),
                  JavacAbstentionEvidence.memberIdentity(
                      site.file().typeName(), site.method().name(),
                      JavacFrameworkAnnotations.parameterArity(
                          site.method().parameters())),
                  List.of())
              : JavacAbstentionEvidence.NONE;
      return new QualifierOutcome(
          scanner.mergeValues(factoryQualifiers, methodOutcome.qualifiers()),
          abstention);
    }

    /** One producer-kind values outcome: merged values plus evidence. */
    private record ProducerValues(
        List<String> values, JavacAbstentionEvidence abstention,
        JavacAbstentionEvidence wildcard) {}

    /**
     * The per-block producer values merge (issue #202 slice 2): the
     * fail-close is per BLOCK, the merge unions the surviving
     * contributions, and the first-present evidence keeps the
     * producerQualifiers spelling (class conflict keeps the TYPE
     * identity, method conflict is re-identified on the method).
     */
    private static ProducerValues producerValues(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        ProducerSite site,
        String kind,
        String code) {
      String methodIdentity = JavacAbstentionEvidence.memberIdentity(
          site.file().typeName(), site.method().name(),
          JavacFrameworkAnnotations.parameterArity(site.method().parameters()));
      // #268-CR F2: the VISIBILITY-ONLY wildcard marker's member
      // identity derives from the OWNER-NORMALIZED owner — the
      // producer method's true owner (ownerTypeFor), unlike the #202
      // abstention identity above, which keeps its historical
      // file.typeName() spelling (byte-identity).
      String wildcardIdentity = JavacAbstentionEvidence.memberIdentity(
          scanner.ownerTypeFor(site.file(), site.method()), site.method().name(),
          JavacFrameworkAnnotations.parameterArity(site.method().parameters()));
      FrameworkConditionProfileValues.BlockValues classValues =
          FrameworkConditionProfileValues.beanValues(
              scanner, framework, site.classMirrors(), kind,
              new FrameworkConditionProfileValues.ValuesSite(
                  site.file(), site.classBlock(), site.file().typeName(),
                  false, site.file().typeName(), site.file().typeName()));
      FrameworkConditionProfileValues.BlockValues methodValues =
          FrameworkConditionProfileValues.beanValues(
              scanner, framework, site.methodMirrors(), kind,
              new FrameworkConditionProfileValues.ValuesSite(
                  site.file(), site.method().annotationBlock(),
                  scanner.ownerTypeFor(site.file(), site.method()),
                  true, methodIdentity, wildcardIdentity));
      JavacAbstentionEvidence abstention;
      if (classValues.unattributed()) {
        abstention = new JavacAbstentionEvidence(
            code, site.file().typeName(), List.of());
      } else if (methodValues.unattributed()) {
        abstention = new JavacAbstentionEvidence(
            code,
            JavacAbstentionEvidence.memberIdentity(
                site.file().typeName(), site.method().name(),
                JavacFrameworkAnnotations.parameterArity(
                    site.method().parameters())),
            List.of());
      } else {
        abstention = JavacAbstentionEvidence.NONE;
      }
      return new ProducerValues(
          scanner.mergeValues(classValues.values(), methodValues.values()),
          abstention,
          firstPresent(classValues.wildcard(), methodValues.wildcard()));
    }

    /** The route-slot precedent: the first-present marker wins (per kind). */
    private static JavacAbstentionEvidence firstPresent(
        JavacAbstentionEvidence first, JavacAbstentionEvidence second) {
      return first.present() ? first : second;
    }

    private static boolean producerPrimary(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String block,
        MethodInfo method) {
      if (framework == AnalysisContext.Framework.QUARKUS) {
        return scanner.hasAnnotation(block, "Primary")
            || scanner.hasAnnotation(method.annotationBlock(), "Primary");
      }
      return scanner.canonicalSpringAnnotation(file, block, "Primary")
          || scanner.canonicalSpringAnnotation(file, method.annotationBlock(), "Primary");
    }

    /**
     * The ArC 3.40.1 constructor-eligibility gate for the producer-only
     * admission path (#340 CR1, thread 4980952557 — verified first-hand
     * against BeanDeployment.findBeans): a class with NO no-arg
     * constructor is skipped BEFORE producer discovery unless it has a
     * constructor annotated with {@code @Inject} or exactly one plain
     * constructor (non-strict mode). Eligible: implicit or explicit
     * no-arg constructor, ≥1 {@code @Inject} constructor, or a single
     * unannotated constructor. Constructors surface through
     * {@code methods(file)} with the declaring type's simple name (the
     * K119 method-mint exemption's identification rule); the
     * {@code @Inject} consult is the registry's canonical
     * injection-annotation check (never a transcribed copy).
     */
    static boolean arcConstructorEligible(
        SourceMetadataScanner scanner, SourceFile file, String ownerType) {
      int cut = Math.max(ownerType.lastIndexOf('$'), ownerType.lastIndexOf('.'));
      String simple = ownerType.substring(cut + 1);
      boolean noArgConstructor = false;
      boolean injectConstructor = false;
      boolean anyConstructor = false;
      int plainConstructors = 0;
      for (MethodInfo method : SourceMetadataScanner.methods(file)) {
        if (!method.name().equals(simple)
            || !scanner.ownerTypeFor(file, method).equals(ownerType)) {
          continue;
        }
        anyConstructor = true;
        if (method.parameters() == null || method.parameters().isBlank()) {
          noArgConstructor = true;
        } else if (AnnotationSurfaceRegistry.injectionAnnotationDeclared(
            scanner, file, ownerType, method.annotationBlock())) {
          injectConstructor = true;
        } else {
          plainConstructors++;
        }
      }
      // No constructor-shaped member at all: the IMPLICIT no-arg
      // constructor — eligible (the ArC hasNoArgsConstructor() arm).
      return !anyConstructor
          || noArgConstructor || injectConstructor || plainConstructors == 1;
    }


}
