package com.spotimc;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class SpotiMcClient implements ClientModInitializer {
    public static final String MOD_ID = "spotimc";

    private final MusicPlayer player = new MusicPlayer();
    private final Hud hud = new Hud(player);
    private boolean autoStarted = false;

    private KeyMapping kPrev, kPlay, kNext, kToggle, kReload, kSettings;
    private KeyMapping kSeekBack, kSeekFwd, kVolDown, kVolUp, kLike;

    @Override
    public void onInitializeClient() {
        Config.load();
        player.setVolume(Config.volume);

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        kPrev     = reg("key.spotimc.prev",     GLFW.GLFW_KEY_J, cat);
        kPlay     = reg("key.spotimc.play",     GLFW.GLFW_KEY_K, cat);
        kNext     = reg("key.spotimc.next",     GLFW.GLFW_KEY_L, cat);
        kToggle   = reg("key.spotimc.toggle",   GLFW.GLFW_KEY_H, cat);
        kReload   = reg("key.spotimc.reload",   GLFW.GLFW_KEY_SEMICOLON, cat);
        kSettings = reg("key.spotimc.settings", GLFW.GLFW_KEY_U, cat);
        kSeekBack = reg("key.spotimc.seekback", GLFW.GLFW_KEY_LEFT_BRACKET, cat);
        kSeekFwd  = reg("key.spotimc.seekfwd",  GLFW.GLFW_KEY_RIGHT_BRACKET, cat);
        kVolDown  = reg("key.spotimc.voldown",  GLFW.GLFW_KEY_COMMA, cat);
        kVolUp    = reg("key.spotimc.volup",    GLFW.GLFW_KEY_PERIOD, cat);
        kLike     = reg("key.spotimc.like",     GLFW.GLFW_KEY_B, cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (kPrev.consumeClick()) player.prev();
            while (kPlay.consumeClick()) player.toggle();
            while (kNext.consumeClick()) player.next();
            while (kToggle.consumeClick()) hud.visible = !hud.visible;
            while (kReload.consumeClick()) player.reload();
            while (kSeekBack.consumeClick()) player.seekRel(-10);
            while (kSeekFwd.consumeClick()) player.seekRel(10);
            while (kVolDown.consumeClick()) { player.setVolume(Config.volume - 5); Config.save(); }
            while (kVolUp.consumeClick()) { player.setVolume(Config.volume + 5); Config.save(); }
            while (kLike.consumeClick()) { if (player.index() >= 0) player.toggleLike(player.index()); }
            while (kSettings.consumeClick()) {
                mc.gui.setScreen(new SettingsScreen(player, hud, List.of(
                        "[" + key(kSettings) + "]  Buka pengaturan",
                        "[" + key(kPrev) + "]  Lagu sebelumnya (tekan lagi di awal lagu)",
                        "[" + key(kPlay) + "]  Play / Pause",
                        "[" + key(kNext) + "]  Lagu berikutnya",
                        "[" + key(kSeekBack) + "] / [" + key(kSeekFwd) + "]  Mundur / maju 10 detik",
                        "[" + key(kVolDown) + "] / [" + key(kVolUp) + "]  Volume - / +",
                        "[" + key(kLike) + "]  Suka / batal suka lagu ini",
                        "[" + key(kToggle) + "]  Tampil / sembunyikan HUD",
                        "[" + key(kReload) + "]  Scan ulang folder musik")));
            }
            if (!autoStarted && Config.autoplay && mc.player != null && player.hasTracks()) {
                autoStarted = true;
                player.next();
            }
            player.tick();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { Config.save(); player.shutdown(); });

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "card"), hud::card);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "top_bar"), hud::topBar);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "lyrics"), hud::lyrics);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "toast"), hud::toast);
    }

    private static KeyMapping reg(String name, int key, KeyMapping.Category cat) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, key, cat));
    }

    private static String key(KeyMapping k) {
        return k.getTranslatedKeyMessage().getString();
    }
}
