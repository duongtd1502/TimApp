package com.timapp.search;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Cong tac dang vien thuoc. Chi la hinh; ca hang cai dat moi la vung bam. */
final class ToggleView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int off;
    private boolean on;
    private float at;
    private ValueAnimator anim;

    ToggleView(Context c, int offColor) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        off = offColor;
        knob.setColor(0xFFFFFFFF);
        knob.setShadowLayer(2 * dp, 0, dp, 0x33000000);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setOn(boolean value, boolean animate) {
        if (on == value) return;
        on = value;
        if (anim != null) anim.cancel();
        if (!animate) { at = value ? 1 : 0; invalidate(); return; }
        anim = ValueAnimator.ofFloat(at, value ? 1 : 0).setDuration(180);
        anim.addUpdateListener(a -> { at = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Math.round(51 * dp), Math.round(31 * dp));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = h / 2;
        track.setColor(mix(off, Ui.GREEN, at));
        c.drawRoundRect(0, 0, w, h, r, r, track);
        c.drawCircle(r + (w - h) * at, r, r - 2 * dp, knob);
    }

    private static int mix(int a, int b, float t) {
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) {
            int x = (a >> s) & 0xff, y = (b >> s) & 0xff;
            out = out << 8 | Math.round(x + (y - x) * t);
        }
        return out;
    }
}
