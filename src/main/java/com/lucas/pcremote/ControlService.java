package com.lucas.pcremote;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
class ControlService {

    private static final int MAX_MOVE = 300;
    private static final int MAX_SCROLL = 30;
    private static final int MAX_TEXT = 500;
    private static final int SHUTDOWN_DELAY_SECONDS = 15;

    /** Rolagem sai em pedaços pequenos e regulares (ver {@link ScrollSmoother}). */
    private final ScrollSmoother scroller =
            new ScrollSmoother(step -> Win32.mouse(Win32.MOUSEEVENTF_WHEEL, 0, 0, -step));

    // Códigos virtuais das teclas de mídia do Windows.
    private static final Map<String, Integer> MEDIA = Map.of(
            "mute", 0xAD,
            "volume_down", 0xAE,
            "volume_up", 0xAF,
            "next", 0xB0,
            "prev", 0xB1,
            "stop", 0xB2,
            "play_pause", 0xB3);

    void moveMouse(int dx, int dy) {
        int x = Math.max(-MAX_MOVE, Math.min(MAX_MOVE, dx));
        int y = Math.max(-MAX_MOVE, Math.min(MAX_MOVE, dy));
        Win32.mouse(Win32.MOUSEEVENTF_MOVE, x, y, 0);
    }

    void click(String button) {
        if (button == null) {
            throw new IllegalArgumentException("Botão não informado.");
        }
        switch (button) {
            case "left" -> leftClick();
            case "double" -> {
                leftClick();
                leftClick();
            }
            case "right" -> Win32.mouse(Win32.MOUSEEVENTF_RIGHTDOWN | Win32.MOUSEEVENTF_RIGHTUP, 0, 0, 0);
            default -> throw new IllegalArgumentException("Botão inválido: " + button);
        }
    }

    private void leftClick() {
        Win32.mouse(Win32.MOUSEEVENTF_LEFTDOWN | Win32.MOUSEEVENTF_LEFTUP, 0, 0, 0);
    }

    /** amount positivo rola para baixo, negativo para cima (em "cliques" da roda). */
    void scroll(int amount) {
        scrollDelta(amount * 120);
    }

    /** Rolagem fina: 120 = um clique da roda; positivo rola para baixo. */
    void scrollDelta(int delta) {
        Win32.requireWindows();
        int limit = MAX_SCROLL * 120;
        int d = Math.max(-limit, Math.min(limit, delta));
        if (d != 0) {
            scroller.add(d);
        }
    }

    void key(String combo) {
        Win32.tapKeys(KeyMap.parse(combo));
    }

    /** Digita texto (inclusive acentos) colando via área de transferência. */
    void text(String text, boolean enter) {
        if (text == null || text.isEmpty() || text.length() > MAX_TEXT) {
            throw new IllegalArgumentException("Texto vazio ou maior que " + MAX_TEXT + " caracteres.");
        }
        Win32.requireWindows();
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        pause(60);
        Win32.tapKeys(KeyMap.CTRL, KeyMap.V);
        if (enter) {
            pause(60);
            Win32.tapKeys(KeyMap.ENTER);
        }
    }

    void media(String action) {
        Integer vk = MEDIA.get(action);
        if (vk == null) {
            throw new IllegalArgumentException("Ação de mídia inválida: " + action);
        }
        Win32.tapKeys(vk);
    }

    void open(String url) {
        URI uri;
        try {
            uri = new URI(url == null ? "" : url.trim());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL inválida.");
        }
        String scheme = uri.getScheme();
        boolean web = "http".equals(scheme) || "https".equals(scheme);
        if (!web || uri.getHost() == null) {
            throw new IllegalArgumentException("Só é permitido abrir endereços http(s).");
        }
        run("rundll32", "url.dll,FileProtocolHandler", uri.toString());
    }

    void power(String action) {
        switch (action) {
            case "shutdown" -> run("shutdown", "/s", "/t", String.valueOf(SHUTDOWN_DELAY_SECONDS));
            case "cancel" -> run("shutdown", "/a");
            case "lock" -> run("rundll32.exe", "user32.dll,LockWorkStation");
            default -> throw new IllegalArgumentException("Ação de energia inválida: " + action);
        }
    }

    List<Monitors.MonitorDto> monitors() {
        return Monitors.snapshot();
    }

    /** Move a janela ativa para o monitor {@code target} (1, 2, 3...) ou para o próximo se for 0. */
    void moveWindow(int target) {
        Monitors.moveActiveWindow(target);
    }

    private void run(String... command) {
        Win32.requireWindows();
        try {
            new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
