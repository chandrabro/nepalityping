package com.nepalityper.app;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.*;

/** Offline Roman -> Nepali (Devanagari) transliteration with ranked suggestions. */
public class Transliterator {
    private static final String HAL = "्";

    private static final Map<String, Object[][]> CONS = new HashMap<>();
    private static final Map<String, Object[][]> VOW = new HashMap<>();
    private static final Map<String, String> OTHER = new HashMap<>();
    private static final List<String> KEYS = new ArrayList<>();

    private static void c(String k, Object... alts) {
        Object[][] a = new Object[alts.length / 2][];
        for (int i = 0; i < a.length; i++) a[i] = new Object[]{alts[i * 2], alts[i * 2 + 1]};
        CONS.put(k, a);
    }
    private static void v(String k, Object... alts) {
        Object[][] a = new Object[alts.length / 3][];
        for (int i = 0; i < a.length; i++) a[i] = new Object[]{alts[i * 3], alts[i * 3 + 1], alts[i * 3 + 2]};
        VOW.put(k, a);
    }

    static {
        c("ksh", "क्ष", 1.0); c("chh", "छ", 1.0); c("gy", "ज्ञ", 0.55, "ग्य", 0.45);
        c("kh", "ख", 1.0); c("gh", "घ", 1.0); c("ch", "च", 0.6, "छ", 0.4);
        c("jh", "झ", 1.0); c("th", "थ", 0.6, "ठ", 0.4); c("dh", "ध", 0.6, "ढ", 0.4);
        c("ph", "फ", 1.0); c("bh", "भ", 1.0); c("sh", "श", 0.6, "ष", 0.4);
        c("Th", "ठ", 1.0); c("Dh", "ढ", 1.0); c("Sh", "ष", 1.0);
        c("k", "क", 1.0); c("g", "ग", 1.0); c("c", "च", 0.6, "छ", 0.4); c("j", "ज", 1.0);
        c("t", "त", 0.55, "ट", 0.45); c("d", "द", 0.6, "ड", 0.4); c("n", "न", 0.9, "ण", 0.1);
        c("p", "प", 1.0); c("f", "फ", 1.0); c("b", "ब", 1.0); c("m", "म", 1.0); c("y", "य", 1.0);
        c("r", "र", 1.0); c("l", "ल", 1.0); c("w", "व", 1.0); c("v", "व", 1.0); c("s", "स", 1.0);
        c("h", "ह", 1.0); c("x", "छ", 0.55, "क्ष", 0.45); c("z", "ज", 1.0); c("q", "क", 1.0);
        c("T", "ट", 1.0); c("D", "ड", 1.0); c("N", "ण", 1.0);

        v("aa", "आ", "ा", 1.0); v("a", "अ", "", 0.78, "आ", "ा", 0.22);
        v("ii", "ई", "ी", 1.0); v("ee", "ई", "ी", 1.0); v("i", "इ", "ि", 0.65, "ई", "ी", 0.35);
        v("uu", "ऊ", "ू", 1.0); v("oo", "ऊ", "ू", 1.0); v("u", "उ", "ु", 0.7, "ऊ", "ू", 0.3);
        v("ai", "ऐ", "ै", 1.0); v("au", "औ", "ौ", 1.0); v("ou", "औ", "ौ", 1.0);
        v("e", "ए", "े", 1.0); v("o", "ओ", "ो", 1.0); v("Ri", "ऋ", "ृ", 1.0);

        OTHER.put("~", "ँ"); OTHER.put("*", "ं");
        KEYS.addAll(CONS.keySet()); KEYS.addAll(VOW.keySet()); KEYS.addAll(OTHER.keySet());
        Collections.sort(KEYS, (a, b) -> b.length() - a.length());
    }

    private static class Tok { char t; String k; Tok(char t, String k) { this.t = t; this.k = k; } }

    private static List<Tok> tokenize(String w) {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        StringBuilder sb = new StringBuilder(w);
        while (i < sb.length()) {
            String found = null;
            for (String key : KEYS) {
                if (sb.length() - i >= key.length() && sb.substring(i, i + key.length()).equals(key)) {
                    if (i == 0 && Character.isUpperCase(key.charAt(0))) continue;
                    found = key; break;
                }
            }
            if (found == null) {
                char ch = sb.charAt(i), lo = Character.toLowerCase(ch);
                if (lo != ch) { sb.setCharAt(i, lo); continue; }
                out.add(new Tok('X', String.valueOf(ch))); i++; continue;
            }
            out.add(new Tok(CONS.containsKey(found) ? 'C' : VOW.containsKey(found) ? 'V' : 'O', found));
            i += found.length();
        }
        return out;
    }

    private static class St {
        String s; double w; boolean pend, nasal;
        St(String s, double w, boolean pend, boolean nasal) { this.s = s; this.w = w; this.pend = pend; this.nasal = nasal; }
    }

