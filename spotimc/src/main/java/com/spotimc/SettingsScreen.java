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

/** Layar pengaturan kaca beranimasi (digambar sendiri: hover, switch, slider, tab geser). */
public class SettingsScreen extends Screen {
    private static final String[] TABS = {"Playing", "Lyrics", "Style", "Display", "Layout", "Extra", "Perform", "Keys"};
    private static final int W = 400, H = 256;
    private static int tab = 0;
    private static int lastSleep = 0;

    private record Hit(int x, int y, int w, int h, DoubleConsumer fn) {}

    private final MusicPlayer player;
    private final Hud hud;
    private final List<String> keyHints;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();

    private GuiGraphicsExtractor gg;
    private Font f;
    private int left, baseTop, top;
    private int mouseX, mouseY;
    private long openT, lastNano = System.nanoTime();
    private float dt = 0.016f;
    private float pillX = -1f;
    private int trackOffset = 0;

    public SettingsScreen(MusicPlayer player, Hud hud, List<String> keyHints) {
        super(Component.literal("SpotiMC"));
        this.player = player;
        this.hud = hud;
        this.keyHints = keyHints;
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        baseTop = (this.height - H) / 2;
        openT = System.currentTimeMillis();
        lastNano = System.nanoTime();
    }

    // ---------------- util ----------------

    private float an(String id, float target, float speed) {
        float v = anim.getOrDefault(id, target);
        v = Config.animations ? v + (target - v) * Math.min(1f, dt * speed) : target;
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

    private void button(String id, int x, int y, int w, int h, String label, boolean selected, Runnable action) {
        float hv = an(id + "h", hover(x, y, w, h) ? 1f : 0f, 14f);
        float on = an(id + "s", selected ? 1f : 0f, 12f);
        Glass.chip(gg, x, y, w, h, hv, on, accentRgb());
        text(Hud.fit(f, label, w - 6), x + (w - Math.min(w - 6, f.width(label))) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, v -> action.run()));
    }

