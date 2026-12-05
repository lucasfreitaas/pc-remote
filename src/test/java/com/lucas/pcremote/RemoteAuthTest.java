package com.lucas.pcremote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = {"remote.pin=4321",
        "remote.settings-dir=${java.io.tmpdir}/pc-remote-test-${random.uuid}"})
@AutoConfigureMockMvc
class RemoteAuthTest {

    @Autowired
    MockMvc mvc;

    private static RequestPostProcessor from(String ip) {
        return req -> {
            req.setRemoteAddr(ip);
            return req;
        };
    }

    @Test
    void semPinRetorna401() throws Exception {
        mvc.perform(get("/api/ping").with(from("192.168.1.10"))).andExpect(status().isUnauthorized());
    }

    @Test
    void pinCorretoLibera() throws Exception {
        mvc.perform(get("/api/ping").header("X-Pin", "4321").with(from("192.168.1.11")))
                .andExpect(status().isNoContent());
    }

    @Test
    void ipForaDaRedeLocalERecusado() throws Exception {
        mvc.perform(get("/api/ping").header("X-Pin", "4321").with(from("8.8.8.8")))
                .andExpect(status().isForbidden());
    }

    @Test
    void bloqueiaDepoisDeVariasFalhas() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/ping").header("X-Pin", "0000").with(from("192.168.1.12")))
                    .andExpect(status().isUnauthorized());
        }
        // Mesmo com o PIN certo, o IP fica bloqueado.
        mvc.perform(get("/api/ping").header("X-Pin", "4321").with(from("192.168.1.12")))
                .andExpect(status().is(429));
    }

    @Test
    void paginaEstaticaNaoPedePin() throws Exception {
        mvc.perform(get("/index.html").with(from("192.168.1.13"))).andExpect(status().isOk());
    }
}
