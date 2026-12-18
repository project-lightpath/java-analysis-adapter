package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue #317/#318 — the T-2/T-3 tiers of the #264 from-scratch
 * decomposition (PLAN-317/PLAN-318): the BINARY UNIVERSE — the rung-5
 * same-package binary shadow consult — and, since T-3, the rung-3
 * cross-file same-package SOURCE namesake adjudication, both over the
 * DECLARED universe (applicationClasses plus the declared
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
   * Rung 3 (#318, T-3 of the #264 decomposition): the cross-file
   * same-package SOURCE namesake adjudication over the DECLARED
   * universe (the {@link AdvisoryDeclaredRootWalk} superset of the
   * selected fragment — a declared but unselected root's namesake
   * shadows too, the walk being the model of javac's universe).
   * Returns SHADOWED (a unique NON-canonical namesake on a healthy
   * walk — JLS 6.4.1: a same-package type in another compilation
   * unit beats the on-demand import; definite, unmarked), UNPROVABLE
   * (duplicates — the R11-2 count discipline; or the M-2 health
   * degrade), or NULL to continue up the ladder (no namesake, or the
   * unique namesake IS the canonical — the P16 identity rule).
   *
   * <p>The R11-2 order (uniqueness is a COUNT, never a first-match):
   * duplicates are counted FIRST, over ALL namesakes, canonical ones
   * included — two declarations of the CANONICAL itself are illegal
   * Java and abstain before the identity filter can let them reach a
   * definite verdict; the abstention also returns BEFORE rung 5 (no
   * binary consult runs — the site is error-typed). No reason is
   * appended: a shape abstention under a healthy universe is not a
   * gap (the T-1 discipline), and the degrade's health reasons ride
   * the abstaining marker through the T-2 wrapper merge.
   *
   * <p>The P16 identity rule (R10-3, javac-probed): a same-package
   * top-level namesake whose resolved FQN IS a canonical FQN is NOT
   * a shadow — a resource declared in the canonical package binds
   * the canonical annotation; the ladder CONTINUES (only the shadow
   * answer is suppressed, never the gates), so a later POSITIVE
   * binary hit stays definite on an unhealthy walk ("a hit is a
   * hit", GROUP D).
   *
   * <p>The M-2 health consult (GROUP D / CR-…954 — the FIRST
   * production consumer of {@link #declaredUniverseHealthy}): a
   * unique non-canonical namesake's SHADOWED is
   * uniqueness-dependent — a walk that cannot prove uniqueness (a
   * missing declared root can hide a second namesake; javac would be
   * ambiguous, the duplicates-abstain verdict) degrades to
   * UNPROVABLE.
   */
  static WildcardBindingResolution.Verdict samePackageAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      java.util.Set<String> canonicalFqns) {
    List<String> namesakes =
        samePackageTopLevelNamesakes(scanner, file, simpleName);
    // R11-2: the count FIRST, canonical duplicates included.
    if (namesakes.size() > 1) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    if (namesakes.size() == 1) {
      // P16: the canonical's own declaration is not a shadow — the
      // compare is VERBATIM (CodeRabbit round 1 on PR #337: a literal
      // `$` in the namesake's package or the implicit-class `$`-join
      // residual is never equal to a dotted canonical, and converting
      // it would treat a separate jakarta$ws.rs.Path as the canonical
      // jakarta.ws.rs.Path; the declaredNameOf precedent converts
      // NESTING $-joins, a shape rung 3's isNested filter excludes).
      String resolved = namesakes.get(0);
      if (canonicalFqns.stream().noneMatch(fqn -> fqn.equals(resolved))) {
        // M-2: the uniqueness-dependent shadow consults the gate.
        return declaredUniverseHealthy(scanner)
            ? WildcardBindingResolution.Verdict.SHADOWED
            : WildcardBindingResolution.Verdict.UNPROVABLE;
      }
    }
    return null;
  }

  /**
   * Every TOP-LEVEL type of {@code simpleName} declared in the
   * occurrence's own package across the declared universe, EXCLUDING
   * the occurrence's own compilation unit (real-path identity,
   * matching the walk's own dedup function so an aliasing declared
   * root cannot double-count the site's own CU — defense-in-depth:
   * rung 2 answers a same-CU namesake first). Nested and method-local
   * declarations are never in scope by simple name from another CU
   * (JLS 6.5) and are filtered positionally. Each match renders the
   * resolved FQN ({@code typeContaining} — for a top-level
   * declaration, its package-qualified own name; a SECONDARY
   * top-level type of a compilation unit is visible here, which the
   * walk's by-type-name key alone would miss).
   */
  static List<String> samePackageTopLevelNamesakes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate
        : walkedSources(scanner)) {
      if (samePhysicalFile(candidate, file)
          || !candidate.packageName().equals(file.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (simpleName.equals(type.name()) && !isNested(candidate, type)) {
          matches.add(SourceMetadataScanner.typeContaining(
              candidate, type.start()));
        }
      }
    }
    return matches;
  }

  /**
   * The flattened declared-universe sources (the walk's every
   * declared root of any scope, admitted or not, deduped by real
   * path by the walk itself; memoized with it).
   */
  static List<SourceMetadataScannerState.SourceFile> walkedSources(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.SourceFile> result = new ArrayList<>();
    for (List<AdvisoryDeclaredRootWalk.WalkedFile> files
        : scanner.declaredRootWalk().walked().values()) {
      for (AdvisoryDeclaredRootWalk.WalkedFile walked : files) {
        result.add(walked.source());
      }
    }
    return result;
  }

  /**
   * Positional nesting (the #246 discipline, never a {@code $}-name
   * prefix): a declaration strictly inside another declared type's
   * span is nested — a member type of a sibling top-level type, and
   * a method-local type inside any top-level type, alike.
   */
  static boolean isNested(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  /**
   * Real-path file identity (the walk's own {@code realIdentity}
   * shape): the same physical file under two spellings is one file.
   */
  private static boolean samePhysicalFile(
      SourceMetadataScannerState.SourceFile first,
      SourceMetadataScannerState.SourceFile second) {
    return first == second
        || realIdentity(first.path()).equals(realIdentity(second.path()));
  }

  private static java.nio.file.Path realIdentity(java.nio.file.Path path) {
    try {
      return path.toRealPath();
    } catch (java.io.IOException error) {
      return path.toAbsolutePath().normalize();
    }
  }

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
   * MAJOR 2). The M-2 consultable rule: rung 3's SHADOWED degrade
   * (#318 — its first production consumer) and T-6's rung-8 PROVEN
   * block wire against it; the import-based definite exits and the
   * POSITIVE rung-5 hits never consult it (a hit is a hit, GROUP D).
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
