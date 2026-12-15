package com.lucas.pcremote;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/**
 * Suaviza a rolagem no PC. O celular manda a rolagem em pacotes (a rede do Wi-Fi não é regular),
 * e um pacote grande virava um "pulo" na tela. Aqui os pacotes entram numa fila e saem em pedaços
 * pequenos a cada poucos milissegundos, então a rolagem anda fluida mesmo com a rede oscilando.
 * <p>
 * Unidade: 120 = um "clique" da roda do mouse; positivo = para baixo.
 */
final class ScrollSmoother {

    static final int TICK_MS = 8;
    static final int MIN_STEP = 8;          // nunca emite menos que isso (a não ser o que sobrar)
    static final int MAX_PENDING = 120 * 60; // limite da fila: 60 cliques

    private final AtomicInteger pending = new AtomicInteger();
    private final IntConsumer sink;

    ScrollSmoother(IntConsumer sink) {
        this(sink, true);
    }

    /** {@code start = false} é para testes: o relógio fica por conta de quem chama {@link #tick()}. */
    ScrollSmoother(IntConsumer sink, boolean start) {
        this.sink = sink;
        if (start) {
            ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "scroll-smoother");
                t.setDaemon(true);
                return t;
            });
            executor.scheduleWithFixedDelay(this::tick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
        }
    }

    /** Soma à fila (positivo = para baixo). */
    void add(int delta) {
        pending.updateAndGet(p -> Math.max(-MAX_PENDING, Math.min(MAX_PENDING, p + delta)));
    }

    /** Emite o próximo pedaço da fila. */
    void tick() {
        int p = pending.get();
        if (p == 0) {
            return;
        }
        int step = nextStep(p);
        pending.addAndGet(-step);
        try {
            sink.accept(step);
        } catch (RuntimeException e) {
            pending.set(0); // não deixa uma falha (ex.: fora do Windows) repetir para sempre
        }
    }

    /** Cerca de 1/6 do que falta por vez: começa rápido e vai desacelerando, sem "pulo". */
    static int nextStep(int pending) {
        int abs = Math.abs(pending);
        int step = Math.max(Math.min(abs, MIN_STEP), abs / 6);
        return pending < 0 ? -step : step;
    }
}
