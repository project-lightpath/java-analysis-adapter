package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A method's own {@code <...>} type-parameter clause, parsed from the
 * declaration header: no clause, every parsed name, or an abstention when
 * the clause cannot be parsed completely (an incomplete name set would let
 * a type variable resolve through imports instead of abstaining, reopening
 * the mirrored-overload derangement window).
 */
record JavacTypeParameterClause(boolean abstain, Set<String> names) {

  static JavacTypeParameterClause parse(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo declaration,
      String indexName) {
    String source = file.source();
    if (declaration.parameters().isEmpty()) {
      return none();
    }

    // R2-7: the masked overload carries the shared cached mask; the
    // file-taking form keeps the empty-parameter early return BEFORE
    // the whole-file mask (R7-6 — a no-arg method never pays it).
    return parse(
        SourceMetadataScanner.maskStringLiterals(
            SourceMetadataScanner.stripComments(source)),
        declaration, indexName);
  }

  /**
   * The masked-source variant (the R2-7 perf fold, #319): the caller
   * supplies the shared cached mask
   * ({@link SourceMetadataScannerFileExtracts#literalMaskedSource} —
   * the identical pipeline, both offset-preserving); behavior
   * identical to the file-taking form.
   */
  static JavacTypeParameterClause parse(
      String masked,
      SourceMetadataScannerState.MethodInfo declaration,
      String indexName) {
    if (declaration.parameters() == null
        || declaration.parameters().isEmpty()) {
      return none();
    }
    String header = declarationHeader(masked, declaration, indexName);
    if (header == null) {
      return unparsed();
    }
    return clauseFromHeader(header);
  }

  /**
   * True when the method carries real (comment-stripped) parameter
   * text — the dispatch between the ordinary parser and the no-arg
   * anchor. Whitespace-only AND comment-only fragments are the
   * no-argument shape (the CodeRabbit round 2 on #343: a raw
   * comment-only fragment is nonblank and would misdispatch).
   */
  private static boolean hasCommentStrippedParameters(
      SourceMetadataScannerState.MethodInfo declaration) {
    if (declaration.parameters() == null) {
      return false;
    }
    return !SourceMetadataScanner
        .stripComments(declaration.parameters()).isBlank();
  }

  /**
   * The NO-ARGUMENT anchor (#319, the round-1 fresh-eyes MAJOR-1
   * fix): a method with no parameters carries blank parameter text
   * (blank after comment-stripping — see
   * {@link #hasCommentStrippedParameters}), so the standard
   * parameter-list anchor is unestablishable. The
   * declarator is located through the method's own name followed by
   * the {@code "()"} token — each occurrence whole-token verified (a
   * preceding identifier part means a longer name; the search
   * continues) — and the standard header extraction (boundary scan,
   * {@link #prefixEnd}, balanced {@link #clauseEnd},
   * {@link #clauseNames}) runs from there. R2-1: the anchor
   * tolerates optional whitespace between the name, {@code "("} and
   * {@code ")"} ({@code h ()} is legal Java) via a compiled pattern,
   * and the FIRST match from the declaration start is the declarator
   * (the declarator always precedes the body call, so a body
   * {@code h()} can never win the anchor). R4-16: a match covered by
   * a leading annotation's span ({@code @meta.findAll()}) is skipped
   * and the search resumes past it — {@code MethodInfo.start()}
   * includes the annotations. Abstains when the declarator cannot
   * be established — fail closed. ADDITIVE to the shared
   * {@link #parse}: non-blank parameter text dispatches to it.
   */
  static JavacTypeParameterClause parseNoArgument(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo declaration,
      String indexName) {
    // R7-7 + the CodeRabbit round 2: whitespace-only OR comment-only
    // parameter text is the no-argument shape — the dedicated anchor,
    // never the ordinary parser (whose parameter-list anchor would
    // bind inside a leading annotation's qualified name, and whose
    // raw-fragment search cannot see a comment the extraction kept).
    // Blankness is tested AFTER comment-stripping (a comment-only
    // fragment keeps the raw comment text and is nonblank raw).
    if (hasCommentStrippedParameters(declaration)) {
      return parse(file, declaration, indexName);
    }
    return parseNoArgument(
        SourceMetadataScanner.maskStringLiterals(
            SourceMetadataScanner.stripComments(file.source())),
        declaration, indexName);
  }

  /**
   * The compiled {@code name\s*\(\s*\)} anchor patterns, cached per
   * method name (the fresh-eyes round's perf fold — the compilation
   * ran per wildcard-bound occurrence site).
   */
  private static final java.util.Map<String, java.util.regex.Pattern>
      NO_ARGUMENT_ANCHORS = java.util.Collections.synchronizedMap(
          new java.util.HashMap<>());

