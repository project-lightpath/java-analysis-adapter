package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer12 extends SourceMetadataScannerTextLayer11 {

  SourceMetadataScannerTextLayer12(AnalysisContext context) {
    super(context);
  }



  /** Extracts the outer return type, retaining generic arguments for producer matching. */
static String returnType(String declaration) {
    String cleaned = maskAnnotationArguments(stripComments(declaration))
        .replaceAll("@[A-Za-z_][\\w.]*", " ")
        .replaceAll("\\b(public|protected|private|static|final|synchronized|abstract|native|default|strictfp)\\b", " ")
        .trim();
    cleaned = compactGenericWhitespace(cleaned);
    if (cleaned.isBlank()) {
      return "";
    }
    String[] parts = cleaned.split("\\s+");
    return parts[parts.length - 1].trim();
  }

  /** Extracts exact source spellings for a bounded set of annotation names. */
static List<String> annotationSources(String block, List<String> names) {
    List<String> result = new ArrayList<>();
    for (String name : names) {
      result.addAll(annotationOccurrences(block, name).stream()
          .map(AnnotationOccurrence::source)
          .toList());
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

static boolean hasAnnotation(String block, String name) {
    return !annotationOccurrences(block, name).isEmpty();
  }

static List<AnnotationOccurrence> canonicalAnnotationOccurrences(
      SourceFile file, String ownerTypeName, String block,
      String simpleName, Set<String> canonical) {
    List<AnnotationOccurrence> occurrences = annotationOccurrences(block, simpleName);
    if (occurrences.isEmpty()) {
      return List.of();
    }
    boolean canonicalImport = importedTypes(simpleName, file).stream().anyMatch(canonical::contains);
    // #242 rounds 15-18 (DAgUv, ENCLOSING-SCOPED after the z23c10
    // regression): a simple spelling admits only when the name
    // BINDS to the import at the occurrence's scope. JLS
    // 6.4.1/6.3: a MEMBER type with the annotation's simple name
    // shadows the single-type import inside its ENCLOSING TYPE'S
    // BODY — not file-wide (a namesake in a SIBLING top-level type
    // is out of scope at the occurrence, z23c10 pins the
    // true-binding case) and not a method-local namesake (in scope
    // only inside its method; the positions this seam reads are
    // headers/annotation blocks/parameter lists, outside any
    // body-local scope, K90). ownerTypeName == null means the
    // caller's wrapper has no owner in hand: the guard is SKIPPED
    // and the path keeps its pre-#242 behavior (the recorded
    // residual, PLAN-238 round 18).
    return occurrences.stream()
        .filter(occurrence -> canonical.contains(annotationType(occurrence.source()))
            || annotationType(occurrence.source()).equals(simpleName) && canonicalImport
                && (ownerTypeName == null
                    || !memberTypeShadowsImportFor(
                        file, simpleName, ownerTypeName)))
        .toList();
  }

  /**
   * #242 rounds 15-18: the member-type-shadows-import guard,
   * ENCLOSING-CHAIN SCOPED (the memberTypeShadowsImport pattern):
   * a member type named {@code simpleName} shadows the single-type
   * import at the occurrence only when its ENCLOSING type is the
   * occurrence's owner or an ancestor of it (ownerTypeName equals
   * the enclosing type, or startsWith enclosing + "$"). MEMBER-only
   * and LOCAL-EXCLUDED (the K90 discipline).
   */
  static boolean memberTypeShadowsImportFor(
      SourceFile file, String simpleName, String ownerTypeName) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!simpleName.equals(type.name())
          || SourceMetadataScanner.isLocalType(file, type)) {
        continue;
      }
      String enclosing = SourceMetadataScanner.typeDeclarations(file).stream()
          .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
          .max(java.util.Comparator.comparingInt(
              SourceMetadataScannerState.TypeInfo::start))
          .map(outer -> SourceMetadataScanner.typeContaining(file, outer.start()))
          .orElse(null);
      if (enclosing == null) {
        continue;
      }
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)) {
        return true;
      }
    }
    return false;
  }

  /**
   * #242 round 17 (DFTI5): positional containment, never a `$`-name
   * prefix — a REAL TOP-LEVEL type whose simple name CONTAINS `$`
   * (a CU may legally declare `Repo$X` beside `Repo`) is not nested
   * inside the other. The owner counts as nested only when its OWN
   * declaration position lies inside the enclosing type's
   * declaration span, LEFT-EDGE INCLUSIVE so owner == enclosing
   * (self-containment, the z23c8/K133 shape) keeps firing. The
   * name-to-declaration resolution must be UNIQUE: a CU may hold a
   * top-level `Repo$X` AND a nested member rendering to the same
   * containing-name, so ZERO or MULTIPLE matches are UNRESOLVABLE
   * — fail closed to the prefix test (the decline-safe direction).
   */
  static boolean ownerNestedInEnclosing(
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName,
      String enclosingName) {
    if (ownerTypeName.equals(enclosingName)) {
      return true;
    }
    java.util.List<SourceMetadataScannerState.TypeInfo> owners =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> SourceMetadataScanner.typeContaining(file, type.start())
                .equals(ownerTypeName))
            .toList();
    java.util.List<SourceMetadataScannerState.TypeInfo> enclosings =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> SourceMetadataScanner.typeContaining(file, type.start())
                .equals(enclosingName))
            .toList();
    if (owners.size() != 1 || enclosings.size() != 1) {
      return ownerTypeName.startsWith(enclosingName + "$");
    }
    SourceMetadataScannerState.TypeInfo owner = owners.get(0);
    SourceMetadataScannerState.TypeInfo enclosing = enclosings.get(0);
    return enclosing.start() <= owner.start() && owner.start() < enclosing.end();
  }

  /** Checks a method declaration modifier without reading annotation arguments as modifiers. */
