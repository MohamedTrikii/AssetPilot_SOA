package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.Recommendation;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.ReasonCode;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EquipmentRecommendationServiceTest {

    private final EquipmentRepository equipmentRepository = mock(EquipmentRepository.class);
    private final EquipmentRecommendationService service = new EquipmentRecommendationService(equipmentRepository);

    @Test
    void buildsConsecutiveRanksAndReasonsForKnownAndUnknownPurchaseDates() {
        Equipment oldest = equipment(12L, "AST-012", LocalDate.of(2021, 3, 10));
        Equipment unknownDate = equipment(14L, "AST-014", null);
        when(equipmentRepository.findRecommendations(EquipmentType.LAPTOP, EquipmentStatus.AVAILABLE,
                PageRequest.of(0, 2))).thenReturn(List.of(oldest, unknownDate));

        var response = service.recommend(EquipmentType.LAPTOP, 2);

        assertThat(response.requestedType()).isEqualTo(EquipmentType.LAPTOP);
        assertThat(response.limit()).isEqualTo(2);
        assertThat(response.recommendations()).extracting(Recommendation::rank).containsExactly(1, 2);
        assertThat(response.recommendations().get(0).equipment().purchaseDate())
                .isEqualTo(LocalDate.of(2021, 3, 10));
        assertThat(response.recommendations().get(0).reasons())
                .extracting(reason -> reason.code())
                .containsExactly(ReasonCode.TYPE_MATCH, ReasonCode.AVAILABLE, ReasonCode.PURCHASE_DATE_KNOWN);
        assertThat(response.recommendations().get(0).reasons().get(2).detail())
                .contains("rotation", "2021-03-10");
        assertThat(response.recommendations().get(1).reasons().get(2).code())
                .isEqualTo(ReasonCode.PURCHASE_DATE_UNKNOWN);
        assertThat(response.recommendations().get(1).reasons().get(2).detail())
                .contains("classé après");
    }

    @Test
    void returnsAnEmptyRecommendationsList() {
        when(equipmentRepository.findRecommendations(EquipmentType.PHONE, EquipmentStatus.AVAILABLE,
                PageRequest.of(0, 10))).thenReturn(List.of());

        var response = service.recommend(EquipmentType.PHONE, 10);

        assertThat(response.recommendations()).isEmpty();
        verify(equipmentRepository).findRecommendations(EquipmentType.PHONE, EquipmentStatus.AVAILABLE,
                PageRequest.of(0, 10));
    }

    private static Equipment equipment(Long id, String assetTag, LocalDate purchaseDate) {
        Equipment equipment = mock(Equipment.class);
        when(equipment.getId()).thenReturn(id);
        when(equipment.getAssetTag()).thenReturn(assetTag);
        when(equipment.getName()).thenReturn("Laptop test");
        when(equipment.getType()).thenReturn(EquipmentType.LAPTOP);
        when(equipment.getBrand()).thenReturn("Test");
        when(equipment.getModel()).thenReturn("Model");
        when(equipment.getPurchaseDate()).thenReturn(purchaseDate);
        when(equipment.getStatus()).thenReturn(EquipmentStatus.AVAILABLE);
        return equipment;
    }
}
