package com.mycity.runwal.notification.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** All endpoints of this context live under /notification (so /api/notification/... behind the app's /api context path). */
@Configuration
class NotificationWebConfig implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix("/notification", HandlerTypePredicate.forBasePackage("com.mycity.runwal.notification"));
    }
}
