package com.spotimc;

import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Pemutar sederhana untuk file .wav di config/spotimc/music/ (lirik: file .lrc bernama sama) */
public final class MusicPlayer {
    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("spotimc").resolve("music");
    private final List<Path> tracks = new ArrayList<>();
    private List<Lrc.Line> lyrics = new ArrayList<>();
    private int index = -1;
    private Clip clip;
    private boolean paused = false;
    public String error = null;

    public MusicPlayer() {
        reload();
    }

    public void reload() {
        tracks.clear();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".wav"))
                        .sorted()
                        .forEach(tracks::add);
            }
        } catch (IOException e) {
            error = "Gagal baca folder: " + e.getMessage();
        }
        if (index >= tracks.size()) index = -1;
    }

    public boolean hasTracks() { return !tracks.isEmpty(); }
    public int count() { return tracks.size(); }
    public int index() { return index; }
    public boolean isPaused() { return paused; }
    public boolean isLoaded() { return clip != null; }
    public boolean isPlaying() { return clip != null && !paused; }

    private static String baseName(Path p) {
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    public String label(int i) {
        return (i < 0 || i >= tracks.size()) ? null : baseName(tracks.get(i));
    }

    /** Nama file "Artis - Judul" dipecah; kalau tidak ada " - " artis kosong. */
    public String titleOf(int i) {
        String n = label(i);
        if (n == null) return null;
        int k = n.indexOf(" - ");
        return k > 0 ? n.substring(k + 3) : n;
    }

    public String artistOf(int i) {
        String n = label(i);
        if (n == null) return null;
        int k = n.indexOf(" - ");
        return k > 0 ? n.substring(0, k) : "";
    }

    public String title() { return titleOf(index); }
    public String artist() { return artistOf(index); }

    /** Warna cover buatan dari nama lagu. */
    public int coverRgb() {
        String n = label(index);
        int h = n == null ? 0x2A2A2A : Math.abs(n.hashCode());
        if (n == null) return 0x2A2A2A;
        double t = (h % 360) * Math.PI / 180.0;
        int r = (int) (110 + 100 * Math.sin(t));
        int g = (int) (110 + 100 * Math.sin(t + 2.094));
        int b = (int) (110 + 100 * Math.sin(t + 4.188));
        return (r << 16) | (g << 8) | b;
    }

    public float progress() {
        if (clip == null || clip.getMicrosecondLength() <= 0) return 0f;
        return (float) clip.getMicrosecondPosition() / clip.getMicrosecondLength();
    }

    public long positionSec() { return clip == null ? 0 : clip.getMicrosecondPosition() / 1_000_000L; }
    public long lengthSec() { return clip == null ? 0 : clip.getMicrosecondLength() / 1_000_000L; }

    public boolean hasLyrics() { return !lyrics.isEmpty(); }

    public String currentLyric() {
        if (clip == null || lyrics.isEmpty()) return null;
        long ms = clip.getMicrosecondPosition() / 1000L;
        String cur = null;
        for (Lrc.Line l : lyrics) {
            if (l.ms() <= ms) cur = l.text(); else break;
        }
        return (cur == null || cur.isEmpty()) ? null : cur;
    }

    public void play(int i) {
        if (tracks.isEmpty()) return;
        stopClip();
        index = ((i % tracks.size()) + tracks.size()) % tracks.size();
        Path wav = tracks.get(index);
        lyrics = Lrc.load(wav.resolveSibling(baseName(wav) + ".lrc"));
        try {
            clip = AudioSystem.getClip();
            clip.open(AudioSystem.getAudioInputStream(wav.toFile()));
            applyVolume();
            clip.start();
            paused = false;
            error = null;
        } catch (Exception e) {
            error = "Gagal putar: " + e.getClass().getSimpleName();
            clip = null;
        }
    }

    public void toggle() {
        if (clip == null) { play(Math.max(index, 0)); return; }
        if (paused) { clip.start(); paused = false; }
        else { clip.stop(); paused = true; }
    }

    public void next() { play(index + 1); }
    public void prev() { play(index - 1); }

    public void setVolume(int percent) {
        Config.volume = Math.max(0, Math.min(100, percent));
        applyVolume();
    }

    private void applyVolume() {
        try {
            if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl c = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float v = Config.volume / 100f;
                float db = v <= 0.001f ? c.getMinimum() : (float) (20.0 * Math.log10(v));
                c.setValue(Math.max(c.getMinimum(), Math.min(c.getMaximum(), db)));
            }
        } catch (RuntimeException ignored) {
        }
    }

    /** Dipanggil tiap tick: lanjut ke lagu berikutnya kalau sudah habis. */
    public void tick() {
        if (clip != null && !paused && !clip.isRunning()
                && clip.getMicrosecondPosition() >= clip.getMicrosecondLength() - 50_000L) {
            next();
        }
    }

    private void stopClip() {
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
        }
    }

    public void shutdown() { stopClip(); }
}
