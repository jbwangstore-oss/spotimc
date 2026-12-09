package com.spotimc;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Layar atur posisi HUD. Klik elemen untuk "mengangkatnya", gerakkan mouse,
 * lalu klik lagi untuk meletakkannya. Posisi menempel ke tengah dan tepi layar.
 */
public class LayoutScreen extends Screen {
    private final Hud hud;
    private final MusicPlayer player;
    private final Screen parent;

    private int grabbed = -1;
    private int grabDx, grabDy;
    private int mouseX, mouseY;
    private boolean snapX, snapY;
    private Font f;

    public LayoutScreen(Hud hud, MusicPlayer player, Screen parent) {
        super(Component.literal("SpotiMC Layout"));
        this.hud = hud;
        this.player = player;
        this.parent = parent;
    }

    @Override
    protected void init() {
        hud.layout = true;
        hud.visible = true;
        grabbed = -1;
    }

    private int accent() {
        if (Config.dynamicAccent && player.title() != null) return Glass.mix(player.coverRgb(), 0xFFFFFF, 0.15f);
        return 0x1DB954;
    }

    private boolean inside(int[] r, int x, int y) {
        return r != null && x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
    }

    // tombol bawah
    private int bx(int i) { return this.width / 2 - 150 + i * 104; }
    private int by() { return this.height - 36; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        f = this.font;
        mouseX = mx;
        mouseY = my;
        snapX = false;
        snapY = false;

        // pindahkan elemen yang sedang diangkat
        if (grabbed >= 0) {
            int[] r = hud.rect(grabbed);
            if (r != null) {
                float fx = (mx - grabDx - 8f) / Math.max(1, this.width - r[2] - 16);
                float fy = (my - grabDy - 8f) / Math.max(1, this.height - r[3] - 16);
                fx = Math.max(0f, Math.min(1f, fx));
                fy = Math.max(0f, Math.min(1f, fy));
                if (Math.abs(fx - 0.5f) < 0.025f) { fx = 0.5f; snapX = true; }
                if (Math.abs(fy - 0.5f) < 0.025f) { fy = 0.5f; snapY = true; }
                if (fx < 0.02f) fx = 0f;
                if (fx > 0.98f) fx = 1f;
                if (fy < 0.02f) fy = 0f;
                if (fy > 0.98f) fy = 1f;
                Config.posX[grabbed] = Math.round(fx * 1000);
                Config.posY[grabbed] = Math.round(fy * 1000);
            }
        }

        int ac = 0xFF000000 | accent();

        // garis bantu tengah
        if (snapX) g.fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0xAA000000 | (ac & 0xFFFFFF));
        if (snapY) g.fill(0, this.height / 2, this.width, this.height / 2 + 1, 0xAA000000 | (ac & 0xFFFFFF));

        // bingkai tiap elemen
        int hoverIdx = -1;
        for (int i = 3; i >= 0; i--) {
            if (inside(hud.rect(i), mx, my)) { hoverIdx = i; break; }
        }
        for (int i = 0; i < 4; i++) {
            int[] r = hud.rect(i);
            if (r == null) continue;
            boolean active = i == grabbed || (grabbed < 0 && i == hoverIdx);
            int col = active ? ac : 0x80FFFFFF;
            int x = r[0] - 2, y = r[1] - 2, w = r[2] + 4, h = r[3] + 4;
            g.fill(x, y, x + w, y + 1, col);
            g.fill(x, y + h - 1, x + w, y + h, col);
            g.fill(x, y, x + 1, y + h, col);
            g.fill(x + w - 1, y, x + w, y + h, col);
            String name = Hud.NAMES[i] + (i == grabbed ? "  (klik untuk letakkan)" : "");
            int ty = y > 12 ? y - 10 : y + h + 2;
            g.text(f, name, x, ty, active ? 0xFFFFFFFF : 0xFFC8C8C8, true);
        }

        // panel petunjuk + tombol
        int pw = 330, px = this.width / 2 - pw / 2, py = this.height - 62;
        Glass.panel(g, px, py, pw, 56, 10);
        String hint = grabbed >= 0 ? "Gerakkan mouse, klik untuk meletakkan"
                : "Klik elemen untuk memindahkan";
        g.text(f, hint, this.width / 2 - f.width(hint) / 2, py + 8, 0xFFFFFFFF, false);
        String[] labels = {"Selesai", "Reset posisi", "Tengah"};
        for (int i = 0; i < 3; i++) {
            int x = bx(i) + 6, y = by(), w = 92;
            boolean hv = mx >= x && mx < x + w && my >= y && my < y + 20;
            Glass.chip(g, x, y, w, 20, hv ? 1f : 0f, 0f, accent());
            g.text(f, labels[i], x + (w - f.width(labels[i])) / 2, y + 6, 0xFFFFFFFF, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();

        // tombol
        for (int i = 0; i < 3; i++) {
            int x = bx(i) + 6, y = by(), w = 92;
            if (mx >= x && mx < x + w && my >= y && my < y + 20) {
                if (i == 0) {
                    onClose();
                } else if (i == 1) {
                    Config.resetPositions();
                    Config.save();
                    grabbed = -1;
                } else if (grabbed >= 0) {
                    Config.posX[grabbed] = 500;
                    Config.save();
                } else {
                    Config.posX[1] = 500;
                    Config.posX[2] = 500;
                    Config.save();
                }
                return true;
            }
        }

        // sedang mengangkat -> letakkan
        if (grabbed >= 0) {
            grabbed = -1;
            Config.save();
            return true;
        }

        // angkat elemen di bawah kursor
        for (int i = 3; i >= 0; i--) {
            int[] r = hud.rect(i);
            if (inside(r, (int) mx, (int) my)) {
                grabbed = i;
                grabDx = (int) mx - r[0];
                grabDy = (int) my - r[1];
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        hud.layout = false;
        Config.save();
        this.minecraft.gui.setScreen(parent);
    }
}
