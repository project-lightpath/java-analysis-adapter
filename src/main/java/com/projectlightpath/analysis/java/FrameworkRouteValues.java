package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The route-values questions and their unprovable-conflict evidence
 * (issue #209 slice 3, PLAN-209 §3.2 — the PMD-forced extraction from
 * {@link FrameworkRouteScanning}, behavior-identical, documented in
 * GREEN_209_01).
 *
 * <p>Provable conflicts mirror-answer inside the seam
 * ({@link JavacFrameworkAnnotationValues}); UNPROVABLE conflicts (a
 * unique covering mirror that cannot yield a usable answer) keep the
 * caller's textual re-guess and mark every route fact built from the
 * affected block with {@code route_values_mirror_unattributed}
 * evidence (visibility-only: the route certainty ladder is untouched)
 * — EXCEPT the escape-declined media arms (CR-R12, 5064164911): a
 * block's unattributable media suppress the route outright (a missed
 * route, never the inherited class media riding the selection
 * criteria) on BOTH frameworks — the METHOD arm when the method's own
 * supply dropped, the CLASS arm when the class's supply dropped AND
 * the method supplies no media of its own (a method-supplied override
 * keeps the route).
 */
final class FrameworkRouteValues {
  private FrameworkRouteValues() {}

  /** One route annotation's values-question inputs. */
  record ValuesQuestion(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceMetadataScannerState.SourceFile file,
      String classBlock,
      SourceMetadataScannerState.MethodInfo method,
      String annotationName,
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors,
      List<JavacSourceSymbolIndex.AnnotationInfo> methodMirrors) {}

  /** The class-level values answers plus their conflict evidence. */
  record ClassValues(
      List<String> paths,
      List<String> httpMethods,
      JavacAbstentionEvidence abstention) {}

  /**
   * One values answer plus its per-block unprovable-conflict evidence
   * (CodeRabbit CR-4, PR #216): the caller keeps the first class-block
   * and first method-block abstentions in separate slots across the
   * value kinds, and the class slot wins when present.
   */
  record ValuesArm(
      List<String> values,
      JavacAbstentionEvidence classAbstention,
      JavacAbstentionEvidence methodAbstention) {}

  /**
   * One media answer plus its per-block unprovable-conflict evidence
   * (CodeRabbit CR-3 + F2, PR #216): the CLASS abstention follows the
   * selected block (suppressed when the method's non-empty values
   * override); the METHOD abstention is always kept (the method's
   * empty textual fallback under an unprovable conflict drove the
   * inheritance — its true values are unreadable). The
   * {@code methodEscapeDeclined} flag is the method arm's
   * escape-decline verdict and {@code classEscapeDeclined} the class
   * arm's (both single-sourced from the marker computation): the
   * ROUTE suppresses on either (CR-R12, both frameworks), so neither
   * escape term rides the abstention — the class MARKER channel
   * survives only for the non-suppressing shapes (mirror-answered,
   * method-supplied).
   */
  record MediaValues(
      List<String> values,
      JavacAbstentionEvidence classAbstention,
      JavacAbstentionEvidence methodAbstention,
      boolean methodEscapeDeclined,
      boolean classEscapeDeclined) {}

