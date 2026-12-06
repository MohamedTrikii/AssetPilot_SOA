package com.assetpilot.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Audit Service (US-076) : journal d'audit infalsifiable alimenté par tous les événements métier.
 * <ul>
 *   <li>RabbitMQ : consomme {@code assetpilot.events} avec la clé {@code #}</li>
 *   <li>Event Store : PostgreSQL en ajout seul (trigger) et chaîne de hachage SHA-256</li>
 *   <li>gRPC : QueryAuditTrail, ReplayEvents (streaming), VerifyChain</li>
 *   <li>SOAP : ExportAuditTrail, réponse signée WS-Security</li>
 * </ul>
 */
@SpringBootApplication
public class AuditApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditApplication.class, args);
    }
}
