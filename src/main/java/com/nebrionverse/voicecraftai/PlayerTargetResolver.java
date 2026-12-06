package com.nebrionverse.voicecraftai;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.*;

/** Works out who a sentence is talking about: me, everyone, nearest/random player, or a named online player. */
public final class PlayerTargetResolver {
    private PlayerTargetResolver() {}

    public enum Kind { SELF, ALL, NEAREST, RANDOM, PLAYER }

    public record Target(String selector, Kind kind, String label) {
        public boolean broad() { return kind == Kind.ALL; }
        public boolean others() { return kind != Kind.SELF; }
    }

    public record Hit(Target target, int start, int end) {}

    public static final Target SELF = new Target("@s", Kind.SELF, "you");
    private static final Target ALL = new Target("@a", Kind.ALL, "everyone");
    private static final Target NEAREST = new Target("@p", Kind.NEAREST, "the nearest player");
    private static final Target RANDOM = new Target("@r", Kind.RANDOM, "a random player");

    private static final Set<String> SELF_WORDS = Set.of("me", "my", "myself", "mine");
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "give", "set", "creative", "survival", "adventure", "spectator", "gamemode", "mode", "time", "day", "night",
            "noon", "midnight", "weather", "clear", "rain", "thunder", "teleport", "effect", "speed", "experience", "levels",
            "level", "kill", "summon", "spawn", "difficulty", "easy", "normal", "hard", "peaceful", "locate", "find", "tell",
            "say", "title", "enchant", "enchanted", "stack", "stacks", "armor", "sword", "pickaxe", "diamond", "golden", "apple",
            "iron", "please", "need", "want", "with", "from", "that", "this", "nearest", "random", "player", "players", "world",
            "point", "spawnpoint", "gamerule", "rule", "turn", "enable", "disable", "inventory", "items", "everyone"));

    private static String selfName() {
        try {
            return MinecraftClient.getInstance().getSession().getUsername();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String key(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /** normalized-name -> real name, for players currently online. */
    public static Map<String, String> onlineNames() {
        Map<String, String> out = new LinkedHashMap<>();
        ClientPlayNetworkHandler h = MinecraftClient.getInstance().getNetworkHandler();
        if (h == null) return out;
        for (PlayerListEntry e : h.getPlayerList()) {
            String n = e.getProfile().name();
            if (n != null && !n.isEmpty() && !key(n).isEmpty()) out.put(key(n), n);
        }
        return out;
    }

    private static boolean startsPlayer(List<String> t, int i) {
        return i < t.size() && t.get(i) != null && t.get(i).startsWith("player");
    }

    public static List<Hit> findAll(List<String> tokens) {
        List<Hit> hits = new ArrayList<>();
        Map<String, String> names = onlineNames();
        String self = key(selfName());
        int n = tokens.size();
        for (int i = 0; i < n; i++) {
            String t = tokens.get(i);
            if (t == null) continue;
            if (SELF_WORDS.contains(t)) {
                hits.add(new Hit(SELF, i, i + 1));
                continue;
            }
            if (t.equals("everyone")) {
                hits.add(new Hit(ALL, i, i + 1));
                continue;
            }
            if ((t.equals("all") || t.equals("every")) && startsPlayer(tokens, i + 1)) {
                hits.add(new Hit(ALL, i, i + 2));
                i++;
                continue;
            }
            if ((t.equals("nearest") || t.equals("closest") || t.equals("nearby")) && startsPlayer(tokens, i + 1)) {
                hits.add(new Hit(NEAREST, i, i + 2));
                i++;
                continue;
            }
            if (t.equals("random") && startsPlayer(tokens, i + 1)) {
                hits.add(new Hit(RANDOM, i, i + 2));
                i++;
                continue;
            }
            boolean matched = false;
            for (int l = Math.min(4, n - i); l >= 1 && !matched; l--) {
                StringBuilder sb = new StringBuilder();
                boolean bad = false;
                for (int k = i; k < i + l; k++) {
                    if (tokens.get(k) == null) { bad = true; break; }
                    sb.append(key(tokens.get(k)));
                }
                if (bad || sb.length() == 0) continue;
                String k = sb.toString();
                String real = names.get(k);
                if (real == null && l == 1 && k.length() >= 4 && !STOP.contains(k) && !k.matches("\\d+")) {
                    double best = 0;
                    for (Map.Entry<String, String> e : names.entrySet()) {
                        double s = TextUtil.sim(k, e.getKey());
                        if (s > best) {
                            best = s;
                            real = e.getValue();
                        }
                    }
                    if (best < 0.86) real = null;
                }
                if (real != null) {
                    Target tg = key(real).equals(self) ? SELF : new Target(real, Kind.PLAYER, real);
                    hits.add(new Hit(tg, i, i + l));
                    i += l - 1;
                    matched = true;
                }
            }
        }
        return hits;
    }

    /** Prefers an explicit other target over "me"; defaults to self. */
    public static Target pick(List<Hit> hits) {
        for (Hit h : hits) if (h.target().kind() != Kind.SELF) return h.target();
        return SELF;
    }
}
