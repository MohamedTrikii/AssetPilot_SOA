package com.assetpilot.reporting.graphql;

import com.assetpilot.reporting.projection.EquipmentStats;
import com.assetpilot.reporting.projection.EquipmentStatsRepository;
import com.assetpilot.reporting.projection.LicenseUsage;
import com.assetpilot.reporting.projection.LicenseUsageRepository;
import com.assetpilot.reporting.projection.MaintenanceRequestRepository;
import com.assetpilot.reporting.projection.MaintenanceRequestView;
import com.assetpilot.reporting.projection.ProjectionStatus;
import com.assetpilot.reporting.projection.ProjectionStatusRepository;
import com.assetpilot.reporting.projection.WarrantyStatus;
import com.assetpilot.reporting.projection.WarrantyStatusRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Lectures sur les read models (aucune écriture : côté Query du CQRS). */
@Service
@Transactional(readOnly = true)
public class ReportingQueries {

    static final int MAX_FIRST = 200;

    private final EquipmentStatsRepository equipments;
    private final MaintenanceRequestRepository requests;
    private final WarrantyStatusRepository warranties;
    private final LicenseUsageRepository licenses;
    private final ProjectionStatusRepository status;
    private final ZoneId zone;
    private final Clock clock = Clock.systemUTC();

    public ReportingQueries(EquipmentStatsRepository equipments, MaintenanceRequestRepository requests,
                            WarrantyStatusRepository warranties, LicenseUsageRepository licenses,
                            ProjectionStatusRepository status,
                            @Value("${assetpilot.reporting.time-zone:Africa/Tunis}") String zone) {
        this.equipments = equipments;
        this.requests = requests;
        this.warranties = warranties;
        this.licenses = licenses;
        this.status = status;
        this.zone = ZoneId.of(zone);
    }

    public List<EquipmentStats> equipments(int first, EquipmentOrder order) {
        int size = Math.max(1, Math.min(first, MAX_FIRST));
        return equipments.findAll(PageRequest.of(0, size, order.sort())).getContent();
    }

    public EquipmentStats equipment(String assetId) {
        return equipments.findById(assetId).orElse(null);
    }

    public long equipmentCount() {
        return equipments.count();
    }

    public long assignedEquipmentCount() {
        return equipments.findAll().stream().filter(e -> e.getHolderEmployeeId() != null).count();
    }

    public long totalFailures() {
        return equipments.findAll().stream().mapToLong(EquipmentStats::getFailureCount).sum();
    }

    public InterventionKpi interventionKpi() {
        List<MaintenanceRequestView> all = requests.findAll();
        long completed = all.stream().filter(r -> r.getStatus() == MaintenanceRequestView.Status.COMPLETED).count();
        long cancelled = all.stream().filter(r -> r.getStatus() == MaintenanceRequestView.Status.CANCELLED).count();
        return new InterventionKpi(
                all.size(),
                all.size() - completed - cancelled,
                completed,
                cancelled,
                all.stream().filter(MaintenanceRequestView::isEscalated).count(),
                averageMinutes(all, MaintenanceRequestView::getScheduledAt),
                averageMinutes(all.stream().filter(r -> r.getStatus() == MaintenanceRequestView.Status.COMPLETED).toList(),
                        MaintenanceRequestView::getResolvedAt));
    }

    public List<WarrantyView> expiringWarranties(int withinDays) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        return warranties.findByEndDateBetweenOrderByEndDateAsc(today, today.plusDays(Math.max(0, withinDays)))
                .stream().map(w -> WarrantyView.of(w, today)).toList();
    }

    public List<LicenseView> licenseUsage() {
        return licenses.findAll(Sort.by("productName")).stream().map(LicenseView::of).toList();
    }

    public ProjectionStatus projectionStatus() {
        return status.findById(ProjectionStatus.ID).orElseThrow();
    }

    /** DataLoader : garanties d'une liste d'équipements en une seule requête. */
    public Map<String, WarrantyView> warrantiesFor(Collection<String> assetIds) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        return warranties.findAllById(assetIds).stream()
                .collect(Collectors.toMap(WarrantyStatus::getAssetId, w -> WarrantyView.of(w, today)));
    }

    /** DataLoader : demandes ouvertes d'une liste d'équipements en une seule requête. */
    public Map<String, Integer> openRequestsFor(Collection<String> assetIds) {
        Map<String, Integer> counts = new HashMap<>();
        for (Object[] row : requests.countOpenByAsset(assetIds)) {
            counts.put((String) row[0], ((Number) row[1]).intValue());
        }
        return counts;
    }

    private static Double averageMinutes(List<MaintenanceRequestView> rows, Function<MaintenanceRequestView, Instant> end) {
        OptionalDouble avg = rows.stream()
                .filter(r -> r.getCreatedAt() != null && end.apply(r) != null)
                .mapToLong(r -> Duration.between(r.getCreatedAt(), end.apply(r)).toSeconds())
                .filter(s -> s >= 0)
                .average();
        return avg.isPresent() ? Math.round(avg.getAsDouble() / 60.0 * 10) / 10.0 : null;
    }

    public enum EquipmentOrder {
        FAILURES_DESC(Sort.by(Sort.Order.desc("failureCount"), Sort.Order.asc("assetId"))),
        ASSIGNMENTS_DESC(Sort.by(Sort.Order.desc("assignmentCount"), Sort.Order.asc("assetId"))),
        RECENT_ACTIVITY(Sort.by(Sort.Order.desc("lastActivityAt").nullsLast(), Sort.Order.asc("assetId"))),
        ASSET_ID(Sort.by("assetId"));

        private final Sort sort;

        EquipmentOrder(Sort sort) {
            this.sort = sort;
        }

        Sort sort() {
            return sort;
        }
    }

    public record InterventionKpi(long totalRequests, long openRequests, long completed, long cancelled,
                                  long escalated, Double averageMinutesToSchedule, Double averageMinutesToResolve) {
    }

    public record WarrantyView(String assetId, String equipmentName, String contractNumber, String provider,
                               String coverageType, LocalDate endDate, Integer daysLeft) {
        static WarrantyView of(WarrantyStatus w, LocalDate today) {
            Integer days = w.getEndDate() == null ? null : (int) ChronoUnit.DAYS.between(today, w.getEndDate());
            return new WarrantyView(w.getAssetId(), w.getEquipmentName(), w.getContractNumber(), w.getProvider(),
                    w.getCoverageType(), w.getEndDate(), days);
        }
    }

    public record LicenseView(String licenseId, String productName, int seatsTotal, int seatsUsed,
                              int seatsAvailable, double usageRate, LocalDate expiresOn) {
        static LicenseView of(LicenseUsage l) {
            int available = Math.max(0, l.getSeatsTotal() - l.getSeatsUsed());
            double rate = l.getSeatsTotal() == 0 ? 0 : Math.round(l.getSeatsUsed() * 1000.0 / l.getSeatsTotal()) / 1000.0;
            return new LicenseView(l.getLicenseId(), l.getProductName(), l.getSeatsTotal(), l.getSeatsUsed(),
                    available, rate, l.getExpiresOn());
        }
    }
}
