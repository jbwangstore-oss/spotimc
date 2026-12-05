package com.spotimc;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Tampilan HUD: kartu pemutar (kiri atas) dan top bar (tengah atas). */
public final class Hud {
    public static final int GREEN = 0xFF1DB954;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final MusicPlayer player;

    public Hud(MusicPlayer player) {
        this.player = player;
    }

    public void card(GuiGraphicsExtractor g, DeltaTracker dt) {
        if (!Config.showCard) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        final int x = 8, y = 8, w = 108, h = 192;
        Glass.panel(g, x, y, w, h);

        g.fill(x + 8, y + 8, x + 14, y + 14, GREEN);
        g.text(font, "SpotiMC", x + 19, y + 7, 0xFFFFFFFF, false);
        g.text(font, player.isPaused() ? "Paused" : (player.isPlaying() ? "Now playing" : "Idle"),
                x + 19, y + 17, 0xFFB3B3B3, false);

        Glass.cover(g, x + 8, y + 30, 92, player.coverRgb());
        g.text(font, "\u266A", x + 8 + 44, y + 30 + 42, 0xCCFFFFFF, false);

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
        if (player.error != null) sub = player.error;

        int maxW = w - 16;
        g.text(font, fit(font, title, maxW), x + 8, y + 128, 0xFFFFFFFF, false);
        g.text(font, fit(font, sub, maxW), x + 8, y + 139, 0xFFB3B3B3, false);

        Glass.bar(g, x + 8, y + 153, w - 16, 2, player.progress(), 0xFFFFFFFF);

        int cx = x + w / 2;
        String prev = "<<", next = ">>";
        g.text(font, prev, cx - 34 - font.width(prev) / 2, y + 166, 0xFFFFFFFF, false);
        g.text(font, next, cx + 34 - font.width(next) / 2, y + 166, 0xFFFFFFFF, false);
        g.fill(cx - 9, y + 161, cx + 9, y + 179, 0xFFFFFFFF);
        String pp = player.isPlaying() ? "||" : ">";
        g.text(font, pp, cx - font.width(pp) / 2, y + 166, 0xFF000000, false);

        Glass.bar(g, x + 8, y + 184, w - 16, 2, Config.volume / 100f, GREEN);
    }

    public void topBar(GuiGraphicsExtractor g, DeltaTracker dt) {
        if (!Config.showTopBar) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();

        String text = Config.showLyrics ? player.currentLyric() : null;
        if (text == null) text = player.title() != null ? player.title() : "SpotiMC";

        String clock = Config.showClock ? LocalTime.now().format(CLOCK) : null;
        int clockW = clock == null ? 0 : font.width(clock) + 8;

        int w;
        if (Config.autoFit) w = font.width(text) + 20 + 14 + clockW + 12;
        else w = 220 * Config.barWidth / 100;
        w = Math.max(120, Math.min(w, sw - 20));

        final int h = 18, y = 6;
        int x = (sw - w) / 2;
        Glass.panel(g, x, y, w, h, 9);

        g.fill(x + 7, y + 5, x + 15, y + 13, GREEN);
        int maxW = w - 20 - 14 - clockW - 6;
        g.text(font, fit(font, text, maxW), x + 20, y + 5, 0xFFFFFFFF, false);

        // equalizer kecil
        long t = System.currentTimeMillis();
        for (int i = 0; i < 3; i++) {
            int hh = player.isPlaying() ? 3 + (int) (4 * (0.5 + 0.5 * Math.sin(t / 130.0 + i * 1.7))) : 3;
            int bx = x + w - 14 + i * 3;
            g.fill(bx, y + 13 - hh, bx + 2, y + 13, 0xFFFFFFFF);
        }
        if (clock != null) {
            g.text(font, clock, x + w - 14 - clockW, y + 5, 0xFFB3B3B3, false);
        }
    }

    public static String fit(Font font, String s, int maxW) {
        if (maxW <= 0) return "";
        if (font.width(s) <= maxW) return s;
        String ell = "...";
        int n = s.length();
        while (n > 0 && font.width(s.substring(0, n) + ell) > maxW) n--;
        return s.substring(0, n) + ell;
    }
}
