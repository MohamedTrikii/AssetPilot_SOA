package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.WarrantyAlert;
import com.assetpilot.asset_service.dto.MaintenanceDtos.ExpiringWarrantyItem;
import com.assetpilot.asset_service.events.DomainEvent;
import com.assetpilot.asset_service.events.EventPublisher;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import com.assetpilot.asset_service.repository.WarrantyAlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionCallback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** US-072 : une alerte par garantie active et par date de fin, avec le nombre de jours restants. */
class WarrantyExpiryAlertServiceTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    MaintenanceOrchestrationService orchestration = mock(MaintenanceOrchestrationService.class);
    WarrantyAlertRepository alerts = mock(WarrantyAlertRepository.class);
    EquipmentRepository equipments = mock(EquipmentRepository.class);
    List<DomainEvent> published = new ArrayList<>();
    Set<WarrantyAlert.Key> saved = new HashSet<>();
    WarrantyExpiryAlertService service;

    @BeforeEach
    void setUp() {
        when(alerts.existsById(any())).thenAnswer(inv -> saved.contains(inv.<WarrantyAlert.Key>getArgument(0)));
        when(alerts.save(any())).thenAnswer(inv -> {
            WarrantyAlert alert = inv.getArgument(0);
            saved.add(alert.getId());
            return alert;
        });
        when(equipments.findByAssetTag(anyString())).thenReturn(Optional.empty());
        TransactionTemplate transaction = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
        EventPublisher publisher = published::add;
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneId.of("Africa/Tunis"));
        service = new WarrantyExpiryAlertService(orchestration, alerts, equipments, publisher, transaction,
                30, true, clock);
    }

    static ExpiringWarrantyItem warranty(String id, String asset, LocalDate end, String status) {
        return new ExpiringWarrantyItem(asset, id, "CNT-" + id, "Dell ProSupport", end, status, "PREMIUM",
                "4h", null, null);
    }

    @Test
    void alertsOnlyActiveWarrantiesThatHaveNotExpiredYet() {
        when(orchestration.listExpiringWarranties(30)).thenReturn(List.of(
                warranty("W1", "AST-001", TODAY.plusDays(12), "ACTIVE"),
                warranty("W2", "AST-002", TODAY.minusDays(3), "EXPIRED"),
                warranty("W3", "AST-003", TODAY, "ACTIVE"),
                warranty("W4", "AST-004", TODAY.plusDays(5), "VOIDED")));

        List<ExpiringWarrantyItem> sent = service.sendAlerts();

        assertThat(sent).extracting(ExpiringWarrantyItem::warrantyId).containsExactly("W1", "W3");
        assertThat(published).extracting(DomainEvent::type).containsOnly("asset.warranty.expiring");
        assertThat(published.get(0).data())
                .containsEntry("assetId", "AST-001")
                .containsEntry("warrantyId", "W1")
                .containsEntry("endDate", "2026-12-13")
                .containsEntry("daysLeft", 12L);
        assertThat(published.get(1).data()).containsEntry("daysLeft", 0L);
    }

    @Test
    void aWarrantyIsAlertedOnceUntilItGetsANewEndDate() {
        when(orchestration.listExpiringWarranties(30))
                .thenReturn(List.of(warranty("W1", "AST-001", TODAY.plusDays(12), "ACTIVE")));
        assertThat(service.sendAlerts()).hasSize(1);
        assertThat(service.sendAlerts()).isEmpty();

        // Renouvelée mais toujours dans la fenêtre : nouvelle date de fin, nouvelle alerte
        when(orchestration.listExpiringWarranties(30))
                .thenReturn(List.of(warranty("W1", "AST-001", TODAY.plusDays(25), "ACTIVE")));
        assertThat(service.sendAlerts()).hasSize(1);
        assertThat(published).hasSize(2);
    }

    @Test
    void windowMustBeValid() {
        assertThatThrownBy(() -> new WarrantyExpiryAlertService(orchestration, alerts, equipments, e -> { },
                new TransactionTemplate(), 0, true, Clock.systemUTC()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
