package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetBindingResolver.Binding;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The {@code @Target} whole-argument-list validator (binding-002):
 * adjudicates one {@code @interface}'s {@code @Target} fact into the
 * five-class verdict vocabulary — PROVEN, REJECTED-BINDING (the
 * ladder DECIDED the binding and it is not the real one, including
 * decided-absent and scan-decidable ambiguity), UNPROVEN-BINDING
 * (the scan cannot establish the supply), REJECTED-SHAPE (bindings
 * real, argument list ill-formed), REJECTED-VALUE-SET (a
 * well-formed list licensing no type context). All non-PROVEN
 * verdicts RETAIN at the entry sites (fail-closed). The walk runs
 * over the VERBATIM annotation tree keyed by position, and consults
 * {@link TargetBindingResolver#resolveElement} per element with
 * roles re-derived from each element's OWN tree — never the use's
 * first-element derived strings.
 */
final class TargetUseValidator {

  /** The five verdict classes (binding-002's decision table). */
  enum VerdictClass {
    PROVEN, REJECTED_BINDING, UNPROVEN_BINDING, REJECTED_SHAPE,
    REJECTED_VALUE_SET
  }

  /** One verdict: the class, and the reason riding the evidence chain. */
  record Verdict(VerdictClass clazz, String reason) {}

  /**
   * The per-scanner memoized verdicts, weak-keyed so a discarded
   * scanner releases them (the TargetBindingScanIndex pattern).
   * THREAD-CONFINED per scanner, like the resolver.
   */
  private static final
      WeakHashMap<SourceMetadataScanner,
          Map<PermitsAstIndex.UnitFacts, Map<String, Verdict>>>
          VERDICTS = new WeakHashMap<>();

  /**
   * Adjudicates the {@code @Target} fact of {@code declaringInterface}
   * in the unit's context — the entry-facing seam the #464/#465
   * consumer sites delegate to (consumer-less until they land).
   */
  static Verdict verdict(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String declaringInterface) {
    if (scanner == null) {
      return adjudicate(scanner, unit, declaringInterface);
    }
    Map<PermitsAstIndex.UnitFacts, Map<String, Verdict>> perUnit =
        VERDICTS.computeIfAbsent(scanner,
            key -> new IdentityHashMap<>());
    Map<String, Verdict> perDeclaring =
        perUnit.computeIfAbsent(unit, key -> new HashMap<>());
    return perDeclaring.computeIfAbsent(declaringInterface,
        key -> adjudicate(scanner, unit, key));
  }

  private static Verdict adjudicate(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String declaringInterface) {
    Binding withheld = TargetBindingResolver.unitWithhold(unit);
    if (withheld != null) {
      return new Verdict(VerdictClass.UNPROVEN_BINDING,
          withheld.evidence());
    }
    List<TargetUse> uses = usesOf(unit, declaringInterface);
    if (uses.isEmpty()) {
      return new Verdict(VerdictClass.REJECTED_BINDING,
          "no @Target fact on the @interface — absent @Target"
              + " licenses declaration contexts and no type contexts"
              + " (a07/a08)");
    }
    if (uses.size() > 1) {
      return new Verdict(VerdictClass.REJECTED_SHAPE,
          "duplicate @Target — not a repeatable annotation type"
              + " (g18)");
    }
    TargetUse use = uses.get(0);
    Binding target = TargetBindingResolver.resolve(scanner, unit, use,
        use.targetSpelling());
    switch (target.outcome()) {
      case UNPROVEN:
        return new Verdict(VerdictClass.UNPROVEN_BINDING,
            "the Target supply is unestablishable: "
                + target.evidence());
      case AMBIGUOUS:
        return new Verdict(VerdictClass.REJECTED_BINDING,
            "the Target binding is scan-decidably ambiguous: "
                + target.evidence());
      case UNRESOLVED:
        return new Verdict(VerdictClass.REJECTED_BINDING,
            "the Target binding is decided-absent: "
                + target.evidence());
      case RESOLVED:
      default:
        if (!target.real()) {
          return new Verdict(VerdictClass.REJECTED_BINDING,
              "the Target binding is decided not-real: "
                  + target.evidence());
        }
    }
    Shape shape = shapeOf(use);
    if (shape.rejection != null) {
      return shape.rejection;
    }
    return elementVerdict(scanner, unit, use, shape.elements);
  }

  private static List<TargetUse> usesOf(PermitsAstIndex.UnitFacts unit,
      String declaringInterface) {
    List<TargetUse> uses = new ArrayList<>();
    for (TargetUse use : unit.scope().targetUses()) {
      if (declaringInterface.equals(use.declaringInterface())) {
        uses.add(use);
      }
    }
    return uses;
  }

  /**
   * The argument-list well-formedness pass (decided BEFORE the value
   * set — the DD's g08 boundary rule): the element names must all be
   * {@code value} (positional elements implicitly name it) and
   * appear once; the top-level brace array flattens to elements;
   * every element must be an enum-constant reference — a
   * well-formed list mixing candidates with defects is a MIXED-TYPE
   * list (g05), an all-defect list names its first defect's class
   * (g06/g10/g11/g12/g13/g14/g17).
   */
  private static Shape shapeOf(TargetUse use) {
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
        return Shape.reject(new Verdict(VerdictClass.REJECTED_SHAPE,
            "an unknown element name '" + name + "' — the only"
                + " element is 'value' (g09)"));
      }
      if (!names.add(name)) {
        return Shape.reject(new Verdict(VerdictClass.REJECTED_SHAPE,
            "a repeated element name '" + name + "' (g21)"));
      }
      elementSources.add(expression);
    }
    if (elementSources.size() == 1) {
      ExpressionTree unwrapped =
          unwrap(elementSources.get(0));
      if (unwrapped instanceof NewArrayTree array
          && array.getType() == null) {
        return elementsOf(array);
      }
    }
    return classify(elementSources);
  }

  /** The brace-only array's elements: an empty list licenses nothing (g07 — decided at the value-set stage); the initializers run the SAME grammar classification as the un-array form. */
  private static Shape elementsOf(NewArrayTree array) {
    List<ExpressionTree> initializers = new ArrayList<>();
    if (array.getInitializers() != null) {
      initializers.addAll(array.getInitializers());
    }
    return classify(initializers);
  }

  private static Shape classify(List<ExpressionTree> sources) {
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
      return Shape.of(elements);
    }
    String reason = anyCandidate
        ? "a mixed-type argument list — an enum-constant reference"
            + " beside a non-enum-constant element (g05)"
        : firstDefect;
    return Shape.reject(new Verdict(VerdictClass.REJECTED_SHAPE,
        reason));
  }

  /**
   * The per-element binding pass over the well-formed elements: each
   * element consults {@link TargetBindingResolver#resolveElement}
   * with its OWN derived roles; a decided not-real, ambiguous, or
   * absent member is REJECTED-BINDING (the DD's boundary rule), an
   * unestablishable supply withholds the whole fact, and duplicate
   * resolved identities are REJECTED-SHAPE (g20) — checked in order,
   * first decisive outcome wins.
   */
  private static Verdict elementVerdict(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use,
      List<Element> elements) {
    Set<String> identities = new HashSet<>();
    boolean typeUse = false;
    for (Element element : elements) {
      Binding binding = TargetBindingResolver.resolveElement(scanner,
          unit, use, element.qualifier(), element.member());
      switch (binding.outcome()) {
        case UNPROVEN:
          return new Verdict(VerdictClass.UNPROVEN_BINDING,
              "the member " + element.member() + "'s supply is"
                  + " unestablishable: " + binding.evidence());
        case AMBIGUOUS:
          return new Verdict(VerdictClass.REJECTED_BINDING,
              "the member " + element.member() + " is"
                  + " scan-decidably ambiguous: "
                  + binding.evidence());
        case UNRESOLVED:
          return new Verdict(VerdictClass.REJECTED_BINDING,
              "the member " + element.member() + " is decided-absent:"
                  + " " + binding.evidence());
        case RESOLVED:
        default:
          if (!binding.real()) {
            return new Verdict(VerdictClass.REJECTED_BINDING,
                "the member " + element.member() + " is decided"
                    + " not-real: " + binding.evidence());
          }
          if (!identities.add(binding.identity())) {
            return new Verdict(VerdictClass.REJECTED_SHAPE,
                "a repeated annotation target — a duplicate"
                    + " resolved element (g20)");
          }
          if (TargetBindingResolver.REAL_TYPE_USE.equals(
              binding.identity())) {
            typeUse = true;
          }
      }
    }
    if (typeUse) {
      return new Verdict(VerdictClass.PROVEN,
          "TYPE_USE-proven: every element resolves into the real"
              + " ElementType with at least one TYPE_USE");
    }
    return new Verdict(VerdictClass.REJECTED_VALUE_SET,
        "the well-formed argument list carries no TYPE_USE element —"
            + " it licenses no type context (g04/g07)");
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

  /** The shape pass's result: the rejection verdict, or the elements. */
  private record Shape(Verdict rejection, List<Element> elements) {

    static Shape reject(Verdict rejection) {
      return new Shape(rejection, List.of());
    }

    static Shape of(List<Element> elements) {
      return new Shape(null, elements);
    }
  }

  /** One enum-constant-reference element: its qualifier (null when bare) and member name. */
  private record Element(String qualifier, String member) {}
}
