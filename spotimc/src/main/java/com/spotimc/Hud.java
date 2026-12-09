package com.spotimc;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HUD beranimasi dengan banyak gaya. Elemen: 0 kartu lagu, 1 top bar, 2 lirik, 3 notifikasi.
 * Posisi tiap elemen bebas dipindah (LayoutScreen).
 */
public final class Hud {
    public static final int GREEN = 0xFF1DB954;
    public static final String[] NAMES = {"Song card", "Top bar", "Lyrics", "Notification"};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final String NOTES = "\u266A \u266A \u266A";

    private final MusicPlayer player;
    public boolean visible = true;
    /** true saat layar atur posisi terbuka: elemen contoh ikut ditampilkan. */
    public boolean layout = false;

    private final int[][] rects = new int[4][4];
    private final long[] rectT = new long[4];

    // animasi umum
    private long lastNano = System.nanoTime();
    private float cardE = 0f, topE = 0f;
    private float shownProg = 0f;
    private float barW = 0f;
    private float spin = 0f;
    private int lastIdx = -2;
    private long toastT = 0;
    private String toastTitle = "", toastArtist = "";
    private int toastRgb = 0x2A2A2A;

    // state lirik
    private String lyrCur = "", lyrPrev = "";
    private long lyrChangeT = 0;
    private long curStart = 0, curEnd = 4000, curPos = 0;
    private int curIdx = -1;

    // statistik
    private int frames = 0;
    private long fpsT = System.currentTimeMillis();
    private float fps = 0f, modMs = 0f;
    private long modNs = 0;

    public Hud(MusicPlayer player) {
        this.player = player;
    }

    public float fps() { return fps; }
    public float modMs() { return modMs; }

