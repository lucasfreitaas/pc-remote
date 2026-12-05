package com.lucas.pcremote;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configurações do usuário (PIN etc.), guardadas fora do projeto em
 * {@code %APPDATA%\pc-remote\settings.properties}. Assim o PIN não vai para o Git
 * e sobrevive a um {@code mvn clean}.
 */
@Component
class AppSettings {

    private final Path dir;
    private final Path file;

    AppSettings(@Value("${remote.settings-dir:}") String dir) {
        this.dir = dir == null || dir.isBlank() ? defaultDir() : Path.of(dir);
        this.file = this.dir.resolve("settings.properties");
    }

    static Path defaultDir() {
        String appData = System.getenv("APPDATA");
        return appData != null && !appData.isBlank()
                ? Path.of(appData, "pc-remote")
                : Path.of(System.getProperty("user.home"), ".pc-remote");
    }

    Path dir() {
        return dir;
    }

    synchronized String get(String key) {
        return load().getProperty(key);
    }

    synchronized void put(String key, String value) {
        Properties props = load();
        props.setProperty(key, value);
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve("settings.properties.tmp");
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                props.store(out, "pc-remote");
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui salvar as configurações em " + file + ": " + e.getMessage(), e);
        }
    }

    private Properties load() {
        Properties props = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException("Não consegui ler " + file + ": " + e.getMessage(), e);
            }
        }
        return props;
    }
}