  private static java.util.regex.Pattern noArgumentPattern(String name) {
    return NO_ARGUMENT_ANCHORS.computeIfAbsent(name,
        key -> java.util.regex.Pattern.compile(
            java.util.regex.Pattern.quote(key) + "\\s*\\(\\s*\\)"));
  }

  /**
   * The masked-source variant of {@link #parseNoArgument} (R2-7).
   * The dispatch is the shared comment-stripped blankness (see the
   * file-taking form).
   */
  static JavacTypeParameterClause parseNoArgument(
      String masked,
      SourceMetadataScannerState.MethodInfo declaration,
      String indexName) {
    if (hasCommentStrippedParameters(declaration)) {
      return parse(masked, declaration, indexName);
    }
    java.util.regex.Matcher token = noArgumentPattern(indexName)
        .matcher(masked);
    int searchFrom = Math.max(0, declaration.start());
    while (token.find(searchFrom)) {
      int at = token.start();
      if (at > 0 && Character.isJavaIdentifierPart(masked.charAt(at - 1))) {
        searchFrom = token.end();
        continue;
      }
      // R4-16 (B′): the anchor must not bind INSIDE a leading
      // annotation — MethodInfo.start() includes the annotations,
      // so `@Query @meta.findAll()` anchors at the annotation's
      // findAll() first. A match covered by an annotation's span
      // (qualified name or balanced arguments) is skipped and the
      // search resumes past it; the declarator always follows.
      int boundary = declarationBoundary(masked, at);
      int covering = coveringAnnotationEnd(masked, boundary, at);
      if (covering >= 0) {
        searchFrom = covering;
        continue;
      }
      return clauseFromHeader(masked.substring(boundary, at));
    }
    return unparsed();
  }

  /**
   * The index past an annotation SPAN covering the position
   * {@code matchAt} (its qualified name or balanced argument list),
   * or -1 when no annotation in the window [{@code from},
   * {@code matchAt}] covers it — the R4-16 helper. Method MODIFIERS
   * between annotations are consumed ({@code @Path(...) public
   * @meta.h() <T> String h()}: the interleaved shape — the
   * CodeRabbit round 2 on #343); any other character before the
   * match means the match is NOT annotation-covered (the
   * declarator's own tokens precede it).
   */
  private static int coveringAnnotationEnd(
      String masked, int from, int matchAt) {
    int index = from;
    while (index < matchAt) {
      char current = masked.charAt(index);
      if (Character.isWhitespace(current)) {
        index++;
      } else if (current == '@') {
        int annotationEnd = annotationEnd(masked, index);
        if (annotationEnd < 0) {
          return -1;
        }
        if (annotationEnd > matchAt) {
          return annotationEnd;
        }
        index = annotationEnd;
      } else {
        int modifierEnd = modifierEnd(masked, index);
        if (modifierEnd < 0) {
          return -1;
        }
        index = modifierEnd;
      }
    }
    return -1;
  }

  /**
   * The clause read from one established header window (the shared
   * tail of every entry point): the clause must be the FIRST thing
   * after modifiers, annotations, and the preceding declaration
   * delimiter — a generic RETURN type ({@code List<String> pick})
   * also contains angle brackets but never starts the header; an
   * unparseable prefix abstains, fail closed (an unrecognized clause
   * would let type variables resolve through imports).
   */
  private static JavacTypeParameterClause clauseFromHeader(String header) {
    int clauseStart = prefixEnd(header);
    if (clauseStart < 0) {
      return unparsed();
    }
    if (clauseStart >= header.length() || header.charAt(clauseStart) != '<') {
      return none();
    }
    int end = clauseEnd(header, clauseStart);
    if (end < 0) {
      return unparsed();
    }
    Set<String> names = clauseNames(header.substring(clauseStart + 1, end));
    return names == null ? unparsed() : new JavacTypeParameterClause(false, names);
  }

  /**
   * The index of the '>' closing the clause opened at {@code clauseStart},
   * or -1 when the clause is unclosed. Balances the angle brackets (a
   * bound with nested generics is consumed whole, so names after the
   * inner '>' are still recognized) and shields parenthesis contents from
   * the count: a bound annotation argument (@A(1 > 0)) can contain '>' or
   * '<', and an unbalanced argument leaves the clause unclosed, which
   * abstains.
   */
  private static int clauseEnd(String header, int clauseStart) {
    int depth = 0;
    int parenDepth = 0;
    for (int index = clauseStart; index < header.length(); index++) {
      char current = header.charAt(index);
      if (current == '(') {
        parenDepth++;
      } else if (current == ')') {
        parenDepth--;
      } else if (parenDepth == 0 && current == '<') {
        depth++;
      } else if (parenDepth == 0 && current == '>') {
        depth--;
        if (depth == 0) {
          return index;
        }
      }
    }
    return -1;
  }

