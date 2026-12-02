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
 * Une réponse lente mais valide de l'Asset Service doit traverser la Gateway.
 * Sans time limiter configuré, Resilience4j coupait l'appel au bout de 1 s (valeur par défaut) :
 * pendant une panne du Warranty Service, le repli de l'Asset Service (garantie UNKNOWN) arrivait
 * trop tard, la Gateway répondait 503 et finissait par ouvrir son propre circuit (panne en cascade).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTimeoutTest {

    private static final TestBackend backend = new TestBackend();
    private static final HttpClient client = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("ASSET_SERVICE_URL", backend::baseUrl);
    }

    @AfterAll
    static void stopBackend() {
        backend.stop();
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void slowButValidResponseIsNotCutByTheCircuitBreaker() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/test-downstream-slow"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"path\":\"/api/v1/test-downstream-slow\"");
    }
}
