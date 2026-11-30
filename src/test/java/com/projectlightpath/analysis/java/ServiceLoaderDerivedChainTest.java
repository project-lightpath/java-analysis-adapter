package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Issue #88 derived-chain cells: dataflow-limited local-variable provenance
 * from the load statement to consumption in later statements of the same
 * block, plus the receiver-mismatch tolerance (line-scoped). Every ambiguous
 * shape abstains; the failure mode must stay lost-correlation.
 */
class ServiceLoaderDerivedChainTest {

  private static final String DERIVED = """
      import java.util.ServiceLoader;
      class Bridge {
        void audit() {
          Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
          p.record();
        }
      }
      """;

  @Test
  void d1LocalChainThroughFindFirstOrElseThrowCorrelates() {
    ServiceLoaderCallSite site = siteAt(DERIVED, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        DERIVED, site, "record", 5, "p"));
  }

  @Test
  void d7ReceiverSpellingMismatchToleratedWhenUniqueOnLine() {
    ServiceLoaderCallSite site = siteAt(DERIVED, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        DERIVED, site, "record", 5, "r1"));
  }

  @Test
  void d2ExpressionStatementLoadWithSeparateConsumptionAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            other.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "other"));
  }

  @Test
  void d3ReassignedLocalAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p = null;
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d4NestedBlockConsumptionAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            if (p != null) {
              p.record();
            }
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d5ReplacingCallInInitializerAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = wrap(ServiceLoader.load(Provider.class).findFirst().orElseThrow());
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d6FindFirstOnlyLocalAbstainsAndLambdaConsumptionAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            var optional = ServiceLoader.load(Provider.class).findFirst();
            optional.ifPresent(value -> value.record());
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, null));
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "ifPresent", 5, "optional"));
  }

  @Test
  void d8ReceiverMismatchWithSecondCallOnLineAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record(); other.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "r1"));
  }

  @Test
  void d9ConsumptionBeforeLoadAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            p.record();
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 4, "p"));
  }

  @Test
  void d10TwoLoadSitesCorrelateThroughTheirOwnLocalsOnly() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider first = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            Other second = ServiceLoader.load(Other.class).findFirst().orElseThrow();
            second.record();
          }
        }
        """;
    ServiceLoaderCallSite first =
        siteAt(source, "ServiceLoader.load(Provider.class)");
    ServiceLoaderCallSite second =
        siteAt(source, "ServiceLoader.load(Other.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, first, "record", 6, "second"));
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, second, "record", 6, "second"));
  }

  @Test
  void d11ExplicitClassLoaderSiteAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit(ClassLoader loader) {
            Provider p = ServiceLoader.load(Provider.class, loader).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    int offset = source.indexOf("ServiceLoader.load(Provider.class");
    ServiceLoaderCallSite site =
        new ServiceLoaderCallSite("Provider", true, offset, 4);
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d12MethodReferenceConsumptionAbstains() {
    String source = """
        import java.util.ServiceLoader;
        import java.util.function.Consumer;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            consume(p::record);
          }
          void consume(Consumer<Provider> consumer) { }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d13LocalShadowedInNestedBlockAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            {
              Provider p = null;
              p.record();
            }
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 7, "p"));
  }

  @Test
  void d14SameStatementAndDerivedPathsCorrelateIndependently() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            ServiceLoader.load(Provider.class).findFirst().ifPresent(value -> value.record());
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite sameStatement =
        siteAt(source, "ServiceLoader.load(Provider.class).findFirst().ifPresent");
    ServiceLoaderCallSite derived = siteAt(source, "ServiceLoader.load(Provider.class).findFirst().orElseThrow");
    assertTrue(ServiceLoaderCallSiteSource.invokeIsLexicallyBound(
        source, sameStatement, "record", 4, null));
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, derived, "record", 6, "p"));
  }

  @Test
  void d16VarLocalCorrelates() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            var p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d17ForHeaderLoadConsumedInBodyAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            for (Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
                 p != null; p = null) {
              p.record();
            }
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d18QualifiedAssignmentTargetAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          Provider holder;
          void audit() {
            Provider p = null;
            holder.p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 7, "p"));
  }

  @Test
  void d19ThisQualifiedTargetAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          Provider p;
          void audit() {
            this.p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d20TwoMatchingReceiverCallsOnLineAbstain() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record(); p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d21FinalLocalCorrelates() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            final Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d22QualifiedLoadSpellingCorrelates() {
    String source = """
        class Bridge {
          void audit() {
            Provider p = java.util.ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "java.util.ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 4, "p"));
  }

  @Test
  void d23LoaderTypedLocalAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            var p = ServiceLoader.load(Provider.class);
            p.stream();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "stream", 5, "p"));
  }

  @Test
  void d24ForHeaderUpdateClauseConsumptionCorrelates() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            for (Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
                 p != null; p.record()) {
              break;
            }
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d25OrElseThrowOutsideDirectChainAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d26CastInitializerAbstains() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider p = (Provider) ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void d27MethodReferenceSiblingOnTheConsumingLineAbstains() {
    String source = """
        import java.util.ServiceLoader;
        import java.util.function.Consumer;
        class Bridge {
          void audit() {
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record(); consume(p::record);
          }
          void consume(Consumer<Provider> consumer) { }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  @Test
  void d28GenericTypeSpellingCorrelates() {
    String source = """
        import java.util.List;
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            List<Provider> p = java.util.ServiceLoader
                .stream(ServiceLoader.load(Provider.class), false).toList();
            p.clear();
          }
        }
        """;
    // A generic TYPE spelling is not the direct-chain shape; the derived
    // path must abstain (the local holds a List, not the provider). The
    // positive generic direction is pinned by d28b.
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertFalse(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "clear", 5, "p"));
  }

  @Test
  void d28bGenericTypeLocalThroughDirectChainCorrelates() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            Provider<String> p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 5, "p"));
  }

  @Test
  void stringLiteralDelimitersDoNotLeakIntoTheScans() {
    String source = """
        import java.util.ServiceLoader;
        class Bridge {
          void audit() {
            String noise = "p = load(x).record(); }";
            Provider p = ServiceLoader.load(Provider.class).findFirst().orElseThrow();
            p.record();
          }
        }
        """;
    ServiceLoaderCallSite site = siteAt(source, "ServiceLoader.load(Provider.class)");
    assertTrue(ServiceLoaderDerivedChain.invokeIsBoundThroughLocal(
        source, site, "record", 6, "p"));
  }

  private static ServiceLoaderCallSite siteAt(String source, String marker) {
    int offset = source.indexOf(marker);
    int line = (int) source.substring(0, offset).chars().filter(value -> value == '\n').count() + 1;
    return new ServiceLoaderCallSite("Provider", false, offset, line);
  }
}
