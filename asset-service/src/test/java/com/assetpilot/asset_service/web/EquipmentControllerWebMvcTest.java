package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.Recommendation;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.Reason;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.ReasonCode;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.RecommendationsResponse;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.RecommendedEquipment;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.exception.EquipmentPreconditionException;
import com.assetpilot.asset_service.exception.ResourceNotFoundException;
import com.assetpilot.asset_service.service.EquipmentRecommendationService;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.EquipmentWritePrecondition;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EquipmentController.class)
class EquipmentControllerWebMvcTest {

    private static final long EQUIPMENT_ID = 42L;
    private static final long VERSION = 3L;
    private static final String ETAG = "\"equipment-42-v3\"";
    private static final String VALID_EQUIPMENT = """
            {
              "assetTag": "AST-042",
              "name": "Laptop Dell",
              "type": "LAPTOP",
              "brand": "Dell",
              "model": "Latitude",
              "serialNumber": "SN-042",
              "purchaseDate": "2025-01-10"
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private EquipmentService equipmentService;

    @MockBean
    private MaintenanceOrchestrationService orchestrationService;

    @MockBean
    private EquipmentRecommendationService recommendationService;

    @MockBean
    private com.assetpilot.asset_service.service.WarrantyExpiryAlertService warrantyAlertService;

    @MockBean
    private com.assetpilot.asset_service.service.EmployeePortalService portalService;

    @Test
    void listReturnsJsonWithoutCollectionEtagAndGetReturnsEquipmentEtag() throws Exception {
        Equipment listed = equipment(EQUIPMENT_ID, VERSION);
        Equipment found = equipment(EQUIPMENT_ID, VERSION);
        when(equipmentService.search(eq(null), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(listed)));
        when(equipmentService.findById(EQUIPMENT_ID)).thenReturn(found);

        mvc.perform(get("/api/v1/equipments"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value(EQUIPMENT_ID))
                .andExpect(jsonPath("$[0].assetTag").value("AST-042"))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG))
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(header().string("X-Total-Pages", "1"));

        mvc.perform(get("/api/v1/equipments/{id}", EQUIPMENT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(EQUIPMENT_ID))
                .andExpect(jsonPath("$.name").value("Laptop Dell"))
                .andExpect(header().string(HttpHeaders.ETAG, ETAG));
    }

    @Test
    void recommendationReturnsRankReasonsAndRequestedLimit() throws Exception {
        RecommendationsResponse response = new RecommendationsResponse(EquipmentType.LAPTOP, 5, List.of(
                new Recommendation(1,
                        new RecommendedEquipment(EQUIPMENT_ID, "AST-042", "Laptop Dell", EquipmentType.LAPTOP,
                                "Dell", "Latitude", LocalDate.of(2022, 8, 15), EquipmentStatus.AVAILABLE),
                        List.of(new Reason(ReasonCode.TYPE_MATCH, "Type correspondant."),
                                new Reason(ReasonCode.AVAILABLE, "Disponible lors de la consultation."),
                                new Reason(ReasonCode.PURCHASE_DATE_KNOWN, "Date connue.")))));
        when(recommendationService.recommend(EquipmentType.LAPTOP, 5)).thenReturn(response);

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "LAPTOP").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.requestedType").value("LAPTOP"))
                .andExpect(jsonPath("$.limit").value(5))
                .andExpect(jsonPath("$.recommendations[0].rank").value(1))
                .andExpect(jsonPath("$.recommendations[0].equipment.purchaseDate").value("2022-08-15"))
                .andExpect(jsonPath("$.recommendations[0].reasons[0].code").value("TYPE_MATCH"));

        verify(recommendationService).recommend(EquipmentType.LAPTOP, 5);
        verify(equipmentService, never()).findById(any(Long.class));
    }

    @Test
    void recommendationReturnsAnEmptyListWhenThereAreNoCandidates() throws Exception {
        when(recommendationService.recommend(EquipmentType.LAPTOP, 10))
                .thenReturn(new RecommendationsResponse(EquipmentType.LAPTOP, 10, List.of()));

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "LAPTOP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limit").value(10))
                .andExpect(jsonPath("$.recommendations").isEmpty());

        verify(recommendationService).recommend(EquipmentType.LAPTOP, 10);
    }

    @Test
    void recommendationRejectsMissingOrInvalidParameters() throws Exception {
        mvc.perform(get("/api/v1/equipments/recommendations"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "LAPTOP").param("limit", "many"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "LAPTOP").param("limit", "0"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/equipments/recommendations").param("type", "LAPTOP").param("limit", "51"))
                .andExpect(status().isBadRequest());

        verify(recommendationService, never()).recommend(any(), anyInt());
    }

    @Test
    void createReturnsLocationAndEtag() throws Exception {
        Equipment created = equipment(EQUIPMENT_ID, VERSION);
        when(equipmentService.create(any(EquipmentRequest.class))).thenReturn(created);

        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EQUIPMENT))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(EQUIPMENT_ID))
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("/api/v1/equipments/" + EQUIPMENT_ID)))
                .andExpect(header().string(HttpHeaders.ETAG, ETAG));

        verify(equipmentService).create(any(EquipmentRequest.class));
    }

    @Test
    void updateReturnsNewEtagAndPassesParsedIfMatchToService() throws Exception {
        EquipmentWritePrecondition expected = new EquipmentWritePrecondition(
                false, Set.of(new EquipmentWritePrecondition.Tag(EQUIPMENT_ID, VERSION)));
        Equipment updated = equipment(EQUIPMENT_ID, VERSION + 1);
        when(equipmentService.update(eq(EQUIPMENT_ID), any(EquipmentRequest.class), eq(expected)))
                .thenReturn(updated);

        mvc.perform(put("/api/v1/equipments/{id}", EQUIPMENT_ID)
                        .header(HttpHeaders.IF_MATCH, ETAG)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EQUIPMENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(EQUIPMENT_ID))
                .andExpect(header().string(HttpHeaders.ETAG, "\"equipment-42-v4\""));

        verify(equipmentService).update(eq(EQUIPMENT_ID), any(EquipmentRequest.class), eq(expected));
    }

    @Test
    void deleteReturnsNoContentAndPassesParsedIfMatchToService() throws Exception {
        EquipmentWritePrecondition expected = new EquipmentWritePrecondition(
                false, Set.of(new EquipmentWritePrecondition.Tag(EQUIPMENT_ID, VERSION)));

        mvc.perform(delete("/api/v1/equipments/{id}", EQUIPMENT_ID)
                        .header(HttpHeaders.IF_MATCH, ETAG))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(equipmentService).delete(EQUIPMENT_ID, expected);
    }

    @Test
    void validationAndUnreadableJsonReturnBadRequestWithoutCallingService() throws Exception {
        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetTag":" ","name":"","type":"LAPTOP","serialNumber":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.assetTag").exists())
                .andExpect(jsonPath("$.errors.name").exists());

        mvc.perform(put("/api/v1/equipments/{id}", EQUIPMENT_ID)
                        .header(HttpHeaders.IF_MATCH, ETAG)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetTag":"AST-042","name":"","type":"LAPTOP","serialNumber":"SN-042"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corps de requête illisible"));

        verify(equipmentService, never()).create(any(EquipmentRequest.class));
        verify(equipmentService, never()).update(
                any(Long.class), any(EquipmentRequest.class), any(EquipmentWritePrecondition.class));
    }

    @Test
    void invalidQueryAndPathParametersReturnBadRequestWithoutCallingService() throws Exception {
        mvc.perform(get("/api/v1/equipments").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        mvc.perform(get("/api/v1/equipments/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        verify(equipmentService, never()).search(any(), any(), any(), any());
        verify(equipmentService, never()).findById(any(Long.class));
    }

    @Test
    void listWithoutPageOrSizeReturnsEveryEquipmentSortedById() throws Exception {
        when(equipmentService.search(any(), any(), any(), any(Pageable.class))).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/equipments")).andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(equipmentService).search(eq(null), eq(null), eq(null), pageable.capture());
        assertThat(pageable.getValue().isPaged()).isFalse();
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void listPassesFiltersSearchPageSizeAndSortAndReturnsTotals() throws Exception {
        Equipment listed = equipment(EQUIPMENT_ID, VERSION);
        PageRequest expected = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "name").and(Sort.by("id")));
        when(equipmentService.search(EquipmentStatus.AVAILABLE, EquipmentType.LAPTOP, "dell", expected))
                .thenReturn(new PageImpl<>(List.of(listed), expected, 21));

        mvc.perform(get("/api/v1/equipments")
                        .param("status", "AVAILABLE").param("type", "LAPTOP").param("q", "dell")
                        .param("page", "1").param("size", "10").param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].assetTag").value("AST-042"))
                .andExpect(header().string("X-Total-Count", "21"))
                .andExpect(header().string("X-Total-Pages", "3"));
    }

    @Test
    void pageAloneUsesTheDefaultPageSize() throws Exception {
        when(equipmentService.search(any(), any(), any(), any(Pageable.class))).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/equipments").param("page", "2")).andExpect(status().isOk());

        verify(equipmentService).search(null, null, null, PageRequest.of(2, 20, Sort.by(Sort.Direction.ASC, "id")));
    }

    @Test
    void invalidPaginationOrSortReturnsBadRequestWithoutCallingService() throws Exception {
        for (String[] param : new String[][] {
                {"page", "-1"}, {"size", "0"}, {"size", "101"}, {"sort", "serialNumber,asc"},
                {"sort", "name"}, {"sort", "name,up"}, {"q", "x".repeat(101)}}) {
            mvc.perform(get("/api/v1/equipments").param(param[0], param[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        verify(equipmentService, never()).search(any(), any(), any(), any());
    }

    @Test
    void serviceExceptionsAreTranslatedToNotFoundConflictAndPreconditionFailed() throws Exception {
        when(equipmentService.findById(EQUIPMENT_ID))
                .thenThrow(new ResourceNotFoundException("Équipement", EQUIPMENT_ID));
        when(equipmentService.create(any(EquipmentRequest.class)))
                .thenThrow(new BusinessRuleException("Un équipement avec cet assetTag existe déjà"));
        when(equipmentService.update(eq(EQUIPMENT_ID), any(EquipmentRequest.class),
                any(EquipmentWritePrecondition.class)))
                .thenThrow(EquipmentPreconditionException.failed());

        mvc.perform(get("/api/v1/equipments/{id}", EQUIPMENT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(post("/api/v1/equipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EQUIPMENT))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(put("/api/v1/equipments/{id}", EQUIPMENT_ID)
                        .header(HttpHeaders.IF_MATCH, ETAG)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EQUIPMENT))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.status").value(412));
    }

    @Test
    void missingIfMatchReturnsPreconditionRequiredWithoutCallingService() throws Exception {
        mvc.perform(put("/api/v1/equipments/{id}", EQUIPMENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EQUIPMENT))
                .andExpect(status().is(428))
                .andExpect(jsonPath("$.status").value(428));

        mvc.perform(delete("/api/v1/equipments/{id}", EQUIPMENT_ID))
                .andExpect(status().is(428))
                .andExpect(jsonPath("$.status").value(428));

        verify(equipmentService, never()).update(
                any(Long.class), any(EquipmentRequest.class), any(EquipmentWritePrecondition.class));
        verify(equipmentService, never()).delete(any(Long.class), any(EquipmentWritePrecondition.class));
    }

    private static Equipment equipment(long id, long version) {
        Equipment equipment = mock(Equipment.class);
        when(equipment.getId()).thenReturn(id);
        when(equipment.getVersion()).thenReturn(version);
        when(equipment.getAssetTag()).thenReturn("AST-042");
        when(equipment.getName()).thenReturn("Laptop Dell");
        when(equipment.getType()).thenReturn(EquipmentType.LAPTOP);
        when(equipment.getBrand()).thenReturn("Dell");
        when(equipment.getModel()).thenReturn("Latitude");
        when(equipment.getSerialNumber()).thenReturn("SN-042");
        when(equipment.getStatus()).thenReturn(EquipmentStatus.AVAILABLE);
        return equipment;
    }
}
