package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerState {


  // #300 (PLAN-300 §3): ONE ws-qualified annotation-name fragment shared
  // by every textual seam. JLS 3.5/6.5.2: token separation puts whitespace
  // after `@` and around every qualified-name dot. Every repeated group is
  // BOUNDED (the INJECT_FIELD precedent: java.util.regex Loop
  // nodes recurse ~6 frames/iteration, SOE onset ~650-900 iterations on a
  // 1 MB stack), every quantifier here POSSESSIVE, and the join
  // alternatives DISJOINT (their trailing whitespace is possessive
  // `\s*+`, so the lookbehind route is reachable ONLY when a tail
  // consumed the dot — the fresh-eyes probe showed the overlapping
  // form explodes on failing matches: a legal 66-segment ws-spaced
  // import hung >60s; the disjoint form declines in 9ms). The bound counts
  // WS-JOINS only — tight dots collapse into the [...]++ tail class, so
  // compact names of any legal length parse. Above-bound shapes stop
  // mid-name; every NAME-CONSUMING site carries the post-match
  // truncation-decline (TextLayer09, JavacFrameworkQualifierFamilies).
  // CodeRabbit PR-#325 round-6 (CR-20): the lead tail includes `.` —
  // a COMPACT dot collapses into it for free (the ASCII and class-literal
  // variants already do this), so the {0,64} budget counts ws-joins only,
  // exactly as the invariant below states (`@a.b` + 64 ws-joins parses).
  static final String WS_QUALIFIED_NAME =
      "\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}.]*+"
          + "(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\p{javaJavaIdentifierPart}.]*+){0,64}";
  // The STRIP/DISCOVERY variant keeps the pre-#300 ASCII identifier
  // classes (lead `[A-Za-z_]`, word `\\w` — NO `$`, NO Unicode): the
  // suite pins the `$`-truncated strip semantics as load-bearing
  // (JavacResolverAccuracyTest:202 keeps `String@$Ann[]` — a `$`-lead
  // annotation must NOT be stripped; JavacFrameworkAnnotationMigrationTest
  // :1014-1030 keeps `@Named$k("y")` fields undiscoverable through
  // INJECT_FIELD). Only the bounded ws-joins and possessive segments are
  // gained; the strips are not identity consumers (the javac path is
  // authoritative for `$`-shapes) — the `$`-boundary contract item is
  // carried by the OCCURRENCE matcher above (full-name matching), not by
  // the strips (PLAN-300 §8 residual, updated by the GREEN run).
  static final String WS_QUALIFIED_NAME_ASCII =
      "[A-Za-z_][\\w.]*+(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\w.]*+){0,64}";
  static final String STRIP_ANNOTATION_NAME =
      "@\\s*" + WS_QUALIFIED_NAME_ASCII;
  // The DISCOVERY variant tightens the ws-join bound to {0,7} (the
  // deepest real-world annotation FQN is 6 joins) because these arms sit
  // INSIDE repetition loops whose iterations stay resident on the matcher
  // stack until the whole match completes: the accumulated depth is
  // annotations x joins x ~4 frames, and CodeRabbit's PR-#325 probe
  // showed 20 annotations x 60 joins StackOverflowError at 1MB worker
  // stacks (10 x 60 clean; the onset is ~1200 total joins). The paired
  // {0,31}/{1,31} annotation caps put the worst case at 217 joins, 5.5x
  // below the onset; above-cap shapes fail closed (the member is
  // undiscoverable, the documented residual). Single-shot sites (the
  // strips, the occurrence matcher, imports) keep {0,64} — each match is
  // independent, no accumulation.
  static final String WS_QUALIFIED_NAME_DISCOVERY =
      "[A-Za-z_][\\w.]*+(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\w.]*+){0,7}";
  static final String STRIP_ANNOTATION_NAME_DISCOVERY =
      "@\\s*" + WS_QUALIFIED_NAME_DISCOVERY;
  // The OCCURRENCE matcher keeps the JLS identifier classes (identifier-part
  // includes `$`): full-name matching is what carries the identifier-boundary
  // contract item (`@Vetoed$Other` matches as ONE name and declines against
  // `Vetoed`), while the strips above stay ASCII for suite-pinned parity.
  static final Pattern ANNOTATION_OCCURRENCE =
      Pattern.compile("@\\s*" + WS_QUALIFIED_NAME);
  // The CAPTURE variant keeps the ASCII lead/word class of the pre-#300
  // capture sites: `@Named$k` and Unicode-lead names keep today's
  // truncated capture and the JFQF asciiPrefix mirror correction exactly
  // (PLAN-300 §4.2 delta (iii) cancelled); only the bounded ws-joins, the
  // possessive segments, and the post-`@` token separation are gained.
  // REVIEW_300_01 (impl-review finding 3): `@\s*` — legal spellings put
  // whitespace after `@` (JLS 3.5); without it `@ Named("a")` silently
  // minted no qualifier family.
  static final Pattern ANNOTATION_NAME_CAPTURE =
      Pattern.compile("@\\s*([A-Za-z_][\\w.]*+(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\w.]*+){0,64})");
  // A match continues past the {0,64} ws-join bound when a dot follows
  // (CodeRabbit PR-#325 round-2: even a DANGLING dot with no identifier
  // behind it continues the name) — the name-consuming sites decline such
  // truncated matches (a fabricated truncated name must never mint).
  static final Pattern DOT_JOIN_CONTINUATION =
      Pattern.compile("[\\s\\p{javaIdentifierIgnorable}]*\\.");
  // A normalized capture is mintable only when it is a syntactically valid
  // Java qualified name (every dot-separated segment is an identifier):
  // `a..b`, `a.1b`, and a dangling `Named.` decline (PLAN-300 R15/R17).
  // REVIEW_300_01 CI fix: the check is ITERATIVE — a regex
  // `(?:\.Y[\p]*)*` group recurses ~6 frames per segment and a tight-dot
  // name (the collapsing-tail design admits arbitrarily many tight
  // segments) StackOverflowError'd CI's 1MB worker stacks (probe: 4000
  // segments SOE at -Xss1m); plain-Java segment walking is stack-free.
  static boolean isValidQualifiedName(String name) {
    if (name == null || name.isEmpty()) {
      return false;
    }
    int segmentStart = 0;
    for (int index = 0; index <= name.length(); index++) {
      if (index == name.length() || name.charAt(index) == '.') {
        if (!isJavaIdentifier(name, segmentStart, index)) {
          return false;
        }
        segmentStart = index + 1;
      }
    }
    return true;
  }


  /**
   * #300 CodeRabbit PR-#325 round-2 fold (javac receipt): JLS identifiers
   * are EQUAL after removing identifier-ignorable control characters
   * ({@code Character.isIdentifierIgnorable} — U+0000 among them; probed:
   * {@code int a\u0000} and {@code int a} collide as one variable in
   * javac). The normalization removes whitespace (always dot-adjacent in
   * a capture) AND ignorable controls before any name comparison.
   */
  static String normalizeAnnotationText(String text) {
    return text.replaceAll("[\\s\\p{javaIdentifierIgnorable}]", "");
  }

  private static boolean isJavaIdentifier(String text, int start, int end) {
    if (start >= end) {
      return false;
    }
    int point = text.codePointAt(start);
    if (!Character.isJavaIdentifierStart(point)) {
      return false;
    }
    for (int index = start + Character.charCount(point); index < end;
        index += Character.charCount(point)) {
      point = text.codePointAt(index);
      if (!Character.isJavaIdentifierPart(point)) {
        return false;
      }
    }
    return true;
  }

static final Pattern PACKAGE = Pattern.compile(
      "(?U)\\bpackage\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*"
          + "(?:\\s*\\.\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)\\s*;");
static final Pattern TYPE = Pattern.compile(
      "(?U)\\b(?:class|interface|record|enum)\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)");
static final Pattern TYPE_DECLARATION = Pattern.compile(
      "(?U)\\b(class|interface|record|enum)\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)");
static final Pattern NEW_EXPRESSION = Pattern.compile("\\bnew\\b");
static final Pattern METHOD = Pattern.compile(
      "(?m)(?:^|[;{}\\n])\\s*(?:(?:(?:" + STRIP_ANNOTATION_NAME_DISCOVERY + ")(?:\\([^)]*\\))?\\s*)|(?:(?:public|protected|private|static|final|synchronized|abstract|native|default|strictfp)\\s+)){0,31}(?:<[^>{}]+>\\s+)?[\\w.?$<>\\[\\], ]+\\s+(\\w+)\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[^{;]+)?(?:\\{|;)");
static final Pattern METHOD_BODY_STATEMENT = Pattern.compile(
      "^(?:return|throw|if|for|while|switch|catch|try|synchronized|new|assert|case|else|do)\\b.*");
static final Pattern QUOTED = Pattern.compile("\\\"([^\\\"]*)\\\"");
static final Pattern CLASS_FOR_NAME = Pattern.compile(
      "(?<![\\w$.])\\b([A-Za-z_$][\\w$]*|java\\.lang\\.Class)"
          + "\\s*\\.\\s*forName\\s*\\(");
static final Pattern THIS_CLASS_FOR_NAME = Pattern.compile(
      "(?<![\\w$.])\\bthis\\s*\\.\\s*([A-Za-z_$][\\w$]*)"
          + "\\s*\\.\\s*forName\\s*\\(");
static final Pattern QUALIFIED_THIS_CLASS_FOR_NAME = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$.]*)\\s*\\.\\s*this\\s*\\."
          + "\\s*([A-Za-z_$][\\w$]*)\\s*\\.\\s*forName\\s*\\(");