    public static List<String> ruleCandidates(String word, int limit) {
        List<Tok> toks = tokenize(word);
        List<St> beam = new ArrayList<>();
        beam.add(new St("", 1, false, false));
        for (int ti = 0; ti < toks.size(); ti++) {
            Tok tk = toks.get(ti);
            boolean last = ti == toks.size() - 1;
            List<St> next = new ArrayList<>();
            for (St st : beam) {
                if (tk.t == 'C') {
                    boolean nas = tk.k.equals("n") || tk.k.equals("m");
                    for (Object[] alt : CONS.get(tk.k)) {
                        String d = (String) alt[0]; double aw = (Double) alt[1];
                        if (st.pend) {
                            next.add(new St(st.s + HAL + d, st.w * aw * 0.62, true, nas));
                            next.add(new St(st.s + d, st.w * aw * 0.38, true, nas));
                            if (st.nasal) next.add(new St(st.s.substring(0, st.s.length() - 1) + "ं" + d, st.w * aw * 0.4, true, false));
                        } else {
                            next.add(new St(st.s + d, st.w * aw, true, nas));
                        }
                    }
                } else if (tk.t == 'V') {
                    for (Object[] alt : VOW.get(tk.k)) {
                        double wt = (Double) alt[2];
                        if (last && tk.k.equals("i")) wt = alt[0].equals("ई") ? 0.6 : 0.4;
                        next.add(new St(st.s + (st.pend ? alt[1] : alt[0]), st.w * wt, false, false));
                    }
                } else if (tk.t == 'O') {
                    next.add(new St(st.s + OTHER.get(tk.k), st.w, false, false));
                } else {
                    next.add(new St(st.s + tk.k, st.w, false, false));
                }
            }
            Collections.sort(next, (a, b) -> Double.compare(b.w, a.w));
            beam = next.size() > 16 ? new ArrayList<>(next.subList(0, 16)) : next;
        }
        LinkedHashSet<String> res = new LinkedHashSet<>();
        for (St b : beam) res.add(b.s);
        List<String> out = new ArrayList<>(res);
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    // ---------------- dictionary ----------------
    private static final String[][] REPS = {{"chh", "c"}, {"ch", "c"}, {"ksh", "ks"}, {"sh", "s"}, {"w", "b"}, {"v", "b"},
            {"f", "ph"}, {"z", "j"}, {"q", "k"}, {"ee", "i"}, {"ii", "i"}, {"oo", "u"}, {"uu", "u"}, {"ou", "au"},
            {"~", ""}, {"*", "n"}};

    public static String normRoman(String s) {
        s = s.toLowerCase(Locale.ROOT);
        for (String[] r : REPS) s = s.replace(r[0], r[1]);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) if (i == 0 || s.charAt(i) != s.charAt(i - 1)) sb.append(s.charAt(i));
        s = sb.toString();
        if (s.length() > 1 && s.charAt(s.length() - 1) == 'a') s = s.substring(0, s.length() - 1);
        return s;
    }

    private static List<String> romanKeys(String s) {
        List<String> k = new ArrayList<>();
        if (s.toLowerCase(Locale.ROOT).indexOf('x') >= 0) {
            k.add(normRoman(s.replaceAll("[xX]", "ks")));
            k.add(normRoman(s.replaceAll("[xX]", "chh")));
        } else k.add(normRoman(s));
        return k;
    }

    private static final Map<Character, String> DC = new HashMap<>(), DV = new HashMap<>(), DM = new HashMap<>();
    static {
        String[] dc = {"क", "k", "ख", "kh", "ग", "g", "घ", "gh", "ङ", "ng", "च", "c", "छ", "c", "ज", "j", "झ", "jh", "ञ", "n",
                "ट", "t", "ठ", "th", "ड", "d", "ढ", "dh", "ण", "n", "त", "t", "थ", "th", "द", "d", "ध", "dh", "न", "n",
                "प", "p", "फ", "ph", "ब", "b", "भ", "bh", "म", "m", "य", "y", "र", "r", "ल", "l", "व", "v",
                "श", "s", "ष", "s", "स", "s", "ह", "h", "\u0001", "gy"};
        for (int i = 0; i < dc.length; i += 2) DC.put(dc[i].charAt(0), dc[i + 1]);
        String[] dv = {"अ", "a", "आ", "a", "इ", "i", "ई", "i", "उ", "u", "ऊ", "u", "ए", "e", "ऐ", "ai", "ओ", "o", "औ", "au", "ऋ", "ri"};
        for (int i = 0; i < dv.length; i += 2) DV.put(dv[i].charAt(0), dv[i + 1]);
        String[] dm = {"ा", "a", "ि", "i", "ी", "i", "ु", "u", "ू", "u", "े", "e", "ै", "ai", "ो", "o", "ौ", "au", "ृ", "ri"};
        for (int i = 0; i < dm.length; i += 2) DM.put(dm[i].charAt(0), dm[i + 1]);
    }

