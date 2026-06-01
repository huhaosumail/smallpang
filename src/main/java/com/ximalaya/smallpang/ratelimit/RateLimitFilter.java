package com.ximalaya.smallpang.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ximalaya.smallpang.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class RateLimitFilter extends OncePerRequestFilter {

    private final EndpointRateLimitMatcher endpointMatcher;
    private final ClientIdentityResolver clientIdentityResolver;
    private final PerSecondRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(EndpointRateLimitMatcher endpointMatcher,
                           ClientIdentityResolver clientIdentityResolver,
                           PerSecondRateLimiter rateLimiter,
                           ObjectMapper objectMapper) {
        this.endpointMatcher = endpointMatcher;
        this.clientIdentityResolver = clientIdentityResolver;
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        var matchedRule = endpointMatcher.match(request);
        if (matchedRule.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        EndpointRateLimitMatcher.EndpointRule rule = matchedRule.get();
        String clientId = clientIdentityResolver.resolve(request);
        String bucketKey = clientId + "|" + rule.configKey();

        PerSecondRateLimiter.RateLimitDecision decision =
                rateLimiter.tryAcquire(bucketKey, rule.limitPerSecond());
        if (decision.permitted()) {
            filterChain.doFilter(request, response);
            return;
        }

        writeRateLimitedResponse(response, decision.retryAfterSeconds());
    }

    private void writeRateLimitedResponse(HttpServletResponse response, long retryAfterSeconds)
            throws IOException {
        response.setStatus(429);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        if (retryAfterSeconds > 0) {
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        }
        ApiResponse<Void> body = ApiResponse.fail("Too many requests. Please try again in a moment.");
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
