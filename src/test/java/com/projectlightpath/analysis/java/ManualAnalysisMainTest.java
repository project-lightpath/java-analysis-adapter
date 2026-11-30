package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Issue #97: the manual CLI must reject unknown options — a typo'd or
 * version-mismatched flag silently looking like success is the
 * "incomplete scan must be visible" defect class in CLI form
 * (probe-verified: a pre-#83 checkout printed "manual Java analysis
 * passed" while silently dropping --attestation).
 */
class ManualAnalysisMainTest {

  @Test
  void attestationOutputWithoutAttestationIsRejected() {
    // Review finding 1: the companion flag alone was silently ignored —
    // the exact #97 defect class surviving inside the fix.
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--context=c.json", "--output=o.json", "--attestation-output=r.json"}));
    assertTrue(error.getMessage().contains("attestation-output"),
        "the message names the orphaned flag: " + error.getMessage());
  }

  @Test
  void unknownOptionsAreRejectedWithTheValidList() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {"--attestion=x.json"}));
    assertTrue(error.getMessage().contains("--attestion=x.json"),
        "the message names the rejected option: " + error.getMessage());
    // The FULL sorted valid list, not a substring (review finding 4).
    assertEquals("unknown argument --attestion=x.json"
        + " (valid arguments: --attestation, --attestation-output,"
        + " --context, --output)", error.getMessage());
  }

  @Test
  void everyKnownOptionIsAccepted() {
    Map<String, String> options = ManualAnalysisMain.options(new String[] {
        "--context=c.json", "--output=o.json",
        "--attestation=a.json", "--attestation-output=r.json"});
    assertEquals(Map.of(
        "context", "c.json",
        "output", "o.json",
        "attestation", "a.json",
        "attestation-output", "r.json"), options);
  }

  @Test
  void nonOptionArgumentsAreStillRejected() {
    assertThrows(IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {"context=c.json"}));
    assertThrows(IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {"--context="}));
  }
}
