package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.AnonymousType;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.FieldReference;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Characterization of the source-backed extraction used by the reflection and
 * framework scans, plus the per-file reuse contract of issue #11.
 */
class ScannerExtractionCacheTest {
  @TempDir Path temp;

  private static final String SAMPLE = """
      package demo;

      public class Sample {
        static class Nested {
          Object nested() { return null; }
        }
        interface Contract {
          default Object run() { return null; }
        }
        private int first = 1, second = 2;
        private Object holder = new Object() {
          Object anonymousBody() { return null; }
        };
        @Deprecated
        Sample() { }
        static {
          System.out.println("static");
        }
        {
          System.out.println("instance");
        }
        @Deprecated
        public Object annotated(String value) { return value; }
        Object generic() { return null; }
      }
      """;

  @Test
  void methodExtractionIsStableAndCachedPerFile() throws IOException {
    SourceFile file = sourceFile("method-cache", SAMPLE);

    List<MethodInfo> first = SourceMetadataScannerTextLayer13.methods(file);
    List<MethodInfo> second = SourceMetadataScannerTextLayer13.methods(file);

    assertEquals(
        List.of("nested", "run", "anonymousBody", "Sample", "annotated", "generic"),
        first.stream().map(MethodInfo::name).toList(),
        first.toString());
    assertEquals(
        List.of("", "", "", "", "String value", ""),
        first.stream().map(MethodInfo::parameters).toList(),
        first.toString());
    assertEquals(List.of("Object", "Object", "Object", ";", "Object", "Object"),
        first.stream().map(MethodInfo::returnType).toList(), first.toString());
    assertTrue(first.stream().filter(method -> method.name().equals("annotated"))
        .allMatch(method -> method.line() == 22), first.toString());
    assertSame(first, second, "the per-file method extraction must be reused");
  }

  @Test
  void constructorTypeAndAnonymousExtractionIsStable() throws IOException {
    SourceFile file = sourceFile("constructor-cache", SAMPLE);

    List<MethodInfo> constructors = SourceMetadataScannerTextLayer11.constructors(file);
    List<TypeInfo> types = SourceMetadataScannerTextLayer08.typeDeclarations(file);
    List<AnonymousType> anonymous = SourceMetadataScannerTextLayer15.anonymousTypes(file);

    assertEquals(1, constructors.size(), constructors.toString());
    assertEquals("<init>", constructors.get(0).name(), constructors.toString());
    assertEquals(
        List.of("Sample", "Nested", "Contract"),
        types.stream().map(TypeInfo::name).toList(),
        types.toString());
    assertEquals(
        List.of("class", "class", "interface"),
        types.stream().map(TypeInfo::kind).toList(),
        types.toString());
    assertEquals(1, anonymous.size(), anonymous.toString());
    assertSame(types, SourceMetadataScannerTextLayer08.typeDeclarations(file));
    assertSame(
        constructors, SourceMetadataScannerTextLayer11.constructors(file));
    assertSame(anonymous, SourceMetadataScannerTextLayer15.anonymousTypes(file));
  }

  @Test
  void braceDepthRestatedContractHoldsForEveryBoundaryCell() {
    List<String> sources = List.of(
        "",
        "{",
        "}",
        "a",
        "{}{}",
        "}}{{",
        "{{}}",
        "class A { void m() { if (x) { y(); } } }",
        "class A { String s = \"{\"; char c = '}'; }",
        "class A { String s = \"\"\"\n{ }\n\"\"\"; }",
        "@A({1, 2}) class B { }",
        "a\r\n{\r\n}\r\n");

    for (String source : sources) {
      String masked = SourceMetadataScannerTextLayer05.maskStringLiterals(
          JavaSourceText.stripComments(source));
      for (int index = -1; index <= masked.length() + 1; index++) {
        assertEquals(
            referenceBraceDepth(masked, index),
            SourceMetadataScannerTextLayer02.braceDepthAt(masked, index),
            "source=" + source + " index=" + index);
      }
    }
  }

  @Test
  void fieldInitializerEndRestatedContractHoldsForEveryBoundaryCell() {
    List<String> sources = List.of(
        "",
        ";",
        "= 1;",
        "= f(1;2);",
        "= a[1;2];",
        "= new X() { void m() { int a = 1; } };",
        "= {1;2}; x = 3;",
        "= 1",
        "= 1 distractor;",
        "= \"\"\"\n;\n\"\"\";",
        "= 1; = 2;");

    for (String source : sources) {
      for (int start = 0; start <= source.length(); start++) {
        assertEquals(
            referenceFieldInitializerEnd(source, start),
            SourceMetadataScannerTextLayer03.fieldInitializerEnd(source, start),
            "source=" + source + " start=" + start);
      }
    }
    assertThrows(
        StringIndexOutOfBoundsException.class,
        () -> SourceMetadataScannerTextLayer03.fieldInitializerEnd("x", -1),
        "a negative start is outside the contract and must not be silently clamped");
  }

