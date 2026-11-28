package com.klu;

import com.klu.dto.LoginRequest;
import com.klu.dto.LoginResponse;
import com.klu.dto.RegisterRequest;
import com.klu.exception.DuplicateResourceException;
import com.klu.exception.InvalidCredentialsException;
import com.klu.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class CinepassUserServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserService userService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void signupSigninAndProfileFlowWorks() throws Exception {
        RegisterRequest reg = new RegisterRequest("Alice", "alice@cinepass.com", "Secret@123");
        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@cinepass.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        LoginResponse login = userService.authenticate("alice@cinepass.com", "Secret@123");
        assertNotNull(login.getToken());

        mockMvc.perform(get("/users/me")
                        .header("Authorization", "Bearer " + login.getToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@cinepass.com"));
    }

    @Test
    void duplicateEmailThrowsConflict() throws Exception {
        RegisterRequest reg = new RegisterRequest("Bob", "bob@cinepass.com", "Secret@123");
        userService.register(reg.getName(), reg.getEmail(), reg.getPassword());

        assertThrows(DuplicateResourceException.class,
                () -> userService.register("Bob 2", "bob@cinepass.com", "Secret@123"));

        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidPasswordThrowsUnauthorized() throws Exception {
        assertThrows(InvalidCredentialsException.class,
                () -> userService.authenticate("demo@cinepass.com", "WrongPass"));

        mockMvc.perform(post("/users/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("demo@cinepass.com", "WrongPass"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validationRejectsInvalidSignupPayload() throws Exception {
        RegisterRequest invalid = new RegisterRequest("", "not-an-email", "123");
        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists());
    }
}
