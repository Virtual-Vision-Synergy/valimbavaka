package org.vvs.valimbavaka.feature.sync.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** SYS-17 : une saisie abandonnée sur un poste laisse une trace au journal. */
class DiscardedEntryIT extends StockApiTestSupport {

    private static final String DISCARDS = "/api/v1/sync/discards";

    @Test
    void traceDiscard_withoutToken_returns401() throws Exception {
        mockMvc.perform(post(DISCARDS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), "Vente")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(
            value = RoleName.class,
            names = {"SELLER", "DELIVERY_DRIVER"})
    void traceDiscard_anyRole_writesOneJournalLineInItsOwnName(RoleName role) throws Exception {
        // Arrange
        var key = UUID.randomUUID();

        // Act
        send(role, body(key, "Vente : 2 × Savon coco")).andExpect(status().isNoContent());

        // Assert
        var line = jdbcTemplate.queryForMap(
                "select action, description, actor_id from journal_entries where resource_id = ?", key);
        assertThat(line.get("action")).isEqualTo("DELETE");
        assertThat(line.get("actor_id")).isNotNull();
        assertThat(line.get("description"))
                .isEqualTo("Saisie abandonnée sur un poste, jamais enregistrée : Vente : 2 × Savon coco "
                        + "(faite le 23/12/2026 à 18:42 par Hanta Rabe)");
    }

    @Test
    void traceDiscard_blankOrTooLongSummary_returns422() throws Exception {
        for (var summary : new String[] {" ", "x".repeat(251)}) {
            send(RoleName.SELLER, body(UUID.randomUUID(), summary))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    private ResultActions send(RoleName role, String body) throws Exception {
        return mockMvc.perform(post(DISCARDS)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenOf(role)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String body(UUID key, String summary) {
        return """
                {"entryKey":"%s","enteredAt":"2026-12-23T15:42:00Z","summary":"%s","enteredBy":"Hanta Rabe"}
                """.formatted(key, summary);
    }
}
