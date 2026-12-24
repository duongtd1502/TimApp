package com.timapp.search;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Nhan ket qua tu trinh cai dat cua he thong. */
public final class InstallReceiver extends BroadcastReceiver {
    @SuppressWarnings("deprecation")
    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            Ota.installerClosed(status == PackageInstaller.STATUS_FAILURE_ABORTED,
                    status == PackageInstaller.STATUS_FAILURE_STORAGE ? "Máy không đủ bộ nhớ" : "Không cài được bản mới");
        }
    }
}
