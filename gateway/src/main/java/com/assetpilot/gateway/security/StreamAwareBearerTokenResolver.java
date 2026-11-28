package com.assetpilot.gateway.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Lit le jeton dans l'en-tête {@code Authorization: Bearer}. Exception pour les flux SSE
 * ({@code GET …-stream} ou {@code GET …/stream}) : l'EventSource du navigateur ne peut pas envoyer d'en-tête, le jeton y est
 * donc accepté dans le paramètre {@code access_token}. Partout ailleurs, ce paramètre est ignoré.
 */
public class StreamAwareBearerTokenResolver implements BearerTokenResolver {

    private final DefaultBearerTokenResolver headerOnly = new DefaultBearerTokenResolver();
    private final DefaultBearerTokenResolver headerOrQuery = new DefaultBearerTokenResolver();

    public StreamAwareBearerTokenResolver() {
        headerOrQuery.setAllowUriQueryParameter(true);
    }

    @Override
    public String resolve(HttpServletRequest request) {
        return isStream(request) ? headerOrQuery.resolve(request) : headerOnly.resolve(request);
    }

    /** Flux SSE : {@code …/status-stream} (interventions) et {@code …/stream} (notifications). */
    static boolean isStream(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return "GET".equals(request.getMethod()) && (uri.endsWith("-stream") || uri.endsWith("/stream"));
    }
}
