package com.assetpilot.warranty;

import com.assetpilot.warranty.model.WarrantyEntity;
import com.assetpilot.warranty.repository.WarrantyRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.LocalDate;

@SpringBootApplication
public class WarrantyApplication {

    public static void main(String[] args) {
        SpringApplication.run(WarrantyApplication.class, args);
    }

    /**
     * Garanties de démonstration, chargées si la base est vide. WAR-1001..WAR-1004 (AST-001..AST-004) sont
     * utilisées par les tests et la collection Postman : ne pas les modifier.
     */
    @Bean
    CommandLineRunner initData(WarrantyRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                repository.save(new WarrantyEntity(
                        "WAR-1001",
                        "AST-001",
                        "DELL-PRO-2024-001",
                        "Dell Technologies Partner Care",
                        LocalDate.now().minusMonths(6),
                        LocalDate.now().plusYears(2),
                        WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PREMIUM,
                        "24/7 4h On-site Support",
                        "Couverture pièces, main d'œuvre et intervention sur site sous 4 heures.",
                        "support-dell@partner.assetpilot.com"
                ));

                repository.save(new WarrantyEntity(
                        "WAR-1002",
                        "AST-002",
                        "HP-CARE-2022-094",
                        "HP Care Services",
                        LocalDate.now().minusYears(3),
                        LocalDate.now().minusMonths(2),
                        WarrantyEntity.WarrantyStatus.EXPIRED,
                        WarrantyEntity.CoverageType.STANDARD,
                        "Next Business Day",
                        "Garantie standard expirée. Renouvellement possible auprès de HP Care.",
                        "support-hp@partner.assetpilot.com"
                ));

                repository.save(new WarrantyEntity(
                        "WAR-1003",
                        "AST-003",
                        "APPLE-ENT-2023-772",
                        "AppleCare Enterprise",
                        LocalDate.now().minusMonths(10),
                        LocalDate.now().plusMonths(14),
                        WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.EXTENDED,
                        "Next Business Day On-site",
                        "Couverture mondiale pièces et main d'œuvre avec remplacement prioritaire.",
                        "applecare-enterprise@partner.assetpilot.com"
                ));

                repository.save(new WarrantyEntity(
                        "WAR-1004",
                        "AST-004",
                        "LEN-VOI-2023-012",
                        "Lenovo Premier Support",
                        LocalDate.now().minusYears(1),
                        LocalDate.now().plusYears(1),
                        WarrantyEntity.WarrantyStatus.VOIDED,
                        WarrantyEntity.CoverageType.PARTS_ONLY,
                        "Standard 5x8 Depot",
                        "Garantie annulée suite à modification non autorisée du matériel.",
                        "premier-lenovo@partner.assetpilot.com"
                ));

                // Reste du parc de la PME tunisienne de démonstration (asset-service DataInitializer) :
                // AST-008, AST-012 et AST-019 expirent dans moins de 30 jours (alertes US-072), AST-011 est expirée,
                // AST-020 et AST-025 n'ont pas de garantie.
                LocalDate today = LocalDate.now();
                repository.save(new WarrantyEntity("WAR-1006", "AST-006", "HPCP-TN-2026-0450", "HP Care Pack — distributeur agréé Tunis",
                        today.minusMonths(4), today.plusYears(3).minusMonths(4), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "Next Business Day On-site",
                        "Pièces et main-d'œuvre sur site, Grand Tunis et Sfax.", "carepack-hp@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1007", "AST-007", "HPCP-TN-2026-0451", "HP Care Pack — distributeur agréé Tunis",
                        today.minusMonths(4), today.plusYears(3).minusMonths(4), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "Next Business Day On-site",
                        "Pièces et main-d'œuvre sur site, Grand Tunis et Sfax.", "carepack-hp@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1008", "AST-008", "DELL-PS-2025-5540", "Dell ProSupport",
                        today.minusMonths(14), today.plusDays(12), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PREMIUM, "ProSupport 4h Mission Critical",
                        "Expire bientôt : renouvellement à prévoir auprès du revendeur.", "prosupport-dell@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1009", "AST-009", "LEN-DEP-2025-E14", "Lenovo Premier Support",
                        today.minusMonths(20), today.plusMonths(4), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PARTS_ONLY, "Depot 5x8",
                        "Pièces uniquement, retour atelier à Tunis.", "premier-lenovo@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1010", "AST-010", "ASUS-BC-2026-B15", "Asus Business Care",
                        today.minusMonths(9), today.plusMonths(27), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.EXTENDED, "Next Business Day",
                        "Extension 3 ans, batterie couverte 1 an.", "businesscare-asus@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1011", "AST-011", "DELL-BS-2024-7010", "Dell Basic Support",
                        today.minusYears(2), today.minusMonths(1), WarrantyEntity.WarrantyStatus.EXPIRED,
                        WarrantyEntity.CoverageType.STANDARD, "Next Business Day",
                        "Garantie constructeur échue le mois dernier.", "support-dell@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1012", "AST-012", "HPCP-TN-2023-M404", "HP Care Pack — distributeur agréé Tunis",
                        today.minusYears(3), today.plusDays(25), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.LABOR_ONLY, "Next Business Day On-site",
                        "Main-d'œuvre uniquement, consommables exclus.", "carepack-hp@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1013", "AST-013", "EPS-CP-2026-6290", "Epson CoverPlus",
                        today.minusMonths(11), today.plusMonths(25), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "Retour atelier 5 jours",
                        "Tête d'impression couverte.", "coverplus-epson@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1014", "AST-014", "DELL-AE-2026-P2423", "Dell Advanced Exchange",
                        today.minusMonths(6), today.plusMonths(30), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "Échange anticipé J+1",
                        "Garantie zéro pixel défectueux.", "support-dell@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1015", "AST-015", "SAM-STD-2025-S27", "Samsung Business Services",
                        today.minusMonths(18), today.plusMonths(6), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "Retour atelier 10 jours",
                        "Garantie constructeur standard.", "business-samsung@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1016", "AST-016", "DELL-PSP-2024-R650", "Dell ProSupport Plus",
                        today.minusYears(2), today.plusYears(3), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PREMIUM, "24/7 4h On-site Mission Critical",
                        "Intervention sur site sous 4 h, disques conservés par le client.", "prosupport-dell@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1017", "AST-017", "SYN-EW-2025-1221", "Synology Extended Warranty",
                        today.minusMonths(16), today.plusMonths(44), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.EXTENDED, "Retour atelier 5 jours",
                        "Extension 5 ans, disques exclus.", "ew-synology@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1018", "AST-018", "FTN-FC-2025-60F", "FortiCare Premium",
                        today.minusMonths(13), today.plusMonths(23), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PREMIUM, "24/7 support + RMA J+1",
                        "Mises à jour FortiGuard et remplacement matériel.", "forticare@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1019", "AST-019", "CSC-SNT-2023-C1000", "Cisco Smart Net Total Care",
                        today.minusYears(3), today.plusDays(18), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.STANDARD, "8x5xNBD",
                        "Contrat à renouveler avant échéance.", "smartnet-cisco@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1021", "AST-021", "SAM-CP-2026-A55", "Samsung Care+ Business",
                        today.minusMonths(3), today.plusMonths(21), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.EXTENDED, "Échange sous 48 h",
                        "Casse et oxydation couvertes.", "business-samsung@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1022", "AST-022", "SAM-CP-2026-A35", "Samsung Care+ Business",
                        today.minusMonths(5), today.plusMonths(19), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.EXTENDED, "Échange sous 48 h",
                        "Casse et oxydation couvertes.", "business-samsung@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1023", "AST-023", "HW-CARE-2026-MP11", "Huawei Care",
                        today.minusMonths(8), today.plusMonths(16), WarrantyEntity.WarrantyStatus.PENDING,
                        WarrantyEntity.CoverageType.STANDARD, "Retour atelier 7 jours",
                        "Activation en attente de la facture du revendeur.", "care-huawei@partner.assetpilot.com"));
                repository.save(new WarrantyEntity("WAR-1024", "AST-024", "APC-SP-2024-1500", "APC Service Pack",
                        today.minusYears(2), today.plusYears(1), WarrantyEntity.WarrantyStatus.ACTIVE,
                        WarrantyEntity.CoverageType.PARTS_ONLY, "Échange batterie J+2",
                        "Batteries remplacées une fois pendant le contrat.", "servicepack-apc@partner.assetpilot.com"));
            }
        };
    }
}
