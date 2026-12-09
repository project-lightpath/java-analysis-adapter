package demo;

import org.quartz.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  @Bean
  public org.quartz.JobDetail myJobDetail() {
    return JobBuilder.newJob(MyJob.class).build();
  }
}
