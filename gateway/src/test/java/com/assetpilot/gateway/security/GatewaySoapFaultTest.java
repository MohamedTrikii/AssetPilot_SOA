package com.assetpilot.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Un SOAP Fault métier (HTTP 500 en SOAP 1.1) doit traverser la Gateway tel quel.
 * Avant le correctif, le circuit breaker de la route /ws traitait ce 500 comme une panne :
 * le client recevait un 503 générique à la place du Fault, et le circuit finissait par s'ouvrir.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewaySoapFaultTest {

    private static final TestBackend backend = new TestBackend();
    private static final HttpClient client = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("WARRANTY_SERVICE_URL", backend::baseUrl);
    }

    @AfterAll
    static void stopBackend() {
        backend.stop();
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void soapFaultReachesTheClientEvenAfterManyFaults() throws Exception {
        // Plus de faults que le seuil d'ouverture du circuit (5 appels) : le circuit doit rester fermé
        for (int i = 0; i < 7; i++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:" + port + "/ws/test-fault"))
                    .header("Content-Type", "text/xml; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString("<soapenv:Envelope/>"))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).as("appel %s", i + 1).isEqualTo(500);
            assertThat(response.body()).contains("<faultstring>WARRANTY_NOT_FOUND</faultstring>");
        }
    }
}
