package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * The repository lane's consult folds — the family-4 composition of
 * {@link EscapeResolutionConsult}'s generic decoded predicates. A
 * separate class by the lint budget's demand (the GodClass WMC gate):
 * the generic predicates stay in the consult, the lane's arm-parity
 * folds live here, and the layer keeps thin one-line call sites.
 */
final class RepositoryEscapeResolution {

  private RepositoryEscapeResolution() {}

  /**
   * The requesting file's escape-blindness term (family 4's closure
   * rule): the facts-gated blindness stands UNLESS the mirror lifted
   * the file AND the member correspondence holds — the SAME term the
   * abstention reach and the admission's same-package arm ride (the
   * arm-parity drift rule, one predicate two consumers).
   */
  static boolean requestingEscapeBlind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
        && !(EscapeResolutionConsult.blindnessLifted(scanner, file)
            && EscapeMemberCorrespondence.memberCorrespondenceHoldsMemoized(
                scanner, file));
  }

  /**
   * The own-requesting decline: the facts-gated blindness stands
   * UNLESS the mirror lifted the file AND no decoded same-file
   * namesake exists (none — the admit proceeds; a decoded namesake —
   * the PROVEN shadow declines).
   */
  static boolean ownRequestingDecline(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    return MintArbitrationImportGuards.unicodeEscapeOutsideImports(scanner, file)
        && !(EscapeResolutionConsult.blindnessLifted(scanner, file)
            && !EscapeDecodedNamesakes.decodedFileDeclaresTypeNamed(
                    scanner, file, null, simpleName));
  }

  /**
   * The occurrence veto's decoded Query-namesake fold: the consult's
   * SHARED fold verbatim (one fold, both consults — the extracted
   * RepositoryLane copy had drifted: its javadoc claimed
   * inert-on-unlifted while the inherited arm could fail closed, and
   * it lacked the shared fold's unlifted-sibling fail-close). All
   * guards, precedence, and probes live in the consult.
   */
  static boolean decodedQueryNamesakeShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String simpleName,
      boolean suppressCrossFileNamesakeTerms) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        simpleName + ":" + (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + suppressCrossFileNamesakeTerms,
        "queryNamesakeShadow",
        () -> EscapeResolutionConsult.decodedShadowOrBlindSibling(
            scanner, file, ownerTypeName, simpleName,
            suppressCrossFileNamesakeTerms));
  }

  /**
   * The same-package namesake shadow: a visible namesake, or a
   * sibling whose escape lane decides — an UNLIFTED escape-bearing
   * sibling keeps the raw decline; a LIFTED sibling's decoded
   * top-level view carries the namesake (or its absence — the
   * benign-escape admit resumes). Per-deciding-file; PACKAGE-WIDE by
   * design.
   */
  static boolean samePackageQueryShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    // The per-sibling fold hoisted: the package-wide decoded probe
    // (decodedSamePackageNamesake) does not depend on WHICH sibling
    // invokes it — one call under the requesting file's memo key
    // (the per-sibling invocation was O(n^2) in package size; the
    // per-sibling terms left in the stream are the cheap raw ones).
    // The CHEAP raw stream runs FIRST — the package-wide decoded
    // probe (memoized per (scanner, file, name) under the fileScoped
    // key) computes only when the raw terms all miss.
    boolean rawShadow =
        scanner.files().stream()
            .filter(c -> c.packageName().equals(file.packageName()))
            .filter(c -> !c.typeName().equals(file.typeName()))
            .anyMatch(c -> c.simpleTypeName().equals(simpleName)
                || (MintArbitrationImportGuards.unicodeEscapePresent(scanner, c)
                    && !EscapeResolutionConsult.blindnessLifted(scanner, c)));
    if (rawShadow) {
      return true;
    }
    return EscapeDecodedNamesakes.decodedSamePackageNamesake(
        scanner, file, simpleName);
  }

  /**
   * An UNLIFTED escape-bearing same-package sibling keeps the reach
   * term open (the per-deciding-file closure).
   */
  static boolean unliftedEscapeSiblingPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return scanner.files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .filter(candidate -> !candidate.typeName().equals(file.typeName()))
        .anyMatch(candidate -> MintArbitrationImportGuards
            .unicodeEscapePresent(scanner, candidate)
            && !EscapeResolutionConsult.blindnessLifted(scanner, candidate));
  }

  /**
   * TRUE when some same-package sibling carries a raw eligible
   * escape (lifted or not — the VETO lane opens for lifted siblings
   * too: their decoded views are exactly what the veto serves).
   */
  static boolean escapeSiblingPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return scanner.files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .filter(candidate -> !candidate.typeName().equals(file.typeName()))
        .anyMatch(candidate -> MintArbitrationImportGuards
            .unicodeEscapePresent(scanner, candidate));
  }

  /** An UNLIFTED escape-bearing file keeps its reach term open. */
  static boolean unliftedEscapePresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
        && !EscapeResolutionConsult.blindnessLifted(scanner, file);
  }

  /**
   * One extended interface's Query-shadow decision (the per-deciding-
   * file fold): an UNLIFTED escape-bearing super file keeps the raw
   * fail-close; a LIFTED one resolves through the decoded member view
   * (an escaped Query member type PROVES the inherited shadow; none —
   * this super file does not decline); an escape-free super keeps the
   * raw scan's answer.
   */
  static boolean superFileQueryShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superFile,
      String superType, boolean rawShadow) {
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, superFile)) {
      if (!EscapeResolutionConsult.blindnessLifted(scanner, superFile)) {
        return true;
      }
      // MEMBER-ONLY scope (the consult's shared helper): a TOP-LEVEL
      // type named Query in the super's file is NOT inherited into
      // the requesting unit — only the supertype's own member types
      // shadow via inheritance (JLS 6.4.1/8.1.5).
      return EscapeInheritedNamesakes.decodedMemberNamesakeOf(
          scanner, superFile, superType, "Query");
    }
    return rawShadow;
  }

  /**
   * The decoded occurrence arm of the @Query admission: the matched
   * mirror member's rendered annotations carry one of the canonical
   * names — the escape-spelled annotation shape the raw probes
   * cannot see (the layer's own fabrication guard). Ambiguity
   * returns FALSE here and the abstention carries through the
   * reach's correspondence conjunct (never a DEFINITE default
   * backing over an unprovable surface).
   */
  static boolean decodedOccurrenceAnnotated(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName,
      java.util.Set<String> canonicalNames) {
    if (!EscapeResolutionConsult.blindnessLifted(scanner, file)) {
      return false;
    }
    java.util.Optional<List<String>> annotations =
        EscapeMemberCorrespondence.decodedMemberAnnotationNames(
            scanner, file, ownerTypeName, memberName);
    if (annotations.isEmpty()) {
      return false;
    }
    return annotations.get().stream().anyMatch(canonicalNames::contains);
  }

  /**
   * Matches only the canonical Spring Data query annotation, not
   * lookalikes — the @Query admission decision (the lint budget's
   * move out of the layer; the layer keeps a thin delegate for the
   * established call seam). The RETAINED-SET first arm: a ghost
   * occurrence never admits, and the decoded bare-namesake veto
   * blanks only the BARE occurrence (a retained QUALIFIED canonical
   * occurrence stands on its own).
   */
  static boolean queryAnnotated(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String owner = SourceMetadataScannerTextLayer16.typeContaining(
        file, SourceMetadataScannerTextLayer02.declarationStart(
            file, method.start()));
    // The member-anchored walker (r5092670712): the
    // qualified ghost guard's member lane turns ON for the
    // repository retained walk — a comment-ghost qualified canonical
    // @Query is blanked at the walker (the member-anchored form the
    // lane already had; the member-less form left the lane off).
    java.util.List<SourceMetadataScannerState.AnnotationOccurrence> retained =
        SourceMetadataScannerTextLayer12.canonicalAnnotationOccurrences(
            scanner, new SourceMetadataScannerTextLayer12.OccurrenceQuery(
                InheritedShadowScope.BODY, file, owner,
                method.annotationBlock(), "Query",
                SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS,
                false, method.name(), "method"));
    if (!retained.isEmpty()) {
      return retainedFirstArmAdmits(
          scanner, file, method, owner, retained);
    }
    // The explicit-import-present term: the decoded occurrence arm
    // runs when the bare spelling is absent OR bound through an
    // explicit import — a foreign single-type import must not block
    // the mirror's view of an escape-spelled CANONICAL annotation on
    // the same method (the mirror's absence declines below; the
    // ladder's no-import arms govern the importedTypes-empty case).
    boolean explicitImportPresent =
        !scanner.importedTypes("Query", file).isEmpty();
    if (!bareQuerySpelling(method.annotationBlock())
        || explicitImportPresent) {
      // The consult's decoded occurrence arm: an escape-spelled
      // @Query the raw probes cannot see resolves through the
      // mirror's rendered annotation names (the :139-146 fabrication
      // shape) — the matched member's canonical Spring Query
      // annotation admits; a decoded LOCAL Query or none keeps the
      // plain path. The SAME escape gate as the sibling veto arm: on
      // an escape-free package the raw probes answer and the decoded
      // admit stays inert. An overloaded member's ambiguous
      // annotation assignment FAILS the reach's correspondence —
      // the abstention carries (the plain path never mints over an
      // unassignable annotation).
      boolean decodedAdmits = scanner.queryEscapePresentSomewhere(file)
          && decodedOccurrenceAnnotated(scanner, file, owner,
              method.name(),
              SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS);
      if (!decodedAdmits
          && queryOccurrenceUnbacked(scanner, file, method, owner)) {
        // the mixed rule at the decoded arm's decline: a
        // ghost-gated decline that coexists with a PARSE-BACKED
        // occurrence keeps the ABSTENTION, never a plain-CRUD
        // DEFINITE — the ghost-qualified shape the member-anchored
        // walker newly blanks lands here.
        recordMixedDecline(scanner, file, method, owner);
      }
      return decodedAdmits;
    }
    // The sentinel-decline: a FOLDED malformed import's shadowing name
    // is unrecoverable, so the bare @Query's binding is unprovable —
    // per-file, never scan-global. The raw lane: a coverage-failed
    // unit's sentinel is invisible to the covered-facts gate, so the
    // raw index is consulted when the covered list is absent.
    if (SourceMetadataScannerFileExtracts.importSentinelPresent(file)
        || rawIndexSentinelPresent(file)) {
      return false;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    if (declaresQueryType(masked)) {
      return false;
    }
    if (bareLadderDeclines(scanner, file, masked)) {
      return false;
    }
    return wildcardTailAdmits(scanner, file, method, owner, masked);
  }

  /**
   * The arm-parity abstention identities: a LIFTED,
   * correspondence-matched file whose reach is CLOSED still keeps the
   * abstention for a bare {@code @Query} spelling the admission
   * declined through the veto's UNPROVABLE class — a DEFINITE
   * plain-CRUD default over the declined binding fabricates. The
   * recorded names carry the firing conditions by construction (the
   * recording sits at the veto's own gate, and at the ghost gate for
   * the MIXED shape — a parse-backed occurrence beside an unexplained
   * raw one); PROVEN namesake declines never record (their plain-CRUD
   * DEFINITE is the javac-truth downstream), and pure-ghost declines
   * never record (javac sees no annotation — the plain-CRUD backing
   * is correct).
   */
  static java.util.Set<String> unprovablyDeclinedQueryIdentities(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    java.util.Set<String> recorded =
        scanner.unprovablyDeclinedQueryMethodNames(file);
    if (recorded.isEmpty()) {
      return java.util.Set.of();
    }
    java.util.Set<String> guaranteedNames =
        scanner.springRepositoryMethods(file).stream()
            .filter(method -> method.guaranteed())
            .map(method -> method.name())
            .collect(java.util.stream.Collectors.toCollection(
                java.util.LinkedHashSet::new));
    java.util.Set<String> result = new java.util.LinkedHashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScannerTextLayer13.methods(file)) {
      if (!SourceMetadataScannerTextLayer16.typeContaining(
              file, SourceMetadataScannerTextLayer02
                  .declarationStart(file, method.start()))
              .equals(file.typeName())
          || !SourceMetadataScannerFrameworkLayer00
              .abstractInstanceRepositoryMethod(method)
          || !recorded.contains(method.name())) {
        continue;
      }
      int parameterCount = SourceMetadataScannerTextLayer20
          .parameters(method.parameters()).size();
      result.add(scanner.repositoryMethodSignature(file, method));
      if (guaranteedNames.contains(method.name())
          && SourceMetadataScannerState
              .springDataContractMethodArities(method.name())
              .contains(parameterCount)) {
        result.add(method.name());
      }
    }
    return result;
  }

  /**
   * The retained-set first arm: the ghost guard (an unbacked raw
   * occurrence never admits) then the decoded bare-namesake veto —
   * TRUE iff a retained occurrence survives (a QUALIFIED canonical
   * occurrence survives a bare namesake's veto).
   */
  private static boolean retainedFirstArmAdmits(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String owner,
      java.util.List<SourceMetadataScannerState.AnnotationOccurrence> retained) {
    // the lift is EARNED — a raw
    // @Query occurrence with no javac-parsed backing (escape-formed
    // comment text) never admits; a live occurrence is
    // parse-backed and stands.
    // The mixed shape's arm-parity record: a ghost-gated decline that
    // coexists with a PARSE-BACKED occurrence (a real @Query beside an
    // unexplained raw one) is NOT javac-non-annotated — the real
    // annotation binds, so a plain-CRUD DEFINITE default would
    // fabricate; the abstention arms. Pure-ghost declines (parsed
    // count zero) keep the plain-CRUD downstream — javac sees no
    // annotation there.
    if (queryOccurrenceUnbacked(scanner, file, method, owner)) {
      recordMixedDecline(scanner, file, method, owner);
      return false;
    }
    // The consult's decoded-shadow veto: an escape-spelled
    // same-CU/enclosing member, same-package top-level, or
    // inherited-member Query namesake the raw occurrence walk
    // cannot see OWNS the visible spelling — the admission declines
    // as a PROVEN namesake shadow (the visible-namesake path's own
    // downstream: the plain CRUD backing, no escape marker).
    // The veto blanks ONLY the BARE occurrence (the K196/K222
    // per-occurrence discipline: never a whole-window veto).
    // FAIL-CLOSED on unlifted files (the shared fold's blind-
    // sibling terms), never inert. IMPORT PRECEDENCE (JLS 6.4.1):
    // when a canonical single-type Query import binds the bare
    // spelling, the cross-file same-package family terms are inert —
    // the import outranks any same-package type in another
    // compilation unit; the same-CU and inherited-member terms stay
    // (those member types DO shadow single-type imports).
    if (scanner.queryEscapePresentSomewhere(file)
        && bareQuerySpelling(method.annotationBlock())
        && decodedQueryNamesakeShadow(
              scanner, file, owner, "Query",
              canonicalQueryImportBound(scanner, file))) {
      boolean qualifiedSurvivor = retained.stream()
          .anyMatch(occurrence -> !SourceMetadataScanner
              .annotationType(occurrence.source()).equals("Query"));
      // The arm-parity record: a bare spelling declined by the veto's
      // UNPROVABLE class (no decoded PROVEN namesake — the raw
      // fail-closes, e.g. the file-scoped parent term) keeps its
      // ABSTENTION downstream; recording at the firing point means the
      // abstention set never re-derives this method's firing
      // conditions. A PROVEN namesake decline is NOT recorded (its
      // plain-CRUD DEFINITE is javac-truth); a surviving qualified
      // occurrence is not declined at all.
      if (!qualifiedSurvivor
          && !decodedProvenQueryNamesakeShadow(
              scanner, file, owner,
              canonicalQueryImportBound(scanner, file))) {
        ((SourceMetadataScanner) scanner)
            .recordUnprovablyDeclinedQuery(file, method.name());
      }
      return qualifiedSurvivor;
    }
    return true;
  }

  /**
   * TRUE when the veto's decline was a DECODED PROVEN namesake — the
   * fold's javac-truth shadow terms ONLY (the same-CU/enclosing
   * member, the inherited member, and the NON-suppressed same-package
   * top-level, each under the SAME import-precedence suppression the
   * veto rides): such a decline's plain-CRUD DEFINITE downstream is
   * javac-truth (the visible-namesake parents' observable). A veto
   * decline WITHOUT a proven term is the UNPROVABLE class (the raw
   * fail-closes: the file-scoped parent-spelling term, the unlifted
   * guards) — its binding is unproven and the abstention stands (the
   * arm-parity rule).
   */
  static boolean decodedProvenQueryNamesakeShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, boolean suppressCrossFileNamesakeTerms) {
    return MintArbitrationImportGuards.fileScoped(
        scanner, file,
        (ownerTypeName == null ? "" : ownerTypeName)
            + ":" + suppressCrossFileNamesakeTerms,
        "queryProvenNamesakeShadow",
        () -> EscapeDecodedNamesakes.decodedFileDeclaresTypeNamed(
                scanner, file, ownerTypeName, "Query")
            || EscapeInheritedNamesakes.decodedInheritedNamesake(
                scanner, file, ownerTypeName, "Query")
            || (!suppressCrossFileNamesakeTerms
                && EscapeDecodedNamesakes.decodedSamePackageNamesake(
                    scanner, file, "Query")));
  }

  /**
   * TRUE when a CANONICAL single-type Query import binds the bare
   * spelling — the JLS 6.4.1 precedence the veto's cross-file
   * suppression rides. A pure function of the file (the memo key
   * stays deterministic under it).
   */
  static boolean canonicalQueryImportBound(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return scanner.importedTypes("Query", file).stream()
        .anyMatch(SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS
            ::contains);
  }

  /**
   * The bare-spelling shadow ladder between the sentinel gate and
   * the wildcard tail: the same-package arm (an escape-blind sibling
   * can hide a Query declaration the raw simpleTypeName comparison
   * never sees, JLS 3.3 — PACKAGE-WIDE by design, the over-decline
   * direction), the inherited member type, the own-requesting
   * fail-close, and the single-static binding lane.
   */
  private static boolean bareLadderDeclines(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked) {
    // The REQUESTING file rides the FACTS-GATED blindness (the
    // arm-parity drift rule: the abstention reach and this admission
    // consult the same view — an import-position escape is
    // javac-grounded and blinds neither), excluded from the sibling
    // scan; its own Query declaration is already declined by the
    // declaresQueryType arm.
    boolean samePackageQuery =
        requestingEscapeBlind(scanner, file)
            || samePackageQueryShadow(scanner, file, "Query");
    if (samePackageQuery) {
      return true;
    }
    if (scanner.inheritedQueryMemberType(file)) {
      return true;
    }
    // An escape-blind requesting file declines the wildcard
    // admission below: its escape-spelled imports and declarations are
    // invisible to the shadow checks above, so admitting could mint a
    // shadowed bare @Query as the canonical Spring Data annotation (a
    // false DEFINITE). The blindness is FACTS-GATED (the arm-parity
    // drift rule: the admission's own view must not diverge from the
    // abstention's, or a declined spelling would lose its abstention
    // and mint a DEFINITE default). Runtime-redundant with the
    // same-package arm when the requesting file's own escape opened
    // the gate — NOT redundant when only a sibling's escape did:
    // kept as a DELIBERATE independent guard.
    if (ownRequestingDecline(scanner, file, "Query")) {
      return true;
    }
    // A single-static import of a member annotation named Query binds
    // the bare spelling ABOVE the on-demand import (JLS 6.4.1) -
    // importedTypes cannot see static imports, so without this
    // consult the wildcard admit would treat the foreign member
    // annotation as Spring's (a false query classification). The
    // consult is the BINDING-lane form (a member FIELD named Query
    // never binds the type context, JLS 6.5.2 - the field-only
    // control); the fileScoped memo wraps the per-method call.
    return MintArbitrationImportGuards.fileScoped(
        scanner, file, "Query", "staticQueryShadow",
        () -> MintArbitration.staticImportShadowsSimpleName(
            scanner, file, "Query"));
  }

  /**
   * The wildcard TAIL admit: the canonical on-demand supply — the
   * ghost guard applies here too (an unbacked raw occurrence never
   * admits).
   */
  private static boolean wildcardTailAdmits(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String owner,
      String masked) {
    for (String canonical
        : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS) {
      String packageName = canonical.substring(0, canonical.lastIndexOf('.'));
      if (queryPackageImported(packageName, masked, file)) {
        boolean unbacked = queryOccurrenceUnbacked(scanner, file, method, owner);
        if (unbacked) {
          // the mixed rule at the wildcard tail's ghost gate: the
          // widened count newly declines mixed shapes here —
          // the record keeps the ABSTENTION, never a plain-CRUD
          // DEFINITE over a live binding beside the ghost.
          recordMixedDecline(scanner, file, method, owner);
        }
        return !unbacked;
      }
    }
    return false;
  }

  /**
   * TRUE when the requesting
   * file's facts-gated escape lane is open and the method's raw
   * @Query occurrences have no javac-parsed backing (escape-formed
   * comment text) — the ghost guard, member-anchored on the site's
   * OWN owner and METHOD kind (the kind/owner anchor: a ghost never
   * borrows another owner's or another kind's member). The count is
   * the count correspondence (r5092670701, applied to the
   * r5092670712 shape): EVERY
   * occurrence whose simple name is Query counts, bare AND
   * qualified, any qualifier — a live foreign qualified
   * @other.Query consumes its own parsed annotation, so a comment
   * ghost's qualified canonical spelling has no counterpart left
   * (the simple-name-only raw filter that excluded the foreign live
   * occurrence was the defect), and a method whose only @Query is
   * the qualified canonical occurrence stays parse-backed (the
   * over-decline guard the widened count inherits). A ZERO raw
   * count is never unbacked (nothing to guard; the retained arm
   * and the wildcard tail pass raw >= 1 by construction — the
   * bare/retained gates precede — and the decoded arm's new call
   * site no-ops on zero: a method whose only annotation is
   * raw-invisible has no ghost to guard, so the mirror-provable
   * binding flows to the plain path — pinned by
   * escapeSpelledLocalQueryWithNoRawSpellingKeepsPlainCrud). Fires
   * only on the escape lane; escape-free
   * files (no ghosts possible) never consult it. On an UNLIFTED
   * file the guard declines (the inverted-wiring direction: a ghost
   * guard never admits over a file the mirror cannot prove — the
   * deliberate degradation-lane change the consult's class javadoc
   * receipts).
   */
  static boolean queryOccurrenceUnbacked(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String owner) {
    if (!MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, file)) {
      return false;
    }
    int rawCount = (int) SourceMetadataScannerTextLayer09
        .annotationOccurrences(method.annotationBlock(), "Query").stream()
        .filter(occurrence -> EscapeDecodedNamesakes.canonicalSimpleNameOf(
                SourceMetadataScanner.annotationType(occurrence.source()))
            .equals("Query"))
        .count();
    if (rawCount == 0) {
      return false;
    }
    // The BINDING-FAMILY scope (r5093519871): when a PROVEN decoded
    // namesake owns the bare binding (the veto's javac-truth shadow
    // terms under the same import-precedence suppression), the bare
    // ghost's counterpart is the SIMPLE-NAME family (the namesake's
    // annotation IS the counterpart — the both-spellings cell's
    // live bare bound to the same-CU local namesake); otherwise the
    // bare name, if live, binds an annotation from the accepted
    // canonical set, and a foreign same-simple entry (the
    // escape-spelled other.Quer\\u0079) is NOT its counterpart.
    java.util.Set<String> family =
        decodedProvenQueryNamesakeShadow(
            scanner, file, owner, canonicalQueryImportBound(scanner, file))
        ? null
        : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS;
    return !EscapeMemberCorrespondence
        .parsedAnnotationBacksOccurrenceMemoized(
            scanner, file, owner, method.name(), "method", family,
            "Query", rawCount);
  }

  /**
   * The mixed-rule record (the arm-parity rule): a ghost-gated
   * decline that coexists with a
   * PARSE-BACKED occurrence — a live same-simple parsed annotation
   * on the method — is NOT javac-non-annotated, so a plain-CRUD
   * DEFINITE default would fabricate; the ABSTENTION arms. The
   * conservative subclass: a
   * FOREIGN live annotation (@other.Query — javac sees no Spring
   * annotation, plain CRUD would be javac-truth) also records — the
   * finding's own prescribed expectation, decline-direction.
   * Pure-ghost declines (parsed count zero) never record — javac
   * sees no annotation there and the plain-CRUD backing is correct.
   * Shared by the retained arm's ghost gate, the wildcard tail's,
   * and the decoded arm's decline.
   */
  private static void recordMixedDecline(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String owner) {
    if (EscapeMemberCorrespondence.parsedAnnotationCountOnMember(
            scanner, file, owner, "method", method.name(), "Query") >= 1) {
      scanner.recordUnprovablyDeclinedQuery(file, method.name());
    }
  }

  /** Checks for a bare @Query spelling (not a qualified or lookalike name). */
  // The gate rides the shared occurrence matcher — the spaced bare
  // spelling (`@ Query`) is token separation and admits exactly like the
  // compact one, while a QUALIFIED spelling (`@demo.Query`, spaced or
  // not) matches as a full name and never equals the bare key.
  static boolean bareQuerySpelling(String block) {
    return SourceMetadataScannerTextLayer09
        .annotationOccurrences(block, "Query").stream()
        .anyMatch(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals("Query"));
  }

  /** A sentinel in the RAW index imports (the incomplete-coverage
   *  lane's sentinel gate; false when the index is unused). */
  private static boolean rawIndexSentinelPresent(
      SourceMetadataScannerState.SourceFile file) {
    List<PermitsAstIndex.ImportFact> raw =
        SourceMetadataScannerFileExtracts.uncoveredIndexImports(file);
    return raw != null && raw.stream()
        .anyMatch(PermitsAstIndex.ImportFact::errorSentinel);
  }

  /**
   * Facts-first: the canonical on-demand membership reads the
   * ImportFacts (whitespace spellings exact); the masked-contains
   * probe stays the degradation lane, byte-identical.
   */
  private static boolean queryPackageImported(
      String packageName, String masked, SourceMetadataScannerState.SourceFile file) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // The incomplete-coverage union: the raw index keeps the folded
      // on-demand admits the textual contains cannot see.
      List<PermitsAstIndex.ImportFact> raw =
          SourceMetadataScannerFileExtracts.uncoveredIndexImports(file);
      boolean rawArm = raw != null && raw.stream().anyMatch(fact ->
          fact.typeOnDemandPackageFact()
              && fact.qualifiedName().equals(packageName));
      return rawArm || masked.contains("import " + packageName + ".*;");
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.typeOnDemandPackageFact()
          && fact.qualifiedName().equals(packageName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Checks one masked compilation unit for any type declaration named
   * exactly Query. The trailing boundary is a Java-identifier
   * lookahead, not {@code \b}: {@code $} is an identifier part (JLS
   * 3.8) but not a word character, so {@code \b} wrongly matched
   * {@code Query$Other}; the lookahead rejects any name that merely
   * starts with Query. Trailing identifier-ignorable characters fold
   * into the declared name before the boundary check (javac-probed
   * folding a TRAILING ignorable — the declared name IS Query in all
   * three; a LEADING raw ignorable is rejected outright; a FORMAT
   * ignorable MID-name is DROPPED from the declared name like every
   * ignorable). An identifier-ignorable control INSIDE the declared
   * name is invisible to this raw scan — the pre-existing
   * declaration-side gap, a missed shadow. Two more pre-existing gaps
   * of the same raw scan, both decline-direction (fixture-probed):
   * a supplementary-plane identifier adjacent to the name and a Query
   * declaration inside an enum-constant body (scope-blind, JLS
   * 6.3/8.9.1 — out of scope at the interface's methods).
   */
  static boolean declaresQueryType(String maskedSource) {
    return java.util.regex.Pattern
        .compile("\\b(?:@?interface|class|enum|record)\\s+Query"
            + "[\\p{javaIdentifierIgnorable}\\u00AD]*(?![\\p{javaJavaIdentifierPart}])")
        .matcher(maskedSource).find();
  }
}
