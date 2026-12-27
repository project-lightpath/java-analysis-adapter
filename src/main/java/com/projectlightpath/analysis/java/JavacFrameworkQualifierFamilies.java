package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Qualifier-family interpretation over index mirrors: the six-family table
 * (canonical-Spring guard, Resource, bean-name, NON_QUALIFIER,
 * Qualifier/Named, simple name) with the injection enrichment derivations
 * appended after, reproducing the textual pipeline's exact code order and
 * simple-name trigger semantics.
 *
 * <p>Processing is per textual occurrence: an occurrence whose mirror is
 * found and can stand in for it (resolved, with usable rendered values)
 * takes the mirror's families — this is where the {@code $}/Unicode name
 * corrections come from; every other occurrence (the annotation type did
 * not resolve — some compilers drop error-typed mirrors from
 * {@code getAnnotationMirrors} — or the occurrence is type-use or nested)
 * keeps the textual family answer, so nothing is dropped and nothing
 * fabricated — EXCEPT the escape decline (CR-R11 5064147775): a QUALIFIED
 * CANONICAL name-bearing occurrence on an escape-bearing guarded file is
 * DROPPED by the consult's own escape guard, and the site declines rather
 * than publish the defaulted name. Mirrors with no possible textual
 * occurrence (Unicode-initial
 * names) append as pure index corrections. A mirror with an ASCII name that
 * no occurrence consumed means the correlation is untrustworthy: the site
 * declines.
 */
final class JavacFrameworkQualifierFamilies {
  /**
   * The textual occurrence pattern of {@code qualifierNames}; used to walk
   * occurrences in textual order, never for value extraction. #300: the
   * shared CAPTURE pattern (ASCII lead/word class kept so `$`-truncated
   * and Unicode-lead captures keep their pre-#300 shapes and the
   * {@code asciiPrefix} mirror correction below keeps working); only the
   * bounded ws-joins and possessive segments are gained.
   */
  private static final Pattern TEXTUAL_ANNOTATION_NAME =
      SourceMetadataScannerState.ANNOTATION_NAME_CAPTURE;

  private JavacFrameworkQualifierFamilies() {}

  /** Six-family qualifier table on index mirrors (guarded arm optional). */
  static Optional<List<String>> qualifiers(
      SourceMetadataScannerState.SourceFile file,
      String block,
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      boolean guarded) {
    // Issue #217: a sentinel-bearing mirror (javac's <error> string for
    // an unresolved constant — QUOTED, so render usability cannot catch
    // it) must never render as a qualifier family. The block declines
    // as a whole (fail closed, one correlation verdict per block), the
    // same conservative boundary the values seam pinned in PR #216; the
    // textual re-guess would publish the source spelling javac has
    // proven unresolved — the retired slice-1 decline-to-textual class.
    if (mirrors.stream().anyMatch(
        mirror -> !JavacFrameworkAnnotationValues.mirrorReadable(mirror))) {
      return Optional.empty();
    }
    String source = SourceMetadataScanner.stripComments(block == null ? "" : block);
    String masked = SourceMetadataScanner.maskStringLiterals(source);
    List<String> result = new ArrayList<>();
    List<JavacSourceSymbolIndex.AnnotationInfo> remaining = new ArrayList<>(mirrors);
    Matcher matcher = TEXTUAL_ANNOTATION_NAME.matcher(masked);
    while (matcher.find()) {
      // #300: malformed, dangling-dot, and past-bound captures decline —
      // CodeRabbit PR-#325 round-2 fold: the WHOLE SITE declines (fail
      // closed, matching the sentinel/unreadable precedent at the top of
      // this method), not just the occurrence — with no mirrors present
      // a bare `continue` would have returned an empty family list and
      // let the site's certainty continue without the qualifier.
      if (SourceMetadataScannerState.normalizedAnnotationCapture(
              matcher.group(1), masked, matcher.end())
          == null) {
        return Optional.empty();
      }
      // CodeRabbit PR-#325 round-3/round-4: a QUALIFIED capture truncated
      // at an identifier-part character (`@jakarta . inject . Named$Other`
      // captures `jakarta.inject.Named`) must not pair with the prefix's
      // mirror — the complete source name differs, and the pairing would
      // both fabricate the occurrence's identity and steal the mirror
      // from any later genuine occurrence. The site declines; SIMPLE
      // captures keep the designed $-truncation + asciiPrefix correction
      // (delta (iii)). PMD-forced helper extraction (CognitiveComplexity
      // on this method crossed the 20 threshold in the round-4 fold);
      // behavior identical — see qualifiedCaptureContinues for the
      // ignorable-skipping boundary rule.
      if (qualifiedCaptureContinues(matcher.group(1), masked, matcher.end())) {
        return Optional.empty();
      }
      if (!addOccurrenceFamilies(file, block, source, matcher, guarded, remaining, result)) {
        return Optional.empty();
      }
    }
    for (JavacSourceSymbolIndex.AnnotationInfo mirror : remaining) {
      if (asciiPrefix(JavacFrameworkAnnotations.simpleName(mirror)).isEmpty()) {
        List<String> families =
            JavacFrameworkQualifierTable.mirrorFamilies(file, mirror, guarded, null);
        if (families != null) {
          result.addAll(families);
        }
      } else {
        // An ASCII-named mirror with no textual occurrence cannot be
        // attributed: decline the whole site.
        return Optional.empty();
      }
    }
    return Optional.of(List.copyOf(new LinkedHashSet<>(result)));
  }


