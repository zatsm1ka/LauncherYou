package com.zatsm1ka.launcheryou;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Small calculator for the search field: + - * / % ( ) with the usual order. */
final class Calc {
    private final String s;
    private int i;

    private Calc(String s) { this.s = s; }

    /** @return the answer, or null when this is not something to count */
    static String count(String text) {
        String s = text.replace(" ", "").replace(',', '.').replace('×', '*').replace('x', '*').replace('х', '*').replace(':', '/').replace('÷', '/').replace('−', '-');
        if (s.length() < 3 || s.length() > 60 || !s.matches("[0-9.+\\-*/%()]+") || !s.matches(".*[0-9)%][+\\-*/%].*")) return null;
        try {
            Calc c = new Calc(s);
            BigDecimal v = c.sum(0);
            if (c.i < s.length()) return null;
            v = v.setScale(Math.min(8, Math.max(0, v.scale())), RoundingMode.HALF_UP);
            if (v.signum() == 0) return "0";
            String out = v.stripTrailingZeros().toPlainString();
            return out.length() > 24 ? null : out.replace('.', ',');
        } catch (RuntimeException e) {
            return null;
        }
    }

    private char next() { return i < s.length() ? s.charAt(i) : 0; }

    private BigDecimal sum(int depth) {
        BigDecimal v = product(depth);
        while (next() == '+' || next() == '-') {
            boolean plus = s.charAt(i++) == '+';
            BigDecimal b = product(depth);
            // 200+10% is ten percent of two hundred
            if (percent) b = v.multiply(b);
            percent = false;
            v = plus ? v.add(b) : v.subtract(b);
        }
        return v;
    }

    private boolean percent;

    private BigDecimal product(int depth) {
        percent = false;
        BigDecimal v = one(depth);
        boolean only = percent;
        while (next() == '*' || next() == '/') {
            boolean times = s.charAt(i++) == '*';
            BigDecimal b = one(depth);
            v = times ? v.multiply(b, MathContext.DECIMAL64) : v.divide(b, MathContext.DECIMAL64);
            only = false;
        }
        percent = only;
        return v;
    }

    private BigDecimal one(int depth) {
        if (depth > 20) throw new IllegalArgumentException();
        percent = false;
        if (next() == '-') {
            i++;
            return one(depth + 1).negate();
        }
        BigDecimal v;
        if (next() == '(') {
            i++;
            v = sum(depth + 1);
            percent = false;
            if (next() != ')') throw new IllegalArgumentException();
            i++;
        } else {
            int from = i;
            while (Character.isDigit(next()) || next() == '.') i++;
            v = new BigDecimal(s.substring(from, i));
        }
        if (next() == '%') {
            i++;
            percent = true;
            v = v.movePointLeft(2);
        }
        return v;
    }
}
