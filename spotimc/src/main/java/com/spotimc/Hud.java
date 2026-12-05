package com.spotimc;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** HUD beranimasi: kartu pemutar, top bar yang melebar halus, dan toast lagu baru. */
public final class Hud {
    public static final int GREEN = 0xFF1DB954;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final MusicPlayer player;
    public boolean visible = true;

    // state animasi
    private long lastNano = System.nanoTime();
    private float cardE = 0f, topE = 0f;
    private float shownProg = 0f;
    private float barW = 0f;
    private String curText = "", prevText = "";
    private long changeT = 0;
    private int lastIdx = -2;
    private long toastT = 0;
    private String toastTitle = "", toastArtist = "";
    private int toastRgb = 0x2A2A2A;

    public Hud(MusicPlayer player) {
        this.player = player;
    }

    private void advance() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNano) / 1_000_000_000f);
        lastNano = now;
        float target = visible ? 1f : 0f;
        float k = Config.animations ? Math.min(1f, dt * 5f) : 1f;
        cardE += (target - cardE) * k;
        topE += (target - topE) * k;
        if (Math.abs(target - cardE) < 0.004f) cardE = target;
        if (Math.abs(target - topE) < 0.004f) topE = target;

        float pk = Config.animations ? Math.min(1f, dt * 12f) : 1f;
        float real = player.progress();
        if (Math.abs(real - shownProg) > 0.3f) shownProg = real; // lompat (ganti lagu / seek jauh)
        else shownProg += (real - shownProg) * pk;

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

    // ================= kartu pemutar =================

    public void card(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.showCard || cardE <= 0.003f) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        float e = Glass.ease(cardE);
        Glass.ALPHA = e;
        try {
            int ac = accent();
            if (Config.compact) drawCompact(g, font, sw, e, ac);
            else drawFull(g, font, sw, e, ac);
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    private void drawFull(GuiGraphicsExtractor g, Font font, int sw, float e, int ac) {
        final int w = 108, h = 192;
        int slide = (int) ((1f - e) * (w + 16));
        int x = Config.cardRight ? sw - w - 8 + slide : 8 - slide;
        int y = 8;

        Glass.panel(g, x, y, w, h, Config.radius, player.title() != null ? player.coverRgb() : -1);

        g.fill(x + 8, y + 8, x + 14, y + 14, Glass.fade(ac));
        g.text(font, "SpotiMC", x + 19, y + 7, Glass.fade(0xFFFFFFFF), false);
        g.text(font, player.isPaused() ? "Paused" : (player.isPlaying() ? "Now playing" : "Idle"),
                x + 19, y + 17, Glass.fade(0xFFB3B3B3), false);

        // cover "bernapas" sedikit saat lagu diputar
        int pulse = (player.isPlaying() && Config.animations)
                ? (int) Math.round(Math.sin(System.currentTimeMillis() / 420.0)) : 0;
        int cs = 92 + pulse;
        Glass.cover(g, x + 8 + (92 - cs) / 2, y + 30 + (92 - cs) / 2, cs, player.coverRgb(), Math.max(3, Config.radius / 2));
        Glass.bars(g, x + 14, y + 116, 80, 22, player.isPlaying(), 12, 0xFFFFFF);

        String title; String sub;
        if (!player.hasTracks()) {
            title = "Belum ada musik";
            sub = "config/spotimc/music";
        } else if (player.title() == null) {
            title = "Siap diputar";
            sub = player.count() + " lagu";
        } else {
            title = player.title();
            sub = player.artist().isEmpty() ? (player.index() + 1) + "/" + player.count() : player.artist();
        }
        if (player.isLoading()) sub = "Memuat...";
        if (player.error != null) sub = player.error;

        int maxW = w - 16;
        g.text(font, fit(font, title, maxW), x + 8, y + 128, Glass.fade(0xFFFFFFFF), false);
        g.text(font, fit(font, sub, maxW), x + 8, y + 139, Glass.fade(0xFFB3B3B3), false);

        Glass.bar(g, x + 8, y + 153, w - 16, 2, shownProg, 0xFFFFFFFF);

        int cx = x + w / 2;
        Glass.iconPrev(g, cx - 34, y + 170, 9, 0xFFFFFFFF);
        Glass.iconNext(g, cx + 34, y + 170, 9, 0xFFFFFFFF);
        int rr = 9;
        g.fill(cx - rr + 3, y + 161, cx + rr - 3, y + 179, Glass.fade(0xFFFFFFFF));
        g.fill(cx - rr + 1, y + 162, cx + rr - 1, y + 178, Glass.fade(0xFFFFFFFF));
        g.fill(cx - rr, y + 164, cx + rr, y + 176, Glass.fade(0xFFFFFFFF));
        if (player.isPlaying()) Glass.iconPause(g, cx, y + 170, 8, 0xFF000000);
        else Glass.iconPlay(g, cx, y + 170, 9, 0xFF000000);

        Glass.bar(g, x + 8, y + 184, w - 16, 2, Config.volume / 100f, ac);
    }

    private void drawCompact(GuiGraphicsExtractor g, Font font, int sw, float e, int ac) {
        final int w = 150, h = 52;
        int slide = (int) ((1f - e) * (w + 16));
        int x = Config.cardRight ? sw - w - 8 + slide : 8 - slide;
        int y = 8;
        Glass.panel(g, x, y, w, h, Config.radius, player.title() != null ? player.coverRgb() : -1);
        Glass.cover(g, x + 7, y + 7, 38, player.coverRgb(), 5);
        String title = player.title() != null ? player.title() : "SpotiMC";
        String sub = player.title() != null
                ? (player.artist().isEmpty() ? (player.index() + 1) + "/" + player.count() : player.artist())
                : (player.hasTracks() ? player.count() + " lagu" : "Belum ada musik");
        int maxW = w - 58;
        g.text(font, fit(font, title, maxW), x + 52, y + 9, Glass.fade(0xFFFFFFFF), false);
        g.text(font, fit(font, sub, maxW), x + 52, y + 20, Glass.fade(0xFFB3B3B3), false);
        Glass.bars(g, x + 52, y + 36, 40, 10, player.isPlaying(), 7, 0xFFFFFF);
        Glass.bar(g, x + 7, y + 47, w - 14, 2, shownProg, ac);
    }

    // ================= top bar =================

    public void topBar(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.showTopBar || topE <= 0.003f) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        float e = Glass.ease(topE);

        String text = Config.showLyrics ? player.currentLyric() : null;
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
        float lk = Config.animations ? 0.2f : 1f;
        barW += (target - barW) * lk;

        int w = Math.round(barW);
        final int h = 18;
        int y = 6 - (int) ((1f - e) * 28);
        int x = (sw - w) / 2;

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
            if (clock != null) {
                g.text(font, clock, x + w - 14 - clockW, y + 5, Glass.fade(0xFFB3B3B3), false);
            }
            // garis progress tipis di dasar pill
            int pw = Math.round((w - 16) * shownProg);
            if (pw > 0) g.fill(x + 8, y + h - 2, x + 8 + pw, y + h - 1, Glass.fade(ac));
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    // ================= toast lagu baru =================

    public void toast(GuiGraphicsExtractor g, DeltaTracker dt) {
        advance();
        if (!Config.toast || !visible || toastT == 0) return;
        float p = (System.currentTimeMillis() - toastT) / 1000f;
        float e;
        if (p < 0.4f) e = Glass.ease(p / 0.4f);
        else if (p < 4.2f) e = 1f;
        else if (p < 4.7f) e = 1f - Glass.ease((p - 4.2f) / 0.5f);
        else return;
        if (!Config.animations) e = e > 0.5f ? 1f : 0f;
        if (e <= 0.003f) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        final int w = 150, h = 40;
        int x = sw - w - 8 + (int) ((1f - e) * (w + 16));
        int y = Config.cardRight ? 8 + 200 : 8;
        Glass.ALPHA = e;
        try {
            Glass.panel(g, x, y, w, h, Config.radius, toastRgb);
            Glass.cover(g, x + 6, y + 6, 28, toastRgb, 4);
            g.text(font, "Now playing", x + 40, y + 6, Glass.fade(0xFFB3B3B3), false);
            g.text(font, fit(font, toastTitle, w - 48), x + 40, y + 17, Glass.fade(0xFFFFFFFF), false);
            g.text(font, fit(font, toastArtist, w - 48), x + 40, y + 28, Glass.fade(0xFF9A9A9A), false);
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    public static String fit(Font font, String s, int maxW) {
        if (s == null || maxW <= 0) return "";
        if (font.width(s) <= maxW) return s;
        String ell = "...";
        int n = s.length();
        while (n > 0 && font.width(s.substring(0, n) + ell) > maxW) n--;
        return s.substring(0, n) + ell;
    }
}
