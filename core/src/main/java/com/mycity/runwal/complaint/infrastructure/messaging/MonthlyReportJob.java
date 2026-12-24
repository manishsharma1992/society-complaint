package com.mycity.runwal.complaint.infrastructure.messaging;

import com.mycity.runwal.complaint.application.command.SendMonthlyReportCommand;
import com.mycity.runwal.complaint.application.service.MonthlyReportService;
import com.mycity.runwal.complaint.infrastructure.config.MonthlyReportProperties;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Emails every tower last month's reports on the 1st; the six days after try again what did not go out. */
@Component
class MonthlyReportJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyReportJob.class);
    private static final String INDIA = "Asia/Kolkata";

    private final MonthlyReportService reports;
    private final MonthlyReportProperties properties;
    private final Clock clock;
    private final boolean mailAccountSet;

    MonthlyReportJob(MonthlyReportService reports, MonthlyReportProperties properties, Clock clock,
                     @Value("${spring.mail.username:}") String username,
                     @Value("${spring.mail.password:}") String password) {
        this.reports = reports;
        this.properties = properties;
        this.clock = clock;
        this.mailAccountSet = !username.isBlank() && !password.isBlank();
    }

    @Scheduled(cron = "0 0 9 1-7 * *", zone = INDIA)
    void sendLastMonth() {
        if (!mailAccountSet) {
            log.info("Monthly reports are not emailed: MAIL_USERNAME or MAIL_PASSWORD is not set");
            return;
        }
        YearMonth month = YearMonth.now(clock.withZone(ZoneId.of(INDIA))).minusMonths(1);
        properties.mailboxes().forEach((societyId, towers) -> towers.forEach((towerId, email) -> {
            if (!email.isBlank()) {
                send(new SendMonthlyReportCommand(societyId, towerId, month, email));
            }
        }));
    }

    /** Logs only the kind of error: the message of a mail error can contain the address. */
    private void send(SendMonthlyReportCommand command) {
        try {
            if (reports.send(command)) {
                log.info("Emailed tower {} its reports for {}", command.towerId(), command.month());
            }
        } catch (RuntimeException e) {
            log.warn("Tower {} did not get its reports for {}: {}", command.towerId(), command.month(),
                    e.getClass().getSimpleName());
        }
    }
}
