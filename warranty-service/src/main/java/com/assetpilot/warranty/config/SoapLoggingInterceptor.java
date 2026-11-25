package com.assetpilot.warranty.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.EndpointInterceptor;

import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;

/**
 * Intercepteur SOAP de journalisation (US-054).
 * <p>
 * Pour chaque requête / réponse SOAP, enregistre :
 * <ul>
 *   <li>handleRequest  — début : payload de la requête (DEBUG)</li>
 *   <li>handleResponse — fin   : payload de la réponse + durée d'exécution (INFO)</li>
 *   <li>afterCompletion — résumé final avec succès ou exception (INFO / WARN)</li>
 * </ul>
 * La sérialisation du payload n'est effectuée que si le niveau correspondant
 * est activé, pour éviter un impact de performance inutile.
 */
@Component
public class SoapLoggingInterceptor implements EndpointInterceptor {

    private static final Logger log = LoggerFactory.getLogger(SoapLoggingInterceptor.class);

    /** Clé dans le contexte de message pour stocker l'instant de début. */
    private static final String START_TIME_KEY = SoapLoggingInterceptor.class.getName() + ".startTime";

    @Override
    public boolean handleRequest(MessageContext messageContext, Object endpoint) {
        messageContext.setProperty(START_TIME_KEY, Instant.now());

        if (log.isDebugEnabled()) {
            log.debug("[SOAP REQUEST] endpoint={} payload={}",
                    endpointName(endpoint),
                    extractPayload(messageContext.getRequest().getPayloadSource()));
        } else {
            log.info("[SOAP REQUEST] endpoint={}", endpointName(endpoint));
        }
        return true;
    }

    @Override
    public boolean handleResponse(MessageContext messageContext, Object endpoint) {
        long elapsedMs = elapsedMs(messageContext);

        if (log.isDebugEnabled()) {
            log.debug("[SOAP RESPONSE] endpoint={} duration={}ms payload={}",
                    endpointName(endpoint), elapsedMs,
                    extractPayload(messageContext.getResponse().getPayloadSource()));
        } else {
            log.info("[SOAP RESPONSE] endpoint={} duration={}ms", endpointName(endpoint), elapsedMs);
        }
        return true;
    }

    @Override
    public boolean handleFault(MessageContext messageContext, Object endpoint) {
        long elapsedMs = elapsedMs(messageContext);
        String payload = (messageContext.hasResponse() && messageContext.getResponse() != null)
                ? extractPayload(messageContext.getResponse().getPayloadSource())
                : "<no response>";
        log.warn("[SOAP FAULT] endpoint={} duration={}ms payload={}",
                endpointName(endpoint), elapsedMs, payload);
        return true;
    }

    @Override
    public void afterCompletion(MessageContext messageContext, Object endpoint, Exception ex) {
        long elapsedMs = elapsedMs(messageContext);
        if (ex != null) {
            log.warn("[SOAP COMPLETE] endpoint={} duration={}ms status=ERROR exception={}",
                    endpointName(endpoint), elapsedMs, ex.getMessage());
        } else {
            log.info("[SOAP COMPLETE] endpoint={} duration={}ms status=OK",
                    endpointName(endpoint), elapsedMs);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static String endpointName(Object endpoint) {
        if (endpoint == null) return "unknown";
        return endpoint.getClass().getSimpleName();
    }

    private static long elapsedMs(MessageContext ctx) {
        Object start = ctx.getProperty(START_TIME_KEY);
        if (start instanceof Instant startInstant) {
            return Duration.between(startInstant, Instant.now()).toMillis();
        }
        return -1;
    }

    private static String extractPayload(javax.xml.transform.Source source) {
        if (source == null) return "<null>";
        try {
            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            StringWriter writer = new StringWriter();
            transformer.transform(source, new StreamResult(writer));
            return writer.toString();
        } catch (Exception e) {
            return "<payload extraction failed: " + e.getMessage() + ">";
        }
    }
}
