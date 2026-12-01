package com.assetpilot.asset_service.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Motif LIKE de la recherche d'équipements (US-012). */
class EquipmentSearchPatternTest {

    @Test
    void blankQueryDoesNotFilter() {
        assertThat(EquipmentService.likePattern(null)).isNull();
        assertThat(EquipmentService.likePattern("   ")).isNull();
    }

    @Test
    void queryIsTrimmedLowercasedAndWrapped() {
        assertThat(EquipmentService.likePattern("  Dell XPS ")).isEqualTo("%dell xps%");
    }

    @Test
    void wildcardsAndEscapeCharacterAreTakenLiterally() {
        assertThat(EquipmentService.likePattern("50%_a\\b")).isEqualTo("%50\\%\\_a\\\\b%");
    }
}
