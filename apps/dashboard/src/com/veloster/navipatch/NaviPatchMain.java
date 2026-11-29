package com.veloster.navipatch;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Collections;

/**
 * NaviPatcher in its own dalvikvm, started by NaviPatchService with heap options the app process cannot have: this
 * head unit's Dalvik keeps about 2 MB free after each collection (dalvik.vm.heapmaxfree unset), so with ~50 MB of
 * dexlib2 data live the app process collects every few allocations and the patch took 6-7 minutes on the car; with
 * -XX:HeapMaxFree it takes about a minute and a half. Writes the dex and its progress (0..100, one line) to files.
 *
 *   dalvikvm -Xms160m -Xmx256m -XX:HeapMinFree=32m -XX:HeapMaxFree=96m -cp <dashboard apk>
 *       com.veloster.navipatch.NaviPatchMain <odex> <framework dir> <bridge.dex> <out.dex> <progress file>
 */
public final class NaviPatchMain {
    private NaviPatchMain() {}

    public static void main(String[] a) throws IOException {
        if (a.length != 5) throw new IllegalArgumentException("odex frameworkDir bridge.dex out.dex progressFile");
        RandomAccessFile b = new RandomAccessFile(a[2], "r");
        byte[] bridge = new byte[(int) b.length()];
        try { b.readFully(bridge); } finally { b.close(); }
        final File progress = new File(a[4]);
        NaviPatcher.Result r = NaviPatcher.patch(new File(a[0]), Collections.singletonList(a[1]), bridge, new NaviPatcher.Log() {
            public void line(String s) { System.out.println(s); }
            public void progress(int p) { write(progress, (p + "\n").getBytes()); }
        });
        File out = new File(a[3]), part = new File(a[3] + ".part");
        write(part, r.dex);
        if (!part.renameTo(out)) throw new IOException("rename " + part);
        out.setReadable(true, false);
        System.out.println("VN_PATCH_OK " + r.dex.length);
    }

    static void write(File f, byte[] data) {
        try {
            FileOutputStream o = new FileOutputStream(f);
            try { o.write(data); } finally { o.close(); }
            f.setReadable(true, false);
        } catch (IOException ignored) {
            // progress is a convenience; the dex write is checked by the caller
        }
    }
}
