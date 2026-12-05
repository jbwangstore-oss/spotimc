package com.spotimc;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Liquid glass" ringan: tanpa shader blur, jadi hampir tidak makan FPS. */
public final class Glass {
    private Glass() {}

    public static int argb(int a, int r, int g, int b) {
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    private static int inset(int row, int h, int r) {
        int d = row < r ? row : (row >= h - r ? h - 1 - row : r);
        if (d >= r) return 0;
        double dy = r - d - 0.5;
        return r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /** Panel kaca: dasar gelap transparan + kilau putih di atas + tepi terang. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
        for (int i = 0; i < h; i++) {
            int in = inset(i, h, r);
            int x1 = x + in, x2 = x + w - in, yy = y + i;
            float t = i / (float) Math.max(1, h - 1);

            // dasar: gelap kebiruan, makin pekat ke bawah
            g.fill(x1, yy, x2, yy + 1, argb(120 + (int) (50 * t), 14, 16, 22));
            // kilau: putih tipis di setengah atas
            if (t < 0.5f) {
                int a = (int) (46 * (1f - t * 2f));
                g.fill(x1, yy, x2, yy + 1, argb(a, 255, 255, 255));
            }
            // tepi kiri-kanan
            int edge = argb(i < h / 2 ? 90 : 40, 255, 255, 255);
            g.fill(x1, yy, x1 + 1, yy + 1, edge);
            g.fill(x2 - 1, yy, x2, yy + 1, edge);
        }
        // tepi atas (paling terang) dan bawah
        int top = inset(0, h, r) + 1;
        g.fill(x + r, y, x + w - r, y + 1, argb(150, 255, 255, 255));
        g.fill(x + r, y + h - 1, x + w - r, y + h, argb(50, 255, 255, 255));
    }

    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int hgt, float progress, int color) {
        g.fill(x, y, x + w, y + hgt, argb(70, 255, 255, 255));
        int filled = Math.round(w * Math.max(0f, Math.min(1f, progress)));
        if (filled > 0) g.fill(x, y, x + filled, y + hgt, color);
        // titik penanda ala Spotify
        g.fill(x + filled - 1, y - 1, x + filled + 2, y + hgt + 1, 0xFFFFFFFF);
    }
}
