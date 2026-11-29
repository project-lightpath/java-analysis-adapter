package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The adapter-owned attestation manifest dialect (issue #83 scope
 * extension): RFE/ADR-0057-shaped R1 symbol records, ingested from a
 * file. The dialect is ours until the RFE is approved; when the Java
 * profile pins field names and envelope, the alignment surface is this
 * loader alone — the join and walk do not change.
 *
 * <p>Intentionally absent (producer-side, ADR-0057 deferred): subject
 * and artifact-digest binding, signature material, coverageStatus.
 * Empty symbol sets are rejected — "no symbols" is never silently read
 * as "nothing affected".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AttestationManifest(List<Symbol> symbols) {

  private static final ObjectMapper MAPPER = new ObjectMapper()
      .enable(SerializationFeature.INDENT_OUTPUT)
      .setSerializationInclusion(JsonInclude.Include.NON_NULL);

  /** The R1 relationships the join answers. */
  private static final Set<String> RELATIONSHIPS = Set.of(
      "directly_affected_public_api", "public_entry_point");

  public AttestationManifest {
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
  public static AttestationManifest load(Path path) throws IOException {
    Objects.requireNonNull(path, "path");
    AttestationManifest manifest =
        MAPPER.readValue(path.toFile(), AttestationManifest.class);
    validate(manifest);
    return manifest;
  }

  /** Validates the dialect: non-empty, method symbols, Java, known relationships. */
  private static void validate(AttestationManifest manifest) {
    if (manifest.symbols.isEmpty()) {
      throw new IllegalArgumentException(
          "attestation manifest must carry at least one symbol"
              + " — an empty set is never 'nothing affected'");
    }
    for (Symbol symbol : manifest.symbols()) {
      if (!"method".equals(symbol.kind())) {
        throw new IllegalArgumentException(
            "attestation symbol kind must be 'method' (class-level symbols are not"
                + " a join target): " + symbol.kind());
      }
      if (symbol.language() != null && !"java".equals(symbol.language())) {
        throw new IllegalArgumentException(
            "attestation symbol language must be 'java': " + symbol.language());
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
