package com.timapp.search;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Tuy chon, mac dinh tat. Doc bo cuc man hinh chinh de biet so trang va biet khi nao nhom app dang mo.
 * Chi nhan su kien tu app man hinh chinh nen khi dung app khac thi khong chay gi.
 */
public final class PagesService extends AccessibilityService {
    private static final int MAX_NODES = 400, LOG = 8;
    private static PagesService live;
    /** Nhat ky chan doan: chi co ten khung va vi tri, khong co chu tren man hinh. */
    private static final ArrayDeque<String> log = new ArrayDeque<>();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable scan = this::scan, late = this::scan;
    private String home = "";
    private boolean dockSeen;

    static boolean enabled(Context c) {
        ComponentName me = new ComponentName(c, PagesService.class);
        for (AccessibilityServiceInfo i : c.getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (me.equals(ComponentName.unflattenFromString(i.getId()))) return true;
        }
        return false;
    }

    static void turnOff() { if (live != null) live.disableSelf(); }

    /** Vua ve man hinh chinh hoac vua cham: xem lai bo cuc sau khi hoat anh chay. */
    static void recheck() { if (live != null) live.soon(); }

    static String report() { return String.join("\n\n", log); }

    @Override protected void onServiceConnected() {
        live = this;
        home = HomeWatcher.homePackage(this);
        AccessibilityServiceInfo i = getServiceInfo();
        // Khong ro app man hinh chinh thi chi nghe chinh minh, tuyet doi khong nghe moi app
        i.packageNames = new String[]{home.isEmpty() || home.equals("android") ? getPackageName() : home};
        setServiceInfo(i);
        soon();
    }

    @Override public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (live == this) {
            live = null;
            OverlayService.setCovered(false);
        }
        super.onDestroy();
    }

    @Override public void onInterrupt() {}

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) pages(e);
        soon();
    }

    /** Gop cac su kien don dap thanh hai lan xem: mot lan som de an nhanh, mot lan sau khi hoat anh xong. */
    private void soon() {
        if (!main.hasCallbacks(scan)) main.postDelayed(scan, 90);
        main.removeCallbacks(late);
        main.postDelayed(late, 450);
    }

    private void pages(AccessibilityEvent e) {
        AccessibilityNodeInfo from = e.getSource();
        if (from == null || !id(from).equals("workspace")) return;   // Bo qua nhom app, ngan ung dung
        if (e.getItemCount() > 1) {
            Dots.detected(this, "count", e.getItemCount());
        } else if (e.getMaxScrollX() > 0) {
            Rect r = new Rect();
            from.getBoundsInScreen(r);
            if (r.width() > 0) Dots.detected(this, "width", Math.round(e.getMaxScrollX() / (float) r.width()) + 1);
        }
    }

    private static String id(AccessibilityNodeInfo n) {
        String s = n.getViewIdResourceName();
        return s == null ? "" : s.substring(s.indexOf('/') + 1);
    }

    /**
     * Man hinh chinh dang bi che khi co o nhap chu (ten nhom, o tim),
     * hoac hang dock bien mat (truoc do da thay dock, hoac co khung nhom app lon).
     */
    private void scan() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !home.contentEquals(root.getPackageName() == null ? "" : root.getPackageName())) return;
        Rect all = new Rect(), r = new Rect();
        root.getBoundsInScreen(all);
        if (all.isEmpty() || all.width() > all.height()) return;
        boolean folder = false, edit = false;
        int dock = 0, pages = 0;
        Set<String> seenIds = new LinkedHashSet<>();
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        for (int seen = 0; seen < MAX_NODES && !queue.isEmpty(); seen++) {
            AccessibilityNodeInfo n = queue.poll();
            if (!n.isVisibleToUser()) continue;
            String id = id(n);
            n.getBoundsInScreen(r);
            if (!id.isEmpty() && seenIds.size() < 30) seenIds.add(id + r.toShortString());
            if (id.toLowerCase(java.util.Locale.ROOT).contains("folder")
                    && (long) r.width() * r.height() * 4 > (long) all.width() * all.height()) folder = true;
            if ("android.widget.EditText".contentEquals(n.getClassName() == null ? "" : n.getClassName())) edit = true;
            if ((n.isClickable() || n.isLongClickable()) && r.height() < all.height() * 0.15f
                    && r.centerY() > all.top + all.height() * 0.87f) dock++;
            if (pages == 0 && (id.contains("indicator") || id.equals("workspace"))) {
                pages = Dots.total(n.getContentDescription());
                if (pages == 0) pages = Dots.total(n.getText());
                if (pages == 0 && id.contains("indicator") && n.getChildCount() > 1) pages = n.getChildCount();
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo k = n.getChild(i);
                if (k != null) queue.add(k);
            }
        }
        if (dock > 0 && !edit) dockSeen = true;
        // Dock con do thi khong coi la mo nhom app: co may dat ten "folder" cho khung luon hien
        boolean covered = edit || (dock == 0 && (folder || dockSeen));
        note("covered=" + covered + " folder=" + folder + " edit=" + edit + " dock=" + dock
                + " pages=" + pages + " " + all.toShortString() + "\n" + String.join(" ", seenIds));
        OverlayService.setCovered(covered);
        // Nhom app cung co cham trang rieng, khong duoc tinh vao so trang
        if (!covered && pages >= 1 && pages <= 20) Dots.detected(this, "tree", pages);
    }

    private static void note(String s) {
        if (s.equals(log.peekLast())) return;
        log.add(s);
        if (log.size() > LOG) log.poll();
    }
}
