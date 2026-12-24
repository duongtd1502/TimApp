package com.timapp.search;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Kinh lup nho noi tiep day cham trang. Hinh tinh, khong co hoat anh nen khong ve lai. */
@SuppressLint("ViewConstructor")
final class DotButton extends View {
    interface Host {
        void open();
        void outside();
        void edit(boolean on);
        void moveBy(float dx, float dy);
    }

    private final Host host;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float dp, size, downX, downY, lastX, lastY;
    private boolean editing, dragged, fired;
    private final Runnable longPress = this::held;

    DotButton(Context c, Host host) {
        super(c);
        this.host = host;
        dp = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFFFFFFFF);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2 * dp);
        ring.setColor(0xFFF6C684);
        setContentDescription("Tìm ứng dụng");
        setOnClickListener(v -> host.open());
        setIconSize(Fit.size(c));
    }

    private void held() {
        fired = true;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        host.edit(true);
    }

    void setIconSize(int sizeDp) {
        dp = getResources().getDisplayMetrics().density;
        ring.setStrokeWidth(2 * dp);
        size = sizeDp * dp;
        line.setStrokeWidth(size * 0.1f);
        line.setShadowLayer(1.5f * dp, 0, 0, 0x99000000);
        invalidate();
    }

    void setEditing(boolean on) {
        if (editing == on) return;
        editing = on;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, u = size / 24f;
        c.drawCircle(cx - u, cy - u, 7 * u, line);
        c.drawLine(cx + 4 * u, cy + 4 * u, cx + 9 * u, cy + 9 * u, line);
        if (editing) c.drawCircle(cx, cy, Math.min(cx, cy) - 2 * dp, ring);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_OUTSIDE:
                host.outside();
                return true;
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getRawX();
                downY = lastY = e.getRawY();
                dragged = fired = false;
                if (!editing) postDelayed(longPress, 500);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float x = e.getRawX(), y = e.getRawY();
                if (!dragged && Math.hypot(x - downX, y - downY) > 8 * dp) {
                    dragged = true;
                    removeCallbacks(longPress);
                }
                if (editing) {
                    if (dragged) host.moveBy(x - lastX, y - lastY);
                } else if (!fired && downX - x > 24 * dp) {
                    fired = true;
                    host.open();
                }
                lastX = x;
                lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (!dragged && !fired) {
                    if (editing) host.edit(false); else performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                return true;
            default:
                return false;
        }
    }
}
