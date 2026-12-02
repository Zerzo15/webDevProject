package com.example.webApplication.Exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class InventoryExceptionHandlerTest {

    @RestController
    static class FailingController {
        @GetMapping("/out-of-stock")
        void outOfStock() {
            throw new InsufficientStockException(1, 2);
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @Test
    void outOfStockIsConflict() throws Exception {
        mvc.perform(get("/out-of-stock")).andExpect(status().isConflict());
    }
}
