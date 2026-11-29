package com.veloster.navipatch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.Charset;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * V1 (JAR) signing in the shape Android 4.2's verifier accepts, as scripts/sign_apk_v1_legacy.py writes it: SHA1
 * digests in MANIFEST.MF and CERT.SF, and CERT.RSA a detached PKCS#7 SignedData with no signed attributes,
 * sha1 / rsaEncryption. Plain Java (java.security only): runs on the head unit and in host tests.
 */
public final class ApkV1Signer {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** One entry: data and its zip method (ZipEntry.STORED or DEFLATED). */
    public static final class Entry {
        final byte[] data;
        final int method;
        public Entry(byte[] data, int method) { this.data = data; this.method = method; }
    }

    private ApkV1Signer() {}

    /** Signs the entries (in order; any META-INF/ entries are dropped) into a new APK. */
    public static void sign(LinkedHashMap<String, Entry> entries, PrivateKey key, X509Certificate cert, OutputStream out)
            throws IOException, GeneralSecurityException {
        LinkedHashMap<String, Entry> payload = new LinkedHashMap<String, Entry>();
        for (Map.Entry<String, Entry> e : entries.entrySet()) if (!e.getKey().startsWith("META-INF/")) payload.put(e.getKey(), e.getValue());
        ByteArrayOutputStream mf = new ByteArrayOutputStream();
        mf.write("Manifest-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\n\r\n".getBytes(UTF8));
        LinkedHashMap<String, byte[]> sections = new LinkedHashMap<String, byte[]>();
        for (Map.Entry<String, Entry> e : payload.entrySet()) {
            ByteArrayOutputStream s = new ByteArrayOutputStream();
            s.write(wrap("Name: " + e.getKey()));
            s.write(("SHA1-Digest: " + b64sha1(e.getValue().data) + "\r\n\r\n").getBytes(UTF8));
            byte[] section = s.toByteArray();
            mf.write(section);
            sections.put(e.getKey(), section);
        }
        byte[] manifest = mf.toByteArray();
        ByteArrayOutputStream sf = new ByteArrayOutputStream();
        sf.write(("Signature-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\nSHA1-Digest-Manifest: " + b64sha1(manifest) + "\r\n\r\n").getBytes(UTF8));
        for (Map.Entry<String, byte[]> e : sections.entrySet()) {
            sf.write(wrap("Name: " + e.getKey()));
            sf.write(("SHA1-Digest: " + b64sha1(e.getValue()) + "\r\n\r\n").getBytes(UTF8));
        }
        byte[] signatureFile = sf.toByteArray();
        Signature rsa = Signature.getInstance("SHA1withRSA");
        rsa.initSign(key);
        rsa.update(signatureFile);
        byte[] block = pkcs7(cert, rsa.sign());

        ZipOutputStream zip = new ZipOutputStream(out);
        put(zip, "META-INF/MANIFEST.MF", manifest, ZipEntry.DEFLATED);
        put(zip, "META-INF/CERT.SF", signatureFile, ZipEntry.DEFLATED);
        put(zip, "META-INF/CERT.RSA", block, ZipEntry.DEFLATED);
        for (Map.Entry<String, Entry> e : payload.entrySet()) put(zip, e.getKey(), e.getValue().data, e.getValue().method);
        zip.finish();
    }

    private static void put(ZipOutputStream zip, String name, byte[] data, int method) throws IOException {
        ZipEntry z = new ZipEntry(name);
        z.setTime(315532800000L);   // 1980-01-01: the same bytes for the same input
        z.setMethod(method);
        if (method == ZipEntry.STORED) {
            CRC32 crc = new CRC32();
            crc.update(data);
            z.setSize(data.length);
            z.setCompressedSize(data.length);
            z.setCrc(crc.getValue());
        }
        zip.putNextEntry(z);
        zip.write(data);
        zip.closeEntry();
    }

    /** JAR manifest lines are at most 72 bytes; continuations start with a space. */
    static byte[] wrap(String line) {
        byte[] raw = line.getBytes(UTF8);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int at = Math.min(72, raw.length);
        o.write(raw, 0, at);
        o.write('\r'); o.write('\n');
        while (at < raw.length) {
            int n = Math.min(71, raw.length - at);
            o.write(' ');
            o.write(raw, at, n);
            o.write('\r'); o.write('\n');
            at += n;
        }
        return o.toByteArray();
    }

    static String b64sha1(byte[] data) throws IOException {
        try {
            return base64(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static final char[] B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    static String base64(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int n = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0);
            s.append(B64[n >> 18 & 63]).append(B64[n >> 12 & 63]);
            s.append(i + 1 < b.length ? B64[n >> 6 & 63] : '=').append(i + 2 < b.length ? B64[n & 63] : '=');
        }
        return s.toString();
    }

    // ---- PKCS#7 SignedData (DER) --------------------------------------------------------------------------------
    private static final byte[] OID_SIGNED_DATA = {0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x07, 0x02};
    private static final byte[] OID_DATA = {0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x07, 0x01};
    private static final byte[] OID_SHA1 = {0x2b, 0x0e, 0x03, 0x02, 0x1a};
    private static final byte[] OID_RSA = {0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01};

    static byte[] pkcs7(X509Certificate cert, byte[] signature) throws GeneralSecurityException {
        byte[] sha1 = seq(tlv(0x06, OID_SHA1), tlv(0x05, new byte[0]));
        byte[] rsa = seq(tlv(0x06, OID_RSA), tlv(0x05, new byte[0]));
        byte[] issuerSerial = seq(cert.getIssuerX500Principal().getEncoded(), integer(cert.getSerialNumber()));
        byte[] signerInfo = seq(integer(BigInteger.ONE), issuerSerial, sha1, rsa, tlv(0x04, signature));
        byte[] signedData = seq(integer(BigInteger.ONE), tlv(0x31, sha1), seq(tlv(0x06, OID_DATA)),
                tlv(0xa0, cert.getEncoded()), tlv(0x31, signerInfo));
        return seq(tlv(0x06, OID_SIGNED_DATA), tlv(0xa0, signedData));
    }

    private static byte[] integer(BigInteger v) { return tlv(0x02, v.toByteArray()); }

    private static byte[] seq(byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parts) o.write(p, 0, p.length);
        return tlv(0x30, o.toByteArray());
    }

    static byte[] tlv(int tag, byte[] value) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(tag);
        int n = value.length;
        if (n < 0x80) o.write(n);
        else if (n < 0x100) { o.write(0x81); o.write(n); }
        else if (n < 0x10000) { o.write(0x82); o.write(n >> 8); o.write(n); }
        else { o.write(0x83); o.write(n >> 16); o.write(n >> 8); o.write(n); }
        o.write(value, 0, n);
        return o.toByteArray();
    }
}
