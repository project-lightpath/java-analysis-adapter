package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeReference;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

/**
 * Issue #342 — the consumer direction cells (PLAN-342 §5.2). A wrong
 * resolved-type candidate feeds the javac-correlation owner resolution
 * ({@code declaredOwnerCandidates}) and the inheritance surfaces
 * ({@code resolveParentTypes}) — both are false-DEFINITE surfaces, so
 * the literal-`$` conflation must ABSTAIN there (javac rejects the
 * dotted spelling of a literal-`$` name: PLAN-342 probes P4/P5c/P13c)
 * while the verbatim and nesting spellings keep resolving.
 */
final class DeclaredCandidateLiteralDollarTest {

  @TempDir
  Path temp;

  private static void write(Path file, String contents) throws IOException {
    Files.createDirectories(file.getParent());
    Files.writeString(file, contents);
  }


  /**
   * Primitive keywords resolve BEFORE the escape decline on the
   * offset-aware path: primitives are keywords — no declaration,
   * import, or type parameter can bind them — so the CR-R11
   * decline-propagation gate must not reach them. Arrays compose
   * through the recursive component (depth-2 probed), varargs
   * normalize through the wrapper's own normalization, and void is
   * the table's own entry. A REFERENCE type on the same file still
   * declines (the gate's own pin).
   */
  @Test
  void escapeFilePrimitivesResolveBeforeTheDecline() throws IOException {
    SourceMetadataScanner scanner = scanner("r12-escaped-primitives",
        "demo/Usage.java", """
            package demo;
            public class Usage {
              int \\u0061ux = 1;
              public int f(int x, int[] xs, int[][] grid, int... many) { return x; }
              public void g(String s) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int site = usage.source().indexOf("(int x");
    assertEquals(Optional.of("int"),
        scanner.resolveReferenceType("int", usage, site),
        "a primitive keyword resolves through the escape decline");
    assertEquals(Optional.of("int[]"),
        scanner.resolveReferenceType("int[]", usage, site),
        "a primitive array composes through the recursive component");
    assertEquals(Optional.of("int[][]"),
        scanner.resolveReferenceType("int[][]", usage, site),
        "depth-2 arrays compose");
    assertEquals(Optional.of("int[]"),
        scanner.resolveReferenceType("int...", usage, site),
        "varargs normalize then compose");
    assertEquals(Optional.of("void"),
        scanner.resolveReferenceType("void", usage, site),
        "void is the table's own entry");
    assertTrue(scanner.resolveReferenceType("String", usage, site).isEmpty(),
        "a REFERENCE type on the same escape-bearing file still declines "
            + "(the CR-R11 gate's own pin)");
  }

  private SourceMetadataScanner scanner(String id, String... files)
      throws IOException {
    return scanner(id, 17, files);
  }

  private SourceMetadataScanner scanner(String id, int javaRelease, String... files)
      throws IOException {
    Path root = temp.resolve(id + "/src/main/java");
    for (int index = 0; index < files.length; index += 2) {
      write(root.resolve(files[index]), files[index + 1]);
    }
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("issue-342-consumers")
        .javaRelease(javaRelease)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new SourceMetadataScanner(context);
  }

  private static SourceFile fileNamed(
      SourceMetadataScanner scanner, String typeName) {
    return scanner.files().stream()
        .filter(file -> file.typeName().equals(typeName))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
  }

  // ------------------------------------------------------------------
  // C1: the javac-correlation owner resolution surface
  // ------------------------------------------------------------------

  /**
   * C1 (RED): the DOTTED spelling of a literal-`$`-package type must
   * abstain — {@code declaredOwnerCandidates} returns empty and
   * {@code resolveOwnerType} falls through the on-demand/known-owner
   * arms (which know no jakarta shapes) to empty. At HEAD the
   * literal-`$` candidate resolves — the false-DEFINITE direction the
   * issue registers (probe receipt P4).
   */
  @Test
  void dottedSpellingOfLiteralDollarPackageAbstainsAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c1-literal",
        "jakarta$ws/rs/Path.java", """
            package jakarta$ws.rs;
            public @interface Path { String value() default ""; }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage {
              public void h(jakarta.ws.rs.Path annotation) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int siteOffset = usage.source().indexOf("jakarta.ws.rs.Path");
    assertEquals(List.of(),
        scanner.declaredOwnerCandidates("jakarta.ws.rs.Path", usage, siteOffset),
        "C1: the declared owner candidates for the dotted spelling must be"
            + " EMPTY — the literal-$ package never conflates (P4)");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("jakarta.ws.rs.Path", usage, siteOffset),
        "C1: resolveOwnerType abstains — the empty declared list falls"
            + " through onDemandImportedTypes and knownOwnerType"
            + " (TextLayer21:96-99; knownOwnerType knows only"
            + " java.lang.reflect shapes), so the abstention is real");
  }

  /** C1 control: the VERBATIM `$` spelling resolves (probe P3). */
  @Test
  void verbatimLiteralDollarSpellingResolvesAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c1-verbatim",
        "jakarta$ws/rs/Path.java", """
            package jakarta$ws.rs;
            public @interface Path { String value() default ""; }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage {
              public void h(jakarta$ws.rs.Path annotation) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int siteOffset = usage.source().indexOf("jakarta$ws.rs.Path");
    assertEquals(List.of("jakarta$ws.rs.Path"),
        scanner.declaredOwnerCandidates("jakarta$ws.rs.Path", usage, siteOffset),
        "C1-control: the verbatim spelling resolves its declared type");
    assertEquals(Optional.of("jakarta$ws.rs.Path"),
        scanner.resolveOwnerType("jakarta$ws.rs.Path", usage, siteOffset),
        "C1-control: the verbatim spelling resolves the owner");
  }

  /**
   * The DECLINE twin of {@code escapeFreeBareProxyOnDemandOwner
   * ResolutionKeepsTheAdmit}: an escape-bearing file's owner lookup
   * fails closed at the wholesale decline (TL21:148) — the file's
   * import and declaration view is unprovable to the raw arms, so no
   * binding mints, never a lower-precedence fall-through. The
   * reference shape's fabrication premise (the escaped import
   * invisible, the Proxy tail minting java.lang.reflect.Proxy) is
   * superseded on main: the folded import matcher resolves
   * escape-spelled imports (sabotage receipt: the disarmed guard
   * returns com.acme.Proxy, the escaped import's OWN binding), so
   * the decline is the BY-DESIGN blanket over-decline (a missed
   * admit, never a false DEFINITE).
   */
  @Test
  void escapeShadowedBareProxyOnDemandOwnerResolutionDeclines()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r7-escaped-proxy-shadow",
        "com/acme/Proxy.java", """
            package com.acme;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import java.lang.reflect.*;
            import com.acme.\\u0050roxy;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the escaped import DECODES to the legal "
            + "import com.acme.Proxy (JLS 3.3) — the file compiles CLEAN");
    int siteOffset = usage.source().indexOf("Proxy p");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("Proxy", usage, siteOffset),
        "an escape-bearing file's owner lookup fails closed — the "
            + "wholesale decline fires before the import arms (the disarmed "
            + "guard resolves the escaped import's own com.acme.Proxy; the "
            + "over-decline is BY DESIGN, closure #409)");
  }

  /**
   * The escape-free bare Proxy keeps its on-demand owner admit: a
   * bare {@code Proxy} over {@code import lib.*;} resolves
   * {@code lib.Proxy}. Pins that the escape fail-close at the
   * on-demand owner admit never widens into a dead on-demand consult
   * — only escape-bearing files decline (the decline twin above).
   */
  @Test
  void escapeFreeBareProxyOnDemandOwnerResolutionKeepsTheAdmit()
      throws IOException {
    // lib.Proxy, not java.lang.reflect.Proxy: the JDK name would
    // resolve through knownOwnerType's java.lang table even with the
    // on-demand arm dead (a pins-nothing shape); a wildcard-supplied
    // non-JDK type is resolvable ONLY by the on-demand owner admit.
    SourceMetadataScanner controlScanner = scanner("r7-wildcard-proxy",
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "demo.Usage");
    int siteOffset = controlUsage.source().indexOf("Proxy p");
    assertEquals(Optional.of("lib.Proxy"),
        controlScanner.resolveOwnerType("Proxy", controlUsage, siteOffset),
        "the escape-free twin resolves the bare Proxy through the "
            + "wildcard — the on-demand admit is alive; the decline twin "
            + "above pins the other direction");
  }

  /**
   * The RESOLUTION twin of {@code escapeShadowedBareProxyOnDemand
   * OwnerResolutionDeclines} (PLAN-425 §4.1 row 1): the same
   * escape-bearing, mirror-CLEAN file — the escaped import decodes
   * (JLS 3.3) and compiles — RESOLVES through the #409 consult
   * instead of abstaining: the wholesale decline lifts on a file the
   * mirror provably compiled, and the escaped single-type import's
   * OWN binding wins over the wildcard supply (JLS 6.4.1 — the
   * parent cell's own disarmed-guard receipt names this binding).
   */
  @Test
  void escapeShadowedBareProxyOnDemandOwnerResolutionResolves()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r7-escaped-proxy-resolves",
        "com/acme/Proxy.java", """
            package com.acme;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import java.lang.reflect.*;
            import com.acme.\\u0050roxy;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the escaped import DECODES to the legal "
            + "import com.acme.Proxy (JLS 3.3) — the file compiles CLEAN");
    int siteOffset = usage.source().indexOf("Proxy p");
    assertEquals(Optional.of("com.acme.Proxy"),
        scanner.resolveOwnerType("Proxy", usage, siteOffset),
        "post-#409: the consult lifts the wholesale decline on a "
            + "mirror-clean file — the escaped import's own binding "
            + "resolves, never the abstention");
  }

  /**
   * An escape-bearing file declines the on-demand type admit in
   * {@code resolveReferenceType} (the 2-arg lane; the offset-aware
   * TL21 path carries its own decline): the blanket escape guard
   * fires before the on-demand arm, so a benign eligible escape (a
   * local-variable spelling) declines a resolution the wildcard
   * would otherwise supply — the BY-DESIGN over-decline (a missed
   * admit, never a false DEFINITE). The reference
   * shape's escaped-import shadow premise is superseded on main: the
   * folded import matcher resolves escape-spelled single-type
   * imports (probed: the escaped import owns the binding over the
   * wildcard supply), so the import arm wins before the guard —
   * pinned by the second arm below.
   */
  @Test
  void escapeShadowedOnDemandReferenceResolutionDeclines()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r9-escaped-reference-proxy",
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            public class Usage {
              int \\u0061ux = 1;
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the benign escape DECODES (JLS 3.3) — "
            + "the file compiles CLEAN, so the decline is the escape "
            + "guard's, never a compile failure's");
    assertEquals(Optional.empty(),
        scanner.resolveReferenceType("Proxy", usage),
        "an escape-bearing file's on-demand type admit declines — the "
            + "blanket guard fires before the on-demand arm, so lib.Proxy "
            + "is never minted over the escape-bearing file");
    SourceMetadataScanner foldedScanner =
        scanner("r9-folded-import-precedence",
            "com/acme/Proxy.java", """
                package com.acme;
                public class Proxy { }
                """,
            "lib/Proxy.java", """
                package lib;
                public class Proxy { }
                """,
            "demo/Usage.java", """
                package demo;
                import lib.*;
                import com.acme.\\u0050roxy;
                public class Usage {
                  public void h(Proxy p) { }
                }
                """);
    SourceFile foldedUsage = fileNamed(foldedScanner, "demo.Usage");
    assertEquals(Optional.of("com.acme.Proxy"),
        foldedScanner.resolveReferenceType("Proxy", foldedUsage),
        "CURRENT: the escaped single-type import resolves through the "
            + "folded matcher and owns the binding over the wildcard "
            + "supply (JLS 6.4.1) — the reference shape's fabrication is "
            + "closed");
  }

  /**
   * The escape-free on-demand reference admit stays alive for the same
   * reason: a bare name over a wildcard supplier keeps resolving when
   * the requesting file carries no eligible escape (the decline twin
   * above pins the other direction).
   */
  @Test
  void escapeFreeOnDemandReferenceResolutionKeepsTheAdmit()
      throws IOException {
    SourceMetadataScanner controlScanner = scanner("r9-wildcard-proxy",
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "demo.Usage");
    assertEquals(Optional.of("lib.Proxy"),
        controlScanner.resolveReferenceType("Proxy", controlUsage),
        "the escape-free twin resolves through the wildcard — the guard "
            + "declines only escape-bearing files; the decline twin above "
            + "pins the other direction");
  }

  /**
   * The RESOLUTION twin of {@code escapeShadowedOnDemandReference
   * ResolutionDeclines} (PLAN-425 §4.1 row 2): the benign escape
   * (a local-variable spelling, no shadow anywhere) on a
   * mirror-CLEAN file no longer costs the file its on-demand admit —
   * the consult lifts the blanket decline and the wildcard supply
   * resumes. The escaped-import SHADOW shapes keep the folded-matcher
   * precedence (the parent cell's second arm pins that direction).
   */
  @Test
  void escapeShadowedOnDemandReferenceResolutionResolves()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r9-escaped-reference-resolves",
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            public class Usage {
              int \\u0061ux = 1;
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the benign escape DECODES (JLS 3.3) — "
            + "the file compiles CLEAN, so the decline at HEAD is the "
            + "escape guard's, never a compile failure's");
    assertEquals(Optional.of("lib.Proxy"),
        scanner.resolveReferenceType("Proxy", usage),
        "post-#409: the consult lifts the blanket decline on a "
            + "mirror-clean file — the wildcard supply resumes; the "
            + "abstention survives only the degradation lanes");
  }

  /**
   * The family-5 arming cell (PLAN-425 §4.2): a benign escape on a
   * mirror-CLEAN file must not cost the java.lang on-demand owner
   * admit — the known-shape arms (TL09's {@code Class}/{@code Proxy}
   * admits) lift with the consult and resolve the implicit
   * java.lang.reflect binding. The escape-free control direction is
   * the parent family's own {@code escapeFree*} twins; this cell
   * pins the RESUMED admit on the escape-bearing clean file.
   */
  @Test
  void benignEscapeOnDemandOwnerAdmitsUnderTheMirror()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r11-escaped-jdk-owner",
        "demo/Usage.java", """
            package demo;
            import java.lang.reflect.*;
            public class Usage {
              int \\u0061ux = 1;
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the wildcard import resolves against the "
            + "JDK, the escape DECODES — the file compiles CLEAN");
    int siteOffset = usage.source().indexOf("Proxy p");
    assertEquals(Optional.of("java.lang.reflect.Proxy"),
        scanner.resolveOwnerType("Proxy", usage, siteOffset),
        "post-#409: the benign escape no longer declines the implicit "
            + "java.lang.reflect on-demand admit on a mirror-clean file");
  }

  /**
   * PINS CURRENT BEHAVIOR (re-derived at the merge): the same-package
   * arm resolves the escaped single-type import on a facts-bearing
   * requesting file — the ImportTree facts carry the folded spelling
   * javac itself parses, so the single-type import owns the binding
   * over the same-package namesake (JLS 6.4.1) exactly like the
   * compiling world. The escape-visibility residual this cell once
   * pinned (the fabricated same-package admit as the live
   * counterfactual) is closed by the facts arm; the pin now guards
   * the closure against silent regression. The escape-free control
   * twin (no import present) still admits the same-package type.
   */
  @Test
  void escapeShadowedSamePackageReferenceResolutionAdmitsCurrentBehavior()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r10-escaped-same-package",
        "com/other/Foo.java", """
            package com.other;
            public class Foo { }
            """,
        "p/Foo.java", """
            package p;
            public class Foo { }
            """,
        "p/Usage.java", """
            package p;
            import com.other.\\u0046oo;
            public class Usage {
              public void h(Foo f) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "p.Usage");
    assertEquals(Optional.of("com.other.Foo"),
        scanner.resolveReferenceType("Foo", usage),
        "CURRENT: the facts arm resolves the escaped single-type import "
            + "javac-grounded — the import owns the binding over the "
            + "same-package namesake (JLS 6.4.1); the escape-visibility "
            + "residual this pin once carried is closed");
    SourceMetadataScanner controlScanner = scanner("r10-same-package",
        "p/Foo.java", """
            package p;
            public class Foo { }
            """,
        "p/Usage.java", """
            package p;
            public class Usage {
              public void h(Foo f) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "p.Usage");
    assertEquals(Optional.of("p.Foo"),
        controlScanner.resolveReferenceType("Foo", controlUsage),
        "the escape-free twin admits the same-package type identically");
  }

  /**
   * An escape-declined PARENT must fail the owner lookup closed: the
   * on-demand parent could not be resolved (the file is
   * escape-bearing), so the inherited member type's shadowing
   * precedence is undecidable — falling through to the explicit
   * single-type import would fabricate a binding the inherited member
   * may own. Never other.Token; empty or the inherited member.
   */
  @Test
  void escapeDeclinedParentFailsOwnerLookupClosed() throws IOException {
    SourceMetadataScanner scanner = scanner("r11-escaped-parent",
        "lib/Base.java", """
            package lib;
            public class Base {
              public static class Token { }
            }
            """,
        "other/Token.java", """
            package other;
            public class Token { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            import other.Token;
            public class Usage extends Base {
              int \\u0061ux = 1;
              public void h(Token t) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int siteOffset = usage.source().indexOf("Token t");
    Optional<String> got = scanner.resolveOwnerType("Token", usage, siteOffset);
    assertTrue(got.isEmpty(),
        "the escape-declined parent makes the owner binding undecidable "
            + "— the explicit import never binds: " + got);
    // CR-R11 (5064147779): the offset-AWARE reference resolution
    // inherits the owner decline — the offset-blind fallback's
    // explicit-import admit (the TL14 ungated residual) must not mint
    // other.Token behind the fail-close's back.
    Optional<String> reference = scanner.resolveReferenceType(
        "Token", usage, siteOffset);
    assertTrue(reference.isEmpty(),
        "the decline propagates through the offset-aware caller — "
            + "never the fallback's explicit-import admit: " + reference);
    // The escape-free control twin: the inherited member type wins as
    // javac binds it, proving the decline above is the escape guard's.
    SourceMetadataScanner controlScanner = scanner("r11-escaped-parent-control",
        "lib/Base.java", """
            package lib;
            public class Base {
              public static class Token { }
            }
            """,
        "other/Token.java", """
            package other;
            public class Token { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            import other.Token;
            public class Usage extends Base {
              public void h(Token t) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "demo.Usage");
    int controlOffset = controlUsage.source().indexOf("Token t");
    assertEquals(Optional.of("lib.Base$Token"),
        controlScanner.resolveOwnerType("Token", controlUsage, controlOffset),
        "the escape-free twin binds the inherited member over the "
            + "explicit import (JLS 6.4.1) — the fail-close direction "
            + "is attributable to the escape");
  }

  // ------------------------------------------------------------------
  // C2: the inheritance-resolution surface
  // ------------------------------------------------------------------

  /**
   * C2 (RED): the dotted parent spelling {@code a.b.Base} must NOT
   * resolve to the declared literal-`$` type {@code a$b.Base} — at
   * HEAD the conflation feeds the inheritance surface (probe P5c:
   * javac rejects the dotted spelling).
   */
  @Test
  void dottedParentSpellingNeverResolvesLiteralDollarParent()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c2-literal",
        "a$b/Base.java", """
            package a$b;
            public class Base { }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage extends a.b.Base { }
            """);
    TypeReference usage = scanner.findTypeReference("demo.Usage");
    assertFalse(scanner.resolveParentTypes(usage).contains("a$b.Base"),
        "C2: the parent list must not contain a$b.Base — the dotted"
            + " spelling a.b.Base abstains (P5c: demo.a.b does not resolve)");
  }

  /** C2 control: the verbatim parent spelling resolves. */
  @Test
  void verbatimParentSpellingResolves() throws IOException {
    SourceMetadataScanner scanner = scanner("c2-verbatim",
        "a$b/Base.java", """
            package a$b;
            public class Base { }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage extends a$b.Base { }
            """);
    TypeReference usage = scanner.findTypeReference("demo.Usage");
    assertTrue(scanner.resolveParentTypes(usage).contains("a$b.Base"),
        "C2-control: the verbatim extends clause resolves the parent");
  }

  /** C2 nesting parity: the dotted parent spelling of a NESTED type resolves. */
  @Test
  void dottedParentSpellingOfNestedTypeResolves() throws IOException {
    SourceMetadataScanner scanner = scanner("c2-nesting",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "demo/Child.java", """
            package demo;
            public class Child extends demo.Outer.Inner { }
            """);
    TypeReference child = scanner.findTypeReference("demo.Child");
    assertTrue(scanner.resolveParentTypes(child).contains("demo.Outer$Inner"),
        "C2-nesting: the dotted spelling of the nested parent still"
            + " resolves (the nesting $-join tolerance is javac-correct, P1)");
  }

  // ------------------------------------------------------------------
  // CR-2 (CodeRabbit round 2; PLAN-342 §9)
  // ------------------------------------------------------------------

  /**
   * CR2-P10 — the test-fixture drift guard: for the representative
   * source shapes, the unit tests' structural Rendering builder must
   * produce EXACTLY what production's rendering construction produces
   * (name and true join indexes), so fixture drift fails a cell
   * rather than surviving by inspection. The compact-file shape runs
   * at javaRelease(25) — the loader gate is a builder parameter
   * (TextLayer07: the implicit-class route requires release >= 25).
   */
  @Test
  void fixtureBuilderJoinsMatchProductionConstruction() throws IOException {
    SourceMetadataScanner scanner = scanner("cr2-p10", 25,
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "demo/a$b.java", """
            package demo;
            public class a$b { public static class c$d { } }
            """,
        "x/M.java", """
            package x;
            public class M { }
            """,
        "x/M$N.java", """
            package x;
            public class M$N { public static class Hi$lo { } }
            """,
        "Implicit.java", """
            class Helper { }
            void main() { }
            """);
    assertRenderingAndJoins(scanner, "demo.Outer", "demo/Outer.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("demo", "Outer"), "Outer");
    assertRenderingAndJoins(scanner, "demo.Outer", "demo/Outer.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("demo", "Outer", "Inner"),
        "Inner");
    assertRenderingAndJoins(scanner, "demo.a$b", "demo/a$b.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("demo", "a$b"), "a$b");
    assertRenderingAndJoins(scanner, "demo.a$b", "demo/a$b.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("demo", "a$b", "c$d"),
        "c$d");
    assertRenderingAndJoins(scanner, "x.M", "x/M.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("x", "M"), "M");
    assertRenderingAndJoins(scanner, "x.M$N", "x/M$N.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("x", "M$N"), "M$N");
    assertRenderingAndJoins(scanner, "x.M$N", "x/M$N.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("x", "M$N", "Hi$lo"),
        "Hi$lo");
    // The implicit-class shape (P16): the rendering is built with the
    // root $, but the joins are EMPTY — the builder's one exception.
    assertRenderingAndJoins(scanner, "Implicit", "Implicit.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.implicitRoot("Implicit", "Helper"),
        "Helper");
  }

  private static void assertRenderingAndJoins(
      SourceMetadataScanner scanner,
      String fileTypeName,
      String displayPath,
      QualifiedDeclaredTypeCandidatesTest.Rendering expected,
      String declarationName) {
    SourceFile file = scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals(fileTypeName))
        .filter(candidate -> candidate.displayPath().endsWith(displayPath))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    SourceMetadataScannerState.TypeInfo declaration =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> type.name().equals(declarationName))
            .findFirst()
            .orElseThrow(() -> new AssertionError(
                SourceMetadataScanner.typeDeclarations(file).toString()));
    assertEquals(expected.name(),
        SourceMetadataScanner.typeContaining(file, declaration.start()),
        "CR2-P10: production renders " + expected.name());
    assertEquals(expected.joins(),
        SourceMetadataScanner.typeContainingJoins(file, declaration.start()),
        "CR2-P10: production's true join indexes for " + expected.name()
            + " equal the fixture builder's");
  }

  /**
   * CR2-P11 — the 4994033401 consequence chain, asserting the REFUTED
   * direction's behavior is deliberate (P16) and not a consumer-path
   * regression: a compact source file's implicit class name is not
   * source-referenceable, so the dotted spelling `Implicit.Helper`
   * abstains at the owner-resolution surface (empty candidates; the
   * resolveOwnerType fallthrough through on-demand imports and
   * knownOwnerType stays empty).
   */
  @Test
  void compactFileDottedMemberSpellingAbstainsAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("cr2-p11", 25,
        "Implicit.java", """
            class Helper { }
            void main() { Implicit.Helper helper = null; }
            """);
    SourceFile implicit = fileNamed(scanner, "Implicit");
    int siteOffset = implicit.source().indexOf("Implicit.Helper");
    assertEquals(List.of(),
        scanner.declaredOwnerCandidates("Implicit.Helper", implicit, siteOffset),
        "CR2-P11: the declared owner candidates for Implicit.Helper are"
            + " EMPTY — the implicit class's name is not source-referenceable"
            + " (P16), so the abstention is javac-correct, not a regression");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("Implicit.Helper", implicit, siteOffset),
        "CR2-P11: resolveOwnerType abstains through the on-demand/knownOwner"
            + " fallthrough — the pre-fix match was the conflation (P16)");
  }
}
