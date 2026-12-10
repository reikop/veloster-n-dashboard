package com.veloster.navipatch;

import java.io.IOException;

/**
 * The versionCode of a binary AndroidManifest.xml, read and replaced in place. Android 4.2 drops a system-app update at
 * every boot unless its versionCode is higher than the copy in /system (PackageManagerService.scanPackageLI).
 */
final class ManifestVersion {
    private static final int XML = 0x0003, RESOURCE_MAP = 0x0180, START_TAG = 0x0102, VERSION_CODE = 0x0101021b, TYPE_INT = 0x10;

    static int get(byte[] m) throws IOException { return i32(m, find(m)); }

    /** A copy with the new versionCode; everything else stays byte for byte. */
    static byte[] with(byte[] m, int code) throws IOException {
        byte[] out = m.clone();
        int at = find(m);
        for (int i = 0; i < 4; i++) out[at + i] = (byte) (code >> 8 * i);
        return out;
    }

    /** Where the value is: the first tag (manifest), the attribute whose name maps to the versionCode resource. */
    private static int find(byte[] m) throws IOException {
        try {
            if (u16(m, 0) != XML) throw new IOException("not a binary manifest");
            int map = -1, mapCount = 0;
            for (int at = u16(m, 2); at + 8 <= m.length; ) {
                int type = u16(m, at), head = u16(m, at + 2), size = i32(m, at + 4);
                if (size < 8 || size > m.length - at) break;
                if (type == RESOURCE_MAP) { map = at + head; mapCount = (size - head) / 4; }
                if (type == START_TAG) {
                    int attrs = at + head + u16(m, at + head + 8), each = u16(m, at + head + 10), count = u16(m, at + head + 12);
                    for (int i = 0; i < count; i++) {
                        int a = attrs + i * each, name = i32(m, a + 4);
                        if (name >= 0 && name < mapCount && i32(m, map + 4 * name) == VERSION_CODE && (m[a + 15] & 0xff) == TYPE_INT) return a + 16;
                    }
                    break;   // only the manifest tag carries it
                }
                at += size;
            }
        } catch (IndexOutOfBoundsException e) {
            throw new IOException("broken manifest");
        }
        throw new IOException("versionCode not found");
    }

    private static int u16(byte[] b, int at) { return b[at] & 0xff | (b[at + 1] & 0xff) << 8; }
    private static int i32(byte[] b, int at) { return u16(b, at) | u16(b, at + 2) << 16; }
}