  /**
   * #300 CodeRabbit PR-#325 round-3/round-4: whether a QUALIFIED capture
   * is truncated mid-identifier — a Java identifier-part character or a
   * dot continuation follows the capture (identifier-IGNORABLE
   * characters are skipped first: they normalize into the name per CR-6
   * and are not a truncation — `Named\u0000(args)` pairs, while
   * `Named\u0000Other` and `Named$Other` still decline).
   */
  private static boolean qualifiedCaptureContinues(
      String capture, String masked, int matchEnd) {
    if (!capture.contains(".")) {
      return false;
    }
    int after = matchEnd;
    // CodeRabbit PR-#325 round-6 (CR-19): code-point-aware reads — the
    // `char` overloads read only the HIGH SURROGATE of a supplementary
    // character, so a truncated qualified capture ending at one minted
    // instead of declining (`@missing.Named\uD801\uDC00` returned a
    // present `missing.Named` family). Skip and test whole code points.
    while (after < masked.length()) {
      int point = masked.codePointAt(after);
      if (!Character.isIdentifierIgnorable(point)) {
        break;
      }
      after += Character.charCount(point);
    }
    if (after < masked.length()
        && Character.isJavaIdentifierPart(masked.codePointAt(after))) {
      return true;
    }
    return SourceMetadataScannerState.DOT_JOIN_CONTINUATION.matcher(masked)
        .region(after, masked.length())
        .lookingAt();
  }

  /**
   * Resolves one textual occurrence's families: the paired mirror's table
   * answer when it can stand in, else the textual occurrence answer (the
   * no-mirror arm, and the crossed-pairing decline — the textual answer
   * carries the per-occurrence guard and value, the safe direction).
   */
  private static boolean addOccurrenceFamilies(
      SourceMetadataScannerState.SourceFile file,
      String block,
      String source,
      Matcher matcher,
      boolean guarded,
      List<JavacSourceSymbolIndex.AnnotationInfo> remaining,
      List<String> result) {
    SourceMetadataScannerState.ParsedAnnotation occurrence =
        SourceMetadataScanner.parseAnnotation(source, matcher);
    JavacSourceSymbolIndex.AnnotationInfo mirror =
        takeMirror(remaining, matcher, occurrence);
    List<String> families =
        mirror == null || !mirrorCanReplace(mirror, block)
            ? null
            : JavacFrameworkQualifierTable.mirrorFamilies(
                file, mirror, guarded, occurrence);
    if (families != null) {
      result.addAll(families);
      return true;
    }
    // CR-R11 (5064147775): the wholesale escape decline at the qualifier
    // seam. On an escape-blind file (the degradation lane or escapes
    // outside import territory) the guarded consult drops every
    // qualified canonical spelling, so a QUALIFIED CANONICAL occurrence
    // whose admitting-shape answer is non-empty is a DROPPED name,
    // never an absent one — the site declines
    // (qualifier_mirror_unattributed at every consumer), never a
    // successful empty that defaults the bean name. Foreign spellings
    // and value-less shapes keep the designed suppressions; the
    // unguarded arms (null file) never reach this arm. This fallback
    // IS the mirror predicate: a paired usable mirror answered above.
    if (guarded
        && escapeDeclinedQualifiedQualifierName(file, source, matcher, occurrence)) {
      return false;
    }
    result.addAll(SourceMetadataScanner.annotationQualifiers(
        guarded ? file : null, source, matcher));
    return true;
  }

