package com.lucas.pcremote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class ActivityTest {

    @Test
    void listaQuemUsouRecentementeOMaisNovoPrimeiro() throws InterruptedException {
        Activity activity = new Activity();
        assertTrue(activity.recent(Duration.ofMinutes(2)).isEmpty());

        activity.record("192.168.1.10");
        Thread.sleep(5);
        activity.record("192.168.1.11");
        activity.record("192.168.1.10");

        var recent = activity.recent(Duration.ofMinutes(2));
        assertEquals(2, recent.size());
        assertEquals("192.168.1.10", recent.get(0).ip());
        assertTrue(activity.recent(Duration.ZERO).isEmpty());
    }

    @Test
    void formataTempos() {
        assertEquals("menos de 1 min", ControlWindow.formatUptime(Duration.ofSeconds(30)));
        assertEquals("5 min", ControlWindow.formatUptime(Duration.ofMinutes(5)));
        assertEquals("2 h 15 min", ControlWindow.formatUptime(Duration.ofMinutes(135)));
        assertEquals("1 d 3 h", ControlWindow.formatUptime(Duration.ofHours(27)));
        assertEquals("12 s", ControlWindow.formatAgo(Duration.ofSeconds(12)));
        assertEquals("3 min", ControlWindow.formatAgo(Duration.ofSeconds(200)));
    }
}
