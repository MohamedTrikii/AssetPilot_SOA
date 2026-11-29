package com.assetpilot.gateway.security;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sécurité activée : jetons Keycloak (faux realm signé localement), droits par rôle et identité transmise.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewaySecurityEnabledTest {

    static final TestBackend backend = new TestBackend();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("assetpilot.security.enabled", () -> "true");
        registry.add("assetpilot.security.issuer-uri", () -> TestBackend.ISSUER);
        registry.add("assetpilot.security.jwk-set-uri", () -> backend.baseUrl() + "/certs");
        registry.add("assetpilot.security.client-id", () -> TestBackend.CLIENT_ID);
        registry.add("ASSET_SERVICE_URL", backend::baseUrl);
        registry.add("WARRANTY_SERVICE_URL", backend::baseUrl);
    }

    @AfterAll
    static void stopBackend() {
        backend.stop();
    }

    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> call(String method, String path, String token, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, method.equals("GET") || method.equals("DELETE")
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString("{}"))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private String employee() {
        return backend.token("amine.gharbi", 1L, Roles.EMPLOYEE);
    }

    private String itAgent() {
        return backend.token("it.agent", null, Roles.IT_AGENT);
    }

    private String admin() {
        return backend.token("admin", null, Roles.ADMIN, Roles.IT_AGENT);
    }

    @Test
    void withoutTokenTheApiAnswers401ProblemDetails() {
        HttpResponse<String> response = call("GET", "/api/v1/equipments", null);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(response.headers().firstValue("WWW-Authenticate")).isPresent();
        assertThat(response.body()).contains("\"status\":401", "Authentification requise",
                "\"instance\":\"/api/v1/equipments\"");
    }

    @Test
    void invalidTokensAreRejected() {
        assertThat(call("GET", "/api/v1/equipments", "pas-un-jeton").statusCode()).isEqualTo(401);
        assertThat(call("GET", "/api/v1/equipments",
                backend.tokenWith(Map.of(), true, Instant.now().plusSeconds(300))).statusCode())
                .as("signé avec une autre clé").isEqualTo(401);
        assertThat(call("GET", "/api/v1/equipments",
                backend.tokenWith(Map.of(), false, Instant.now().minusSeconds(600))).statusCode())
                .as("expiré").isEqualTo(401);
        assertThat(call("GET", "/api/v1/equipments",
                backend.tokenWith(Map.of("iss", "http://evil/realms/assetpilot"), false,
                        Instant.now().plusSeconds(300))).statusCode())
                .as("autre émetteur").isEqualTo(401);
        assertThat(call("GET", "/api/v1/equipments",
                backend.tokenWith(Map.of("azp", "autre-client"), false, Instant.now().plusSeconds(300))).statusCode())
                .as("autre client").isEqualTo(401);
    }

    @Test
    void publicEndpointsStayOpen() {
        assertThat(call("GET", "/actuator/health", null).statusCode()).isEqualTo(200);
        // L'export Prometheus est coupé pendant les tests (404) : on vérifie seulement qu'il n'est pas protégé
        assertThat(call("GET", "/actuator/prometheus", null).statusCode()).isNotIn(401, 403);
        assertThat(call("GET", "/v3/api-docs", null).statusCode()).isEqualTo(200);

        HttpResponse<String> config = call("GET", "/auth/config", null);
        assertThat(config.statusCode()).isEqualTo(200);
        assertThat(config.body()).contains("\"enabled\":true", "\"issuer\":\"" + TestBackend.ISSUER + "\"",
                "\"clientId\":\"assetpilot-frontend\"");
    }

    @Test
    void identityIsForwardedAndSpoofedHeadersAreReplaced() {
        HttpResponse<String> response = call("GET", "/api/v1/equipments", employee(),
                "X-User-Name", "admin", "X-User-Roles", "ADMIN", "X-Employee-Id", "999");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"X-User-Name\":\"amine.gharbi\"", "\"X-User-Roles\":\"EMPLOYEE\"",
                "\"X-Employee-Id\":\"1\"", "\"X-User-Id\":\"");
        assertThat(response.body()).doesNotContain("999", "ADMIN");
    }

    @Test
    void employeeCanReadAndDeclareABreakdownButNotManageThePark() {
        assertThat(call("GET", "/api/v1/equipments/1", employee()).statusCode()).isEqualTo(200);
        assertThat(call("POST", "/api/v1/equipments/1/maintenance-requests", employee()).statusCode())
                .isEqualTo(200);

        HttpResponse<String> forbidden = call("PUT", "/api/v1/equipments/1", employee());
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(forbidden.body()).contains("\"status\":403", "Accès refusé");
        assertThat(call("POST", "/api/v1/assignments", employee()).statusCode()).isEqualTo(403);
        assertThat(call("PATCH", "/api/v1/interventions/i-1/status", employee()).statusCode()).isEqualTo(403);
        // Messagerie et notifications : ouvertes à tout compte, l'Asset Service contrôle l'accès
        assertThat(call("POST", "/api/v1/interventions/i-1/messages", employee()).statusCode()).isEqualTo(200);
        assertThat(call("PATCH", "/api/v1/notifications/n-1/read", employee()).statusCode()).isEqualTo(200);
        assertThat(call("POST", "/api/v1/notifications/read-all", employee()).statusCode()).isEqualTo(200);
        assertThat(call("POST", "/ws", employee()).statusCode()).isEqualTo(403);
    }

    @Test
    void itAgentManagesTheParkAndOnlyAdminDeletes() {
        assertThat(call("POST", "/api/v1/assignments", itAgent()).statusCode()).isEqualTo(200);
        assertThat(call("PATCH", "/api/v1/interventions/i-1/status", itAgent()).statusCode()).isEqualTo(200);
        assertThat(call("POST", "/ws", itAgent()).statusCode()).isEqualTo(200);
        assertThat(call("DELETE", "/api/v1/equipments/1", itAgent()).statusCode()).isEqualTo(403);

        HttpResponse<String> deleted = call("DELETE", "/api/v1/equipments/1", admin());
        assertThat(deleted.statusCode()).isEqualTo(200);
        assertThat(deleted.body()).contains("\"X-User-Roles\":\"ADMIN,IT_AGENT\"").doesNotContain("X-Employee-Id");
        assertThat(call("GET", "/actuator/gateway/routes", itAgent()).statusCode()).isEqualTo(403);
    }

    @Test
    void tokenInQueryParameterIsAcceptedOnlyForEventStreams() {
        String token = employee();

        assertThat(call("GET", "/api/v1/interventions/i-1/status-stream?access_token=" + token, null).statusCode())
                .isEqualTo(200);
        assertThat(call("GET", "/api/v1/notifications/stream?access_token=" + token, null).statusCode())
                .isEqualTo(200);
        assertThat(call("GET", "/api/v1/equipments?access_token=" + token, null).statusCode()).isEqualTo(401);
    }
}
