package org.vvs.valimbavaka.feature.day.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

/** SRV-06: the opening takes the locks of all its destinations at once, so crossed transfers cannot deadlock it. */
class DayOpeningConcurrencyIT extends StockApiTestSupport {

    private static final int ARTICLES = 12;
    private static final int TRANSFERS = 24;
    private static final int THREADS = 5;

    @BeforeEach
    void forgetTheDays() {
        BusinessDayTestData.forgetTheDays(jdbcTemplate);
    }

    @Test
    void openDay_severalDestinationsDuringCrossedTransfers_neverFailsAndKeepsTheStock() throws Exception {
        // Arrange
        var articles = new ArrayList<UUID>();
        for (var i = 0; i < ARTICLES; i++) {
            var article = createArticle(uniqueName());
            move(article, "WAREHOUSE", StockMovementType.RECEIPT, "100");
            articles.add(article);
        }
        var token = adminToken();
        var tasks = new ArrayList<Callable<Integer>>();
        tasks.add(() -> send("/api/v1/days", token, opening(articles)));
        for (var i = 0; i < TRANSFERS; i++) {
            var body = transfer(articles.get((i * 7) % ARTICLES), articles.get((i * 7 + 5) % ARTICLES), i % 2 == 0);
            tasks.add(() -> send("/api/v1/transfers", token, body));
        }

        // Act
        var statuses = together(tasks);

        // Assert
        assertThat(statuses).hasSize(TRANSFERS + 1).containsOnly(201);
        assertThat(articles).allSatisfy(article -> assertThat(total(article)).isEqualByComparingTo("100"));
    }

    private static List<Integer> together(List<Callable<Integer>> tasks) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(THREADS)) {
            var futures = tasks.stream()
                    .map(task -> pool.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            start.countDown();
            var statuses = new ArrayList<Integer>();
            for (var future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }

    private int send(String path, String token, String body) throws Exception {
        return mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private String opening(List<UUID> articles) {
        var lines = new ArrayList<String>();
        for (var destination : List.of("STORE", "DELIVERY", "TRADE_SHOW")) {
            articles.forEach(article -> lines.add("{\"articleId\":\"%s\",\"destinationId\":\"%s\",\"quantity\":2}"
                    .formatted(article, location(destination))));
        }
        return "{\"lines\":[%s]}".formatted(String.join(",", lines));
    }

    private String transfer(UUID first, UUID second, boolean toStore) {
        return """
                {"fromLocationId":"%s","toLocationId":"%s","note":null,
                 "lines":[{"articleId":"%s","quantity":1},{"articleId":"%s","quantity":1}]}
                """.formatted(location("WAREHOUSE"), location(toStore ? "STORE" : "DELIVERY"), first, second);
    }

    private BigDecimal total(UUID articleId) {
        return jdbcTemplate.queryForObject(
                "select sum(quantity) from stock_movements where article_id = ?", BigDecimal.class, articleId);
    }
}
