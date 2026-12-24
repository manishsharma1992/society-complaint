package com.mycity.runwal.complaint.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface MonthlyReportMailboxJpaRepository
        extends JpaRepository<MonthlyReportMailboxJpaEntity, MonthlyReportMailboxJpaEntity.Key> {

    List<MonthlyReportMailboxJpaEntity> findByKeySocietyIdOrderByKeyTowerId(long societyId);
}
