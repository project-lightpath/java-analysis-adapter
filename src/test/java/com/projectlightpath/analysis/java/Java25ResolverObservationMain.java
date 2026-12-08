package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;

/**
 * Recording entry for the frozen JDK 25 resolver baseline (issue #187).
 *
 * <p>Exists ONLY to (re-)record
 * {@code spike/results/javac-symbol-resolver-observation-25.json} under
 * the digest-pinned Temurin 25.0.5.1+2 — the JDK {@code make
 * java25-e2e} bootstraps. HARD FAILS unless the runtime is feature 25
 * before writing anything (plan review r2 R2-3): a run under another
 * JDK must not be able to poison the record. On a 25 pin advance,
 * re-record; never diff across pins (#64 discipline). Not a @Test, so
 * no lane count is affected.
 */
public final class Java25ResolverObservationMain {

  private Java25ResolverObservationMain() {}

  public static void main(String[] args) throws Exception {
    Path report = null;
    Path work = null;
    for (int index = 0; index < args.length; index++) {
      if ("--report".equals(args[index]) && index + 1 < args.length) {
        report = Path.of(args[++index]);
      } else if ("--work".equals(args[index]) && index + 1 < args.length) {
        work = Path.of(args[++index]);
      }
    }
    if (report == null || work == null) {
      throw new IllegalArgumentException("usage: --work <dir> --report <file>");
    }
    if (Runtime.version().feature() != 25) {
      throw new IllegalStateException(
          "the 25 baseline may only be recorded under a JDK 25 runtime (found "
              + Runtime.version() + "); run this main with the pinned "
              + "Temurin 25 that make java25-e2e bootstraps");
    }
    JsonNode first = Java25ResolverObservationHarness.observe(work.resolve("run-1"));
    JsonNode second = Java25ResolverObservationHarness.observe(work.resolve("run-2"));
    String firstView = Java25ResolverObservationHarness.comparedView(first);
    if (!firstView.equals(Java25ResolverObservationHarness.comparedView(second))) {
      throw new IllegalStateException(
          "the 25 observation is not deterministic; refusing to record");
    }
    Java25ResolverObservationHarness.requireDeterministicMessages(first, second);
    Java25ResolverObservationHarness.write(first, report);
    System.out.println("wrote " + report);
    // Issue #192: the message-churn signal. The compared view is blind
    // to diagnostic message text by design (#187 r1 F1); these lines
    // and the record's additive messageDigest fields are the only
    // places message churn is visible — diff them in the pin-advance
    // PR (never across pins).
    for (String line : Java25ResolverObservationHarness.messageDigestReport(first)) {
      System.out.println(line);
    }
  }
}
