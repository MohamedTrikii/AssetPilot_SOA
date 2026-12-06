package com.assetpilot.reporting.graphql;

import com.assetpilot.reporting.TestEvents;
import com.assetpilot.reporting.projection.Projector;
import com.assetpilot.reporting.projection.WarrantyStatusRepository;
import com.assetpilot.reporting.projection.MaintenanceRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** API GraphQL sur HTTP (/graphql) : le client choisit les champs ; pas de N+1 grâce au DataLoader. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:reporting-graphql;DB_CLOSE_DELAY=-1")
@AutoConfigureHttpGraphQlTester
class ReportingGraphQlTest {

    @Autowired
    HttpGraphQlTester graphQl;

    @Autowired
    Projector projector;

    @SpyBean
    WarrantyStatusRepository warranties;

    @SpyBean
    MaintenanceRequestRepository requests;

    @BeforeEach
    void load() {
        projector.clearAll();
        TestEvents.scenario(LocalDate.now(ZoneId.of("Africa/Tunis"))).forEach(projector::apply);
        clearInvocations(warranties, requests);
    }

    @Test
    void dashboardInOneQuery() {
        graphQl.document("""
                {
                  dashboard {
                    equipmentCount
                    assignedEquipmentCount
                    totalFailures
                    interventionKpi { totalRequests openRequests escalated averageMinutesToResolve }
                    topFailingEquipments(limit: 3) { assetId failureCount openRequests }
                    expiringWarranties(withinDays: 30) { assetId daysLeft provider }
                    licenseUsage { productName seatsUsed seatsTotal usageRate }
                  }
                }""")
                .execute()
                .path("dashboard.equipmentCount").entity(Integer.class).isEqualTo(2)
                .path("dashboard.assignedEquipmentCount").entity(Integer.class).isEqualTo(1)
                .path("dashboard.totalFailures").entity(Integer.class).isEqualTo(2)
                .path("dashboard.interventionKpi.openRequests").entity(Integer.class).isEqualTo(1)
                .path("dashboard.interventionKpi.averageMinutesToResolve").entity(Double.class).isEqualTo(180.0)
                .path("dashboard.topFailingEquipments[0].assetId").entity(String.class).isEqualTo("PC-1")
                .path("dashboard.topFailingEquipments[0].openRequests").entity(Integer.class).isEqualTo(1)
                .path("dashboard.expiringWarranties[0].daysLeft").entity(Integer.class).isEqualTo(10)
                .path("dashboard.licenseUsage[0].usageRate").entity(Double.class).isEqualTo(0.6);
    }

    @Test
    void nestedFieldsAreBatchLoadedNotOneQueryPerEquipment() {
        graphQl.document("{ equipments(first: 10, orderBy: ASSET_ID) { assetId openRequests warranty { contractNumber } } }")
                .execute()
                .path("equipments[*].assetId").entityList(String.class).containsExactly("PC-1", "PC-2")
                .path("equipments[0].warranty.contractNumber").entity(String.class).isEqualTo("W-1")
                .path("equipments[1].openRequests").entity(Integer.class).isEqualTo(0);

        // Deux équipements, mais une seule requête par champ imbriqué
        verify(warranties, times(1)).findAllById(any());
        verify(warranties, never()).findById(any());
        verify(requests, times(1)).countOpenByAsset(anyCollection());
    }

    @Test
    void onlyRequestedFieldsAreComputed() {
        graphQl.document("{ dashboard { equipmentCount } }")
                .execute()
                .path("dashboard.equipmentCount").entity(Integer.class).isEqualTo(2)
                .path("dashboard.interventionKpi").pathDoesNotExist();
        verify(requests, never()).findAll();
    }

    @Test
    void equipmentOrderingAndLookup() {
        graphQl.document("{ equipment(assetId: \"PC-2\") { name holderName assignmentCount } }")
                .execute()
                .path("equipment.name").entity(String.class).isEqualTo("Dell Latitude")
                .path("equipment.holderName").valueIsNull();
        List<String> recent = graphQl.document("{ equipments(orderBy: RECENT_ACTIVITY) { assetId } }")
                .execute().path("equipments[*].assetId").entityList(String.class).get();
        assertThat(recent).containsExactly("PC-1", "PC-2");
    }
}
