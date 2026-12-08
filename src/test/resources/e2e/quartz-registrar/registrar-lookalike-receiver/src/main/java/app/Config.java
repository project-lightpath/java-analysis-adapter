package app;

import demo.JobBuilder;
import demo.MyJob;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  @Bean
  public JobDetail myJobDetail() {
    return (JobDetail) JobBuilder.newJob(MyJob.class);
  }
}