  /**
   * Every type-parameter name in the clause text, or null when a segment
   * does not start with a recognizable name. LEADING annotations
   * ({@code @Ann T}) strip through the balanced {@link #annotationEnd}
   * scan — argument lists included ({@code @Mark(1 < 2) T} parses,
   * #347: javac accepts the shape, the P-tp receipt) — and any
   * unparseable annotation (a malformed name, an UNBALANCED argument
   * list, a strip-to-empty tail) abstains, fail closed. The scan is
   * structurally linear (index-advancing, no backtracking — the
   * rejected-shape timing receipt for the strip's widening).
   */
  // #300 RED visibility stub (behavior-neutral): package-private so the
  // clause-strip cells can pin the seam directly; no behavior change.
  static Set<String> clauseNames(String clause) {
    Set<String> names = new HashSet<>();
    for (String segment : splitTopLevel(clause)) {
      String cleaned = stripLeadingAnnotations(segment);
      if (cleaned == null) {
        return null;
      }
      String name = cleaned.split("[\\s<]")[0];
      if (!name.matches("[A-Za-z_$][\\w$]*")) {
        return null;
      }
      names.add(name);
    }
    return names;
  }

  /**
   * The segment with its LEADING type-parameter annotations removed,
   * or NULL when one cannot be parsed (fail closed — an incomplete
   * name set would let a type variable resolve through imports). The
   * {@link #annotationEnd} scan is reused verbatim: whitespace after
   * the {@code @} and around the qualified name's dots is legal Java,
   * and the BALANCED argument list consumes whole ({@code @Mark(1 <
   * 2)} never poisons the strip); the unbalanced/malformed shapes
   * abstain (#347).
   */
  private static String stripLeadingAnnotations(String segment) {
    int index = skipWhitespace(segment, 0);
    while (index < segment.length() && segment.charAt(index) == '@') {
      int annotationEnd = annotationEnd(segment, index);
      if (annotationEnd < 0) {
        return null;
      }
      index = skipWhitespace(segment, annotationEnd);
    }
    return index == 0
        ? segment.trim() : segment.substring(index).trim();
  }

  static JavacTypeParameterClause none() {
    return new JavacTypeParameterClause(false, Set.of());
  }

  static JavacTypeParameterClause unparsed() {
    return new JavacTypeParameterClause(true, Set.of());
  }