  /**
   * CR-R11 (5064147775): whether this textual occurrence is a QUALIFIED
   * CANONICAL name-bearing qualifier annotation on an escape-blind
   * file — the guarded consult's certain drop on the degradation lane
   * and for escapes outside import territory (the LOCAL trigger is
   * the blanket approximation: it also fires on import-position-escape
   * files where the consult admits — over-decline, the threading-
   * family residual). The canonical set is REUSED from the
   * spring-bean table; the admitting-shape answer is the null-file
   * consult (the escape-free answer). Cheapest first: the capture
   * filters, the table lookup, and the uncached whole-file escape
   * scan (the null-scanner fileScoped routing) all run BEFORE the
   * admitting-answer consult, so the answer is evaluated once on
   * every path EXCEPT the value-less shape (a qualified canonical
   * occurrence whose admitting answer is empty runs the probe and
   * then falls through to the guarded call - both consults, no
   * decline); the decline path evaluates the probe alone.
   */
  private static boolean escapeDeclinedQualifiedQualifierName(
      SourceMetadataScannerState.SourceFile file,
      String source,
      Matcher matcher,
      SourceMetadataScannerState.ParsedAnnotation occurrence) {
    if (file == null) {
      return false;
    }
    String capture = SourceMetadataScannerState.normalizedAnnotationCapture(
        matcher.group(1), source, matcher.end());
    if (capture == null || !capture.contains(".")) {
      return false;
    }
    List<String> canonical =
        SourceMetadataScannerState.SPRING_BEAN_ANNOTATION_TYPES.get(
            occurrence.name());
    if (canonical == null || !canonical.contains(capture)) {
      return false;
    }
    if (!MintArbitrationImportGuards.unicodeEscapePresent(null, file)) {
      return false;
    }
    return !SourceMetadataScanner.annotationQualifiers(null, source, matcher)
        .isEmpty();
  }

  /**
   * The enrichment's site context (round 17, the PMD-forced
   * extraction): the scanner/owner/file triple the owner-aware
   * canonical Resource consult needs. Behavior-identical
   * parameter bundling — receipted per the AGENTS placement rule.
   */
  record InjectionSiteContext(
      SourceMetadataScanner scanner,
      String owner,
      SourceMetadataScannerState.SourceFile file) {}

