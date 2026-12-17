package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer07 extends SourceMetadataScannerTextLayer06 {

  SourceMetadataScannerTextLayer07(AnalysisContext context) {
    super(context);
  }



static Optional<DeclarationScope> resourceScope(String source, int declaration) {
    Matcher matcher = Pattern.compile("\\btry\\s*\\(").matcher(source);
    while (matcher.find()) {
      int opening = matcher.end() - 1;
      int closing = matchingDelimiter(source, opening, '(', ')');
      if (closing < 0 || declaration <= opening || declaration >= closing
          || !topLevelResourceDeclaration(source, opening, declaration)) {
        continue;
      }
      int bodyStart = skipWhitespace(source, closing + 1);
      if (bodyStart < source.length() && source.charAt(bodyStart) == '{') {
        int bodyEnd = matchingDelimiter(source, bodyStart, '{', '}');
        return Optional.ofNullable(bodyEnd < 0 ? null : new DeclarationScope(declaration, bodyEnd));
      }
    }
    return Optional.empty();
  }

static int labelEnd(String source, int start) {
    int position = start;
    if (position >= source.length() || !Character.isJavaIdentifierStart(source.charAt(position))) {
      return -1;
    }
    position++;
    while (position < source.length() && Character.isJavaIdentifierPart(source.charAt(position))) {
      position++;
    }
    position = skipWhitespace(source, position);
    return position < source.length() && source.charAt(position) == ':' ? position + 1 : -1;
  }

static boolean quotedArgumentIsFirst(String source, int start, int closing) {
    int remainder = skipWhitespace(source, start);
    return remainder >= closing || source.charAt(remainder) == ',';
  }

  /** Reads source text and derives its package and top-level type identity. */
  SourceFile read(Path path, AnalysisContext.SourceRoot root) {
    String source = readSource(path);
    String structuralSource = stripComments(source);
    String maskedStructuralSource = maskStringLiterals(structuralSource);
    Matcher packageMatcher = PACKAGE.matcher(maskedStructuralSource);
    boolean hasPackage = packageMatcher.find();
    String packageName = hasPackage
        ? packageMatcher.group(1).replaceAll("\\s+", "") : "";
    // Issue #165: a compact source file (JEP 512, final in JDK 25) has
    // UNENCLOSED member content — methods and fields at top level, members
    // of an implicitly declared class named after the file. Detection and
    // routing live in CompactSourceFileDetection (the PMD-forced
    // extraction; behavior identical, probe receipts in PLAN-165 §2.5);
    // the implicit name is derived from the FILE, never from a nested
    // member type, which closes the wrong-owner attribution path.
    String implicitName =
        CompactSourceFileDetection.implicitlyDeclaredClassName(path);
    if (implicitName != null
        && context.javaRelease() >= 25
        && !hasPackage
        && CompactSourceFileDetection.hasUnenclosedMethodDeclaration(
            maskedStructuralSource)) {
      return new SourceFile(
          path,
          context.displayPath(path),
          source,
          structuralSource,
          packageName,
          implicitName,
          implicitName,
          0,
          root.generated(),
          true);
    }
    Matcher typeMatcher = TYPE.matcher(maskedStructuralSource);
    if (!typeMatcher.find()) {
      throw new IllegalStateException("Java source has no top-level type: " + path);
    }
    String simpleName = typeMatcher.group(1);
    String typeName = packageName.isBlank() ? simpleName : packageName + "." + simpleName;
    return new SourceFile(
        path,
        context.displayPath(path),
        source,
        structuralSource,
        packageName,
        typeName,
        simpleName,
        typeMatcher.start(),
        root.generated(),
        false);
  }


  /**
   * Masks annotation arguments so method declaration scanning remains bounded.
   *
   * <p>#238 seed (S0, the class-sweep root fix): the argument mask is
   * applied to the LITERAL- AND COMMENT-SAFE form of the source —
   * argMask(maskStringLiterals(stripComments(source))) — so EVERY
   * call site inherits the discipline. Before this, a string
   * literal containing {@code "@c(} could desync the delimiter
   * quote-state (the pseudo-match pairs with a {@code ")"} in a
   * SECOND literal) and blank REAL tokens far into the surrounding
   * text — veto tokens, method and constructor declarations,
   * modifiers, and classic-main parameter shapes. The three steps
   * are each 1:1 length-preserving, idempotent on their own
   * output, and byte-identical for literal- and comment-free input
   * (pinned by the K132 probe cell) — so external
   * stripComments/maskStringLiterals chains at the callers are
   * REDUNDANT-BUT-HARMLESS and stay.
   */
static String maskAnnotationArguments(String source) {
    // #238 seed (S0): the internal chain — comments and literal
    // interiors are neutralized BEFORE the regex/delimiter pass, so
    // no pseudo-match can form inside a literal or comment (see the
    // method javadoc). All three steps are 1:1 length-preserving,
    // so position consumers are unaffected.
    String prepared =
        maskStringLiterals(stripComments(source == null ? "" : source));
    char[] masked = prepared.toCharArray();
    // Issue #250 CodeRabbit round 1 (PR #252 discussion_r4901749612):
    // the annotation-NAME class is the JLS 3.8 identifier classes —
    // `\p{javaJavaIdentifierStart}`/`\p{javaJavaIdentifierPart}` map
    // exactly to Character.isJavaIdentifierStart/Part, so Unicode
    // letters and `$` count. The pre-fix `[A-Za-z_][\w.]*` was
    // ASCII-only WITHOUT `$`, letting a legal `@Ωx(@ApplicationScoped)`
    // carrier slip past the mask (the nested VALUE kept firing the
    // masked-marker checks in cdiBean/hasInjectionAnnotation). STRICT
    // SUPERSET, audited per PLAN-250 §9.1: ASCII behavior byte-identical
    // EXCEPT `$`/Unicode in annotation-NAME position, which GAIN masking
    // (decline-safe direction); the suite's single arg-bearing `$`-named
    // annotation (@Named$k, JavacFrameworkAnnotationMigrationTest:1021)
    // is pinned by State:99's ASCII INJECT_FIELD arm over RAW source,
    // never by this masker.
    // Issue #250 CodeRabbit round 2 (whitespace in qualified annotation
    // names): `@ demo . Carrier(@Scope)` COMPILES (JLS 3.5 token
    // separation; JLS 6.5 qualified-name joins carry whitespace), so
    // the name pattern tolerates whitespace after the `@` and around
    // the dots. The dot-join group is BOUNDED {0,64}: the unbounded
    // form StackOverflowErrors java.util.regex at ~8k joins on hostile
    // input (Loop.match ~6 frames/iteration — reachable input, since
    // the textual scanner reads files that fail advisory javac); the
    // bound is behavior-neutral on every realistic name, and a shape
    // exceeding 64 WHITESPACE-JOINS stops mid-name so the paren scan
    // declines — pinned by AnnotationMarkerPolicyTest's
    // bound64/bound65/hostile-9k cells (impl-review round 1's NIT: the
    // bound counts ws-joins, not segments — tight dots collapse into
    // one iteration because the tail class admits the dot, so a long
    // TIGHT name masks fully; the cells pin the actual mechanism). Strict superset of the round-1 pattern (probed: 47-cell
    // differential + whole-corpus walk, zero divergences); whitespace
    // INSIDE a simple name is deliberately not covered — the group
    // requires a dot at every join (`@Fo o` is two JLS 3.5 tokens).
    // #280 R15 T8 (4935586465) — RECEIPTED EXEMPT from the per-segment
    // backtracking sweep: this masker's tail class carries dots in BOTH
    // the bracket class and the repeated group (the two-owners-per-dot
    // shape the seam's fix targets), but the pattern has NO failing
    // continuation — it ends after the bounded group, so find() always
    // succeeds greedily at every @+identifier-start and the
    // dot-ownership ambiguity is never explored (probed: 2,000 spaced
    // joins and 3,000 all-fail positions both 0 ms; commit 00c482e7).
    // The {0,64} bound above caps StackOverflow only; the failed-match
    // time was never at risk here. The occurrence seam (TextLayer09) —
    // which HAS a failing continuation through its name conjunct —
    // carries the per-segment form; this site is the masker,
    // decline-safe, outside that class.
    Matcher matcher =
        Pattern.compile(
            "@\\s*\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}]*(?:\\s*\\.\\s*[\\p{javaJavaIdentifierPart}.]*){0,64}")
            .matcher(prepared);
    while (matcher.find()) {
      int opening = matcher.end();
      while (opening < prepared.length() && Character.isWhitespace(prepared.charAt(opening))) {
        opening++;
      }
      if (opening >= prepared.length() || prepared.charAt(opening) != '(') {
        continue;
      }
      int closing = matchingDelimiter(prepared, opening, '(', ')');
      if (closing < 0) {
        continue;
      }
      masked[opening] = ' ';
      masked[closing] = ' ';
      for (int index = opening + 1; index < closing; index++) {
        if (prepared.charAt(index) != '\n' && prepared.charAt(index) != '\r') {
          masked[index] = ' ';
        }
      }
    }
    return new String(masked);
  }

static int skipExplicitTypeArguments(String source, int position) {
    if (position >= source.length() || source.charAt(position) != '<') {
      return position;
    }
    int closing = matchingGenericDelimiter(source, position);
    return closing < 0 ? -1 : skipWhitespace(source, closing + 1);
  }

static int skipConstructorTypeArguments(String source, int position) {
    if (position >= source.length() || source.charAt(position) != '<') {
      return position;
    }
    int closing = matchingGenericDelimiter(source, position);
    return closing < 0 ? -1 : skipWhitespace(source, closing + 1);
  }
}
