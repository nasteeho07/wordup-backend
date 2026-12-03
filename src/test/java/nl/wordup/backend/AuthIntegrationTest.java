package nl.wordup.backend;

import nl.wordup.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    private static final String PASSWORD = "wachtwoord123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;


    private String uniek() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String json(String username, String email, String password) {
        return String.format(
                "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
                username, email, password);
    }

    private String loginJson(String email, String password) {
        return String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
    }

    private void registreer(String username, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(username, email, PASSWORD)))
                .andExpect(status().isCreated());
    }


    @Test
    void registreren_geeft201_enWachtwoordIsGehasht() throws Exception {
        String id = uniek();
        String email = "test" + id + "@test.nl";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("user" + id, email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String hash = userRepository.findByEmail(email).orElseThrow().getPasswordHash();
        assertTrue(hash.startsWith("$2"), "Wachtwoord moet met BCrypt gehasht zijn");
        assertNotEquals(PASSWORD, hash);
    }

    @Test
    void registreren_metDubbelEmail_geeft409() throws Exception {
        String id = uniek();
        String email = "dubbel" + id + "@test.nl";
        registreer("a" + id, email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("b" + id, email, PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    void registreren_wachtwoordGrenswaarden_7Af_8En9Goed() throws Exception {
        String id = uniek();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("g7" + id, "g7" + id + "@test.nl", "1234567")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("g8" + id, "g8" + id + "@test.nl", "12345678")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("g9" + id, "g9" + id + "@test.nl", "123456789")))
                .andExpect(status().isCreated());
    }

    @Test
    void naRegistratie_kanIkDirectInloggen() throws Exception {
        String id = uniek();
        String email = "direct" + id + "@test.nl";
        registreer("direct" + id, email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email));
    }
}