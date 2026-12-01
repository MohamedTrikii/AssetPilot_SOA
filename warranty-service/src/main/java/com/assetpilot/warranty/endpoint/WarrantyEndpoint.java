package com.assetpilot.warranty.endpoint;

import com.assetpilot.warranty.config.WebServiceConfig;
import com.assetpilot.warranty.exception.InvalidContractException;
import com.assetpilot.warranty.model.WarrantyEntity;
import com.assetpilot.warranty.service.WarrantyService;
import com.assetpilot.warranty.soap.v1.CheckWarrantyRequest;
import com.assetpilot.warranty.soap.v1.CheckWarrantyResponse;
import com.assetpilot.warranty.soap.v1.CoverageType;
import com.assetpilot.warranty.soap.v1.GetWarrantyDetailsRequest;
import com.assetpilot.warranty.soap.v1.GetWarrantyDetailsResponse;
import com.assetpilot.warranty.soap.v1.ListExpiringWarrantiesRequest;
import com.assetpilot.warranty.soap.v1.ListExpiringWarrantiesResponse;
import com.assetpilot.warranty.soap.v1.RegisterWarrantyRequest;
import com.assetpilot.warranty.soap.v1.RegisterWarrantyResponse;
import com.assetpilot.warranty.soap.v1.RenewWarrantyRequest;
import com.assetpilot.warranty.soap.v1.RenewWarrantyResponse;
import com.assetpilot.warranty.soap.v1.WarrantyDetails;
import com.assetpilot.warranty.soap.v1.WarrantyStatus;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeConstants;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.time.LocalDate;
import java.util.List;

/**
 * Endpoint SOAP exposant les opérations de gestion de garanties :
 * 1. CheckWarranty              : vérifie la couverture et la validité.
 * 2. GetWarrantyDetails         : détail complet du contrat.
 * 3. RegisterWarranty  (US-052) : enregistre une nouvelle garantie.
 * 4. RenewWarranty             : met à jour la garantie d'un équipement existant.
 * 5. ListExpiringWarranties (US-053) : liste les garanties expirant bientôt.
 */
@Endpoint
public class WarrantyEndpoint {

    private final WarrantyService warrantyService;

    public WarrantyEndpoint(WarrantyService warrantyService) {
        this.warrantyService = warrantyService;
    }

