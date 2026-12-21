package org.vvs.valimbavaka.security.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import tools.jackson.databind.json.JsonMapper;

import org.vvs.valimbavaka.security.handler.ProblemDetailWriter;

class LoginRateLimitFilterTest {

    private static final String PROXY = "172.18.0.4";

    private static final RateLimitProperties PROPERTIES = new RateLimitProperties(1, 100, Duration.ofMinutes(1));

    private LoginRateLimitFilter sut;

    @BeforeEach
    void setUp() {
        sut = new LoginRateLimitFilter(
                PROPERTIES,
                new ProblemDetailWriter(JsonMapper.builder().build()),
                JsonMapper.builder().build());
    }

    @Test
    void doFilter_twoWorkstationsBehindTheProxy_haveTheirOwnBucket() throws Exception {
        // Act + Assert
        assertThat(passes(PROXY, "192.168.1.10")).isTrue();
        assertThat(passes(PROXY, "192.168.1.10")).isFalse();
        assertThat(passes(PROXY, "192.168.1.11")).isTrue();
    }

    @Test
    void doFilter_directPublicCallerChangingTheHeader_keepsTheSameBucket() throws Exception {
        // Act + Assert
        assertThat(passes("203.0.113.7", "192.168.1.10")).isTrue();
        assertThat(passes("203.0.113.7", "192.168.1.11")).isFalse();
    }

    @Test
    void doFilter_encodedLoginPath_isLimitedLikeThePlainOne() throws Exception {
        // Act + Assert : Spring sert « %6Cogin » comme « login »
        assertThat(passes(PROXY, "192.168.1.12")).isTrue();
        assertThat(passes("/api/v1/auth/%6Cogin", PROXY, "192.168.1.12")).isFalse();
    }

    /** One login attempt; true when it reaches the rest of the chain. */
    private boolean passes(String remoteAddr, String realIp) throws Exception {
        return passes(LoginRateLimitFilter.LOGIN_PATH, remoteAddr, realIp);
    }

    private boolean passes(String path, String remoteAddr, String realIp) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remoteAddr);
        request.addHeader("X-Real-IP", realIp);
        request.setContent("{\"email\":\"a@b.mg\"}".getBytes(StandardCharsets.UTF_8));
        var chain = new MockFilterChain();
        sut.doFilter(request, new MockHttpServletResponse(), chain);
        return chain.getRequest() != null;
    }
}
