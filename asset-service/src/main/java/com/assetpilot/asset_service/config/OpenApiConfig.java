package com.assetpilot.asset_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    private static final String ERROR_TIMESTAMP = "2026-11-25T00:00:00Z";

    @Bean
    public OpenAPI assetPilotOpenApi(@Value("${assetpilot.gateway-url:http://localhost:8083}") String gatewayUrl,
                                     @Value("${assetpilot.asset-service-url:http://localhost:8081}") String assetServiceUrl) {
        return new OpenAPI()
                .info(new Info()
                        .title("AssetPilot — Asset Service API")
                        .version("v1")
                        .description("""
                                Gestion du parc informatique : équipements, employés et affectations.
                                Les endpoints de garantie et de maintenance appellent le Warranty Service (SOAP)
                                et le Maintenance Service (gRPC).""")
                        .contact(new Contact().name("Équipe AssetPilot — 3 GLID G1")))
                .servers(List.of(
                        new Server().url(gatewayUrl).description("Via l'API Gateway"),
                        new Server().url(assetServiceUrl).description("Asset Service en direct")));
    }

    @Bean
    public OpenApiCustomizer problemResponseExamples() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) -> pathItem.readOperationsMap()
                    .forEach((method, operation) -> {
                        addProblemExample(path, method.name(), operation.getSummary(), operation.getResponses(), "400");
                        addProblemExample(path, method.name(), operation.getSummary(), operation.getResponses(), "500");
                    }));
        };
    }

    private static void addProblemExample(String path, String method, String summary,
                                          io.swagger.v3.oas.models.responses.ApiResponses responses,
                                          String statusCode) {
        ApiResponse response = responses.get(statusCode);
        if (response == null || response.getContent() == null) {
            return;
        }
        Content content = response.getContent();
        MediaType problemContent = content.get("application/problem+json");
        if (problemContent == null) {
            return;
        }

        String operationName = summary == null ? method + " " + path : summary;
        String description = response.getDescription() == null ? "Erreur documentée" : response.getDescription();
        boolean badRequest = "400".equals(statusCode);
        String title = badRequest ? errorTitle(description) : "Erreur interne";
        String detail = badRequest
                ? "Requête invalide pendant « " + operationName + " » : " + description + "."
                : "Une erreur inattendue est survenue pendant « " + operationName + " ».";

        problemContent.addExamples("Exemple " + statusCode, new Example()
                .summary(title)
                .value(Map.of(
                        "type", "about:blank",
                        "title", title,
                        "status", Integer.parseInt(statusCode),
                        "detail", detail,
                        "instance", exampleInstance(path),
                        "timestamp", ERROR_TIMESTAMP)));
    }

    private static String errorTitle(String description) {
        String normalized = description.toLowerCase();
        if (normalized.contains("if-match")) {
            return "If-Match invalide";
        }
        if (normalized.contains("filtre") || normalized.contains("identifiant")) {
            return "Paramètre invalide";
        }
        return "Données invalides";
    }

    private static String exampleInstance(String path) {
        return path.replace("{requestId}", "17")
                .replace("{interventionId}", "8")
                .replace("{id}", "42");
    }
}
