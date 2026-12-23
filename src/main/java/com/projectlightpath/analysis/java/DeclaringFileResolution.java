package com.projectlightpath.analysis.java;

import java.util.Optional;

/**
 * The DECLARING-FILE resolution family (CodeRabbit thread 5021480179):
 * the ONE "{@code $} rule" every declaring-file lookup consults —
 * selectedTypeFile, declaringFilesOfType, the join normalization, and
 * the match record. EXTRACTED from
 * {@link InheritedSuperclassResolution} as a PMD-forced placement
 * change (PR #370 CR13 gates: the GodClass metric's WMC threshold —
 * the PLACEMENT move is behavior identical, receipted in the commit
 * message per the AGENTS placement rule; the PREDICATE was EXTENDED
 * in the same PR — the join-normalized arm, thread 5021480179, so a
 * nested type's dotted spelling resolves where the raw-only
 * selectedTypeFile could not: a stated precision change in
 * declaringFilesOfType's javadoc below, every flip gated by the
 * suite — the MintArbitrationClauseParsing/Holders/
 * ImportGuards/Interfaces/Suppliers precedents).
 */
final class DeclaringFileResolution {

  private DeclaringFileResolution() {}

  /**
   * The first declaring file of a resolved type name (the CR1
   * receipt, carried over from the former
   * {@code InheritedSuperclassResolution.selectedTypeFile} javadoc):
   * duplicated type names across selected files (illegal Java)
   * resolve to the FIRST declaring file; both over- and
   * under-shadow remain possible on such non-compiling input —
   * decline-direction at every caller.
   */
  static Optional<SourceMetadataScannerState.SourceFile> selectedTypeFile(
      SourceMetadataScanner scanner, String typeName) {
    return firstDeclaringFileOfType(scanner, typeName)
        .map(DeclaringFileMatch::file);
  }

  /**
   * OCR loop continuation (revision 4): the SHORT-CIRCUIT first-match
   * form of the declaring-file rule — returns at the first hit instead
   * of scanning every file. Behavior-identical to
   * {@code declaringFilesOfType(...).get(0)} for the isEmpty/first
   * consumers; the DUPLICATE-policy consumers (holderMemberTypeCanBind,
   * inheritedMemberTypeBindsFromHolder, oneSuperinterfaceSpellingBinds
   * — size&gt;1 vetoes — and levelInheritedMemberNames — the union)
   * MUST keep the full scan and do not use this form.
   * selectedTypeFile's ONE caller (superclassUnknownToScan,
   * isEmpty-only) routes through this variant;
   * typeResolvesInScan calls declaringFilesOfType(...).isEmpty()
   * directly and stays on the full scan (also duplicate-safe —
   * dominated by the vetoing sibling consumers).
   */
  private static Optional<DeclaringFileMatch> firstDeclaringFileOfType(
      SourceMetadataScanner scanner, String typeName) {
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        Optional<DeclaringFileMatch> match =
            matchInFile(scanner, candidate, type, typeName);
        if (match.isPresent()) {
          return match;
        }
      }
    }
    return Optional.empty();
  }

  /**
   * OCR neutral-charter pass (7aec4baa): the ONE match predicate both
   * declaring-file loops share — the raw rendering OR the
   * join-normalized rendering — so the short-circuit form and the full
   * scan cannot drift apart (the class's own contract, now enforced).
   */
  private static Optional<DeclaringFileMatch> matchInFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidate,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    String containing = scanner.typeContaining(candidate, type.start());
    if (typeName.equals(containing)
        || typeName.equals(joinNormalized(containing,
            scanner.typeContainingJoins(candidate, type.start())))) {
      return Optional.of(new DeclaringFileMatch(candidate, containing));
    }
    return Optional.empty();
  }

  /** One declaring-file match: the file and its raw $-rendered identity. */
  record DeclaringFileMatch(
      SourceMetadataScannerState.SourceFile file, String rendering) {}

  /**
   * CodeRabbit thread 5021480179: EVERY declaring-file lookup's ONE
   * "{@code $} rule" — the resolved name matches a declaration's RAW
   * rendering (verbatim: a {@code $}-named top-level type such as
   * {@code foreign.Markers$V1} or {@code $AutoValue_Foo} — the former
   * blanket {@code replace('$','.')} normalization destroyed its own
   * {@code $}s and could never match) OR its JOIN-NORMALIZED
   * rendering (a nested type's dotted resolved spelling —
   * {@code foreign.Outer.Markers} for the rendering
   * {@code foreign.Outer$Markers}), where ONLY the positions the
   * typeContaining construction APPENDS a {@code $} convert
   * (PLAN-342's canonical-or-verbatim rule; the {@code $}s inside
   * simple names are never joins and never convert). ALL matches
   * return in files() order. OCR loop continuation (revision 4,
   * k415): the per-caller duplicate policy is now UNIFORM fail-closed
   * across the family — holderMemberTypeCanBind,
   * inheritedMemberTypeBindsFromHolder, and
   * oneSuperinterfaceSpellingBinds veto on size&gt;1;
   * levelInheritedMemberNames unions all matches (over-shadow); the
   * two isEmpty-only consumers: superclassUnknownToScan (via
   * selectedTypeFile's short-circuit) and typeResolvesInScan (direct
   * isEmpty on this method — the full scan; dominated by the vetoing
   * siblings, ordering-dependency receipted in the plan). Compact
   * units are skipped
   * (the CR2-4/#266 receipt). One rule for the superinterface arm,
   * the holder arm, {@code typeResolvesInScan}, and
   * {@code selectedTypeFile} — the four lookups cannot drift apart
   * (the round-11 selectedTypeFile raw-only residual dies here too:
   * a nested SUPERCLASS's dotted spelling now resolves, so the
   * extends arm's blanket unknown-superclass veto can lift when the
   * file is in-scan — a precision gain in both directions, every
   * flip gated by the suite).
   */
  static java.util.List<DeclaringFileMatch> declaringFilesOfType(
      SourceMetadataScanner scanner, String typeName) {
    java.util.List<DeclaringFileMatch> matches = new java.util.ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      // CR2-4 (#266): a compact unit's implicit class is not a textual
      // declaration and its members are never the named type's file
      // (release-25-gated; the javac-probed compact mirror precedent).
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        Optional<DeclaringFileMatch> match =
            matchInFile(scanner, candidate, type, typeName);
        if (match.isPresent()) {
          matches.add(match.orElseThrow());
        }
      }
    }
    return matches;
  }

  /** The rendering with ONLY its true nesting joins converted to dots. */
  static String joinNormalized(
      String rendering, java.util.Set<Integer> joins) {
    if (joins.isEmpty()) {
      return rendering;
    }
    StringBuilder dotted = new StringBuilder(rendering.length());
    for (int i = 0; i < rendering.length(); i++) {
      char c = rendering.charAt(i);
      dotted.append(joins.contains(i) && c == '$' ? '.' : c);
    }
    return dotted.toString();
  }
}
