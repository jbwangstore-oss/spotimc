package com.spotimc;

import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Pemutar sederhana untuk file .wav di config/spotimc/music/ */
public final class MusicPlayer {
    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("spotimc").resolve("music");
    private final List<Path> tracks = new ArrayList<>();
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

    public String title() {
        if (index < 0 || index >= tracks.size()) return null;
        String n = tracks.get(index).getFileName().toString();
        return n.substring(0, n.length() - 4);
    }

    public float progress() {
        if (clip == null || clip.getMicrosecondLength() <= 0) return 0f;
        return (float) clip.getMicrosecondPosition() / clip.getMicrosecondLength();
    }

    public long positionSec() { return clip == null ? 0 : clip.getMicrosecondPosition() / 1_000_000L; }
    public long lengthSec() { return clip == null ? 0 : clip.getMicrosecondLength() / 1_000_000L; }

    public void play(int i) {
        if (tracks.isEmpty()) return;
        stopClip();
        index = ((i % tracks.size()) + tracks.size()) % tracks.size();
        try {
            clip = AudioSystem.getClip();
            clip.open(AudioSystem.getAudioInputStream(tracks.get(index).toFile()));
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
