package com.klu;

import com.klu.entity.Movie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class CinepassMovieServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void seededMoviesAndSearchWork() throws Exception {
        mockMvc.perform(get("/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").exists());

        mockMvc.perform(get("/movies/search").param("genre", "Sci-Fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].genre").value("Sci-Fi"));
    }

    @Test
    void createUpdateAndDeleteMovieWork() throws Exception {
        Movie movie = new Movie("Inception", "Sci-Fi", "English", 148, "Dream heist thriller", "UA", null);

        String response = mockMvc.perform(post("/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(movie)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Inception"))
                .andReturn().getResponse().getContentAsString();

        Movie created = objectMapper.readValue(response, Movie.class);
        created.setTitle("Inception: Special Edition");

        mockMvc.perform(put("/movies/" + created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(created)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Inception: Special Edition"));

        mockMvc.perform(delete("/movies/" + created.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/movies/" + created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidMoviePayloadReturnsBadRequest() throws Exception {
        Movie invalid = new Movie("", "", "", -10, "", "", null);
        mockMvc.perform(post("/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.title").exists());
    }
}
