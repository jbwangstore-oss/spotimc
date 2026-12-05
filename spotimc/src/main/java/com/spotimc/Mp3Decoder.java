package com.spotimc;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Mendekode mp3 ke PCM 16-bit (di memori) memakai JLayer. */
public final class Mp3Decoder {
    private Mp3Decoder() {}

    public static AudioInputStream decode(Path p) throws Exception {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(p))) {
            Bitstream bs = new Bitstream(in);
            Decoder dec = new Decoder();
            ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
            int rate = 44100, ch = 2;
            Header h;
            while ((h = bs.readFrame()) != null) {
                SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bs);
                rate = sb.getSampleFrequency();
                ch = sb.getChannelCount();
                short[] buf = sb.getBuffer();
                int len = sb.getBufferLength();
                byte[] tmp = new byte[len * 2];
                for (int i = 0; i < len; i++) {
                    tmp[2 * i] = (byte) (buf[i] & 0xFF);
                    tmp[2 * i + 1] = (byte) ((buf[i] >> 8) & 0xFF);
                }
                out.write(tmp, 0, tmp.length);
                bs.closeFrame();
            }
            bs.close();
            byte[] data = out.toByteArray();
            AudioFormat fmt = new AudioFormat(rate, 16, ch, true, false);
            return new AudioInputStream(new ByteArrayInputStream(data), fmt, data.length / (2L * ch));
        }
    }
}
