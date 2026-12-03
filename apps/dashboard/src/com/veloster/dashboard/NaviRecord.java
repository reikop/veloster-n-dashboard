package com.veloster.dashboard;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The navigation records earlier versions wrote to vndashboard/ (navi-cluster.log, osd-hidden/). Nothing is written
 * there any more (NaviTrace goes to a connected PC); what is left is deleted only when the owner says so (LogCleanup).
 */
final class NaviRecord {
    static final String LOG = "navi-cluster.log", HIDDEN = "osd-hidden";

    /** Our own records, nothing else in the folder (settings and navigation backups are not logs). */
    static List<File> logs(File dir) {
        List<File> out = new ArrayList<File>();
        for (String n : new String[] {LOG, LOG + ".1"}) { File f = new File(dir, n); if (f.isFile()) out.add(f); }
        File[] images = new File(dir, HIDDEN).listFiles();
        if (images != null) for (File f : images) if (f.isFile() && f.getName().matches("\\d{4}-\\d{6}-\\d{3}\\.png")) out.add(f);
        return out;
    }

    static long bytes(List<File> files) { long n = 0; for (File f : files) n += f.length(); return n; }

    /** False when some could not be deleted. */
    static boolean delete(File dir) {
        for (File f : logs(dir)) f.delete();
        new File(dir, HIDDEN).delete();   // only when empty
        return logs(dir).isEmpty();
    }

    /** Ask once per installed update. */
    static boolean ask(boolean found, long asked, long installed) { return found && asked != installed; }
}
