package com.example.webApplication.Exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Chay khong can database: dung mot controller gia de tao tung loai loi. */
class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @RestController
    static class FailingController {
        @GetMapping("/items/{id}")
        String item(@PathVariable long id) {
            return "ok";
        }

        @PostMapping("/items")
        String create(@RequestBody Map<String, Object> body) {
            return "ok";
        }

        @GetMapping("/search")
        String search(@RequestParam String keyword) {
            return "ok";
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("Table 'web_db.users' doesn't exist");
        }
    }

    @Test
    void wrongPathTypeIsBadRequestWithoutJavaDetails() throws Exception {
        mvc.perform(get("/items/abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value for id"));
    }

    @Test
    void brokenJsonIsBadRequest() throws Exception {
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Request body is not valid"));
    }

    @Test
    void springClientErrorsKeepTheirStatus() throws Exception {
        mvc.perform(post("/boom")).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/search")).andExpect(status().isBadRequest());
        mvc.perform(post("/items").contentType(MediaType.TEXT_PLAIN).content("x"))
            .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void unexpectedErrorHidesInternalMessage() throws Exception {
        mvc.perform(get("/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("Please try again later"));
    }
}
