package com.nebrionverse.voicecraftai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistent settings (config/voicecraft_ai.json). */
public final class VoiceCraftConfig {
    public static final String[] CATEGORIES = {"give", "gamemode", "time", "weather", "teleport", "effect", "experience",
            "clear", "kill", "summon", "difficulty", "gamerule", "locate", "enchant", "spawn", "chat"};

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static VoiceCraftConfig instance = new VoiceCraftConfig();

    // microphone
    public boolean micEnabled = true;
    public String micDevice = "";
    public double micGain = 1.0;
    public boolean toggleMode = false;
    // recognition
    public String language = "en"; // en, hi, hinglish
    public double minRecognitionConfidence = 0.40;
    public boolean autoDownloadModel = true;
    // commands
    public boolean quickMode = true;
    public double autoExecuteThreshold = 0.75;
    public boolean allowBroadTargets = true;
    public boolean allowOverMaxLevels = false;
    public Map<String, Boolean> categories = new LinkedHashMap<>();
    // hud
    public boolean hudEnabled = true;
    public int hudCorner = 1; // 0 TL, 1 TR, 2 BL, 3 BR, 4 bottom centre
    public double hudScale = 1.0;
    public double hudOpacity = 0.85;
    public boolean hudAnimations = true;

    public static VoiceCraftConfig get() {
        return instance;
    }

    public boolean categoryEnabled(String c) {
        return categories == null || categories.getOrDefault(c, true);
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("voicecraft_ai.json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                VoiceCraftConfig c = GSON.fromJson(Files.readString(p), VoiceCraftConfig.class);
                if (c != null) {
                    if (c.categories == null) c.categories = new LinkedHashMap<>();
                    instance = c;
                }
            }
        } catch (Exception e) {
            VoiceCraftClient.LOG.warn("Could not read config, using defaults", e);
        }
        save();
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(instance));
        } catch (Exception e) {
            VoiceCraftClient.LOG.warn("Could not save config", e);
        }
    }
}
