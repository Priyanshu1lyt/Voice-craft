package com.nebrionverse.voicecraftai;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small status HUD: mic indicator, transcription, command preview, result. */
public final class VoiceCraftHUD {
    private VoiceCraftHUD() {}

    public enum Phase { IDLE, MIC, PROCESSING, READY, SENT, SUCCESS, FAILED, ERROR, INFO }

    private static volatile Phase phase = Phase.IDLE;
    private static volatile String said = "", command = "", message = "";
    private static volatile double conf = -1;
    private static volatile long until = 0;

    private static void set(Phase p, String cmd, String msg, long ttlMs) {
        command = cmd == null ? "" : cmd;
        message = msg == null ? "" : msg;
        until = ttlMs > 0 ? System.currentTimeMillis() + ttlMs : 0;
        phase = p;
    }

    public static void reset() {
        phase = Phase.IDLE;
        said = "";
        command = "";
        message = "";
        conf = -1;
    }

    public static void mic() { said = ""; conf = -1; set(Phase.MIC, "", "", 0); }
    public static void processing() { set(Phase.PROCESSING, "", "", 0); }
    public static void said(String text, double confidence) { said = text; conf = confidence; }
    public static void ready(String cmd, double confidence) { conf = confidence; set(Phase.READY, cmd, "", 12000); }
    public static void sent(String cmd) { set(Phase.SENT, cmd, "WAITING FOR SERVER...", 6000); }
    public static void success(String msg) { set(Phase.SUCCESS, command, msg, 5000); }
    public static void failed(String msg) { set(Phase.FAILED, command, msg, 6000); }
    public static void error(String msg) { set(Phase.ERROR, "", msg, 6000); }
    public static void info(String msg) { set(Phase.INFO, "", msg, 4000); }

    public static void render(DrawContext ctx) {
        VoiceCraftConfig c = VoiceCraftConfig.get();
        Phase p = phase;
        if (!c.hudEnabled || p == Phase.IDLE) return;
        long now = System.currentTimeMillis();
        if (until > 0 && now > until) {
            reset();
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        if (tr == null) return;

        String head;
        int headColor;
        if (p == Phase.MIC) {
            head = MicrophoneManager.level() > 0.12f ? "LISTENING..." : "MICROPHONE ACTIVE";
            headColor = 0xFFFF5555;
        } else if (p == Phase.PROCESSING) {
            head = "UNDERSTANDING COMMAND...";
            headColor = 0xFFFFD34D;
        } else if (p == Phase.READY) {
            head = "COMMAND READY";
            headColor = 0xFF55FFFF;
        } else if (p == Phase.SENT) {
            head = "COMMAND SENT";
            headColor = 0xFFFFFFFF;
        } else if (p == Phase.SUCCESS) {
            head = "SUCCESS";
            headColor = 0xFF55FF55;
        } else if (p == Phase.FAILED) {
            head = "COMMAND FAILED";
            headColor = 0xFFFF5555;
        } else if (p == Phase.ERROR) {
            head = "ERROR";
            headColor = 0xFFFF5555;
        } else {
            head = "VOICECRAFT AI";
            headColor = 0xFFBBBBBB;
        }

        List<String> lines = new ArrayList<>();
        if (!said.isEmpty()) lines.add("YOU SAID: " + said.toUpperCase(Locale.ROOT));
        if (!command.isEmpty()) lines.add(command);
        if (!message.isEmpty()) lines.add(message);
        if (conf >= 0) lines.add("CONFIDENCE " + (int) Math.round(conf * 100) + "%");

        int maxW = 230;
        int w = tr.getWidth(head) + 16;
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, tr.trimToWidth(lines.get(i), maxW));
            w = Math.max(w, tr.getWidth(lines.get(i)) + 12);
        }
        w = Math.max(w, 120);
        int h = 14 + lines.size() * 11 + (p == Phase.MIC ? 8 : 0);

        double s = Math.max(0.5, Math.min(2.0, c.hudScale));
        int sw = (int) (mc.getWindow().getScaledWidth() / s), sh = (int) (mc.getWindow().getScaledHeight() / s);
        int x, y;
        switch (c.hudCorner) {
            case 0 -> { x = 6; y = 6; }
            case 2 -> { x = 6; y = sh - h - 6; }
            case 3 -> { x = sw - w - 6; y = sh - h - 6; }
            case 4 -> { x = (sw - w) / 2; y = sh - h - 60; }
            default -> { x = sw - w - 6; y = 6; }
        }

        int bgAlpha = (int) (Math.max(0.1, Math.min(1.0, c.hudOpacity)) * 190);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale((float) s, (float) s);
        ctx.fill(x, y, x + w, y + h, (bgAlpha << 24) | 0x101018);
        ctx.fill(x, y, x + 2, y + h, headColor);

        int tx = x + 7, ty = y + 4;
        if (p == Phase.MIC) {
            boolean on = !c.hudAnimations || (now / 400) % 2 == 0;
            if (on) ctx.fill(x + 6, ty + 1, x + 10, ty + 5, 0xFFFF3333);
            tx = x + 14;
        }
        ctx.drawText(tr, head, tx, ty, headColor, true);
        ty += 12;
        for (String line : lines) {
            int col = line.startsWith("YOU SAID") ? 0xFFFFFFFF : (line.startsWith("CONFIDENCE") ? 0xFF9A9AB0 : 0xFFDDDDDD);
            if (p == Phase.FAILED && line.equals(message)) col = 0xFFFF8888;
            ctx.drawText(tr, line, x + 7, ty, col, true);
            ty += 11;
        }
        if (p == Phase.MIC) {
            int bw = w - 14;
            ctx.fill(x + 7, ty, x + 7 + bw, ty + 3, 0xFF303040);
            ctx.fill(x + 7, ty, x + 7 + (int) (bw * MicrophoneManager.level()), ty + 3, 0xFF55FF55);
        }
        ctx.getMatrices().popMatrix();
    }
}
