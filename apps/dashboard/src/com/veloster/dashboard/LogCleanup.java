package com.veloster.dashboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.widget.Toast;
import com.veloster.i18n.UiText;
import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * After a dashboard update, the first time it is on screen: "불필요한 로그 발견, 삭제하시겠습니까?" when NaviRecord left any. The
 * answer holds until the next update; closing the box without an answer asks again next time.
 */
final class LogCleanup {
    private static final String KEY = "log_cleanup_asked";
    private final Activity activity;
    private AlertDialog box;

    LogCleanup(Activity a) { activity = a; }

    void resume() {
        new Thread("log-cleanup") { @Override public void run() {
            try {
                final File dir = new File(Environment.getExternalStorageDirectory(), "vndashboard");
                final SharedPreferences p = activity.getSharedPreferences("log_cleanup", 0);
                final long installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).lastUpdateTime;
                List<File> files = NaviRecord.logs(dir);
                if (!NaviRecord.ask(!files.isEmpty(), p.getLong(KEY, -1), installed)) return;
                final long bytes = NaviRecord.bytes(files);
                activity.runOnUiThread(new Runnable() { public void run() { show(dir, p, installed, bytes); } });
            } catch (PackageManager.NameNotFoundException ignored) {
            } catch (RuntimeException ignored) {
            }
        } }.start();
    }

    void pause() { if (box != null) { box.dismiss(); box = null; } }

    private void show(final File dir, final SharedPreferences p, final long installed, long bytes) {
        if (!DashboardActivity.resumed || activity.isFinishing() || box != null && box.isShowing()) return;
        box = new AlertDialog.Builder(activity)
            .setMessage(UiText.t("불필요한 로그 발견, 삭제하시겠습니까?") + String.format(Locale.US, " (%.1f MB)", bytes / 1048576.0))
            .setPositiveButton(UiText.t("삭제"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                p.edit().putLong(KEY, installed).apply();
                remove(dir);
            } })
            .setNegativeButton(UiText.t("취소"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                p.edit().putLong(KEY, installed).apply();
            } }).show();
    }

    private void remove(final File dir) {
        new Thread("log-delete") { @Override public void run() {
            final boolean ok = NaviRecord.delete(dir);
            activity.runOnUiThread(new Runnable() { public void run() {
                Toast.makeText(activity, UiText.t(ok ? "로그를 삭제했습니다" : "로그를 모두 삭제하지 못했습니다"), Toast.LENGTH_SHORT).show();
            } });
        } }.start();
    }
}