static final Pattern THIS_FIELD_RECEIVER = Pattern.compile(
      "^this\\s*\\.\\s*([A-Za-z_$][\\w$]*)$");
static final Pattern QUALIFIED_THIS_FIELD_RECEIVER = Pattern.compile(
      "^([A-Za-z_$][\\w$.]*)\\s*\\.\\s*this\\s*\\.\\s*([A-Za-z_$][\\w$]*)$");
static final Pattern CHAINED_THIS_FIELD_RECEIVER = Pattern.compile(
      "(?<![\\w$.])\\bthis\\s*\\.\\s*([A-Za-z_$][\\w$]*)");
static final Pattern CHAINED_QUALIFIED_THIS_FIELD_RECEIVER = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$.]*)\\s*\\.\\s*this\\s*\\.\\s*"
          + "([A-Za-z_$][\\w$]*)");
static final Pattern STATIC_FOR_NAME_IMPORT = Pattern.compile(
      "(?m)^\\s*import\\s+static\\s+java\\.lang\\.Class\\.(?:forName|\\*)\\s*;");
static final Pattern STATIC_FOR_NAME = Pattern.compile("\\bforName\\s*\\(");
static final Pattern RECEIVER_LOAD_CLASS = Pattern.compile(
      "\\b([A-Za-z_$][\\w$]*)\\s*\\.\\s*(loadClass)\\s*\\(");
static final Pattern RECEIVER_METHOD_LOOKUP = Pattern.compile(
      "\\b([A-Za-z_$][\\w$]*)\\s*\\.\\s*(getDeclaredMethod|getMethod)\\s*\\(");
static final Pattern RECEIVER_CONSTRUCTOR_LOOKUP = Pattern.compile(
      "\\b([A-Za-z_$][\\w$]*)\\s*\\.\\s*(getDeclaredConstructor|getConstructor)\\s*\\(");
static final Pattern CONSTRUCTOR_NEW_INSTANCE = Pattern.compile(
      "\\b(Constructor|java\\.lang\\.reflect\\.Constructor)\\s*\\.\\s*newInstance\\s*\\(");
static final Pattern CLASS_NEW_INSTANCE = Pattern.compile(
      "\\b(Class|java\\.lang\\.Class)\\s*\\.\\s*newInstance\\s*\\(");
static final Pattern METHOD_INVOKE = Pattern.compile(
      "\\b([A-Za-z_$][\\w$]*)\\s*\\.\\s*invoke\\s*\\(");
static final Pattern METHOD_TYPE_INVOKE = Pattern.compile(
      "\\b(Method|java\\.lang\\.reflect\\.Method)\\s*\\.\\s*invoke\\s*\\(");
static final Pattern CHAINED_CLASS_FOR_NAME_RECEIVER = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$]*|java\\.lang\\.Class)"
          + "\\s*\\.\\s*forName\\s*\\(");
static final Pattern CHAINED_GET_CLASS_RECEIVER = Pattern.compile(
      "\\bgetClass\\s*\\(\\s*\\)");
static final Pattern CHAINED_CLASS_LITERAL_RECEIVER = Pattern.compile(
      "\\b[A-Za-z_$][\\w$.]*\\s*\\.\\s*class");
