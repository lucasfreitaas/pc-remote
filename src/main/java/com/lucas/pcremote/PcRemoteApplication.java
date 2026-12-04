package com.lucas.pcremote;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PcRemoteApplication {

    public static void main(String[] args) {
        // Necessário para usar a área de transferência (digitar texto vindo do celular).
        System.setProperty("java.awt.headless", "false");
        SpringApplication.run(PcRemoteApplication.class, args);
    }
}