    /** Elemen kecil yang hanya menghitung frame (FPS) tanpa menggambar apa pun. */
    public void frame(GuiGraphicsExtractor g, DeltaTracker dt) {
        frames++;
        long now = System.currentTimeMillis();
        if (now - fpsT >= 1000L) {
            fps = frames * 1000f / (now - fpsT);
            modMs = (float) (modNs / 1_000_000.0 / Math.max(1, frames));
            frames = 0;
            modNs = 0;
            fpsT = now;
        }
    }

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
        updateLyricState();
    }

    private void updateLyricState() {
        int idx = player.lyricIndex();
        String cur = idx >= 0 ? player.lyricText(idx) : "";
        if (cur.isEmpty() && idx >= 0 && Config.musicNotes && player.hasLyrics()) cur = NOTES;
        if (cur.isEmpty() && layout) cur = "Sample lyric line goes here";
        curIdx = idx;
        curPos = player.lyricPosMs();
        curStart = idx >= 0 ? player.lyricStart(idx) : 0L;
        curEnd = idx >= 0 ? player.lyricEnd(idx) : 4000L;
        if (!cur.equals(lyrCur)) {
            lyrPrev = lyrCur;
            lyrCur = cur;
            lyrChangeT = System.currentTimeMillis();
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
    //                         LIRIK: animasi & highlight
    // =====================================================================

    public String currentLyricLine() { return lyrCur; }

    private float lyrK() {
        if (!Config.animations) return 1f;
        float dur = 320f * 100f / Math.max(30, Config.lyricSpeed);
        return Math.max(0f, Math.min(1f, (System.currentTimeMillis() - lyrChangeT) / dur));
    }

    private float sungFrac() {
        if (curEnd <= curStart) return 0f;
        return Math.max(0f, Math.min(1f, (curPos - curStart) / (float) (curEnd - curStart)));
    }

    private static int lineX(Font font, String s, int ax, int align) {
        return align == 1 ? ax - font.width(s) / 2 : ax;
    }

    /**
     * Menggambar baris lirik sekarang dengan animasi muncul/hilang (sesuai pengaturan)
     * dan highlight karaoke. ax = titik tengah (align 1) atau kiri (align 0).
     */
    private void drawLyricAnimated(GuiGraphicsExtractor g, Font font, int ax, int y, int maxW, int align,
                                   boolean highlight, int baseColor, boolean shadow, int ac) {
        float k = lyrK();
        float base = Glass.ALPHA;

        if (k < 1f && !lyrPrev.isEmpty()) {
            String p = fit(font, lyrPrev, maxW);
            int dx = 0, dy = 0;
            if (Config.lyricDisappear == 0) dy = -Math.round(k * 8);
            else if (Config.lyricDisappear == 1) dx = Math.round(k * 16);
            Glass.ALPHA = base * (1f - k);
            g.text(font, p, lineX(font, p, ax, align) + dx, y + dy, Glass.fade(baseColor), shadow);
        }

        String full = fit(font, lyrCur, maxW);
        String shown = full;
        float a = 1f;
        int dy = 0;
        switch (Config.lyricAppear) {
            case 0 -> {
                String[] ws = full.split(" ");
                int n = ws.length;
                int cnt = Math.max(1, (int) Math.ceil(n * k));
                if (cnt < n) shown = String.join(" ", Arrays.copyOfRange(ws, 0, cnt));
            }
            case 1 -> a = k;
            case 2 -> { a = k; dy = Math.round((1f - k) * 6f); }
            default -> {
                long dur = Math.max(400L, Math.min(curEnd - curStart, 3500L));
                float f = Config.animations
                        ? Math.max(0f, Math.min(1f, (curPos - curStart) / (dur * 0.8f))) : 1f;
                int cnt = Math.round(full.length() * f);
                shown = full.substring(0, Math.min(full.length(), cnt));
            }
        }

        Glass.ALPHA = base * Math.max(0.05f, a);
        int x = lineX(font, full, ax, align);
        int sungChars = highlight ? Math.min(shown.length(), Math.round(full.length() * sungFrac())) : 0;
        String s1 = shown.substring(0, sungChars), s2 = shown.substring(sungChars);
        int hl = 0xFF000000 | Glass.mix(ac & 0xFFFFFF, 0xFFFFFF, 0.35f);
        if (!s1.isEmpty()) g.text(font, s1, x, y + dy, Glass.fade(hl), shadow);
        g.text(font, s2, x + font.width(s1), y + dy, Glass.fade(baseColor), shadow);
        Glass.ALPHA = base;
    }

    private static List<String> wrap(Font font, String text, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            String t = cur.length() == 0 ? w : cur + " " + w;
            if (font.width(t) <= maxW || cur.length() == 0) {
                cur = new StringBuilder(t);
            } else {
                out.add(cur.toString());
                cur = new StringBuilder(w);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    /** Lirik besar di atas cover (seperti di kartu video): teks dibungkus, kata yang sudah dinyanyikan berwarna. */
    public void coverLyrics(GuiGraphicsExtractor g, Font font, int x, int y, int s) {
        if (lyrCur.isEmpty() || !Config.showLyrics) return;
        float base = Glass.ALPHA;
        Glass.ALPHA = base * lyrK();
        g.fill(x + 3, y + 3, x + s - 3, y + s - 3, Glass.argb(80, 0, 0, 0));
        List<String> lines = wrap(font, lyrCur, s - 16);
        int maxLines = Math.max(1, (s - 12) / 11);
        if (lines.size() > maxLines) lines = lines.subList(0, maxLines);
        int ty = y + (s - lines.size() * 11) / 2;
        int remaining = Math.round(lyrCur.length() * sungFrac());
        int hl = 0xFF000000 | Glass.mix(accent() & 0xFFFFFF, 0xFFFFFF, 0.35f);
        for (String line : lines) {
            int len = line.length();
            int cs = Math.max(0, Math.min(len, remaining));
            int lx = x + (s - font.width(line)) / 2;
            String s1 = line.substring(0, cs), s2 = line.substring(cs);
            if (!s1.isEmpty()) g.text(font, s1, lx, ty, Glass.fade(hl), true);
            g.text(font, s2, lx + font.width(s1), ty, Glass.fade(0xFFFFFFFF), true);
            remaining -= len + 1;
            ty += 11;
        }
        Glass.ALPHA = base;
    }

    // =====================================================================
    //                              KARTU LAGU
    // =====================================================================

    public void card(GuiGraphicsExtractor g, DeltaTracker dt) {
        long t0 = System.nanoTime();
        advance();
        if (Config.showCard && cardE > 0.003f) {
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
        modNs += System.nanoTime() - t0;
    }

    private String titleText() {
        if (!player.hasTracks()) return "No music yet";
        if (player.title() == null) return "Ready to play";
        return player.title();
    }

    private String subText() {
        String sub;
        if (!player.hasTracks()) sub = "config/spotimc/music";
        else if (player.title() == null) sub = player.count() + " songs";
        else sub = player.artist().isEmpty() ? (player.index() + 1) + "/" + player.count() : player.artist();
        if (player.isLoading()) sub = "Loading...";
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
        if (Config.cardLyrics && Config.showLyrics && !lyrCur.isEmpty()) coverLyrics(g, font, x + 8, y + 30, 92);
        else Glass.bars(g, x + 14, y + 116, 80, 22, player.isPlaying(), 12, 0xFFFFFF);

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
        for (int dy = -R; dy < R; dy += 2) {
            double yy = dy + 1.0;
            int half = (int) Math.sqrt(Math.max(0, R * R - yy * yy));
            fillA(g, cx - half, cy + dy, cx + half, cy + dy + 2, 0xFF101014);
        }
        for (int ring = 22; ring < R - 2; ring += 6) {
            double a = spin * 0.5 + ring;
            int rx = cx + (int) (Math.cos(a) * ring), ry = cy + (int) (Math.sin(a) * ring);
            fillA(g, rx, ry, rx + 2, ry + 1, 0x33FFFFFF);
        }
        int r2 = 14;
        for (int dy = -r2; dy < r2; dy += 2) {
            double yy = dy + 1.0;
            int half = (int) Math.sqrt(Math.max(0, r2 * r2 - yy * yy));
            fillA(g, cx - half, cy + dy, cx + half, cy + dy + 2, 0xFF000000 | player.coverRgb());
        }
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
        long t0 = System.nanoTime();
        advance();
        if (Config.showTopBar && topE > 0.003f) drawTopBar(g);
        modNs += System.nanoTime() - t0;
    }

    private void drawTopBar(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        float e = Glass.ease(topE);

        boolean lyricInBar = Config.showLyrics && Config.lyricStyle == 0 && !lyrCur.isEmpty();
        String title = player.title() != null ? player.title() : "SpotiMC";
        String text = lyricInBar ? lyrCur : title;

        StringBuilder ex = new StringBuilder();
        if (Config.showClock) ex.append(LocalTime.now().format(CLOCK));
        if (Config.showFps) { if (ex.length() > 0) ex.append("  "); ex.append((int) fps).append(" FPS"); }
        if (Config.showCoords && mc.player != null) {
            if (ex.length() > 0) ex.append("  ");
            ex.append("X ").append((int) mc.player.getX()).append(" Y ").append((int) mc.player.getY())
                    .append(" Z ").append((int) mc.player.getZ());
        }
        String extra = ex.toString();
        int extraW = extra.isEmpty() ? 0 : font.width(extra) + 8;

        float target;
        if (Config.autoFit) target = font.width(text) + 20 + 14 + extraW + 12;
        else target = 220 * Config.barWidth / 100f;
        target = Math.max(120, Math.min(target, sw - 20));
        if (barW <= 0f) barW = target;
        barW += (target - barW) * (Config.animations ? 0.2f : 1f);

        int w = Math.round(barW);
        int h = Math.round(18 * Config.barSize / 100f);
        boolean notch = Config.barModel == 1;
        int x = px(1, w, sw);
        int y = notch ? -9 : py(1, h, sh, e);
        int ty = notch ? 0 : y;
        setRect(1, x, ty, w, h);

        Glass.ALPHA = e;
        try {
            int ac = accent();
            if (notch) Glass.panel(g, x, y, w, h + 9, 9, -1, Config.barTheme);
            else Glass.panel(g, x, y, w, h, 9, -1, Config.barTheme);

            int textY = ty + (h - 8) / 2;
            g.fill(x + 7, textY, x + 15, textY + 8, Glass.fade(ac));

            int maxW = w - 20 - 14 - extraW - 6;
            if (lyricInBar) {
                drawLyricAnimated(g, font, x + 20, textY, maxW, 0, Config.barStyle == 0, 0xFFFFFFFF, false, ac);
            } else {
                g.text(font, fit(font, text, maxW), x + 20, textY, Glass.fade(0xFFFFFFFF), false);
            }

            Glass.bars(g, x + w - 14, ty + h - 5, 8, 7, player.isPlaying(), 3, 0xFFFFFF);
            if (!extra.isEmpty()) g.text(font, extra, x + w - 14 - extraW, textY, Glass.fade(0xFFB3B3B3), false);
            int pw = Math.round((w - 16) * shownProg);
            if (pw > 0) g.fill(x + 8, ty + h - 2, x + 8 + pw, ty + h - 1, Glass.fade(ac));
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    // =====================================================================
    //                                 LIRIK
    // =====================================================================

    private String farLine(int from, int dir, int steps) {
        int count = 0;
        for (int i = from + dir; i >= 0 && i < player.lyricCount(); i += dir) {
            String t = player.lyricText(i);
            if (!t.isEmpty() && ++count == steps) return t;
        }
        return "";
    }

    public void lyrics(GuiGraphicsExtractor g, DeltaTracker dt) {
        long t0 = System.nanoTime();
        advance();
        if (Config.showLyrics && Config.lyricStyle != 0 && (visible || layout) && !lyrCur.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            int ac = accent();
            switch (Config.lyricStyle) {
                case 2 -> lyricSubtitle(g, font, sw, sh, ac);
                case 3 -> lyricKaraoke(g, font, sw, sh, ac);
                case 4 -> lyricNeon(g, font, sw, sh, ac);
                default -> lyricPill(g, font, sw, sh, ac);
            }
        }
        modNs += System.nanoTime() - t0;
    }

    private void lyricPill(GuiGraphicsExtractor g, Font font, int sw, int sh, int ac) {
        int maxText = Math.min(sw - 60, 320);
        int w = Math.max(80, Math.min(maxText, font.width(lyrCur)) + 32);
        final int h = 22;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        Glass.panel(g, x, y, w, h, 11);
        fillA(g, x + 8, y + 8, x + 12, y + 14, ac);
        drawLyricAnimated(g, font, x + w / 2 + 3, y + 7, w - 32, 1, true, 0xFFFFFFFF, false, ac);
    }

    private void lyricSubtitle(GuiGraphicsExtractor g, Font font, int sw, int sh, int ac) {
        String next = curIdx >= 0 ? farLine(curIdx, 1, 1) : "";
        int maxText = Math.min(sw - 40, 360);
        int w = Math.max(60, Math.min(maxText, Math.max(font.width(lyrCur), font.width(next))));
        final int h = 24;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        drawLyricAnimated(g, font, x + w / 2, y, w, 1, true, 0xFFFFFFFF, true, ac);
        String n = fit(font, next, w);
        g.text(font, n, x + w / 2 - font.width(n) / 2, y + 13, Glass.fade(0xFF9A9A9A), true);
    }

    private void lyricKaraoke(GuiGraphicsExtractor g, Font font, int sw, int sh, int ac) {
        int lines = Config.lyricLines;
        int side = (lines - 1) / 2;
        int w = Math.min(280, sw - 40);
        int h = 14 * lines + 18;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        Glass.panel(g, x, y, w, h, Config.radius);
        int align = Config.lyricAlign;
        int ax = align == 1 ? x + w / 2 : x + 14;
        int maxW = w - 28;
        // baris sebelum
        for (int j = side; j >= 1; j--) {
            String t = curIdx >= 0 ? farLine(curIdx, -1, j) : "";
            if (t.isEmpty()) continue;
            String f = fit(font, t, maxW);
            g.text(font, f, lineX(font, f, ax, align), y + 9 + (side - j) * 14, Glass.fade(0xFF7C7C7C), false);
        }
        // baris sekarang
        int cy = y + 9 + side * 14;
        drawLyricAnimated(g, font, ax, cy, maxW, align, true, 0xFFFFFFFF, false, ac);
        // baris sesudah
        for (int j = 1; j <= side; j++) {
            String t = curIdx >= 0 ? farLine(curIdx, 1, j) : (j == 1 ? farLine(-1, 1, 1) : "");
            if (t.isEmpty()) continue;
            String f = fit(font, t, maxW);
            g.text(font, f, lineX(font, f, ax, align), cy + j * 14, Glass.fade(0xFF7C7C7C), false);
        }
    }

    private void lyricNeon(GuiGraphicsExtractor g, Font font, int sw, int sh, int ac) {
        String c = fit(font, lyrCur, Math.min(sw - 40, 360));
        int w = Math.max(60, font.width(c) + 8);
        final int h = 16;
        int x = px(2, w, sw), y = py(2, h, sh, 1f);
        setRect(2, x, y, w, h);
        int glow = (ac & 0xFFFFFF) | 0x66000000;
        int tx = x + w / 2 - font.width(c) / 2, ty = y + 4;
        float base = Glass.ALPHA;
        Glass.ALPHA = base * Math.max(0.1f, lyrK());
        g.text(font, c, tx - 1, ty, Glass.fade(glow), false);
        g.text(font, c, tx + 1, ty, Glass.fade(glow), false);
        g.text(font, c, tx, ty - 1, Glass.fade(glow), false);
        g.text(font, c, tx, ty + 1, Glass.fade(glow), false);
        Glass.ALPHA = base;
        drawLyricAnimated(g, font, x + w / 2, ty, w, 1, false, 0xFFFFFFFF, false, ac);
    }

    // =====================================================================
    //                              NOTIFIKASI
    // =====================================================================

    public void toast(GuiGraphicsExtractor g, DeltaTracker dt) {
        long t0 = System.nanoTime();
        advance();
        drawToast(g);
        modNs += System.nanoTime() - t0;
    }

    private void drawToast(GuiGraphicsExtractor g) {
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
        String title = sample && toastTitle.isEmpty() ? "Song title" : toastTitle;
        String artist = sample && toastArtist.isEmpty() ? "Artist" : toastArtist;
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
