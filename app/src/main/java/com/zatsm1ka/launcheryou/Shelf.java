package com.zatsm1ka.launcheryou;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** A folder on top of the app menu. One of a kind fills itself, also with apps that come later. */
final class Shelf {
    /** What it collects by itself, see Groups; -1 for nothing. */
    final int kind;
    /** Empty for the usual name of its kind. */
    String name;
    /** Put in and taken out by hand. */
    private final Set<String> in = new LinkedHashSet<>(), out = new LinkedHashSet<>();

    Shelf(int kind, String name) {
        this.kind = kind;
        this.name = name;
    }

    boolean has(String key, int group) { return in.contains(key) || kind >= 0 && group == kind && !out.contains(key); }

    void set(String key, int group, boolean on) {
        in.remove(key);
        out.remove(key);
        boolean own = kind >= 0 && group == kind;
        if (on && !own) in.add(key);
        if (!on && own) out.add(key);
    }

    String write() { return kind + "\t" + name.replaceAll("[\\t\\r\\n]", " ").trim() + "\t" + String.join(" ", in) + "\t" + String.join(" ", out); }

    static String write(List<Shelf> all) {
        StringBuilder b = new StringBuilder();
        for (Shelf s : all) b.append(s.write()).append('\n');
        return b.toString();
    }

    static List<Shelf> read(String text) {
        List<Shelf> all = new ArrayList<>();
        for (String line : text.split("\n")) {
            String[] f = line.split("\t", -1);
            if (f.length != 4 || !f[0].matches("-1|[0-9]") || Integer.parseInt(f[0]) >= Groups.COUNT) continue;
            Shelf s = new Shelf(Integer.parseInt(f[0]), f[1]);
            for (String k : f[2].split(" ")) if (!k.isEmpty()) s.in.add(k);
            for (String k : f[3].split(" ")) if (!k.isEmpty()) s.out.add(k);
            all.add(s);
        }
        return all;
    }
}
