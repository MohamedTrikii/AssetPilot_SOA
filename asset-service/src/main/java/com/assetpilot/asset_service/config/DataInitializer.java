package com.assetpilot.asset_service.config;

import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.AssignmentDtos.AssignmentRequest;
import com.assetpilot.asset_service.dto.AssignmentDtos.ReturnAssignmentRequest;
import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeRequest;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionState;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceTicket;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import com.assetpilot.asset_service.service.AssignmentService;
import com.assetpilot.asset_service.service.EmployeeService;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * Jeu de données de démonstration : le parc d'une PME tunisienne (fictive) avec son siège aux Berges du
 * Lac 2 (Tunis), une agence à Sfax, une agence à Sousse et un dépôt à Radès. Chargé uniquement sur une base
 * vide (premier {@code docker compose up}, ou après {@code docker compose down -v}).
 *
 * <p>Contrat avec les autres jeux de données, à garder :</p>
 * <ul>
 *   <li>AST-001..AST-005 ont les identifiants 1..5 et les garanties pré-chargées du Warranty Service
 *       (AST-001 active, AST-002 expirée, AST-003 active, AST-004 annulée, AST-005 sans garantie :
 *       SOAP Fault WARRANTY_NOT_FOUND) : la collection Postman/Newman s'appuie dessus ;</li>
 *   <li>l'employé n° 1 est le compte {@code demo} du realm Keycloak (portail employé) ; les employés 2..5
 *       sont les membres de l'équipe, administrateurs dans Keycloak.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "assetpilot.seed-data", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final EquipmentRepository equipmentRepository;
    private final EquipmentService equipmentService;
    private final EmployeeService employeeService;
    private final AssignmentService assignmentService;
    private final ObjectProvider<MaintenanceOrchestrationService> maintenance;
    private final boolean seedTickets;

    private final Map<String, Long> equipments = new HashMap<>();
    private final Map<String, Long> employees = new HashMap<>();

    public DataInitializer(EquipmentRepository equipmentRepository, EquipmentService equipmentService,
                           EmployeeService employeeService, AssignmentService assignmentService,
                           ObjectProvider<MaintenanceOrchestrationService> maintenance,
                           @Value("${assetpilot.seed-maintenance-tickets:false}") boolean seedTickets) {
        this.equipmentRepository = equipmentRepository;
        this.equipmentService = equipmentService;
        this.employeeService = employeeService;
        this.assignmentService = assignmentService;
        this.maintenance = maintenance;
        this.seedTickets = seedTickets;
    }

    @Override
    public void run(String... args) {
        if (equipmentRepository.count() > 0) {
            return;
        }
        seedEquipments();
        seedEmployees();
        seedAssignments();
        log.info("Jeu de données de démonstration chargé ({} équipements, {} employés)", equipments.size(), employees.size());
        if (seedTickets) {
            seedMaintenanceTickets();
        }
    }

    private void seedEquipments() {
        LocalDate today = LocalDate.now(TUNIS);
        // Garanties pré-chargées dans le Warranty Service (voir WarrantyApplication#initData)
        equipment("AST-001", "Laptop Dell Latitude 7440", EquipmentType.LAPTOP, "Dell", "Latitude 7440", "5CG4211TN1", today.minusMonths(6));
        equipment("AST-002", "PC HP EliteDesk 800 G6 — accueil Lac 2", EquipmentType.DESKTOP, "HP", "EliteDesk 800 G6", "CZC1037TN2", today.minusYears(3));
        equipment("AST-003", "MacBook Pro 14 M3 — Marketing", EquipmentType.LAPTOP, "Apple", "MacBook Pro M3", "C02FK3TN03", today.minusMonths(10));
        equipment("AST-004", "Lenovo ThinkPad T14 Gen 4", EquipmentType.LAPTOP, "Lenovo", "ThinkPad T14 Gen 4", "PF4TN0T14", today.minusYears(1));
        equipment("AST-005", "Imprimante Canon i-SENSYS MF455dw — Agence Sousse", EquipmentType.PRINTER, "Canon", "i-SENSYS MF455dw", "VSB12455TN", today.minusYears(2));
        // Parc courant
        equipment("AST-006", "Laptop HP ProBook 450 G10", EquipmentType.LAPTOP, "HP", "ProBook 450 G10", "5CD3450TN6", today.minusMonths(4));
        equipment("AST-007", "Laptop HP ProBook 450 G10", EquipmentType.LAPTOP, "HP", "ProBook 450 G10", "5CD3450TN7", today.minusMonths(4));
        equipment("AST-008", "Laptop Dell Latitude 5540", EquipmentType.LAPTOP, "Dell", "Latitude 5540", "8HZ5540TN8", today.minusMonths(14));
        equipment("AST-009", "Laptop Lenovo ThinkPad E14 Gen 5", EquipmentType.LAPTOP, "Lenovo", "ThinkPad E14 Gen 5", "PW0E14TN9", today.minusMonths(20));
        equipment("AST-010", "Laptop Asus ExpertBook B1", EquipmentType.LAPTOP, "Asus", "ExpertBook B1502", "N7NB15TN10", today.minusMonths(9));
        equipment("AST-011", "PC Dell OptiPlex 7010 — comptabilité Sfax", EquipmentType.DESKTOP, "Dell", "OptiPlex 7010", "OPX7010TN11", today.minusYears(2));
        equipment("AST-012", "Imprimante HP LaserJet Pro M404dn — Agence Sfax", EquipmentType.PRINTER, "HP", "LaserJet Pro M404dn", "PHB404TN12", today.minusYears(3));
        equipment("AST-013", "Multifonction Epson EcoTank L6290 — Dépôt Radès", EquipmentType.PRINTER, "Epson", "EcoTank L6290", "X8Q6290TN13", today.minusMonths(11));
        equipment("AST-014", "Écran Dell P2423 24\"", EquipmentType.MONITOR, "Dell", "P2423", "CN0P24TN14", today.minusMonths(6));
        equipment("AST-015", "Écran Samsung S27C 27\"", EquipmentType.MONITOR, "Samsung", "LS27C390", "HNMS27TN15", today.minusMonths(18));
        equipment("AST-016", "Serveur Dell PowerEdge R650 — salle serveurs Lac 2", EquipmentType.SERVER, "Dell", "PowerEdge R650", "SVC650TN16", today.minusYears(2));
        equipment("AST-017", "Serveur NAS Synology RS1221+ — sauvegardes", EquipmentType.SERVER, "Synology", "RackStation RS1221+", "2190RSTN17", today.minusMonths(16));
        equipment("AST-018", "Pare-feu Fortinet FortiGate 60F — siège", EquipmentType.NETWORK, "Fortinet", "FortiGate 60F", "FGT60FTN18", today.minusMonths(13));
        equipment("AST-019", "Commutateur Cisco Catalyst 1000-24P", EquipmentType.NETWORK, "Cisco", "C1000-24P-4G-L", "FOC24TN19", today.minusYears(3));
        equipment("AST-020", "Borne Wi-Fi Ubiquiti UniFi U6 Pro — Agence Sfax", EquipmentType.NETWORK, "Ubiquiti", "UniFi U6 Pro", "UBU6PTN20", today.minusMonths(7));
        equipment("AST-021", "Smartphone Samsung Galaxy A55", EquipmentType.PHONE, "Samsung", "Galaxy A55 5G", "R58A55TN21", today.minusMonths(3));
        equipment("AST-022", "Smartphone Samsung Galaxy A35", EquipmentType.PHONE, "Samsung", "Galaxy A35 5G", "R58A35TN22", today.minusMonths(5));
        equipment("AST-023", "Tablette Huawei MatePad 11.5", EquipmentType.TABLET, "Huawei", "MatePad 11.5", "HWMP11TN23", today.minusMonths(8));
        equipment("AST-024", "Onduleur APC Smart-UPS 1500 — salle serveurs", EquipmentType.OTHER, "APC", "SMT1500RMI2U", "AS1500TN24", today.minusYears(2));
        equipment("AST-025", "Vidéoprojecteur Epson EB-W51 — salle de réunion", EquipmentType.OTHER, "Epson", "EB-W51", "EBW51TN25", today.minusYears(1));
    }

    private void seedEmployees() {
        // N° 1 : compte « demo » du realm Keycloak (rôle EMPLOYEE, attribut employee_id = 1)
        employee("demo", "Salma", "Ben Ammar", "demo@assetpilot.tn", "Commercial — Siège Lac 2", "Chargée de clientèle (compte de démonstration)");
        // N° 2 à 5 : l'équipe projet, administrateurs du parc
        employee("mohamed", "Mohamed", "Triki", "mohamed.triki@assetpilot.tn", "Direction des systèmes d'information", "Responsable infrastructure et maintenance");
        employee("omar", "Omar", "Ezzeddine", "omar.ezzeddine@assetpilot.tn", "Direction des systèmes d'information", "Ingénieur réseaux et sécurité");
        employee("ibrahim", "Ibrahim", "Ben Abdallah", "ibrahim.benabdallah@assetpilot.tn", "Direction des systèmes d'information", "Responsable contrats fournisseurs et garanties");
        employee("yessine", "Yessine", "Koubaa", "yessine.koubaa@assetpilot.tn", "Direction des systèmes d'information", "Gestionnaire du parc informatique");
        // Collaborateurs
        employee("hichem", "Hichem", "Jaziri", "hichem.jaziri@assetpilot.tn", "Direction générale — Siège Lac 2", "Directeur général");
        employee("rania", "Rania", "Trabelsi", "rania.trabelsi@assetpilot.tn", "Finance — Agence Sfax", "Comptable");
        employee("sarra", "Sarra", "Ben Salah", "sarra.bensalah@assetpilot.tn", "Finance — Siège Lac 2", "Responsable financière");
        employee("youssef", "Youssef", "Mansour", "youssef.mansour@assetpilot.tn", "Ressources humaines — Siège Lac 2", "Chargé RH");
        employee("nour", "Nour El Houda", "Chaabane", "nourelhouda.chaabane@assetpilot.tn", "Marketing — Siège Lac 2", "Responsable marketing digital");
        employee("karim", "Karim", "Ayari", "karim.ayari@assetpilot.tn", "Commercial — Agence Sousse", "Chef d'agence");
        employee("ines", "Ines", "Hammami", "ines.hammami@assetpilot.tn", "Juridique — Siège Lac 2", "Juriste d'entreprise");
        employee("wassim", "Wassim", "Bouazizi", "wassim.bouazizi@assetpilot.tn", "Logistique — Dépôt Radès", "Responsable logistique");
        employee("mariem", "Mariem", "Jlassi", "mariem.jlassi@assetpilot.tn", "Finance — Agence Sfax", "Assistante comptable");
        employee("bilel", "Bilel", "Khelifi", "bilel.khelifi@assetpilot.tn", "Commercial — Agence Sfax", "Commercial terrain");
    }

    private void seedAssignments() {
        LocalDate today = LocalDate.now(TUNIS);
        // AST-002..AST-005 restent disponibles : la collection Postman y déclare des pannes et attend AVAILABLE ensuite
        assign("AST-001", "demo", today.minusMonths(5), "Poste de travail principal");
        assign("AST-006", "rania", today.minusMonths(3), "Arrivée à l'agence de Sfax");
        assign("AST-007", "bilel", today.minusMonths(3), "Tournées clients Sfax et Gabès");
        assign("AST-008", "sarra", today.minusMonths(13), "Clôture des comptes");
        assign("AST-009", "youssef", today.minusMonths(19), "Poste RH");
        assign("AST-010", "karim", today.minusMonths(8), "Agence Sousse");
        assign("AST-011", "mariem", today.minusYears(1), "Poste fixe comptabilité Sfax");
        assign("AST-014", "mohamed", today.minusMonths(6), "Double écran DSI");
        assign("AST-015", "omar", today.minusMonths(17), "Supervision réseau");
        assign("AST-021", "hichem", today.minusMonths(3), "Ligne professionnelle");
        assign("AST-022", "wassim", today.minusMonths(4), "Coordination des livraisons");
        assign("AST-023", "nour", today.minusMonths(7), "Présentations clients");
        // Historique : le vidéoprojecteur a d'abord servi à l'agence de Sousse, puis a été restitué
        Long previous = assign("AST-025", "karim", today.minusMonths(10), "Salon de l'emploi Sousse");
        assignmentService.returnEquipment(previous, new ReturnAssignmentRequest(today.minusMonths(9), "Restitué après le salon"));
    }

    /**
     * Quelques tickets réels (Asset → Warranty SOAP → Maintenance gRPC → RabbitMQ) pour que les tableaux de bord,
     * le journal d'audit et les notifications ne démarrent pas vides. Activé en Docker (SEED_MAINTENANCE_TICKETS=true),
     * désactivé par défaut (tests). Un service indisponible n'empêche pas le démarrage.
     */
    private void seedMaintenanceTickets() {
        MaintenanceOrchestrationService service = maintenance.getIfAvailable();
        if (service == null) {
            return;
        }
        Instant tomorrow9h = LocalDate.now(TUNIS).plusDays(1).atTime(LocalTime.of(9, 0)).atZone(TUNIS).toInstant();
        Instant tomorrow14h = LocalDate.now(TUNIS).plusDays(1).atTime(LocalTime.of(14, 0)).atZone(TUNIS).toInstant();
        try {
            // Panne résolue : batterie gonflée, intervention planifiée, démarrée puis terminée
            MaintenanceTicket battery = service.openMaintenance(equipments.get("AST-009"),
                    new CreateMaintenanceRequest("Batterie gonflée, le capot ne ferme plus", tomorrow9h), "employee:" + employees.get("youssef"));
            service.updateInterventionStatus(battery.intervention().id(), InterventionState.IN_PROGRESS);
            service.updateInterventionStatus(battery.intervention().id(), InterventionState.COMPLETED);
            // Panne planifiée : imprimante de l'agence de Sfax
            service.openMaintenance(equipments.get("AST-012"),
                    new CreateMaintenanceRequest("Bourrage papier récurrent sur le bac 2 après la coupure d'électricité", tomorrow9h), null);
            // Intervention en cours : écran qui clignote
            MaintenanceTicket screen = service.openMaintenance(equipments.get("AST-015"),
                    new CreateMaintenanceRequest("L'écran clignote puis s'éteint au bout de quelques minutes", tomorrow14h), "employee:" + employees.get("omar"));
            service.updateInterventionStatus(screen.intervention().id(), InterventionState.IN_PROGRESS);
            // Demande ouverte, pas encore prise en charge
            service.openMaintenance(equipments.get("AST-020"),
                    new CreateMaintenanceRequest("La borne Wi-Fi redémarre en boucle, plus de réseau à l'agence de Sfax", null), null);
            log.info("Tickets de maintenance de démonstration créés (1 terminé, 1 planifié, 1 en cours, 1 ouvert)");
        } catch (RuntimeException e) {
            log.warn("Tickets de maintenance de démonstration non créés : {}", e.getMessage());
        }
    }

    private void equipment(String tag, String name, EquipmentType type, String brand, String model, String serial, LocalDate purchased) {
        equipments.put(tag, equipmentService.create(new EquipmentRequest(tag, name, type, brand, model, serial, purchased, null)).getId());
    }

    private void employee(String key, String firstName, String lastName, String email, String department, String jobTitle) {
        employees.put(key, employeeService.create(new EmployeeRequest(firstName, lastName, email, department, jobTitle)).getId());
    }

    private Long assign(String tag, String employee, LocalDate at, String notes) {
        return assignmentService.create(new AssignmentRequest(equipments.get(tag), employees.get(employee), at, notes)).getId();
    }
}
