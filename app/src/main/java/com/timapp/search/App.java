package com.timapp.search;

import android.app.Application;
import android.content.res.Configuration;

public final class App extends Application {
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Giu bo dem icon khi chi vua dong man hinh tim; bo khi may that su thieu bo nho.
        boolean low = level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL;
        if (low || level >= TRIM_MEMORY_BACKGROUND) AppRepo.get(this).dropIcons();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        AppRepo.get(this).onConfiguration(c);
    }
}
