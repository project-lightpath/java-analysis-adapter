package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer09 extends SourceMetadataScannerTextLayer08 {

  SourceMetadataScannerTextLayer09(AnalysisContext context) {
    super(context);
  }



    /**
   * The per-segment LINEAR qualified-annotation-name form (#280 R15
   * T7/T8, 4935586449/4935586465): one owner per dot, empty segments
   * rejected, whitespace tolerated around the separators. Hoisted to
   * ONE named compile-time constant so every @-occurrence pattern in
   * src/main composes the SAME form and the class cannot drift (the
   * round's own transposed-copy rule; javac constant-folds it, so
   * every composed pattern is byte-identical to the former inline
   * spellings — the REFACTOR identity receipt). NEVER the [\\w.]*
   * form (the T8 backtracking class).
   */
  static final String ANNOTATION_QUALIFIED_NAME =
      "[A-Za-z_]\\w*(?:\\s*\\.\\s*[\\w$]\\w*)*";

/**
   * The ignorable-tolerant COMPLETE-Java-identifier occurrence tail
   * (CR3 §11.1 round-9 + R13 item E; #280 R15 T6/4935586439 hoisted
   * to a NAMED SHARED CONSTANT): a zero-width ignorable run followed
   * by the not-identifier-part boundary. U+200C is BOTH identifier
   * ignorable AND an identifier part (probe-verified), so the run
   * consumes it and the boundary fires — `@Observes<U+200C>` IS the
   * annotation Observes — while substantive suffixes (`$Other`) stay
   * rejected. EVERY arm that decides whether an @-name occurrence is
   * a given annotation must CONSULT this constant, never hand-copy
   * the regex (the transposed-copy drift rule, R14 REV 3): the
   * occurrence scanner here and the @Observes shadow rejection in
   * InheritedObserverScanning.simpleObservesBlanked (K227).
   */
  static final String IGNORABLE_TOLERANT_TAIL =
      "(?=(?:\\p{javaIdentifierIgnorable})*(?![\\p{javaJavaIdentifierPart}]))";

  /** Finds annotation occurrences with balanced argument extraction. */
static List<AnnotationOccurrence> annotationOccurrences(String block, String name) {
    List<AnnotationOccurrence> result = new ArrayList<>();
    String source = stripComments(block == null ? "" : block);
    String searchSource = maskStringLiterals(source);
    // CR3 §11.1 (round-9, 4914576221 MAJOR — the truncated-occurrence
    // class): the tail is a COMPLETE-Java-identifier boundary, never an
    // ASCII \b — \b FIRES at the `$'/non-ASCII-word junction, so
    // `@Produces$Other' matched as `@Produces' (and `@Inject$Other' as
    // `@Inject'; the R8c Unicode-tail class rides the same seam —
    // `@Injecté' also matched), fabricating producer evidence and
    // injection points for a DIFFERENT annotation (the false-DEFINITE
    // class, probed by run: the truncated tails are blocked, every
    // genuine spelling — `@Produces x', `@Produces(', `@Produces;`,
    // the qualified `@jakarta.enterprise.inject.Produces` — is kept).
    // The SEAM fix covers every consumer: the compact producer check
    // (cdiProducerAnnotation), the canonical Inject checks
    // (canonicalAnnotationOccurrences, the wildcard leg's conjuncts),
    // the walk-local spaced admit, the mint, and the @Observes
    // occurrence streams (the class-sweep receipt, PLAN-243-CR3 §11.1).
    // PLAN-243-CR3-R13 items D+E (threads 4923679851/4923679877):
    // (D) the qualified prefix tolerates WHITESPACE around the
    // separators (`@jakarta . enterprise . inject . Produces` — the
    // method extractor accepts the declaration; the identity
    // normalization happens at annotationType, the consumer-sweep
    // seam); (E) the tail is a zero-width IGNORABLE run followed by
    // the complete-identifier boundary — U+200C is an identifier part
    // to javac, so `@Observes<U+200C>` IS the annotation Observes,
    // while substantive suffixes (`$Other`) stay rejected; the
    // zero-width form keeps matcher.end() after the NAME so the
    // recorded source never carries the ignorables (every
    // annotationType equality holds unchanged).
    // #280 R15 T8 (4935586465 — the per-segment LINEAR form): each
    // dot has ONE owner — `[A-Za-z_]\w*` then repeated
    // `\s*\.\s*[\w$]\w*` segments (never `[\w.]*`, which matches
    // dots in BOTH the segment tail and the repeated group → 2^k
    // splits on a rejected k-dot annotation). Growth-curve probe
    // receipt (k=16/20/24, rejected tail shape @a.a.….a.$X): old
    // 18ms -> 197ms -> 3,201ms (11-16x per +4 dots), new flat 0ms;
    // legal-identity receipted (every legal spelling — compact,
    // qualified, spaced-qualified, bare — byte-identical match);
    // ILLEGAL-INPUT DELTA receipted: `a..b` (empty segment) now
    // REJECTED by the old form's overmatch — unreachable from
    // compilable selected files.
    Matcher matcher = Pattern.compile(
        "@(?:" + ANNOTATION_QUALIFIED_NAME + "\\s*\\.\\s*)?" + Pattern.quote(name)
            + IGNORABLE_TOLERANT_TAIL).matcher(searchSource);
    while (matcher.find()) {
      int nameEnd = matcher.end();
      // #280 R15 T9 (4935586479): the argument cursor skips ONLY
      // identifier-ignorables — NEVER whitespace (the whitespace skip
      // stays on the '('-detection path below, so spaced legal
      // spellings record byte-identically to today). The zero-width
      // IGNORABLE_TOLERANT_TAIL leaves the ignorable run for THIS
      // cursor to consume.
      int ignorableCursor = nameEnd;
      while (ignorableCursor < source.length()
          && Character.isIdentifierIgnorable(source.charAt(ignorableCursor))) {
        ignorableCursor++;
      }
      int end = ignorableCursor;
      while (end < source.length() && Character.isWhitespace(source.charAt(end))) {
        end++;
      }
      String arguments = "";
      boolean argumentList = false;
      if (end < source.length() && source.charAt(end) == '(') {
        int closing = matchingDelimiter(source, end, '(', ')');
        if (closing < 0) {
          continue;
        }
        arguments = source.substring(end + 1, closing);
        end = closing + 1;
        argumentList = true;
      }
      // The SPLICE: when ignorables were skipped, the recorded source
      // carries the ignorable NOWHERE — the clean name through
      // matcher.end() plus the argument span from the post-ignorable
      // cursor (annotationType cuts at '(' and every canonical
      // comparison holds). With NO ignorables the recording is
      // EXACTLY today's substring(start, end) — byte-identical. The
      // no-argument-list branch records NAME-ONLY through
      // matcher.end() (byte-identical to today's name-only
      // recording; the two-substring form would throw on this
      // shape — cursor > end — the REV-7 probe).
      String recorded;
      if (!argumentList) {
        recorded = source.substring(matcher.start(), nameEnd);
      } else if (ignorableCursor == nameEnd) {
        recorded = source.substring(matcher.start(), end);
      } else {
        recorded = source.substring(matcher.start(), nameEnd)
            + source.substring(ignorableCursor, end);
      }
      result.add(new AnnotationOccurrence(
          arguments,
          recorded.replaceAll("\\s+", " ").trim()));
    }
    return List.copyOf(result);
  }

  /** Returns the outermost generic argument text from one declared type. */
static String genericArguments(String source) {
    int opening = source.indexOf('<');
    if (opening < 0) {
      return "";
    }
    int closing = matchingDelimiter(source, opening, '<', '>');
    return closing > opening ? source.substring(opening + 1, closing) : "";
  }

  /** Applies one on-demand import lookup to either source or JDK type candidates. */
static List<String> onDemandImportedTypeNames(
      String type, SourceFile sourceFile, Stream<String> candidates) {
    String simpleType = type;
    int nestedSeparator = type.indexOf('.');
    if (nestedSeparator >= 0) {
      simpleType = type.substring(0, nestedSeparator);
    }
    Set<String> packages = onDemandImportPackages(sourceFile);
    String suffix = type.substring(simpleType.length());
    String requestedSimpleType = simpleType;
    return candidates
        .filter(candidate -> packages.contains(packageName(candidate)))
        .filter(candidate -> qualifiedSimpleName(candidate).equals(requestedSimpleType))
        .map(candidate -> candidate + suffix)
        .distinct()
        .toList();
  }

  Optional<String> knownOwnerType(String normalized, SourceFile sourceFile) {
    if (normalized.equals("java.lang.Class") || normalized.equals("java.lang.reflect.Proxy")) {
      return Optional.of(normalized);
    }
    if (normalized.equals("java.lang.ClassLoader")
        || normalized.equals("java.lang.reflect.Method")
        || normalized.equals("java.lang.reflect.Constructor")
        || normalized.equals("java.lang.reflect.InvocationHandler")) {
      return Optional.of(normalized);
    }
    if (normalized.equals("Class")) {
      return Optional.of("java.lang.Class");
    }
    if (normalized.equals("Proxy") && hasOnDemandImport(sourceFile, "java.lang.reflect")) {
      return Optional.of("java.lang.reflect.Proxy");
    }
    return switch (normalized) {
      case "Method" -> Optional.of("java.lang.reflect.Method");
      case "Constructor" -> Optional.of("java.lang.reflect.Constructor");
      case "ClassLoader" -> Optional.of("java.lang.ClassLoader");
      case "InvocationHandler" -> Optional.of("java.lang.reflect.InvocationHandler");
      default -> Optional.empty();
    };
  }

static boolean isMethodTypeParameterPrefix(String prefix) {
    Set<String> modifiers = Set.of(
        "public", "protected", "private", "static", "final", "synchronized",
        "abstract", "native", "default", "strictfp");
    int index = 0;
    while (index < prefix.length()) {
      index = skipWhitespace(prefix, index);
      if (index >= prefix.length()) {
        return true;
      }
      if (prefix.charAt(index) == '@') {
        index = typeParameterAnnotationEnd(prefix, index);
        if (index < 0) {
          return false;
        }
        continue;
      }
      int tokenEnd = identifierEnd(prefix, index);
      if (tokenEnd == index || !modifiers.contains(prefix.substring(index, tokenEnd))) {
        return false;
      }
      index = tokenEnd;
    }
    return true;
  }

static String stripLeadingTypeParameterAnnotations(String parameter) {
    int index = 0;
    while (index < parameter.length()) {
      index = skipWhitespace(parameter, index);
      if (index >= parameter.length() || parameter.charAt(index) != '@') {
        break;
      }
      index = typeParameterAnnotationEnd(parameter, index);
      if (index < 0) {
        return parameter;
      }
    }
    return parameter.substring(index).trim();
  }

static void addInterfaceParents(
      List<String> result, String header, int extendsIndex, int permitsIndex) {
    if (extendsIndex >= 0) {
      int end = permitsIndex >= 0 ? permitsIndex : header.length();
      result.addAll(typeNames(header.substring(extendsIndex + "extends".length(), end)));
    }
  }
}
