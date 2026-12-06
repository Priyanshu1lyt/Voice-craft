package com.nebrionverse.voicecraftai;

import java.util.*;

/** Exact -> registry id -> display name -> partial -> fuzzy -> phonetic item search, with ambiguity detection. */
public final class ItemSearchEngine {
    private ItemSearchEngine() {}

    public record Match(ItemRegistryManager.Entry entry, double score, String kind) {}

    public record Resolution(List<Match> matches, boolean ambiguous) {}

    public static Resolution resolve(String phrase) {
        String q = TextUtil.singularPhrase(TextUtil.norm(phrase));
        List<Match> out = new ArrayList<>();
        if (q.isEmpty()) return new Resolution(out, false);
        String qPhon = TextUtil.phonetic(q);
        Set<String> qt = TextUtil.tokens(q);
        for (ItemRegistryManager.Entry e : ItemRegistryManager.all()) {
            double s = 0;
            String kind = "";
            String nsq = TextUtil.singular(e.id().getNamespace()) + " " + e.pathSing();
            if (q.equals(e.sing()) || q.equals(e.pathSing()) || q.equals(nsq)) {
                s = 1.0;
                kind = "exact";
            } else if (e.nameTok().containsAll(qt) || e.pathTok().containsAll(qt)) {
                Set<String> nt = e.nameTok().containsAll(qt) ? e.nameTok() : e.pathTok();
                s = 0.80 + 0.15 * ((double) qt.size() / nt.size());
                kind = "partial";
            } else {
                double sim = Math.max(TextUtil.sim(q, e.sing()), TextUtil.sim(q, e.pathSing())) * 0.9;
                if (sim >= 0.65) {
                    s = sim;
                    kind = "fuzzy";
                }
                if (!qPhon.isEmpty() && (qPhon.equals(e.phonName()) || qPhon.equals(e.phonPath())) && s < 0.78) {
                    s = 0.78;
                    kind = "phonetic";
                }
            }
            if (s >= 0.6) out.add(new Match(e, s, kind));
        }
        Comparator<Match> cmp = (a, b) -> {
            int c = Double.compare(b.score(), a.score());
            if (c != 0) return c;
            boolean av = a.entry().id().getNamespace().equals("minecraft");
            boolean bv = b.entry().id().getNamespace().equals("minecraft");
            return Boolean.compare(!av, !bv);
        };
        out.sort(cmp);
        if (out.size() > 8) out = new ArrayList<>(out.subList(0, 8));
        boolean amb = false;
        if (out.size() > 1) {
            Match a = out.get(0), b = out.get(1);
            amb = b.score() >= a.score() - 0.04;
            if (a.score() >= 1.0 && b.score() >= 1.0 && a.entry().id().getNamespace().equals("minecraft")
                    && !b.entry().id().getNamespace().equals("minecraft")) amb = false;
        }
        return new Resolution(out, amb);
    }
}
