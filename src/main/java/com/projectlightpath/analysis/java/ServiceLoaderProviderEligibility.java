package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Issue #87: whether a provider named by a ServiceLoader descriptor can
 * actually be instantiated by {@code java.util.ServiceLoader}.
 *
 * <p>The model answers in one of four states. {@code ELIGIBLE}: the provider
 * is proven to be an accessible, concrete class with a public no-arg
 * constructor in the REFLECTION domain (JLS 8.8.9 default-constructor
 * access, 8.9.2 enum-constructor privacy, 8.10.4.2 record-canonical access,
 * 8.10.3 the canonical component vector, 13.1 synthetic members).
 * {@code INELIGIBLE}: the provider is proven NOT instantiable — the only
 * state that downgrades certainty, and never promotes. {@code ABSENT} and
 * {@code UNKNOWN}: the analyzed classpath is provably partial by design
 * (selected resource trees, WAR-contained and MR-JAR-versioned providers),
 * so a provider that cannot be located or read is recorded as evidence
 * without a downgrade — over-abstention is the defect class this issue
 * exists to remove.
 *
 * <p>This class owns the entry point and the source (javac index) arm; the
 * dependency (classfile) arm lives in {@link ServiceLoaderProviderClassfile}.
 */
final class ServiceLoaderProviderEligibility {
  private ServiceLoaderProviderEligibility() {}

  record Eligibility(String status, String reason, String basis) {
    static final String ELIGIBLE = "eligible";
    static final String INELIGIBLE = "ineligible";
    static final String ABSENT = "absent";
    static final String UNKNOWN = "unknown";
  }

  record ConstructorShape(String access, List<String> reflectionParameters) {}

  record SourceShape(
      String declarationKind,
      boolean publicType,
      boolean abstractType,
      String nestingKind,
      boolean staticType,
      List<ConstructorShape> constructors) {}

  /** The member-access spellings a zero-arg constructor may carry and still instantiate. */
  private static final List<String> ELIGIBLE_CONSTRUCTOR_ACCESS = List.of("public", "package");

  /**
   * Resolves one provider by binary name. Source arm first (javac index),
   * then the dependency (classfile) arm. Never throws: every unreadable
   * input degrades to UNKNOWN.
   */
  static Eligibility eligibility(AnalysisContext context, String provider) {
    Objects.requireNonNull(context, "analysis context");
    if (provider == null || provider.isBlank()) {
      return unknown("provider_unnamed");
    }
    Eligibility indexed = fromIndexMatches(indexMatches(context, provider));
    if (indexed != null) {
      return indexed;
    }
    return ServiceLoaderProviderClassfile.eligibility(context, provider);
  }

