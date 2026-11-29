package com.projectlightpath.analysis.java;

/**
 * One ADR-0057 attested public symbol: binary class name, method name, and
 * the optional JVM-descriptor disambiguator (ADR-0057: "a disambiguator
 * where overloads or same-name definitions exist"). The join never accepts
 * signature or trust material — the attestation's signature covers symbol
 * identity, not reachability, and must not leak into chain certainty.
 */
public record AttestationSymbol(String className, String methodName, String descriptor) {

  /** Display name on the fact-set grammar ({@code owner#name}). */
  public String displayName() {
    return className + "#" + methodName;
  }

  /** Whether the attestation carries a disambiguating descriptor. */
  public boolean hasDescriptor() {
    return descriptor != null;
  }
}
