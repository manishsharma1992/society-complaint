package com.mycity.runwal.complaint.infrastructure.persistence;

import com.mycity.runwal.complaint.application.port.SentReports;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.time.Instant;
import java.time.YearMonth;
import org.springframework.stereotype.Component;

@Component
class SentReportsAdapter implements SentReports {

    private final MonthlyReportJpaRepository reports;

    SentReportsAdapter(MonthlyReportJpaRepository reports) {
        this.reports = reports;
    }

    @Override
    public boolean wasSent(SocietyId societyId, TowerId towerId, YearMonth month) {
        return reports.existsById(key(societyId, towerId, month));
    }

    @Override
    public void markSent(SocietyId societyId, TowerId towerId, YearMonth month, Instant at) {
        reports.save(new MonthlyReportJpaEntity(key(societyId, towerId, month), at));
    }

    private static MonthlyReportJpaEntity.Key key(SocietyId societyId, TowerId towerId, YearMonth month) {
        return new MonthlyReportJpaEntity.Key(societyId.value(), towerId.value(), month.atDay(1));
    }
}
