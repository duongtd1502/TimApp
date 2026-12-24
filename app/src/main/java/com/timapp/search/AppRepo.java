package com.timapp.search;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.util.LruCache;
import android.widget.ImageView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Danh sach ung dung giu san trong bo nho. Chi doc lai khi co app cai, go hoac cap nhat. */
final class AppRepo {
    interface Listener { void onApps(List<AppItem> apps); }

    private static AppRepo instance;

    static synchronized AppRepo get(Context c) {
        if (instance == null) instance = new AppRepo(c.getApplicationContext());
        return instance;
    }

    private final LauncherApps launcherApps;
    private final ComponentName self;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, "apps"));
    private final ExecutorService iconWork = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> icons = new LruCache<String, Bitmap>(12 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return Math.max(1, b.getByteCount() / 1024); }
    };
    private final int iconPx;
    private volatile List<AppItem> apps = Collections.emptyList();
    private Listener listener;
    private String locales;
    private final Runnable reload = this::load;

    private AppRepo(Context c) {
        launcherApps = c.getSystemService(LauncherApps.class);
        self = DockIcon.name(c);
        iconPx = Math.round(46 * c.getResources().getDisplayMetrics().density);
        locales = c.getResources().getConfiguration().getLocales().toLanguageTags();
        launcherApps.registerCallback(new LauncherApps.Callback() {
            @Override public void onPackageRemoved(String p, UserHandle u) { changed(p); }
            @Override public void onPackageAdded(String p, UserHandle u) { changed(p); }
            @Override public void onPackageChanged(String p, UserHandle u) { changed(p); }
            @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { changed(null); }
            @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { changed(null); }
        }, main);
        load();
    }

    /** Gop nhieu thay doi lien tiep (cap nhat hang loat) thanh mot lan doc. */
    private void changed(String pkg) {
        if (pkg != null) {
            for (String k : icons.snapshot().keySet()) if (k.startsWith(pkg + "/")) icons.remove(k);
        }
        main.removeCallbacks(reload);
        main.postDelayed(reload, 1500);
    }

    void onConfiguration(Configuration c) {
        String now = c.getLocales().toLanguageTags();
        if (!now.equals(locales)) { locales = now; changed(null); }
    }

    void dropIcons() { icons.evictAll(); }

    void setListener(Listener l) {
        listener = l;
        l.onApps(apps);
    }

    void clearListener(Listener l) { if (listener == l) listener = null; }

    private void load() {
        work.execute(() -> {
            List<AppItem> out = new ArrayList<>();
            for (UserHandle u : launcherApps.getProfiles()) {
                try {
                    for (LauncherActivityInfo i : launcherApps.getActivityList(null, u)) {
                        // Icon nay chi mo lai chinh man hinh tim
                        if (!self.equals(i.getComponentName())) out.add(new AppItem(i));
                    }
                } catch (RuntimeException ignored) {
                    // Ho so dang khoa (Khong gian rieng tu, ho so cong viec)
                }
            }
            Collator vi = Collator.getInstance(new Locale("vi"));
            out.sort((a, b) -> {
                int s = VnText.SECTIONS.indexOf(a.section) - VnText.SECTIONS.indexOf(b.section);
                return s != 0 ? s : vi.compare(a.label, b.label);
            });
            List<AppItem> done = Collections.unmodifiableList(out);
            main.post(() -> {
                apps = done;
                if (listener != null) listener.onApps(done);
            });
        });
    }

    void icon(AppItem item, ImageView into) {
        into.setTag(item.key);
        Bitmap hit = icons.get(item.key);
        into.setImageBitmap(hit);
        if (hit != null) return;
        iconWork.execute(() -> {
            // Vuot nhanh qua roi thi khong giai ma nua
            if (!item.key.equals(into.getTag())) return;
            Bitmap b = icons.get(item.key);
            if (b == null) {
                try {
                    Drawable d = item.info.getBadgedIcon(0);
                    b = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, iconPx, iconPx);
                    d.draw(new Canvas(b));
                    icons.put(item.key, b);
                } catch (RuntimeException e) {
                    return;
                }
            }
            Bitmap ready = b;
            main.post(() -> { if (item.key.equals(into.getTag())) into.setImageBitmap(ready); });
        });
    }
}
