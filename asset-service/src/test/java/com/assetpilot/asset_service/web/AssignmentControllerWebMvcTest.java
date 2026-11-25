package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.dto.AssignmentDtos.AssignmentRequest;
import com.assetpilot.asset_service.dto.AssignmentDtos.ReturnAssignmentRequest;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.exception.ResourceNotFoundException;
import com.assetpilot.asset_service.service.AssignmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AssignmentController.class)
class AssignmentControllerWebMvcTest {

    private static final long ASSIGNMENT_ID = 8L;
    private static final long EQUIPMENT_ID = 42L;
    private static final long EMPLOYEE_ID = 17L;
    private static final LocalDate ASSIGNED_AT = LocalDate.of(2025, 1, 10);
    private static final String VALID_ASSIGNMENT = """
            {
              "equipmentId": 42,
              "employeeId": 17,
              "assignedAt": "2025-01-10",
              "notes": "Workstation"
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private AssignmentService assignmentService;

    @Test
    void listSerializesResultsAndPassesEachOptionalFilterAndTheirCombination() throws Exception {
        Assignment result = assignment(ASSIGNMENT_ID, ASSIGNED_AT, null, AssignmentStatus.ACTIVE, "Workstation");
        when(assignmentService.findAll(eq(EMPLOYEE_ID), isNull(), isNull())).thenReturn(List.of(result));
        when(assignmentService.findAll(isNull(), eq(EQUIPMENT_ID), isNull())).thenReturn(List.of(result));
        when(assignmentService.findAll(isNull(), isNull(), eq(AssignmentStatus.ACTIVE))).thenReturn(List.of(result));
        when(assignmentService.findAll(eq(EMPLOYEE_ID), eq(EQUIPMENT_ID), eq(AssignmentStatus.ACTIVE)))
                .thenReturn(List.of(result));

        mvc.perform(get("/api/v1/assignments").param("employeeId", String.valueOf(EMPLOYEE_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ASSIGNMENT_ID));
        mvc.perform(get("/api/v1/assignments").param("equipmentId", String.valueOf(EQUIPMENT_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].equipmentId").value(EQUIPMENT_ID));
        mvc.perform(get("/api/v1/assignments").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
        mvc.perform(get("/api/v1/assignments")
                        .param("employeeId", String.valueOf(EMPLOYEE_ID))
                        .param("equipmentId", String.valueOf(EQUIPMENT_ID))
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assetTag").value("AST-042"));

        verify(assignmentService).findAll(EMPLOYEE_ID, null, null);
        verify(assignmentService).findAll(null, EQUIPMENT_ID, null);
        verify(assignmentService).findAll(null, null, AssignmentStatus.ACTIVE);
        verify(assignmentService).findAll(EMPLOYEE_ID, EQUIPMENT_ID, AssignmentStatus.ACTIVE);
    }

    @Test
    void emptyListReturnsOkWithEmptyJsonArray() throws Exception {
        when(assignmentService.findAll(null, null, null)).thenReturn(List.of());

        mvc.perform(get("/api/v1/assignments"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("[]"));

        verify(assignmentService).findAll(null, null, null);
    }

    @Test
    void getByIdReturnsAssignmentJsonAndPassesIdToService() throws Exception {
        Assignment result = assignment(ASSIGNMENT_ID, ASSIGNED_AT, null, AssignmentStatus.ACTIVE, "Workstation");
        when(assignmentService.findById(ASSIGNMENT_ID)).thenReturn(result);

        mvc.perform(get("/api/v1/assignments/{id}", ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID))
                .andExpect(jsonPath("$.equipmentId").value(EQUIPMENT_ID))
                .andExpect(jsonPath("$.employeeId").value(EMPLOYEE_ID))
                .andExpect(jsonPath("$.employeeName").value("Sarra Ben Ali"))
                .andExpect(jsonPath("$.assignedAt").value(ASSIGNED_AT.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        verify(assignmentService).findById(ASSIGNMENT_ID);
    }

    @Test
    void createReturnsCreatedLocationAndAssignmentJson() throws Exception {
        Assignment created = assignment(ASSIGNMENT_ID, ASSIGNED_AT, null, AssignmentStatus.ACTIVE, "Workstation");
        when(assignmentService.create(any(AssignmentRequest.class))).thenReturn(created);

        mvc.perform(post("/api/v1/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_ASSIGNMENT))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("/api/v1/assignments/" + ASSIGNMENT_ID)))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        verify(assignmentService).create(any(AssignmentRequest.class));
    }

    @Test
    void returnPatchAcceptsRequestBodyAndAlsoAllowsNoBody() throws Exception {
        LocalDate returnedAt = LocalDate.of(2025, 2, 1);
        ReturnAssignmentRequest request = new ReturnAssignmentRequest(returnedAt, "Returned");
        Assignment returned = assignment(ASSIGNMENT_ID, ASSIGNED_AT, returnedAt, AssignmentStatus.RETURNED, "Returned");
        Assignment returnedWithoutRequest = assignment(
                ASSIGNMENT_ID, ASSIGNED_AT, LocalDate.now(), AssignmentStatus.RETURNED, "Workstation");
        when(assignmentService.returnEquipment(ASSIGNMENT_ID, request)).thenReturn(returned);
        when(assignmentService.returnEquipment(ASSIGNMENT_ID, null)).thenReturn(returnedWithoutRequest);

        mvc.perform(patch("/api/v1/assignments/{id}/return", ASSIGNMENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"returnedAt":"2025-02-01","notes":"Returned"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID))
                .andExpect(jsonPath("$.returnedAt").value(returnedAt.toString()))
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        mvc.perform(patch("/api/v1/assignments/{id}/return", ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID))
                .andExpect(jsonPath("$.status").value("RETURNED"));

        verify(assignmentService).returnEquipment(ASSIGNMENT_ID, request);
        verify(assignmentService).returnEquipment(ASSIGNMENT_ID, null);
    }

    @Test
    void deleteReturnsNoContentAndPassesIdToService() throws Exception {
        mvc.perform(delete("/api/v1/assignments/{id}", ASSIGNMENT_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(assignmentService).delete(ASSIGNMENT_ID);
    }

    @Test
    void invalidFieldsDatesJsonAndParametersReturnBadRequestWithoutServiceCalls() throws Exception {
        mvc.perform(post("/api/v1/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":null,"employeeId":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.equipmentId").exists())
                .andExpect(jsonPath("$.errors.employeeId").exists());

        mvc.perform(post("/api/v1/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":42,"employeeId":17,"assignedAt":"2999-01-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.assignedAt").exists());

        mvc.perform(patch("/api/v1/assignments/{id}/return", ASSIGNMENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"returnedAt":"2999-01-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.returnedAt").exists());

        mvc.perform(post("/api/v1/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corps de requête illisible"));

        mvc.perform(post("/api/v1/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":42,"employeeId":17,"assignedAt":"not-a-date"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/assignments")
                        .param("employeeId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        mvc.perform(get("/api/v1/assignments")
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        mvc.perform(get("/api/v1/assignments/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        verify(assignmentService, never()).create(any(AssignmentRequest.class));
        verify(assignmentService, never()).returnEquipment(
                any(Long.class), nullable(ReturnAssignmentRequest.class));
        verify(assignmentService, never()).findAll(
                nullable(Long.class), nullable(Long.class), nullable(AssignmentStatus.class));
        verify(assignmentService, never()).findById(any(Long.class));
    }

    @Test
    void serviceExceptionsAreTranslatedToNotFoundAndConflict() throws Exception {
        when(assignmentService.findById(ASSIGNMENT_ID))
                .thenThrow(new ResourceNotFoundException("Affectation", ASSIGNMENT_ID));
        doThrow(new BusinessRuleException("Une affectation active ne peut pas être supprimée"))
                .when(assignmentService).delete(ASSIGNMENT_ID);

        mvc.perform(get("/api/v1/assignments/{id}", ASSIGNMENT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(delete("/api/v1/assignments/{id}", ASSIGNMENT_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    private static Assignment assignment(long id, LocalDate assignedAt, LocalDate returnedAt,
                                         AssignmentStatus status, String notes) {
        Equipment equipment = mock(Equipment.class);
        when(equipment.getId()).thenReturn(EQUIPMENT_ID);
        when(equipment.getAssetTag()).thenReturn("AST-042");

        Employee employee = mock(Employee.class);
        when(employee.getId()).thenReturn(EMPLOYEE_ID);
        when(employee.getFullName()).thenReturn("Sarra Ben Ali");

        Assignment assignment = mock(Assignment.class);
        when(assignment.getId()).thenReturn(id);
        when(assignment.getEquipment()).thenReturn(equipment);
        when(assignment.getEmployee()).thenReturn(employee);
        when(assignment.getAssignedAt()).thenReturn(assignedAt);
        when(assignment.getReturnedAt()).thenReturn(returnedAt);
        when(assignment.getStatus()).thenReturn(status);
        when(assignment.getNotes()).thenReturn(notes);
        return assignment;
    }
}
