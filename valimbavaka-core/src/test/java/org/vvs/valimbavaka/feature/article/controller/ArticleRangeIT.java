package org.vvs.valimbavaka.feature.article.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** ART-05: range of a selection changed in one transaction; PRO-01: number of products per range. */
class ArticleRangeIT extends ArticleApiTestSupport {

    private static final String RANGE = ARTICLES + "/range";
    private static final String COUNTS = ARTICLES + "/sellable-counts";

    @Test
    void changeRange_twoFinishedProducts_movesThemAndTracesOneLineEach() throws Exception {
        // Arrange
        var token = adminToken();
        var first = createArticle(token, finishedBody(uniqueName()));
        var second = createArticle(token, finishedBody(uniqueName()));
        var target = otherRangeId();

        // Act + Assert
        mockMvc.perform(changeRange(token, target, List.of(first, second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(2))
                .andExpect(jsonPath("$.unchanged").value(0));
        assertThat(rangeOf(first)).isEqualTo(target);
        assertThat(rangeOf(second)).isEqualTo(target);
        assertThat(traces(first)).isEqualTo(1);
        assertThat(traces(second)).isEqualTo(1);
    }

    @Test
    void changeRange_oneUnknownArticle_returns404AndMovesNothing() throws Exception {
        // Arrange
        var token = adminToken();
        var known = createArticle(token, finishedBody(uniqueName()));
        var before = rangeOf(known);

        // Act + Assert
        mockMvc.perform(changeRange(token, otherRangeId(), List.of(known, UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        assertThat(rangeOf(known)).isEqualTo(before);
        assertThat(traces(known)).isZero();
    }

    @Test
    void changeRange_rawMaterialOrUnknownRange_returns422AndMovesNothing() throws Exception {
        // Arrange
        var token = adminToken();
        var soap = createArticle(token, finishedBody(uniqueName()));
        var shea = createArticle(token, rawMaterialBody(uniqueName(), null));
        var before = rangeOf(soap);

        // Act + Assert
        mockMvc.perform(changeRange(token, otherRangeId(), List.of(soap, shea)))
                .andExpect(status().isUnprocessableContent());
        mockMvc.perform(changeRange(token, UUID.randomUUID(), List.of(soap)))
                .andExpect(status().isUnprocessableContent());
        assertThat(rangeOf(soap)).isEqualTo(before);
    }

    @Test
    void changeRange_noArticleOrMoreThan100_returns422() throws Exception {
        var token = adminToken();

        mockMvc.perform(changeRange(token, rangeId(), List.of())).andExpect(status().isUnprocessableContent());
        mockMvc.perform(changeRange(token, rangeId(), Collections.nCopies(101, UUID.randomUUID())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void changeRange_withoutToken_returns401() throws Exception {
        mockMvc.perform(patch(RANGE).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changeRange_withSellerRole_returns403() throws Exception {
        // Arrange
        var token = accessToken(createUser(RoleName.SELLER), PASSWORD);

        // Act + Assert
        mockMvc.perform(changeRange(token, rangeId(), List.of(UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    @Test
    void getSellableCounts_afterOneMoreProductAndOneRawMaterial_countsOnlyTheProduct() throws Exception {
        // Arrange
        var token = adminToken();
        var before = total(token);
        createArticle(token, finishedBody(uniqueName()));
        createArticle(token, rawMaterialBody(uniqueName(), null));

        // Act + Assert
        assertThat(total(token)).isEqualTo(before + 1);
        mockMvc.perform(get(COUNTS).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.ranges.length()").isNotEmpty());
    }

    @Test
    void getSellableCounts_withoutToken_returns401() throws Exception {
        mockMvc.perform(get(COUNTS)).andExpect(status().isUnauthorized());
    }

    private int total(String token) throws Exception {
        var body = mockMvc.perform(get(COUNTS).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.total");
    }

    /** A range that is not the one of {@link #finishedBody}. */
    private UUID otherRangeId() {
        return productRangeRepository.findAll().get(1).getId();
    }

    private UUID rangeOf(UUID articleId) {
        return jdbcTemplate.queryForObject("select range_id from articles where id = ?", UUID.class, articleId);
    }

    private long traces(UUID articleId) {
        var count = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_id = ? and action = 'UPDATE'",
                Long.class,
                articleId);
        return count == null ? 0 : count;
    }

    private static MockHttpServletRequestBuilder changeRange(String token, UUID rangeId, List<UUID> articleIds) {
        var ids = articleIds.stream().map("\"%s\""::formatted).collect(Collectors.joining(","));
        return patch(RANGE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"articleIds\":[%s],\"rangeId\":\"%s\"}".formatted(ids, rangeId))
                .header(HttpHeaders.AUTHORIZATION, bearer(token));
    }
}
