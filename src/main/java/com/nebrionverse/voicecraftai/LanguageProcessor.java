package com.nebrionverse.voicecraftai;

import java.util.*;

/** Cleans up recognized speech: punctuation, number words (English/Hindi/Hinglish), pronunciation fixes. */
public final class LanguageProcessor {
    private LanguageProcessor() {}

    private static final Map<String, Integer> UNITS = new HashMap<>();
    private static final Map<String, Integer> TENS = new HashMap<>();
    private static final Map<String, Integer> DIRECT = new HashMap<>();
    private static final Map<String, String> WORDS = new HashMap<>();
    private static final LinkedHashMap<String, String> FIX = new LinkedHashMap<>();

    static {
        String[] u = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
                "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
        for (int i = 0; i < u.length; i++) UNITS.put(u[i], i);
        String[] t = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        for (int i = 0; i < t.length; i++) TENS.put(t[i], (i + 2) * 10);
        TENS.put("fourty", 40);

        // Hinglish (Latin script). "do" is deliberately NOT a number (it is "give"/"set" filler).
        String[] hl = {"ek", "1", "teen", "3", "char", "4", "paanch", "5", "panch", "5", "chhe", "6", "saat", "7", "aath", "8",
                "nau", "9", "das", "10", "bees", "20", "tees", "30", "battis", "32", "chalis", "40", "pachas", "50",
                "chaunsath", "64", "sau", "100"};
        for (int i = 0; i < hl.length; i += 2) DIRECT.put(hl[i], Integer.parseInt(hl[i + 1]));
        // Hindi (Devanagari)
        String[] hd = {"एक", "1", "दो", "2", "तीन", "3", "चार", "4", "पांच", "5", "पाँच", "5", "छह", "6", "सात", "7", "आठ", "8", "नौ", "9", "दस", "10",
                "ग्यारह", "11", "बारह", "12", "तेरह", "13", "चौदह", "14", "पंद्रह", "15", "सोलह", "16", "सत्रह", "17",
                "अठारह", "18", "उन्नीस", "19", "बीस", "20", "तीस", "30", "बत्तीस", "32", "चालीस", "40", "पचास", "50",
                "साठ", "60", "चौंसठ", "64", "सत्तर", "70", "अस्सी", "80", "नब्बे", "90", "सौ", "100"};
        for (int i = 0; i < hd.length; i += 2) DIRECT.put(hd[i], Integer.parseInt(hd[i + 1]));

        String[][] w = {
                {"mujhe", "me"}, {"mujhko", "me"}, {"mera", "my"}, {"mere", "my"}, {"मुझे", "me"}, {"मुझको", "me"},
                {"मेरा", "my"}, {"मेरे", "my"}, {"dedo", "give"}, {"dijiye", "give"}, {"dena", "give"}, {"de", "give"},
                {"देदो", "give"}, {"दीजिए", "give"}, {"दे", "give"}, {"kardo", "set"}, {"karo", "set"}, {"kar", "set"}, {"badlo", "set"},
                {"करो", "set"}, {"करदो", "set"}, {"कर", "set"}, {"बदलो", "set"}, {"sabko", "everyone"}, {"sabhi", "everyone"},
                {"सबको", "everyone"}, {"सभी", "everyone"}, {"chahiye", "need"}, {"chahie", "need"}, {"चाहिए", "need"},
                {"din", "day"}, {"raat", "night"}, {"दिन", "day"}, {"रात", "night"}, {"baarish", "rain"}, {"barish", "rain"}, {"बारिश", "rain"},
                {"talwar", "sword"}, {"तलवार", "sword"}, {"डायमंड", "diamond"}, {"हीरा", "diamond"}, {"कवच", "armor"}, {"आयरन", "iron"},
                {"लोहे", "iron"}, {"नेदराइट", "netherite"}, {"सेब", "apple"}, {"एप्पल", "apple"}, {"ऐपल", "apple"},
                {"गोल्डन", "golden"}, {"सोने", "golden"}, {"क्रिएटिव", "creative"}, {"सर्वाइवल", "survival"},
                {"एडवेंचर", "adventure"}, {"स्पेक्टेटर", "spectator"}, {"गेममोड", "gamemode"}, {"मोड", "mode"},
                {"धनुष", "bow"}, {"तीर", "arrow"}, {"एमराल्ड", "emerald"}, {"पर्ल", "pearl"}, {"एंडर", "ender"},
                {"पिकैक्स", "pickaxe"}, {"प्रोटेक्शन", "protection"}, {"शार्पनेस", "sharpness"}, {"स्टैक", "stack"}
        };
        for (String[] p : w) WORDS.put(p[0], p[1]);

        String[][] f = {
                {" दे दो ", " give "}, {" कर दो ", " set "}, {" de do ", " give "}, {" kar do ", " set "},
                {" gapples ", " golden apple "}, {" gapple ", " golden apple "}, {" g apple ", " golden apple "},
                {" god apple ", " golden apple "}, {" gold apple ", " golden apple "}, {" notch apple ", " enchanted golden apple "},
                {" game mode ", " gamemode "}, {" pick axe ", " pickaxe "}, {" pick ax ", " pickaxe "}, {" pickax ", " pickaxe "},
                {" nether right ", " netherite "}, {" nether ite ", " netherite "}, {" nethrite ", " netherite "},
                {" dimond ", " diamond "}, {" diamon ", " diamond "}, {" under pearl ", " ender pearl "}, {" enter pearl ", " ender pearl "},
                {" ill extra ", " elytra "}, {" elitra ", " elytra "}, {" t n t ", " tnt "}, {" tell a port ", " teleport "},
                {" tele port ", " teleport "}, {" tp ", " teleport "}, {" xp ", " experience "}, {" exp ", " experience "},
                {" sharp ness ", " sharpness "}, {" un breaking ", " unbreaking "}, {" flint and steel ", " flint_and_steel "},
                {" gimme ", " give me "}, {" game rule ", " gamerule "}, {" spawn point ", " spawnpoint "},
                {" everybody ", " everyone "}, {" everyones ", " everyone "}, {" gold armor ", " golden armor "}, {" chain armor ", " chainmail armor "}
        };
        for (String[] p : f) FIX.put(p[0], p[1]);
    }

