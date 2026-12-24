package org.vvs.valimbavaka.feature.article.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ArticleCostIT extends ArticleApiTestSupport {

    @Test
    void changeCost_byAdmin_changesOnlyTheCost() throws Exception {
        // Arrange
        var id = createArticle(adminToken(), finishedBody(uniqueName()));

        // Act + Assert
        mockMvc.perform(changeCost(id, "{\"cost\":3500}").header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cost").value(3500))
                .andExpect(jsonPath("$.price").value(8500.0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"cost\":-1}", "{}"})
    void changeCost_negativeOrMissing_returns422(String body) throws Exception {
        mockMvc.perform(changeCost(UUID.randomUUID(), body).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void changeCost_withoutToken_returns401() throws Exception {
        mockMvc.perform(changeCost(UUID.randomUUID(), "{\"cost\":1}")).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder changeCost(UUID id, String body) {
        return patch(ARTICLES + "/" + id + "/cost")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
