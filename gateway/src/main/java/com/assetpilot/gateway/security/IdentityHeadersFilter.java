package com.assetpilot.gateway.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Transmet l'identité de l'utilisateur connecté aux services en aval :
 * {@code X-User-Id} (sub), {@code X-User-Name}, {@code X-User-Roles} (séparés par des virgules)
 * et {@code X-Employee-Id} (claim {@code employee_id}, pour un employé).
 * <p>
 * Ces en-têtes ne sont fiables que parce que la Gateway les <b>retire toujours</b> de la requête
 * du client avant d'ajouter les siens : un client ne peut pas se faire passer pour un autre.
 */
public class IdentityHeadersFilter extends OncePerRequestFilter {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_NAME = "X-User-Name";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String EMPLOYEE_ID = "X-Employee-Id";

    private static final Set<String> MANAGED = Set.of(
            USER_ID.toLowerCase(Locale.ROOT), USER_NAME.toLowerCase(Locale.ROOT),
            USER_ROLES.toLowerCase(Locale.ROOT), EMPLOYEE_ID.toLowerCase(Locale.ROOT));

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> identity = new LinkedHashMap<>();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            var jwt = token.getToken();
            identity.put(USER_ID, jwt.getSubject());
            putIfPresent(identity, USER_NAME, jwt.getClaimAsString("preferred_username"));
            identity.put(USER_ROLES, String.join(",", KeycloakJwtConverter.realmRoles(jwt)));
            Object employeeId = jwt.getClaims().get("employee_id");
            putIfPresent(identity, EMPLOYEE_ID, employeeId == null ? null : employeeId.toString());
        }
        chain.doFilter(new IdentityRequest(request, identity), response);
    }

    private static void putIfPresent(Map<String, String> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value);
        }
    }

    /** Requête dont les en-têtes d'identité du client sont remplacés par ceux de la Gateway. */
    private static final class IdentityRequest extends HttpServletRequestWrapper {

        private final Map<String, String> identity;

        IdentityRequest(HttpServletRequest request, Map<String, String> identity) {
            super(request);
            this.identity = identity;
        }

        private static boolean managed(String name) {
            return name != null && MANAGED.contains(name.toLowerCase(Locale.ROOT));
        }

        private String identityValue(String name) {
            return identity.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase(name))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public String getHeader(String name) {
            return managed(name) ? identityValue(name) : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (!managed(name)) {
                return super.getHeaders(name);
            }
            String value = identityValue(name);
            return Collections.enumeration(value == null ? List.of() : List.of(value));
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = Stream.concat(
                    Collections.list(super.getHeaderNames()).stream().filter(n -> !managed(n)),
                    identity.keySet().stream()).toList();
            return Collections.enumeration(names);
        }
    }
}
