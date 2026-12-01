package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.service.EmployeePortalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-070 : l'employé du portail vient de la Gateway ; le paramètre ne sert que sans sécurité. */
@WebMvcTest(EmployeePortalController.class)
class EmployeePortalControllerWebMvcTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    EmployeePortalService portal;

    @Test
    void employeeSeesTheirOwnDataWhateverTheParameter() throws Exception {
        when(portal.myTickets(1L)).thenReturn(List.of());
        mvc.perform(get("/api/v1/me/tickets").param("employeeId", "2")
                        .header("X-User-Roles", "EMPLOYEE").header("X-Employee-Id", "1"))
                .andExpect(status().isOk());
        verify(portal).myTickets(1L);
    }

    @Test
    void withoutSecurityTheParameterIsRequired() throws Exception {
        mvc.perform(get("/api/v1/me/equipments").param("employeeId", "3")).andExpect(status().isOk());
        verify(portal).myEquipments(3L);
        mvc.perform(get("/api/v1/me/equipments")).andExpect(status().isBadRequest());
    }

    @Test
    void accountWithoutEmployeeIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/me/equipments").header("X-User-Roles", "IT_AGENT"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(portal);
    }
}
