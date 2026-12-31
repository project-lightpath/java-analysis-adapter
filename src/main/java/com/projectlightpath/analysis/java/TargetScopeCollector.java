package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code @Target} scope-facts collector: one pass over the parsed
 * compilation unit recording the RAW facts the binding-resolution
 * ladder consumes — no pre-digested booleans. The collection lives
 * HERE, not in {@code PermitsAstIndex} method growth.
 *
 * <p>Degrade the scope facts, never the parse: the collector catches
 * its own walk exceptions and records a DEGRADED scope — the unit's
 * {@code @Target} binding withholds (UNPROVEN) while its parse facts
 * survive, never a unit-wide parse withhold through {@code parse()}'s
 * catch. {@code PermitsAstIndex.parseUnit} records the same DEGRADED
 * scope, without running this walk, when javac reports ANY syntax
 * error on the unit.
 *
 * <p>Facts per unit: the package name; every type's type-parameter
 * names and field names (keyed by binary name); each {@code @interface}
 * declaration's {@code @Target} use — the annotation's OWN spelling as
 * written, the value expression's leading name (the {@code ElementType}
 * qualifier AS WRITTEN: everything before the final dot, so a
 * fully-qualified chain yields the whole package-qualified type name;
 * absent when the value is a bare identifier), and its trailing
 * identifier (the {@code TYPE_USE} member).
 */
final class TargetScopeCollector {

  /** The raw scope facts of one compilation unit. */
  record TargetScopeFacts(
      String packageName,
      List<TypeParamsAndFields> types,
      List<TargetUse> targetUses,
      boolean degraded) {

    /** No scope collected (the test seams) — absent, never a failed walk. */
    static final TargetScopeFacts EMPTY =
        new TargetScopeFacts("", List.of(), List.of(), false);

    /** The walk failed or javac reported a syntax error on the unit — the fact degrades to UNPROVEN, never decided-absent. */
    static final TargetScopeFacts DEGRADED =
        new TargetScopeFacts("", List.of(), List.of(), true);

    /** One type declaration's scope facts, keyed by binary name:
     * every field with its RAW modifiers (enum constants carry
     * implicit {@code public static final} and probe-confirmed they
     * report as such; an interface's or annotation type's fields are
     * implicitly public static — {@code interfaceLike} — which
     * javac's ModifiersTree does not report). The rungs filter by
     * access: {@link #fieldNames} is the own-scope view (private
     * members included), {@link #inheritableFieldNames} the inherited
     * view (JLS 8.2 — private never, package-private only within the
     * package), {@link #staticImportableFieldNames} the static-import
     * supply (JLS 7.5.3/7.5.4 — accessible static members only). */
    record TypeParamsAndFields(
        String binaryName, List<String> typeParameters,
        List<FieldFact> fields, boolean interfaceLike) {

      List<String> fieldNames() {
        return fields.stream().map(FieldFact::name).toList();
      }

      List<String> inheritableFieldNames(boolean samePackage) {
        return fields.stream()
            .filter(field -> interfaceLike
                || field.inheritable(samePackage))
            .map(FieldFact::name).toList();
      }

      List<String> staticImportableFieldNames(boolean samePackage) {
        return fields.stream()
            .filter(field -> interfaceLike
                || field.staticImportable(samePackage))
            .map(FieldFact::name).toList();
      }
    }

    /** One field: its name and the modifiers the source spells. */
    record FieldFact(
        String name, java.util.Set<javax.lang.model.element.Modifier> flags) {

      boolean inheritable(boolean samePackage) {
        return !flags.contains(javax.lang.model.element.Modifier.PRIVATE)
            && (samePackage
                || flags.contains(javax.lang.model.element.Modifier.PUBLIC)
                || flags.contains(
                    javax.lang.model.element.Modifier.PROTECTED));
      }

      boolean staticImportable(boolean samePackage) {
        return flags.contains(javax.lang.model.element.Modifier.STATIC)
            && (flags.contains(javax.lang.model.element.Modifier.PUBLIC)
                || (samePackage && !flags.contains(
                    javax.lang.model.element.Modifier.PRIVATE)));
      }
    }

    /**
     * One {@code @interface}'s {@code @Target} use: the declaring
     * {@code @interface}'s binary name (the enclosing-scope-chain
     * anchor), the annotation's own spelling as written, the value
     * expression's leading (qualifier) name — null when the value is
     * a bare identifier — its trailing (member) identifier, and the
     * ANNOTATION TREE verbatim: the whole-argument-list validator
     * walks this tree — the derived strings are conveniences, never
     * the validator's input.
     */
    record TargetUse(
        String declaringInterface, String targetSpelling,
        String qualifierSpelling, String memberSpelling,
        com.sun.source.tree.AnnotationTree tree) {}
  }

  /** Collects the scope facts; a walk failure degrades the SCOPE facts. */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static TargetScopeFacts collect(CompilationUnitTree cut) {
    try {
      List<TargetScopeFacts.TypeParamsAndFields> types = new ArrayList<>();
      List<TargetScopeFacts.TargetUse> uses = new ArrayList<>();
      String packageName = packageNameOf(cut);
      for (ClassTree top : topLevels(cut)) {
        walk(top, packageName, types, uses);
      }
      return new TargetScopeFacts(packageName, List.copyOf(types),
          List.copyOf(uses), false);
    } catch (RuntimeException | StackOverflowError e) {
      // Degrade the scope facts, never the parse: parse()'s own catch
      // covers the whole unit — the collector's failure must not
      // reach it.
      // SOE is javac's named overflow class for deep nesting.
      return TargetScopeFacts.DEGRADED;
    }
  }

