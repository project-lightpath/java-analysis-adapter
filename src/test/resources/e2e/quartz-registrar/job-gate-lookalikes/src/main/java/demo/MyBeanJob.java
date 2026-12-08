package demo;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class MyBeanJob extends QuartzJobBean {

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {}
}
