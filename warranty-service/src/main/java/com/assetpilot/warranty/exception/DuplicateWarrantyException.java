package com.assetpilot.warranty.exception;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

/**
 * Levée lorsqu'une garantie est déjà enregistrée pour le même assetId.
 */
@SoapFault(faultCode = FaultCode.CLIENT, faultStringOrReason = "DUPLICATE_WARRANTY")
public class DuplicateWarrantyException extends RuntimeException {

    private final String assetId;

    public DuplicateWarrantyException(String assetId) {
        super("Une garantie est déjà enregistrée pour l'équipement : " + assetId);
        this.assetId = assetId;
    }

    public String getAssetId() {
        return assetId;
    }
}
