package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The registry-c TEXTUAL_RECEIVER mechanism adapter (#267): the
 * Quartz registrar-site discovery, generalized from the retired
 * {@code QuartzRegistrarSiteScanning} seam — the receiver identity
 * (receiver FQN + method + first-arg class literal) is now ROW DATA
 * from {@link RegistrationCallSiteRegistry}, while the receiver
 * name-resolution guards (the shadow family, the qualification-dot
 * decline, the masked-view body containment) are generic machinery
 * kept verbatim from the seam. The QUARTZ_REGISTRAR_BEAN site gate
 * (@Bean + JobDetail return + Spring component) is quartz-scoped
 * CONTENT dispatched from the row's {@code SiteGate} value — the
 * pilot's migration discipline: rows are consulted, not substituted;
 * only one textual row exists today, and the adapter's shape keeps a
 * second textual row from forking a new scanner.
 *
 * <p>GREEN folds (the #267 RED probes, both ADMIT-direction
 * fabrications from uncompilable code, now declined):
 * (a) axis 6 — a same-compilation-unit TOP-LEVEL namesake + the
 * canonical single-type import is a JLS 7.5.1 compile-time conflict;
 * the guard {@code memberTypeShadowsImportFor} deliberately skips
 * top-level declarations (TextLayer12:104-106), so the simple arm
 * previously admitted the shape; the whole-method decline closes it
 * (follow-up: #277).
 * (b) axis 8b — a LAMBDA PARAMETER named like the receiver is in
 * scope inside the lambda body (JLS 6.3) and invisible to
 * {@code hasVisibleValueNamed} (which covers parameter/local/field
 * declarations with type spellings — a bare lambda parameter has
 * none); the whole-method decline is a deliberate SUPERSET of the
 * JLS scope (the local-class guard precedent), javac-receipted by
 * the generated cells (follow-up: #277). The catch/for-each/resource
 * variable forms are already covered — their {@code Type name}
 * declarations are seen by the composite scope walk (RED receipt).
 */
final class RegistrationCallSiteTextualScanning {

  private static final RegistrationCallSiteRegistry.RegistrationCallSiteRow ROW =
      RegistrationCallSiteRegistry.rows().stream()
          .filter(row -> row.mechanism()
              == RegistrationCallSiteRegistry.Mechanism.TEXTUAL_RECEIVER)
          .findFirst()
          .orElseThrow();

  private static final String RECEIVER_SIMPLE_NAME =
      RegistrationCallSiteRegistry.simpleName(ROW);
  private static final String QUARTZ_JOB_DETAIL = "org.quartz.JobDetail";

  /**
   * Qualified registrar receiver, built from the row's receiver FQN. The
   * left guard rejects Java identifier-part characters — including
   * Unicode letters, since unflagged {@code \w} is ASCII-only — and
   * dots, so user-package tails like {@code xorg.quartz.JobBuilder},
   * suffix overlaps like {@code MyJobBuilder} and {@code πJobBuilder}
   * never match.
   */
  private static final Pattern QUALIFIED_REGISTRAR = Pattern.compile(
      "(?<![\\p{javaJavaIdentifierPart}.])"
          + Pattern.quote(ROW.receiverFqn())
          + "\\s*\\.\\s*" + ROW.method() + "\\s*\\(");

  /**
   * Simple registrar receiver; requires the canonical explicit import and
   * no qualification dot even when whitespace separates it (an optional
   * captured dot means a user-qualified tail like {@code demo .
   * JobBuilder} and the occurrence is declined). The left guard rejects
   * Java identifier-part characters, Unicode included.
   */
  private static final Pattern SIMPLE_REGISTRAR = Pattern.compile(
      "(?<![\\p{javaJavaIdentifierPart}.])(?:(\\.)\\s*)?"
          + RECEIVER_SIMPLE_NAME + "\\s*\\.\\s*" + ROW.method() + "\\s*\\(");

  /**
   * First-argument class literal: the complete argument, then the paren.
   * The name accepts Java identifier tokens — Unicode letters and a
   * leading {@code $} included, since unflagged {@code \w} is ASCII-only —
   * and whitespace (or a comment, blanked to whitespace in the masked
   * view) may separate the dot from {@code class}.
   */
  private static final Pattern CLASS_LITERAL_ARGUMENT = Pattern.compile(
      "\\(\\s*([\\p{L}$_][\\p{javaJavaIdentifierPart}.$]*)\\s*\\.\\s*class\\s*\\)");

  /** Collects the canonical {@code JobBuilder.newJob(X.class)} registrar sites. */
  static List<SourceMetadataScannerState.RegistrarSite> registrarSites(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.RegistrarSite> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      boolean canonicalReceiverImport =
          SourceMetadataScanner.importedTypes(RECEIVER_SIMPLE_NAME, file)
              .contains(ROW.receiverFqn());
      String masked =
          SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        collectFromMethod(scanner, file, masked, method, canonicalReceiverImport, result);
      }
    }
    return List.copyOf(result);
  }

  /** Adds this method's registrar sites when it is a @Bean-JobDetail seam. */
  private static void collectFromMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked,
      SourceMetadataScannerState.MethodInfo method,
      boolean canonicalReceiverImport,
      List<SourceMetadataScannerState.RegistrarSite> result) {
    if (!scanner.springBeanAnnotation(file, method.annotationBlock())
        || method.returnType().isBlank()) {
      return;
    }
    int declarationStart =
        SourceMetadataScanner.declarationStart(file, method.start());
    String declaringType = scanner.typeContaining(file, declarationStart);
    if (!scanner.springComponent(file, declaringType)
        || !QUARTZ_JOB_DETAIL.equals(
            scanner.resolveReferenceType(
                    method.returnType(), file, declarationStart)
                .orElse(""))) {
      return;
    }
    int bodyEnd = methodBodyEnd(masked, method);
    if (bodyEnd < 0) {
      return;
    }
    // A member type named JobBuilder in the DECLARING TYPE's scope
    // shadows the canonical import at the call (JLS 6.4.1) — the simple
    // arm declines for this seam only; a member of an unrelated type in
    // the same file does not shadow it, and the qualified
    // org.quartz.JobBuilder path always stays. A LOCAL class JobBuilder
    // declared in THIS @Bean method's body is in scope at the call
    // site (JLS 6.3 — the use site is inside the method body, where a
    // local IS in scope; the class-level sites of the other
    // memberTypeShadowsImport callers take the local FILTER, this
    // method-body site takes the positional guard — the P2.15
    // post-implementation review's MAJOR: without it, a same-method
    // local namesake rebound the simple arm and fabricated a quartz
    // registration javac would never make).
    boolean simpleArmAllowed =
        !sameFileTopLevelNamesake(file, RECEIVER_SIMPLE_NAME)
        && !lambdaParameterNamesake(
            masked.substring(method.end(), bodyEnd), RECEIVER_SIMPLE_NAME)
        && !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, RECEIVER_SIMPLE_NAME, declaringType)
        && !localRegistrarTypeInMethodBody(scanner, file, method)
        // P2.15 post-impl round-2 MAJOR: members INHERITED into the
        // declaring type (or an enclosing type) shadow the canonical
        // import at the call site (JLS 6.4.1/6.3; javac-probed — the
        // reviewer's fixture: Config extends Base, Base declares
        // JobBuilder, the import-bound call cannot compile against the
        // inherited member's shape). Including-Self variant: the
        // method-BODY site sees the declaring type's own inherited
        // members too.
        && !InheritedSuperclassResolution
            .inheritedMemberTypeShadowsImportIncludingSelf(
                scanner, file, RECEIVER_SIMPLE_NAME, declaringType);
    collect(scanner, file, masked, method.end(), bodyEnd,
        QUALIFIED_REGISTRAR.matcher(masked), declaringType, result);
    if (canonicalReceiverImport && simpleArmAllowed) {
      collect(scanner, file, masked, method.end(), bodyEnd,
          SIMPLE_REGISTRAR.matcher(masked), declaringType, result);
    }
  }

  /**
   * The axis-6 fold (#267, follow-up #277), SHARED with the other
   * simple-receiver sites (the implementation-review round-1 MAJOR: the
   * sibling-site sweep — fixes must not stay site-scoped): TRUE when
   * this file declares a TOP-LEVEL type named {@code simpleName}. With
   * the canonical single-type import that shape is a JLS 7.5.1
   * compile-time conflict (uncompilable source); without an import the
   * simple arm never runs and this guard is inert. The
   * {@code memberTypeShadowsImportFor} guard deliberately skips
   * top-level declarations (its enclosing-owner returns null for them),
   * so this check stands beside it.
   *
   * <p>CR-m6 (CodeRabbit round 1): a declaration CONTAINED IN AN
   * ANONYMOUS BODY is NOT top-level (the namesakeEnclosingOwner
   * anonymousTypes precedent, TextLayer12:145-158) — the k162 repro
   * was exactly this defect class re-introduced by the shared guard at
   * the Quarkus.run site (an anon-contained {@code static class
   * Quarkus} borrowed the top-level treatment and declined the
   * canonical runner). Excluded here; a GENUINE top-level conflict
   * stays declining (the quartz axis-6 cell).
   */
  static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    List<SourceMetadataScannerState.TypeInfo> declarations =
        SourceMetadataScanner.typeDeclarations(file);
    for (SourceMetadataScannerState.TypeInfo type : declarations) {
      if (!simpleName.equals(type.name())) {
        continue;
      }
      boolean nested = declarations.stream()
          .anyMatch(other -> other.start() < type.start()
              && type.start() < other.end());
      if (nested) {
        continue;
      }
      // CR-m6: the anonymous-body exclusion — a declaration inside an
      // anonymous range is scoped to that body (JLS), never CU-wide
      // (the TextLayer12:154-156 inclusive-both-ends precedent).
      boolean anonymousContained =
          SourceMetadataScannerFileExtracts.of(file).anonymousTypes().stream()
              .anyMatch(range ->
                  range.start() <= type.start() && type.start() <= range.end());
      if (!anonymousContained) {
        return true;
      }
    }
    return false;
  }

  /**
   * The axis-8b fold (#267, follow-up #277), SHARED with the other
   * simple-receiver sites (the implementation-review round-1 MAJOR):
   * TRUE when the masked body contains a lambda parameter list naming
   * {@code simpleName}. A lambda parameter is the one JLS 6.5 variable
   * form with NO type spelling, so the composite scope walk cannot see
   * it; a whole-body decline is a deliberate SUPERSET of the JLS 6.3
   * lambda-body scope (the local-class guard precedent; over-decline is
   * the safe direction).
   *
   * <p>CR-M1 (CodeRabbit round 1) + the fold review + CR2-2 (CodeRabbit
   * round 2): STACK-BOUNDED — the nested-quantifier regex recursed to
   * StackOverflowError; its first replacement paired each open with the
   * FIRST close (an ordinary call with a trailing lambda argument
   * declined when the span exceeded the cap). This form tracks PAREN
   * DEPTH from each open to its MATCHING close (a linear counter —
   * near-linear scan): only a matching close followed by {@code ->} is
   * a lambda parameter list; a matching close NOT followed by an arrow
   * is an ordinary call — the scan resumes INSIDE it (nested lambdas
   * still probe) and the over-long ordinary call never declines,
   * however long. An UNBALANCED open (no close at all) DECLINES
   * fail-closed (§10.2: under-matching a shadow detector is the
   * ADMIT/fabrication direction). The parameter tokens are compared by
   * STRICT whole-token equality (a record-deconstruction
   * {@code case Box(JobBuilder b) ->} does NOT match — its token is
   * {@code JobBuilder b}). A TOKEN-WINDOW cap-hit on a genuine
   * {@code )->} shape DECLINES (fail-closed). Probe cells pin every
   * shape (8b2, 8e, 8f, the CR2-2 trailing-lambda cell).
   *
   * <p>CR5-3 (CodeRabbit round 5, PLAN-267 §13): the BARE
   * single-parameter lambda ({@code JobBuilder -> ...}) — the
   * pre-fold scan started only at {@code (}, so the shadowing lambda
   * was invisible and the simple arm fabricated a registration the
   * source never makes. The bare scan probes every {@code ->}: a sole
   * identifier token before the arrow is a lambda parameter (the
   * paren form is the paren loop's job; other tokens — {@code default},
   * constants — cannot equal {@code simpleName}).
   *
   * <p>CR5-4: the SWITCH-LABEL exclusion — an arrow-label
   * ({@code case X ->}, {@code case A, X ->},
   * {@code case Const.X ->}, {@code case (X) ->}) is NOT a lambda.
   * From every arrow candidate (bare or parenthesized) the BACKWARD
   * RUN (identifier parts, dots, commas, whitespace between them — the
   * qualified-constant and whitespace-dotted spellings) is collected;
   * when its LEFTMOST token is the {@code case} keyword the candidate
   * is a label — skip, never decline. The run's STOP SET
   * (plan-review round-2 MAJOR): it stops at any {@code ->}
   * ({@code case 1 -> JobBuilder -> ...} — an unbraced case-body
   * lambda stays a DECLINE), at any {@code (} other than the
   * candidate's own group ({@code case 1 -> foo((JobBuilder) -> ...)}
   * stays a DECLINE), and at every other non-run character. The
   * converse misread — a label treated as a lambda — is an
   * over-decline, the safe direction. The 4096 window cap stays
   * PAREN-SPAN-scoped and is N/A to the bare form (a bare parameter
   * list is one token).
   */
  static boolean lambdaParameterNamesake(String maskedBody, String simpleName) {
    int search = 0;
    while (search < maskedBody.length()) {
      int open = maskedBody.indexOf('(', search);
      if (open < 0) {
        break;
      }
      int close = matchingClose(maskedBody, open);
      if (close < 0) {
        // Unbalanced: fail-closed (the §10.2 rule).
        return true;
      }
      if (startsWithArrow(maskedBody, close + 1)
          && !isSwitchLabel(maskedBody, open)) {
        if (close - open > 4096) {
          return true;
        }
        if (parameterListHasToken(maskedBody, open + 1, close, simpleName)) {
          return true;
        }
      }
      // An ordinary parenthesized run (or a switch label): resume
      // INSIDE so nested lambdas get their own probe.
      search = open + 1;
    }
    return bareLambdaNamesake(maskedBody, simpleName);
  }

  /** CR5-3: the bare single-parameter lambda — {@code simpleName -> ...}. */
  private static boolean bareLambdaNamesake(String body, String simpleName) {
    int arrow = body.indexOf("->");
    while (arrow >= 0) {
      if (bareArrowCandidateMatches(body, arrow, simpleName)) {
        return true;
      }
      arrow = body.indexOf("->", arrow + 2);
    }
    return false;
  }

  /**
   * CR5-3: one arrow's bare candidate — the token immediately before it
   * (paren forms are the paren loop's job and are declined there).
   */
  private static boolean bareArrowCandidateMatches(
      String body, int arrow, String simpleName) {
    int paramEnd = arrow - 1;
    while (paramEnd >= 0 && Character.isWhitespace(body.charAt(paramEnd))) {
      paramEnd--;
    }
    if (paramEnd < 0 || body.charAt(paramEnd) == ')'
        || !Character.isJavaIdentifierPart(body.charAt(paramEnd))) {
      return false;
    }
    int start = paramEnd;
    while (start > 0 && Character.isJavaIdentifierPart(body.charAt(start - 1))) {
      start--;
    }
    return body.substring(start, paramEnd + 1).equals(simpleName)
        && !isSwitchLabel(body, start);
  }

  /**
   * CR5-4: TRUE when the arrow candidate at {@code candidateStart} (the
   * '(' of a paren form, or the identifier start of a bare form) is a
   * switch label — the backward run's leftmost token is the
   * {@code case} keyword.
   */
  private static boolean isSwitchLabel(String body, int candidateStart) {
    int index = candidateStart - 1;
    while (index >= 0) {
      char current = body.charAt(index);
      if (Character.isWhitespace(current)
          || Character.isJavaIdentifierPart(current)
          || current == '.' || current == ',') {
        index--;
        continue;
      }
      // STOP SET: '->', any '(' other than the candidate's own group,
      // and every other non-run character.
      break;
    }
    int runStart = index + 1;
    while (runStart < candidateStart
        && Character.isWhitespace(body.charAt(runStart))) {
      runStart++;
    }
    int tokenEnd = runStart;
    while (tokenEnd < candidateStart
        && Character.isJavaIdentifierPart(body.charAt(tokenEnd))) {
      tokenEnd++;
    }
    return body.substring(runStart, tokenEnd).equals("case");
  }

  /** The matching close paren (depth-counted), or -1 when unbalanced. */
  private static int matchingClose(String body, int open) {
    int depth = 0;
    for (int index = open; index < body.length(); index++) {
      char current = body.charAt(index);
      if (current == '(') {
        depth++;
      } else if (current == ')') {
        depth--;
        if (depth == 0) {
          return index;
        }
      }
    }
    return -1;
  }

  /** True when the position (after whitespace) begins the lambda arrow {@code ->}. */
  private static boolean startsWithArrow(String body, int position) {
    int index = position;
    while (index < body.length()
        && (body.charAt(index) == ' ' || body.charAt(index) == '\t'
            || body.charAt(index) == '\n' || body.charAt(index) == '\r')) {
      index++;
    }
    return index + 1 < body.length()
        && body.charAt(index) == '-' && body.charAt(index + 1) == '>';
  }

  /** True when the comma-separated parameter list (bounds inside the parens) holds the strict token. */
  private static boolean parameterListHasToken(
      String body, int from, int to, String simpleName) {
    for (String token : body.substring(from, to).split(",")) {
      if (token.strip().equals(simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when a local class named {@code JobBuilder} is declared
   * anywhere in this @Bean method's body — the guard declines the
   * WHOLE method, a deliberate SUPERSET of the JLS 6.3 declaration
   * scope (a local declared AFTER the call, or inside a nested block
   * not containing the call, still suppresses — javac-probed both
   * shapes bind to the import and hold REAL registrations, so this is
   * an over-decline in the safe direction; recorded as the guard's
   * bounded approximation). When the local IS in scope at the call
   * (the round-1 MAJOR shape) it shadows the import — JLS 6.3: the
   * use site lives inside the method, where a local class is in
   * scope; the class-level sites of the veto, extends-resolution and
   * arm-B callers instead take the memberTypeShadowsImport LOCAL
   * FILTER, because their use sites are outside any method body.
   * P2.15 post-implementation review MAJOR + round-2 MINOR.
   */
  private static boolean localRegistrarTypeInMethodBody(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (RECEIVER_SIMPLE_NAME.equals(type.name())
          && scanner.isLocalType(file, type)
          && SourceMetadataScanner.methodContains(file, method, type.start())) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when the occurrence's innermost containing type is the @Bean
   * method's declaring type or one of its {@code $}-ancestors — the scopes the
   * composite binding primitive can walk. Anonymous bodies yield
   * the non-collidable anonymous marker (#246 item A) and local-class
   * bodies yield {@code pkg.Config$1Local}-style names, both outside —
   * declined (the pre-#246 {@code "unknown"} spelling is superseded).
   * The ancestor branch is defensive, not load-bearing (any in-body
   * occurrence is at the declaring type or deeper).
   */
  private static boolean typeInDeclaringScope(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      int offset,
      String declaringType) {
    String siteType = scanner.typeContaining(file, offset);
    return declaringType.equals(siteType)
        || declaringType.startsWith(siteType + "$");
  }

  /**
   * Returns the method body's closing-brace offset in the MASKED source,
   * or -1 (no body). The delimiter match must run on the comment-masked
   * view: a brace inside a comment shifts the raw-source match, which
   * both fabricates (a decoy in a sibling method falls inside the
   * widened body) and silently declines (a truncated body drops a real
   * registration) — implementation-review round 1, finding 1. The brace
   * at {@code method.end() - 1} is identical in both views.
   */
  private static int methodBodyEnd(
      String masked, SourceMetadataScannerState.MethodInfo method) {
    if (method.end() < 1
        || method.end() - 1 >= masked.length()
        || masked.charAt(method.end() - 1) != '{') {
      return -1;
    }
    return SourceMetadataScanner.matchingDelimiter(
        masked, method.end() - 1, '{', '}');
  }

  /** Adds one site per canonical receiver match with a class-literal argument. */
  private static void collect(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked,
      int bodyStart,
      int bodyEnd,
      Matcher receiver,
      String declaringType,
      List<SourceMetadataScannerState.RegistrarSite> result) {
    while (receiver.find()) {
      if (receiver.start() < bodyStart || receiver.start() > bodyEnd) {
        continue;
      }
      // A captured qualification dot (simple arm only — the qualified
      // arm has no group) means a whitespace-separated user-qualified
      // tail (demo . JobBuilder) — declined.
      if (receiver.groupCount() > 0 && receiver.group(1) != null) {
        continue;
      }
      // Simple arm only: a variable named JobBuilder in scope at the
      // call shadows the imported type (JLS 6.5 — parameters, locals,
      // fields via the composite primitive); and an occurrence inside
      // an anonymous or local-class body escapes that composite's
      // scope walk, so it declines conservatively (equality-or-ancestor
      // predicate; the descendant prefix would pass local-class
      // spellings and re-open the fabrication direction).
      if (receiver.groupCount() > 0
          && (scanner.hasVisibleValueNamed(file, RECEIVER_SIMPLE_NAME, receiver.start())
              || !typeInDeclaringScope(
                  scanner, file, receiver.start(), declaringType))) {
        continue;
      }
      Matcher literal = CLASS_LITERAL_ARGUMENT.matcher(masked);
      literal.region(receiver.end() - 1, bodyEnd);
      if (!literal.find() || literal.start() != receiver.end() - 1) {
        continue;
      }
      String jobType = scanner
          .resolveReferenceType(literal.group(1), file, receiver.end())
          .orElse(null);
      if (jobType == null) {
        continue;
      }
      result.add(new SourceMetadataScannerState.RegistrarSite(
          file,
          file.lineAt(receiver.start()),
          file.source().substring(receiver.start(), literal.end()),
          jobType));
    }
  }

  private RegistrationCallSiteTextualScanning() {}
}
