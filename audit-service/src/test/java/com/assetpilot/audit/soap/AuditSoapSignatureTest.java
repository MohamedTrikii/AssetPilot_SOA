package com.assetpilot.audit.soap;

import com.assetpilot.audit.store.AuditLedger;
import org.apache.wss4j.common.crypto.Crypto;
import org.apache.wss4j.common.ext.WSSecurityException;
import org.apache.wss4j.dom.engine.WSSConfig;
import org.apache.wss4j.dom.engine.WSSecurityEngine;
import org.apache.wss4j.dom.handler.RequestData;
import org.apache.wss4j.dom.handler.WSHandlerResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.ws.soap.saaj.SaajSoapMessage;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.assetpilot.audit.TestEvents.equipmentAssigned;
import static com.assetpilot.audit.TestEvents.newAssetId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.clientOrSenderFault;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;

/**
 * ExportAuditTrail : la réponse porte une signature XML (WS-Security) que l'auditeur vérifie avec
 * le certificat du service ; la moindre modification du contenu invalide la signature.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-soap-test;DB_CLOSE_DELAY=-1",
        "grpc.server.port=-1",
        "grpc.server.in-process-name=audit-soap-test",
        "server.port=0"
})
class AuditSoapSignatureTest {

    private static final String NS = "http://assetpilot.com/audit/v1";

    @Autowired
    ApplicationContext context;

    @Autowired
    AuditLedger ledger;

    @Autowired
    Crypto auditSigningCrypto;

    private MockWebServiceClient client;

    @BeforeEach
    void setUp() {
        client = MockWebServiceClient.createClient(context);
    }

    private static StringSource exportRequest(Instant from, Instant to) {
        return new StringSource("<a:ExportAuditTrailRequest xmlns:a='" + NS + "'>"
                + "<a:from>" + from + "</a:from><a:to>" + to + "</a:to>"
                + "</a:ExportAuditTrailRequest>");
    }

    @Test
    void exportIsSignedAndSignatureDetectsTampering() throws Exception {
        String asset = newAssetId();
        ledger.append(equipmentAssigned(asset, 1));
        ledger.append(equipmentAssigned(asset, 2));
        Instant now = Instant.now();

        AtomicReference<Document> signed = new AtomicReference<>();
        client.sendRequest(withPayload(exportRequest(now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS))))
                .andExpect(noFault())
                .andExpect((request, response) ->
                        signed.set(((SaajSoapMessage) response).getSaajMessage().getSOAPPart()));

        Document doc = signed.get();
        assertThat(doc.getElementsByTagNameNS("http://www.w3.org/2000/09/xmldsig#", "Signature").getLength()).isEqualTo(1);
        assertThat(text(doc, "count")).isEqualTo("2");
        assertThat(text(doc, "chainValid")).isEqualTo("true");

        // L'auditeur vérifie la signature avec le certificat du service
        WSHandlerResult result = verify(doc);
        assertThat(result.getResults()).isNotEmpty();

        // Un intermédiaire modifie l'export : la signature ne correspond plus
        Node count = doc.getElementsByTagNameNS(NS, "count").item(0);
        count.setTextContent("1");
        assertThatThrownBy(() -> verify(doc))
                .isInstanceOf(WSSecurityException.class)
                .hasMessageContaining("signature or decryption was invalid");
    }

    @Test
    void reversedPeriodIsAClientFault() {
        Instant now = Instant.now();
        client.sendRequest(withPayload(exportRequest(now, now.minus(1, ChronoUnit.DAYS))))
                .andExpect(clientOrSenderFault());
    }

    private WSHandlerResult verify(Document doc) throws Exception {
        RequestData data = new RequestData();
        data.setWssConfig(WSSConfig.getNewInstance());
        data.setSigVerCrypto(auditSigningCrypto);
        return new WSSecurityEngine().processSecurityHeader(doc, data);
    }

    private static String text(Document doc, String localName) {
        NodeList nodes = doc.getElementsByTagNameNS(NS, localName);
        return nodes.getLength() == 0 ? null : ((Element) nodes.item(0)).getTextContent();
    }
}
