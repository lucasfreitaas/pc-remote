package com.lucas.pcremote;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/** Mostra no console o endereço para abrir no celular. */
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
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        log.info("    http://{}:{}   ({})", addr.getHostAddress(), port, nif.getDisplayName());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Não consegui listar os IPs da rede: {}", e.getMessage());
        }
    }
}
