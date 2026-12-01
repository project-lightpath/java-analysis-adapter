package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Issue #109: javac-precision advisory member lookup over every
 * DECLARED root.
 *
 * <p>RED_109 compile stub (behavior-neutral): {@code resolve} is
 * empty, {@code buildFailed} is false, {@code buildDiagnostics} is
 * empty. The GREEN_109 commit replaces this with the
 * {@code AdvisoryJavacIndex}-backed implementation.
 */
public final class AdvisoryJavacMemberLookup {

  /**
   * Test seam: number of advisory group compilations that ran javac
   * (analyze passes). Deliberately NOT the default index's
   * {@code JavacSourceSymbolIndex.COMPILATIONS} — the two counters
   * must move independently (the non-contamination pin).
   */
  static final java.util.concurrent.atomic.AtomicLong ADVISORY_COMPILATIONS =
      new java.util.concurrent.atomic.AtomicLong();

  private final AnalysisContext context;

  private AdvisoryJavacMemberLookup(AnalysisContext context) {
    this.context = Objects.requireNonNull(context, "analysis context");
  }

  /** Returns an advisory member lookup for one analysis context. */
  public static AdvisoryJavacMemberLookup of(AnalysisContext context) {
    return new AdvisoryJavacMemberLookup(context);
  }

  /**
   * Resolves the named type (canonical or binary spelling, nested
   * types as their own declarations) wherever it is declared under ANY
   * declared root, with javac-verified member shapes. Duplicate
   * declarations are never collapsed: every site is a separate
   * {@link AdvisoryTypeDeclaration} with its own non-strippable scope
   * label. Answers are investigation facts: they are never admitted
   * to the default fact set.
   */
  public Optional<AdvisoryMemberAnswer> resolve(String canonicalOrBinaryName) {
    return Optional.empty();
  }

  /** Whether the advisory index build failed (fail-visible, empty maps). */
  public boolean buildFailed() {
    return false;
  }

  /** Advisory-local build diagnostics (sanitized, never absolute). */
  public List<String> buildDiagnostics() {
    return List.of();
  }

  /** One advisory member resolution: every declaration, never collapsed. */
  public record AdvisoryMemberAnswer(
      String requestedName,
      List<AdvisoryTypeDeclaration> declarations) {
    public AdvisoryMemberAnswer {
      declarations = List.copyOf(declarations == null ? List.of() : declarations);
    }
  }

  /**
   * One javac-verified declaration of the resolved type. The site
   * REUSES {@link AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite}
   * so the non-strippable scope-label contract is inherited.
   */
  public record AdvisoryTypeDeclaration(
      AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site,
      String canonicalName,
      String binaryName,
      String nestingKind,
      String declarationKind,
      boolean errorType,
      boolean duplicateBinaryName,
      List<String> javacErrorCodes,
      List<AdvisoryMember> members) {
    public AdvisoryTypeDeclaration {
      Objects.requireNonNull(site, "declaration site");
      javacErrorCodes =
          List.copyOf(javacErrorCodes == null ? List.of() : javacErrorCodes);
      members = List.copyOf(members == null ? List.of() : members);
    }
  }

  /** One javac-verified member declaration (labeled uncertainty). */
  public record AdvisoryMember(
      String name,
      String kind,
      String access,
      boolean publicMember,
      boolean errorType,
      List<String> parameterTypes,
      String returnType,
      List<String> parameterBinaryTypes,
      String returnBinaryType) {
    public AdvisoryMember {
      parameterTypes =
          List.copyOf(parameterTypes == null ? List.of() : parameterTypes);
      parameterBinaryTypes =
          List.copyOf(parameterBinaryTypes == null ? List.of() : parameterBinaryTypes);
    }
  }
}
