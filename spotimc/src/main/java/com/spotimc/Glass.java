package com.spotimc;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Liquid glass" ringan: tanpa shader blur. Ada kilau bergerak, tepi bercahaya, dan aksen warna. */
public final class Glass {
    private Glass() {}

    /** Pengali transparansi global, dipakai untuk animasi fade. */
    public static float ALPHA = 1f;

    public static int argb(int a, int r, int g, int b) {
        int aa = (int) (Math.max(0, Math.min(255, a)) * ALPHA);
        return (aa & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    /** Terapkan ALPHA ke warna ARGB yang sudah jadi. */
    public static int fade(int c) {
        int a = (int) ((c >>> 24) * ALPHA);
        return (a & 255) << 24 | (c & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static float ease(float t) {
        t = Math.max(0f, Math.min(1f, t));
        float u = 1f - t;
        return 1f - u * u * u;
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
        panel(g, x, y, w, h, Config.radius, -1);
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius) {
        panel(g, x, y, w, h, radius, -1);
    }

    /** Panel kaca. accent >= 0 memberi rona warna di bagian bawah (mis. warna cover). */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int accent) {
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

        long now = System.currentTimeMillis();
        boolean anim = Config.animations;
        double sweep = ((now % 7000L) / 7000.0) * (w + 120) - 60;
        int ar = accent >= 0 ? accent >> 16 & 255 : 0;
        int ag = accent >= 0 ? accent >> 8 & 255 : 0;
        int ab = accent >= 0 ? accent & 255 : 0;

        for (int i = 0; i < h; i++) {
            int in = inset(i, h, r);
            int x1 = x + in, x2 = x + w - in, yy = y + i;
            float t = i / (float) Math.max(1, h - 1);

            g.fill(x1, yy, x2, yy + 1, argb(a0 + (int) (40 * t), br, bg, bb));
            if (t < 0.55f) {
                g.fill(x1, yy, x2, yy + 1, argb((int) (54 * (1f - t / 0.55f)), 255, 255, 255));
            }
            if (accent >= 0 && t > 0.45f) {
                g.fill(x1, yy, x2, yy + 1, argb((int) (60 * ((t - 0.45f) / 0.55f)), ar, ag, ab));
            }
            if (anim) {
                double c = sweep - i * 0.8;
                int b1 = Math.max(x1 + 1, x + (int) (c - 12));
                int b2 = Math.min(x2 - 1, x + (int) (c + 12));
                if (b2 > b1) g.fill(b1, yy, b2, yy + 1, argb(16, 255, 255, 255));
                int c1 = Math.max(x1 + 1, x + (int) (c - 4));
                int c2 = Math.min(x2 - 1, x + (int) (c + 4));
                if (c2 > c1) g.fill(c1, yy, c2, yy + 1, argb(18, 255, 255, 255));
            }
            int edge = argb(i < h / 2 ? 100 : 44, 255, 255, 255);
            g.fill(x1, yy, x1 + 1, yy + 1, edge);
            g.fill(x2 - 1, yy, x2, yy + 1, edge);
        }
        g.fill(x + r, y, x + w - r, y + 1, argb(170, 255, 255, 255));
        g.fill(x + r + 1, y + 1, x + w - r - 1, y + 2, argb(40, 255, 255, 255));
        g.fill(x + r, y + h - 1, x + w - r, y + h, argb(56, 255, 255, 255));
    }

    /** Chip / tombol kecil bergaya kaca. hover & on bernilai 0..1. */
    public static void chip(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, float on, int accent) {
        int r = Math.min(5, Math.min(w, h) / 2);
        for (int i = 0; i < h; i++) {
            int in = inset(i, h, r);
            int x1 = x + in, x2 = x + w - in, yy = y + i;
            float t = i / (float) Math.max(1, h - 1);
            g.fill(x1, yy, x2, yy + 1, argb((int) (22 + 34 * hover + 14 * (1 - t)), 255, 255, 255));
            if (on > 0.01f) {
                g.fill(x1, yy, x2, yy + 1, argb((int) (120 * on), accent >> 16 & 255, accent >> 8 & 255, accent & 255));
            }
            int edge = argb((int) (50 + 60 * hover), 255, 255, 255);
            g.fill(x1, yy, x1 + 1, yy + 1, edge);
            g.fill(x2 - 1, yy, x2, yy + 1, edge);
        }
        g.fill(x + r, y, x + w - r, y + 1, argb((int) (90 + 80 * hover), 255, 255, 255));
        g.fill(x + r, y + h - 1, x + w - r, y + h, argb(30, 255, 255, 255));
    }

    /** Bar progress / slider tipis dengan titik penanda. */
    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int hgt, float progress, int color) {
        g.fill(x, y, x + w, y + hgt, argb(70, 255, 255, 255));
        int filled = Math.round(w * Math.max(0f, Math.min(1f, progress)));
        if (filled > 0) g.fill(x, y, x + filled, y + hgt, fade(color));
        g.fill(x + filled - 2, y - 2, x + filled + 3, y + hgt + 2, argb(255, 255, 255, 255));
    }

    /** Cover buatan: gradasi + sudut membulat + kilau diagonal bergerak. */
    public static void cover(GuiGraphicsExtractor g, int x, int y, int s, int rgb, int radius) {
        int light = mix(rgb, 0xFFFFFF, 0.28f);
        int dark = mix(rgb, 0x000000, 0.50f);
        double glare = ((System.currentTimeMillis() % 4500L) / 4500.0) * (s * 2.2) - s * 0.6;
        boolean anim = Config.animations;
        for (int i = 0; i < s; i++) {
            int in = inset(i, s, radius);
            int x1 = x + in, x2 = x + s - in;
            g.fill(x1, y + i, x2, y + i + 1, fade(0xFF000000 | mix(light, dark, i / (float) s)));
            if (anim) {
                double c = glare - i;
                int b1 = Math.max(x1, x + (int) (c - 10));
                int b2 = Math.min(x2, x + (int) (c + 10));
                if (b2 > b1) g.fill(b1, y + i, b2, y + i + 1, argb(46, 255, 255, 255));
            }
        }
        g.fill(x + radius, y, x + s - radius, y + 1, argb(120, 255, 255, 255));
    }

    /** Visualizer buatan (simulasi, bukan analisis audio asli). */
    public static void bars(GuiGraphicsExtractor g, int x, int baseY, int w, int maxH, boolean playing, int count, int color) {
        long t = System.currentTimeMillis();
        int gap = 2;
        int bw = Math.max(2, (w - gap * (count - 1)) / count);
        for (int k = 0; k < count; k++) {
            double a = Math.abs(Math.sin(t / (150.0 + k * 31) + k * 1.3) * Math.cos(t / 310.0 + k * 0.7));
            int hh = playing ? 2 + (int) ((maxH - 2) * (0.2 + 0.8 * a)) : 2;
            int bx = x + k * (bw + gap);
            g.fill(bx, baseY - hh, bx + bw, baseY, argb(190, color >> 16 & 255, color >> 8 & 255, color & 255));
        }
    }

    // ---------- ikon dari fill ----------

    public static void iconPlay(GuiGraphicsExtractor g, int cx, int cy, int s, int color) {
        int w = Math.max(3, s * 3 / 4);
        int x0 = cx - w / 3;
        for (int c = 0; c < w; c++) {
            int hh = Math.max(1, (int) (s * (1.0 - (double) c / w)));
            int top = cy - hh / 2;
            g.fill(x0 + c, top, x0 + c + 1, top + hh, fade(color));
        }
    }

    public static void iconPause(GuiGraphicsExtractor g, int cx, int cy, int s, int color) {
        int bw = Math.max(2, s / 4);
        g.fill(cx - bw - 1, cy - s / 2, cx - 1, cy + s / 2, fade(color));
        g.fill(cx + 1, cy - s / 2, cx + bw + 1, cy + s / 2, fade(color));
    }

    public static void iconNext(GuiGraphicsExtractor g, int cx, int cy, int s, int color) {
        iconPlay(g, cx - 2, cy, s, color);
        g.fill(cx + s / 2, cy - s / 2, cx + s / 2 + 2, cy + s / 2, fade(color));
    }

    public static void iconPrev(GuiGraphicsExtractor g, int cx, int cy, int s, int color) {
        int w = Math.max(3, s * 3 / 4);
        int x0 = cx - w / 2 + 2;
        for (int c = 0; c < w; c++) {
            int hh = Math.max(1, (int) (s * (c + 1.0) / w));
            int top = cy - hh / 2;
            g.fill(x0 + c, top, x0 + c + 1, top + hh, fade(color));
        }
        g.fill(x0 - 3, cy - s / 2, x0 - 1, cy + s / 2, fade(color));
    }
}
