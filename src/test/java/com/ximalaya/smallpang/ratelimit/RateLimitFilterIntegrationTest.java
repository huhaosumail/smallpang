package com.ximalaya.smallpang.ratelimit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RateLimitFilterIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void returns429WithJsonBodyWhenLimitExceeded() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/products")
                            .header("X-Forwarded-For", "203.0.113.1"))
                    .andExpect(status().isOk());
        }

        MvcResult result = mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "1"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("success").asBoolean()).isFalse();
        assertThat(body.get("message").asText()).contains("Too many requests");
        assertThat(body.get("data").isNull()).isTrue();
    }

    @Test
    void doesNotRateLimitUnconfiguredEndpoints() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/health"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void limitsEndpointsIndependently() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/products")
                            .header("X-Forwarded-For", "203.0.113.2"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.2"))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/products/1")
                        .header("X-Forwarded-For", "203.0.113.2"))
                .andExpect(status().isOk());
    }

    @Test
    void limitsPostCartItemsEndpoint() throws Exception {
        String body = """
                {"userId":"u001","productId":1,"quantity":1}
                """;

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/cart/items")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body)
                            .header("X-Forwarded-For", "203.0.113.3"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("X-Forwarded-For", "203.0.113.3"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "1"));
    }

    @Test
    void isolatesClientsByForwardedIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/products")
                            .header("X-Forwarded-For", "203.0.113.10"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.10"))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.11"))
                .andExpect(status().isOk());
    }

    @Test
    void isolatesClientsBySession() throws Exception {
        MockHttpSession sessionA = new MockHttpSession();
        MockHttpSession sessionB = new MockHttpSession();

        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/products").session(sessionA))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/products").session(sessionA))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/products").session(sessionB))
                .andExpect(status().isOk());
    }

    @Test
    void doesNotRateLimitStaticHtmlPages() throws Exception {
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(get("/rate-limit-demo.html"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void allowsRequestsAgainAfterWindowExpires() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/products")
                            .header("X-Forwarded-For", "203.0.113.99"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.99"))
                .andExpect(status().isTooManyRequests());

        Thread.sleep(1_100);

        mockMvc.perform(get("/api/products")
                        .header("X-Forwarded-For", "203.0.113.99"))
                .andExpect(status().isOk());
    }
}
