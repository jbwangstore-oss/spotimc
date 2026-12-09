package com.spotimc;

import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/** Pemutar .wav dan .mp3 di config/spotimc/music/ (lirik: file .lrc bernama sama). */
public final class MusicPlayer {
    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("spotimc").resolve("music");
    private final List<Path> tracks = new ArrayList<>();
    private final Random rnd = new Random();
    private List<Lrc.Line> lyrics = new ArrayList<>();
    private Path curFile;
    private int index = -1;
    private Clip clip;
    private boolean paused = false;
    private long fadeStart = 0;
    private long sleepAt = 0;
    public String error = null;

    // pemuatan mp3 di thread latar
    private final Object lock = new Object();
    private volatile int loadGen = 0;
    private volatile boolean loading = false;
    private Clip pending;
    private int pendingGen = -1;
    private String pendingError;

    public MusicPlayer() {
        reload();
    }

    public void reload() {
        tracks.clear();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(p -> {
                            String n = p.getFileName().toString().toLowerCase();
                            return n.endsWith(".wav") || n.endsWith(".mp3");
                        })
                        .sorted()
                        .forEach(tracks::add);
            }
        } catch (IOException e) {
            error = "Gagal baca folder: " + e.getMessage();
        }
        if (index >= tracks.size()) index = -1;
    }

    // ---------- info ----------

    public boolean hasTracks() { return !tracks.isEmpty(); }
    public int count() { return tracks.size(); }
    public int index() { return index; }
    public boolean isPaused() { return paused; }
    public boolean isLoaded() { return clip != null; }
    public boolean isPlaying() { return clip != null && !paused; }
    public boolean isLoading() { return loading; }

    private static String baseName(Path p) {
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    public String label(int i) {
        return (i < 0 || i >= tracks.size()) ? null : baseName(tracks.get(i));
    }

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

    public int coverRgb() { return coverRgbOf(index); }

    public int coverRgbOf(int i) {
        String n = label(i);
        if (n == null) return 0x2A2A2A;
        int h = Math.abs(n.hashCode());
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

    public long positionMs() { return clip == null ? 0 : clip.getMicrosecondPosition() / 1000L; }

    /** Posisi untuk lirik = posisi lagu + koreksi waktu dari pengaturan. */
    public long lyricPosMs() { return positionMs() + Config.lyricOffset; }

    /** Baca ulang file .lrc lagu yang sedang diputar. */
    public void reloadLyrics() {
        if (curFile != null) lyrics = Lrc.load(curFile.resolveSibling(baseName(curFile) + ".lrc"));
    }

    /** Daftar lagu berikutnya (urut) untuk bagian "Up next". */
    public List<Integer> nextUp(int n) {
        List<Integer> out = new ArrayList<>();
        int c = tracks.size();
        if (c == 0) return out;
        int i = index;
        for (int k = 0; k < c && out.size() < n; k++) {
            i = (i + 1) % c;
            if (i != index && allowed(i)) out.add(i);
        }
        return out;
    }

    /** Indeks baris lirik yang sedang berjalan (-1 jika belum ada). */
    public int lyricIndex() {
        if (clip == null || lyrics.isEmpty()) return -1;
        long ms = lyricPosMs();
        int idx = -1;
        for (int i = 0; i < lyrics.size(); i++) {
            if (lyrics.get(i).ms() <= ms) idx = i; else break;
        }
        return idx;
    }

    public String lyricText(int i) { return (i < 0 || i >= lyrics.size()) ? "" : lyrics.get(i).text(); }
    public long lyricStart(int i) { return (i < 0 || i >= lyrics.size()) ? 0 : lyrics.get(i).ms(); }
    public long lyricEnd(int i) { return i + 1 < lyrics.size() ? lyrics.get(i + 1).ms() : lyricStart(i) + 4000L; }
    public int lyricCount() { return lyrics.size(); }

    public String currentLyric() {
        if (clip == null || lyrics.isEmpty()) return null;
        long ms = lyricPosMs();
        String cur = null;
        for (Lrc.Line l : lyrics) {
            if (l.ms() <= ms) cur = l.text(); else break;
        }
        return (cur == null || cur.isEmpty()) ? null : cur;
    }

    // ---------- favorit ----------

    public boolean isLiked(int i) {
        String n = label(i);
        return n != null && Config.likes.contains(n);
    }

    public void toggleLike(int i) {
        String n = label(i);
        if (n == null) return;
        if (!Config.likes.remove(n)) Config.likes.add(n);
        Config.save();
    }

    private boolean hasLiked() {
        for (int i = 0; i < tracks.size(); i++) if (isLiked(i)) return true;
        return false;
    }

    private boolean allowed(int i) {
        return !Config.likedOnly || !hasLiked() || isLiked(i);
    }

    /** Apakah lagu i muncul di daftar (filter favorit). */
    public boolean visibleInList(int i) { return allowed(i); }

    // ---------- kontrol ----------

    public void play(int i) {
        if (tracks.isEmpty()) return;
        stopClip();
        index = ((i % tracks.size()) + tracks.size()) % tracks.size();
        final Path file = tracks.get(index);
        curFile = file;
        lyrics = Lrc.load(file.resolveSibling(baseName(file) + ".lrc"));
        error = null;
        paused = false;
        final int gen = ++loadGen;

        if (file.getFileName().toString().toLowerCase().endsWith(".mp3")) {
            loading = true;
            Thread t = new Thread(() -> {
                Clip c = null;
                String err = null;
                try {
                    AudioInputStream ais = Mp3Decoder.decode(file);
                    c = AudioSystem.getClip();
                    c.open(ais);
                } catch (Throwable e) {
                    err = "Gagal putar mp3: " + e.getClass().getSimpleName();
                    c = null;
                }
                synchronized (lock) {
                    if (pending != null) pending.close();
                    pending = c;
                    pendingGen = gen;
                    pendingError = err;
                }
            }, "spotimc-decode");
            t.setDaemon(true);
            t.start();
        } else {
            try {
                clip = AudioSystem.getClip();
                clip.open(AudioSystem.getAudioInputStream(file.toFile()));
                startClip();
            } catch (Exception e) {
                error = "Gagal putar: " + e.getClass().getSimpleName();
                clip = null;
            }
        }
    }

    private void startClip() {
        fadeStart = System.currentTimeMillis();
        applyVolume();
        clip.start();
        paused = false;
        error = null;
    }

    public void toggle() {
        if (loading) return;
        if (clip == null) { play(Math.max(index, 0)); return; }
        if (paused) { clip.start(); paused = false; }
        else { clip.stop(); paused = true; }
    }

    private int pick(int dir) {
        int n = tracks.size();
        if (n == 0) return -1;
        if (Config.shuffle && n > 1) {
            for (int tries = 0; tries < 50; tries++) {
                int r = rnd.nextInt(n);
                if (r != index && allowed(r)) return r;
            }
        }
        int i = index;
        for (int k = 0; k < n; k++) {
            i = (((i + dir) % n) + n) % n;
            if (allowed(i)) return i;
        }
        return Math.max(index, 0);
    }

    public void next() { if (hasTracks()) play(pick(1)); }

    public void prev() {
        if (!hasTracks()) return;
        if (clip != null && positionSec() > 3) { clip.setMicrosecondPosition(0); return; }
        play(pick(-1));
    }

    public void seekRel(int sec) {
        if (clip == null) return;
        long len = clip.getMicrosecondLength();
        long p = clip.getMicrosecondPosition() + sec * 1_000_000L;
        clip.setMicrosecondPosition(Math.max(0, Math.min(Math.max(0, len - 100_000L), p)));
    }

    public void seekFraction(double f) {
        if (clip == null) return;
        long len = clip.getMicrosecondLength();
        clip.setMicrosecondPosition((long) (Math.max(0, Math.min(0.999, f)) * len));
    }

    public void setVolume(int percent) {
        Config.volume = Math.max(0, Math.min(100, percent));
        applyVolume();
    }

    private void applyVolume() {
        try {
            if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl c = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float k = 1f;
                if (Config.fade) k = Math.min(1f, (System.currentTimeMillis() - fadeStart) / 1500f);
                float v = Config.volume / 100f * k;
                float db = v <= 0.001f ? c.getMinimum() : (float) (20.0 * Math.log10(v));
                c.setValue(Math.max(c.getMinimum(), Math.min(c.getMaximum(), db)));
            }
        } catch (RuntimeException ignored) {
        }
    }

    // ---------- sleep timer ----------

    public void setSleepMinutes(int m) {
        sleepAt = m <= 0 ? 0 : System.currentTimeMillis() + m * 60_000L;
    }

    public int sleepRemainingSec() {
        return sleepAt == 0 ? 0 : (int) Math.max(0, (sleepAt - System.currentTimeMillis()) / 1000L);
    }

    // ---------- tick ----------

    public void tick() {
        long now = System.currentTimeMillis();
        synchronized (lock) {
            if (pendingGen >= 0) {
                if (pendingGen == loadGen) {
                    loading = false;
                    if (pending != null) {
                        clip = pending;
                        pending = null;
                        startClip();
                    } else {
                        error = pendingError;
                    }
                } else if (pending != null) {
                    pending.close();
                    pending = null;
                }
                pendingGen = -1;
            }
        }
        if (sleepAt > 0 && now >= sleepAt) {
            sleepAt = 0;
            if (clip != null && !paused) { clip.stop(); paused = true; }
        }
        if (clip == null) return;
        if (Config.fade && now - fadeStart < 1700L) applyVolume();

        if (!paused && !clip.isRunning()
                && clip.getMicrosecondPosition() >= clip.getMicrosecondLength() - 50_000L) {
            onEnd();
        }
    }

    private void onEnd() {
        if (Config.repeat == 2) { play(index); return; }
        boolean last = index >= tracks.size() - 1;
        if (Config.repeat == 0 && !Config.shuffle && last) {
            clip.stop();
            clip.setMicrosecondPosition(0);
            paused = true;
            return;
        }
        next();
    }

    private void stopClip() {
        loading = false;
        loadGen++;
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
        }
    }

    public void shutdown() { stopClip(); }
}
