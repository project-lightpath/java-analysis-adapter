package demo;

import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  @Bean
  public JobDetail myJobDetail() {
    return JobBuilder.newJob(MyJob.class).build();
  }

  @Bean
  public JobDetail myBeanJobDetail() {
    return JobBuilder.newJob(MyBeanJob.class).build();
  }
}
