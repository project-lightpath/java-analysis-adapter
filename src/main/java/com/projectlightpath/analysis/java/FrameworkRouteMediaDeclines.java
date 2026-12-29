package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.util.List;
import java.util.Set;

/**
 * The route-MEDIA lane's consult-blindness gates (the PMD-forced
 * placement, relocating the three media-decline gates out of
 * {@code FrameworkRouteValues} — the FrameworkRoutePathDeclines
 * sibling's precedent; the relocations themselves are behavior-
 * identical, the per-root occurrence ties are the
 * slice's new behavior): the CLASS arm (suppression), the METHOD arm
 * (suppression), and the MARKER channel (the surviving
 * non-suppressing shapes).
 */
final class FrameworkRouteMediaDeclines {
  private FrameworkRouteMediaDeclines() {}

  /**
   * The Spring class-media canonical set, shared with the path-lane
   * sibling (FrameworkRoutePathDeclines owns the constant - one copy,
   * both gates; the method-media arm's Spring set varies by annotation
   * name and stays a per-call lookup).
   */
  private static final Set<String> SPRING_REQUEST_MAPPING_CANONICAL =
      FrameworkRoutePathDeclines.SPRING_REQUEST_MAPPING_CANONICAL;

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
   * javac-grounded and the consult admits) OR the per-root
   * occurrence tie — the unresolved single-static root of an
   * OCCURRING root's FQN (the open-world class — same suppression
   * on the scanner-backed lanes; a foreign root's blindness never
   * declines a block whose occurrences are all proven-root
   * spellings).
   * RESIDUAL: a
   * genuinely-absent attribute beside a
   * qualified occurrence suppresses too - the owner-gated value-less
   * restriction family.
   */
  static boolean classMediaEscapeDeclined(
      FrameworkRouteValues.ValuesQuestion question,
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
      // marker's probe). The canonical set is hoisted (consumed by
      // both the blindness term and the occurrence probe) and built
      // only after the cheap conjuncts pass.
      if (classRow == null || !methodSupplyEmpty
          || !classValues.isEmpty() || classOutcome.value().isPresent()) {
        return false;
      }
      Set<String> quarkusClassCanonical =
          AnnotationSurfaceRegistry.canonicalSet(classRow);
      if (MintArbitrationImportGuards.unicodeEscapeOutsideImports(
              question.scanner(), question.file())) {
        return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            question.classBlock(), classAnnotation, quarkusClassCanonical);
      }
      return MintArbitration.occurrenceRootUnresolved(
          question.scanner(), question.file(),
          question.classBlock(), classAnnotation, quarkusClassCanonical);
    }
    // The method-supply conjunct: when the method block supplies its
    // own media, the effective media comes from the method (the slot
    // merge discards the class abstention) and the class-media escape
    // decline must not suppress the route; suppression stays for the
    // method-supply-empty shapes. The Spring branch of the
    // unresolved-root term is inert for the same reason the method
    // lane's is (the Spring route shapes self-suppress upstream - the
    // WildcardBindingSkeletonTest cell
    // springUnresolvedRootRouteShapesSelfSuppress is the in-tree
    // receipt).
    if (!methodSupplyEmpty || !classValues.isEmpty()
        || classOutcome.value().isPresent()) {
      return false;
    }
    if (MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            question.scanner(), question.file())) {
      return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
          question.classBlock(), "RequestMapping",
          SPRING_REQUEST_MAPPING_CANONICAL);
    }
    return MintArbitration.occurrenceRootUnresolved(
        question.scanner(), question.file(),
        question.classBlock(), "RequestMapping",
        SPRING_REQUEST_MAPPING_CANONICAL);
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
  static boolean methodMediaEscapeDeclined(
      FrameworkRouteValues.ValuesQuestion question,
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
    String methodBlock = question.method().annotationBlock();
    String probeName = question.framework() == AnalysisContext.Framework.QUARKUS
        ? mediaAnnotation : question.annotationName();
    // The blindness trigger is the import-territory escape view (the
    // blanket arm; the tie never runs beside it) OR the per-root
    // occurrence tie — the unresolved single-static root of an
    // OCCURRING root's FQN (the open-world class — the scanner-backed
    // supply dropped the qualified spelling, so the method's true
    // media are unprovable; a javax blindness never declines a
    // jakarta-only block); an import-position escape is javac-grounded
    // and the consult admits; the Spring branch of the unresolved
    // term is inert (the Spring route lanes self-suppress on the
    // unresolved class before the media arms run - the
    // WildcardBindingSkeletonTest cell
    // springUnresolvedRootRouteShapesSelfSuppress is the in-tree
    // receipt), kept for the shared predicate's shape.
    if (MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            question.scanner(), question.file())) {
      return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
          methodBlock, probeName, canonical);
    }
    return MintArbitration.occurrenceRootUnresolved(
        question.scanner(), question.file(), methodBlock, probeName,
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
   * per-root occurrence tie — the unresolved single-static root of
   * an OCCURRING root's FQN (the open-world class — the
   * scanner-backed supply dropped the qualified spelling, so the
   * class's true media are unattributable and the marker carries the
   * abstention; a foreign root's blindness never marks a
   * proven-root block).
   * RESIDUAL: the masked probe is weaker than the raw consult on
   * value-nested class-block shapes — the marker evades and the
   * class's own partial media publish unmarked (miss-direction); the
   * method arm's raw probe closed its mirror of this residual.
   */
  static JavacAbstentionEvidence escapeDeclinedMediaEvidence(
      SourceMetadataScanner scanner,
      SourceFile file,
      String block,
      String name,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      String member,
      boolean mirrorAnswered) {
    if (row == null || mirrorAnswered) {
      return JavacAbstentionEvidence.NONE;
    }
    // The canonical set is hoisted: both the unresolved-root term and
    // the occurrence probe read one set - a future edit to one call
    // site but not the other cannot desynchronize the two views. The
    // unresolved arm is the per-root occurrence tie (a javax blindness
    // never marks a jakarta-only block); the escape arm keeps the
    // full-set probe (the blanket over-decline).
    Set<String> canonical = AnnotationSurfaceRegistry.canonicalSet(row);
    String maskedBlock = SourceMetadataScanner.maskAnnotationArguments(block);
    boolean declined = MintArbitrationImportGuards
            .unicodeEscapeOutsideImports(scanner, file)
        ? SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            maskedBlock, name, canonical)
        : MintArbitration.occurrenceRootUnresolved(
            scanner, file, maskedBlock, name, canonical);
    if (!declined) {
      return JavacAbstentionEvidence.NONE;
    }
    return FrameworkRouteValues.routeAbstention(member, true);
  }
}
