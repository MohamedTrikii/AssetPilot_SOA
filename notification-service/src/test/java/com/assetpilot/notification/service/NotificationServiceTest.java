package com.assetpilot.notification.service;

import com.assetpilot.notification.events.DomainEvent;
import com.assetpilot.notification.model.NotificationCategory;
import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.repository.AssetHolderRepository;
import com.assetpilot.notification.repository.NotificationRepository;
import com.assetpilot.notification.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static com.assetpilot.notification.TestEvents.assigned;
import static com.assetpilot.notification.TestEvents.event;
import static com.assetpilot.notification.TestEvents.interventionCompleted;
import static com.assetpilot.notification.TestEvents.interventionScheduled;
import static com.assetpilot.notification.TestEvents.newAssetId;
import static com.assetpilot.notification.TestEvents.newEmployeeId;
import static com.assetpilot.notification.TestEvents.requestCreated;
import static com.assetpilot.notification.TestEvents.returned;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=notification-service-test",
        "server.port=0", "assetpilot.notifications.time-zone=Africa/Tunis"})
class NotificationServiceTest {

    @Autowired
    NotificationService service;

    @Autowired
    NotificationRepository notifications;

    @Autowired
    ProcessedEventRepository processedEvents;

    @Autowired
    AssetHolderRepository holders;

    @Test
    void escalatedRequestNotifiesOnlyTheItServiceMailboxReadByAgentsAndAdmins() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        service.handle(assigned(asset, employee));

        List<NotificationEntity> created = service.handle(event("maintenance.request.escalated", "maintenance-service",
                "maintenanceRequestId", "REQ-42", "assetId", asset, "description", "Écran qui clignote",
                "waitedMinutes", 31, "delayMinutes", 30));

