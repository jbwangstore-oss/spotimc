package com.spotimc;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Layar pengaturan kaca: kartu pemutar di kiri, panel konten yang bisa di-scroll di kanan,
 * tab melayang di bawah. Semua kontrol digambar sendiri (hover, switch, slider yang bisa digeser).
 */
public class SettingsScreen extends Screen {
    private static final String[] TABS = {"Play", "Lyrics", "Style", "Display", "Layout", "Extra", "Perf", "Keys", "Adv"};
    private static final String[] TITLES = {"Playing", "Lyrics", "Style", "Display", "Layout", "Extra", "Performance", "Controls", "Advanced"};
    private static final String[] SUBS = {"Your music, queue and library", "How and where lyrics appear",
            "Glass colors and shape", "Top bar and song display", "Move and arrange HUD elements",
            "Player behavior and tools", "Keeps the mod light and smooth", "Keys and music hotkeys",
            "Timing, profiles and reset"};
    private static final String[] TINT_SHORT = {"Crystal", "Silver", "Glacier", "Sage", "Lavender",
            "Blush", "Gold", "Sapphire", "Obsidian", "Rainbow"};
    private static int tab = 0;
    private static int lastSleep = 0;

    private record Hit(int x, int y, int w, int h, DoubleConsumer fn, boolean drag) {}

    private final MusicPlayer player;
    private final Hud hud;
    private final List<String[]> keys;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();

    private GuiGraphicsExtractor gg;
    private Font f;
    private int sideX, mainX, mainW, H, baseTop, top;
    private int sideW = 124;
    private int vx, vw, vTop, vBottom, cy;
    private int mouseX, mouseY;
    private long openT;
    private long lastNano = System.nanoTime();
    private float dt = 0.016f;
    private float pillX = -1f;
    private float scroll = 0f, scrollTarget = 0f;
    private int contentH = 0;
    private Hit dragHit = null;

    public SettingsScreen(MusicPlayer player, Hud hud, List<String[]> keys) {
        super(Component.literal("SpotiMC"));
        this.player = player;
        this.hud = hud;
        this.keys = keys;
    }

    @Override
    protected void init() {
        int gap = 8;
        mainW = Math.max(250, Math.min(372, this.width - 16 - sideW - gap));
        int total = sideW + gap + mainW;
        H = Math.min(262, this.height - 12);
        sideX = (this.width - total) / 2;
        mainX = sideX + sideW + gap;
        baseTop = (this.height - H) / 2;
        openT = System.currentTimeMillis();
        lastNano = System.nanoTime();
    }

    // ---------------- util ----------------

    private float sp() { return Config.menuSpeed / 100f; }

    private float an(String id, float target, float speed) {
        float v = anim.getOrDefault(id, target);
        v = Config.animations ? v + (target - v) * Math.min(1f, dt * speed * sp()) : target;
        anim.put(id, v);
        return v;
    }

