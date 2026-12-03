package com.assetpilot.audit.soap;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

/** Demande d'export invalide (période inversée ou trop volumineuse) : SOAP Fault côté client. */
@SoapFault(faultCode = FaultCode.CLIENT)
public class InvalidExportRequestException extends RuntimeException {

    public InvalidExportRequestException(String message) {
        super(message);
    }
}
