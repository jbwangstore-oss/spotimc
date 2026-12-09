package com.spotimc;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * HUD beranimasi dengan banyak gaya. Elemen: 0 kartu lagu, 1 top bar, 2 lirik, 3 notifikasi.
 * Posisi tiap elemen bebas dipindah (lihat LayoutScreen).
 */
public final class Hud {
    public static final int GREEN = 0xFF1DB954;
    public static final String[] NAMES = {"Kartu lagu", "Top bar", "Lirik", "Notifikasi"};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final MusicPlayer player;
    public boolean visible = true;
    /** true saat layar atur posisi terbuka: elemen contoh ikut ditampilkan. */
    public boolean layout = false;

    // area terakhir yang digambar (untuk layar atur posisi)
    private final int[][] rects = new int[4][4];
    private final long[] rectT = new long[4];

    // state animasi
    private long lastNano = System.nanoTime();
    private float cardE = 0f, topE = 0f;
    private float shownProg = 0f;
    private float barW = 0f;
    private float spin = 0f;
    private String curText = "", prevText = "";
    private long changeT = 0;
    private String lyrCur = "", lyrPrev = "";
    private long lyrChangeT = 0;
    private int lastIdx = -2;
    private long toastT = 0;
    private String toastTitle = "", toastArtist = "";
    private int toastRgb = 0x2A2A2A;

    public Hud(MusicPlayer player) {
        this.player = player;
    }

    /** Area terakhir elemen i, atau null kalau sedang tidak tampil. */
    public int[] rect(int i) {
        if (System.currentTimeMillis() - rectT[i] > 300L) return null;
        return rects[i];
    }

    private void setRect(int i, int x, int y, int w, int h) {
        rects[i][0] = x; rects[i][1] = y; rects[i][2] = w; rects[i][3] = h;
        rectT[i] = System.currentTimeMillis();
    }

    private static int px(int i, int w, int sw) {
        return 8 + Math.round(Config.posX[i] / 1000f * Math.max(0, sw - w - 16));
    }

    private static int py(int i, int h, int sh, float e) {
        int y = 8 + Math.round(Config.posY[i] / 1000f * Math.max(0, sh - h - 16));
        int rise = Math.round((1f - e) * 18f);
        return Config.posY[i] < 500 ? y - rise : y + rise;
    }

