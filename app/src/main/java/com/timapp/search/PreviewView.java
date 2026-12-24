package com.timapp.search;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Hinh thu nho chan man hinh chinh, cho thay co kinh lup canh day cham trang. */
final class PreviewView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private int size, dots = 4;
    private boolean on;

    PreviewView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFFFFFFFF);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void show(int sizeDp, boolean enabled, int count) {
        dots = count;
        size = sizeDp;
        on = enabled;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), mid = w / 2;
        p.setColor(0xFF2F4A63);
        c.drawRect(0, 0, w, h, p);
        p.setColor(0xFF3D6180);
        c.drawCircle(w * 0.16f, h * 1.05f, h * 0.95f, p);
        p.setColor(0xFFB9785A);
        c.drawCircle(w * 0.93f, h * 0.02f, h * 0.5f, p);

        float dockTop = h - 74 * dp, dockW = Math.min(w - 32 * dp, 330 * dp), left = mid - dockW / 2;
        p.setColor(0x40FFFFFF);
        c.drawRoundRect(left, dockTop, left + dockW, h - 14 * dp, 24 * dp, 24 * dp, p);
        float icon = 38 * dp, gap = (dockW - 5 * icon) / 6;
        p.setColor(0xD9FFFFFF);
        for (int i = 0; i < 5; i++) {
            float x = left + gap + i * (icon + gap);
            c.drawRoundRect(x, dockTop + 11 * dp, x + icon, dockTop + 11 * dp + icon, 11 * dp, 11 * dp, p);
        }

        float y = dockTop - 26 * dp;
        for (int i = 0; i < dots; i++) {
            boolean here = i == Math.min(1, dots - 1);
            p.setColor(here ? 0xFFFFFFFF : 0x80FFFFFF);
            c.drawCircle(mid + (i - (dots - 1) / 2f) * 15 * dp, y, (here ? 4 : 3.4f) * dp, p);
        }
        if (!on) return;
        float u = size * dp / 24, x = mid + ((dots - 1) * 7.5f + 23.5f) * dp;
        line.setStrokeWidth(size * dp * 0.1f);
        c.drawCircle(x - u, y - u, 7 * u, line);
        c.drawLine(x + 4 * u, y + 4 * u, x + 9 * u, y + 9 * u, line);
    }
}
