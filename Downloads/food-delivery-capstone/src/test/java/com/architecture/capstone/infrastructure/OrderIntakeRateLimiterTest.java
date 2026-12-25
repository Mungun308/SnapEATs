package com.architecture.capstone.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Resilience4j RateLimiter protects order intake: the 3rd order inside one long period is rejected with 429. */
@SpringBootTest(properties = {
        "payment.gateway.simulated-latency-ms=0",
        "resilience4j.ratelimiter.instances.orderIntake.limit-for-period=2",
        "resilience4j.ratelimiter.instances.orderIntake.limit-refresh-period=60s"})
@AutoConfigureMockMvc
class OrderIntakeRateLimiterTest {

    private static final String ORDER = """
            {"customerId":"cust-9","deliveryAddress":{"street":"Seoul St 5","district":"Khan-Uul",
             "latitude":47.9,"longitude":106.9},"lines":[{"sku":"NDL-020","quantity":1}]}
            """;

    @Autowired MockMvc mvc;

    @Test
    void third_order_within_period_is_throttled() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(ORDER))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(ORDER))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.title").value("Too many orders"));
    }
}
