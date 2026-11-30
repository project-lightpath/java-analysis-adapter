package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The #71 fact-mention join (extracted from {@link AdvisoryTypeLookup}
 * for the GodClass lint boundary; behavior identical).
 *
 * <p>The resolved type is NAMED when a fact references it through its
 * caller/callee owner (after generic dialect-prefix strip and
 * owner-before-{@code #} extraction; a no-{@code #} string is its own
 * owner), through a list-valued evidence attribute element
 * (comma- or pipe-split per the known keys, with a trailing
 * {@code .class} suffix stripped), through an exact evidence attribute
 * value, or through an evidence symbol (same owner normalization).
 * NAMED is an over-approximation of reachability; NOT named is the
 * strong claim the CVE consumer relies on.
 */
final class AdvisoryFactMentions {

  /** Generic two-segment dialect prefix: {@code xxx:yyy:}. */
  private static final Pattern DIALECT_PREFIX =
      Pattern.compile("^[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:");

  /** Evidence attributes whose value is a comma-joined list. */
  private static final Set<String> COMMA_JOINED_KEYS = Set.of(
      "providerCandidates", "providers", "parameterTypes",
      "annotationNames", "conditions", "qualifiers");

  /** Evidence attributes whose value is a pipe-joined list. */
  private static final Set<String> PIPE_JOINED_KEYS = Set.of(
      "malformedProviderEntries");

  private AdvisoryFactMentions() {}

  /** The fact ids that name the resolved type, in fact iteration order. */
  static List<String> namingFactIds(
      AdvisoryTypeLookup.AdvisoryTypeAnswer answer, SemanticCallFacts facts) {
    Set<String> spellings = spellings(answer);
    List<String> basis = new ArrayList<>();
    for (SemanticCallFacts.Fact fact : allFacts(facts)) {
      if (factNamesType(fact, spellings)) {
        basis.add(fact.id());
      }
    }
    return List.copyOf(basis);
  }

  /** Every spelling of the resolved type: top-level, binary, dotted. */
  private static Set<String> spellings(
      AdvisoryTypeLookup.AdvisoryTypeAnswer answer) {
    Set<String> result = new LinkedHashSet<>();
    result.add(answer.typeName());
    if (answer.nestedTypeName() != null) {
      result.add(answer.typeName() + "$" + answer.nestedTypeName());
      result.add(answer.typeName() + "."
          + answer.nestedTypeName().replace('$', '.'));
    }
    return result;
  }

  private static boolean factNamesType(
      SemanticCallFacts.Fact fact, Set<String> spellings) {
    if (spellings.contains(ownerSegment(fact.caller()))
        || spellings.contains(ownerSegment(fact.callee()))) {
      return true;
    }
    for (SemanticCallFacts.Evidence evidence : fact.evidence()) {
      for (String symbol : evidence.symbols()) {
        if (spellings.contains(ownerSegment(symbol))) {
          return true;
        }
      }
      for (Map.Entry<String, String> attribute : evidence.attributes().entrySet()) {
        if (attributeNamesType(attribute.getKey(), attribute.getValue(), spellings)) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean attributeNamesType(
      String key, String value, Set<String> spellings) {
    if (COMMA_JOINED_KEYS.contains(key)) {
      return splitNames(value, ",", spellings);
    }
    if (PIPE_JOINED_KEYS.contains(key)) {
      return splitNames(value, "|", spellings);
    }
    return spellings.contains(value);
  }

  /** Splits one list-valued attribute, stripping a {@code .class} suffix. */
  private static boolean splitNames(
      String value, String separator, Set<String> spellings) {
    for (String element : value.split(Pattern.quote(separator))) {
      String trimmed = element.trim();
      if (trimmed.endsWith(".class")) {
        trimmed = trimmed.substring(0, trimmed.length() - ".class".length());
      }
      if (spellings.contains(trimmed)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The owner segment of one fact identity: the generic dialect prefix
   * is stripped, then the segment before the first {@code #} (a string
   * with no {@code #} — e.g. a reflection class-target callee — is its
   * own whole owner segment).
   */
  private static String ownerSegment(String identity) {
    if (identity == null) {
      return "";
    }
    String stripped = DIALECT_PREFIX.matcher(identity).replaceFirst("");
    int member = stripped.indexOf('#');
    return member >= 0 ? stripped.substring(0, member) : stripped;
  }

  private static List<SemanticCallFacts.Fact> allFacts(SemanticCallFacts facts) {
    List<SemanticCallFacts.Fact> result =
        new ArrayList<>(facts.providerFacts());
    result.addAll(facts.frameworkFacts());
    return result;
  }
}
