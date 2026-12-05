package com.lucas.pcremote;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/** Reiniciar e fechar o app (pela bandeja ou pelo celular). */
@Component
class AppLifecycle {

    private static final Logger log = LoggerFactory.getLogger(AppLifecycle.class);

    static final String NOT_A_JAR = "Reiniciar só funciona quando o app roda pelo .jar (instalar.bat). "
            + "Agora ele está rodando pelo Maven ou pela IDE.";

    private final ConfigurableApplicationContext context;

    AppLifecycle(ConfigurableApplicationContext context) {
        this.context = context;
    }

    /** O .jar que está rodando, ou null se for pelo Maven/IDE (aí não dá para reiniciar sozinho). */
    static Path runningJar() {
        return jarFrom(System.getProperty("java.class.path"));
    }

    static Path jarFrom(String classPath) {
        if (classPath == null || classPath.contains(File.pathSeparator)
                || !classPath.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            return null;
        }
        Path jar = Path.of(classPath).toAbsolutePath();
        return Files.isRegularFile(jar) ? jar : null;
    }

    /** javaw (sem janela de console) quando existir. */
    static Path launcher() {
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        Path javaw = bin.resolve("javaw.exe");
        if (Files.exists(javaw)) {
            return javaw;
        }
        return bin.resolve(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java");
    }

    /** A nova cópia espera esta terminar (--wait-pid) antes de abrir a porta. */
    static List<String> relaunchCommand(Path launcher, Path jar, long oldPid) {
        return List.of(launcher.toString(), "-jar", jar.toString(), "--wait-pid=" + oldPid);
    }

    boolean canRestart() {
        return runningJar() != null;
    }

    /** Reinicia em segundo plano: responde antes (o celular recebe o 204) e só então fecha. */
    void restartSoon() {
        if (!canRestart()) {
            throw new IllegalStateException(NOT_A_JAR);
        }
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(400);
                restart();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                log.error("Falha ao reiniciar", e);
            }
        }, "restart");
        t.setDaemon(false);
        t.start();
    }

    /** Abre uma nova cópia e fecha esta. Se não conseguir abrir a nova, nada é fechado. */
    void restart() {
        Path jar = runningJar();
        if (jar == null) {
            throw new IllegalStateException(NOT_A_JAR);
        }
        List<String> command = relaunchCommand(launcher(), jar, ProcessHandle.current().pid());
        try {
            new ProcessBuilder(command)
                    .directory(new File(System.getProperty("user.dir")))
                    .redirectOutput(Redirect.DISCARD)
                    .redirectError(Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui abrir a nova cópia: " + e.getMessage(), e);
        }
        log.info("Reiniciando o controle...");
        quit();
    }

    void quit() {
        int code = SpringApplication.exit(context, () -> 0);
        System.exit(code);
    }
}