static final Pattern CHAINED_SIMPLE_RECEIVER = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$]*)\\s*\\.\\s*"
          + "(?:getDeclaredMethod|getMethod|getDeclaredConstructor|getConstructor)\\s*\\(");
static final Pattern CLASS_FOR_NAME_PREFIX = Pattern.compile(
      "^([A-Za-z_$][\\w$]*|java\\.lang\\.Class)\\s*\\.\\s*forName\\s*\\(");
static final Pattern THIS_RECEIVER_CALL = Pattern.compile(
      "\\bthis\\s*\\.\\s*([A-Za-z_$][\\w$]*)\\s*\\.\\s*"
          + "(loadClass|getDeclaredMethod|getMethod|getDeclaredConstructor|getConstructor|newInstance|invoke)\\s*\\(");
static final Pattern QUALIFIED_THIS_RECEIVER_CALL = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$.]*)\\s*\\.\\s*this\\s*\\."
          + "\\s*([A-Za-z_$][\\w$]*)\\s*\\.\\s*"
          + "(loadClass|getDeclaredMethod|getMethod|getDeclaredConstructor|getConstructor|newInstance|invoke)"
          + "\\s*\\(");
static final Pattern PROXY_INTERFACES = Pattern.compile(
      "new\\s+Class\\s*<[^>]*>\\s*\\[\\s*\\]\\s*\\{([^}]*)\\}");
// CodeRabbit PR-#325 round-3: the classes include `$` — a literal
//    // match or rejected-name skip that stops before `$` restarts INSIDE a
//    // Java identifier (`demo . Foo$Bar . class` emitted `Bar`);
//    // complete identifiers are consumed whole.
    static final Pattern CLASS_LITERAL = Pattern.compile(
    "\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}.]*+"
        + "(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\p{javaJavaIdentifierPart}.]*+){0,64}");

  /**
   * #300 REVIEW_300_01 (impl-review finding 1): CLASS_LITERAL is the
   * MAXIMAL possessive name match — an in-regex required {@code .class}
   * suffix cannot be combined with possessive tails (the tail eats the
   * dot and cannot give it back), and a non-possessive copy HANGS on
   * tight-dot failure input (probe: {@code a} + {@code .a}×2000 with no
   * {@code .class}, killed at 20s). The consumer post-checks: a match
   * whose normalized text ends with {@code .class} names the literal's
   * type (minus the suffix); anything else (every plain identifier the
   * maximal pattern also matches) declines. Returns null when the match
   * carries no class literal or the stripped name is malformed.
   */
  static String classLiteralName(String match) {
    String normalized = normalizeAnnotationText(match);
    if (!normalized.endsWith(".class")) {
      return null;
    }
    String name = normalized.substring(0, normalized.length() - ".class".length());
    return name.isEmpty() || name.endsWith(".")
        || !isValidQualifiedName(name) ? null : name;
  }

  /**
   * #300: the normalized (whitespace-stripped, dot-adjacent-only) capture
   * of one annotation-name matcher match, or null when the capture is a
   * malformed qualified name or continues past the ws-join bound — the
   * caller declines the occurrence (abstention is the safe direction).
   */
  static String normalizedAnnotationCapture(String rawCapture, String text, int matchEnd) {
    if (rawCapture == null) {
      return null;
    }
    String normalized = normalizeAnnotationText(rawCapture);
    if (normalized.isEmpty() || !isValidQualifiedName(normalized)) {
      return null;
    }
    Matcher continuation = DOT_JOIN_CONTINUATION.matcher(text);
    return continuation.region(matchEnd, text.length()).lookingAt()
        ? null : normalized;
  }

static final Pattern PROXY_CALL = Pattern.compile(
      "(?<![\\w$.])\\b([A-Za-z_$][\\w$]*|java\\.lang\\.reflect\\.Proxy)"
          + "\\s*\\.\\s*newProxyInstance\\s*\\(");
static final Pattern THIS_PROXY_CALL = Pattern.compile(
      "(?<![\\w$.])\\bthis\\s*\\.\\s*([A-Za-z_$][\\w$]*)"
          + "\\s*\\.\\s*newProxyInstance\\s*\\(");
static final Pattern QUALIFIED_THIS_PROXY_CALL = Pattern.compile(
      "(?<![\\w$.])([A-Za-z_$][\\w$.]*)\\s*\\.\\s*this\\s*\\."
          + "\\s*([A-Za-z_$][\\w$]*)\\s*\\.\\s*newProxyInstance\\s*\\(");
static final Pattern UNQUALIFIED_PROXY_CALL = Pattern.compile(
      "\\bnewProxyInstance\\s*\\(");
static final Pattern STATIC_PROXY_IMPORT = Pattern.compile(
      "(?m)^\\s*import\\s+static\\s+java\\.lang\\.reflect\\.Proxy\\.(?:newProxyInstance|\\*)\\s*;");
