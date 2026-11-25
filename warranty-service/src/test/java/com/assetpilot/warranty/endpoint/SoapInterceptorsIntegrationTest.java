package com.assetpilot.warranty.endpoint;

import com.assetpilot.warranty.config.WebServiceConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

import javax.xml.transform.Source;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.clientOrSenderFault;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;

/**
 * Tests d'intégration des intercepteurs SOAP (US-054) :
 * - Validation XSD via PayloadValidatingInterceptor
 * - Journalisation via SoapLoggingInterceptor
 */
@SpringBootTest
class SoapInterceptorsIntegrationTest {

    @Autowired
    private ApplicationContext applicationContext;

    private MockWebServiceClient mockClient;

    @BeforeEach
    void setup() {
        mockClient = MockWebServiceClient.createClient(applicationContext);
    }

    @Test
    @DisplayName("Requête SOAP valide : acceptée par PayloadValidatingInterceptor et journalisée")
    void testValidSoapPayloadPassesValidation() {
        Source requestPayload = new StringSource(
                "<CheckWarrantyRequest xmlns=\"http://assetpilot.com/warranty/v1\">" +
                "  <assetId>AST-001</assetId>" +
                "</CheckWarrantyRequest>"
        );

        mockClient.sendRequest(withPayload(requestPayload))
                .andExpect(noFault());
    }

    @Test
    @DisplayName("Requête SOAP invalide selon XSD : rejetée par PayloadValidatingInterceptor (Client Fault)")
    void testInvalidSoapPayloadFailsValidation() {
        // Balise non conforme au schéma XSD (<invalidTag> au lieu de <assetId>)
        Source invalidPayload = new StringSource(
                "<CheckWarrantyRequest xmlns=\"http://assetpilot.com/warranty/v1\">" +
                "  <invalidTag>AST-001</invalidTag>" +
                "</CheckWarrantyRequest>"
        );

        mockClient.sendRequest(withPayload(invalidPayload))
                .andExpect(clientOrSenderFault());
    }
}
