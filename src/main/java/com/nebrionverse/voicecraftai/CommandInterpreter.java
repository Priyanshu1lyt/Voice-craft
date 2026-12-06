package com.nebrionverse.voicecraftai;

import java.util.*;

/** Natural-language -> Intent. Rule based and extensible: add a branch in interpret() and a case in CommandGenerator. */
public final class CommandInterpreter {
    private CommandInterpreter() {}

    private static final Set<String> MODES = Set.of("creative", "survival", "adventure", "spectator");
    private static final Set<String> FILLER = new HashSet<>(Arrays.asList("give", "get", "need", "want", "please", "can", "could",
            "would", "you", "i", "me", "my", "myself", "some", "the", "a", "an", "of", "to", "for", "with", "full", "complete",
            "set", "pair", "add", "do", "apna", "apni"));
    private static final Map<String, String> MATERIAL = new HashMap<>();
    static final Map<String, String> EFFECTS = new LinkedHashMap<>();

    private static void eff(String spoken, String id) {
        EFFECTS.put(spoken, id);
    }

    static {
        for (String m : new String[]{"leather", "chainmail", "iron", "golden", "diamond", "netherite", "copper", "turtle"}) MATERIAL.put(m, m);
        MATERIAL.put("gold", "golden");
        MATERIAL.put("chain", "chainmail");
        eff("speed", "speed"); eff("slowness", "slowness"); eff("haste", "haste"); eff("mining fatigue", "mining_fatigue");
        eff("strength", "strength"); eff("instant health", "instant_health"); eff("instant damage", "instant_damage");
        eff("jump boost", "jump_boost"); eff("jump", "jump_boost"); eff("nausea", "nausea"); eff("regeneration", "regeneration");
        eff("regen", "regeneration"); eff("resistance", "resistance"); eff("fire resistance", "fire_resistance");
        eff("water breathing", "water_breathing"); eff("invisibility", "invisibility"); eff("blindness", "blindness");
        eff("night vision", "night_vision"); eff("hunger", "hunger"); eff("weakness", "weakness"); eff("poison", "poison");
        eff("wither", "wither"); eff("health boost", "health_boost"); eff("absorption", "absorption");
        eff("saturation", "saturation"); eff("glowing", "glowing"); eff("levitation", "levitation"); eff("luck", "luck");
        eff("bad luck", "unluck"); eff("slow falling", "slow_falling"); eff("conduit power", "conduit_power");
        eff("dolphins grace", "dolphins_grace"); eff("hero of the village", "hero_of_the_village"); eff("darkness", "darkness");
    }

    private static boolean has(List<String> t, String... ws) {
        for (String w : ws) if (t.contains(w)) return true;
        return false;
    }

    private static List<String> after(List<String> t, int idx) {
        return idx >= t.size() ? new ArrayList<>() : new ArrayList<>(t.subList(idx, t.size()));
    }

