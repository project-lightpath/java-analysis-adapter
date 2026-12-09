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
  private static final List<String> CONDITION_ANNOTATION_NAMES = List.of(
      "Conditional", "ConditionalOnBean", "ConditionalOnMissingBean", "ConditionalOnClass",
      "ConditionalOnMissingClass", "ConditionalOnProperty", "ConditionalOnExpression");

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
          ? scanner.cdiBean(block)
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
      result.add(new BeanCandidate(
          file,
          scanner.contracts(file),
          repository ? "repository_interface" : scanner.beanKind(file, block, framework),
          file.typeName(),
          file.typeName(),
          outcome.qualifiers(),
          beanValues(scanner, javac, framework, file, block, mirrors, "profile"),
          beanValues(scanner, javac, framework, file, block, mirrors, "condition"),
          scanner.hasAnnotation(block, "Alternative"),
          primary(scanner, framework, file, block),
          null,
          null,
          null,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          outcome.abstention(),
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

    /** Extracts one bean annotation-value family, index first. */
    private static List<String> beanValues(
        SourceMetadataScanner scanner,
        JavacFrameworkAnnotations javac,
        AnalysisContext.Framework framework,
        SourceFile file,
        String block,
        Optional<List<JavacSourceSymbolIndex.AnnotationInfo>> mirrors,
        String kind) {
      boolean quarkus = framework == AnalysisContext.Framework.QUARKUS;
      return switch (kind) {
        // The "qualifier" family is not extracted here: it fails closed
        // through qualifierOutcome (issue #197 slice 1).
        case "profile" -> JavacFrameworkAnnotationValues.values(mirrors.orElse(List.of()), file, block,
                "Profile", null, !quarkus)
            .orElseGet(() -> quarkus
                ? scanner.profileValues(block)
                : scanner.profileValues(file, block));
        default -> JavacFrameworkAnnotationValues.conditionAnnotations(mirrors.orElse(List.of()), file, block,
                CONDITION_ANNOTATION_NAMES, !quarkus)
            .orElseGet(() -> quarkus
                ? scanner.conditionAnnotations(block)
                : scanner.conditionAnnotations(file, block));
      };
    }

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
        if (isProducer(scanner, framework, file, method) && !method.returnType().isBlank()) {
          result.add(producerCandidate(scanner, framework, file, block, method, javac));
        }
      }
    }

    private static boolean isProducer(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework,
        SourceFile file, MethodInfo method) {
      return framework == AnalysisContext.Framework.QUARKUS
          ? scanner.cdiProducerAnnotation(file, method.annotationBlock())
          : scanner.springBeanAnnotation(file, method.annotationBlock());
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
      return new BeanCandidate(
          file,
          Set.of(),
          "producer",
          candidateId,
          producerType,
          qualifierOutcome.qualifiers(),
          mergeAnnotationValues(scanner, javac, framework, site, "profile"),
          mergeAnnotationValues(scanner, javac, framework, site, "condition"),
          scanner.hasAnnotation(block, "Alternative")
              || scanner.hasAnnotation(method.annotationBlock(), "Alternative"),
          producerPrimary(scanner, framework, file, block, method),
          method.name(),
          method.returnType(),
          method.parameters(),
          producerTypeAbstention,
          mirrorAbstention,
          qualifierOutcome.abstention(),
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

    private static List<String> mergeAnnotationValues(
        SourceMetadataScanner scanner,
        JavacFrameworkAnnotations javac,
        AnalysisContext.Framework framework,
        ProducerSite site,
        String kind) {
      return scanner.mergeValues(
          beanValues(scanner, javac, framework, site.file(), site.classBlock(),
              site.classMirrors(), kind),
          beanValues(scanner, javac, framework, site.file(),
              site.method().annotationBlock(), site.methodMirrors(), kind));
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


}
