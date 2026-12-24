package com.timapp.search;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;

/**
 * Tuy chon, mac dinh tat: doc so trang cua man hinh chinh de dich nut theo day cham.
 * Chi nhan su kien tu app man hinh chinh, khong doc app khac, khong luu noi dung.
 */
public final class PagesService extends AccessibilityService {
    private static PagesService live;
    private long lastLook;

    static boolean enabled(Context c) {
        ComponentName me = new ComponentName(c, PagesService.class);
        for (AccessibilityServiceInfo i : c.getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (me.equals(ComponentName.unflattenFromString(i.getId()))) return true;
        }
        return false;
    }

    static void turnOff() { if (live != null) live.disableSelf(); }

    @Override protected void onServiceConnected() {
        live = this;
        String home = HomeWatcher.homePackage(this);
        AccessibilityServiceInfo i = getServiceInfo();
        // Khong ro app man hinh chinh thi chi nghe chinh minh, tuyet doi khong nghe moi app
        i.packageNames = new String[]{home.isEmpty() || home.equals("android") ? getPackageName() : home};
        setServiceInfo(i);
        lastLook = 0;
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() {}

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        int n = 0;
        String how = "count";
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            AccessibilityNodeInfo from = e.getSource();
            if (from == null || !workspace(from)) return;   // Bo qua thu muc, ngan ung dung
            n = e.getItemCount();
            if (n < 2 && e.getMaxScrollX() > 0) {
                Rect r = new Rect();
                from.getBoundsInScreen(r);
                how = "width";
                if (r.width() > 0) n = Math.round(e.getMaxScrollX() / (float) r.width()) + 1;
            }
        }
        if (n < 1) {
            long now = SystemClock.uptimeMillis();
            if (lastLook != 0 && now - lastLook < 2000) return;
            lastLook = now;
            how = "tree";
            n = look(getRootInActiveWindow());
        }
        if (n >= 1 && n <= 20) Dots.detected(this, how, n);
    }

    private static String id(AccessibilityNodeInfo n) {
        String s = n.getViewIdResourceName();
        return s == null ? "" : s.substring(s.indexOf('/') + 1);
    }

    private static boolean workspace(AccessibilityNodeInfo n) { return id(n).equals("workspace"); }

    /** Tim cham trang trong cay giao dien, gioi han so nut de khong ton pin. */
    private static int look(AccessibilityNodeInfo root) {
        if (root == null) return 0;
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        for (int seen = 0; seen < 150 && !queue.isEmpty(); seen++) {
            AccessibilityNodeInfo n = queue.poll();
            String id = id(n);
            if (id.contains("indicator") || id.equals("workspace")) {
                int c = Dots.total(n.getContentDescription());
                if (c == 0) c = Dots.total(n.getText());
                if (c == 0 && id.contains("indicator") && n.getChildCount() > 1) c = n.getChildCount();
                if (c > 0) return c;
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo k = n.getChild(i);
                if (k != null) queue.add(k);
            }
        }
        return 0;
    }
}
