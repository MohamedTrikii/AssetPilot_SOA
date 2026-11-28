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

/**
 * Sécurité désactivée (défaut) : la Gateway reste ouverte comme avant, mais ne laisse jamais passer
 * des en-têtes d'identité fabriqués par le client.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void apiIsOpenAndClientIdentityHeadersAreDropped() throws Exception {
        HttpResponse<String> response = get("/api/v1/equipments",
                "X-User-Name", "admin", "X-User-Roles", "ADMIN", "X-Employee-Id", "1", "X-User-Id", "x");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"path\":\"/api/v1/equipments\"")
                .doesNotContain("X-User-Name", "X-User-Roles", "X-Employee-Id", "X-User-Id");
    }

    @Test
    void authConfigTellsTheFrontEndThatLoginIsOff() throws Exception {
        HttpResponse<String> response = get("/auth/config");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"enabled\":false");
    }
}
