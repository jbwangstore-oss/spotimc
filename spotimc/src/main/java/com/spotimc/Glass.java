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
        panel(g, x, y, w, h, Config.radius, -1, 0);
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius) {
        panel(g, x, y, w, h, radius, -1, 0);
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int accent) {
        panel(g, x, y, w, h, radius, accent, 0);
    }

    private static int bandRgb(int base, int accent, float t, float sheen) {
        int rgb = base;
        if (t < 0.55f) rgb = mix(rgb, 0xFFFFFF, sheen * (1f - t / 0.55f));
        if (accent >= 0 && t > 0.45f) rgb = mix(rgb, accent, 0.28f * ((t - 0.45f) / 0.55f));
        return rgb;
    }

    private static int bandAlpha(int a0, float t) {
        int a = a0 + (int) (40 * t);
        if (t < 0.55f) a += (int) (22 * (1f - t / 0.55f));
        return a;
    }

    public static void fillRgb(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int a, int rgb) {
        if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, argb(a, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255));
    }

    /**
     * Panel kaca yang dioptimalkan. theme: 0 liquid glass, 1 black tint, 2 frosted glass.
     * Kualitas (Config.quality): 0 datar, 1 pita 12px, 2 pita 6px + kilau, 3 pita 3px + kilau.
     */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int accent, int theme) {
        int r = Math.min(radius, Math.min(w, h) / 2);
        int base;
        int a0;
        float sheen;
        if (theme == 1) {
            base = 0x0A0A0D; a0 = 200; sheen = 0.06f; accent = -1;
        } else if (theme == 2) {
            base = mix(tintRgb(), 0xFFFFFF, 0.55f); a0 = Config.opacity * 2 + 30; sheen = 0.40f;
        } else {
            base = mix(tintRgb(), 0x0E1016, 0.55f); a0 = Config.opacity * 2; sheen = 0.22f;
        }
        int q = Config.quality;

        if (q <= 0 || theme == 1) {
            fillRgb(g, x + 1, y, x + w - 1, y + h, a0 + 20, base);
            fillRgb(g, x, y + 1, x + w, y + h - 1, a0 + 20, base);
            fillRgb(g, x + 2, y, x + w - 2, y + 1, 140, 0xFFFFFF);
            if (theme == 1) fillRgb(g, x + 2, y + h - 1, x + w - 2, y + h, 50, 0xFFFFFF);
            return;
        }

        for (int i = 0; i < r; i++) {
            int in = inset(i, h, r);
            float tt = i / (float) Math.max(1, h - 1);
            float tb = (h - 1 - i) / (float) Math.max(1, h - 1);
            fillRgb(g, x + in, y + i, x + w - in, y + i + 1, bandAlpha(a0, tt), bandRgb(base, accent, tt, sheen));
            fillRgb(g, x + in, y + h - 1 - i, x + w - in, y + h - i, bandAlpha(a0, tb), bandRgb(base, accent, tb, sheen));
            int ea = i < h / 2 ? 100 : 44;
            fillRgb(g, x + in, y + i, x + in + 1, y + i + 1, ea, 0xFFFFFF);
            fillRgb(g, x + w - in - 1, y + i, x + w - in, y + i + 1, ea, 0xFFFFFF);
            fillRgb(g, x + in, y + h - 1 - i, x + in + 1, y + h - i, 44, 0xFFFFFF);
            fillRgb(g, x + w - in - 1, y + h - 1 - i, x + w - in, y + h - i, 44, 0xFFFFFF);
        }

        final int BAND = q >= 3 ? 3 : (q == 2 ? 6 : 12);
        for (int yy = r; yy < h - r; yy += BAND) {
            int hh = Math.min(BAND, h - r - yy);
            float t = (yy + hh * 0.5f) / Math.max(1, h - 1);
            fillRgb(g, x, y + yy, x + w, y + yy + hh, bandAlpha(a0, t), bandRgb(base, accent, t, sheen));
        }
        int mid = Math.max(r, Math.min(h - r, h / 2));
        fillRgb(g, x, y + r, x + 1, y + mid, 100, 0xFFFFFF);
        fillRgb(g, x + w - 1, y + r, x + w, y + mid, 100, 0xFFFFFF);
        fillRgb(g, x, y + mid, x + 1, y + h - r, 44, 0xFFFFFF);
        fillRgb(g, x + w - 1, y + mid, x + w, y + h - r, 44, 0xFFFFFF);

        if (Config.animations && q >= 2) {
            double sweep = ((System.currentTimeMillis() % 7000L) / 7000.0) * (w + 120) - 60;
            for (int yy = r; yy < h - r; yy += 10) {
                int hh = Math.min(10, h - r - yy);
                double c = sweep - (yy + 5) * 0.8;
                int b1 = Math.max(x + 2, x + (int) (c - 12));
                int b2 = Math.min(x + w - 2, x + (int) (c + 12));
                fillRgb(g, b1, y + yy, b2, y + yy + hh, 20, 0xFFFFFF);
            }
        }

        fillRgb(g, x + r, y, x + w - r, y + 1, 170, 0xFFFFFF);
        fillRgb(g, x + r + 1, y + 1, x + w - r - 1, y + 2, 40, 0xFFFFFF);
        fillRgb(g, x + r, y + h - 1, x + w - r, y + h, 56, 0xFFFFFF);
    }

    /** Chip / tombol kecil (ringan: ~12 fill). hover & on bernilai 0..1. */
    public static void chip(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, float on, int accent) {
        int r = Math.min(3, Math.min(w, h) / 2);
        int a = (int) (22 + 34 * hover);
        int rgb = 0xFFFFFF;
        if (on > 0.01f) {
            rgb = mix(0xFFFFFF, accent & 0xFFFFFF, on);
            a = Math.min(255, a + (int) (120 * on));
        }
        int ea = (int) (50 + 60 * hover);
        for (int i = 0; i < r; i++) {
            int in = inset(i, h, r);
            fillRgb(g, x + in, y + i, x + w - in, y + i + 1, a, rgb);
            fillRgb(g, x + in, y + h - 1 - i, x + w - in, y + h - i, a, rgb);
            fillRgb(g, x + in, y + i, x + in + 1, y + i + 1, ea, 0xFFFFFF);
            fillRgb(g, x + w - in - 1, y + i, x + w - in, y + i + 1, ea, 0xFFFFFF);
            fillRgb(g, x + in, y + h - 1 - i, x + in + 1, y + h - i, ea, 0xFFFFFF);
            fillRgb(g, x + w - in - 1, y + h - 1 - i, x + w - in, y + h - i, ea, 0xFFFFFF);
        }
        fillRgb(g, x, y + r, x + w, y + h - r, a, rgb);
        fillRgb(g, x, y + r, x + 1, y + h - r, ea, 0xFFFFFF);
        fillRgb(g, x + w - 1, y + r, x + w, y + h - r, ea, 0xFFFFFF);
        fillRgb(g, x + r, y, x + w - r, y + 1, (int) (90 + 80 * hover), 0xFFFFFF);
        fillRgb(g, x + r, y + h - 1, x + w - r, y + h, 30, 0xFFFFFF);
    }

    /** Bar progress / slider tipis dengan titik penanda. */
    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int hgt, float progress, int color) {
        g.fill(x, y, x + w, y + hgt, argb(70, 255, 255, 255));
        int filled = Math.round(w * Math.max(0f, Math.min(1f, progress)));
        if (filled > 0) g.fill(x, y, x + filled, y + hgt, fade(color));
        g.fill(x + filled - 2, y - 2, x + filled + 3, y + hgt + 2, argb(255, 255, 255, 255));
    }

    /** Cover buatan (ringan): pita gradasi 4px + sudut membulat + kilau bertingkat. */
    public static void cover(GuiGraphicsExtractor g, int x, int y, int s, int rgb, int radius) {
        int r = Math.min(radius, s / 2);
        int light = mix(rgb, 0xFFFFFF, 0.28f);
        int dark = mix(rgb, 0x000000, 0.50f);
        for (int i = 0; i < r; i++) {
            int in = inset(i, s, r);
            float tt = i / (float) s, tb = (s - 1 - i) / (float) s;
            g.fill(x + in, y + i, x + s - in, y + i + 1, fade(0xFF000000 | mix(light, dark, tt)));
            g.fill(x + in, y + s - 1 - i, x + s - in, y + s - i, fade(0xFF000000 | mix(light, dark, tb)));
        }
        for (int yy = r; yy < s - r; yy += 4) {
            int hh = Math.min(4, s - r - yy);
            float t = (yy + hh * 0.5f) / s;
            g.fill(x, y + yy, x + s, y + yy + hh, fade(0xFF000000 | mix(light, dark, t)));
        }
        if (Config.animations && Config.quality >= 2) {
            double glare = ((System.currentTimeMillis() % 4500L) / 4500.0) * (s * 2.2) - s * 0.6;
            for (int yy = r; yy < s - r; yy += 12) {
                int hh = Math.min(12, s - r - yy);
                double c = glare - yy - 6;
                int b1 = Math.max(x, x + (int) (c - 10));
                int b2 = Math.min(x + s, x + (int) (c + 10));
                if (b2 > b1) g.fill(b1, y + yy, b2, y + yy + hh, argb(46, 255, 255, 255));
            }
        }
        g.fill(x + r, y, x + s - r, y + 1, argb(120, 255, 255, 255));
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

    // ---------- ikon tab (digambar dari fill) ----------

    private static void r(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
        if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, fade(c));
    }

    /** 0 Playing, 1 Lyrics, 2 Style, 3 Display, 4 Layout, 5 Extra, 6 Perf, 7 Keys, 8 Advanced */
    public static void tabIcon(GuiGraphicsExtractor g, int kind, int cx, int cy, int c) {
        switch (kind) {
            case 0 -> iconPlay(g, cx, cy, 9, c);
            case 1 -> {
                r(g, cx - 5, cy - 4, cx + 5, cy - 3, c);
                r(g, cx - 5, cy - 1, cx + 3, cy, c);
                r(g, cx - 5, cy + 2, cx + 5, cy + 3, c);
            }
            case 2 -> {
                r(g, cx - 4, cy - 4, cx - 1, cy - 1, c);
                r(g, cx + 1, cy - 4, cx + 4, cy - 1, c);
                r(g, cx - 4, cy + 1, cx - 1, cy + 4, c);
                r(g, cx + 1, cy + 1, cx + 4, cy + 4, c);
            }
            case 3 -> {
                r(g, cx - 5, cy - 4, cx + 5, cy - 3, c);
                r(g, cx - 5, cy + 2, cx + 5, cy + 3, c);
                r(g, cx - 5, cy - 4, cx - 4, cy + 3, c);
                r(g, cx + 4, cy - 4, cx + 5, cy + 3, c);
                r(g, cx - 1, cy + 3, cx + 1, cy + 5, c);
                r(g, cx - 3, cy + 5, cx + 3, cy + 6, c);
            }
            case 4 -> {
                r(g, cx - 5, cy - 4, cx - 1, cy + 4, c);
                r(g, cx + 1, cy - 4, cx + 5, cy - 1, c);
                r(g, cx + 1, cy + 1, cx + 5, cy + 4, c);
            }
            case 5 -> {
                r(g, cx - 1, cy - 5, cx + 1, cy + 5, c);
                r(g, cx - 5, cy - 1, cx + 5, cy + 1, c);
            }
            case 6 -> {
                r(g, cx - 5, cy, cx - 3, cy + 5, c);
                r(g, cx - 1, cy - 3, cx + 1, cy + 5, c);
                r(g, cx + 3, cy - 5, cx + 5, cy + 5, c);
            }
            case 7 -> {
                r(g, cx - 5, cy - 3, cx + 5, cy - 2, c);
                r(g, cx - 5, cy + 3, cx + 5, cy + 4, c);
                r(g, cx - 5, cy - 3, cx - 4, cy + 4, c);
                r(g, cx + 4, cy - 3, cx + 5, cy + 4, c);
                r(g, cx - 3, cy - 1, cx - 2, cy, c);
                r(g, cx, cy - 1, cx + 1, cy, c);
                r(g, cx + 3, cy - 1, cx + 4, cy, c);
                r(g, cx - 3, cy + 1, cx + 3, cy + 2, c);
            }
            default -> {
                r(g, cx - 5, cy - 4, cx + 5, cy - 3, c);
                r(g, cx - 2, cy - 5, cx, cy - 2, c);
                r(g, cx - 5, cy, cx + 5, cy + 1, c);
                r(g, cx + 2, cy - 1, cx + 4, cy + 2, c);
                r(g, cx - 5, cy + 4, cx + 5, cy + 5, c);
                r(g, cx - 3, cy + 3, cx - 1, cy + 6, c);
            }
        }
    }
}
