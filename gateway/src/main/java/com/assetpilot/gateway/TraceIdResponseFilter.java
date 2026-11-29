
package com.assetpilot.gateway;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Correlation and request logging filter.
 *
 * Exposes the distributed trace ID through X-Trace-Id
 * and logs every HTTP request passing through the Gateway.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class TraceIdResponseFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(TraceIdResponseFilter.class);

    public static final String HEADER = "X-Trace-Id";

    public static final String TRACE_ID_ATTRIBUTE =
            TraceIdResponseFilter.class.getName() + ".traceId";

    private final ObjectProvider<Tracer> tracer;

    public TraceIdResponseFilter(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {

        long startTime = System.nanoTime();

        Tracer t = tracer.getIfAvailable();
        Span span = t != null ? t.currentSpan() : null;

        String traceId = null;

        if (span != null) {
            traceId = span.context().traceId();

            response.setHeader(HEADER, traceId);
            request.setAttribute(TRACE_ID_ATTRIBUTE, traceId);
        }

        boolean failed = false;

        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException exception) {
            failed = true;
            throw exception;
        } finally {
            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            int status = response.getStatus();

            if (failed && status < 400) {
                status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            }

            log.info(
                    "Gateway request: method={} path={} status={} durationMs={} traceId={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    status,
                    durationMs,
                    traceId != null ? traceId : "-"
            );
        }
    }
}
