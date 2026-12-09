package demo;

import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  public JobDetail myJobDetail() {
    return JobBuilder.newJob(MyJob.class).build();
  }
}
