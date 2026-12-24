package com.timapp.search;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;

/**
 * Biet khi nao dang o man hinh chinh ma ton it pin nhat:
 * - Tat man hinh: dung hoan toan.
 * - O man hinh chinh: chi kiem tra ngay sau khi co cham, cong mot lan du phong moi 5 giay.
 * - Trong app khac: moi giay hoi he thong mot lan, tren luong nen.
 * Handler khong giu may thuc, khong dung wakelock hay alarm.
 */
final class HomeWatcher {
    interface Listener { void onHome(boolean home); }

    private static final long[] BURST = {120, 250, 500, 900};
    private static final long AT_HOME = 5000, AWAY = 1000;

    private final Context ctx;
    private final Listener listener;
    private final UsageStatsManager usage;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HandlerThread thread = new HandlerThread("home", Process.THREAD_PRIORITY_BACKGROUND);
    private final Handler bg;
    private final Runnable tick = this::tick;
    private final UsageEvents.Event event = new UsageEvents.Event();

    // Chi dung tren luong nen
    private String homePkg = "", front;
    private long lastQuery;
    private int burst = BURST.length;
    private boolean running;
    private Boolean reported;

    HomeWatcher(Context c, Listener l) {
        ctx = c;
        listener = l;
        usage = c.getSystemService(UsageStatsManager.class);
        thread.start();
        bg = new Handler(thread.getLooper());
    }

    static boolean allowed(Context c) {
        return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    static String homePackage(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        return r == null || r.activityInfo == null ? "" : r.activityInfo.packageName;
    }

    void start() {
        bg.post(() -> {
            bg.removeCallbacks(tick);
            running = allowed(ctx);
            if (!running) { report(false); return; }   // Chua cap quyen: khong biet dang o dau nen an nut
            homePkg = homePackage(ctx);
            front = null;
            burst = 0;
            tick();
        });
    }

    void stop() {
        bg.post(() -> { running = false; bg.removeCallbacks(tick); });
    }

    void quit() {
        bg.removeCallbacksAndMessages(null);
        thread.quitSafely();
    }

    /** Co kha nang vua doi man hinh: kiem tra day hon trong khoang 2 giay. */
    void poke() {
        bg.post(() -> {
            if (!running) return;
            burst = 0;
            bg.removeCallbacks(tick);
            bg.postDelayed(tick, BURST[0]);
        });
    }

    private void tick() {
        if (!running) return;
        query();
        boolean home = homePkg.equals(front);
        report(home);
        long wait = burst < BURST.length ? BURST[burst++] : home ? AT_HOME : AWAY;
        bg.removeCallbacks(tick);
        bg.postDelayed(tick, wait);
    }

    private void query() {
        long now = System.currentTimeMillis();
        if (front == null || lastQuery > now) {
            // Lan dau: tim app mo gan nhat, noi rong dan de khong doc thua
            for (long span : new long[]{60_000L, 3_600_000L, 86_400_000L}) {
                scan(now - span, now);
                if (front != null) break;
            }
        } else {
            scan(lastQuery - 1500, now);
        }
        lastQuery = now;
    }

    private void scan(long from, long to) {
        UsageEvents list = usage.queryEvents(from, to);
        if (list == null) return;
        while (list.getNextEvent(event)) {
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) front = event.getPackageName();
        }
    }

    private void report(boolean home) {
        if (reported != null && reported == home) return;
        reported = home;
        main.post(() -> listener.onHome(home));
    }
}
