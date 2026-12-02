package com.assetpilot.maintenance.service;

import com.assetpilot.maintenance.model.InterventionEntity;
import com.assetpilot.maintenance.model.InterventionStatus;
import com.assetpilot.maintenance.model.MaintenanceRequestEntity;
import com.assetpilot.maintenance.repository.InterventionRepository;
import com.assetpilot.maintenance.repository.MaintenanceRequestRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Lecture des demandes d'un employé pour le portail employé (US-070). */
@Service
public class MaintenanceQueryService {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 100;
    static final int MAX_ASSETS = 200;

    /** Demande et sa dernière intervention ({@code null} si aucune n'a été planifiée) */
    public record RequestSummary(MaintenanceRequestEntity request, InterventionEntity latestIntervention) {
    }

    /** Intervention en cours plutôt qu'annulée, puis la plus tardive */
    private static final Comparator<InterventionEntity> LATEST = Comparator
            .comparing((InterventionEntity i) -> i.getStatus() != InterventionStatus.CANCELLED)
            .thenComparing(InterventionEntity::getScheduledAt);

    private final MaintenanceRequestRepository requests;
    private final InterventionRepository interventions;

    public MaintenanceQueryService(MaintenanceRequestRepository requests, InterventionRepository interventions) {
        this.requests = requests;
        this.interventions = interventions;
    }

    /**
     * Demandes déclarées par {@code requestedBy} ou portant sur l'un de {@code assetIds}, les plus récentes d'abord.
     */
    @Transactional(readOnly = true)
    public List<RequestSummary> listForEmployee(String requestedBy, List<String> assetIds, int limit) {
        String requester = requestedBy == null || requestedBy.isBlank() ? null : requestedBy.trim();
        List<String> assets = assetIds == null ? List.of()
                : assetIds.stream().filter(Objects::nonNull).map(String::trim).filter(a -> !a.isEmpty())
                        .distinct().toList();
        if (requester == null && assets.isEmpty()) {
            throw MaintenanceException.invalidArgument("requested_by ou asset_ids est obligatoire");
        }
        if (requester != null && !MaintenanceBusinessService.REQUESTER.matcher(requester).matches()) {
            throw MaintenanceException.invalidArgument("requested_by invalide : " + requester);
        }
        if (assets.size() > MAX_ASSETS) {
            throw MaintenanceException.invalidArgument("asset_ids : " + MAX_ASSETS + " équipements au plus");
        }
        if (limit < 0 || limit > MAX_LIMIT) {
            throw MaintenanceException.invalidArgument("limit doit être compris entre 1 et " + MAX_LIMIT);
        }
        // Une liste IN vide n'est pas portable : valeur impossible à la place
        List<MaintenanceRequestEntity> found = requests.findForEmployee(requester,
                assets.isEmpty() ? List.of("") : assets, PageRequest.of(0, limit == 0 ? DEFAULT_LIMIT : limit));

        Map<String, InterventionEntity> latest = found.isEmpty() ? Map.of()
                : interventions.findByMaintenanceRequestIdIn(found.stream().map(MaintenanceRequestEntity::getId).toList())
                        .stream()
                        .collect(Collectors.toMap(InterventionEntity::getMaintenanceRequestId, i -> i,
                                (a, b) -> LATEST.compare(a, b) >= 0 ? a : b));
        return found.stream().map(r -> new RequestSummary(r, latest.get(r.getId()))).toList();
    }
}
