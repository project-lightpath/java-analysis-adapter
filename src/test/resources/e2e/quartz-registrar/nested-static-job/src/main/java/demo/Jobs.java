package demo;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class Jobs {

  public static class NestedJob implements Job {

    public void execute(JobExecutionContext context) throws JobExecutionException {}
  }
}
