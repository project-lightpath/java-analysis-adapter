package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer15 extends SourceMetadataScannerTextLayer14 {

  SourceMetadataScannerTextLayer15(AnalysisContext context) {
    super(context);
  }



  /** Field declaration shape used for initializer attribution. */
  private static final Pattern INITIALIZER_FIELD = Pattern.compile(
      "(?m)(?:^|[;{}])\\s*"
          + "(?:(?:@[A-Za-z_][\\w.]*(?:\\([^;{}]*\\))?\\s*)|"
          + "(?:(?:public|protected|private|static|final|transient|volatile|strictfp)\\s+))*"
          + "[A-Za-z_$][\\w$.<>?,\\[\\] ]*\\s+[A-Za-z_$][\\w$]*\\s*=");
  private static final Pattern STATIC_MODIFIER = Pattern.compile("\\bstatic\\b");

  /** Attributes a dynamic site in a field initializer to the instance or static initializer. */
static Optional<MethodInfo> initializerContaining(SourceFile file, int index) {
    String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    MethodInfo selected = initializerBlockContaining(file, source, index).orElse(null);
    for (SourceMetadataScannerFileExtracts.InitializerField field :
        SourceMetadataScannerFileExtracts.of(file).initializerFields(file)) {
      if (field.equalsOffset() >= index || field.end() <= index) {
        continue;
      }
      selected = new MethodInfo(
          field.name(),
          "",
          field.declaration(),
          field.matchStart(),
          field.end() + 1,
          field.line(),
          "");
    }
    return Optional.ofNullable(selected);
  }

  /** Captures every attributeable field declaration in one pass over the file. */
static List<SourceMetadataScannerFileExtracts.InitializerField> extractInitializerFields(
      SourceFile file, String source) {
    Matcher matcher = INITIALIZER_FIELD.matcher(source);
    List<SourceMetadataScannerFileExtracts.InitializerField> result = new ArrayList<>();
    while (matcher.find()) {
      int declarationStart = matcher.start();
      while (declarationStart < matcher.end()
          && (Character.isWhitespace(source.charAt(declarationStart))
              || ";{}".indexOf(source.charAt(declarationStart)) >= 0)) {
        declarationStart++;
      }
      if (!isTypeMemberScope(file, source, declarationStart)) {
        continue;
      }
      int equals = source.lastIndexOf('=', matcher.end() - 1);
      int end = SourceMetadataScannerFileExtracts.of(file).fieldInitializerEnd(equals + 1);
      String declaration = source.substring(matcher.start(), equals);
      TypeInfo owner = innermostType(file, declarationStart);
      String name = owner != null && owner.kind().equals("interface")
          || STATIC_MODIFIER.matcher(declaration).find()
          ? "<clinit>" : "<init>";
      result.add(new SourceMetadataScannerFileExtracts.InitializerField(
          matcher.start(), equals, end, file.lineAt(matcher.start()), name, declaration));
    }
    return List.copyOf(result);
  }

static int localTypeOrdinal(SourceFile file, TypeInfo type) {
    // PLAN-191 §8.1 (CodeRabbit PR #198 round 2): both former
    // per-request branches are lookups into ONE per-file table,
    // memoized in SourceMetadataScannerFileExtracts — the per-request
    // rescans were O(N·D²) on many same-named locals. Call-site
    // identical; the method-level contract tightens to 1 for
    // non-local requested types (dead at both call sites, which guard
    // with isLocalType).
    if (!isLocalType(file, type)) {
      return 1;
    }
    return SourceMetadataScannerFileExtracts.of(file).localTypeOrdinal(file, type.start());
  }

  /**
   * The local-type ordinals of one file, computed in a single
   * declaration-order pass: every LOCAL type records
   * {@code start → ordinal}, where the ordinal counts same-named
   * locals in the SAME scope — the enclosing type's start
   * (null-enclosing locals exist only in implicit-class files and
   * share the top scope, keyed apart from every declaration start).
   * This reproduces both former branches of {@code localTypeOrdinal}
   * exactly: same name, {@code isLocalType}, same enclosing scope,
   * earlier declaration.
   */
  static Map<Integer, Integer> buildLocalOrdinals(SourceFile file) {
    Map<Integer, Integer> ordinals = new HashMap<>();
    Map<Integer, Map<String, Integer>> byScope = new HashMap<>();
    for (TypeInfo type : typeDeclarations(file)) {
      if (!isLocalType(file, type)) {
        continue;
      }
      TypeInfo enclosing = enclosingType(file, type);
      int scope = enclosing == null ? -1 : enclosing.start();
      int ordinal = byScope
          .computeIfAbsent(scope, ignored -> new HashMap<>())
          .merge(type.name(), 1, Integer::sum);
      ordinals.put(type.start(), ordinal);
    }
    return Map.copyOf(ordinals);
  }

  /** Returns an anonymous-class scope without inventing a source-only binary owner. */
static AnonymousType anonymousTypeContaining(SourceFile file, int index) {
    List<AnonymousType> ranges = anonymousTypes(file);
    AnonymousType selected = null;
    for (AnonymousType range : ranges) {
      if (range.start() <= index
          && range.end() >= index
          && (selected == null || range.start() > selected.start())) {
        selected = range;
      }
    }
    return selected;
  }

  /** Scans a file once for every anonymous-class body range. */
static List<AnonymousType> anonymousTypes(SourceFile file) {
    return SourceMetadataScannerFileExtracts.of(file).anonymousTypes();
  }

  /** Computes the anonymous-class ranges for one file without consulting the cache. */
static List<AnonymousType> extractAnonymousTypes(String source) {
    Matcher matcher = NEW_EXPRESSION.matcher(source);
    List<AnonymousType> ranges = new ArrayList<>();
    while (matcher.find()) {
      int constructorOpening = anonymousConstructorOpening(source, matcher.end());
      if (constructorOpening < 0) {
        continue;
      }
      int constructorClosing = matchingDelimiter(source, constructorOpening, '(', ')');
      if (constructorClosing < 0) {
        continue;
      }
      int opening = constructorClosing + 1;
      while (opening < source.length() && Character.isWhitespace(source.charAt(opening))) {
        opening++;
      }
      if (opening >= source.length() || source.charAt(opening) != '{') {
        continue;
      }
      int closing = matchingDelimiter(source, opening, '{', '}');
      ranges.add(new AnonymousType(opening, closing));
    }
    return List.copyOf(ranges);
  }

  /** Adds only canonically resolved Spring annotation spellings to evidence. */
static void addCanonicalSymbols(
      List<String> symbols, SourceFile file, String block, String... names) {
    for (String name : names) {
      for (AnnotationOccurrence occurrence : canonicalSpringAnnotationOccurrences(file, block, name)) {
        symbols.add(occurrence.source());
      }
    }
  }

  /** Recognizes the bounded Spring component stereotype subset in an annotation block. */
static boolean springComponentAnnotations(SourceFile file, String block) {
    return canonicalAnnotation(file, block, "Service", "org.springframework.stereotype.Service")
        || canonicalAnnotation(file, block, "Component", "org.springframework.stereotype.Component")
        || canonicalAnnotation(file, block, "Repository", "org.springframework.stereotype.Repository")
        || canonicalAnnotation(
            file, block, "Configuration", "org.springframework.context.annotation.Configuration")
        || canonicalAnnotation(file, block, "Controller", "org.springframework.stereotype.Controller")
        || canonicalAnnotation(
            file, block, "RestController", "org.springframework.web.bind.annotation.RestController")
        || canonicalAnnotation(file, block, "Named", "jakarta.inject.Named", "javax.inject.Named");
  }

  /** Extracts source spellings for canonically resolved Spring annotations. */
static List<String> canonicalAnnotationSources(
      SourceFile file, String block, List<String> names) {
    List<String> result = new ArrayList<>();
    for (String name : names) {
      result.addAll(canonicalSpringAnnotationOccurrences(file, block, name).stream()
          .map(AnnotationOccurrence::source)
          .toList());
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

  /** Resolves a supported Spring annotation without accepting lookalike or wildcard imports. */
static boolean canonicalSpringAnnotation(SourceFile file, String block, String simpleName) {
    return !canonicalSpringAnnotationOccurrences(file, block, simpleName).isEmpty();
  }
}
