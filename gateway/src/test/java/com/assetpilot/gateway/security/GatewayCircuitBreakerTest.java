
package com.assetpilot.gateway.security;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayCircuitBreakerTest {

    private static final TestBackend backend = new TestBackend();

    private static final HttpClient client = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("ASSET_SERVICE_URL", backend::baseUrl);

        registry.add(
                "resilience4j.circuitbreaker.instances.assetService.waitDurationInOpenState",
                () -> "2s"
        );
    }

    @AfterAll
    static void stopBackend() {
        backend.stop();
    }

    @Value("${local.server.port}")
    private int port;

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    @Test
    void circuitBreakerOpensAndRecoversAfterBackendBecomesHealthy()
            throws Exception {

        String path = "/api/v1/test-downstream-500";

        // 1. Five failures should open the circuit.
        for (int i = 0; i < 5; i++) {
            HttpResponse<String> response = get(path);

            assertThat(response.statusCode())
                    .as("Request %s should trigger fallback", i + 1)
                    .isEqualTo(503);

            assertThat(response.headers()
                    .firstValue("Content-Type")
                    .orElse(""))
                    .startsWith("application/problem+json");

            assertThat(response.body())
                    .contains("\"status\":503")
                    .contains("\"title\":\"Service Unavailable\"");
        }

        assertThat(backend.serverErrorRequestCount()).isEqualTo(5);

        // 2. The OPEN circuit must block further requests.
        HttpResponse<String> blockedResponse = get(path);

        assertThat(blockedResponse.statusCode()).isEqualTo(503);

        assertThat(backend.serverErrorRequestCount())
                .as("OPEN circuit must prevent backend access")
                .isEqualTo(5);

        // 3. Simulate the backend recovering.
        backend.setReturnServerError(false);

        // Wait until the circuit's OPEN-state duration expires.
        Thread.sleep(2500);

        // 4. Three permitted requests should pass in HALF_OPEN.
        for (int i = 0; i < 3; i++) {
            HttpResponse<String> response = get(path);

            assertThat(response.statusCode())
                    .as("Recovery request %s should succeed", i + 1)
                    .isEqualTo(200);
        }

        assertThat(backend.serverErrorRequestCount())
                .as("Three HALF_OPEN requests should reach the backend")
                .isEqualTo(8);

        // 5. A subsequent successful request confirms normal operation.
        HttpResponse<String> recoveredResponse = get(path);

        assertThat(recoveredResponse.statusCode()).isEqualTo(200);

        assertThat(backend.serverErrorRequestCount())
                .as("CLOSED circuit should allow subsequent requests")
                .isEqualTo(9);
    }
}
