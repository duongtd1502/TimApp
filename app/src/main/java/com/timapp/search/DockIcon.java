package com.timapp.search;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/**
 * Icon thu hai cua app, cham la mo thang man hinh tim. Android khong cho app tu dat icon vao dock,
 * nen bat len thi icon hien o man hinh chinh va nguoi dung keo vao dock. Khong can quyen, khong chay nen.
 */
final class DockIcon {
    private DockIcon() {}

    static ComponentName name(Context c) {
        return new ComponentName(c.getPackageName(), "com.timapp.search.SearchIcon");
    }

    static boolean on(Context c) {
        return c.getPackageManager().getComponentEnabledSetting(name(c))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static void set(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(name(c),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }
}
