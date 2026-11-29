package com.projectlightpath.analysis.java;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * RED_89 compile stub: the proxy-target type-shape seam. Every method
 * declines (empty / false), so the flag-on answers are byte-identical
 * to the textual matcher — GREEN_89 fills the real index lookup. The
 * stub exists only so the RED test class compiles against the seam
 * API; it is replaced wholesale in GREEN_89.
 */
final class JavacProxyTargetTypeShapes {
  private final SourceMetadataScanner scanner;

  private JavacProxyTargetTypeShapes(SourceMetadataScanner scanner) {
    this.scanner = scanner;
  }

  /** Returns the shapes bound to one scanner's context. */
  static JavacProxyTargetTypeShapes of(SourceMetadataScanner scanner) {
    return new JavacProxyTargetTypeShapes(scanner);
  }

  /**
   * The unique usable index type declaring the proxy target's method,
   * or empty on every decline.
   */
  Optional<JavacSourceSymbolIndex.TypeInfo> declaringType(
      SourceMetadataScannerState.ProxyTarget target) {
    return Optional.empty();
  }

  /**
   * Whether the metadata spelling names the declaring type, through
   * the shape arm only (a textual FALSE vacuum).
   */
  boolean shapeMatches(
      String metadataType,
      Supplier<Optional<JavacSourceSymbolIndex.TypeInfo>> declaringType) {
    return false;
  }
}
