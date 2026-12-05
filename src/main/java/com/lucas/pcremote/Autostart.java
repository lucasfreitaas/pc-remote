package com.lucas.pcremote;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Component;

/**
 * "Iniciar com o Windows": coloca um pequeno script (.vbs) na pasta Inicializar do usuário.
 * O script abre o .jar com javaw e janela oculta, então nenhum cmd aparece.
 */
@Component
class Autostart {

    private static final String SCRIPT_NAME = "pc-remote.vbs";

    static Path scriptPath() {
        String appData = System.getenv("APPDATA");
        if (appData == null || appData.isBlank()) {
            return null;
        }
        return Path.of(appData, "Microsoft", "Windows", "Start Menu", "Programs", "Startup", SCRIPT_NAME);
    }

    static String script(Path launcher, Path jar, Path workDir) {
        return "' Criado pelo pc-remote. Apague este arquivo (ou desmarque no app) para não iniciar com o Windows.\r\n"
                + "Set sh = CreateObject(\"WScript.Shell\")\r\n"
                + "sh.CurrentDirectory = \"" + workDir + "\"\r\n"
                + "sh.Run \"\"\"" + launcher + "\"\" -jar \"\"" + jar + "\"\"\", 0, False\r\n";
    }

    /** Só dá para configurar quando o app roda pelo .jar (precisa do caminho dele). */
    boolean available() {
        return scriptPath() != null && AppLifecycle.runningJar() != null;
    }

    boolean enabled() {
        Path script = scriptPath();
        return script != null && Files.exists(script);
    }

    void enable() {
        Path script = scriptPath();
        Path jar = AppLifecycle.runningJar();
        if (script == null || jar == null) {
            throw new IllegalStateException("Iniciar com o Windows só funciona quando o app roda pelo .jar (instalar.bat).");
        }
        String content = script(AppLifecycle.launcher(), jar, jar.getParent());
        // Unicode com BOM: o Windows Script Host lê direito caminhos com acento.
        byte[] body = content.getBytes(StandardCharsets.UTF_16LE);
        byte[] data = new byte[body.length + 2];
        data[0] = (byte) 0xFF;
        data[1] = (byte) 0xFE;
        System.arraycopy(body, 0, data, 2, body.length);
        try {
            Files.createDirectories(script.getParent());
            Files.write(script, data);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui criar o atalho de inicialização: " + e.getMessage(), e);
        }
    }

    void disable() {
        Path script = scriptPath();
        if (script == null) {
            return;
        }
        try {
            Files.deleteIfExists(script);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui remover o atalho de inicialização: " + e.getMessage(), e);
        }
    }
}
