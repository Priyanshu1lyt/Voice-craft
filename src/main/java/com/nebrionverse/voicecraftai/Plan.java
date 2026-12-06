package com.nebrionverse.voicecraftai;

import java.util.ArrayList;
import java.util.List;

/** A ready-to-run (or ready-to-confirm) result of understanding the player's sentence. */
public final class Plan {
    public final List<String> commands = new ArrayList<>(); // without leading slash
    public String summary = "";
    public double confidence = 1.0;
    public boolean confirm;
    public String confirmReason = "";
    public String error;
    public String category = "";
    public String clarify; // set when several choices exist; see alternatives
    public final List<Plan> alternatives = new ArrayList<>();

    public static Plan error(String message) {
        Plan p = new Plan();
        p.error = message;
        return p;
    }

    public void needConfirm(String reason) {
        confirm = true;
        if (confirmReason.isEmpty()) confirmReason = reason;
        else if (!confirmReason.contains(reason)) confirmReason += "; " + reason;
    }
}
