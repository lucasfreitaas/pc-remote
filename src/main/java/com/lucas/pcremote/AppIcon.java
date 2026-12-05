package com.lucas.pcremote;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Ícone do app (um controle remoto verde), desenhado em código para não depender de arquivo. */
final class AppIcon {

    private static final Color GREEN = new Color(0x3DA04F);

    private AppIcon() {
    }

    static BufferedImage create(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(GREEN);
        g.fillRoundRect(0, 0, size, size, size * 3 / 10, size * 3 / 10);

        int w = size * 36 / 100;
        int h = size * 74 / 100;
        int x = (size - w) / 2;
        int y = (size - h) / 2;
        g.setColor(Color.WHITE);
        g.fillRoundRect(x, y, w, h, w * 6 / 10, w * 6 / 10);

        g.setColor(GREEN);
        int big = Math.max(2, w * 42 / 100);
        g.fillOval(x + (w - big) / 2, y + h * 14 / 100, big, big);
        int small = Math.max(2, w * 22 / 100);
        int gap = Math.max(1, w * 10 / 100);
        int rowY = y + h * 58 / 100;
        g.fillOval(x + (w - 2 * small - gap) / 2, rowY, small, small);
        g.fillOval(x + (w - 2 * small - gap) / 2 + small + gap, rowY, small, small);
        g.fillOval(x + (w - 2 * small - gap) / 2, rowY + small + gap, small, small);
        g.fillOval(x + (w - 2 * small - gap) / 2 + small + gap, rowY + small + gap, small, small);

        g.dispose();
        return img;
    }
}
