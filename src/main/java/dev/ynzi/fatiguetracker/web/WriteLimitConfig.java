package dev.ynzi.fatiguetracker.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.time.Clock;

/** Enregistre {@link WriteLimitFilter} après Spring Security, qui fournit le compte connecté. */
@Configuration
public class WriteLimitConfig {

    @Bean
    public FilterRegistrationBean<WriteLimitFilter> writeLimitFilter(WriteLimitProperties properties, Clock clock,
                                                                     ObjectMapper objectMapper) {
        var registration = new FilterRegistrationBean<>(new WriteLimitFilter(properties, clock, objectMapper));
        registration.setOrder(Ordered.LOWEST_PRECEDENCE);
        return registration;
    }
}
