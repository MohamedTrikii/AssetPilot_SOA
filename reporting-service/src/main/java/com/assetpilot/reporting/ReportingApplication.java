package com.assetpilot.reporting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Reporting Service (US-077) : côté lecture (CQRS) d'AssetPilot.
 * <ul>
 *   <li>Projections mises à jour en continu depuis RabbitMQ (assetpilot.events)</li>
 *   <li>Reconstruction complète en rejouant le journal d'audit (gRPC Audit.ReplayEvents)</li>
 *   <li>API GraphQL /graphql : le client choisit les champs du tableau de bord</li>
 * </ul>
 */
@SpringBootApplication
public class ReportingApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReportingApplication.class, args);
    }
}
