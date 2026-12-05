package com.spotimc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pembaca lirik tersinkron (.lrc) */
public final class Lrc {
    private Lrc() {}

    public record Line(long ms, String text) {}

    private static final Pattern TS = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\]");

    public static List<Line> load(Path p) {
        List<Line> out = new ArrayList<>();
        if (p == null || !Files.exists(p)) return out;
        try {
            for (String raw : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                Matcher m = TS.matcher(raw);
                List<Long> times = new ArrayList<>();
                int end = 0;
                while (m.find()) {
                    long min = Long.parseLong(m.group(1));
                    long sec = Long.parseLong(m.group(2));
                    String f = m.group(3);
                    long ms = 0;
                    if (f != null) {
                        ms = f.length() >= 3 ? Long.parseLong(f.substring(0, 3))
                                : Long.parseLong(f) * (f.length() == 1 ? 100 : 10);
                    }
                    times.add(min * 60_000L + sec * 1000L + ms);
                    end = m.end();
                }
                if (times.isEmpty()) continue;
                String text = raw.substring(end).trim();
                for (long t : times) out.add(new Line(t, text));
            }
        } catch (IOException | RuntimeException ignored) {
        }
        out.sort(Comparator.comparingLong(Line::ms));
        return out;
    }
}
