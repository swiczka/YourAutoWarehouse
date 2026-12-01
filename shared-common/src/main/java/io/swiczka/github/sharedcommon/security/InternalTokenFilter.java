package io.swiczka.github.sharedcommon.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;

/**
 * Lets a request through only when its X-Internal-Token header matches one of the tokens
 * of the services allowed to call this service.
 */
public class
InternalTokenFilter extends OncePerRequestFilter {

    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    private static final String HEALTH_PATH = "/actuator/health";
    private static final Logger log = LoggerFactory.getLogger(InternalTokenFilter.class);

    private final List<byte[]> allowedTokens;

    public InternalTokenFilter(final String[] allowedTokens) {
        final List<byte[]> nonBlankTokens = Arrays.stream(allowedTokens)
                .map(String::trim)
                .filter(token -> !token.isBlank())
                .map(token -> token.getBytes(StandardCharsets.UTF_8))
                .toList();

        if (nonBlankTokens.isEmpty()) {
            throw new IllegalStateException("internal.allowed-tokens must contain at least one token");
        }
        this.allowedTokens = nonBlankTokens;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        return HEALTH_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request,
                                    final HttpServletResponse response,
                                    final FilterChain filterChain) throws ServletException, IOException {
        if (isAllowed(request.getHeader(INTERNAL_TOKEN_HEADER))) {
            filterChain.doFilter(request, response);
            return;
        }

        log.warn("Rejected internal call without a valid token: method={} path={} remoteAddress={}",
                request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
    }

    private boolean isAllowed(final String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }

        final byte[] tokenBytes = token.getBytes(StandardCharsets.UTF_8);
        // constant-time comparison, so response time does not reveal how much of the token was correct
        return allowedTokens.stream().anyMatch(allowed -> MessageDigest.isEqual(allowed, tokenBytes));
    }
}
