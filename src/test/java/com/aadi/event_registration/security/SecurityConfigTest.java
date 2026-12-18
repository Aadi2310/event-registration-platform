package com.aadi.event_registration.security;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.auth.service.JwtService;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Instant;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityConfigTest extends IntegrationTestBase {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository users;

    @Test
    void whenAccessingPublicEndpoints_thenNotUnauthorized() throws Exception {
        // Validation will fail (400 Bad Request) instead of 401 Unauthorized, meaning the requests are permitted.
        mockMvc.perform(post("/api/auth/register"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/login"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void whenAccessingMeWithoutToken_thenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenAccessingMeWithValidToken_thenReturnUserData() throws Exception {
        User user = users.saveAndFlush(User.builder()
                .name("Me")
                .email("me-" + java.util.UUID.randomUUID() + "@example.com")
                .password("test-password-hash")
                .role(Role.ORGANISER)
                .isVerified(true)
                .isActive(true)
                .createdAt(Instant.parse("2026-10-06T00:00:00Z"))
                .build());
        String token = jwtService.generateToken(user);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.role").value("ORGANISER"));
    }

    @Test
    void whenAccessingMeWithInvalidToken_thenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer invalid-token-here"))
                .andExpect(status().isUnauthorized());
    }
}
