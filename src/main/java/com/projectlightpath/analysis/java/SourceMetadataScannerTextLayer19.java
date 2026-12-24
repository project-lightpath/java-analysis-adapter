package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer19 extends SourceMetadataScannerTextLayer18 {

  SourceMetadataScannerTextLayer19(AnalysisContext context) {
    super(context);
  }



static int localTypeScopeEnd(SourceFile sourceFile, TypeInfo type) {
    MethodInfo owner = methodContaining(sourceFile, Math.max(0, type.start() - 1));
    if (owner.name().equals("<unknown>")) {
      return type.end();
    }
    String source = sourceFile.structuralSource();
    int methodOpening = methodBodyOpening(source, owner.start());
    if (methodOpening < 0) {
      return type.end();
    }
    int blockOpening = enclosingBlockOpening(source, methodOpening, type.start());
    int blockEnd = blockOpening < 0 ? -1 : matchingDelimiter(source, blockOpening, '{', '}');
    return blockEnd >= 0 ? blockEnd : type.end();
  }

  /** Returns the annotation-bearing declaration prefix for one source-level owner name. */
static String typeAnnotationBlock(SourceFile file, String typeName) {
    if (file.typeName().equals(typeName)) {
      return file.classAnnotationBlock();
    }
    return typeDeclaration(file, typeName)
        .map(type -> typeAnnotationBlock(file, type.start()))
        .orElse("");
  }

static String typeHeader(SourceFile file, String typeName) {
    String source = file.structuralSource();
    // Issue #165 appendix C (CodeRabbit round 6 finding 3): resolve the
    // declaration by NAME, never by the file's fabricated
    // typeDeclarationStart — in a compact source file that start is 0 and
    // the header of the FIRST declared member type would be misread as
    // the implicit class's header (fabricating, e.g., a Spring Data
    // repository contract for the implicit class). The implicit class has
    // no declaration, so it has no header.
    int declarationStart = typeDeclaration(file, typeName)
        .map(TypeInfo::start)
        .orElse(-1);
    if (declarationStart < 0) {
      return "";
    }
    int bodyStart = typeHeaderBodyStart(source, declarationStart);
    return source.substring(declarationStart, bodyStart);
  }

  /** Extracts normalized qualifiers after removing comments and ordinary annotations. */
static List<String> qualifierNames(String block) {
    return qualifierNames(null, block);
  }

static boolean isAccessibleMethod(
      SourceFile declaringFile, SourceFile siteFile, MethodInfo method, String siteType) {
    String declaration = declaringFile.structuralSource()
        .substring(method.start(), Math.min(method.end(), declaringFile.structuralSource().length()));
    String declaringType = typeContaining(declaringFile, method.start());
    boolean privateMethod = Pattern.compile("\\bprivate\\b").matcher(declaration).find();
    boolean lexicalAccess = siteType.equals(declaringType)
        || siteType.startsWith(declaringType + "$");
    if (privateMethod) {
      return lexicalAccess;
    }
    if (isInterfaceType(declaringFile, declaringType)
        && !lexicalAccess
        && Pattern.compile("\\bstatic\\b").matcher(declaration).find()) {
      return false;
    }
    return declaringFile.packageName().equals(siteFile.packageName())
        || Pattern.compile("\\b(?:public|protected)\\b").matcher(declaration).find()
        || isInterfaceType(declaringFile, declaringType);
  }

  List<String> localTypeCandidatesForOwner(
      String simpleName, String owner, SourceFile sourceFile, int siteOffset) {
    TypeReference ownerReference = findTypeReference(owner);
    if (ownerReference == null) {
      return List.of();
    }
    return typeDeclarations(sourceFile).stream()
        .filter(type -> type.name().equals(simpleName))
        .filter(type -> isLocalType(sourceFile, type))
        .filter(type -> {
          TypeInfo enclosing = enclosingType(sourceFile, type);
          return enclosing != null && enclosing.start() == ownerReference.type().start();
        })
        .filter(type -> type.start() <= siteOffset)
        .filter(type -> localTypeScopeEnd(sourceFile, type) >= siteOffset)
        .sorted(Comparator.comparingInt(TypeInfo::start).reversed())
        .map(type -> typeContaining(sourceFile, type.start()))
        .distinct()
        .limit(1)
        .toList();
  }

  List<String> localTypeCandidates(String simpleName, SourceFile sourceFile, int siteOffset) {
    return typeDeclarations(sourceFile).stream()
        .filter(type -> type.name().equals(simpleName))
        .filter(type -> isLocalType(sourceFile, type))
        .filter(type -> type.start() <= siteOffset)
        .filter(type -> localTypeScopeEnd(sourceFile, type) >= siteOffset)
        .sorted(Comparator.comparingInt(TypeInfo::start).reversed())
        .map(type -> typeContaining(sourceFile, type.start()))
        .distinct()
        .limit(1)
        .toList();
  }

  /** Recognizes a canonical Spring component stereotype on one source type. */
static boolean springComponent(SourceFile file, String typeName) {
    if (file.typeName().equals(typeName)) {
      return springComponent(file);
    }
    return typeDeclaration(file, typeName)
        .filter(type -> !isLocalType(file, type))
        .map(type -> typeAnnotationBlock(file, type.start()))
        .map(block -> springComponentAnnotations(file, block))
        .orElse(false);
  }

  /** Returns the declaration header before its top-level body. */
static String typeHeader(SourceFile file) {
    return typeHeader(file, file.typeName());
  }

  /** Adds explicit or implicit resource-name qualifiers for injection points. */
  static List<String> injectionQualifiers(
      SourceFile file,
      String annotations,
      String defaultName,
      boolean cdi,
      boolean setterMethod) {
    List<String> result = new ArrayList<>(qualifierNames(annotations));
    if (cdi && hasAnnotation(annotations, "Named")) {
      for (int index = 0; index < result.size(); index++) {
        if (result.get(index).equals("Named:") && !defaultName.isBlank()) {
          result.set(index, "Named:" + defaultName);
        }
      }
    }
    // CodeRabbit PR #325 (major) + round-5 (CR-18): a QUALIFIED foreign
    // Resource no longer mints a `Resource:` family (the tier rule), so
    // the suffix-matching `hasAnnotation` guard would ADD
    // `ResourceDefault:` from a foreign annotation the base suppressed
    // via its family. The default enrichment admits only canonical
    // Resource occurrences — a SIMPLE spelling counts only when its
    // single-type import binds it to jakarta/javax.annotation.Resource
    // (unbound and lookalike-bound spellings decline, a declared compact
    // delta). Since the S2a slice (#353) a wildcard-bound simple
    // spelling ADMITS at the injection mints through the arbiter
    // (MintArbitration), and the per-marker Resource binding
    // decision ORs the admit into JavacFrameworkQualifierFamilies
    // .injectionQualifiers's default-name conjunct via the
    // wildcardResourceAdmit flag (#340 CR1 thread 4980952563; see
    // hasCanonicalResourceAnnotation); THIS production-dead legacy
    // seam (unit-lane only, WsQualifiedAnnotationNameTest) keeps the
    // declining textual predicate).
    if (hasCanonicalResourceAnnotation(file, annotations)
        && result.stream().noneMatch(value -> value.startsWith("Resource:"))) {
      String name = defaultName;
      if (setterMethod && name.startsWith("set") && name.length() > 3) {
        name = decapitalizeBeanProperty(name.substring(3));
      }
      result.add("ResourceDefault:" + name);
    }
    return List.copyOf(result);
  }

  /** Applies JavaBeans decapitalization to an implicit setter property name. */
  private static String decapitalizeBeanProperty(String property) {
    if (property.length() < 2
        || !Character.isUpperCase(property.charAt(0))
        || !Character.isUpperCase(property.charAt(1))) {
      return Character.toLowerCase(property.charAt(0)) + property.substring(1);
    }
    return property;
  }

static List<Parameter> parameters(SourceFile file, String source) {
    List<Parameter> result = new ArrayList<>();
    for (String raw : splitArguments(source)) {
      List<String> qualifiers = qualifierNames(file, raw);
      String cleaned = maskAnnotationArguments(stripComments(raw))
          .replaceAll(STRIP_ANNOTATION_NAME, " ").trim();
      cleaned = cleaned.replaceAll("\\b(final|volatile|transient)\\b", "").trim();
      // CR-5 boundary shape: whitespace inside/around array brackets
      // (`String args []`, `int grid[ ]`) collapses to the tight form
      // BEFORE the type/name split — the retired C-style arm once
      // admitted `args []` and the plain split would corrupt both
      // fields (impl-review finding 4).
      cleaned = cleaned.replaceAll("\\s*\\[\\s*\\]", "[]").trim();
      // CR2-2 (PLAN-266 §6): the collapse can eat the type/name
      // boundary (`String []args` → `String[]args`) — re-insert it
      // whenever a `[]` or varargs `...` is immediately followed by an
      // identifier character (`String[]args` and `String...args` are
      // legal Java and previously dropped).
      cleaned = cleaned.replaceAll("\\[\\](?=[A-Za-z_$\\p{L}])", "[] ");
      cleaned = cleaned.replaceAll("\\.\\.\\.(?=[A-Za-z_$\\p{L}])", "... ");
      if (cleaned.isBlank()) {
        continue;
      }
      // CR2-1: the split reads the last JAVA WHITESPACE — tabs and
      // newlines separate a parameter's type and name too
      // (`main(String\targs[])` lost its entrypoint under the
      // ASCII-space split).
      int separator = -1;
      for (int index = cleaned.length() - 1; index >= 0; index--) {
        if (Character.isWhitespace(cleaned.charAt(index))) {
          separator = index;
          break;
        }
      }
      if (separator < 0) {
        continue;
      }
      String type = cleaned.substring(0, separator).trim();
      String name = cleaned.substring(separator + 1).trim();
      // CR-5 (#266, matrix row 21): fold name-side array dimensions
      // into the effective type — `String args[]` parses as
      // type `String[]`, name `args` (every rank; `int grid[][]` →
      // `int[][] grid`). A C-style trailing [] is never meaningful
      // name content, so the move is javac-correct for every consumer;
      // a name-side-dim overload can then no longer masquerade as the
      // scalar callback shape.
      while (name.endsWith("[]")) {
        name = name.substring(0, name.length() - 2);
        type = type + "[]";
      }
      if (type.endsWith("...")) {
        type = type.substring(0, type.length() - 3) + "[]";
      }
      result.add(new Parameter(type, name, qualifiers));
    }
    return List.copyOf(result);
  }

  List<String> declaredTypeCandidates(String spelling, SourceFile sourceFile, int siteOffset) {
    String normalized = spelling == null ? "" : spelling.trim();
    if (normalized.isBlank()) {
      return List.of();
    }
    if (!normalized.contains(".")) {
      List<String> local = localTypeCandidates(normalized, sourceFile, siteOffset);
      if (!local.isEmpty()) {
        return local;
      }
    }
    // CR-2 (PLAN-342 §9): the joins map is the single enumeration —
    // the candidate list derives from its key set, so candidate/join
    // divergence is structurally impossible and the order matches
    // allDeclaredTypeNames()'s distinct() first-occurrence order.
    Map<String, Set<Integer>> nestingJoins = declaredNestingJoins();
    List<String> declared = List.copyOf(nestingJoins.keySet());
    return normalized.contains(".")
        ? qualifiedDeclaredTypeCandidates(
            normalized, sourceFile, declared, nestingJoins)
        : nestedDeclaredTypeCandidates(normalized, sourceFile, siteOffset, declared);
  }
}
