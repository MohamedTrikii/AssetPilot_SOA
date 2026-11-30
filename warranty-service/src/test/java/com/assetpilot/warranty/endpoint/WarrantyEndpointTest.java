package com.assetpilot.warranty.endpoint;

import com.assetpilot.warranty.exception.InvalidContractException;
import com.assetpilot.warranty.exception.WarrantyNotFoundException;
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
import com.assetpilot.warranty.soap.v1.WarrantyStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class WarrantyEndpointTest {

    @Autowired
    private WarrantyEndpoint warrantyEndpoint;

    @Test
    @DisplayName("CheckWarranty : équipement sous garantie active (AST-001)")
    void testCheckWarranty_ActiveCovered() {
        CheckWarrantyRequest request = new CheckWarrantyRequest();
        request.setAssetId("AST-001");

        CheckWarrantyResponse response = warrantyEndpoint.checkWarranty(request);

        assertNotNull(response);
        assertEquals("AST-001", response.getAssetId());
        assertTrue(response.isIsCovered());
        assertEquals(WarrantyStatus.ACTIVE, response.getStatus());
        assertEquals(CoverageType.PREMIUM, response.getCoverageType());
        assertNotNull(response.getExpiryDate());
        assertTrue(response.getMessage().contains("sous garantie valide"));
    }

    @Test
    @DisplayName("CheckWarranty : équipement avec garantie expirée (AST-002)")
    void testCheckWarranty_Expired() {
        CheckWarrantyRequest request = new CheckWarrantyRequest();
        request.setAssetId("AST-002");

        CheckWarrantyResponse response = warrantyEndpoint.checkWarranty(request);

        assertNotNull(response);
        assertEquals("AST-002", response.getAssetId());
        assertFalse(response.isIsCovered());
        assertEquals(WarrantyStatus.EXPIRED, response.getStatus());
        assertEquals(CoverageType.STANDARD, response.getCoverageType());
        assertTrue(response.getMessage().contains("non couvert"));
    }

    @Test
    @DisplayName("CheckWarranty : équipement inconnu déclenche WarrantyNotFoundException")
    void testCheckWarranty_NotFound() {
        CheckWarrantyRequest request = new CheckWarrantyRequest();
        request.setAssetId("UNKNOWN-999");

        assertThrows(WarrantyNotFoundException.class, () -> {
            warrantyEndpoint.checkWarranty(request);
        });
    }

    @Test
    @DisplayName("CheckWarranty : assetId vide déclenche InvalidContractException")
    void testCheckWarranty_InvalidId() {
        CheckWarrantyRequest request = new CheckWarrantyRequest();
        request.setAssetId("   ");

        assertThrows(InvalidContractException.class, () -> {
            warrantyEndpoint.checkWarranty(request);
        });
    }

    @Test
    @DisplayName("GetWarrantyDetails : consultation détaillée d'un contrat valide (AST-001)")
    void testGetWarrantyDetails_Success() {
        GetWarrantyDetailsRequest request = new GetWarrantyDetailsRequest();
        request.setAssetId("AST-001");

        GetWarrantyDetailsResponse response = warrantyEndpoint.getWarrantyDetails(request);

        assertNotNull(response);
        assertNotNull(response.getWarranty());
        assertEquals("WAR-1001", response.getWarranty().getId());
        assertEquals("AST-001", response.getWarranty().getAssetId());
        assertEquals("DELL-PRO-2024-001", response.getWarranty().getContractNumber());
        assertEquals("Dell Technologies Partner Care", response.getWarranty().getProvider());
        assertEquals(WarrantyStatus.ACTIVE, response.getWarranty().getStatus());
        assertEquals(CoverageType.PREMIUM, response.getWarranty().getCoverageType());
        assertEquals("24/7 4h On-site Support", response.getWarranty().getSlaLevel());
        assertEquals("support-dell@partner.assetpilot.com", response.getWarranty().getSupportContact());
    }

    @Test
    @DisplayName("GetWarrantyDetails : équipement inconnu déclenche WarrantyNotFoundException")
    void testGetWarrantyDetails_NotFound() {
        GetWarrantyDetailsRequest request = new GetWarrantyDetailsRequest();
        request.setAssetId("UNKNOWN-404");

        assertThrows(WarrantyNotFoundException.class, () -> {
            warrantyEndpoint.getWarrantyDetails(request);
        });
    }

    @Test
    @DisplayName("GetWarrantyDetails : requête nulle ou vide déclenche InvalidContractException")
    void testGetWarrantyDetails_Invalid() {
        GetWarrantyDetailsRequest request = new GetWarrantyDetailsRequest();
        request.setAssetId(null);

        assertThrows(InvalidContractException.class, () -> {
            warrantyEndpoint.getWarrantyDetails(request);
        });
    }

    @Test
    @DisplayName("RenewWarranty : met à jour les dates et le contrat existants")
    void testRenewWarrantyUpdatesExistingContract() throws Exception {
        String assetId = "AST-RENEW-" + UUID.randomUUID().toString().substring(0, 8);
        LocalDate today = LocalDate.now();

        RegisterWarrantyRequest registration = new RegisterWarrantyRequest();
        registration.setAssetId(assetId);
        registration.setContractNumber("INITIAL-" + assetId);
        registration.setProvider("Initial Provider");
        registration.setStartDate(toXmlDate(today.minusDays(1)));
        registration.setEndDate(toXmlDate(today.plusDays(30)));
        registration.setCoverageType(CoverageType.STANDARD);
        registration.setSlaLevel("NBD");
        RegisterWarrantyResponse registered = warrantyEndpoint.registerWarranty(registration);

        LocalDate renewedStartDate = today.plusDays(1);
        LocalDate renewedEndDate = today.plusYears(2);
        RenewWarrantyRequest renewal = new RenewWarrantyRequest();
        renewal.setAssetId(assetId);
        renewal.setContractNumber("RENEWED-" + assetId);
        renewal.setProvider("Renewed Provider");
        renewal.setStartDate(toXmlDate(renewedStartDate));
        renewal.setEndDate(toXmlDate(renewedEndDate));
        renewal.setCoverageType(CoverageType.PREMIUM);
        renewal.setSlaLevel("4h On-site");
        RenewWarrantyResponse renewed = warrantyEndpoint.renewWarranty(renewal);

        assertEquals(registered.getWarranty().getId(), renewed.getWarranty().getId());
        assertEquals(renewal.getContractNumber(), renewed.getWarranty().getContractNumber());
        assertEquals(renewedStartDate.toString(), renewed.getWarranty().getStartDate().toXMLFormat());
        assertEquals(renewedEndDate.toString(), renewed.getWarranty().getEndDate().toXMLFormat());
        assertEquals(WarrantyStatus.PENDING, renewed.getWarranty().getStatus());

        GetWarrantyDetailsRequest detailsRequest = new GetWarrantyDetailsRequest();
        detailsRequest.setAssetId(assetId);
        GetWarrantyDetailsResponse details = warrantyEndpoint.getWarrantyDetails(detailsRequest);
        assertEquals(renewedEndDate.toString(), details.getWarranty().getEndDate().toXMLFormat());
    }

    @Test
    @DisplayName("ListExpiringWarranties : inclut les garanties déjà expirées comme AST-002")
    void testListExpiringWarrantiesIncludesExpiredWarranties() {
        ListExpiringWarrantiesRequest request = new ListExpiringWarrantiesRequest();
        request.setDays(30);

        ListExpiringWarrantiesResponse response = warrantyEndpoint.listExpiringWarranties(request);

        assertTrue(response.getWarranties().stream().anyMatch(warranty -> "AST-002".equals(warranty.getAssetId())));
    }

    private static XMLGregorianCalendar toXmlDate(LocalDate date) throws Exception {
        return DatatypeFactory.newInstance().newXMLGregorianCalendar(date.toString());
    }
}
