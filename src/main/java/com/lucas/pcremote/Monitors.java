package com.lucas.pcremote;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.platform.win32.WinUser.HMONITOR;
import com.sun.jna.platform.win32.WinUser.MONITORINFO;
import com.sun.jna.platform.win32.WinUser.WINDOWPLACEMENT;
import com.sun.jna.win32.StdCallLibrary;

/**
 * Lista os monitores e move a janela ativa (a que está em foco no PC) entre eles.
 * Funciona com qualquer quantidade de monitores. Os monitores são numerados da esquerda
 * para a direita (e de cima para baixo, em caso de empate).
 */
final class Monitors {

    /** Dados enviados à página. Coordenadas em pixels do desktop virtual. */
    public record MonitorDto(int index, int left, int top, int width, int height, boolean primary, boolean current) {
    }

    private record Rect(int left, int top, int right, int bottom) {
        int width() {
            return right - left;
        }

        int height() {
            return bottom - top;
        }

        static Rect of(RECT r) {
            return new Rect(r.left, r.top, r.right, r.bottom);
        }
    }

    private record Mon(long handle, Rect rect, Rect work, boolean primary) {
    }

    /** Só para mudar a consciência de DPI da thread (coordenadas reais com monitores de DPI diferente). */
    public interface Dpi extends StdCallLibrary {
        Pointer SetThreadDpiAwarenessContext(Pointer context);
    }

    private static final int WINDOW_FLAGS = WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE;
    private static final long PER_MONITOR_AWARE_V2 = -4;
    private static final int EDGE_TOLERANCE_PX = 2;

    private Monitors() {
    }

    private static User32 u32() {
        Win32.requireWindows();
        return User32.INSTANCE;
    }

    // ---------------------------------------------------------------- API pública

    static List<MonitorDto> snapshot() {
        return withPerMonitorDpi(() -> {
            List<Mon> mons = enumerate();
            HWND window = activeWindow();
            int current = window == null ? -1 : indexOfWindowMonitor(mons, window);
            List<MonitorDto> out = new ArrayList<>();
            for (int i = 0; i < mons.size(); i++) {
                Mon m = mons.get(i);
                out.add(new MonitorDto(i + 1, m.rect().left(), m.rect().top(), m.rect().width(),
                        m.rect().height(), m.primary(), i == current));
            }
            return out;
        });
    }

    /** @param target número do monitor (1, 2, 3...) ou 0 para o próximo, voltando ao primeiro no fim. */
    static void moveActiveWindow(int target) {
        withPerMonitorDpi(() -> {
            List<Mon> mons = enumerate();
            if (mons.size() < 2) {
                throw new IllegalStateException("Só existe um monitor conectado.");
            }
            HWND window = activeWindow();
            if (window == null) {
                throw new IllegalStateException("Nenhuma janela ativa para mover.");
            }
            int current = Math.max(0, indexOfWindowMonitor(mons, window));
            int dest = target == 0 ? (current + 1) % mons.size() : target - 1;
            if (dest < 0 || dest >= mons.size()) {
                throw new IllegalArgumentException("Monitor inexistente: " + target);
            }
            if (dest != current) {
                place(window, mons.get(current), mons.get(dest));
            }
            return Boolean.TRUE;
        });
    }

    // ---------------------------------------------------------------- monitores e janela

    private static List<Mon> enumerate() {
        User32 user32 = u32();
        List<Mon> list = new ArrayList<>();
        WinUser.MONITORENUMPROC callback = (hMonitor, hdc, rect, lParam) -> {
            MONITORINFO info = new MONITORINFO();
            info.cbSize = info.size();
            if (user32.GetMonitorInfo(hMonitor, info).booleanValue()) {
                boolean primary = (info.dwFlags & WinUser.MONITORINFOF_PRIMARY) != 0;
                list.add(new Mon(Pointer.nativeValue(hMonitor.getPointer()), Rect.of(info.rcMonitor),
                        Rect.of(info.rcWork), primary));
            }
            return 1;
        };
        user32.EnumDisplayMonitors(null, null, callback, new LPARAM(0));
        list.sort(Comparator.comparingInt((Mon m) -> m.rect().left()).thenComparingInt(m -> m.rect().top()));
        return list;
    }

    /** Janela em foco, ignorando a área de trabalho e a barra de tarefas. */
    private static HWND activeWindow() {
        User32 user32 = u32();
        HWND window = user32.GetForegroundWindow();
        if (window == null) {
            return null;
        }
        char[] buffer = new char[256];
        int length = user32.GetClassName(window, buffer, buffer.length);
        String className = new String(buffer, 0, Math.max(length, 0));
        boolean shell = className.equals("Progman") || className.equals("WorkerW") || className.startsWith("Shell_");
        return shell ? null : window;
    }

