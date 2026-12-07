package org.quartz;

/**
 * Fixture-declared stub at the canonical Quartz FQN (no runtime vendored).
 * The newJob bound is the canonical registrar signature the call-site
 * matcher reasons about: {@code newJob(Class<? extends Job>)} returning a
 * builder whose {@code build()} yields a JobDetail.
 */
public class JobBuilder {

  public static JobBuilder newJob(Class<? extends Job> type) { return new JobBuilder(); }

  public JobDetail build() { return null; }
}
