package ir.iau.library.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.password-reset.enabled=true", "app.password-reset.public-url=", "spring.mail.from="
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetUnconfiguredIntegrationTest {
    @Autowired MockMvc mvc;

    @Test
    void unconfiguredRecoveryRejectsAllAddressesIdentically() throws Exception {
        var first = mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@example.test\"}"))
                .andExpect(status().isServiceUnavailable()).andReturn();
        var second = mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"unknown@example.test\"}"))
                .andExpect(status().isServiceUnavailable()).andReturn();
        assertThat(first.getResponse().getContentAsString()).isEqualTo(second.getResponse().getContentAsString());
    }
}
