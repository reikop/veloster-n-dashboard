package com.veloster.car3d;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The 내 차 screen's car mesh (assets/car3d/veloster_n.bin, written by scripts/car3d_model.py from the CC BY-NC-SA
 * "2022 Hyundai Veloster N" model by Ddiaz Design). Metres, +Z forward, +Y up, +X the car's left.
 * No Android: host-tested. Vertex and index data come back in direct buffers ready for glBufferData.
 */
public final class CarModel {
    public static final int VERSION = 3, STRIDE = 28;
    /** PLATE: the two number plates, UV 0..1 across each as seen from outside, for the app's plate picture (CarPlate). */
    public static final int BODY = 0, LAMP = 1, GLASS = 2, PLATE = 3;
    public static final int FIXED = 0, WHEEL = 1, CALLIPER = 2, HINGE = 3;
    public static final int FL = 0, FR = 1, RL = 2, RR = 3;
    /** Hinged parts (a HINGE chunk's corner): the one left door, the two right doors, bonnet, hatch, mirrors, and the engine
     *  bay (not hinged: drawn only while the bonnet is open). Same numbers as scripts/car3d_model.py and CarState. */
    public static final int DOOR_L = 0, DOOR_RF = 1, DOOR_RR = 2, BONNET = 3, HATCH = 4, MIRROR_L = 5, MIRROR_R = 6, ENGINE = 7, HINGES = 8;

    // In this export the steering assembly leads the first body buffer. Bind the range only
    // to this mesh so a new export cannot accidentally rotate part of the dashboard.
    private static final int STEERING_MESH = 0xc436952a, STEERING_VERTICES = 1527;

    /** One buffer pair: up to 65535 vertices (16-bit indices, GLES 2.0 core). */
    public static final class Chunk {
        public int program, motion, corner, vertices, indices;
        /** Leading indices for the steering wheel, hub and controls, in each detail level. */
        public int steeringIndices, motionSteeringIndices;
        /** Wheel / calliper pivot (the wheel centre) or hinge point; vertices are relative to it. */
        public float px, py, pz;
        public ByteBuffer vertexData, indexData;
        public ByteBuffer motionData;   // Optional indices into the same VBO. Null keeps this chunk at full detail.
    }

    /** Where a lamp group glows (for the halo sprites). */
    public static final class Spot {
        public int group;
        /** The hinged part the lamp sits on (it moves with it), or -1 on the body. */
        public int hinge = -1;
        /** Halo strength, 0..1 (the rear plate's small lamps are dimmer than the lamps of the same group). */
        public float gain = 1f;
        public float x, y, z, nx, ny, nz, radius;
    }

    public final Chunk[] chunks;
    public final Spot[] spots;
    public final int triangles;

    private final int checksum;

    private CarModel(Chunk[] chunks, Spot[] spots, int checksum) {
        this.checksum = checksum;
        this.chunks = chunks; this.spots = spots;
        if (checksum == STEERING_MESH) chunks[0].steeringIndices = 896 * 3;
        int t = 0; for (Chunk c : chunks) t += c.indices / 3;
        triangles = t;
    }

