package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * #266: the SPI super-type engine — one generic engine over the
 * registry rows, never a per-family scanner (the charter's
 * rows-never-scanners rule). For each selected declared type it runs
 * the kind gates, resolves the clause through
 * {@link SpiClauseResolution} (HEADER mode), and selects the type's
 * OWN entrypoint members (PLAN-266 §1.2).
 *
 * <p>Shape gates (the Quartz entry-gate precedent): anonymous owners
 * decline (the k155 aliasing guard; the enum-constant-body abstention
 * rides the same ANONYMOUS_OWNER attribution — the K59-K65/K71/P2.2e
 * machinery, round-4 finding 1), local types decline (JLS 6.3 makes
 * the local clause cells vacuous), abstract types decline (the
 * documented false-silence residual for abstract-base chains), and a
 * nested declaration needs static-member evidence — the textual
 * {@code static} modifier, interface enclosure (JLS 9.5), or the
 * implicit staticity of a nested enum/record (JLS 8.9/8.10, round-3
 * finding 3). EXTENDS rows accept class kinds only; IMPLEMENTS rows
 * accept class, enum, and record.
 *
 * <p>The member selector requires the type's OWN method (name +
 * arity + offset-aware canonical parameter resolution), declines
 * {@code private} and {@code static} same-signature members (not
 * overrides — the container never dispatches them, matrix row 18),
 * and family-binds each parameter's canonical set to the matched
 * clause FQN (a legal cross-spelling OVERLOAD is never an override,
 * matrix row 15).
 */
final class SpiSuperTypeScanning {

