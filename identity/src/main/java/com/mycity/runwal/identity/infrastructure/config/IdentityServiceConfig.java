package com.mycity.runwal.identity.infrastructure.config;

import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.ddd.annotation.DomainService;
import com.mycity.runwal.identity.application.service.WhatsAppLoginSettings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Registers application and domain services as beans by their building-block annotation,
 * so those layers need no Spring stereotype annotations.
 */
@Configuration
@ComponentScan(
        basePackages = "com.mycity.runwal.identity",
        useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.ANNOTATION, classes = {ApplicationService.class, DomainService.class}))
class IdentityServiceConfig {

    /** Login by WhatsApp is off while the number is blank. */
    @Bean
    WhatsAppLoginSettings whatsAppLoginSettings(@Value("${identity.whatsapp-login.number:}") String number,
                                                @Value("${identity.whatsapp-login.site:}") String site) {
        return new WhatsAppLoginSettings(number, site);
    }
}
