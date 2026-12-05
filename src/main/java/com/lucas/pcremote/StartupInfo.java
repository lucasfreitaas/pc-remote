package com.lucas.pcremote;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/** Registra no log o endereço para abrir no celular. */
@Component
class StartupInfo implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(StartupInfo.class);

    private final int port;

    StartupInfo(@Value("${server.port}") int port) {
        this.port = port;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        log.info("=== Controle do PC no ar. No celular (mesmo Wi-Fi), abra: ===");
        for (String url : NetworkInfo.urls(port)) {
            log.info("    {}", url);
        }
    }
}