    private boolean hover(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void text(String s, int x, int y, int color) {
        gg.text(f, s, x, y, Glass.fade(color), false);
    }

    private int accentRgb() {
        if (Config.dynamicAccent && player.title() != null) return Glass.mix(player.coverRgb(), 0xFFFFFF, 0.15f);
        return 0x1DB954;
    }

    private static String fmt(long s) {
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    private boolean vis(int h) {
        return cy >= vTop - 1 && cy + h <= vBottom + 1;
    }

    // ---------------- komponen baris ----------------

    private void section(String t) {
        if (vis(18)) text(t.toUpperCase(), vx, cy + 8, 0xFF8A8A8A);
        cy += 18;
    }

    private void note(String... lines) {
        for (String l : lines) {
            if (vis(11)) text(l, vx, cy + 1, 0xFF8A8A8A);
            cy += 11;
        }
        cy += 4;
    }

    private void toggleRow(String id, String title, String desc, boolean val, Runnable flip) {
        int h = desc == null ? 24 : 30;
        if (vis(h)) {
            boolean hv = hover(vx, cy, vw, h);
            text(Hud.fit(f, title, vw - 50), vx, cy + (desc == null ? 8 : 5), hv ? 0xFFFFFFFF : 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, vw - 50), vx, cy + 17, 0xFF8A8A8A);
            float on = an(id, val ? 1f : 0f, 12f);
            float hh = an(id + "h", hv ? 1f : 0f, 14f);
            int kx0 = vx + vw - 30, ky = cy + (h - 14) / 2;
            Glass.chip(gg, kx0, ky, 30, 14, hh, on, accentRgb());
            int kx = kx0 + 2 + Math.round(on * 16);
            gg.fill(kx, ky + 2, kx + 10, ky + 12, Glass.fade(0xFFFFFFFF));
            hits.add(new Hit(vx, cy, vw, h, d -> { flip.run(); Config.save(); }, false));
        }
        cy += h;
    }

    private void segRow(String id, String title, String desc, String[] opts, int sel, IntConsumer set) {
        int h = desc == null ? 26 : 32;
        if (vis(h)) {
            int[] ws = new int[opts.length];
            int total = 0;
            for (int i = 0; i < opts.length; i++) { ws[i] = f.width(opts[i]) + 12; total += ws[i]; }
            total += (opts.length - 1) * 2;
            int gx = vx + vw - total - 3;
            int room = Math.max(20, gx - vx - 8);
            text(Hud.fit(f, title, room), vx, cy + (desc == null ? 9 : 5), 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, room), vx, cy + 17, 0xFF8A8A8A);
            int sy = cy + (h - 16) / 2;
            Glass.chip(gg, gx - 3, sy - 2, total + 6, 20, 0f, 0f, 0xFFFFFF);
            int xx = gx;
            for (int i = 0; i < opts.length; i++) {
                final int idx = i;
                boolean hv = hover(xx, sy, ws[i], 16);
                float a = an(id + i, i == sel ? 1f : 0f, 14f);
                Glass.chip(gg, xx, sy, ws[i], 16, hv ? 1f : 0f, a, 0xFFFFFF);
                text(opts[i], xx + 6, sy + 4, a > 0.5f ? 0xFF101010 : 0xFFD8D8D8);
                hits.add(new Hit(xx, sy, ws[i], 16, d -> { set.accept(idx); Config.save(); }, false));
                xx += ws[i] + 2;
            }
        }
        cy += h;
    }

