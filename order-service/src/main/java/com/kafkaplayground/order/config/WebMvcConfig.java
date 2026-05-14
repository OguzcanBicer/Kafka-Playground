package com.kafkaplayground.order.config;

import com.kafkaplayground.common.correlation.CorrelationIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebMvcConfig {

  /**
   * Run the correlation id filter before any application filter so every log line — including those
   * emitted while Spring is still resolving the request — has the id.
   */
  @Bean
  public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
    FilterRegistrationBean<CorrelationIdFilter> reg =
        new FilterRegistrationBean<>(new CorrelationIdFilter());
    reg.addUrlPatterns("/*");
    reg.setOrder(Integer.MIN_VALUE);
    return reg;
  }
}