  private static void walk(
      ClassTree type, String binaryPrefix,
      List<TargetScopeFacts.TypeParamsAndFields> types,
      List<TargetScopeFacts.TargetUse> uses) {
    String binaryName = binaryPrefix.isEmpty()
        ? type.getSimpleName().toString()
        : binaryPrefix + "." + type.getSimpleName();
    List<String> typeParams = new ArrayList<>();
    for (var tp : type.getTypeParameters()) {
      typeParams.add(tp.getName().toString());
    }
    // Interface fields are implicitly public static final (JLS
    // 9.3) — javac's ModifiersTree does NOT report the implicit
    // flags (the field records only what the source spells).
    boolean interfaceLike =
        type.getKind() == Tree.Kind.INTERFACE
            || type.getKind() == Tree.Kind.ANNOTATION_TYPE;
    types.add(new TargetScopeFacts.TypeParamsAndFields(
        binaryName, List.copyOf(typeParams), fieldsOf(type),
        interfaceLike));
    if (type.getKind() == Tree.Kind.ANNOTATION_TYPE) {
      for (AnnotationTree annotation
          : type.getModifiers().getAnnotations()) {
        String targetSpelling = annotation.getAnnotationType().toString();
        // The EXACT last-segment filter: only an annotation whose
        // final dot-segment is exactly "Target" mints a use — a
        // suffix namesake (@MyTarget) never does (t31/t32).
        if (!"Target".equals(lastSegment(targetSpelling))) {
          continue;
        }
        String value = firstValueExpression(annotation);
        String qualifier = leadingName(value);
        String member = trailingName(value);
        uses.add(new TargetScopeFacts.TargetUse(
            binaryName, targetSpelling, qualifier, member, annotation));
      }
    }
    for (var member : type.getMembers()) {
      if (member instanceof ClassTree nested) {
        walk(nested, binaryName, types, uses);
      }
    }
  }

  private static List<TargetScopeFacts.FieldFact> fieldsOf(
      ClassTree type) {
    List<TargetScopeFacts.FieldFact> fields = new ArrayList<>();
    for (var member : type.getMembers()) {
      if (member instanceof VariableTree variable) {
        fields.add(new TargetScopeFacts.FieldFact(
            variable.getName().toString(),
            java.util.Set.copyOf(variable.getModifiers().getFlags())));
      }
    }
    return List.copyOf(fields);
  }

  private static List<ClassTree> topLevels(CompilationUnitTree cut) {
    List<ClassTree> tops = new ArrayList<>();
    for (var decl : cut.getTypeDecls()) {
      if (decl instanceof ClassTree classTree) {
        tops.add(classTree);
      }
    }
    return tops;
  }

  private static String packageNameOf(CompilationUnitTree cut) {
    ExpressionTree pkg = cut.getPackageName();
    return pkg == null ? "" : pkg.toString();
  }

  /**
   * The first value expression: an explicit {@code value =} assignment
   * wins, else the first argument; array initializers unwrap to their
   * first element, parentheses are transparent (JLS 15.8.5 — g15).
   */
  private static String firstValueExpression(AnnotationTree annotation) {
    ExpressionTree value = null;
    for (ExpressionTree arg : annotation.getArguments()) {
      if (arg instanceof AssignmentTree assignment
          && assignment.getVariable().toString().equals("value")) {
        value = assignment.getExpression();
        break;
      }
    }
    if (value == null && !annotation.getArguments().isEmpty()) {
      // Only fall back to the first argument if it is NOT an
      // AssignmentTree for a different member name (a user @Target
      // with a different attribute name must not be misread as the
      // value expression).
      ExpressionTree first = annotation.getArguments().get(0);
      if (!(first instanceof AssignmentTree)) {
        value = first;
      }
    }
    while (true) {
      if (value instanceof ParenthesizedTree parenthesized) {
        value = parenthesized.getExpression();
      } else if (value instanceof NewArrayTree array) {
        if (array.getInitializers() == null
            || array.getInitializers().isEmpty()) {
          // An empty array `@Target({})` has no value expression.
          return null;
        }
        value = array.getInitializers().get(0);
      } else {
        break;
      }
    }
    return value == null ? null : value.toString();
  }

  /**
   * The value expression's leading name — the {@code ElementType}
   * qualifier, AS WRITTEN: a member select yields everything before
   * the FINAL dot (bare receiver or fully-qualified chain alike); a
   * bare identifier has no qualifier.
   */
  private static String leadingName(String value) {
    if (value == null) {
      return null;
    }
    int dot = value.lastIndexOf('.');
    return dot < 0 ? null : value.substring(0, dot);
  }

  /** The value expression's trailing identifier — the TYPE_USE member. */
  private static String trailingName(String value) {
    if (value == null) {
      return null;
    }
    int dot = value.lastIndexOf('.');
    return dot < 0 ? value : value.substring(dot + 1);
  }

  /** The spelling's final dot-segment (the whole spelling when bare). */
  private static String lastSegment(String spelling) {
    int dot = spelling.lastIndexOf('.');
    return dot < 0 ? spelling : spelling.substring(dot + 1);
  }

  private TargetScopeCollector() {}
}
