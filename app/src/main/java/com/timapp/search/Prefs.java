package com.timapp.search;

import android.content.Context;
import android.content.SharedPreferences;

/** Vi tri luu theo ti le man hinh, nen dung duoc voi moi do phan giai. */
final class Prefs {
    /** Ngay sau cham trang cuoi, do tu anh man hinh voi 4 trang. */
    static final float DEF_X = 0.608f, DEF_Y = 0.843f;
    static final int DEF_SIZE = 16;

    private Prefs() {}

    static SharedPreferences of(Context c) { return c.getSharedPreferences("p", Context.MODE_PRIVATE); }
    static boolean on(Context c) { return of(c).getBoolean("on", false); }
    static float x(Context c) { return of(c).getFloat("x", DEF_X); }
    static float y(Context c) { return of(c).getFloat("y", DEF_Y); }
    static int size(Context c) { return of(c).getInt("size", DEF_SIZE); }
}
