package com.assetpilot.warranty.service;

import com.assetpilot.warranty.model.WarrantyEntity;
import java.time.LocalDate;
import java.util.List;

public interface WarrantyService {

    /**
     * Recherche la garantie associée à un équipement.
     */
    WarrantyEntity getWarrantyByAssetId(String assetId);

    /**
     * Vérifie si un équipement dispose d'une garantie active et valide à ce jour.
     */
    boolean isWarrantyCovered(String assetId);

    /**
     * Enregistre ou met à jour une garantie.
     */
    WarrantyEntity saveWarranty(WarrantyEntity warranty);

    /**
     * Liste toutes les garanties existantes.
     */
    List<WarrantyEntity> getAllWarranties();

    /**
     * Enregistre une nouvelle garantie (US-052 — RegisterWarranty).
     * @throws com.assetpilot.warranty.exception.DuplicateWarrantyException   si une garantie existe déjà pour cet assetId
     * @throws com.assetpilot.warranty.exception.InvalidWarrantyDatesException si endDate est avant startDate
     * @throws com.assetpilot.warranty.exception.InvalidContractException      si les champs obligatoires sont vides
     */
    WarrantyEntity registerWarranty(String assetId, String contractNumber, String provider,
            LocalDate startDate, LocalDate endDate,
            WarrantyEntity.CoverageType coverageType, String slaLevel,
            String terms, String supportContact);

    /**
     * Renouvelle la garantie déjà associée à un équipement, sans créer un second contrat pour le même asset.
     */
    WarrantyEntity renewWarranty(String assetId, String contractNumber, String provider,
            LocalDate startDate, LocalDate endDate,
            WarrantyEntity.CoverageType coverageType, String slaLevel,
            String terms, String supportContact);

    /**
     * Liste les garanties déjà expirées et celles qui expirent dans les {@code days} prochains jours.
     * @param days nombre de jours (doit être > 0)
     * @throws com.assetpilot.warranty.exception.InvalidContractException si days <= 0
     */
    List<WarrantyEntity> findExpiringWarranties(int days);
}