  /** Extracts the SPI super-type entrypoint roots (the four fact-minting rows). */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> spiSuperTypeEntrypoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        result.addAll(entrypointsFor(scanner, file, type, framework));
      }
    }
    return List.copyOf(result);
  }

  /** The SPI roots of one declared type (empty when the shape gates decline). */
  private static List<SourceMetadataScannerState.FrameworkEntrypointMethod> entrypointsFor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      AnalysisContext.Framework framework) {
    String typeName = scanner.typeContaining(file, type.start());
    if (SourceMetadataScanner.isAnonymousOwner(typeName)
        || scanner.isLocalType(file, type)) {
      return List.of();
    }
    String typeAnnotations =
        SourceMetadataScanner.typeAnnotationBlock(file, type.start());
    if (SourceMetadataScanner.hasModifier(typeAnnotations, "abstract")) {
      return List.of();
    }
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result =
        new ArrayList<>();
    for (SpiSuperTypeRegistry.SpiSuperTypeRow row
        : SpiSuperTypeRegistry.mintingRows()) {
      result.addAll(rowEntrypoints(
          scanner, file, type, typeName, typeAnnotations, row, framework));
    }
    return result;
  }

  /** The SPI roots of one row match (empty when the row declines the type). */
  private static List<SourceMetadataScannerState.FrameworkEntrypointMethod> rowEntrypoints(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName,
      String typeAnnotations,
      SpiSuperTypeRegistry.SpiSuperTypeRow row,
      AnalysisContext.Framework framework) {
    if (!row.frameworks().contains(framework.id())
        || !kindAllowed(row, type)
        || !hasStaticMemberEvidence(file, type, typeAnnotations)) {
      return List.of();
    }
    // CR-3 / matrix row 19: EVERY canonical clause match participates —
    // a both-namespace implementor's overloads are all runtime
    // callbacks, each under its own namespace's family binding.
    return matchClause(scanner, file, typeName, row).stream()
        .flatMap(matchedFqn -> memberRoots(
            scanner, file, typeName, matchedFqn, row).stream())
        .toList();
  }

  /** The SPI roots of one row match under one matched clause FQN. */
  private static List<SourceMetadataScannerState.FrameworkEntrypointMethod> memberRoots(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String matchedFqn,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result =
        new ArrayList<>();
    for (SpiSuperTypeRegistry.EntrypointMember member : row.members()) {
      SourceMetadataScannerState.MethodInfo method = ownMemberMethod(
          scanner, file, typeName, member, matchedFqn, row);
      if (method != null) {
        result.add(new SourceMetadataScannerState.FrameworkEntrypointMethod(
            file, method, typeName, row.family(), member.name(),
            List.of(matchedFqn, typeName + "#" + member.name())));
      }
    }
    return result;
  }

  /** The row's clause matches for one declared type (empty when declined). */
  private static List<String> matchClause(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    return row.clause() == SpiSuperTypeRegistry.ClauseForm.EXTENDS
        ? SpiClauseResolution.extendedSuperclass(scanner, file, typeName, row)
            .map(List::of).orElse(List.of())
        : SpiClauseResolution.implementedInterfaces(scanner, file, typeName, row);
  }

  /** EXTENDS rows accept class kinds only; IMPLEMENTS accept class, enum, record. */
  private static boolean kindAllowed(
      SpiSuperTypeRegistry.SpiSuperTypeRow row,
      SourceMetadataScannerState.TypeInfo type) {
    if (row.clause() == SpiSuperTypeRegistry.ClauseForm.EXTENDS) {
      return "class".equals(type.kind());
    }
    return "class".equals(type.kind())
        || "enum".equals(type.kind())
        || "record".equals(type.kind());
  }

  /**
   * True when a nested declaration is effectively static: the textual
   * modifier, interface enclosure (JLS 9.5), or the implicit
   * staticity of a nested enum/record (JLS 8.9/8.10 — the round-3
   * finding-3 cell: a nested {@code enum implements MessageListener}
   * must not be silently false-declined). The nesting predicates are
   * the shared {@code InheritedSuperclassResolution} helpers (the CPD
   * fold, behavior-identical).
   */
  private static boolean hasStaticMemberEvidence(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeAnnotations) {
    if (!InheritedSuperclassResolution.isNestedDeclaration(file, type)) {
      return true;
    }
    return SourceMetadataScanner.hasModifier(typeAnnotations, "static")
        || "enum".equals(type.kind())
        || "record".equals(type.kind())
        || InheritedSuperclassResolution.isImmediatelyEnclosedByInterface(file, type);
  }

  /**
   * The type's OWN method for one member spec: name, arity, the
   * modifier gate, and the offset-aware canonical parameter resolution
   * family-bound to the matched clause FQN. Inherited or
   * differently-shaped overloads are not followed (the documented
   * false-silence residual).
   */
  private static SourceMetadataScannerState.MethodInfo ownMemberMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.EntrypointMember member,
      String matchedFqn,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!method.name().equals(member.name())
          || !declaringTypeOf(scanner, file, method).equals(typeName)) {
        continue;
      }
      String annotations = method.annotationBlock();
      if (SourceMetadataScanner.hasModifier(annotations, "private")
          || SourceMetadataScanner.hasModifier(annotations, "static")) {
        continue;
      }
      List<SourceMetadataScannerState.Parameter> parameters =
          SourceMetadataScanner.parameters(file, method.parameters());
      if (parameters.size() != member.parameterFqns().size()) {
        continue;
      }
      boolean allMatch = true;
      for (int index = 0; index < parameters.size(); index++) {
        List<String> familyBound = familyBound(
            member.parameterFqns().get(index), matchedFqn, row);
        String resolved = scanner.resolveReferenceType(
                parameters.get(index).type(), file, method.start())
            .orElse("");
        if (!familyBound.contains(resolved)) {
          allMatch = false;
          break;
        }
      }
      if (allMatch) {
        return method;
      }
    }
    return null;
  }

  /**
   * The family binding (matrix row 15): paired spellings = the row's
   * canonical FQNs share a suffix after the first segment (jakarta/
   * javax is the only pairing shape among the landed rows). A
   * parameter whose expected FQNs' first segment matches one of the
   * row's paired first segments is bound to the MATCHED clause FQN's
   * family; every other parameter (the pass-through
   * {@code java.lang.Throwable} case) passes through unchanged. A
   * single-spelling row has no pairing — the filter trivially passes.
   */
  private static List<String> familyBound(
      List<String> parameterFqns,
      String matchedFqn,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    Set<String> pairedFirstSegments = pairedFirstSegments(row);
    if (pairedFirstSegments.isEmpty()) {
      return parameterFqns;
    }
    String matchedFirst = firstSegment(matchedFqn);
    List<String> result = new ArrayList<>();
    for (String fqn : parameterFqns) {
      String first = firstSegment(fqn);
      if (pairedFirstSegments.contains(first)) {
        if (first.equals(matchedFirst)) {
          result.add(fqn);
        }
      } else {
        result.add(fqn);
      }
    }
    return result;
  }

  /** The row's paired first segments, or empty when the row is single-spelling. */
  private static Set<String> pairedFirstSegments(
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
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
        .map(SpiSuperTypeScanning::firstSegment)
        .toList());
  }

  private static String firstSegment(String fqn) {
    return fqn.substring(0, fqn.indexOf('.'));
  }

  /** The method's declaring type, with the declarationStart normalization. */
  private static String declaringTypeOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    return scanner.typeContaining(
        file, SourceMetadataScanner.declarationStart(file, method.start()));
  }

  private SpiSuperTypeScanning() {}
}