static boolean hasModifier(String block, String modifier) {
    // #242 round 15 (DAgU8): the full C7vu5 chain — maskStringLiterals
    // interposed BETWEEN stripComments and maskAnnotationArguments
    // (the single shared modifier helper, every caller inherits). A
    // two-literal quote-state swallow could otherwise erase a REAL
    // modifier between the literals (“@Note("@c(") public static
    // @End(")")” lost its static); literals inside annotation
    // arguments were already blanked by the argument mask, so the
    // interposition can only restore erased modifiers, never
    // unmask new ones.
    String structural = maskAnnotationArguments(
        maskStringLiterals(stripComments(block == null ? "" : block)));
    return Pattern.compile("\\b" + Pattern.quote(modifier) + "\\b").matcher(structural).find();
  }

  /** Recognizes only the CDI producer annotation, not JAX-RS response producers. */
static boolean cdiProducerAnnotation(SourceFile file, String ownerTypeName, String block) {
    // #242 round 18 (the namesake-class completion), ENCLOSING-SCOPED:
    // the simple @Produces spelling admits only when the name BINDS
    // to the imported canonical annotation at the method's scope.
    // A MEMBER type named Produces shadows a SINGLE-TYPE import inside
    // its enclosing type's body (memberTypeShadowsImportFor, JLS
    // 6.4.1; a namesake in a SIBLING type is out of scope, z23c10's
    // rule). The ON-DEMAND import form is shadowed CU-WIDE by any
    // same-CU TOP-LEVEL type named Produces (JLS 6.4.1 — the weakest
    // declaration form; file-level scope is CORRECT for top-level).
    // Pre-fix a same-CU member namesake made a lookalike a CDI
    // producer — the false-DEFINITE direction (K142). Residual: the
    // same-PACKAGE arm (cross-file sight) stays with #243's class.
    boolean wildcardCdiImporter = file.structuralSource().contains(
            "import jakarta.enterprise.inject.*;")
        || file.structuralSource().contains("import javax.enterprise.inject.*;");
    // #242 round 16 (DDbGR): anyMatch, NOT noneMatch — a file with
    // NO Produces declaration has an EMPTY stream and noneMatch
    // returned true vacuously, rejecting every valid wildcard-import
    // producer. The guard requires an ACTUAL top-level Produces
    // declaration (a Produces type with NO enclosing type).
    boolean topLevelProduces = SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(type -> type.name().equals("Produces"))
        .filter(type -> !SourceMetadataScanner.isLocalType(file, type))
        .anyMatch(type -> SourceMetadataScanner.typeDeclarations(file).stream()
            .noneMatch(outer -> outer.start() < type.start()
                && type.start() < outer.end()));
    boolean shadowed = memberTypeShadowsImportFor(file, "Produces", ownerTypeName)
        || (wildcardCdiImporter && topLevelProduces);
    return annotationOccurrences(block, "Produces").stream()
        .map(AnnotationOccurrence::source)
        .map(SourceMetadataScanner::annotationType)
        .anyMatch(annotation -> CDI_PRODUCER_ANNOTATIONS.contains(annotation)
            || annotation.equals("Produces") && importsCdiProducer(file)
                && !shadowed);
  }

