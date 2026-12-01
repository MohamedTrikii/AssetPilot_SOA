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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CORS centralisé sur la Gateway (US-038) : preflight sans jeton, origines autorisées seulement,
 * en-têtes exposés au front-end (ETag, Location, X-Trace-Id), sécurité activée.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayCorsTest {

    static final String FRONTEND = "http://localhost:5173";
    static final String OTHER_ALLOWED = "http://app.assetpilot.test";

    static final TestBackend backend = new TestBackend();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("assetpilot.security.enabled", () -> "true");
        registry.add("assetpilot.security.issuer-uri", () -> TestBackend.ISSUER);
        registry.add("assetpilot.security.jwk-set-uri", () -> backend.baseUrl() + "/certs");
        registry.add("assetpilot.security.client-id", () -> TestBackend.CLIENT_ID);
        // Liste séparée par des virgules, espaces tolérés (comme CORS_ALLOWED_ORIGINS dans docker-compose)
        registry.add("assetpilot.cors.allowed-origins", () -> FRONTEND + " , " + OTHER_ALLOWED);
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

    private HttpResponse<String> send(String method, String path, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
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

    private HttpResponse<String> preflight(String path, String origin, String method) {
        return send("OPTIONS", path,
                "Origin", origin,
                "Access-Control-Request-Method", method,
                "Access-Control-Request-Headers", "authorization,content-type,if-match");
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse(null);
    }

    @Test
    void preflightFromTheFrontendIsAcceptedWithoutToken() {
        HttpResponse<String> response = preflight("/api/v1/equipments/1", FRONTEND, "PUT");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(header(response, "Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
        assertThat(header(response, "Access-Control-Allow-Credentials")).isEqualTo("true");
        assertThat(header(response, "Access-Control-Allow-Methods")).contains("PUT", "PATCH", "DELETE");
        assertThat(header(response, "Access-Control-Allow-Headers"))
                .containsIgnoringCase("authorization").containsIgnoringCase("if-match");
        assertThat(header(response, "Access-Control-Max-Age")).isEqualTo("3600");
    }

    @Test
    void everyConfiguredOriginAndRouteIsCovered() {
        for (String path : new String[]{"/api/v1/interventions/i-1/status", "/ws/warranty", "/v3/api-docs"}) {
            HttpResponse<String> response = preflight(path, OTHER_ALLOWED, "PATCH");
            assertThat(response.statusCode()).as(path).isEqualTo(200);
            assertThat(header(response, "Access-Control-Allow-Origin")).as(path).isEqualTo(OTHER_ALLOWED);
        }
    }

    @Test
    void unknownOriginIsRejected() {
        HttpResponse<String> response = preflight("/api/v1/equipments", "http://evil.example", "GET");

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(header(response, "Access-Control-Allow-Origin")).isNull();

        HttpResponse<String> simple = send("GET", "/v3/api-docs", "Origin", "http://evil.example");
        assertThat(simple.statusCode()).isEqualTo(403);
        assertThat(header(simple, "Access-Control-Allow-Origin")).isNull();
    }

    @Test
    void forbiddenMethodIsRejected() {
        assertThat(preflight("/api/v1/equipments", FRONTEND, "TRACE").statusCode()).isEqualTo(403);
    }

    @Test
    void actualRequestExposesTheHeadersTheFrontendReads() {
        String token = backend.token("it.agent", null, Roles.IT_AGENT);
        HttpResponse<String> response = send("GET", "/api/v1/equipments",
                "Origin", FRONTEND, "Authorization", "Bearer " + token);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().allValues("Access-Control-Allow-Origin")).containsExactly(FRONTEND);
        assertThat(header(response, "Access-Control-Expose-Headers")).contains("ETag", "Location", "X-Trace-Id", "X-Total-Count", "X-Total-Pages");
        assertThat(header(response, "Vary")).contains("Origin");
    }

    @Test
    void rejectedRequestStillCarriesCorsHeadersSoTheBrowserCanReadThe401() {
        HttpResponse<String> response = send("GET", "/api/v1/equipments", "Origin", FRONTEND);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(header(response, "Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
    }
}
