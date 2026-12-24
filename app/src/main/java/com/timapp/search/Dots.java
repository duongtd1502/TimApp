package com.timapp.search;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * So cham trang va vi tri nut. Day cham can giua, nen them mot cham thi mep phai dich nua khoang cach.
 * "cal" la so cham luc nguoi dung dat vi tri; "base" la chenh lech giua so trang doc duoc va so cham.
 */
final class Dots {
    static final int MIN = 1, MAX = 12;
    /** Khoang cach hai cham theo be ngang man hinh, do tu anh chup may that. */
    private static final float STEP = 0.0376f;
    private static final Pattern PAGE = Pattern.compile("(\\d{1,2})\\D{1,12}(\\d{1,2})");

    private Dots() {}

    static int count(Context c) { return Prefs.of(c).getInt("dots", 4); }

    static float x(Context c) {
        SharedPreferences p = Prefs.of(c);
        return shift(Prefs.x(c), count(c) - p.getInt("cal", 4));
    }

    static float shift(float x, int extra) { return x + extra * STEP / 2; }

    /** Nguoi dung tu chinh: tin so nay, lan doc sau se lay lam moc moi. */
    static void set(Context c, int n) {
        Prefs.of(c).edit().putInt("dots", Math.max(MIN, Math.min(MAX, n))).apply();
        forget(c);
        OverlayService.replace();
    }

    /** Bo moc cu de lan doc sau lay lai theo so cham dang chon. */
    static void forget(Context c) {
        Prefs.of(c).edit().remove("base-count").remove("base-width").remove("base-tree").apply();
    }

    /** Moi cach doc co the lech nhau mot don vi (co hoac khong tinh trang phu) nen giu moc rieng. */
    static void detected(Context c, String how, int pages) {
        String base = "base-" + how;
        SharedPreferences p = Prefs.of(c);
        int now = count(c);
        if (!p.contains(base)) {
            p.edit().putInt(base, pages - now).apply();
            return;
        }
        int n = Math.max(MIN, Math.min(MAX, pages - p.getInt(base, 0)));
        if (n == now) return;
        p.edit().putInt("dots", n).apply();
        OverlayService.replace();
    }

    /** "Trang 2 / 4", "Page 2 of 4" -> 4. Khong khop thi 0. */
    static int total(CharSequence s) {
        if (s == null) return 0;
        Matcher m = PAGE.matcher(s);
        if (!m.find()) return 0;
        int at = Integer.parseInt(m.group(1)), all = Integer.parseInt(m.group(2));
        return at >= 1 && at <= all ? all : 0;
    }
}
