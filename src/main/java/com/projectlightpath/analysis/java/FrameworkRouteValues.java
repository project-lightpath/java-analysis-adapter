package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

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
 * evidence (visibility-only: the route certainty ladder is untouched).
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
   * inheritance — its true values are unreadable).
   */
  record MediaValues(
      List<String> values,
      JavacAbstentionEvidence classAbstention,
      JavacAbstentionEvidence methodAbstention) {}

  /**
   * The RAW class annotation block (the fresh-eyes F1 fold,
   * PLAN-321 round-17): {@link SourceMetadataScannerState.SourceFile
   * #classAnnotationBlock()} returns the COMMENT-STRIPPED structural
   * prefix, so a Unicode escape inside a comment — javac translates
   * it BEFORE comment recognition and activates whatever follows —
   * is invisible to every block-level predicate, and the
   * comment-activated wrapper's argument enters the canonical
   * occurrence scan as a bare annotation. The ladder consults run
   * on THIS raw prefix instead: {@code stripComments} is
   * LENGTH-PRESERVING, so {@code typeDeclarationStart} is a valid
   * offset into the raw source and the range is identical. Only
   * the trust ladder and the ambiguity evidence see the raw text;
   * the canonical occurrence scan, the mirror consult, and the
   * gate keep the structural block (the #262 parity discipline —
   * the canonical scan strips comments internally, so the two
   * inputs are byte-identical anyway).
   */
  private static String rawClassBlock(
      SourceMetadataScannerState.SourceFile file) {
    return file.source().substring(0,
        Math.min(file.typeDeclarationStart(), file.source().length()));
  }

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
      String rawBlock = rawClassBlock(file);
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
          // fallback; the marker below fires on UNPROVABLE — and,
          // since the round-5 fold, on the PROVEN-with-nested-leak
          // decline (the wrapper's value is never the site's).
          // The round-17 F1 fold: the ladder consults take the RAW
          // block (the comment-escape visibility, rawClassBlock).
          outcome.value()
              .orElseGet(() -> AnnotationSurfaceRegistry.pathValuesFromArguments(
                  trustedOrDefault(pathRow, scanner, file, file.typeName(),
                      rawBlock, classPathArguments, null))),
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
                      pathRow, scanner, file, file.typeName(), rawBlock,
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
              // sentinel rule, PLAN-319 §2.2). The round-17
              // synthesis fold: the RAW class block (the F1
              // comment-escape visibility — a comment-activated
              // wrapper in the class header is invisible on the
              // structural block and its argument would leak into
              // the canonical scan; same defect class as the Path
              // row, rawClassBlock).
              trustedOrDefault(cRow, question.scanner(), question.file(),
                  question.file().typeName(),
                  rawClassBlock(question.file()), classArgs, null)));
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
    // non-empty values override); the METHOD marker is ALWAYS kept —
    // when the method's textual fallback is EMPTY under an unprovable
    // conflict, that contamination drove the class inheritance and the
    // method's true media values are unreadable (they may have
    // overridden). The two-slot merge in the caller decides precedence.
    boolean methodSelected = !methodValues.isEmpty();
    // CodeRabbit round 2 (PR #263): the wildcard-ambiguity markers on the
    // media arms (visibility-only; null rows on the Spring arm). The
    // LADDER channel (#316): the per-kind marker fires on the seam's
    // UNPROVABLE verdict — and, since the round-17 A9/A10 hoists, on
    // the ESCAPED decline under EVERY provenance (the comment-aware
    // sentinel or the in-literal second view suppressed the value);
    // the NESTED-wrapper decline keeps the round-5/round-10 shape
    // (WILDCARD-BOUND only; an explicit single-type-import PROVEN
    // carries no nested marker) — the entry-gate abstention reasons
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
            // sentinel rule, PLAN-319 §2.2). The round-17 synthesis
            // fold: the RAW class block (the F1 comment-escape
            // visibility, matching the trustedOrDefault arm above).
            : AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
                classRow, question.scanner(), question.file(),
                question.file().typeName(),
                rawClassBlock(question.file()), question.file().typeName(),
                null);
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
                classWildcard),
        FrameworkRouteValues.firstPresent(
            routeAbstention(methodIdentity, methodOutcome.mirrorUnattributed()),
            methodWildcard));
  }
}
