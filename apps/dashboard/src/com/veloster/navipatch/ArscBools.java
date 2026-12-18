package com.veloster.navipatch;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sets named bool resources of a compiled resources.arsc to true, in place: every configuration's simple entry of type
 * "bool" whose key is one of the names. Nothing else moves, so the table stays byte for byte except those values.
 */
final class ArscBools {
    private static final int STRING_POOL = 0x0001, TABLE = 0x0002, PACKAGE = 0x0200, TYPE = 0x0201, UTF8 = 0x100, BOOLEAN = 0x12;

    private ArscBools() {}

    /** A copy with the named bools set to true; the count of values per name (each must be at least one). */
    static byte[] enable(byte[] arsc, String[] names, Map<String, Integer> counts) throws IOException {
        byte[] out = arsc.clone();
        Map<String, Integer> found = new LinkedHashMap<String, Integer>();
        for (String n : names) found.put(n, 0);
        try {
            if (u16(out, 0) != TABLE) throw new IOException("not a resource table");
            for (int at = u16(out, 2); at + 8 <= out.length; ) {
                int size = i32(out, at + 4);
                if (size < 8 || size > out.length - at) throw new IOException("broken resource table");
                if (u16(out, at) == PACKAGE) pkg(out, at, size, found);
                at += size;
            }
        } catch (IndexOutOfBoundsException e) {
            throw new IOException("broken resource table");
        }
        for (Map.Entry<String, Integer> e : found.entrySet()) if (e.getValue() == 0) throw new IOException("bool not found: " + e.getKey());
        if (counts != null) counts.putAll(found);
        return out;
    }

    private static void pkg(byte[] b, int pkg, int size, Map<String, Integer> found) throws IOException {
        int head = u16(b, pkg + 2);
        String[] types = strings(b, pkg + i32(b, pkg + 268)), keys = strings(b, pkg + i32(b, pkg + 276));
        int bool = -1;
        for (int i = 0; i < types.length; i++) if (types[i].equals("bool")) bool = i + 1;
        if (bool < 0) return;
        for (int at = pkg + head; at + 8 <= pkg + size; ) {
            int chunk = i32(b, at + 4);
            if (chunk < 8 || at + chunk > pkg + size) throw new IOException("broken package chunk");
            if (u16(b, at) == TYPE && (b[at + 8] & 0xff) == bool) {
                int count = i32(b, at + 12), start = at + i32(b, at + 16), offsets = at + u16(b, at + 2);
                for (int i = 0; i < count; i++) {
                    int off = i32(b, offsets + 4 * i);
                    if (off == -1) continue;
                    int e = start + off, flags = u16(b, e + 2), key = i32(b, e + 4);
                    if ((flags & 1) != 0 || key < 0 || key >= keys.length || !found.containsKey(keys[key])) continue;
                    int value = e + u16(b, e);   // Res_value after the entry header
                    if ((b[value + 3] & 0xff) != BOOLEAN) throw new IOException("not a bool value: " + keys[key]);
                    for (int k = 0; k < 4; k++) b[value + 4 + k] = (byte) 0xff;
                    found.put(keys[key], found.get(keys[key]) + 1);
                }
            }
            at += chunk;
        }
    }

    /** A ResStringPool's strings (UTF-8 or UTF-16). */
    static String[] strings(byte[] b, int pool) throws IOException {
        if (u16(b, pool) != STRING_POOL) throw new IOException("no string pool");
        int count = i32(b, pool + 8), flags = i32(b, pool + 16), data = pool + i32(b, pool + 20), offsets = pool + u16(b, pool + 2);
        String[] out = new String[count];
        for (int i = 0; i < count; i++) {
            int at = data + i32(b, offsets + 4 * i);
            if ((flags & UTF8) != 0) {
                at += (b[at] & 0x80) != 0 ? 2 : 1;   // characters
                int len = b[at] & 0xff;
                if ((len & 0x80) != 0) { len = (len & 0x7f) << 8 | b[at + 1] & 0xff; at += 2; } else at++;
                out[i] = new String(b, at, len, "UTF-8");
            } else {
                int len = u16(b, at);
                if ((len & 0x8000) != 0) { len = (len & 0x7fff) << 16 | u16(b, at + 2); at += 4; } else at += 2;
                char[] c = new char[len];
                for (int k = 0; k < len; k++) c[k] = (char) u16(b, at + 2 * k);
                out[i] = new String(c);
            }
        }
        return out;
    }

    private static int u16(byte[] b, int at) { return b[at] & 0xff | (b[at + 1] & 0xff) << 8; }
    private static int i32(byte[] b, int at) { return u16(b, at) | u16(b, at + 2) << 16; }
}
