package demo;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.scheduling.quartz.QuartzJobBean;

public class BothJob extends QuartzJobBean implements Job {

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {}
}
