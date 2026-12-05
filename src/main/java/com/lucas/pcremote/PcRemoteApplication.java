package com.lucas.pcremote;

import java.awt.GraphicsEnvironment;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.swing.JOptionPane;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.PortInUseException;

@SpringBootApplication
public class PcRemoteApplication {

    public static void main(String[] args) {
        // Necessário para a área de transferência (digitar texto do celular) e para o ícone da bandeja.
        System.setProperty("java.awt.headless", "false");

        waitForPreviousInstance(args);

        SpringApplication app = new SpringApplication(PcRemoteApplication.class);
        app.setDefaultProperties(Map.of(
                "remote.tray", "true",
                // Sem console (javaw), o log vai para um arquivo.
                "logging.file.name", AppSettings.defaultDir().resolve("pc-remote.log").toString()));
        try {
            app.run(args);
        } catch (Throwable e) {
            reportStartupFailure(e);
            System.exit(1);
        }
    }

    /** No reinício, a cópia nova espera a antiga fechar para poder usar a mesma porta. */
    private static void waitForPreviousInstance(String[] args) {
        for (String arg : args) {
            if (!arg.startsWith("--wait-pid=")) {
                continue;
            }
            try {
                long pid = Long.parseLong(arg.substring("--wait-pid=".length()));
                ProcessHandle.of(pid).ifPresent(handle -> {
                    try {
                        handle.onExit().get(20, TimeUnit.SECONDS);
                    } catch (Exception ignored) {
                        // segue em frente; se a porta ainda estiver ocupada o erro aparece
                    }
                });
            } catch (NumberFormatException ignored) {
                // argumento inválido: ignora
            }
        }
    }

    private static void reportStartupFailure(Throwable error) {
        String message = null;
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof PortInUseException inUse) {
                message = "O controle já está rodando (a porta " + inUse.getPort() + " está em uso).\n"
                        + "Procure o ícone na bandeja do Windows, perto do relógio.";
                break;
            }
        }
        if (message == null) {
            message = "Não consegui iniciar o controle:\n" + error.getMessage()
                    + "\n\nDetalhes em " + AppSettings.defaultDir().resolve("pc-remote.log");
        }
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println(message);
        } else {
            JOptionPane.showMessageDialog(null, message, "Controle do PC", JOptionPane.ERROR_MESSAGE);
        }
    }
}
