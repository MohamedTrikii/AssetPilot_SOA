package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.client.NotificationGrpcClient;
import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.dto.NotificationDtos.MarkAllAsReadResult;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationList;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationView;
import com.assetpilot.asset_service.dto.NotificationDtos.UnreadCount;
import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationPreferencesView;
import com.assetpilot.asset_service.dto.NotificationDtos.UpdatePreferencesRequest;
import com.assetpilot.asset_service.repository.EmployeeRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;

/**
 * Notifications de l'utilisateur courant (US-068), relayées depuis le Notification Service (gRPC).
 * <p>
 * Destinataire : déduit de l'identité transmise par la Gateway quand la sécurité est activée
 * ({@code X-User-Roles}, {@code X-Employee-Id}) — compte IT → {@code it-service}, employé →
 * {@code employee:<id>}. Sans sécurité (aucune identité), le paramètre {@code recipient} choisit la
 * boîte consultée ({@code it-service} par défaut). La Gateway retire toujours ces en-têtes des
 * requêtes clientes : ils ne peuvent pas être falsifiés.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@Validated
@Tag(name = "Notifications", description = "Notifications des employés et du service IT (relayées depuis le Notification Service en gRPC)")
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    static final String IT_SERVICE = "it-service";
    private static final String EMPLOYEE_PREFIX = "employee:";

    private final NotificationGrpcClient client;
    private final EmployeeRepository employees;
    private final Duration streamDeadline;

    public NotificationController(NotificationGrpcClient client, EmployeeRepository employees,
                                  @Value("${assetpilot.notification.stream-deadline:30m}") Duration streamDeadline) {
        this.client = client;
        this.employees = employees;
        this.streamDeadline = streamDeadline;
    }

    @GetMapping("/preferences")
    @Operation(summary = "Mes canaux de notification (application, email) — US-072",
            description = "Valeurs par défaut si rien n'a été choisi : application pour tous ; email pour le service IT "
                    + "seulement, vers l'adresse configurée.")
    public NotificationPreferencesView preferences(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient) {
        return client.getPreferences(recipient(roles, employeeId, recipient));
    }

    @PutMapping("/preferences")
    @Operation(summary = "Choisir mes canaux de notification — US-072",
            description = "Sans adresse, un employé reçoit les emails sur l'adresse de sa fiche. 400 si l'email est "
                    + "activé sans adresse connue, ou si l'adresse est invalide.")
    @ApiResponse(responseCode = "400", description = "Adresse invalide ou manquante",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public NotificationPreferencesView updatePreferences(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient,
            @Valid @RequestBody UpdatePreferencesRequest request) {
        String mailbox = recipient(roles, employeeId, recipient);
        String address = request.emailAddress();
        if ((address == null || address.isBlank()) && mailbox.startsWith(EMPLOYEE_PREFIX)) {
            address = employees.findById(Long.valueOf(mailbox.substring(EMPLOYEE_PREFIX.length())))
                    .map(Employee::getEmail).orElse(null);
        }
        return client.updatePreferences(mailbox, request.inApp(), request.email(), address);
    }

    /** Boîte de notifications de l'utilisateur courant. */
    static String recipient(String rolesHeader, String employeeIdHeader, String requested) {
        if (rolesHeader == null) {
            return requested == null || requested.isBlank() ? IT_SERVICE : requested.trim();
        }
        boolean itStaff = Arrays.stream(rolesHeader.split(","))
                .map(String::trim)
                .anyMatch(role -> role.equals("IT_AGENT") || role.equals("ADMIN"));
        if (itStaff) {
            return IT_SERVICE;
        }
        if (employeeIdHeader != null && employeeIdHeader.matches("[1-9][0-9]{0,18}")) {
            return EMPLOYEE_PREFIX + employeeIdHeader;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Ce compte n'est relié à aucun employé : aucune notification à afficher");
    }

    @GetMapping
    @Operation(summary = "Lister mes notifications (les plus récentes d'abord)")
    @ApiResponse(responseCode = "503", description = "Notification Service injoignable",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public NotificationList list(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @Parameter(description = "Sans sécurité seulement : it-service ou employee:<id>", example = "it-service")
            @RequestParam(required = false) String recipient,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return client.list(recipient(roles, employeeId, recipient), unreadOnly, limit);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Nombre de notifications non lues")
    public UnreadCount unreadCount(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient) {
        return new UnreadCount(client.countUnread(recipient(roles, employeeId, recipient)));
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Marquer une notification comme lue",
            description = "404 si la notification n'existe pas ou appartient à un autre destinataire.")
    public NotificationView markAsRead(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient,
            @PathVariable String notificationId) {
        return client.markAsRead(notificationId, recipient(roles, employeeId, recipient));
    }

    @PostMapping("/read-all")
    @Operation(summary = "Marquer toutes mes notifications comme lues")
    public MarkAllAsReadResult markAllAsRead(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient) {
        return new MarkAllAsReadResult(client.markAllAsRead(recipient(roles, employeeId, recipient)));
    }

    /**
     * Relaie le flux gRPC StreamNotifications en Server-Sent Events : un événement {@code notification}
     * par nouvelle notification. Le flux se ferme au bout de {@code assetpilot.notification.stream-deadline} ;
     * le navigateur se reconnecte alors.
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Recevoir mes nouvelles notifications en temps réel (gRPC streaming → SSE)",
            description = "Flux text/event-stream ; événement `notification` (objet Notification), ou `error` "
                    + "(service, code, message) puis fermeture si le Notification Service tombe.")
    public SseEmitter stream(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @RequestParam(required = false) String recipient) {
        String mailbox = recipient(roles, employeeId, recipient);
        SseEmitter emitter = new SseEmitter(streamDeadline.toMillis());
        Runnable cancel = client.stream(mailbox,
                notification -> {
                    try {
                        emitter.send(SseEmitter.event().name("notification").data(notification));
                    } catch (IOException | IllegalStateException e) {
                        log.debug("Client SSE déconnecté : {}", e.getMessage());
                    }
                },
                error -> {
                    try {
                        emitter.send(SseEmitter.event().name("error").data(Map.of(
                                "service", error.getService(),
                                "code", error.getRemoteCode(),
                                "message", error.getMessage())));
                    } catch (IOException | IllegalStateException ignored) {
                        // client déjà parti
                    }
                    emitter.complete();
                },
                emitter::complete);
        try {
            // Premier événement : le navigateur sait que le flux est ouvert
            emitter.send(SseEmitter.event().name("ready").data(Map.of("recipient", mailbox)));
        } catch (IOException e) {
            cancel.run();
        }
        emitter.onCompletion(cancel);
        emitter.onTimeout(cancel);
        emitter.onError(e -> cancel.run());
        return emitter;
    }
}
