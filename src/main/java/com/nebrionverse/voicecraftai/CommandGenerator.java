package com.nebrionverse.voicecraftai;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

import java.util.*;

/** Intent -> concrete Minecraft commands for the running version. Looks everything up in live registries. */
public final class CommandGenerator {
    private CommandGenerator() {}

    public static Plan generate(Intent in) {
        VoiceCraftConfig cfg = VoiceCraftConfig.get();
        Plan p;
        try {
            p = build(in);
        } catch (Throwable t) {
            VoiceCraftClient.LOG.error("Command generation failed", t);
            return Plan.error("Couldn't build that command: " + t.getMessage());
        }
        if (p.error != null) return p;
        if (!p.category.isEmpty() && !cfg.categoryEnabled(p.category))
            return Plan.error("The \"" + p.category + "\" command category is turned off in settings.");
        if (p.commands.isEmpty() && p.alternatives.isEmpty()) return Plan.error("I didn't catch a command in that.");
        PlayerTargetResolver.Target tg = in.target;
        if (tg != null && !p.category.equals("chat")) {
            if (tg.broad()) {
                if (!cfg.allowBroadTargets) return Plan.error("Commands that affect everyone are turned off in settings.");
                p.needConfirm("Affects everyone");
            } else if (tg.others()) {
                p.needConfirm("Affects " + tg.label());
            }
        }
        if (in.target2 != null && in.target2.broad()) return Plan.error("I can't teleport to everyone.");
        if ("implicit".equals(in.word)) p.confidence = Math.min(p.confidence, 0.8);
        if (!cfg.quickMode) p.needConfirm("Confirmation mode");
        if (p.confidence < cfg.autoExecuteThreshold) p.needConfirm("Low confidence");
        return p;
    }

    private static Plan build(Intent in) {
        return switch (in.action) {
            case "give" -> give(in, new HashMap<>());
            case "gamemode" -> gamemode(in);
            case "time" -> time(in);
            case "weather" -> weather(in);
            case "teleport" -> teleport(in);
            case "effect" -> effect(in);
            case "effect_clear" -> one("effect", "effect clear " + in.target.selector(), "Clear effects of " + in.target.label());
            case "xp" -> xp(in);
            case "clear" -> clear(in);
            case "kill" -> kill(in);
            case "summon" -> summon(in);
            case "difficulty" -> difficulty(in);
            case "gamerule" -> gamerule(in);
            case "locate" -> locate(in);
            case "enchant_held" -> enchantHeld(in);
            case "spawnpoint" -> one("spawn", "spawnpoint " + in.target.selector(), "Set spawn point for " + in.target.label());
            case "setworldspawn" -> confirmed(one("spawn", "setworldspawn", "Set world spawn here"), "Changes the world spawn");
            case "say" -> in.message.isEmpty() ? Plan.error("What should I say?") : one("chat", "say " + in.message, "Say: " + in.message);
            case "tell" -> tell(in);
            case "title" -> title(in);
            default -> Plan.error("I didn't understand that. Try \"give me 32 diamonds\" or \"set my game mode to creative\".");
        };
    }

    private static Plan one(String cat, String cmd, String summary) {
        Plan p = new Plan();
        p.category = cat;
        p.commands.add(cmd);
        p.summary = summary;
        return p;
    }

