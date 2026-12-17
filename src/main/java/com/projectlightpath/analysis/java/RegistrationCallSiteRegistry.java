package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * The #267 registry-c rows: one declarative registration call-site row
 * per consumed receiver × method — receiver type + method pattern →
 * bound member. The pilot's schema-homes-with-first-rows ruling: the
 * registry lands WITH its first four rows (GREEN mints no empty
 * classes).
 *
 * <p>The row carries IDENTITY and CHANNEL data only: which mechanism
 * adapter discovers the sites ({@link Mechanism} — the textual
 * receiver-resolution arm in {@code RegistrationCallSiteTextualScanning},
 * or the javac-bound arm in {@code JavacRegistrationCallSiteResolver}),
 * the argument shape the site binds, the enclosing-site admission
 * gate, and the fact channel with its certainty ceiling. The channel
 * is machine-checked: FRAMEWORK_ENTRYPOINT rows cap at POSSIBLE (the
 * #160 entrypoint-ladder ceiling — metadata presence never promotes
 * an entrypoint fact), the PROVIDER_LANE row keeps the DEFINITE
 * ceiling the javac-bound uniqueness gate legitimately reaches
 * (ServiceLoaderDescriptorScanner:157 — never downgraded; attestation
 * chains require DEFINITE roots). The per-row rationale cites #267,
 * the seam it retires, and the precedent (the javadoc-preservation
 * rule).
 *
 * <p>Charter boundaries (issue #267): the retirement scope is the
 * DISCOVERY seam only — the Quartz arm-A/B inheritance entry gate,
 * the quartzFacts minting (ledger entry 7's registry-b boundary,
 * #266), and the provider-lane ladder are untouched. The Router DSL
 * rows cover the DSL-REFERRED handlers only; RouterFunction bean
 * IMPLEMENTATIONS are #266's SPI super-type rows (the hybrid-fit
 * call recorded in both issues).
 */
final class RegistrationCallSiteRegistry {

  /** The binding mechanism that discovers a row's sites. */
  enum Mechanism { TEXTUAL_RECEIVER, JAVAC_BOUND }

  /** The argument shape a row's site binds. */
  enum ArgumentShape { FIRST_ARG_CLASS_LITERAL, HANDLER_METHOD_REFERENCE }

  /** The enclosing-site admission gate (the row's dispatch value; the gate logic is adapter content). */
  enum SiteGate { QUARTZ_REGISTRAR_BEAN, NONE, ROUTER_BEAN_RETURN }

  /** The fact channel a row's sites feed (selects the minting path; machine-checked against the ceiling). */
  enum Channel { FRAMEWORK_ENTRYPOINT, PROVIDER_LANE }

  /** One declarative registration call-site row: all fields are load-bearing data. */
  record RegistrationCallSiteRow(
      String receiverFqn,
      String method,
      Mechanism mechanism,
      ArgumentShape argument,
      SiteGate siteGate,
      String handlerInterfaceFqn,
      String gateReturnFqn,
      Channel channel,
      SemanticCallFacts.Certainty ceiling,
      String rationale) {

    RegistrationCallSiteRow {
      if (receiverFqn == null || receiverFqn.isBlank()
          || method == null || method.isBlank()
          || mechanism == null || argument == null || siteGate == null
          || channel == null || ceiling == null
          || rationale == null || rationale.isBlank()) {
        throw new IllegalArgumentException("malformed call-site row: " + receiverFqn);
      }
      boolean handlerRow = argument == ArgumentShape.HANDLER_METHOD_REFERENCE;
      if ((handlerRow && handlerInterfaceFqn == null)
          || (!handlerRow && handlerInterfaceFqn != null)) {
        throw new IllegalArgumentException(
            "handlerInterfaceFqn required exactly on HANDLER_METHOD_REFERENCE rows: "
                + receiverFqn);
      }
      boolean routerGate = siteGate == SiteGate.ROUTER_BEAN_RETURN;
      if ((routerGate && gateReturnFqn == null)
          || (!routerGate && gateReturnFqn != null)) {
        throw new IllegalArgumentException(
            "gateReturnFqn required exactly on ROUTER_BEAN_RETURN rows: " + receiverFqn);
      }
    }
  }

  /**
   * The four registry-c rows: the Quartz registrar (the retired textual
   * seam), the ServiceLoader discovery (the retired javac-bound
   * matching), and the two Router DSL variants (NEW coverage — the
   * FALSE_SILENCE surface this issue closes).
   */
  static List<RegistrationCallSiteRow> rows() {
    return List.of(
        new RegistrationCallSiteRow(
            "org.quartz.JobBuilder", "newJob",
            Mechanism.TEXTUAL_RECEIVER, ArgumentShape.FIRST_ARG_CLASS_LITERAL,
            SiteGate.QUARTZ_REGISTRAR_BEAN, null, null,
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the Quartz registrar seam retires into the textual row"
                + " (behavior identical; the Z-cell + e2e quartz-registrar arbiter)."),
        new RegistrationCallSiteRow(
            "java.util.ServiceLoader", "load",
            Mechanism.JAVAC_BOUND, ArgumentShape.FIRST_ARG_CLASS_LITERAL,
            SiteGate.NONE, null, null,
            Channel.PROVIDER_LANE, SemanticCallFacts.Certainty.DEFINITE,
            "#267: the javac-bound ServiceLoader discovery retires into the row;"
                + " the provider-lane DEFINITE ladder (isUnique:136-151) is preserved,"
                + " never downgraded — attestation chains require DEFINITE roots."),
        new RegistrationCallSiteRow(
            "org.springframework.web.servlet.function.RouterFunctions", "route",
            Mechanism.JAVAC_BOUND, ArgumentShape.HANDLER_METHOD_REFERENCE,
            SiteGate.ROUTER_BEAN_RETURN,
            "org.springframework.web.servlet.function.HandlerFunction",
            "org.springframework.web.servlet.function.RouterFunction",
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the WebMvc.fn Router DSL-referenced handlers (the #266 hybrid-fit"
                + " call: bean IMPLEMENTATIONS stay registry-b's SPI super-type rows)."),
        new RegistrationCallSiteRow(
            "org.springframework.web.reactive.function.server.RouterFunctions", "route",
            Mechanism.JAVAC_BOUND, ArgumentShape.HANDLER_METHOD_REFERENCE,
            SiteGate.ROUTER_BEAN_RETURN,
            "org.springframework.web.reactive.function.server.HandlerFunction",
            "org.springframework.web.reactive.function.server.RouterFunction",
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the WebFlux.fn Router DSL row (the §0 spike receipt, both variants)."));
  }

  /** The receiver simple name ("JobBuilder") of one row. */
  static String simpleName(RegistrationCallSiteRow row) {
    String fqn = row.receiverFqn();
    return fqn.substring(fqn.lastIndexOf('.') + 1);
  }

  private RegistrationCallSiteRegistry() {}
}
