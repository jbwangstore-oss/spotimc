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

/** Pengaturan mod, disimpan di config/spotimc/settings.properties (+ 3 slot profil). */
public final class Config {
    private Config() {}

    public static final String[] TINT_NAMES = {"Crystal Clear", "Frost Silver", "Glacier Ice", "Sage Mist",
            "Lavender Haze", "Blush Quartz", "Champagne Gold", "Ocean Sapphire", "Smoked Obsidian", "Rainbow"};
    public static final int[] TINT_RGB = {0xDCE6F5, 0xCDD2DC, 0x8CC8EB, 0xA0D2B9,
            0xB4A0E6, 0xEBA0BE, 0xE6C88C, 0x5082E6, 0x14141A, 0xFFFFFF};
    public static final int RAINBOW = 9;
    public static final String[] CARD_STYLES = {"Full", "Compact", "Mini", "Vinyl", "Minimal"};
    public static final String[] LYRIC_STYLES = {"In top bar", "Pill", "Subtitle", "Karaoke", "Neon"};

    // gaya
    public static int tint = 0;
    public static int radius = 10;
    public static int opacity = 55;
    public static boolean dynamicAccent = true;
    public static boolean animations = true;
    public static int quality = 2;          // 0 ultra low, 1 low, 2 medium, 3 high
    public static int menuSpeed = 100;      // 50..200 (%)

    // tampilan
    public static boolean showCard = true;
    public static int cardStyle = 0;
    public static boolean cardLyrics = true;
    public static boolean showTopBar = true;
    public static int barStyle = 0;         // 0 karaoke, 1 simple
    public static int barModel = 0;         // 0 dynamic island, 1 notch
    public static int barTheme = 0;         // 0 liquid, 1 black tint, 2 frosted
    public static int barSize = 100;        // 80..140 (%)
    public static int barWidth = 100;       // 60..200 (%)
    public static boolean autoFit = true;
    public static boolean showClock = false;
    public static boolean showFps = false;
    public static boolean showCoords = false;
    public static boolean toast = true;

    // lirik
    public static boolean showLyrics = true;
    public static int lyricStyle = 1;
    public static int lyricAppear = 0;      // 0 word by word, 1 fade, 2 rise, 3 typed
    public static int lyricDisappear = 0;   // 0 float up, 1 drift, 2 fade
    public static int lyricSpeed = 100;     // 50..200 (%)
    public static int lyricLines = 3;       // 1..5
    public static int lyricAlign = 1;       // 0 kiri, 1 tengah
    public static boolean musicNotes = true;
    public static int lyricOffset = 0;      // ms, -3000..3000

    // pemutar
    public static int volume = 70;
    public static boolean shuffle = false;
    public static int repeat = 1;
    public static boolean autoplay = false;
    public static boolean fade = true;
    public static boolean likedOnly = false;
    public static boolean musicKeys = true;
    public static final Set<String> likes = new LinkedHashSet<>();

