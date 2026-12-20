package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer05 extends SourceMetadataScannerTextLayer04 {

  SourceMetadataScannerTextLayer05(AnalysisContext context) {
    super(context);
  }



  /** Checks whether a simple {@code @Produces} resolves to a CDI import. */
static boolean importsCdiProducer(SourceFile file) {
    // #300: ws-qualified imports are legal Java (JLS 6.5.2) and resolve
    // like the compact spelling; the capture is normalized (whitespace is
    // always dot-adjacent) before the table lookups. The `*` rides in
    // the segment classes so the single pattern spans explicit and
    // on-demand bodies (the pre-#300 optional `.*` group, same capture
    // semantics). #340 CR3 (thread 4981861849): the ONE parser joins
    // the forward token scan (see CDI_PRODUCER_IMPORT below) — the
    // k198 name-distinctness control is UNCHANGED by the class
    // switch: a substantive mark (U+0301) is ACCEPTED in a capture
    // (legal identifier part, as the former \p{M} already was) and
    // normalizeAnnotationText still strips only IGNORABLES, so
    // `cafe\u0301` and `café` stay DIFFERENT names at every
    // comparison (normalize-before-precedence). The walk-local arms
    // staying ASCII is the #246 receipt.
    CdiProducerImports imports = cdiProducerImports(file);
    if (imports.explicitOther()) {
      return false;
    }
    if (imports.explicitCdi()) {
      return true;
    }
    return imports.cdiWildcard();
  }

  /** The ONE tolerant CDI-producer import pattern (see the tolerance receipts above). */
  private static final Pattern CDI_PRODUCER_IMPORT = Pattern.compile(
      // #340 CR3 (thread 4981861849, both sub-findings): ONE FORWARD
      // TOKEN SCAN, the extractOnDemandImportPackages twin — the
      // segment classes ARE Java's own identifier classes
      // (\p{javaJavaIdentifierStart}/\p{javaJavaIdentifierPart},
      // Character.isJavaIdentifierStart/Part semantics: connector
      // punctuation U+203F and letter numbers U+2163 included) with
      // `*` riding the part positions (the on-demand body REQUIRES
      // it). Dot rides in NO segment class: every dot is consumed by
      // exactly ONE possessive `\s*\.\s*` alternation, UNBOUNDED —
      // compact, spaced, and first-dot-spaced bodies of ANY dot
      // count parse whole (the former dot-in-first-class +
      // {0,64}-tail shape dropped a first-dot-spaced 65-dot line).
      // No backtracking: segment classes disjoint from `\s`/`.`/
      // `*`, a failing match is a single linear pass (the tightDot
      // probes, spaced twins included, @Timeout-pinned; the former
      // REVIEW_340_CR1_2 super-linear receipt was the dot-in-tail
      // AMBIGUITY — both the class and the alternation could eat a
      // dot — which the disjoint forward scan removes by
      // construction).
      "(?m)\\bimport\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}*]*+"
          + "(?:\\s*+\\.\\s*+"
          + "[\\p{javaJavaIdentifierStart}*][\\p{javaJavaIdentifierPart}*]*+)*+)\\s*;");

  /** One parsed CDI-producer import decision (the shared parser's flags). */
  private record CdiProducerImports(
      boolean explicitCdi, boolean explicitOther, boolean cdiWildcard) {}

  /**
   * PR #366 CR1 (thread 4994833894): the loose import-line shape for
   * the MALFORMED-visibility arm. Line-bounded body (`[^;\n]` — a
   * missing-semicolon import followed by code is INVISIBLE here, a
   * receipted S2b-arbiter residual), `\s+` after the keyword may cross
   * newlines (legal `import\na.b;`), and STATIC lines are excluded
   * at EVERY spacing (the `\s++` possessive cannot backtrack past
   * the `(?!static\b)` gate — a multi-space
   * `import   static x..y;` spelling is excluded exactly like the
   * compact one; the T-5/#350 kind gate owns static shapes, and a
   * MALFORMED static line stays invisible HERE by design: main was
   * equally blind to it, receipted S2b/T-5 territory). Linear by
   * construction (a single greedy class plus a literal tail).
   */
  private static final Pattern LOOSE_IMPORT_LINE = Pattern.compile(
      "(?m)\\bimport\\s++(?!static\\b)([^;\\n]*);");

  /** The malformed-body charset filter (main-parity, see below). */
  private static final Pattern MALFORMED_BODY_CHARS = Pattern.compile(
      "[\\p{javaJavaIdentifierPart}.\\s]+");

  /**
   * PR #366 CR1 (thread 4994833894) — the malformed-explicit-import
   * visibility arm. MAIN's dot-in-class capture saw a malformed
   * explicit line such as {@code import foreign..Produces;} whole and
   * armed the explicit-foreign refusal; the #340 forward token scan
   * (dot in NO segment class) drops the line entirely, so a CDI
   * wildcard could false-admit a producer on a non-compiling file
   * (RED receipt: {@code demo.Host#make()} formed pre-fix; main
   * declined). PLAN-302 :513-521 rules the direction: malformed
   * import lines yield DECLINE, never admit.
   *
   * <p>The arm re-derives the malformed set from the SAME view both
   * parses read (the literal-masked structural source): a loose line
   * is MALFORMED when the well-formed pattern (passed by the caller —
   * TL05 passes {@link #CDI_PRODUCER_IMPORT}, textually identical to
   * TL06's on-demand pattern; the identity is the drift receipt) does
   * not match at the loose match's start ({@code lookingAt} — an
   * embedded second import cannot legitimize a missing semicolon).
   *
   * <p>Entries are recorded dot-adjacent-whitespace-collapsed ONLY
   * ({@code \s*\.\s*} → {@code .}): intra-segment whitespace
   * SURVIVES as the defect marker, so an entry structurally can never
   * equal a well-formed FQN (its defect — an empty segment, an
   * illegal segment start, or intra-segment whitespace/ignorables —
   * survives the collapse; ignorables are retained, never stripped).
   * Admit-side consumers comparing by raw EQUALITY (TL16 Resource,
   * FMM String/Quarkus, JavacFrameworkQualifierTable,
   * FrameworkLayer00) are therefore unreachable from malformed data.
   * Two consumers mint by COUNT, not equality — TL14's and TL21's
   * `size()==1` resolvers can return a malformed entry (e.g.
   * `my..Widget`) as a resolved type FQN. That mint is MAIN-PARITY
   * pre-existing (main's dot-in-class capture fed them the same
   * garbage; the S1 forward scan had accidentally closed it), never
   * canonical, and stays the S2b unparsedImportMentions arbiter's
   * territory — receipted, not fixed here (out of the thread's
   * producer-path ask).
   * Punctuation garbage fails the charset filter and stays invisible
   * (main-parity); {@code import ;} is skipped (noise, main-parity).
   * The one superset entry ({@code a.A import b.B} → the space
   * retained, never an FQN) is decline-direction only.
   */
  private static List<String> rawMalformedBodies(String source, Pattern wellFormed) {
    List<String> bodies = new ArrayList<>();
    Matcher loose = LOOSE_IMPORT_LINE.matcher(source);
    while (loose.find()) {
      String body = loose.group(1);
      if (body.isBlank()) {
        continue;
      }
      if (wellFormed.matcher(loose.group()).lookingAt()) {
        continue;
      }
      bodies.add(body);
    }
    return bodies;
  }

  /** Whether ANY malformed (non-blank-body) import line exists in the view. */
  static boolean malformedImportPresent(String source, Pattern wellFormed) {
    return !rawMalformedBodies(source, wellFormed).isEmpty();
  }

  /**
   * The raw malformed entries (dot-adjacent collapse, intra-segment
   * whitespace/ignorables retained, charset-filtered) for the
   * explicit-import name set — restoring MAIN's visibility so the
   * emptiness/size semantics of every {@code importedTypes} consumer
   * (ASW's isEmpty-as-PROOF, FrameworkLayer00/TL21 size gates,
   * InheritedSuperclassResolution's same-package gate) hold again.
   * NOT subject to the charset filter: {@link #malformedImportPresent}
   * refuses the producer path on ANY malformed line (a broader
   * over-decline surface than the entry set, receipted fail-closed
   * per PLAN-302 :513-521 — a non-compiling file declines ALL its
   * {@code @Produces} producers, including legally-imported ones).
   */
  static List<String> malformedImportEntries(String source, Pattern wellFormed) {
    List<String> result = new ArrayList<>();
    for (String body : rawMalformedBodies(source, wellFormed)) {
      String trimmed = body.strip();
      if (!MALFORMED_BODY_CHARS.matcher(trimmed).matches()) {
        continue;
      }
      result.add(trimmed.replaceAll("\\s*\\.\\s*", "."));
    }
    return result;
  }

  /**
   * The ONE tolerant parse of the file's import lines for both CDI
   * producer decisions (#302 D5 — the #246 §CR1 P4 "one import parser
   * for both decisions" discipline completed): explicit-canonical,
   * explicit-foreign, and the on-demand/wildcard arm, over the
   * ignorable-tolerant segment classes (see {@link #importsCdiProducer}
   * for the tolerance receipts).
   */
  private static CdiProducerImports cdiProducerImports(SourceFile file) {
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    // PR #366 CR1 (thread 4994833894): REFUSAL-ONLY malformed arm —
    // any malformed import line refuses the producer admit (never
    // explicitCdi, never cdiWildcard: a non-compiling file's bindings
    // are unprovable, PLAN-302 :513-521). Main saw these lines
    // (dot-in-class capture); the arbiter's unparsedImportMentions
    // guard that formalizes this file-wide rides the S2b slice.
    boolean malformedPresent =
        malformedImportPresent(masked, CDI_PRODUCER_IMPORT);
    Matcher matcher = CDI_PRODUCER_IMPORT.matcher(masked);
    boolean explicitCdi = false;
    boolean explicitOther = false;
    boolean cdiWildcard = false;
    while (matcher.find()) {
      String imported =
          SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      if (CDI_PRODUCER_ANNOTATIONS.contains(imported)) {
        explicitCdi = true;
      } else if (imported.endsWith(".Produces")) {
        explicitOther = true;
      }
      if (imported.equals("jakarta.enterprise.inject.*")
          || imported.equals("javax.enterprise.inject.*")) {
        cdiWildcard = true;
      }
    }
    return new CdiProducerImports(
        explicitCdi, explicitOther || malformedPresent, cdiWildcard);
  }

  /**
   * Whether the file carries an on-demand CDI-producer import (the ONE
   * parser's {@code cdiWildcard} arm, #302 D5): the #246 §CR1 P4 "one
   * import parser for both decisions" discipline completed — the
   * producer walk's former LITERAL-KEYWORD regex
   * ({@code (?:jakarta|javax)...inject.*;}) is DELETED in favor of this
   * delegate. The keyword-internal/ignorable-inconsistency class
   * (REVIEW_302_3 finding 2: {@code jakart\u200Ca} would admit through
   * the widened capture while the literal matcher missed it,
   * under-firing the shadow and false-admitting a producer) dies BY
   * CONSTRUCTION — one parse, one tolerance, both consumers.
   */
  static boolean wildcardCdiImporter(SourceFile file) {
    return cdiProducerImports(file).cdiWildcard();
  }

  /**
   * #340 CR2 (thread 4981606956): whether the file carries an EXPLICIT
   * canonical single-type CDI-producer import (the ONE parser's
   * {@code explicitCdi} arm — never a second tolerance). The producer
   * wildcard shadow's cross-file arm gates on it: JLS 6.4.1 keeps a
   * single-type import AUTHORITATIVE over a same-package namesake, so
   * the shadow fires only on the wildcard-only path. That cross-file
   * consumer (QualifiedCanonicalResolution) rides the S2b slice of
   * the #352 split — carried here with TL05's full #340 hunks, it is
   * not yet consulted in this tree (interim deadness receipted).
   */
  static boolean explicitCdiProducerImport(SourceFile file) {
    return cdiProducerImports(file).explicitCdi();
  }

  /** Extracts the annotation type name from its source spelling. */
static String annotationType(String source) {
    String normalized = source == null ? "" : source.trim();
    if (normalized.startsWith("@")) {
      normalized = normalized.substring(1);
    }
    int opening = normalized.indexOf('(');
    return opening < 0 ? normalized : normalized.substring(0, opening).trim();
  }

static String stripComments(String source) {
    return JavaSourceText.stripComments(source);
  }

static String maskStringLiterals(String source) {
    return JavaSourceText.maskStringLiterals(source);
  }

  /** Removes nested generic arguments from a declaration without leaving trailing brackets. */
static String stripBalancedGenericArguments(String source) {
    StringBuilder result = new StringBuilder(source.length());
    int depth = 0;
    for (int index = 0; index < source.length(); index++) {
      char character = source.charAt(index);
      if (character == '<') {
        depth++;
      } else if (character == '>' && depth > 0) {
        depth--;
      } else if (depth == 0) {
        result.append(character);
      }
    }
    return result.toString();
  }

static int matchingDelimiter(String source, int opening, char open, char close) {
    return JavaSourceText.matchingDelimiter(source, opening, open, close);
  }

  /** Normalizes common media type constants and literals. */
static String mediaType(String value) {
    String normalized = value.trim();
    String constant = normalized.substring(normalized.lastIndexOf('.') + 1);
    if (constant.endsWith("_VALUE")) {
      constant = constant.substring(0, constant.length() - "_VALUE".length());
    }
    normalized = switch (constant) {
      case "APPLICATION_JSON" -> "application/json";
      case "APPLICATION_XML" -> "application/xml";
      case "APPLICATION_FORM_URLENCODED" -> "application/x-www-form-urlencoded";
      case "MULTIPART_FORM_DATA" -> "multipart/form-data";
      case "TEXT_PLAIN" -> "text/plain";
      case "ALL" -> "*/*";
      default -> normalized;
    };
    if (normalized.endsWith("_VALUE")) {
      normalized = normalized.substring(0, normalized.length() - "_VALUE".length());
    }
    return normalized.toLowerCase(Locale.ROOT);
  }

  /** Merges annotation values without duplicates. */
static List<String> mergeValues(List<String> first, List<String> second) {
    LinkedHashSet<String> result = new LinkedHashSet<>(first);
    result.addAll(second);
    return List.copyOf(result);
  }

static List<String> overrideValues(List<String> inherited, List<String> declared) {
    return declared.isEmpty() ? inherited : declared;
  }

  /** Joins route path fragments and normalizes their slash boundaries. */
static String joinPath(String prefix, String suffix) {
    String left = prefix == null || prefix.isBlank() ? "" : prefix.trim();
    String right = suffix == null || suffix.isBlank() ? "" : suffix.trim();
    if (left.isEmpty() && right.isEmpty()) {
      return "/";
    }
    String joined = (left + "/" + right).replaceAll("/{2,}", "/");
    if (!joined.startsWith("/")) {
      joined = "/" + joined;
    }
    return joined.length() > 1 && joined.endsWith("/") ? joined.substring(0, joined.length() - 1) : joined;
  }
}
