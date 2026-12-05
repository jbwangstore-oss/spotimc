package com.spotimc;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Liquid glass" ringan: tanpa shader blur, jadi hampir tidak makan FPS. */
public final class Glass {
    private Glass() {}

    public static int argb(int a, int r, int g, int b) {
        return (Math.max(0, Math.min(255, a)) & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    private static int mix(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Warna tint sekarang (RGB). Rainbow berubah warna pelan-pelan. */
    public static int tintRgb() {
        if (Config.tint == Config.RAINBOW) {
            double t = (System.currentTimeMillis() % 12000L) / 12000.0 * Math.PI * 2;
            int r = (int) (128 + 127 * Math.sin(t));
            int g = (int) (128 + 127 * Math.sin(t + 2.094));
            int b = (int) (128 + 127 * Math.sin(t + 4.188));
            return (r << 16) | (g << 8) | b;
        }
        return Config.TINT_RGB[Config.tint];
    }

    private static int inset(int row, int h, int r) {
        if (r <= 0) return 0;
        int d = row < r ? row : (row >= h - r ? h - 1 - row : r);
        if (d >= r) return 0;
        double dy = r - d - 0.5;
        return r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, Config.radius);
    }

    /** Panel kaca: dasar transparan bertint + kilau putih di atas + tepi terang. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius) {
        int r = Math.min(radius, Math.min(w, h) / 2);
        int base = mix(tintRgb(), 0x0E1016, 0.55f);
        int br = base >> 16 & 255, bg = base >> 8 & 255, bb = base & 255;
        int a0 = Config.opacity * 2;

        if (Config.lite) {
            g.fill(x + 1, y, x + w - 1, y + h, argb(a0 + 20, br, bg, bb));
            g.fill(x, y + 1, x + w, y + h - 1, argb(a0 + 20, br, bg, bb));
            g.fill(x + 2, y, x + w - 2, y + 1, argb(140, 255, 255, 255));
            return;
        }

        for (int i = 0; i < h; i++) {
            int in = inset(i, h, r);
            int x1 = x + in, x2 = x + w - in, yy = y + i;
            float t = i / (float) Math.max(1, h - 1);

            g.fill(x1, yy, x2, yy + 1, argb(a0 + (int) (40 * t), br, bg, bb));
            if (t < 0.5f) {
                g.fill(x1, yy, x2, yy + 1, argb((int) (46 * (1f - t * 2f)), 255, 255, 255));
            }
            int edge = argb(i < h / 2 ? 90 : 40, 255, 255, 255);
            g.fill(x1, yy, x1 + 1, yy + 1, edge);
            g.fill(x2 - 1, yy, x2, yy + 1, edge);
        }
        g.fill(x + r, y, x + w - r, y + 1, argb(150, 255, 255, 255));
        g.fill(x + r, y + h - 1, x + w - r, y + h, argb(50, 255, 255, 255));
    }

    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int hgt, float progress, int color) {
        g.fill(x, y, x + w, y + hgt, argb(70, 255, 255, 255));
        int filled = Math.round(w * Math.max(0f, Math.min(1f, progress)));
        if (filled > 0) g.fill(x, y, x + filled, y + hgt, color);
        g.fill(x + filled - 1, y - 1, x + filled + 2, y + hgt + 1, 0xFFFFFFFF);
    }

    /** Cover buatan: gradasi vertikal dari warna lagu. */
    public static void cover(GuiGraphicsExtractor g, int x, int y, int s, int rgb) {
        int light = mix(rgb, 0xFFFFFF, 0.25f);
        int dark = mix(rgb, 0x000000, 0.45f);
        for (int i = 0; i < s; i++) {
            g.fill(x, y + i, x + s, y + i + 1, 0xFF000000 | mix(light, dark, i / (float) s));
        }
        g.fill(x, y, x + s, y + 1, argb(110, 255, 255, 255));
    }
}