  /**
   * Qualifier table plus the injection enrichment derivations. The
   * {@code wildcardResourceAdmit} flag (#340 CR1, thread 4980952563;
   * recomputed independently #340 CR3, thread 4981861813; lands with
   * the S2a slice, #353) carries the mint site's per-marker Resource
   * binding decision: the WILDCARD binding is canonically bound even
   * though the canonical consult alone cannot see a
   * wildcard-bound spelling — the flag ORs into the default-name
   * enrichment's Resource conjunct. Round 17 (CodeRabbit thread
   * 5039303628): the conjunct's CANONICAL side is the OWNER-AWARE,
   * MARKER-SPECIFIC {@code AnnotationSurfaceRegistry
   * .resourceAnnotationDeclared} — the former shadow-blind
   * {@code hasCanonicalResourceAnnotation} (import + occurrence)
   * fabricated {@code ResourceDefault:} for a member-declared
   * {@code @interface Resource} shadowing the canonical import on
   * a wildcard-admitted point; qualified canonical spellings and
   * unshadowed simples admit as before (k222/k230). It is computed FOR the Resource
   * marker itself ({@link MintArbitration#wildcardResourceAdmitted}),
   * at BOTH mint sites, independent of which marker admitted the
   * point (a mixed {@code @Inject @Resource} declaration keeps the
   * default name). OCR neutral-charter pass (ba73f9bb, R6-2): the
   * flag is now a LAZY {@code BooleanSupplier} — the consult (and its
   * canonical pre-check) fires only inside the enrichment when the
   * qualifier table is non-empty; the empty-families shape pays
   * nothing. The CR3 contract (computed for the Resource marker,
   * never the admitting row) is unchanged — it holds whenever the
   * enrichment runs. The two production callers are
   * the mint sites (InjectionMemberScanning); both pass the lazy
   * supplier.
   */
  static Optional<List<String>> injectionQualifiers(
      InjectionSiteContext site,
      String block,
      List<JavacSourceSymbolIndex.AnnotationInfo> mirrors,
      String defaultName,
      boolean cdi,
      boolean setterMethod,
      java.util.function.BooleanSupplier wildcardResourceAdmit) {
    SourceMetadataScannerState.SourceFile file = site.file();
    // The guarded=false call is deliberate: the injection delegation
    // rides the UNGUARDED consult (the null-file fail-open admits
    // qualified canonical spellings with no root-shadow check on
    // escape-bearing files) — the same @jakarta.inject.Named that
    // declines the BEAN declaration publishes as a real requested
    // qualifier at an injection point. The asymmetry is the standing
    // admit-direction residual (TL16's null-file receipt); the
    // decline conjunct never arms here.
    return qualifiers(file, block, mirrors, false).map(families -> {
      List<String> result = new ArrayList<>(families);
      // The enrichment triggers reproduce the textual simple-name
      // semantics over the raw block, exactly as the textual path does.
      boolean hasNamed = block != null
          && SourceMetadataScanner.hasAnnotation(block, "Named");
      if (cdi && hasNamed) {
        for (int index = 0; index < result.size(); index++) {
          if (result.get(index).equals("Named:") && !defaultName.isBlank()) {
            result.set(index, "Named:" + defaultName);
          }
        }
      }
      // Round 17 (CodeRabbit thread 5039303628): the canonical
      // decision is the OWNER-AWARE registry consult — the former
      // hasCanonicalResourceAnnotation (import + occurrence,
      // shadow-blind) fabricated ResourceDefault: for a
      // member-declared @interface Resource shadowing the canonical
      // import on a wildcard-admitted point. The consult is
      // MARKER-SPECIFIC (the Resource row) and carries the same
      // owner-scoped shadow rejection the mint disjunction uses;
      // qualified canonical spellings and unshadowed simples admit
      // as before (k222/k230).
      boolean hasResource = block != null
          && (AnnotationSurfaceRegistry.resourceAnnotationDeclared(
                  site.scanner(), file, site.owner(), block)
              || wildcardResourceAdmit.getAsBoolean());
      if (hasResource
          && result.stream().noneMatch(value -> value.startsWith("Resource:"))) {
        result.add("ResourceDefault:" + setterDefaultName(defaultName, setterMethod));
      }
      return List.copyOf(result);
    });
  }

  /**
   * Reports whether a mirror can stand in for its textual occurrence: the
   * rendered values must be usable (no unquoted nested annotation or
   * unresolved {@code <error>}), and a value-less mirror (javac drops the
   * element values of error-typed annotations) must face an occurrence
   * that carried no arguments.
   */
  private static boolean mirrorCanReplace(
      JavacSourceSymbolIndex.AnnotationInfo mirror, String block) {
    if (!JavacFrameworkAnnotations.renderIsUsable(
        JavacFrameworkAnnotations.renderedArguments(mirror))) {
      return false;
    }
    return !mirror.values().isEmpty() || !hasTextualArguments(
        block, JavacFrameworkAnnotations.simpleName(mirror));
  }

  /** Reports whether the textual occurrences of one name carry arguments. */
  private static boolean hasTextualArguments(String block, String name) {
    if (block == null) {
      return false;
    }
    return SourceMetadataScanner.annotationArguments(block, name).stream()
        .anyMatch(args -> !args.isBlank());
  }

