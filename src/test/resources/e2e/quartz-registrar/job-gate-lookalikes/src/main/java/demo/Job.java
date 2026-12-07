package demo;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

/**
 * Lookalike job interface: the demo-package spelling never satisfies arm A
 * (the scan matches the implements clause spelling, not the type hierarchy —
 * Z12 pins that a user interface extending org.quartz.Job is still not the
 * canonical clause). It extends org.quartz.Job only so the fixture compiles
 * against the canonical newJob(Class<? extends Job>) bound (round-2 finding 1).
 */
public interface Job extends org.quartz.Job {

  @Override
  void execute(JobExecutionContext context) throws JobExecutionException;
}
