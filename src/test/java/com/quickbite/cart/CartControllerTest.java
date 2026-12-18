package com.quickbite.cart;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldAddItemAndRetrieveCart() throws Exception {
        String payload = """
                {
                  "menuItemId": "pho-bo-01",
                  "name": "Pho Bo Tai Chin",
                  "unitPrice": 55000,
                  "quantity": 2
                }
                """;

        mockMvc.perform(post("/api/v1/carts/user-101/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value("user-101"))
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(110000));

        mockMvc.perform(get("/api/v1/carts/user-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].menuItemId").value("pho-bo-01"));
    }
}
