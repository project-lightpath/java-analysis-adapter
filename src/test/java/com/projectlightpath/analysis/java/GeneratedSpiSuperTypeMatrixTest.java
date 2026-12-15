package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.ClauseForm;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.MemberSpec;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.SpiRowSpec;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.analyze;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.assertSpiCount;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.assertSpiPossibility;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.jakartaFqn;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.mintingRows;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.simpleNameOf;
import static com.projectlightpath.analysis.java.SpiSuperTypeMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #266 generated matrix — the four fact-minting SPI super-type rows
 * (servlet, websocket-endpoint, websocket-handler, jms-listener) × the
 * superclass-reference JLS matrix of PLAN-266 §2. The quartz rows are
 * EXCLUDED (LEGACY-consult registry data; their pins live in
 * {@code QuartzSpiMigrationPinTest}, landed with the REFACTOR).
 *
 * <p>RED receipt (the #262 pilot's discipline): at the RED commit every
 * ADMIT-shaped cell FAILED on the then-unchanged tree (nothing minted
 * for these surfaces yet; the pre-flip ledger entry 1 pinned the
 * FALSE_SILENCE claim) — 40 failures, index-exact against the
 * prediction; every DECLINE-shaped cell passed. The receipt lives in
 * the RED commit message; since GREEN_266_01 the minting surfaces mint
 * and all 94 cells pass.
 *
 * <p>Default (non-sootup) surefire lane: no cell builds a SootUp scene;
 * fixtures are in-JVM javac compilations, the five #262 Generated*
 * classes' shape.
 */
final class GeneratedSpiSuperTypeMatrixTest {

  @TempDir
  Path temp;

  private static final String CALLEE_TYPE = "demo.Usage";
  private static final String NESTED_CALLEE_TYPE = "demo.Outer$Usage";

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (SpiRowSpec row : mintingRows()) {
      axis1LookalikeDecline(tests, row);
      axis2CanonicalAdmit(tests, row);
      axis3JavaxAdmit(tests, row);
      axis4QualifiedAdmit(tests, row);
      axis5NamesakeShadowAndHeaderScopePin(tests, row);
      bothNamespacesAdmits(tests, row);
      axis6SamePackageNamesakeDecline(tests, row);
      axis7InheritedNamesakeDecline(tests, row);
      axis8WildcardClauseDecline(tests, row);
      axis9MemberShapeCells(tests, row);
      axis10MetadataLadder(tests, row);
    }
    return tests;
  }

  // ------------------------------------------------------------------
  // Axis 1 — same-package lookalike, no base import (decline; trivially
  // green at RED, load-bearing at GREEN).
  // ------------------------------------------------------------------

  private void axis1LookalikeDecline(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "lookalike-decline", () -> {
      Path root = root(row, "lookalike");
      writeStubs(root, "jakarta", row);
      writeLookalike(root, row);
      writeUsage(root, usage(row, paramImports(row, "jakarta"),
          clause(row, simpleNameOf(jakartaFqn(row))),
          allMembers(row, "public")));
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
  }

  // ------------------------------------------------------------------
  // Axis 2 — canonical admit (RED-shaped: nothing minted pre-GREEN; runs
  // under EVERY
  // framework the row lists — the frameworks-field pin).
  // ------------------------------------------------------------------

  private void axis2CanonicalAdmit(List<DynamicTest> tests, SpiRowSpec row) {
    for (String frameworkId : row.frameworks()) {
      tests.add(cell(row, "canonical-admit/" + frameworkId, () -> {
        Path root = root(row, "canonical-" + frameworkId);
        writeStubs(root, "jakarta", row);
        writeUsage(root, usage(row, canonicalImports(row),
            clause(row, simpleNameOf(jakartaFqn(row))),
            allMembers(row, "public")));
        SemanticCallFacts facts = analyze(temp, framework(frameworkId), root,
            row.metadataId(), true);
        for (MemberSpec member : row.members()) {
          assertSpiPossibility(facts, CALLEE_TYPE + "#" + member.name(),
              SemanticCallFacts.Certainty.POSSIBLE);
        }
      }));
    }
  }

  // ------------------------------------------------------------------
  // Axis 3 — javax admit (rows with a javax spelling; RED-shaped).
  // ------------------------------------------------------------------

  private void axis3JavaxAdmit(List<DynamicTest> tests, SpiRowSpec row) {
    String javax = javaxFqn(row);
    if (javax == null) {
      return;
    }
    tests.add(cell(row, "javax-admit", () -> {
      Path root = root(row, "javax");
      writeStubs(root, "javax", row);
      writeUsage(root, usage(row, "import " + javax + ";\n"
          + paramImports(row, "javax"),
          clause(row, simpleNameOf(javax)),
          allMembers(row, "public")));
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), true);
      for (MemberSpec member : row.members()) {
        assertSpiPossibility(facts, CALLEE_TYPE + "#" + member.name(),
            SemanticCallFacts.Certainty.POSSIBLE);
      }
    }));
  }

  // ------------------------------------------------------------------
  // Axis 4 — qualified clause spelling (RED-shaped).
  // ------------------------------------------------------------------

  private void axis4QualifiedAdmit(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "qualified-admit", () -> {
      Path root = root(row, "qualified");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, paramImports(row, "jakarta"),
          clause(row, jakartaFqn(row)),
          allMembers(row, "public")));
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), true);
      for (MemberSpec member : row.members()) {
        assertSpiPossibility(facts, CALLEE_TYPE + "#" + member.name(),
            SemanticCallFacts.Certainty.POSSIBLE);
      }
    }));
  }

  // ------------------------------------------------------------------
  // Axis 5 — namesake-shadow decline (enclosing member + import →
  // decline; matrix row 4b) with the nested-canonical POSITIVE control
  // (so the static-nested shape itself mints — the pins-nothing rule),
  // and the self-member header-scope PIN (JDK-4901280 → ADMIT; a
  // documented-behavior cell, RED-shaped pre-GREEN).
  // ------------------------------------------------------------------

  private void axis5NamesakeShadowAndHeaderScopePin(
      List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "nested-canonical-control", () -> {
      Path root = root(row, "nested-control");
      writeStubs(root, "jakarta", row);
      writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
          + "public class Outer {\n"
          + "  public static class Usage "
          + clause(row, simpleNameOf(jakartaFqn(row))) + " {\n"
          + allMembers(row, "public") + "  }\n}\n", "Outer.java");
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), true);
      for (MemberSpec member : row.members()) {
        assertSpiPossibility(facts, NESTED_CALLEE_TYPE + "#" + member.name(),
            SemanticCallFacts.Certainty.POSSIBLE);
      }
    }));
    tests.add(cell(row, "enclosing-namesake-decline", () -> {
      Path root = root(row, "enclosing-namesake");
      writeStubs(root, "jakarta", row);
      writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
          + "public class Outer {\n"
          + namesakeMemberDecl(row)
          + "  public static class Usage "
          + clause(row, simpleNameOf(jakartaFqn(row))) + " {\n"
          + allMembers(row, "public") + "  }\n}\n", "Outer.java");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), NESTED_CALLEE_TYPE, 0);
    }));
    tests.add(cell(row, "self-member-header-scope-pin", () -> {
      Path root = root(row, "self-member");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          namesakeMemberDecl(row) + allMembers(row, "public")));
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), true);
      for (MemberSpec member : row.members()) {
        assertSpiPossibility(facts, CALLEE_TYPE + "#" + member.name(),
            SemanticCallFacts.Certainty.POSSIBLE);
      }
    }));
    tests.add(cell(row, "qualified-first-segment-top-level-namesake-decline", () -> {
      Path root = root(row, "qualified-first-segment-top-level");
      writeStubs(root, "jakarta", row);
      // Matrix row 20: a same-CU TOP-LEVEL type named like the first
      // segment rebinds the qualified spelling (JLS 6.5.2) — the clause
      // binds the member chain, never the canonical interface. The
      // namesake chain is balanced by construction; the package-private
      // top-level keeps the CU legal (JLS 7.6).
      writeUsage(root, "package demo;\n"
          + paramImports(row, "jakarta")
          + "\n" + firstSegmentNamesakeChain(row)
          + "\npublic class Usage " + clause(row, jakartaFqn(row)) + " {\n"
          + allMembers(row, "public") + "}\n");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
    tests.add(cell(row, "qualified-first-segment-import-bound-decline", () -> {
      Path root = root(row, "qualified-first-segment-import");
      writeStubs(root, "jakarta", row);
      // Matrix row 20: a single-type import binds the first segment to
      // a TYPE (JLS 6.5.2) — the qualified spelling is member-qualified.
      write(root, "demo/" + firstSegment(row) + ".java", "package demo;\n"
          + "public class " + firstSegment(row) + " {\n"
          + "  " + namesakeChainBody(row).replace("\n", "\n  ").stripTrailing() + "\n"
          + "}\n");
      writeUsage(root, "package demo;\n"
          + "import demo." + firstSegment(row) + ";\n"
          + paramImports(row, "jakarta")
          + "\npublic class Usage " + clause(row, jakartaFqn(row)) + " {\n"
          + allMembers(row, "public") + "}\n");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
    if (row.family().equals("jms-listener")) {
      tests.add(cell(row, "qualified-first-segment-enclosing-namesake-decline", () -> {
        Path root = root(row, "qualified-first-segment-enclosing");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n"
            + paramImports(row, "jakarta")
            + "\npublic class Outer {\n"
            + "  public static class jakarta {\n"
            + "    public static class jms {\n"
            + "      public interface MessageListener { }\n"
            + "    }\n"
            + "  }\n"
            + "  public static class Usage implements jakarta.jms.MessageListener {\n"
            + allMembers(row, "public") + "  }\n"
            + "}\n", "Outer.java");
        assertAllMembers(row, analyze(temp, framework(row), root,
            row.metadataId(), true), NESTED_CALLEE_TYPE, 0);
      }));
      tests.add(cell(row, "qualified-first-segment-same-package-decline", () -> {
        Path root = root(row, "qualified-first-segment-same-package");
        writeStubs(root, "jakarta", row);
        write(root, "demo/jakarta.java", "package demo;\n"
            + "public class jakarta {\n"
            + "  public static class jms {\n"
            + "    public interface MessageListener { }\n"
            + "  }\n"
            + "}\n");
        writeUsage(root, "package demo;\n"
            + paramImports(row, "jakarta")
            + "\npublic class Usage implements jakarta.jms.MessageListener {\n"
            + allMembers(row, "public") + "}\n");
        assertAllMembers(row, analyze(temp, framework(row), root,
            row.metadataId(), true), CALLEE_TYPE, 0);
      }));
    }
  }

  // ------------------------------------------------------------------
  // Row 19 — BOTH-namespace implementors (CR-3): every canonical match
  // returns; each namespace's callback family evaluated separately.
  // ------------------------------------------------------------------

  private void bothNamespacesAdmits(List<DynamicTest> tests, SpiRowSpec row) {
    if (javaxFqn(row) == null
        || row.clause() != ClauseForm.IMPLEMENTS) {
      return;
    }
    tests.add(cell(row, "both-namespaces-both-overloads", () -> {
      Path root = root(row, "both-namespaces");
      writeStubs(root, "jakarta", row);
      writeStubs(root, "javax", row);
      // Fully-qualified clause and parameters — a single CU cannot
      // single-type-import both namespaces' same-simple-named types
      // (impl-review finding 2), and the qualified arms need no import.
      writeUsage(root, "package demo;\n"
          + "public class Usage implements jakarta.jms.MessageListener,"
          + " javax.jms.MessageListener {\n"
          + "  public void onMessage(jakarta.jms.Message message) { }\n"
          + "  public void onMessage(javax.jms.Message message) { }\n"
          + "}\n");
      // Matrix row 19: BOTH overloads are runtime callbacks — 2 facts
      // on the same callee (distinct ids via method.start()).
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          "demo.Usage#onMessage", 2);
    }));
    tests.add(cell(row, "both-namespaces-single-overload-order-independent", () -> {
      // Matrix row 19's order-independence pin: with only the jakarta
      // overload declared, BOTH clause orders mint exactly 1 fact —
      // the first-match engine minted order-dependently before CR-3.
      Path jakartaFirstRoot = root(row, "both-namespaces-single-jakarta-first");
      writeStubs(jakartaFirstRoot, "jakarta", row);
      writeStubs(jakartaFirstRoot, "javax", row);
      writeUsage(jakartaFirstRoot, "package demo;\n"
          + "public class Usage implements jakarta.jms.MessageListener,"
          + " javax.jms.MessageListener {\n"
          + "  public void onMessage(jakarta.jms.Message message) { }\n"
          + "}\n");
      assertSpiCount(
          analyze(temp, framework(row), jakartaFirstRoot, row.metadataId(), true),
          "demo.Usage#onMessage", 1);
      Path javaxFirstRoot = root(row, "both-namespaces-single-javax-first");
      writeStubs(javaxFirstRoot, "jakarta", row);
      writeStubs(javaxFirstRoot, "javax", row);
      writeUsage(javaxFirstRoot, "package demo;\n"
          + "public class Usage implements javax.jms.MessageListener,"
          + " jakarta.jms.MessageListener {\n"
          + "  public void onMessage(jakarta.jms.Message message) { }\n"
          + "}\n");
      assertSpiCount(
          analyze(temp, framework(row), javaxFirstRoot, row.metadataId(), true),
          "demo.Usage#onMessage", 1);
    }));
  }

  // ------------------------------------------------------------------
  // Axis 6 — same-package namesake file, no import (decline; rows 5/12).
  // ------------------------------------------------------------------

  private void axis6SamePackageNamesakeDecline(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "same-package-namesake-decline", () -> {
      Path root = root(row, "same-package");
      writeStubs(root, "jakarta", row);
      writeLookalike(root, row);
      writeUsage(root, usage(row, paramImports(row, "jakarta"),
          clause(row, simpleNameOf(jakartaFqn(row))),
          allMembers(row, "public")));
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
  }

  // ------------------------------------------------------------------
  // Axes 6-7 — same-package / same-CU-top-level namesake files and the
  // inherited member namesake (declines; rows 4b/5/6/12).
  // ------------------------------------------------------------------

  private void axis7InheritedNamesakeDecline(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "same-cu-top-level-namesake-decline", () -> {
      Path root = root(row, "same-cu-top-level");
      writeStubs(root, "jakarta", row);
      // Same-CU top-level namesake, NO import (the legal shape — with a
      // canonical single-type import javac rejects the CU; the namesake
      // itself is package-private so the two-top-level-types CU is legal,
      // JLS 7.6 — impl-review round 2, finding 1): the clause binds the
      // namesake, and the importedTypes-only arm declines the simple
      // spelling mechanically. Guards the wildcard-exclusion discipline
      // against a future on-demand-fallback regression (impl-review
      // round 1, finding 1 — the axis-8 cell covers the wildcard
      // channel only).
      String simple = simpleNameOf(jakartaFqn(row));
      String decl = row.clause() == ClauseForm.EXTENDS ? "class" : "interface";
      writeUsage(root, "package demo;\n"
          + paramImports(row, "jakarta")
          + "\n" + decl + " " + simple + " { }\n"
          + "public class Usage " + clause(row, simple) + " {\n"
          + allMembers(row, "public") + "}\n");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
    tests.add(cell(row, "inherited-namesake-decline", () -> {
      Path root = root(row, "inherited-namesake");
      writeStubs(root, "jakarta", row);
      write(root, "demo/Base.java", "package demo;\npublic class Base {\n"
          + namesakeMemberDecl(row) + "}\n");
      writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
          + "public class Outer extends Base {\n"
          + "  public static class Usage "
          + clause(row, simpleNameOf(jakartaFqn(row))) + " {\n"
          + allMembers(row, "public") + "  }\n}\n", "Outer.java");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), NESTED_CALLEE_TYPE, 0);
    }));
  }

  // ------------------------------------------------------------------
  // Axis 8 — wildcard clause import with the canonical stub tree among
  // the selected files (the compiling condition; without it the cell
  // pins nothing) — the #264 strict-gate pin, SPI edition (decline).
  // ------------------------------------------------------------------

  private void axis8WildcardClauseDecline(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "wildcard-clause-decline", () -> {
      Path root = root(row, "wildcard-clause");
      writeStubs(root, "jakarta", row);
      String wildcardPkg = jakartaFqn(row).substring(
          0, jakartaFqn(row).lastIndexOf('.'));
      writeUsage(root, usage(row,
          "import " + wildcardPkg + ".*;\n" + paramImports(row, "jakarta"),
          clause(row, simpleNameOf(jakartaFqn(row))),
          allMembers(row, "public")));
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
  }

  // ------------------------------------------------------------------
  // Axis 9 — member-shape cells (a)-(n) of PLAN-266 §2.1.
  // ------------------------------------------------------------------

  private void axis9MemberShapeCells(List<DynamicTest> tests, SpiRowSpec row) {
    MemberSpec first = row.members().get(0);
    String firstCallee = CALLEE_TYPE + "#" + first.name();
    tests.add(cell(row, "member-shape/no-own-member", () -> {
      Path root = root(row, "no-member");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))), ""));
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
    tests.add(cell(row, "member-shape/wrong-parameter-type", () -> {
      Path root = root(row, "wrong-param-type");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public void " + first.name() + "(String a, String b) { }\n"));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/wrong-arity", () -> {
      Path root = root(row, "wrong-arity");
      writeStubs(root, "jakarta", row);
      String params = canonicalParams(row, first.name());
      String wrongArity = params.contains(",")
          ? params.substring(0, params.indexOf(',')) : "";
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public void " + first.name() + "(" + wrongArity + ") { }\n"));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/inherited-member-only", () -> {
      Path root = root(row, "inherited-member");
      writeStubs(root, "jakarta", row);
      // Middle names the base in its own clause and declares the
      // member → mints (the pin's positive half); Sub extends Middle
      // and inherits both but its clause names Middle → declines (the
      // own-methods + one-level clause reading, the FLPATH-5124-family
      // residual pin).
      write(root, "demo/Middle.java", "package demo;\n"
          + canonicalImports(row) + "\npublic class Middle "
          + clause(row, simpleNameOf(jakartaFqn(row))) + " {\n"
          + allMembers(row, "public") + "}\n");
      write(root, "demo/Sub.java", "package demo;\npublic class Sub extends Middle { }\n");
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), true);
      assertSpiCount(facts, "demo.Middle#" + first.name(), 1);
      assertSpiCount(facts, "demo.Sub#" + first.name(), 0);
    }));
    tests.add(cell(row, "member-shape/abstract-type", () -> {
      Path root = root(row, "abstract-type");
      writeStubs(root, "jakarta", row);
      writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
          + "public abstract class Usage "
          + clause(row, simpleNameOf(jakartaFqn(row))) + " {\n"
          + allMembers(row, "public") + "}\n");
      assertAllMembers(row, analyze(temp, framework(row), root,
          row.metadataId(), true), CALLEE_TYPE, 0);
    }));
    tests.add(cell(row, "member-shape/parameter-position-namesake", () -> {
      Path root = root(row, "param-namesake");
      writeStubs(root, "jakarta", row);
      // Row 14: a nested class named like the FIRST parameter type
      // shadows the imported parameter type at the method position —
      // the offset-aware resolver must decline the member match.
      String firstType = firstParamType(row, first.name());
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public class " + firstType + " { }\n"
              + memberLine(row, first, "public")));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    if (row.family().equals("jms-listener")) {
      tests.add(cell(row, "member-shape/enum-constant-body", () -> {
        Path root = root(row, "enum-constant");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
            + "public enum Usage implements MessageListener {\n"
            + "  A {\n"
            + "    public void onMessage(Message message) { }\n"
            + "  };\n"
            + "  public void onMessage(Message message) { }\n"
            + "}\n");
        // Row 13a: the constant-body member is declined by the existing
        // anonymous-range abstention; the enum-level member mints
        // exactly ONCE (the double-mint subcell pin).
        assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", 1);
      }));
      tests.add(cell(row, "member-shape/enum-constant-body-only", () -> {
        Path root = root(row, "enum-constant-only");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
            + "public enum Usage implements MessageListener {\n"
            + "  A {\n"
            + "    public void onMessage(Message message) { }\n"
            + "  }\n"
            + "}\n");
        // No enum-level member: every candidate is a constant-body
        // member → 0 facts (the abstention pin).
        assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", 0);
      }));
      tests.add(cell(row, "member-shape/nested-enum-implementor", () -> {
        Path root = root(row, "nested-enum");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
            + "public class Outer {\n"
            + "  public enum E implements MessageListener {\n"
            + "    A;\n"
            + "    public void onMessage(Message message) { }\n"
            + "  }\n"
            + "}\n", "Outer.java");
        // Row 13b: implicit staticity accepted (no textual `static`).
        assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Outer$E#onMessage", SemanticCallFacts.Certainty.POSSIBLE);
      }));
      tests.add(cell(row, "member-shape/record-implementor", () -> {
        Path root = root(row, "record-implementor");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
            + "public record Usage(Message seed) implements MessageListener {\n"
            + "  public void onMessage(Message message) { }\n"
            + "}\n");
        assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", SemanticCallFacts.Certainty.POSSIBLE);
      }));
      tests.add(cell(row, "member-shape/qualified-parameter-admit", () -> {
        Path root = root(row, "qualified-param");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n"
            + "import jakarta.jms.MessageListener;\n"
            + "public class Usage implements MessageListener {\n"
            + "  public void onMessage(jakarta.jms.Message message) { }\n"
            + "}\n");
        // Row 16: the composite resolver's offset-blind fallback ADMITS
        // lowercase-initial qualified spellings — a POSITIVE pin.
        assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", SemanticCallFacts.Certainty.POSSIBLE);
      }));
      tests.add(cell(row, "member-shape/multi-interface-clause", () -> {
        Path root = root(row, "multi-interface");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n" + canonicalImports(row) + "\n"
            + "public class Usage implements MessageListener, java.io.Serializable {\n"
            + "  public void onMessage(Message message) { }\n"
            + "}\n");
        // Row 17: the reader enumerates ALL clause elements.
        assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", SemanticCallFacts.Certainty.POSSIBLE);
      }));
      tests.add(cell(row, "member-shape/wildcard-parameter-admit", () -> {
        Path root = root(row, "wildcard-param");
        writeStubs(root, "jakarta", row);
        writeUsage(root, "package demo;\n"
            + "import jakarta.jms.MessageListener;\n"
            + "import jakarta.jms.*;\n"
            + "public class Usage implements MessageListener {\n"
            + "  public void onMessage(Message message) { }\n"
            + "}\n");
        // Row 9(n): the wildcard exclusion is CLAUSE-scoped; the
        // parameter position KEEPS the composite on-demand arm.
        assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#onMessage", SemanticCallFacts.Certainty.POSSIBLE);
      }));
    }
    if (row.family().equals("servlet")) {
      tests.add(cell(row, "member-shape/cross-spelling-overload-decline", () -> {
        Path root = root(row, "cross-spelling");
        writeStubs(root, "jakarta", row);
        writeStubs(root, "javax", row);
        writeUsage(root, "package demo;\n"
            + "import jakarta.servlet.http.HttpServlet;\n"
            + "import javax.servlet.http.HttpServletRequest;\n"
            + "import javax.servlet.http.HttpServletResponse;\n"
            + "public class Usage extends HttpServlet {\n"
            + "  public void doGet(HttpServletRequest req, HttpServletResponse resp) { }\n"
            + "}\n");
        // Row 15: a jakarta clause with javax parameters is an OVERLOAD,
        // never an override — the family binding declines it.
        assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
            "demo.Usage#doGet", 0);
      }));
    }
    tests.add(cell(row, "member-shape/private-member-decline", () -> {
      Path root = root(row, "private-member");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          memberLine(row, first, "private")));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/static-member-decline", () -> {
      Path root = root(row, "static-member");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          memberLine(row, first, "static")));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/final-member-admit", () -> {
      Path root = root(row, "final-member");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          memberLine(row, first, "public final")));
      assertSpiPossibility(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, SemanticCallFacts.Certainty.POSSIBLE);
    }));
    tests.add(cell(row, "member-shape/name-side-array-dims-decline", () -> {
      Path root = root(row, "name-side-dims");
      writeStubs(root, "jakarta", row);
      // Matrix row 21 (CR-5): `HttpServletRequest request[]` is a legal
      // ARRAY OVERLOAD — never the scalar callback. The parser must
      // fold the name-side dims into the type so the selector declines;
      // the WHITESPACE variant `request []` rides the same cell (the
      // boundary shape the retired C-style arm once admitted —
      // impl-review finding 4).
      String[] paramNames = canonicalParams(row, first.name()).split(", ");
      StringBuilder dims = new StringBuilder();
      for (int index = 0; index < paramNames.length; index++) {
        String paramName = paramNames[index].substring(paramNames[index].indexOf(' ') + 1);
        if (index > 0) {
          dims.append(", ");
        }
        dims.append(paramNames[index], 0, paramNames[index].indexOf(' '))
            .append(' ').append(paramName).append(index == 0 ? "[]" : "");
      }
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public void " + first.name() + "(" + dims + ") { }\n"));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
      // CR2-1/CR2-2 probe shapes (PLAN-266 §6): whitespace-separated,
      // tab-separated, leading-bracket, no-space, and varargs variants
      // of the array/type boundary — all legal Java, all overloads,
      // all must decline (the classic-main tab shape keeps its
      // entrypoint — that pin lives in SpiSuperTypeConsistencyTest).
      String canonical = canonicalParams(row, first.name());
      String firstType = canonical.substring(0, canonical.indexOf(' '));
      String firstName = canonical.substring(firstType.length() + 1,
          canonical.contains(",") ? canonical.indexOf(",") : canonical.length());
      // Varargs must sit on the LAST parameter (javac: a varargs
      // parameter is last); single-param rows collapse to the only
      // parameter.
      String varargsLast;
      int lastComma = canonical.lastIndexOf(", ");
      if (lastComma >= 0) {
        String lastParam = canonical.substring(lastComma + 2);
        String lastTypeToken = lastParam.substring(0, lastParam.indexOf(' '));
        varargsLast = canonical.substring(0, lastComma + 2) + lastTypeToken + "... "
            + lastParam.substring(lastParam.indexOf(' ') + 1);
      } else {
        varargsLast = firstType + "... " + firstName;
      }
      String[] variants = {
          // Tab-separated NAME-SIDE dims (the scalar tab shape is the
          // RETAINED-callback direction — pinned by the classic-main
          // tab cell in SpiSuperTypeConsistencyTest).
          dims.toString().replaceFirst(" ", "\t"),
          firstType + " []" + canonical.substring(firstType.length() + 1),
          firstType + "[]" + canonical.substring(firstType.length() + 1),
          varargsLast,
          dims.toString().replaceFirst(" ", "\n"),
          varargsLast.replace("... ", "[]... "),
          "final " + firstType + "[]" + canonical.substring(firstType.length() + 1),
          varargsLast.replace("... ", "..."),
          dims.toString().replace("[]", "[ ] []"),
      };
      for (int variant = 0; variant < variants.length; variant++) {
        Path variantRoot = root(row, "dims-boundary-" + variant);
        writeStubs(variantRoot, "jakarta", row);
        writeUsage(variantRoot, usage(row, canonicalImports(row),
            clause(row, simpleNameOf(jakartaFqn(row))),
            "  public void " + first.name() + "(" + variants[variant] + ") { }\n"));
        assertSpiCount(
            analyze(temp, framework(row), variantRoot, row.metadataId(), true),
            firstCallee, 0);
      }
      Path whitespaceRoot = root(row, "name-side-dims-whitespace");
      writeStubs(whitespaceRoot, "jakarta", row);
      String whitespaceDims = dims.toString().replaceFirst("\\[\\]", " []");
      writeUsage(whitespaceRoot, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public void " + first.name() + "(" + whitespaceDims + ") { }\n"));
      assertSpiCount(
          analyze(temp, framework(row), whitespaceRoot, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/type-side-array-dims-decline", () -> {
      Path root = root(row, "type-side-dims");
      writeStubs(root, "jakarta", row);
      // The type-side control: `HttpServletRequest[] request` already
      // declines through the resolver's array arm.
      String[] paramNames = canonicalParams(row, first.name()).split(", ");
      StringBuilder dims = new StringBuilder();
      for (int index = 0; index < paramNames.length; index++) {
        if (index > 0) {
          dims.append(", ");
        }
        dims.append(paramNames[index], 0, paramNames[index].indexOf(' '))
            .append("[] ")
            .append(paramNames[index].substring(paramNames[index].indexOf(' ') + 1));
      }
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public void " + first.name() + "(" + dims + ") { }\n"));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    tests.add(cell(row, "member-shape/method-type-parameter-binder-decline", () -> {
      Path root = root(row, "type-param-binder");
      writeStubs(root, "jakarta", row);
      // Matrix row 22 (CR-6): the method's type parameter shadows the
      // import — the parameter denotes the type VARIABLE, never the
      // canonical interface. The resolution short-circuits at the
      // offset-aware seam, defeating both arms.
      String[] paramNames = canonicalParams(row, first.name()).split(", ");
      StringBuilder params = new StringBuilder();
      for (int index = 0; index < paramNames.length; index++) {
        String paramName = paramNames[index].substring(paramNames[index].indexOf(' ') + 1);
        if (index > 0) {
          params.append(", ");
        }
        params.append(paramNames[index], 0, paramNames[index].indexOf(' '))
            .append(' ').append(paramName);
      }
      String firstType = paramNames[0].substring(0, paramNames[0].indexOf(' '));
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          "  public <" + firstType + "> void " + first.name()
              + "(" + params + ") { }\n"));
      assertSpiCount(analyze(temp, framework(row), root, row.metadataId(), true),
          firstCallee, 0);
    }));
    if (row.family().equals("servlet")) {
      tests.add(cell(row, "member-shape/nested-type-parameter-binder-decline", () -> {
        Path root = root(row, "nested-type-param-binder");
        writeStubs(root, "jakarta", row);
        // CR2-3 (PLAN-266 §6, CodeRabbit's exact fixture): the
        // type-parameterized member sits on a static member class of a
        // LOCAL class inside an outer method — the innermost-method
        // comparator must select IT (greatest declarationStart), not
        // the short-header outer method (the pre-fix shortest-SPAN
        // heuristic picked the outer method and fabricated the root).
        writeUsage(root, "package demo;\n"
            + canonicalImports(row)
            + "\npublic class Outer {\n"
            + "  void f() {\n"
            + "    class Local {\n"
            + "      static class Usage extends "
            + simpleNameOf(jakartaFqn(row)) + " {\n"
            + "        public <HttpServletRequest> void doGet(HttpServletRequest request,"
            + " HttpServletResponse response) { }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n", "Outer.java");
        SemanticCallFacts facts =
            analyze(temp, framework(row), root, row.metadataId(), true);
        long fabricated = facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().contains("Usage#doGet"))
            .count();
        org.junit.jupiter.api.Assertions.assertEquals(
            0L, fabricated,
            "the nested type-parameter binder must decline (CR2-3): facts="
                + facts.frameworkFacts());
      }));
    }
  }

  // ------------------------------------------------------------------
  // Axis 10 — the #160 metadata ladder: no observed metadata →
  // UNRESOLVED with the incomplete-metadata limitation (RED-shaped).
  // ------------------------------------------------------------------

  private void axis10MetadataLadder(List<DynamicTest> tests, SpiRowSpec row) {
    tests.add(cell(row, "metadata-ladder-unresolved", () -> {
      Path root = root(row, "ladder");
      writeStubs(root, "jakarta", row);
      writeUsage(root, usage(row, canonicalImports(row),
          clause(row, simpleNameOf(jakartaFqn(row))),
          allMembers(row, "public")));
      SemanticCallFacts facts = analyze(temp, framework(row), root,
          row.metadataId(), false);
      for (MemberSpec member : row.members()) {
        assertSpiPossibility(facts, CALLEE_TYPE + "#" + member.name(),
            SemanticCallFacts.Certainty.UNRESOLVED);
      }
    }));
  }

  // ------------------------------------------------------------------
  // Fixture builders (per family; the zero-edit ruling's own builders).
  // ------------------------------------------------------------------

  /** The canonical stub tree for one package flavor ("jakarta" or "javax"). */
  private static void writeStubs(Path root, String flavor, SpiRowSpec row)
      throws IOException {
    switch (row.family()) {
      case "servlet" -> {
        write(root, flavor + "/servlet/http/HttpServletRequest.java",
            "package " + flavor + ".servlet.http;\npublic interface HttpServletRequest { }\n");
        write(root, flavor + "/servlet/http/HttpServletResponse.java",
            "package " + flavor + ".servlet.http;\npublic interface HttpServletResponse { }\n");
        write(root, flavor + "/servlet/http/HttpServlet.java",
            "package " + flavor + ".servlet.http;\npublic class HttpServlet { }\n");
      }
      case "websocket-endpoint" -> {
        write(root, flavor + "/websocket/Session.java",
            "package " + flavor + ".websocket;\npublic interface Session { }\n");
        write(root, flavor + "/websocket/EndpointConfig.java",
            "package " + flavor + ".websocket;\npublic interface EndpointConfig { }\n");
        write(root, flavor + "/websocket/CloseReason.java",
            "package " + flavor + ".websocket;\npublic class CloseReason { }\n");
        write(root, flavor + "/websocket/Endpoint.java",
            "package " + flavor + ".websocket;\npublic class Endpoint { }\n");
      }
      case "websocket-handler" -> {
        write(root, "org/springframework/web/socket/WebSocketSession.java",
            "package org.springframework.web.socket;\npublic interface WebSocketSession { }\n");
        write(root, "org/springframework/web/socket/WebSocketMessage.java",
            "package org.springframework.web.socket;\npublic class WebSocketMessage<T> { }\n");
        write(root, "org/springframework/web/socket/CloseStatus.java",
            "package org.springframework.web.socket;\npublic class CloseStatus { }\n");
        write(root, "org/springframework/web/socket/WebSocketHandler.java",
            "package org.springframework.web.socket;\npublic interface WebSocketHandler { }\n");
      }
      case "jms-listener" -> {
        write(root, flavor + "/jms/Message.java",
            "package " + flavor + ".jms;\npublic interface Message { }\n");
        write(root, flavor + "/jms/MessageListener.java",
            "package " + flavor + ".jms;\npublic interface MessageListener { }\n");
      }
      default -> throw new IllegalArgumentException("no stubs for " + row.family());
    }
  }

  /** The same-package lookalike declaration file (demo/{Name}.java). */
  private static void writeLookalike(Path root, SpiRowSpec row) throws IOException {
    String simple = simpleNameOf(jakartaFqn(row));
    String decl = row.clause() == ClauseForm.EXTENDS ? "class" : "interface";
    write(root, "demo/" + simple + ".java",
        "package demo;\npublic " + decl + " " + simple + " { }\n");
  }

  /** The member type named like the base, declared in an enclosing scope. */
  private static String namesakeMemberDecl(SpiRowSpec row) {
    String simple = simpleNameOf(jakartaFqn(row));
    return row.clause() == ClauseForm.EXTENDS
        ? "  public static class " + simple + " { }\n"
        : "  public interface " + simple + " { }\n";
  }

  /** The first segment of the row's canonical FQN ("jakarta"). */
  private static String firstSegment(SpiRowSpec row) {
    return jakartaFqn(row).substring(0, jakartaFqn(row).indexOf('.'));
  }

  /** The innermost-plus-member-chain body for a first-segment namesake (balanced by construction). */
  private static String namesakeChainBody(SpiRowSpec row) {
    String[] chain = jakartaFqn(row).split("\\.");
    // The innermost must be STATIC for EXTENDS rows (the usage extends
    // it through the static wrappers; a non-static inner class needs an
    // enclosing instance and fails javac — impl-review finding 1).
    String innermostKind = row.clause() == ClauseForm.EXTENDS
        ? "static class" : "interface";
    String source = innermostKind + " " + chain[chain.length - 1] + " { }\n";
    for (int index = chain.length - 2; index >= 1; index--) {
      source = "static class " + chain[index] + " {\n  " + source + "}\n";
    }
    return source;
  }

  /** The full first-segment namesake source block: the top-level wrapper around the chain. */
  private static String firstSegmentNamesakeChain(SpiRowSpec row) {
    return "class " + firstSegment(row) + " {\n  "
        + namesakeChainBody(row).replace("\n", "\n  ").stripTrailing() + "\n}\n";
  }

  /** The clause line: "extends X" / "implements X". */
  private static String clause(SpiRowSpec row, String spelling) {
    return (row.clause() == ClauseForm.EXTENDS ? "extends " : "implements ") + spelling;
  }

  /** The canonical import block (base + parameter types, jakarta flavor). */
  private static String canonicalImports(SpiRowSpec row) {
    return "import " + jakartaFqn(row) + ";\n" + paramImports(row, "jakarta");
  }

  /** The parameter-type import lines for one flavor ("" when the row has none there). */
  private static String paramImports(SpiRowSpec row, String flavor) {
    // Paired first segments (jakarta/javax): pick by flavor. Unpaired
    // parameters (org.springframework.*, ...) import in every flavor;
    // java.lang is implicit and never imported.
    Set<String> paired = pairedFirstSegments(row);
    Set<String> fqns = new LinkedHashSet<>();
    for (MemberSpec member : row.members()) {
      for (List<String> parameter : member.parameterFqns()) {
        for (String fqn : parameter) {
          String first = fqn.substring(0, fqn.indexOf('.'));
          if (first.equals("java")) {
            continue;
          }
          boolean keep = paired.isEmpty()
              || !paired.contains(first) || first.equals(flavor);
          if (keep) {
            fqns.add(fqn);
          }
        }
      }
    }
    StringBuilder result = new StringBuilder();
    for (String fqn : fqns) {
      result.append("import ").append(fqn).append(";\n");
    }
    return result.toString();
  }

  /** The row's paired first segments (jakarta/javax), or empty when single-spelling. */
  private static Set<String> pairedFirstSegments(SpiRowSpec row) {
    if (row.canonicalFqns().size() < 2) {
      return Set.of();
    }
    String first = row.canonicalFqns().get(0);
    String suffix = first.substring(first.indexOf('.') + 1);
    boolean paired = row.canonicalFqns().stream()
        .allMatch(fqn -> fqn.substring(fqn.indexOf('.') + 1).equals(suffix));
    if (!paired) {
      return Set.of();
    }
    return Set.copyOf(row.canonicalFqns().stream()
        .map(fqn -> fqn.substring(0, fqn.indexOf('.')))
        .toList());
  }

  /** All member declarations with one modifier, the full body. */
  private static String allMembers(SpiRowSpec row, String modifier) {
    StringBuilder result = new StringBuilder();
    for (MemberSpec member : row.members()) {
      result.append(memberLine(row, member, modifier));
    }
    return result.toString();
  }

  /** One member declaration line with the canonical parameter shape. */
  private static String memberLine(SpiRowSpec row, MemberSpec member, String modifier) {
    return "  " + modifier + " void " + member.name() + "("
        + canonicalParams(row, member.name()) + ") { }\n";
  }

  /** The canonical parameter list for one member (jakarta-flavored simple names). */
  private static String canonicalParams(SpiRowSpec row, String memberName) {
    return switch (row.family()) {
      case "servlet" -> "HttpServletRequest req, HttpServletResponse resp";
      case "websocket-endpoint" -> switch (memberName) {
        case "onOpen" -> "Session session, EndpointConfig config";
        case "onClose" -> "Session session, CloseReason reason";
        case "onError" -> "Session session, Throwable error";
        default -> throw new IllegalArgumentException(memberName);
      };
      case "websocket-handler" -> switch (memberName) {
        case "afterConnectionEstablished" -> "WebSocketSession session";
        case "handleMessage" -> "WebSocketSession session, WebSocketMessage<?> message";
        case "afterConnectionClosed" -> "WebSocketSession session, CloseStatus status";
        case "handleTransportError" -> "WebSocketSession session, Throwable error";
        default -> throw new IllegalArgumentException(memberName);
      };
      case "jms-listener" -> "Message message";
      default -> throw new IllegalArgumentException(row.family());
    };
  }

  /** The FIRST parameter's simple type name (the row-14 namesake target). */
  private static String firstParamType(SpiRowSpec row, String memberName) {
    String params = canonicalParams(row, memberName);
    return params.substring(0, params.indexOf(' '));
  }

  /** One top-level usage class source. */
  private static String usage(SpiRowSpec row, String imports, String clauseText,
      String members) {
    return "package demo;\n" + imports + "\npublic class Usage "
        + clauseText + " {\n" + members + "}\n";
  }

  private static void writeUsage(Path root, String source) throws IOException {
    write(root, "demo/Usage.java", source);
  }

  /** Writes a usage-shaped fixture under an explicit file name (CR-7: the Outer fixtures). */
  private static void writeUsage(Path root, String source, String fileName)
      throws IOException {
    write(root, "demo/" + fileName, source);
  }

  /** The analysis framework for one framework id. */
  private static AnalysisContext.Framework framework(String frameworkId) {
    return AnalysisContext.Framework.valueOf(frameworkId.toUpperCase().replace('-', '_'));
  }

  /** The analysis framework for the row's first-listed lane. */
  private static AnalysisContext.Framework framework(SpiRowSpec row) {
    return framework(row.frameworks().get(0));
  }

  /** The row's javax FQN, or null. */
  private static String javaxFqn(SpiRowSpec row) {
    return row.canonicalFqns().stream()
        .filter(name -> name.startsWith("javax."))
        .findFirst()
        .orElse(null);
  }

  /** Asserts the expected fact count for EVERY member of the row. */
  private static void assertAllMembers(SpiRowSpec row, SemanticCallFacts facts,
      String declaringType, int expected) {
    for (MemberSpec member : row.members()) {
      assertSpiCount(facts, declaringType + "#" + member.name(), expected);
    }
  }

  private Path root(SpiRowSpec row, String label) {
    return temp.resolve(row.family() + "/" + label + "/src/main/java");
  }

  private DynamicTest cell(SpiRowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(row.family() + "/" + axis, body::run);
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws Exception;
  }
}
