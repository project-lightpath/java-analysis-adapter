package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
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
 * value, through a JVM-descriptor token ({@code L<name>;}) embedded in
 * any evidence attribute value or symbol, through the owner segment of
 * an owner-{@code #}-shaped evidence attribute value (the #110 producer
 * seam: a {@code javacAbstentionMember} owner need not appear in the
 * fact's caller/callee), or through an evidence symbol (same owner
 * normalization). NAMED is an over-approximation of reachability; NOT
 * named is the strong claim the CVE consumer relies on.
 *
 * <p>#110 join boundaries, stated for future emitters:
 * <ul>
 * <li>Descriptor tokens are matched CONTENT-BASED (any attribute key,
 *     any symbol) because {@code L...;} is a self-describing spelling;
 *     key-gating would repeat the E3/E4 enumerated-snapshot risk.
 * <li>Owner-{@code #}-shaped attribute values are joined through their
 *     owner segment since #110; emitters adding them no longer need to
 *     duplicate the owner in the fact's caller/callee (the pre-#110
 *     reliance, which the producer seam of bean_candidate injection
 *     facts violated — {@code javacAbstentionMember} names the
 *     producer, not the injection point or the bean). Inside
 *     comma/pipe list elements the comparison stays exact (no
 *     owner-{@code #} extraction); an emitter adding owner-{@code #}-
 *     shaped elements to a list key must extend the split.
 * <li>Free text (a fact's {@code claim} or {@code limitation}) is
 *     deliberately NOT joined (#110 wontfix-with-reason): prose has no
 *     mention structure — substring matching yields false NAMED at
 *     scale, exact-token matching misses real mentions — and the one
 *     emitter embedding a type name in limitation prose
 *     (ServiceLoaderProviderEligibility.appendLimitation) duplicates
 *     it in the same fact's {@code providerCandidates} attribute,
 *     which is joined.
 * <li>The TEXTUAL targetDescriptor dialect ({@code "(java.lang.String)"})
 *     is not descriptor-shaped and remains unjoined — a documented
 *     false-NOT-NAMED residual (see RESOLUTION-110).
 * </ul>
 */
final class AdvisoryFactMentions {

  /** Generic two-segment dialect prefix: {@code xxx:yyy:}. */
  private static final Pattern DIALECT_PREFIX =
      Pattern.compile("^[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:");

  /**
   * One JVM class-descriptor token: {@code L<internal-name>;}. The name
   * class is permissive on purpose ({@code #110}): every real internal
   * name matches (letters, digits, {@code $}, {@code /}; whitespace and
   * {@code ;} never appear inside one), and a missed real mention is
   * the unsound false-NOT-NAMED direction, while a coincidental match
   * in prose is only the safe over-approximation direction.
   */
  private static final Pattern CLASS_DESCRIPTOR =
      Pattern.compile("L([^;\\s]+);");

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
    if (identityNamesType(fact.caller(), spellings)
        || identityNamesType(fact.callee(), spellings)) {
      return true;
    }
    for (SemanticCallFacts.Evidence evidence : fact.evidence()) {
      for (String symbol : evidence.symbols()) {
        if (identityNamesType(symbol, spellings)) {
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

  /**
   * Whether one fact IDENTITY (caller, callee, or evidence symbol)
   * names the resolved type. Identities are owner-{@code #}-member
   * shaped, so they are checked through their owner segment — and,
   * since #110, through an embedded descriptor token as well, so a
   * descriptor-bearing symbol joins without an emitter change.
   */
  private static boolean identityNamesType(
      String identity, Set<String> spellings) {
    return spellings.contains(ownerSegment(identity))
        || descriptorNames(identity, spellings);
  }

  private static boolean attributeNamesType(
      String key, String value, Set<String> spellings) {
    // Content-based descriptor arm (#110): L<name>; tokens are scanned
    // on the WHOLE value regardless of key — including inside list
    // values — because the spelling is self-describing.
    if (descriptorNames(value, spellings)) {
      return true;
    }
    if (COMMA_JOINED_KEYS.contains(key)) {
      return splitNames(value, ",", spellings);
    }
    if (PIPE_JOINED_KEYS.contains(key)) {
      return splitNames(value, "|", spellings);
    }
    // Owner-# arm (#110 producer seam): a value like
    // javacAbstentionMember's "owner#name(arity)" names its owner even
    // when that owner appears in neither the fact's caller nor callee.
    // ownerSegment of a no-# value is the value itself, so the exact
    // comparison is subsumed.
    return spellings.contains(ownerSegment(value));
  }

  /**
   * Whether one value embeds a JVM class-descriptor token naming the
   * resolved type: {@code Ldemo/Type;}, inside a class, method, or
   * array descriptor ({@code [L...;}, {@code (...;)V}). The internal
   * name is normalized ({@code /} → {@code .}) and compared exactly,
   * so prefix and {@code $}-suffix overlaps of other types never match.
   */
  private static boolean descriptorNames(String value, Set<String> spellings) {
    if (value == null || value.indexOf('L') < 0 || value.indexOf(';') < 0) {
      return false;
    }
    Matcher matcher = CLASS_DESCRIPTOR.matcher(value);
    while (matcher.find()) {
      if (spellings.contains(matcher.group(1).replace('/', '.'))) {
        return true;
      }
    }
    return false;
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
