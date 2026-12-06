package com.assetpilot.audit.soap;

import com.assetpilot.audit.soap.v1.AuditEntry;
import com.assetpilot.audit.soap.v1.ExportAuditTrailRequest;
import com.assetpilot.audit.soap.v1.ExportAuditTrailResponse;
import com.assetpilot.audit.store.AuditEventEntity;
import com.assetpilot.audit.store.AuditLedger;
import com.assetpilot.audit.store.ChainVerification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * ExportAuditTrail : remet à un auditeur externe les entrées d'une période, avec le résultat de la
 * vérification de la chaîne. La réponse est signée par {@link WebServiceConfig#signingInterceptor}.
 */
@Endpoint
public class AuditSoapEndpoint {

    private final AuditLedger ledger;
    private final int maxEntries;
    private final DatatypeFactory datatypes;
    private final Clock clock = Clock.systemUTC();

    public AuditSoapEndpoint(AuditLedger ledger,
                             @Value("${assetpilot.audit.export-max-entries}") int maxEntries) throws Exception {
        this.ledger = ledger;
        this.maxEntries = maxEntries;
        this.datatypes = DatatypeFactory.newInstance();
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "ExportAuditTrailRequest")
    @ResponsePayload
    public ExportAuditTrailResponse exportAuditTrail(@RequestPayload ExportAuditTrailRequest request) {
        Instant from = toInstant(request.getFrom());
        Instant to = toInstant(request.getTo());
        if (!from.isBefore(to)) {
            throw new InvalidExportRequestException("La date 'from' doit précéder la date 'to'.");
        }
        List<AuditEventEntity> entries = ledger.period(from, to, request.getTypePrefix(), maxEntries);
        if (entries.size() > maxEntries) {
            throw new InvalidExportRequestException(
                    "Plus de " + maxEntries + " entrées sur cette période : réduire la période demandée.");
        }
        ChainVerification chain = ledger.verifyChain();

        ExportAuditTrailResponse response = new ExportAuditTrailResponse();
        response.setFrom(toXml(from));
        response.setTo(toXml(to));
        response.setExportedAt(toXml(clock.instant()));
        response.setCount(entries.size());
        response.setChainValid(chain.valid());
        response.setHeadHash(chain.headHash());
        entries.forEach(e -> response.getEntry().add(toSoap(e)));
        return response;
    }

    private AuditEntry toSoap(AuditEventEntity e) {
        AuditEntry entry = new AuditEntry();
        entry.setSequence(e.getSequence());
        entry.setEventId(e.getEventId());
        entry.setType(e.getEventType());
        entry.setSource(e.getSource());
        entry.setActor(e.getActor());
        entry.setSubject(e.getSubject());
        entry.setOccurredAt(toXml(e.getOccurredAt()));
        entry.setRecordedAt(toXml(e.getRecordedAt()));
        entry.setPayload(e.getPayload());
        entry.setPreviousHash(e.getPreviousHash());
        entry.setHash(e.getHash());
        return entry;
    }

    private static Instant toInstant(XMLGregorianCalendar calendar) {
        if (calendar == null) {
            throw new InvalidExportRequestException("Les dates 'from' et 'to' sont obligatoires.");
        }
        return calendar.toGregorianCalendar().toInstant();
    }

    /** Forme lexicale d'Instant (UTC, microsecondes) : celle utilisée dans le calcul du hash. */
    private XMLGregorianCalendar toXml(Instant instant) {
        return datatypes.newXMLGregorianCalendar(instant.toString());
    }
}
