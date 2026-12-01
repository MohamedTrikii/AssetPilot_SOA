package com.assetpilot.notification.service;

import com.assetpilot.notification.events.DomainEvent;
import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.assetpilot.notification.TestEvents.assigned;
import static com.assetpilot.notification.TestEvents.event;
import static com.assetpilot.notification.TestEvents.newAssetId;
import static com.assetpilot.notification.TestEvents.newEmployeeId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-072 : alerte d'expiration de garantie, préférences de notification et copie par email. */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=notification-mail-test",
        "server.port=0", "assetpilot.mail.enabled=true", "assetpilot.mail.it-service-address=it@assetpilot.local"})
class WarrantyExpiryNotificationTest {

    /** Serveur SMTP de test : garde les emails au lieu de les envoyer */
    static final List<SimpleMailMessage> SENT = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class MailConfig {
        @Bean
        JavaMailSenderImpl mailSender() {
            return new JavaMailSenderImpl() {
                @Override
                public void send(SimpleMailMessage... messages) {
                    SENT.addAll(List.of(messages));
                }
            };
        }
    }

    @Autowired
    NotificationService service;

    @Autowired
    PreferenceService preferences;

    @Autowired
    NotificationRepository notifications;

    @BeforeEach
    void clearMails() {
        SENT.clear();
    }

    static DomainEvent expiring(String assetId) {
        return event("asset.warranty.expiring", "asset-service",
                "assetId", assetId, "equipmentId", 3, "equipmentName", "Laptop Dell Latitude 5440",
                "warrantyId", "WAR-9", "contractNumber", "CNT-9", "provider", "Dell ProSupport",
                "endDate", "2026-12-20", "daysLeft", 12);
    }

    @Test
    void expiringWarrantyNotifiesTheItServiceInTheAppAndByEmail() {
        String asset = newAssetId();

        List<NotificationEntity> created = service.handle(expiring(asset));

        assertThat(created).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(Recipients.IT_SERVICE);
            assertThat(n.getTitle()).isEqualTo("Garantie bientôt expirée");
            assertThat(n.getMessage()).isEqualTo("La garantie de Laptop Dell Latitude 5440 (" + asset
                    + ") (Dell ProSupport) expire dans 12 jours, le 2026-12-20. Pensez à la renouveler.");
            assertThat(n.getReferenceId()).isEqualTo("WAR-9");
        });
        assertThat(SENT).singleElement().satisfies(mail -> {
            assertThat(mail.getTo()).containsExactly("it@assetpilot.local");
            assertThat(mail.getSubject()).isEqualTo("[AssetPilot] Garantie bientôt expirée");
            assertThat(mail.getText()).contains(asset, "2026-12-20");
        });
    }

    @Test
    void holderIsWarnedOnlyThroughTheChannelsTheyChose() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String recipient = Recipients.employee(employee);
        service.handle(assigned(asset, employee));
        preferences.update(recipient, false, true, "sami@example.com");

        List<NotificationEntity> created = service.handle(expiring(asset));

        // Pas de notification dans l'application pour l'employé, seulement l'email
        assertThat(created).extracting(NotificationEntity::getRecipient).containsExactly(Recipients.IT_SERVICE);
        assertThat(notifications.countByRecipientAndReadAtIsNull(recipient)).isEqualTo(1); // l'affectation
        assertThat(SENT).extracting(m -> m.getTo()[0])
                .containsExactlyInAnyOrder("it@assetpilot.local", "sami@example.com");
    }

    @Test
    void preferencesHaveDefaultsAndAreValidated() {
        String employee = Recipients.employee(newEmployeeId());

        assertThat(preferences.get(employee)).isEqualTo(new RecipientPreferences(employee, true, false, null));
        assertThat(preferences.get(Recipients.IT_SERVICE).sendsEmail()).isTrue();

        assertThatThrownBy(() -> preferences.update(employee, true, true, null))
                .isInstanceOf(NotificationException.class).hasMessageContaining("obligatoire");
        assertThatThrownBy(() -> preferences.update(employee, true, true, "pas-une-adresse"))
                .isInstanceOf(NotificationException.class).hasMessageContaining("invalide");

        preferences.update(employee, true, true, " sami@example.com ");
        assertThat(preferences.get(employee))
                .isEqualTo(new RecipientPreferences(employee, true, true, "sami@example.com"));
    }
}
