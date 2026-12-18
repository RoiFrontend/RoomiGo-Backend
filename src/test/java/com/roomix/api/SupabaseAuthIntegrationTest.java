package com.roomix.api;

import com.roomix.api.entity.User;
import com.roomix.api.exception.UnauthorizedException;
import com.roomix.api.payment.MercadoPagoClient;
import com.roomix.api.repository.UserRepository;
import com.roomix.api.security.google.GoogleIdentity;
import com.roomix.api.security.supabase.SupabaseTokenVerifier;
import com.roomix.api.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /api/v1/auth/supabase con un verificador simulado: la firma real del JWT se valida en SupabaseTokenVerifier. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-supabase;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class SupabaseAuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;

    @MockitoBean private SupabaseTokenVerifier supabaseVerifier;
    @MockitoBean private MercadoPagoClient mercadoPago;
    @MockitoBean private EmailService emailService;

    private String email;

    @BeforeEach
    void setUp() {
        email = "luis-" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        when(supabaseVerifier.verify(anyString())).thenReturn(
                new GoogleIdentity("sub-2", email, true, "Luis", "Huamán", null));
    }

    @Test
    void endpointExistsAndAsksForTheRoleOnFirstLogin() throws Exception {
        call("{\"credential\":\"jwt\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleRequired").value(true))
                .andExpect(jsonPath("$.data.profile.email").value(email));
        assertThat(userRepository.findByEmail(email)).isEmpty();
    }

    @Test
    void createsTheAccountWithTheProfileTheUserTyped() throws Exception {
        call("{\"credential\":\"jwt\",\"role\":\"ROLE_TENANT\",\"firstName\":\"Luis Alberto\",\"lastName\":\"Huaman\",\"phone\":\"987654321\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.user.role").value("ROLE_TENANT"));
        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getFirstName()).isEqualTo("Luis Alberto");
        assertThat(saved.getPhone()).isEqualTo("987654321");
    }

    @Test
    void existingAccountSignsInAgainWithoutChoosingARole() throws Exception {
        call("{\"credential\":\"jwt\",\"role\":\"ROLE_OWNER\"}").andExpect(status().isOk());
        User owner = userRepository.findByEmail(email).orElseThrow();
        call("{\"credential\":\"jwt\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.user.id").value(owner.getId()))
                .andExpect(jsonPath("$.data.session.user.role").value("ROLE_OWNER"))
                .andExpect(jsonPath("$.data.session.accessToken").isNotEmpty());
    }

    @Test
    void rejectsAnInvalidPhoneAndAnInvalidToken() throws Exception {
        call("{\"credential\":\"jwt\",\"role\":\"ROLE_TENANT\",\"phone\":\"123\"}").andExpect(status().isBadRequest());
        when(supabaseVerifier.verify(anyString())).thenThrow(new UnauthorizedException("La sesión de Google venció o no es válida."));
        call("{\"credential\":\"malo\"}").andExpect(status().isUnauthorized());
    }

    private ResultActions call(String json) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/supabase").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
