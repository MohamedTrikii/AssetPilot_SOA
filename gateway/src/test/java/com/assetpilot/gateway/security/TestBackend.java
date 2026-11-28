package com.assetpilot.gateway.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Faux Keycloak (JWKS sur /certs, jetons signés) et faux service en aval qui renvoie en JSON
 * la méthode, le chemin et les en-têtes d'identité qu'il a reçus de la Gateway.
 */
final class TestBackend {

    static final String ISSUER = "http://localhost:8180/realms/assetpilot";
    static final String CLIENT_ID = "assetpilot-frontend";

    private static final List<String> ECHOED = List.of("X-User-Id", "X-User-Name", "X-User-Roles", "X-Employee-Id",
            "Authorization");

    private final HttpServer server;
    private final RSAKey key;
    private final RSAKey otherKey;

    TestBackend() {
        try {
            key = new RSAKeyGenerator(2048).keyID("test-key").generate();
            otherKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (JOSEException | IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/certs", exchange ->
                respond(exchange, 200, new JWKSet(key.toPublicJWK()).toString()));
        server.createContext("/", this::echo);
        server.start();
    }

    String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    void stop() {
        server.stop(0);
    }

    private void echo(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();

    if (path.endsWith("/test-downstream-404")) {
        respond(exchange, 404, "{\"error\":\"Equipment not found\"}");
        return;
    }

   if (path.endsWith("/test-downstream-503")) {
        respond(exchange, 503, "{\"error\":\"Maintenance service unavailable\"}");
        return;
    }

    StringBuilder json = new StringBuilder("{\"method\":\"")
            .append(exchange.getRequestMethod())
            .append("\",\"path\":\"")
            .append(path)
            .append('"');

    for (String header : ECHOED) {
        String value = exchange.getRequestHeaders().getFirst(header);
        if (value != null) {
            json.append(",\"").append(header).append("\":\"")
                    .append(value.replace("\"", "")).append('"');
        }
    }

    respond(exchange, 200, json.append('}').toString());
}

    private static void respond(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    /** Jeton valide de l'utilisateur, avec ses rôles du realm (et son employee_id s'il est employé). */
    String token(String username, Long employeeId, String... roles) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER);
        claims.put("azp", CLIENT_ID);
        claims.put("preferred_username", username);
        claims.put("realm_access", Map.of("roles", List.of(roles)));
        if (employeeId != null) {
            claims.put("employee_id", employeeId);
        }
        return sign(key, claims, Instant.now().plusSeconds(300));
    }

    String tokenWith(Map<String, Object> overrides, boolean signedWithOtherKey, Instant expiresAt) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER);
        claims.put("azp", CLIENT_ID);
        claims.put("preferred_username", "intrus");
        claims.put("realm_access", Map.of("roles", List.of(Roles.ADMIN)));
        claims.putAll(overrides);
        return sign(signedWithOtherKey ? otherKey : key, claims, expiresAt);
    }

    private static String sign(RSAKey signingKey, Map<String, Object> claims, Instant expiresAt) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .subject(UUID.randomUUID().toString())
                .issueTime(new Date())
                .expirationTime(Date.from(expiresAt));
        claims.forEach(builder::claim);
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(),
                    builder.build());
            jwt.sign(new RSASSASigner(signingKey));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new UncheckedIOException(new IOException(e));
        }
    }
}
