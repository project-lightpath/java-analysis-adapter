package demo;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

/**
 * Lookalike superclass: the demo-package spelling never satisfies arm B (the
 * scan requires the canonical org.springframework.scheduling.quartz.QuartzJobBean
 * superclass name). It implements Job only so the fixture compiles against the
 * canonical newJob(Class<? extends Job>) bound (round-2 finding 1).
 */
public abstract class QuartzJobBean implements Job {

  @Override
  public final void execute(JobExecutionContext context) throws JobExecutionException {}

  protected abstract void executeInternal(JobExecutionContext context)
      throws JobExecutionException;
}
