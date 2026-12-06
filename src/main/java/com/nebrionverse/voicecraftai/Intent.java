package com.nebrionverse.voicecraftai;

import java.util.ArrayList;
import java.util.List;

/** What the player wants, extracted from their sentence (before registries are consulted). */
public final class Intent {
    public static final class ItemReq {
        public String phrase = "";
        public int count = 1;
        public boolean enchanted;
        public String setKind; // "armor" or "tools"
        public String material;
        public final List<EnchantmentManager.Req> enchants = new ArrayList<>();
    }

    public String action = "unknown";
    public String text = "";
    public List<String> tokens = new ArrayList<>();
    public PlayerTargetResolver.Target target = PlayerTargetResolver.SELF;
    public PlayerTargetResolver.Target target2;
    public final List<ItemReq> items = new ArrayList<>();
    public List<EnchantmentManager.Req> enchantReqs = new ArrayList<>();
    public Integer amount;
    public String word = "";
    public String phrase = "";
    public String message = "";
    public Integer level;
    public Integer duration; // seconds
    public boolean infinite;
    public boolean negative;
    public boolean zero;
    public String unit = "";
    public final List<Integer> coords = new ArrayList<>();
}
