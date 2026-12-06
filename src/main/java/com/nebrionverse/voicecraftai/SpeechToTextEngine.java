package com.nebrionverse.voicecraftai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Offline speech-to-text using Vosk. Models are downloaded once (Apache-2.0, alphacephei.com/vosk/models). */
public final class SpeechToTextEngine {
    private SpeechToTextEngine() {}

    public record Result(String text, double confidence) {}

    private static Model model;
    private static String loadedLang = "";

    public static String modelFolder(String lang) {
        return switch (lang) {
            case "hi" -> "vosk-model-small-hi-0.22";
            case "hinglish" -> "vosk-model-small-en-in-0.4";
            default -> "vosk-model-small-en-us-0.15";
        };
    }

    public static Path root() {
        return FabricLoader.getInstance().getGameDir().resolve("voicecraft_ai").resolve("models");
    }

    public static Path modelPath(String lang) {
        return root().resolve(modelFolder(lang));
    }

    public static boolean installed(String lang) {
        return Files.isDirectory(modelPath(lang).resolve("conf"));
    }

    public static synchronized void ensureInstalled(String lang) throws IOException {
        if (installed(lang)) return;
        String folder = modelFolder(lang);
        Files.createDirectories(root());
        VoiceCraftHUD.info("DOWNLOADING SPEECH MODEL (ONE TIME, ~40 MB)...");
        HttpURLConnection c = (HttpURLConnection) URI.create("https://alphacephei.com/vosk/models/" + folder + ".zip").toURL().openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        Path tmp = root().resolve(folder + ".zip.part");
        try (InputStream in = c.getInputStream()) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        unzip(tmp, root());
        Files.deleteIfExists(tmp);
        if (!installed(lang)) throw new IOException("Model archive has an unexpected layout");
    }

    private static void unzip(Path zip, Path dest) throws IOException {
        Path base = dest.toAbsolutePath().normalize();
        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                Path out = base.resolve(e.getName()).normalize();
                if (!out.startsWith(base)) throw new IOException("Bad zip entry");
                if (e.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(zin, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    public static synchronized Result recognize(byte[] pcm, String lang) throws Exception {
        if (!installed(lang)) {
            if (VoiceCraftConfig.get().autoDownloadModel) ensureInstalled(lang);
            else throw new IllegalStateException("MODEL_MISSING");
        }
        if (model == null || !lang.equals(loadedLang)) {
            if (model != null) model.close();
            VoiceCraftHUD.info("LOADING SPEECH MODEL...");
            LibVosk.setLogLevel(LogLevel.WARNINGS);
            model = new Model(modelPath(lang).toString());
            loadedLang = lang;
        }
        try (Recognizer rec = new Recognizer(model, 16000f)) {
            rec.setWords(true);
            int off = 0;
            while (off < pcm.length) {
                int n = Math.min(4000, pcm.length - off);
                rec.acceptWaveForm(Arrays.copyOfRange(pcm, off, off + n), n);
                off += n;
            }
            JsonObject o = JsonParser.parseString(rec.getFinalResult()).getAsJsonObject();
            String text = o.has("text") ? o.get("text").getAsString() : "";
            double sum = 0;
            int cnt = 0;
            if (o.has("result")) {
                for (JsonElement e : o.getAsJsonArray("result")) {
                    JsonObject w = e.getAsJsonObject();
                    if (w.has("conf")) {
                        sum += w.get("conf").getAsDouble();
                        cnt++;
                    }
                }
            }
            return new Result(text, cnt == 0 ? 0 : sum / cnt);
        }
    }

    public static synchronized void unload() {
        if (model != null) {
            model.close();
            model = null;
            loadedLang = "";
        }
    }
}