    private static int indexOfWindowMonitor(List<Mon> mons, HWND window) {
        HMONITOR monitor = u32().MonitorFromWindow(window, WinUser.MONITOR_DEFAULTTONEAREST);
        if (monitor == null) {
            return -1;
        }
        long handle = Pointer.nativeValue(monitor.getPointer());
        for (int i = 0; i < mons.size(); i++) {
            if (mons.get(i).handle() == handle) {
                return i;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- mover

    private static void place(HWND window, Mon from, Mon to) {
        User32 user32 = u32();

        WINDOWPLACEMENT placement = new WINDOWPLACEMENT();
        placement.length = placement.size();
        boolean maximized = user32.GetWindowPlacement(window, placement).booleanValue()
                && placement.showCmd == WinUser.SW_SHOWMAXIMIZED;

        RECT raw = new RECT();
        user32.GetWindowRect(window, raw);
        Rect rect = Rect.of(raw);

        if (maximized) {
            // Restaura, leva para o monitor de destino e maximiza de novo lá.
            user32.ShowWindow(window, WinUser.SW_RESTORE);
            user32.GetWindowRect(window, raw);
            rect = Rect.of(raw);
            Rect area = to.work();
            int x = area.left() + (area.width() - rect.width()) / 2;
            int y = area.top() + (area.height() - rect.height()) / 2;
            setPosition(window, inside(x, y, rect.width(), rect.height(), area));
            user32.ShowWindow(window, WinUser.SW_MAXIMIZE);
            return;
        }

        if (coversMonitor(rect, from.rect())) {
            // Tela cheia sem borda (F11, por exemplo): ocupa o monitor de destino inteiro.
            setPosition(window, to.rect());
            return;
        }

        // Janela normal: mantém a posição relativa dentro do monitor.
        double relX = (rect.left() - from.rect().left()) / (double) from.rect().width();
        double relY = (rect.top() - from.rect().top()) / (double) from.rect().height();
        int x = to.rect().left() + (int) Math.round(relX * to.rect().width());
        int y = to.rect().top() + (int) Math.round(relY * to.rect().height());
        setPosition(window, inside(x, y, rect.width(), rect.height(), to.work()));
    }

    private static boolean coversMonitor(Rect window, Rect monitor) {
        return Math.abs(window.left() - monitor.left()) <= EDGE_TOLERANCE_PX
                && Math.abs(window.top() - monitor.top()) <= EDGE_TOLERANCE_PX
                && Math.abs(window.width() - monitor.width()) <= EDGE_TOLERANCE_PX
                && Math.abs(window.height() - monitor.height()) <= EDGE_TOLERANCE_PX;
    }

    /** Ajusta o retângulo para caber na área indicada (reduz se for maior, empurra se sair). */
    private static Rect inside(int x, int y, int width, int height, Rect area) {
        int w = Math.min(width, area.width());
        int h = Math.min(height, area.height());
        int left = Math.max(area.left(), Math.min(x, area.right() - w));
        int top = Math.max(area.top(), Math.min(y, area.bottom() - h));
        return new Rect(left, top, left + w, top + h);
    }

    private static void setPosition(HWND window, Rect target) {
        u32().SetWindowPos(window, null, target.left(), target.top(), target.width(), target.height(), WINDOW_FLAGS);
    }

    // ---------------------------------------------------------------- DPI

    private static volatile Dpi dpi;

    private static Dpi dpi() {
        Dpi local = dpi;
        if (local == null) {
            try {
                local = Native.load("user32", Dpi.class);
            } catch (Throwable e) {
                return null; // Windows muito antigo: segue sem ajustar o DPI
            }
            dpi = local;
        }
        return local;
    }

    /**
     * Executa a ação com a thread "ciente de DPI por monitor", para que as coordenadas dos monitores e
     * das janelas sejam reais mesmo com telas de escalas diferentes (100%, 125%, 150%...).
     */
    private static <T> T withPerMonitorDpi(Supplier<T> action) {
        u32(); // falha cedo (e com mensagem clara) fora do Windows
        Pointer previous = null;
        Dpi api = dpi();
        try {
            if (api != null) {
                previous = api.SetThreadDpiAwarenessContext(Pointer.createConstant(PER_MONITOR_AWARE_V2));
            }
        } catch (Throwable ignored) {
            // sem suporte: usa as coordenadas como vierem
        }
        try {
            return action.get();
        } finally {
            if (api != null && previous != null) {
                try {
                    api.SetThreadDpiAwarenessContext(previous);
                } catch (Throwable ignored) {
                    // nada a fazer
                }
            }
        }
    }
}