    /** kind: 0 prev, 1 play/pause, 2 next */
    private void iconButton(String id, int x, int y, int w, int h, int kind, Runnable action) {
        float hv = an(id + "h", hover(x, y, w, h) ? 1f : 0f, 14f);
        Glass.chip(gg, x, y, w, h, hv, kind == 1 ? 1f : 0f, accentRgb());
        int cx = x + w / 2, cy = y + h / 2;
        if (kind == 0) Glass.iconPrev(gg, cx, cy, 9, 0xFFFFFFFF);
        else if (kind == 2) Glass.iconNext(gg, cx, cy, 9, 0xFFFFFFFF);
        else if (player.isPlaying()) Glass.iconPause(gg, cx, cy, 9, 0xFFFFFFFF);
        else Glass.iconPlay(gg, cx, cy, 10, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, v -> action.run()));
    }

    private void toggle(String id, int y, String label, boolean value, Runnable flip) {
        int rx = left + 20, rw = W - 40;
        boolean hv = hover(rx, y - 2, rw, 18);
        text(label, rx, y + 3, hv ? 0xFFFFFFFF : 0xFFE6E6E6);
        float on = an(id, value ? 1f : 0f, 12f);
        float h = an(id + "h", hv ? 1f : 0f, 14f);
        int sx = left + W - 20 - 30;
        Glass.chip(gg, sx, y, 30, 14, h, on, accentRgb());
        int kx = sx + 2 + Math.round(on * 16);
        gg.fill(kx, y + 2, kx + 10, y + 12, Glass.fade(0xFFFFFFFF));
        hits.add(new Hit(rx, y - 2, rw, 18, v -> flip.run()));
    }

    private void slider(String id, int y, String label, String value, float frac, DoubleConsumer setter) {
        int x = left + 20, w = W - 40;
        text(label, x, y, 0xFFE6E6E6);
        text(value, x + w - f.width(value), y, 0xFFB3B3B3);
        float shown = an(id, frac, 16f);
        Glass.bar(gg, x, y + 13, w, 4, shown, 0xFF000000 | accentRgb());
        hits.add(new Hit(x, y + 8, w, 14, setter));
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

        float o = Config.animations ? Glass.ease((System.currentTimeMillis() - openT) / 280f) : 1f;
        top = baseTop + (int) ((1f - o) * 16);

        Glass.ALPHA = o;
        try {
            g.fill(0, 0, this.width, this.height, Glass.argb(80, 0, 0, 0));
            Glass.panel(g, left, top, W, H, Math.max(10, Config.radius), player.title() != null ? player.coverRgb() : -1);

            text("SpotiMC", left + 20, top + 14, 0xFFFFFFFF);
            text(TABS[tab], left + 20 + f.width("SpotiMC") + 8, top + 14, 0xFFB3B3B3);
            g.fill(left + 16, top + 28, left + W - 16, top + 29, Glass.argb(60, 255, 255, 255));

            switch (tab) {
                case 0 -> drawPlaying();
                case 1 -> drawLyrics();
                case 2 -> drawStyle();
                case 3 -> drawDisplay();
                case 4 -> drawLayout();
                case 5 -> drawExtra();
                case 6 -> drawPerform();
                default -> drawKeys();
            }
            drawTabs();
        } finally {
            Glass.ALPHA = 1f;
        }
    }

    private void drawTabs() {
        int tw = 46, gap = 3;
        int total = TABS.length * tw + (TABS.length - 1) * gap;
        int x0 = left + (W - total) / 2;
        int y = top + H - 28;
        float target = x0 + tab * (tw + gap);
        if (pillX < 0) pillX = target;
        pillX = Config.animations ? pillX + (target - pillX) * Math.min(1f, dt * 14f) : target;
        Glass.chip(gg, Math.round(pillX), y, tw, 20, 0.25f, 1f, accentRgb());
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            int x = x0 + i * (tw + gap);
            boolean hv = hover(x, y, tw, 20);
            String s = TABS[i];
            text(s, x + (tw - f.width(s)) / 2, y + 6, (i == tab || hv) ? 0xFFFFFFFF : 0xFFB3B3B3);
            hits.add(new Hit(x, y, tw, 20, v -> { tab = idx; }));
        }
    }

    // ---------------- tab: Playing ----------------

    private void drawPlaying() {
        int x = left + 20, y = top + 36;
        Glass.cover(gg, x, y, 44, player.coverRgb(), 6);
        String t = player.title() == null ? "Belum ada lagu diputar" : player.title();
        String a = player.artist() == null ? "" : player.artist();
        if (a.isEmpty()) a = player.count() + " lagu di folder";
        if (player.isLoading()) a = "Memuat...";
        text(Hud.fit(f, t, W - 40 - 56), x + 54, y + 8, 0xFFFFFFFF);
        text(Hud.fit(f, a, W - 40 - 56), x + 54, y + 22, 0xFFB3B3B3);
        Glass.bars(gg, x + 54, y + 42, 40, 10, player.isPlaying(), 7, 0xFFFFFF);

        // progress (klik untuk seek)
        text(fmt(player.positionSec()), x, top + 86, 0xFFB3B3B3);
        String len = fmt(player.lengthSec());
        text(len, x + W - 40 - f.width(len), top + 86, 0xFFB3B3B3);
        float shown = an("prog", player.progress(), 16f);
        Glass.bar(gg, x, top + 98, W - 40, 4, shown, 0xFF000000 | accentRgb());
        hits.add(new Hit(x, top + 93, W - 40, 14, v -> player.seekFraction(v)));

        int ry = top + 110;
        iconButton("prev", x, ry, 34, 20, 0, player::prev);
        iconButton("play", x + 38, ry, 44, 20, 1, player::toggle);
        iconButton("next", x + 86, ry, 34, 20, 2, player::next);
        button("shuf", x + 130, ry, 64, 20, "Shuffle", Config.shuffle, () -> { Config.shuffle = !Config.shuffle; Config.save(); });
        String[] rep = {"Repeat off", "Repeat all", "Repeat 1"};
        button("rep", x + 198, ry, 80, 20, rep[Config.repeat], Config.repeat != 0,
                () -> { Config.repeat = (Config.repeat + 1) % 3; Config.save(); });
        boolean liked = player.index() >= 0 && player.isLiked(player.index());
        button("like", x + 282, ry, 78, 20, liked ? "Liked" : "Like", liked,
                () -> { if (player.index() >= 0) player.toggleLike(player.index()); });

        slider("vol", top + 138, "Volume", Config.volume + "%", Config.volume / 100f,
                v -> player.setVolume((int) Math.round(v * 20) * 5));

        // daftar lagu
        List<Integer> vis = new ArrayList<>();
        for (int i = 0; i < player.count(); i++) if (player.visibleInList(i)) vis.add(i);
        int rows = 3;
        trackOffset = Math.max(0, Math.min(trackOffset, Math.max(0, vis.size() - rows)));
        int ly = top + 162;
        if (vis.isEmpty()) {
            text(player.count() == 0 ? "Taruh file .wav / .mp3 di .minecraft/config/spotimc/music" : "Belum ada lagu favorit",
                    x, ly + 6, 0xFFB3B3B3);
        }
        for (int r = 0; r < rows && trackOffset + r < vis.size(); r++) {
            final int idx = vis.get(trackOffset + r);
            int yy = ly + r * 20;
            int rw = W - 40 - 52;
            boolean cur = idx == player.index();
            float hv = an("row" + r, hover(x, yy, rw, 18) ? 1f : 0f, 14f);
            Glass.chip(gg, x, yy, rw, 18, hv, cur ? 0.7f : 0f, accentRgb());
            String name = (idx + 1) + ". " + player.label(idx) + (player.isLiked(idx) ? "  <3" : "");
            text(Hud.fit(f, name, rw - 10), x + 6, yy + 5, 0xFFFFFFFF);
            hits.add(new Hit(x, yy, rw, 18, v -> player.play(idx)));
        }
        int maxOff = Math.max(0, vis.size() - rows);
        button("up", left + W - 20 - 44, ly, 44, 18, "^", false, () -> trackOffset = Math.max(0, trackOffset - 1));
        button("dn", left + W - 20 - 44, ly + 20, 44, 18, "v", false, () -> trackOffset = Math.min(maxOff, trackOffset + 1));
    }

    // ---------------- tab: Lyrics ----------------

    private void drawLyrics() {
        int x = left + 20;
        text("Gaya tampilan lirik", x, top + 36, 0xFFFFFFFF);
        int bw = 114, gap = 9;
        for (int i = 0; i < Config.LYRIC_STYLES.length; i++) {
            final int idx = i;
            int col = i % 3, row = i / 3;
            button("ly" + i, x + col * (bw + gap), top + 50 + row * 24, bw, 20, Config.LYRIC_STYLES[i],
                    i == Config.lyricStyle, () -> { Config.lyricStyle = idx; Config.save(); });
        }
        toggle("t_lyr", top + 108, "Tampilkan lirik", Config.showLyrics, () -> { Config.showLyrics = !Config.showLyrics; Config.save(); });
        toggle("t_toast", top + 134, "Notifikasi saat lagu berganti", Config.toast, () -> { Config.toast = !Config.toast; Config.save(); });
        text("Lirik tersinkron: taruh file .lrc dengan nama sama", x, top + 168, 0xFFB3B3B3);
        text("dengan lagunya. Contoh: Artis - Judul.mp3 + Artis - Judul.lrc", x, top + 180, 0xFFB3B3B3);
        text("Pindahkan lirik di tab Layout.", x, top + 192, 0xFFB3B3B3);
        text(player.hasLyrics() ? "Lagu ini punya lirik." : "Lagu ini belum punya lirik.", x, top + 208, 0xFF000000 | accentRgb());
    }

    // ---------------- tab: Style ----------------

    private void drawStyle() {
        int x = left + 20;
        text("Glass tint: " + Config.TINT_NAMES[Config.tint], x, top + 38, 0xFFFFFFFF);
        int bw = 68, gap = 5;
        for (int i = 0; i < Config.TINT_SHORT.length; i++) {
            final int idx = i;
            int col = i % 5, row = i / 5;
            button("tint" + i, x + col * (bw + gap), top + 52 + row * 24, bw, 20, Config.TINT_SHORT[i],
                    i == Config.tint, () -> { Config.tint = idx; Config.save(); });
        }
        slider("rad", top + 108, "Glass corner radius", Config.radius + "px", Config.radius / 16f,
                v -> { Config.radius = (int) Math.round(v * 16); Config.save(); });
        slider("opa", top + 134, "Glass opacity", Config.opacity + "%", (Config.opacity - 10) / 90f,
                v -> { Config.opacity = 10 + (int) Math.round(v * 18) * 5; Config.save(); });
        toggle("t_dyn", top + 168, "Warna aksen mengikuti cover lagu", Config.dynamicAccent,
                () -> { Config.dynamicAccent = !Config.dynamicAccent; Config.save(); });
    }

    // ---------------- tab: Display ----------------

    private void drawDisplay() {
        toggle("d_card", top + 42, "Tampilkan kartu lagu", Config.showCard, () -> { Config.showCard = !Config.showCard; Config.save(); });
        toggle("d_bar", top + 68, "Tampilkan top bar", Config.showTopBar, () -> { Config.showTopBar = !Config.showTopBar; Config.save(); });
        toggle("d_clock", top + 94, "Jam di top bar", Config.showClock, () -> { Config.showClock = !Config.showClock; Config.save(); });
        toggle("d_fit", top + 120, "Auto fit judul", Config.autoFit, () -> { Config.autoFit = !Config.autoFit; Config.save(); });
        slider("d_w", top + 150, "Lebar top bar (jika auto fit mati)", Config.barWidth + "%", (Config.barWidth - 60) / 140f,
                v -> { Config.barWidth = 60 + (int) Math.round(v * 14) * 10; Config.save(); });
        text("Gaya kartu dan posisi ada di tab Layout.", left + 20, top + 190, 0xFFB3B3B3);
    }

    // ---------------- tab: Layout ----------------

    private void drawLayout() {
        int x = left + 20;
        text("Gaya tampilan lagu", x, top + 36, 0xFFFFFFFF);
        int bw = 114, gap = 9;
        for (int i = 0; i < Config.CARD_STYLES.length; i++) {
            final int idx = i;
            int col = i % 3, row = i / 3;
            button("cs" + i, x + col * (bw + gap), top + 50 + row * 24, bw, 20, Config.CARD_STYLES[i],
                    i == Config.cardStyle, () -> { Config.cardStyle = idx; Config.save(); });
        }
        text("Posisi elemen HUD", x, top + 112, 0xFFFFFFFF);
        button("lay_go", x, top + 126, 170, 22, "Pindahkan elemen HUD", true,
                () -> this.minecraft.gui.setScreen(new LayoutScreen(hud, player, this)));
        button("lay_rs", x + 180, top + 126, 120, 22, "Reset posisi", false,
                () -> { Config.resetPositions(); Config.save(); });
        text("Klik elemen (kartu, top bar, lirik, notifikasi) untuk", x, top + 162, 0xFFB3B3B3);
        text("mengangkatnya, gerakkan mouse, lalu klik lagi untuk", x, top + 174, 0xFFB3B3B3);
        text("meletakkan. Posisi menempel ke tengah dan tepi layar.", x, top + 186, 0xFFB3B3B3);
    }

    // ---------------- tab: Extra ----------------

    private void drawExtra() {
        toggle("e_auto", top + 40, "Putar otomatis saat masuk dunia", Config.autoplay, () -> { Config.autoplay = !Config.autoplay; Config.save(); });
        toggle("e_fade", top + 64, "Fade-in volume saat lagu mulai", Config.fade, () -> { Config.fade = !Config.fade; Config.save(); });
        toggle("e_shuf", top + 88, "Acak (shuffle)", Config.shuffle, () -> { Config.shuffle = !Config.shuffle; Config.save(); });
        toggle("e_liked", top + 112, "Hanya putar lagu favorit", Config.likedOnly, () -> { Config.likedOnly = !Config.likedOnly; Config.save(); });

        int x = left + 20;
        text("Ulangi", x, top + 148, 0xFFE6E6E6);
        String[] rep = {"Off", "Semua", "1 lagu"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            button("er" + i, left + W - 20 - 3 * 60 - 8 + i * 64, top + 142, 60, 20, rep[i], Config.repeat == i,
                    () -> { Config.repeat = idx; Config.save(); });
        }

        text("Sleep timer", x, top + 178, 0xFFE6E6E6);
        int[] mins = {0, 15, 30, 60};
        String[] names = {"Off", "15m", "30m", "60m"};
        for (int i = 0; i < 4; i++) {
            final int m = mins[i];
            button("sl" + i, left + W - 20 - 4 * 46 - 12 + i * 50, top + 172, 46, 20, names[i], lastSleep == m,
                    () -> { lastSleep = m; player.setSleepMinutes(m); });
        }
        int rem = player.sleepRemainingSec();
        if (rem > 0) text("Musik berhenti dalam " + fmt(rem), x, top + 200, 0xFF000000 | accentRgb());
        else text("Musik tidak akan berhenti otomatis.", x, top + 200, 0xFFB3B3B3);
    }

    // ---------------- tab: Perform ----------------

    private void drawPerform() {
        toggle("p_lite", top + 44, "Mode ringan (kaca sederhana)", Config.lite, () -> { Config.lite = !Config.lite; Config.save(); });
        toggle("p_anim", top + 70, "Animasi", Config.animations, () -> { Config.animations = !Config.animations; Config.save(); });
        int x = left + 20;
        text("Mod ini tidak memakai shader blur, jadi ringan.", x, top + 112, 0xFFB3B3B3);
        text("Kalau FPS masih turun: nyalakan mode ringan dan", x, top + 124, 0xFFB3B3B3);
        text("matikan animasi. Panel digambar jauh lebih sederhana.", x, top + 136, 0xFFB3B3B3);
        text("Visualizer di kartu adalah animasi simulasi,", x, top + 158, 0xFFB3B3B3);
        text("bukan analisis audio asli.", x, top + 170, 0xFFB3B3B3);
    }

    // ---------------- tab: Keys ----------------

    private void drawKeys() {
        text("Ubah tombol di Options > Controls > SpotiMC", left + 20, top + 38, 0xFFB3B3B3);
        int y = top + 56;
        for (String s : keyHints) {
            text(s, left + 20, y, 0xFFFFFFFF);
            y += 13;
        }
    }

    // ---------------- input ----------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
                h.fn().accept(Math.max(0.0, Math.min(1.0, (mx - h.x()) / h.w())));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(null);
    }
}
