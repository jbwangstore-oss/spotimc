package com.spotimc;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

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

    // gaya
    public static int tint = 0;
    public static int radius = 10;     // 0..16
    public static int opacity = 55;    // 10..100
    public static boolean dynamicAccent = true;
    public static boolean animations = true;
    public static boolean lite = false;

    // tampilan
    public static boolean showCard = true;
    public static int cardStyle = 0;   // 0 penuh, 1 ringkas, 2 pill mini, 3 vinyl, 4 minimal
    public static int lyricStyle = 1;  // 0 di top bar, 1 pill, 2 subtitle, 3 karaoke, 4 neon, 5 typewriter
    // posisi elemen HUD dalam permil (0..1000): 0 kartu, 1 top bar, 2 lirik, 3 notifikasi
    public static final int[] posX = {0, 500, 500, 1000};
    public static final int[] posY = {0, 0, 800, 0};
    public static final String[] CARD_STYLES = {"Kartu penuh", "Ringkas", "Pill mini", "Vinyl", "Minimal"};
    public static final String[] LYRIC_STYLES = {"Di top bar", "Pill", "Subtitle", "Karaoke", "Neon", "Typewriter"};
    public static boolean showTopBar = true;
    public static boolean showLyrics = true;
    public static boolean showClock = false;
    public static boolean autoFit = true;
    public static int barWidth = 100;  // 60..200 (%)
    public static boolean toast = true;

    // pemutar
    public static int volume = 70;     // 0..100
    public static boolean shuffle = false;
    public static int repeat = 1;      // 0 off, 1 semua, 2 satu lagu
    public static boolean autoplay = false;
    public static boolean fade = true;
    public static boolean likedOnly = false;
    public static final Set<String> likes = new LinkedHashSet<>();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotimc").resolve("settings.properties");
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public static void resetPositions() {
        int[] dx = {0, 500, 500, 1000};
        int[] dy = {0, 0, 800, 0};
        for (int k = 0; k < 4; k++) { posX[k] = dx[k]; posY[k] = dy[k]; }
    }

    public static void clampAll() {
        tint = clamp(tint, 0, TINT_NAMES.length - 1);
        radius = clamp(radius, 0, 16);
        opacity = clamp(opacity, 10, 100);
        volume = clamp(volume, 0, 100);
        barWidth = clamp(barWidth, 60, 200);
        repeat = clamp(repeat, 0, 2);
        cardStyle = clamp(cardStyle, 0, CARD_STYLES.length - 1);
        lyricStyle = clamp(lyricStyle, 0, LYRIC_STYLES.length - 1);
        for (int k = 0; k < 4; k++) {
            posX[k] = clamp(posX[k], 0, 1000);
            posY[k] = clamp(posY[k], 0, 1000);
        }
    }

    private static boolean b(Properties p, String k, boolean d) {
        return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)));
    }

    private static int i(Properties p, String k, int d) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(d))); } catch (NumberFormatException e) { return d; }
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException | RuntimeException e) {
            return;
        }
        tint = i(p, "tint", tint);
        radius = i(p, "radius", radius);
        opacity = i(p, "opacity", opacity);
        dynamicAccent = b(p, "dynamicAccent", dynamicAccent);
        animations = b(p, "animations", animations);
        lite = b(p, "lite", lite);
        showCard = b(p, "showCard", showCard);
        cardStyle = i(p, "cardStyle", cardStyle);
        lyricStyle = i(p, "lyricStyle", lyricStyle);
        for (int k = 0; k < 4; k++) {
            posX[k] = i(p, "posX" + k, posX[k]);
            posY[k] = i(p, "posY" + k, posY[k]);
        }
        showTopBar = b(p, "showTopBar", showTopBar);
        showLyrics = b(p, "showLyrics", showLyrics);
        showClock = b(p, "showClock", showClock);
        autoFit = b(p, "autoFit", autoFit);
        barWidth = i(p, "barWidth", barWidth);
        toast = b(p, "toast", toast);
        volume = i(p, "volume", volume);
        shuffle = b(p, "shuffle", shuffle);
        repeat = i(p, "repeat", repeat);
        autoplay = b(p, "autoplay", autoplay);
        fade = b(p, "fade", fade);
        likedOnly = b(p, "likedOnly", likedOnly);
        likes.clear();
        String l = p.getProperty("likes", "");
        if (!l.isEmpty()) for (String s : l.split("\\|")) if (!s.isEmpty()) likes.add(s);
        clampAll();
    }

    public static void save() {
        clampAll();
        Properties p = new Properties();
        p.setProperty("tint", String.valueOf(tint));
        p.setProperty("radius", String.valueOf(radius));
        p.setProperty("opacity", String.valueOf(opacity));
        p.setProperty("dynamicAccent", String.valueOf(dynamicAccent));
        p.setProperty("animations", String.valueOf(animations));
        p.setProperty("lite", String.valueOf(lite));
        p.setProperty("showCard", String.valueOf(showCard));
        p.setProperty("cardStyle", String.valueOf(cardStyle));
        p.setProperty("lyricStyle", String.valueOf(lyricStyle));
        for (int k = 0; k < 4; k++) {
            p.setProperty("posX" + k, String.valueOf(posX[k]));
            p.setProperty("posY" + k, String.valueOf(posY[k]));
        }
        p.setProperty("showTopBar", String.valueOf(showTopBar));
        p.setProperty("showLyrics", String.valueOf(showLyrics));
        p.setProperty("showClock", String.valueOf(showClock));
        p.setProperty("autoFit", String.valueOf(autoFit));
        p.setProperty("barWidth", String.valueOf(barWidth));
        p.setProperty("toast", String.valueOf(toast));
        p.setProperty("volume", String.valueOf(volume));
        p.setProperty("shuffle", String.valueOf(shuffle));
        p.setProperty("repeat", String.valueOf(repeat));
        p.setProperty("autoplay", String.valueOf(autoplay));
        p.setProperty("fade", String.valueOf(fade));
        p.setProperty("likedOnly", String.valueOf(likedOnly));
        p.setProperty("likes", String.join("|", likes));
        try {
            Files.createDirectories(file().getParent());
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "SpotiMC settings");
            }
        } catch (IOException ignored) {
        }
    }
}
