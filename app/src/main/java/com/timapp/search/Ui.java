package com.timapp.search;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Cac manh ghep giao dien cai dat: nhom bo goc, hang co icon mau, theo che do sang toi cua may. */
final class Ui {
    static final int GREEN = 0xFF34C759, BLUE = 0xFF2F7CF6, ORANGE = 0xFFF08A24, PURPLE = 0xFF7A5AF0,
            TEAL = 0xFF1E9BB0, GRAY = 0xFF85858B;

    final boolean dark;
    final int bg, card, text, sub, line, link;
    private final Activity a;
    private final float dp;

    Ui(Activity a) {
        this.a = a;
        dp = a.getResources().getDisplayMetrics().density;
        dark = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        bg = dark ? 0xFF000000 : 0xFFF2F2F7;
        card = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
        text = dark ? 0xFFFFFFFF : 0xFF111113;
        sub = dark ? 0xFF9A9AA1 : 0xFF66666B;
        line = dark ? 0xFF38383A : 0xFFDADADE;
        link = dark ? 0xFF5AA7FF : 0xFF0A62D6;
    }

    final class Row {
        final LinearLayout view = new LinearLayout(a);
        final TextView title = label(17, text), value = label(16, sub);
        private ToggleView toggle;

        Row(int icon, int color, String name) {
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setMinimumHeight(px(54));
            view.setPadding(px(16), px(6), px(16), px(6));
            if (icon != 0) {
                ImageView i = new ImageView(a);
                i.setImageResource(icon);
                i.setBackground(round(8, color));
                i.setPadding(px(5.5f), px(5.5f), px(5.5f), px(5.5f));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(30), px(30));
                p.setMarginEnd(px(14));
                view.addView(i, p);
            }
            title.setText(name);
            view.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginStart(px(10));
            view.addView(value, p);
        }

        Row tap(View.OnClickListener l) {
            view.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x33FFFFFF : 0x1F000000),
                    null, new ColorDrawable(Color.WHITE)));
            view.setOnClickListener(l);
            return this;
        }

        Row chevron() {
            TextView c = label(22, dark ? 0xFF6A6A70 : 0xFFB4B4BA);
            c.setText("›");
            c.setPadding(px(10), 0, 0, px(3));
            c.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(c);
            return this;
        }

        Row asToggle(View.OnClickListener l) {
            tap(l);
            value.setVisibility(View.GONE);
            toggle = new ToggleView(a, dark ? 0xFF48484C : 0xFFD8D8DC);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginStart(px(10));
            view.addView(toggle, p);
            view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo n) {
                    super.onInitializeAccessibilityNodeInfo(v, n);
                    n.setClassName(Switch.class.getName());
                }
            });
            return this;
        }

        void on(boolean value) {
            toggle.setOn(value, view.isLaidOut());
            view.setStateDescription(value ? "Đang bật" : "Đang tắt");
        }
    }

    Row row(int icon, int color, String name) { return new Row(icon, color, name); }

    /** Nhom bo goc, tu them duong ke mong giua cac hang. */
    LinearLayout group(LinearLayout into, String title, View... rows) {
        TextView head = label(14, sub);
        head.setText(title);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.setAccessibilityHeading(true);
        head.setPadding(px(16), px(26), px(16), px(8));
        if (!title.isEmpty()) into.addView(head);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(20, card));
        box.setClipToOutline(true);
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) {
                View v = new View(a);
                v.setBackgroundColor(line);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, px(0.5f)));
                p.setMarginStart(px(60));
                box.addView(v, p);
            }
            box.addView(rows[i]);
        }
        into.addView(box);
        return box;
    }

    TextView foot(LinearLayout into, String s) {
        TextView t = label(13.5f, sub);
        t.setText(s);
        t.setPadding(px(16), px(8), px(16), 0);
        into.addView(t);
        return t;
    }

    TextView label(float sp, int color) {
        TextView t = new TextView(a);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    GradientDrawable round(float r, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(r * dp);
        d.setColor(color);
        return d;
    }

    int px(float v) { return Math.round(v * dp); }
}