static final Pattern INJECT_FIELD = Pattern.compile(
    // #246 item C + §CR1 P2 + §CR2 Q3 (impl-review F8): the field's
    // INJECT_FIELD scanner — re-split twice since the original (the
    // 5-group intermediate was superseded). The CURRENT layout is
    // FOUR groups: (1) mixed lead (annotations INTERLEAVED with
    // modifier words), (2) trailing modifiers, (3) type, (4) name;
    // the terminator is retained.
    // #246 §CR1 P2 (CR-4) + §CR2 Q3 (CR 4898901356): the MIXED-PREFIX
    // lead — repeated clusters of (optional modifiers + ONE
    // annotation), >=1 annotation mandatory (JLS 8.3 permits any
    // annotation/modifier interleaving). The §CR2 de-nesting removed
    // the inner annotation-+: one annotation per outer repetition
    // (adjacent annotations consume two reps) — the nested form was
    // ambiguous and catastrophic-backtracking-prone (CR's probe:
    // 840ms vs 9ms at 800 annotations; the plan-review round's:
    // 146ms vs 0.62ms). Language byte-identical across the 44-shape
    // probe. DISTINCT capture groups: (1) mixed lead (annotations
    // INTERLEAVED with modifier words — hasModifier is safe on it:
    // the §F chain masks annotation arguments and the P3/Q2 boundary
    // ignores identifier-interior hits), (2) trailing modifiers,
    // (3) type, (4) name; the terminator is retained (the
    // annotated-loop-variable shape is a declared pre-existing
    // non-invariant with the #243 boundary link — the round-1 fold
    // F7 receipt, never a no-match claim).
    // #246 §CR4 U2 (CR 4901957379): the arg interior is PAREN-FREE
    // outside bounded groups — with the old [^;{}]* interior the arg
    // could backtrack-close at a LATER ')' (e.g. the next field's
    // @Inject()), eating an empty method body {} as one brace group
    // and attributing the helper's 'static' to the field. The
    // alternation now admits one NESTING LEVEL each of parens/braces
    // (nested annotation args — @Foo(role = @Role("x")), the in-repo
    // escaped-quote mirror-parity cell; the * repetition admits any
    // COUNT of one-level groups, interleaved), semicolons stay
    // excluded everywhere (the terminator's load-bearing constraint).
    // Residuals (documented, #243 link, RESOLUTION-246 §CR4, the
    // impl-review round-1 corrected boundary): any UNPARSEABLE args
    // (a ')' inside a scalar or nested string, paren nesting 2+ deep,
    // a brace inside a paren) take the args-skip path — the
    // annotation drops OUT of group 1, and the FIELD VANISHES
    // whenever every injection annotation precedes the FIRST
    // unparseable one (no restart exists behind it — probed:
    // @Inject @Resource(name = "a)b") @Bar(1) H f; loses a Spring-
    // observed field mid-sequence); the bare-mint recovery half needs
    // an injection annotation at-or-after the LAST unparseable one.
    // Fail-closed, NOT a safe-direction wave-off; any fix is #243
    // scope.
    // #246 §CR5 V1+R5-F1 (CR 4902920333's MAJOR): BOTH repetition
    // quantifiers are BOUNDED — the arg alternation {0,63} and the lead
    // {1,31} — because java.util.regex's Loop/GroupHead nodes
    // recurse per repetition: an unbounded arm SOEs at ~650-900 reps
    // on a 1m stack (probe: 800 in-string '()' pairs, or 850 adjacent
    // annotations; both reproduced). The bounds sit >=5x below the
    // measured onset; every realistic shape is under them (800
    // SEPARATE one-annotation fields are 1 lead rep each). Above-cap
    // shapes fail closed: >63 nested one-level groups in one arg
    // list, or >31 annotations on one field — beyond any real-world
    // Java; above-cap garbage-span restarts cannot fabricate names
    // (k167 pins the restart re-anchoring). The modifier-'*' loop SOEs
    // only on non-compiling input (~3200 reps) — declared residual.
    // #300 CodeRabbit PR-#325 fold: the lead tightens {1,127} -> {1,31}
    // and the annotation-name ws-joins cap at {0,7}
    // (WS_QUALIFIED_NAME_DISCOVERY): the per-rep stack cost grew with
    // the join loop, and the ACCUMULATED depth (annotations x joins)
    // is what overflows — the bot's probe: 20 annotations x 60 joins
    // SOE at 1MB worker stacks (10 x 60 clean; onset ~1200 joins). The
    // 31 x 7 worst case sits 5.5x below onset; compact annotations
    // keep the pre-#300 per-rep cost (0 join iterations), and the
    // k167 restart mechanism is bound-generic (a >31-annotation pile
    // re-anchors on the tail 31-window and still mints).
    "(?ms)((?:(?:(?:public|protected|private|static|final|transient|volatile)\\s+)*(?:(?:"
        + STRIP_ANNOTATION_NAME_DISCOVERY
        + ")(?:\\s*\\([^;{}()]*+(?:(?:\\([^;{}()]*+\\)|\\{[^;{}]*+\\})[^;{}()]*+){0,63}+\\))?\\s*)){1,31})"
        + "((?:(?:public|protected|private|static|final|transient|volatile)\\s+)*)"
        + "([\\w.$<>?,\\[\\] ]+)\\s+(\\w+)\\s*(?:=[^;]*)?;");
static final Set<String> NON_QUALIFIER_ANNOTATIONS = Set.of(
      "Inject", "Autowired", "Resource", "Value", "Bean", "Produces", "Observes",
      "Service", "Component", "Repository", "Controller", "RestController", "Configuration",
      "ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped", "Dependent",
      "Singleton", "Alternative", "Priority", "Primary", "Profile", "Conditional",
      "ConditionalOnBean", "ConditionalOnMissingBean", "ConditionalOnClass",
      "ConditionalOnMissingClass", "ConditionalOnProperty", "ConditionalOnExpression",
      "Transactional", "Async", "Cacheable", "CachePut", "CacheEvict", "PreAuthorize",
      "PostAuthorize", "Secured", "RolesAllowed", "Retryable", "CircuitBreaker", "Validated",
      "Lazy",
      "Path", "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS", "RequestMapping",
      "GetMapping", "PostMapping", "PutMapping", "PatchMapping", "DeleteMapping", "RequestMethod",
      "Consumes", "Override", "SuppressWarnings");
static final Set<String> CDI_SCOPES = Set.of(
      "ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped", "Dependent",
      "Singleton");
static final Set<String> CDI_NORMAL_SCOPES = Set.of(
      "ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped");
static final Set<String> JAVA_LANG_TYPES = Set.of(
      "Appendable", "AutoCloseable", "Boolean", "Byte", "Character", "CharSequence",
      "Class", "Cloneable", "Comparable", "Double", "Enum", "Exception", "Float",
      "ClassLoader", "Integer", "Iterable", "Long", "Math", "Number", "Object", "Record", "Runnable",
      "RuntimeException", "Short", "StrictMath", "String", "Thread", "Throwable", "Void");
static final Map<String, String> KNOWN_CLASSLOADER_SUPERTYPES = Map.of(
      "java.net.URLClassLoader", "java.security.SecureClassLoader",
      "java.security.SecureClassLoader", "java.lang.ClassLoader",
      "jdk.internal.loader.BuiltinClassLoader", "java.security.SecureClassLoader",
      "jdk.internal.loader.ClassLoaders$AppClassLoader", "jdk.internal.loader.BuiltinClassLoader",
      "jdk.internal.loader.ClassLoaders$PlatformClassLoader", "jdk.internal.loader.BuiltinClassLoader");
static final Set<String> KNOWN_JDK_TYPE_NAMES = Set.of(
      "java.lang.Class",
      "java.lang.ClassLoader",
      "java.lang.reflect.Method",
      "java.lang.reflect.Constructor",
      "java.lang.reflect.InvocationHandler",
      "java.lang.reflect.Proxy",
      "java.net.URLClassLoader",
      "java.security.SecureClassLoader");
