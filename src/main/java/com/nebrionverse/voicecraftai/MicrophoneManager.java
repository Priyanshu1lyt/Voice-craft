package com.nebrionverse.voicecraftai;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Microphone capture (16 kHz mono PCM) on a background thread. Only records between start() and stop(). */
public final class MicrophoneManager {
    private MicrophoneManager() {}

    public static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);
    private static final int MAX_BYTES = 16000 * 2 * 30;
    private static volatile boolean running;
    private static volatile float level;

    public static float level() {
        return level;
    }

    public static boolean isRunning() {
        return running;
    }

    public static List<String> devices() {
        List<String> out = new ArrayList<>();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            try {
                if (AudioSystem.getMixer(mi).isLineSupported(info)) out.add(mi.getName());
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static TargetDataLine open() throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        String want = VoiceCraftConfig.get().micDevice;
        TargetDataLine l = null;
        if (want != null && !want.isEmpty()) {
            for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
                if (!mi.getName().equals(want)) continue;
                try {
                    Mixer m = AudioSystem.getMixer(mi);
                    if (m.isLineSupported(info)) l = (TargetDataLine) m.getLine(info);
                } catch (Exception ignored) {
                }
                break;
            }
        }
        if (l == null) {
            if (!AudioSystem.isLineSupported(info)) throw new LineUnavailableException("No microphone found");
            l = (TargetDataLine) AudioSystem.getLine(info);
        }
        l.open(FORMAT, 16000);
        return l;
    }

    /** Starts capturing. onDone gets all captured PCM bytes after stop() (or null on error). onDone may be null. */
    public static synchronized void start(Consumer<byte[]> onDone) throws LineUnavailableException {
        if (running) throw new IllegalStateException("Already recording");
        TargetDataLine l = open();
        l.start();
        running = true;
        Thread t = new Thread(() -> capture(l, onDone), "VoiceCraft-Mic");
        t.setDaemon(true);
        t.start();
    }

    public static void stop() {
        running = false;
    }

    private static void capture(TargetDataLine l, Consumer<byte[]> onDone) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[3200];
        boolean ok = true;
        try {
            while (running) {
                int n = l.read(buf, 0, buf.length);
                if (n <= 0) continue;
                double gain = VoiceCraftConfig.get().micGain;
                long sum = 0;
                for (int i = 0; i + 1 < n; i += 2) {
                    int s = (short) ((buf[i + 1] << 8) | (buf[i] & 0xFF));
                    s = (int) Math.max(-32768, Math.min(32767, s * gain));
                    buf[i] = (byte) s;
                    buf[i + 1] = (byte) (s >> 8);
                    sum += (long) s * s;
                }
                float rms = (float) Math.sqrt(sum / Math.max(1.0, n / 2.0)) / 32768f;
                level = Math.min(1f, rms * 6f);
                if (out.size() < MAX_BYTES) out.write(buf, 0, n);
            }
        } catch (Throwable t) {
            ok = false;
            running = false;
            ErrorHandler.mic(t);
        } finally {
            level = 0;
            try {
                l.stop();
                l.close();
            } catch (Throwable ignored) {
            }
            if (onDone != null) onDone.accept(ok ? out.toByteArray() : null);
        }
    }
}
