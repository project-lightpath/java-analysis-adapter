package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue #317 — the T-2 tier of the #264 from-scratch decomposition
 * (PLAN-317): the BINARY UNIVERSE — the rung-5 same-package binary
 * shadow consult and the universe health gate over the DECLARED
 * binary inputs (applicationClasses plus the declared
 * dependency-classpath entries; a missing entry is declared-absent —
 * enumerable, §1a — and the entries are read AS DECLARED:
 * wildcard-expanded archives are the sootup lane's resolution,
 * registered on the parent #264 residual register). The TRI-STATE
 * lookup machinery lives in {@link WildcardBinaryLookup} (the PMD
 * GodClass split; behavior identical).
 *
 * <p>The single-pass merged verdict (R18-11 — the double-read race
 * discipline): ONE pass reads every entry's state ONCE; any entry
 * FOUND ⇒ SHADOWED (definite beats abstention — a classfile
 * appearing between two reads can no longer flip the verdict,
 * returning immediately before any later entry is probed); no FOUND
 * and any UNREADABLE ⇒ UNPROVABLE with the
 * {@code unreadable_binary_lookup:<relative>} reason riding the
 * fact-level slot (GROUP O / R7-16 — never a PROVEN over an
 * unreadable shadow consult); all ABSENT ⇒ the lookup continues up
 * the ladder (at T-2 that is the abstention guard; the all-ABSENT
 * PROVEN exit is T-6's rung-8 baseline).
 *
 * <p>The HEALTH GATE (GROUP D / CR-…954 — the M-2 rule every later
 * definite-emitting rung consults): the root-level reasons are
 * FACT-LEVEL, never a scan-global diagnostic (a scan-global entry
 * would block DEFINITE promotion for the WHOLE scan via
 * {@code isUnique}, and a missing out-of-scope root is common in
 * production-only checkouts — the #62 blast-radius rule). The
 * reasons merge into the abstaining marker's diagnostics at the
 * {@link WildcardBindingResolution#adjudicate} wrapper; POSITIVE
 * rung-5 hits never degrade — a hit is a hit.
 *
 * <p>SIBLING DIVERGENCE, receipted (the fresh-eyes round-1 MINOR 3):
 * the legacy {@code SourceMetadataScannerConfigurationLayer.dependencyContains}
 * (the repository lane, T-8's migration surface) answers the same
 * question extension-based (.jar only) and fail-open (missing and
 * unreadable both read as absent) — the two lookups disagree for a
 * .zip dependency and an unreadable jar; the unification is
 * registered on the parent #264 residual register beside the legacy
 * unreadable-as-absent manifestation.
 */
final class WildcardBindingUniverse {

  /**
   * The rung-5 single-pass merged consult (R18-11): SHADOWED when any
   * declared entry holds the same-package classfile (the relative
   * path is derived from the OCCURRENCE'S OWN package — R10-3, never
   * the entry's shape); UNPROVABLE with the
   * {@code unreadable_binary_lookup:<relative>} reason appended
   * ONCE per pass (deduplicated — the reason set is kind:detail,
   * the T-1 discipline) when no entry is FOUND and any lookup
   * FAILED; NULL when every lookup is a confirmed ABSENCE (the
   * ladder continues — at T-2, to the abstention guard).
   *
   * <p>R10-3 / the P16 binary arm: a FOUND entry that IS the
   * canonical's own classfile (the canonical FQN is the only name
   * that can occupy the same-package slot) is NOT a shadow — it is
   * treated as ABSENT for the scan and the pass CONTINUES, so a
   * canonical classfile never terminates the scan and never
   * suppresses a later entry's {@code unreadable_binary_lookup}
   * reason (CodeRabbit round 1 on PR #334: the incomplete-scan
   * visibility law — the verdict fails closed either way, but the
   * reason identifying the unreadable input must ride the marker).
   *
   * <p>The reason is NOT appended on a non-canonical FOUND answer —
   * a positive hit is definite and mints no marker (GROUP D: a hit
   * is a hit).
   */
  static WildcardBindingResolution.Verdict binaryShadowVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      java.util.Set<String> canonicalFqns,
      List<String> reasons) {
    String relative = relativeClassfilePath(file, simpleName);
    String binaryFqn = (file.packageName().isBlank()
        ? "" : file.packageName() + ".") + simpleName;
    boolean canonicalBinary = canonicalFqns.contains(binaryFqn);
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    boolean anyUnreadable = false;
    for (java.nio.file.Path entry : media) {
      WildcardBinaryLookup.BinaryLookup state =
          WildcardBinaryLookup.binaryEntryState(entry, relative);
      if (state == WildcardBinaryLookup.BinaryLookup.FOUND) {
        if (canonicalBinary) {
          // The canonical's OWN classfile: not a shadow — keep
          // probing the remaining entries (the reason channel).
          continue;
        }
        // Definite beats abstention — return IMMEDIATELY, before any
        // later entry's UNREADABLE is even probed (R18-11).
        return WildcardBindingResolution.Verdict.SHADOWED;
      }
      if (state == WildcardBinaryLookup.BinaryLookup.UNREADABLE) {
        anyUnreadable = true;
      }
    }
    if (anyUnreadable) {
      addDeduplicated(reasons, "unreadable_binary_lookup:" + relative);
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return null;
  }

  /**
   * The relative classfile spelling for one occurrence site: the
   * site's package with dots as slashes (a literal {@code $} in a
   * package name is preserved verbatim — a directory named
   * {@code a$b} is the package {@code a$b}, never {@code a.b}; a
   * BLANK package yields the bare {@code Name.class}). All
   * arithmetic probed by run (PLAN-317 §4 / cell 15).
   */
  private static String relativeClassfilePath(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
  }

  /**
   * The health-gate REASONS for the universe (CR-…954, the fact-level
   * propagation): the missing declared roots, the unparsed declared
   * files, and the unreadable declared binary inputs — EMPTY when
   * the universe is healthy. The binary reasons are collected
   * INDEPENDENTLY per input (the reference MINOR-4 fold): an
   * unreadable dependency entry reports when applicationClasses is
   * healthy, and vice versa. Every input is probed with NO
   * exists()-precondition (the fresh-eyes round-1 MAJOR 2): the
   * enumerability probe alone excludes declared-absent entries
   * (notExists ⇒ enumerable, §1a) and catches BOTH existing-unreadable
   * and UNDETERMINABLE inputs (a looping declared entry — the gate
   * must never claim a universe it cannot see, matching the lookup's
   * UNREADABLE). The {@code <path>} spelling is the input's absolute
   * normalized toString (the accessor's own shape — the pinned
   * deterministic spelling). The rung-5 lookup failure is NOT
   * collected here: it rides the per-adjudication reason slot (the
   * T-1 snapshot discipline — no live-field read). MEMOIZED per
   * scanner (the fresh-eyes round-1 MINOR 4): a pure function of
   * immutable per-scan state (the declared inputs plus the memoized
   * declared-root walk), computed once — the per-adjudication ZipFile
   * opens were the doubled scan-time hazard; the rung-5 consult's
   * own per-site opens stay with the R7-2 memoization residual on
   * the parent #264.
   */
  static List<String> universeHealthReasons(SourceMetadataScanner scanner) {
    List<String> memo = scanner.wildcardUniverseHealthReasonsMemo;
    if (memo != null) {
      return memo;
    }
    List<String> reasons = new ArrayList<>();
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    for (String root : walk.missingDeclaredRoots()) {
      addDeduplicated(reasons, "missing_declared_root:" + root);
    }
    for (String declaredFile : walk.unparsedDeclaredFiles()) {
      addDeduplicated(reasons, "unparsed_declared_file:" + declaredFile);
    }
    AnalysisContext context = scanner.context;
    if (!WildcardBinaryLookup.binaryEntryEnumerable(
            context.applicationClasses())) {
      addDeduplicated(reasons,
          "unreadable_binary_input:" + context.applicationClasses());
    }
    for (java.nio.file.Path entry : context.dependencyClasspath()) {
      if (!WildcardBinaryLookup.binaryEntryEnumerable(entry)) {
        addDeduplicated(reasons, "unreadable_binary_input:" + entry);
      }
    }
    memo = List.copyOf(reasons);
    // Benign race: route scanning is single-threaded per scanner, and
    // the value is a pure function of per-scan immutable state.
    scanner.wildcardUniverseHealthReasonsMemo = memo;
    return memo;
  }

  /**
   * True when the declared universe is complete enough to prove
   * absence: no missing declared root, no unparsed declared file,
   * and every EXISTING declared binary input readable and
   * enumerable (an absent input is declared-absent — §1a; an
   * UNDETERMINABLE input fails the gate — the fresh-eyes round-1
   * MAJOR 2). The M-2 consultable rule (T-3's rung-3 SHADOWED
   * degrade and T-6's rung-8 PROVEN block wire against it); at T-2
   * the definite exits are import-based or positive hits — never
   * uniqueness-dependent — so the gate is pinned by the seam cells
   * only.
   */
  static boolean declaredUniverseHealthy(SourceMetadataScanner scanner) {
    return universeHealthReasons(scanner).isEmpty();
  }

  /** Adds one reason unless an identical one is already collected. */
  private static void addDeduplicated(List<String> reasons, String reason) {
    if (!reasons.contains(reason)) {
      reasons.add(reason);
    }
  }

  private WildcardBindingUniverse() {}
}
