package com.klu;

import com.klu.entity.Show;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class CinepassShowServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void seededShowsAndMovieFilterWork() throws Exception {
        mockMvc.perform(get("/shows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].screen").exists());

        mockMvc.perform(get("/shows/movie/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movieId").value(1));
    }

    @Test
    void createGetAndNotFoundShowWork() throws Exception {
        Show show = new Show(1L, "Laser IMAX 5", "CinePass Mall",
                LocalDate.now().plusDays(2), LocalTime.of(21, 0), 40, 300.0);

        mockMvc.perform(post("/shows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(show)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.screen").value("Laser IMAX 5"));

        mockMvc.perform(get("/shows/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidShowPayloadReturnsBadRequest() throws Exception {
        Show invalid = new Show();
        mockMvc.perform(post("/shows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.movieId").exists());
    }
}
