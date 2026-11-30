package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #88: multi-statement derived chains. A local variable assigned the
 * ServiceLoader direct chain ({@code P p = load(...).findFirst()
 * .orElseThrow();}) holds the provider value, so a consumption of that local
 * in a later statement of the SAME block correlates with the load site —
 * dataflow-limited local provenance, never full dataflow.
 *
 * <p>Every ambiguous shape abstains: a non-declaration assignment target, a
 * replacing call in the initializer, a block boundary or reassignment
 * between the statements, more than one matching consumption on the line,
 * or a same-line competing call the bytecode receiver cannot
 * disambiguate. The failure mode is always lost correlation, never a
 * fabricated attribution. The receiver-mismatch tolerance is LINE-scoped:
 * javac does not guarantee bytecode local names match source spellings, but
 * a second same-method call on the line blocks the tolerance (the
 * same-statement authority's per-line receiver discipline, pinned by
 * {@code ServiceLoaderCallSiteSourceTest}).
 */
final class ServiceLoaderDerivedChain {
  /**
   * The declaration head grammar (round-2/4 review pins): optional
   * {@code final}, an optional type spelling (simple, dotted, generic, or
   * {@code var}), whitespace, and the local name — never a qualified
   * assignment target ({@code holder.p}, {@code this.p}).
   */
  private static final Pattern LOCAL_DECLARATION =
      Pattern.compile("\\s*(?:final\\s+)?"
          + "(?:[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*(?:\\s*<[^=(){};]*>)?\\s+)?"
          + "([A-Za-z_$][\\w$]*)\\s*");

  private ServiceLoaderDerivedChain() {}

  /**
   * Correlates a target invocation with the ServiceLoader load whose
   * provider value flows to it through one local variable. Takes the RAW
   * source and masks internally, exactly like its sibling checks.
   */
  static boolean invokeIsBoundThroughLocal(
      String sourceText,
      ServiceLoaderCallSite site,
      String targetMethod,
      int targetLine,
      String targetReceiver) {
    if (!targetIsCorrelatable(site, targetMethod, targetLine)) {
      return false;
    }
    String source = ServiceLoaderSourceMasker.mask(sourceText);
    Assignment assignment = localAssignment(source, site);
    if (assignment == null) {
      return false;
    }
    List<Integer> lineTargets = targetOffsetsOnLine(source, targetMethod, targetLine);
    if (lineHasMethodReferenceTarget(source, targetMethod, targetLine)) {
      // The same-statement authority's unchanged rule: a method reference
      // does not expose enough source information to prove its receiver is
      // the ServiceLoader provider (implementation-review round 1, finding 2).
      return false;
    }
    if (!exactlyOneLocalReceiveredTarget(source, lineTargets, assignment.local())) {
      return false;
    }
    if (!receiverToleranceAccepts(targetReceiver, assignment.local(), lineTargets.size())) {
      return false;
    }
    return sameBlockAndUnreassigned(source, assignment, lineTargets.get(0));
  }

  private static boolean targetIsCorrelatable(
      ServiceLoaderCallSite site, String targetMethod, int targetLine) {
    return targetMethod != null && !targetMethod.isBlank() && !targetMethod.equals("<init>")
        && targetLine > 0 && site.line() <= targetLine && !site.explicitClassLoader();
  }

  /**
   * Step 4: exactly one {@code N}-receivered target-method occurrence on
   * the line (two matching receivers cannot be told apart).
   */
  private static boolean exactlyOneLocalReceiveredTarget(
      String source, List<Integer> lineTargets, String local) {
    int receiverTargets = 0;
    for (int offset : lineTargets) {
      if (local.equals(ServiceLoaderCallSiteSource.receiverName(source, offset))) {
        receiverTargets++;
      }
    }
    return receiverTargets == 1;
  }

  /**
   * Step 5, the receiver-mismatch tolerance: a bytecode receiver that
   * matches the source local confirms the target; a divergent or absent
   * spelling is tolerated only when the provenance-pinned invocation is
   * the ONLY target-method occurrence on the whole line.
   */
  private static boolean receiverToleranceAccepts(
      String targetReceiver, String local, int lineTargetCount) {
    if (targetReceiver != null && targetReceiver.equals(local)) {
      return true;
    }
    return lineTargetCount == 1;
  }

  /** The local declaration, the statement terminator, and the initializer bounds. */
  private record Assignment(String local, int statementEnd) {}

  /**
   * Step 1 (the local-assignment shape and the exact direct-chain
   * initializer): the load statement must be {@code [final] [Type|var] N =
   * <load>.findFirst().orElseThrow();} — nothing else in the initializer
   * (a zero-suffix local holds a {@code ServiceLoader}, a
   * {@code findFirst()}-only local holds an {@code Optional}).
   */
  private static Assignment localAssignment(String source, ServiceLoaderCallSite site) {
    int statementEnd = statementEnd(source, site.offset());
    if (statementEnd < 0) {
      return null;
    }
    int head = statementHead(source, site.offset());
    if (head < 0) {
      return null;
    }
    int equals = assignmentEquals(source, head, site.offset());
    if (equals < 0) {
      return null;
    }
    Matcher declaration = LOCAL_DECLARATION.matcher(source.substring(head, equals));
    if (!declaration.matches()) {
      return null;
    }
    // The initializer must start at the load expression: only whitespace
    // between the '=' and the invocation start, then the EXACT direct
    // chain suffix — and nothing else.
    if (!initializerIsExactDirectChain(source, site, equals, statementEnd)) {
      return null;
    }
    return new Assignment(declaration.group(1), statementEnd);
  }

