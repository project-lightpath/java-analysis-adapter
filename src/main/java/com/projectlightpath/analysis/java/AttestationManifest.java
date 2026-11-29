package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * The adapter-owned attestation manifest dialect (issue #83 scope
 * extension): RFE/ADR-0057-shaped R1 symbol records, ingested from a
 * file. The dialect is ours until the RFE is approved; when the Java
 * profile pins field names and envelope, the alignment surface is this
 * loader alone — the join and walk do not change.
 */
public record AttestationManifest(List<Symbol> symbols) {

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
      throw new UnsupportedOperationException("not implemented");
    }
  }

  /** Loads and validates one manifest document. */
  public static AttestationManifest load(Path path) throws IOException {
    throw new UnsupportedOperationException("not implemented");
  }
}
