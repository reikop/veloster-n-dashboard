package com.veloster.navipatch;

import java.io.File;
import java.io.IOException;
import java.util.Collections;

/**
 * BluetoothPatcher in its own dalvikvm with roomy heap options, as NaviPatchMain (the framework odex files stay
 * loaded while the Bluetooth classes are deodexed). Writes the dex and its progress (0..100, one line) to files.
 *
 *   dalvikvm -Xms96m -Xmx192m -XX:HeapMinFree=16m -XX:HeapMaxFree=64m -cp <dashboard apk>
 *       com.veloster.navipatch.BluetoothPatchMain <odex or apk> <framework dir> <out.dex> <progress file>
 */
public final class BluetoothPatchMain {
    private BluetoothPatchMain() {}

    public static void main(String[] a) throws IOException {
        if (a.length != 4) throw new IllegalArgumentException("code frameworkDir out.dex progressFile");
        final File progress = new File(a[3]);
        NaviPatcher.Result r = BluetoothPatcher.patch(new File(a[0]), Collections.singletonList(a[1]), new NaviPatcher.Log() {
            public void line(String s) { System.out.println(s); }
            public void progress(int p) { NaviPatchMain.write(progress, (p + "\n").getBytes()); }
        });
        File out = new File(a[2]), part = new File(a[2] + ".part");
        NaviPatchMain.write(part, r.dex);
        if (!part.renameTo(out)) throw new IOException("rename " + part);
        out.setReadable(true, false);
        System.out.println("VN_PATCH_OK " + r.dex.length);
    }
}
