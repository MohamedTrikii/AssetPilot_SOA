package com.assetpilot.asset_service.integration;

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

import java.io.IOException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.ws.test.client.RequestMatchers.xpath;
import static org.springframework.ws.test.client.ResponseCreators.withException;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

/**
 * Tests d'intégration pour l'enregistrement de la garantie à la création d'un équipement (US-055).
 * Valide le flux Asset → Warranty Service (SOAP RegisterWarranty), le timeout,
 * le retry/circuit breaker et le repli (fallback).
 */
@SpringBootTest(properties = {
        "grpc.client.maintenance.address=in-process:register-warranty-test",
        "resilience4j.retry.configs.default.wait-duration=10ms"
})
@AutoConfigureMockMvc
@DirtiesContext
class RegisterWarrantyIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private WebServiceTemplate warrantyWebServiceTemplate;

    private MockWebServiceServer soapServer;

    @BeforeEach
    void setUp() {
        soapServer = MockWebServiceServer.createServer(warrantyWebServiceTemplate);
    }

    @Test
    @DisplayName("Renouvellement d'une garantie : appel SOAP RenewWarranty avec les nouvelles dates")
    void testRenewWarrantyUsesRenewOperation() throws Exception {
        String assetTag = "AST-EQ-RENEW-01";
        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "assetTag": "%s",
                                    "name": "Laptop de renouvellement",
                                    "type": "LAPTOP",
                                    "serialNumber": "SN-RENEW-01"
                                }
                                """.formatted(assetTag)))
                .andExpect(status().isCreated());

        String soapResponse =
                "<ns2:RenewWarrantyResponse xmlns:ns2=\"http://assetpilot.com/warranty/v1\">" +
                "  <ns2:warranty>" +
                "    <ns2:id>WAR-RENEW-001</ns2:id>" +
                "    <ns2:assetId>" + assetTag + "</ns2:assetId>" +
                "    <ns2:contractNumber>CONTRACT-RENEW-01</ns2:contractNumber>" +
                "    <ns2:provider>Renewed Provider</ns2:provider>" +
                "    <ns2:startDate>2026-12-01</ns2:startDate>" +
                "    <ns2:endDate>2028-12-01</ns2:endDate>" +
                "    <ns2:status>PENDING</ns2:status>" +
                "    <ns2:coverageType>PREMIUM</ns2:coverageType>" +
                "    <ns2:slaLevel>4h On-site</ns2:slaLevel>" +
                "  </ns2:warranty>" +
                "</ns2:RenewWarrantyResponse>";

        soapServer.expect(xpath("//ns:RenewWarrantyRequest/ns:assetId",
                        java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).evaluatesTo(assetTag))
                .andExpect(xpath("//ns:RenewWarrantyRequest/ns:startDate",
                        java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).evaluatesTo("2026-12-01"))
                .andExpect(xpath("//ns:RenewWarrantyRequest/ns:endDate",
                        java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).evaluatesTo("2028-12-01"))
                .andRespond(withPayload(new StringSource(soapResponse)));

        mvc.perform(post("/api/v1/equipments/warranty-renew")
                        .param("assetTag", assetTag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "contractNumber": "CONTRACT-RENEW-01",
                                    "provider": "Renewed Provider",
                                    "startDate": "2026-12-01",
                                    "endDate": "2028-12-01",
                                    "coverageType": "PREMIUM",
                                    "slaLevel": "4h On-site"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.expiryDate").value("2028-12-01"))
                .andExpect(jsonPath("$.coverageType").value("PREMIUM"));

        soapServer.verify();
    }

    @Test
    @DisplayName("Création d'équipement avec garantie : appel SOAP RegisterWarranty et réponse nominale")
    void testCreateEquipmentWithWarrantySuccess() throws Exception {
        String assetTag = "AST-EQ-WAR-01";
        String contractNumber = "CONTRACT-NEW-01";

        // Réponse simulée du Warranty Service SOAP
        String soapResponse =
                "<ns2:RegisterWarrantyResponse xmlns:ns2=\"http://assetpilot.com/warranty/v1\">" +
                "  <ns2:warranty>" +
                "    <ns2:id>WAR-NEW-001</ns2:id>" +
                "    <ns2:assetId>" + assetTag + "</ns2:assetId>" +
                "    <ns2:contractNumber>" + contractNumber + "</ns2:contractNumber>" +
                "    <ns2:provider>Dell Technologies</ns2:provider>" +
                "    <ns2:startDate>2025-01-01</ns2:startDate>" +
                "    <ns2:endDate>2028-01-01</ns2:endDate>" +
                "    <ns2:status>ACTIVE</ns2:status>" +
                "    <ns2:coverageType>PREMIUM</ns2:coverageType>" +
                "    <ns2:slaLevel>4h On-site</ns2:slaLevel>" +
                "  </ns2:warranty>" +
                "</ns2:RegisterWarrantyResponse>";

        soapServer.expect(xpath("//ns:RegisterWarrantyRequest/ns:assetId",
                java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).evaluatesTo(assetTag))
                .andRespond(withPayload(new StringSource(soapResponse)));

        String requestJson = """
                {
                    "assetTag": "%s",
                    "name": "Serveur Dell PowerEdge R750",
                    "type": "SERVER",
                    "brand": "Dell",
                    "model": "PowerEdge R750",
                    "serialNumber": "SN-PE-R750-01",
                    "purchaseDate": "2025-01-01",
                    "warranty": {
                        "contractNumber": "%s",
                        "provider": "Dell Technologies",
                        "startDate": "2025-01-01",
                        "endDate": "2028-01-01",
                        "coverageType": "PREMIUM",
                        "slaLevel": "4h On-site"
                    }
                }
                """.formatted(assetTag, contractNumber);

        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assetTag").value(assetTag))
                .andExpect(jsonPath("$.warranty.covered").value(true))
                .andExpect(jsonPath("$.warranty.status").value("ACTIVE"))
                .andExpect(jsonPath("$.warranty.verified").value(true));

        soapServer.verify();
    }

    @Test
    @DisplayName("Création d'équipement avec garantie : repli en cas de panne du Warranty Service")
    void testCreateEquipmentWithWarrantyFallbackWhenServiceUnavailable() throws Exception {
        String assetTag = "AST-EQ-WAR-02";

        // Simulation d'une panne réseau sur le WebServiceTemplate (déclenche retry + fallback)
        soapServer.expect(xpath("//ns:RegisterWarrantyRequest/ns:assetId",
                java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).exists())
                .andRespond(withException(new IOException("Connexion impossible")));
        soapServer.expect(xpath("//ns:RegisterWarrantyRequest/ns:assetId",
                java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).exists())
                .andRespond(withException(new IOException("Connexion impossible")));
        soapServer.expect(xpath("//ns:RegisterWarrantyRequest/ns:assetId",
                java.util.Map.of("ns", "http://assetpilot.com/warranty/v1")).exists())
                .andRespond(withException(new IOException("Connexion impossible")));

        String requestJson = """
                {
                    "assetTag": "%s",
                    "name": "Switch Cisco Catalyst 9200",
                    "type": "OTHER",
                    "brand": "Cisco",
                    "model": "Catalyst 9200",
                    "serialNumber": "SN-CS-9200-01",
                    "purchaseDate": "2025-01-01",
                    "warranty": {
                        "contractNumber": "CONTRACT-CISCO-01",
                        "provider": "Cisco SmartNet",
                        "startDate": "2025-01-01",
                        "endDate": "2028-01-01",
                        "coverageType": "STANDARD",
                        "slaLevel": "NBD"
                    }
                }
                """.formatted(assetTag);

        // L'équipement DOIT être créé même si l'enregistrement de garantie a échoué (repli)
        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assetTag").value(assetTag))
                .andExpect(jsonPath("$.warranty.covered").value(false))
                .andExpect(jsonPath("$.warranty.status").value("UNKNOWN"))
                .andExpect(jsonPath("$.warranty.verified").value(false))
                .andExpect(jsonPath("$.warranty.message", containsString("Garantie à enregistrer ultérieurement")));

        soapServer.verify();
    }

    @Test
    @DisplayName("Création d'équipement sans informations de garantie : pas d'appel SOAP")
    void testCreateEquipmentWithoutWarranty() throws Exception {
        String assetTag = "AST-EQ-WAR-03";

        String requestJson = """
                {
                    "assetTag": "%s",
                    "name": "Écran Dell UltraSharp 27",
                    "type": "OTHER",
                    "brand": "Dell",
                    "model": "U2723QE",
                    "serialNumber": "SN-DL-U27-01",
                    "purchaseDate": "2025-01-01"
                }
                """.formatted(assetTag);

        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assetTag").value(assetTag))
                .andExpect(jsonPath("$.warranty").value(nullValue()));

        soapServer.verify();
    }
}
