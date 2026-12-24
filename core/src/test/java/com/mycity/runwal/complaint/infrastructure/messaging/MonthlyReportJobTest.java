package com.mycity.runwal.complaint.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import com.mycity.runwal.complaint.application.command.SendMonthlyReportCommand;
import com.mycity.runwal.complaint.application.service.MonthlyReportService;
import com.mycity.runwal.complaint.infrastructure.config.MonthlyReportProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

@ExtendWith(OutputCaptureExtension.class)
class MonthlyReportJobTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final SendMonthlyReportCommand TO_7 = new SendMonthlyReportCommand(1, 7, DECEMBER, "seven@example.org");
    private static final SendMonthlyReportCommand TO_8 = new SendMonthlyReportCommand(1, 8, DECEMBER, "eight@example.org");

    private final MonthlyReportService reports = mock(MonthlyReportService.class);

    private MonthlyReportJob job(String now, String username, String password) {
        return new MonthlyReportJob(reports, new MonthlyReportProperties(Map.of(1L,
                Map.of(7L, "seven@example.org", 8L, "eight@example.org", 9L, " "))),
                Clock.fixed(Instant.parse(now), ZoneOffset.UTC), username, password);
    }

    @Test
    void inJanuaryEveryTowerWithAnAddressGetsDecember() {
        job("2027-01-01T03:30:00Z", "seva@example.org", "secret").sendLastMonth();

        then(reports).should().send(TO_7);
        then(reports).should().send(TO_8);
        then(reports).shouldHaveNoMoreInteractions();
    }

    @Test
    void theMonthIsTheOneInIndia() {
        job("2026-12-31T20:00:00Z", "seva@example.org", "secret").sendLastMonth(); // 1:30 am on 1 January there

        then(reports).should().send(TO_7);
    }

    @Test
    void oneRefusedEmailDoesNotStopTheOthersAndNoAddressIsLogged(CapturedOutput log) {
        given(reports.send(TO_7)).willThrow(new MailSendException("550 no such user seven@example.org"));
        given(reports.send(TO_8)).willThrow(new MailSendException("550 no such user eight@example.org"));

        job("2027-01-01T03:30:00Z", "seva@example.org", "secret").sendLastMonth();

        then(reports).should().send(TO_7);
        then(reports).should().send(TO_8);
        assertThat(log).contains("Tower 7", "Tower 8", "MailSendException").doesNotContain("@example.org");
    }

    @Test
    void withoutTheMailAccountNothingIsSent(CapturedOutput log) {
        job("2027-01-01T03:30:00Z", "", "").sendLastMonth();
        job("2027-01-01T03:30:00Z", "seva@example.org", "").sendLastMonth();

        then(reports).shouldHaveNoInteractions();
        assertThat(log).contains("MAIL_PASSWORD");
    }

    @Test
    void runsAtNineInIndiaOnTheFirstSevenDays() throws NoSuchMethodException {
        Scheduled scheduled = MonthlyReportJob.class.getDeclaredMethod("sendLastMonth").getAnnotation(Scheduled.class);
        CronExpression cron = CronExpression.parse(scheduled.cron());

        assertThat(scheduled.zone()).isEqualTo("Asia/Kolkata");
        assertThat(cron.next(java.time.LocalDateTime.of(2027, 1, 6, 10, 0))).isEqualTo("2027-01-07T09:00:00");
        assertThat(cron.next(java.time.LocalDateTime.of(2027, 1, 7, 9, 0))).isEqualTo("2027-02-01T09:00:00");
    }
}
