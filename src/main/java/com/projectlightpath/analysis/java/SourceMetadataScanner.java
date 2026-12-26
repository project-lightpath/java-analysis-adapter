package com.projectlightpath.analysis.java;

import java.io.IOException;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.BeanCandidate;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Parameter;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Route;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Small, source-backed metadata reader for the bounded framework contract.
 *
 * <p>This is intentionally not a Java compiler or a general-purpose parser.
 * It only recognizes the annotation and descriptor shapes needed by the
 * checked-in Quarkus and Spring contracts. Anything outside those shapes is
 * left for the unresolved path rather than guessed.
 */
final class SourceMetadataScanner extends SourceMetadataScannerFrameworkSupport {

  SourceMetadataScanner(AnalysisContext context) {
    super(context);
  }

  /**
   * Issue #316/#317 (T-1/T-2 of #264 — the slot contract): the
   * collected abstention reasons for the CURRENT
   * {@link WildcardBindingResolution} adjudication. RESET at every
   * {@code adjudicate} entry, APPENDED to by the ladder (the
   * entry gate's UNKNOWN consults, rung 5's
   * {@code unreadable_binary_lookup}, and the wrapper's health-gate
   * merge on every UNPROVABLE verdict — see the
   * {@link WildcardBindingResolution} javadoc for the vocabulary),
   * and SNAPSHOTTED into the returned {@code Adjudication}
   * at adjudicate return — callers consume the snapshot and NEVER
   * read this field (the media lane interleaves its class/method
   * arms' evidence construction after both adjudications; a live
   * field would read a clobbered value). The reasons ride the route
   * marker evidence's diagnostics — fact-level visibility, never a
   * scan-global diagnostic (the #62 blast-radius rule).
   */
  List<String> wildcardEntryGateAbstentionReasons = List.of();

  /**
   * Issue #317 (T-2 of #264, PLAN-317 §2.3): the memoized
   * declared-root walk behind the universe health gate — the walk is
   * advisory-local (per-file and per-root fail-contained) and
   * expensive (a full walk of every declared root), so every consult
   * shares ONE instance per scanner. Synchronized: route scanning is
   * single-threaded per scanner, and the JUnit parallel lanes use
   * per-test scanners.
   */
  private AdvisoryDeclaredRootWalk declaredRootWalk;

  synchronized AdvisoryDeclaredRootWalk declaredRootWalk() {
    if (declaredRootWalk == null) {
      declaredRootWalk = new AdvisoryDeclaredRootWalk(context, this);
    }
    return declaredRootWalk;
  }

  /**
   * Issue #317 (T-2, the fresh-eyes round-1 MINOR 4): the memoized
   * health-reason list owned by {@link WildcardBindingUniverse} — a
   * pure function of immutable per-scan state (the declared binary
   * inputs plus the memoized declared-root walk), computed once per
   * scanner. Consulted/populated only through
   * {@code WildcardBindingUniverse.universeHealthReasons}.
   */
  List<String> wildcardUniverseHealthReasonsMemo;

  /**
   * Issue #246 item A: the owner value reported for a position inside an
   * ANONYMOUS class body (replacing the bare {@code "unknown"} string,
   * which collided with any real default-package class named
   * {@code unknown}). The marker starts with U+E000 (private use):
   * NOT a Java identifier character (JLS 3.8, no real class binary
   * name can contain it — every owner comparison against a real type
   * name is false by construction), NOT at-or-below U+0020 (a
   * {@code trim()} the string may pass through cannot strip the lead
   * codepoint into a new collidable string), and NOT a codepoint this
   * codebase already uses as a separator (unlike U+0000/U+0001,
   * which join dynamic-feature identities and key domains).
   *
   * <p>Consumed EAGERLY at three boundary classes (PLAN-246 SSA):
   * comparisons fail naturally (borrowing dies codebase-wide);
   * bean-model fact mints DECLINE an anonymous owner (never emit
   * garbage attribution); open-world observation renders go through
   * {@link #displayOwner(String)} so every pinned {@code unknown#...}
   * display stays byte-identical. The marker itself never appears in
   * any fact, evidence, candidate or diagnostic string (k148).
   */
  static final String ANONYMOUS_OWNER = "" + (char) 0xE000 + "anonymous";

  /** Issue #246 item A: true when the owner is the anonymous marker. */
  static boolean isAnonymousOwner(String owner) {
    return ANONYMOUS_OWNER.equals(owner);
  }

