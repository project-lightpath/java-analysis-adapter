package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} meta-annotation binding-resolution pass:
 * resolves one provability name — {@code Target}, the {@code ElementType}
 * qualifier's leading name, or the {@code TYPE_USE} member, each AS
 * SPELLED at the {@code @Target} use site — in one compilation unit's
 * context, through the two-lane JLS 6.4.1/6.5 ladder. The lane rungs
 * live in
 * {@link TargetBindingLadder} (the unit-facts consults) and
 * {@link TargetBindingSources} and {@link TargetBindingInheritedRungs}
 * (the scan-side consults); this class is
 * the model's entry and dispatch (the PMD-forced Form A split — the
 * lanes' WMC cannot mint a baseline entry).
 *
 * <p>The TYPE-POSITION lane ({@code Target}, and the qualifier's type
 * fallback) walks strongest claimant first: type parameters, the
 * annotation's enclosing-scope chain, single-level inherited member
 * types, single-type and single-static imports, same-package
 * top-level types, on-demand imports. Fields never capture a type
 * position (t24/t25). The EXPRESSION-POSITION lane (the qualifier's
 * leading name and the {@code TYPE_USE} member) resolves the variable
 * lane first: in-scope fields beat imports by construction (N12/m09),
 * then single-static, then static-on-demand; types never capture an
 * expression position (m10-m13), and only the QUALIFIER falls back to
 * the type lane (e14 — the type-parameter capture). A QUALIFIED
 * spelling bypasses both lanes.
 */
final class TargetBindingResolver {

  /** The binding outcome (§3.2's four values). */
  enum Outcome {
    RESOLVED, AMBIGUOUS, UNRESOLVED, UNPROVEN
  }

  /**
   * One name's binding: the outcome, the resolved identity (null
   * unless RESOLVED), whether that identity IS the real
   * {@code java.lang.annotation} binding for the name, and the
   * evidence chain (which lane and rung decided, against which fact).
   */
  record Binding(Outcome outcome, String identity, boolean real,
      String evidence) {}

  static final String REAL_TARGET = "java.lang.annotation.Target";
  static final String REAL_ELEMENT_TYPE =
      "java.lang.annotation.ElementType";
  static final String REAL_TYPE_USE =
      "java.lang.annotation.ElementType.TYPE_USE";

  /**
   * The real {@code ElementType}'s constants — the qualified member's
   * known-real set (a real qualifier supplies the member only when it
   * names one of these; m20's BOGUS member resolves UNRESOLVED).
   */
  private static final Set<String> REAL_ELEMENT_TYPE_CONSTANTS =
      Set.of("TYPE", "FIELD", "METHOD", "PARAMETER", "CONSTRUCTOR",
          "LOCAL_VARIABLE", "ANNOTATION_TYPE", "PACKAGE",
          "TYPE_PARAMETER", "TYPE_USE", "MODULE", "RECORD_COMPONENT");

  /** The real ElementType's constants — package-visible for the consults. */
  static Set<String> realElementTypeConstants() {
    return REAL_ELEMENT_TYPE_CONSTANTS;
  }

  /**
   * Resolves {@code spelling} per §3.2's two lanes — the single-use
   * convenience: finds THE use whose fields spell the name (correct
   * only for units with one matching use post-filter; the consumer
   * contract is the use-explicit overload). THREAD-CONFINED per
   * scanner: the scan index's lazy maps are unsynchronized beyond the
   * build lock — callers must not share one scanner across threads.
   */
  static Binding resolve(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling) {
    Binding withheld = unitWithhold(unit);
    if (withheld != null) {
      return withheld;
    }
    TargetUse use = findUse(unit.scope().targetUses(), spelling);
    if (use == null) {
      return new Binding(Outcome.UNRESOLVED, null, false,
          "no @Target use in the unit spells " + spelling);
    }
    return resolve(scanner, unit, use, spelling);
  }