    private static boolean isEnglishNum(String w) {
        return UNITS.containsKey(w) || TENS.containsKey(w) || w.equals("hundred") || w.equals("thousand");
    }

    static List<String> convertNumbers(List<String> in) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < in.size()) {
            String t = in.get(i);
            if (DIRECT.containsKey(t)) {
                out.add(String.valueOf(DIRECT.get(t)));
                i++;
                continue;
            }
            if (isEnglishNum(t)) {
                long total = 0, cur = 0;
                boolean lastSmall = false;
                int j = i;
                while (j < in.size()) {
                    String w = in.get(j);
                    if (w.equals("and") && j > i && j + 1 < in.size() && isEnglishNum(in.get(j + 1))) {
                        j++;
                        continue;
                    }
                    if (!isEnglishNum(w)) break;
                    if (UNITS.containsKey(w)) {
                        if (lastSmall) break;
                        cur += UNITS.get(w);
                        lastSmall = true;
                    } else if (TENS.containsKey(w)) {
                        if (lastSmall) break;
                        cur += TENS.get(w);
                        lastSmall = false;
                    } else if (w.equals("hundred")) {
                        cur = (cur == 0 ? 1 : cur) * 100;
                        lastSmall = false;
                    } else {
                        total += (cur == 0 ? 1 : cur) * 1000;
                        cur = 0;
                        lastSmall = false;
                    }
                    j++;
                }
                if (j == i) { // safety: never loop forever
                    out.add(t);
                    i++;
                    continue;
                }
                out.add(String.valueOf(total + cur));
                i = j;
                continue;
            }
            out.add(t);
            i++;
        }
        return out;
    }

    private static List<String> signs(List<String> in) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            String t = in.get(i);
            if ((t.equals("minus") || t.equals("negative")) && i + 1 < in.size() && in.get(i + 1).matches("\\d+")) {
                out.add("-" + in.get(i + 1));
                i++;
            } else out.add(t);
        }
        return out;
    }

    /** Raw recognizer text -> canonical lowercase tokens separated by single spaces. */
    public static String normalize(String raw) {
        String s = " " + TextUtil.norm(raw) + " ";
        for (int pass = 0; pass < 2; pass++) {
            for (Map.Entry<String, String> e : FIX.entrySet()) s = s.replace(e.getKey(), e.getValue());
        }
        List<String> toks = new ArrayList<>();
        for (String w : s.trim().split("\\s+")) {
            if (w.isEmpty()) continue;
            toks.add(WORDS.getOrDefault(w, w));
        }
        toks = convertNumbers(toks);
        toks = signs(toks);
        return String.join(" ", toks);
    }

    public static List<String> tokens(String normalized) {
        List<String> out = new ArrayList<>();
        for (String w : normalized.split(" ")) if (!w.isEmpty()) out.add(w);
        return out;
    }
}
