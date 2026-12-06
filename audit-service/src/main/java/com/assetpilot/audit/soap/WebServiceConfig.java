package com.assetpilot.audit.soap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.config.annotation.WsConfigurerAdapter;
import org.springframework.ws.server.EndpointInterceptor;
import org.springframework.ws.soap.security.wss4j2.Wss4jSecurityInterceptor;
import org.springframework.ws.soap.security.wss4j2.support.CryptoFactoryBean;
import org.springframework.ws.soap.server.endpoint.interceptor.PayloadValidatingInterceptor;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

import java.util.List;

/**
 * SOAP du journal d'audit : servlet sur /ws, WSDL sur /ws/audit.wsdl, validation XSD des messages
 * et signature WS-Security de chaque réponse.
 *
 * <p>Signature : XML Signature RSA-SHA256 sur le Body et le Timestamp. Le certificat est joint
 * dans l'en-tête (BinarySecurityToken) : l'auditeur le compare au certificat publié
 * ({@code security/audit-signing.crt}) puis vérifie qu'aucun octet de l'export n'a changé.</p>
 */
@EnableWs
@Configuration
public class WebServiceConfig extends WsConfigurerAdapter {

    public static final String NAMESPACE_URI = "http://assetpilot.com/audit/v1";

    private static final String WSU_NS = "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd";
    private static final String SOAP11_NS = "http://schemas.xmlsoap.org/soap/envelope/";

    private final Resource keystore;
    private final String keystorePassword;
    private final String keyAlias;

    public WebServiceConfig(@Value("${assetpilot.audit.signing.keystore}") Resource keystore,
                            @Value("${assetpilot.audit.signing.keystore-password}") String keystorePassword,
                            @Value("${assetpilot.audit.signing.key-alias}") String keyAlias) {
        this.keystore = keystore;
        this.keystorePassword = keystorePassword;
        this.keyAlias = keyAlias;
    }

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext context) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(context);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "audit")
    public DefaultWsdl11Definition auditWsdl(XsdSchema auditSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("AuditPort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace(NAMESPACE_URI);
        wsdl.setSchema(auditSchema);
        return wsdl;
    }

    @Bean
    public XsdSchema auditSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/audit.xsd"));
    }

    /** Keystore de signature (clé privée + certificat auto-signé). */
    @Bean
    public CryptoFactoryBean auditSigningCrypto() throws Exception {
        CryptoFactoryBean crypto = new CryptoFactoryBean();
        crypto.setKeyStoreType("PKCS12");
        crypto.setKeyStoreLocation(keystore);
        crypto.setKeyStorePassword(keystorePassword);
        crypto.setDefaultX509Alias(keyAlias);
        crypto.afterPropertiesSet();
        return crypto;
    }

    @Bean
    public Wss4jSecurityInterceptor signingInterceptor(CryptoFactoryBean auditSigningCrypto) throws Exception {
        Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
        // Requêtes : pas d'exigence (l'accès est contrôlé en amont) ; réponses : horodatées et signées
        interceptor.setValidateRequest(false);
        interceptor.setValidationActions("NoSecurity");
        interceptor.setSecureResponse(true);
        interceptor.setSecurementActions("Timestamp Signature");
        interceptor.setSecurementUsername(keyAlias);
        interceptor.setSecurementPassword(keystorePassword);
        interceptor.setSecurementSignatureCrypto(auditSigningCrypto.getObject());
        interceptor.setSecurementSignatureKeyIdentifier("DirectReference");
        interceptor.setSecurementSignatureAlgorithm("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256");
        interceptor.setSecurementSignatureDigestAlgorithm("http://www.w3.org/2001/04/xmlenc#sha256");
        interceptor.setSecurementSignatureParts(
                "{}{" + SOAP11_NS + "}Body;{}{" + WSU_NS + "}Timestamp");
        interceptor.setSecurementTimeToLive(300);
        return interceptor;
    }

    @Override
    public void addInterceptors(List<EndpointInterceptor> interceptors) {
        // Ordre des réponses inversé : la validation passe d'abord, la signature est posée en dernier
        try {
            interceptors.add(signingInterceptor(auditSigningCrypto()));
        } catch (Exception e) {
            throw new IllegalStateException("Signature WS-Security impossible à configurer", e);
        }
        PayloadValidatingInterceptor validating = new PayloadValidatingInterceptor();
        validating.setValidateRequest(true);
        validating.setValidateResponse(true);
        validating.setXsdSchema(auditSchema());
        interceptors.add(validating);
    }
}
