package com.nebrionverse.voicecraftai;

import javax.sound.sampled.LineUnavailableException;
import java.io.IOException;

/** Turns exceptions into readable HUD messages + developer logs. Never throws. */
public final class ErrorHandler {
    private ErrorHandler() {}

    public static void mic(Throwable t) {
        VoiceCraftClient.LOG.error("Microphone error", t);
        String m;
        if (t instanceof LineUnavailableException) m = "MICROPHONE UNAVAILABLE (IN USE OR NOT FOUND)";
        else if (t instanceof SecurityException) m = "MICROPHONE PERMISSION DENIED";
        else m = "MICROPHONE ERROR: " + String.valueOf(t.getMessage());
        VoiceCraftHUD.error(m);
    }

    public static void stt(Throwable t) {
        VoiceCraftClient.LOG.error("Speech recognition error", t);
        String m;
        if (t instanceof UnsatisfiedLinkError || t instanceof NoClassDefFoundError || t instanceof ExceptionInInitializerError)
            m = "SPEECH ENGINE FAILED TO LOAD (SEE LOG)";
        else if (t instanceof IllegalStateException && "MODEL_MISSING".equals(t.getMessage()))
            m = "SPEECH MODEL MISSING - DOWNLOAD IT IN SETTINGS";
        else if (t instanceof IOException)
            m = "MODEL DOWNLOAD/LOAD FAILED: " + String.valueOf(t.getMessage());
        else m = "SPEECH RECOGNITION FAILED: " + String.valueOf(t.getMessage());
        VoiceCraftHUD.error(m);
    }

    public static void report(String msg, Throwable t) {
        VoiceCraftClient.LOG.error(msg, t);
        VoiceCraftHUD.error(msg.toUpperCase(java.util.Locale.ROOT));
    }
}
