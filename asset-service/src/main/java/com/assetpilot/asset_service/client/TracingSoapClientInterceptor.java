package com.assetpilot.asset_service.client;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.ws.client.WebServiceClientException;
import org.springframework.ws.client.support.interceptor.ClientInterceptorAdapter;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.context.TransportContextHolder;

/**
 * Traçage des appels SOAP (US-043) : Spring WS n'est pas instrumenté par Micrometer. Chaque appel
 * ouvre un span client et envoie le contexte de trace (en-tête W3C traceparent) au Warranty Service,
 * dont le span serveur HTTP devient l'enfant : la trace reste continue Asset → Warranty.
 */
public class TracingSoapClientInterceptor extends ClientInterceptorAdapter {

    private static final String SPAN = TracingSoapClientInterceptor.class.getName() + ".span";

    private final Tracer tracer;
    private final Propagator propagator;

    public TracingSoapClientInterceptor(Tracer tracer, Propagator propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    @Override
    public boolean handleRequest(MessageContext messageContext) throws WebServiceClientException {
        // Le span builder prend le span courant (requête HTTP reçue) comme parent
        Span span = tracer.spanBuilder().name("soap warranty-service").kind(Span.Kind.CLIENT)
                .remoteServiceName("warranty-service").start();
        messageContext.setProperty(SPAN, span);
        if (TransportContextHolder.getTransportContext() != null
                && TransportContextHolder.getTransportContext().getConnection()
                        instanceof HeadersAwareSenderWebServiceConnection connection) {
            propagator.inject(span.context(), connection, (carrier, key, value) -> {
                try {
                    carrier.addRequestHeader(key, value);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        return true;
    }

    @Override
    public void afterCompletion(MessageContext messageContext, Exception ex) {
        if (messageContext.getProperty(SPAN) instanceof Span span) {
            if (ex != null) {
                span.error(ex);
            }
            span.end();
        }
    }
}
