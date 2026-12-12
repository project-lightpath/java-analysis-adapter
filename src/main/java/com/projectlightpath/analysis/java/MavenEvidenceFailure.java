package com.projectlightpath.analysis.java;

/** Coded, fail-closed failure of the Maven coordinate-evidence helper (#244). */
public final class MavenEvidenceFailure extends RuntimeException {
  private final String code;

  MavenEvidenceFailure(String code, String message) {
    super(message);
    this.code = code;
  }

  MavenEvidenceFailure(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

  /** Stable wire error code, mirroring the recovered protocol's codes. */
  public String code() {
    return code;
  }
}
