package io.swiczka.github.sharedcommon.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalTokenFilterTest {

    private static final String GATEWAY_TOKEN = "gateway-token";
    private static final String FORKLIFT_TOKEN = "forklift-token";
    private static final String API_PATH = "/api/forklift";

    private final InternalTokenFilter filter = new InternalTokenFilter(new String[]{GATEWAY_TOKEN, FORKLIFT_TOKEN});

    @Test
    void allowed_token_passes() throws Exception {
        // given
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", API_PATH);
        request.addHeader(InternalTokenFilter.INTERNAL_TOKEN_HEADER, FORKLIFT_TOKEN);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // when
        filter.doFilter(request, response, chain);

        // then
        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void unknown_token_rejected() throws Exception {
        // given
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", API_PATH);
        request.addHeader(InternalTokenFilter.INTERNAL_TOKEN_HEADER, "order-token");
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // when
        filter.doFilter(request, response, chain);

        // then
        assertNull(chain.getRequest());
        assertEquals(401, response.getStatus());
    }

    @Test
    void missing_token_rejected() throws Exception {
        // given
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", API_PATH);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // when
        filter.doFilter(request, response, chain);

        // then
        assertNull(chain.getRequest());
        assertEquals(401, response.getStatus());
    }

    @Test
    void health_check_passes_without_token() throws Exception {
        // given
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // when
        filter.doFilter(request, response, chain);

        // then
        assertNotNull(chain.getRequest());
    }

    @Test
    void blank_configuration_fails_on_startup() {
        // given
        final String[] blankTokens = {"", " "};

        // when / then
        assertThrows(IllegalStateException.class, () -> new InternalTokenFilter(blankTokens));
    }
}
