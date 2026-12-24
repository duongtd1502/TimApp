package com.timapp.search;

import android.content.Context;
import android.content.SharedPreferences;

/** Cho nut vua voi moi co man hinh. Tinh mot lan khi man hinh doi, khong chay lien tuc. */
final class Fit {
    static final int MIN = 12, MAX = 28;
    /** Be ngang (dp) cua dien thoai da dung de can chinh. */
    static final float REF = 360;

    private Fit() {}

    static boolean auto(Context c) {
        SharedPreferences p = Prefs.of(c);
        return p.getBoolean("fit", !p.contains("size"));   // Da tu chinh co thi giu nguyen lua chon do
    }

    static int size(Context c) {
        if (!auto(c)) return Prefs.size(c);
        return sizeFor(c.getApplicationContext().getResources().getConfiguration().smallestScreenWidthDp);
    }

    /** Tang theo can bac hai: may tinh bang lon gap doi thi nut lon hon khoang 1,4 lan, khong bi tho. */
    static int sizeFor(float widthDp) {
        int s = (int) Math.round(Prefs.DEF_SIZE * Math.sqrt(Math.max(1, widthDp) / REF));
        return Math.max(MIN, Math.min(MAX, s));
    }

    /**
     * Day cham nam o dau theo chieu cao, noi suy tu so do tren hai may that:
     * Win RT (dai/rong 2.2017) o 0.8434, Win RT 2 (2.1547) o 0.8493.
     */
    static float y(float aspect) {
        float a = Math.max(2.10f, Math.min(2.25f, aspect));
        return 0.8434f - 0.1255f * (a - 2.2017f);
    }

    /**
     * Day cham nam giua va cach nhau co dinh theo dp, nen giu nguyen khoang cach (dp) tu giua man hinh.
     * Nut dat xa giua (canh trai, phai) thi giu theo ti le.
     */
    static float x(float saved, float savedWidth, float widthDp) {
        float off = saved - 0.5f;
        return Math.abs(off) > 0.3f ? saved : 0.5f + off * savedWidth / widthDp;
    }
}
