package com.mycity.runwal.complaint.infrastructure.config;

import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.ddd.annotation.DomainService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Registers application and domain services as beans by their building-block annotation,
 * so those layers need no Spring stereotype annotations. Scheduling gives the reminder timers their TaskScheduler.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(MonthlyReportProperties.class)
@ComponentScan(
        basePackages = "com.mycity.runwal.complaint",
        useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.ANNOTATION, classes = {ApplicationService.class, DomainService.class}))
class ComplaintServiceConfig {
}
