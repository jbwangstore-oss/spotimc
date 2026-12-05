package com.spotimc;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Layar pengaturan bergaya kaca dengan tab di bawah. */
public class SettingsScreen extends Screen {
    private static final String[] TABS = {"Playing", "Lyrics", "Style", "Display", "Perform", "Controls"};
    private static final int W = 380, H = 236;
    private static int tab = 0;

    private record Label(int x, int y, String text, int color) {}

    private final MusicPlayer player;
    private final List<String> keyHints;
    private final List<Label> labels = new ArrayList<>();
    private int left, top;
    private int trackOffset = 0;

    public SettingsScreen(MusicPlayer player, List<String> keyHints) {
        super(Component.literal("SpotiMC"));
        this.player = player;
        this.keyHints = keyHints;
    }

    @Override
    protected void init() {
        labels.clear();
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        buildTabs();
        switch (tab) {
            case 0 -> buildPlaying();
            case 1 -> buildLyrics();
            case 2 -> buildStyle();
            case 3 -> buildDisplay();
            case 4 -> buildPerform();
            default -> buildControls();
        }
    }

    // ---------- helpers ----------

    private void btn(int x, int y, int w, String label, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 20).build());
    }

    private void label(int x, int y, String text, int color) {
        labels.add(new Label(x, y, text, color));
    }

    private void changed() {
        Config.save();
        this.rebuildWidgets();
    }

    private void toggle(int y, String name, boolean value, Runnable flip) {
        label(left + 20, y + 6, name, 0xFFFFFFFF);
        btn(left + W - 80, y, 60, value ? "ON" : "OFF", () -> { flip.run(); changed(); });
    }

    private void stepper(int y, String name, String value, Runnable minus, Runnable plus) {
        label(left + 20, y + 6, name, 0xFFFFFFFF);
        label(left + W - 160, y + 6, value, 0xFFB3B3B3);
        btn(left + W - 110, y, 40, "-", () -> { minus.run(); changed(); });
        btn(left + W - 64, y, 40, "+", () -> { plus.run(); changed(); });
    }

    // ---------- tabs ----------

    private void buildTabs() {
        int tw = 58, gap = 3;
        int total = TABS.length * tw + (TABS.length - 1) * gap;
        int x0 = left + (W - total) / 2;
        int y = top + H - 30;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            btn(x0 + i * (tw + gap), y, tw, (i == tab ? "> " : "") + TABS[i], () -> {
                tab = idx;
                this.rebuildWidgets();
            });
        }
    }

    private void buildPlaying() {
        String t = player.title() == null ? "Belum ada lagu diputar" : player.title();
        String a = player.artist() == null ? "" : player.artist();
        label(left + 20, top + 38, Hud.fit(this.font, t, W - 40), 0xFFFFFFFF);
        label(left + 20, top + 50, a.isEmpty() ? (player.count() + " lagu di folder") : a, 0xFFB3B3B3);

        int y = top + 66;
        btn(left + 20, y, 40, "<<", player::prev);
        btn(left + 64, y, 70, player.isPlaying() ? "Pause" : "Play", () -> { player.toggle(); changed(); });
        btn(left + 138, y, 40, ">>", player::next);
        label(left + 200, y + 6, "Vol " + Config.volume + "%", 0xFFB3B3B3);
        btn(left + 260, y, 30, "-", () -> { player.setVolume(Config.volume - 10); changed(); });
        btn(left + 294, y, 30, "+", () -> { player.setVolume(Config.volume + 10); changed(); });

        int n = player.count();
        int rows = 4;
        if (trackOffset > Math.max(0, n - rows)) trackOffset = Math.max(0, n - rows);
        for (int i = 0; i < rows && trackOffset + i < n; i++) {
            final int idx = trackOffset + i;
            String name = (idx + 1) + ". " + player.label(idx);
            btn(left + 20, top + 94 + i * 24, W - 90, Hud.fit(this.font, name, W - 110),
                    () -> { player.play(idx); changed(); });
        }
        btn(left + W - 60, top + 94, 40, "^", () -> { trackOffset = Math.max(0, trackOffset - 1); this.rebuildWidgets(); });
        btn(left + W - 60, top + 94 + 24, 40, "v", () -> { trackOffset = Math.min(Math.max(0, n - rows), trackOffset + 1); this.rebuildWidgets(); });
        if (n == 0) {
            label(left + 20, top + 100, "Taruh file .wav di .minecraft/config/spotimc/music", 0xFFB3B3B3);
        }
    }

    private void buildLyrics() {
        toggle(top + 40, "Tampilkan lirik di top bar", Config.showLyrics, () -> Config.showLyrics = !Config.showLyrics);
        toggle(top + 68, "Tampilkan top bar", Config.showTopBar, () -> Config.showTopBar = !Config.showTopBar);
        label(left + 20, top + 104, "Lirik tersinkron: taruh file .lrc dengan nama sama", 0xFFB3B3B3);
        label(left + 20, top + 116, "dengan lagunya. Contoh: Artis - Judul.wav", 0xFFB3B3B3);
        label(left + 20, top + 128, "dan Artis - Judul.lrc di folder musik.", 0xFFB3B3B3);
        label(left + 20, top + 148, player.hasLyrics() ? "Lagu ini punya lirik." : "Lagu ini belum punya lirik.", 0xFF1DB954);
    }

    private void buildStyle() {
        int bw = 62, gap = 4;
        int total = 5 * bw + 4 * gap;
        int x0 = left + (W - total) / 2;
        label(left + 20, top + 36, "Glass tint: " + Config.TINT_NAMES[Config.tint], 0xFFFFFFFF);
        for (int i = 0; i < Config.TINT_SHORT.length; i++) {
            final int idx = i;
            int col = i % 5, row = i / 5;
            btn(x0 + col * (bw + gap), top + 50 + row * 24, bw,
                    (i == Config.tint ? "> " : "") + Config.TINT_SHORT[i],
                    () -> { Config.tint = idx; changed(); });
        }
        stepper(top + 112, "Glass corner radius", Config.radius + "px",
                () -> Config.radius -= 1, () -> Config.radius += 1);
        stepper(top + 140, "Glass opacity", Config.opacity + "%",
                () -> Config.opacity -= 5, () -> Config.opacity += 5);
    }

    private void buildDisplay() {
        toggle(top + 38, "Kartu pemutar (kiri atas)", Config.showCard, () -> Config.showCard = !Config.showCard);
        toggle(top + 64, "Top bar (tengah atas)", Config.showTopBar, () -> Config.showTopBar = !Config.showTopBar);
        toggle(top + 90, "Jam di top bar", Config.showClock, () -> Config.showClock = !Config.showClock);
        toggle(top + 116, "Auto fit judul", Config.autoFit, () -> Config.autoFit = !Config.autoFit);
        stepper(top + 142, "Lebar top bar", Config.barWidth + "%",
                () -> Config.barWidth -= 10, () -> Config.barWidth += 10);
    }

    private void buildPerform() {
        toggle(top + 40, "Mode ringan (kaca sederhana)", Config.lite, () -> Config.lite = !Config.lite);
        label(left + 20, top + 78, "Mod ini tidak memakai shader blur, jadi ringan.", 0xFFB3B3B3);
        label(left + 20, top + 90, "Nyalakan mode ringan kalau FPS masih turun:", 0xFFB3B3B3);
        label(left + 20, top + 102, "panel digambar dengan lebih sedikit lapisan.", 0xFFB3B3B3);
    }

    private void buildControls() {
        label(left + 20, top + 38, "Ubah tombol di Options > Controls > SpotiMC", 0xFFB3B3B3);
        int y = top + 58;
        for (String s : keyHints) {
            label(left + 20, y, s, 0xFFFFFFFF);
            y += 14;
        }
    }

    // ---------- render ----------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Glass.panel(g, left, top, W, H, 10);
        g.text(this.font, "SpotiMC  -  " + TABS[tab], left + 20, top + 14, 0xFFFFFFFF, false);
        g.fill(left + 16, top + 28, left + W - 16, top + 29, Glass.argb(60, 255, 255, 255));
        for (Label l : labels) {
            g.text(this.font, l.text(), l.x(), l.y(), l.color(), false);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(null);
    }
}
