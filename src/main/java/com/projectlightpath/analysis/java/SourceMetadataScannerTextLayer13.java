package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer13 extends SourceMetadataScannerTextLayer12 {

  SourceMetadataScannerTextLayer13(AnalysisContext context) {
    super(context);
  }



  /** Extracts bounded method declarations and their annotation blocks. */
  static List<MethodInfo> methods(SourceFile file) {
    return SourceMetadataScannerFileExtracts.of(file).methods(file);
  }

  /** Computes the method declarations for one file without consulting the cache. */
  static List<MethodInfo> extractMethods(SourceFile file, String maskedSource) {
    List<MethodInfo> result = new ArrayList<>();
    Matcher matcher = METHOD.matcher(maskedSource);
    while (matcher.find()) {
      if (isControlFlowKeyword(matcher.group(1))) {
        continue;
      }
      int start = matcher.start();
      String annotationBlock = file.source().substring(start, matcher.start(1));
      int annotationOffset = annotationBlock.indexOf('@');
      int lineOffset = annotationOffset < 0 ? matcher.start(1) : start + annotationOffset;
      result.add(new MethodInfo(
          matcher.group(1),
          file.source().substring(matcher.start(2), matcher.end(2)),
          annotationBlock,
          start,
          matcher.end(),
          file.lineAt(lineOffset),
          returnType(annotationBlock)));
    }
    return List.copyOf(result);
  }

  /**
   * #340 CR4 (thread 4983002745): one owner's CONSTRUCTOR-SHAPED member
   * declarations — the gate-dedicated scan the shared {@code METHOD}
   * pattern cannot provide (it requires a type token before the name,
   * so a COLUMN-ZERO package-private constructor and a {@code $}
   * -containing declared name are invisible to it; the mint path's
   * {@code extractConstructors} cannot be reused either — it lacks the
   * type-parameter group the k354 generic arms pin, and widening it
   * would perturb the K119 countsMatch arithmetic). The pattern is
   * boundary + annotations/modifiers + optional leading
   * type-parameter list + the owner's DECLARED name
   * ({@link Pattern#quote}d — {@code $} names included) + parameter
   * list + {@code throws}? + the {@code {@} BODY OPENER, guarded by:
   * <ul>
   * <li>the {@code {} opener sits at the owner's DIRECT-MEMBER brace
   *     depth with the owner as the innermost type — an invocation
   *     statement never matches (no {@code {}; it ends {@code ;}, the
   *     probe-observed token=SPACE + {@code \s+} phantom of the METHOD
   *     pattern), an anonymous {@code new Name() {}} allocation inside
   *     a method body sits one level deeper, and the owner's own
   *     type-body opening (a {@code record Name(...)} header) sits one
   *     level ABOVE member depth — both structurally rejected (thread
   *     4983002762).</li>
   * <li>an empty prefix after a {@code \n} boundary is accepted only
   *     when the preceding non-whitespace character is {@code ;},
   *     {@code {} or {@code {}} (or file start) — the line-split
   *     shapes (a return type, {@code record}, or {@code new} alone
   *     on the line before the name) are rejected: their boundary is
   *     a bare newline with an identifier before it (the
   *     comment-blanked masked view keeps comment-only lines
   *     acceptable).</li>
   * </ul>
   */
  static List<MethodInfo> ownerConstructorDeclarations(SourceFile file, TypeInfo owner) {
    String masked = SourceMetadataScannerFileExtracts.of(file).declarationMaskedSource();
    Pattern constructor = Pattern.compile(
        "(?m)(?:^|[;{}\n])\\s*"
            + "(?:(?:@\\s*" + WS_QUALIFIED_NAME_DISCOVERY + "(?:\\([^)]*\\))?\\s*)"
            + "|(?:(?:public|protected|private|static|final|synchronized|strictfp)\\s+)){0,31}"
            + "(?:<[^>{}]+>\\s+)?"
            + Pattern.quote(owner.name())
            + "\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[^{;]+)?\\{");
    List<MethodInfo> result = new ArrayList<>();
    Matcher matcher = constructor.matcher(masked);
    while (matcher.find()) {
      int start = matcher.start();
      int opening = matcher.end() - 1;
      int nameEnd = matcher.start(1) - 1;
      while (nameEnd >= 0 && Character.isWhitespace(masked.charAt(nameEnd))) {
        nameEnd--;
      }
      int nameStart = nameEnd - owner.name().length() + 1;
      if (!boundaryPrecedesRealDeclaration(masked, start, nameStart)
          || !ownerMemberBrace(file, owner, nameStart, opening)) {
        continue;
      }
      result.add(new MethodInfo(
          owner.name(),
          file.source().substring(matcher.start(1), matcher.end(1)),
          file.source().substring(start, nameStart),
          start,
          matcher.end(),
          file.lineAt(nameStart),
          ""));
    }
    return List.copyOf(result);
  }

  /**
   * #340 CR4 (thread 4983002754): the COMPACT canonical constructor of
   * one record owner — {@code Name {}}, {@code public Name {}} at the
   * owner's member depth — returning its RAW annotation block, or
   * null when absent (the same guards as
   * {@link #ownerConstructorDeclarations}; the member-depth check
   * structurally rejects the record's own header
   * {@code record Name {}} whose brace is the type-body opening).
   */
  static String recordCompactConstructorBlock(SourceFile file, TypeInfo owner) {
    if (!"record".equals(owner.kind())) {
      return null;
    }
    String masked = SourceMetadataScannerFileExtracts.of(file).declarationMaskedSource();
    Pattern compact = Pattern.compile(
        "(?m)(?:^|[;{}\n])\\s*"
            + "(?:(?:@\\s*" + WS_QUALIFIED_NAME_DISCOVERY + "(?:\\([^)]*\\))?\\s*)"
            + "|(?:(?:public|protected|private|static|final|synchronized|strictfp)\\s+)){0,31}"
            + Pattern.quote(owner.name())
            + "\\s*\\{");
    Matcher matcher = compact.matcher(masked);
    while (matcher.find()) {
      int start = matcher.start();
      int opening = matcher.end() - 1;
      int nameEnd = opening - 1;
      while (nameEnd >= 0 && Character.isWhitespace(masked.charAt(nameEnd))) {
        nameEnd--;
      }
      int nameStart = nameEnd - owner.name().length() + 1;
      if (nameStart <= start
          || !masked.substring(nameStart, nameEnd + 1).equals(owner.name())) {
        continue;
      }
      if (boundaryPrecedesRealDeclaration(masked, start, nameStart)
          && ownerMemberBrace(file, owner, nameStart, opening)) {
        return file.source().substring(start, nameStart);
      }
    }
    return null;
  }

  /**
   * #340 CR4 (thread 4983002754): the RAW component list of one
   * record owner's header — {@code record Name(components)}, anchored
   * at the declaration keyword ({@code TypeInfo.start()}) so only the
   * owner's own header matches; empty for a non-record or an
   * unrecognized header.
   */
  static String recordHeaderComponents(SourceFile file, TypeInfo owner) {
    if (!"record".equals(owner.kind())) {
      return "";
    }
    String masked = SourceMetadataScannerFileExtracts.of(file).declarationMaskedSource();
    Matcher header = Pattern.compile(
        "record\\s+" + Pattern.quote(owner.name()) + "\\s*\\(([^)]*)\\)")
        .matcher(masked);
    if (!header.find(owner.start()) || header.start() != owner.start()) {
      return "";
    }
    return file.source().substring(header.start(1), header.end(1));
  }

  /**
   * #340 CR4 (thread 4983002762): a match whose boundary is a bare
   * newline is a real declaration only when its prefix to the name is
   * MORE than whitespace, or the preceding non-whitespace character is
   * a statement/structure delimiter ({@code ;{}), or the file starts
   * — the line-split return-type/keyword/alloc shapes are rejected.
   * Runs over the comment- and literal-masked view, so a comment-only
   * line never trips the preceding-character test.
   */
  private static boolean boundaryPrecedesRealDeclaration(
      String masked, int start, int nameStart) {
    if (masked.charAt(start) != '\n') {
      return true;
    }
    for (int index = start; index > nameStart; index--) {
      if (!Character.isWhitespace(masked.charAt(index))) {
        return true;  // annotations/modifiers/type parameters in the prefix
      }
    }
    for (int index = start - 1; index >= 0; index--) {
      char character = masked.charAt(index);
      if (Character.isWhitespace(character)) {
        continue;
      }
      return character == ';' || character == '{' || character == '}';
    }
    return true;
  }

  /**
   * #340 CR4 (threads 4983002745 + 4983002762): the match's body
   * opener sits at the owner's DIRECT-MEMBER brace depth (never inside
   * a method/initializer body) and the owner is the innermost declared
   * type at the name (never a sibling or local namesake's member).
   */
  private static boolean ownerMemberBrace(
      SourceFile file, TypeInfo owner, int nameStart, int opening) {
    if (!isTypeMemberScope(file, file.structuralSource(), opening)) {
      return false;
    }
    TypeInfo innermost = innermostType(file, nameStart);
    return innermost != null && innermost.start() == owner.start();
  }

  /** Finds a dynamic site inside a type-level instance or static initializer block. */
static Optional<MethodInfo> initializerBlockContaining(
      SourceFile file, String source, int index) {
    TypeInfo owner = innermostType(file, index);
    if (owner == null) {
      return Optional.empty();
    }
    int typeOpening = typeBodyOpening(source, owner.start());
    if (typeOpening < 0 || typeOpening >= owner.end()) {
      return Optional.empty();
    }
    int typeBodyDepth = braceDepthAt(file, typeOpening + 1);
    MethodInfo selected = null;
    for (int opening = typeOpening + 1; opening < index; opening++) {
      if (source.charAt(opening) != '{'
          || braceDepthAt(file, opening) != typeBodyDepth
          || !isInitializerBlockOpening(file, source, opening)) {
        continue;
      }
      int closing = matchingDelimiter(source, opening, '{', '}');
      if (closing < index) {
        continue;
      }
      String header = memberHeader(source, opening);
      String name = header.matches("(?s).*\\bstatic\\b.*")
          || owner.kind().equals("interface") ? "<clinit>" : "<init>";
      selected = new MethodInfo(
          name,
          "",
          header,
          opening,
          closing + 1,
          file.lineAt(opening),
          "");
    }
    return Optional.ofNullable(selected);
  }

  /** Keeps field-initializer ownership out of method, block, and lambda locals. */
static boolean isTypeMemberScope(SourceFile file, String source, int index) {
    TypeInfo owner = innermostType(file, index);
    if (owner == null) {
      return false;
    }
    int opening = typeBodyOpening(source, owner.start());
    if (opening < 0 || opening >= owner.end()) {
      return false;
    }
    return braceDepthAt(file, index) == braceDepthAt(file, opening + 1);
  }

static boolean isLocalType(SourceFile file, TypeInfo type) {
    TypeInfo enclosing = enclosingType(file, type);
    if (enclosing == null) {
      // Issue #191: in an implicit-class file a type with NO textual
      // enclosing type is a member of the implicit class at brace depth
      // 0, or a LOCAL class inside one of its method/initializer
      // bodies at depth > 0 (the javac $1L discipline). A type inside
      // an ANONYMOUS body is excluded: it has no referable binary
      // spelling of its own, and letting it flow into the local
      // candidates would resolve the literal "unknown" (plan review r1
      // finding 4) — it stays unresolvable-abstain, the pre-fix
      // behavior.
      return file.implicitClass()
          && braceDepthAt(file, type.start()) > 0
          && SourceMetadataScannerFileExtracts.of(file).anonymousTypes().stream()
              .noneMatch(range -> range.start() <= type.start()
                  && type.start() <= range.end());
    }
    String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    int opening = typeBodyOpening(source, enclosing.start());
    return opening >= 0
        && opening < enclosing.end()
        && braceDepthAt(file, type.start()) > braceDepthAt(file, opening + 1);
  }

  /**
   * Finds the constructor opening parenthesis of an anonymous-class
   * allocation, walking dot-separated type segments. Issue #250 A-add
   * (PR #248 review thread T6): qualified segments may each carry
   * their own type-argument group — `new Outer<String>.Inner<Integer>()
   * {...}` is legal Java (JLS 15.9, the ClassOrInterfaceType qualifier
   * form) but the pre-fix single skip consumed one group and failed at
   * the `.`. The loop (extracted to
   * {@link #constructorOpeningAfterIdentifier} — the java-lint lane's
   * cognitive-complexity threshold forced the placement, behavior
   * identical) skips the group after each segment, then either returns
   * at the `(`, continues across a `.`, or fails safe. The loop-head
   * whitespace skip preserves the legal whitespace shapes (`new Outer
   * ()`, `Outer <String>()`; round-1 plan review finding 1). Returns
   * the index of the `(`, or -1 when malformed.
   */
  static int anonymousConstructorOpening(String source, int start) {
    int position = skipExplicitTypeArguments(source, skipWhitespace(source, start));
    if (position < 0) {
      return -1;
    }
    position = skipTypeUseAnnotations(source, position);
    if (position < 0) {
      return -1;
    }
    return constructorOpeningAfterIdentifier(source, qualifiedIdentifierEnd(source, position));
  }

  /**
   * Walks the dot-separated qualified segments after the first
   * identifier: skip the optional type-argument group, then return at
   * the constructor opening parenthesis, continue across a dot, or
   * fail safe. Returns the index of the `(`, or -1 when malformed.
   */
  private static int constructorOpeningAfterIdentifier(String source, int position) {
    while (position >= 0) {
      position = skipWhitespace(source, position);
      if (position >= source.length()) {
        return -1;
      }
      char delimiter = source.charAt(position);
      if (delimiter == '<') {
        position = skipConstructorTypeArguments(source, position);
        if (position < 0 || position >= source.length()) {
          return -1;
        }
        delimiter = source.charAt(position);
      }
      if (delimiter == '(') {
        return position;
      }
      if (delimiter != '.') {
        return -1;
      }
      position = segmentIdentifierEnd(source, segmentAfterDot(source, position + 1));
    }
    return -1;
  }

  /** Consumes one identifier segment from its start to the next non-part character. */
  private static int segmentIdentifierEnd(String source, int position) {
    if (position < 0) {
      return -1;
    }
    while (position < source.length()
        && Character.isJavaIdentifierPart(source.charAt(position))) {
      position++;
    }
    return position;
  }

  /** Recognizes CDI scopes, stereotypes, and named beans. */
static boolean cdiBean(String block) {
    // Issue #250 E-add-2: the DIRECT-annotation policy — argument
    // interiors are blanked (1:1 length-preserving; annotation NAME
    // tokens survive) so a nested `@Carrier(@ApplicationScoped)` VALUE
    // is never bean-defining evidence. ONE shared policy inside the
    // boolean helper: every call site (cdiBeanDeclared's both arms —
    // file and nested blocks) inherits identically; the #172 base
    // arm's shape/veto-blindness is untouched (the mask distinguishes
    // VALUE from DIRECT occurrences only).
    String direct = SourceMetadataScanner.maskAnnotationArguments(block);
    return CDI_SCOPES.stream().anyMatch(name -> hasAnnotation(direct, name))
        || hasAnnotation(direct, "Stereotype")
        || hasAnnotation(direct, "Named");
  }

  /** Recognizes common CDI and Spring injection annotations. */
static boolean hasInjectionAnnotation(String block) {
    // Issue #250 E-add-1: the DIRECT-marker policy — same masking
    // shape as cdiBean. A nested `@Carrier(@Inject)` VALUE no longer
    // marks a field, method, or constructor; a DIRECT `@Inject` name
    // token survives (its own arguments blank, the name kept). The
    // four FrameworkInjectionScanning call sites (constructor
    // explicit, constructor annotated, field, method — the audited
    // weakness-class set) share this one policy; the RAW blocks keep
    // flowing to JavacFrameworkQualifierFamilies and
    // injectionParameters (the issue's original-block-preservation
    // constraint holds by construction: the mask never leaves this
    // helper).
    String direct = SourceMetadataScanner.maskAnnotationArguments(block);
    return hasAnnotation(direct, "Inject")
        || hasAnnotation(direct, "Autowired")
        || hasAnnotation(direct, "Resource");
  }

  /** Recognizes an annotation only when its source spelling resolves canonically. */
static boolean canonicalAnnotation(
      SourceFile file, String block, String simpleName, String... canonicalNames) {
    // #301 (PLAN-301 D5): this WRAPPER passes ownerTypeName == null, so
    // the shadow guard (and the inherited arm) is structurally inert
    // here — the recorded wrapper residual (PLAN-246 §B) keeps its
    // pre-#301 behavior; scanner=null + BODY are inert placeholders.
    return !canonicalAnnotationOccurrences(
        null, InheritedShadowScope.BODY,
        file, null, block, simpleName, Set.of(canonicalNames), false).isEmpty();
  }

  /** Returns only annotation occurrences whose source spelling resolves canonically. */
static List<AnnotationOccurrence> canonicalSpringAnnotationOccurrences(
      SourceFile file, String block, String simpleName) {
    // #301: the null-owner wrapper residual — see canonicalAnnotation above.
    return canonicalAnnotationOccurrences(
        null,
        InheritedShadowScope.BODY,
        file,
        null,
        block,
        simpleName,
        canonicalSpringAnnotationTypes(simpleName),
        false);
  }

  /** Keeps only real, interceptable Spring method declarations from the bounded method scan. */
static boolean springProxyMethod(SourceFile file, MethodInfo method) {
    if (method.name().equals(file.simpleTypeName())
        || hasModifier(method.annotationBlock(), "private")
        || hasModifier(method.annotationBlock(), "static")) {
      return false;
    }
    return !proxyMethodBodyStatement(method.annotationBlock());
  }

  /** Distinguishes method declarations from body statements after source delimiters. */
  static boolean proxyMethodBodyStatement(String annotationBlock) {
    String prefix = maskAnnotationArguments(stripComments(annotationBlock))
        .replaceFirst("^[;{}\\s]+", "");
    return prefix.matches(
            "(?s)^(return|throw|if|for|while|switch|catch|new|assert|case|else|do|try|yield)\\b.*")
        || prefix.matches("(?s)^synchronized\\s*\\(.*");
  }
}
