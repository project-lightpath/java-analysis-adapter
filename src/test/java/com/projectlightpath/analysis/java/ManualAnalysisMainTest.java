package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
  void unknownOptionsAreRejectedWithTheValidList() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {"--attestion=x.json"}));
    assertTrue(error.getMessage().contains("--attestion=x.json"),
        "the message names the rejected option: " + error.getMessage());
    assertTrue(error.getMessage().contains("attestation"),
        "the message lists the valid options: " + error.getMessage());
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

  /**
   * Issue #118: an orphan --attestation-output (without
   * --attestation) must be rejected loudly at flag validation,
   * before any scan runs — a chain the user asked for being
   * silently dropped while the run looks successful is the #97
   * "dropped input" defect class (probe receipts R2/R1: exit 0,
   * facts written, chain NOT written).
   */
  @Test
  void orphanAttestationOutputWithoutAttestationIsRejected() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--context=c.json", "--output=o.json", "--attestation-output=r.json"}));
    assertTrue(error.getMessage().contains("--attestation-output"),
        "the message names the orphan flag: " + error.getMessage());
    assertTrue(error.getMessage().contains("requires --attestation"),
        "the message names the missing pair: " + error.getMessage());
  }

  /**
   * Over-rejection guard for the #118 fix: --attestation without
   * --attestation-output still PARSES — that direction is rejected
   * later by run()'s required() (and by the make pairing guard),
   * not by the parser.
   */
  @Test
  void attestationWithoutAttestationOutputStillParses() {
    Map<String, String> options = ManualAnalysisMain.options(new String[] {
        "--context=c.json", "--output=o.json", "--attestation=a.json"});
    assertEquals("a.json", options.get("attestation"));
    assertFalse(options.containsKey("attestation-output"));
  }

  /**
   * Review round 1 (#118): the per-argument unknown-flag rejection
   * (inside the parse loop) must fire BEFORE the post-loop orphan
   * pairing check — a typo'd flag plus an orphan must surface the
   * unknown-flag message with the valid list, not the pairing
   * message. Pins the deterministic validation ordering.
   */
  @Test
  void unknownFlagIsRejectedBeforeTheOrphanPairingCheck() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--context=c.json", "--output=o.json",
            "--attestation-output=r.json", "--attestion=x.json"}));
    assertTrue(error.getMessage().contains("unknown argument"),
        "the unknown flag wins over the orphan pairing: " + error.getMessage());
    assertTrue(error.getMessage().contains("--attestion=x.json"),
        "the message names the rejected option: " + error.getMessage());
  }

  /**
   * Review round 1 (#118): pairwise interaction — an orphan
   * --attestation-output is rejected even when the other optional
   * flag (--advisory) is present and well-formed.
   */
  @Test
  void orphanAttestationOutputIsRejectedAlongsideAdvisory() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--context=c.json", "--output=o.json",
            "--advisory=demo.Outer$Inner", "--attestation-output=r.json"}));
    assertTrue(error.getMessage().contains("requires --attestation"),
        "the orphan pairing check still fires with --advisory present: "
            + error.getMessage());
  }
}
