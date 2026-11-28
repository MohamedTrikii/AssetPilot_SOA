package com.assetpilot.gateway.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Configuration d'authentification lue par le front-end au démarrage : il affiche l'écran de connexion
 * seulement si la sécurité est activée, sans configuration propre à maintenir.
 */
@RestController
public class AuthConfigController {

    public record AuthConfig(boolean enabled, String issuer, String clientId) {
    }

    private final GatewaySecurityProperties properties;

    public AuthConfigController(GatewaySecurityProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/auth/config")
    public AuthConfig config() {
        return properties.enabled()
                ? new AuthConfig(true, properties.issuerUri(), properties.clientId())
                : new AuthConfig(false, null, null);
    }
}
