package demo;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class MyJob implements Job {

  @Override
  public void execute(JobExecutionContext context) throws JobExecutionException {}
}
