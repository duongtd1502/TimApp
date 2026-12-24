package com.timapp.search;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class SettingsActivity extends Activity {
    private LinearLayout box;
    private Switch on;
    private Button overlay, usage;
    private boolean binding;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int p = px(20);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, p);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return in;
        });
        setContentView(scroll);

        head("Cấp quyền");
        overlay = button("", v -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true));
        note("Để đặt kính lúp cạnh dãy chấm trang.");
        usage = button("", v -> open(Settings.ACTION_USAGE_ACCESS_SETTINGS, false));
        note("Để nút tự ẩn khi bạn mở app khác. Không cấp thì nút luôn hiện. App không có quyền mạng nên không gửi dữ liệu đi đâu.");

        head("Nút tìm");
        on = new Switch(this);
        on.setText("Bật nút trên màn hình chính");
        on.setTextSize(16);
        on.setMinHeight(px(52));
        on.setOnCheckedChangeListener((v, c) -> {
            if (binding) return;
            if (c && !Settings.canDrawOverlays(this)) {
                bind();
                Toast.makeText(this, "Hãy cấp quyền hiển thị trên ứng dụng khác trước", Toast.LENGTH_LONG).show();
                return;
            }
            Prefs.of(this).edit().putBoolean("on", c).apply();
            OverlayService.sync(this);
        });
        box.addView(on);

        TextView label = note("");
        SeekBar size = new SeekBar(this);
        size.setMax(16);
        size.setProgress(Prefs.size(this) - 12);
        label.setText("Cỡ kính lúp: " + Prefs.size(this));
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { label.setText("Cỡ kính lúp: " + (v + 12)); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                Prefs.of(SettingsActivity.this).edit().putInt("size", s.getProgress() + 12).apply();
                OverlayService.sync(SettingsActivity.this);
            }
        });
        box.addView(size);

        button("Chỉnh vị trí", v -> {
            if (!Prefs.on(this)) {
                Toast.makeText(this, "Hãy bật nút trước", Toast.LENGTH_SHORT).show();
                return;
            }
            OverlayService.startEdit(this);
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        note("Kéo kính lúp tới cạnh dãy chấm, chạm một lần để lưu. Nhấn giữ nút ở màn hình chính cũng chỉnh được.");
        button("Đưa về vị trí mặc định", v -> {
            Prefs.of(this).edit().remove("x").remove("y").apply();
            OverlayService.sync(this);
        });

        head("Khác");
        button("Mở thử màn hình tìm", v -> startActivity(new Intent(this, SearchActivity.class)));
        button("Cho phép chạy nền", v -> open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true));
        note("Nếu nút tự biến mất sau một thời gian, vào mục Pin và cho phép app tự khởi động, chạy nền.");
    }

    @Override protected void onResume() {
        super.onResume();
        bind();
        if (Prefs.on(this)) OverlayService.sync(this);
    }

    private void bind() {
        binding = true;
        overlay.setText((Settings.canDrawOverlays(this) ? "✓ " : "") + "Hiển thị trên ứng dụng khác");
        usage.setText((HomeWatcher.allowed(this) ? "✓ " : "") + "Truy cập dữ liệu sử dụng");
        on.setChecked(Prefs.on(this) && Settings.canDrawOverlays(this));
        binding = false;
    }

    private void open(String action, boolean own) {
        Intent i = new Intent(action);
        if (own) i.setData(Uri.fromParts("package", getPackageName(), null));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private int px(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void head(String s) {
        TextView t = note(s);
        t.setTextSize(20);
        t.setPadding(0, px(20), 0, px(8));
    }

    private TextView note(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setPadding(px(4), 0, px(4), px(10));
        box.addView(t);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        box.addView(b);
        return b;
    }
}