  /**
   * The initializer check: whitespace only between {@code =} and the load
   * invocation, then the load call closed before the statement terminator
   * and followed by the exact {@code .findFirst().orElseThrow()} suffix.
   */
  private static boolean initializerIsExactDirectChain(
      String source, ServiceLoaderCallSite site, int equals, int statementEnd) {
    if (!onlyWhitespaceBetween(source, equals + 1, site.offset())) {
      return false;
    }
    int loadWord = source.indexOf("load", site.offset());
    int opening = loadWord < 0 ? -1 : source.indexOf('(', loadWord + "load".length());
    int closing = opening < 0 ? -1
        : JavaSourceText.matchingDelimiter(source, opening, '(', ')');
    if (closing < 0 || closing > statementEnd) {
      return false;
    }
    return ServiceLoaderCallSiteSource.DIRECT_PROVIDER_CHAIN
        .matcher(source.substring(closing + 1, statementEnd)).matches();
  }

  private static boolean onlyWhitespaceBetween(String source, int start, int end) {
    for (int index = start; index < end; index++) {
      if (!Character.isWhitespace(source.charAt(index))) {
        return false;
      }
    }
    return true;
  }

  /**
   * The backward head scan (round-4 pin): a depth-0 {@code (} met backward
   * TERMINATES the scan (a {@code for}-header declaration's head sits after
   * the parenthesis); a depth-0 {@code ;}, {@code {}, or {@code }} starts
   * the head after it.
   */
  private static int statementHead(String source, int start) {
    int parentheses = 0;
    for (int index = start - 1; index >= 0; index--) {
      char value = source.charAt(index);
      if (value == ')') {
        parentheses++;
      } else if (value == '(' && parentheses == 0) {
        return index + 1;
      } else if (value == '(') {
        parentheses--;
      } else if (parentheses == 0 && isStatementHeadStop(value)) {
        return index + 1;
      }
    }
    return 0;
  }

  private static boolean isStatementHeadStop(char value) {
    return value == ';' || value == '{' || value == '}';
  }

  /** The first depth-0 (braces/brackets) {@code =} that is a plain assignment. */
  private static int assignmentEquals(String source, int head, int start) {
    int nesting = 0;
    for (int index = head; index < start; index++) {
      char value = source.charAt(index);
      if (value == '{' || value == '[') {
        nesting++;
      } else if (value == '}' || value == ']') {
        nesting--;
      } else if (value == '=' && nesting == 0 && isPlainAssignment(source, index)) {
        return index;
      }
    }
    return -1;
  }

  /** A depth-0 {@code =} that is neither a comparison nor a compound assign. */
  private static boolean isPlainAssignment(String source, int index) {
    int previous = index > 0 ? source.charAt(index - 1) : ' ';
    int next = index + 1 < source.length() ? source.charAt(index + 1) : ' ';
    return previous != '=' && previous != '<' && previous != '>' && previous != '!'
        && next != '=';
  }

  /**
   * The statement terminator: the first {@code ;} at depth 0 for braces and
   * brackets. Parenthesis depth is deliberately IGNORED — a {@code ;} can
   * appear lexically inside parentheses only in {@code for} headers and
   * try-with-resources, where it still terminates the local's initializer.
   */
  private static int statementEnd(String source, int start) {
    int nesting = 0;
    for (int index = start; index < source.length(); index++) {
      char value = source.charAt(index);
      if (value == '{' || value == '[') {
        nesting++;
      } else if (value == '}' || value == ']') {
        nesting--;
      } else if (value == ';' && nesting == 0) {
        return index;
      }
    }
    return -1;
  }

  /** True when the line holds a {@code ::targetMethod} method-reference occurrence. */
  private static boolean lineHasMethodReferenceTarget(
      String source, String targetMethod, int targetLine) {
    Matcher references = Pattern.compile(
        "::\\s*" + Pattern.quote(targetMethod) + "(?![\\w$])").matcher(source);
    while (references.find()) {
      if (lineAt(source, references.start()) == targetLine) {
        return true;
      }
    }
    return false;
  }

  /** Every {@code .targetMethod(} occurrence on the requested line. */
  private static List<Integer> targetOffsetsOnLine(
      String source, String targetMethod, int targetLine) {
    String methodPattern = "\\.\\s*" + Pattern.quote(targetMethod) + "(?=\\s*\\()";
    Matcher matcher = Pattern.compile(methodPattern).matcher(source);
    List<Integer> offsets = new ArrayList<>();
    while (matcher.find()) {
      if (lineAt(source, matcher.start()) == targetLine) {
        offsets.add(matcher.start());
      }
    }
    return offsets;
  }

  /**
   * Steps 2-3: the target sits after the load statement, in the same block
   * (no depth-0 brace between), and the local is never reassigned in
   * between.
   */
  private static boolean sameBlockAndUnreassigned(
      String source, Assignment assignment, int target) {
    if (target <= assignment.statementEnd()) {
      return false;
    }
    int braces = 0;
    for (int index = assignment.statementEnd(); index < target; index++) {
      char value = source.charAt(index);
      if (value == '{') {
        braces++;
      } else if (value == '}') {
        braces--;
      }
      if (braces != 0) {
        return false;
      }
    }
    return !ServiceLoaderCallSiteSource.parameterReassigned(
        source, assignment.statementEnd(), target, assignment.local());
  }

  private static int lineAt(String source, int offset) {
    int line = 1;
    for (int index = 0; index < offset && index < source.length(); index++) {
      if (source.charAt(index) == '\n') {
        line++;
      }
    }
    return line;
  }
}
