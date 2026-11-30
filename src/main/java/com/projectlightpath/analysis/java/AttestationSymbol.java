package com.projectlightpath.analysis.java;

/**
 * One attested public symbol (signed public-symbol attestation RFE): binary class name, method name, and
 * the optional JVM-descriptor disambiguator (RFE: "a disambiguator
 * where overloads or same-name definitions exist"). The join never accepts
 * signature or trust material — the attestation's signature covers symbol
 * identity, not reachability, and must not leak into chain certainty.
 */
public record AttestationSymbol(String className, String methodName, String descriptor) {

  public AttestationSymbol {
    requireGrammarToken(className, "class name");
    requireGrammarToken(methodName, "method name");
    descriptor = descriptor == null || descriptor.isBlank() ? null : descriptor;
  }

  /** Display name on the fact-set grammar ({@code owner#name}). */
  public String displayName() {
    return className + "#" + methodName;
  }

  /** Whether the attestation carries a disambiguating descriptor. */
  public boolean hasDescriptor() {
    return descriptor != null;
  }

  /** Rejects blank tokens and any '#' that would corrupt the join key. */
  private static void requireGrammarToken(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("attestation " + name + " must not be blank");
    }
    if (value.contains("#")) {
      throw new IllegalArgumentException(
          "attestation " + name + " must not contain '#': " + value);
    }
  }
}
