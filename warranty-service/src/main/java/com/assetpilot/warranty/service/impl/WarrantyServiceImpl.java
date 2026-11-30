package com.assetpilot.warranty.service.impl;

import com.assetpilot.warranty.exception.DuplicateWarrantyException;
import com.assetpilot.warranty.exception.InvalidContractException;
import com.assetpilot.warranty.exception.InvalidWarrantyDatesException;
import com.assetpilot.warranty.exception.WarrantyNotFoundException;
import com.assetpilot.warranty.model.WarrantyEntity;
import com.assetpilot.warranty.repository.WarrantyRepository;
import com.assetpilot.warranty.service.WarrantyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class WarrantyServiceImpl implements WarrantyService {

    private final WarrantyRepository warrantyRepository;

    public WarrantyServiceImpl(WarrantyRepository warrantyRepository) {
        this.warrantyRepository = warrantyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyEntity getWarrantyByAssetId(String assetId) {
        if (assetId == null || assetId.trim().isEmpty()) {
            throw new InvalidContractException("L'identifiant de l'équipement (assetId) est obligatoire.");
        }
        return warrantyRepository.findByAssetId(assetId.trim())
                .orElseThrow(() -> new WarrantyNotFoundException(assetId.trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isWarrantyCovered(String assetId) {
        WarrantyEntity entity = getWarrantyByAssetId(assetId);
        return entity.isCovered();
    }

    @Override
    public WarrantyEntity saveWarranty(WarrantyEntity warranty) {
        if (warranty.getAssetId() == null || warranty.getAssetId().trim().isEmpty()) {
            throw new InvalidContractException("L'identifiant de l'équipement (assetId) ne peut pas être vide.");
        }
        if (warranty.getContractNumber() == null || warranty.getContractNumber().trim().isEmpty()) {
            throw new InvalidContractException("Le numéro de contrat (contractNumber) ne peut pas être vide.");
        }
        return warrantyRepository.save(warranty);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarrantyEntity> getAllWarranties() {
        return warrantyRepository.findAll();
    }

    @Override
    public WarrantyEntity registerWarranty(String assetId, String contractNumber, String provider,
            LocalDate startDate, LocalDate endDate,
            WarrantyEntity.CoverageType coverageType, String slaLevel,
            String terms, String supportContact) {

        validateWarrantyDetails(assetId, contractNumber, provider, startDate, endDate);
        if (warrantyRepository.existsByAssetId(assetId.trim())) {
            throw new DuplicateWarrantyException(assetId.trim());
        }

        WarrantyEntity entity = new WarrantyEntity(
                UUID.randomUUID().toString(),
                assetId.trim(),
                contractNumber.trim(),
                provider.trim(),
                startDate,
                endDate,
                initialStatus(startDate),
                coverageType,
                slaLevel != null ? slaLevel.trim() : "",
                terms,
                supportContact
        );
        return warrantyRepository.save(entity);
    }

    @Override
    public WarrantyEntity renewWarranty(String assetId, String contractNumber, String provider,
            LocalDate startDate, LocalDate endDate,
            WarrantyEntity.CoverageType coverageType, String slaLevel,
            String terms, String supportContact) {

        validateWarrantyDetails(assetId, contractNumber, provider, startDate, endDate);
        WarrantyEntity entity = warrantyRepository.findByAssetId(assetId.trim())
                .orElseThrow(() -> new WarrantyNotFoundException(assetId.trim()));
        warrantyRepository.findByContractNumber(contractNumber.trim())
                .filter(existing -> !existing.getId().equals(entity.getId()))
                .ifPresent(existing -> {
                    throw new InvalidContractException("Le numéro de contrat est déjà utilisé : " + contractNumber.trim());
                });

        entity.setContractNumber(contractNumber.trim());
        entity.setProvider(provider.trim());
        entity.setStartDate(startDate);
        entity.setEndDate(endDate);
        entity.setStatus(initialStatus(startDate));
        entity.setCoverageType(coverageType);
        entity.setSlaLevel(slaLevel != null ? slaLevel.trim() : "");
        entity.setTerms(terms);
        entity.setSupportContact(supportContact);
        return warrantyRepository.save(entity);
    }

    private void validateWarrantyDetails(String assetId, String contractNumber, String provider,
                                         LocalDate startDate, LocalDate endDate) {
        if (assetId == null || assetId.trim().isEmpty()) {
            throw new InvalidContractException("Le champ 'assetId' est obligatoire pour enregistrer une garantie.");
        }
        if (contractNumber == null || contractNumber.trim().isEmpty()) {
            throw new InvalidContractException("Le champ 'contractNumber' est obligatoire pour enregistrer une garantie.");
        }
        if (provider == null || provider.trim().isEmpty()) {
            throw new InvalidContractException("Le champ 'provider' est obligatoire pour enregistrer une garantie.");
        }
        if (startDate == null || endDate == null) {
            throw new InvalidContractException("Les dates startDate et endDate sont obligatoires.");
        }
        if (!startDate.isBefore(endDate)) {
            throw new InvalidWarrantyDatesException(
                    "La date de fin (" + endDate + ") doit être strictement postérieure à la date de début (" + startDate + ").");
        }
    }

    private WarrantyEntity.WarrantyStatus initialStatus(LocalDate startDate) {
        LocalDate today = LocalDate.now();
        return today.isBefore(startDate)
                ? WarrantyEntity.WarrantyStatus.PENDING
                : WarrantyEntity.WarrantyStatus.ACTIVE;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarrantyEntity> findExpiringWarranties(int days) {
        if (days <= 0) {
            throw new InvalidContractException(
                    "Le paramètre 'days' doit être strictement positif (reçu : " + days + ").");
        }
        LocalDate to = LocalDate.now().plusDays(days);
        return warrantyRepository.findByEndDateLessThanEqual(to);
    }
}