  /**
   * Issue #246 item A: the display spelling for an owner rendered into
   * output (open-world observation channels only — dynamic facts and
   * javac abstention identities). The anonymous marker renders as the
   * historical {@code unknown} display; every other owner renders
   * unchanged. Bean-model mints must DECLINE an anonymous owner, never
   * render it.
   */
  static String displayOwner(String owner) {
    return isAnonymousOwner(owner) ? "unknown" : owner;
  }


  List<Route> routes(AnalysisContext.Framework framework) {
    return FrameworkScanning.routes(this, framework);
  }

  /** Issue #84: message-listener entrypoint methods (per framework). */
  List<SourceMetadataScannerState.FrameworkEntrypointMethod> messageListenerMethods(
      AnalysisContext.Framework framework,
      Set<String> inactiveWitnessTypes) {
    return FrameworkEntrypointScanning.messageListenerMethods(
        this, framework, inactiveWitnessTypes);
  }

  /** Issue #84: scheduled-task entrypoint methods (per framework). */
  List<SourceMetadataScannerState.FrameworkEntrypointMethod> scheduledTaskMethods(
      AnalysisContext.Framework framework) {
    return FrameworkEntrypointScanning.scheduledTaskMethods(this, framework);
  }

  /** Issue #84: main-method entrypoints, Quarkus runner usage marked. */
  List<SourceMetadataScannerState.FrameworkEntrypointMethod> mainMethods() {
    return FrameworkEntrypointScanning.mainMethods(this);
  }

  /** Issue #94 §2: Quartz job entrypoints with their registrar sites. */
  List<SourceMetadataScannerState.QuartzJobEntrypoint> quartzJobEntrypoints(
      AnalysisContext.Framework framework) {
    return QuartzJobRegistrationScanning.quartzJobEntrypoints(this, framework);
  }

  /** Issue #266: SPI super-type entrypoint roots (the registry-b rows). */
  List<SourceMetadataScannerState.FrameworkEntrypointMethod> spiSuperTypeEntrypoints(
      AnalysisContext.Framework framework) {
    return SpiSuperTypeScanning.spiSuperTypeEntrypoints(this, framework);
  }

  List<InjectionPoint> injectionPoints(AnalysisContext.Framework framework) {
    return FrameworkScanning.injectionPoints(this, framework);
  }

  List<BeanCandidate> beanCandidates(AnalysisContext.Framework framework) {
    return FrameworkScanning.beanCandidates(this, framework);
  }

  List<DynamicFeature> dynamicFeatures() {
    return new DynamicScanning().dynamicFeatures();
  }

  /** Finds the interface array associated with one proxy construction site. */
static List<String> proxyInterfaceNames(String source, int proxyOffset) {
    int opening = source.indexOf('(', proxyOffset);
    if (opening < 0) {
      return List.of();
    }
    int closing = matchingDelimiter(source, opening, '(', ')');
    if (closing < 0) {
      return List.of();
    }
    List<String> arguments = splitTopLevelArguments(source.substring(opening + 1, closing));
    if (arguments.size() < 2) {
      return List.of();
    }
    Matcher interfaces = PROXY_INTERFACES.matcher(arguments.get(1));
    if (!interfaces.find()) {
      return List.of();
    }
    List<String> result = new ArrayList<>();
    // #300 REVIEW_300_01: the maximal possessive match carries the
    // whole `name.class` text; the post-check keeps the collection
    // selective (plain identifiers decline). CodeRabbit PR-#325 round-2
    // fold: a DECLINED match that continues dot-joined is an over-bound
    // name — the remainder of that name is skipped whole so a suffix can
    // never mint as an independent class literal (the region-controlled
    // loop replaces the find() restart that re-anchored inside the name).
    String interfaceNames = interfaces.group(1);
    Matcher literal = CLASS_LITERAL.matcher(interfaceNames);
    // Round-3: `$` included (complete identifiers), and the skip also
    // fires when the rejected match ENDED with a consumed dot (a tight
    // continuation dot eaten by a join tail) — the continuation probe
    // alone misses it and the find() restart mints the suffix.
    java.util.regex.Matcher nameTail =
        Pattern.compile("[\\p{javaJavaIdentifierPart}.\\s]*+").matcher(interfaceNames);
    java.util.regex.Matcher continuation = DOT_JOIN_CONTINUATION.matcher(interfaceNames);
    int search = 0;
    while (search < interfaceNames.length()) {
      literal.region(search, interfaceNames.length());
      if (!literal.find()) {
        break;
      }
      String name = classLiteralName(literal.group());
      int matchEnd = literal.end();
      boolean consumedDot = literal.group().endsWith(".");
      // CodeRabbit PR-#325 round-4: the continuation check is NOT gated on
      // the name being null — an ACCEPTED literal followed by a
      // continuation is a truncated fabrication (the over-bound match
      // happened to end in `.class` mid-name) and skips its suffix whole
      // too; complete literals without a continuation still resolve, and
      // the skip's class stops at a comma so later array elements stay
      // discoverable.
      if (consumedDot
          || continuation.region(matchEnd, interfaceNames.length()).lookingAt()) {
        nameTail.region(matchEnd, interfaceNames.length());
        nameTail.find();
        search = nameTail.end();
        continue;
      }
      if (name != null) {
        result.add(name);
      }
      search = matchEnd;
    }
    return List.copyOf(result);
  }

