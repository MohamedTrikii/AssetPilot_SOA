package com.assetpilot.reporting.projection;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface WarrantyStatusRepository extends JpaRepository<WarrantyStatus, String> {

    List<WarrantyStatus> findByEndDateBetweenOrderByEndDateAsc(LocalDate from, LocalDate to);
}
