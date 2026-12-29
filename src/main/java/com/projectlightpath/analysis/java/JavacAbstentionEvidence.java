package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;

/**
 * The per-member javac abstention evidence for one declined lookup
 * (issue #62). The blast-radius-safe visibility channel: the evidence
 * attaches to the affected fact's evidence attributes and NEVER enters
 * {@code scan.diagnostics()} — routing it there would block DEFINITE
 * promotion for the WHOLE scan
 * ({@code ServiceLoaderDescriptorScanner.isUnique} requires empty
 * scan diagnostics), downgrading certainty for every archive and entry
 * from unrelated abstentions.
 *
 * <p>The evidence channel is blast-radius-safe: it attaches to the
 * affected fact's evidence attributes and NEVER enters
 * {@code scan.diagnostics()} — routing it there would block DEFINITE
 * promotion for the WHOLE scan
 * ({@code ServiceLoaderDescriptorScanner.isUnique} requires empty
 * scan diagnostics), downgrading certainty for every archive and entry
 * from unrelated abstentions.
 *
 * <p>Contract (issue #197 slice 1, amended by issue #202 slice 2): the
 * pre-existing families ({@code attributes()}, {@code callerAttributes()},
 * {@code producerTypeAttributes()}) are visibility-only — they never
 * change a fact's certainty, status, limitation, or ID, and the
 * abstaining consumer keeps its textual fallback answer. The
 * {@code qualifier_*} and {@code values_*} families
 * ({@code qualifier_mirror_unattributed},
 * {@code qualifier_split_misaligned},
 * {@code profile_mirror_unattributed},
 * {@code condition_mirror_unattributed},
 * {@code kind_mirror_unattributed}) are deliberately FAIL-CLOSED:
 * the decline IS the answer (no textual re-guess), and the consumer
 * caps its certainty ladder at UNRESOLVED. For
 * {@code qualifier_mirror_unattributed} and the values codes the
 * textual occurrence set was disproven and the families are EMPTIED;
 * {@code qualifier_split_misaligned} is the site-level form — the
 * raw split cannot be index-aligned, the textual families STAND, and
 * the decline caps the fact without emptying anything;
 * {@code kind_mirror_unattributed} (issue #454) keeps the FALLBACK
 * KIND standing — the precedence answer was escape-dropped, the kind
 * value is never re-guessed, and the cap carries the decline. The
 * {@code route_*} family
 * ({@code route_values_mirror_unattributed}, issue #209 slice 3) is
 * visibility-only like the pre-existing families: it marks a route
 * fact whose textual values survived an UNPROVABLE conflict and
 * never changes the fact. The {@code *_values_wildcard_ambiguous}
 * codes (#268: {@code profile_values_wildcard_ambiguous},
 * {@code condition_values_wildcard_ambiguous}) are visibility-only
 * too: they mark the trust-and-mark fold's wildcard-bound values —
 * the cross-file same-package/inherited shadow (#264, the fragment
 * boundary) can still flip the binding — and NEVER enter the
 * fail-closed abstention fields, so the #202 caps fire unchanged.
 */