  private static List<JavacSourceSymbolIndex.TypeInfo> indexMatches(
      AnalysisContext context, String provider) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return List.of();
    }
    Optional<JavacSourceSymbolIndex> index = JavacSourceSymbolIndex.of(context);
    return index.map(value -> value.type(provider)).orElse(List.of());
  }

  /**
   * The source arm's selection step: null when the provider is not
   * source-visible (fall through to the classfile arm), UNKNOWN when the
   * index cannot prove the shape.
   */
  static Eligibility fromIndexMatches(List<JavacSourceSymbolIndex.TypeInfo> matches) {
    if (matches == null || matches.isEmpty()) {
      return null;
    }
    if (matches.size() > 1) {
      return unknown("ambiguous_index");
    }
    JavacSourceSymbolIndex.TypeInfo type = matches.get(0);
    if (type.shape().errorType() || type.shape().duplicateBinaryName()) {
      return unknown("ambiguous_index");
    }
    Eligibility source = fromSourceShape(shapeOf(type));
    return new Eligibility(source.status(), source.reason(), "source");
  }

  private static SourceShape shapeOf(JavacSourceSymbolIndex.TypeInfo type) {
    List<ConstructorShape> constructors = type.members().stream()
        .filter(member -> "constructor".equals(member.kind()))
        .map(member -> new ConstructorShape(
            member.access(),
            JavacReflectionConstructors.reflectionParameters(member, type, true)))
        .toList();
    return new SourceShape(
        type.shape().declarationKind(),
        type.shape().publicType(),
        type.shape().abstractType(),
        type.nestingKind(),
        type.shape().staticType(),
        constructors);
  }

  /** The JLS service-provider constructor test for one source-visible shape. */
  static Eligibility fromSourceShape(SourceShape shape) {
    Eligibility shapeVerdict = shapeVerdict(shape);
    if (shapeVerdict != null) {
      return shapeVerdict;
    }
    if (zeroArgConstructorAccess(shape) == null) {
      return ineligible("no_accessible_noarg_ctor");
    }
    return eligible();
  }

  /**
   * The kind/access/nesting verdicts that need no constructor inspection,
   * or null when the constructor test decides.
   */
  private static Eligibility shapeVerdict(SourceShape shape) {
    if ("LOCAL".equals(shape.nestingKind()) || "ANONYMOUS".equals(shape.nestingKind())) {
      // Same fail-closed precedent as JavacReflectionConstructors: a
      // local/anonymous owner's synthetic constructor parameters cannot be
      // derived from the nesting kind.
      return unknown("nesting_unprovable");
    }
    if ("interface".equals(shape.declarationKind())
        || "annotation_type".equals(shape.declarationKind())) {
      return ineligible("interface_provider");
    }
    if ("enum".equals(shape.declarationKind())) {
      return ineligible("enum_provider");
    }
    if (shape.abstractType()) {
      return ineligible("abstract_provider");
    }
    if (!shape.publicType()) {
      // ServiceLoader instantiates classpath providers reflectively from
      // java.util without setAccessible (verified against the JDK's
      // ServiceLoader.getConstructor), so an inaccessible declaring class
      // fails even with a public constructor.
      return ineligible("class_not_accessible");
    }
    if ("MEMBER".equals(shape.nestingKind()) && !shape.staticType()) {
      return ineligible("non_static_inner_provider");
    }
    return null;
  }

  /**
   * The best zero-arg constructor access that can still instantiate, or
   * null when there is none. A package-level zero-arg constructor is
   * treated as public: it is either the JLS-implicit default constructor of
   * this public class (public by 8.8.9, including a record's implicit
   * canonical by 8.10.4.2 — javac reports both unmodified) or an explicit
   * package-private one — index-indistinguishable, and treating it
   * eligible keeps today's behavior (the safe direction).
   */
  private static String zeroArgConstructorAccess(SourceShape shape) {
    return shape.constructors().stream()
        .filter(constructor -> constructor.reflectionParameters().isEmpty())
        .map(ConstructorShape::access)
        .filter(ELIGIBLE_CONSTRUCTOR_ACCESS::contains)
        .findFirst()
        .orElse(null);
  }

  /** True when the eligibility verdict must block a would-be-unique promotion. */
  static boolean blocksPromotion(Eligibility eligibility) {
    return eligibility != null && Eligibility.INELIGIBLE.equals(eligibility.status());
  }

  /**
   * Issue #87 evidence attributes — visibility-only (the #62/#76 channel),
   * never scan.diagnostics() (whose blast radius is scan-global).
   */
  static void evidenceAttributes(Map<String, String> attributes, Eligibility eligibility) {
    if (eligibility == null) {
      return;
    }
    attributes.put("providerEligibility", eligibility.status());
    if (eligibility.reason() != null) {
      attributes.put("providerEligibilityReason", eligibility.reason());
    }
    if (eligibility.basis() != null) {
      attributes.put("providerEligibilityBasis", eligibility.basis());
    }
  }

  /**
   * The eligibility limitation sentence, APPENDED after the existing
   * first-match-wins chain — one limitation string, composed exactly, with
   * the plan-pinned "; additionally, " separator. The base is never null
   * here: an INELIGIBLE verdict forces unique=false, so the caller's
   * first-match-wins chain always produced a sentence.
   */
  static String appendLimitation(
      String base, Eligibility eligibility, java.util.Set<String> providers) {
    if (!blocksPromotion(eligibility)) {
      return base;
    }
    String provider = providers.iterator().next();
    String sentence = "ServiceLoader provider " + provider
        + " cannot be instantiated by ServiceLoader (" + eligibility.reason() + ").";
    return base + "; additionally, " + sentence;
  }

  private static Eligibility eligible() {
    return new Eligibility(Eligibility.ELIGIBLE, null, null);
  }

  static Eligibility ineligible(String reason) {
    return new Eligibility(Eligibility.INELIGIBLE, reason, null);
  }

  static Eligibility unknown(String reason) {
    return new Eligibility(Eligibility.UNKNOWN, reason, null);
  }
}
