package com.lucas.pcremote;

import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;

/**
 * Acesso mínimo à user32.dll do Windows (teclado e mouse reais, incluindo teclas de mídia).
 * Em outros sistemas a classe carrega, mas qualquer uso lança IllegalStateException.
 */
public final class Win32 {

    public interface User32 extends StdCallLibrary {
        void keybd_event(byte vk, byte scan, int flags, ULONG_PTR extra);

        void mouse_event(int flags, int dx, int dy, int data, ULONG_PTR extra);
    }

    static final int KEYEVENTF_EXTENDEDKEY = 0x0001;
    static final int KEYEVENTF_KEYUP = 0x0002;

    static final int MOUSEEVENTF_MOVE = 0x0001;
    static final int MOUSEEVENTF_LEFTDOWN = 0x0002;
    static final int MOUSEEVENTF_LEFTUP = 0x0004;
    static final int MOUSEEVENTF_RIGHTDOWN = 0x0008;
    static final int MOUSEEVENTF_RIGHTUP = 0x0010;
    static final int MOUSEEVENTF_WHEEL = 0x0800;

    private static final User32 USER32 = load();

    private Win32() {
    }

    private static User32 load() {
        if (!isWindows()) {
            return null;
        }
        return Native.load("user32", User32.class);
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    static void requireWindows() {
        if (USER32 == null) {
            throw new IllegalStateException("Este controle só funciona no Windows.");
        }
    }

    /** Pressiona as teclas em ordem e solta na ordem inversa (ex.: Ctrl, W). */
    static void tapKeys(int... vks) {
        requireWindows();
        for (int vk : vks) {
            keyEvent(vk, 0);
        }
        for (int i = vks.length - 1; i >= 0; i--) {
            keyEvent(vks[i], KEYEVENTF_KEYUP);
        }
    }

    private static void keyEvent(int vk, int flags) {
        int f = flags | (isExtended(vk) ? KEYEVENTF_EXTENDEDKEY : 0);
        USER32.keybd_event((byte) vk, (byte) 0, f, new ULONG_PTR(0));
    }

    // Setas, Page Up/Down, End, Home e Delete são "teclas estendidas".
    private static boolean isExtended(int vk) {
        return (vk >= 0x21 && vk <= 0x28) || vk == 0x2E;
    }

    static void mouse(int flags, int dx, int dy, int data) {
        requireWindows();
        USER32.mouse_event(flags, dx, dy, data, new ULONG_PTR(0));
    }
}
