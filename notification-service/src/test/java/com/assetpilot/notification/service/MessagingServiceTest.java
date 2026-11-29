package com.assetpilot.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.assetpilot.notification.model.InterventionMessageEntity;
import com.assetpilot.notification.model.NotificationCategory;
import com.assetpilot.notification.repository.NotificationRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

/** Messagerie par intervention (US-069) : fil ordonné, notification de l'autre partie. */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=notification-service-test",
        "server.port=0", "assetpilot.notifications.time-zone=Africa/Tunis"})
class MessagingServiceTest {

    @Autowired
    MessagingService messaging;

    @Autowired
    NotificationRepository notifications;

    @Test
    void messagesFormAnOrderedThreadAndNotifyTheOtherParty() {
        String intervention = "INT-" + UUID.randomUUID().toString().substring(0, 8);

        InterventionMessageEntity question = messaging.send(intervention, "AST-001", "employee:1", "Amine Gharbi",
                "  L'écran clignote encore.  ", Recipients.IT_SERVICE);
        messaging.send(intervention, "AST-001", Recipients.IT_SERVICE, "Service IT", "Nous passons demain.", "employee:1");

        assertThat(question.getBody()).isEqualTo("L'écran clignote encore.");
        assertThat(messaging.list(intervention, 0)).extracting(InterventionMessageEntity::getAuthor)
                .containsExactly("employee:1", Recipients.IT_SERVICE);
        assertThat(notifications.findByRecipientOrderByCreatedAtDescIdDesc("employee:1", PageRequest.of(0, 50)))
                .filteredOn(n -> intervention.equals(n.getReferenceId()))
                .singleElement().satisfies(n -> {
                    assertThat(n.getCategory()).isEqualTo(NotificationCategory.MESSAGE);
                    assertThat(n.getEventType()).isEqualTo(MessagingService.MESSAGE_EVENT_TYPE);
                    assertThat(n.getMessage()).isEqualTo("Service IT : Nous passons demain.");
                });
    }

    @Test
    void emptyOrOversizedMessagesAreRejected() {
        assertThatThrownBy(() -> messaging.send("INT-1", null, "employee:1", null, "   ", Recipients.IT_SERVICE))
                .isInstanceOf(NotificationException.class);
        assertThatThrownBy(() -> messaging.send("INT-1", null, "employee:1", null, "x".repeat(2001), null))
                .isInstanceOf(NotificationException.class);
        assertThatThrownBy(() -> messaging.send("INT-1", null, "pirate", null, "Bonjour", null))
                .isInstanceOf(NotificationException.class);
    }
}
