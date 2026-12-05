package com.spotimc;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class SpotiMcClient implements ClientModInitializer {
    public static final String MOD_ID = "spotimc";
    private static final int GREEN = 0xFF1DB954; // hijau khas Spotify

    private final MusicPlayer player = new MusicPlayer();
    private boolean visible = true;

    private KeyMapping kPrev, kPlay, kNext, kToggle, kReload;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        kPrev   = reg("key.spotimc.prev",   GLFW.GLFW_KEY_J, cat);
        kPlay   = reg("key.spotimc.play",   GLFW.GLFW_KEY_K, cat);
        kNext   = reg("key.spotimc.next",   GLFW.GLFW_KEY_L, cat);
        kToggle = reg("key.spotimc.toggle", GLFW.GLFW_KEY_H, cat);
        kReload = reg("key.spotimc.reload", GLFW.GLFW_KEY_SEMICOLON, cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (kPrev.consumeClick()) player.prev();
            while (kPlay.consumeClick()) player.toggle();
            while (kNext.consumeClick()) player.next();
            while (kToggle.consumeClick()) visible = !visible;
            while (kReload.consumeClick()) player.reload();
            player.tick();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> player.shutdown());

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "now_playing"),
                this::extract);
    }

    private static KeyMapping reg(String name, int key, KeyMapping.Category cat) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, key, cat));
    }

    private void extract(GuiGraphicsExtractor g, DeltaTracker dt) {
        if (!visible) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        final int w = 190, h = 54;
        final int x = 8;
        final int y = mc.getWindow().getGuiScaledHeight() - h - 8;

        Glass.panel(g, x, y, w, h, 7);

        // "cover art": kotak hijau dengan not musik
        g.fill(x + 7, y + 7, x + 41, y + 41, GREEN);
        g.fill(x + 7, y + 7, x + 41, y + 9, Glass.argb(70, 255, 255, 255));
        g.text(font, "\u266A", x + 21, y + 20, 0xFF000000, false);

        String title; String sub;
        if (!player.hasTracks()) {
            title = "Belum ada musik";
            sub = "Taruh .wav di config/spotimc/music";
        } else if (player.title() == null) {
            title = "Siap diputar";
            sub = player.count() + " lagu - tekan " + key(kPlay);
        } else {
            title = player.title();
            sub = (player.index() + 1) + "/" + player.count() + (player.isPaused() ? "  (jeda)" : "");
        }
        if (player.error != null) sub = player.error;

        int tx = x + 48, maxW = w - 48 - 8;
        g.text(font, fit(font, title, maxW), tx, y + 9, 0xFFFFFFFF, false);
        g.text(font, fit(font, sub, maxW), tx, y + 20, 0xFFB3B3B3, false);

        Glass.bar(g, tx, y + 32, maxW, 2, player.progress(), GREEN);
        if (player.isLoaded()) {
            String t = fmt(player.positionSec()) + " / " + fmt(player.lengthSec());
            g.text(font, t, x + w - 8 - font.width(t), y + 36, 0xFF8A8A8A, false);
        }

        String hint = "[" + key(kPrev) + "] Prev  [" + key(kPlay) + "] Play/Pause  [" + key(kNext) + "] Next";
        g.text(font, fit(font, hint, w - 16), x + 8, y + h - 12, 0xFF9A9A9A, false);
    }

    private static String key(KeyMapping k) {
        return k.getTranslatedKeyMessage().getString();
    }

    private static String fmt(long s) {
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    private static String fit(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String ell = "...";
        int n = s.length();
        while (n > 0 && font.width(s.substring(0, n) + ell) > maxW) n--;
        return s.substring(0, n) + ell;
    }
}
