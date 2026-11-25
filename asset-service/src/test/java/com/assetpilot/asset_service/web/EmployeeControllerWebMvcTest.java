package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeRequest;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.exception.ResourceNotFoundException;
import com.assetpilot.asset_service.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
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

@WebMvcTest(EmployeeController.class)
class EmployeeControllerWebMvcTest {

    private static final long EMPLOYEE_ID = 17L;
    private static final String VALID_EMPLOYEE = """
            {
              "firstName": "Sarra",
              "lastName": "Ben Ali",
              "email": "sarra.benali@example.test",
              "department": "IT",
              "jobTitle": "Technician"
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private EmployeeService employeeService;

    @Test
    void listAndGetReturnEmployeeJsonWithoutVersionOrEtag() throws Exception {
        Employee listed = employee(EMPLOYEE_ID);
        Employee found = employee(EMPLOYEE_ID);
        when(employeeService.findAll()).thenReturn(List.of(listed));
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(found);

        mvc.perform(get("/api/v1/employees"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value(EMPLOYEE_ID))
                .andExpect(jsonPath("$[0].email").value("sarra.benali@example.test"))
                .andExpect(jsonPath("$[0].version").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        mvc.perform(get("/api/v1/employees/{id}", EMPLOYEE_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(EMPLOYEE_ID))
                .andExpect(jsonPath("$.firstName").value("Sarra"))
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));
    }

    @Test
    void createReturnsCreatedLocationAndNoEtag() throws Exception {
        Employee created = employee(EMPLOYEE_ID);
        when(employeeService.create(any(EmployeeRequest.class))).thenReturn(created);

        mvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EMPLOYEE))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(EMPLOYEE_ID))
                .andExpect(jsonPath("$.email").value("sarra.benali@example.test"))
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("/api/v1/employees/" + EMPLOYEE_ID)))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        verify(employeeService).create(any(EmployeeRequest.class));
    }

    @Test
    void updateReturnsJsonAndDeleteReturnsNoContentWithIdsPassedToService() throws Exception {
        Employee updated = employee(EMPLOYEE_ID);
        when(employeeService.update(eq(EMPLOYEE_ID), any(EmployeeRequest.class))).thenReturn(updated);

        mvc.perform(put("/api/v1/employees/{id}", EMPLOYEE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EMPLOYEE))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(EMPLOYEE_ID))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));

        mvc.perform(delete("/api/v1/employees/{id}", EMPLOYEE_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(employeeService).update(eq(EMPLOYEE_ID), any(EmployeeRequest.class));
        verify(employeeService).delete(EMPLOYEE_ID);
    }

    @Test
    void validationInvalidEmailUnreadableJsonAndMalformedIdReturnBadRequestWithoutServiceCalls()
            throws Exception {
        mvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":"Ben Ali",
                                 "email":"sarra.benali@example.test","department":"IT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists());

        mvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sarra","lastName":"Ben Ali",
                                 "email":"not-an-email","department":"IT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        mvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corps de requête illisible"));

        mvc.perform(get("/api/v1/employees/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));

        verify(employeeService, never()).create(any(EmployeeRequest.class));
        verify(employeeService, never()).update(any(Long.class), any(EmployeeRequest.class));
        verify(employeeService, never()).findById(any(Long.class));
    }

    @Test
    void serviceExceptionsAreTranslatedToNotFoundAndConflict() throws Exception {
        when(employeeService.findById(EMPLOYEE_ID))
                .thenThrow(new ResourceNotFoundException("Employé", EMPLOYEE_ID));
        when(employeeService.create(any(EmployeeRequest.class)))
                .thenThrow(new BusinessRuleException("Un employé avec cet email existe déjà"));
        when(employeeService.update(eq(EMPLOYEE_ID), any(EmployeeRequest.class)))
                .thenThrow(new OptimisticLockingFailureException("Concurrent employee update"));

        mvc.perform(get("/api/v1/employees/{id}", EMPLOYEE_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EMPLOYEE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(put("/api/v1/employees/{id}", EMPLOYEE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_EMPLOYEE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    private static Employee employee(long id) {
        Employee employee = mock(Employee.class);
        when(employee.getId()).thenReturn(id);
        when(employee.getFirstName()).thenReturn("Sarra");
        when(employee.getLastName()).thenReturn("Ben Ali");
        when(employee.getEmail()).thenReturn("sarra.benali@example.test");
        when(employee.getDepartment()).thenReturn("IT");
        when(employee.getJobTitle()).thenReturn("Technician");
        return employee;
    }
}
