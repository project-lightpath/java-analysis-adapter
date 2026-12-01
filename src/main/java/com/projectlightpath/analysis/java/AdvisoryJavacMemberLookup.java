package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Issue #109: javac-precision advisory member lookup over every
 * DECLARED root.
 *
 * <p>The #71 advisory path answers at declaration-site granularity
 * (the textual read layer, one first top-level type per file); this
 * lookup is its javac-precision variant for MEMBER-level answers in
 * excluded/out-of-scope roots: the named type's members with
 * javac-verified shapes, nested types as their own declarations, and
 * secondary top-level types in a file — wherever the type is
 * declared, under any declared root, any scope, any inclusion.
 *
 * <p>Backed by {@link AdvisoryJavacIndex} — a second, separately
 * cached compilation that NEVER shares maps with the default
 * promotion-serving index. Everything seen carries its provenance
 * scope label (the {@link AdvisoryTypeLookup} non-strippable
 * contract, reused by reference), and answers are investigation
 * facts: they are never admitted to the default fact set (no fact
 * constructor accepts them — the type-level non-conversion
 * guarantee).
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
  private AdvisoryJavacIndex index;

  private AdvisoryJavacMemberLookup(AnalysisContext context) {
    this.context = Objects.requireNonNull(context, "analysis context");
  }

  /** Returns an advisory member lookup for one analysis context. */
  public static AdvisoryJavacMemberLookup of(AnalysisContext context) {
    return new AdvisoryJavacMemberLookup(context);
  }

  /**
   * Resolves the named type (canonical or binary spelling; nested
   * types resolve as their OWN declarations with their own members)
   * wherever it is declared under ANY declared root, with
   * javac-verified member shapes. Duplicate declarations are never
   * collapsed: every declaration site is a separate
   * {@link AdvisoryTypeDeclaration} with its own scope label and
   * duplicate flag. Members whose shapes javac could not resolve
   * carry {@code errorType=true} — labeled uncertainty, never a
   * fabricated shape, never silently dropped.
   */
  public Optional<AdvisoryMemberAnswer> resolve(String canonicalOrBinaryName) {
    if (canonicalOrBinaryName == null || canonicalOrBinaryName.isBlank()) {
      return Optional.empty();
    }
    String query = canonicalOrBinaryName.trim();
    AdvisoryJavacIndex built = index();
    if (built == null) {
      return Optional.empty();
    }
    List<AdvisoryTypeDeclaration> declarations = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : built.resolve(query)) {
      AdvisoryDeclaredRootWalk.WalkedFile file = siteOf(built, context, entry.file());
      declarations.add(new AdvisoryTypeDeclaration(
          new AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite(
              file.source().displayPath(),
              file.governingRoot().declaredPath(),
              file.governingRoot().generated(),
              file.governingRoot().scope().name().toLowerCase(Locale.ROOT)
                  + "/" + (file.governingRoot().included() ? "included" : "excluded"),
              file.admittedToDefaultFacts()),
          entry.canonicalName(),
          entry.binaryName(),
          entry.nestingKind(),
          entry.shape().declarationKind(),
          entry.shape().errorType(),
          entry.shape().duplicateBinaryName(),
          built.errorCodesFor(entry.file()),
          entry.members().stream()
              .map(member -> new AdvisoryMember(
                  member.name(),
                  member.kind(),
                  member.access(),
                  member.publicMember(),
                  member.errorType(),
                  member.parameterTypes(),
                  member.returnType(),
                  member.parameterBinaryTypes(),
                  member.returnBinaryType()))
              .toList()));
    }
    if (declarations.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new AdvisoryMemberAnswer(query, declarations));
  }

  /**
   * Whether the advisory index build failed: such a build serves empty
   * maps fail-visibly (the #25 contract, scoped to the advisory path —
   * {@code javac_unavailable}, {@code index_build_error},
   * {@code missing_source}). Partial degradations (a skipped group, a
   * missing classpath entry with the compilation proceeding, the
   * group cap, pre-parse isolations) do NOT fail the build: the maps
   * may be partial with every gap visible in
   * {@link #buildDiagnostics()}.
   */
  public boolean buildFailed() {
    AdvisoryJavacIndex built = index();
    return built != null && built.buildFailed();
  }

  /**
   * The advisory-local build diagnostics, rendered as
   * {@code code: message} lines, sanitized (no absolute host paths).
   * Never routed to {@code scan.diagnostics()} (the isUnique blast
   * radius — one diagnostic there blocks DEFINITE promotion
   * scan-globally).
   */
  public List<String> buildDiagnostics() {
    AdvisoryJavacIndex built = index();
    if (built == null) {
      return List.of();
    }
    List<String> rendered = new ArrayList<>();
    for (JavacSourceSymbolIndex.IndexDiagnostic row : built.diagnostics()) {
      rendered.add(row.code() + ": " + row.message()
          + (row.path().isBlank() ? "" : " (" + row.path() + ")"));
    }
    return List.copyOf(rendered);
  }

  /**
   * The advisory index, built lazily on first use and cached per
   * context by {@link AdvisoryJavacIndex#of}. Null when the shared
   * javac seam is opted out (a clean absence — not a failure). The
   * unsynchronized lazy field is a benign race (REVIEW_109_IMPL_1
   * finding 8): {@code ADVISORY_CACHE} dedupes the build, so a racing
   * thread at worst repeats the cache lookup.
   */
  private AdvisoryJavacIndex index() {
    if (index == null) {
      index = AdvisoryJavacIndex.of(context).orElse(null);
    }
    return index;
  }

  /**
   * The declaring file's walked entry, matched by REAL-path identity
   * (with the lexical fallback): the units ARE the walked files, so
   * the match is total by construction; the site's governing root,
   * display path, and admission all come from the #71 walk — one site
   * truth, no drift between the two advisory surfaces. The one
   * divergence edge (REVIEW_109_IMPL_2 finding 6): a file DELETED
   * between the walk and this resolve falls back to its lexical
   * spelling on both sides, which misses only when the walked
   * spelling contained a symlink component — that state throws here
   * (fail-visible) rather than silently dropping the declaration.
   */
  private static AdvisoryDeclaredRootWalk.WalkedFile siteOf(
      AdvisoryJavacIndex built, AnalysisContext context, Path file) {
    AdvisoryDeclaredRootWalk.WalkedFile walked = built.sites().get(realIdentity(file));
    if (walked == null) {
      // Total by construction; fail visible (never an absolute host
      // path — REVIEW_109_IMPL_2 finding 3) rather than silently
      // dropping a declaration.
      throw new IllegalStateException(
          "advisory declaration has no walked site: "
              + JavacSourceSymbolIndex.IndexRenderer.repositoryRelative(
                  context.repositoryRoot(), file));
    }
    return walked;
  }

  /** The real-path identity of one declaration file; lexical on failure. */
  private static Path realIdentity(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException error) {
      return path.toAbsolutePath().normalize();
    }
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
   * so the non-strippable scope-label contract is inherited;
   * {@code javacErrorCodes} are the per-file compiler error codes
   * (labeled uncertainty riding the evidence, the #62 channel's
   * advisory analog).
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
