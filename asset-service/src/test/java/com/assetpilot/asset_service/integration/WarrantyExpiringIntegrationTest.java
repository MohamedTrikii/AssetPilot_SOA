package com.assetpilot.asset_service.integration;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.test.client.MockWebServiceServer;
import org.springframework.xml.transform.StringSource;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import java.io.IOException;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.ws.test.client.RequestMatchers.xpath;
import static org.springframework.ws.test.client.ResponseCreators.withException;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

/**
 * Tests d'intégration pour GET /api/v1/equipments/warranty-expiring (US-121).
 * Valide : réponse nominale, liste vide, validation du paramètre {@code days},
 * et indisponibilité du Warranty Service (503).
 */
@SpringBootTest(properties = {
        "grpc.client.maintenance.address=in-process:warranty-expiring-test",
        "resilience4j.retry.configs.default.wait-duration=10ms"
})
@AutoConfigureMockMvc
@DirtiesContext
class WarrantyExpiringIntegrationTest {

    private static final String NS = "http://assetpilot.com/warranty/v1";
    private static final String ENDPOINT = "/api/v1/equipments/warranty-expiring";
    private static final String ENRICHED_ASSET_TAG = "AST-EXP-TEST-001";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WebServiceTemplate warrantyWebServiceTemplate;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    private MockWebServiceServer soapServer;

    @BeforeEach
    void setUp() {
        circuitBreakerRegistry.getAllCircuitBreakers().forEach(io.github.resilience4j.circuitbreaker.CircuitBreaker::reset);
        soapServer = MockWebServiceServer.createServer(warrantyWebServiceTemplate);
    }

    // -------------------------------------------------------------------------
    // Nominal : 2 garanties retournées par le SOAP
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Nominal : 2 garanties expirant dans les 30 jours — SOAP ListExpiringWarranties appelé avec days=30")
    void listExpiringWarranties_nominal() throws Exception {
        Equipment equipment = new Equipment();
        equipment.setAssetTag(ENRICHED_ASSET_TAG);
        equipment.setName("Warranty test laptop");
        equipment.setType(EquipmentType.LAPTOP);
        equipment.setSerialNumber("SERIAL-EXP-TEST-001");
        equipmentRepository.saveAndFlush(equipment);

        String soapResponse = """
                <ns2:ListExpiringWarrantiesResponse xmlns:ns2="http://assetpilot.com/warranty/v1">
                    <ns2:warranties>
                        <ns2:id>WAR-1001</ns2:id>
                        <ns2:assetId>%s</ns2:assetId>
                        <ns2:contractNumber>DELL-PRO-2024-001</ns2:contractNumber>
                        <ns2:provider>Dell Technologies</ns2:provider>
                        <ns2:startDate>2024-01-01</ns2:startDate>
                        <ns2:endDate>2026-12-15</ns2:endDate>
                        <ns2:status>ACTIVE</ns2:status>
                        <ns2:coverageType>PREMIUM</ns2:coverageType>
                        <ns2:slaLevel>4h On-site</ns2:slaLevel>
                        <ns2:terms>Couverture pièces et main d'oeuvre</ns2:terms>
                        <ns2:supportContact>support@dell.com</ns2:supportContact>
                    </ns2:warranties>
                    <ns2:warranties>
                        <ns2:id>WAR-1002</ns2:id>
                        <ns2:assetId>AST-002</ns2:assetId>
                        <ns2:contractNumber>HP-ENT-2024-002</ns2:contractNumber>
                        <ns2:provider>HP Enterprise</ns2:provider>
                        <ns2:startDate>2024-01-01</ns2:startDate>
                        <ns2:endDate>2026-12-20</ns2:endDate>
                        <ns2:status>ACTIVE</ns2:status>
                        <ns2:coverageType>STANDARD</ns2:coverageType>
                        <ns2:slaLevel>NBD</ns2:slaLevel>
                        <ns2:terms>Support matériel</ns2:terms>
                        <ns2:supportContact>support@hp.com</ns2:supportContact>
                    </ns2:warranties>
                </ns2:ListExpiringWarrantiesResponse>
                """.formatted(ENRICHED_ASSET_TAG);

        soapServer.expect(
                        xpath("//ns:ListExpiringWarrantiesRequest/ns:days", java.util.Map.of("ns", NS))
                                .evaluatesTo("30"))
                .andRespond(withPayload(new StringSource(soapResponse)));

        mvc.perform(get(ENDPOINT).param("days", "30").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].assetId", is(ENRICHED_ASSET_TAG)))
                .andExpect(jsonPath("$[0].warrantyId", is("WAR-1001")))
                .andExpect(jsonPath("$[0].provider", is("Dell Technologies")))
                .andExpect(jsonPath("$[0].endDate", is("2026-12-15")))
                .andExpect(jsonPath("$[0].status", is("ACTIVE")))
                .andExpect(jsonPath("$[0].equipmentName", is("Warranty test laptop")))
                .andExpect(jsonPath("$[0].equipmentType", is("LAPTOP")))
                .andExpect(jsonPath("$[1].assetId", is("AST-002")))
                .andExpect(jsonPath("$[1].endDate", is("2026-12-20")));

        soapServer.verify();
    }

