package com.lucas.pcremote;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PinStoreTest {

    @TempDir
    Path dir;

    private PinStore store(String configured) {
        return new PinStore(new AppSettings(dir.toString()), configured);
    }

    @Test
    void semNenhumPinFicaTravado() {
        PinStore pins = store("CHANGE_ME");
        assertFalse(pins.isSet());
        assertFalse(pins.matches("CHANGE_ME"));
        assertFalse(pins.matches(""));
    }

    @Test
    void pinDeConfiguracaoLegadoEhMigradoParaOsArquivosDoUsuario() {
        assertTrue(store("4321").matches("4321"));
        // Na próxima execução vale o salvo, mesmo sem o valor de configuração.
        assertTrue(store("CHANGE_ME").matches("4321"));
    }

    @Test
    void pinSalvoVenceOValorDeConfiguracao() {
        store("4321").change("novo-pin");
        PinStore next = store("4321");
        assertTrue(next.matches("novo-pin"));
        assertFalse(next.matches("4321"));
    }

    @Test
    void trocaValeNaHoraESomeComOAntigo() {
        PinStore pins = store("4321");
        pins.change("  9876 ");
        assertTrue(pins.matches("9876"));
        assertFalse(pins.matches("4321"));
    }

    @Test
    void recusaPinInvalido() {
        PinStore pins = store("4321");
        assertThrows(IllegalArgumentException.class, () -> pins.change("123"));
        assertThrows(IllegalArgumentException.class, () -> pins.change("   "));
        assertThrows(IllegalArgumentException.class, () -> pins.change("CHANGE_ME"));
        assertThrows(IllegalArgumentException.class, () -> pins.change("x".repeat(65)));
        assertTrue(pins.matches("4321")); // o antigo continua valendo
    }
}
