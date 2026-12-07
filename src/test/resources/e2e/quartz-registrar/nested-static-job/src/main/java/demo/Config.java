package demo;

import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  @Bean
  public JobDetail myJobDetail() {
    return JobBuilder.newJob(Jobs.NestedJob.class).build();
  }
}