    // -------------------------------------------------------------------------
    // Nominal : réponse SOAP vide
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Aucune garantie expirant dans la fenêtre — liste vide retournée")
    void listExpiringWarranties_emptyResult() throws Exception {
        String soapResponse = """
                <ns2:ListExpiringWarrantiesResponse xmlns:ns2="http://assetpilot.com/warranty/v1"/>
                """;

        soapServer.expect(
                        xpath("//ns:ListExpiringWarrantiesRequest/ns:days", java.util.Map.of("ns", NS)).exists())
                .andRespond(withPayload(new StringSource(soapResponse)));

        mvc.perform(get(ENDPOINT).param("days", "7").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        soapServer.verify();
    }

    // -------------------------------------------------------------------------
    // Paramètre days invalide → 400 (validation Bean)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("days=0 → 400 (hors de [1,365])")
    void listExpiringWarranties_daysZero_returnsBadRequest() throws Exception {
        mvc.perform(get(ENDPOINT).param("days", "0").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("days non numérique → 400")
    void listExpiringWarranties_daysNonNumeric_returnsBadRequest() throws Exception {
        mvc.perform(get(ENDPOINT).param("days", "invalid").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("days=366 → 400 (hors de [1,365])")
    void listExpiringWarranties_daysOver365_returnsBadRequest() throws Exception {
        mvc.perform(get(ENDPOINT).param("days", "366").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("days=365 → 200 (valeur maximale acceptée)")
    void listExpiringWarranties_days365_isAccepted() throws Exception {
        String soapResponse = """
                <ns2:ListExpiringWarrantiesResponse xmlns:ns2="http://assetpilot.com/warranty/v1"/>
                """;

        soapServer.expect(
                        xpath("//ns:ListExpiringWarrantiesRequest/ns:days", java.util.Map.of("ns", NS))
                                .evaluatesTo("365"))
                .andRespond(withPayload(new StringSource(soapResponse)));

        mvc.perform(get(ENDPOINT).param("days", "365").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        soapServer.verify();
    }

    @Test
    @DisplayName("days=1 → 200 et transmission de la borne minimale au SOAP")
    void listExpiringWarranties_daysOne_isAccepted() throws Exception {
        String soapResponse = """
                <ns2:ListExpiringWarrantiesResponse xmlns:ns2="http://assetpilot.com/warranty/v1"/>
                """;

        soapServer.expect(
                        xpath("//ns:ListExpiringWarrantiesRequest/ns:days", java.util.Map.of("ns", NS))
                                .evaluatesTo("1"))
                .andRespond(withPayload(new StringSource(soapResponse)));

        mvc.perform(get(ENDPOINT).param("days", "1").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        soapServer.verify();
    }

    // -------------------------------------------------------------------------
    // Indisponibilité du Warranty Service → 503
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Warranty Service injoignable → 503 Service Unavailable")
    void listExpiringWarranties_warrantyServiceUnavailable_returns503() throws Exception {
        // Simulate network failure for all 3 retry attempts
        for (int i = 0; i < 3; i++) {
            soapServer.expect(
                            xpath("//ns:ListExpiringWarrantiesRequest", java.util.Map.of("ns", NS)).exists())
                    .andRespond(withException(new IOException("Connexion impossible")));
        }

        mvc.perform(get(ENDPOINT).param("days", "30").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable());

        soapServer.verify();
    }
}