    private void sliderRow(String id, String title, String desc, String valueText, float frac, DoubleConsumer setter) {
        int h = desc == null ? 32 : 38;
        if (vis(h)) {
            text(Hud.fit(f, title, vw - 70), vx, cy + 3, 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, vw - 70), vx, cy + 14, 0xFF8A8A8A);
            int pw = f.width(valueText) + 10;
            Glass.chip(gg, vx + vw - pw, cy, pw, 14, 0f, 0f, 0xFFFFFF);
            text(valueText, vx + vw - pw + 5, cy + 3, 0xFFD0D0D0);
            int ty = cy + h - 12;
            float shown = an(id, frac, 18f);
            Glass.bar(gg, vx, ty, vw, 4, shown, 0xFF000000 | accentRgb());
            hits.add(new Hit(vx, ty - 6, vw, 16, setter, true));
        }
        cy += h;
    }

    private void buttonRow(String id, String title, String desc, String label, Runnable action) {
        int h = desc == null ? 26 : 32;
        if (vis(h)) {
            int bw = f.width(label) + 18;
            int bx = vx + vw - bw, by = cy + (h - 18) / 2;
            text(Hud.fit(f, title, bx - vx - 8), vx, cy + (desc == null ? 9 : 5), 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, bx - vx - 8), vx, cy + 17, 0xFF8A8A8A);
            smallButton(id, bx, by, bw, 18, label, false, action);
        }
        cy += h;
    }

    private void twoButtonRow(String id, String title, String desc, String l1, Runnable a1, String l2, Runnable a2) {
        int h = 32;
        if (vis(h)) {
            int w2 = f.width(l2) + 18, w1 = f.width(l1) + 18;
            int b2 = vx + vw - w2, b1 = b2 - 4 - w1, by = cy + (h - 18) / 2;
            text(Hud.fit(f, title, b1 - vx - 8), vx, cy + 5, 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, b1 - vx - 8), vx, cy + 17, 0xFF8A8A8A);
            smallButton(id + "a", b1, by, w1, 18, l1, false, a1);
            smallButton(id + "b", b2, by, w2, 18, l2, false, a2);
        }
        cy += h;
    }

    private void stepRow(String id, String title, String desc, String value, Runnable minus, Runnable plus) {
        int h = 32;
        if (vis(h)) {
            int by = cy + (h - 18) / 2;
            int plusX = vx + vw - 24, minusX = plusX - 4 - 24 - f.width("+0.0s") - 12;
            text(Hud.fit(f, title, minusX - vx - 8), vx, cy + 5, 0xFFE8E8E8);
            if (desc != null) text(Hud.fit(f, desc, minusX - vx - 8), vx, cy + 17, 0xFF8A8A8A);
            smallButton(id + "m", minusX, by, 24, 18, "-", false, minus);
            text(value, minusX + 24 + 6, by + 5, 0xFFFFFFFF);
            smallButton(id + "p", plusX, by, 24, 18, "+", false, plus);
        }
        cy += h;
    }

    private void statRow(String title, String value, int color) {
        if (vis(22)) {
            text(title, vx, cy + 7, 0xFFE8E8E8);
            text(value, vx + vw - f.width(value), cy + 7, color);
        }
        cy += 22;
    }

    private void chipGrid(String id, String[] names, int sel, int perRow, IntConsumer set) {
        int gap = 4;
        int w = (vw - (perRow - 1) * gap) / perRow;
        for (int start = 0; start < names.length; start += perRow) {
            if (vis(24)) {
                for (int c = 0; c < perRow && start + c < names.length; c++) {
                    final int idx = start + c;
                    int x = vx + c * (w + gap);
                    smallButton(id + idx, x, cy, w, 20, names[idx], idx == sel, () -> set.accept(idx));
                }
            }
            cy += 24;
        }
    }

    private void trackRow(String id, int idx) {
        int h = 24;
        if (vis(h)) {
            boolean cur = idx == player.index();
            boolean hv = hover(vx, cy, vw, h - 2);
            float a = an(id + "h", hv ? 1f : 0f, 14f);
            Glass.chip(gg, vx, cy, vw, h - 2, a, cur ? 0.6f : 0f, accentRgb());
            Glass.cover(gg, vx + 4, cy + 3, 16, player.coverRgbOf(idx), 3);
            String t = player.titleOf(idx);
            String ar = player.artistOf(idx);
            text(Hud.fit(f, t, vw - 70), vx + 26, cy + 3, 0xFFFFFFFF);
            text(Hud.fit(f, ar.isEmpty() ? "Track " + (idx + 1) : ar, vw - 70), vx + 26, cy + 12, 0xFFA0A0A0);
            if (player.isLiked(idx)) text("<3", vx + vw - 20, cy + 8, 0xFF000000 | accentRgb());
            hits.add(new Hit(vx, cy, vw, h - 2, d -> player.play(idx), false));
        }
        cy += h;
    }

    private void smallButton(String id, int x, int y, int w, int h, String label, boolean selected, Runnable action) {
        float hv = an(id + "h", hover(x, y, w, h) ? 1f : 0f, 14f);
        float on = an(id + "s", selected ? 1f : 0f, 12f);
        Glass.chip(gg, x, y, w, h, hv, on, accentRgb());
        String s = Hud.fit(f, label, w - 6);
        text(s, x + (w - f.width(s)) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, d -> action.run(), false));
    }

    private void iconButton(String id, int x, int y, int w, int h, int kind, Runnable action) {
        float hv = an(id + "h", hover(x, y, w, h) ? 1f : 0f, 14f);
        Glass.chip(gg, x, y, w, h, hv, kind == 1 ? 1f : 0f, accentRgb());
        int cx = x + w / 2, cyy = y + h / 2;
        if (kind == 0) Glass.iconPrev(gg, cx, cyy, 8, 0xFFFFFFFF);
        else if (kind == 2) Glass.iconNext(gg, cx, cyy, 8, 0xFFFFFFFF);
        else if (player.isPlaying()) Glass.iconPause(gg, cx, cyy, 8, 0xFFFFFFFF);
        else Glass.iconPlay(gg, cx, cyy, 9, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, d -> action.run(), false));
    }

    // ---------------- render ----------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long nn = System.nanoTime();
        dt = Math.min(0.1f, (nn - lastNano) / 1_000_000_000f);
        lastNano = nn;
        gg = g;
        f = this.font;
        mouseX = mx;
        mouseY = my;
        hits.clear();

        // slider yang sedang digeser
        if (dragHit != null) {
            if (this.minecraft.mouseHandler.isLeftPressed()) {
                dragHit.fn().accept(Math.max(0.0, Math.min(1.0, (mx - dragHit.x()) / (double) dragHit.w())));
            } else {
                dragHit = null;
                Config.save();
            }
        }

        float o = Config.animations
                ? Glass.ease((System.currentTimeMillis() - openT) / (280f / sp())) : 1f;
        top = baseTop + (int) ((1f - o) * 16);

        Glass.ALPHA = o;
        try {
            g.fill(0, 0, this.width, this.height, Glass.argb(80, 0, 0, 0));
            drawSide();
            drawMain();
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    private void drawSide() {
        int x = sideX, y = top, w = sideW;
        Glass.panel(gg, x, y, w, H, Config.radius, player.title() != null ? player.coverRgb() : -1);

        gg.fill(x + 10, y + 11, x + 16, y + 17, Glass.fade(0xFF000000 | accentRgb()));
        text("SpotiMC", x + 21, y + 9, 0xFFFFFFFF);
        text(player.isPaused() ? "Paused" : (player.isPlaying() ? "Now playing" : "Idle"), x + 21, y + 19, 0xFFB3B3B3);

        int cs = w - 20;
        Glass.cover(gg, x + 10, y + 32, cs, player.coverRgb(), 7);
        if (Config.showLyrics && !hud.currentLyricLine().isEmpty()) hud.coverLyrics(gg, f, x + 10, y + 32, cs);

        String title = player.title() != null ? player.title() : (player.hasTracks() ? "Ready to play" : "No music yet");
        String sub = player.title() != null ? (player.artist().isEmpty() ? (player.index() + 1) + "/" + player.count() : player.artist())
                : (player.hasTracks() ? player.count() + " songs" : "Add files to music folder");
        if (player.isLoading()) sub = "Loading...";
        text(Hud.fit(f, title, w - 20), x + 10, y + 142, 0xFFFFFFFF);
        text(Hud.fit(f, sub, w - 20), x + 10, y + 153, 0xFFB3B3B3);

        // seek (geser)
        int by = y + 170;
        float shown = an("seek", player.progress(), 18f);
        Glass.bar(gg, x + 10, by, w - 20, 4, shown, 0xFFFFFFFF);
        hits.add(new Hit(x + 10, by - 6, w - 20, 16, player::seekFraction, true));
        text(fmt(player.positionSec()), x + 10, by + 8, 0xFF8A8A8A);
        String len = fmt(player.lengthSec());
        text(len, x + w - 10 - f.width(len), by + 8, 0xFF8A8A8A);

        // volume (geser)
        int vy = y + 192;
        text("Vol", x + 10, vy, 0xFFB3B3B3);
        int bx = x + 30, bw = w - 40 - 22;
        Glass.bar(gg, bx, vy + 3, bw, 4, an("vol", Config.volume / 100f, 18f), 0xFF000000 | accentRgb());
        hits.add(new Hit(bx, vy - 3, bw, 16, d -> player.setVolume((int) Math.round(d * 20) * 5), true));
        String pct = Config.volume + "%";
        text(pct, x + w - 10 - f.width(pct), vy, 0xFF8A8A8A);

        // kontrol
        int ry = y + 206;
        iconButton("s_prev", x + 8, ry, 24, 18, 0, player::prev);
        iconButton("s_play", x + 34, ry, 32, 18, 1, player::toggle);
        iconButton("s_next", x + 68, ry, 24, 18, 2, player::next);
        boolean liked = player.index() >= 0 && player.isLiked(player.index());
        smallButton("s_like", x + 94, ry, 22, 18, "<3", liked,
                () -> { if (player.index() >= 0) player.toggleLike(player.index()); });

        if (H >= 244) {
            boolean has = player.hasLyrics();
            gg.fill(x + 10, y + 237, x + 15, y + 242, Glass.fade(has ? 0xFF000000 | accentRgb() : 0xFF6A6A6A));
            text(has ? "Synced lyrics" : "No lyrics file", x + 20, y + 235, has ? 0xFFE0E0E0 : 0xFF8A8A8A);
        }
    }

    private void drawMain() {
        int x = mainX, y = top, w = mainW;
        Glass.panel(gg, x, y, w, H, Math.max(10, Config.radius), -1);

        // header
        Glass.chip(gg, x + 14, y + 12, 26, 26, 0f, 0f, accentRgb());
        Glass.tabIcon(gg, tab, x + 27, y + 25, 0xFFFFFFFF);
        text(TITLES[tab], x + 48, y + 13, 0xFFFFFFFF);
        text(Hud.fit(f, SUBS[tab], w - 48 - 40), x + 48, y + 25, 0xFFA0A0A0);
        smallButton("close", x + w - 30, y + 12, 18, 18, "x", false, this::onClose);
        gg.fill(x + 12, y + 42, x + w - 12, y + 43, Glass.argb(50, 255, 255, 255));

        // area konten
        vx = x + 16;
        vw = w - 32;
        vTop = y + 48;
        vBottom = y + H - 44;
        float maxScroll = Math.max(0, contentH - (vBottom - vTop));
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget));
        scroll += (scrollTarget - scroll) * (Config.animations ? Math.min(1f, dt * 16f) : 1f);
        cy = vTop - Math.round(scroll);

        switch (tab) {
            case 0 -> drawPlaying();
            case 1 -> drawLyrics();
            case 2 -> drawStyle();
            case 3 -> drawDisplay();
            case 4 -> drawLayout();
            case 5 -> drawExtra();
            case 6 -> drawPerf();
            case 7 -> drawKeys();
            default -> drawAdvanced();
        }
        contentH = cy + Math.round(scroll) - vTop;

        // scrollbar
        int viewH = vBottom - vTop;
        if (contentH > viewH) {
            int th = Math.max(16, viewH * viewH / contentH);
            int ty = vTop + Math.round((viewH - th) * (scroll / Math.max(1f, contentH - viewH)));
            gg.fill(x + w - 9, vTop, x + w - 7, vBottom, Glass.argb(30, 255, 255, 255));
            gg.fill(x + w - 9, ty, x + w - 7, ty + th, Glass.argb(140, 255, 255, 255));
        }

        drawTabs(x, y, w);
    }

    private void drawTabs(int x, int y, int w) {
        int bx = x + 10, by = y + H - 38, bw = w - 20, bh = 30;
        Glass.panel(gg, bx, by, bw, bh, 12, -1);
        int n = TABS.length;
        int tw = (bw - 8) / n;
        int x0 = bx + 4;
        float target = x0 + tab * tw;
        if (pillX < 0) pillX = target;
        pillX = Config.animations ? pillX + (target - pillX) * Math.min(1f, dt * 14f * sp()) : target;
        Glass.chip(gg, Math.round(pillX), by + 3, tw, bh - 6, 0.2f, 1f, 0xFFFFFF);
        for (int i = 0; i < n; i++) {
            final int idx = i;
            int tx = x0 + i * tw;
            boolean sel = i == tab;
            boolean hv = hover(tx, by, tw, bh);
            int col = sel ? 0xFF101010 : (hv ? 0xFFFFFFFF : 0xFFB8B8B8);
            Glass.tabIcon(gg, i, tx + tw / 2, by + 11, col);
            String s = Hud.fit(f, TABS[i], tw - 1);
            text(s, tx + (tw - f.width(s)) / 2, by + 19, col);
            hits.add(new Hit(tx, by, tw, bh, d -> { tab = idx; scrollTarget = 0f; scroll = 0f; contentH = 0; }, false));
        }
    }

    // ---------------- tab: Playing ----------------

    private void drawPlaying() {
        section("Playback");
        toggleRow("shuf", "Shuffle", "Play songs in random order", Config.shuffle, () -> Config.shuffle = !Config.shuffle);
        segRow("rep", "Repeat", null, new String[]{"Off", "All", "One"}, Config.repeat, v -> Config.repeat = v);
        toggleRow("liked", "Liked songs only", "Only play songs you liked", Config.likedOnly, () -> Config.likedOnly = !Config.likedOnly);

        List<Integer> next = player.nextUp(3);
        if (!next.isEmpty()) {
            section("Up next");
            for (int i = 0; i < next.size(); i++) trackRow("up" + i, next.get(i));
        }
        section("Library (" + player.count() + ")");
        if (player.count() == 0) {
            note("Put .wav or .mp3 files in:", ".minecraft/config/spotimc/music");
        }
        for (int i = 0; i < player.count(); i++) {
            if (player.visibleInList(i)) trackRow("lib" + i, i);
        }
    }

    // ---------------- tab: Lyrics ----------------

    private void drawLyrics() {
        section("Style");
        chipGrid("ly", Config.LYRIC_STYLES, Config.lyricStyle, 3, v -> { Config.lyricStyle = v; Config.save(); });
        section("Layout");
        sliderRow("ll", "Lines at once", "Used by the Karaoke style", String.valueOf(Config.lyricLines),
                (Config.lyricLines - 1) / 4f, d -> Config.lyricLines = 1 + (int) Math.round(d * 4));
        segRow("la", "Alignment", null, new String[]{"Left", "Center"}, Config.lyricAlign, v -> Config.lyricAlign = v);
        section("Animation");
        segRow("lap", "Appear", null, new String[]{"Word by word", "Fade", "Rise", "Typed"}, Config.lyricAppear, v -> Config.lyricAppear = v);
        segRow("ldi", "Disappear", null, new String[]{"Float up", "Drift", "Fade"}, Config.lyricDisappear, v -> Config.lyricDisappear = v);
        sliderRow("lsp", "Animation speed", null, String.format("%.2fx", Config.lyricSpeed / 100f),
                (Config.lyricSpeed - 50) / 150f, d -> Config.lyricSpeed = 50 + (int) Math.round(d * 30) * 5);
        section("Advanced");
        toggleRow("lsh", "Show lyrics", "Synced lyrics from .lrc files", Config.showLyrics, () -> Config.showLyrics = !Config.showLyrics);
        toggleRow("lnt", "Music notes", "Shows notes where the song has no words", Config.musicNotes, () -> Config.musicNotes = !Config.musicNotes);
        toggleRow("lcv", "Lyrics on cover", "Big lyrics over the song card cover", Config.cardLyrics, () -> Config.cardLyrics = !Config.cardLyrics);
        note("Lyrics: put a .lrc file with the same name as the song,", "e.g. Artist - Title.mp3 + Artist - Title.lrc");
    }

    // ---------------- tab: Style ----------------

    private void drawStyle() {
        section("Glass tint");
        chipGrid("ti", TINT_SHORT, Config.tint, 5, v -> { Config.tint = v; Config.save(); });
        section("Shape");
        sliderRow("rad", "Glass corner radius", null, Config.radius + "px", Config.radius / 16f,
                d -> Config.radius = (int) Math.round(d * 16));
        sliderRow("opa", "Glass opacity", null, Config.opacity + "%", (Config.opacity - 10) / 90f,
                d -> Config.opacity = 10 + (int) Math.round(d * 18) * 5);
        section("Color");
        toggleRow("dyn", "Accent follows cover", "Highlight color changes with each song", Config.dynamicAccent,
                () -> Config.dynamicAccent = !Config.dynamicAccent);
    }

    // ---------------- tab: Display ----------------

    private void drawDisplay() {
        section("Top bar");
        toggleRow("tb", "Show top bar", "Song and lyrics at the top", Config.showTopBar, () -> Config.showTopBar = !Config.showTopBar);
        segRow("tbs", "Top bar style", "Karaoke lyrics or just the song", new String[]{"Karaoke", "Simple"}, Config.barStyle, v -> Config.barStyle = v);
        segRow("tbm", "Top bar model", "Floating pill or attached notch", new String[]{"Dynamic Island", "Notch"}, Config.barModel, v -> Config.barModel = v);
        segRow("tbt", "Top bar theme", "Glass look of the top bar", new String[]{"Black tint", "Liquid Glass", "Frosted Glass"}, Config.barTheme, v -> Config.barTheme = v);
        sliderRow("tbz", "Top bar size", null, String.format("%.2fx", Config.barSize / 100f),
                (Config.barSize - 80) / 60f, d -> Config.barSize = 80 + (int) Math.round(d * 12) * 5);
        toggleRow("taf", "Auto fit title", "Widens the bar so the full text is visible", Config.autoFit, () -> Config.autoFit = !Config.autoFit);
        sliderRow("tbw", "Top bar width", "Used when auto fit is off", Config.barWidth + "%",
                (Config.barWidth - 60) / 140f, d -> Config.barWidth = 60 + (int) Math.round(d * 14) * 10);
        section("Info in top bar");
        toggleRow("clk", "Clock", "Shows real-world time", Config.showClock, () -> Config.showClock = !Config.showClock);
        toggleRow("crd", "Coordinates", "Shows X, Y, Z", Config.showCoords, () -> Config.showCoords = !Config.showCoords);
        toggleRow("fps", "FPS", "Shows frames per second", Config.showFps, () -> Config.showFps = !Config.showFps);
        section("Song display");
        toggleRow("cd", "Show song card", "Cover, title, controls", Config.showCard, () -> Config.showCard = !Config.showCard);
        chipGrid("cs", Config.CARD_STYLES, Config.cardStyle, 5, v -> { Config.cardStyle = v; Config.save(); });
        toggleRow("ts", "Song notification", "Slides in when a new song starts", Config.toast, () -> Config.toast = !Config.toast);
    }

    // ---------------- tab: Layout ----------------

    private void drawLayout() {
        section("Positions");
        buttonRow("lay", "Move HUD elements", "Song card, top bar, lyrics, notification", "Open",
                () -> this.minecraft.gui.setScreen(new LayoutScreen(hud, player, this)));
        buttonRow("layr", "Reset positions", "Put everything back to default", "Reset",
                () -> { Config.resetPositions(); Config.save(); });
        note("In the editor: press and drag an element, release to drop.",
                "Elements snap to the center and edges of the screen.");
    }

    // ---------------- tab: Extra ----------------

    private void drawExtra() {
        section("Player");
        toggleRow("auto", "Autoplay in world", "Starts music when you join a world", Config.autoplay, () -> Config.autoplay = !Config.autoplay);
        toggleRow("fad", "Fade in", "Volume rises smoothly when a song starts", Config.fade, () -> Config.fade = !Config.fade);
        section("Sleep timer");
        segRow("slp", "Stop music after", null, new String[]{"Off", "15m", "30m", "60m"},
                lastSleep == 15 ? 1 : lastSleep == 30 ? 2 : lastSleep == 60 ? 3 : 0, v -> {
                    int[] m = {0, 15, 30, 60};
                    lastSleep = m[v];
                    player.setSleepMinutes(lastSleep);
                });
        int rem = player.sleepRemainingSec();
        note(rem > 0 ? "Music stops in " + fmt(rem) : "Music will not stop automatically.");
    }

    // ---------------- tab: Performance ----------------

    private void drawPerf() {
        section("Right now");
        statRow("Frame rate", ((int) hud.fps()) + " FPS", 0xFF000000 | accentRgb());
        statRow("Mod cost", String.format("%.2f ms / frame", hud.modMs()), 0xFFE0E0E0);
        section("Mod graphics");
        segRow("q", "Mod graphics", "Fewer glass layers and less shine = more FPS",
                new String[]{"Ultra Low", "Low", "Medium", "High"}, Config.quality, v -> Config.quality = v);
        toggleRow("an", "Animations", "Slides, shine, visualizer and transitions", Config.animations, () -> Config.animations = !Config.animations);
        sliderRow("ms", "Menu animation speed", null, String.format("%.2fx", Config.menuSpeed / 100f),
                (Config.menuSpeed - 50) / 150f, d -> Config.menuSpeed = 50 + (int) Math.round(d * 30) * 5);
        note("No blur shader is used, so the glass stays cheap.", "The visualizer is a simulated animation.");
    }

    // ---------------- tab: Controls ----------------

    private void drawKeys() {
        section("Keys");
        for (String[] k : keys) {
            if (vis(22)) {
                text(k[0], vx, cy + 7, 0xFFE8E8E8);
                int kw = f.width(k[1]) + 14;
                Glass.chip(gg, vx + vw - kw, cy + 2, kw, 18, 0f, 0f, 0xFFFFFF);
                text(k[1], vx + vw - kw + 7, cy + 7, 0xFFFFFFFF);
            }
            cy += 22;
        }
        section("Options");
        toggleRow("mk", "Music keys", "Turn all music hotkeys on or off", Config.musicKeys, () -> Config.musicKeys = !Config.musicKeys);
        note("Change keys in Options > Controls > SpotiMC.");
    }

    // ---------------- tab: Advanced ----------------

    private void drawAdvanced() {
        section("Lyrics timing");
        String off = String.format("%+.1fs", Config.lyricOffset / 1000f);
        stepRow("off", "Timing offset", "Lyrics earlier (-) or later (+)", off,
                () -> { Config.lyricOffset = Math.max(-3000, Config.lyricOffset - 100); Config.save(); },
                () -> { Config.lyricOffset = Math.min(3000, Config.lyricOffset + 100); Config.save(); });
        buttonRow("rl", "Find lyrics again", "Reads the .lrc file of this song once more", "Retry", player::reloadLyrics);
        section("Profiles");
        for (int n = 1; n <= 3; n++) {
            final int slot = n;
            twoButtonRow("pf" + n, "Profile " + n, Config.profileExists(n) ? "Saved" : "Empty",
                    "Save", () -> Config.saveProfile(slot),
                    "Load", () -> Config.loadProfile(slot));
        }
        section("Reset");
        buttonRow("rs", "Reset everything", "All settings back to default (liked songs stay)", "Reset",
                () -> { Config.resetAll(); Config.save(); });
        buttonRow("rlk", "Clear liked songs", "Removes every like", "Clear",
                () -> { Config.likes.clear(); Config.save(); });
    }

    // ---------------- input ----------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
                double frac = Math.max(0.0, Math.min(1.0, (mx - h.x()) / h.w()));
                h.fn().accept(frac);
                if (h.drag()) dragHit = h;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        float maxScroll = Math.max(0, contentH - (vBottom - vTop));
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget - (float) dy * 24f));
        return true;
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(null);
    }
}
