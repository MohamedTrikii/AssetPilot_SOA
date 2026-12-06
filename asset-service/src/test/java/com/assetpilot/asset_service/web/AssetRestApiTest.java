package com.assetpilot.asset_service.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.util.Yaml;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration de l'API REST (CRUD, validation, règles métier, OpenAPI).
 */
@SpringBootTest(properties = {
        "assetpilot.seed-data=false",
        // Base H2 dédiée : le jeu de démo chargé par les autres contextes de test ne doit pas fausser les classements
        "spring.datasource.url=jdbc:h2:mem:asset-rest-api-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureMockMvc
@DirtiesContext
class AssetRestApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private static final String LAPTOP = """
            {"assetTag":"%s","name":"Laptop test","type":"LAPTOP","brand":"Dell","model":"X",
             "serialNumber":"%s","purchaseDate":"2025-01-10"}
            """;

    private long createEquipment(String tag, String serial) throws Exception {
        return createEquipment(tag, serial, "LAPTOP", "2025-01-10", null);
    }

    private long createEquipment(String tag, String serial, String type, String purchaseDate, String status)
            throws Exception {
        String purchaseDateField = purchaseDate == null ? "" : ",\"purchaseDate\":\"" + purchaseDate + "\"";
        String statusField = status == null ? "" : ",\"status\":\"" + status + "\"";
        String request = """
                {"assetTag":"%s","name":"Equipment test","type":"%s","brand":"Test","model":"Model",
                 "serialNumber":"%s"%s%s}
                """.formatted(tag, type, serial, purchaseDateField, statusField);
        MvcResult created = mvc.perform(post("/api/v1/equipments").contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn();
        String body = created.getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
        assertThat(created.getResponse().getHeader(HttpHeaders.ETAG))
                .matches("\"equipment-" + id + "-v\\d+\"");
        return id;
    }

    private long createEmployee(String email) throws Exception {
        return createEmployee(email, "Test", "User");
    }

    private long createEmployee(String email, String firstName, String lastName) throws Exception {
        String body = mvc.perform(post("/api/v1/employees").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s","email":"%s","department":"IT"}
                                """.formatted(firstName, lastName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    private long createAssignment(long equipmentId, long employeeId, String assignedAt, String notes) throws Exception {
        String body = mvc.perform(post("/api/v1/assignments").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":%d,"employeeId":%d,"assignedAt":"%s","notes":"%s"}
                                """.formatted(equipmentId, employeeId, assignedAt, notes)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    @DisplayName("CRUD équipement + unicité assetTag (409) + 404")
    void equipmentCrud() throws Exception {
        long id = createEquipment("T-100", "SN-T-100");

        MvcResult initialRead = mvc.perform(get("/api/v1/equipments/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assetTag").value("T-100"))
                .andReturn();
        String initialEtag = initialRead.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(initialEtag).matches("\"equipment-" + id + "-v\\d+\"");

        mvc.perform(post("/api/v1/equipments").contentType(MediaType.APPLICATION_JSON)
                        .content(LAPTOP.formatted("T-100", "SN-OTHER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Règle métier non respectée"));

        MvcResult updated = mvc.perform(put("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, initialEtag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LAPTOP.formatted("T-100", "SN-T-100").replace("Laptop test", "Laptop renommé")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop renommé"))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn();
        String updatedEtag = updated.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(updatedEtag).matches("\"equipment-" + id + "-v\\d+\"");
        assertThat(updatedEtag).isNotEqualTo(initialEtag);

        mvc.perform(put("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, initialEtag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LAPTOP.formatted("T-100", "SN-T-100").replace("Laptop test", "Stale update")))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(get("/api/v1/equipments/{id}", id))
                .andExpect(jsonPath("$.name").value("Laptop renommé"));

        mvc.perform(delete("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, initialEtag))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(delete("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, updatedEtag))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/equipments/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Recommandations : filtre et classement bornés en base, dates inconnues en dernier, sans écriture")
    void equipmentRecommendationsAreOrderedAndReadOnly() throws Exception {
        long assignedOldest = createEquipment("REC-ASSIGNED", "SN-REC-ASSIGNED", "NETWORK", "2020-01-01", null);
        long oldest = createEquipment("REC-OLD", "SN-REC-OLD", "NETWORK", "2021-01-01", null);
        long tieFirstById = createEquipment("REC-TIE-Z", "SN-REC-TIE-Z", "NETWORK", "2022-01-01", null);
        long tieSecondById = createEquipment("REC-TIE-A", "SN-REC-TIE-A", "NETWORK", "2022-01-01", null);
        long newest = createEquipment("REC-NEW", "SN-REC-NEW", "NETWORK", "2023-01-01", null);
        long unknownDate = createEquipment("REC-UNKNOWN", "SN-REC-UNKNOWN", "NETWORK", null, null);
        createEquipment("REC-DESKTOP", "SN-REC-DESKTOP", "DESKTOP", "2019-01-01", null);
        createEquipment("REC-RETIRED", "SN-REC-RETIRED", "NETWORK", "2018-01-01", "RETIRED");
        long employeeId = createEmployee("recommendations@example.test");
        createAssignment(assignedOldest, employeeId, "2026-11-20", "Already assigned");
        String oldestEtag = mvc.perform(get("/api/v1/equipments/{id}", oldest))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        int assignmentCountBefore = objectMapper.readTree(mvc.perform(get("/api/v1/assignments"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsByteArray())
                .size();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mvc.perform(get("/api/v1/equipments/recommendations")
                        .param("type", "NETWORK")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestedType").value("NETWORK"))
                .andExpect(jsonPath("$.limit").value(5))
                .andExpect(jsonPath("$.recommendations", hasSize(5)))
                .andExpect(jsonPath("$.recommendations[0].rank").value(1))
                .andExpect(jsonPath("$.recommendations[0].equipment.id").value(oldest))
                .andExpect(jsonPath("$.recommendations[1].equipment.id").value(tieFirstById))
                .andExpect(jsonPath("$.recommendations[2].equipment.id").value(tieSecondById))
                .andExpect(jsonPath("$.recommendations[3].equipment.id").value(newest))
                .andExpect(jsonPath("$.recommendations[4].equipment.id").value(unknownDate))
                .andExpect(jsonPath("$.recommendations[4].equipment.purchaseDate").value(nullValue()))
                .andExpect(jsonPath("$.recommendations[4].reasons[2].code").value("PURCHASE_DATE_UNKNOWN"));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);

        mvc.perform(get("/api/v1/equipments/{id}", oldest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(header().string(HttpHeaders.ETAG, oldestEtag));
        mvc.perform(get("/api/v1/equipments/{id}", assignedOldest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));
        mvc.perform(get("/api/v1/assignments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(assignmentCountBefore)));
    }

    @Test
    @DisplayName("PUT et DELETE exigent If-Match et appliquent une comparaison forte")
    void equipmentWritePreconditions() throws Exception {
        long id = createEquipment("T-COND", "SN-COND");
        String currentEtag = mvc.perform(get("/api/v1/equipments/{id}", id))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        String request = LAPTOP.formatted("T-COND", "SN-COND").replace("Laptop test", "Conditional update");

        mvc.perform(put("/api/v1/equipments/{id}", id).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().is(428));
        mvc.perform(delete("/api/v1/equipments/{id}", id))
                .andExpect(status().is(428));

        mvc.perform(put("/api/v1/equipments/{id}", id).header(HttpHeaders.IF_MATCH, "not-an-etag")
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/equipments/{id}", id).header(HttpHeaders.IF_MATCH, "*, " + currentEtag)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/equipments/{id}", id).header(HttpHeaders.IF_MATCH, "W/" + currentEtag)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(put("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, "\"equipment-" + id + "-v999\"")
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isPreconditionFailed());

        String listedTags = "\"equipment-" + id + "-v999\", " + currentEtag;
        MvcResult listUpdate = mvc.perform(put("/api/v1/equipments/{id}", id)
                        .header(HttpHeaders.IF_MATCH, listedTags)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn();
        String listUpdateEtag = listUpdate.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(listUpdateEtag).isNotEqualTo(currentEtag);

        mvc.perform(put("/api/v1/equipments/{id}", id).header(HttpHeaders.IF_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request.replace("Conditional update", "Wildcard update")))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG));
        mvc.perform(delete("/api/v1/equipments/{id}", id).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Validation : 400 avec le détail des champs invalides")
    void validationErrors() throws Exception {
        mvc.perform(post("/api/v1/employees").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"lastName\":\"X\",\"email\":\"pas-un-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists());

        mvc.perform(post("/api/v1/equipments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":\"A\",\"name\":\"n\",\"type\":\"TOASTER\",\"serialNumber\":\"s\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Affectation : équipement ASSIGNED puis AVAILABLE après restitution")
    void assignmentLifecycle() throws Exception {
        long equipmentId = createEquipment("T-200", "SN-T-200");
        long employeeId = createEmployee("assign@test.tn");
        String etagBeforeAssignment = mvc.perform(get("/api/v1/equipments/{id}", equipmentId))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        String body = mvc.perform(post("/api/v1/assignments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":%d,\"employeeId\":%d}".formatted(equipmentId, employeeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.assetTag").value("T-200"))
                .andReturn().getResponse().getContentAsString();
        long assignmentId = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(get("/api/v1/equipments/{id}", equipmentId)).andExpect(jsonPath("$.status").value("ASSIGNED"));
        mvc.perform(put("/api/v1/equipments/{id}", equipmentId)
                        .header(HttpHeaders.IF_MATCH, etagBeforeAssignment)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LAPTOP.formatted("T-200", "SN-T-200")))
                .andExpect(status().isPreconditionFailed());

        // Un équipement déjà affecté ne peut pas l'être une seconde fois
        mvc.perform(post("/api/v1/assignments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":%d,\"employeeId\":%d}".formatted(equipmentId, employeeId)))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/v1/assignments").param("employeeId", String.valueOf(employeeId)))
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(patch("/api/v1/assignments/{id}/return", assignmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"));
        mvc.perform(get("/api/v1/equipments/{id}", equipmentId)).andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("Historique vide pour un équipement sans affectation ou un identifiant inconnu")
    void assignmentHistoryIsEmptyWhenNoAssignmentExists() throws Exception {
        long equipmentId = createEquipment("H-EMPTY", "SN-H-EMPTY");

        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(equipmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/assignments").param("equipmentId", "99999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("Historique par équipement : restitution, réaffectation, filtres, tri et suppression")
    void assignmentHistoryLifecycleAndFetchPlan() throws Exception {
        long equipmentId = createEquipment("H-CYCLE", "SN-H-CYCLE");
        long employeeAId = createEmployee("history-a@test.tn", "Alice", "A");
        long employeeBId = createEmployee("history-b@test.tn", "Bilal", "B");
        LocalDate today = LocalDate.now();
        long firstAssignmentId = createAssignment(equipmentId, employeeAId, today.minusDays(5).toString(), "Poste A");

        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(equipmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(firstAssignmentId))
                .andExpect(jsonPath("$[0].equipmentId").value(equipmentId))
                .andExpect(jsonPath("$[0].assetTag").value("H-CYCLE"))
                .andExpect(jsonPath("$[0].employeeId").value(employeeAId))
                .andExpect(jsonPath("$[0].employeeName").value("Alice A"))
                .andExpect(jsonPath("$[0].assignedAt").value(today.minusDays(5).toString()))
                .andExpect(jsonPath("$[0].returnedAt").value(nullValue()))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].notes").value("Poste A"));

        mvc.perform(patch("/api/v1/assignments/{id}/return", firstAssignmentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnedAt\":\"" + today.minusDays(1) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"));

        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(equipmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(firstAssignmentId))
                .andExpect(jsonPath("$[0].status").value("RETURNED"))
                .andExpect(jsonPath("$[0].returnedAt").value(today.minusDays(1).toString()))
                .andExpect(jsonPath("$[0].notes").value("Poste A"));

        long secondAssignmentId = createAssignment(equipmentId, employeeBId, today.toString(), "Poste B");

        mvc.perform(get("/api/v1/assignments")
                        .param("equipmentId", String.valueOf(equipmentId))
                        .param("employeeId", String.valueOf(employeeBId))
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(secondAssignmentId));
        mvc.perform(get("/api/v1/assignments")
                        .param("equipmentId", String.valueOf(equipmentId))
                        .param("employeeId", String.valueOf(employeeAId))
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/assignments")
                        .param("equipmentId", String.valueOf(equipmentId))
                        .param("status", "RETURNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(firstAssignmentId));

        SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics statistics = sessionFactory.getStatistics();
        statistics.clear();
        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(equipmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(firstAssignmentId))
                .andExpect(jsonPath("$[0].employeeId").value(employeeAId))
                .andExpect(jsonPath("$[0].status").value("RETURNED"))
                .andExpect(jsonPath("$[1].id").value(secondAssignmentId))
                .andExpect(jsonPath("$[1].employeeId").value(employeeBId))
                .andExpect(jsonPath("$[1].status").value("ACTIVE"));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);

        mvc.perform(delete("/api/v1/assignments/{id}", firstAssignmentId))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(equipmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(secondAssignmentId));
        mvc.perform(get("/api/v1/assignments/{id}", firstAssignmentId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Documentation JSON et YAML sont valides et sémantiquement équivalents")
    void openApiJsonAndYamlAreEquivalent() throws Exception {
        byte[] jsonBytes = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        byte[] yamlBytes = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String yaml = new String(yamlBytes, StandardCharsets.UTF_8);

        JsonNode jsonDocument = objectMapper.readTree(new String(jsonBytes, StandardCharsets.UTF_8));
        JsonNode yamlDocument = Yaml.mapper().readTree(yaml);
        assertThat(jsonDocument.path("info").path("title").asText())
                .isEqualTo("AssetPilot — Asset Service API");
        assertThat(jsonDocument.path("paths").has("/api/v1/equipments")).isTrue();
        assertThat(jsonDocument.path("paths").has("/api/v1/equipments/{id}/maintenance-requests")).isTrue();
        assertThat(jsonDocument.path("servers").get(0).path("url").asText())
                .isEqualTo("http://localhost:8083");
        assertThat(jsonDocument.path("servers").get(1).path("url").asText())
                .isEqualTo("http://localhost:8081");
        assertThat(yamlDocument).isEqualTo(jsonDocument);

        JsonNode exportJson = objectMapper.readTree(Files.readString(
                Path.of("..", "docs", "openapi", "openapi.json"), StandardCharsets.UTF_8));
        JsonNode exportYaml = Yaml.mapper().readTree(Files.readString(
                Path.of("..", "docs", "openapi", "openapi.yaml"), StandardCharsets.UTF_8));
        assertThat(exportYaml).isEqualTo(exportJson);
        assertThat(exportJson).isEqualTo(jsonDocument);
    }

    @Test
    @DisplayName("OpenAPI décrit les succès, en-têtes conditionnels et erreurs Problem Details")
    void openApiDocumentsResponsesAndHeaders() throws Exception {
        JsonNode document = openApiDocument();

        JsonNode assignmentHistory = operation(document, "/api/v1/assignments", "get");
        assertThat(assignmentHistory.path("description").asText())
                .contains("ACTIVE", "RETURNED", "AND", "id croissant", "inexistant", "supprimée");
        JsonNode emptyHistoryExample = assignmentHistory.path("responses").path("200").path("content")
                .path("application/json").path("examples").path("Aucun résultat").path("value");
        assertThat(emptyHistoryExample.isArray()).isTrue();
        assertThat(emptyHistoryExample.size()).isZero();
        assertThat(operation(document, "/api/v1/assignments/{id}", "delete")
                .path("description").asText()).contains("plus consultable");

        JsonNode recommendationOperation = operation(document, "/api/v1/equipments/recommendations", "get");
        assertThat(recommendationOperation.path("description").asText())
                .contains("AVAILABLE", "rotation", "dates absentes", "ne mesure");
        assertJsonResponse(document, "/api/v1/equipments/recommendations", "get", "200",
                "EquipmentRecommendationsResponse");
        assertProblemResponse(document, "/api/v1/equipments/recommendations", "get", "400");
        JsonNode recommendationParameters = recommendationOperation.path("parameters");
        JsonNode typeParameter = null;
        JsonNode limitParameter = null;
        for (JsonNode parameter : recommendationParameters) {
            if ("type".equals(parameter.path("name").asText())) {
                typeParameter = parameter;
            } else if ("limit".equals(parameter.path("name").asText())) {
                limitParameter = parameter;
            }
        }
        assertThat(typeParameter).isNotNull();
        assertThat(typeParameter.path("required").asBoolean()).isTrue();
        assertThat(limitParameter).isNotNull();
        assertThat(limitParameter.path("schema").path("minimum").asInt()).isEqualTo(1);
        assertThat(limitParameter.path("schema").path("maximum").asInt()).isEqualTo(50);

        assertJsonResponse(document, "/api/v1/equipments", "post", "201", "EquipmentResponse");
        assertHeader(document, "/api/v1/equipments", "post", "201", "Location");
        assertHeader(document, "/api/v1/equipments", "post", "201", "ETag");
        assertJsonResponse(document, "/api/v1/employees", "post", "201", "EmployeeResponse");
        assertHeader(document, "/api/v1/employees", "post", "201", "Location");
        assertJsonResponse(document, "/api/v1/assignments", "post", "201", "AssignmentResponse");
        assertHeader(document, "/api/v1/assignments", "post", "201", "Location");

        assertThat(operation(document, "/api/v1/employees/{id}", "delete")
                .path("responses").path("204").isMissingNode()).isFalse();
        assertThat(operation(document, "/api/v1/assignments/{id}", "delete")
                .path("responses").path("204").isMissingNode()).isFalse();

        assertHeader(document, "/api/v1/equipments/{id}", "get", "200", "ETag");
        assertHeader(document, "/api/v1/equipments/{id}", "put", "200", "ETag");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "put", "400");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "put", "404");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "put", "409");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "put", "412");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "put", "428");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "delete", "412");
        assertProblemResponse(document, "/api/v1/equipments/{id}", "delete", "428");

        JsonNode ifMatch = null;
        for (JsonNode parameter : operation(document, "/api/v1/equipments/{id}", "put").path("parameters")) {
            if ("If-Match".equals(parameter.path("name").asText())) {
                ifMatch = parameter;
                break;
            }
        }
        assertThat(ifMatch).isNotNull();
        assertThat(ifMatch.path("in").asText()).isEqualTo("header");
        assertThat(ifMatch.path("required").asBoolean()).isTrue();
        assertThat(ifMatch.path("example").asText()).contains("equipment-42-v3");

        JsonNode problem = document.path("components").path("schemas").path("ProblemDetailResponse");
        for (String property : new String[]{"type", "title", "status", "detail", "instance", "timestamp",
                "errors", "service", "remoteCode"}) {
            assertThat(problem.path("properties").has(property)).as("ProblemDetail property %s", property).isTrue();
        }
        assertThat(problem.path("properties").path("timestamp").path("format").asText()).isEqualTo("date-time");
        assertThat(problem.path("properties").path("status").has("example")).isFalse();
        assertThat(problem.path("required").toString()).doesNotContain("instance", "errors", "service", "remoteCode");

        MvcResult missingEquipment = mvc.perform(get("/api/v1/equipments/{id}", 99999999L))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(missingEquipment.getResponse().getContentType()).startsWith("application/problem+json");
        JsonNode actualProblem = objectMapper.readTree(
                new String(missingEquipment.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8));
        for (String property : new String[]{"type", "title", "status", "detail", "timestamp"}) {
            assertThat(actualProblem.has(property)).as("Actual ProblemDetail property %s", property).isTrue();
        }
        assertThat(actualProblem.path("status").asInt()).isEqualTo(404);
    }

    @Test
    @DisplayName("Les exemples Problem Details correspondent au statut HTTP documenté")
    void openApiProblemExamplesMatchResponseStatus() throws Exception {
        JsonNode document = openApiDocument();
        JsonNode paths = document.path("paths");
        int checkedExamples = 0;

        for (Iterator<Map.Entry<String, JsonNode>> pathEntries = paths.fields(); pathEntries.hasNext(); ) {
            Map.Entry<String, JsonNode> pathEntry = pathEntries.next();
            for (Iterator<Map.Entry<String, JsonNode>> operations = pathEntry.getValue().fields();
                 operations.hasNext(); ) {
                Map.Entry<String, JsonNode> operationEntry = operations.next();
                if (!List.of("get", "post", "put", "patch", "delete").contains(operationEntry.getKey())) {
                    continue;
                }

                JsonNode responses = operationEntry.getValue().path("responses");
                for (String code : List.of("400", "500")) {
                    JsonNode response = responses.path(code);
                    if (response.isMissingNode()) {
                        continue;
                    }

                    JsonNode examples = response.path("content").path("application/problem+json").path("examples");
                    assertThat(examples.isObject()).as("%s %s response %s has Problem Details examples",
                            operationEntry.getKey(), pathEntry.getKey(), code).isTrue();
                    assertThat(examples.size()).as("%s %s response %s examples",
                            operationEntry.getKey(), pathEntry.getKey(), code).isEqualTo(1);
                    JsonNode value = examples.path("Exemple " + code).path("value");
                    assertThat(value.isObject()).isTrue();
                    assertThat(value.path("status").asInt(-1)).isEqualTo(Integer.parseInt(code));
                    assertThat(value.path("title").asText()).isNotBlank();
                    assertThat(value.path("detail").asText()).isNotBlank();
                    assertThat(value.path("instance").asText())
                            .isEqualTo(exampleInstance(pathEntry.getKey()));
                    assertThat(value.has("errors")).isFalse();
                    assertThat(value.has("service")).isFalse();
                    assertThat(value.has("remoteCode")).isFalse();
                    checkedExamples++;
                }
            }
        }

        assertThat(checkedExamples).isGreaterThan(0);
    }

    @Test
    @DisplayName("OpenAPI décrit contraintes, enums et flux SSE")
    void openApiDocumentsSchemasAndSseContract() throws Exception {
        JsonNode document = openApiDocument();
        JsonNode schemas = document.path("components").path("schemas");

        JsonNode equipmentRequest = schemas.path("EquipmentRequest").path("properties");
        String inputStatusSchema = equipmentRequest.path("status").toString();
        assertThat(inputStatusSchema)
                .as("EquipmentRequest.status schema: %s", inputStatusSchema)
                .contains("AVAILABLE", "RETIRED")
                .doesNotContain("ASSIGNED", "IN_MAINTENANCE");
        assertThat(equipmentRequest.path("purchaseDate").path("format").asText()).isEqualTo("date");
        JsonNode equipmentResponseStatus = schemas.path("EquipmentResponse").path("properties").path("status");
        assertThat(equipmentResponseStatus.path("enum").size()).isGreaterThan(2);

        JsonNode employeeEmail = schemas.path("EmployeeRequest").path("properties").path("email");
        assertThat(employeeEmail.path("format").asText()).isEqualTo("email");
        assertThat(schemas.path("AssignmentRequest").path("properties").path("assignedAt")
                .path("format").asText()).isEqualTo("date");
        assertThat(schemas.path("ReturnAssignmentRequest").path("properties").path("returnedAt")
                .path("example").asText()).isEqualTo("2026-11-24");

        assertThat(schemas.path("WarrantyCoverage").path("properties").path("status").path("enum").size())
                .isEqualTo(6);
        assertThat(schemas.path("WarrantyCoverage").path("properties").path("coverageType").path("enum").size())
                .isEqualTo(5);
        assertThat(schemas.path("MaintenanceRequestInfo").path("properties").path("status").path("enum").size())
                .isEqualTo(5);

        JsonNode stream = operation(document, "/api/v1/interventions/{interventionId}/status-stream", "get")
                .path("responses").path("200").path("content").path("text/event-stream");
        assertThat(stream.path("schema").path("type").asText()).isEqualTo("string");
        assertThat(stream.path("schema").path("format").asText()).isEqualTo("binary");
        assertThat(stream.path("examples").findValue("value").asText()).contains("event: status", "event: error");
        assertProblemResponse(document, "/api/v1/interventions/{interventionId}/status-stream", "get", "404");
        assertThat(operation(document, "/api/v1/interventions/{interventionId}/status-stream", "get")
                .path("responses").path("200").path("content").path("text/event-stream")
                .path("schema").path("$ref").isMissingNode()).isTrue();
    }

    private JsonNode openApiDocument() throws Exception {
        byte[] openApi = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        return objectMapper.readTree(new String(openApi, StandardCharsets.UTF_8));
    }

    private JsonNode operation(JsonNode document, String path, String method) {
        return document.path("paths").path(path).path(method);
    }

    private void assertJsonResponse(JsonNode document, String path, String method, String code, String schemaName) {
        JsonNode responseSchema = operation(document, path, method).path("responses").path(code)
                .path("content").path("application/json").path("schema");
        assertThat(responseSchema.path("$ref").asText()).endsWith("/" + schemaName);
    }

    private void assertHeader(JsonNode document, String path, String method, String code, String headerName) {
        assertThat(operation(document, path, method).path("responses").path(code)
                .path("headers").has(headerName))
                .as("%s %s response %s must document %s", method, path, code, headerName)
                .isTrue();
    }

    private void assertProblemResponse(JsonNode document, String path, String method, String code) {
        JsonNode responseSchema = operation(document, path, method).path("responses").path(code)
                .path("content").path("application/problem+json").path("schema");
        assertThat(responseSchema.path("$ref").asText()).endsWith("/ProblemDetailResponse");
    }

    private String exampleInstance(String path) {
        return path.replace("{requestId}", "17")
                .replace("{interventionId}", "8")
                .replace("{id}", "42");
    }

    @Test
    void equipmentListIsSearchedSortedAndPaginatedInTheDatabase() throws Exception {
        createEquipment("PAGE-012-A", "SN-PAGE-012-A");
        createEquipment("PAGE-012-B", "SN-PAGE-012-B");
        createEquipment("PAGE-012-C", "SN-PAGE-012-C", "MONITOR", "2025-01-10", null);

        // Recherche insensible à la casse + filtre de type, 1 par page, tri décroissant
        mvc.perform(get("/api/v1/equipments").param("q", "page-012").param("type", "LAPTOP")
                        .param("size", "1").param("page", "0").param("sort", "assetTag,desc"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "2"))
                .andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].assetTag").value("PAGE-012-B"));

        mvc.perform(get("/api/v1/equipments").param("q", "page-012").param("type", "LAPTOP")
                        .param("size", "1").param("page", "1").param("sort", "assetTag,desc"))
                .andExpect(jsonPath("$[0].assetTag").value("PAGE-012-A"));

        // Sans page ni size : toute la liste, comme avant US-012
        mvc.perform(get("/api/v1/equipments").param("q", "SN-PAGE-012"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(jsonPath("$", hasSize(3)));

        // % et _ sont cherchés littéralement : aucun équipement ne contient « 012% »
        mvc.perform(get("/api/v1/equipments").param("q", "012%"))
                .andExpect(header().string("X-Total-Count", "0"))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