    public static CarModel read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 22);
        byte[] b = new byte[1 << 16];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        return parse(out.toByteArray());
    }

    public static CarModel parse(byte[] data) throws IOException {
        if (ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) throw new IOException("big-endian host");
        ByteBuffer in = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        try {
            if (in.get() != 'V' || in.get() != 'N' || in.get() != '3' || in.get() != 'D') throw new IOException("not a car mesh");
            if (in.getInt() != VERSION) throw new IOException("mesh version");
            int count = in.getInt();
            if (count <= 0 || count > 256) throw new IOException("chunk count " + count);
            Chunk[] chunks = new Chunk[count];
            for (int i = 0; i < count; i++) {
                Chunk c = new Chunk();
                c.program = in.get() & 255; c.motion = in.get() & 255; c.corner = in.get() & 255; in.get();
                c.px = in.getFloat(); c.py = in.getFloat(); c.pz = in.getFloat();
                c.vertices = in.getInt(); c.indices = in.getInt();
                if (c.program > PLATE || c.motion > HINGE || c.corner > (c.motion == HINGE ? ENGINE : RR) || c.vertices <= 0 || c.vertices > 65535
                    || c.indices <= 0 || c.indices % 3 != 0) throw new IOException("chunk " + i);
                c.vertexData = slice(data, in, c.vertices * STRIDE);
                c.indexData = slice(data, in, c.indices * 2);
                skip(in, (-c.indices * 2) & 3);
                ByteBuffer idx = c.indexData.duplicate().order(ByteOrder.LITTLE_ENDIAN);
                for (int k = 0; k < c.indices; k++) if ((idx.getShort(k * 2) & 0xffff) >= c.vertices) throw new IOException("index range");
                chunks[i] = c;
            }
            int n = in.getInt();
            if (n < 0 || n > 64) throw new IOException("spot count");
            Spot[] spots = new Spot[n];
            for (int i = 0; i < n; i++) {
                Spot s = new Spot();
                s.group = in.get() & 255; s.hinge = (in.get() & 255) - 1; int k = in.get() & 255; s.gain = k == 0 ? 1f : Math.min(1f, k / 100f); in.get();
                if (s.hinge >= HINGES) throw new IOException("spot hinge");
                s.x = in.getFloat(); s.y = in.getFloat(); s.z = in.getFloat();
                s.nx = in.getFloat(); s.ny = in.getFloat(); s.nz = in.getFloat(); s.radius = in.getFloat();
                spots[i] = s;
            }
            if (in.hasRemaining()) throw new IOException("trailing bytes");
            return new CarModel(chunks, spots, checksum(data, data.length));
        } catch (java.nio.BufferUnderflowException e) {
            throw new IOException("truncated car mesh");
        } catch (IndexOutOfBoundsException e) {
            throw new IOException("truncated car mesh");
        }
    }

    private static int checksum(byte[] data, int size) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(data, 0, size);
        return (int) crc.getValue();
    }

    /** Parse before publishing to GL. An absent, old or corrupt index file leaves the original mesh intact. */
    public int readMotion(InputStream source) throws IOException {
        byte[] data = new byte[triangles * 6 + chunks.length * 4 + 16];
        int size = 0;
        while (size < data.length) {
            int n = source.read(data, size, data.length - size);
            if (n < 0) break;
            size += n;
        }
        if (size < 16 || source.read() != -1) throw new IOException("Motion file length");
        ByteBuffer input = ByteBuffer.wrap(data, 0, size).order(ByteOrder.LITTLE_ENDIAN);
        if (input.getInt() != 0x314c4e56 || input.getInt() != checksum || input.getInt() != chunks.length
                || input.getInt(size - 4) != checksum(data, size - 4)) throw new IOException("Motion mesh mismatch");
        ByteBuffer[] buffers = new ByteBuffer[chunks.length];
        int total = 0, steering = 0;
        for (int i = 0; i < chunks.length; i++) {
            if (input.remaining() < 8) throw new IOException("Motion chunk missing");
            int n = input.getInt();
            if (n < 0 || n > chunks[i].indices || n % 3 != 0) throw new IOException("Motion triangle count");
            total += (n == 0 ? chunks[i].indices : n) / 3;
            if (n == 0) continue;
            ByteBuffer b = buffers[i] = slice(data, input, n * 2);
            boolean split = chunks[i].steeringIndices > 0;
            for (int j = 0; j < n; j++) {
                int vertex = b.getShort(j * 2) & 65535;
                if (vertex >= chunks[i].vertices) throw new IOException("Motion vertex index");
                if (split && vertex < STEERING_VERTICES) {
                    if (j != steering) throw new IOException("Motion steering order");
                    steering++;
                }
            }
            if (split && (steering == 0 || steering % 3 != 0)) throw new IOException("Motion steering range");
        }
        if (input.remaining() != 4) throw new IOException("Motion file tail");
        for (int i = 0; i < chunks.length; i++) chunks[i].motionData = buffers[i];
        chunks[0].motionSteeringIndices = steering;
        return total;
    }

    private static ByteBuffer slice(byte[] data, ByteBuffer in, int length) {
        if (length > in.remaining()) throw new java.nio.BufferUnderflowException();
        ByteBuffer out = ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder());
        out.put(data, in.position(), length);
        ((java.nio.Buffer) out).position(0);
        skip(in, length);
        return out;
    }

    /** Through Buffer: JDK 9+ ByteBuffer.position(int) returns ByteBuffer, which API 17 does not have. */
    private static void skip(ByteBuffer in, int n) {
        ((java.nio.Buffer) in).position(in.position() + n);
    }
}
