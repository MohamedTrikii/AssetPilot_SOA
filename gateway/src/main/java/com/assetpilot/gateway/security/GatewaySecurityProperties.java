package com.assetpilot.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Authentification Keycloak de la Gateway (US-065).
 *
 * @param enabled    active la vérification des jetons ; désactivée par défaut (SECURITY_ENABLED)
 * @param issuerUri  émetteur attendu dans le claim {@code iss} : l'URL publique du realm, celle que voit le navigateur
 * @param jwkSetUri  clés publiques du realm, lues par la Gateway (en Docker, via le nom du conteneur Keycloak)
 * @param clientId   client OIDC du front-end ; seul un jeton émis pour ce client ({@code azp}) est accepté
 */
@ConfigurationProperties("assetpilot.security")
public record GatewaySecurityProperties(
        boolean enabled,
        String issuerUri,
        String jwkSetUri,
        String clientId
) {
}