    private static Plan confirmed(Plan p, String reason) {
        p.needConfirm(reason);
        return p;
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ------------------------------------------------------------------ give
    private static Plan give(Intent in, Map<Intent.ItemReq, ItemRegistryManager.Entry> forced) {
        if (in.items.isEmpty()) return Plan.error("What item do you want? Try \"give me 32 diamonds\".");
        VoiceCraftConfig cfg = VoiceCraftConfig.get();
        Plan p = new Plan();
        p.category = "give";
        String sel = in.target.selector();
        List<String> names = new ArrayList<>();

        for (Intent.ItemReq r : in.items) {
            if (r.count < 1) return Plan.error("The quantity must be at least 1.");
            if (r.count > 2304) return Plan.error("That's too many (" + r.count + "). The limit is 2304 (36 stacks).");
            boolean isSet = r.setKind != null;
            boolean enchantedVariant = false;
            double score = 1.0;
            List<ItemRegistryManager.Entry> pieces = new ArrayList<>();

            if (isSet) {
                if (r.material == null) return Plan.error("Which " + r.setKind + " material? (iron, diamond, netherite...)");
                String[] parts = r.setKind.equals("armor") ? new String[]{"helmet", "chestplate", "leggings", "boots"}
                        : new String[]{"sword", "pickaxe", "axe", "shovel", "hoe"};
                for (String part : parts) {
                    ItemRegistryManager.Entry e = ItemRegistryManager.byId("minecraft:" + r.material + "_" + part);
                    if (e != null) pieces.add(e);
                }
                if (pieces.isEmpty()) return Plan.error("There is no " + r.material + " " + r.setKind + " set in this game.");
                names.add(cap(r.material) + " " + r.setKind + " set");
            } else {
                ItemRegistryManager.Entry chosen = forced.get(r);
                if (chosen == null) {
                    ItemSearchEngine.Resolution res = null;
                    if (r.enchanted) {
                        ItemSearchEngine.Resolution er = ItemSearchEngine.resolve("enchanted " + r.phrase);
                        if (!er.matches().isEmpty() && er.matches().get(0).score() >= 1.0) {
                            res = er;
                            enchantedVariant = true;
                        }
                    }
                    if (res == null) res = ItemSearchEngine.resolve(r.phrase);
                    if (res.matches().isEmpty()) {
                        if (CommandInterpreter.detectEffect(in)) return effect(in);
                        return Plan.error("I couldn't find an item called \"" + r.phrase + "\".");
                    }
                    if (res.ambiguous()) {
                        Plan amb = new Plan();
                        amb.category = "give";
                        amb.clarify = "Several items match \"" + r.phrase + "\". Pick one:";
                        for (int k = 0; k < Math.min(4, res.matches().size()); k++) {
                            Map<Intent.ItemReq, ItemRegistryManager.Entry> f = new HashMap<>(forced);
                            f.put(r, res.matches().get(k).entry());
                            Plan alt = give(in, f);
                            if (alt.error == null && !alt.commands.isEmpty()) amb.alternatives.add(alt);
                        }
                        if (amb.alternatives.isEmpty()) return Plan.error("Several items match \"" + r.phrase + "\". Please be more specific.");
                        return amb;
                    }
                    chosen = res.matches().get(0).entry();
                    score = res.matches().get(0).score();
                }
                pieces.add(chosen);
                names.add(r.count + "x " + chosen.display());
            }

            Map<String, Integer> applied = new HashMap<>();
            for (ItemRegistryManager.Entry e : pieces) {
                EnchantmentManager.Cat cat = EnchantmentManager.category(e.id());
                Map<String, Integer> em = new LinkedHashMap<>();
                if (!r.enchants.isEmpty()) {
                    for (EnchantmentManager.Req q : r.enchants) {
                        EnchantmentManager.Ench en = q.ench();
                        boolean ok = en.modded() || en.cats().contains(cat);
                        if (!ok) {
                            if (isSet) continue;
                            return Plan.error(en.label() + " can't be put on " + e.display() + ".");
                        }
                        int lvl = q.level() == 0 ? (en.modded() ? 1 : en.max()) : q.level();
                        if (!en.modded() && lvl > en.max() && !cfg.allowOverMaxLevels)
                            return Plan.error(en.label() + " only goes up to " + EnchantmentManager.romanOf(en.max()) + " (you asked for " + lvl + ").");
                        em.put(en.id(), lvl);
                        applied.merge(en.id(), 1, Integer::sum);
                    }
                    if (!cfg.allowOverMaxLevels) {
                        String c = EnchantmentManager.conflict(em.keySet());
                        if (c != null) return Plan.error(c);
                    }
                } else if (r.enchanted && !enchantedVariant) {
                    em.putAll(EnchantmentManager.defaults(cat));
                    if (em.isEmpty() && !isSet) return Plan.error("I don't know which enchantments fit " + e.display() + ".");
                }
                StringBuilder comp = new StringBuilder();
                if (!em.isEmpty()) {
                    comp.append("[enchantments={");
                    boolean firstE = true;
                    for (Map.Entry<String, Integer> x : em.entrySet()) {
                        if (!firstE) comp.append(',');
                        firstE = false;
                        comp.append('"').append(x.getKey()).append("\":").append(x.getValue());
                    }
                    comp.append("}]");
                }
                p.commands.add("give " + sel + " " + e.id() + comp + " " + r.count);
            }
            if (isSet) {
                for (EnchantmentManager.Req q : r.enchants) {
                    if (!q.ench().modded() && applied.getOrDefault(q.ench().id(), 0) == 0)
                        return Plan.error(q.ench().label() + " can't be put on a " + r.setKind + " set.");
                }
            }
            if (!r.enchants.isEmpty()) {
                List<String> el = new ArrayList<>();
                for (EnchantmentManager.Req q : r.enchants)
                    el.add(q.ench().label() + (q.level() > 0 ? " " + EnchantmentManager.romanOf(q.level()) : ""));
                names.set(names.size() - 1, names.get(names.size() - 1) + " (" + String.join(", ", el) + ")");
            } else if (r.enchanted && !enchantedVariant) {
                names.set(names.size() - 1, names.get(names.size() - 1) + " (enchanted)");
            }
            p.confidence = Math.min(p.confidence, score);
        }
        p.summary = "Give " + in.target.label() + " " + String.join(", ", names);
        return p;
    }

    // ------------------------------------------------------------ simple ones
    private static Plan gamemode(Intent in) {
        if (in.word.isEmpty()) return Plan.error("Which game mode? creative, survival, adventure or spectator.");
        return one("gamemode", "gamemode " + in.word + " " + in.target.selector(), "Set " + in.target.label() + " to " + cap(in.word));
    }

    private static Plan time(Intent in) {
        if (in.word.isEmpty()) return Plan.error("What time? day, night, noon, midnight or a number.");
        return one("time", "time set " + in.word, "Set time to " + in.word);
    }

    private static Plan weather(Intent in) {
        if (in.word.isEmpty()) return Plan.error("Which weather? clear, rain or thunder.");
        return one("weather", "weather " + in.word, "Set weather to " + in.word);
    }

    private static Plan teleport(Intent in) {
        String subj = in.target.selector();
        if (in.coords.size() >= 3) {
            return one("teleport", "teleport " + subj + " " + in.coords.get(0) + " " + in.coords.get(1) + " " + in.coords.get(2),
                    "Teleport " + in.target.label() + " to " + in.coords.get(0) + " " + in.coords.get(1) + " " + in.coords.get(2));
        }
        if (in.target2 != null) {
            return one("teleport", "teleport " + subj + " " + in.target2.selector(), "Teleport " + in.target.label() + " to " + in.target2.label());
        }
        return Plan.error(in.phrase.isEmpty() ? "Teleport to whom? Say a player name or coordinates." : "Player not found: " + in.phrase);
    }

    private static Plan effect(Intent in) {
        if (in.word.isEmpty()) return Plan.error("Which effect? speed, strength, night vision...");
        int amp = Math.max(0, Math.min(255, (in.level == null ? 1 : in.level) - 1));
        String dur;
        if (in.infinite) dur = "infinite";
        else if (in.word.equals("instant_health") || in.word.equals("instant_damage")) dur = "1";
        else dur = String.valueOf(in.duration == null ? 300 : in.duration);
        return one("effect", "effect give " + in.target.selector() + " minecraft:" + in.word + " " + dur + " " + amp,
                "Give " + in.target.label() + " " + cap(in.word.replace('_', ' ')) + " " + EnchantmentManager.romanOf(amp + 1));
    }

    private static Plan xp(Intent in) {
        String sel = in.target.selector();
        if (in.zero) {
            Plan p = one("experience", "experience set " + sel + " 0 levels", "Reset XP of " + in.target.label());
            p.commands.add("experience set " + sel + " 0 points");
            p.needConfirm("Removes all XP");
            return p;
        }
        if (in.amount == null) return Plan.error("How much experience? e.g. \"give me 30 levels\".");
        if ("set".equals(in.word)) return one("experience", "experience set " + sel + " " + Math.max(0, in.amount) + " " + in.unit, "Set XP " + in.unit + " to " + in.amount);
        int amt = in.negative ? -Math.abs(in.amount) : in.amount;
        return one("experience", "experience add " + sel + " " + amt + " " + in.unit, (amt >= 0 ? "Add " : "Remove ") + Math.abs(amt) + " " + in.unit);
    }

    private static Plan clear(Intent in) {
        return confirmed(one("clear", "clear " + in.target.selector(), "Clear inventory of " + in.target.label()), "Deletes inventory items");
    }

    private static Plan difficulty(Intent in) {
        if (in.word.isEmpty()) return Plan.error("Which difficulty? peaceful, easy, normal or hard.");
        return confirmed(one("difficulty", "difficulty " + in.word, "Set difficulty to " + in.word), "Changes a server setting");
    }

    private static Plan tell(Intent in) {
        if (!"found".equals(in.word)) return Plan.error("Tell who? Say a player's name.");
        if (in.message.isEmpty()) return Plan.error("What should I tell " + in.target.label() + "?");
        return one("chat", "tell " + in.target.selector() + " " + in.message, "Tell " + in.target.label() + ": " + in.message);
    }

    private static Plan title(Intent in) {
        if (in.message.isEmpty()) return Plan.error("What should the title say?");
        String esc = in.message.replace("\\", "\\\\").replace("\"", "\\\"");
        return one("chat", "title " + in.target.selector() + " title {\"text\":\"" + esc + "\"}", "Show title: " + in.message);
    }

    // ---------------------------------------------------------- entity based
    private record EntHit(Identifier id, String display, double score, EntityType<?> type) {}

    private static List<EntHit> findEntities(String phrase) {
        String q = TextUtil.singularPhrase(TextUtil.norm(phrase));
        List<EntHit> out = new ArrayList<>();
        if (q.isEmpty()) return out;
        for (EntityType<?> et : Registries.ENTITY_TYPE) {
            Identifier id = Registries.ENTITY_TYPE.getId(et);
            if (id.getPath().equals("player")) continue;
            String disp;
            try {
                disp = et.getName().getString();
            } catch (Throwable t) {
                disp = id.getPath();
            }
            double s = Math.max(TextUtil.matchScore(q, TextUtil.singularPhrase(TextUtil.norm(disp))),
                    TextUtil.matchScore(q, TextUtil.singularPhrase(TextUtil.norm(id.getPath().replace('_', ' ')))));
            if (s >= 0.75) out.add(new EntHit(id, disp, s, et));
        }
        out.sort((a, b) -> Double.compare(b.score(), a.score()));
        return out;
    }

    private static EntHit uniqueEntity(String phrase, Plan[] errOut) {
        List<EntHit> hits = findEntities(phrase);
        if (hits.isEmpty()) {
            errOut[0] = Plan.error("I couldn't find a mob called \"" + phrase + "\".");
            return null;
        }
        if (hits.size() > 1 && hits.get(1).score() >= hits.get(0).score() - 0.04) {
            errOut[0] = Plan.error("Did you mean " + hits.get(0).display() + " or " + hits.get(1).display() + "?");
            return null;
        }
        return hits.get(0);
    }

    private static Plan kill(Intent in) {
        if ("target".equals(in.word)) {
            return confirmed(one("kill", "kill " + in.target.selector(), "Kill " + in.target.label()), "Kills a player");
        }
        if (in.phrase.isEmpty()) return Plan.error("Kill what? Say \"kill me\", a player or a mob type.");
        Plan[] err = new Plan[1];
        EntHit h = uniqueEntity(in.phrase, err);
        if (h == null) return err[0];
        return confirmed(one("kill", "kill @e[type=" + h.id() + "]", "Kill every " + h.display()), "Kills every loaded " + h.display());
    }

    private static Plan summon(Intent in) {
        if (in.phrase.isEmpty()) return Plan.error("Summon what?");
        Plan[] err = new Plan[1];
        EntHit h = uniqueEntity(in.phrase, err);
        if (h == null) return err[0];
        if (!h.type().isSummonable()) return Plan.error(h.display() + " can't be summoned.");
        int n = in.amount == null ? 1 : in.amount;
        if (n < 1 || n > 5) return Plan.error("I can summon between 1 and 5 at a time.");
        Plan p = new Plan();
        p.category = "summon";
        for (int i = 0; i < n; i++) p.commands.add("summon " + h.id() + " ~ ~ ~");
        p.summary = "Summon " + n + "x " + h.display();
        String path = h.id().getPath();
        if (n > 3 || path.equals("wither") || path.equals("ender_dragon") || path.equals("warden")) p.needConfirm("Big spawn");
        return p;
    }

    // --------------------------------------------------------- server based
    private static Plan gamerule(Intent in) {
        ClientPlayNetworkHandler h = MinecraftClient.getInstance().getNetworkHandler();
        if (h == null) return Plan.error("You're not connected to a world.");
        CommandNode<?> node = h.getCommandDispatcher().getRoot().getChild("gamerule");
        if (node == null) return Plan.error("You don't have permission to change game rules here.");
        String q = in.phrase.replace(" ", "");
        if (q.isEmpty()) return Plan.error("Which game rule? e.g. \"turn on keep inventory\".");
        String best = null;
        double bs = 0;
        boolean nonLiteral = false;
        for (CommandNode<?> c : node.getChildren()) {
            if (!(c instanceof LiteralCommandNode)) {
                nonLiteral = true;
                continue;
            }
            String nm = c.getName();
            String key = nm.contains(":") ? nm.substring(nm.indexOf(':') + 1) : nm;
            String k2 = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            double s = q.equals(k2) ? 1.0 : ((k2.contains(q) || q.contains(k2)) ? 0.85 : TextUtil.sim(q, k2));
            if (s > bs) {
                bs = s;
                best = nm;
            }
        }
        double conf = 1.0;
        if (best == null || bs < 0.7) {
            if (!nonLiteral) return Plan.error("I couldn't find a game rule called \"" + in.phrase + "\".");
            best = in.phrase.replace(' ', '_');
            conf = 0.6;
        }
        Plan p = one("gamerule", "gamerule " + best + (in.word.isEmpty() ? "" : " " + in.word), "Game rule " + best + (in.word.isEmpty() ? " (show value)" : " = " + in.word));
        p.confidence = conf;
        if (!in.word.isEmpty()) p.needConfirm("Changes a server setting");
        return p;
    }

    private static Plan locate(Intent in) {
        var w = MinecraftClient.getInstance().world;
        if (w == null) return Plan.error("You're not in a world.");
        String q = TextUtil.singularPhrase(TextUtil.norm(in.phrase));
        if (q.isEmpty()) return Plan.error("Locate what? e.g. \"locate a village\".");
        List<String[]> hits = new ArrayList<>(); // kind, id, score
        try {
            if (!in.word.equals("biome")) {
                for (Identifier id : w.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getIds()) {
                    double s = TextUtil.matchScore(q, TextUtil.singularPhrase(TextUtil.norm(id.getPath().replace('_', ' '))));
                    if (s >= 0.75) hits.add(new String[]{"structure", id.toString(), String.valueOf(s)});
                }
            }
            if (!in.word.equals("structure")) {
                for (Identifier id : w.getRegistryManager().getOrThrow(RegistryKeys.BIOME).getIds()) {
                    double s = TextUtil.matchScore(q, TextUtil.singularPhrase(TextUtil.norm(id.getPath().replace('_', ' '))));
                    if (s >= 0.75) hits.add(new String[]{"biome", id.toString(), String.valueOf(s)});
                }
            }
        } catch (Throwable t) {
            return Plan.error("Couldn't read structures/biomes from this world.");
        }
        if (hits.isEmpty()) return Plan.error("I couldn't find a structure or biome called \"" + in.phrase + "\".");
        hits.sort((a, b) -> Double.compare(Double.parseDouble(b[2]), Double.parseDouble(a[2])));
        double top = Double.parseDouble(hits.get(0)[2]);
        Plan amb = new Plan();
        amb.category = "locate";
        amb.clarify = "Several places match \"" + in.phrase + "\". Pick one:";
        for (int i = 0; i < Math.min(4, hits.size()); i++) {
            if (Double.parseDouble(hits.get(i)[2]) < top - 0.04) break;
            amb.alternatives.add(one("locate", "locate " + hits.get(i)[0] + " " + hits.get(i)[1], "Locate " + hits.get(i)[1]));
        }
        if (amb.alternatives.size() == 1) return amb.alternatives.get(0);
        return amb;
    }

    private static Plan enchantHeld(Intent in) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return Plan.error("You're not in a world.");
        ItemStack st = mc.player.getMainHandStack();
        if (st.isEmpty()) return Plan.error("Hold the item you want to enchant.");
        Identifier id = Registries.ITEM.getId(st.getItem());
        EnchantmentManager.Cat cat = EnchantmentManager.category(id);
        if (in.enchantReqs.isEmpty()) return Plan.error("Which enchantment? e.g. \"enchant my sword with unbreaking three\".");
        VoiceCraftConfig cfg = VoiceCraftConfig.get();
        Plan p = new Plan();
        p.category = "enchant";
        List<String> labels = new ArrayList<>();
        Map<String, Integer> chosen = new LinkedHashMap<>();
        for (EnchantmentManager.Req q : in.enchantReqs) {
            EnchantmentManager.Ench en = q.ench();
            if (!en.modded() && !en.cats().contains(cat)) return Plan.error(en.label() + " can't be put on " + st.getName().getString() + ".");
            int lvl = q.level() == 0 ? (en.modded() ? 1 : en.max()) : q.level();
            if (!en.modded() && lvl > en.max() && !cfg.allowOverMaxLevels)
                return Plan.error(en.label() + " only goes up to " + EnchantmentManager.romanOf(en.max()) + ".");
            chosen.put(en.id(), lvl);
            labels.add(en.label() + " " + EnchantmentManager.romanOf(lvl));
        }
        if (!cfg.allowOverMaxLevels) {
            String c = EnchantmentManager.conflict(chosen.keySet());
            if (c != null) return Plan.error(c);
        }
        for (Map.Entry<String, Integer> e : chosen.entrySet()) p.commands.add("enchant @s " + e.getKey() + " " + e.getValue());
        p.summary = "Enchant held item: " + String.join(", ", labels);
        return p;
    }
}
