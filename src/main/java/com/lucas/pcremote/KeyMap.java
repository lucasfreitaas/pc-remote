package com.lucas.pcremote;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Converte combinações como "ctrl+w" ou "alt+left" em códigos virtuais de tecla do Windows. */
final class KeyMap {

    static final int CTRL = 0x11;
    static final int ENTER = 0x0D;
    static final int V = 0x56;

    private static final Map<String, Integer> KEYS = new HashMap<>();

    static {
        KEYS.put("shift", 0x10);
        KEYS.put("ctrl", CTRL);
        KEYS.put("alt", 0x12);
        KEYS.put("win", 0x5B);
        KEYS.put("enter", ENTER);
        KEYS.put("esc", 0x1B);
        KEYS.put("space", 0x20);
        KEYS.put("backspace", 0x08);
        KEYS.put("tab", 0x09);
        KEYS.put("delete", 0x2E);
        KEYS.put("left", 0x25);
        KEYS.put("up", 0x26);
        KEYS.put("right", 0x27);
        KEYS.put("down", 0x28);
        KEYS.put("home", 0x24);
        KEYS.put("end", 0x23);
        KEYS.put("pageup", 0x21);
        KEYS.put("pagedown", 0x22);
        for (char c = 'a'; c <= 'z'; c++) {
            KEYS.put(String.valueOf(c), (int) Character.toUpperCase(c));
        }
        for (char c = '0'; c <= '9'; c++) {
            KEYS.put(String.valueOf(c), (int) c);
        }
        for (int i = 1; i <= 12; i++) {
            KEYS.put("f" + i, 0x70 + i - 1);
        }
    }

    private KeyMap() {
    }

    static int[] parse(String combo) {
        if (combo == null || combo.isBlank()) {
            throw new IllegalArgumentException("Combinação de teclas vazia.");
        }
        String[] parts = combo.toLowerCase(Locale.ROOT).split("\\+");
        if (parts.length > 4) {
            throw new IllegalArgumentException("Combinação longa demais.");
        }
        int[] vks = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            Integer vk = KEYS.get(parts[i].trim());
            if (vk == null) {
                throw new IllegalArgumentException("Tecla desconhecida: " + parts[i].trim());
            }
            vks[i] = vk;
        }
        return vks;
    }
}
