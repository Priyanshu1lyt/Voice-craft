package com.nebrionverse.voicecraftai;

import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

import java.util.*;

/** Enchantment names, levels, item compatibility and conflicts. Modded enchantments are discovered from the world registry. */
public final class EnchantmentManager {
    private EnchantmentManager() {}

    public enum Cat { HELMET, CHEST, LEGS, BOOTS, SWORD, AXE, PICKAXE, SHOVEL, HOE, BOW, CROSSBOW, TRIDENT, MACE, SPEAR, ROD, ELYTRA, SHIELD, SHEARS, OTHER }

    public record Ench(String id, String label, int max, Set<Cat> cats, boolean modded) {}

    public record Req(Ench ench, int level) {}

    private static final Map<String, Ench> SPOKEN = new LinkedHashMap<>();
    private static final Map<String, Ench> BY_ID = new HashMap<>();
    private static final List<Set<String>> EXCLUSIVE = new ArrayList<>();

    private static Set<Cat> of(Cat... c) {
        return EnumSet.copyOf(Arrays.asList(c));
    }

    private static Set<Cat> plus(Set<Cat> a, Cat... c) {
        Set<Cat> r = EnumSet.copyOf(a);
        r.addAll(Arrays.asList(c));
        return r;
    }

    private static void add(String id, String label, int max, Set<Cat> cats, String... spoken) {
        Ench e = new Ench("minecraft:" + id, label, max, cats, false);
        BY_ID.put(e.id(), e);
        SPOKEN.put(label.toLowerCase(Locale.ROOT), e);
        for (String s : spoken) SPOKEN.put(s, e);
    }

    private static void excl(String... ids) {
        Set<String> s = new HashSet<>();
        for (String i : ids) s.add("minecraft:" + i);
        EXCLUSIVE.add(s);
    }

    static {
        Set<Cat> armor = of(Cat.HELMET, Cat.CHEST, Cat.LEGS, Cat.BOOTS);
        Set<Cat> durable = EnumSet.complementOf(EnumSet.of(Cat.OTHER));
        Set<Cat> melee = of(Cat.SWORD, Cat.AXE, Cat.SPEAR);
        Set<Cat> mining = of(Cat.PICKAXE, Cat.SHOVEL, Cat.HOE, Cat.AXE);

        add("protection", "Protection", 4, armor);
        add("fire_protection", "Fire Protection", 4, armor);
        add("blast_protection", "Blast Protection", 4, armor);
        add("projectile_protection", "Projectile Protection", 4, armor);
        add("thorns", "Thorns", 3, armor);
        add("unbreaking", "Unbreaking", 3, durable);
        add("mending", "Mending", 1, durable);
        add("binding_curse", "Curse of Binding", 1, plus(armor, Cat.ELYTRA), "binding curse", "binding");
        add("vanishing_curse", "Curse of Vanishing", 1, durable, "vanishing curse", "vanishing");
        add("respiration", "Respiration", 3, of(Cat.HELMET));
        add("aqua_affinity", "Aqua Affinity", 1, of(Cat.HELMET));
        add("feather_falling", "Feather Falling", 4, of(Cat.BOOTS), "feather fall");
        add("depth_strider", "Depth Strider", 3, of(Cat.BOOTS));
        add("frost_walker", "Frost Walker", 2, of(Cat.BOOTS));
        add("soul_speed", "Soul Speed", 3, of(Cat.BOOTS));
        add("swift_sneaking", "Swift Sneaking", 3, of(Cat.LEGS));
        add("sharpness", "Sharpness", 5, melee);
        add("smite", "Smite", 5, plus(melee, Cat.MACE));
        add("bane_of_arthropods", "Bane of Arthropods", 5, plus(melee, Cat.MACE), "bane");
        add("knockback", "Knockback", 2, of(Cat.SWORD, Cat.SPEAR));
        add("fire_aspect", "Fire Aspect", 2, of(Cat.SWORD, Cat.SPEAR, Cat.MACE));
        add("looting", "Looting", 3, of(Cat.SWORD, Cat.SPEAR));
        add("sweeping_edge", "Sweeping Edge", 3, of(Cat.SWORD), "sweeping");
        add("lunge", "Lunge", 3, of(Cat.SPEAR));
        add("efficiency", "Efficiency", 5, plus(mining, Cat.SHEARS));
        add("silk_touch", "Silk Touch", 1, mining);
        add("fortune", "Fortune", 3, mining);
        add("power", "Power", 5, of(Cat.BOW));
        add("punch", "Punch", 2, of(Cat.BOW));
        add("flame", "Flame", 1, of(Cat.BOW));
        add("infinity", "Infinity", 1, of(Cat.BOW));
        add("multishot", "Multishot", 1, of(Cat.CROSSBOW));
        add("piercing", "Piercing", 4, of(Cat.CROSSBOW));
        add("quick_charge", "Quick Charge", 3, of(Cat.CROSSBOW));
        add("loyalty", "Loyalty", 3, of(Cat.TRIDENT));
        add("riptide", "Riptide", 3, of(Cat.TRIDENT));
        add("channeling", "Channeling", 1, of(Cat.TRIDENT));
        add("impaling", "Impaling", 5, of(Cat.TRIDENT));
        add("density", "Density", 5, of(Cat.MACE));
        add("breach", "Breach", 4, of(Cat.MACE));
        add("wind_burst", "Wind Burst", 3, of(Cat.MACE));
        add("luck_of_the_sea", "Luck of the Sea", 3, of(Cat.ROD));
        add("lure", "Lure", 3, of(Cat.ROD));

        excl("protection", "fire_protection", "blast_protection", "projectile_protection");
        excl("sharpness", "smite", "bane_of_arthropods", "density", "breach");
        excl("silk_touch", "fortune");
        excl("infinity", "mending");
        excl("loyalty", "riptide");
        excl("riptide", "channeling");
        excl("multishot", "piercing");
        excl("depth_strider", "frost_walker");
    }

