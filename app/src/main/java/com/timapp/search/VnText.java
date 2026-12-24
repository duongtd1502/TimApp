package com.timapp.search;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Xu ly tieng Viet: bo dau de tim, lay chu cai dau de chia nhom. Khong phu thuoc Android. */
final class VnText {
    static final String SECTIONS = "AĂÂBCDĐEÊFGHIJKLMNOÔƠPQRSTUƯVWXYZ#";
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    /** Chi nam dau thanh, giu lai dau mu/moc cua Ă Â Ê Ô Ơ Ư. */
    private static final Pattern TONES = Pattern.compile("[\\u0300\\u0301\\u0303\\u0309\\u0323]");

    private VnText() {}

    static String fold(String s) {
        String d = Normalizer.normalize(s, Normalizer.Form.NFD);
        return MARKS.matcher(d).replaceAll("").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).trim();
    }

    static char section(String label) {
        String t = label.trim();
        if (t.isEmpty()) return '#';
        String head = t.substring(0, Math.min(4, t.length()));
        String n = Normalizer.normalize(
                TONES.matcher(Normalizer.normalize(head, Normalizer.Form.NFD)).replaceAll(""),
                Normalizer.Form.NFC).toUpperCase(new Locale("vi"));
        char c = n.charAt(0);
        if (SECTIONS.indexOf(c) >= 0) return c;
        String f = fold(head).toUpperCase(Locale.ROOT);
        return !f.isEmpty() && SECTIONS.indexOf(f.charAt(0)) >= 0 ? f.charAt(0) : '#';
    }

    /** Chu dau moi tu: "bo suu tap" -> "bst". */
    static String initials(String folded) {
        StringBuilder b = new StringBuilder();
        boolean start = true;
        for (int i = 0; i < folded.length(); i++) {
            char c = folded.charAt(i);
            boolean word = Character.isLetterOrDigit(c);
            if (word && start) b.append(c);
            start = !word;
        }
        return b.toString();
    }

    /** Diem cang nho cang khop; -1 la khong khop. q da qua fold(). */
    static int score(String folded, String initials, String q) {
        int at = folded.indexOf(q);
        if (at == 0) return 0;
        for (int i = at; i > 0; i = folded.indexOf(q, i + 1)) {
            if (!Character.isLetterOrDigit(folded.charAt(i - 1))) return 1;
        }
        if (q.length() > 1 && initials.startsWith(q)) return 2;
        return at > 0 ? 3 : -1;
    }
}
