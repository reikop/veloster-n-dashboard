package com.veloster.dashboard;

import com.veloster.car3d.CarModel;
import com.veloster.car3d.CarFrameGate;
import com.veloster.car3d.CarScene;
import com.veloster.car3d.CarCamera;
import com.veloster.car3d.PlateText;
import com.veloster.car3d.CarState;
import com.veloster.neondrive.DriveSignals;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;

/** 내 차 (3D car): the shipped mesh parses and is laid out as the renderer expects; lamps / steering / roll logic. */
public class Car3DTest {
    static void check(boolean v, String message) { if (!v) throw new AssertionError(message); }

    /** Synthetic switch changes in otherwise stationary JSN frames. Bits 0..4 follow the model hinges. */
    private static byte[] openings(int mask) {
        byte[] packet = new byte[264];
        byte[] records = {(byte)255,11,(byte)142,1,(byte)139,(byte)199,1,0,(byte)199,2,0,
            9,8,3,0x40,(byte)0x81,0,0,0,0,0x10,
            10,8,0,0,0x11,2,1,0,(byte)0x80,0};
        if ((mask & 1) != 0) records[14] |= 1;
        if ((mask & 2) != 0) records[17] |= 8;
        if ((mask & 4) != 0) records[25] |= 0x80;
        if ((mask & 8) != 0) records[15] |= 2;
        if ((mask & 16) != 0) records[14] |= 0x10;
        System.arraycopy(records,0,packet,0,records.length);
        for (byte b : records) packet[263] ^= b;
        return packet;
    }

    private static void switches() {
        final DriveSignals data = new DriveSignals();
        HscanFrameDecoder frames = new HscanFrameDecoder(new HscanFrameDecoder.Sink() {
            public void record(int function, byte[] bytes, long at) { data.record(function,bytes,at); }
        });
        frames.setDriveActive(true);
        DriveSignals.Snapshot snap = new DriveSignals.Snapshot();
        for (int mask = 0; mask < 32; mask++) {
            byte[] packet = openings(mask);
            frames.accept(packet,0,24,1000);
            frames.accept(packet,24,240,1000);
            CarState body = new CarState();
            body.update(data.snapshot(1000,snap),0,1000);
            for (int i = 0; i < CarState.OPENINGS; i++)
                check(body.open[i] == ((mask >> i) & 1), "hinge " + i + " in " + mask);
            check(!snap.hazardSwitch && !snap.leftActive && !snap.rightActive && snap.parkBrake, "other switches unchanged");
        }
        CarState body = new CarState();
        body.update(data.snapshot(1100,snap),CarState.TEST_MIRRORS,1100);
        check(body.open[CarModel.MIRROR_R] == 1 && (body.liveOpen & CarState.TEST_MIRRORS) == 0,"mirror test stays separate");
        data.record(10,new byte[7],1500);
        data.record(9,new byte[8],2300);
        body.update(data.snapshot(2300,snap),CarState.TEST_DOOR_L,2300);
        check(body.liveOpen == CarState.TEST_DOOR_RR && body.open[CarModel.DOOR_L] == 1,"rear live plus driver preview");
        body.update(data.snapshot(2500,snap),0,2500);
        check(snap.live && body.liveOpen == 0 && body.animating(),"rear expires even with front data");
        data.record(10,new byte[]{0,0,(byte)128,0,0,0,0,0},3000);
        data.record(9,new byte[]{0,1,0,0,0,0,0,0},3000);
        data.record(10,new byte[]{0,0,0,1,0,0,0,0},3200);
        body.update(data.snapshot(3200,snap),0,3200);
        check(body.liveOpen == CarState.TEST_DOOR_L,"no phantom left rear door");
        data.record(9,new byte[]{0,0x32,6,0,0,0,0,0},3300);
        byte[] invalid = new byte[8]; java.util.Arrays.fill(invalid,(byte)255);
        data.record(9,invalid,3310); data.record(10,invalid,3310);
        for (long t=3300;t<=4300;t+=100) body.update(data.snapshot(t,snap),0,t);
        check(body.liveOpen == 0 && body.open[CarModel.DOOR_L] == 0,"unknown states and close animation");
        frames.accept(openings(31),0,264,4400);
        data.clear();
        body.update(data.snapshot(4401,snap),0,4401);
        check(!snap.live && !snap.rearRightOpen && !snap.hatchOpen && !snap.driverOpen && body.liveOpen == 0,"reused snapshot reset");
    }

