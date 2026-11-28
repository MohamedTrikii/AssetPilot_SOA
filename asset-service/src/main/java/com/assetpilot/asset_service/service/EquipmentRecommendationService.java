package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.Recommendation;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.Reason;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.ReasonCode;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.RecommendationsResponse;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.RecommendedEquipment;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.IntStream;

@Service
public class EquipmentRecommendationService {

    private final EquipmentRepository equipmentRepository;

    public EquipmentRecommendationService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional(readOnly = true)
    public RecommendationsResponse recommend(EquipmentType type, int limit) {
        List<Equipment> candidates = equipmentRepository.findRecommendations(
                type, EquipmentStatus.AVAILABLE, PageRequest.of(0, limit));
        List<Recommendation> recommendations = IntStream.range(0, candidates.size())
                .mapToObj(index -> toRecommendation(index + 1, type, candidates.get(index)))
                .toList();
        return new RecommendationsResponse(type, limit, recommendations);
    }

    private static Recommendation toRecommendation(int rank, EquipmentType requestedType, Equipment equipment) {
        List<Reason> reasons = List.of(
                new Reason(ReasonCode.TYPE_MATCH, "Le type correspond au type demandé " + requestedType + "."),
                new Reason(ReasonCode.AVAILABLE,
                        "Le statut est AVAILABLE au moment de la consultation; l'affectation revérifie la disponibilité."),
                purchaseDateReason(equipment));
        return new Recommendation(rank, RecommendedEquipment.from(equipment), reasons);
    }

    private static Reason purchaseDateReason(Equipment equipment) {
        if (equipment.getPurchaseDate() == null) {
            return new Reason(ReasonCode.PURCHASE_DATE_UNKNOWN,
                    "Date d'achat absente; classé après les équipements dont la date est connue.");
        }
        return new Reason(ReasonCode.PURCHASE_DATE_KNOWN,
                "Date d'achat " + equipment.getPurchaseDate()
                        + "; le classement favorise la rotation des équipements les plus anciens.");
    }
}
