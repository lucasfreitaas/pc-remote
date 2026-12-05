package com.lucas.pcremote;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Guarda o PIN em memória e em {@link AppSettings}. Pode ser trocado com o app rodando.
 * <p>
 * Na primeira execução, se houver um PIN em {@code remote.pin} / variável REMOTE_PIN e ainda
 * nada salvo, ele é copiado para as configurações. Sem nenhum PIN o app sobe "travado"
 * (a API responde 503) até o PIN ser definido pelo ícone da bandeja.
 */
@Component
class PinStore {

    static final int MIN_LENGTH = 4;
    static final int MAX_LENGTH = 64;
    private static final String PLACEHOLDER = "CHANGE_ME";

    private final AppSettings settings;
    private volatile byte[] pin; // null = ainda não definido

    PinStore(AppSettings settings, @Value("${remote.pin:}") String configured) {
        this.settings = settings;
        String saved = settings.get("pin");
        if (usable(saved)) {
            pin = bytes(saved);
        } else if (usable(configured)) {
            pin = bytes(configured);
            try {
                settings.put("pin", configured);
            } catch (UncheckedIOException ignored) {
                // sem permissão para gravar: o PIN continua valendo nesta execução
            }
        }
    }

    boolean isSet() {
        return pin != null;
    }

    boolean matches(String sent) {
        byte[] current = pin;
        return current != null && sent != null
                && MessageDigest.isEqual(current, sent.getBytes(StandardCharsets.UTF_8));
    }

    /** Troca o PIN (vale na hora e fica salvo). */
    void change(String newPin) {
        String value = newPin == null ? "" : newPin.trim();
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("O PIN deve ter entre " + MIN_LENGTH + " e " + MAX_LENGTH + " caracteres.");
        }
        if (PLACEHOLDER.equals(value)) {
            throw new IllegalArgumentException("Escolha um PIN diferente de " + PLACEHOLDER + ".");
        }
        settings.put("pin", value); // se falhar, o PIN antigo continua valendo
        pin = bytes(value);
    }

    private static boolean usable(String value) {
        return value != null && !value.isBlank() && !PLACEHOLDER.equals(value);
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
