package com.timapp.search;

import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** Giu nut noi tren man hinh chinh. */
public final class OverlayService extends Service implements DotButton.Host {
    private static final String EDIT = "edit", CHANNEL = "nut";
    private static OverlayService live;

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private DotButton button;
    private HomeWatcher watcher;
    private boolean home, editing, opening, registered;
    private static boolean covered;

    static void sync(Context c) {
        Intent i = new Intent(c, OverlayService.class);
        if (Prefs.on(c) && Settings.canDrawOverlays(c)) c.startForegroundService(i);
        else c.stopService(i);
    }

    static void startEdit(Context c) {
        if (Prefs.on(c) && Settings.canDrawOverlays(c))
            c.startForegroundService(new Intent(c, OverlayService.class).setAction(EDIT));
    }

    /** Nhom app, ngan ung dung... dang che man hinh chinh. */
    static void setCovered(boolean value) {
        if (covered == value) return;
        covered = value;
        if (live != null) live.show();
    }

    /** So cham vua doi: dat lai nut. */
    static void replace() {
        if (live == null || live.editing) return;
        live.place();
        live.wm.updateViewLayout(live.button, live.lp);
    }

    /** Man hinh tim vua dong: hien lai nut ngay, khong cho vong kiem tra ke tiep. */
    static void searchClosed() {
        if (live == null) return;
        live.opening = false;
        live.show();
        live.watcher.poke();
    }

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) watcher.stop();
            else if (Intent.ACTION_USER_PRESENT.equals(a) || !locked()) watcher.start();
        }
    };

    /** He thong bao ngay khi quyen Du lieu su dung duoc bat hoac tat, khong phai hoi lien tuc. */
    private final AppOpsManager.OnOpChangedListener access = (op, pkg) -> {
        if (getPackageName().equals(pkg)) getMainExecutor().execute(this::resume);
    };

    private void resume() {
        if (live == this && getSystemService(PowerManager.class).isInteractive() && !locked()) watcher.start();
    }

    private boolean locked() { return getSystemService(KeyguardManager.class).isKeyguardLocked(); }

    @Override public void onCreate() {
        super.onCreate();
        foreground();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        wm = getSystemService(WindowManager.class);
        button = new DotButton(this, this);
        button.setVisibility(View.GONE);
        int box = Math.round(44 * getResources().getDisplayMetrics().density);
        lp = new WindowManager.LayoutParams(box, box,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setFitInsetsTypes(0);
        lp.setTitle("TimApp");
        place();
        wm.addView(button, lp);

        watcher = new HomeWatcher(this, h -> {
            home = h;
            if (h) PagesService.recheck();
            if (!h) opening = false;
            show();
        });
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, f);
        getSystemService(AppOpsManager.class).startWatchingMode(
                AppOpsManager.OPSTR_GET_USAGE_STATS, getPackageName(), access);
        registered = true;
        live = this;
        AppRepo.get(this);   // Doc san danh sach app de mo man hinh tim la co ngay
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (button == null) return START_NOT_STICKY;
        place();
        wm.updateViewLayout(button, lp);
        if (i != null && EDIT.equals(i.getAction())) edit(true);
        resume();
        return START_STICKY;
    }

    private void foreground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Nút tìm ứng dụng",
                NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_search)
                .setContentTitle("Nút tìm ứng dụng đang bật")
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, SettingsActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    private Rect screenRect() { return wm.getMaximumWindowMetrics().getBounds(); }

    private void place() {
        Rect r = screenRect();
        float dp = getResources().getDisplayMetrics().density;
        int size = Fit.size(this);
        button.setIconSize(size);
        lp.width = lp.height = Math.round(Math.max(44, size + 24) * dp);   // Vung cham luon du lon
        lp.x = Math.round(Dots.x(this, r.width() / dp) * r.width() - lp.width / 2f);
        lp.y = Math.round(Prefs.y(this, r.height() / (float) r.width()) * r.height() - lp.height / 2f);
    }

    private void show() {
        int v = editing || (home && !opening && !covered) ? View.VISIBLE : View.GONE;
        if (button.getVisibility() != v) button.setVisibility(v);
    }

    @Override public void open() {
        opening = true;
        show();
        startActivity(new Intent(this, SearchActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        watcher.poke();
    }

    @Override public void outside() {
        watcher.poke();
        PagesService.recheck();
    }

    @Override public void edit(boolean on) {
        editing = on;
        button.setEditing(on);
        if (!on) {
            Rect r = screenRect();
            Prefs.of(this).edit()
                    .putFloat("x", (lp.x + lp.width / 2f) / r.width())
                    .putFloat("y", (lp.y + lp.height / 2f) / r.height())
                    .putFloat("w", r.width() / getResources().getDisplayMetrics().density)
                    .putInt("cal", Dots.count(this))
                    .apply();
        }
        show();
    }

    @Override public void moveBy(float dx, float dy) {
        Rect r = screenRect();
        lp.x = Math.max(0, Math.min(r.width() - lp.width, Math.round(lp.x + dx)));
        lp.y = Math.max(0, Math.min(r.height() - lp.height, Math.round(lp.y + dy)));
        wm.updateViewLayout(button, lp);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (button == null || editing) return;
        place();
        wm.updateViewLayout(button, lp);
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        if (registered) {
            unregisterReceiver(screen);
            getSystemService(AppOpsManager.class).stopWatchingMode(access);
        }
        if (watcher != null) watcher.quit();
        if (button != null) wm.removeView(button);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
