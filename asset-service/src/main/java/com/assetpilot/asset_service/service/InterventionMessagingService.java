package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.client.NotificationGrpcClient;
import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MessageDtos.MessageView;
import com.assetpilot.asset_service.repository.AssignmentRepository;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Fil de messages d'une intervention (US-069). L'Asset Service connaît l'équipement de l'intervention
 * et son détenteur actuel : c'est lui qui décide qui peut lire et écrire. Seuls le service IT et
 * l'employé qui détient l'équipement ont accès au fil ; chaque message notifie l'autre partie.
 */
@Service
public class InterventionMessagingService {

    public static final String IT_SERVICE = "it-service";

    /** Utilisateur courant, tel que transmis par la Gateway */
    public record Caller(boolean itStaff, Long employeeId, String name) {

        public String inbox() {
            return itStaff ? IT_SERVICE : "employee:" + employeeId;
        }
    }

    private final MaintenanceGrpcClient maintenance;
    private final NotificationGrpcClient notifications;
    private final EquipmentRepository equipments;
    private final AssignmentRepository assignments;

    public InterventionMessagingService(MaintenanceGrpcClient maintenance, NotificationGrpcClient notifications,
                                        EquipmentRepository equipments, AssignmentRepository assignments) {
        this.maintenance = maintenance;
        this.notifications = notifications;
        this.equipments = equipments;
        this.assignments = assignments;
    }

    @Transactional(readOnly = true)
    public List<MessageView> list(String interventionId, Caller caller) {
        Thread thread = authorize(interventionId, caller);
        return notifications.listMessages(thread.interventionId(), caller.inbox());
    }

    @Transactional(readOnly = true)
    public MessageView send(String interventionId, String body, Caller caller) {
        Thread thread = authorize(interventionId, caller);
        String name = caller.name();
        String notify;
        if (caller.itStaff()) {
            name = name == null ? "Service IT" : name;
            // Pas de détenteur (équipement non affecté) : personne à prévenir côté employé
            notify = thread.holder().map(a -> "employee:" + a.getEmployee().getId()).orElse(null);
        } else {
            name = name == null ? thread.holder().map(a -> a.getEmployee().getFullName()).orElse(null) : name;
            notify = IT_SERVICE;
        }
        return notifications.sendMessage(thread.interventionId(), thread.assetTag(), caller.inbox(), name,
                body.strip(), notify);
    }

    private record Thread(String interventionId, String assetTag, Optional<Assignment> holder) {
    }

    private Thread authorize(String interventionId, Caller caller) {
        InterventionInfo intervention = maintenance.getIntervention(interventionId);
        Optional<Assignment> holder = equipments.findByAssetTag(intervention.assetTag())
                .flatMap(e -> assignments.search(null, e.getId(), AssignmentStatus.ACTIVE).stream().findFirst());
        if (!caller.itStaff()) {
            boolean requester = holder.map(a -> a.getEmployee().getId().equals(caller.employeeId())).orElse(false);
            if (!requester) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Seuls le service IT et l'employé qui détient l'équipement accèdent à ce fil");
            }
        }
        return new Thread(intervention.id(), intervention.assetTag(), holder);
    }
}