static final Set<String> JAVA_PRIMITIVE_TYPES = Set.of(
      "boolean", "byte", "char", "short", "int", "long", "float", "double", "void");
static final Set<String> CDI_PRODUCER_ANNOTATIONS = Set.of(
      "jakarta.enterprise.inject.Produces", "javax.enterprise.inject.Produces");
static final Map<String, List<String>> SPRING_ROUTE_ANNOTATION_TYPES = Map.of(
      "RequestMapping", List.of("org.springframework.web.bind.annotation.RequestMapping"),
      "GetMapping", List.of("org.springframework.web.bind.annotation.GetMapping"),
      "PostMapping", List.of("org.springframework.web.bind.annotation.PostMapping"),
      "PutMapping", List.of("org.springframework.web.bind.annotation.PutMapping"),
      "PatchMapping", List.of("org.springframework.web.bind.annotation.PatchMapping"),
      "DeleteMapping", List.of("org.springframework.web.bind.annotation.DeleteMapping"),
      "RestController", List.of("org.springframework.web.bind.annotation.RestController"));
static final Map<String, List<String>> SPRING_PROXY_ANNOTATION_TYPES = Map.ofEntries(
      Map.entry("Transactional", List.of(
          "org.springframework.transaction.annotation.Transactional",
          "jakarta.transaction.Transactional",
          "javax.transaction.Transactional")),
      Map.entry("Async", List.of("org.springframework.scheduling.annotation.Async")),
      Map.entry("Cacheable", List.of("org.springframework.cache.annotation.Cacheable")),
      Map.entry("CachePut", List.of("org.springframework.cache.annotation.CachePut")),
      Map.entry("CacheEvict", List.of("org.springframework.cache.annotation.CacheEvict")),
      Map.entry("PreAuthorize", List.of("org.springframework.security.access.prepost.PreAuthorize")),
      Map.entry("PostAuthorize", List.of("org.springframework.security.access.prepost.PostAuthorize")),
      Map.entry("Secured", List.of("org.springframework.security.access.annotation.Secured")),
      Map.entry("RolesAllowed", List.of(
          "jakarta.annotation.security.RolesAllowed",
          "javax.annotation.security.RolesAllowed")),
      Map.entry("Retryable", List.of("org.springframework.retry.annotation.Retryable")),
      Map.entry("CircuitBreaker", List.of(
          "io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker")),
      Map.entry("Validated", List.of("org.springframework.validation.annotation.Validated")),
      Map.entry("TransactionalEventListener", List.of(
          "org.springframework.transaction.event.TransactionalEventListener")));