    public static Intent interpret(String text) {
        Intent in = new Intent();
        in.text = text;
        in.tokens = new ArrayList<>(LanguageProcessor.tokens(text));
        List<String> t = in.tokens;
        if (t.isEmpty()) return in;
        String first = t.get(0);
        boolean mode = false;
        for (String w : t) if (MODES.contains(w)) mode = true;

        if (first.equals("say")) {
            in.action = "say";
            in.message = String.join(" ", after(t, 1));
            return in;
        }
        if (first.equals("tell") || first.equals("whisper") || first.equals("message") || first.equals("msg")) {
            in.action = "tell";
            List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
            for (PlayerTargetResolver.Hit h : hits) {
                if (h.target().kind() == PlayerTargetResolver.Kind.PLAYER) {
                    in.target = h.target();
                    in.word = "found";
                    in.message = String.join(" ", after(t, h.end()));
                    break;
                }
            }
            return in;
        }
        if (first.equals("title") || (t.size() > 1 && t.get(1).equals("title") && (first.equals("show") || first.equals("display")))) {
            in.action = "title";
            int idx = first.equals("title") ? 1 : 2;
            List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
            in.target = PlayerTargetResolver.pick(hits);
            List<String> msg = after(t, idx);
            for (PlayerTargetResolver.Hit h : hits) {
                if (h.start() >= idx) for (int k = h.start(); k < h.end() && k - idx < msg.size(); k++) msg.set(k - idx, "");
            }
            msg.removeIf(String::isEmpty);
            in.message = String.join(" ", msg);
            return in;
        }

        if (has(t, "clear") && has(t, "inventory", "inv", "items")) {
            in.action = "clear";
            in.target = PlayerTargetResolver.pick(PlayerTargetResolver.findAll(t));
        } else if (has(t, "clear", "remove", "cure") && has(t, "effect", "effects")) {
            in.action = "effect_clear";
            in.target = PlayerTargetResolver.pick(PlayerTargetResolver.findAll(t));
        } else if (has(t, "spawnpoint") || (has(t, "spawn") && has(t, "point")) || (has(t, "set") && has(t, "spawn"))) {
            in.action = has(t, "world") ? "setworldspawn" : "spawnpoint";
            in.target = PlayerTargetResolver.pick(PlayerTargetResolver.findAll(t));
        } else if (has(t, "gamemode") || (mode && has(t, "mode", "set", "change", "switch", "make"))) {
            in.action = "gamemode";
            for (String w : t) if (MODES.contains(w)) { in.word = w; break; }
            in.target = PlayerTargetResolver.pick(PlayerTargetResolver.findAll(t));
        } else if (has(t, "time") || (has(t, "day", "night", "noon", "midnight", "sunrise", "sunset") && has(t, "set", "make", "change", "it"))) {
            in.action = "time";
            for (String w : t) {
                if (w.matches("\\d+")) { in.word = w; break; }
                switch (w) {
                    case "day", "morning" -> in.word = "day";
                    case "night" -> in.word = "night";
                    case "noon" -> in.word = "noon";
                    case "midnight" -> in.word = "midnight";
                    case "sunrise" -> in.word = "23000";
                    case "sunset" -> in.word = "12000";
                    default -> { }
                }
                if (!in.word.isEmpty()) break;
            }
        } else if (has(t, "weather") || (has(t, "rain", "rainy", "thunder", "thunderstorm", "storm", "sunny", "sun") && has(t, "make", "set", "start", "stop", "turn", "change", "it"))) {
            in.action = "weather";
            if (has(t, "thunder", "thunderstorm", "storm")) in.word = "thunder";
            else if (has(t, "rain", "rainy")) in.word = "rain";
            else if (has(t, "clear", "sunny", "sun")) in.word = "clear";
            if (has(t, "stop", "no", "end")) in.word = "clear";
        } else if (has(t, "difficulty") || (has(t, "peaceful", "easy", "hard") && has(t, "set", "change", "make"))) {
            in.action = "difficulty";
            for (String w : t) if (w.equals("peaceful") || w.equals("easy") || w.equals("normal") || w.equals("hard")) { in.word = w; break; }
        } else if (has(t, "gamerule", "rule", "rules") || has(t, "enable", "disable") || (has(t, "turn") && has(t, "on", "off"))) {
            in.action = "gamerule";
            if (has(t, "on", "true", "enable", "enabled", "yes")) in.word = "true";
            if (has(t, "off", "false", "disable", "disabled", "no")) in.word = "false";
            List<String> ph = new ArrayList<>();
            Set<String> skip = Set.of("turn", "on", "off", "set", "gamerule", "rule", "rules", "the", "to", "true", "false", "enable",
                    "disable", "enabled", "disabled", "a", "my", "me", "please", "yes", "no", "do");
            for (String w : t) {
                if (w.matches("-?\\d+")) { if (in.word.isEmpty()) in.word = w; continue; }
                if (!skip.contains(w)) ph.add(w);
            }
            in.phrase = String.join(" ", ph);
        } else if (has(t, "locate") || (has(t, "find", "where") && has(t, "structure", "biome"))) {
            in.action = "locate";
            in.word = has(t, "biome") ? "biome" : (has(t, "structure") ? "structure" : "");
            Set<String> skip = Set.of("locate", "find", "nearest", "closest", "the", "a", "an", "where", "is", "me", "structure", "biome", "for", "my", "to", "please");
            List<String> ph = new ArrayList<>();
            for (String w : t) if (!skip.contains(w)) ph.add(w);
            in.phrase = String.join(" ", ph);
        } else if (has(t, "teleport")) {
            in.action = "teleport";
            parseTeleport(in);
        } else if (has(t, "experience") || has(t, "levels") || (has(t, "level") && has(t, "set"))) {
            in.action = "xp";
            List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
            in.target = PlayerTargetResolver.pick(hits);
            for (String w : t) if (w.matches("-?\\d+")) { in.amount = Integer.parseInt(w); break; }
            in.unit = has(t, "levels", "level") ? "levels" : "points";
            if (has(t, "clear", "reset")) in.zero = true;
            else if (has(t, "remove", "take", "subtract", "lose")) in.negative = true;
            else if (has(t, "set") && !has(t, "give", "add")) in.word = "set";
        } else if (has(t, "kill")) {
            in.action = "kill";
            List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
            in.target = PlayerTargetResolver.pick(hits);
            in.word = hits.isEmpty() ? "" : "target";
            if (hits.isEmpty()) {
                Set<String> skip = Set.of("kill", "all", "every", "the", "a", "an", "nearby", "mobs", "please", "around", "near");
                List<String> ph = new ArrayList<>();
                for (String w : t) if (!skip.contains(w)) ph.add(w);
                in.phrase = String.join(" ", ph);
            }
        } else if (has(t, "summon", "spawn")) {
            in.action = "summon";
            for (String w : t) if (w.matches("\\d{1,3}")) { in.amount = Integer.parseInt(w); break; }
            Set<String> skip = Set.of("summon", "spawn", "a", "an", "the", "some", "me", "near", "here", "of", "please", "my");
            List<String> ph = new ArrayList<>();
            for (String w : t) if (!skip.contains(w) && !w.matches("\\d+")) ph.add(w);
            in.phrase = String.join(" ", ph);
        } else if (has(t, "effect", "effects")) {
            if (!detectEffect(in)) in.action = "effect";
        } else if (first.equals("enchant") || (has(t, "enchant") && has(t, "current", "held", "hand", "this"))) {
            in.action = "enchant_held";
            List<String> copy = new ArrayList<>(t);
            in.enchantReqs = EnchantmentManager.extract(copy);
        } else {
            parseGive(in);
            if (!has(t, "give", "get", "need", "want", "add")) in.word = "implicit";
            Intent probe = new Intent();
            probe.tokens = in.tokens;
            if (in.items.isEmpty() && detectEffect(probe)) return probe;
        }
        return in;
    }

