package org.springframework.scheduling.quartz;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

/**
 * Fixture-declared stub at the canonical Spring FQN (no runtime vendored).
 * Contract pinned by PLAN-166 §4 (round-1 finding 5): implements Job (the
 * registrar's {@code newJob(Class<? extends Job>)} bound), a concrete final
 * execute (arm-B fixtures that do not override it still compile), and an
 * abstract executeInternal (the #executeInternal callee exists as an
 * override in the fixture).
 */
public abstract class QuartzJobBean implements Job {

  @Override
  public final void execute(JobExecutionContext context) throws JobExecutionException {}

  protected abstract void executeInternal(JobExecutionContext context)
      throws JobExecutionException;
}
