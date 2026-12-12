package com.projectlightpath.analysis.java;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** SHA-256 helpers for the Maven coordinate-evidence surface (#244). */
final class MavenArtifactDigests {

  private MavenArtifactDigests() {}

  /**
   * Lowercase-hex SHA-256 of a regular file, opened without following
   * symlinks; a non-regular input is a coded failure, never a silent skip.
   */
  static String sha256File(Path path) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Lowercase-hex SHA-256 of the given bytes. */
  static String sha256Hex(byte[] bytes) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return hex(digest.digest(bytes));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 is unavailable", error);
    }
  }

  static String hex(byte[] bytes) {
    StringBuilder result = new StringBuilder(bytes.length * 2);
    for (byte value : bytes) {
      result.append(Character.forDigit((value >> 4) & 0xf, 16));
      result.append(Character.forDigit(value & 0xf, 16));
    }
    return result.toString();
  }
}