static final Map<String, List<String>> SPRING_BEAN_ANNOTATION_TYPES = Map.ofEntries(
      Map.entry("Service", List.of("org.springframework.stereotype.Service")),
      Map.entry("Component", List.of("org.springframework.stereotype.Component")),
      Map.entry("Repository", List.of("org.springframework.stereotype.Repository")),
      Map.entry("Configuration", List.of("org.springframework.context.annotation.Configuration")),
      Map.entry("Controller", List.of("org.springframework.stereotype.Controller")),
      Map.entry("RestController", List.of("org.springframework.web.bind.annotation.RestController")),
      Map.entry("Named", List.of("jakarta.inject.Named", "javax.inject.Named")),
      Map.entry("Bean", List.of("org.springframework.context.annotation.Bean")),
      Map.entry("Qualifier", List.of("org.springframework.beans.factory.annotation.Qualifier")),
      Map.entry("Resource", List.of("jakarta.annotation.Resource", "javax.annotation.Resource")),
      Map.entry("Primary", List.of("org.springframework.context.annotation.Primary")),
      Map.entry("Profile", List.of("org.springframework.context.annotation.Profile")),
      Map.entry("Conditional", List.of("org.springframework.context.annotation.Conditional")),
      Map.entry("ConditionalOnBean", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnBean")),
      Map.entry("ConditionalOnMissingBean", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean")),
      Map.entry("ConditionalOnClass", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnClass")),
      Map.entry("ConditionalOnMissingClass", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass")),
      Map.entry("ConditionalOnProperty", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnProperty")),
      Map.entry("ConditionalOnExpression", List.of(
          "org.springframework.boot.autoconfigure.condition.ConditionalOnExpression")),
      Map.entry("Lazy", List.of("org.springframework.context.annotation.Lazy")));
static final Set<String> SPRING_PROXY_ANNOTATIONS =
      Set.copyOf(SPRING_PROXY_ANNOTATION_TYPES.keySet());
static final String SPRING_COMMAND_LINE_RUNNER =
      "org.springframework.boot.CommandLineRunner";
static final Map<String, String> SPRING_DATA_REPOSITORY_CONTRACTS = Map.ofEntries(
      Map.entry("org.springframework.data.repository.Repository", "Repository"),
      Map.entry("org.springframework.data.repository.CrudRepository", "CrudRepository"),
      Map.entry("org.springframework.data.jpa.repository.JpaRepository", "JpaRepository"),
      Map.entry("org.springframework.data.repository.PagingAndSortingRepository", "PagingAndSortingRepository"),
      Map.entry("org.springframework.data.repository.ListCrudRepository", "ListCrudRepository"),
      Map.entry("org.springframework.data.repository.ListPagingAndSortingRepository", "ListPagingAndSortingRepository"),
      Map.entry("org.springframework.data.repository.reactive.ReactiveCrudRepository", "ReactiveCrudRepository"),
      Map.entry("org.springframework.data.repository.reactive.ReactiveSortingRepository", "ReactiveSortingRepository"),
      Map.entry("org.springframework.data.repository.reactive.RxJava2CrudRepository", "RxJava2CrudRepository"),
      Map.entry("org.springframework.data.repository.reactive.RxJava3CrudRepository", "RxJava3CrudRepository"));
static final List<String> SPRING_DATA_CRUD_METHODS = List.of(
      "save", "saveAll", "findById", "existsById", "findAll", "findAllById", "count",
      "deleteById", "delete", "deleteAllById", "deleteAll");
static final List<String> SPRING_DATA_JPA_METHODS = List.of(
      "save", "saveAll", "findById", "existsById", "findAll", "findAllById", "count",
      "deleteById", "delete", "deleteAllById", "deleteAll", "flush", "saveAndFlush",
      "saveAllAndFlush", "deleteAllInBatch", "deleteAllByIdInBatch", "getOne", "getById",
      "getReferenceById");
static final Set<String> SPRING_DATA_JPA_METHODS_REMOVED_IN_BOOT_3 = Set.of(
      "getOne", "getById");
static final Set<String> SPRING_DATA_JPA_METHODS_ADDED_IN_2_5 = Set.of(
      "getById", "saveAllAndFlush", "deleteAllByIdInBatch");
static final Set<String> SPRING_DATA_JPA_METHODS_ADDED_IN_2_7 = Set.of(
      "getReferenceById");
static final Map<String, List<String>> SPRING_DATA_GUARANTEED_CONTRACT_METHODS = Map.ofEntries(
      Map.entry("CrudRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("ListCrudRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("ReactiveCrudRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("RxJava2CrudRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("RxJava3CrudRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("PagingAndSortingRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("ListPagingAndSortingRepository", SPRING_DATA_CRUD_METHODS),
      Map.entry("JpaRepository", SPRING_DATA_JPA_METHODS));
static final Set<String> SPRING_DATA_REPOSITORY_CONFIGURATION_ANNOTATIONS = Set.of(
      "org.springframework.data.jpa.repository.config.EnableJpaRepositories");
static final Set<String> SPRING_DATA_QUERY_ANNOTATIONS = Set.of(
      "org.springframework.data.jpa.repository.Query");
static final Map<String, Set<Integer>> SPRING_DATA_CONTRACT_METHOD_ARITIES = Map.ofEntries(
      Map.entry("save", Set.of(1)),
      Map.entry("saveAll", Set.of(1)),
      Map.entry("findById", Set.of(1)),
      Map.entry("existsById", Set.of(1)),
      Map.entry("findAll", Set.of(0)),
      Map.entry("findAllById", Set.of(1)),
      Map.entry("count", Set.of(0)),
      Map.entry("deleteById", Set.of(1)),
      Map.entry("delete", Set.of(1)),
      Map.entry("deleteAllById", Set.of(1)),
      Map.entry("deleteAll", Set.of(0, 1)),
      Map.entry("flush", Set.of(0)),
      Map.entry("saveAndFlush", Set.of(1)),
      Map.entry("saveAllAndFlush", Set.of(1)),
      Map.entry("deleteAllInBatch", Set.of(1)),
      Map.entry("deleteAllByIdInBatch", Set.of(1)),
      Map.entry("getOne", Set.of(1)),
      Map.entry("getById", Set.of(1)),
      Map.entry("getReferenceById", Set.of(1)));

  /** Returns the contract parameter-count shapes for one guaranteed method name. */
  static Set<Integer> springDataContractMethodArities(String methodName) {
    return SPRING_DATA_CONTRACT_METHOD_ARITIES.getOrDefault(methodName, Set.of());
  }
static final List<String> SUPPORTED_HTTP_METHODS =
      List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");

  final AnalysisContext context;
  List<SourceFile> files;
  Set<String> declaredTypeNames;
  private Map<Path, AnalysisContext.SourceRoot> selectedEntries;
  private Map<Path, AnalysisContext.SourceRoot> skippedSymbolicLinks;
  private List<RootWalkOutcome> rootOutcomes;

  SourceMetadataScannerState(AnalysisContext context) {
    this.context = Objects.requireNonNull(context, "analysis context");
  }

  abstract SourceFile read(Path path, AnalysisContext.SourceRoot root);


  /**
   * Loads and caches Java source files from included roots. The walk and
   * its filters live in {@link #selectEntries()} (cached separately so
   * issue #232's link recording can observe the SAME walk); the read
   * stage below is behavior-identical to the pre-#232 walk.
   */
  List<SourceFile> files() {
    if (files != null) {
      return files;
    }
    List<SourceFile> result = new ArrayList<>(selectedEntries().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .map(entry -> read(entry.getKey(), entry.getValue()))
        .toList());
    result.sort(Comparator.comparing(SourceFile::displayPath));
    files = List.copyOf(result);
    return files;
  }

  /**
   * Issue #232: entries the walk YIELDED but that contribute nothing — a
   * symlink the plain walk is never going to traverse (a link to a
   * directory, or a dangling link; a symlink to a regular file falls
   * through to the selection filters and, when its own NAME ends in
   * .java, CONTRIBUTES — probe-verified). Keyed
   * by absolute normalized link path, owned by the most specific walked
   * root (roots walk most-specific-first and the first recording wins,
   * mirroring how {@code includesSourceFile} attributes files).
   */
  Map<Path, AnalysisContext.SourceRoot> skippedSymbolicLinks() {
    if (skippedSymbolicLinks == null) {
      selectEntries();
    }
    return skippedSymbolicLinks;
  }

  /**
   * Issue #233: whether the walk selected zero source files — the
   * observable behind the empty-scan diagnostic (empty on disk and
   * emptied by the #68 most-specific-root filter reach the same result).
   */
  boolean selectedEntriesEmpty() {
    return selectedEntries().isEmpty();
  }

  private Map<Path, AnalysisContext.SourceRoot> selectedEntries() {
    if (selectedEntries == null) {
      selectEntries();
    }
    return selectedEntries;
  }

  /**
   * Issue #237 item C: one included root's outcome inside the cached
   * walk — the walk-time truth that replaces the #207 pre-check's
   * separate disk probes. Probed in the pre-check's exact order: a
   * symbolic link at the root path is SYMLINKED (the plain walk does
   * not follow a link start — probe-verified, #207 round 2), a
   * non-directory is NOT_PRESENT, everything else was walked. One
   * outcome PER ROOT RECORD (not per declaredPath): duplicate
   * declarations backed by different paths each keep their own.
   */
  enum RootWalkState { SYMBOLIC_LINK, NOT_PRESENT, WALKED }

  record RootWalkOutcome(AnalysisContext.SourceRoot root, RootWalkState state) {}

  /**
   * The walk's own per-root classification, probe order mirroring the
   * deleted #207 pre-check exactly (PMD CognitiveComplexity placement,
   * #237 GREEN): the symbolic-link probe fires first — the plain walk
   * does not follow a link start — then the directory probe.
   */
  private static RootWalkState rootWalkState(AnalysisContext.SourceRoot root) {
    if (Files.isSymbolicLink(root.path())) {
      return RootWalkState.SYMBOLIC_LINK;
    }
    return Files.isDirectory(root.path()) ? RootWalkState.WALKED : RootWalkState.NOT_PRESENT;
  }

  /**
   * Issue #237 item C: the per-record root outcomes of the cached walk
   * — the single root-state truth feeding the #207 codes and the #233
   * all-present conjunct in {@code AdapterScanDiagnostics}. Forcing
   * this accessor is walk-only (no file content is read).
   */
  List<RootWalkOutcome> walkRootOutcomes() {
    if (rootOutcomes == null) {
      selectEntries();
    }
    return rootOutcomes;
  }

  private void selectEntries() {
    Map<Path, AnalysisContext.SourceRoot> walked = new LinkedHashMap<>();
    Map<Path, AnalysisContext.SourceRoot> skipped = new LinkedHashMap<>();
    List<RootWalkOutcome> outcomes = new ArrayList<>();
    List<AnalysisContext.SourceRoot> declared =
        context.declaredRootsBySpecificity();
    Set<Path> declaredRootPaths = new HashSet<>();
    for (AnalysisContext.SourceRoot root : declared) {
      declaredRootPaths.add(root.path().toAbsolutePath().normalize());
    }
    for (AnalysisContext.SourceRoot root :
        AnalysisContext.rootsBySpecificity(context.includedSourceRoots())) {
      // Issue #237 item C: record the walk's own root-state truth per
      // RECORD (probe order mirroring the #207 pre-check exactly: the
      // symbolic-link probe fires first) — the silent `continue` below
      // is now visible to the diagnostics through walkRootOutcomes().
      RootWalkState state = rootWalkState(root);
      outcomes.add(new RootWalkOutcome(root, state));
      if (state != RootWalkState.WALKED) {
        continue;
      }
      try {
        // Review round 1: no sorted() — within ONE walk every path key is
        // unique, so sorting cannot change putIfAbsent winners; across
        // overlapping roots the root loop's most-specific-first order
        // governs attribution, and the read stage re-sorts by key. The
        // old filter-then-sort buffered only selected files; sorting the
        // full entry stream (pre-round-1) would have buffered every
        // directory entry as well. The stream-open policy (#237 item A)
        // lives in SourceRootWalkSupport.walkTree; the filter order and
        // recording below are this site's own and stay unchanged.
        SourceRootWalkSupport.walkTree(root.path(), false, path -> {
          if (Files.isSymbolicLink(path) && !Files.isRegularFile(path)) {
            // Issue #232: record the skip instead of continuing
            // silently — but never for an entry that is itself a
            // declared root path (a symlinked declared root is #207's
            // cell, and recording it here would double-fire the same
            // link) and never inside a declared subtree the #68 filter
            // already excludes (its content governs nothing in the
            // scan).
            if (!declaredRootPaths.contains(path.toAbsolutePath().normalize())
                && context.includesSourceFile(path, declared)) {
              skipped.putIfAbsent(path.toAbsolutePath().normalize(), root);
            }
            return;
          }
          // Issue #232: the selection filters are unchanged — a symlink
          // to a regular .java file falls through and contributes.
          if (Files.isRegularFile(path)
              && path.toString().endsWith(".java")
              && !SourceRootWalkSupport.isDescriptorSource(path)
              && context.includesSourceFile(path, declared)) {
            walked.putIfAbsent(path.toAbsolutePath().normalize(), root);
          }
        });
      } catch (IOException error) {
        throw new IllegalStateException("cannot scan source root " + root.path(), error);
      }
    }
    selectedEntries = walked;
    skippedSymbolicLinks = skipped;
    rootOutcomes = List.copyOf(outcomes);
  }

  record DynamicSite(int offset, String symbol, String target) {}

  enum ChainedReceiverKind {
    CLASS_FOR_NAME,
    THIS_CLASS_FOR_NAME,
    QUALIFIED_THIS_CLASS_FOR_NAME,
    THIS_FIELD,
    QUALIFIED_THIS_FIELD,
    GET_CLASS,
    CLASS_LITERAL,
    SIMPLE
  }

  record ChainedReceiver(
      int start, int end, String expression, ChainedReceiverKind kind) {}

  record ChainedLookup(int methodStart, int closing) {}

  record TypeInfo(String kind, String name, int start, int end) {}

  record TypeVariableBounds(List<String> bounds, int declarationOffset) {}

  record AnonymousType(int start, int end) {}

  record TypeReference(SourceFile file, TypeInfo type) {}

  record FieldReference(String type, SourceFile file, int offset) {}

  record VisibleField(FieldReference reference, int distance) {}

  record LocalDeclaration(String type, String initializer, int start, int initializerOffset) {}

  record DeclarationScope(int start, int end) {}

  record ForScope(int opening, int bodyStart, int end, boolean enhanced) {}

  record SourceFile(
      Path path,
      String displayPath,
      String source,
      String structuralSource,
      String packageName,
      String typeName,
      String simpleTypeName,
      int typeDeclarationStart,
      boolean generated,
      boolean implicitClass) {
    String classAnnotationBlock() {
      return structuralSource.substring(0, Math.min(typeDeclarationStart, structuralSource.length()));
    }

    int lineAt(int offset) {
      if (offset <= 0) {
        return 1;
      }
      int line = 1;
      for (int index = 0; index < Math.min(offset, source.length()); index++) {
        if (source.charAt(index) == '\n') {
          line++;
        }
      }
      return line;
    }
  }

  record MethodInfo(
      String name,
      String parameters,
      String annotationBlock,
      int start,
      int end,
      int line,
      String returnType) {
    MethodInfo(String name, String parameters, String annotationBlock, int start, int end, int line) {
      this(name, parameters, annotationBlock, start, end, line, "");
    }

    boolean hasAnnotation(String name) {
      return SourceMetadataScanner.hasAnnotation(annotationBlock, name);
    }
  }

  record Route(
      SourceFile file,
      MethodInfo method,
      String httpMethod,
      String path,
      List<String> consumes,
      List<String> produces,
      List<String> headers,
      List<String> parameters,
      List<String> symbols,
      JavacAbstentionEvidence valuesAbstention) {

    Route {
      valuesAbstention = valuesAbstention == null
          ? JavacAbstentionEvidence.NONE : valuesAbstention;
    }
  }

  record Parameter(String type, String name, List<String> qualifiers) {
    Parameter(String type, String name) {
      this(type, name, List.of());
    }

    Parameter {
      qualifiers = List.copyOf(qualifiers == null ? List.of() : qualifiers);
    }
  }

  record InjectionPoint(
      SourceFile file,
      List<Parameter> parameters,
      int line,
      int sourceOffset,
      String ownerType,
      String member,
      String kind,
      List<String> qualifiers,
      JavacAbstentionEvidence qualifierAbstention,
      JavacAbstentionEvidence wildcardMint) {
    InjectionPoint(SourceFile file, List<Parameter> parameters, int line) {
      this(file, parameters, line, 0, file.typeName(), "<init>", "constructor",
          List.of(), JavacAbstentionEvidence.NONE, JavacAbstentionEvidence.NONE);
    }

    InjectionPoint {
      parameters = List.copyOf(parameters == null ? List.of() : parameters);
      qualifiers = List.copyOf(qualifiers == null ? List.of() : qualifiers);
      qualifierAbstention = qualifierAbstention == null
          ? JavacAbstentionEvidence.NONE : qualifierAbstention;
      // #302 D1 marker: the DEDICATED visibility-only wildcard channel,
      // mirroring qualifierAbstention's null-default (the
      // BeanCandidate.profileWildcard dedicated-field precedent) —
      // NEVER the fail-closed qualifierAbstention slot.
      wildcardMint = wildcardMint == null
          ? JavacAbstentionEvidence.NONE : wildcardMint;
    }
  }

  record BeanCandidate(
      SourceFile file,
      Set<String> contracts,
      String kind,
      String candidateId,
      String candidateType,
      List<String> qualifiers,
      List<String> profiles,
      List<String> conditions,
      boolean alternative,
      boolean primary,
      String producerMethod,
      String producerSignature,
      String producerParameters,
      JavacAbstentionEvidence producerTypeAbstention,
      JavacAbstentionEvidence mirrorAbstention,
      JavacAbstentionEvidence qualifierAbstention,
      JavacAbstentionEvidence profileAbstention,
      JavacAbstentionEvidence conditionAbstention,
      JavacAbstentionEvidence kindAbstention,
      JavacAbstentionEvidence profileWildcard,
      JavacAbstentionEvidence conditionWildcard,
      String ownerType) {
    BeanCandidate(SourceFile file, Set<String> contracts, String kind) {
      this(
          file,
          contracts,
          kind,
          file.typeName(),
          file.typeName(),
          List.of(),
          List.of(),
          List.of(),
          false,
          false,
          null,
          null,
          null,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          JavacAbstentionEvidence.NONE,
          file.typeName());
    }

    BeanCandidate {
      contracts = Set.copyOf(contracts == null ? Set.of() : contracts);
      qualifiers = List.copyOf(qualifiers == null ? List.of() : qualifiers);
      profiles = List.copyOf(profiles == null ? List.of() : profiles);
      conditions = List.copyOf(conditions == null ? List.of() : conditions);
      producerTypeAbstention = producerTypeAbstention == null
          ? JavacAbstentionEvidence.NONE : producerTypeAbstention;
      mirrorAbstention =
          mirrorAbstention == null ? JavacAbstentionEvidence.NONE : mirrorAbstention;
      qualifierAbstention =
          qualifierAbstention == null ? JavacAbstentionEvidence.NONE : qualifierAbstention;
      profileAbstention =
          profileAbstention == null ? JavacAbstentionEvidence.NONE : profileAbstention;
      conditionAbstention =
          conditionAbstention == null ? JavacAbstentionEvidence.NONE : conditionAbstention;
      kindAbstention =
          kindAbstention == null ? JavacAbstentionEvidence.NONE : kindAbstention;
      profileWildcard =
          profileWildcard == null ? JavacAbstentionEvidence.NONE : profileWildcard;
      conditionWildcard =
          conditionWildcard == null ? JavacAbstentionEvidence.NONE : conditionWildcard;
    }

    boolean producer() {
      return producerMethod != null && !producerMethod.isBlank();
    }

    String target() {
      return producer()
          ? ownerType + "#" + producerMethod
          : ownerType + "#<init>";
    }
  }

  record ProxyTarget(
      SourceFile file,
      MethodInfo method,
      String candidateId,
      String proxyKind,
      boolean normalScoped) {
    ProxyTarget(SourceFile file, MethodInfo method) {
      this(file, method, file.typeName(), "source", true);
    }
  }

  record GeneratedMethod(SourceFile file, MethodInfo method) {}

  record LifecycleMethod(
      SourceFile file,
      MethodInfo method,
      String declaringType,
      String kind,
      List<String> annotationSymbols) {}

  /** Issue #84: one framework-invoked entrypoint root (listener/scheduled/main). */
  record FrameworkEntrypointMethod(
      SourceFile file,
      MethodInfo method,
      String declaringType,
      String kind,
      String mechanism,
      List<String> symbols) {
    FrameworkEntrypointMethod {
      symbols = List.copyOf(symbols == null ? List.of() : symbols);
    }
  }

  /** Issue #94 §2: one Quartz registrar call site (the @Bean-JobDetail seam). */
  record RegistrarSite(
      SourceFile file,
      int line,
      String spelling,
      String jobType) {}

  /** Issue #94 §2: one Quartz job entrypoint with all its registrar sites. */
  record QuartzJobEntrypoint(
      FrameworkEntrypointMethod entry,
      List<RegistrarSite> registrarSites) {
    QuartzJobEntrypoint {
      registrarSites =
          List.copyOf(registrarSites == null ? List.of() : registrarSites);
    }
  }

  record RepositoryMethod(
      String name, String signature, boolean guaranteed,
      JavacAbstentionEvidence abstention) {
    RepositoryMethod(String name, String signature, boolean guaranteed) {
      this(name, signature, guaranteed, JavacAbstentionEvidence.NONE);
    }

    RepositoryMethod {
      abstention = abstention == null ? JavacAbstentionEvidence.NONE : abstention;
    }

    String identity() {
      return guaranteed ? name : signature;
    }
  }

  /** A configured repository base class, with its analysis-scope resolution. */
  record RepositoryBaseClass(
      String configuredType,
      boolean applicationScoped,
      boolean referenceResolved,
      String sourcePath,
      String sourceSpelling) {}

  /** A repository fragment composition: custom interface plus its Impl class. */
  record RepositoryFragment(
      String repositoryType,
      String fragmentType,
      String implementationType,
      List<RepositoryMethod> methods) {}

  record AnnotationOccurrence(String arguments, String source) {}

  record ParsedAnnotation(String name, String arguments, String source) {}
}
