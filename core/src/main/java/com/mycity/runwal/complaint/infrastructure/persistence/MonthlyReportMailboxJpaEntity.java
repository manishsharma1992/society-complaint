package com.mycity.runwal.complaint.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(schema = "complaint", name = "monthly_report_mailbox")
class MonthlyReportMailboxJpaEntity {

    @EmbeddedId
    Key key;

    @Column(nullable = false)
    String email;

    @Column(name = "changed_by", nullable = false)
    long changedBy;

    @Column(name = "changed_at", nullable = false)
    Instant changedAt;

    protected MonthlyReportMailboxJpaEntity() {
    }

    MonthlyReportMailboxJpaEntity(Key key, String email, long changedBy, Instant changedAt) {
        this.key = key;
        this.email = email;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    @Embeddable
    record Key(@Column(name = "society_id") long societyId, @Column(name = "tower_id") long towerId) {
    }
}