static String selectedValue(String args, String attribute) {
    if (attribute == null) {
      String explicit = attributeValue(args, "value");
      return explicit == null ? args.trim() : explicit;
    }
    String selected = attributeValue(args, attribute);
    return selected == null ? "" : selected;
  }

static List<String> annotationArguments(String block, String name) {
    return annotationOccurrences(block, name).stream().map(AnnotationOccurrence::arguments).toList();
  }

  /** Resolves on-demand imports only against unambiguous scanned source types. */
  List<String> onDemandImportedTypes(String type, SourceFile sourceFile) {
    return onDemandImportedTypeNames(
        type,
        sourceFile,
        files().stream().map(SourceFile::typeName));
  }

  /** Resolves on-demand imports against the bounded set of known JDK types. */
static List<String> onDemandImportedJdkTypes(String type, SourceFile sourceFile) {
    return onDemandImportedTypeNames(type, sourceFile, KNOWN_JDK_TYPE_NAMES.stream());
  }

static Optional<List<String>> typeVariableBoundsInParameters(
      String parameters, String variable) {
    for (String parameter : splitTopLevelArguments(parameters)) {
      String normalizedParameter = stripLeadingTypeParameterAnnotations(parameter);
      Matcher declaration = Pattern.compile(
              "^\\s*" + Pattern.quote(variable) + "(?:\\s+extends\\s+(.+))?\\s*$")
          .matcher(normalizedParameter);
      if (!declaration.matches()) {
        continue;
      }
      if (declaration.group(1) == null) {
        return Optional.of(List.of());
      }
      return Optional.of(splitTypeIntersectionBounds(declaration.group(1)).stream()
          .map(SourceMetadataScanner::stripLeadingTypeParameterAnnotations)
          .filter(bound -> !bound.isBlank())
          .toList());
    }
    return Optional.empty();
  }

static List<String> parentSpellings(TypeInfo type, String header) {
    int extendsIndex = topLevelKeywordIndex(header, "extends");
    int implementsIndex = topLevelKeywordIndex(header, "implements");
    int permitsIndex = topLevelKeywordIndex(header, "permits");
    List<String> result = new ArrayList<>();
    if (type.kind().equals("interface")) {
      addInterfaceParents(result, header, extendsIndex, permitsIndex);
    } else {
      addClassParents(result, header, extendsIndex, implementsIndex, permitsIndex);
    }
    return result;
  }

static Optional<ForScope> forScopeAt(String source, int declaration, int opening) {
    int closing = matchingDelimiter(source, opening, '(', ')');
    if (closing < 0 || declaration <= opening || declaration >= closing) {
      return Optional.empty();
    }
    int semicolon = topLevelHeaderDelimiter(source, opening + 1, closing, ';');
    int colon = semicolon < 0
        ? topLevelHeaderDelimiter(source, opening + 1, closing, ':')
        : -1;
    if ((semicolon < 0 || declaration >= semicolon)
        && (colon < 0 || declaration >= colon)) {
      return Optional.empty();
    }
    int bodyStart = skipWhitespace(source, closing + 1);
    int bodyEnd = bodyStart < source.length() && source.charAt(bodyStart) == '{'
        ? matchingDelimiter(source, bodyStart, '{', '}')
        : statementEnd(source, bodyStart);
    return bodyEnd < 0
        ? Optional.empty()
        : Optional.of(new ForScope(opening, bodyStart, bodyEnd, semicolon < 0 && colon >= 0));
  }

static String dynamicTarget(String source, int offset, String symbol) {
    String literal = firstQuotedArgument(source, offset);
    if (symbol.equals("Class.forName") || symbol.equals("ClassLoader.loadClass")) {
      return (literal == null ? "unknown" : literal) + "#unknown";
    }
    if (symbol.equals("getDeclaredMethod") || symbol.equals("getMethod")) {
      return "unknown#" + (literal == null ? "unknown" : literal);
    }
    return "unknown#unknown";
  }
}