    private static void parseTeleport(Intent in) {
        List<String> t = in.tokens;
        List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
        for (String w : t) if (w.matches("-?\\d+")) in.coords.add(Integer.parseInt(w));
        int toIdx = t.indexOf("to");
        List<PlayerTargetResolver.Hit> before = new ArrayList<>(), afterHits = new ArrayList<>();
        for (PlayerTargetResolver.Hit h : hits) {
            if (toIdx >= 0 && h.start() > toIdx) afterHits.add(h);
            else before.add(h);
        }
        if (in.coords.size() >= 3) {
            in.target = PlayerTargetResolver.pick(before);
            return;
        }
        if (toIdx < 0) {
            for (PlayerTargetResolver.Hit h : before) {
                if (h.target().kind() != PlayerTargetResolver.Kind.SELF) {
                    in.target = PlayerTargetResolver.SELF;
                    in.target2 = h.target();
                    break;
                }
            }
        } else {
            in.target = before.isEmpty() ? PlayerTargetResolver.SELF : before.get(0).target();
            in.target2 = afterHits.isEmpty() ? null : afterHits.get(0).target();
            if (in.target2 == null) {
                List<String> ph = new ArrayList<>();
                for (String w : after(t, toIdx + 1)) if (!w.matches("-?\\d+") && !w.equals("the") && !w.equals("please")) ph.add(w);
                in.phrase = String.join(" ", ph);
            }
        }
    }

    private static int unitMult(String w) {
        return switch (w) {
            case "second", "seconds", "sec", "secs" -> 1;
            case "minute", "minutes", "min", "mins" -> 60;
            case "hour", "hours" -> 3600;
            default -> 0;
        };
    }

