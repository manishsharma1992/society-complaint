package com.mycity.runwal.complaint.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface MonthlyReportJpaRepository extends JpaRepository<MonthlyReportJpaEntity, MonthlyReportJpaEntity.Key> {
}