  @Test
  void fileExtractsAreReusedForOneRun() throws IOException {
    SourceFile file = sourceFile("extracts-cache", SAMPLE);

    SourceMetadataScannerFileExtracts first = SourceMetadataScannerFileExtracts.of(file);
    SourceMetadataScannerFileExtracts second = SourceMetadataScannerFileExtracts.of(file);

    assertSame(first, second, "one run must reuse the extracts for a file");
    assertSame(first.methods(file), second.methods(file));
    assertSame(first.typeDeclarations(), second.typeDeclarations());
    assertSame(first.constructors(file), second.constructors(file));
    assertSame(first.anonymousTypes(), second.anonymousTypes());
    assertSame(first.literalMaskedSource(), second.literalMaskedSource());
    assertSame(first.declarationMaskedSource(), second.declarationMaskedSource());
  }

  @Test
  void extractsDoNotDependOnRequestOrder() throws IOException {
    SourceFile methodsFirst = sourceFile("order-methods-first", SAMPLE);
    List<MethodInfo> methods = SourceMetadataScannerFileExtracts.of(methodsFirst).methods(methodsFirst);
    List<TypeInfo> types = SourceMetadataScannerFileExtracts.of(methodsFirst).typeDeclarations();

    SourceFile typesFirst = sourceFile("order-types-first", SAMPLE);
    List<TypeInfo> otherTypes = SourceMetadataScannerFileExtracts.of(typesFirst).typeDeclarations();
    List<MethodInfo> otherMethods = SourceMetadataScannerFileExtracts.of(typesFirst).methods(typesFirst);

    assertEquals(methods, otherMethods);
    assertEquals(types, otherTypes);
  }

  @Test
  void samePathWithNewContentIsNotReused() throws IOException {
    String id = "freshness";
    String firstContent = "package demo; class Sample { Object first() { return null; } }\n";
    String secondContent =
        "package demo; class Sample { Object second() { return null; } }\n";

    SourceFile before = scannedSourceFile(id, firstContent, "demo/Sample.java");
    SourceMetadataScannerFileExtracts beforeExtracts = SourceMetadataScannerFileExtracts.of(before);
    assertEquals(List.of("first"), methodNames(before));

    SourceFile after = scannedSourceFile(id, secondContent, "demo/Sample.java");
    SourceMetadataScannerFileExtracts afterExtracts = SourceMetadataScannerFileExtracts.of(after);
    assertEquals(List.of("second"), methodNames(after));

    assertNotSame(beforeExtracts, afterExtracts,
        "a re-read of the same path must never answer from the previous content");
    assertEquals(List.of("first"), methodNames(before),
        "previously returned extracts keep their own values");

    SourceFile back = scannedSourceFile(id, firstContent, "demo/Sample.java");
    SourceMetadataScannerFileExtracts backExtracts = SourceMetadataScannerFileExtracts.of(back);
    assertNotSame(afterExtracts, backExtracts,
        "A->B->A must not answer from the B entry");
    assertEquals(List.of("first"), methodNames(back));
  }

  @Test
  void differentPathsDoNotShareExtracts() throws IOException {
    String source = "package demo; class Sample { Object run() { return null; } }\n";
    SourceFile one = scannedSourceFile("paths-one", source, "demo/One.java");
    SourceFile two = scannedSourceFile("paths-two", source, "demo/Two.java");

    assertNotSame(SourceMetadataScannerFileExtracts.of(one),
        SourceMetadataScannerFileExtracts.of(two));
  }

  @Test
  void braceIndexMatchesTheReferenceScanForEveryBoundaryCell() throws IOException {
    List<String> sources = List.of(
        "",
        "{",
        "}",
        "a",
        "{}{}",
        "}}{{",
        "{{}}",
        "class A { void m() { if (x) { y(); } } }",
        "class A { String s = \"{\"; char c = '}'; }",
        "class A { String s = \"\"\"\n{ }\n\"\"\"; }",
        "@A({1, 2}) class B { }",
        "a\r\n{\r\n}\r\n");
    for (String source : sources) {
      SourceFile file = syntheticSource(source);
      SourceMetadataScannerFileExtracts extracts = SourceMetadataScannerFileExtracts.of(file);
      String masked = extracts.literalMaskedSource();
      for (int offset = -1; offset <= masked.length() + 1; offset++) {
        assertEquals(
            referenceBraceDepth(masked, offset),
            extracts.braceDepthAt(offset),
            "source=" + source + " index=" + offset);
      }
    }
  }

