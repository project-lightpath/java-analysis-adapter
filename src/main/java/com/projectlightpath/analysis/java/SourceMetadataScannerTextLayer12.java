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
        .replaceAll(STRIP_ANNOTATION_NAME, " ")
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
      SourceMetadataScanner scanner,
      InheritedShadowScope inheritedShadowScope,
      SourceFile file, String ownerTypeName, String block,
      String simpleName, Set<String> canonical, boolean headerScoped) {
    List<AnnotationOccurrence> occurrences = annotationOccurrences(block, simpleName);
    if (occurrences.isEmpty()) {
      return List.of();
    }
    boolean canonicalImport = importedTypes(simpleName, file).stream().anyMatch(canonical::contains);
    // #246 item B / #301 (PLAN-246 §B, PLAN-301 D5): a simple spelling
    // admits only when the name BINDS to the single-type import at the
    // occurrence's scope — MEMBER and INHERITED namesakes shadow it
    // (JLS 6.4.1). BODY consults the owner's inherited members;
    // HEADER consults only the enclosing chain (JDK-4901280). A null
    // scanner/ownerTypeName keeps the pre-#246 wrapper residual.
    return occurrences.stream()
        .filter(occurrence -> canonical.contains(annotationType(occurrence.source()))
            || annotationType(occurrence.source()).equals(simpleName) && canonicalImport
                // #246 §CR1 P1 (CR-1/CR-2, JLS 6.3): headerScoped swaps
                // the shadow scope for occurrences at a CLASS HEADER —
                // a member namesake's scope (the class BODY) does not
                // yet cover its own class header (JDK-4901280), so only proper
                // ANCESTOR scopes shadow there; method-body, parameter-list
                // and annotation-block occurrences keep the body scope
                // (the original guard, K133).
                && (ownerTypeName == null
                    || !(headerScoped
                        ? memberTypeShadowsImportForHeader(
                            file, simpleName, ownerTypeName)
                        : memberTypeShadowsImportFor(
                            file, simpleName, ownerTypeName))
                    && !inheritedMemberShadows(
                        scanner, inheritedShadowScope, file,
                        simpleName, ownerTypeName)))
        .toList();
  }

  /**
   * The #301 D5 inherited member-type shadow: BODY consults the owner's
   * own single-level inherited members plus the enclosing chain; HEADER
   * consults only the enclosing chain. A null scanner keeps the
   * pre-#301 behavior (the recorded wrapper residual).
   */
  private static boolean inheritedMemberShadows(
      SourceMetadataScanner scanner,
      InheritedShadowScope inheritedShadowScope,
      SourceFile file,
      String simpleName,
      String ownerTypeName) {
    if (scanner == null) {
      return false;
    }
    return InheritedMemberNames.inheritedMemberTypeNames(
            scanner, file, ownerTypeName,
            inheritedShadowScope == InheritedShadowScope.BODY)
        .contains(simpleName);
  }

  /**
   * #246 item B: the member-type-shadows-import guard, ENCLOSING-CHAIN
   * SCOPED — a member type shadows the import only when its ENCLOSING
   * type contains the owner POSITIONALLY ({@link
   * #ownerNestedInEnclosing}, never a {@code $}-prefix, K147).
   * MEMBER-only, LOCAL-EXCLUDED (K90).
   */
  static boolean memberTypeShadowsImportFor(
      SourceFile file, String simpleName, String ownerTypeName) {
    for (SourceMetadataScannerState.TypeInfo type : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (enclosing == null) {
        continue;
      }
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)
          // The CodeRabbit round-9 R9-2 third-order sibling fold
          // (PLAN-321 §25.5, the execution extension): the
          // enclosing-side IDENTITY tie — the member's ACTUAL
          // enclosing declaration (by position) must contain the
          // owner. The K90 filter never excludes MEMBERS of local
          // classes (isLocalType is false for them), and a local's
          // `$`-ordinal render string-equals a literal-`$` type,
          // so the render alone lies (the #349 collision; the
          // owner is not inside the local, the shadow never
          // fires at javac).
          && enclosingPositionallyContainsOwner(file, type, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * #347 (PLAN-347 §2.1): true when the given level declares a member
   * type named {@code simpleName} — the strictly level-scoped consult
   * for the interleaved walk. A LOCAL-class level never matches (the
   * K90 filter; the #349 render-collision discipline at the match
   * below).
   */
  static boolean levelDeclaresMemberType(
      SourceFile file, String levelDeclaredName,
      int levelDeclarationStart, String simpleName) {
    for (SourceMetadataScannerState.TypeInfo type
        : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      // The CodeRabbit round-9 R9-2 sibling fold (PLAN-321 §25.5):
      // the render equality PLUS the positional identity — a
      // member of a LOCAL class (whose `$`-ordinal render
      // string-equals a literal-`$` top-level level name) never
      // satisfies the level's member consult (the #349
      // discipline; the javadoc's K90-exemption claim did not
      // cover members-of-locals).
      if (levelDeclaredName.equals(enclosing)
          && WildcardBindingUniverse.isDirectMemberOf(
              file, type, levelDeclaredName, levelDeclarationStart)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The namesake declarations of one simple name in the file — real
   * member/local declarations only (the K90 discipline: locals never
   * shadow an import at these class-level sites). Shared by both
   * shadow-scope variants (the CPD dedup of §CR1's lint gate).
   */
  private static java.util.List<SourceMetadataScannerState.TypeInfo> namesakeDeclarations(
      SourceFile file, String simpleName) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(type -> simpleName.equals(type.name())
            && !SourceMetadataScanner.isLocalType(file, type))
        .toList();
  }

  /**
   * The enclosing owner of one namesake declaration: the innermost
   * DECLARED outer type's computed owner, the IMPLICIT class for a
   * zero-depth compact-file member (#246 §CR1 P11, javac-probed), or
   * null for a genuine top-level declaration in an ordinary file.
   */
  private static String namesakeEnclosingOwner(
      SourceFile file, SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
        .max(java.util.Comparator.comparingInt(
            SourceMetadataScannerState.TypeInfo::start))
        .map(outer -> SourceMetadataScanner.typeContaining(file, outer.start()))
        .orElseGet(() -> file.implicitClass()
            // #246 §CR3 S2 (CR 4901178628): an anonymous-CONTAINED
            // declaration is scoped to its anonymous body (JLS), never to
            // the implicit class — the fallback excludes it (the
            // compact-file Quarkus repro: the namesake borrowed the
            // implicit owner and killed the canonical runner at the file
            // root). Zero-depth member namesakes stay covered (k154).
            // The check reuses the isLocalType precedent (anonymousTypes()
            // noneMatch, inclusive both ends — no new layer seam).
            && SourceMetadataScannerFileExtracts.of(file).anonymousTypes()
                .stream().noneMatch(range ->
                    range.start() <= type.start() && type.start() <= range.end())
            ? file.typeName() : null);
  }

  /**
   * #246 §CR1 P1 (CR-1/CR-2, JLS 6.3): the HEADER-scoped form — a
   * member type's scope is the class BODY, so at class-header
   * occurrences only namesakes whose ENCLOSING type is a PROPER
   * ANCESTOR shadow the import (JDK-4901280). BODY occurrences keep
   * {@link #memberTypeShadowsImportFor} (K133).
   */
  static boolean memberTypeShadowsImportForHeader(
      SourceFile file, String simpleName, String ownerTypeName) {
    for (SourceMetadataScannerState.TypeInfo type : namesakeDeclarations(file, simpleName)) {
      String enclosing = namesakeEnclosingOwner(file, type);
      if (enclosing == null) {
        continue;
      }
      // JLS 6.3 (P1): the class's OWN members are out of scope at its
      // header — fire only when the occurrence's owner sits strictly
      // inside a PROPER ancestor (the self/nested-in-self shapes fail
      // the second conjunct). An implicit class folds in via P11: its
      // zero-depth members are body-scoped for BODY occurrences (the
      // k149b probe direction), never a proper-ancestor header here.
      if (ownerNestedInEnclosing(file, ownerTypeName, enclosing)
          && !ownerNestedInEnclosing(file, enclosing, ownerTypeName)
          // The round-9 R9-2 third-order sibling fold: the same
          // enclosing-side IDENTITY tie as the body-scoped form
          // (the #349 render collision never shadows at the
          // header either).
          && enclosingPositionallyContainsOwner(file, type, ownerTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The round-9 R9-2 identity tie (PLAN-321 §25.5, thread 5004770234):
   * true when the member's innermost enclosing declaration by POSITION
   * contains a declaration rendering {@code ownerTypeName}. IDENTITY-
   * based, never count-based; a TOP-LEVEL namesake passes vacuously
   * (K154); straddle shapes DELIBERATELY over-shadow (receipted —
   * precision loss, never a false definite).
   */
  private static boolean enclosingPositionallyContainsOwner(
      SourceFile file, SourceMetadataScannerState.TypeInfo member,
      String ownerTypeName) {
    SourceMetadataScannerState.TypeInfo innermost = null;
    for (SourceMetadataScannerState.TypeInfo candidate
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (candidate.start() < member.start()
          && member.start() < candidate.end()
          && (innermost == null || candidate.start() > innermost.start())) {
        innermost = candidate;
      }
    }
    if (innermost == null) {
      return true;
    }
    final SourceMetadataScannerState.TypeInfo encloser = innermost;
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(owner ->
            SourceMetadataScanner.typeContaining(file, owner.start())
                .equals(ownerTypeName)
            && encloser.start() <= owner.start()
            && owner.start() < encloser.end());
  }

  /**
   * #246 item B: positional containment, never a {@code $}-name prefix
   * (a CU may legally declare {@code Repo$X} beside {@code Repo}). The
   * owner counts as nested only when its declaration position lies
   * inside the enclosing type's span, LEFT-EDGE INCLUSIVE (owner ==
   * enclosing keeps firing, K133). ZERO or MULTIPLE name matches are
   * UNRESOLVABLE — fail closed to the prefix test.
   */
  static boolean ownerNestedInEnclosing(
      SourceFile file,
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

  /**
   * Checks a method declaration modifier without reading annotation
   * arguments as modifiers. #246 item F: maskStringLiterals interposed
   * BETWEEN stripComments and maskAnnotationArguments (the single
   * shared modifier helper, every caller inherits; K135).
   */
static boolean hasModifier(String block, String modifier) {
    // #238 seed S6: maskStringLiterals interposed BETWEEN
    // stripComments and the argument mask (the single shared modifier
    // helper — every caller inherits). Behavior-identical here: the
    // S0 internal chain already guarantees literal-safety — the
    // interposition is kept for provenance parity with the reference
    // state (external chains are idempotent-harmless, K132 pins the
    // invariants).
    String structural = maskAnnotationArguments(
        maskStringLiterals(stripComments(block == null ? "" : block)));
    // #246 §CR1 P3 (CR-5) + §CR2 Q2 (CR 4898901361): TRUE identifier
    // boundaries — '$' and UNICODE parts are Java identifier parts
    // (JLS 3.8), so \b and ASCII \w falsely tripped T$static and
    // éstatic. The javaIdentifierPart class covers both (receipts:
    // PLAN-246 §CR1 P3/§CR2; k151 + k160 pin both directions).
    return Pattern.compile("(?<!\\p{javaJavaIdentifierPart})" + Pattern.quote(modifier)
        + "(?!\\p{javaJavaIdentifierPart})").matcher(structural).find();
  }

  /**
   * Recognizes only the CDI producer annotation, not JAX-RS response
   * producers. #246 item B: a simple {@code @Produces} admits only
   * when the name BINDS to the canonical at the method's scope — a
   * MEMBER namesake shadows the single-type import
   * ({@link #memberTypeShadowsImportFor}, JLS 6.4.1, K142); a
   * TOP-LEVEL namesake shadows the ON-DEMAND import CU-WIDE (K143 —
   * the arm uses anyMatch, never noneMatch).
   */
  static boolean cdiProducerAnnotation(
      SourceFile file, String ownerTypeName, String block) {
    // #246 §CR1 P4 (CR-6) / #300 round-2 / #302 D5: ONE tolerant import
    // parser for both decisions — wildcardCdiImporter delegates to the
    // same ws-tolerant, literal-masked parse as importsCdiProducer
    // (never two tolerances for one decision; k143b).
    boolean wildcardCdiImporter =
        SourceMetadataScannerTextLayer05.wildcardCdiImporter(file);
    boolean topLevelProduces = SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(type -> type.name().equals("Produces"))
        .filter(type -> !SourceMetadataScanner.isLocalType(file, type))
        // #246 §CR3 S2 (the R1-F4 twin): an anonymous-CONTAINED
        // namesake is NOT top-level — isLocalType deliberately counts it
        // non-local, so the span check alone would arm the CU-wide
        // wildcard shadow from inside an anonymous body (the compact-file
        // twin of the Quarkus repro). Excluded; genuine top-level and
        // zero-depth member namesakes keep firing (k142/k143/k154).
        .filter(type -> SourceMetadataScannerFileExtracts.of(file)
            .anonymousTypes().stream().noneMatch(range ->
                range.start() <= type.start() && type.start() <= range.end()))
        .anyMatch(type -> SourceMetadataScanner.typeDeclarations(file).stream()
            .noneMatch(outer -> outer.start() < type.start()
                && type.start() < outer.end()));
    boolean shadowed = memberTypeShadowsImportFor(file, "Produces", ownerTypeName)
        || (wildcardCdiImporter && topLevelProduces);
    // CodeRabbit round 1 (thread 4980952536): the occurrence search reads
    // the RAW block — a nested VALUE occurrence `@Carrier(@Produces)`
    // armed the admit (the K127h class). Mask the annotation arguments
    // before the search (a direct `@Produces` keeps its name token after
    // masking, so it still matches; the raw block stays unchanged for
    // every other consumer).
    String maskedBlock =
        SourceMetadataScanner.maskAnnotationArguments(block);
    return annotationOccurrences(maskedBlock, "Produces").stream()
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
