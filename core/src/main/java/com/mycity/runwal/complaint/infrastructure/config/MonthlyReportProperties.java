package com.mycity.runwal.complaint.infrastructure.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the monthly report emails go.
 *
 * @param mailboxes society, then tower, then the committee's address; blank means no email
 */
@ConfigurationProperties("complaint.monthly-report")
public record MonthlyReportProperties(Map<Long, Map<Long, String>> mailboxes) {

    public MonthlyReportProperties {
        mailboxes = mailboxes == null ? Map.of() : mailboxes;
    }
}