  @Test
  void fieldExtentIndexMatchesTheReferenceScanForEveryBoundaryCell() throws IOException {
    List<String> sources = List.of(
        "",
        ";",
        "= 1;",
        "= f(1;2);",
        "= a[1;2];",
        "= new X() { void m() { int a = 1; } };",
        "= {1;2}; x = 3;",
        "= 1",
        "= 1 distractor;",
        "= \"\"\"\n;\n\"\"\";",
        "= 1; = 2;");
    for (String source : sources) {
      SourceFile file = syntheticSource(source);
      SourceMetadataScannerFileExtracts extracts = SourceMetadataScannerFileExtracts.of(file);
      String masked = extracts.literalMaskedSource();
      for (int start = 0; start <= masked.length(); start++) {
        assertEquals(
            referenceFieldInitializerEnd(masked, start),
            extracts.fieldInitializerEnd(start),
            "source=" + source + " start=" + start);
      }
    }
  }

  @Test
  void annotationArgumentsAreMaskedOnlyForDeclarations() throws IOException {
    String source = "package demo;\n"
        + "@Marker({1, 2})\n"
        + "class Sample {\n"
        + "  @Marker({\"a\", \"b\"})\n"
        + "  Object run(String value) { return value; }\n"
        + "}\n";
    SourceFile file = sourceFile("mask-variants", source);
    SourceMetadataScannerFileExtracts extracts = SourceMetadataScannerFileExtracts.of(file);

    assertEquals(file.structuralSource().length(), extracts.literalMaskedSource().length());
    assertEquals(file.structuralSource().length(), extracts.declarationMaskedSource().length());
    assertTrue(extracts.literalMaskedSource().contains("1, 2"),
        extracts.literalMaskedSource());
    assertFalse(extracts.declarationMaskedSource().contains("1, 2"),
        extracts.declarationMaskedSource());
  }

  @Test
  void samePathWithIdenticalContentIsReused() throws IOException {
    String id = "identical-content";
    String source = "package demo; class Sample { Object run() { return null; } }\n";
    SourceFile first = scannedSourceFile(id, source, "demo/Sample.java");
    SourceFile second = scannedSourceFile(id, source, "demo/Sample.java");

    assertNotSame(first.structuralSource(), second.structuralSource(),
        "every read must produce its own structural string");
    assertSame(SourceMetadataScannerFileExtracts.of(first),
        SourceMetadataScannerFileExtracts.of(second),
        "an unchanged file must share extracts across scanners");
  }

  @Test
  void initializerAttributionKeepsFieldAndBlockPrecedence() throws IOException {
    String id = "initializer-attribution";
    Path root = temp.resolve(id).resolve("src/main/java");
    Files.createDirectories(root.resolve("demo"));
    Files.writeString(root.resolve("demo/Sample.java"), """
        package demo;
        class Sample {
          static Object staticField = create("static");
          Object instanceField = create("instance");
          static { create("static-block"); }
          { create("instance-block"); }
          Object laterField = create("later");
          static Object create(Object value) { return value; }
        }
        """);
    SourceMetadataScanner scanner = new SourceMetadataScanner(contextFor(id, root));
    SourceFile file = scanner.files().get(0);

    assertInitializerAt(scanner, file, "create(\"static\")", "<clinit>", "staticField");
    assertInitializerAt(scanner, file, "create(\"instance\")", "<init>", "instanceField");
    assertInitializerAt(scanner, file, "create(\"static-block\")", "<clinit>", "");
    assertInitializerAt(scanner, file, "create(\"instance-block\")", "<init>", "");
    assertInitializerAt(scanner, file, "create(\"later\")", "<init>", "laterField");
  }

