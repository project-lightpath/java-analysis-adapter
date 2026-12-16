package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The adapter-owned analysis manifest dialect (issue #83 scope
 * extension): RFE-shaped R1 symbol records, ingested from a
 * file. The dialect is ours until the RFE is approved; when the Java
 * profile pins field names and envelope, the alignment surface is this
 * loader alone — the join and walk do not change.
 *
 * <p>Intentionally absent (producer-side, RFE-deferred): subject
 * and artifact-digest binding, signature material, coverageStatus.
 * Empty symbol sets are rejected — "no symbols" is never silently read
 * as "nothing affected".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AnalysisManifest(List<Symbol> symbols) {

  private static final ObjectMapper MAPPER = new ObjectMapper()
      .enable(SerializationFeature.INDENT_OUTPUT)
      .setSerializationInclusion(JsonInclude.Include.NON_NULL);

  /** The R1 relationships the join answers. */
  private static final Set<String> RELATIONSHIPS = Set.of(
      "directly_affected_public_api", "public_entry_point");

  /**
   * The kind vocabulary per language profile (issue #295): kind is a
   * property of the symbol's effective language, not a global enum.
   * Ordered lists keep the validation message deterministic.
   */
  private static final Map<String, List<String>> KINDS_BY_LANGUAGE =
      Map.of("java", List.of("method", "constructor"));

  public AnalysisManifest {
    Objects.requireNonNull(symbols, "symbols");
    symbols = List.copyOf(symbols);
  }

  /** One R1 symbol record. */
  public record Symbol(
      String kind,
      String className,
      String methodName,
      String descriptor,
      String language,
      String relationship) {

    /** Maps the R1 record onto the join's attested-symbol triple. */
    public AttestationSymbol toAttestationSymbol() {
      return new AttestationSymbol(className, methodName, descriptor);
    }
  }

  /** Loads and validates one manifest document. */
  public static AnalysisManifest load(Path path) throws IOException {
    Objects.requireNonNull(path, "path");
    AnalysisManifest manifest =
        MAPPER.readValue(path.toFile(), AnalysisManifest.class);
    validate(manifest);
    return manifest;
  }

  /** Validates the dialect: non-empty, profile-scoped kinds, Java, known relationships. */
  private static void validate(AnalysisManifest manifest) {
    if (manifest.symbols.isEmpty()) {
      throw new IllegalArgumentException(
          "analysis manifest must carry at least one symbol"
              + " — an empty set is never 'nothing affected'");
    }
    for (Symbol symbol : manifest.symbols()) {
      // The language check runs first: the kind vocabulary is keyed by the
      // effective language, so the profile lookup below always hits a
      // known profile. A missing language defaults to the consumer's
      // target language (java).
      if (symbol.language() != null && !"java".equals(symbol.language())) {
        throw new IllegalArgumentException(
            "attestation symbol language must be 'java': " + symbol.language());
      }
      // Effective language: a missing language defaults to the consumer's
      // target language (java). The vocabulary below is keyed by it.
      String effectiveLanguage = symbol.language() == null ? "java" : symbol.language();
      // Null-checked before the vocabulary lookup: List.contains does not
      // throw on null, but the rejection must carry the validation
      // message, not a bare miss (mirrors the relationship guard below).
      List<String> vocabulary = KINDS_BY_LANGUAGE.get(effectiveLanguage);
      if (symbol.kind() == null || !vocabulary.contains(symbol.kind())) {
        throw new IllegalArgumentException(
            "attestation symbol kind must be one of the "
                + effectiveLanguage + " profile vocabulary ["
                + String.join(", ", vocabulary)
                + "] (kind is a profile-scoped property): " + symbol.kind());
      }
      // Null-checked before the Set.of lookup: an immutable Set.of
      // throws NPE on contains(null), bypassing this validation.
      if (symbol.relationship() == null
          || !RELATIONSHIPS.contains(symbol.relationship())) {
        throw new IllegalArgumentException(
            "attestation symbol relationship must be one of "
                + RELATIONSHIPS + ": " + symbol.relationship());
      }
      // Shares AttestationSymbol's grammar guards (blank and '#').
      symbol.toAttestationSymbol();
    }
  }
}
