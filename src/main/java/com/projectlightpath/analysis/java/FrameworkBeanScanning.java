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

/**
 * Responsibility layer for bounded framework source scanning.
 *
 * <p>PMD GodClass receipt (#280 R15 T3, suppressed at class level —
 * the InheritedInjectionKeys suppression precedent): the metric
 * reads WMC=75 / TCC=0% — the TCC term is the STATELESS-UTILITY
 * artifact (every method is a pure static function; there is no
 * shared field state for method pairs to cohere around), and the
 * WMC term counts the branch inventory of the producer-evidence
 * walk's deliberately complete shadow arbitration (the
 * spelling-scoped conjunct family: inherited-member, same-package,
 * static-import, foreign single-type, the spaced admit, and the
 * R15 T3 occurrence short-circuit). Extracting the arms to sibling
 * classes would only relocate the same branch inventory (the
 * extractions this class already received moved the SEPARABLE
 * concerns; the arbitration is one decision domain).
 */
@SuppressWarnings({"PMD.GodClass"})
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
          ? scanner.cdiProducerAnnotation(
              file, scanner.ownerTypeFor(file, method), method.annotationBlock())
          : scanner.springBeanAnnotation(file, method.annotationBlock());
    }

    /**
     * #243 item 2 (C7vvC): the PRODUCER-EVIDENCE OWNER set for the
     * injection member gate — the position-resolved owners ({@code
     * scanner.ownerTypeFor}, the #77 renderer the gate's callers
     * share) of every INSTANCE {@code @Produces} declaration that
     * survives the producer walk's anonymous gate. ArC 3.40.1
     * {@code BeanDeployment.findBeans} registers a producer-declaring
     * class with NO bean-defining annotation AS {@code @Dependent}
     * ("Producer method found but %s has no bean defining annotation
     * - using @Dependent", receipt in PLAN-243 §1 item 2), so such
     * an owner's {@code @Inject} members are real injections. Keyed
     * on the DECLARING owner, never the candidateId ({@code
     * factOwner} names the file-TOP-LEVEL for every non-implicit
     * file — a candidateId key would admit the outer type's own
     * members, the r2-review outer-never-admitted defect). Top-level
     * producers land in the set harmlessly: the gate's top-level arm
     * returns before the producer arm, so the top-level
     * producer-declaring half stays DECLINED — a documented
     * residual, this issue's scope is the NESTED shape. Producers
     * are NOT inherited (ArC) — the set names declaring types only.
     * Computed ONCE per model build (the promotionsFor precedent).
     */
    static java.util.Set<String> producerEvidenceOwners(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      if (framework != AnalysisContext.Framework.QUARKUS) {
        return java.util.Set.of();
      }
      java.util.Set<String> owners = new java.util.HashSet<>();
      for (SourceFile file : scanner.files()) {
        for (MethodInfo method : SourceMetadataScanner.methods(file)) {
          if (SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                  file, SourceMetadataScanner.declarationStart(file, method.start()))
              != null) {
            continue;
          }
          // CodeRabbit round-1 CR-1: the anonymous-range gate misses
          // GENERIC-QUALIFIED allocations — `new G<String>.I<Integer>()
          // { @Produces ... }` (the parser skips the type arguments,
          // sees a following dot, records no range) — so the walk
          // ALSO requires a named TYPE-MEMBER position before
          // recording the owner (isTypeMemberScope at the
          // anchor-skip index, the InheritedInjectionScanning gate's
          // mirror; K156).
          if (!isTypeMemberProducerPosition(file, method)) {
            continue;
          }
          if (method.returnType().isBlank()
              || SourceMetadataScanner.hasModifier(method.annotationBlock(), "static")) {
            continue;
          }
          if (isProducerOnMaskedAnnotationBlock(scanner, framework, file, method)) {
            owners.add(scanner.ownerTypeFor(file, method));
          }
        }
      }
      return java.util.Set.copyOf(owners);
    }

    /**
     * The producer walk's type-member position gate (CodeRabbit
     * round-1 CR-1): the evidence owner is recorded only when the
     * producer declaration sits at its innermost owning type's body
     * brace depth — the anchor-skip index mirrors the witness
     * channel's gate (a METHOD match anchored at the type body's
     * '{' gates one char past the anchor). Reads the literal-masked
     * source, the TextLayer13 precedent.
     */
    private static boolean isTypeMemberProducerPosition(
        SourceFile file, MethodInfo method) {
      String source = file.source();
      int gateIndex = method.start();
      if (gateIndex < source.length()
          && "{};".indexOf(source.charAt(gateIndex)) >= 0) {
        gateIndex++;
      }
      return SourceMetadataScannerTextLayer13.isTypeMemberScope(
          file, SourceMetadataScannerFileExtracts.of(file).literalMaskedSource(),
          gateIndex);
    }

    /**
     * The producer-evidence check with annotation ARGUMENTS masked
     * (CodeRabbit round-1 CR-2): {@code @Wrap(@Produces.class)} —
     * a nested annotation VALUE must not count as a producer
     * declaration; the occurrence scan sees the nested value when
     * the block carries raw argument interiors. The F1 chain (the
     * full K-series discipline) blanks paren interiors, so the
     * direct {@code @Produces} keeps its name token while the
     * nested VALUE is blanked. The candidate-walk's own isProducer
     * keeps its PRE-EXISTING behavior (that overmatch is the #246
     * seam's — reply-with-issue-link scope).
     */
    private static boolean isProducerOnMaskedAnnotationBlock(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework,
        SourceFile file, MethodInfo method) {
      String maskedBlock = SourceMetadataScanner.maskAnnotationArguments(
          SourceMetadataScanner.maskStringLiterals(
              SourceMetadataScanner.stripComments(method.annotationBlock())));
      if (framework != AnalysisContext.Framework.QUARKUS) {
        return scanner.springBeanAnnotation(file, maskedBlock);
      }
      // CodeRabbit round-4 4905615059 (CRITICAL, compile-level): the
      // #247-merged cdiProducerAnnotation overload requires the
      // DECLARING OWNER as its second argument — this two-arg call
      // (written against the pre-#247 signature) broke compilation of
      // the whole lane. The owner-scoped overload ALSO carries the
      // #246 item B member-shadow discipline
      // (memberTypeShadowsImportFor(file, "Produces", ownerTypeName)),
      // which delivers bot 4904313839's fix (the K133/K90 class) for
      // this producer-EVIDENCE walk — the K182 cell pins it.
      // CR3 §1.4 (4906532044, K190) + §5.4(a) (round-7 4907176327 +
      // implrev-11): the inherited-member and same-package shadows
      // compose as ONE spelling-scoped SIMPLE-admit arbitration in
      // this walk's own admit decision (never inside the shared
      // cdiProducerAnnotation — the shared overload also serves the
      // candidate walk's isProducer, whose pre-existing overmatch is
      // explicitly #246 scope, the placement constraint the plan
      // review enforced). SPELLING-SCOPED (the §5.4(a) operational
      // form): the shadow conjuncts fire only when the block's
      // admitting occurrence is the SIMPLE spelling — the block
      // carries NO qualified-canonical Produces occurrence. A
      // qualified canonical occurrence always names its annotation
      // (JLS 6.4.1 binds simple names only) and stays immune to
      // every simple-name shadow (K190's Qualified control, which
      // now EXTENDS the shadow base — an unscoped conjunct would
      // lose that genuine producer).
      String owner = scanner.ownerTypeFor(file, method);
      // #280 R15 T3 (4935586401 — the occurrence SHORT-CIRCUIT, perf):
      // the occurrence scan is REUSED — a block with NO @Produces
      // occurrence returns false BEFORE the import/namesake walks
      // (the bot's cost model: a CDI-wildcard file ran the
      // same-package namesake scan for every eligible instance
      // method), and a QUALIFIED-CANONICAL occurrence returns true
      // (immune to every shadow conjunct through the
      // !qualifiedCanonicalProduces envelope below — the identity
      // walked empty on the tree and receipted by the K230 probe
      // cell run pre/post: empty → false either way via
      // cdiProducerAnnotation's anyMatch on the SAME occurrence set
      // and spacedWildcardProducerAdmits's own simple-occurrence
      // gate; qualified-canonical → true either way via
      // cdiProducerAnnotation's FQN disjunct). Import and shadow
      // arbitration runs ONLY for a simple @Produces occurrence.
      java.util.List<SourceMetadataScannerState.AnnotationOccurrence>
          producesOccurrences =
              SourceMetadataScanner.annotationOccurrences(maskedBlock, "Produces");
      if (producesOccurrences.isEmpty()) {
        return false;
      }
      boolean qualifiedCanonicalProduces = producesOccurrences.stream()
          .anyMatch(occurrence -> occurrence.source().contains(".")
              && SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS.contains(
                  SourceMetadataScanner.annotationType(occurrence.source())));
      if (qualifiedCanonicalProduces) {
        return true;
      }
      // CR3 §5.8 (round-7 implrev-3, K198 — the K191 clause-(d)
      // arbitration transposed to Produces): a SAME-PACKAGE TOP-LEVEL
      // @interface Produces in another compilation unit binds the
      // simple spelling per JLS 6.5.5 (same-package beats on-demand),
      // so the conjunct fires only when the WILDCARD is the admitting
      // import path — a single-type jakarta import beats same-package
      // per JLS 6.4.1 and keeps admitting through
      // importsCdiProducer's structure; a foreign single-type
      // .Produces import declines the producer outright. The
      // wildcard test is walk-LOCAL and WHITESPACE-TOLERANT
      // (§5.5(c): 'import jakarta . enterprise . inject . * ;' is
      // equivalent Java, JLS 7.5.2 — the shared importsCdiProducer
      // regex would miss it, #246 receipt). The same-package decline
      // is the samePackageTopLevelInject precedent's boolean form —
      // never the private Optional-returning samePackageTypeName,
      // whose ambiguity-abstention semantics are the wrong contract.
      boolean samePackageShadow =
          wildcardIsAdmittingProducerImport(file)
              && InheritedInjectionKeys.samePackageTopLevelTypeNamesake(
                  scanner, file, owner, "Produces");
      // CR3 §8.3 (round-8, 4907557134): the STATIC-IMPORT conjunct
      // folds into the SAME spelling-scoped simple-admit
      // disjunction — a single-static-import of a FOREIGN Produces
      // (`import static other.Holder.Produces;`, JLS 6.4.1/7.5.3)
      // BEATS the on-demand import for the simple spelling, so the
      // producer evidence declines. WILDCARD-path-gated (ROUND-9
      // §11.2's citation correction: a single-TYPE canonical
      // Produces import beside a single-static import of the same
      // simple name is a COMPILE CONFLICT — javac "a type with the
      // same simple name is already defined by the
      // single-type-import", probe-verified — never JLS 6.4.1
      // shadowing; for every LEGAL input the gate's operative
      // behavior is unchanged: the single-type import binds the
      // simple spelling and keeps admitting, a foreign single-type
      // declines outright — both suppress the conjunct through
      // wildcardIsAdmittingProducerImport). NEVER
      // a whole-admit conjunct (unscoped it would lose a genuine
      // QUALIFIED producer through the unguarded canonical
      // disjunct, the twice-fixed class §5.4(a)/§5.8 REV 3).
      // ROUND-9 §11.3 (4914576232): the shared helper resolves the
      // imported member's NAMESPACE first — a static import of a
      // FIELD named Produces (JLS 6.4.2, a different namespace)
      // never shadows (K206).
      boolean staticImportShadow =
          wildcardIsAdmittingProducerImport(file)
              && InheritedInjectionKeys.staticImportShadowsSimpleName(
                  scanner, file, "Produces",
                  SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS);
      // Round-8 implrev finding 1 (the MIXED-SPACING cell, K201x): a
      // FOREIGN single-type .Produces import of ANY spelling binds the
      // simple spelling per JLS 6.4.1 and must decline the walk's
      // simple admit. The shared importsCdiProducer's explicitOther
      // arm reads only the COMPACT spelling (#246 receipt, §5.5(c)),
      // so the SPACED form disarmed that decline AND every
      // wildcard-gated walk gate (wildcardIsAdmittingProducerImport
      // returned false) while the compact wildcard kept admitting
      // through the shared cdiWildcard arm — the false-evidence
      // vector, probe-verified legal Java. Walk-LOCAL,
      // WHITESPACE-TOLERANT (the §5.5(b) singleTypeInjectImportPresent
      // tolerance transposed to Produces), NOT wildcard-gated (the
      // single-type import binds the simple name regardless of the
      // wildcard), spelling-scoped by the !qualifiedCanonicalProduces
      // envelope above.
      boolean foreignSingleTypeImport =
          foreignSingleTypeProducesImportPresent(file);
      boolean declinedByShadow = !qualifiedCanonicalProduces
          && (InheritedSuperclassResolution
                  .inheritedMemberTypeShadowsImportIncludingSelf(
                      scanner, file, "Produces", owner)
              || samePackageShadow
              || staticImportShadow
              || foreignSingleTypeImport);
      boolean compactAdmit = !declinedByShadow
          && scanner.cdiProducerAnnotation(file, owner, maskedBlock);
      // CR3 §8.2 (round-8, 4907557123): the walk-local SPACED admit
      // arm — the shadow DECLINE read the spaced spelling since
      // §5.8, but the final ADMIT still read the compact spelling
      // through the shared cdiProducerAnnotation/importsCdiProducer
      // seams, so a spaced
      // `import jakarta . enterprise . inject . * ;` file LOST its
      // genuine producer evidence. The arm enumerates EVERY
      // conjunct the compact admit's arbitration carries (never a
      // bare spaced disjunct that would bypass the same-CU shadows
      // and re-open the K190/K143 false-evidence class); the shared
      // seams stay untouched (the #246 receipts, §5.5(c)/(d)/(e) —
      // the plan review adjudicated the bot's shared-seam widening
      // prompt to the walk-local form).
      boolean spacedAdmit = !compactAdmit
          && spacedWildcardProducerAdmits(scanner, file, owner, maskedBlock);
      return compactAdmit || spacedAdmit;
    }

    /**
     * CR3 §8.2 (round-8, 4907557123): the walk-local SPACED admit
     * arm — true only when EVERY conjunct the compact admit's
     * arbitration carries holds under the whitespace-tolerant
     * reading. ROUND 9 (§11.2, 4914576207): the arm now admits on
     * EITHER import path — the WILDCARD-ONLY path (the round-8
     * five-shadow conjunct set) or the CANONICAL SINGLE-TYPE path
     * (any spelling; the shadows that beat a single-type import per
     * JLS 6.4.1 — member, same-CU top-level, inherited — SKIPPING
     * the same-package and single-static shadows the import's
     * binding supersedes, the §11.2 citation record). A FOREIGN
     * single-type import of any spelling declines both paths.
     * Walk-LOCAL by construction: the shared seams keep serving
     * the candidate walk unchanged (#246 scope, the K190 placement
     * discipline).
     */
    private static boolean spacedWildcardProducerAdmits(
        SourceMetadataScanner scanner, SourceFile file, String owner,
        String maskedBlock) {
      // CR3 §11.2 (round-9, 4914576207): the arm now admits on
      // EITHER import path — (i) the WILDCARD-ONLY path (no
      // single-type Produces import at all, the round-8 behavior
      // with its five-shadow conjunct set) or (ii) the CANONICAL
      // SINGLE-TYPE path (any spelling): a canonical single-type
      // import BINDS the simple spelling to the same canonical
      // annotation (JLS 6.4.1) and must not negate the wildcard's
      // admission — pre-fix wildcardIsAdmittingProducerImport
      // returned false on ANY single-type import including the
      // canonical one, and the compact seams missed both SPACED
      // spellings, so the genuine producer was LOST either way
      // (K205; the receipted round-8 implrev-7 residual, closed).
      // The single-type path carries the shadows that BEAT a
      // single-type import per JLS 6.4.1 (member, same-CU
      // top-level, inherited) and SKIPS the same-package and
      // single-static shadows (a same-package namesake or a
      // single-static import beside a single-type import of the
      // same simple name is a COMPILE CONFLICT or loses the
      // precedence — the §11.2 citation record; the shadows cannot
      // rebind the binding the import already owns). A FOREIGN
      // single-type import of ANY spelling declines both paths
      // (foreignSingleTypeProducesImportPresent, pinned by K201x).
      // Walk-LOCAL by construction: the shared seams keep serving
      // the candidate walk unchanged (#246 scope, the K190
      // placement discipline).
      boolean wildcardPresent = cdiWildcardImportPresent(file);
      boolean canonicalSingleType = canonicalSingleTypeProducesImportPresent(file);
      if (!wildcardPresent && !canonicalSingleType) {
        return false;
      }
      if (foreignSingleTypeProducesImportPresent(file)) {
        return false;
      }
      boolean simpleOccurrence = SourceMetadataScanner.annotationOccurrences(
              maskedBlock, "Produces").stream()
          .anyMatch(occurrence -> !occurrence.source().contains("."));
      if (!simpleOccurrence) {
        return false;
      }
      if (SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
              file, "Produces", owner)
          || SourceMetadataScannerTextLayer12.cuTopLevelNamesake(file, "Produces")
          || InheritedSuperclassResolution
              .inheritedMemberTypeShadowsImportIncludingSelf(
                  scanner, file, "Produces", owner)) {
        return false;
      }
      if (canonicalSingleType) {
        // The single-type import binds the simple spelling to the
        // canonical annotation — the same-package and
        // single-static shadows cannot rebind it (the §11.2 record).
        return true;
      }
      return !InheritedInjectionKeys.samePackageTopLevelTypeNamesake(
              scanner, file, owner, "Produces")
          && !InheritedInjectionKeys.staticImportShadowsSimpleName(
              scanner, file, "Produces",
              SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS);
    }

    /**
     * CR3 §5.8: whether the WILDCARD on-demand CDI import is the
     * PRODUCER-admitting import path of the file — true only when
     * the (whitespace-tolerant) wildcard is present AND no
     * single-type Produces import exists: an explicit
     * jakarta/javax.enterprise.inject.Produces import binds the
     * simple spelling to the same canonical annotation per JLS
     * 6.4.1 (keeps admitting — through the compact path when
     * compact, and through the walk-local single-type path of
     * §11.2's spaced admit when spaced, K205/K205s), and a foreign
     * single-type .Produces import declines the producer outright
     * (importsCdiProducer's explicitOther arm) — in both cases the
     * wildcard is NOT the admitting path. Walk-LOCAL: the shared
     * importsCdiProducer keeps serving the candidate walk unchanged
     * (#246 scope, the K190 placement discipline). RECEIPT
     * (round-8 implrev finding 7 — SUPERSEDED by round-9 §11.2,
     * 4914576207): the former "a SPACED wildcard plus the spaced
     * canonical single-type import declines BOTH arms — the genuine
     * producer is lost either way" residual is CLOSED — the
     * walk-local spaced admit's canonical-single-type path now
     * carries that shape (K205).
     */
    private static boolean wildcardIsAdmittingProducerImport(SourceFile file) {
      boolean cdiWildcard = cdiWildcardImportPresent(file);
      if (!cdiWildcard) {
        return false;
      }
      java.util.regex.Matcher singleType = singleTypeProducesImportMatcher(file);
      boolean explicitCdi = false;
      boolean explicitOther = false;
      while (singleType.find()) {
        String imported = singleType.group(1).replaceAll("\\s+", "");
        if (SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS.contains(imported)) {
          explicitCdi = true;
        } else {
          explicitOther = true;
        }
      }
      return !explicitCdi && !explicitOther;
    }

    /**
     * CR3 §11.2 (round-9, 4914576207): the (whitespace- and
     * Unicode-tolerant) CDI WILDCARD import presence — the
     * extraction of wildcardIsAdmittingProducerImport's first
     * conjunct (behavior-identical), reused by the spaced admit's
     * two-path arbitration.
     */
    private static boolean cdiWildcardImportPresent(SourceFile file) {
      return java.util.regex.Pattern
          .compile("(?m)\\bimport\\s+(?:jakarta|javax)\\s*\\.\\s*enterprise"
              + "\\s*\\.\\s*inject\\s*\\.\\s*\\*\\s*;")
          .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource())
          .find();
    }

    /**
     * CR3 §11.2 (round-9, 4914576207): the (whitespace- and
     * Unicode-tolerant) single-type Produces import matcher —
     * composed names of the form {@code <segments>.Produces}; the
     * static-keyword form never matches (a segment must end in a
     * dot, and {@code static} never precedes one).
     */
    private static java.util.regex.Matcher singleTypeProducesImportMatcher(
        SourceFile file) {
      return java.util.regex.Pattern
          .compile("(?m)\\bimport\\s+((?:\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}]*\\s*\\.\\s*)*Produces)\\s*;")
          .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    }

    /**
     * CR3 §11.2 (round-9, 4914576207): a CANONICAL single-type
     * Produces import of ANY spelling — compact or spaced (the
     * compact extractImportedNames seam misses the spaced
     * spelling, the receipted #246 residual the walk-local
     * single-type path now closes).
     */
    private static boolean canonicalSingleTypeProducesImportPresent(SourceFile file) {
      java.util.regex.Matcher singleType = singleTypeProducesImportMatcher(file);
      while (singleType.find()) {
        if (SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS.contains(
                singleType.group(1).replaceAll("\\s+", ""))) {
          return true;
        }
      }
      return false;
    }

    /**
     * CR3 §8.2 (round-8 implrev finding 1, the mixed-spacing cell):
     * whether a FOREIGN single-type .Produces import of ANY spelling
     * exists — compact or spaced. JLS 6.4.1: the single-type import
     * binds the simple spelling away from the on-demand import, so the
     * walk's simple admit must decline; the shared
     * importsCdiProducer's explicitOther arm is COMPACT-only (#246
     * receipt §5.5(c)), so the SPACED spelling must be read
     * walk-locally (the §5.5(b) singleTypeInjectImportPresent
     * tolerance transposed to Produces). A CANONICAL single-type
     * import never fires it (those keep admitting through the compact
     * path when compact — and the SPACED canonical single-type
     * spelling now admits through the walk-local single-type path of
     * §11.2's spaced admit, K205 — the round-8 implrev-7 residual is
     * CLOSED). ANY spelling means it (review pass 2 finding 1):
     * compact, spaced, AND Unicode-identifier — the capture classes
     * read javaJavaIdentifierStart/Part, never ASCII \\w (the shared
     * seams stay ASCII; the unicode blindness there joins the #246
     * ledger — the reachable walk arms are closed walk-locally).
     */
    private static boolean foreignSingleTypeProducesImportPresent(
        SourceFile file) {
      java.util.regex.Matcher singleType = singleTypeProducesImportMatcher(file);
      while (singleType.find()) {
        String imported = singleType.group(1).replaceAll("\\s+", "");
        if (!SourceMetadataScannerState.CDI_PRODUCER_ANNOTATIONS.contains(imported)) {
          return true;
        }
      }
      return false;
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


}
