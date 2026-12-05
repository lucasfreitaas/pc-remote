package com.lucas.pcremote;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/** Quem usou o controle há pouco (para o painel mostrar "1 celular conectado") e desde quando o app está no ar. */
@Component
class Activity {

    record Seen(String ip, Instant at) {
    }

    private final Instant started = Instant.now();
    private final Map<String, Instant> seen = new ConcurrentHashMap<>();

    /** Chamado a cada requisição com PIN válido. */
    void record(String ip) {
        seen.put(ip, Instant.now());
    }

    Instant startedAt() {
        return started;
    }

    /** IPs com PIN válido dentro da janela, do mais recente para o mais antigo. */
    List<Seen> recent(Duration window) {
        Instant limit = Instant.now().minus(window);
        seen.values().removeIf(at -> at.isBefore(limit.minus(Duration.ofHours(1)))); // não deixa crescer
        return seen.entrySet().stream()
                .filter(e -> !e.getValue().isBefore(limit))
                .map(e -> new Seen(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(Seen::at).reversed())
                .toList();
    }
}