  @Test
  void visibleFieldSelectionKeepsTheNearestOwner() throws IOException {
    String id = "visible-field";
    Path root = temp.resolve(id).resolve("src/main/java");
    Files.createDirectories(root.resolve("demo"));
    Files.writeString(root.resolve("demo/Base.java"),
        "package demo; class Base { protected Object value; }\n");
    Files.writeString(root.resolve("demo/Sample.java"), """
        package demo;
        class Sample extends Base {
          private Object value;
          Object use() { return value; }
          private Object late;
          Object useLate() { return late; }
        }
        """);
    SourceMetadataScanner scanner = new SourceMetadataScanner(contextFor(id, root));
    SourceFile sample = scanner.files().stream()
        .filter(file -> file.simpleTypeName().equals("Sample"))
        .findFirst()
        .orElseThrow();

    FieldReference nearest = scanner.visibleField(
        sample, "value", offsetOf(sample, "return value"));
    assertNotNull(nearest, "the subclass field must hide the inherited field");
    assertEquals(sample.path(), nearest.file().path(), nearest.toString());
    assertEquals("Object", nearest.type(), nearest.toString());

    FieldReference late = scanner.visibleField(
        sample, "late", offsetOf(sample, "return late"));
    assertNotNull(late, "a field declared after the site is still visible");
    assertEquals(sample.path(), late.file().path(), late.toString());

    List<SourceMetadataScannerFileExtracts.FieldCandidate> candidates =
        SourceMetadataScannerFileExtracts.of(sample).fieldCandidates(sample);
    assertEquals(2, candidates.size(), candidates.toString());
    assertTrue(candidates.stream().noneMatch(candidate ->
        candidate.declaration().contains("use(")), candidates.toString());
  }

  private void assertInitializerAt(
      SourceMetadataScanner scanner,
      SourceFile file,
      String marker,
      String expectedName,
      String expectedDeclaration) {
    int offset = offsetOf(file, marker);
    MethodInfo info = SourceMetadataScannerTextLayer15.initializerContaining(file, offset)
        .orElseThrow(() -> new AssertionError("no initializer for " + marker));
    assertEquals(expectedName, info.name(), marker);
    assertTrue(info.start() <= offset && info.end() > offset,
        marker + " -> " + info);
    if (!expectedDeclaration.isEmpty()) {
      assertTrue(info.annotationBlock().contains(expectedDeclaration), info.toString());
    }
  }

  private static int offsetOf(SourceFile file, String marker) {
    int offset = file.source().indexOf(marker);
    assertTrue(offset >= 0, "missing marker: " + marker);
    return offset;
  }

  @Test
  void rawSourceIdentityIsRequiredForReuse() {
    String structural = "class Sample { }";
    Path shared = Path.of("shared-raw-source.java");
    SourceFile first = new SourceFile(
        shared, "shared", "class Sample { }", structural,
        "demo", "demo.Sample", "Sample", 0, false, false);
    SourceFile samePathNewRaw = new SourceFile(
        shared, "shared", "class Sample { /* edited */ }", structural,
        "demo", "demo.Sample", "Sample", 0, false, false);

    assertSame(first.structuralSource(), samePathNewRaw.structuralSource());
    assertNotSame(SourceMetadataScannerFileExtracts.of(first),
        SourceMetadataScannerFileExtracts.of(samePathNewRaw),
        "extraction copies raw-source text, so a structural match alone must not be reused");
  }

  @Test
  void onDemandImportLookupUsesTheCachedSetAndKeepsDollarPackages() {
    SourceFile file = syntheticSource(
        "package demo;\nimport java.lang.reflect.*;\nimport a$b.*;\nclass Sample {}\n");

    assertTrue(SourceMetadataScannerTextLayer06.hasOnDemandImport(
        file, "java.lang.reflect"), "the cached set must answer ascii packages");
    assertFalse(SourceMetadataScannerTextLayer06.hasOnDemandImport(file, "java.util"));
    assertTrue(SourceMetadataScannerTextLayer06.hasOnDemandImport(file, "a$b"),
        "a '$' package is outside the cached capture pattern and must still match");
  }

  // ------------------------------------------------------------------
  // The FileExtracts import slots are
  // FACTS-FIRST — the index-used Authority's ImportFacts derive them
  // (the textual arms stay the degradation lane, byte-identical).
  // ------------------------------------------------------------------

