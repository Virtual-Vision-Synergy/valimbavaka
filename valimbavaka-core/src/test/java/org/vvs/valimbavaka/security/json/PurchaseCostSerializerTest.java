package org.vvs.valimbavaka.security.json;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import tools.jackson.databind.json.JsonMapper;

/** Purchase costs in the API answers: a number with {@code stocks.value}, null for everybody else. */
class PurchaseCostSerializerTest {

    private final JsonMapper sut = JsonMapper.builder().build();

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void serialize_withTheStockValuePermission_writesTheCost() {
        signInWith("stocks.value");

        assertThat(sut.writeValueAsString(new Sheet(new BigDecimal("3120.5")))).isEqualTo("{\"cost\":3120.5}");
    }

    @Test
    void serialize_withoutThePermission_writesNull() {
        signInWith("stocks.read");

        assertThat(sut.writeValueAsString(new Sheet(new BigDecimal("3120.5")))).isEqualTo("{\"cost\":null}");
    }

    @Test
    void serialize_withoutSession_writesNull() {
        assertThat(sut.writeValueAsString(new Sheet(BigDecimal.TEN))).isEqualTo("{\"cost\":null}");
    }

    @Test
    void serialize_unknownCost_writesNullForTheAdministratorToo() {
        signInWith("stocks.value");

        assertThat(sut.writeValueAsString(new Sheet(null))).isEqualTo("{\"cost\":null}");
    }

    private static void signInWith(String permission) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("compte", null, permission));
    }

    private record Sheet(@PurchaseCost @Nullable BigDecimal cost) {}
}
