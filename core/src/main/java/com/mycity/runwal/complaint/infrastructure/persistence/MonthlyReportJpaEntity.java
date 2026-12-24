package com.mycity.runwal.complaint.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(schema = "complaint", name = "monthly_report")
class MonthlyReportJpaEntity {

    @EmbeddedId
    Key key;

    @Column(name = "sent_at", nullable = false)
    Instant sentAt;

    protected MonthlyReportJpaEntity() {
    }

    MonthlyReportJpaEntity(Key key, Instant sentAt) {
        this.key = key;
        this.sentAt = sentAt;
    }

    /** @param month its first day */
    @Embeddable
    record Key(@Column(name = "society_id") long societyId, @Column(name = "tower_id") long towerId, LocalDate month) {
    }
}