  /**
   * The consumer contract (the use-site keying): resolves
   * {@code spelling} at the GIVEN use's scope context — the signature
   * the consumer slices mint against. Spellings are use-scoped; a unit
   * with two uses sharing a spelling resolves each against its own
   * chain. WITHIN a use, a spelling that matches multiple roles
   * resolves in the priority order target &gt; qualifier &gt; member —
   * a lower-priority role's question is unaskable through this seam
   * (the whole-argument-list validator walks the verbatim tree keyed
   * by position).
   */
  static Binding resolve(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use, String spelling) {
    Binding withheld = unitWithhold(unit);
    if (withheld != null) {
      return withheld;
    }
    if (spelling.equals(use.targetSpelling())) {
      return TargetBindingLadder.typeLane(scanner, unit, use, spelling,
          REAL_TARGET);
    }
    boolean qualifier = spelling.equals(use.qualifierSpelling());
    if (spelling.contains(".")) {
      return new Binding(Outcome.RESOLVED, spelling,
          spelling.equals(qualifier ? REAL_ELEMENT_TYPE : REAL_TYPE_USE),
          "qualified spelling decides its own binding (the bypass)");
    }
    if (!qualifier && use.qualifierSpelling() != null) {
      // The member of a QUALIFIED value binds through its qualifier
      // (p16/p2a/p2b): never through the bare-name lanes.
      return memberThroughQualifier(scanner, unit, use, spelling);
    }
    Binding expression = TargetBindingLadder.expressionLane(scanner,
        unit, use, spelling,
        qualifier ? REAL_ELEMENT_TYPE
            : REAL_ELEMENT_TYPE + "." + spelling);
    if (expression != null) {
      return qualifier ? asVariable(expression) : expression;
    }
    if (qualifier) {
      return TargetBindingLadder.typeLane(scanner, unit, use, spelling,
          REAL_ELEMENT_TYPE);
    }
    return new Binding(Outcome.UNRESOLVED, null, false,
        "no claimant in the expression lane and no type fallback"
            + " for the member name");
  }

  /**
   * An expression-lane claim at the QUALIFIER position names a
   * VARIABLE — a static-imported field joins the in-scope and
   * inherited fields in the reserved {@code field } rendering, so the
   * member derivation never mistakes it for a type (javac: "an enum
   * annotation value must be an enum constant"). The member position
   * keeps the import's own identity (m02).
   */
  private static Binding asVariable(Binding claim) {
    if (claim.outcome() != Outcome.RESOLVED
        || claim.identity().startsWith("field ")) {
      return claim;
    }
    return new Binding(Outcome.RESOLVED, "field " + claim.identity(),
        false, claim.evidence());
  }

  /**
   * The qualified member's derivation: the member binds through its
   * qualifier's resolution — the REAL ElementType qualifier supplies
   * the member iff it names a known real constant (the identity gate,
   * not a real flag: a qualifier resolving to any other java.lang
   * type declares no member binding — t36); a USER type qualifier
   * carries not-real through to the member (m18); a FIELD or
   * type-parameter qualifier is a variable or a type, never an enum
   * constant reference (an annotation value accepts only enum
   * constants, so the argument-list verdict rejects it) —
   * UNRESOLVED (m23); the qualifier's AMBIGUOUS/UNPROVEN/UNRESOLVED
   * outcomes inherit.
   */
  private static Binding memberThroughQualifier(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      TargetUse use, String memberSpelling) {
    return memberThroughResolvedQualifier(scanner,
        resolve(scanner, unit, use, use.qualifierSpelling()),
        memberSpelling);
  }

  /**
   * The member-through-qualifier derivation over an ALREADY-RESOLVED
   * qualifier binding — the shared core of the single-name seam
   * (above) and the per-element consult ({@link #resolveElement},
   * #463): one derivation, two dispatch heads, never a copy.
   */
  static Binding memberThroughResolvedQualifier(
      SourceMetadataScanner scanner, Binding qualifier,
      String memberSpelling) {
    return switch (qualifier.outcome()) {
      case RESOLVED -> {
        String identity = qualifier.identity();
        if (REAL_ELEMENT_TYPE.equals(identity)
            && REAL_ELEMENT_TYPE_CONSTANTS.contains(memberSpelling)) {
          yield new Binding(Outcome.RESOLVED,
              REAL_ELEMENT_TYPE + "." + memberSpelling, true,
              "the qualified member binds through its real"
                  + " qualifier");
        }
        if (isUserTypeQualifier(identity)) {
          // An UNWALKED user qualifier's member supply is
          // unestablishable — the scan cannot know what the external
          // type declares, so the member withholds (the t09 abstain
          // discipline), never a decided not-real claim.
          if (!TargetBindingScanIndex.indexOf(scanner)
              .typeWalked(identity)) {
            yield new Binding(Outcome.UNPROVEN, null, false,
                "the qualifier " + identity + " is not walked —"
                    + " its member supply is unestablishable");
          }
          yield new Binding(Outcome.RESOLVED,
              identity + "." + memberSpelling, false,
              "the qualified member binds through its"
                  + " not-real qualifier");
        }
        if (identity.startsWith("field ")
            || identity.startsWith("type-parameter ")) {
          yield new Binding(Outcome.UNRESOLVED, null, false,
              "the qualifier " + identity + " is a variable or type"
                  + " parameter, not an enum constant reference — an"
                  + " annotation value accepts only enum constants");
        }
        yield new Binding(Outcome.UNRESOLVED, null, false,
            "the qualifier " + identity + " declares no member"
                + " binding for " + memberSpelling);
      }
      case AMBIGUOUS -> new Binding(Outcome.AMBIGUOUS, null, false,
          "the qualifier is ambiguous: " + qualifier.evidence());
      case UNPROVEN -> new Binding(Outcome.UNPROVEN, null, false,
          "the qualifier's supply is unproven: " + qualifier.evidence());
      case UNRESOLVED -> new Binding(Outcome.UNRESOLVED, null, false,
          "the qualifier is unresolved: " + qualifier.evidence());
    };
  }