    private void advance() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNano) / 1_000_000_000f);
        lastNano = now;
        float target = (visible || layout) ? 1f : 0f;
        float k = Config.animations ? Math.min(1f, dt * 5f) : 1f;
        cardE += (target - cardE) * k;
        topE += (target - topE) * k;
        if (Math.abs(target - cardE) < 0.004f) cardE = target;
        if (Math.abs(target - topE) < 0.004f) topE = target;

        float pk = Config.animations ? Math.min(1f, dt * 12f) : 1f;
        float real = player.progress();
        if (Math.abs(real - shownProg) > 0.3f) shownProg = real;
        else shownProg += (real - shownProg) * pk;

        if (player.isPlaying()) spin += dt * 2.4f;

        int idx = player.index();
        if (idx != lastIdx) {
            lastIdx = idx;
            if (idx >= 0) {
                toastT = System.currentTimeMillis();
                toastTitle = player.title();
                toastArtist = player.artist();
                toastRgb = player.coverRgb();
                shownProg = 0f;
            }
        }
    }

    private int accent() {
        if (Config.dynamicAccent && player.title() != null) {
            return 0xFF000000 | Glass.mix(player.coverRgb(), 0xFFFFFF, 0.15f);
        }
        return GREEN;
    }

    private void fillA(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int argb) {
        if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, Glass.fade(argb));
    }

    // =====================================================================
    //                              KARTU LAGU
    // =====================================================================

    public void card(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.showCard || cardE <= 0.003f) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        float e = Glass.ease(cardE);
        Glass.ALPHA = e;
        try {
            int ac = accent();
            switch (Config.cardStyle) {
                case 1 -> cardCompact(g, font, sw, sh, e, ac);
                case 2 -> cardPill(g, font, sw, sh, e, ac);
                case 3 -> cardVinyl(g, font, sw, sh, e, ac);
                case 4 -> cardMinimal(g, font, sw, sh, e, ac);
                default -> cardFull(g, font, sw, sh, e, ac);
            }
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    private String titleText() {
        if (!player.hasTracks()) return "Belum ada musik";
        if (player.title() == null) return "Siap diputar";
        return player.title();
    }

    private String subText() {
        String sub;
        if (!player.hasTracks()) sub = "config/spotimc/music";
        else if (player.title() == null) sub = player.count() + " lagu";
        else sub = player.artist().isEmpty() ? (player.index() + 1) + "/" + player.count() : player.artist();
        if (player.isLoading()) sub = "Memuat...";
        if (player.error != null) sub = player.error;
        return sub;
    }

    private void cardFull(GuiGraphicsExtractor g, Font font, int sw, int sh, float e, int ac) {
        final int w = 108, h = 192;
        int x = px(0, w, sw), y = py(0, h, sh, e);
        setRect(0, x, y, w, h);

        Glass.panel(g, x, y, w, h, Config.radius, player.title() != null ? player.coverRgb() : -1);
        g.fill(x + 8, y + 8, x + 14, y + 14, Glass.fade(ac));
        g.text(font, "SpotiMC", x + 19, y + 7, Glass.fade(0xFFFFFFFF), false);
        g.text(font, player.isPaused() ? "Paused" : (player.isPlaying() ? "Now playing" : "Idle"),
                x + 19, y + 17, Glass.fade(0xFFB3B3B3), false);

        int pulse = (player.isPlaying() && Config.animations)
                ? (int) Math.round(Math.sin(System.currentTimeMillis() / 420.0)) : 0;
        int cs = 92 + pulse;
        Glass.cover(g, x + 8 + (92 - cs) / 2, y + 30 + (92 - cs) / 2, cs, player.coverRgb(), Math.max(3, Config.radius / 2));
        Glass.bars(g, x + 14, y + 116, 80, 22, player.isPlaying(), 12, 0xFFFFFF);

        int maxW = w - 16;
        g.text(font, fit(font, titleText(), maxW), x + 8, y + 128, Glass.fade(0xFFFFFFFF), false);
        g.text(font, fit(font, subText(), maxW), x + 8, y + 139, Glass.fade(0xFFB3B3B3), false);
        Glass.bar(g, x + 8, y + 153, w - 16, 2, shownProg, 0xFFFFFFFF);

        int cx = x + w / 2;
        Glass.iconPrev(g, cx - 34, y + 170, 9, 0xFFFFFFFF);
        Glass.iconNext(g, cx + 34, y + 170, 9, 0xFFFFFFFF);
        g.fill(cx - 6, y + 161, cx + 6, y + 179, Glass.fade(0xFFFFFFFF));
        g.fill(cx - 8, y + 162, cx + 8, y + 178, Glass.fade(0xFFFFFFFF));
        g.fill(cx - 9, y + 164, cx + 9, y + 176, Glass.fade(0xFFFFFFFF));
        if (player.isPlaying()) Glass.iconPause(g, cx, y + 170, 8, 0xFF000000);
        else Glass.iconPlay(g, cx, y + 170, 9, 0xFF000000);
        Glass.bar(g, x + 8, y + 184, w - 16, 2, Config.volume / 100f, ac);
    }

    private void cardCompact(GuiGraphicsExtractor g, Font font, int sw, int sh, float e, int ac) {
        final int w = 150, h = 52;
        int x = px(0, w, sw), y = py(0, h, sh, e);
        setRect(0, x, y, w, h);
        Glass.panel(g, x, y, w, h, Config.radius, player.title() != null ? player.coverRgb() : -1);
        Glass.cover(g, x + 7, y + 7, 38, player.coverRgb(), 5);
        int maxW = w - 58;
        g.text(font, fit(font, titleText(), maxW), x + 52, y + 9, Glass.fade(0xFFFFFFFF), false);
        g.text(font, fit(font, subText(), maxW), x + 52, y + 20, Glass.fade(0xFFB3B3B3), false);
        Glass.bars(g, x + 52, y + 36, 40, 10, player.isPlaying(), 7, 0xFFFFFF);
        Glass.bar(g, x + 7, y + 47, w - 14, 2, shownProg, ac);
    }

    private void cardPill(GuiGraphicsExtractor g, Font font, int sw, int sh, float e, int ac) {
        String sub = player.artist() != null && !player.artist().isEmpty() ? player.artist() : "";
        String line = titleText() + (sub.isEmpty() ? "" : "  -  " + sub);
        int w = Math.max(110, Math.min(220, font.width(line) + 56));
        final int h = 24;
        int x = px(0, w, sw), y = py(0, h, sh, e);
        setRect(0, x, y, w, h);
        Glass.panel(g, x, y, w, h, 12, player.title() != null ? player.coverRgb() : -1);
        Glass.cover(g, x + 4, y + 4, 16, player.coverRgb(), 4);
        g.text(font, fit(font, line, w - 56), x + 26, y + 8, Glass.fade(0xFFFFFFFF), false);
        Glass.bars(g, x + w - 18, y + 17, 10, 9, player.isPlaying(), 3, 0xFFFFFF);
        int pw = Math.round((w - 24) * shownProg);
        fillA(g, x + 12, y + h - 3, x + 12 + pw, y + h - 2, ac);
    }

    private void cardVinyl(GuiGraphicsExtractor g, Font font, int sw, int sh, float e, int ac) {
        final int w = 100, h = 128;
        int x = px(0, w, sw), y = py(0, h, sh, e);
        setRect(0, x, y, w, h);
        Glass.panel(g, x, y, w, h, Config.radius, player.title() != null ? player.coverRgb() : -1);

        int cx = x + w / 2, cy = y + 48, R = 38;
        // piringan hitam
        for (int dy = -R; dy < R; dy += 2) {
            double yy = dy + 1.0;
            int half = (int) Math.sqrt(Math.max(0, R * R - yy * yy));
            fillA(g, cx - half, cy + dy, cx + half, cy + dy + 2, 0xFF101014);
        }
        // cincin alur
        for (int ring = 22; ring < R - 2; ring += 6) {
            double a = spin * 0.5 + ring;
            int rx = cx + (int) (Math.cos(a) * ring), ry = cy + (int) (Math.sin(a) * ring);
            fillA(g, rx, ry, rx + 2, ry + 1, 0x33FFFFFF);
        }
        // label cover di tengah
        int r2 = 14;
        for (int dy = -r2; dy < r2; dy += 2) {
            double yy = dy + 1.0;
            int half = (int) Math.sqrt(Math.max(0, r2 * r2 - yy * yy));
            fillA(g, cx - half, cy + dy, cx + half, cy + dy + 2, 0xFF000000 | player.coverRgb());
        }
        // kilau berputar
        for (int k = 0; k < 2; k++) {
            double a = spin + k * Math.PI;
            int dx = (int) (Math.cos(a) * 28), dyy = (int) (Math.sin(a) * 28);
            fillA(g, cx + dx - 2, cy + dyy - 1, cx + dx + 2, cy + dyy + 1, 0x88FFFFFF);
        }
        fillA(g, cx - 1, cy - 1, cx + 1, cy + 1, 0xFF000000);

        int maxW = w - 16;
        String t = fit(font, titleText(), maxW), s = fit(font, subText(), maxW);
        g.text(font, t, x + (w - font.width(t)) / 2, y + 92, Glass.fade(0xFFFFFFFF), false);
        g.text(font, s, x + (w - font.width(s)) / 2, y + 103, Glass.fade(0xFFB3B3B3), false);
        Glass.bar(g, x + 8, y + 120, w - 16, 2, shownProg, ac);
    }

    private void cardMinimal(GuiGraphicsExtractor g, Font font, int sw, int sh, float e, int ac) {
        String t = titleText(), s = subText();
        int w = Math.max(60, Math.min(220, Math.max(font.width(t), font.width(s)) + 4));
        final int h = 30;
        int x = px(0, w, sw), y = py(0, h, sh, e);
        setRect(0, x, y, w, h);
        g.text(font, fit(font, t, w), x, y, Glass.fade(0xFFFFFFFF), true);
        g.text(font, fit(font, s, w), x, y + 11, Glass.fade(0xFFD0D0D0), true);
        fillA(g, x, y + 24, x + w, y + 25, 0x55FFFFFF);
        fillA(g, x, y + 24, x + Math.round(w * shownProg), y + 26, ac);
    }

    // =====================================================================
    //                                TOP BAR
    // =====================================================================

    public void topBar(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.showTopBar || topE <= 0.003f) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        float e = Glass.ease(topE);

        String text = (Config.showLyrics && Config.lyricStyle == 0) ? player.currentLyric() : null;
        if (text == null) text = player.title() != null ? player.title() : "SpotiMC";
        long nowMs = System.currentTimeMillis();
        if (!text.equals(curText)) {
            prevText = curText;
            curText = text;
            changeT = nowMs;
        }
        float k = Config.animations ? Math.min(1f, (nowMs - changeT) / 280f) : 1f;

        String clock = Config.showClock ? LocalTime.now().format(CLOCK) : null;
        int clockW = clock == null ? 0 : font.width(clock) + 8;

        float target;
        if (Config.autoFit) target = font.width(curText) + 20 + 14 + clockW + 12;
        else target = 220 * Config.barWidth / 100f;
        target = Math.max(120, Math.min(target, sw - 20));
        if (barW <= 0f) barW = target;
        barW += (target - barW) * (Config.animations ? 0.2f : 1f);

        int w = Math.round(barW);
        final int h = 18;
        int x = px(1, w, sw), y = py(1, h, sh, e);
        setRect(1, x, y, w, h);

        Glass.ALPHA = e;
        try {
            int ac = accent();
            Glass.panel(g, x, y, w, h, 9);
            g.fill(x + 7, y + 5, x + 15, y + 13, Glass.fade(ac));

            int maxW = w - 20 - 14 - clockW - 6;
            if (k < 1f) {
                Glass.ALPHA = e * (1f - k);
                g.text(font, fit(font, prevText, maxW), x + 20, y + 5 - Math.round(k * 4), Glass.fade(0xFFFFFFFF), false);
            }
            Glass.ALPHA = e * Math.max(0.05f, k);
            g.text(font, fit(font, curText, maxW), x + 20, y + 5 + Math.round((1f - k) * 4), Glass.fade(0xFFFFFFFF), false);
            Glass.ALPHA = e;

            Glass.bars(g, x + w - 14, y + 13, 8, 7, player.isPlaying(), 3, 0xFFFFFF);
            if (clock != null) g.text(font, clock, x + w - 14 - clockW, y + 5, Glass.fade(0xFFB3B3B3), false);
            int pw = Math.round((w - 16) * shownProg);
            if (pw > 0) g.fill(x + 8, y + h - 2, x + 8 + pw, y + h - 1, Glass.fade(ac));
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    // =====================================================================
    //                                 LIRIK
    // =====================================================================

    private String nearLine(int from, int dir) {
        for (int i = from + dir; i >= 0 && i < player.lyricCount(); i += dir) {
            String t = player.lyricText(i);
            if (!t.isEmpty()) return t;
        }
        return "";
    }

    public void lyrics(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.showLyrics || Config.lyricStyle == 0 || !(visible || layout)) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        int idx = player.lyricIndex();
        String cur = idx >= 0 ? player.lyricText(idx) : "";
        String prev = idx >= 0 ? nearLine(idx, -1) : "";
        String next = idx >= 0 ? nearLine(idx, 1) : nearLine(-1, 1);
        if (cur.isEmpty() && layout) { prev = "Baris sebelumnya"; cur = "Contoh lirik lagu di sini"; next = "Baris berikutnya"; }
        if (cur.isEmpty()) { lyrCur = ""; return; }

        long nowMs = System.currentTimeMillis();
        if (!cur.equals(lyrCur)) { lyrPrev = lyrCur; lyrCur = cur; lyrChangeT = nowMs; }
        float k = Config.animations ? Math.min(1f, (nowMs - lyrChangeT) / 300f) : 1f;
        int ac = accent();

        switch (Config.lyricStyle) {
            case 2 -> lyricSubtitle(g, font, sw, sh, k, next, ac);
            case 3 -> lyricKaraoke(g, font, sw, sh, idx, prev, cur, next, ac);
            case 4 -> lyricNeon(g, font, sw, sh, k, ac);
            case 5 -> lyricTypewriter(g, font, sw, sh, idx, cur, ac);
            default -> lyricPill(g, font, sw, sh, k, ac);
        }
    }

    /** Teks dengan crossfade geser dari baris sebelumnya ke baris baru. */
    private void crossText(GuiGraphicsExtractor g, Font font, int cx, int y, int maxW, float k, int color, boolean shadow) {
        float base = Glass.ALPHA;
        if (k < 1f && !lyrPrev.isEmpty()) {
            String p = fit(font, lyrPrev, maxW);
            Glass.ALPHA = base * (1f - k);
            g.text(font, p, cx - font.width(p) / 2, y - Math.round(k * 5), Glass.fade(color), shadow);
        }
        String c = fit(font, lyrCur, maxW);
        Glass.ALPHA = base * Math.max(0.05f, k);
        g.text(font, c, cx - font.width(c) / 2, y + Math.round((1f - k) * 5), Glass.fade(color), shadow);
        Glass.ALPHA = base;
    }

    private void lyricPill(GuiGraphicsExtractor g, Font font, int sw, int sh, float k, int ac) {
        int maxText = Math.min(sw - 60, 320);
        int w = Math.min(maxText, font.width(lyrCur)) + 32;
        w = Math.max(80, w);
        final int h = 22;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        Glass.panel(g, x, y, w, h, 11);
        fillA(g, x + 8, y + 8, x + 12, y + 14, ac);
        crossText(g, font, x + w / 2 + 3, y + 7, w - 32, k, 0xFFFFFFFF, false);
    }

    private void lyricSubtitle(GuiGraphicsExtractor g, Font font, int sw, int sh, float k, String next, int ac) {
        int maxText = Math.min(sw - 40, 360);
        int w = Math.max(60, Math.min(maxText, Math.max(font.width(lyrCur), font.width(next))));
        final int h = 24;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        crossText(g, font, x + w / 2, y, w, k, 0xFFFFFFFF, true);
        String n = fit(font, next, w);
        g.text(font, n, x + w / 2 - font.width(n) / 2, y + 13, Glass.fade(0xFF9A9A9A), true);
    }

    private void lyricKaraoke(GuiGraphicsExtractor g, Font font, int sw, int sh, int idx, String prev, String cur, String next, int ac) {
        int w = Math.min(280, sw - 40);
        final int h = 58;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        Glass.panel(g, x, y, w, h, Config.radius);
        int cx = x + w / 2, maxW = w - 24;
        String p = fit(font, prev, maxW), c = fit(font, cur, maxW), n = fit(font, next, maxW);
        g.text(font, p, cx - font.width(p) / 2, y + 8, Glass.fade(0xFF7C7C7C), false);
        g.text(font, c, cx - font.width(c) / 2, y + 23, Glass.fade(0xFFFFFFFF), false);
        g.text(font, n, cx - font.width(n) / 2, y + 41, Glass.fade(0xFF7C7C7C), false);
        // garis progress baris yang sedang dinyanyikan
        float frac = 0f;
        if (idx >= 0) {
            long s = player.lyricStart(idx), en = player.lyricEnd(idx);
            frac = en > s ? Math.max(0f, Math.min(1f, (player.positionMs() - s) / (float) (en - s))) : 0f;
        }
        int cw = font.width(c);
        int lx = cx - cw / 2;
        fillA(g, lx, y + 34, lx + cw, y + 35, 0x40FFFFFF);
        fillA(g, lx, y + 34, lx + Math.round(cw * frac), y + 36, ac);
    }

    private void lyricNeon(GuiGraphicsExtractor g, Font font, int sw, int sh, float k, int ac) {
        String c = fit(font, lyrCur, Math.min(sw - 40, 360));
        int w = Math.max(60, font.width(c) + 8);
        final int h = 16;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        int glow = (ac & 0xFFFFFF) | 0x66000000;
        int tx = x + w / 2 - font.width(c) / 2, ty = y + 4;
        float base = Glass.ALPHA;
        Glass.ALPHA = base * Math.max(0.1f, k);
        g.text(font, c, tx - 1, ty, Glass.fade(glow), false);
        g.text(font, c, tx + 1, ty, Glass.fade(glow), false);
        g.text(font, c, tx, ty - 1, Glass.fade(glow), false);
        g.text(font, c, tx, ty + 1, Glass.fade(glow), false);
        g.text(font, c, tx, ty, Glass.fade(0xFFFFFFFF), false);
        Glass.ALPHA = base;
    }

    private void lyricTypewriter(GuiGraphicsExtractor g, Font font, int sw, int sh, int idx, String cur, int ac) {
        int maxText = Math.min(sw - 60, 320);
        String full = fit(font, cur, maxText);
        int w = Math.max(80, font.width(full) + 32);
        final int h = 22;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        Glass.panel(g, x, y, w, h, 8);
        float frac = 1f;
        if (idx >= 0) {
            long s = player.lyricStart(idx), en = player.lyricEnd(idx);
            long dur = Math.max(400L, Math.min(en - s, 3500L));
            frac = Math.max(0f, Math.min(1f, (player.positionMs() - s) / (dur * 0.8f)));
        }
        int n = Math.round(full.length() * frac);
        String shown = full.substring(0, Math.min(full.length(), n));
        g.text(font, shown, x + 16, y + 7, Glass.fade(0xFFFFFFFF), false);
        if ((System.currentTimeMillis() / 400L) % 2 == 0) {
            int cx2 = x + 16 + font.width(shown) + 1;
            fillA(g, cx2, y + 6, cx2 + 1, y + 16, ac);
        }
    }

    // =====================================================================
    //                              NOTIFIKASI
    // =====================================================================

    public void toast(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        boolean sample = layout;
        if (!sample && (!Config.toast || !visible || toastT == 0)) return;
        float e;
        if (sample) {
            e = 1f;
        } else {
            float p = (System.currentTimeMillis() - toastT) / 1000f;
            if (p < 0.4f) e = Glass.ease(p / 0.4f);
            else if (p < 4.2f) e = 1f;
            else if (p < 4.7f) e = 1f - Glass.ease((p - 4.2f) / 0.5f);
            else return;
            if (!Config.animations) e = e > 0.5f ? 1f : 0f;
        }
        if (e <= 0.003f) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        final int w = 150, h = 40;
        int x = px(3, w, sw), y = py(3, h, sh, e);
        setRect(3, x, y, w, h);
        String title = sample && toastTitle.isEmpty() ? "Judul lagu" : toastTitle;
        String artist = sample && toastArtist.isEmpty() ? "Artis" : toastArtist;
        Glass.ALPHA = e;
        try {
            Glass.panel(g, x, y, w, h, Config.radius, toastRgb);
            Glass.cover(g, x + 6, y + 6, 28, toastRgb, 4);
            g.text(font, "Now playing", x + 40, y + 6, Glass.fade(0xFFB3B3B3), false);
            g.text(font, fit(font, title, w - 48), x + 40, y + 17, Glass.fade(0xFFFFFFFF), false);
            g.text(font, fit(font, artist, w - 48), x + 40, y + 28, Glass.fade(0xFF9A9A9A), false);
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    // =====================================================================

    private static final java.util.HashMap<String, String> FIT_CACHE = new java.util.HashMap<>();

    /** Memotong teks agar muat; hasilnya di-cache supaya tidak dihitung ulang tiap frame. */
    public static String fit(Font font, String s, int maxW) {
        if (s == null || maxW <= 0) return "";
        String key = maxW + "|" + s;
        String hit = FIT_CACHE.get(key);
        if (hit != null) return hit;
        String res;
        if (font.width(s) <= maxW) {
            res = s;
        } else {
            String ell = "...";
            int n = s.length();
            while (n > 0 && font.width(s.substring(0, n) + ell) > maxW) n--;
            res = s.substring(0, n) + ell;
        }
        if (FIT_CACHE.size() > 400) FIT_CACHE.clear();
        FIT_CACHE.put(key, res);
        return res;
    }
}
