package com.spotimc;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Pengaturan mod, disimpan di config/spotimc/settings.properties */
public final class Config {
    private Config() {}

    public static final String[] TINT_NAMES = {"Crystal Clear", "Frost Silver", "Glacier Ice", "Sage Mist",
            "Lavender Haze", "Blush Quartz", "Champagne Gold", "Ocean Sapphire", "Smoked Obsidian", "Rainbow"};
    public static final String[] TINT_SHORT = {"Crystal", "Silver", "Glacier", "Sage",
            "Lavender", "Blush", "Gold", "Sapphire", "Obsidian", "Rainbow"};
    public static final int[] TINT_RGB = {0xDCE6F5, 0xCDD2DC, 0x8CC8EB, 0xA0D2B9,
            0xB4A0E6, 0xEBA0BE, 0xE6C88C, 0x5082E6, 0x14141A, 0xFFFFFF};
    public static final int RAINBOW = 9;

    public static int tint = 0;
    public static int radius = 8;      // 0..16
    public static int opacity = 60;    // 10..100
    public static int volume = 70;     // 0..100
    public static int barWidth = 100;  // 60..200 (%)
    public static boolean showCard = true;
    public static boolean showTopBar = true;
    public static boolean showLyrics = true;
    public static boolean showClock = false;
    public static boolean autoFit = true;
    public static boolean lite = false;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotimc").resolve("settings.properties");
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public static void clampAll() {
        tint = clamp(tint, 0, TINT_NAMES.length - 1);
        radius = clamp(radius, 0, 16);
        opacity = clamp(opacity, 10, 100);
        volume = clamp(volume, 0, 100);
        barWidth = clamp(barWidth, 60, 200);
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
            tint = Integer.parseInt(p.getProperty("tint", "0"));
            radius = Integer.parseInt(p.getProperty("radius", "8"));
            opacity = Integer.parseInt(p.getProperty("opacity", "60"));
            volume = Integer.parseInt(p.getProperty("volume", "70"));
            barWidth = Integer.parseInt(p.getProperty("barWidth", "100"));
            showCard = Boolean.parseBoolean(p.getProperty("showCard", "true"));
            showTopBar = Boolean.parseBoolean(p.getProperty("showTopBar", "true"));
            showLyrics = Boolean.parseBoolean(p.getProperty("showLyrics", "true"));
            showClock = Boolean.parseBoolean(p.getProperty("showClock", "false"));
            autoFit = Boolean.parseBoolean(p.getProperty("autoFit", "true"));
            lite = Boolean.parseBoolean(p.getProperty("lite", "false"));
        } catch (IOException | RuntimeException ignored) {
        }
        clampAll();
    }

    public static void save() {
        clampAll();
        Properties p = new Properties();
        p.setProperty("tint", String.valueOf(tint));
        p.setProperty("radius", String.valueOf(radius));
        p.setProperty("opacity", String.valueOf(opacity));
        p.setProperty("volume", String.valueOf(volume));
        p.setProperty("barWidth", String.valueOf(barWidth));
        p.setProperty("showCard", String.valueOf(showCard));
        p.setProperty("showTopBar", String.valueOf(showTopBar));
        p.setProperty("showLyrics", String.valueOf(showLyrics));
        p.setProperty("showClock", String.valueOf(showClock));
        p.setProperty("autoFit", String.valueOf(autoFit));
        p.setProperty("lite", String.valueOf(lite));
        try {
            Files.createDirectories(file().getParent());
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "SpotiMC settings");
            }
        } catch (IOException ignored) {
        }
    }
}
