package com.assetpilot.reporting.graphql;

import com.assetpilot.reporting.graphql.ReportingQueries.EquipmentOrder;
import com.assetpilot.reporting.graphql.ReportingQueries.InterventionKpi;
import com.assetpilot.reporting.graphql.ReportingQueries.LicenseView;
import com.assetpilot.reporting.graphql.ReportingQueries.WarrantyView;
import com.assetpilot.reporting.projection.EquipmentStats;
import com.assetpilot.reporting.projection.ProjectionStatus;
import com.assetpilot.reporting.rebuild.ProjectionRebuilder;
import com.assetpilot.reporting.rebuild.ProjectionRebuilder.RebuildResult;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Résolveurs GraphQL. Les champs par équipement {@code warranty} et {@code openRequests} sont des
 * {@link BatchMapping} : Spring GraphQL les charge via un DataLoader, en une requête pour toute la
 * liste au lieu d'une par équipement (problème N+1).
 */
@Controller
public class ReportingController {

    private final ReportingQueries queries;
    private final ProjectionRebuilder rebuilder;

    public ReportingController(ReportingQueries queries, ProjectionRebuilder rebuilder) {
        this.queries = queries;
        this.rebuilder = rebuilder;
    }

    /** Racine du tableau de bord : chaque champ n'est calculé que s'il est demandé. */
    public record Dashboard() {
    }

    @QueryMapping
    public Dashboard dashboard() {
        return new Dashboard();
    }

    @SchemaMapping(typeName = "Dashboard")
    public long equipmentCount(Dashboard d) {
        return queries.equipmentCount();
    }

    @SchemaMapping(typeName = "Dashboard")
    public long assignedEquipmentCount(Dashboard d) {
        return queries.assignedEquipmentCount();
    }

    @SchemaMapping(typeName = "Dashboard")
    public long totalFailures(Dashboard d) {
        return queries.totalFailures();
    }

    @SchemaMapping(typeName = "Dashboard", field = "interventionKpi")
    public InterventionKpi dashboardKpi(Dashboard d) {
        return queries.interventionKpi();
    }

    @SchemaMapping(typeName = "Dashboard")
    public List<EquipmentStats> topFailingEquipments(Dashboard d, @Argument int limit) {
        return queries.equipments(limit, EquipmentOrder.FAILURES_DESC).stream()
                .filter(e -> e.getFailureCount() > 0).toList();
    }

    @SchemaMapping(typeName = "Dashboard", field = "expiringWarranties")
    public List<WarrantyView> dashboardWarranties(Dashboard d, @Argument int withinDays) {
        return queries.expiringWarranties(withinDays);
    }

    @SchemaMapping(typeName = "Dashboard", field = "licenseUsage")
    public List<LicenseView> dashboardLicenses(Dashboard d) {
        return queries.licenseUsage();
    }

    @QueryMapping
    public List<EquipmentStats> equipments(@Argument int first, @Argument EquipmentOrder orderBy) {
        return queries.equipments(first, orderBy);
    }

    @QueryMapping
    public EquipmentStats equipment(@Argument String assetId) {
        return queries.equipment(assetId);
    }

    @QueryMapping
    public InterventionKpi interventionKpi() {
        return queries.interventionKpi();
    }

    @QueryMapping
    public List<WarrantyView> expiringWarranties(@Argument int withinDays) {
        return queries.expiringWarranties(withinDays);
    }

    @QueryMapping
    public List<LicenseView> licenseUsage() {
        return queries.licenseUsage();
    }

    @QueryMapping
    public ProjectionStatus projectionStatus() {
        return queries.projectionStatus();
    }

    @MutationMapping
    public RebuildResult rebuildProjections() {
        return rebuilder.rebuild();
    }

    @BatchMapping(typeName = "EquipmentStats")
    public Map<EquipmentStats, WarrantyView> warranty(List<EquipmentStats> equipments) {
        Map<String, WarrantyView> byAsset = queries.warrantiesFor(equipments.stream().map(EquipmentStats::getAssetId).toList());
        Map<EquipmentStats, WarrantyView> result = new LinkedHashMap<>();
        equipments.forEach(e -> result.put(e, byAsset.get(e.getAssetId())));
        return result;
    }

    @BatchMapping(typeName = "EquipmentStats")
    public Map<EquipmentStats, Integer> openRequests(List<EquipmentStats> equipments) {
        Map<String, Integer> byAsset = queries.openRequestsFor(equipments.stream().map(EquipmentStats::getAssetId).toList());
        Map<EquipmentStats, Integer> result = new LinkedHashMap<>();
        equipments.forEach(e -> result.put(e, byAsset.getOrDefault(e.getAssetId(), 0)));
        return result;
    }
}
