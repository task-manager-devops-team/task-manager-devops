package com.example.backend.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class MetricsTokenFilterTest {

    private int statusFor(String configuredToken, String authorization) throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/prometheus");
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        new MetricsTokenFilter(configuredToken).doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void validTokenPasses() throws Exception {
        assertThat(statusFor("secret-token", "Bearer secret-token")).isEqualTo(200);
    }

    @Test
    void wrongTokenIsRefused() throws Exception {
        assertThat(statusFor("secret-token", "Bearer autre")).isEqualTo(401);
    }

    @Test
    void missingHeaderIsRefused() throws Exception {
        assertThat(statusFor("secret-token", null)).isEqualTo(401);
    }

    @Test
    void noConfiguredTokenRefusesEverything() throws Exception {
        assertThat(statusFor("", "Bearer ")).isEqualTo(401);
        assertThat(statusFor(null, "Bearer x")).isEqualTo(401);
    }
}