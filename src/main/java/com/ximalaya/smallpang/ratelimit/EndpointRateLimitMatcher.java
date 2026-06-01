package com.ximalaya.smallpang.ratelimit;

import com.ximalaya.smallpang.config.RateLimitProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Component
public class EndpointRateLimitMatcher {

    private final List<EndpointRule> rules;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public EndpointRateLimitMatcher(RateLimitProperties properties) {
        this.rules = buildRules(properties.getEndpoints());
    }

    public Optional<EndpointRule> match(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        return rules.stream()
                .filter(rule -> rule.method().equalsIgnoreCase(method))
                .filter(rule -> pathMatcher.match(rule.pathPattern(), path))
                .max(Comparator.comparingInt(rule -> rule.pathPattern().length()));
    }

    private static List<EndpointRule> buildRules(List<RateLimitProperties.EndpointLimit> endpoints) {
        List<EndpointRule> built = new ArrayList<>();
        for (RateLimitProperties.EndpointLimit entry : endpoints) {
            if (entry.getEndpoint() == null || entry.getEndpoint().isBlank() || entry.getLimit() <= 0) {
                continue;
            }
            int spaceIndex = entry.getEndpoint().indexOf(' ');
            if (spaceIndex <= 0 || spaceIndex == entry.getEndpoint().length() - 1) {
                continue;
            }
            String method = entry.getEndpoint().substring(0, spaceIndex).trim();
            String path = entry.getEndpoint().substring(spaceIndex + 1).trim();
            built.add(new EndpointRule(method, toAntPattern(path), entry.getEndpoint(), entry.getLimit()));
        }
        return built;
    }

    private static String toAntPattern(String configuredPath) {
        return configuredPath.replaceAll("\\{[^/]+}", "*");
    }

    public record EndpointRule(String method, String pathPattern, String configKey, int limitPerSecond) {
    }
}
