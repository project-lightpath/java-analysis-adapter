package io.quarkus.runtime;

/**
 * Fixture stub occupying the canonical FQN so the compact fixture compiles
 * without a Quarkus distribution on the classpath (issue #165 L3). The
 * scanner's runner evidence is the canonical-import-backed
 * {@code Quarkus.run(} spelling, which this stub satisfies exactly; the
 * method is never invoked — the test analyzes, it does not launch.
 */
public class Quarkus {
  private Quarkus() {}

  public static void run(String[] args) {
    throw new UnsupportedOperationException("fixture stub; never launched");
  }
}
