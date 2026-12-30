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
 * The {@code @Target} scope-facts collector (#462, PLAN-428-REBUILD
 * §3.1): one pass over the parsed compilation unit recording the RAW
 * facts the binding-resolution ladder consumes — no pre-digested
 * booleans. The collection lives HERE, not in {@code PermitsAstIndex}
 * method growth (the ruled NEW-class placement; the reference tree's
 * PAI GodClass history is the receipt).
 *
 * <p>Degrade the fact, never the unit (the CR 5090501674 lesson): the
 * collector catches its own walk exceptions and records an EMPTY
 * scope — one missing fact, never a unit-wide withhold through
 * {@code parse()}'s catch.
 *
 * <p>Facts per unit: the package name; every type's type-parameter
 * names and field names (keyed by binary name); each {@code @interface}
 * declaration's {@code @Target} use — the annotation's OWN spelling as
 * written, the value expression's leading name (the {@code ElementType}
 * qualifier — absent when the value is a bare identifier or fully
 * qualified it is the leading qualified segment), and its trailing
 * identifier (the {@code TYPE_USE} member).
 */
final class TargetScopeCollector {

  /** The raw scope facts of one compilation unit (§3.1's slot). */
  record TargetScopeFacts(
      String packageName,
      List<TypeParamsAndFields> types,
      List<TargetUse> targetUses) {

    static final TargetScopeFacts EMPTY =
        new TargetScopeFacts("", List.of(), List.of());

    /** One type declaration's scope facts, keyed by binary name. */
    record TypeParamsAndFields(
        String binaryName, List<String> typeParameters,
        List<String> fieldNames) {}

    /**
     * One {@code @interface}'s {@code @Target} use: the declaring
     * {@code @interface}'s binary name (the enclosing-scope-chain
     * anchor), the annotation's own spelling as written, the value
     * expression's leading (qualifier) name — null when the value is
     * a bare identifier — and its trailing (member) identifier.
     */
    record TargetUse(
        String declaringInterface, String targetSpelling,
        String qualifierSpelling, String memberSpelling) {}
  }

  /** Collects the scope facts; any walk failure degrades to EMPTY. */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static TargetScopeFacts collect(
      CompilationUnitTree cut, String source) {
    try {
      List<TargetScopeFacts.TypeParamsAndFields> types = new ArrayList<>();
      List<TargetScopeFacts.TargetUse> uses = new ArrayList<>();
      String packageName = packageNameOf(cut);
      for (ClassTree top : topLevels(cut)) {
        walk(top, packageName, types, uses);
      }
      return new TargetScopeFacts(packageName, List.copyOf(types),
          List.copyOf(uses));
    } catch (RuntimeException e) {
      return TargetScopeFacts.EMPTY;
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
    List<String> fields = new ArrayList<>();
    for (var member : type.getMembers()) {
      if (member instanceof VariableTree variable) {
        fields.add(variable.getName().toString());
      }
    }
    types.add(new TargetScopeFacts.TypeParamsAndFields(
        binaryName, List.copyOf(typeParams), List.copyOf(fields)));
    if (type.getKind() == Tree.Kind.ANNOTATION_TYPE) {
      for (AnnotationTree annotation
          : type.getModifiers().getAnnotations()) {
        String targetSpelling = annotation.getAnnotationType().toString();
        if (!targetSpelling.endsWith("Target")) {
          continue;
        }
        String value = firstValueExpression(annotation);
        String qualifier = leadingName(value);
        String member = trailingName(value);
        uses.add(new TargetScopeFacts.TargetUse(
            binaryName, targetSpelling, qualifier, member));
      }
    }
    for (var member : type.getMembers()) {
      if (member instanceof ClassTree nested) {
        walk(nested, binaryName, types, uses);
      }
    }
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
      value = annotation.getArguments().get(0);
    }
    while (true) {
      if (value instanceof ParenthesizedTree parenthesized) {
        value = parenthesized.getExpression();
      } else if (value instanceof NewArrayTree array
          && array.getInitializers() != null
          && !array.getInitializers().isEmpty()) {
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

  private TargetScopeCollector() {}
}
