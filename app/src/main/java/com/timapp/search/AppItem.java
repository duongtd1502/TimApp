package com.timapp.search;

import android.content.pm.LauncherActivityInfo;

final class AppItem {
    final LauncherActivityInfo info;
    final String label, folded, initials, key;
    final char section;

    AppItem(LauncherActivityInfo info) {
        this.info = info;
        CharSequence l = info.getLabel();
        label = l == null || l.length() == 0 ? info.getComponentName().getPackageName() : l.toString();
        folded = VnText.fold(label);
        initials = VnText.initials(folded);
        section = VnText.section(label);
        key = info.getComponentName().flattenToShortString() + '@' + info.getUser().hashCode();
    }
}