  /**
   * True when the qualifier's resolved identity is a USER type: a
   * package-qualified type name — never the model's reserved
   * field/type-parameter renderings, never a java.lang type (whose
   * members are known and, for this model, never include a real
   * ElementType constant beyond the real qualifier itself).
   */
  private static boolean isUserTypeQualifier(String identity) {
    return identity != null
        && !identity.startsWith("field ")
        && !identity.startsWith("type-parameter ")
        && !identity.startsWith("java.lang.");
  }

  /**
   * The per-element consult (the #463 validator's seam): roles are
   * carried EXPLICITLY from the element's OWN tree — the qualifier
   * name (null for a bare member) and the member name — never the
   * use's first-element derived strings, so a bare-later element in
   * a qualified-first list resolves through the EXPRESSION lane (the
   * vr1 false-PROVEN hazard) and a qualified non-first element
   * reaches the TYPE lane for its qualifier (the vr2 false-reject
   * mirror). A bare member never falls back to a type lane (types
   * never capture expression positions, m10-m13); a qualified
   * member's qualifier resolves expression-first (a field or
   * type-parameter qualifier is a variable, so the member derives
   * UNRESOLVED — cr47/cr48), then the type lane, then the member
   * through the resolved qualifier.
   */
  static Binding resolveElement(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use,
      String qualifier, String member) {
    Binding withheld = unitWithhold(unit);
    if (withheld != null) {
      return withheld;
    }
    if (qualifier == null) {
      Binding expression = TargetBindingLadder.expressionLane(scanner,
          unit, use, member, REAL_ELEMENT_TYPE + "." + member);
      if (expression != null) {
        return expression;
      }
      return new Binding(Outcome.UNRESOLVED, null, false,
          "no claimant in the expression lane and no type fallback"
              + " for the member name");
    }
    return memberThroughResolvedQualifier(scanner,
        qualifierBinding(scanner, unit, use, qualifier), member);
  }

  /**
   * One element-qualifier name's binding: a package-qualified
   * spelling decides its own binding (the bypass); a bare spelling
   * resolves the variable lane first (a field claim renders reserved
   * and never supplies members — cr47/cr48), then the type lane.
   */
  private static Binding qualifierBinding(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use, String qualifier) {
    if (qualifier.contains(".")) {
      return new Binding(Outcome.RESOLVED, qualifier,
          REAL_ELEMENT_TYPE.equals(qualifier),
          "qualified spelling decides its own binding (the bypass)");
    }
    Binding expression = TargetBindingLadder.expressionLane(scanner,
        unit, use, qualifier, REAL_ELEMENT_TYPE);
    if (expression != null) {
      return asVariable(expression);
    }
    return TargetBindingLadder.typeLane(scanner, unit, use, qualifier,
        REAL_ELEMENT_TYPE);
  }

  /**
   * The unit-level withhold, before any lane. An error-sentinel
   * import withholds FIRST with its specific reason: a sentinel's
   * name is erased (an escape-folded name — JLS 3.3 folds before
   * lexing —, an unterminated star, a missing-semicolon single
   * import), so it could supply the spelling at ANY rung (the
   * precedent: a single-shaped sentinel vetoes —
   * onDemandShapedSentinel). Then the catch-all: a failed parse or a
   * degraded scope (a failed walk, or ANY javac syntax error in the
   * unit) is unestablishable. UNPROVEN, never a decided claim and
   * never decided-absent. Package-visible: the whole-argument-list
   * validator (#463) reuses the SAME gate, never a re-derivation.
   */
  static Binding unitWithhold(PermitsAstIndex.UnitFacts unit) {
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.errorSentinel()) {
        return new Binding(Outcome.UNPROVEN, null, false,
            "an error-sentinel import (erased name) could supply the"
                + " name — the import supply is unestablishable");
      }
    }
    if (TargetBindingSources.untrusted(unit)) {
      return new Binding(Outcome.UNPROVEN, null, false,
          "the unit's parse or scope collection degraded — the"
              + " @Target use is unestablishable, never decided-absent");
    }
    return null;
  }

  private static TargetUse findUse(
      List<TargetUse> uses, String spelling) {
    for (TargetUse use : uses) {
      if (spelling.equals(use.targetSpelling())
          || spelling.equals(use.qualifierSpelling())
          || spelling.equals(use.memberSpelling())) {
        return use;
      }
    }
    return null;
  }

  private TargetBindingResolver() {}
}
