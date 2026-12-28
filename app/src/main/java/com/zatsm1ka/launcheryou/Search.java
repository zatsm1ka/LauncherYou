package com.zatsm1ka.launcheryou;

import java.util.Locale;

/** Finding an app by its name, also when the keyboard was left in the other language. */
final class Search {
    private static final String LATIN = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`", CYRILLIC = "йцукенгшщзхъфывапролджэячсмитьбюё";

    private Search() {}

    static String plain(String s) { return s.toLowerCase(Locale.ROOT).replace('ё', 'е').trim(); }

    static String swap(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            int a = LATIN.indexOf(c), r = CYRILLIC.indexOf(c);
            b.append(a >= 0 ? CYRILLIC.charAt(a) : r >= 0 ? LATIN.charAt(r) : c);
        }
        return b.toString().replace('ё', 'е');
    }

    /** 0 the name starts with it, 1 one of the words does, 2 it is somewhere inside, -1 no match. Both are plain. */
    static int rank(String name, String query) {
        if (query.isEmpty() || name.startsWith(query)) return 0;
        for (int i = name.indexOf(query); i > 0; i = name.indexOf(query, i + 1)) {
            if (!Character.isLetterOrDigit(name.charAt(i - 1))) return 1;
        }
        return name.contains(query) ? 2 : -1;
    }

    static int best(String name, String query) {
        int a = rank(name, query);
        if (a >= 0) return a;
        int b = rank(name, swap(query));
        return b < 0 ? -1 : b + 3;
    }
}
