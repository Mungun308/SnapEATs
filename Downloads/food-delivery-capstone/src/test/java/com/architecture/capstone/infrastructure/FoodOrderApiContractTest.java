package com.architecture.capstone.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc contract tests: every documented status code (201, 200, 204, 400, 404, 409) is exercised. */
@SpringBootTest(properties = "payment.gateway.simulated-latency-ms=0")
@AutoConfigureMockMvc
class FoodOrderApiContractTest {

    private static final String VALID_ORDER = """
            {
              "customerId": "cust-1001",
              "deliveryAddress": {"street": "Peace Avenue 17", "district": "Sukhbaatar",
                                  "latitude": 47.9185, "longitude": 106.9176},
              "lines": [ {"sku": "BRG-001", "quantity": 1}, {"sku": "FRY-031", "quantity": 1} ]
            }
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode placeValidOrder() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_ORDER))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void post_order_returns_201_with_location_and_station_assignments() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_ORDER))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/orders/")))
                .andExpect(jsonPath("$.status").value("IN_KITCHEN"))
                .andExpect(jsonPath("$.paymentStatus").value("AUTHORIZED"))
                .andExpect(jsonPath("$.total").value(28000))
                .andExpect(jsonPath("$.lines", hasSize(2)))
                .andExpect(jsonPath("$.lines[1].station").value("FRYER"));
    }

    @Test
    void post_order_with_invalid_body_returns_400_problem_detail() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"\",\"lines\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void post_order_below_minimum_basket_returns_400() throws Exception {
        String tooSmall = VALID_ORDER.replace("""
                [ {"sku": "BRG-001", "quantity": 1}, {"sku": "FRY-031", "quantity": 1} ]""",
                """
                [ {"sku": "DRK-060", "quantity": 1} ]""");
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(tooSmall))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Minimum order subtotal")));
    }

    @Test
    void post_order_with_unknown_sku_returns_400() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_ORDER.replace("BRG-001", "NOPE-999")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Unknown menu item")));
    }

    @Test
    void get_existing_order_returns_200_and_unknown_returns_404() throws Exception {
        String id = placeValidOrder().get("orderId").asText();
        mvc.perform(get("/api/v1/orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(id));
        mvc.perform(get("/api/v1/orders/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"));
    }

    @Test
    void full_kitchen_flow_prepare_pickup_deliver() throws Exception {
        JsonNode order = placeValidOrder();
        String id = order.get("orderId").asText();
        String line1 = order.get("lines").get(0).get("lineId").asText();
        String line2 = order.get("lines").get(1).get("lineId").asText();

        mvc.perform(post("/api/v1/orders/{id}/lines/{line}/prepared", id, line1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_KITCHEN"));
        // same ticket bumped twice -> 409
        mvc.perform(post("/api/v1/orders/{id}/lines/{line}/prepared", id, line1))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/orders/{id}/lines/{line}/prepared", id, line2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY_FOR_PICKUP"));

        mvc.perform(post("/api/v1/orders/{id}/pickup", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courierId\":\"courier-77\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKED_UP"))
                .andExpect(jsonPath("$.courierId").value("courier-77"));
        mvc.perform(post("/api/v1/orders/{id}/delivery", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));
    }

    @Test
    void unknown_line_returns_404() throws Exception {
        String id = placeValidOrder().get("orderId").asText();
        mvc.perform(post("/api/v1/orders/{id}/lines/{line}/prepared", id, UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void pickup_before_ready_returns_409() throws Exception {
        String id = placeValidOrder().get("orderId").asText();
        mvc.perform(post("/api/v1/orders/{id}/pickup", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courierId\":\"courier-77\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Order state conflict"));
    }

    @Test
    void cancel_returns_204_then_cancel_again_returns_409() throws Exception {
        String id = placeValidOrder().get("orderId").asText();
        mvc.perform(delete("/api/v1/orders/{id}", id).param("reason", "changed my mind"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/orders/{id}", id)).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(delete("/api/v1/orders/{id}", id)).andExpect(status().isConflict());
    }

    @Test
    void cancel_after_food_prepared_returns_409() throws Exception {
        JsonNode order = placeValidOrder();
        String id = order.get("orderId").asText();
        mvc.perform(post("/api/v1/orders/{id}/lines/{line}/prepared", id, order.get("lines").get(0).get("lineId").asText()))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/orders/{id}", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("already prepared")));
    }

    @Test
    void station_load_and_menu_return_200() throws Exception {
        placeValidOrder();
        mvc.perform(get("/api/v1/kitchen/stations/load"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routingPolicy").value("LOAD_BALANCED"))
                .andExpect(jsonPath("$.queuedLinesPerStation.GRILL").exists());
        mvc.perform(get("/api/v1/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sku").value("BRG-001"));
    }

    @Test
    void openapi_contract_is_published() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi", containsString("3.")))
                .andExpect(jsonPath("$.paths['/api/v1/orders'].post").exists());
    }
}
