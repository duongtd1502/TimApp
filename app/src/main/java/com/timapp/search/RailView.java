package com.timapp.search;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** Thanh chu cai ben phai: cham hoac truot de nhay toi nhom. */
@SuppressLint("ViewConstructor")
final class RailView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final IntConsumer pick;
    private final float dp;
    private String letters = "";
    private int last = -1;

    RailView(Context c, IntConsumer pick) {
        super(c);
        this.pick = pick;
        dp = getResources().getDisplayMetrics().density;
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setShadowLayer(2 * dp, 0, 0, 0x59000000);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setLetters(String s) {
        letters = s;
        invalidate();
    }

    private float step() {
        return letters.isEmpty() ? 0 : Math.min(28 * dp, getHeight() / (float) letters.length());
    }

    @Override protected void onDraw(Canvas c) {
        float h = step();
        if (h == 0) return;
        paint.setTextSize(Math.min(12 * dp, h * 0.8f));
        float base = (h - paint.ascent() - paint.descent()) / 2f;
        for (int i = 0; i < letters.length(); i++)
            c.drawText(letters, i, i + 1, getWidth() / 2f, i * h + base, paint);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { last = -1; return true; }
        float h = step();
        if (h == 0) return false;
        if (a == MotionEvent.ACTION_DOWN && e.getY() > h * letters.length()) return false;
        int i = Math.max(0, Math.min(letters.length() - 1, (int) (e.getY() / h)));
        if (i != last) {
            last = i;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            pick.accept(i);
        }
        return true;
    }
}