record JavacAbstentionEvidence(
    String code,
    String member,
    List<String> indexDiagnostics) {

  /** The no-evidence sentinel: the lookup succeeded or the flag is off. */
  static final JavacAbstentionEvidence NONE =
      new JavacAbstentionEvidence("", "", List.of());

  JavacAbstentionEvidence {
    code = code == null ? "" : code;
    member = member == null ? "" : member;
    indexDiagnostics = List.copyOf(
        indexDiagnostics == null ? List.of() : indexDiagnostics);
    // present() cannot be called here: the record fields are assigned
    // from the normalized parameters only AFTER the compact constructor
    // body completes, so an instance method would read null fields.
    if (!code.isBlank() && member.isBlank()) {
      throw new IllegalArgumentException("abstention member must not be blank");
    }
  }

  /** Reports whether this record carries evidence at all. */
  boolean present() {
    return !code.isBlank();
  }

  /**
   * The member identity: {@code owner#name(arity)}; a NEGATIVE arity
   * (unknown — comment-corrupted parameter text) renders as the explicit
   * {@code (*)} marker so it stays distinct from the real arity zero
   * (CodeRabbit CR-1, finding 4709913093).
   */
  static String memberIdentity(String owner, String name, int arity) {
    // #246 item A: the abstention-identity render channel displays the
    // anonymous marker through the shared displayOwner alias — the
    // pinned unknown#member(arity) evidence identities stay
    // byte-identical.
    return SourceMetadataScanner.displayOwner(owner) + "#" + name
        + "(" + (arity < 0 ? "*" : arity) + ")";
  }

  /**
   * The evidence attributes contributed to the affected fact: the code
   * and member identity, plus the underlying javac/index error codes
   * for the member's file when the index recorded any. Absent evidence
   * contributes nothing.
   */
  Map<String, String> attributes() {
    if (!present()) {
      return Map.of();
    }
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put("javacAbstention", code);
    attributes.put("javacAbstentionMember", member);
    if (!indexDiagnostics.isEmpty()) {
      attributes.put("javacAbstentionDiagnostics", String.join(",", indexDiagnostics));
    }
    return attributes;
  }

  /**
   * The evidence attributes contributed to the affected fact, under the
   * CALLER-member keys ({@code javacCallerAbstention} family) — the
   * reflection/proxy classification seam's decline, distinct from the
   * descriptor-member {@code javacAbstention} family.
   */
  Map<String, String> callerAttributes() {
    if (!present()) {
      return Map.of();
    }
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put("javacCallerAbstention", code);
    attributes.put("javacCallerAbstentionMember", member);
    if (!indexDiagnostics.isEmpty()) {
      attributes.put("javacCallerAbstentionDiagnostics", String.join(",", indexDiagnostics));
    }
    return attributes;
  }

  /**
   * The evidence attributes contributed under the PRODUCER-TYPE keys
   * ({@code javacProducerTypeAbstention} family): the producer-type
   * seam's own correlation decline, distinct from the descriptor
   * member's {@code javacAbstention} family because they describe
   * different lookups (the producer bean type vs the descriptor
   * member) and both can decline for one candidate (#77: both seams
   * now derive the owner through the shared {@code ownerTypeFor}
   * normalization).
   */
  Map<String, String> producerTypeAttributes() {
    if (!present()) {
      return Map.of();
    }
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put("javacProducerTypeAbstention", code);
    attributes.put("javacProducerTypeAbstentionMember", member);
    if (!indexDiagnostics.isEmpty()) {
      attributes.put("javacProducerTypeAbstentionDiagnostics",
          String.join(",", indexDiagnostics));
    }
    return attributes;
  }

  /**
   * The evidence attributes contributed under the QUALIFIER keys
   * ({@code javacQualifierAbstention} family): the qualifier seam's
   * correlation decline, distinct from the descriptor-member
   * {@code javacAbstention} family because it describes a different
   * lookup (the site's annotation-mirror-to-occurrence correlation, not
   * a member lookup). Fail-closed by contract (issue #197 slice 1).
   */
  Map<String, String> qualifierAttributes() {
    if (!present()) {
      return Map.of();
    }
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put("javacQualifierAbstention", code);
    attributes.put("javacQualifierAbstentionMember", member);
    if (!indexDiagnostics.isEmpty()) {
      attributes.put("javacQualifierAbstentionDiagnostics",
          String.join(",", indexDiagnostics));
    }
    return attributes;
  }

  /**
   * The evidence attributes contributed under the PROFILE-VALUES keys
   * ({@code javacProfileAbstention} family): the values seam's profile
   * decline, distinct from the qualifier family because it describes a
   * different question (the site's profile values, not its qualifier
   * families). Fail-closed by contract (issue #202 slice 2).
   */
  Map<String, String> profileAttributes() {
    return keyedAttributes("javacProfileAbstention");
  }

  /**
   * The evidence attributes contributed under the CONDITION-VALUES keys
   * ({@code javacConditionAbstention} family): the values seam's
   * condition decline, distinct from the profile family because the
   * two kinds feed different uncertainty consumers and can decline
   * independently. Fail-closed by contract (issue #202 slice 2).
   */
  Map<String, String> conditionAttributes() {
    return keyedAttributes("javacConditionAbstention");
  }

  /**
   * The evidence attributes contributed under the ROUTE keys
   * ({@code javacRouteAbstention} family): the route-values seam's
   * UNPROVABLE conflict (a unique covering mirror that could not yield
   * a usable answer), marking the route facts whose textual re-guess
   * survived it. VISIBILITY-ONLY by contract (issue #209 slice 3, the
   * #62 channel): the marked facts keep their textual values, their
   * certainty, status, limitation, and ID — the flag records that the
   * occurrence set was disproven and the true value is unreadable, it
   * never changes the fact.
   *
   * <p>#316/#317/#320 (the T-1/T-2/T-5 tiers of #264): the family's
   * {@code javacRouteAbstentionDiagnostics} key also carries the
   * wildcard-adjudication seam's collected reasons — the entry-gate
   * vocabulary ({@code malformed_static_import} /
   * {@code static_import_kind_unresolved} /
   * {@code malformed_single_type_import} /
   * {@code duplicate_single_type_import} — covering the
   * single×single duplicate AND, since T-5 (#320), the
   * static-type×single-type and static-type×static-type
   * conflicts — /
   * {@code single_type_import_namesake_conflict} — covering
   * the static-type flavor likewise), rung 6's T-5 arm's
   * {@code static_on_demand_supplier:<P>}, rung 5's
   * {@code unreadable_binary_lookup:<relative>}, and the health-gate
   * vocabulary ({@code missing_declared_root} /
   * {@code unparsed_declared_file} / {@code unreadable_binary_input},
   * merged at the adjudicate wrapper on every UNPROVABLE verdict).
   * TWO load-bearing facts keep the vocabularies from ever meeting
   * on one evidence object: the mirror evidence always carries an
   * EMPTY diagnostics list, and every route arm keeps the
   * mirror-first {@code firstPresent(mirror, wildcard)} ordering —
   * so the mirror (javac/index error codes) and the ladder
   * (entry-gate, rung-6, rung-5, and health-gate reasons)
   * never join one list.
   */
  Map<String, String> routeAttributes() {
    return keyedAttributes("javacRouteAbstention");
  }

  /**
   * The evidence attributes contributed under the PROFILE-WILDCARD keys
   * ({@code javacProfileWildcard} family, #268): the trust-and-mark
   * fold's visibility marker for a wildcard-bound profile value. A
   * SEPARATE family from {@code javacProfileAbstention} on purpose: the
   * fail-closed abstention fields feed the #202 certainty caps, the
   * wildcard marker never does.
   */
  Map<String, String> profileWildcardAttributes() {
    return keyedAttributes("javacProfileWildcard");
  }

  /**
   * The evidence attributes contributed under the CONDITION-WILDCARD
   * keys ({@code javacConditionWildcard} family, #268): the
   * trust-and-mark fold's visibility marker for wildcard-bound
   * condition evidence. Never feeds the #202 caps.
   */
  Map<String, String> conditionWildcardAttributes() {
    return keyedAttributes("javacConditionWildcard");
  }

  /**
   * The evidence attributes contributed under the INJECTION-WILDCARD keys
   * ({@code javacInjectionWildcard} family, #302 D1; lands with the S2a
   * slice, #353): the trust-and-mark fold's visibility marker for a
   * wildcard-admit mint. A SEPARATE family from
   * {@code javacQualifierAbstention} on purpose: the fail-closed fields
   * feed the #202 certainty caps, the wildcard marker never does (the
   * #268 contract; the BeanCandidate profileWildcard precedent).
   */
  Map<String, String> injectionWildcardAttributes() {
    return keyedAttributes("javacInjectionWildcard");
  }

  /**
   * The evidence attributes contributed under the KIND keys
   * ({@code javacKindAbstention} family): the beanKind consult's
   * escape decline, distinct from the qualifier family because it
   * describes a different lookup (the candidate's kind precedence
   * consult, not its qualifier families). Fail-closed by contract
   * (issue #454): the candidate keeps its fallback kind and the
   * matched fact caps at UNRESOLVED.
   */
  Map<String, String> kindAttributes() {
    return keyedAttributes("javacKindAbstention");
  }

  /** The fail-closed values-family attributes under one key prefix. */
  private Map<String, String> keyedAttributes(String key) {
    if (!present()) {
      return Map.of();
    }
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put(key, code);
    attributes.put(key + "Member", member);
    if (!indexDiagnostics.isEmpty()) {
      attributes.put(key + "Diagnostics", String.join(",", indexDiagnostics));
    }
    return attributes;
  }

  /** Merges this record's attributes into an existing map, in place. */
  void mergeInto(Map<String, String> attributes) {
    attributes.putAll(attributes());
  }
}
