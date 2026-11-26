package com.assetpilot.warranty.endpoint;

import com.assetpilot.warranty.exception.InvalidContractException;
import com.assetpilot.warranty.soap.v1.ListExpiringWarrantiesRequest;
import com.assetpilot.warranty.soap.v1.ListExpiringWarrantiesResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.*;

import java.util.Map;

@SpringBootTest
class ListExpiringWarrantiesEndpointTest {

    @Autowired
    private WarrantyEndpoint warrantyEndpoint;

    @Autowired
    private ApplicationContext applicationContext;

    private MockWebServiceClient mockClient;
    private final Resource xsdSchema = new ClassPathResource("xsd/warranty.xsd");

    @BeforeEach
    void setup() {
        mockClient = MockWebServiceClient.createClient(applicationContext);
    }

    @Test
    @DisplayName("ListExpiringWarranties : jours valides — retourne liste (peut être vide)")
    void testListExpiringWarranties_ValidDays() {
        ListExpiringWarrantiesRequest request = new ListExpiringWarrantiesRequest();
        request.setDays(365);

        ListExpiringWarrantiesResponse response = warrantyEndpoint.listExpiringWarranties(request);

        assertNotNull(response);
        assertNotNull(response.getWarranties());
        // Les données de test (Flyway) peuvent ou non contenir des garanties expirant dans 365 jours
    }

    @Test
    @DisplayName("ListExpiringWarranties : days=0 déclenche InvalidContractException")
    void testListExpiringWarranties_ZeroDays() {
        ListExpiringWarrantiesRequest request = new ListExpiringWarrantiesRequest();
        request.setDays(0);

        assertThrows(InvalidContractException.class,
                () -> warrantyEndpoint.listExpiringWarranties(request));
    }

    @Test
    @DisplayName("ListExpiringWarranties : days négatif déclenche InvalidContractException")
    void testListExpiringWarranties_NegativeDays() {
        ListExpiringWarrantiesRequest request = new ListExpiringWarrantiesRequest();
        request.setDays(-10);

        assertThrows(InvalidContractException.class,
                () -> warrantyEndpoint.listExpiringWarranties(request));
    }

    @Test
    @DisplayName("SOAP ListExpiringWarrantiesRequest valide : réponse conforme au schéma XSD")
    void testSoapListExpiringWarranties_ValidPayload() throws Exception {
        mockClient.sendRequest(withPayload(new StringSource(
                "<ListExpiringWarrantiesRequest xmlns=\"http://assetpilot.com/warranty/v1\">" +
                "  <days>365</days>" +
                "</ListExpiringWarrantiesRequest>"
        )))
                .andExpect(noFault())
                .andExpect(validPayload(xsdSchema));
    }

    @Test
    @DisplayName("SOAP ListExpiringWarrantiesRequest days=0 : SOAP Fault CLIENT attendu")
    void testSoapListExpiringWarranties_InvalidDaysFault() {
        mockClient.sendRequest(withPayload(new StringSource(
                "<ListExpiringWarrantiesRequest xmlns=\"http://assetpilot.com/warranty/v1\">" +
                "  <days>0</days>" +
                "</ListExpiringWarrantiesRequest>"
        )))
                .andExpect(clientOrSenderFault());
    }
}