    // posisi elemen HUD dalam permil: 0 kartu, 1 top bar, 2 lirik, 3 notifikasi
    public static final int[] posX = {0, 500, 500, 1000};
    public static final int[] posY = {0, 0, 800, 0};

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotimc");
    }

    private static Path file() { return dir().resolve("settings.properties"); }

    private static Path profileFile(int n) { return dir().resolve("profile" + n + ".properties"); }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public static void clampAll() {
        tint = clamp(tint, 0, TINT_NAMES.length - 1);
        radius = clamp(radius, 0, 16);
        opacity = clamp(opacity, 10, 100);
        quality = clamp(quality, 0, 3);
        menuSpeed = clamp(menuSpeed, 50, 200);
        cardStyle = clamp(cardStyle, 0, CARD_STYLES.length - 1);
        barStyle = clamp(barStyle, 0, 1);
        barModel = clamp(barModel, 0, 1);
        barTheme = clamp(barTheme, 0, 2);
        barSize = clamp(barSize, 80, 140);
        barWidth = clamp(barWidth, 60, 200);
        lyricStyle = clamp(lyricStyle, 0, LYRIC_STYLES.length - 1);
        lyricAppear = clamp(lyricAppear, 0, 3);
        lyricDisappear = clamp(lyricDisappear, 0, 2);
        lyricSpeed = clamp(lyricSpeed, 50, 200);
        lyricLines = clamp(lyricLines, 1, 5);
        lyricAlign = clamp(lyricAlign, 0, 1);
        lyricOffset = clamp(lyricOffset, -3000, 3000);
        volume = clamp(volume, 0, 100);
        repeat = clamp(repeat, 0, 2);
        for (int k = 0; k < 4; k++) {
            posX[k] = clamp(posX[k], 0, 1000);
            posY[k] = clamp(posY[k], 0, 1000);
        }
    }

    public static void resetPositions() {
        int[] dx = {0, 500, 500, 1000};
        int[] dy = {0, 0, 800, 0};
        for (int k = 0; k < 4; k++) { posX[k] = dx[k]; posY[k] = dy[k]; }
    }

    /** Kembalikan semua pengaturan ke bawaan (daftar favorit tetap). */
    public static void resetAll() {
        tint = 0; radius = 10; opacity = 55; dynamicAccent = true; animations = true; quality = 2; menuSpeed = 100;
        showCard = true; cardStyle = 0; cardLyrics = true; showTopBar = true; barStyle = 0; barModel = 0; barTheme = 0;
        barSize = 100; barWidth = 100; autoFit = true; showClock = false; showFps = false; showCoords = false; toast = true;
        showLyrics = true; lyricStyle = 1; lyricAppear = 0; lyricDisappear = 0; lyricSpeed = 100; lyricLines = 3;
        lyricAlign = 1; musicNotes = true; lyricOffset = 0;
        volume = 70; shuffle = false; repeat = 1; autoplay = false; fade = true; likedOnly = false; musicKeys = true;
        resetPositions();
    }

    // ---------- properti ----------

    private static void put(Properties p, String k, Object v) { p.setProperty(k, String.valueOf(v)); }

    private static boolean b(Properties p, String k, boolean d) {
        return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)));
    }

    private static int i(Properties p, String k, int d) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(d))); } catch (NumberFormatException e) { return d; }
    }

    private static Properties toProps(boolean withLikes) {
        Properties p = new Properties();
        put(p, "tint", tint); put(p, "radius", radius); put(p, "opacity", opacity);
        put(p, "dynamicAccent", dynamicAccent); put(p, "animations", animations);
        put(p, "quality", quality); put(p, "menuSpeed", menuSpeed);
        put(p, "showCard", showCard); put(p, "cardStyle", cardStyle); put(p, "cardLyrics", cardLyrics);
        put(p, "showTopBar", showTopBar); put(p, "barStyle", barStyle); put(p, "barModel", barModel);
        put(p, "barTheme", barTheme); put(p, "barSize", barSize); put(p, "barWidth", barWidth);
        put(p, "autoFit", autoFit); put(p, "showClock", showClock); put(p, "showFps", showFps);
        put(p, "showCoords", showCoords); put(p, "toast", toast);
        put(p, "showLyrics", showLyrics); put(p, "lyricStyle", lyricStyle); put(p, "lyricAppear", lyricAppear);
        put(p, "lyricDisappear", lyricDisappear); put(p, "lyricSpeed", lyricSpeed); put(p, "lyricLines", lyricLines);
        put(p, "lyricAlign", lyricAlign); put(p, "musicNotes", musicNotes); put(p, "lyricOffset", lyricOffset);
        put(p, "volume", volume); put(p, "shuffle", shuffle); put(p, "repeat", repeat);
        put(p, "autoplay", autoplay); put(p, "fade", fade); put(p, "likedOnly", likedOnly);
        put(p, "musicKeys", musicKeys);
        for (int k = 0; k < 4; k++) { put(p, "posX" + k, posX[k]); put(p, "posY" + k, posY[k]); }
        if (withLikes) put(p, "likes", String.join("|", likes));
        return p;
    }

    private static void fromProps(Properties p, boolean withLikes) {
        tint = i(p, "tint", tint); radius = i(p, "radius", radius); opacity = i(p, "opacity", opacity);
        dynamicAccent = b(p, "dynamicAccent", dynamicAccent); animations = b(p, "animations", animations);
        quality = i(p, "quality", quality); menuSpeed = i(p, "menuSpeed", menuSpeed);
        showCard = b(p, "showCard", showCard); cardStyle = i(p, "cardStyle", cardStyle);
        cardLyrics = b(p, "cardLyrics", cardLyrics);
        showTopBar = b(p, "showTopBar", showTopBar); barStyle = i(p, "barStyle", barStyle);
        barModel = i(p, "barModel", barModel); barTheme = i(p, "barTheme", barTheme);
        barSize = i(p, "barSize", barSize); barWidth = i(p, "barWidth", barWidth);
        autoFit = b(p, "autoFit", autoFit); showClock = b(p, "showClock", showClock);
        showFps = b(p, "showFps", showFps); showCoords = b(p, "showCoords", showCoords);
        toast = b(p, "toast", toast);
        showLyrics = b(p, "showLyrics", showLyrics); lyricStyle = i(p, "lyricStyle", lyricStyle);
        lyricAppear = i(p, "lyricAppear", lyricAppear); lyricDisappear = i(p, "lyricDisappear", lyricDisappear);
        lyricSpeed = i(p, "lyricSpeed", lyricSpeed); lyricLines = i(p, "lyricLines", lyricLines);
        lyricAlign = i(p, "lyricAlign", lyricAlign); musicNotes = b(p, "musicNotes", musicNotes);
        lyricOffset = i(p, "lyricOffset", lyricOffset);
        volume = i(p, "volume", volume); shuffle = b(p, "shuffle", shuffle); repeat = i(p, "repeat", repeat);
        autoplay = b(p, "autoplay", autoplay); fade = b(p, "fade", fade); likedOnly = b(p, "likedOnly", likedOnly);
        musicKeys = b(p, "musicKeys", musicKeys);
        for (int k = 0; k < 4; k++) { posX[k] = i(p, "posX" + k, posX[k]); posY[k] = i(p, "posY" + k, posY[k]); }
        if (withLikes) {
            likes.clear();
            String l = p.getProperty("likes", "");
            if (!l.isEmpty()) for (String s : l.split("\\|")) if (!s.isEmpty()) likes.add(s);
        }
        clampAll();
    }

    private static void write(Path f, Properties p) {
        try {
            Files.createDirectories(f.getParent());
            try (OutputStream out = Files.newOutputStream(f)) {
                p.store(out, "SpotiMC settings");
            }
        } catch (IOException ignored) {
        }
    }

    private static Properties read(Path f) {
        if (!Files.exists(f)) return null;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
            return p;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static void load() {
        Properties p = read(file());
        if (p != null) fromProps(p, true);
    }

    public static void save() {
        clampAll();
        write(file(), toProps(true));
    }

    public static void saveProfile(int n) {
        clampAll();
        write(profileFile(n), toProps(false));
    }

    public static boolean profileExists(int n) {
        return Files.exists(profileFile(n));
    }

    public static boolean loadProfile(int n) {
        Properties p = read(profileFile(n));
        if (p == null) return false;
        fromProps(p, false);
        save();
        return true;
    }
}
