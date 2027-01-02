package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetArgumentList.Element;
import com.projectlightpath.analysis.java.TargetArgumentList.Walk;
import com.projectlightpath.analysis.java.TargetBindingResolver.Binding;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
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
 * verdicts RETAIN at the entry sites (fail-closed). The decision
 * procedure orders: the unit withhold, the no-fact arm, the per-use
 * Target binding resolve (the binding-keyed duplicate count — only
 * REAL-bound uses count, vr4/vr5), duplicate-real-@Target, the
 * argument-list walk
 * ({@link TargetArgumentList} — the PMD-forced Form A split),
 * then the per-element consult — and well-formedness is decided
 * BEFORE the value set (the DD's g08 boundary rule). Each element
 * consults {@link TargetBindingResolver#resolveElement} with roles
 * re-derived from its OWN tree, never the use's first-element
 * derived strings.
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
   * THREAD-CONFINED per scanner, like the resolver; the MAP itself is
   * shared, so every access synchronizes on it (the indexOf
   * discipline).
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
    // The gate's pattern: synchronize on the static map (the
    // TargetBindingScanIndex.indexOf discipline) — a scanner is only
    // thread-confined INDIVIDUALLY, so two scanners on two threads
    // still share VERDICTS.
    synchronized (VERDICTS) {
      Map<PermitsAstIndex.UnitFacts, Map<String, Verdict>> perUnit =
          VERDICTS.computeIfAbsent(scanner,
              key -> new IdentityHashMap<>());
      Map<String, Verdict> perDeclaring =
          perUnit.computeIfAbsent(unit, key -> new HashMap<>());
      return perDeclaring.computeIfAbsent(declaringInterface,
          key -> adjudicate(scanner, unit, key));
    }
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
    // The g18 duplicate count keys on REAL-bound uses, never the raw
    // use count: the collector mints a use for any last-segment-Target
    // annotation, and a namesake decoy beside the real Target is LEGAL
    // Java (javac counts one Target fact, vr4) — a binding-blind count
    // fabricated a duplicate reject on compiling code (the false-
    // DEFINITE defect). An UNESTABLISHABLE use withholds the fact's
    // uniqueness — the decoy might itself be a second real Target
    // (the t09 abstain discipline, vr5).
    RealTargetFact fact = realTargetFact(scanner, unit, uses);
    if (fact.unestablishable() != null) {
      return new Verdict(VerdictClass.UNPROVEN_BINDING,
          "the Target supply is unestablishable: "
              + fact.unestablishable().evidence());
    }
    if (fact.realUses() > 1) {
      return new Verdict(VerdictClass.REJECTED_SHAPE,
          "duplicate @Target — not a repeatable annotation type"
              + " (g18)");
    }
    if (fact.realUses() == 0) {
      return rejectedBinding("the Target binding", fact.decided());
    }
    Walk walk = TargetArgumentList.walk(fact.use());
    if (walk.rejection() != null) {
      return walk.rejection();
    }
    return elementVerdict(scanner, unit, fact.use(), walk.elements());
  }

  /** One use's binding partitioned for the duplicate count. */
  private record RealTargetFact(TargetUse use, int realUses,
      Binding decided, Binding unestablishable) {}

  /**
   * Resolves every use's Target binding and partitions the outcomes:
   * real-bound uses (the g18 count and the adjudicated use), the first
   * decided not-real binding (the zero-real reason's evidence), and the
   * first unestablishable binding (the withhold's evidence).
   */
  private static RealTargetFact realTargetFact(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      List<TargetUse> uses) {
    TargetUse realUse = null;
    int realUses = 0;
    Binding decided = null;
    Binding unestablishable = null;
    for (TargetUse candidate : uses) {
      Binding binding = TargetBindingResolver.resolve(scanner, unit,
          candidate, candidate.targetSpelling());
      if (binding.outcome()
          == TargetBindingResolver.Outcome.UNPROVEN) {
        if (unestablishable == null) {
          unestablishable = binding;
        }
      } else if (binding.real()) {
        realUses++;
        realUse = candidate;
      } else if (decided == null) {
        decided = binding;
      }
    }
    return new RealTargetFact(realUse, realUses, decided, unestablishable);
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
      if (binding.outcome()
          == TargetBindingResolver.Outcome.UNPROVEN) {
        // The subject is the ELEMENT, never the member's supply: the
        // withhold can be unit-, qualifier-, or member-driven, and the
        // evidence chain names the region that gated (OCR round 2).
        return new Verdict(VerdictClass.UNPROVEN_BINDING,
            "the element " + element.member() + "'s supply is"
                + " unestablishable: " + binding.evidence());
      }
      if (!binding.real()) {
        return rejectedBinding(
            "the element " + element.member(), binding);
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
    if (typeUse) {
      return new Verdict(VerdictClass.PROVEN,
          "TYPE_USE-proven: every element resolves into the real"
              + " ElementType with at least one TYPE_USE");
    }
    return new Verdict(VerdictClass.REJECTED_VALUE_SET,
        "the well-formed argument list carries no TYPE_USE element —"
            + " it licenses no type context (g04/g07)");
  }

  /**
   * The REJECTED-BINDING reason: a decided not-real, decided-absent,
   * or scan-decidably-ambiguous binding — the DD's boundary rule
   * keeps all three in the class, each naming its region.
   */
  private static Verdict rejectedBinding(String subject,
      Binding binding) {
    String region = switch (binding.outcome()) {
      case AMBIGUOUS -> " is scan-decidably ambiguous: ";
      case UNRESOLVED -> " is decided-absent: ";
      default -> " is decided not-real: ";
    };
    return new Verdict(VerdictClass.REJECTED_BINDING,
        subject + region + binding.evidence());
  }

  private TargetUseValidator() {}
}