  /** Asks the class-level values questions once, flag-first. */
  static ClassValues classValues(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceMetadataScannerState.SourceFile file,
      String classBlock,
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors) {
    if (framework == AnalysisContext.Framework.QUARKUS) {
      // #262 registry pilot: the Path class-value row supplies BOTH the
      // canonical textual parity set and the canonical mirror set — a
      // lookalike mirror is never adopted and a lookalike occurrence
      // never extracts (the row-filtered value channel).
      AnnotationSurfaceRegistry.AnnotationSurfaceRow pathRow =
          AnnotationSurfaceRegistry.row(
              AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_VALUE, "Path");
      List<String> classPathArguments = AnnotationSurfaceRegistry
          .surfaceOccurrenceArguments(
              scanner, pathRow, file, file.typeName(), classBlock);
      JavacFrameworkAnnotationValues.PathValuesOutcome outcome =
          JavacFrameworkAnnotationValues.pathValuesOutcome(
              classMirrors, "Path", classPathArguments,
              AnnotationSurfaceRegistry.canonicalSet(pathRow));
      return new ClassValues(
          // The ladder channel (#316, the T-1 tier of #264): the
          // wildcard-bound class @Path value routes through the
          // adjudication seam — PROVEN trusts (the single-type-import
          // arm at this tier), everything else keeps the canonical
          // fallback; the marker below fires only on UNPROVABLE.
          outcome.value()
              .orElseGet(() -> AnnotationSurfaceRegistry.pathValuesFromArguments(
                  trustedOrDefault(pathRow, scanner, file, file.typeName(), classBlock,
                      classPathArguments, null))),
          SourceMetadataScanner.SUPPORTED_HTTP_METHODS,
          outcome.value().isPresent()
              ? routeAbstention(file.typeName(), outcome.mirrorUnattributed())
              : FrameworkRouteValues.firstPresent(
                  routeAbstention(file.typeName(), outcome.mirrorUnattributed()),
                  // The class-header arm passes NO MethodInfo (the
                  // 2b sentinel rule, PLAN-319 §2.2): a method's
                  // type parameters are never in scope at a class
                  // header.
                  AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
                      pathRow, scanner, file, file.typeName(), classBlock,
                      file.typeName(), null)));
    }
    JavacFrameworkAnnotationValues.ArgumentsOutcome outcome =
        JavacFrameworkAnnotationValues.argumentsOutcome(
            classMirrors, file, classBlock, "RequestMapping", true);
    // The class http-methods question flows through the SAME
    // arguments outcome as the paths question; the flag is shared.
    return new ClassValues(
        JavacFrameworkAnnotationValues.mappingPaths(
                classMirrors, file, classBlock, "RequestMapping")
            .orElseGet(() -> scanner.mappingPaths(file, classBlock, "RequestMapping")),
        JavacFrameworkAnnotationValues
            .requestMappingHttpMethods(classMirrors, file, classBlock)
            .orElseGet(() -> scanner.httpMethods(file, classBlock, "RequestMapping")),
        routeAbstention(file.typeName(), outcome.mirrorUnattributed()));
  }

  /**
   * The route-values abstention for one unprovable conflict: the
   * code is visibility-only (the route certainty ladder is
   * untouched), and the member identity follows the block — the TYPE
   * for class blocks, {@code owner#method(arity)} for method blocks.
   */
  static JavacAbstentionEvidence routeAbstention(
      String member, boolean unattributable) {
    return unattributable
        ? new JavacAbstentionEvidence(
            "route_values_mirror_unattributed", member, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** The first-present merge (the producerQualifiers precedent). */
  static JavacAbstentionEvidence firstPresent(
      JavacAbstentionEvidence first, JavacAbstentionEvidence second) {
    return first.present() ? first : second;
  }

  /**
   * The wildcard-aware firstPresent (CodeRabbit round 4 on PR #329):
   * keeps the first-present winner, but when BOTH entries carry the
   * SAME per-kind wildcard marker the other entry's reason snapshot is
   * UNIONED into the winner's diagnostics — the per-arm reasons are
   * per-adjudication facts (each arm's entry-gate scan names its own
   * simple name), and the slot merge must not drop them (the
   * visibility law). Entries with different codes (mirror vs wildcard,
   * or different marker kinds) keep the plain firstPresent behavior —
   * the mirror evidence's diagnostics are always empty and the
   * vocabularies never mix; the mirror-first precedence inside each
   * arm is unchanged.
   */
  static JavacAbstentionEvidence firstPresentMerged(
      JavacAbstentionEvidence first, JavacAbstentionEvidence second) {
    JavacAbstentionEvidence winner = firstPresent(first, second);
    if (!first.present() || !second.present()
        || !first.code().equals(second.code())) {
      return winner;
    }
    JavacAbstentionEvidence other = winner == first ? second : first;
    List<String> merged = new ArrayList<>(winner.indexDiagnostics());
    for (String reason : other.indexDiagnostics()) {
      if (!merged.contains(reason)) {
        merged.add(reason);
      }
    }
    if (merged.size() == winner.indexDiagnostics().size()) {
      return winner;
    }
    return new JavacAbstentionEvidence(
        winner.code(), winner.member(), merged);
  }

  /**
   * The ladder channel's argument selection (#316, the T-1 tier of
   * #264): the seam's PROVEN wildcard-bound arguments when the
   * single-type-import arm (this tier's only PROVEN path) proves the
   * binding, else the canonical occurrence arguments.
   */
  private static List<String> trustedOrDefault(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      List<String> canonicalArguments,
      SourceMetadataScannerState.MethodInfo method) {
    List<String> trusted = AnnotationSurfaceWildcard.ladderTrustedArguments(
        row, scanner, file, owner, rawBlock, method);
    return trusted != null ? trusted : canonicalArguments;
  }

  /**
   * The method-block identity, derived from the SAME ownerTypeFor
   * value the mirror lookup used (plan review round 3, finding 2).
   */
  static String methodIdentity(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    return JavacAbstentionEvidence.memberIdentity(
        scanner.ownerTypeFor(file, method), method.name(),
        JavacFrameworkAnnotations.parameterArity(method.parameters()));
  }

  /** The Spring class+method headers/params merge, flag-first. */
  static ValuesArm springClassMethodValues(
      ValuesQuestion question, String attribute) {
    SourceMetadataScanner scanner = question.scanner();
    SourceMetadataScannerState.SourceFile file = question.file();
    SourceMetadataScannerState.MethodInfo method = question.method();
    if (question.framework() != AnalysisContext.Framework.SPRING_BOOT) {
      return new ValuesArm(List.of(),
          JavacAbstentionEvidence.NONE, JavacAbstentionEvidence.NONE);
    }
    String methodIdentity = methodIdentity(scanner, file, method);
    JavacFrameworkAnnotationValues.ValuesOutcome classOutcome =
        JavacFrameworkAnnotationValues.valuesOutcome(
            question.classMirrors(), file, question.classBlock(),
            "RequestMapping", attribute, true);
    List<String> classValues = classOutcome.value()
        .orElseGet(() -> scanner.values(
            file, question.classBlock(), "RequestMapping", attribute));
    JavacFrameworkAnnotationValues.ValuesOutcome methodOutcome =
        JavacFrameworkAnnotationValues.valuesOutcome(
            question.methodMirrors(), file, method.annotationBlock(),
            question.annotationName(), attribute, true);
    List<String> methodValues = methodOutcome.value()
        .orElseGet(() -> scanner.values(
            file, method.annotationBlock(), question.annotationName(), attribute));
    return new ValuesArm(
        scanner.mergeValues(classValues, methodValues),
        routeAbstention(file.typeName(), classOutcome.mirrorUnattributed()),
        routeAbstention(methodIdentity, methodOutcome.mirrorUnattributed()));
  }

  static MediaValues mediaValues(ValuesQuestion question, String attribute) {
    SourceMetadataScanner scanner = question.scanner();
    String classBlock = question.classBlock();
    String methodBlock = question.method().annotationBlock();
    String annotationName = question.annotationName();
    String classAnnotation = attribute.equals("consumes") ? "Consumes" : "Produces";
    String methodIdentity = methodIdentity(
        scanner, question.file(), question.method());
    List<String> classValues;
    List<String> methodValues;
    JavacFrameworkAnnotationValues.ValuesOutcome classOutcome;
    JavacFrameworkAnnotationValues.ValuesOutcome methodOutcome;
    // CodeRabbit round 2 (PR #263): the wildcard-ambiguity markers need
    // the rows; null on the Spring arm (which never consults them).
    AnnotationSurfaceRegistry.AnnotationSurfaceRow classRow = null;
    AnnotationSurfaceRegistry.AnnotationSurfaceRow methodRow = null;
    if (question.framework() == AnalysisContext.Framework.QUARKUS) {
      // #262 registry pilot: the media rows supply the canonical textual
      // parity sets (class block header form, method block body form)
      // and the canonical mirror set — both value channels row-filtered.
      classRow = AnnotationSurfaceRegistry.row(
          AnnotationSurfaceRegistry.Kind.ROUTE_MEDIA_CLASS, classAnnotation);
      methodRow = AnnotationSurfaceRegistry.row(
          AnnotationSurfaceRegistry.Kind.ROUTE_MEDIA_METHOD, classAnnotation);
      final List<String> classArgs = AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
          scanner, classRow, question.file(), question.file().typeName(), classBlock);
      final List<String> methodArgs = AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
          scanner, methodRow, question.file(),
          scanner.ownerTypeFor(question.file(), question.method()), methodBlock);
      classOutcome = JavacFrameworkAnnotationValues.valuesOutcome(
          question.classMirrors(), classAnnotation, null, classArgs,
          AnnotationSurfaceRegistry.canonicalSet(classRow));
      methodOutcome = JavacFrameworkAnnotationValues.valuesOutcome(
          question.methodMirrors(), classAnnotation, null, methodArgs,
          AnnotationSurfaceRegistry.canonicalSet(methodRow));
      final AnnotationSurfaceRegistry.AnnotationSurfaceRow cRow = classRow;
      final AnnotationSurfaceRegistry.AnnotationSurfaceRow mRow = methodRow;
      final String methodOwner = scanner.ownerTypeFor(question.file(), question.method());
      classValues = classOutcome.value()
          .orElseGet(() -> AnnotationSurfaceRegistry.mediaValuesFromArguments(
              // The ladder channel (#316, the T-1 tier of #264). The
              // class-header arm passes NO MethodInfo (the 2b
              // sentinel rule, PLAN-319 §2.2).
              trustedOrDefault(cRow, question.scanner(), question.file(),
                  question.file().typeName(), classBlock, classArgs, null)));
      methodValues = methodOutcome.value()
          .orElseGet(() -> AnnotationSurfaceRegistry.mediaValuesFromArguments(
              trustedOrDefault(mRow, question.scanner(), question.file(), methodOwner,
                  methodBlock, methodArgs, question.method())));
    } else {
      classOutcome = JavacFrameworkAnnotationValues.valuesOutcome(
          question.classMirrors(), question.file(), classBlock, "RequestMapping", attribute, true);
      methodOutcome = JavacFrameworkAnnotationValues.valuesOutcome(
          question.methodMirrors(), question.file(), methodBlock, annotationName, attribute, true);
      classValues = classOutcome.value()
          .map(SourceMetadataScanner::mediaValues)
          .orElseGet(() -> scanner.mediaValues(
              question.file(), classBlock, "RequestMapping", attribute));
      methodValues = methodOutcome.value()
          .map(SourceMetadataScanner::mediaValues)
          .orElseGet(() -> scanner.mediaValues(
              question.file(), methodBlock, annotationName, attribute));
    }
    // CodeRabbit CR-3 + the CR-round follow-up F2 (PR #216): the CLASS
    // marker follows the selected block (suppressed when the method's
    // non-empty values override); the METHOD marker's escape term now
    // SUPPRESSES the route (CR-R12, 5064164911) — the flag below — so
    // the abstention's method slot keeps only the mirror-unattributable
    // and wildcard terms.
    boolean methodSelected = !methodValues.isEmpty();
    // The wholesale escape decline at the media seam: a qualified
    // canonical media occurrence the canonical consult dropped
    // (certain on the degradation lane and for escapes OUTSIDE import
    // territory; an import-position escape is javac-grounded and the
    // consult admits) makes that block's values
    // unattributable — the METHOD arm suppresses the route at the
    // caller, and the CLASS arm suppresses too (both frameworks,
    // never the silent class-media inheritance into the selection
    // criteria); the class MARKER survives only for the
    // non-suppressing shapes. The probe masks
    // annotation arguments while the consult's parity set counts
    // value-nested occurrences — a value-nested dropped shape evades
    // the probe: miss-direction, the standing mask-divergence
    // residual. An authoritative mirror answer
    // suppresses the decline (the wildcard markers' rule): the mirror
    // folds escapes before parsing, so a resolved value is
    // attributable regardless of what the textual consult dropped.
    JavacAbstentionEvidence classEscape = escapeDeclinedMediaEvidence(
        scanner, question.file(), classBlock, classAnnotation, classRow,
        question.file().typeName(), classOutcome.value().isPresent());
    // The unified method-media decline (the out9 3/4 HIGH fix, the
    // design-reviewed predicate): single-sourced for both frameworks
    // with the four irreducible terms - the mirror answered
    // (methodOutcome, NOT the final list: a mirror can answer the
    // mapping while the attribute is absent), the textual supply
    // empty (a simple-occurrence-supplied media is partial-but-real:
    // no suppression, the standing mixed-supply residual), the escape
    // present, and a qualified canonical occurrence the consult
    // dropped. The occurrence probe reads the RAW block on BOTH arms
    // - both consults count value-nested occurrences (TextLayer09
    // masks only comments and literals; AnnotationSurfaceRegistry's
    // VALUES adapter and the Spring canonical chain both receipt
    // this) - closing the masked-probe evasion that published the
    // INHERITED class media on the value-nested shape.
    boolean methodEscapeDeclined = methodMediaEscapeDeclined(
        question, classAnnotation, methodRow,
        methodOutcome.value().isPresent(), methodValues.isEmpty());
    // The class-media escape decline (the out10 2/4 HIGH fix): the
    // same shape on the class block plus the method-supply conjunct
    // (the method arm's discipline, single-sourced in the named
    // predicate).
    boolean classEscapeDeclined = classMediaEscapeDeclined(
        question, classValues, classOutcome,
        methodValues.isEmpty(), classAnnotation, classRow);
    // CodeRabbit round 2 (PR #263): the wildcard-ambiguity markers on the
    // media arms (visibility-only; null rows on the Spring arm). The
    // LADDER channel (#316): the per-kind marker fires only on the
    // seam's UNPROVABLE verdict, the entry-gate abstention reasons
    // riding the evidence's diagnostics (the snapshot is consumed —
    // never the live scanner field — so the interleaved class/method
    // arms cannot clobber each other).
    JavacAbstentionEvidence classWildcard = classRow == null
        ? JavacAbstentionEvidence.NONE
        : classOutcome.value().isPresent()
            // CodeRabbit round 3: an authoritative mirror answer resolves
            // the wildcard binding correctly — no abstention.
            ? JavacAbstentionEvidence.NONE
            // The class-header arm passes NO MethodInfo (the 2b
            // sentinel rule, PLAN-319 §2.2).
            : AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
                classRow, question.scanner(), question.file(),
                question.file().typeName(),
                classBlock, question.file().typeName(), null);
    JavacAbstentionEvidence methodWildcard = methodRow == null
        ? JavacAbstentionEvidence.NONE
        : methodOutcome.value().isPresent()
            ? JavacAbstentionEvidence.NONE
            : AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
                methodRow, question.scanner(), question.file(),
                scanner.ownerTypeFor(question.file(), question.method()),
                methodBlock, methodIdentity, question.method());
    return new MediaValues(
        scanner.overrideValues(classValues, methodValues),
        methodSelected
            ? JavacAbstentionEvidence.NONE
            : FrameworkRouteValues.firstPresent(
                routeAbstention(question.file().typeName(),
                    classOutcome.mirrorUnattributed()),
                FrameworkRouteValues.firstPresent(classWildcard, classEscape)),
        FrameworkRouteValues.firstPresent(
            routeAbstention(methodIdentity, methodOutcome.mirrorUnattributed()),
            methodWildcard),
        methodEscapeDeclined,
        classEscapeDeclined);
  }

  /**
   * The class-media escape decline (the out10 2/4 HIGH fix): fires
   * when the class mirror stayed silent, the class's OWN media supply
   * is empty (NOT the method-merged list), and the file is
   * escape-blind (the degradation lane or escapes OUTSIDE import
   * territory; an import-position escape is javac-grounded and the
   * consult admits). BOTH arms add the method-supply conjunct (a
   * method-supplied override keeps the route - the effective media
   * comes from the method) and the qualified-canonical occurrence
   * probe: the Spring arm probes the RequestMapping occurrence, the
   * Quarkus arm the class block's own media annotation (the unified
   * method arm's RAW view). The scan seam consumes this flag on both
   * frameworks. The escape trigger is the import-territory view
   * (unicodeEscapeOutsideImports — an import-position escape is
   * javac-grounded and the consult admits) OR the unresolved
   * single-static root of the probe's canonical set (the open-world
   * class — same suppression on the scanner-backed lanes).
   * RESIDUAL: a
   * genuinely-absent attribute beside a
   * qualified occurrence suppresses too - the owner-gated value-less
   * restriction family.
   */
  private static boolean classMediaEscapeDeclined(
      ValuesQuestion question,
      List<String> classValues,
      JavacFrameworkAnnotationValues.ValuesOutcome classOutcome,
      boolean methodSupplyEmpty,
      String classAnnotation,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow classRow) {
    if (question.framework() == AnalysisContext.Framework.QUARKUS) {
      // The unified predicate, matching the Spring sibling: the
      // mirror-answered term, the class's OWN supply, the
      // method-supply conjunct, the escape blindness, and the class
      // block's qualified canonical media occurrence (the RAW view -
      // the unified method arm's own; value-nested class occurrences
      // now SUPPRESS on Quarkus instead of evading the masked
      // marker's probe).
      return classRow != null
          && methodSupplyEmpty
          && classValues.isEmpty()
          && !classOutcome.value().isPresent()
          && (MintArbitrationImportGuards.unicodeEscapeOutsideImports(
                  question.scanner(), question.file())
              || MintArbitration.canonicalSetRootUnresolved(
                  question.scanner(), question.file(),
                  AnnotationSurfaceRegistry.canonicalSet(classRow)))
          && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
              question.classBlock(), classAnnotation,
              AnnotationSurfaceRegistry.canonicalSet(classRow));
    }
    // The method-supply conjunct: when the method block supplies its
    // own media, the effective media comes from the method (the slot
    // merge discards the class abstention) and the class-media escape
    // decline must not suppress the route; suppression stays for the
    // method-supply-empty shapes.
    Set<String> springClassCanonical =
        SourceMetadataScanner.canonicalSpringAnnotationTypes("RequestMapping");
    return methodSupplyEmpty
        && classValues.isEmpty()
        && !classOutcome.value().isPresent()
        && (MintArbitrationImportGuards.unicodeEscapeOutsideImports(
                question.scanner(), question.file())
            || MintArbitration.canonicalSetRootUnresolved(
                question.scanner(), question.file(), springClassCanonical))
        && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            question.classBlock(), "RequestMapping", springClassCanonical);
  }

  /**
   * The unified method-media escape decline (CR-R12 + the out9 3/4
   * HIGH): fires when the mirror stayed silent, the textual supply is
   * empty, the file is escape-blind (the degradation lane or escapes
   * OUTSIDE import territory; an import-position escape is
   * javac-grounded and the consult admits), and the method block carries a
   * qualified canonical occurrence the consult dropped. The occurrence
   * probe reads the RAW block on both frameworks (both consults count
   * value-nested occurrences); the annotation and canonical set differ
   * per framework BY DESIGN - the Quarkus consult enumerates the MEDIA
   * annotation (Consumes/Produces via the registry row), the Spring
   * consult the MAPPING annotation (the media ride its attributes).
   * The CLASS arm stays on escapeDeclinedMediaEvidence (mark-only);
   * this helper's contract is suppression.
   */
  private static boolean methodMediaEscapeDeclined(
      ValuesQuestion question,
      String mediaAnnotation,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow methodRow,
      boolean mirrorAnswered,
      boolean methodSupplyEmpty) {
    if (mirrorAnswered || !methodSupplyEmpty) {
      return false;
    }
    Set<String> canonical =
        question.framework() == AnalysisContext.Framework.QUARKUS
            ? AnnotationSurfaceRegistry.canonicalSet(methodRow)
            : SourceMetadataScanner.canonicalSpringAnnotationTypes(
                question.annotationName());
    // The blindness trigger is the import-territory escape view OR the
    // unresolved single-static root of the probe's canonical set (the
    // open-world class — the scanner-backed supply dropped the
    // qualified spelling, so the method's true media are unprovable);
    // an import-position escape is javac-grounded and the consult
    // admits; the Spring branch of the unresolved term is inert (the
    // Spring route lanes self-suppress on the unresolved class before
    // the media arms run - the springUnresolvedRootRouteShapesSelf
    //Suppresses cell is the in-tree receipt), kept for the shared
    // predicate's shape.
    if (!MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            question.scanner(), question.file())
        && !MintArbitration.canonicalSetRootUnresolved(
            question.scanner(), question.file(), canonical)) {
      return false;
    }
    String methodBlock = question.method().annotationBlock();
    return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
        methodBlock,
        question.framework() == AnalysisContext.Framework.QUARKUS
            ? mediaAnnotation : question.annotationName(),
        canonical);
  }

  /**
   * The escape-declined qualified-canonical CLASS-media marker: the
   * canonical consult drops every qualified spelling on the
   * degradation lane and for escapes OUTSIDE import territory (an
   * import-position escape is javac-grounded and the consult
   * admits), so a qualified canonical occurrence with no
   * supplied value is a DROPPED value, never an absent one — the
   * class block's true media are unattributable and the existing
   * route-values abstention marks the built route — the marker
   * channel for the NON-suppressing shapes (mirror-answered,
   * method-supplied; the suppressing shapes never build the route).
   * The METHOD arm lives in methodMediaEscapeDeclined and the CLASS
   * arm in classMediaEscapeDeclined (both suppression, CR-R12) —
   * this helper serves the surviving marker shapes only. Rows are
   * non-null only on the Quarkus arm (the Spring class media ride
   * the RequestMapping attributes, classMediaEscapeDeclined's own
   * Spring probe).
   * The blindness trigger: the import-territory escape view OR the
   * unresolved single-static root of the row's canonical set (the
   * open-world class — the scanner-backed supply dropped the
   * qualified spelling, so the class's true media are unattributable
   * and the marker carries the abstention).
   * RESIDUAL: the masked probe is weaker than the raw consult on
   * value-nested class-block shapes — the marker evades and the
   * class's own partial media publish unmarked (miss-direction); the
   * method arm's raw probe closed its mirror of this residual.
   */
  private static JavacAbstentionEvidence escapeDeclinedMediaEvidence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String block,
      String name,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      String member,
      boolean mirrorAnswered) {
    if (row == null
        || mirrorAnswered
        || (!MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
            && !MintArbitration.canonicalSetRootUnresolved(
                scanner, file, AnnotationSurfaceRegistry.canonicalSet(row)))
        || !SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            SourceMetadataScanner.maskAnnotationArguments(block),
            name, AnnotationSurfaceRegistry.canonicalSet(row))) {
      return JavacAbstentionEvidence.NONE;
    }
    return routeAbstention(member, true);
  }
}