  /**
   * Facts-first — the Class.forName
   * static-import lane reads the Authority's ImportFacts (folded and
   * whitespace spellings are exact by construction); the regex stays
   * the degradation lane, byte-identical.
   */
  private static boolean staticForNameImportPresent(
      SourceFile file, String dynamicSource) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // The incomplete-coverage union: the raw index keeps the folded
      // admits the textual arm cannot see; the retains stay textual.
      return forNameFactPresent(
              SourceMetadataScannerFileExtracts.uncoveredIndexImports(file))
          || STATIC_FOR_NAME_IMPORT.matcher(dynamicSource).find();
    }
    if (forNameFactPresent(facts)) {
      return true;
    }
    // The union arm (a sentinel unit keeps the textual retain): the
    // admit never exceeds facts ∪ the receipted pre-S1a baseline.
    return SourceMetadataScannerFileExtracts.importSentinelPresent(file)
            && !SourceMetadataScannerFileExtracts.foldedSentinelPresent(file)
        && STATIC_FOR_NAME_IMPORT.matcher(dynamicSource).find();
  }

  /**
   * The Proxy twin of {@link #staticForNameImportPresent} — same
   * facts-first lane, same degradation contract.
   */
  private static boolean staticProxyImportPresent(
      SourceFile file, String source) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // The incomplete-coverage union (the forName twin's contract).
      return proxyFactPresent(
              SourceMetadataScannerFileExtracts.uncoveredIndexImports(file))
          || STATIC_PROXY_IMPORT.matcher(source).find();
    }
    if (proxyFactPresent(facts)) {
      return true;
    }
    // The union arm (a sentinel unit keeps the textual retain).
    return SourceMetadataScannerFileExtracts.importSentinelPresent(file)
            && !SourceMetadataScannerFileExtracts.foldedSentinelPresent(file)
        && STATIC_PROXY_IMPORT.matcher(source).find();
  }

  /** The facts arm of the forName lane — the shared filter over
   *  either the covered or the raw list (null-safe). */
  private static boolean forNameFactPresent(
      List<PermitsAstIndex.ImportFact> facts) {
    if (facts == null) {
      return false;
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.staticImport() && !fact.errorSentinel()
          && ((!fact.onDemand()
                  && fact.qualifiedName().equals("java.lang.Class.forName"))
              || (fact.onDemand()
                  && fact.qualifiedName().equals("java.lang.Class")))) {
        return true;
      }
    }
    return false;
  }

  /** The facts arm of the proxy lane (the forName twin). */
  private static boolean proxyFactPresent(
      List<PermitsAstIndex.ImportFact> facts) {
    if (facts == null) {
      return false;
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.staticImport() && !fact.errorSentinel()
          && ((!fact.onDemand()
                  && fact.qualifiedName()
                      .equals("java.lang.reflect.Proxy.newProxyInstance"))
              || (fact.onDemand()
                  && fact.qualifiedName()
                      .equals("java.lang.reflect.Proxy")))) {
        return true;
      }
    }
    return false;
  }

  /** Finds each executable reflection marker without treating strings or comments as code. */
  List<DynamicSite> reflectionSites(SourceFile file) {
    String source = file.structuralSource();
    String dynamicSource = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<DynamicSite> result = new ArrayList<>();
    addClassForNameSites(result, dynamicSource, source, file);
    if (staticForNameImportPresent(file, dynamicSource)) {
      addStaticForNameSites(result, dynamicSource, source, file);
    }
    addReceiverCallSites(result, dynamicSource, source, file, RECEIVER_LOAD_CLASS, "ClassLoader");
    addReceiverCallSites(result, dynamicSource, source, file, RECEIVER_METHOD_LOOKUP, "Class");
    addReceiverCallSites(result, dynamicSource, source, file, RECEIVER_CONSTRUCTOR_LOOKUP, "Class");
    List<ChainedReceiver> supportedChainedReceivers = chainedReceivers(dynamicSource).stream()
        .filter(receiver -> isSupportedChainedReceiver(file, dynamicSource, receiver))
        .toList();
    addChainedLookupSites(
        result, dynamicSource, source, supportedChainedReceivers,
        "getDeclaredMethod", "getMethod", "getDeclaredConstructor", "getConstructor");
    addJdkOwnerSites(result, dynamicSource, source, file, CONSTRUCTOR_NEW_INSTANCE,
        "Constructor.newInstance", "java.lang.reflect.Constructor");
    addJdkOwnerSites(result, dynamicSource, source, file, CLASS_NEW_INSTANCE,
        "Class.newInstance", "java.lang.Class");

    addReceiverSites(result, dynamicSource, source, file, "newInstance", "Constructor", "Constructor.newInstance");
    addReceiverSites(result, dynamicSource, source, file, "newInstance", "Class", "Class.newInstance");

    Matcher invoke = METHOD_INVOKE.matcher(dynamicSource);
    while (invoke.find()) {
      if (isBareReceiver(dynamicSource, invoke.start(1))
          && (isDeclaredVariableBefore(file, "Method", invoke.group(1), invoke.start())
              || isInvocationHandlerParameterBefore(file, invoke.group(1), invoke.start()))) {
        addSite(result, source, invoke.start(), "Method.invoke");
      }
    }
    addChainedMethodInvokeSites(result, dynamicSource, source, supportedChainedReceivers);
    addChainedConstructorSites(result, dynamicSource, source, supportedChainedReceivers);
    addJdkOwnerSites(result, dynamicSource, source, file, METHOD_TYPE_INVOKE,
        "Method.invoke", "java.lang.reflect.Method");
    addThisReceiverSites(result, dynamicSource, source, file);
    addInlineProxyInvocationSites(result, dynamicSource, source, file);
    result.sort(Comparator.comparingInt(DynamicSite::offset).thenComparing(DynamicSite::symbol));
    return result;
  }

  void addInlineProxyInvocationSites(
      List<DynamicSite> result, String dynamicSource, String source, SourceFile file) {
    new DynamicScanning().addInlineProxyInvocationSites(result, dynamicSource, source, file);
  }

  /** Reflection and proxy scans kept separate from the source-model facade. */
  final class DynamicScanning {
    private List<DynamicFeature> dynamicFeatures() {
      List<DynamicFeature> result = new ArrayList<>();
      for (SourceFile file : files()) {
        result.addAll(reflectionFeatures(file));
        result.addAll(proxyFeatures(file));
      }
      return List.copyOf(result);
    }

    private List<DynamicFeature> reflectionFeatures(SourceFile file) {
      List<DynamicFeature> result = new ArrayList<>();
      JavacReflectionTargets targets = JavacReflectionTargets.of(SourceMetadataScanner.this);
      for (DynamicSite site : reflectionSites(file)) {
        MethodInfo caller = methodContaining(file, site.offset());
        result.add(new DynamicFeature(
            DynamicFeature.Kind.REFLECTION,
            new MethodSymbol(typeContaining(file, site.offset()), caller.name(), ""),
            site.target(),
            file.displayPath(),
            List.of(site.symbol()),
            "Open-world reflection APIs do not identify a unique runtime target.",
            file.lineAt(site.offset()),
            site.offset(),
            "",
            new JavacFeatureEvidence(
                targets.evidence(file, site),
                new JavacFeatureAbstentions(null, null,
                    // Issue #62: the caller member's correlation abstention,
                    // gated to sites whose receiver classification consulted
                    // the parameter-match arm (captured at extraction time —
                    // the choke-point flag inside isDeclaredVariableBefore).
                    parameterReceiverOffsets(file).contains(site.offset())
                        ? JavacMemberCorrelation.of(SourceMetadataScanner.this)
                            .callerAbstention(file, caller)
                            .orElse(JavacAbstentionEvidence.NONE)
                        : JavacAbstentionEvidence.NONE))));
      }
      return result;
    }

    private List<DynamicFeature> proxyFeatures(SourceFile file) {
      List<DynamicFeature> result = new ArrayList<>();
      String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      for (int proxyOffset : proxyCallOffsets(file, source)) {
        result.addAll(proxyFeaturesAt(file, proxyOffset));
      }
      return result;
    }

    private List<DynamicFeature> proxyFeaturesAt(SourceFile file, int proxyOffset) {
      List<String> interfaceNames = proxyInterfaceNames(file.structuralSource(), proxyOffset);
      MethodInfo caller = methodContaining(file, proxyOffset);
      // Issue #62: the caller member's correlation abstention, gated to
      // sites whose receiver classification consulted the parameter-match
      // arm (the same extraction-time capture the reflection path uses).
      JavacAbstentionEvidence callerAbstention =
          parameterReceiverOffsets(file).contains(proxyOffset)
              ? JavacMemberCorrelation.of(SourceMetadataScanner.this)
                  .callerAbstention(file, caller)
                  .orElse(JavacAbstentionEvidence.NONE)
              : JavacAbstentionEvidence.NONE;
      if (interfaceNames.isEmpty()) {
        return List.of(dynamicProxyFeature(file, caller, "unknown#unknown",
            "", proxyOffset, new JavacFeatureAbstentions(null, null, callerAbstention)));
      }
      List<DynamicFeature> result = new ArrayList<>();
      for (String interfaceName : interfaceNames) {
        result.addAll(proxyFeaturesForInterface(
            file, caller, interfaceName, proxyOffset, callerAbstention));
      }
      return result;
    }

    private List<DynamicFeature> proxyFeaturesForInterface(
        SourceFile file, MethodInfo caller, String interfaceName, int proxyOffset,
        JavacAbstentionEvidence callerAbstention) {
      String qualified = resolveContractType(interfaceName, file)
          .orElseGet(() -> qualify(interfaceName, file.packageName()));
      Optional<SourceFile> interfaceFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(qualified))
          .findFirst();
      List<MethodInfo> interfaceMethods = interfaceFile
          .map(SourceMetadataScanner::methods)
          .orElse(List.of());
      List<MethodInfo> eligibleMethods = interfaceMethods.stream()
          .filter(method -> !hasModifier(method.annotationBlock(), "static"))
          .filter(method -> !hasModifier(method.annotationBlock(), "private"))
          .toList();
      if (eligibleMethods.isEmpty()) {
        return List.of(dynamicProxyFeature(file, caller, qualified + "#unknown",
            "", proxyOffset, new JavacFeatureAbstentions(null, null, callerAbstention)));
      }
      return eligibleMethods.stream()
          .map(method -> {
            // Issue #62: the descriptor outcome carries the correlation
            // abstention (seam A) and, when the repair path also declined,
            // the seam-B repair code.
            JavacDescriptorOutcome outcome = JavacAnnotationAccess
                .of(SourceMetadataScanner.this)
                .methodDescriptor(method, qualified, interfaceFile.get());
            return dynamicProxyFeature(
                file,
                caller,
                qualified + "#" + method.name(),
                outcome.descriptor().orElse(""),
                proxyOffset,
                new JavacFeatureAbstentions(
                    outcome.abstention(), outcome.repairAbstention(), callerAbstention));
          })
          .toList();
    }

    private List<Integer> proxyCallOffsets(SourceFile file, String source) {
      List<Integer> result = new ArrayList<>();
      addQualifiedProxyOffsets(result, file, source);
      addThisProxyOffsets(result, file, source);
      addQualifiedThisProxyOffsets(result, file, source);
      addStaticProxyOffsets(result, file, source);
      return result.stream().distinct().sorted().toList();
    }

    private void addQualifiedProxyOffsets(List<Integer> result, SourceFile file, String source) {
      Matcher matcher = PROXY_CALL.matcher(source);
      while (matcher.find()) {
        if (isBareReceiver(source, matcher.start(1))
            && (isJdkApiOwner(file, matcher.group(1), matcher.start(1), "java.lang.reflect.Proxy")
                || isDeclaredVariableBefore(file, "Proxy", matcher.group(1), matcher.start(1)))) {
          result.add(matcher.start());
        }
      }
    }

    private void addThisProxyOffsets(List<Integer> result, SourceFile file, String source) {
      Matcher matcher = THIS_PROXY_CALL.matcher(source);
      while (matcher.find()) {
        if (isBareReceiver(source, matcher.start())
            && hasVisibleField(file, "Proxy", matcher.group(1), matcher.start(1))) {
          result.add(matcher.start());
        }
      }
    }

    private void addQualifiedThisProxyOffsets(
        List<Integer> result, SourceFile file, String source) {
      Matcher matcher = QUALIFIED_THIS_PROXY_CALL.matcher(source);
      while (matcher.find()) {
        String owner = qualifiedThisOwner(file, matcher.group(1), matcher.start(1));
        if (owner != null
            && hasVisibleField(file, "Proxy", matcher.group(2), matcher.start(2), owner)) {
          result.add(matcher.start());
        }
      }
    }

    private void addStaticProxyOffsets(List<Integer> result, SourceFile file, String source) {
      if (!staticProxyImportPresent(file, source)) {
        return;
      }
      Matcher matcher = UNQUALIFIED_PROXY_CALL.matcher(source);
      while (matcher.find()) {
        int prefix = matcher.start() - 1;
        while (prefix >= 0 && Character.isWhitespace(source.charAt(prefix))) {
          prefix--;
        }
        if ((prefix < 0 || source.charAt(prefix) != '.')
            && !hasVisibleMethodNamed(file, matcher.start(), "newProxyInstance")) {
          result.add(matcher.start());
        }
      }
    }

    private void addInlineProxyInvocationSites(
        List<DynamicSite> result, String dynamicSource, String source, SourceFile file) {
      for (int proxyOffset : proxyCallOffsets(file, dynamicSource)) {
        addInlineProxyInvocationSite(result, dynamicSource, source, proxyOffset);
      }
    }

    private void addInlineProxyInvocationSite(
        List<DynamicSite> result, String dynamicSource, String source, int proxyOffset) {
      int opening = dynamicSource.indexOf('(', proxyOffset);
      if (opening < 0) {
        return;
      }
      int closing = matchingDelimiter(dynamicSource, opening, '(', ')');
      if (closing < 0) {
        return;
      }
      List<String> arguments = splitTopLevelArguments(dynamicSource.substring(opening + 1, closing));
      if (arguments.size() >= 3) {
        addLambdaInvocationSites(result, dynamicSource, source, opening, arguments.get(2));
      }
    }

    private void addLambdaInvocationSites(
        List<DynamicSite> result,
        String dynamicSource,
        String source,
        int opening,
        String handler) {
      Matcher lambda = Pattern.compile("\\(([^)]*)\\)\\s*->").matcher(handler);
      if (!lambda.find()) {
        return;
      }
      List<String> parameters = splitTopLevelArguments(lambda.group(1));
      if (parameters.size() != 3) {
        return;
      }
      String methodParameter = lambdaParameterName(parameters.get(1));
      if (methodParameter.isBlank()) {
        return;
      }
      int bodyEnd = lambdaBodyEnd(handler, lambda.end());
      if (bodyEnd < 0) {
        return;
      }
      Matcher invoke = Pattern.compile(
              "\\b" + Pattern.quote(methodParameter) + "\\s*\\.\\s*invoke\\s*\\(")
          .matcher(handler);
      invoke.region(lambda.end(), bodyEnd);
      int handlerOffset = dynamicSource.indexOf(handler, opening + 1);
      if (handlerOffset < 0) {
        return;
      }
      while (invoke.find()) {
        int absoluteOffset = handlerOffset + invoke.start();
        if (isBareReceiver(source, absoluteOffset)) {
          addSite(result, source, absoluteOffset, "Method.invoke");
        }
      }
    }

    private int lambdaBodyEnd(String handler, int bodyStart) {
      while (bodyStart < handler.length() && Character.isWhitespace(handler.charAt(bodyStart))) {
        bodyStart++;
      }
      if (bodyStart >= handler.length()) {
        return -1;
      }
      if (handler.charAt(bodyStart) != '{') {
        int boundary = handler.indexOf(';', bodyStart);
        return boundary < 0 ? handler.length() : boundary;
      }
      int closing = matchingDelimiter(handler, bodyStart, '{', '}');
      return closing < 0 ? -1 : closing + 1;
    }
  }
}

final class FrameworkScanning {
  private FrameworkScanning() {}

  static List<Route> routes(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    return FrameworkRouteScanning.routes(scanner, framework);
  }

  static List<InjectionPoint> injectionPoints(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    return FrameworkInjectionScanning.injectionPoints(scanner, framework);
  }

  static List<BeanCandidate> beanCandidates(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    return FrameworkBeanScanning.beanCandidates(scanner, framework);
  }
}

