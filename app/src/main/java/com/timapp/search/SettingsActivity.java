package com.timapp.search;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public final class SettingsActivity extends Activity {
    private Ui ui;
    private PreviewView preview;
    private Ui.Row overlay, usage, on, update, auto, pages, fit, dock;
    private TextView updateNote, buttonNote, dotCount;
    private SeekBar sizeBar;
    private final Ota.Listener onOta = this::bindUpdate;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        getWindow().setDecorFitsSystemWindows(false);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.px(16), ui.px(20), ui.px(16), ui.px(32));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box);
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets i = in.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, 0);
            box.setPadding(ui.px(16), ui.px(20), ui.px(16), ui.px(32) + i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(ui.dark ? 0 : light, light);

        TextView title = ui.label(34, ui.text);
        title.setText("Tìm App");
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setAccessibilityHeading(true);
        title.setPadding(ui.px(4), 0, 0, ui.px(14));
        box.addView(title);

        // Hinh xem truoc va cac tuy chinh nut
        preview = new PreviewView(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(-1, ui.px(156)));
        on = ui.row(R.drawable.ic_search, Ui.BLUE, "Hiện nút tìm").asToggle(v -> toggle());
        Ui.Row move = ui.row(R.drawable.ic_move, Ui.ORANGE, "Chỉnh vị trí").chevron().tap(v -> move());
        pages = ui.row(R.drawable.ic_sync, Ui.PURPLE, "Tự nhận màn hình chính").asToggle(v -> pages());
        fit = ui.row(R.drawable.ic_layers, Ui.GREEN, "Tự chỉnh cỡ nút").asToggle(v -> {
            boolean next = !Fit.auto(this);
            // Tat tu dong thi giu nguyen co dang thay, khong nhay ve co cu
            Prefs.of(this).edit().putInt("size", Fit.size(this)).putBoolean("fit", next).apply();
            OverlayService.sync(this);
            bind();
        });
        LinearLayout first = ui.group(box, "", on.view, slider(), fit.view, move.view, stepper(), pages.view);
        first.addView(preview, 0);
        buttonNote = ui.foot(box, "");

        dock = ui.row(R.drawable.ic_search, Ui.BLUE, "Tạo icon tìm kiếm").asToggle(v -> {
            boolean next = !DockIcon.on(this);
            DockIcon.set(this, next);
            dock.on(next);
            if (next) toast("Icon Tìm kiếm sẽ hiện ở màn hình chính sau vài giây. Giữ icon rồi kéo vào dock");
        });
        ui.group(box, "Icon ở dock", dock.view);
        ui.foot(box, "Icon hiện ở màn hình chính, bạn giữ rồi kéo vào dock. Chạm là mở thẳng màn hình tìm. "
                + "Nếu chỉ dùng icon, hãy tắt Hiện nút tìm để app không chạy nền.");

        overlay = ui.row(R.drawable.ic_layers, Ui.PURPLE, "Hiển thị nổi").chevron()
                .tap(v -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true));
        usage = ui.row(R.drawable.ic_eye, Ui.TEAL, "Dữ liệu sử dụng").chevron()
                .tap(v -> open(Settings.ACTION_USAGE_ACCESS_SETTINGS, true));
        Ui.Row back = ui.row(R.drawable.ic_bolt, Ui.GREEN, "Cho phép chạy nền").chevron()
                .tap(v -> open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true));
        ui.group(box, "Quyền", overlay.view, usage.view, back.view);
        ui.foot(box, "Dữ liệu sử dụng cho biết khi nào bạn ở màn hình chính để hiện nút, xử lý ngay trên máy và không gửi đi đâu.");

        update = ui.row(R.drawable.ic_download, Ui.BLUE, "").tap(v -> updateTapped());
        auto = ui.row(R.drawable.ic_sync, Ui.GRAY, "Tự kiểm tra mỗi ngày").asToggle(v -> {
            boolean next = !Ota.auto(this);
            Prefs.of(this).edit().putBoolean("otaAuto", next).apply();
            auto.on(next);
        });
        ui.group(box, "Cập nhật", update.view, auto.view);
        updateNote = ui.foot(box, "");

        Ui.Row demo = ui.row(R.drawable.ic_grid, Ui.ORANGE, "Mở thử màn hình tìm").chevron()
                .tap(v -> startActivity(new Intent(this, SearchActivity.class)));
        Ui.Row reset = ui.row(R.drawable.ic_sync, Ui.GRAY, "Đưa nút về vị trí mặc định").tap(v -> {
            Prefs.of(this).edit().remove("x").remove("y").remove("cal").remove("w").apply();
            OverlayService.sync(this);
            bind();
            toast("Đã đưa về vị trí mặc định");
        });
        Ui.Row report = ui.row(R.drawable.ic_eye, Ui.TEAL, "Sao chép chẩn đoán").tap(v -> {
            String s = PagesService.report();
            if (s.isEmpty()) { toast("Chưa có gì. Hãy bật Tự nhận màn hình chính rồi mở thử một nhóm app"); return; }
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Tìm App", s));
            toast("Đã sao chép. Nội dung chỉ có tên khung và vị trí, không có chữ trên màn hình");
        });
        ui.group(box, "Khác", demo.view, reset.view, report.view);
    }

    @Override protected void onResume() {
        super.onResume();
        bind();
        if (Prefs.on(this)) OverlayService.sync(this);
        Ota.listen(onOta);
        Ota.resumed();
        Ota.maybeCheck(this);
        bindUpdate();
    }

    @Override protected void onPause() {
        Ota.unlisten(onOta);
        super.onPause();
    }

    private View slider() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.px(54));
        row.setPadding(ui.px(60), 0, ui.px(16), 0);
        TextView label = ui.label(17, ui.text);
        label.setText("Cỡ nút");
        row.addView(label);
        SeekBar bar = sizeBar = new SeekBar(this);
        bar.setMax(16);
        bar.setProgress(Fit.size(this) - 12);
        bar.setContentDescription("Cỡ nút tìm");
        bar.setProgressTintList(ColorStateList.valueOf(Ui.BLUE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(ui.line));
        GradientDrawable knob = new GradientDrawable();
        knob.setShape(GradientDrawable.OVAL);
        knob.setColor(0xFFFFFFFF);
        knob.setStroke(Math.max(1, ui.px(0.5f)), 0x33000000);
        knob.setSize(ui.px(26), ui.px(26));
        bar.setThumb(knob);
        bar.setSplitTrack(false);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { preview.show(v + 12, true, Dots.count(SettingsActivity.this)); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                Prefs.of(SettingsActivity.this).edit().putInt("size", s.getProgress() + 12)
                        .putBoolean("fit", false).apply();
                OverlayService.sync(SettingsActivity.this);
                bind();
            }
        });
        row.addView(bar, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        return row;
    }

    private View stepper() {
        Ui.Row r = ui.row(R.drawable.ic_grid, Ui.TEAL, "Số chấm trang");
        r.view.removeView(r.value);
        r.view.addView(step("−", "Bớt một chấm", -1));
        dotCount = ui.label(18, ui.text);
        dotCount.setGravity(Gravity.CENTER);
        r.view.addView(dotCount, new LinearLayout.LayoutParams(ui.px(34), -2));
        r.view.addView(step("+", "Thêm một chấm", 1));
        return r.view;
    }

    private View step(String sign, String about, int by) {
        TextView t = ui.label(22, ui.text);
        t.setText(sign);
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(about);
        t.setBackground(ui.round(12, ui.dark ? 0xFF38383C : 0xFFE9E9EE));
        t.setOnClickListener(v -> { Dots.set(this, Dots.count(this) + by); bind(); });
        t.setLayoutParams(new LinearLayout.LayoutParams(ui.px(46), ui.px(40)));
        return t;
    }

    private void pages() {
        if (PagesService.enabled(this)) {
            PagesService.turnOff();
            Dots.forget(this);
            pages.on(false);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Cần quyền Trợ năng")
                .setMessage("Android không cho app biết khi nào nhóm app đang mở và có bao nhiêu chấm trang, nên phải đọc qua quyền Trợ năng. "
                        + "Tìm App chỉ đọc màn hình chính, không đọc app khác.\n\n"
                        + "Nhiều app ngân hàng cảnh báo hoặc không chạy khi có app dùng quyền này. "
                        + "Nếu gặp, hãy tắt mục này; nút vẫn dùng được nhưng không ẩn khi mở nhóm app.\n\n"
                        + "Hãy đặt đúng số chấm hiện tại trước khi bật.")
                .setNegativeButton("Để sau", null)
                .setPositiveButton("Mở cài đặt", (d, w) -> {
                    Dots.forget(this);
                    open(Settings.ACTION_ACCESSIBILITY_SETTINGS, false);
                })
                .show();
    }

    private void toggle() {
        boolean next = !(Prefs.on(this) && Settings.canDrawOverlays(this));
        if (next && !Settings.canDrawOverlays(this)) {
            toast("Hãy bật quyền hiển thị nổi cho Tìm App trước");
            open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true);
            return;
        }
        Prefs.of(this).edit().putBoolean("on", next).apply();
        OverlayService.sync(this);
        bind();
        if (next && !HomeWatcher.allowed(this)) {
            toast("Hãy bật Dữ liệu sử dụng cho Tìm App để nút chỉ hiện ở màn hình chính");
            open(Settings.ACTION_USAGE_ACCESS_SETTINGS, true);
        }
    }

    private void move() {
        if (!Prefs.on(this) || !Settings.canDrawOverlays(this)) { toast("Hãy bật nút trước"); return; }
        OverlayService.startEdit(this);
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void bind() {
        boolean draw = Settings.canDrawOverlays(this), shown = Prefs.on(this) && draw;
        on.on(shown);
        boolean access = HomeWatcher.allowed(this), missing = shown && !access;
        preview.show(Fit.size(this), shown && access, Dots.count(this));
        dotCount.setText(String.valueOf(Dots.count(this)));
        pages.on(PagesService.enabled(this));
        fit.on(Fit.auto(this));
        dock.on(DockIcon.on(this));
        sizeBar.setProgress(Fit.size(this) - 12);
        granted(overlay, draw);
        granted(usage, access);
        buttonNote.setText(missing
                ? "Nút đang ẩn vì thiếu quyền. Hãy bật Dữ liệu sử dụng ở mục Quyền bên dưới."
                : "Nút chỉ hiện ở màn hình chính. Khi chỉnh vị trí, kéo kính lúp tới cạnh dãy chấm trang rồi chạm một lần để lưu. \n\nBật Tự nhận màn hình chính để nút ẩn khi mở nhóm app và tự dịch theo số chấm.");
        buttonNote.setTextColor(missing ? ui.link : ui.sub);
        auto.on(Ota.auto(this));
    }

    private void granted(Ui.Row r, boolean yes) {
        r.value.setText(yes ? "Đã bật" : "Cần bật");
        r.value.setTextColor(yes ? ui.sub : ui.link);
    }

    private void updateTapped() {
        if (Ota.busy()) return;
        if (Ota.state != Ota.State.AVAILABLE) { Ota.check(this, true); return; }
        if (!getPackageManager().canRequestPackageInstalls()) {
            toast("Hãy cho phép Tìm App cài ứng dụng, rồi quay lại bấm Cập nhật");
            open(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, true);
            return;
        }
        Ota.install(this);
    }

    private void bindUpdate() {
        String mine = "Phiên bản đang dùng: " + Ota.installed(this, 0).versionName + ".";
        String name = "Kiểm tra cập nhật", side = "", note = mine + " Chỉ kết nối GitHub để xem và tải bản mới.";
        switch (Ota.state) {
            case CHECKING: name = "Đang kiểm tra…"; break;
            case LATEST: side = "Mới nhất"; break;
            case AVAILABLE:
                name = "Cập nhật lên " + Ota.name();
                side = "Cài đặt";
                note = mine + (Ota.notes().isEmpty() ? "" : "\n\nCó gì mới:\n" + Ota.notes());
                break;
            case DOWNLOADING: name = "Đang tải bản mới…"; side = Ota.percent + "%"; break;
            case INSTALLING: name = "Đang cài đặt…"; break;
            case ERROR: side = "Thử lại"; note = Ota.error + ". " + mine; break;
            default: break;
        }
        update.title.setText(name);
        update.value.setText(side);
        boolean act = Ota.state == Ota.State.AVAILABLE || Ota.state == Ota.State.ERROR;
        update.value.setTextColor(act ? ui.link : ui.sub);
        updateNote.setText(note);
    }

    private void open(String action, boolean own) {
        Intent i = new Intent(action);
        if (own) i.setData(Uri.fromParts("package", getPackageName(), null));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            // Vai may khong mo thang trang cua tung app: mo danh sach chung
            if (own) open(action, false);
            else startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
