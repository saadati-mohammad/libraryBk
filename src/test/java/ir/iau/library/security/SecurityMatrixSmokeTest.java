package ir.iau.library.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityMatrixSmokeTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void adminEndpointRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/admin/jobs")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicCatalogIsAccessible() throws Exception {
        mockMvc.perform(get("/api/public/books")).andExpect(status().isOk());
    }
}
