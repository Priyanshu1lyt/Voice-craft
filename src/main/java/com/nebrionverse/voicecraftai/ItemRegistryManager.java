package com.nebrionverse.voicecraftai;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;

/** Cached index of every registered item (vanilla + modded), built from the live registry. */
public final class ItemRegistryManager {
    private ItemRegistryManager() {}

    public record Entry(Identifier id, String display, String sing, String pathSing, Set<String> nameTok,
                        Set<String> pathTok, String phonName, String phonPath) {}

    private static volatile List<Entry> cache;
    private static volatile Map<String, Entry> byId = Map.of();
    private static int cachedSize = -1;

    public static void invalidate() {
        cache = null;
    }

    public static synchronized List<Entry> all() {
        int size = Registries.ITEM.size();
        if (cache != null && size == cachedSize) return cache;
        List<Entry> out = new ArrayList<>(size);
        Map<String, Entry> map = new HashMap<>();
        for (Item item : Registries.ITEM) {
            Identifier id = Registries.ITEM.getId(item);
            if (id.getPath().equals("air")) continue;
            String display;
            try {
                display = item.getName().getString();
            } catch (Throwable t) {
                display = id.getPath();
            }
            String sing = TextUtil.singularPhrase(TextUtil.norm(display));
            String pathSing = TextUtil.singularPhrase(TextUtil.norm(id.getPath().replace('_', ' ')));
            Entry e = new Entry(id, display, sing, pathSing, TextUtil.tokens(sing), TextUtil.tokens(pathSing),
                    TextUtil.phonetic(sing), TextUtil.phonetic(pathSing));
            out.add(e);
            map.put(id.toString(), e);
        }
        cache = out;
        byId = map;
        cachedSize = size;
        return out;
    }

    public static Entry byId(String id) {
        all();
        return byId.get(id);
    }
}