    // -------------------------------------------------------------------------
    // CheckWarranty
    // -------------------------------------------------------------------------

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "CheckWarrantyRequest")
    @ResponsePayload
    public CheckWarrantyResponse checkWarranty(@RequestPayload CheckWarrantyRequest request) {
        if (request == null || request.getAssetId() == null || request.getAssetId().trim().isEmpty()) {
            throw new InvalidContractException("La requête CheckWarrantyRequest doit contenir un 'assetId' valide.");
        }

        WarrantyEntity entity = warrantyService.getWarrantyByAssetId(request.getAssetId());
        boolean isCovered = entity.isCovered();

        CheckWarrantyResponse response = new CheckWarrantyResponse();
        response.setAssetId(entity.getAssetId());
        response.setIsCovered(isCovered);
        response.setStatus(WarrantyStatus.fromValue(entity.getStatus().name()));
        response.setCoverageType(CoverageType.fromValue(entity.getCoverageType().name()));
        response.setExpiryDate(toXmlDate(entity.getEndDate()));

        if (isCovered) {
            response.setMessage("Équipement sous garantie valide jusqu'au " + entity.getEndDate()
                    + " (" + entity.getProvider() + " - " + entity.getSlaLevel() + ")");
        } else {
            response.setMessage("Équipement non couvert par une garantie active (statut: "
                    + entity.getStatus() + ", expiration: " + entity.getEndDate() + ")");
        }
        return response;
    }

    // -------------------------------------------------------------------------
    // GetWarrantyDetails
    // -------------------------------------------------------------------------

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "GetWarrantyDetailsRequest")
    @ResponsePayload
    public GetWarrantyDetailsResponse getWarrantyDetails(@RequestPayload GetWarrantyDetailsRequest request) {
        if (request == null || request.getAssetId() == null || request.getAssetId().trim().isEmpty()) {
            throw new InvalidContractException("La requête GetWarrantyDetailsRequest doit contenir un 'assetId' valide.");
        }
        WarrantyEntity entity = warrantyService.getWarrantyByAssetId(request.getAssetId());
        GetWarrantyDetailsResponse response = new GetWarrantyDetailsResponse();
        response.setWarranty(toWarrantyDetails(entity));
        return response;
    }

    // -------------------------------------------------------------------------
    // RegisterWarranty — US-052
    // -------------------------------------------------------------------------

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "RegisterWarrantyRequest")
    @ResponsePayload
    public RegisterWarrantyResponse registerWarranty(@RequestPayload RegisterWarrantyRequest request) {
        if (request == null) {
            throw new InvalidContractException("La requête RegisterWarrantyRequest ne peut pas être nulle.");
        }

        LocalDate startDate = request.getStartDate() != null
                ? LocalDate.of(request.getStartDate().getYear(),
                               request.getStartDate().getMonth(),
                               request.getStartDate().getDay())
                : null;
        LocalDate endDate = request.getEndDate() != null
                ? LocalDate.of(request.getEndDate().getYear(),
                               request.getEndDate().getMonth(),
                               request.getEndDate().getDay())
                : null;
        WarrantyEntity.CoverageType coverageType = request.getCoverageType() != null
                ? WarrantyEntity.CoverageType.valueOf(request.getCoverageType().value())
                : null;

        WarrantyEntity saved = warrantyService.registerWarranty(
                request.getAssetId(), request.getContractNumber(), request.getProvider(),
                startDate, endDate, coverageType, request.getSlaLevel(),
                request.getTerms(), request.getSupportContact());

        RegisterWarrantyResponse response = new RegisterWarrantyResponse();
        response.setWarranty(toWarrantyDetails(saved));
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "RenewWarrantyRequest")
    @ResponsePayload
    public RenewWarrantyResponse renewWarranty(@RequestPayload RenewWarrantyRequest request) {
        if (request == null) {
            throw new InvalidContractException("La requête RenewWarrantyRequest ne peut pas être nulle.");
        }

        LocalDate startDate = toLocalDate(request.getStartDate());
        LocalDate endDate = toLocalDate(request.getEndDate());
        WarrantyEntity.CoverageType coverageType = request.getCoverageType() != null
                ? WarrantyEntity.CoverageType.valueOf(request.getCoverageType().value())
                : null;

        WarrantyEntity saved = warrantyService.renewWarranty(
                request.getAssetId(), request.getContractNumber(), request.getProvider(),
                startDate, endDate, coverageType, request.getSlaLevel(),
                request.getTerms(), request.getSupportContact());

        RenewWarrantyResponse response = new RenewWarrantyResponse();
        response.setWarranty(toWarrantyDetails(saved));
        return response;
    }

    // -------------------------------------------------------------------------
    // ListExpiringWarranties — US-053
    // -------------------------------------------------------------------------

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "ListExpiringWarrantiesRequest")
    @ResponsePayload
    public ListExpiringWarrantiesResponse listExpiringWarranties(
            @RequestPayload ListExpiringWarrantiesRequest request) {

        if (request == null) {
            throw new InvalidContractException("La requête ListExpiringWarrantiesRequest ne peut pas être nulle.");
        }

        List<WarrantyEntity> entities = warrantyService.findExpiringWarranties(request.getDays());

        ListExpiringWarrantiesResponse response = new ListExpiringWarrantiesResponse();
        entities.stream()
                .map(this::toWarrantyDetails)
                .forEach(response.getWarranties()::add);
        return response;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private WarrantyDetails toWarrantyDetails(WarrantyEntity entity) {
        WarrantyDetails details = new WarrantyDetails();
        details.setId(entity.getId());
        details.setAssetId(entity.getAssetId());
        details.setContractNumber(entity.getContractNumber());
        details.setProvider(entity.getProvider());
        details.setStartDate(toXmlDate(entity.getStartDate()));
        details.setEndDate(toXmlDate(entity.getEndDate()));
        details.setStatus(WarrantyStatus.fromValue(entity.getStatus().name()));
        details.setCoverageType(CoverageType.fromValue(entity.getCoverageType().name()));
        details.setSlaLevel(entity.getSlaLevel());
        details.setTerms(entity.getTerms());
        details.setSupportContact(entity.getSupportContact());
        return details;
    }

    private XMLGregorianCalendar toXmlDate(LocalDate date) {
        if (date == null) return null;
        try {
            return DatatypeFactory.newInstance().newXMLGregorianCalendarDate(
                    date.getYear(), date.getMonthValue(), date.getDayOfMonth(),
                    DatatypeConstants.FIELD_UNDEFINED);
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException("Impossible de convertir la date : " + date, e);
        }
    }

    private LocalDate toLocalDate(XMLGregorianCalendar date) {
        return date == null ? null : LocalDate.of(date.getYear(), date.getMonth(), date.getDay());
    }
}
