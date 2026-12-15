package com.lucas.pcremote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ScrollSmootherTest {

    private static List<Integer> drain(ScrollSmoother smoother, List<Integer> out) {
        for (int i = 0; i < 1000; i++) {
            smoother.tick();
        }
        return out;
    }

    @Test
    void pacoteGrandeSaiEmVariosPedacosSemPerderNada() {
        List<Integer> steps = new ArrayList<>();
        ScrollSmoother s = new ScrollSmoother(steps::add, false);
        s.add(480);
        drain(s, steps);

        assertEquals(480, steps.stream().mapToInt(Integer::intValue).sum());
        assertTrue(steps.size() > 8, "deveria sair em vários pedaços, saiu em " + steps.size());
        assertTrue(steps.get(0) <= 480 / 6, "o primeiro pedaço não pode ser o pacote inteiro");
        for (int i = 1; i < steps.size(); i++) {
            assertTrue(steps.get(i) <= steps.get(i - 1), "deve ir desacelerando");
        }
    }

    @Test
    void paraCimaTambemSomaCerto() {
        List<Integer> steps = new ArrayList<>();
        ScrollSmoother s = new ScrollSmoother(steps::add, false);
        s.add(-300);
        s.add(60);
        drain(s, steps);
        assertEquals(-240, steps.stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void filaTemLimite() {
        List<Integer> steps = new ArrayList<>();
        ScrollSmoother s = new ScrollSmoother(steps::add, false);
        s.add(1_000_000);
        drain(s, steps);
        assertEquals(ScrollSmoother.MAX_PENDING, steps.stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void falhaNoDestinoNaoRepeteParaSempre() {
        int[] calls = {0};
        ScrollSmoother s = new ScrollSmoother(step -> {
            calls[0]++;
            throw new IllegalStateException("fora do Windows");
        }, false);
        s.add(600);
        for (int i = 0; i < 50; i++) {
            s.tick();
        }
        assertEquals(1, calls[0]);
    }
}
