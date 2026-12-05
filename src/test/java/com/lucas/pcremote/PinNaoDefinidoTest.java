package com.lucas.pcremote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = {"remote.pin=CHANGE_ME",
        "remote.settings-dir=${java.io.tmpdir}/pc-remote-test-${random.uuid}"})
@AutoConfigureMockMvc
class PinNaoDefinidoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    PinStore pins;

    private static RequestPostProcessor from(String ip) {
        return req -> {
            req.setRemoteAddr(ip);
            return req;
        };
    }

    @Test
    void semPinFicaTravadoEDepoisDeDefinirLibera() throws Exception {
        mvc.perform(get("/api/ping").header("X-Pin", "CHANGE_ME").with(from("192.168.1.20")))
                .andExpect(status().isServiceUnavailable());

        pins.change("abcd1234");

        mvc.perform(get("/api/ping").header("X-Pin", "abcd1234").with(from("192.168.1.21")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/ping").header("X-Pin", "CHANGE_ME").with(from("192.168.1.22")))
                .andExpect(status().isUnauthorized());
    }
}