    public static List<String> devKeys(String word) {
        word = word.replace("ज्ञ", "\u0001");
        List<String[]> segs = new ArrayList<>(); // text, alt(or null), medial("1"/null)
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            Character nx = i + 1 < word.length() ? word.charAt(i + 1) : null;
            if (DC.containsKey(c)) {
                segs.add(new String[]{DC.get(c), null, null});
                boolean nxMatra = nx != null && DM.containsKey(nx);
                boolean nxHal = nx != null && nx == '्';
                if (!nxMatra && !nxHal) {
                    boolean medial = nx != null && DC.containsKey(nx) && nx != 'ह';
                    segs.add(new String[]{"a", null, medial ? "1" : null});
                }
            } else if (DV.containsKey(c)) segs.add(new String[]{DV.get(c), null, null});
            else if (DM.containsKey(c)) segs.add(new String[]{DM.get(c), null, null});
            else if (c == 'ं') segs.add(new String[]{"n", "", null});
            else if (c == 'ँ') segs.add(new String[]{"", "n", null});
        }
        List<Integer> med = new ArrayList<>();
        for (int i = 0; i < segs.size(); i++) if (segs.get(i)[2] != null) med.add(i);
        if (med.size() > 4) med = med.subList(0, 4);
        LinkedHashSet<String> keys = new LinkedHashSet<>();
        for (int mask = 0; mask < (1 << med.size()); mask++) {
            for (int nas = 0; nas < 2; nas++) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < segs.size(); i++) {
                    int mi = med.indexOf(i);
                    if (mi >= 0 && (mask & (1 << mi)) != 0) continue;
                    String[] sg = segs.get(i);
                    sb.append(nas == 1 && sg[1] != null ? sg[1] : sg[0]);
                }
                keys.add(normRoman(sb.toString()));
            }
        }
        return new ArrayList<>(keys);
    }

    private final Map<String, List<String>> dict = new HashMap<>();
    private final Set<String> dictSet = new HashSet<>();
    private final Map<String, String> learned = new HashMap<>();

    public void loadWords(InputStream in) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) addWord(line);
        } catch (Exception ignored) { }
    }

    public void addWord(String w) {
        w = w.trim();
        if (w.isEmpty()) return;
        int eq = w.indexOf('=');
        if (eq > 0) {
            String rk = normRoman(w.substring(0, eq));
            List<String> l = dict.get(rk);
            if (l == null) dict.put(rk, l = new ArrayList<>());
            l.add(0, w.substring(eq + 1));
            return;
        }
        if (!dictSet.add(w)) return;
        for (String k : devKeys(w)) {
            List<String> l = dict.get(k);
            if (l == null) dict.put(k, l = new ArrayList<>());
            l.add(w);
        }
    }

    private static final String[][] SUFFIX = {{"harulai", "हरूलाई"}, {"harule", "हरूले"}, {"haruko", "हरूको"}, {"haruma", "हरूमा"},
            {"haru", "हरू"}, {"samma", "सम्म"}, {"dekhi", "देखि"}, {"baata", "बाट"}, {"bata", "बाट"},
            {"sanga", "सँग"}, {"laai", "लाई"}, {"lai", "लाई"}, {"maa", "मा"}, {"ma", "मा"}, {"ko", "को"},
            {"ka", "का"}, {"ki", "की"}, {"le", "ले"}, {"lagi", "लागि"}};

    private List<String> dictLookup(String roman) {
        List<String> out = new ArrayList<>();
        for (String k : romanKeys(roman)) { List<String> l = dict.get(k); if (l != null) out.addAll(l); }
        return out;
    }

    public List<String> suggest(String roman, int limit) {
        LinkedHashSet<String> res = new LinkedHashSet<>();
        if (roman == null || roman.isEmpty()) return new ArrayList<>();
        String lo = roman.toLowerCase(Locale.ROOT);
        if (learned.containsKey(lo)) res.add(learned.get(lo));
        List<String> d = dictLookup(roman);
        for (int i = 0; i < Math.min(4, d.size()); i++) res.add(d.get(i));
        for (String[] sf : SUFFIX) {
            if (lo.length() > sf[0].length() + 1 && lo.endsWith(sf[0])) {
                String stem = roman.substring(0, roman.length() - sf[0].length());
                List<String> stems = new ArrayList<>();
                String ls = learned.get(stem.toLowerCase(Locale.ROOT));
                if (ls != null) stems.add(ls);
                stems.addAll(dictLookup(stem));
                for (int i = 0; i < Math.min(2, stems.size()); i++) res.add(stems.get(i) + sf[1]);
            }
        }
        res.addAll(ruleCandidates(roman, 8));
        List<String> out = new ArrayList<>(res);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public String best(String roman) {
        List<String> s = suggest(roman, 1);
        return s.isEmpty() ? roman : s.get(0);
    }

    public void learn(String roman, String dev) { learned.put(roman.toLowerCase(Locale.ROOT), dev); }
    public Map<String, String> getLearned() { return learned; }

    public static String digits(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) sb.append(ch >= '0' && ch <= '9' ? (char) ('०' + (ch - '0')) : ch);
        return sb.toString();
    }
}
