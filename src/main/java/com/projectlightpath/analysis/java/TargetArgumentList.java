package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.ParenthesizedTree;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} argument-list walk (binding-002's step 5): the
 * element names must all be {@code value} (positional elements
 * implicitly name it, JLS 9.7.1) and appear once; the top-level
 * brace array flattens to elements; parentheses are transparent
 * (JLS 15.8.5 — g15); every element must be an enum-constant
 * reference. A well-formed list mixing candidates with defects is a
 * MIXED-TYPE list (g05); an all-defect list names its first
 * defect's class (g06/g10/g11/g12/g13/g14/g17). The walk runs over
 * the VERBATIM tree keyed by position, never the use's derived
 * strings. (The PMD-forced Form A split from
 * {@link TargetUseValidator}: the walk is one concern, the
 * binding/value adjudication the other.)
 */
final class TargetArgumentList {

  /** One enum-constant-reference element: its qualifier (null when bare) and member name. */
  record Element(String qualifier, String member) {}

  /** The walk's result: the REJECTED-SHAPE rejection, or the parsed elements. */
  record Walk(TargetUseValidator.Verdict rejection,
      List<Element> elements) {

    static Walk of(List<Element> elements) {
      return new Walk(null, elements);
    }

    static Walk rejected(TargetUseValidator.Verdict rejection) {
      return new Walk(rejection, List.of());
    }
  }

  private TargetArgumentList() {}

  /** Walks one use's argument list: the shape verdict, or its elements for the binding pass. */
  static Walk walk(TargetUse use) {
    List<ExpressionTree> elementSources = new ArrayList<>();
    Set<String> names = new HashSet<>();
    for (ExpressionTree argument : use.tree().getArguments()) {
      String name = "value";
      ExpressionTree expression = argument;
      if (argument instanceof AssignmentTree assignment) {
        name = assignment.getVariable().toString();
        expression = assignment.getExpression();
      }
      if (!"value".equals(name)) {
        return Walk.rejected(rejection("an unknown element name '" + name
            + "' — the only element is 'value' (g09)"));
      }
      if (!names.add(name)) {
        return Walk.rejected(rejection("a repeated element name '" + name
            + "' (g21)"));
      }
      elementSources.add(expression);
    }
    if (elementSources.size() == 1) {
      ExpressionTree unwrapped = unwrap(elementSources.get(0));
      if (unwrapped instanceof NewArrayTree array
          && array.getType() == null) {
        return classify(flattened(array));
      }
    }
    return classify(elementSources);
  }

  /**
   * The brace-only array's elements: an empty list licenses nothing
   * (g07 — decided at the value-set stage); the initializers run the
   * SAME grammar classification as the un-array form.
   */
  private static List<ExpressionTree> flattened(NewArrayTree array) {
    List<ExpressionTree> initializers = new ArrayList<>();
    if (array.getInitializers() != null) {
      initializers.addAll(array.getInitializers());
    }
    return initializers;
  }

  private static Walk classify(List<ExpressionTree> sources) {
    List<Element> elements = new ArrayList<>();
    String firstDefect = null;
    boolean anyCandidate = false;
    for (ExpressionTree source : sources) {
      ExpressionTree unwrapped = unwrap(source);
      if (unwrapped instanceof NewArrayTree array
          && array.getType() != null) {
        firstDefect = firstOf(firstDefect,
            "'new' not allowed in an annotation value (g13/g14)");
      } else if (unwrapped instanceof NewArrayTree) {
        firstDefect = firstOf(firstDefect,
            "a nested array element (g06)");
      } else if (unwrapped instanceof LiteralTree) {
        firstDefect = firstOf(firstDefect,
            "a literal element (g10/g11)");
      } else if (unwrapped instanceof ConditionalExpressionTree) {
        firstDefect = firstOf(firstDefect,
            "a conditional expression element (g17)");
      } else if (unwrapped instanceof IdentifierTree identifier) {
        anyCandidate = true;
        elements.add(new Element(null,
            identifier.getName().toString()));
      } else if (unwrapped instanceof MemberSelectTree select
          && "class".contentEquals(select.getIdentifier())) {
        firstDefect = firstOf(firstDefect,
            "a class-literal element (g12)");
      } else if (unwrapped instanceof MemberSelectTree select) {
        anyCandidate = true;
        elements.add(new Element(
            select.getExpression().toString(),
            select.getIdentifier().toString()));
      } else {
        firstDefect = firstOf(firstDefect,
            "a non-enum-constant element");
      }
    }
    if (firstDefect == null) {
      return Walk.of(elements);
    }
    String reason = anyCandidate
        ? "a mixed-type argument list — an enum-constant reference"
            + " beside a non-enum-constant element (g05)"
        : firstDefect;
    return Walk.rejected(rejection(reason));
  }

  private static TargetUseValidator.Verdict rejection(String reason) {
    return new TargetUseValidator.Verdict(
        TargetUseValidator.VerdictClass.REJECTED_SHAPE, reason);
  }

  private static ExpressionTree unwrap(ExpressionTree expression) {
    while (expression instanceof ParenthesizedTree parenthesized) {
      expression = parenthesized.getExpression();
    }
    return expression;
  }

  private static String firstOf(String first, String candidate) {
    return first == null ? candidate : first;
  }
}