  /**
   * The declaration header (previous declaration delimiter up to the
   * method name) from the masked source, or null when the parameter-list
   * boundary cannot be established. The parameter fragment is searched
   * in its OWN comment-stripped, literal-masked form (the haystack's
   * pipeline — a literal- or comment-bearing list would otherwise never
   * anchor) from the extraction start, and every occurrence is verified
   * against the method's own name so an identical earlier parameter list
   * cannot misanchor the header.
   */
  private static String declarationHeader(
      String masked, SourceMetadataScannerState.MethodInfo declaration,
      String indexName) {
    int searchFrom = declaration.start();
    int parametersAt;
    // The parameter fragment is RAW source text while the haystack is
    // the comment-stripped, literal-masked source — a literal or a
    // comment inside the parameter list would make the raw fragment
    // unfindable, the header null, and the clause spuriously unparsed
    // (a 2b abstention over a clause-less method). The fragment is
    // therefore searched in its OWN masked form (the same pipeline
    // every sibling fragment site uses; both steps 1:1, so a clean
    // fragment is its own masked form and anchors exactly as before).
    String parameters = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(declaration.parameters()));
    while ((parametersAt = masked.indexOf(parameters, searchFrom)) >= 0) {
      int nameStart = methodNameStart(masked, parametersAt, indexName);
      if (nameStart >= 0) {
        return masked.substring(declarationBoundary(masked, nameStart), nameStart);
      }
      searchFrom = parametersAt + 1;
    }
    return null;
  }

  /**
   * The start of the declaration name preceding the parameter list, or -1.
   * The name is the INDEX name: the method's own name, or the owner's
   * simple name for constructors (whose textual declarations carry
   * {@code <init>}).
   */
  private static int methodNameStart(String masked, int parametersAt, String indexName) {
    int listStart = parametersAt;
    while (listStart > 0 && Character.isWhitespace(masked.charAt(listStart - 1))) {
      listStart--;
    }
    if (listStart == 0 || masked.charAt(listStart - 1) != '(') {
      return -1;
    }
    int nameEnd = listStart - 1;
    while (nameEnd > 0 && Character.isWhitespace(masked.charAt(nameEnd - 1))) {
      nameEnd--;
    }
    int nameStart = nameEnd;
    while (nameStart > 0
        && Character.isJavaIdentifierPart(masked.charAt(nameStart - 1))) {
      nameStart--;
    }
    return masked.substring(nameStart, nameEnd).equals(indexName) ? nameStart : -1;
  }

  /**
   * The previous declaration delimiter at parenthesis depth zero, scanning
   * backwards from the method name. Depth tracking keeps a delimiter
   * inside an annotation argument (@Ann({1})) from ending the window
   * prematurely.
   */
  private static int declarationBoundary(String masked, int nameStart) {
    int depth = 0;
    int index = nameStart;
    while (index > 0) {
      char current = masked.charAt(index - 1);
      if (current == ')') {
        depth++;
      } else if (current == '(') {
        depth--;
      } else if (depth == 0 && (current == '{' || current == '}' || current == ';')) {
        break;
      }
      index--;
    }
    return index;
  }

  /**
   * Splits a type-parameter clause on top-level commas only. Parenthesis
   * contents are shielded from the angle-bracket depth, and commas inside
   * parentheses (a bound annotation argument like @A(f(1, 2))) do not
   * split.
   */
  private static List<String> splitTopLevel(String clause) {
    List<String> segments = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    int depth = 0;
    int parenDepth = 0;
    for (char character : clause.toCharArray()) {
      if (character == '(') {
        parenDepth++;
      } else if (character == ')') {
        parenDepth--;
      } else if (parenDepth == 0 && character == '<') {
        depth++;
      } else if (parenDepth == 0 && character == '>') {
        depth--;
      }
      if (character == ',' && depth == 0 && parenDepth == 0) {
        segments.add(current.toString());
        current.setLength(0);
      } else {
        current.append(character);
      }
    }
    segments.add(current.toString());
    return segments;
  }

  /**
   * The index just past the declaration prefix — whitespace, declaration
   * delimiters ({, }, ;), annotations with balanced arguments, and
   * modifiers — which is the position of the type-parameter clause's
   * '{@code <}' when one follows. Returns -1 when an annotation cannot be
   * parsed (malformed name or unbalanced argument): an unrecognizable
   * prefix could hide a clause, so the caller abstains.
   */
  private static int prefixEnd(String header) {
    return prefixEnd(header, 0);
  }

  private static int prefixEnd(String header, int from) {
    int index = from;
    while (index < header.length()) {
      char current = header.charAt(index);
      if (Character.isWhitespace(current)
          || current == '{' || current == '}' || current == ';') {
        index++;
      } else if (current == '@') {
        int annotationEnd = annotationEnd(header, index);
        if (annotationEnd < 0) {
          return -1;
        }
        index = annotationEnd;
      } else {
        int modifierEnd = modifierEnd(header, index);
        if (modifierEnd < 0) {
          break;
        }
        index = modifierEnd;
      }
    }
    return index;
  }

  /**
   * The index just past an annotation at {@code from}: the qualified name
   * and, when present, its argument list with BALANCED parentheses (a
   * flat [^)]* match cannot consume a nested-parenthesis argument like
   * @A(@B(1))). Whitespace between the annotation's tokens is legal Java
   * (@A (@B(1))) and is skipped at both boundaries. Returns -1 when the
   * annotation cannot be parsed — a malformed name or unbalanced argument
   * could hide a clause, so the caller abstains.
   */
  private static int annotationEnd(String header, int from) {
    int nameEnd = qualifiedNameEnd(header, skipWhitespace(header, from + 1));
    if (nameEnd < 0) {
      return -1;
    }
    int argumentList = skipWhitespace(header, nameEnd);
    if (argumentList >= header.length() || header.charAt(argumentList) != '(') {
      return nameEnd;
    }
    int close = closingParen(header, argumentList);
    return close < 0 ? -1 : close + 1;
  }

  /**
   * The type-parameter names declared in a type declaration's own header
   * (its {@code <...>} clause after the name), or null when the header
   * cannot be parsed — an unrecognizable header could hide an
   * import-shadowing type variable, so the caller abstains. Annotation
   * types cannot declare type parameters (JLS 9.6) and yield an empty
   * set. {@code masked} must be comment- and literal-masked;
   * {@code type.start()} points at the kind keyword of the declaration
   * (for {@code @interface}, at the {@code interface} token).
   */
  static Set<String> typeClauseNames(
      String masked, SourceMetadataScannerState.TypeInfo type) {
    int prefix = prefixEnd(masked, type.start());
    if (prefix < 0) {
      return null;
    }
    int index = sealedModifierEnd(masked, skipWhitespace(masked, prefix));
    if (!matchesIdentifierAt(masked, index, type.kind())) {
      return null;
    }
    index = skipWhitespace(masked, index + type.kind().length());
    if (!matchesIdentifierAt(masked, index, type.name())) {
      return null;
    }
    index = skipWhitespace(masked, index + type.name().length());
    if (index >= masked.length() || masked.charAt(index) != '<') {
      return Set.of();
    }
    int end = clauseEnd(masked, index);
    if (end < 0) {
      return null;
    }
    Set<String> names = clauseNames(masked.substring(index + 1, end));
    return names == null ? null : names;
  }

  /** The index past any sealed / non-sealed modifiers at {@code from}. */
  private static int sealedModifierEnd(String masked, int from) {
    int index = from;
    while (true) {
      int skipped = skipWhitespace(masked, index);
      if (masked.startsWith("non-sealed", skipped)
          && !isIdentifierPartAt(masked, skipped + 10)) {
        index = skipped + 10;
      } else if (masked.startsWith("sealed", skipped)
          && !isIdentifierPartAt(masked, skipped + 6)) {
        index = skipped + 6;
      } else {
        return index;
      }
    }
  }

  /** Whether {@code name} appears as a whole token at {@code index}. */
  private static boolean matchesIdentifierAt(String masked, int index, String name) {
    return index >= 0
        && masked.startsWith(name, index)
        && (index + name.length() >= masked.length()
            || !Character.isJavaIdentifierPart(masked.charAt(index + name.length())));
  }

  /** Whether the character at {@code index} is a Java identifier part. */
  private static boolean isIdentifierPartAt(String masked, int index) {
    return index < masked.length()
        && Character.isJavaIdentifierPart(masked.charAt(index));
  }

  /** The first index at or after {@code from} that is not whitespace. */
  private static int skipWhitespace(String header, int from) {
    int index = from;
    while (index < header.length() && Character.isWhitespace(header.charAt(index))) {
      index++;
    }
    return index;
  }

  /**
   * The index just past a qualified annotation name at {@code from}, or -1.
   * Whitespace around the dots of a qualified name (@java . lang . Foo) is
   * legal Java and is skipped; a dot not followed by a name segment is
   * unparseable, so -1 (the caller abstains).
   */
  private static int qualifiedNameEnd(String header, int from) {
    int index = identifierEnd(header, from);
    if (index < 0) {
      return -1;
    }
    while (true) {
      int dot = skipWhitespace(header, index);
      if (dot >= header.length() || header.charAt(dot) != '.') {
        return index;
      }
      index = identifierEnd(header, skipWhitespace(header, dot + 1));
      if (index < 0) {
        return -1;
      }
    }
  }

  /** The index just past an identifier at {@code from}, or -1. */
  private static int identifierEnd(String header, int from) {
    if (from >= header.length()
        || !Character.isJavaIdentifierStart(header.charAt(from))) {
      return -1;
    }
    int index = from + 1;
    while (index < header.length()
        && Character.isJavaIdentifierPart(header.charAt(index))) {
      index++;
    }
    return index;
  }

  /** The index of the parenthesis closing the one at {@code open}, or -1. */
  private static int closingParen(String header, int open) {
    int depth = 0;
    for (int index = open; index < header.length(); index++) {
      char current = header.charAt(index);
      if (current == '(') {
        depth++;
      } else if (current == ')') {
        depth--;
        if (depth == 0) {
          return index;
        }
      }
    }
    return -1;
  }

  private static final List<String> MODIFIERS = List.of(
      "public", "protected", "private", "static", "final", "synchronized",
      "abstract", "default", "strictfp", "native");

  /** The index just past a modifier keyword at {@code from}, or -1. */
  private static int modifierEnd(String header, int from) {
    for (String modifier : MODIFIERS) {
      int end = from + modifier.length();
      if (header.startsWith(modifier, from)
          && (end >= header.length()
              || !Character.isJavaIdentifierPart(header.charAt(end)))) {
        return end;
      }
    }
    return -1;
  }
}
