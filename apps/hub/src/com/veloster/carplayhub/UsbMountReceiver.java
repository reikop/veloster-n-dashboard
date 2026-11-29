package com.veloster.carplayhub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.veloster.carplayhub.usb.UsbInstaller;
import java.io.File;

/**
 * A USB stick mounted: when it carries a vn-update bundle newer than the installed apps, open USB 업데이트 to offer it
 * (nothing installs without a tap there), once per bundle. A stick without the folder, or with an update already
 * installed or already offered, is left alone. If the head unit does not send this broadcast, 내 앱 → USB 업데이트 does the same by hand.
 *
 * A stick with an empty {@code vn-myapps} folder at its root opens My Apps: the way back when ☆ was taken back by the stock
 * long-press settings and no edge button or notification is on (the stock home lists neither app). Opening only; the owner
 * still taps any setting there.
 */
public final class UsbMountReceiver extends BroadcastReceiver {
    static final String OPEN_FOLDER = "vn-myapps";
    private static void openMyApps(Context context) {
        try {
            context.startActivity(new Intent(context, HubActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (RuntimeException e) {
            com.veloster.diagnostics.ErrorLog.record("usb_open_my_apps", e);
        }
    }
    @Override public void onReceive(final Context context, Intent intent) {
        Uri data = intent == null ? null : intent.getData();
        final String root = data == null ? null : data.getPath();
        if (root == null) return;
        if (!new File(root, "vn-update/manifest.txt").isFile()) {
            if (new File(root, OPEN_FOLDER).isDirectory()) openMyApps(context);
            return;
        }
        final PendingResult pending = goAsync();
        new Thread(new Runnable() { public void run() {
            try {
                UsbInstaller.Offer o = new UsbInstaller(context).find(root);
                if (o != null && UsbInstaller.firstOffer(context, o))
                    context.startActivity(new Intent(context, UsbUpdateActivity.class).putExtra(UsbUpdateActivity.EXTRA_ROOT, root)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                else if (new File(root, OPEN_FOLDER).isDirectory()) openMyApps(context);   // nothing offered: the folder still opens My Apps
            } catch (RuntimeException e) {
                com.veloster.diagnostics.ErrorLog.record("usb_update_mount", e);
            } finally { pending.finish(); }
        }}, "usb-update-mount").start();
    }
}