    public static void main(String[] args) throws Exception {
        switches();
        CarFrameGate gate = new CarFrameGate();
        gate.surfaceCreated();
        check(!gate.ready() && gate.drawn(-1) < 0, "partial scene stays behind loader");
        int old = gate.drawn(CarScene.STUDIO);
        check(!gate.ready() && gate.drawn(CarScene.STUDIO) < 0, "drawing alone cannot advance the entry");
        gate.surfaceCreated();
        check(!gate.present(old) && !gate.ready(), "stale GL swap ignored");
        int ticket = gate.drawn(CarScene.STUDIO);
        check(gate.present(ticket) && gate.ready(), "first complete swap releases the HUD");
        check(!gate.present(ticket) && gate.drawn(CarScene.STUDIO) < 0, "no repeat on later frames");
        int sunset = gate.drawn(CarScene.SUNSET);
        check(gate.ready() && sunset > ticket, "keep the previous scene during a switch");
        int track = gate.drawn(CarScene.TRACK);
        check(!gate.present(sunset) && gate.present(track), "only the latest scene swap releases the indicator");
        check(gate.drawn(CarScene.TRACK) < 0 && !gate.present(track), "camera motion is not another scene");
        int reverse = gate.drawn(CarScene.STUDIO);
        check(gate.present(reverse), "return to the original scene");
        int late = gate.drawn(CarScene.NIGHT_ROAD);
        gate.surfaceCreated();
        check(!gate.ready() && !gate.present(late), "surface recreation needs a fresh buffer");
        check(gate.present(gate.drawn(CarScene.NIGHT_ROAD)), "same scene on a new surface completes");
        gate.paused();
        check(gate.ready() && gate.drawn(CarScene.NIGHT_ROAD) < 0, "brief pause retains presented scene");
        int pending = gate.drawn(CarScene.TRACK);
        gate.paused();
        check(!gate.present(pending) && gate.ready(), "pause discards only the unacknowledged swap");
        check(gate.present(gate.drawn(CarScene.TRACK)), "pending switch can finish on resume");
        gate.surfaceCreated();
        pending = gate.drawn(CarScene.STUDIO);
        gate.paused();
        check(!gate.present(pending) && gate.present(gate.drawn(CarScene.STUDIO)), "first frame retried on resume");
        check(CarScene.TRACK == 2 && CarScene.FILES[2].endsWith("bg_track.jpg"), "saved pit choice now opens the track");

        byte[] data = Files.readAllBytes(Paths.get(System.getProperty("vn.root", "."), "apps/dashboard/assets/car3d/veloster_n.bin"));
        CarModel m = CarModel.parse(data);
        check(m.triangles > 50000 && m.triangles < 125000, "triangle budget for the head unit: " + m.triangles);
        byte[] motion = Files.readAllBytes(Paths.get(System.getProperty("vn.root", "."), "apps/dashboard/assets/car3d/motion.idx"));
        int reduced = m.readMotion(new java.io.ByteArrayInputStream(motion));
        CarModel.Chunk body = m.chunks[0];
        check(body.motion == CarModel.FIXED && body.program == CarModel.BODY, "steering is in the body frame");
        check(body.steeringIndices == 896 * 3 && body.motionSteeringIndices == 537 * 3, "both steering ranges");
        for (ByteBuffer indices : new ByteBuffer[] {body.indexData, body.motionData}) {
            int split = indices == body.indexData ? body.steeringIndices : body.motionSteeringIndices;
            for (int j = 0; j < indices.capacity() / 2; j++) {
                int v = indices.getShort(2 * j) & 65535;
                check((j < split) == (v < 1527), "disjoint steering and stationary geometry");
                if (j >= split) continue;
                int at = v * CarModel.STRIDE;
                float x = body.vertexData.getFloat(at), y = body.vertexData.getFloat(at + 4), z = body.vertexData.getFloat(at + 8);
                check(x > .175f && x < .545f && y > .718f && y < 1.061f && z > .194f && z < .38f, "inside steering assembly");
            }
        }
        for (int i = 1; i < m.chunks.length; i++)
            check(m.chunks[i].steeringIndices == 0 && m.chunks[i].motionSteeringIndices == 0, "only the steering wheel rotates");
        check(reduced > 85000 && reduced < m.triangles * 0.82f, "motion budget");
        for (CarModel.Chunk chunk : m.chunks) {
            if (chunk.program == CarModel.GLASS || chunk.program == CarModel.PLATE
                    || chunk.motion == CarModel.WHEEL || chunk.motion == CarModel.CALLIPER)
                check(chunk.motionData == null, "glass, plates, wheels and callipers retain full detail");
            if (chunk.motionData != null && chunk.program == CarModel.BODY) {
                boolean[] used = new boolean[chunk.vertices];
                for (int k = 0; k < chunk.motionData.capacity(); k += 2) used[chunk.motionData.getShort(k) & 65535] = true;
                for (int k = 0; k < chunk.indices; k++) {
                    int vertex = chunk.indexData.getShort(2 * k) & 65535;
                    if (chunk.vertexData.getShort(vertex * CarModel.STRIDE + 18) == 8)
                        check(used[vertex], "paint vertex preserved " + vertex);
                }
            }
            if (chunk.motionData != null)
                check(chunk.motionData.isDirect() && chunk.motionData.remaining() % 6 == 0, "motion GL buffer");
        }
        motion[motion.length - 5] ^= 1;
        try {
            m.readMotion(new java.io.ByteArrayInputStream(motion));
            throw new AssertionError("bad motion indices accepted");
        } catch (java.io.IOException expected) { /* original data still available */ }
        System.out.println("3D detail triangles " + m.triangles + " / moving " + reduced);
        CarCamera tour = new CarCamera();
        check(!tour.update(false, 95, 0, 0) && !tour.update(true, 0, 0, 500), "manual and stationary");
        check(tour.update(true, 5, 0, 1000), "moving");
        for (int i = 0; i < CarCamera.LABELS.length; i++) {
            for (int time = CarCamera.CUTS[i]; time < CarCamera.CUTS[i+1]; time += 33) {
                check(tour.update(true, 45, Float.NaN, 1000 + time) && tour.shot == i, "shot timing");
                for (float f : tour.pose) check(!Float.isNaN(f) && !Float.isInfinite(f), "finite camera transform");
                float[] p = tour.pose;
                check(Math.hypot(p[0] - p[3], p[2] - p[5]) > .4 && p[1] > .1f, "valid camera above road");
                if (i == CarCamera.WHEEL) check(p[0] > 2 && p[1] < .6f, "low angle clear of wheel");
                if (i == CarCamera.DRIVER) check(p[0] > 0 && p[0] < .65f && p[5] > p[2], "forward left seat");
            }
        }
        check(tour.update(true, 2, 1, 34600) && tour.shot == 0, "wrap and moving deadband");
        check(!tour.update(true, 0, 0, 35100) && tour.shot < 0, "stopped");
        check(!tour.update(true, 2, 0, 35200) && tour.update(true, 30, .2f, 36000), "resume after stop");
        check(!tour.update(true, Float.NaN, 0, 37000), "missing speed stops camera");
        int[] wheels = new int[4], callipers = new int[4]; boolean lamp = false, glass = false;
        float minY = 9, maxY = -9, minZ = 9, maxZ = -9, minX = 9, maxX = -9;
        int[] groups = new int[CarState.GROUPS];
        int[] hinged = new int[CarModel.HINGES]; float[] hx = new float[CarModel.HINGES], hy = new float[CarModel.HINGES], hz = new float[CarModel.HINGES];
        for (CarModel.Chunk c : m.chunks) {
            if (c.motion == CarModel.WHEEL) wheels[c.corner]++;
            if (c.motion == CarModel.CALLIPER) callipers[c.corner]++;
            lamp |= c.program == CarModel.LAMP; glass |= c.program == CarModel.GLASS;
            ByteBuffer v = c.vertexData.duplicate().order(ByteOrder.nativeOrder());
            for (int i = 0; i < c.vertices; i++) {
                float x = v.getFloat(i * CarModel.STRIDE) + c.px, y = v.getFloat(i * CarModel.STRIDE + 4) + c.py, z = v.getFloat(i * CarModel.STRIDE + 8) + c.pz;
                minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                int g = v.getShort(i * CarModel.STRIDE + 18) & 0xffff;
                check(g < CarState.GROUPS, "lamp group in range");
                if (c.program == CarModel.LAMP || g == 8) groups[g]++;
            }
            if (c.motion == CarModel.HINGE) { hinged[c.corner]++; hx[c.corner] = c.px; hy[c.corner] = c.py; hz[c.corner] = c.pz; }
            if (c.motion == CarModel.WHEEL || c.motion == CarModel.CALLIPER) {
                check(c.py > 0.3f && c.py < 0.35f, "wheel pivot at the axle height (tyre radius)");
                check((c.corner == CarModel.FL || c.corner == CarModel.RL) == (c.px > 0), "left corners on +X");
                check((c.corner <= CarModel.FR) == (c.pz > 0), "front corners on +Z");
            }
        }
        for (int k = 0; k < 4; k++) check(wheels[k] == 1 && callipers[k] == 1, "every corner has a wheel and a calliper: " + k);
        check(lamp && glass, "lamp and glass parts present");
        for (int h = 0; h < CarModel.HINGES; h++) check(hinged[h] > 0, "hinged part present: " + h);
        int plates = 0;
        for (CarModel.Chunk c : m.chunks) if (c.program == CarModel.PLATE) {
            check(c.motion == CarModel.FIXED, "number plates are fixed (the rear one is on the bumper, not the hatch)");
            ByteBuffer v = c.vertexData.duplicate().order(ByteOrder.nativeOrder());
            boolean front = false, rear = false;
            for (int i = 0; i < c.vertices; i++) {
                float x = v.getFloat(i * CarModel.STRIDE), y = v.getFloat(i * CarModel.STRIDE + 4), z = v.getFloat(i * CarModel.STRIDE + 8);
                float u = (v.getShort(i * CarModel.STRIDE + 24) & 0xffff) / 65535f, w = (v.getShort(i * CarModel.STRIDE + 26) & 0xffff) / 65535f;
                check(Math.abs(x) <= 0.261f && y > 0.40f && y < 0.58f, "plate corner within a 520 x 110 mm plate at bumper height: " + x + "," + y);
                check((u == 0 || u == 1) && (w == 0 || w == 1), "plate UVs span the picture");
                if (z > 2.05f) { front = true; check((u == 1) == (x > 0), "front plate reads left to right (the viewer's right is the car's left, +X)"); check((w == 0) == (y > 0.465f), "front plate top at v 0"); check(y < 0.53f, "front plate under the badge"); }
                if (z < -2.05f) { rear = true; check((u == 1) == (x < 0), "rear plate reads left to right from behind");
                    check((v.getShort(i * CarModel.STRIDE + 18) & 0xffff) == CarState.POSITION, "the rear plate is lit with the tail lamps (its two lamps)"); }
            }
            check(front && rear, "a front and a rear plate");
            plates++;
        }
        check(plates == 1, "one plate chunk");
        check(PlateText.clean(null).equals(PlateText.DEFAULT) && PlateText.clean("  12가\n 3456  ").equals("12가 3456") && PlateText.clean("123가 45678901").length() == PlateText.MAX, "plate text cleaned");
        check(PlateText.validStyle(9) == PlateText.FILM && PlateText.NAMES.length == PlateText.STYLES && PlateText.band(PlateText.FILM) && PlateText.band(PlateText.EV) && !PlateText.band(PlateText.GREEN), "plate styles");
        check(hx[CarModel.DOOR_L] > 0.7f && hz[CarModel.DOOR_L] > 0.5f, "the left (driver) door hinges at its front edge, outer side");
        check(hx[CarModel.DOOR_RF] < -0.7f && hz[CarModel.DOOR_RF] > 0.5f && hx[CarModel.DOOR_RR] < -0.7f && hz[CarModel.DOOR_RR] < 0 && hz[CarModel.DOOR_RR] > -0.6f, "two doors on the right, the rear one hinged behind the B-pillar");
        check(hz[CarModel.BONNET] > 0.7f && hz[CarModel.BONNET] < 1.1f && hy[CarModel.BONNET] > 0.7f, "bonnet hinged at its rear edge");
        check(hz[CarModel.HATCH] < -1.2f && hy[CarModel.HATCH] > 1.2f, "hatch hinged at the roof");
        check(hx[CarModel.MIRROR_L] > 0.6f && hx[CarModel.MIRROR_R] < -0.6f && hy[CarModel.MIRROR_L] > 0.9f, "mirrors fold at their base on each side");
        check(hx[CarModel.ENGINE] == 0 && hy[CarModel.ENGINE] == 0 && hz[CarModel.ENGINE] == 0, "the engine bay is not moved");
        check(Math.abs(minY) < 0.01f, "the car stands on y=0");
        check(maxZ - minZ > 4.1f && maxZ - minZ < 4.4f, "length of a Veloster N (4,265 mm class): " + (maxZ - minZ));
        check(maxX - minX > 1.75f && maxX - minX < 2.15f, "width with mirrors: " + (maxX - minX));
        check(maxY > 1.3f && maxY < 1.45f, "height (1,399 mm): " + maxY);
        for (int g : new int[] {CarState.HEAD, CarState.TAIL, CarState.STOP, CarState.TURN_L, CarState.TURN_R, CarState.REVERSE, 8})
            check(groups[g] > 0, "lamp group has triangles: " + g);
        boolean[] spot = new boolean[CarState.GROUPS]; int plateLamps = 0;
        for (CarModel.Spot s : m.spots) {
            spot[s.group] = true;
            if (s.group == CarState.TURN_L) check(s.x > 0, "left turn lamps on the car's left (+X)");
            if (s.group == CarState.TURN_R) check(s.x < 0, "right turn lamps on the car's right");
            if (s.group == CarState.HEAD) check(s.z > 1.5f && s.nz > 0, "headlamps at the front, facing forward");
            if (s.group == CarState.TAIL || s.group == CarState.STOP) check(s.z < -1.5f, "tail / stop lamps at the back");
            if (s.group == CarState.POSITION && s.z < -2f && s.y < 0.6f) { plateLamps++; check(s.gain > 0.1f && s.gain < 0.5f, "the plate lamps' halos are dim"); }
            else check(s.gain == 1f, "other halos at full strength");
            if (s.group == CarState.TURN_L && s.z > 0.3f && s.z < 0.8f) check(s.hinge == CarModel.MIRROR_L, "the left mirror repeater folds with the mirror");
            check(s.hinge < CarState.OPENINGS, "lamp spots ride on the body or an opening part");
        }
        check(plateLamps == 2, "two rear plate lamps");
        check(spot[CarState.HEAD] && spot[CarState.TAIL] && spot[CarState.STOP] && spot[CarState.TURN_L] && spot[CarState.TURN_R], "halo spots for the lamps");
        // corrupt files are refused
        byte[] bad = data.clone(); bad[0] = 'X';
        try { CarModel.parse(bad); check(false, "bad magic refused"); } catch (java.io.IOException expected) { }
        try { CarModel.parse(java.util.Arrays.copyOf(data, data.length - 7)); check(false, "truncated file refused"); } catch (java.io.IOException expected) { }

        // ---- CarState ----
        CarState s = new CarState();
        s.update(null, 0, 1000);
        check(!s.live && s.glow[CarState.HEAD] == 0 && s.wheelDeg == 0, "no data: everything off, wheels straight");
        s.update(null, CarState.TEST_HEAD, 1100);
        check(s.head && s.tail && s.glow[CarState.HEAD] > 0.9f && s.glow[CarState.TAIL] > 0.3f && s.glow[CarState.TAIL] < 0.6f, "headlamps bring the tail lamps at tail brightness");
        s.update(null, CarState.TEST_HEAD | CarState.TEST_STOP, 1400);
        check(s.glow[CarState.TAIL] > 0.95f && s.glow[CarState.STOP] > 0.95f, "brake: tail lamps to full, high-mount stop lamp on");
        s.update(null, CarState.TEST_LEFT, 1500);
        boolean sawOn = false, sawOff = false;
        for (long t = 1500; t < 3000; t += 20) { s.update(null, CarState.TEST_LEFT, t); if (s.left) sawOn = true; else sawOff = true; check(!s.right, "only the left side blinks"); }
        check(sawOn && sawOff && s.leftActive, "test turn signal self-blinks");

        // doors, bonnet, hatch, mirrors: test buttons open and shut them at a steady pace, eased in the swing
        CarState op = new CarState(); long td = 20_000;
        op.update(null, 0, td);
        for (int h = 0; h < CarState.OPENINGS; h++) check(op.open[h] == 0 && op.hingeDeg(h) == 0, "everything shut at first");
        op.update(null, CarState.TEST_DOOR_L | CarState.TEST_MIRRORS, td += 300);
        check(op.open[CarModel.DOOR_L] > 0.2f && op.open[CarModel.DOOR_L] < 0.5f && op.animating(), "the door is swinging after 0.3 s");
        check(op.open[CarModel.DOOR_RF] == 0 && op.open[CarModel.BONNET] == 0, "only the asked part moves");
        for (int i = 0; i < 10; i++) op.update(null, CarState.TEST_DOOR_L | CarState.TEST_MIRRORS, td += 100);
        check(op.open[CarModel.DOOR_L] == 1 && Math.abs(op.hingeDeg(CarModel.DOOR_L) - CarState.HINGE_DEG[CarModel.DOOR_L]) < 0.01f, "fully open after 0.9 s");
        check(op.open[CarModel.MIRROR_L] == 1 && op.open[CarModel.MIRROR_R] == 1, "both mirrors fold together");
        for (int h = 0; h < CarState.OPENINGS; h++) check(CarState.HINGE_PARENT[h] < h, "a hinged part's parent comes before it: " + h);
        check(CarState.HINGE_PARENT[CarModel.MIRROR_L] == CarModel.DOOR_L && CarState.HINGE_PARENT[CarModel.MIRROR_R] == CarModel.DOOR_RF, "the mirrors ride on the front doors");
        for (int i = 0; i < 10; i++) op.update(null, 0, td += 100);
        check(op.open[CarModel.DOOR_L] == 0 && op.open[CarModel.MIRROR_R] == 0 && !op.animating(), "released: shut again and still");
        for (int h = 0; h < CarState.OPENINGS; h++) {
            float[] a = CarState.HINGE_AXIS[h];
            check(Math.abs(a[0] * a[0] + a[1] * a[1] + a[2] * a[2] - 1) < 1e-6f && CarState.HINGE_DEG[h] > 30 && CarState.HINGE_DEG[h] < 90, "hinge axis / swing " + h);
        }

        // live signals
        DriveSignals sig = new DriveSignals();
        long t0 = 10_000;
        byte[] cgw = new byte[8];
        cgw[4] = (byte) (2 << 6);   // light switch at headlamps
        cgw[2] = (byte) (1 << 3);   // left lamp lit
        sig.record(DriveSignals.CGW1, cgw, t0);
        sig.record(DriveSignals.SAS11, new byte[] {(byte) 0x2c, (byte) 0x01, 0, 0, 0}, t0);   // +30.0 deg raw = left
        sig.record(DriveSignals.EMS12, new byte[] {0, 0, 0, 0, 2, 0, 0, 0}, t0);              // brake pressed
        sig.record(DriveSignals.CLU11, new byte[] {0, (byte) 72, 0, 0}, t0);                  // 36 km/h
        CarState live = new CarState();
        live.update(sig.snapshot(t0), 0, t0);
        check(live.live && live.head && live.tail && live.stop, "live: headlamps, tail and stop lamps");
        check(live.left && !live.right, "live: the real left lamp phase");
        check(live.steerDeg < 0 && live.wheelDeg > 0, "steering left turns the front wheels left (+Y rotation)");
        check(Math.abs(live.wheelDeg - 30f / CarState.STEER_RATIO) < 0.01f, "road wheel angle = steering / ratio");
        check(live.handwheelDeg == -30f, "driver sees 30 degrees counterclockwise");
        CarState cabin = new CarState();
        DriveSignals.Snapshot angle = new DriveSignals.Snapshot();
        angle.live = true;
        long tick = t0;
        for (float degrees : new float[] {90f, -90f, 420f, -420f, 510f, 540f}) {
            angle.steerDeg = degrees;
            cabin.update(angle, 0, tick += 100);
            check(cabin.handwheelDeg == degrees, "steering stays one to one even beyond one turn without speed");
            check(Math.abs(cabin.wheelDeg + Math.copySign(Math.min(38f, Math.abs(degrees) / 13f), degrees)) < .001f,
                "only the front wheels use ratio and lock limit");
        }
        cabin.update(null, 0, tick += 20);
        check(cabin.handwheelDeg > 0f && cabin.handwheelDeg < 540f && cabin.animating(), "ease towards centre on signal loss");
        cabin.update(null, 0, tick += 100);
        check(cabin.handwheelDeg == 0f && cabin.wheelDeg == 0f, "no stale angle");
        cabin.update(null, CarState.TEST_STEER, tick);
        cabin.update(null, CarState.TEST_STEER, tick + 1500);
        check(cabin.handwheelDeg == 420f && cabin.wheelDeg < 0f, "test control drives both angles");
        cgw[2] = 0; sig.record(DriveSignals.CGW1, cgw, t0 + 400);
        live.update(sig.snapshot(t0 + 400), 0, t0 + 400);
        check(!live.left && live.leftActive, "lamp off phase while still blinking");
        // slow: the drawn wheel follows the real speed, no blur
        sig.record(DriveSignals.CLU11, new byte[] {0, (byte) 10, 0, 0}, t0 + 400);   // 5 km/h
        live.update(sig.snapshot(t0 + 400), 0, t0 + 400);
        float roll = live.rollDeg;
        live.update(sig.snapshot(t0 + 500), 0, t0 + 500);
        float expected = (float) Math.toDegrees(5 / 3.6 / CarState.TYRE_RADIUS_M * 0.1);
        float d = ((live.rollDeg - roll) % 360 + 360) % 360;
        check(Math.abs(d - expected) < 0.5f && live.blur == 0, "wheels roll with speed, no blur at walking pace: " + d + " vs " + expected);
        sig.record(DriveSignals.CLU11, new byte[] {0, (byte) 72, 0, 0}, t0 + 500);   // back to 36 km/h
        live.update(sig.snapshot(t0 + 500), 0, t0 + 500);
        check(live.blur > 0.99f, "36 km/h: rims fully blurred");
        // suspension follows the G sensor (the car sends longitudinal with the opposite sign: +0.9 while braking hard):
        // braking dives the nose, accelerating squats, cornering left lifts the left side
        CarState sus = new CarState(); long ts = 50_000;
        for (int i = 0; i < 40; i++) sus.update(null, 0.9f, 0f, 0, ts += 33);
        check(sus.pitchDeg > 2f, "hard braking (sensor +0.9): nose down " + sus.pitchDeg);
        for (int i = 0; i < 40; i++) sus.update(null, -0.4f, 0f, 0, ts += 33);
        check(sus.pitchDeg < -1f, "accelerating (sensor -0.4): nose up " + sus.pitchDeg);
        for (int i = 0; i < 60; i++) sus.update(null, 0f, 0.6f, 0, ts += 33);
        check(sus.rollBodyDeg > 1f && Math.abs(sus.pitchDeg) < 0.5f, "cornering left: body leans right (left side up) " + sus.rollBodyDeg);
        for (int i = 0; i < 60; i++) sus.update(null, Float.NaN, Float.NaN, 0, ts += 33);
        check(Math.abs(sus.pitchDeg) < 0.2f && Math.abs(sus.rollBodyDeg) < 0.2f, "no G sensor: level");
        CarState parked = new CarState(); long tp = 90_000;
        for (int i = 0; i < 30; i++) parked.update(null, CarState.TEST_STOP | CarState.TEST_STEER, tp += 33);
        check(Math.abs(parked.pitchDeg) < 0.01f && Math.abs(parked.rollBodyDeg) < 0.01f, "test buttons never tilt the body, only the G sensor does");
        for (int i = 0; i < 60; i++) parked.update(null, 0, tp += 33);
        check(Math.abs(parked.pitchDeg) < 0.2f, "released: settles back level");
        float r0 = live.rollDeg; live.update(sig.snapshot(t0 + 600), 0, t0 + 600);
        float dr = ((live.rollDeg - r0) % 360 + 360) % 360;
        check(Math.abs(dr - CarState.ROLL_CAP_DPS * 0.1f) < 1f, "the drawn wheel turns at the capped rate when fast");
        live.update(null, 0, t0 + 700);
        check(!live.live && live.glow[CarState.HEAD] < 1f, "losing the signal fades the lamps");
        // backdrops: every table has a row per scene, stored values are clamped
        java.lang.reflect.Field[] fs = com.veloster.car3d.CarScene.class.getDeclaredFields();
        for (java.lang.reflect.Field f : fs) if (f.getType().isArray()) { f.setAccessible(true); check(java.lang.reflect.Array.getLength(f.get(null)) == com.veloster.car3d.CarScene.COUNT, "scene table " + f.getName()); }
        for (String f : com.veloster.car3d.CarScene.FILES) {   // panoramas: power-of-two (GLES 2.0 REPEAT wrap), 4:1
            java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(Paths.get(System.getProperty("vn.root", "."), "apps/dashboard/assets", f).toFile());
            check(im != null && im.getWidth() == 2048 && im.getHeight() == 512, "backdrop panorama " + f);
        }
        java.nio.file.Path assets = Paths.get(System.getProperty("vn.root", "."), "apps/dashboard/assets");
        for (int i = 0; i < CarScene.COUNT; i++) {
            try (java.io.InputStream in = Files.newInputStream(assets.resolve(CarScene.cubeFile(i)))) {
                ByteBuffer[] faces = CarScene.readCube(in);
                check(faces.length == 6, "six reflection faces");
                for (ByteBuffer face : faces)
                    check(face.isDirect() && face.remaining() == 128 * 128 * 4 && face.get(3) == -1, "RGBA reflection");
            }
        }
        try {
            CarScene.readCube(new java.io.ByteArrayInputStream(new byte[120]));
            throw new AssertionError("truncated reflections accepted");
        } catch (java.io.EOFException truncated) { /* skip upload */ }
        java.awt.image.BufferedImage road = javax.imageio.ImageIO.read(assets.resolve("car3d/asphalt.jpg").toFile());
        check(road.getWidth() == 256 && road.getHeight() == 256, "power-of-two asphalt repeat texture");
        check(com.veloster.car3d.CarScene.valid(9) == 0 && com.veloster.car3d.CarScene.valid(3) == 3, "stored scene clamped");
        {   // reflection cube map (i30 PD fork 195169d): each face looks the panorama up where GL's cube table points (R = column, G = row)
            int pw = 256, ph = 128, n = 64; int[] pano = new int[pw * ph];
            for (int y = 0; y < ph; y++) for (int x = 0; x < pw; x++) pano[y * pw + x] = 0xff000000 | x << 16 | y << 8;
            int c = (n / 2 * n + n / 2) * 4;   // just right-below the face centre
            byte[] pz = com.veloster.car3d.CarScene.cubeFace(pano, pw, ph, 4, n), px = com.veloster.car3d.CarScene.cubeFace(pano, pw, ph, 0, n);
            byte[] py = com.veloster.car3d.CarScene.cubeFace(pano, pw, ph, 2, n), ny = com.veloster.car3d.CarScene.cubeFace(pano, pw, ph, 3, n);
            check(Math.abs((pz[c] & 255) - 128) <= 3 && Math.abs((pz[c + 1] & 255) - 102) <= 3, "+Z: azimuth 0 (u 0.5), horizon (v 0.8) " + (pz[c] & 255) + "," + (pz[c + 1] & 255));
            check(Math.abs((px[c] & 255) - 192) <= 3, "+X: u 0.75 " + (px[c] & 255));
            check((py[c + 1] & 255) <= 1 && (ny[c + 1] & 255) >= 126, "+Y the top row, -Y the bottom");
            check((pz[1] & 255) < (pz[(n * n - 1) * 4 + 1] & 255), "+Z: row 0 (t = 0) looks up");
            check(pz[3] == (byte) 255, "opaque");
        }
        System.out.println("PASS: 3D car mesh (" + m.triangles + " triangles, " + m.chunks.length + " chunks), lamp groups, wheels, hinged parts, lamp, steering and opening logic");
    }
}
