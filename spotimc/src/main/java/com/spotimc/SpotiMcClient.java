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
    private boolean visible = true;

    private KeyMapping kPrev, kPlay, kNext, kToggle, kReload, kSettings;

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

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (kPrev.consumeClick()) player.prev();
            while (kPlay.consumeClick()) player.toggle();
            while (kNext.consumeClick()) player.next();
            while (kToggle.consumeClick()) visible = !visible;
            while (kReload.consumeClick()) player.reload();
            while (kSettings.consumeClick()) {
                mc.gui.setScreen(new SettingsScreen(player, List.of(
                        "[" + key(kSettings) + "]  Buka pengaturan ini",
                        "[" + key(kPrev) + "]  Lagu sebelumnya",
                        "[" + key(kPlay) + "]  Play / Pause",
                        "[" + key(kNext) + "]  Lagu berikutnya",
                        "[" + key(kToggle) + "]  Tampil / sembunyikan HUD",
                        "[" + key(kReload) + "]  Scan ulang folder musik")));
            }
            player.tick();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { Config.save(); player.shutdown(); });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "card"),
                (g, dt) -> { if (visible) hud.card(g, dt); });
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "top_bar"),
                (g, dt) -> { if (visible) hud.topBar(g, dt); });
    }

    private static KeyMapping reg(String name, int key, KeyMapping.Category cat) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, key, cat));
    }

    private static String key(KeyMapping k) {
        return k.getTranslatedKeyMessage().getString();
    }
}
