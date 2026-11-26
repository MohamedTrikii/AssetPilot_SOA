package com.assetpilot.warranty.exception;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

/**
 * Levée lorsque les dates de garantie sont incohérentes (endDate avant startDate).
 */
@SoapFault(faultCode = FaultCode.CLIENT, faultStringOrReason = "INVALID_WARRANTY_DATES")
public class InvalidWarrantyDatesException extends RuntimeException {

    public InvalidWarrantyDatesException(String message) {
        super(message);
    }
}
