package com.ximalaya.smallpang.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    private List<EndpointLimit> endpoints = new ArrayList<>();

    public List<EndpointLimit> getEndpoints() {
        return endpoints;
    }

    public void setEndpoints(List<EndpointLimit> endpoints) {
        this.endpoints = endpoints;
    }

    public static class EndpointLimit {
        private String endpoint;
        private int limit;

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public int getLimit() {
            return limit;
        }

        public void setLimit(int limit) {
            this.limit = limit;
        }
    }
}
