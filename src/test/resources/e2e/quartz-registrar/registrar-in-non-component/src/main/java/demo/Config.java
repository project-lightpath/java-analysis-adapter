package demo;

import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Bean;

public class Config {

  @Bean
  public JobDetail myJobDetail() {
    return JobBuilder.newJob(MyJob.class).build();
  }
}
