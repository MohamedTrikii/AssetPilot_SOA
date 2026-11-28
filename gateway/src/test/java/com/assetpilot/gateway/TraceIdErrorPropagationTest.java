
package com.assetpilot.gateway;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TraceIdErrorPropagationTest {

    @Test
    void traceIdIsAvailableInGatewayErrorResponse() throws Exception {

        String expectedTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";

        // Mock the active tracing components.
        ObjectProvider<Tracer> tracerProvider = mock(ObjectProvider.class);
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext traceContext = mock(TraceContext.class);

        when(tracerProvider.getIfAvailable()).thenReturn(tracer);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(traceContext);
        when(traceContext.traceId()).thenReturn(expectedTraceId);

        // Execute the trace ID filter.
        TraceIdResponseFilter filter = new TraceIdResponseFilter(tracerProvider);

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> {
            // Simulate the rest of the request processing.
        });

        // Verify the response header.
        assertThat(response.getHeader(TraceIdResponseFilter.HEADER))
                .isEqualTo(expectedTraceId);

        // Verify the trace ID request attribute.
        assertThat(request.getAttribute(
                TraceIdResponseFilter.TRACE_ID_ATTRIBUTE))
                .isEqualTo(expectedTraceId);

        // Simulate a Gateway-generated 500 error.
        request.setAttribute(
                "jakarta.servlet.error.status_code", 500);

        request.setAttribute(
                "jakarta.servlet.error.request_uri", "/test-gateway-error");

        GatewayErrorController errorController = new GatewayErrorController();

        var errorResponse = errorController.handleError(request);

        assertThat(errorResponse.getStatusCode().value()).isEqualTo(500);

        ProblemDetail problem = errorResponse.getBody();

        assertThat(problem).isNotNull();

        Map<String, Object> properties = problem.getProperties();

        assertThat(properties)
                .containsEntry("traceId", expectedTraceId);
    }

    @Test
    void successfulRequestIsLogged() throws Exception {

        Logger logger = (Logger) LoggerFactory.getLogger(TraceIdResponseFilter.class);

        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            ObjectProvider<Tracer> tracerProvider = mock(ObjectProvider.class);
            when(tracerProvider.getIfAvailable()).thenReturn(null);

            TraceIdResponseFilter filter = new TraceIdResponseFilter(tracerProvider);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setMethod("GET");
            request.setRequestURI("/api/v1/equipments");

            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, (req, res) -> {
                ((HttpServletResponse) res).setStatus(200);
            });

            assertThat(appender.list).anySatisfy(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.INFO);
                assertThat(event.getFormattedMessage()).contains(
                        "method=GET",
                        "path=/api/v1/equipments",
                        "status=200",
                        "durationMs=",
                        "traceId=-"
                );
            });

        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void failedRequestIsLoggedAndExceptionIsPropagated() {

        Logger logger = (Logger) LoggerFactory.getLogger(TraceIdResponseFilter.class);

        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            ObjectProvider<Tracer> tracerProvider = mock(ObjectProvider.class);
            when(tracerProvider.getIfAvailable()).thenReturn(null);

            TraceIdResponseFilter filter = new TraceIdResponseFilter(tracerProvider);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setMethod("GET");
            request.setRequestURI("/test-failure");

            MockHttpServletResponse response = new MockHttpServletResponse();

            assertThatThrownBy(() ->
                    filter.doFilter(request, response, (req, res) -> {
                        throw new ServletException("Simulated failure");
                    })
            ).isInstanceOf(ServletException.class)
             .hasMessage("Simulated failure");

            assertThat(appender.list).anySatisfy(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.INFO);
                assertThat(event.getFormattedMessage()).contains(
                        "method=GET",
                        "path=/test-failure",
                        "status=500",
                        "durationMs=",
                        "traceId=-"
                );
            });

        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