  /**
   * Removes and returns the mirror one textual occurrence denotes, if any.
   * An ASCII-prefix match (a {@code Family$k}-style name whose capture
   * stopped at the {@code $} or non-ASCII character) is valid only when
   * the occurrence itself carries no arguments: a value-bearing
   * {@code @Named("x")} occurrence whose own mirror was dropped (unresolved
   * types are absent from the mirrors on some compilers) must not consume
   * a {@code Named$k} mirror and silently replace its fact. Field-site
   * blocks can truncate at the {@code $}, so the occurrence's own parsed
   * arguments — not the block's spelling — carry the decision.
   */
  private static JavacSourceSymbolIndex.AnnotationInfo takeMirror(
      List<JavacSourceSymbolIndex.AnnotationInfo> remaining,
      Matcher matcher,
      SourceMetadataScannerState.ParsedAnnotation occurrence) {
    String occurrenceArguments = occurrence.arguments();
    // #300: the pairing key is the NORMALIZED capture (whitespace is
    // always dot-adjacent); malformed/past-bound captures were declined
    // by the walk before reaching here.
    // Receipt: an identifier-ignorable control inside this capture
    // stays in the raw capture while javac drops the whole ignorable
    // class mid-token UNIFORMLY (the boundary-probe correction:
    // `import ja\u200Cva.util.List` resolves, exit 0) — the
    // raw/normalized mismatch fails the mirror pairing: a decline,
    // never a mint.
    String capture = matcher.group(1).replaceAll("\\s+", "");
    for (int index = 0; index < remaining.size(); index++) {
      if (captureMatches(remaining.get(index), capture, occurrenceArguments)) {
        return remaining.remove(index);
      }
    }
    return null;
  }

  /**
   * Reports whether one textual capture can denote one mirror. #300
   * (contract item 7): a QUALIFIED capture matches ONLY by full canonical
   * name — the qualified spelling IS the identity; no {@code endsWith},
   * no {@code asciiPrefix} fallback (a foreign qualified occurrence must
   * never consume a same-simple-named mirror and fabricate its
   * qualifier). The mismatch leaves the mirror in {@code remaining},
   * which declines the site — abstention is the safe direction.
   */
  private static boolean captureMatches(
      JavacSourceSymbolIndex.AnnotationInfo mirror,
      String capture,
      String occurrenceArguments) {
    if (capture.contains(".")) {
      return mirror.canonicalName().equals(capture);
    }
    String mirrorName = JavacFrameworkAnnotations.simpleName(mirror);
    // REVIEW_300_01: the `endsWith("." + mirrorName)` arm of the pre-#300
    // rule is unreachable for SIMPLE captures (they contain no dot) —
    // the qualified captures it served are routed to the canonical arm
    // above; removed as dead code, behavior identical.
    if (mirrorName.equals(capture)) {
      return true;
    }
    String prefix = asciiPrefix(mirrorName);
    return !prefix.isEmpty() && !prefix.equals(mirrorName)
        && prefix.equals(capture) && occurrenceArguments.isBlank();
  }

  /** Returns the maximal ASCII prefix the textual pattern could capture. */
  private static String asciiPrefix(String name) {
    if (name.isEmpty() || !isAsciiIdentifierStart(name.charAt(0))) {
      return "";
    }
    int end = 1;
    while (end < name.length() && isAsciiWord(name.charAt(end))) {
      end++;
    }
    return name.substring(0, end);
  }

  private static boolean isAsciiIdentifierStart(char character) {
    return (character >= 'a' && character <= 'z')
        || (character >= 'A' && character <= 'Z') || character == '_';
  }

  private static boolean isAsciiWord(char character) {
    return isAsciiIdentifierStart(character)
        || (character >= '0' && character <= '9');
  }

  /** Applies the setter-property decapitalize rule of the textual path. */
  private static String setterDefaultName(String name, boolean setterMethod) {
    if (!setterMethod || !name.startsWith("set") || name.length() <= 3) {
      return name;
    }
    String property = name.substring(3);
    if (property.length() < 2
        || !Character.isUpperCase(property.charAt(0))
        || !Character.isUpperCase(property.charAt(1))) {
      return Character.toLowerCase(property.charAt(0)) + property.substring(1);
    }
    return property;
  }
}