    public static Cat category(Identifier id) {
        String p = id.getPath();
        if (p.endsWith("_helmet")) return Cat.HELMET;
        if (p.endsWith("_chestplate")) return Cat.CHEST;
        if (p.endsWith("_leggings")) return Cat.LEGS;
        if (p.endsWith("_boots")) return Cat.BOOTS;
        if (p.endsWith("_sword")) return Cat.SWORD;
        if (p.endsWith("_pickaxe")) return Cat.PICKAXE;
        if (p.endsWith("_shovel")) return Cat.SHOVEL;
        if (p.endsWith("_hoe")) return Cat.HOE;
        if (p.endsWith("_spear")) return Cat.SPEAR;
        if (p.endsWith("_axe")) return Cat.AXE;
        return switch (p) {
            case "bow" -> Cat.BOW;
            case "crossbow" -> Cat.CROSSBOW;
            case "trident" -> Cat.TRIDENT;
            case "mace" -> Cat.MACE;
            case "fishing_rod" -> Cat.ROD;
            case "elytra" -> Cat.ELYTRA;
            case "shield" -> Cat.SHIELD;
            case "shears" -> Cat.SHEARS;
            default -> Cat.OTHER;
        };
    }

    private static String cap(String s) {
        StringBuilder sb = new StringBuilder();
        for (String w : s.split(" ")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    private static Map<String, Ench> moddedMap() {
        Map<String, Ench> m = new HashMap<>();
        try {
            var w = MinecraftClient.getInstance().world;
            if (w == null) return m;
            for (Identifier id : w.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getIds()) {
                if (id.getNamespace().equals("minecraft")) continue;
                String spoken = TextUtil.norm(id.getPath().replace('_', ' '));
                m.put(spoken, new Ench(id.toString(), cap(spoken), 255, Set.of(), true));
            }
        } catch (Throwable ignored) {
        }
        return m;
    }

    private static int roman(String s) {
        return switch (s) {
            case "ii" -> 2;
            case "iii" -> 3;
            case "iv" -> 4;
            case "v" -> 5;
            default -> 0;
        };
    }

    public static String romanOf(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
    }

    /** Pulls enchantment mentions out of the token list. Each one is replaced by a marker token (\u0001 + index). */
    public static List<Req> extract(List<String> tokens) {
        List<Req> reqs = new ArrayList<>();
        List<String> out = new ArrayList<>();
        Map<String, Ench> modded = moddedMap();
        int i = 0;
        while (i < tokens.size()) {
            Ench found = null;
            int len = 0;
            for (int l = Math.min(4, tokens.size() - i); l >= 1 && found == null; l--) {
                String phrase = String.join(" ", tokens.subList(i, i + l));
                Ench e = SPOKEN.get(phrase);
                if (e == null) e = modded.get(phrase);
                if (e != null) {
                    found = e;
                    len = l;
                }
            }
            String tok = tokens.get(i);
            if (found == null && tok.length() >= 6 && !tok.matches(".*\\d.*")) {
                double best = 0;
                Ench be = null;
                for (Map.Entry<String, Ench> en : SPOKEN.entrySet()) {
                    if (en.getKey().contains(" ")) continue;
                    double s = TextUtil.sim(tok, en.getKey());
                    if (s > best) {
                        best = s;
                        be = en.getValue();
                    }
                }
                if (best >= 0.86) {
                    found = be;
                    len = 1;
                }
            }
            if (found == null) {
                out.add(tok);
                i++;
                continue;
            }
            int j = i + len;
            int level = 0;
            if (j < tokens.size() && tokens.get(j).equals("level")) j++;
            if (j < tokens.size()) {
                String nx = tokens.get(j);
                if (nx.matches("\\d{1,3}")) {
                    level = Integer.parseInt(nx);
                    j++;
                } else if (roman(nx) > 0) {
                    level = roman(nx);
                    j++;
                }
            }
            reqs.add(new Req(found, level));
            out.add("\u0001" + (reqs.size() - 1));
            i = j;
        }
        tokens.clear();
        tokens.addAll(out);
        return reqs;
    }

    /** A sensible "enchanted" loadout for an item category. */
    public static Map<String, Integer> defaults(Cat cat) {
        Map<String, Integer> m = new LinkedHashMap<>();
        switch (cat) {
            case HELMET -> { p(m, "protection", 4); p(m, "unbreaking", 3); p(m, "mending", 1); p(m, "respiration", 3); p(m, "aqua_affinity", 1); }
            case CHEST -> { p(m, "protection", 4); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case LEGS -> { p(m, "protection", 4); p(m, "unbreaking", 3); p(m, "mending", 1); p(m, "swift_sneaking", 3); }
            case BOOTS -> { p(m, "protection", 4); p(m, "unbreaking", 3); p(m, "mending", 1); p(m, "feather_falling", 4); p(m, "depth_strider", 3); }
            case SWORD -> { p(m, "sharpness", 5); p(m, "unbreaking", 3); p(m, "mending", 1); p(m, "looting", 3); p(m, "fire_aspect", 2); p(m, "sweeping_edge", 3); }
            case AXE -> { p(m, "sharpness", 5); p(m, "efficiency", 5); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case PICKAXE, SHOVEL, HOE -> { p(m, "efficiency", 5); p(m, "unbreaking", 3); p(m, "mending", 1); p(m, "fortune", 3); }
            case BOW -> { p(m, "power", 5); p(m, "punch", 2); p(m, "flame", 1); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case CROSSBOW -> { p(m, "quick_charge", 3); p(m, "multishot", 1); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case TRIDENT -> { p(m, "impaling", 5); p(m, "loyalty", 3); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case MACE -> { p(m, "density", 5); p(m, "fire_aspect", 2); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case SPEAR -> { p(m, "sharpness", 5); p(m, "lunge", 3); p(m, "looting", 3); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case ROD -> { p(m, "luck_of_the_sea", 3); p(m, "lure", 3); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case SHEARS -> { p(m, "efficiency", 5); p(m, "unbreaking", 3); p(m, "mending", 1); }
            case ELYTRA, SHIELD -> { p(m, "unbreaking", 3); p(m, "mending", 1); }
            default -> { }
        }
        return m;
    }

    private static void p(Map<String, Integer> m, String id, int lvl) {
        m.put("minecraft:" + id, lvl);
    }

    /** Returns a message if two of these enchantments can't be combined, else null. */
    public static String conflict(Collection<String> ids) {
        for (Set<String> g : EXCLUSIVE) {
            List<String> hit = new ArrayList<>();
            for (String id : ids) if (g.contains(id)) hit.add(id);
            if (hit.size() > 1) {
                return label(hit.get(0)) + " and " + label(hit.get(1)) + " can't be combined.";
            }
        }
        return null;
    }

    public static String label(String id) {
        Ench e = BY_ID.get(id);
        if (e != null) return e.label();
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return cap(path.replace('_', ' '));
    }
}
