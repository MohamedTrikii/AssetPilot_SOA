package com.assetpilot.warranty.repository;

import com.assetpilot.warranty.model.WarrantyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface WarrantyRepository extends JpaRepository<WarrantyEntity, String> {

    Optional<WarrantyEntity> findByAssetId(String assetId);

    Optional<WarrantyEntity> findByContractNumber(String contractNumber);

    boolean existsByAssetId(String assetId);

    /** US-053 — Garanties dont l'endDate est comprise entre {@code from} (inclus) et {@code to} (inclus). */
    List<WarrantyEntity> findByEndDateBetween(LocalDate from, LocalDate to);
}

