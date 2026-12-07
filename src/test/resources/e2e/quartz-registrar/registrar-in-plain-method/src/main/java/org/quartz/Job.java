package org.quartz;

/** Fixture-declared stub at the canonical Quartz FQN (no runtime vendored). */
public interface Job {
  void execute(JobExecutionContext context) throws JobExecutionException;
}
