
package com.assetpilot.gateway.security;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sécurité désactivée (défaut) : la Gateway reste ouverte comme avant,
 * mais ne laisse jamais passer des en-têtes d'identité fabriqués par le client.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(GatewaySecurityDisabledTest.TestGatewayErrorController.class)
class GatewaySecurityDisabledTest {

    static final TestBackend backend = new TestBackend();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("ASSET_SERVICE_URL", backend::baseUrl);
    }

    @AfterAll
    static void stopBackend() {
        backend.stop();
    }

    @Value("${local.server.port}")
    int port;

    private HttpResponse<String> get(String path, String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + path)
        ).GET();

        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }

        return HttpClient.newHttpClient().send(
                request.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    @Test
    void apiIsOpenAndClientIdentityHeadersAreDropped() throws Exception {
        HttpResponse<String> response = get(
                "/api/v1/equipments",
                "X-User-Name", "admin",
                "X-User-Roles", "ADMIN",
                "X-Employee-Id", "1",
                "X-User-Id", "x"
        );

        assertThat(response.statusCode()).isEqualTo(200);

        assertThat(response.body())
                .contains("\"path\":\"/api/v1/equipments\"")
                .doesNotContain(
                        "X-User-Name",
                        "X-User-Roles",
                        "X-Employee-Id",
                        "X-User-Id"
                );
    }

    @Test
    void authConfigTellsTheFrontEndThatLoginIsOff() throws Exception {
        HttpResponse<String> response = get("/auth/config");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"enabled\":false");
    }

    @Test
    void unknownRouteReturnsProblemDetails() throws Exception {
        HttpResponse<String> response = get("/unknown-route");

        assertThat(response.statusCode()).isEqualTo(404);

        assertThat(response.headers()
                .firstValue("Content-Type")
                .orElse(""))
                .startsWith("application/problem+json");

        assertThat(response.body())
                .contains("\"status\":404")
                .contains("\"title\":\"Not Found\"")
                .contains("\"instance\":\"/unknown-route\"");
    }

    @Test
    void downstream404IsPreservedByGateway() throws Exception {
        HttpResponse<String> response = get("/api/v1/test-downstream-404");

        assertThat(response.statusCode()).isEqualTo(404);

        assertThat(response.headers()
                .firstValue("Content-Type")
                .orElse(""))
                .startsWith("application/json");

        assertThat(response.body())
                .contains("\"error\":\"Equipment not found\"")
                .doesNotContain("\"title\":\"Not Found\"");
    }

    @Test
    void downstream503IsPreservedByGateway() throws Exception {
        HttpResponse<String> response = get("/api/v1/test-downstream-503");

        assertThat(response.statusCode()).isEqualTo(503);

        assertThat(response.headers()
                .firstValue("Content-Type")
                .orElse(""))
                .startsWith("application/json");

        assertThat(response.body())
                .contains("\"error\":\"Maintenance service unavailable\"");
    }

    @Test
    void gatewayInternalErrorReturnsProblemDetails() throws Exception {
        HttpResponse<String> response = get("/test-gateway-error");

        assertThat(response.statusCode()).isEqualTo(500);

        assertThat(response.headers()
                .firstValue("Content-Type")
                .orElse(""))
                .startsWith("application/problem+json");

        assertThat(response.body())
                .contains("\"status\":500")
                .contains("\"title\":\"Internal Server Error\"")
                .contains("\"instance\":\"/test-gateway-error\"");
    }

    /**
     * Test-only endpoint to simulate an unexpected Gateway-side exception.
     * This controller is not included in production.
     */
    @RestController
    static class TestGatewayErrorController {

        @GetMapping("/test-gateway-error")
        public String triggerError() {
            throw new IllegalStateException("Simulated Gateway failure");
        }
    }
}
