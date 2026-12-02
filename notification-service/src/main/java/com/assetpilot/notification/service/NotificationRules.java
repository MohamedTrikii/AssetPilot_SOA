package com.assetpilot.notification.service;

import com.assetpilot.notification.events.DomainEvent;
import com.assetpilot.notification.events.EventTypes;
import com.assetpilot.notification.model.AssetHolderEntity;
import com.assetpilot.notification.model.NotificationCategory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.assetpilot.notification.model.NotificationCategory.ASSIGNMENT;
import static com.assetpilot.notification.model.NotificationCategory.MAINTENANCE;

/**
 * Règles de notification : qui prévenir, et avec quel message, pour chaque type d'événement.
 * <ul>
 *   <li>service IT : nouvelles demandes, planifications, fins et annulations d'intervention, retours ;</li>
 *   <li>employé détenteur de l'équipement : tout le suivi de la maintenance de son équipement ;</li>
 *   <li>employé concerné : ses affectations et ses retours.</li>
 * </ul>
 */
@Component
public class NotificationRules {

    private final DateTimeFormatter dateFormatter;

    public NotificationRules(@Value("${assetpilot.notifications.time-zone:UTC}") String timeZone) {
        this.dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneId.of(timeZone));
    }

    /**
     * Notifications à créer pour l'événement. {@code holder} est le détenteur actuel de l'équipement,
     * connu avant l'application de l'événement. Un type inconnu ne produit aucune notification.
     */
    public List<NotificationDraft> draftsFor(DomainEvent event, Optional<AssetHolderEntity> holder) {
        List<NotificationDraft> drafts = new ArrayList<>();
        switch (event.type()) {
            case EventTypes.REQUEST_CREATED -> {
                String asset = required(event, "assetId");
                String ref = required(event, "maintenanceRequestId");
                String description = Optional.ofNullable(event.text("description")).orElse("sans description");
                drafts.add(it(MAINTENANCE, "Nouvelle demande de maintenance",
                        "Équipement " + asset + " : " + description, asset, ref));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Demande de maintenance enregistrée",
                        "Votre demande pour l'équipement " + asset + " a été transmise au service IT.", asset, ref)));
            }
            case EventTypes.INTERVENTION_SCHEDULED -> {
                String asset = required(event, "assetId");
                String ref = required(event, "interventionId");
                String when = formatDate(event.text("scheduledAt"));
                drafts.add(it(MAINTENANCE, "Intervention planifiée",
                        "Intervention sur " + asset + " planifiée le " + when + ".", asset, ref));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Intervention planifiée",
                        "Une intervention sur votre équipement " + asset + " est prévue le " + when + ".", asset, ref)));
            }
            case EventTypes.INTERVENTION_STATUS_CHANGED -> {
                String asset = required(event, "assetId");
                String ref = required(event, "interventionId");
                String status = required(event, "status");
                String message = "IN_PROGRESS".equals(status)
                        ? "Un technicien intervient sur votre équipement " + asset + "."
                        : "L'intervention sur votre équipement " + asset + " est passée au statut " + status + ".";
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE,
                        "IN_PROGRESS".equals(status) ? "Intervention en cours" : "Intervention mise à jour",
                        message, asset, ref)));
            }
            case EventTypes.INTERVENTION_COMPLETED -> {
                String asset = required(event, "assetId");
                String ref = required(event, "interventionId");
                drafts.add(it(MAINTENANCE, "Intervention terminée",
                        "L'intervention sur " + asset + " est terminée.", asset, ref));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Intervention terminée",
                        "La maintenance de votre équipement " + asset + " est terminée.", asset, ref)));
            }
            case EventTypes.INTERVENTION_CANCELLED -> {
                String asset = required(event, "assetId");
                String ref = required(event, "interventionId");
                drafts.add(it(MAINTENANCE, "Intervention annulée",
                        "L'intervention sur " + asset + " a été annulée.", asset, ref));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Intervention annulée",
                        "L'intervention prévue sur votre équipement " + asset + " a été annulée.", asset, ref)));
            }
            case EventTypes.EQUIPMENT_ASSIGNED -> {
                String asset = required(event, "assetId");
                long employeeId = requiredNumber(event, "employeeId");
                drafts.add(new NotificationDraft(Recipients.employee(employeeId), ASSIGNMENT,
                        "Nouvel équipement affecté", equipmentLabel(event, asset) + " vous a été affecté.",
                        asset, event.text("assignmentId")));
            }
            case EventTypes.EQUIPMENT_RETURNED -> {
                String asset = required(event, "assetId");
                long employeeId = requiredNumber(event, "employeeId");
                String label = equipmentLabel(event, asset);
                String employeeName = Optional.ofNullable(event.text("employeeName")).orElse("Un employé");
                drafts.add(new NotificationDraft(Recipients.employee(employeeId), ASSIGNMENT,
                        "Retour d'équipement enregistré", "Le retour de " + label + " est enregistré.",
                        asset, event.text("assignmentId")));
                drafts.add(it(ASSIGNMENT, "Équipement rendu", employeeName + " a rendu " + label + ".",
                        asset, event.text("assignmentId")));
            }
            case EventTypes.WARRANTY_RENEWED -> {
                String asset = required(event, "assetId");
                String contractNumber = Optional.ofNullable(event.text("contractNumber")).orElse("N/C");
                String equipmentId = Optional.ofNullable(event.number("equipmentId"))
                        .map(String::valueOf)
                        .orElse(contractNumber);
                String endDate = Optional.ofNullable(event.text("endDate")).orElse("date inconnue");
                String label = equipmentLabel(event, asset);
                drafts.add(it(MAINTENANCE, "Garantie renouvelée",
                        "La garantie de " + label + " a été renouvelée (contrat " + contractNumber + ", expiration : " + endDate + ").",
                        asset, equipmentId));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Garantie renouvelée",
                        "La garantie de votre équipement " + asset + " a été renouvelée jusqu'au " + endDate + ".",
                        asset, equipmentId)));
            }
            case EventTypes.REQUEST_ESCALATED -> {
                // Service IT : boîte lue par les agents IT et par l'administrateur (rôles IT_AGENT et ADMIN)
                String asset = required(event, "assetId");
                String ref = required(event, "maintenanceRequestId");
                Long waited = event.number("waitedMinutes");
                String since = waited == null ? "" : " depuis " + waited + " min";
                String description = Optional.ofNullable(event.text("description")).orElse("sans description");
                drafts.add(it(MAINTENANCE, "Demande non prise en charge",
                        "La demande pour l'équipement " + asset + " (" + description + ") attend" + since
                                + " sans intervention planifiée. Escaladée aux agents IT et à l'administrateur.",
                        asset, ref));
            }
            case EventTypes.WARRANTY_EXPIRING -> {
                String asset = required(event, "assetId");
                String endDate = required(event, "endDate");
                String ref = Optional.ofNullable(event.text("warrantyId")).orElse(event.text("contractNumber"));
                Long daysLeft = event.number("daysLeft");
                String delay = daysLeft == null ? "bientôt"
                        : daysLeft <= 0 ? "aujourd'hui"
                        : daysLeft == 1 ? "dans 1 jour" : "dans " + daysLeft + " jours";
                String provider = Optional.ofNullable(event.text("provider")).map(p -> " (" + p + ")").orElse("");
                drafts.add(it(MAINTENANCE, "Garantie bientôt expirée",
                        "La garantie de " + equipmentLabel(event, asset) + provider + " expire " + delay
                                + ", le " + endDate + ". Pensez à la renouveler.", asset, ref));
                holder.ifPresent(h -> drafts.add(employee(h, MAINTENANCE, "Garantie bientôt expirée",
                        "La garantie de votre équipement " + asset + " expire le " + endDate
                                + ". Le service IT a été prévenu.", asset, ref)));
            }
            default -> {
                // Type non géré par ce service : aucune notification
            }
        }
        return drafts;
    }

    private static NotificationDraft it(NotificationCategory category, String title, String message,
                                        String asset, String ref) {
        return new NotificationDraft(Recipients.IT_SERVICE, category, title, message, asset, ref);
    }

    private static NotificationDraft employee(AssetHolderEntity holder, NotificationCategory category, String title,
                                              String message, String asset, String ref) {
        return new NotificationDraft(Recipients.employee(holder.getEmployeeId()), category, title, message, asset, ref);
    }

    private static String equipmentLabel(DomainEvent event, String asset) {
        String name = event.text("equipmentName");
        return name == null ? "l'équipement " + asset : name + " (" + asset + ")";
    }

    private String formatDate(String isoInstant) {
        if (isoInstant == null) {
            return "une date à confirmer";
        }
        try {
            return dateFormatter.format(Instant.parse(isoInstant));
        } catch (DateTimeParseException e) {
            return isoInstant;
        }
    }

    static String required(DomainEvent event, String key) {
        String value = event.text(key);
        if (value == null) {
            throw new InvalidEventException("Événement " + event.type() + " " + event.eventId()
                    + " : champ data." + key + " manquant");
        }
        return value;
    }

    static long requiredNumber(DomainEvent event, String key) {
        Long value = event.number(key);
        if (value == null || value <= 0) {
            throw new InvalidEventException("Événement " + event.type() + " " + event.eventId()
                    + " : champ data." + key + " manquant ou invalide");
        }
        return value;
    }
}
