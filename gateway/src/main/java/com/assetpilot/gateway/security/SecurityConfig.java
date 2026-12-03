package com.assetpilot.gateway.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

import static com.assetpilot.gateway.security.Roles.ADMIN;
import static com.assetpilot.gateway.security.Roles.IT_AGENT;

/**
 * Sécurité de la Gateway (US-065), point d'entrée unique : les services en aval ne sont pas exposés
 * au front-end et reçoivent l'identité dans les en-têtes {@code X-User-*}.
 * <p>
 * {@code assetpilot.security.enabled=false} (défaut) : tout est ouvert, comme avant ; seuls les en-têtes
 * d'identité envoyés par le client sont retirés.
 * <p>
 * {@code true} : jeton Keycloak obligatoire et droits par rôle :
 * <table>
 *   <tr><td>santé, métriques, documentation OpenAPI, {@code /auth/config}</td><td>public</td></tr>
 *   <tr><td>{@code GET /api/v1/**}, déclarer une panne</td><td>tout utilisateur connecté</td></tr>
 *   <tr><td>autres écritures {@code /api/v1/**}, SOAP {@code /ws/**}</td><td>IT_AGENT, ADMIN</td></tr>
 *   <tr><td>{@code DELETE /api/v1/**}, autres endpoints Actuator</td><td>ADMIN</td></tr>
 * </table>
 */
@Configuration
@EnableConfigurationProperties(GatewaySecurityProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, GatewaySecurityProperties properties) throws Exception {
        http.csrf(csrf -> csrf.disable())
                // CORS traité par CorsConfig, avant la sécurité (les requêtes preflight n'atteignent pas ce filtre)
                .cors(cors -> cors.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterAfter(new IdentityHeadersFilter(), AuthorizationFilter.class);

        if (!properties.enabled()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info",
                                "/actuator/prometheus").permitAll()
                        .requestMatchers("/actuator/**").hasRole(ADMIN)
                        .requestMatchers("/auth/config", "/error").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/ws/**").hasAnyRole(IT_AGENT, ADMIN)
                        // Tableau de bord GraphQL du Reporting Service (US-077) : réservé au service IT
                        .requestMatchers("/graphql", "/graphql/**").hasAnyRole(IT_AGENT, ADMIN)
                        // Un employé déclare lui-même une panne sur un équipement
                        .requestMatchers(HttpMethod.POST, "/api/v1/equipments/*/maintenance-requests").authenticated()
                        // Chacun gère ses notifications et écrit dans le fil de ses interventions :
                        // l'Asset Service vérifie le destinataire et le détenteur de l'équipement (US-068, US-069)
                        .requestMatchers("/api/v1/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/interventions/*/messages").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/**").hasRole(ADMIN)
                        .requestMatchers("/api/v1/**").hasAnyRole(IT_AGENT, ADMIN)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(new StreamAwareBearerTokenResolver())
                        .authenticationEntryPoint(ProblemResponses.unauthorized())
                        .accessDeniedHandler(ProblemResponses.forbidden())
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder(properties))
                                .jwtAuthenticationConverter(new KeycloakJwtConverter())))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(ProblemResponses.unauthorized())
                        .accessDeniedHandler(ProblemResponses.forbidden()));
        return http.build();
    }

    /**
     * Clés lues sur {@code jwk-set-uri} (chargées au premier jeton : la Gateway démarre même si Keycloak
     * ne répond pas encore) ; émetteur, dates de validité et client ({@code azp}) vérifiés.
     */
    static JwtDecoder jwtDecoder(GatewaySecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
        OAuth2TokenValidator<Jwt> issuer = JwtValidators.createDefaultWithIssuer(properties.issuerUri());
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuer, authorizedParty(properties.clientId())));
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> authorizedParty(String clientId) {
        return jwt -> clientId.equals(jwt.getClaimAsString("azp"))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                        "Jeton émis pour un autre client que " + clientId, null));
    }
}