        assertThat(created).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(Recipients.IT_SERVICE);
            assertThat(n.getTitle()).isEqualTo("Demande non prise en charge");
            assertThat(n.getMessage()).isEqualTo("La demande pour l'équipement " + asset
                    + " (Écran qui clignote) attend depuis 31 min sans intervention planifiée."
                    + " Escaladée aux agents IT et à l'administrateur.");
            assertThat(n.getReferenceId()).isEqualTo("REQ-42");
        });
    }

    @Test
    void newMaintenanceRequestNotifiesOnlyTheItServiceWhenNoOneHoldsTheEquipment() {
        String asset = newAssetId();

        List<NotificationEntity> created = service.handle(requestCreated(asset));

        assertThat(created).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(Recipients.IT_SERVICE);
            assertThat(n.getCategory()).isEqualTo(NotificationCategory.MAINTENANCE);
            assertThat(n.getTitle()).isEqualTo("Nouvelle demande de maintenance");
            assertThat(n.getMessage()).contains(asset, "Écran qui clignote");
            assertThat(n.getAssetId()).isEqualTo(asset);
            assertThat(n.isRead()).isFalse();
        });
    }

    @Test
    void holderIsNotifiedOfTheMaintenanceOfTheirEquipmentUntilTheyReturnIt() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String employeeRecipient = Recipients.employee(employee);

        assertThat(service.handle(assigned(asset, employee))).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(employeeRecipient);
            assertThat(n.getCategory()).isEqualTo(NotificationCategory.ASSIGNMENT);
            assertThat(n.getMessage()).isEqualTo("Laptop Dell Latitude 5440 (" + asset + ") vous a été affecté.");
        });
        assertThat(holders.findById(asset)).hasValueSatisfying(h -> assertThat(h.getEmployeeId()).isEqualTo(employee));

        List<NotificationEntity> scheduled = service.handle(interventionScheduled(asset, "INT-1"));
        assertThat(scheduled).extracting(NotificationEntity::getRecipient)
                .containsExactlyInAnyOrder(Recipients.IT_SERVICE, employeeRecipient);
        // 08:30 UTC = 09:30 à Tunis
        assertThat(scheduled).allSatisfy(n -> assertThat(n.getMessage()).contains("15/12/2026 à 09:30"));

        assertThat(service.handle(interventionCompleted(asset, "INT-1")))
                .extracting(NotificationEntity::getRecipient)
                .containsExactlyInAnyOrder(Recipients.IT_SERVICE, employeeRecipient);

        List<NotificationEntity> returnedNotifications = service.handle(returned(asset, employee));
        assertThat(returnedNotifications).extracting(NotificationEntity::getRecipient)
                .containsExactlyInAnyOrder(Recipients.IT_SERVICE, employeeRecipient);
        assertThat(returnedNotifications).filteredOn(n -> n.getRecipient().equals(Recipients.IT_SERVICE))
                .singleElement()
                .satisfies(n -> assertThat(n.getMessage()).startsWith("Sami Ben Ali a rendu"));
        assertThat(holders.findById(asset)).isEmpty();

        assertThat(service.handle(requestCreated(asset))).extracting(NotificationEntity::getRecipient)
                .containsExactly(Recipients.IT_SERVICE);
    }

    @Test
    void warrantyRenewalNotificationReferencesTheUpdatedEquipment() {
        String asset = newAssetId();
        DomainEvent renewal = event("asset.warranty.renewed", "asset-service",
                "assetId", asset, "equipmentId", 42L,
                "contractNumber", "CONTRACT-RENEWED", "endDate", "2028-12-01");

        assertThat(service.handle(renewal)).singleElement().satisfies(notification -> {
            assertThat(notification.getAssetId()).isEqualTo(asset);
            assertThat(notification.getReferenceId()).isEqualTo("42");
        });
    }

    @Test
    void sameEventReceivedTwiceCreatesNotificationsOnce() {
        DomainEvent event = requestCreated(newAssetId());

        assertThat(service.handle(event)).hasSize(1);
        assertThat(service.handle(event)).isEmpty();

        assertThat(notifications.findByEventId(event.eventId())).hasSize(1);
    }

    @Test
    void incompleteEventIsRejectedAndLeavesNoTrace() {
        DomainEvent missingAsset = event("maintenance.intervention.completed", "maintenance-service",
                "interventionId", "INT-9");

        assertThatThrownBy(() -> service.handle(missingAsset))
                .isInstanceOf(InvalidEventException.class)
                .hasMessageContaining("data.assetId");
        assertThat(processedEvents.existsById(missingAsset.eventId())).isFalse();

        assertThatThrownBy(() -> service.handle(new DomainEvent(null, "maintenance.request.created", "x", null, null)))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void unknownEventTypeIsAcknowledgedWithoutNotification() {
        DomainEvent unknown = event("warranty.something.new", "warranty-service", "assetId", newAssetId());

        assertThat(service.handle(unknown)).isEmpty();
        assertThat(processedEvents.existsById(unknown.eventId())).isTrue();
    }

    @Test
    void listCountAndMarkAsRead() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String recipient = Recipients.employee(employee);
        service.handle(assigned(asset, employee));
        service.handle(interventionScheduled(asset, "INT-2"));
        service.handle(interventionCompleted(asset, "INT-2"));

        List<NotificationEntity> all = service.list(recipient, false, 0);
        assertThat(all).hasSize(3);
        assertThat(all).isSortedAccordingTo(
                java.util.Comparator.comparing(NotificationEntity::getCreatedAt).reversed());
        assertThat(service.countUnread(recipient)).isEqualTo(3);
        assertThat(service.list(recipient, false, 2)).hasSize(2);

        // Un autre destinataire ne peut pas la marquer comme lue (NOT_FOUND, sans révéler qu'elle existe)
        assertThatThrownBy(() -> service.markAsRead(all.get(0).getId(), Recipients.IT_SERVICE))
                .isInstanceOfSatisfying(NotificationException.class,
                        e -> assertThat(e.getReason()).isEqualTo(NotificationException.Reason.NOT_FOUND));
        NotificationEntity read = service.markAsRead(all.get(0).getId(), recipient);
        assertThat(read.isRead()).isTrue();
        assertThat(service.countUnread(recipient)).isEqualTo(2);
        assertThat(service.list(recipient, true, 0)).hasSize(2)
                .noneMatch(n -> n.getId().equals(read.getId()));

        assertThat(service.markAllAsRead(recipient)).isEqualTo(2);
        assertThat(service.countUnread(recipient)).isZero();
        assertThat(service.markAllAsRead(recipient)).isZero();
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThatThrownBy(() -> service.list("", false, 0))
                .isInstanceOfSatisfying(NotificationException.class,
                        e -> assertThat(e.getReason()).isEqualTo(NotificationException.Reason.INVALID_ARGUMENT));
        assertThatThrownBy(() -> service.countUnread("employee:abc"))
                .isInstanceOf(NotificationException.class)
                .hasMessageContaining("it-service ou employee:<id>");
        assertThatThrownBy(() -> service.list(Recipients.IT_SERVICE, false, 101))
                .isInstanceOf(NotificationException.class);
        assertThatThrownBy(() -> service.markAsRead("inconnue"))
                .isInstanceOfSatisfying(NotificationException.class,
                        e -> assertThat(e.getReason()).isEqualTo(NotificationException.Reason.NOT_FOUND));
    }
}