    /** Looks for a potion effect in the sentence. Fills the Intent and returns true if one was found. */
    static boolean detectEffect(Intent in) {
        List<String> t = in.tokens;
        String id = null;
        for (int i = 0; i < t.size() && id == null; i++) {
            for (int l = Math.min(4, t.size() - i); l >= 1; l--) {
                String e = EFFECTS.get(String.join(" ", t.subList(i, i + l)));
                if (e != null) {
                    id = e;
                    break;
                }
            }
        }
        if (id == null) return false;
        in.action = "effect";
        in.word = id;
        Integer level = null;
        for (int i = 0; i < t.size(); i++) {
            String w = t.get(i);
            if (w.matches("\\d{1,6}")) {
                long n = Long.parseLong(w);
                int mult = i + 1 < t.size() ? unitMult(t.get(i + 1)) : 0;
                if (mult > 0) in.duration = (int) Math.min(1_000_000L, n * mult);
                else if (level == null) level = (int) Math.min(256L, n);
            }
            if (w.equals("infinite") || w.equals("forever") || w.equals("permanent") || w.equals("unlimited")) in.infinite = true;
        }
        in.level = level;
        in.target = PlayerTargetResolver.pick(PlayerTargetResolver.findAll(t));
        return true;
    }

    private static void parseGive(Intent in) {
        in.action = "give";
        List<String> t = new ArrayList<>(in.tokens);
        List<PlayerTargetResolver.Hit> hits = PlayerTargetResolver.findAll(t);
        in.target = PlayerTargetResolver.pick(hits);
        for (PlayerTargetResolver.Hit h : hits) for (int k = h.start(); k < h.end(); k++) t.set(k, null);
        t.removeIf(Objects::isNull);

        List<EnchantmentManager.Req> reqs = EnchantmentManager.extract(t);
        in.enchantReqs = reqs;

        List<List<String>> segs = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        for (String w : t) {
            if (w.equals("and") || w.equals("plus") || w.equals("then")) {
                segs.add(cur);
                cur = new ArrayList<>();
            } else cur.add(w);
        }
        segs.add(cur);

        List<Integer> pending = new ArrayList<>();
        Intent.ItemReq last = null;
        for (List<String> seg : segs) {
            List<Integer> markers = new ArrayList<>();
            List<String> words = new ArrayList<>();
            for (String w : seg) {
                if (w.startsWith("\u0001")) markers.add(Integer.parseInt(w.substring(1)));
                else words.add(w);
            }
            Intent.ItemReq r = buildReq(words);
            if (r == null) {
                if (last != null) for (int m : markers) last.enchants.add(reqs.get(m));
                else pending.addAll(markers);
                continue;
            }
            for (int m : pending) r.enchants.add(reqs.get(m));
            pending.clear();
            for (int m : markers) r.enchants.add(reqs.get(m));
            in.items.add(r);
            last = r;
        }
    }

    private static Intent.ItemReq buildReq(List<String> words) {
        Integer n = null;
        boolean stack = false, half = false, enchanted = false;
        List<String> rest = new ArrayList<>();
        for (String w : words) {
            if (w.matches("\\d{1,7}")) { n = Integer.parseInt(w); continue; }
            if (w.equals("stack") || w.equals("stacks")) { stack = true; continue; }
            if (w.equals("half")) { half = true; continue; }
            if (w.startsWith("enchant")) { enchanted = true; continue; }
            if (FILLER.contains(w)) continue;
            rest.add(w);
        }
        if (rest.isEmpty()) return null;
        Intent.ItemReq r = new Intent.ItemReq();
        int count = n == null ? 1 : n;
        if (stack) count = (half && n == null) ? 32 : count * 64;
        r.count = count;
        r.enchanted = enchanted;
        r.phrase = String.join(" ", rest);
        boolean armor = rest.contains("armor"), tools = rest.contains("tools") || rest.contains("tool");
        if (armor || tools) {
            r.setKind = armor ? "armor" : "tools";
            for (String w : rest) {
                String m = MATERIAL.get(w);
                if (m != null) { r.material = m; break; }
            }
        }
        return r;
    }
}
