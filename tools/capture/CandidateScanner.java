import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loop-1 of the capture harness (issue #372, S2): the candidate pass
 * over the live bean factory's bean definitions. Emits ONLY what the
 * container reports — a candidates row per app-package bean whose
 * identity is recoverable; every unobservable shape abstains (no row).
 *
 * <p>Reads the MERGED definition for scope, factory-method name and
 * template-ness (receipt: PR #315 threads 4962696385/4962696398/
 * 4969623950): a child definition inheriting any of them is classified
 * by the merge. Template-ness is {@code isAbstract()} on the merged
 * definition — NEVER the predicted Java type's modifiers: a concrete
 * definition with an abstract declared return type is a real bean whose
 * row keeps that return type as identity (h94e); an abstract definition
 * abstains even when prediction yields a concrete class (h94d).
 *
 * <p>Factory-shaped beans (issue #375, S5): a definition class
 * assignable to {@code FactoryBean}, a producer whose declared return is
 * assignable to it, a producer whose registered singleton implements
 * it, or a supplier-registered FactoryBean instance — route to
 * {@code FactoryProductRules.factoryProductRow}, the scoped
 * observability rule: a row only when the product's identity, scope,
 * creation, and non-nullness are all observable; abstention otherwise.
 * The S2/S3 boundary abstentions were replaced by that rule (receipt in
 * the GREEN_375 commit).
 *
 * <p>The binding pass (loop-2) lives in {@code BindingScanner} (issue
 * #373, S3), which consumes the {@link #scanDetailed} surface — the same
 * classification, never a second merge path.
 */
final class CandidateScanner {

  /** Marker: overloaded factory methods with disagreeing return types —
   *  which method produced the bean is not observable, so the row
   *  abstains. Package-private at S3 (issue #373): the S4 matcher body
   *  imports it. */
  static final Type AMBIGUOUS_FACTORY_RETURN = new Type() {
    @Override
    public String toString() {
      return "<ambiguous factory return type>";
    }
  };

  private CandidateScanner() {}

  /** One candidates-row JSON string per emitted bean, in definition
   *  order; abstained beans simply contribute nothing. */
  static List<String> scan(Object factory, Set<String> packages) throws Exception {
    return scanDetailed(factory, packages).rows();
  }

  /**
   * The S3 additive surface (issue #373): the loop-1 pass plus the ACTIVE
   * scanned beans the binding pass consumes — each entry
   * {@code {name, runtimeType, productType, identityDefinition}}:
   * the runtime {@code getType(name, FALSE)} class (the binding-owner
   * input and S5's count-pass key), the loop-1 producer/source identity,
   * and the merged-then-raw effective definition. {@code instantiated} is
   * IMPLICIT in membership — loop-2 never re-probes it. Behavior-identical
   * to the S2 loop (the S2 lane stays green; receipt in the GREEN_373
   * commit message).
   */
  static ScanResult scanDetailed(Object factory, Set<String> packages)
      throws Exception {
    List<String> rows = new ArrayList<>();
    List<Object[]> activeBeans = new ArrayList<>();
    String[] names = (String[]) ContainerSurface.invoke(factory,
        "getBeanDefinitionNames");
    Class<?> repositoryMarker = ContainerSurface.tryLoad(
        ContainerSurface.REPOSITORY_MARKER);
    // PLAN-269 CR3 (issue #375): a recorded dependency edge naming a bean
    // is the PROVEN-CREATION leg of the factory-product observability
    // rule — Spring records edges only through product-dereference
    // interactions. The leg is not proof of a NON-NULL product: an edge
    // can be a getBean("&name") factory dereference (the #315 residual),
    // which the non-creating cache read inside factoryProductRow
    // resolves.
    // The recall-run hoist: ONE merged-definition pass shared by the
    // edge scan and the main loop (the former shape merged every name
    // TWICE — once per pass — and the two independent merges could
    // theoretically read different views; the shared map guarantees
    // the merged-view consistency the pass-8 fold claims).
    Map<String, Object> mergedDefs = new LinkedHashMap<>();
    for (String name : names) {
      Object raw = ContainerSurface.invoke(factory, "getBeanDefinition", name);
      mergedDefs.put(name, ContainerSurface.effectiveDefinition(factory, name, raw));
    }
    Set<String> inboundEdges = new LinkedHashSet<>();
    for (String edgeSource : names) {
      // The OCR round-4 MEDIUM fold: an ABSTRACT template never
      // instantiates (it supplies metadata only — Spring 5.3.31) and
      // therefore records NO dependency edges through dereference;
      // excluding its (mini-stub-registered) dependencies keeps the
      // proven-creation leg's Spring semantics — an abstract template
      // naming a factory bean must not falsely satisfy it (the
      // false-DEFINITE class).
      // The OCR pass-8 consistency fold: the producer-fact reads go
      // through the MERGED definition (the pass's own contract — the
      // child-inheriting shapes read the merged view, never the raw);
      // the shared mergedDefs map supplies it (merged once, above).
      Object edgeDefinition = mergedDefs.get(edgeSource);
      Boolean edgeAbstract = edgeDefinition == null ? null
          : ContainerSurface.reflectivelyInvokeBoolean(edgeDefinition,
              "isAbstract");
      // The recall-8 consistency fix (scanDetailed's main-loop twin at
      // :259-265): an UNREADABLE isAbstract surface falls back to the
      // Java-modifier check — an abstract template whose definition
      // surface lacks the accessor must not record edges here either
      // (the round-4 fold's rationale: an abstract template never
      // instantiates, so no dereference edges exist).
      if (edgeAbstract == null) {
        Class<?> edgeBeanClass = (Class<?>) ContainerSurface.invoke(
            factory, "getType", edgeSource, Boolean.FALSE);
        edgeAbstract = edgeBeanClass != null
            && !edgeBeanClass.isInterface()
            && Modifier.isAbstract(edgeBeanClass.getModifiers());
      }
      if (edgeAbstract.booleanValue()) {
        continue;
      }
      for (String dep : (String[]) ContainerSurface.invoke(factory,
          "getDependenciesForBean", edgeSource)) {
        inboundEdges.add(dep);
      }
    }
    for (String name : names) {
      Object identityDefinition = mergedDefs.get(name);
      Object merged = identityDefinition;
      if (merged == null
          || !((Boolean) ContainerSurface.invoke(merged, "isSingleton"))) {
        // Non-singleton scopes are a declared abstention: the
        // instantiation probes are singleton-only, so an active flag for
        // a prototype would synthesize a negative observation.
        continue;
      }
      Class<?> type = (Class<?>) ContainerSurface.invoke(factory, "getType", name,
          Boolean.FALSE);
      if (type == null) {
        // The non-initializing lookup could not read the type — abstain
        // rather than initialize the bean.
        continue;
      }
      // CodeRabbit PR #384 thread 5021519815: routing precedence — the
      // MERGED factory-method name is read BEFORE the definition-class
      // factory route. Spring 5.3.31's
      // ConfigurationClassBeanDefinitionReader records the HOLDER class
      // as a static producer definition's bean class, so a holder that
      // ITSELF implements FactoryBean would otherwise take the
      // definition-class route and emit the PRODUCT identity — the
      // producer contract (h58b) requires the DECLARED return. Only
      // definitions WITHOUT a factory method keep the direct product
      // identity.
      String factoryMethod = ContainerSurface.text(
          ContainerSurface.invoke(identityDefinition, "getFactoryMethodName"));
      if (factoryMethod == null && isFactoryShaped(identityDefinition)) {
        // PLAN-269 CR3 (issue #375): a FactoryBean-created bean is three
        // different observations (factory instance, factory scope,
        // product type) — never a loop-2 injection owner, and a
        // candidates row only through the scoped observability rule.
        // (An abstract factory-shaped definition abstains through the
        // unreadable-product-semantics leg — reflectivelyInvokeBoolean
        // reads null off a non-FactoryBean instance; the mini's abstract
        // template deliberately registers a singleton, so the
        // getSingleton-null guard is NOT the operative leg for that
        // shape.) The row identity is the observed product type —
        // getType resolves the product for a definition-class factory.
        String row = FactoryProductRules.factoryProductRow(factory, name,
            identityDefinition, type, type, repositoryMarker, packages,
            inboundEdges);
        if (row != null) {
          rows.add(row);
        }
        continue;
      }
      // The SOURCE identity is recovered BEFORE the gate: a JDK-proxied
      // app service's getType is the proxy class; the definition's bean
      // class carries the source identity, and a CGLIB-enhanced
      // configuration class walks to its source ancestor.
      Class<?> identityType = resolveSourceType(type, identityDefinition, packages);
      Class<?> productType;
      if (factoryMethod != null) {
        // A GENERATED runtime product abstains even when the declared
        // return type is resolvable — the generated class is never
        // emitted as a candidate.
        if (ContainerSurface.isGeneratedName(type.getName())) {
          continue;
        }
        productType = producerIdentityType(factory, identityDefinition, type);
        if (productType == null) {
          continue;
        }
        // CodeRabbit round-10/15 (rebuilt at issue #375): a @Bean method
        // that RETURNS a FactoryBean instance makes the bean
        // factory-produced — the product identity comes from getType,
        // the product scope and activeness from the factory instance
        // (the singleton), and the CR3 observability rule applies. The
        // declared return (the FactoryBean class, resolved by
        // producerIdentityType above) is the row identity — the
        // joinable producer identity. The REGISTERED INSTANCE also
        // recognizes a factory declared through a non-FactoryBean
        // interface, without creating the product.
        Class<?> factoryBeanInterface = ContainerSurface.tryLoad(
            ContainerSurface.FACTORY_BEAN_INTERFACE);
        if (factoryBeanInterface != null) {
          Object singletonInstance = ContainerSurface.invoke(factory,
              "getSingleton", name);
          boolean factoryInstanceRecognized = singletonInstance != null
              && factoryBeanInterface.isInstance(singletonInstance);
          if (factoryInstanceRecognized
              || factoryBeanInterface.isAssignableFrom(productType)) {
            String row = FactoryProductRules.factoryProductRow(factory, name,
                identityDefinition, type, productType, repositoryMarker,
                packages, inboundEdges);
            if (row != null) {
              rows.add(row);
            }
            continue;
          }
        }
      } else {
        productType = identityType;
        // CodeRabbit round-17 (rebuilt at issue #375): a
        // SUPPLIER-registered instance that is a FactoryBean (definition
        // names a non-FactoryBean class, no factory method) routes to
        // the product checks in the candidate pass too.
        Class<?> supplierFactoryInterface = ContainerSurface.tryLoad(
            ContainerSurface.FACTORY_BEAN_INTERFACE);
        if (supplierFactoryInterface != null) {
          Object registeredInstance = ContainerSurface.invoke(factory,
              "getSingleton", name);
          if (registeredInstance != null
              && supplierFactoryInterface.isInstance(registeredInstance)) {
            String row = FactoryProductRules.factoryProductRow(factory, name,
                identityDefinition, type, productType, repositoryMarker,
                packages, inboundEdges);
            if (row != null) {
              rows.add(row);
            }
            continue;
          }
        }
      }
      if (ContainerSurface.isGeneratedName(productType.getName())
          // CodeRabbit thread 5009793584: HotSpot lambda classes carry no
          // stable source spelling (their names embed a runtime address).
          // The check lives HERE only — never inside isGeneratedName — so
          // a producer's DECLARED interface return keeps its row even when
          // the runtime product is a lambda class.
          || productType.getName().contains("$$Lambda")) {
        // Generated identities (CGLIB enhancers, JDK proxies) have no
        // recoverable source spelling — abstain the row.
        continue;
      }
      if (!ContainerSurface.insideAppPackages(productType.getName(), packages)) {
        continue;
      }
      // Template-ness is a property of the DEFINITION, not the predicted
      // Java type (h94d/h94e). isAbstract() is read on the MERGED
      // definition; the Java-modifier check survives only as the
      // fallback for definition surfaces without the accessor.
      Boolean definitionAbstract = ContainerSurface.reflectivelyInvokeBoolean(
          merged, "isAbstract");
      boolean abstractTemplate = definitionAbstract != null
          ? definitionAbstract.booleanValue()
          : productType != null
              && !productType.isInterface()
              && Modifier.isAbstract(productType.getModifiers());
      if (abstractTemplate) {
        continue;
      }
      boolean instantiated = (Boolean) ContainerSurface.invoke(factory,
          "containsSingleton", name)
          && !ContainerSurface.isNullBean(factory, name);
      if (instantiated) {
        activeBeans.add(new Object[] {name, type, productType,
            identityDefinition});
      }
      String candidate = candidateRow(factory, name, productType,
          identityDefinition, repositoryMarker, packages, instantiated);
      if (candidate != null) {
        rows.add(candidate);
      }
    }
    return new ScanResult(rows, activeBeans);
  }

  /** The loop-1 result the S3 binding pass consumes (issue #373). */
  static final class ScanResult {

    private final List<String> rows;
    private final List<Object[]> activeBeans;

    ScanResult(List<String> rows, List<Object[]> activeBeans) {
      this.rows = rows;
      this.activeBeans = activeBeans;
    }

    List<String> rows() {
      return rows;
    }

    List<Object[]> activeBeans() {
      return activeBeans;
    }
  }

  /** The source identity: the definition's bean class when it resolves
   *  to an app-package class, else the observed type; an enhanced
   *  configuration bean (whose runtime AND definition class are the
   *  CGLIB subclass) is walked to its source ancestor. Package-private
   *  at S3 (issue #373): {@code BindingScanner.bindingOwnerType} imports
   *  it — never a second source-recovery implementation. */
  static Class<?> resolveSourceType(Class<?> type, Object definition,
      Set<String> packages) throws Exception {
    String definitionClass = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getBeanClassName"));
    Class<?> resolved = type;
    if (definitionClass != null
        && ContainerSurface.insideAppPackages(definitionClass, packages)) {
      Class<?> declared = ContainerSurface.tryLoad(definitionClass);
      if (declared != null) {
        resolved = declared;
      }
    }
    if (ContainerSurface.isGeneratedName(resolved.getName())) {
      Class<?> source = ContainerSurface.sourceClass(resolved);
      if (source != null) {
        resolved = source;
      }
    }
    return resolved;
  }

  /** True when the definition's bean class is a {@code FactoryBean}
   *  (the interface is loaded reflectively; absent = inert = not
   *  factory-shaped). Package-private since S3 (issue #373):
   *  {@code FactoryProductRules} imports it — never a second shape
   *  test. */
  static boolean isFactoryShaped(Object definition) throws Exception {
    Class<?> factoryBeanInterface = ContainerSurface.tryLoad(
        ContainerSurface.FACTORY_BEAN_INTERFACE);
    if (factoryBeanInterface == null) {
      return false;
    }
    String definitionClass = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getBeanClassName"));
    if (definitionClass == null) {
      return false;
    }
    Class<?> declared = ContainerSurface.tryLoad(definitionClass);
    return declared != null && factoryBeanInterface.isAssignableFrom(declared);
  }

  /**
   * The declared factory-method return type as the producer identity
   * (raw). A return that is neither a Class nor a ParameterizedType —
   * a TYPE VARIABLE, a wildcard, a generic array — declares no class:
   * the row ABSTAINS (CodeRabbit thread 5009793594; the runtime product
   * class must never replace the declared identity behind e.g.
   * {@code <T extends vendor.Gateway>}). The runtime product class
   * remains the identity only when NO declaration was found anywhere
   * (a null return) and for generated declared returns; null for
   * AMBIGUOUS overloads (the caller abstains).
   */
  private static Class<?> producerIdentityType(Object factory, Object definition,
      Class<?> runtimeProductType) throws Exception {
    Type returnType = factoryMethodGenericReturnType(factory, definition);
    if (returnType == AMBIGUOUS_FACTORY_RETURN) {
      return null;
    }
    Class<?> declaredIdentity = null;
    if (returnType instanceof ParameterizedType) {
      declaredIdentity = (Class<?>) ((ParameterizedType) returnType).getRawType();
    } else if (returnType instanceof Class) {
      declaredIdentity = (Class<?>) returnType;
    } else if (returnType != null) {
      // A type variable (or other non-class Type) declares no class:
      // abstain instead of letting the runtime class become the identity.
      return null;
    }
    if (declaredIdentity != null
        && !ContainerSurface.isGeneratedName(declaredIdentity.getName())) {
      return declaredIdentity;
    }
    return runtimeProductType;
  }

  /** The declared return type of the producing method: the full class
   *  hierarchy walked with getDeclaredMethods, most-specific declaration
   *  per signature first (a subclass declaration shadows the inherited
   *  one — a protected superclass producer resolves like Spring's
   *  ConfigurationClassParser discovery); interface DEFAULT declarations
   *  via getMethods() when the hierarchy declares nothing. Bridge and
   *  synthetic methods are excluded everywhere; agreeing overloads agree,
   *  and disagreeing or unreadable ones are AMBIGUOUS. An INSTANCE
   *  factory bean with an unresolvable source (a JDK proxy with no
   *  definition class name) is AMBIGUOUS too — never a runtime-class
   *  fallback; only the static arm's absent declaration reads null (the
   *  runtime product class stays the fallback identity). Package-private
   *  at S3 (issue #373): the S4 GenericQualifierMatcher body and
   *  BindingScanner's factory-shaped target check import it — never a
   *  second factory-return resolver. */
  static Type factoryMethodGenericReturnType(Object factory, Object definition)
      throws Exception {
    String factoryMethod = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getFactoryMethodName"));
    if (factoryMethod == null) {
      return null;
    }
    Class<?> declaringClass = null;
    String factoryBean = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getFactoryBeanName"));
    boolean proxiedFactoryBean = factoryBean != null
        && isJdkProxiedType(factory, factoryBean);
    if (factoryBean != null) {
      declaringClass = factoryBeanSourceClass(factory, factoryBean);
      if (declaringClass == null && proxiedFactoryBean) {
        // CodeRabbit thread 5010020190 case (a): a PROXY-typed factory
        // bean whose source is unresolvable (no definition class name to
        // recover) makes the declaration UNREADABLE, not absent — abstain
        // through the ambiguity path; the runtime product class must never
        // replace a declared identity behind an unreadable declaration.
        // An enhanced class walking to Object (h33c) is NOT this shape:
        // it keeps the receipted absent semantics below.
        return AMBIGUOUS_FACTORY_RETURN;
      }
    } else {
      String definitionClass = ContainerSurface.text(
          ContainerSurface.invoke(definition, "getBeanClassName"));
      if (definitionClass != null) {
        declaringClass = ContainerSurface.tryLoad(definitionClass);
      }
    }
    if (declaringClass == null) {
      // Absent semantics (receipted): the enhanced-class Object walk
      // (h33c) and the static arm's unreadable definition read as
      // ABSENT — no declaration found anywhere, so the runtime product
      // class stays the fallback identity.
      return null;
    }
    // CodeRabbit thread 5010180246: Spring 5.3.31 filters factory-method
    // candidates by static/instance mode (ConstructorResolver:
    // Modifier.isStatic == isStatic) — the mode is derived from the
    // definition's own shape: factoryBeanName null means the STATIC arm
    // (the definition class holds a static method), non-null means the
    // INSTANCE arm. An unrelated overload of the OTHER mode never feeds
    // the disagreement check.
    boolean staticProducer = factoryBean == null;
    try {
      Type agreed = null;
      // CodeRabbit thread 5009467010: Spring 5.3.31 discovers @Bean methods
      // on configuration SUPERCLASSES (ConfigurationClassParser), and Java's
      // getMethods() returns only public methods — so a protected inherited
      // producer disappears from a getMethods()-only lookup and the runtime
      // product class would fabricate the identity. The full class hierarchy
      // is walked with getDeclaredMethods, MOST-SPECIFIC first: a subclass
      // declaration with the same signature REPLACES (shadows/overrides) the
      // inherited one, exactly like Java's own method resolution.
      // CodeRabbit thread 5009467002: bridge and synthetic methods (a
      // generic-interface implementation's erased-return bridge, a covariant
      // override's bridge) are excluded in EVERY loop — Spring 5.3.31's
      // factory-method candidate filter excludes them too; only genuine
      // overloads feed the disagreement check.
      java.util.Map<String, Method> mostSpecific = new java.util.LinkedHashMap<>();
      for (Class<?> current = declaringClass; current != null
          && current != Object.class; current = current.getSuperclass()) {
        for (Method method : current.getDeclaredMethods()) {
          if (method.getName().equals(factoryMethod)
              && !method.isBridge() && !method.isSynthetic()
              && (Modifier.isStatic(method.getModifiers()) == staticProducer)) {
            String signature = signatureKey(method);
            if (!mostSpecific.containsKey(signature)) {
              mostSpecific.put(signature, method);
            }
          }
        }
      }
      List<Method> candidates = new ArrayList<>(mostSpecific.values());
      // CodeRabbit thread 5010180251: interface DEFAULT declarations join
      // the comparison alongside class declarations — a class overload
      // with a DIFFERENT signature no longer hides a disagreeing default,
      // so the disagreement check abstains instead of naming the wrong
      // type. Signatures already covered by a class declaration are
      // skipped (a class declaration shadows its default), and the mode
      // filter applies here too.
      for (Method method : declaringClass.getMethods()) {
        if (method.getName().equals(factoryMethod)
            && method.getDeclaringClass() != Object.class
            && !method.isBridge() && !method.isSynthetic()
            && (Modifier.isStatic(method.getModifiers()) == staticProducer)
            && !mostSpecific.containsKey(signatureKey(method))) {
          candidates.add(method);
        }
      }
      if (candidates.isEmpty()) {
        if (proxiedFactoryBean) {
          // CodeRabbit thread 5010020190 case (b): a proxy-typed factory
          // bean whose recovered source (an outer HOLDER class) declares
          // no producer method — the declaration is UNRESOLVED, not
          // absent, and the runtime product class must not become the
          // identity. Non-proxy factory beans keep the receipted absent
          // semantics (the runtime class stays the fallback identity).
          return AMBIGUOUS_FACTORY_RETURN;
        }
        return null;
      }
      for (Method method : candidates) {
        Type returnType;
        try {
          returnType = method.getGenericReturnType();
        } catch (Throwable unreadable) {
          // A signature referencing an absent class: exclude nothing —
          // this overload might be the producer.
          return AMBIGUOUS_FACTORY_RETURN;
        }
        if (returnType == null) {
          continue;
        }
        if (agreed == null) {
          agreed = returnType;
        } else if (!agreed.equals(returnType)) {
          // Ambiguous overloads: which method produced the bean is not
          // observable — abstain rather than guess.
          return AMBIGUOUS_FACTORY_RETURN;
        }
      }
      return agreed;
    } catch (Throwable unreadableHierarchy) {
      return AMBIGUOUS_FACTORY_RETURN;
    }
  }

  /** A method's resolution key: the name plus the erased parameter types —
   *  the signature Java resolves a call through, so a same-signature
   *  subclass declaration shadows the inherited one (most-specific wins
   *  in the hierarchy walk's insertion order). */
  private static String signatureKey(Method method) {
    StringBuilder key = new StringBuilder(method.getName());
    for (Class<?> parameter : method.getParameterTypes()) {
      key.append(':').append(parameter.getName());
    }
    return key.toString();
  }

  /** One candidates row, or null when the identity is ambiguous
   *  (abstain). Package-private since S5 (issue #375):
   *  {@code FactoryProductRules.factoryProductRow} emits through this
   *  builder — never a second row implementation (the S3
   *  visibility-only widening receipt class). */
  static String candidateRow(Object factory, String name,
      Class<?> identityType, Object definition, Class<?> repositoryMarker,
      Set<String> packages, boolean active) throws Exception {
    String factoryMethod = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getFactoryMethodName"));
    String factoryBean = ContainerSurface.text(
        ContainerSurface.invoke(definition, "getFactoryBeanName"));
    String candidateType;
    String kind;
    if (identityType.isInterface()) {
      // getType already resolves a repository bean to its interface
      // (the h16b fallback leg); the marker decides the kind.
      candidateType = ContainerSurface.normalize(identityType.getName());
      kind = repositoryMarker != null && repositoryMarker.isAssignableFrom(identityType)
          ? "repository" : "component";
    } else if (factoryMethod != null) {
      // A PRODUCER row's identity is the declared return type,
      // preserved as-is — a concrete repository return
      // (@Bean JpaAccountRepository) must not be rewritten to its
      // repository interface, which would break the source producer
      // join; the interface selection below stays for component-scanned
      // beans.
      candidateType = ContainerSurface.normalize(identityType.getName());
      kind = "component";
    } else {
      List<Class<?>> appInterfaces = new ArrayList<>();
      collectAppInterfaces(identityType, packages, appInterfaces);
      if (repositoryMarker != null) {
        List<Class<?>> repoInterfaces = new ArrayList<>();
        for (Class<?> iface : appInterfaces) {
          if (repositoryMarker.isAssignableFrom(iface)) {
            repoInterfaces.add(iface);
          }
        }
        if (repoInterfaces.size() == 1) {
          candidateType = ContainerSurface.normalize(repoInterfaces.get(0).getName());
          kind = "repository";
        } else if (repoInterfaces.isEmpty()) {
          candidateType = ContainerSurface.normalize(identityType.getName());
          kind = "component";
        } else {
          // More than one app-package Repository interface: which one
          // is the repository contract is a guess — abstain.
          return null;
        }
      } else {
        if (appInterfaces.size() > 1) {
          // Gate unavailable and the type carries more than one
          // app-package interface — abstain rather than guess (h21).
          return null;
        }
        candidateType = ContainerSurface.normalize(identityType.getName());
        kind = "component";
      }
    }
    if (factoryMethod != null) {
      kind = "producer";
    }
    StringBuilder row = new StringBuilder();
    row.append("  {\"id\": ").append(CaptureMain.jsonString(name));
    row.append(", \"candidateType\": ").append(
        CaptureMain.jsonString(candidateType));
    row.append(", \"kind\": ").append(CaptureMain.jsonString(kind));
    if (factoryMethod != null) {
      String declaringType = resolveDeclaringType(factory, definition, factoryBean);
      if (declaringType != null) {
        row.append(", \"declaringType\": ").append(
            CaptureMain.jsonString(declaringType));
      }
      row.append(", \"producerMethod\": ").append(
          CaptureMain.jsonString(factoryMethod));
    }
    boolean primary = (Boolean) ContainerSurface.invoke(definition, "isPrimary");
    row.append(", \"active\": ").append(active);
    row.append(", \"primary\": ").append(primary);
    row.append("}");
    return row.toString();
  }

  /**
   * The producer row's declaring type. For an instance factory bean,
   * {@code getType(factoryBean)} returns the CGLIB-enhanced
   * configuration class — walked to the first non-generated ancestor;
   * the walk reaching {@code java.lang.Object} (no source ancestor)
   * omits the field rather than serializing a generated name (declared
   * residual, receipt: PR #315's h33c thread). For a static factory
   * (factoryBeanName null) the definition's bean class IS the
   * configuration class — recovered for free.
   */
  private static String resolveDeclaringType(Object factory, Object definition,
      String factoryBean) throws Exception {
    Class<?> declaring;
    if (factoryBean != null) {
      declaring = factoryBeanSourceClass(factory, factoryBean);
    } else {
      String definitionClass = ContainerSurface.text(
          ContainerSurface.invoke(definition, "getBeanClassName"));
      declaring = null;
      if (definitionClass != null) {
        declaring = ContainerSurface.tryLoad(definitionClass);
      }
      if (declaring != null
          && ContainerSurface.isGeneratedName(declaring.getName())) {
        declaring = ContainerSurface.sourceClass(declaring);
      }
    }
    if (declaring == null
        || ContainerSurface.isGeneratedName(declaring.getName())) {
      return null;
    }
    return ContainerSurface.normalize(declaring.getName());
  }

  /**
   * True when the factory bean's non-initializing type lookup resolves to
   * a real JDK proxy class (CodeRabbit thread 5010020190): the shape whose
   * unresolvable source makes the producer declaration UNREADABLE rather
   * than absent. Unreadable surfaces read false.
   */
  private static boolean isJdkProxiedType(Object factory, String factoryBean) {
    try {
      Class<?> type = (Class<?>) ContainerSurface.invoke(factory, "getType",
          factoryBean, Boolean.FALSE);
      return type != null && java.lang.reflect.Proxy.isProxyClass(type);
    } catch (Throwable unreadable) {
      return false;
    }
  }

  /**
   * The SOURCE class of an instance factory bean (CodeRabbit thread
   * 5009793604): a JDK-proxied factory bean's getType returns a real
   * java.lang.reflect.Proxy class whose sourceClass walk would land on
   * java.lang.reflect.Proxy — a fabricated framework identity that also
   * hides the producer declaration. For a proxy class the source is
   * recovered from the bean DEFINITION's class name (the registration
   * still names the source), then walked like any enhanced class;
   * CGLIB-enhanced config classes keep the plain sourceClass walk.
   */
  private static Class<?> factoryBeanSourceClass(Object factory, String factoryBean)
      throws Exception {
    Class<?> type = (Class<?>) ContainerSurface.invoke(factory, "getType",
        factoryBean, Boolean.FALSE);
    if (type != null && java.lang.reflect.Proxy.isProxyClass(type)) {
      Object definition = ContainerSurface.mergedDefinition(factory, factoryBean,
          null);
      String className = definition == null ? null : ContainerSurface.text(
          ContainerSurface.invoke(definition, "getBeanClassName"));
      String outerFactoryBean = definition == null ? null : ContainerSurface.text(
          ContainerSurface.invoke(definition, "getFactoryBeanName"));
      String outerFactoryMethod = definition == null ? null : ContainerSurface.text(
          ContainerSurface.invoke(definition, "getFactoryMethodName"));
      if (outerFactoryBean != null || outerFactoryMethod != null) {
        // CodeRabbit thread 5010180260: the definition carries factory
        // METADATA, so its class name is the outer HOLDER of the
        // production (Spring 5.3.31's static-factory definition names the
        // holder, never the produced object's class,
        // ConfigurationClassBeanDefinitionReader) — a matching-name method
        // on that holder is NOT the produced object's producer
        // declaration. The source is unresolvable: abstain.
        return null;
      }
      type = className == null ? null : ContainerSurface.tryLoad(className);
    }
    return ContainerSurface.sourceClass(type);
  }

  /** Collects the app-package interfaces the type implements, directly
   *  or not — interfaces inherited from a SUPERCLASS are part of the
   *  bean's contract too (h93). */
  private static void collectAppInterfaces(Class<?> type, Set<String> packages,
      List<Class<?>> result) {
    Set<String> seen = new LinkedHashSet<>();
    List<Class<?>> frontier = new ArrayList<>(Arrays.asList(type.getInterfaces()));
    Class<?> superclass = type.getSuperclass();
    while (superclass != null && superclass != Object.class) {
      frontier.addAll(Arrays.asList(superclass.getInterfaces()));
      superclass = superclass.getSuperclass();
    }
    while (!frontier.isEmpty()) {
      Class<?> iface = frontier.remove(frontier.size() - 1);
      if (!seen.add(iface.getName())) {
        continue;
      }
      if (ContainerSurface.insideAppPackages(iface.getName(), packages)) {
        result.add(iface);
      }
      frontier.addAll(Arrays.asList(iface.getInterfaces()));
    }
  }
}