  /**
   * The folded-name cell (the increment's primary RED): JLS 3.3 folds
   * the escape before lexing, so javac imports {@code p.Holder} while
   * the textual regex sees NO import (backslash is not an identifier
   * part — the regex fails the whole line, observed pre-GREEN).
   */
  @Test
  void importedNamesFoldTheEscapedSpellingWhenIndexUsed() {
    SourceFile file = importLaneSource("import p.Hold\\u0065r;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.typeDeclarationAuthority().indexUsed());
    assertEquals(List.of("p.Holder"), extracts.importedNames());
    assertTrue(extracts.onDemandImportPackages().isEmpty());
  }

  /**
   * The whitespace-spelled on-demand import folds on the FACTS lane
   * (JLS 3.3 tokenization: javac ignores inter-token whitespace, so
   * the parse sees {@code java.util.*}). The textual degradation lane
   * ALSO admits this spelling (TL06's on-demand extractor carries the
   * possessive {@code \s*\.\s*} alternation) — no divergence for this
   * shape; the cell pins the facts arm's fold so it cannot
   * regress to a spaced-dot blindness.
   */
  @Test
  void whitespaceSpelledOnDemandImportFoldsOnTheFactsLane() {
    SourceFile file = importLaneSource("import java . util . *;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.typeDeclarationAuthority().indexUsed());
    assertEquals(Set.of("java.util"), extracts.onDemandImportPackages());
    assertTrue(extracts.importedNames().isEmpty());
  }

  /**
   * The sentinel-kept-separately cell (AMENDED for the union
   * contract, PLAN-439-CR1 §0): a javac-rejected import line yields
   * an {@code errorSentinel} fact visible in
   * {@code Authority.imports()} whose own (empty) name never mints —
   * but on a sentinel unit the slots now carry the TEXTUAL arm's
   * malformed retains (the union's decline-restoring direction: the
   * raw entries shadow wrong admits at the consumers, exactly the
   * receipted pre-S1a baseline). The static-on-demand shape still
   * pins that a well-formed STATIC import never reaches either slot.
   */
  @Test
  void sentinelUnitsCarryTheTextualRetainsNotSentinelNames() {
    SourceFile keywordDot =
        importLaneSource("import static.other.*;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts keywordDotExtracts =
        SourceMetadataScannerFileExtracts.of(keywordDot);
    assertTrue(keywordDotExtracts.typeDeclarationAuthority().indexUsed());
    assertEquals(1,
        keywordDotExtracts.typeDeclarationAuthority().imports().size());
    assertTrue(keywordDotExtracts.typeDeclarationAuthority()
        .imports().get(0).errorSentinel());
    assertTrue(keywordDotExtracts.onDemandImportPackages()
            .contains("static.other"),
        "the textual retain is restored (the false package is"
            + " decline-safe — it never resolves): "
            + keywordDotExtracts.onDemandImportPackages());
    assertTrue(keywordDotExtracts.importedNames().stream()
            .noneMatch(name -> name.isEmpty()),
        "the sentinel's own (empty) name never mints: "
            + keywordDotExtracts.importedNames());

    SourceFile malformedWhitespace =
        importLaneSource("import a b.c;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts malformedExtracts =
        SourceMetadataScannerFileExtracts.of(malformedWhitespace);
    assertTrue(malformedExtracts.typeDeclarationAuthority().indexUsed());
    assertEquals(1,
        malformedExtracts.typeDeclarationAuthority().imports().size());
    assertTrue(malformedExtracts.typeDeclarationAuthority()
        .imports().get(0).errorSentinel());
    assertTrue(malformedExtracts.importedNames().stream()
            .noneMatch(name -> name.isEmpty()),
        "the sentinel's own (empty) name never mints: "
            + malformedExtracts.importedNames());

    SourceFile staticOnDemand =
        importLaneSource("import static p.Util.*;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts staticExtracts =
        SourceMetadataScannerFileExtracts.of(staticOnDemand);
    assertTrue(staticExtracts.typeDeclarationAuthority().indexUsed());
    assertTrue(staticExtracts.importedNames().isEmpty());
    assertTrue(staticExtracts.onDemandImportPackages().isEmpty());
  }

  /**
   * The recovery-drop guard's DIRECT pin: a statement before the
   * imports makes javac's
   * recovery DROP them — the Authority stays index-used but the facts
   * fall short of the token count, so coveredImportFacts returns null
   * and the TEXTUAL arms serve (probed: importFacts=null while
   * indexUsed=true).
   */
  @Test
  void recoveryDroppedImportsRouteToTheTextualArmsByTheCountGuard() {
    SourceFile file = importLaneSource(
        "int x;\nimport java.util.List;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.typeDeclarationAuthority().indexUsed());
    assertNull(SourceMetadataScannerFileExtracts.importFacts(file),
        "the count guard routes the shortfall to the textual arms");
    assertEquals(List.of("java.util.List"), extracts.importedNames(),
        "the textual arm still serves the import");
  }

  /**
   * The balanced shortfall (position coverage): a folded-keyword
   * import contributes a FACT but no counted token, and a
   * post-type-declaration import contributes a counted TOKEN but no
   * fact (javac discards it — probed). The counts balance, so the
   * count guard passes; only the POSITION check sees the uncovered
   * token and routes the unit to the incomplete lane.
   */
  @Test
  void balancedShortfallFailsPositionCoverage() {
    SourceFile file = importLaneSource(
        "\\u0069mport p.A;\nclass Sample {}\nimport q.B;", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.typeDeclarationAuthority().indexUsed());
    assertNull(SourceMetadataScannerFileExtracts.importFacts(file),
        "the uncovered q.B token fails position coverage even though"
            + " the counts balance");
  }

  /**
   * The incomplete lane serves the UNION (the malformed-retain
   * discipline): the textual arm retains the discarded q.B, the
   * incomplete facts keep the folded p.A the regex cannot see —
   * neither lane alone serves both.
   */
  @Test
  void balancedShortfallServesBothLanesAsTheUnion() {
    SourceFile file = importLaneSource(
        "\\u0069mport p.A;\nclass Sample {}\nimport q.B;", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertEquals(
        java.util.Set.of("p.A", "q.B"),
        new java.util.HashSet<>(extracts.importedNames()),
        "the union keeps the folded fact AND the textual retain");
  }

  /**
   * Folded keywords carry no counted token, so a CLEAN folded unit
   * never false-degrades: the coverage requirement is one-directional
   * (counted tokens must be covered; extra facts impose none).
   */
  @Test
  void cleanFoldedUnitStaysOnTheFactsLane() {
    SourceFile file = importLaneSource(
        "\\u0069mport p.A;\nclass Sample { }", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertEquals(List.of("p.A"), extracts.importedNames());
  }

  /**
   * CR#4's premise, PROBED: the textual arm retains the malformed
   * {@code import foreign..Query;} spelling — as the RAW entry
   * {@code foreign..Query} (not normalized), which still satisfies
   * the bare-@Query shadowing gate (the last segment IS Query).
   * Pinned on the degradation lane; the sentinel-unit union cell
   * below restores it on the facts lane.
   */
  @Test
  void textualLaneRetainsMalformedQuerySpelling() {
    SourceFile file = importLaneSource(
        "import foreign..Query;\nclass Sample { }", true);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.importedNames().contains("foreign..Query"),
        "the textual retain: " + extracts.importedNames());
  }

  /**
   * CR#4: on a sentinel unit (the malformed Query import) the union
   * restores the textual retain, so the bare-@Query shadowing gate
   * sees a competing Query import and the package fallback cannot
   * classify the method — the malformed import must decline it.
   */
  @Test
  void sentinelUnitUnionsTheMalformedQueryRetain() {
    SourceFile file = importLaneSource(
        "import foreign..Query;\n"
            + "import org.springframework.data.jpa.repository.*;\n"
            + "class Sample { }", false);
    SourceMetadataScannerFileExtracts extracts =
        SourceMetadataScannerFileExtracts.of(file);
    assertTrue(extracts.importedNames().contains("foreign..Query"),
        "the union restores the retain the facts lane dropped: "
            + extracts.importedNames());
    assertTrue(extracts.onDemandImportPackages()
            .contains("org.springframework.data.jpa.repository"),
        "the clean wildcard survives the union (the folded-admit"
            + " discipline): " + extracts.onDemandImportPackages());
  }

  /**
   * The degradation-lane contract clause 3: through a fallback channel
   * (implicitClass here) the SAME fixtures keep the textual arms
   * byte-identical — the folded spelling stays invisible and the
   * malformed shapes keep their raw entries.
   */
  @Test
  void importSlotsKeepTheTextualArmsOnTheDegradationLane() {
    for (String raw : List.of(
        "import p.Hold\\u0065r;\nclass Sample { }",
        "import static.other.*;\nclass Sample { }",
        "import a b.c;\nclass Sample { }",
        "import java . util . *;\nclass Sample { }",
        "import java.util.List;\nimport a.b.*;\nclass Sample { }")) {
      SourceFile file = importLaneSource(raw, true);
      SourceMetadataScannerFileExtracts extracts =
          SourceMetadataScannerFileExtracts.of(file);
      assertFalse(extracts.typeDeclarationAuthority().indexUsed());
      assertEquals(
          SourceMetadataScannerTextLayer06.extractImportedNames(
              JavaSourceText.maskStringLiterals(file.structuralSource())),
          extracts.importedNames(),
          "byte-identical textual arm: " + raw);
      assertEquals(
          SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
              JavaSourceText.maskStringLiterals(file.structuralSource())),
          extracts.onDemandImportPackages(),
          "byte-identical textual arm: " + raw);
    }
  }

  /** A synthetic file for the import-lane cells (implicitClass varies).
   * The path is an ASCII-identifier base name so unitNameOf derives a
   * REAL per-file unit name (a '-' would route every cell to the
   * fixed fallback and leave the threading unpinned). */
  private static SourceFile importLaneSource(String source, boolean implicitClass) {
    String structural = JavaSourceText.stripComments(source);
    return new SourceFile(
        Path.of("importlane" + Math.abs(source.hashCode())
            + SYNTHETIC.incrementAndGet() + ".java"),
        "synthetic.java",
        source,
        structural,
        "demo",
        "demo.Synthetic",
        "Synthetic",
        0,
        false,
        implicitClass);
  }

  private static List<String> methodNames(SourceFile file) {
    return SourceMetadataScannerFileExtracts.of(file).methods(file).stream()
        .map(MethodInfo::name).toList();
  }

  private static SourceFile syntheticSource(String source) {
    String structural = JavaSourceText.stripComments(source);
    return new SourceFile(
        Path.of("synthetic-" + Math.abs(source.hashCode()) + "-" + SYNTHETIC.incrementAndGet()
            + ".java"),
        "synthetic.java",
        source,
        structural,
        "demo",
        "demo.Synthetic",
        "Synthetic",
        0,
        false,
        false);
  }

  /**
   * Issue #191 (implementation review r1 finding 3b): the
   * anonymous-body guard in the implicit-file local classification —
   * a local class inside an ANONYMOUS body must NOT classify as local
   * (letting it flow into the local candidates would resolve the
   * literal "unknown"); a plain local in an implicit-class method must
   * classify as local. Deleting the guard fails the first assertion;
   * breaking the null-enclosing branch entirely fails the second.
   */
  @Test
  void implicitFileLocalClassificationExcludesAnonymousBodies() {
    SourceFile file = implicitSource("""
        void main() {
          Runnable r = new Runnable() {
            void go() {
              class Hidden { }
            }
          };
          class Plain { }
        }
        """);
    TypeInfo hidden = typeNamed(file, "Hidden");
    TypeInfo plain = typeNamed(file, "Plain");
    assertFalse(SourceMetadataScannerTextLayer13.isLocalType(file, hidden),
        "a local class inside an anonymous body stays non-local"
            + " (unresolvable-abstain, never the literal \"unknown\")");
    assertTrue(SourceMetadataScannerTextLayer13.isLocalType(file, plain),
        "a plain local in an implicit-class method classifies as local");
    // #246 item A (sanctioned edit, pin-inventory erratum): the raw
    // anonymous owner is now the NON-COLLIDABLE marker (U+E000 is not
    // an identifier character); the historical "unknown" spelling
    // survives only as the DISPLAY alias at render mints
    // (MethodSymbol.displayName, memberIdentity). The pin's intent
    // — an anonymous-body offset is classified ANONYMOUS, never a
    // type name that can resolve — asserts the marker.
    assertTrue(SourceMetadataScanner.isAnonymousOwner(
            SourceMetadataScannerTextLayer16.computeTypeContaining(
                file, hidden.start())),
        "an offset inside an anonymous body renders the anonymous "
            + "marker (never a resolvable type name)");
    assertEquals("Synthetic$1Plain",
        SourceMetadataScannerTextLayer16.computeTypeContaining(
            file, typeBodyStart(file, plain)),
        "the plain local renders with the $-ordinal discipline");
  }

  private static SourceFile implicitSource(String source) {
    String structural = JavaSourceText.stripComments(source);
    return new SourceFile(
        Path.of("implicit-" + Math.abs(source.hashCode()) + "-" + SYNTHETIC.incrementAndGet()
            + ".java"),
        "implicit.java",
        source,
        structural,
        "",
        "Synthetic",
        "Synthetic",
        0,
        false,
        true);
  }

  private static TypeInfo typeNamed(SourceFile file, String name) {
    return SourceMetadataScannerTextLayer08.extractTypeDeclarations(
            JavaSourceText.maskStringLiterals(file.structuralSource())).stream()
        .filter(type -> type.name().equals(name))
        .findFirst()
        .orElseThrow(() -> new AssertionError("missing type: " + name));
  }

  private static int typeBodyStart(SourceFile file, TypeInfo type) {
    String source = JavaSourceText.maskStringLiterals(file.structuralSource());
    return source.indexOf('{', type.start()) + 1;
  }

  private static final java.util.concurrent.atomic.AtomicInteger SYNTHETIC =
      new java.util.concurrent.atomic.AtomicInteger();

  private SourceFile sourceFile(String id, String sourceText) throws IOException {
    return scannedSourceFile(id, sourceText, "demo/Sample.java");
  }

  private SourceFile scannedSourceFile(String id, String sourceText, String relative)
      throws IOException {
    Path root = temp.resolve(id).resolve("src/main/java");
    Path source = root.resolve(relative);
    Files.createDirectories(source.getParent());
    Files.writeString(source, sourceText);
    return new SourceMetadataScanner(contextFor(id, root)).files().get(0);
  }

  private AnalysisContext contextFor(String id, Path root) {
    return AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("scanner-extraction-cache")
        .javaRelease(17)
        .repositoryRoot(temp.resolve(id))
        .applicationClasses(temp.resolve(id).resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /** Restatement of the documented depth contract; the index-side test is the real oracle. */
  private static int referenceBraceDepth(String source, int index) {
    int depth = 0;
    for (int position = 0; position < Math.min(index, source.length()); position++) {
      if (source.charAt(position) == '{') {
        depth++;
      } else if (source.charAt(position) == '}') {
        depth = Math.max(0, depth - 1);
      }
    }
    return depth;
  }

  /** Restatement of the documented extent contract; the index-side test is the real oracle. */
  private static int referenceFieldInitializerEnd(String source, int start) {
    int parentheses = 0;
    int brackets = 0;
    int braces = 0;
    for (int index = start; index < source.length(); index++) {
      switch (source.charAt(index)) {
        case '(' -> parentheses++;
        case ')' -> parentheses = Math.max(0, parentheses - 1);
        case '[' -> brackets++;
        case ']' -> brackets = Math.max(0, brackets - 1);
        case '{' -> braces++;
        case '}' -> braces = Math.max(0, braces - 1);
        case ';' -> {
          if (parentheses == 0 && brackets == 0 && braces == 0) {
            return index;
          }
        }
        default -> { }
      }
    }
    return -1;
  }
  /**
   * K132 (#238 seed S0, the class-sweep root fix's probe cell): the
   * three chain steps inside maskAnnotationArguments are each
   * 1:1 LENGTH-PRESERVING and IDEMPOTENT on their own output —
   * the invariants the internal chain relies on to keep the
   * external caller chains redundant-but-harmless and the position
   * consumers aligned (AGENTS: never verify invariants by
   * inspection alone; boundary corpus includes the empty literal,
   * the single quote, the triple-quote run, the escaped backslash,
   * and the two canonical two-literal swallow shapes).
   */
  @Test
  void k132MaskChainIdempotenceAndLengthPreservation() {
    List<String> corpus = List.of(
        "",
        "\"",
        "\"\"\"\"\"\"",
        "\"a@b(\"",
        "\\\\",
        "@A(\"@c(\") public static @B(\")\") class C { void m() {} }",
        String.join(" ", "/*", "@c(\")", "x", "*/", "@Vetoed", "@B(\")\")", "class", "C", "{}"),
        "class Plain { void m() {} }",
        "@Scheduled(every = \"1s\") void tick() { }");
    for (String input : corpus) {
      String stripped = JavaSourceText.stripComments(input);
      String literal = JavaSourceText.maskStringLiterals(input);
      String masked = SourceMetadataScanner.maskAnnotationArguments(input);
        assertEquals(input.length(), stripped.length(), "stripComments length: " + input);
      assertEquals(input.length(), literal.length(), "maskStringLiterals length: " + input);
      assertEquals(input.length(), masked.length(), "maskAnnotationArguments length: " + input);
      assertEquals(stripped, JavaSourceText.stripComments(stripped),
          "stripComments idempotent: " + input);
      assertEquals(literal, JavaSourceText.maskStringLiterals(literal),
          "maskStringLiterals idempotent: " + input);
      assertEquals(masked, SourceMetadataScanner.maskAnnotationArguments(masked),
          "maskAnnotationArguments idempotent: " + input);
    }
    // Byte-identity for literal- and comment-free input: the internal
    // chain must leave plain text processing EXACTLY as the old
    // arg-only mask did (golden).
    String plain = "class Plain { void m() {} }";
    assertEquals(plain, SourceMetadataScanner.maskAnnotationArguments(plain));
  }

}
