package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.client.NotificationGrpcClient;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationList;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationView;
import com.assetpilot.asset_service.exception.RemoteServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationPreferencesView;
import com.assetpilot.asset_service.repository.EmployeeRepository;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Destinataire des notifications : déduit de l'identité transmise par la Gateway, jamais du client. */
@WebMvcTest(NotificationController.class)
class NotificationControllerWebMvcTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    NotificationGrpcClient client;

    @MockBean
    EmployeeRepository employees;

    @Test
    void employeeEnablingEmailWithoutAddressUsesTheAddressOfTheirRecord() throws Exception {
        Employee sami = new Employee();
        sami.setEmail("sami.benali@assetpilot.tn");
        when(employees.findById(1L)).thenReturn(Optional.of(sami));
        when(client.updatePreferences("employee:1", false, true, "sami.benali@assetpilot.tn"))
                .thenReturn(new NotificationPreferencesView("employee:1", false, true, "sami.benali@assetpilot.tn"));

        mvc.perform(put("/api/v1/notifications/preferences").param("recipient", "it-service")
                        .header("X-User-Roles", "EMPLOYEE").header("X-Employee-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inApp\":false,\"email\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipient").value("employee:1"))
                .andExpect(jsonPath("$.emailAddress").value("sami.benali@assetpilot.tn"));
    }

    @Test
    void itStaffReadsTheItServicePreferences() throws Exception {
        when(client.getPreferences("it-service"))
                .thenReturn(new NotificationPreferencesView("it-service", true, true, "it@assetpilot.local"));

        mvc.perform(get("/api/v1/notifications/preferences").header("X-User-Roles", "IT_AGENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(true))
                .andExpect(jsonPath("$.emailAddress").value("it@assetpilot.local"));
        verifyNoInteractions(employees);
    }

    private static NotificationView notification(String recipient) {
        return new NotificationView("n-1", recipient, "MAINTENANCE", "maintenance.intervention.completed",
                "Intervention terminée", "La maintenance de AST-001 est terminée.", "AST-001", "INT-1",
                Instant.parse("2026-12-01T10:00:00Z"), false, null);
    }

    @Test
    void employeeSeesOnlyTheirOwnMailboxWhateverTheQueryParameter() throws Exception {
        when(client.list("employee:1", false, 20)).thenReturn(new NotificationList(List.of(notification("employee:1")), 1));

        mvc.perform(get("/api/v1/notifications").param("recipient", "it-service")
                        .header("X-User-Roles", "EMPLOYEE").header("X-Employee-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.notifications[0].recipient").value("employee:1"))
                .andExpect(jsonPath("$.notifications[0].title").value("Intervention terminée"));
    }

    @Test
    void itStaffReadsTheItServiceMailbox() throws Exception {
        when(client.countUnread("it-service")).thenReturn(4L);

        mvc.perform(get("/api/v1/notifications/unread-count").header("X-User-Roles", "ADMIN,IT_AGENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(4));
    }

    @Test
    void withoutSecurityTheRecipientParameterChoosesTheMailbox() throws Exception {
        when(client.countUnread(anyString())).thenReturn(0L);

        mvc.perform(get("/api/v1/notifications/unread-count").param("recipient", "employee:2"))
                .andExpect(status().isOk());
        verify(client).countUnread("employee:2");
        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isOk());
        verify(client).countUnread("it-service");
    }

    @Test
    void authenticatedAccountWithoutEmployeeIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/notifications").header("X-User-Roles", "EMPLOYEE"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(client);
    }

    @Test
    void markAsReadIsScopedToTheMailboxAndErrorsAreProblemDetails() throws Exception {
        when(client.markAsRead("n-1", "employee:1")).thenReturn(notification("employee:1"));
        mvc.perform(patch("/api/v1/notifications/n-1/read")
                        .header("X-User-Roles", "EMPLOYEE").header("X-Employee-Id", "1"))
                .andExpect(status().isOk());
        verify(client).markAsRead(eq("n-1"), eq("employee:1"));

        when(client.list(anyString(), anyBoolean(), anyInt())).thenThrow(new RemoteServiceException(
                "notification-service", HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE",
                "Le Notification Service est injoignable", null));
        mvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.service").value("notification-service"));
        mvc.perform(get("/api/v1/notifications").param("limit", "500"))
                .andExpect(status().isBadRequest());
    }
}
