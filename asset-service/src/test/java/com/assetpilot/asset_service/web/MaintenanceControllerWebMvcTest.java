package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.config.MaintenanceClientProperties;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionState;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionStatusEvent;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.exception.RemoteServiceException;
import com.assetpilot.asset_service.exception.ResourceNotFoundException;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MaintenanceController.class)
@Import(MaintenanceControllerWebMvcTest.MaintenancePropertiesTestConfiguration.class)
class MaintenanceControllerWebMvcTest {

    private static final String REQUEST_ID = "REQ-010";
    private static final String INTERVENTION_ID = "INT-010";
    private static final String ASSET_TAG = "AST-010";
    private static final Instant SCHEDULED_AT = Instant.parse("2099-12-10T09:00:00Z");
    private static final String SCHEDULE_BODY = """
            {"scheduledAt":"2099-12-10T09:00:00Z"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private MaintenanceOrchestrationService orchestrationService;

    @MockBean
    private MaintenanceGrpcClient maintenanceClient;

    @MockBean
    private EquipmentService equipmentService;

    @Test
    void scheduleReturnsCreatedAndInterventionJson() throws Exception {
        InterventionInfo scheduled = intervention(InterventionState.SCHEDULED);
        when(orchestrationService.scheduleIntervention(REQUEST_ID, SCHEDULED_AT)).thenReturn(scheduled);

        mvc.perform(post("/api/v1/maintenance-requests/{requestId}/interventions", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SCHEDULE_BODY))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(INTERVENTION_ID))
                .andExpect(jsonPath("$.maintenanceRequestId").value(REQUEST_ID))
                .andExpect(jsonPath("$.assetTag").value(ASSET_TAG))
                .andExpect(jsonPath("$.scheduledAt").value(SCHEDULED_AT.toString()))
                .andExpect(jsonPath("$.status").value("SCHEDULED"));

        verify(orchestrationService).scheduleIntervention(REQUEST_ID, SCHEDULED_AT);
    }

    @Test
    void getReturnsInterventionJsonAndPassesIdToOrchestration() throws Exception {
        InterventionInfo found = intervention(InterventionState.IN_PROGRESS);
        when(orchestrationService.getIntervention(INTERVENTION_ID)).thenReturn(found);

        mvc.perform(get("/api/v1/interventions/{interventionId}", INTERVENTION_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(INTERVENTION_ID))
                .andExpect(jsonPath("$.maintenanceRequestId").value(REQUEST_ID))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        verify(orchestrationService).getIntervention(INTERVENTION_ID);
    }

    @Test
    void updateStatusReturnsInterventionJsonAndPassesStatusToOrchestration() throws Exception {
        InterventionInfo updated = intervention(InterventionState.COMPLETED);
        when(orchestrationService.updateInterventionStatus(INTERVENTION_ID, InterventionState.COMPLETED))
                .thenReturn(updated);

        mvc.perform(patch("/api/v1/interventions/{interventionId}/status", INTERVENTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(INTERVENTION_ID))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(orchestrationService)
                .updateInterventionStatus(INTERVENTION_ID, InterventionState.COMPLETED);
    }

    @Test
    void invalidRequestsAndUnreadableJsonReturnBadRequestWithoutBusinessCalls() throws Exception {
        mvc.perform(post("/api/v1/maintenance-requests/{requestId}/interventions", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheduledAt":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.scheduledAt").exists());

        mvc.perform(post("/api/v1/maintenance-requests/{requestId}/interventions", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledAt\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corps de requête illisible"));

        mvc.perform(post("/api/v1/maintenance-requests/{requestId}/interventions", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheduledAt":"not-an-instant"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/v1/interventions/{interventionId}/status", INTERVENTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.status").exists());

        mvc.perform(patch("/api/v1/interventions/{interventionId}/status", INTERVENTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"UNKNOWN"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corps de requête illisible"));

        verify(orchestrationService, never()).scheduleIntervention(any(), any());
        verify(orchestrationService, never()).updateInterventionStatus(any(), any());
    }

    @Test
    void remoteAndBusinessExceptionsAreTranslatedToTheirHttpStatuses() throws Exception {
        when(orchestrationService.getIntervention("missing"))
                .thenThrow(new ResourceNotFoundException("Intervention", "missing"));
        when(orchestrationService.updateInterventionStatus("conflict", InterventionState.COMPLETED))
                .thenThrow(new BusinessRuleException("Transition non autorisée"));
        when(orchestrationService.scheduleIntervention("bad-response", SCHEDULED_AT))
                .thenThrow(remote(HttpStatus.BAD_GATEWAY, "INVALID_RESPONSE"));
        when(orchestrationService.getIntervention("unavailable"))
                .thenThrow(remote(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE"));
        when(orchestrationService.updateInterventionStatus("timeout", InterventionState.IN_PROGRESS))
                .thenThrow(remote(HttpStatus.GATEWAY_TIMEOUT, "DEADLINE_EXCEEDED"));

        mvc.perform(get("/api/v1/interventions/{interventionId}", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(patch("/api/v1/interventions/{interventionId}/status", "conflict")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(post("/api/v1/maintenance-requests/{requestId}/interventions", "bad-response")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SCHEDULE_BODY))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.remoteCode").value("INVALID_RESPONSE"));

        mvc.perform(get("/api/v1/interventions/{interventionId}", "unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.remoteCode").value("UNAVAILABLE"));

        mvc.perform(patch("/api/v1/interventions/{interventionId}/status", "timeout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.remoteCode").value("DEADLINE_EXCEEDED"));
    }

    @Test
    void streamOpensAsynchronouslyEmitsStatusAndTerminalEventThenCompletes() throws Exception {
        StreamCallbacks callbacks = captureStreamCallbacks();
        when(orchestrationService.getIntervention(INTERVENTION_ID))
                .thenReturn(intervention(InterventionState.SCHEDULED));

        MvcResult started = mvc.perform(get("/api/v1/interventions/{interventionId}/status-stream", INTERVENTION_ID)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andReturn();

        callbacks.onEvent().get().accept(new InterventionStatusEvent(
                INTERVENTION_ID, InterventionState.SCHEDULED, InterventionState.IN_PROGRESS,
                Instant.parse("2026-11-25T09:00:00Z")));
        callbacks.onEvent().get().accept(new InterventionStatusEvent(
                INTERVENTION_ID, InterventionState.IN_PROGRESS, InterventionState.COMPLETED,
                Instant.parse("2026-11-25T10:00:00Z")));
        callbacks.onCompleted().get().run();

        mvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(containsString("event:status")))
                .andExpect(content().string(containsString("\"currentStatus\":\"IN_PROGRESS\"")))
                .andExpect(content().string(containsString("\"currentStatus\":\"COMPLETED\"")));

        verify(equipmentService).releaseFromMaintenance(ASSET_TAG);
        assertThat(callbacks.cancellations().get()).isEqualTo(1);
    }

    @Test
    void streamErrorAfterOpeningEmitsErrorEventAndCompletes() throws Exception {
        StreamCallbacks callbacks = captureStreamCallbacks();
        when(orchestrationService.getIntervention(INTERVENTION_ID))
                .thenReturn(intervention(InterventionState.IN_PROGRESS));

        MvcResult started = mvc.perform(get("/api/v1/interventions/{interventionId}/status-stream", INTERVENTION_ID)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andReturn();

        callbacks.onError().get().accept(remote(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE"));

        mvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(containsString("event:error")))
                .andExpect(content().string(containsString("\"service\":\"maintenance-service\"")))
                .andExpect(content().string(containsString("\"code\":\"UNAVAILABLE\"")));

        assertThat(callbacks.cancellations().get()).isEqualTo(1);
    }

    @Test
    void streamLookupErrorsAreHttpErrorsBeforeOpeningAndDoNotStartClientStream() throws Exception {
        when(orchestrationService.getIntervention("missing-stream"))
                .thenThrow(new ResourceNotFoundException("Intervention", "missing-stream"));
        when(orchestrationService.getIntervention("remote-before-stream"))
                .thenThrow(remote(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE"));

        mvc.perform(get("/api/v1/interventions/{interventionId}/status-stream", "missing-stream")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(get("/api/v1/interventions/{interventionId}/status-stream", "remote-before-stream")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.remoteCode").value("UNAVAILABLE"));

        verify(maintenanceClient, never()).trackInterventionStatus(any(), any(), any(), any());
    }

    private StreamCallbacks captureStreamCallbacks() {
        AtomicReference<Consumer<InterventionStatusEvent>> onEvent = new AtomicReference<>();
        AtomicReference<Consumer<RemoteServiceException>> onError = new AtomicReference<>();
        AtomicReference<Runnable> onCompleted = new AtomicReference<>();
        AtomicInteger cancellations = new AtomicInteger();

        doAnswer(invocation -> {
            onEvent.set(invocation.getArgument(1));
            onError.set(invocation.getArgument(2));
            onCompleted.set(invocation.getArgument(3));
            return (Runnable) () -> cancellations.incrementAndGet();
        }).when(maintenanceClient).trackInterventionStatus(
                eq(INTERVENTION_ID), any(), any(), any());

        return new StreamCallbacks(onEvent, onError, onCompleted, cancellations);
    }

    private static InterventionInfo intervention(InterventionState status) {
        return new InterventionInfo(INTERVENTION_ID, REQUEST_ID, ASSET_TAG, SCHEDULED_AT, status);
    }

    private static RemoteServiceException remote(HttpStatus status, String code) {
        return new RemoteServiceException("maintenance-service", status, code, "Maintenance remote error", null);
    }

    private record StreamCallbacks(
            AtomicReference<Consumer<InterventionStatusEvent>> onEvent,
            AtomicReference<Consumer<RemoteServiceException>> onError,
            AtomicReference<Runnable> onCompleted,
            AtomicInteger cancellations
    ) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(MaintenanceClientProperties.class)
    static class MaintenancePropertiesTestConfiguration {
    }
}
