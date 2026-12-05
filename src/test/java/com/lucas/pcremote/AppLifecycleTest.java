package com.lucas.pcremote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppLifecycleTest {

    @TempDir
    Path dir;

    @Test
    void reconheceApenasUmJarUnicoNoClasspath() throws IOException {
        Path jar = Files.createFile(dir.resolve("pc-remote.jar"));
        assertEquals(jar.toAbsolutePath(), AppLifecycle.jarFrom(jar.toString()));
        // Rodando pelo Maven/IDE: vários itens, ou uma pasta de classes.
        assertNull(AppLifecycle.jarFrom(jar + File.pathSeparator + "outro.jar"));
        assertNull(AppLifecycle.jarFrom(dir.resolve("classes").toString()));
        assertNull(AppLifecycle.jarFrom(dir.resolve("nao-existe.jar").toString()));
        assertNull(AppLifecycle.jarFrom(null));
    }

    @Test
    void comandoDeReinicioEsperaOProcessoAntigo() {
        List<String> cmd = AppLifecycle.relaunchCommand(Path.of("javaw.exe"), Path.of("pc-remote.jar"), 1234);
        assertEquals(List.of("javaw.exe", "-jar", "pc-remote.jar", "--wait-pid=1234"), cmd);
    }

    @Test
    void scriptDeInicializacaoAbreOJarSemJanela() {
        String vbs = Autostart.script(Path.of("C:\\java\\bin\\javaw.exe"), Path.of("C:\\app\\pc-remote.jar"), Path.of("C:\\app"));
        assertTrue(vbs.contains("sh.Run \"\"\"C:\\java\\bin\\javaw.exe\"\" -jar \"\"C:\\app\\pc-remote.jar\"\"\", 0, False"));
        assertTrue(vbs.contains("sh.CurrentDirectory = \"C:\\app\""));
    }
}
