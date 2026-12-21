package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The single S1 machinery cell (issue #371): proves the behavioral stub
 * tree and the lane machinery compile under the split-compile discipline
 * and that the mini container boots headlessly. The capture harness and
 * every H-lane behavior cell are S2–S6 scope; the six {@code h11*}
 * boundary probes belong to S2 (S2 owns the gate).
 */
class CaptureLaneS1SmokeTest {

  @TempDir Path temp;

  /**
   * A reflection-only probe source: compiles alone under --release 8
   * with an empty classpath and sourcepath (the reflection-only contract
   * the S2 harness must satisfy).
   */
  private static final String REFLECTION_ONLY_PROBE = """
      public class ReflectionProbe {
        public static void main(String[] args) throws Exception {
          Class<?> factoryClass = Class.forName("minicontainer.MiniFactory");
          Object factory = factoryClass.getDeclaredConstructor().newInstance();
          factoryClass.getMethod("getBeanDefinitionNames").invoke(factory);
        }
      }
      """;

  /**
   * A stub-referencing probe source: a DIRECT reference to a stub FQN
   * must FAIL the alone-compile — the empty classpath/sourcepath
   * discipline is what mechanically enforces the reflection-only rule.
   */
  private static final String STUB_REFERENCING_PROBE = """
      public class StubProbe {
        Object factory = new org.springframework.beans.factory.FactoryBean() {
          public Object getObject() { return null; }
          public Class<?> getObjectType() { return Object.class; }
          public boolean isSingleton() { return true; }
        };
      }
      """;

  /** s1StubsCompileAndBootSmoke: stub tree + machinery compile under the
   *  split-compile discipline and the mini container boots headlessly. */
  @Test
  void s1StubsCompileAndBootSmoke() throws Exception {
    // Leg 2 — the split-compile discipline, proved mechanically with
    // probe sources (the real harness is S2 scope). The negative probe
    // compiles into its OWN throwaway dir, never the boot classes dir.
    Path reflectionProbe = temp.resolve("ReflectionProbe.java");
    Files.writeString(reflectionProbe, REFLECTION_ONLY_PROBE);
    Path probeOut = Files.createTempDirectory(temp, "probe-out-");
    assertTrue(CaptureLaneSupport.compilesAlone(reflectionProbe, probeOut, temp),
        "a reflection-only probe must compile standalone");

    Path stubProbe = temp.resolve("StubProbe.java");
    Files.writeString(stubProbe, STUB_REFERENCING_PROBE);
    Path stubProbeOut = Files.createTempDirectory(temp, "stub-probe-out-");
    assertFalse(CaptureLaneSupport.compilesAlone(stubProbe, stubProbeOut, temp),
        "a direct stub reference must FAIL the standalone compile");

    // Leg 1 + 3 — the stub tree + fixture sources compile, the mini
    // container boots headlessly in the private classloader. The lazy
    // factory bean makes the product-cache leg NON-trivial: the factory
    // singleton exists while the product cache stays empty. The fixture
    // sources pin the PARSED extraction (JavacTask#parse, never regex —
    // CodeRabbit's sharpened probes): a one-line
    // @SuppressWarnings("//") class declaration (an old regex ate it), a
    // string literal containing "class Application" on a source that
    // declares ApplicationConfig (a content regex misreads the name and
    // the compile fails), a string containing "/*" beside a real trailing
    // comment carrying a fake declaration, and the Application source's
    // Phantom comment + markers string.
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        new CaptureLaneSupport.Fixture()
            .bean("application", "demo.Application", new String[] {"nullRepo"})
            .lazyFactoryBean("lazyRepo", "demo.LazyFactory", "demo.LazyRepo")
            .lazyFactoryBean("eagerLazy", "demo.EagerSmartFactory", "demo.EagerRepo")
            .nullBean("voidBean", "demo.VoidBean", new String[0])
            .notInstantiated("dormant", "demo.Dormant")
            .abstractTemplate("template", "demo.TemplateRepo", new String[0])
            .factoryBeanNullProduct("nullRepo", "demo.NullProductFactory",
                "demo.NullRepo", true)
            .sources(
                "package demo;\n"
                    + "/* class Phantom {} */\n"
                    + "@SuppressWarnings(\"//\")\n"
                    + "public class Application {\n"
                    + "  String markers = \"/* // \\\" '\";\n"
                    + "}\n",
                "package demo;\n"
                    + "public interface LazyRepo {}\n",
                "package demo;\n"
                    + "public interface EagerRepo {}\n",
                "package demo;\n"
                    // An EAGER SmartFactoryBean under a LAZY definition,
                    // with NO dependency edge: Spring's refresh never
                    // pre-instantiates lazy definitions, so the eager
                    // flag alone must not populate the product cache
                    // (the PLAN-269 round-10 probe; CodeRabbit's
                    // sharpened follow-up).
                    + "public class EagerSmartFactory\n"
                    + "    implements org.springframework.beans.factory.SmartFactoryBean {\n"
                    + "  public Object getObject() { throw new IllegalStateException(); }\n"
                    + "  public Class<?> getObjectType() { return EagerRepo.class; }\n"
                    + "  public boolean isSingleton() { return true; }\n"
                    + "  public boolean isEagerInit() { return true; }\n"
                    + "}\n",
                "package demo;\n"
                    // The bot's sharpened probe shape: the ONLY "class
                    // Application" text is inside a string literal —
                    // regex extraction picks Application from the
                    // string, writes the wrong file, and the compile
                    // fails; the parser must read ApplicationConfig.
                    + "@SuppressWarnings(\"class Application\")\n"
                    + "public class ApplicationConfig {}\n",
                "package demo;\n"
                    // The bot's second sharpened shape: a block-comment
                    // opener inside a string plus a REAL trailing line
                    // comment carrying a fake declaration. The
                    // non-public helper BEFORE the public type also
                    // pins the PUBLIC-type file naming (JLS 7.6).
                    + "@SuppressWarnings(\"/*\") // */ class Phantom {}\n"
                    + "class VoidHelper {}\n"
                    + "public interface VoidBean {}\n",
                "package demo;\n"
                    + "public interface NullRepo {}\n",
                "package demo;\n"
                    + "public class Dormant {}\n",
                "package demo;\n"
                    + "public interface TemplateRepo {}\n",
                "package demo;\n"
                    + "public class User {}\n",
                // The parameterized Spring Data marker (T, ID) — the
                // compilation itself is the probe.
                "package demo;\n"
                    + "public interface UserRepo extends\n"
                    + "    org.springframework.data.repository.Repository<User, Long> {}\n",
                // A custom qualifier meta-annotated with the JSR-330
                // meta-annotation (the canonical usage; the stub carries
                // no value member).
                "package demo;\n"
                    + "@javax.inject.Qualifier public @interface JdbcQualifier {}\n",
                // Spring's @Qualifier is @Inherited: the class-level
                // qualifier survives onto the subclass.
                "package demo;\n"
                    + "@org.springframework.beans.factory.annotation.Qualifier(\"gateway\")\n"
                    + "public class GatewayParent {}\n"
                    + "class GatewayChild extends GatewayParent {}\n",
                "package demo;\n"
                    + "public class NullProductFactory\n"
                    + "    implements org.springframework.beans.factory.FactoryBean {\n"
                    + "  public Object getObject() { return null; }\n"
                    + "  public Class<?> getObjectType() { return NullRepo.class; }\n"
                    + "  public boolean isSingleton() { return true; }\n"
                    + "}\n",
                "package demo;\n"
                    // One line: the string-embedded "//" must not eat the
                    // class declaration (the discriminating probe shape).
                    + "@SuppressWarnings(\"//\") public class LazyFactory\n"
                    + "    implements org.springframework.beans.factory.FactoryBean {\n"
                    + "  public Object getObject() { throw new IllegalStateException(); }\n"
                    + "  public Class<?> getObjectType() { return LazyRepo.class; }\n"
                    + "  public boolean isSingleton() { return true; }\n"
                    + "}\n"),
        temp)) {
      CaptureLaneSupport.CaptureRun run = session.run;
      assertEquals(0, run.exitCode(), "the S1 direct boot completes");
      assertEquals(1, run.legacyBoots(), "exactly one boot");
      assertTrue(run.headlessEffective(),
          "the default headless run argument makes the EFFECTIVE type NONE");
      assertFalse(run.typeLookupInitialized(),
          "nothing probed the container during the boot");
      assertEquals(0, run.getBeanCalls(),
          "the machinery never calls getBean");

      // Leg 4 — direct mini probes closing the S1-owned contracts.
      Object factory = session.factory;
      Class<?> miniFactory = session.type("minicontainer.MiniFactory");

      // The throw-not-null contract (Spring 5.3.31
      // ConfigurableListableBeanFactory#getBeanDefinition throws
      // NoSuchBeanDefinitionException for unknown names) and its guard.
      Method getBeanDefinition =
          miniFactory.getMethod("getBeanDefinition", String.class);
      InvocationTargetException unknown = assertThrows(InvocationTargetException.class,
          () -> getBeanDefinition.invoke(factory, "unknownBean"),
          "getBeanDefinition must THROW for unknown names");
      assertTrue(unknown.getCause() instanceof IllegalArgumentException,
          "the mini models Spring's throw with a runtime exception");
      Method containsBeanDefinition =
          miniFactory.getMethod("containsBeanDefinition", String.class);
      assertFalse((Boolean) containsBeanDefinition.invoke(factory, "unknownBean"),
          "the containsBeanDefinition guard reads false");

      // The one-arg type-lookup initialization side effect and the
      // explicit flag-honoring forms (Spring 5.3.31
      // ConfigurableBeanFactory#getType(String) delegates to
      // getType(String, boolean) with allowInit=true).
      Method getTypeOneArg = miniFactory.getMethod("getType", String.class);
      Method getTypeTwoArg = miniFactory.getMethod("getType", String.class, boolean.class);
      miniFactory.getField("TYPE_LOOKUP_INITIALIZED").setBoolean(null, false);
      getTypeTwoArg.invoke(factory, "application", Boolean.FALSE);
      assertFalse((Boolean) miniFactory.getField("TYPE_LOOKUP_INITIALIZED").get(null),
          "the explicit no-init form honors its flag");
      getTypeOneArg.invoke(factory, "application");
      assertTrue((Boolean) miniFactory.getField("TYPE_LOOKUP_INITIALIZED").get(null),
          "the one-arg form models the initialization side effect");

      // The detected hazard vs the non-creating cache read (Spring
      // 5.3.31 FactoryBeanRegistrySupport#getCachedObjectForFactoryBean
      // never creates; getBean does).
      Method getCachedObjectForFactoryBean =
          miniFactory.getMethod("getCachedObjectForFactoryBean", String.class);
      Method getSingleton = miniFactory.getMethod("getSingleton", String.class);
      assertTrue(getSingleton.invoke(factory, "lazyRepo") != null,
          "the lazy factory's FACTORY singleton exists (created on demand)");
      assertEquals(null, getCachedObjectForFactoryBean.invoke(factory, "lazyRepo"),
          "a lazy factory's un-created product reads null — the factory"
              + " alone caches NOTHING");
      // The eager-SmartFactoryBean-under-a-lazy-definition, no-edge probe:
      // eagerness alone must not populate the cache on the lazy path.
      assertTrue(getSingleton.invoke(factory, "eagerLazy") != null,
          "the lazy eager factory's FACTORY singleton exists (created on demand)");
      assertEquals(null, getCachedObjectForFactoryBean.invoke(factory, "eagerLazy"),
          "a lazy definition is never eagerly pre-instantiated — the eager"
              + " flag alone must not cache the product");
      assertEquals(null, getCachedObjectForFactoryBean.invoke(factory, "application"),
          "a cache miss on a plain bean reads null without creating");

      // The ordinary null-produced bean: the sentinel sits in the
      // SINGLETON cache only (Spring 5.3.31 reserves the factory product
      // cache for FactoryBean-obtained objects); detection is by class
      // name because the real NullBean exposes no public surface.
      Object voidSingleton = getSingleton.invoke(factory, "voidBean");
      assertTrue(voidSingleton != null
          && "org.springframework.beans.factory.support.NullBean"
              .equals(voidSingleton.getClass().getName()),
          "the null-produced bean's singleton IS the NullBean sentinel");
      assertEquals(null, getCachedObjectForFactoryBean.invoke(factory, "voidBean"),
          "an ordinary null bean never enters the factory product cache");
      // Spring 5.3.31 AbstractBeanFactory#getType skips a cached NullBean
      // and predicts from the definition — the declared type survives.
      assertTrue(getTypeOneArg.invoke(factory, "voidBean") != null
              && "demo.VoidBean".equals(
                  ((Class<?>) getTypeOneArg.invoke(factory, "voidBean")).getName()),
          "getType keeps the declared type for the sentinel-held name"
              + " (a null product does not erase type metadata)");

      // The POSITIVE counterpart (the preserved insertion in
      // addFactoryBeanReturningNull): a FactoryBean whose dereferenced
      // product came back null caches the NullBean sentinel under the
      // name while getType keeps the advertised type.
      Object nullProduct = getCachedObjectForFactoryBean.invoke(factory, "nullRepo");
      assertTrue(nullProduct != null
          && "org.springframework.beans.factory.support.NullBean"
              .equals(nullProduct.getClass().getName()),
          "the null FactoryBean product IS the cached NullBean sentinel");
      assertTrue(getTypeOneArg.invoke(factory, "nullRepo") != null
              && "demo.NullRepo".equals(
                  ((Class<?>) getTypeOneArg.invoke(factory, "nullRepo")).getName()),
          "type lookup keeps the advertised type for the null product");

      assertEquals(0, miniFactory.getField("GET_BEAN_CALLS").getInt(null),
          "the cache read never counts as a getBean call");
      miniFactory.getMethod("getBean", String.class).invoke(factory, "application");
      assertEquals(1, miniFactory.getField("GET_BEAN_CALLS").getInt(null),
          "getBean counts its calls — the hazard probe the lane asserts"
              + " capture never triggers");

      // The unrequested-lazy singleton: lazyInit on the DEFINITION, the
      // singleton cache empty (nobody requested it).
      Object dormantDefinition = getBeanDefinition.invoke(factory, "dormant");
      assertTrue((Boolean) dormantDefinition.getClass().getMethod("isLazyInit")
              .invoke(dormantDefinition),
          "the unrequested singleton's definition is LAZY (a non-lazy"
              + " definition would be eagerly pre-instantiated)");
      Method containsSingleton = miniFactory.getMethod("containsSingleton",
          String.class);
      assertFalse((Boolean) containsSingleton.invoke(factory, "dormant"),
          "nobody requested the dormant singleton — the cache is empty");

      // Abstract (template) definitions are excluded from type
      // enumeration (Spring 5.3.31) while getBeanDefinitionNames keeps
      // listing them.
      java.lang.reflect.Method getNames3 = miniFactory.getMethod(
          "getBeanNamesForType", Class.class, boolean.class, boolean.class);
      java.util.List<String> templateNames = java.util.Arrays.asList(
          (String[]) getNames3.invoke(factory, session.type("demo.TemplateRepo"),
              Boolean.TRUE, Boolean.FALSE));
      assertFalse(templateNames.contains("template"),
          "an abstract template definition never type-matches");
      java.util.List<String> definitionNames = java.util.Arrays.asList(
          (String[]) miniFactory.getMethod("getBeanDefinitionNames")
              .invoke(factory));
      assertTrue(definitionNames.contains("template"),
          "getBeanDefinitionNames still lists the template definition");

      // Spring's @Qualifier is @Inherited: the class-level qualifier
      // survives onto the subclass.
      Class<?> qualifierType = session.type(
          "org.springframework.beans.factory.annotation.Qualifier");
      assertTrue(session.type("demo.GatewayChild").getAnnotation(
              qualifierType.asSubclass(java.lang.annotation.Annotation.class))
              != null,
          "a class-level @Qualifier is inherited by the subclass");
    }

    // Leg 3b — the bindToSpringApplication modeling: without the run
    // argument the application property (SERVLET) outranks the setter.
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        new CaptureLaneSupport.Fixture().skipHeadlessArg(), temp)) {
      assertFalse(session.run.headlessEffective(),
          "the modeled SERVLET property default must beat the setter"
              + " (receipt: #315 thread 4962696365)");
      assertEquals(1, session.run.legacyBoots());
    }

    // Leg 4b — the close-after-capture duty: a context whose
    // getBeanFactory() throws is still closed — and the lookup itself
    // is PROVEN to have run and failed (a skipped or non-throwing
    // lookup leaves the recorded flags false even though CLOSED flips
    // through the plain close).
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        new CaptureLaneSupport.Fixture().factoryLookupFails(true), temp)) {
      assertTrue(session.run.contextClosed(),
          "the machinery closes the booted context even when the lookup fails");
      Class<?> failingContext = session.type("minicontainer.ClosableFailingContext");
      assertTrue((Boolean) failingContext.getField("LOOKUP_INVOKED").get(null),
          "the failing-lookup leg PROVES the lookup ran before the close");
      assertTrue((Boolean) failingContext.getField("LOOKUP_FAILED").get(null),
          "the lookup genuinely threw — the close followed a real failure");
    }

    // Leg 5 — factory-CLASS vs PRODUCT-type lookups: a singleton factory
    // producing a NON-singleton product is found by its factory-class
    // lookup under the singleton-only form (the FACTORY's scope
    // governs), while the product-type lookup with the same flag still
    // excludes it (the PRODUCT's scope governs).
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        new CaptureLaneSupport.Fixture()
            .bean("application", "demo.Application", new String[0])
            .factoryBeanProducer("nonSingletonFactory", "demo.ProdRepo",
                "makeFactory", "demo.Config", "demo.NonSingletonProductFactory",
                new String[0], true)
            .sources(
                "package demo;\n"
                    + "public class Config {}\n",
                "package demo;\n"
                    + "public interface ProdRepo {}\n",
                "package demo;\n"
                    + "public class NonSingletonProductFactory\n"
                    + "    implements org.springframework.beans.factory.FactoryBean {\n"
                    + "  public Object getObject() { throw new IllegalStateException(); }\n"
                    + "  public Class<?> getObjectType() { return ProdRepo.class; }\n"
                    + "  public boolean isSingleton() { return false; }\n"
                    + "}\n"),
        temp)) {
      Object factory = session.factory;
      Class<?> miniFactory = session.type("minicontainer.MiniFactory");
      java.lang.reflect.Method getNames = miniFactory.getMethod(
          "getBeanNamesForType", Class.class, boolean.class, boolean.class);
      java.util.List<String> factoryClassNames = java.util.Arrays.asList(
          (String[]) getNames.invoke(factory,
              session.type("demo.NonSingletonProductFactory"),
              Boolean.FALSE, Boolean.TRUE));
      assertTrue(factoryClassNames.contains("nonSingletonFactory"),
          "a factory-CLASS lookup under includeNonSingletons=false uses the"
              + " FACTORY's (singleton) scope and finds the name");
      java.util.List<String> productTypeNames = java.util.Arrays.asList(
          (String[]) getNames.invoke(factory, session.type("demo.ProdRepo"),
              Boolean.FALSE, Boolean.TRUE));
      assertFalse(productTypeNames.contains("nonSingletonFactory"),
          "a PRODUCT-type lookup under includeNonSingletons=false uses the"
              + " PRODUCT's (non-singleton) scope and excludes the name");
      // The fall-through shape: a query matching BOTH the rejected
      // product AND the singleton factory (Object matches everything)
      // keeps the name — the FACTORY's scope governs that match.
      java.util.List<String> objectQueryNames = java.util.Arrays.asList(
          (String[]) getNames.invoke(factory, Object.class,
              Boolean.FALSE, Boolean.TRUE));
      assertTrue(objectQueryNames.contains("nonSingletonFactory"),
          "an Object query matching both the non-singleton product and the"
              + " singleton factory falls through to the factory match and"
              + " keeps the name");
    }
  }
}
