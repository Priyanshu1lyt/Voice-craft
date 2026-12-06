package com.nebrionverse.voicecraftai;

import java.util.*;

/** Small text helpers: normalization, plurals, edit distance, phonetic keys. */
public final class TextUtil {
    private TextUtil() {}

    public static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replace("armour", "armor")
                .replaceAll("[^\\p{L}\\p{M}\\p{N}\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    public static String singular(String w) {
        if (w.length() > 3 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.length() > 4 && (w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes") || w.endsWith("sses")))
            return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is"))
            return w.substring(0, w.length() - 1);
        return w;
    }

    public static String singularPhrase(String s) {
        if (s.isEmpty()) return s;
        StringBuilder sb = new StringBuilder();
        for (String w : s.split(" ")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(singular(w));
        }
        return sb.toString();
    }

    public static Set<String> tokens(String s) {
        Set<String> out = new HashSet<>();
        if (s.isEmpty()) return out;
        Collections.addAll(out, s.split(" "));
        return out;
    }

    public static int lev(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + c);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    public static double sim(String a, String b) {
        if (a.isEmpty() && b.isEmpty()) return 1;
        int m = Math.max(a.length(), b.length());
        if (Math.abs(a.length() - b.length()) > m * 0.5) return 0;
        return 1.0 - (double) lev(a, b) / m;
    }

    private static String phonWord(String w) {
        w = w.replaceAll("[^a-z]", "");
        if (w.isEmpty()) return "";
        w = w.replace("ph", "f").replace("ck", "k").replace("gh", "").replace("kn", "n").replace("wr", "r")
                .replaceAll("c(?=[eiy])", "s").replace("c", "k").replace("q", "k").replace("x", "ks")
                .replace("z", "s").replace("v", "f");
        if (w.isEmpty()) return "";
        StringBuilder sb = new StringBuilder().append(w.charAt(0));
        for (int i = 1; i < w.length(); i++) {
            char c = w.charAt(i);
            if ("aeiouyhw".indexOf(c) >= 0) continue;
            if (sb.charAt(sb.length() - 1) == c) continue;
            sb.append(c);
        }
        return sb.toString();
    }

    /** Rough pronunciation key of an already normalized phrase. */
    public static String phonetic(String phrase) {
        StringBuilder sb = new StringBuilder();
        for (String w : phrase.split(" ")) {
            String p = phonWord(w);
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(p);
        }
        return sb.toString();
    }

    /** Score 0..1 of how well query q matches a normalized, singularized name. */
    public static double matchScore(String q, String name) {
        if (q.isEmpty() || name.isEmpty()) return 0;
        if (q.equals(name)) return 1.0;
        Set<String> qt = tokens(q), nt = tokens(name);
        if (nt.containsAll(qt)) return 0.80 + 0.15 * ((double) qt.size() / nt.size());
        double s = sim(q, name) * 0.9;
        if (s < 0.65) s = 0;
        if (phonetic(q).equals(phonetic(name))) s = Math.max(s, 0.78);
        return s;
    }
}
