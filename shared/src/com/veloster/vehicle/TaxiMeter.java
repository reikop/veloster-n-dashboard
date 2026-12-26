package com.veloster.vehicle;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Taxi fare meter for the dashboard's taxi page, with Korean regional tariffs (17 시·도, TaxiTariff) and a Japanese
 * (Tokyo) tariff. Both fares run on the same trip, regardless of which meter is displayed.
 * In Korea the trip keeps the table of the area where it started (place(): the GPS business area, else
 * the last known one); entering another area adds that table's out-of-area surcharge after 3 agreeing seconds, and the
 * first ride starts at dashboard launch, then on departure after payment or reset. Regional rules from the i30 PD build
 * (sung9155/i30-pd-dashboard, MIT).
 * Pure Java so the fare rules are tested on the host. An informational display, not a certified meter.
 *
 * Distance and time are combined like real meters: below the tariff's slow speed, time advances the
 * meter (one step of time equals one step of distance), above it distance does. The meter only advances
 * while hired and only from reported speed; unknown speed or gaps over 2 s pause it.
 */
public final class TaxiMeter {
    public static final int VACANT = 0, HIRED = 1, PAID = 2, RESERVED = 3, OFF_DUTY = 4;
    public static final int KOREA = 0, JAPAN = 1;

    /** Fare rules of one region. */
    public static final class Tariff {
        public final int baseFare, stepFare, round;
        public final float baseM, stepM, stepS, slowKmh, manualRate;
        /** true: surcharges shorten the step distance/time (Japan); false: they raise each step's fare (Korea). */
        public final boolean shortenSteps;
        /** true: night and manual surcharges add (Korea); false: the larger one applies (Japan). */
        public final boolean additive;
        private final int region;
        /** The Korean area table behind this tariff (night bands, combined rates, far steps); null for Tokyo. */
        public final TaxiTariff area;

        Tariff(int region, int baseFare, float baseM, int stepFare, float stepM, float stepS, float slowKmh,
               float manualRate, boolean shortenSteps, boolean additive, int round, TaxiTariff area) {
            this.region = region; this.baseFare = baseFare; this.baseM = baseM; this.stepFare = stepFare; this.stepM = stepM;
            this.stepS = stepS; this.slowKmh = slowKmh; this.manualRate = manualRate; this.shortenSteps = shortenSteps;
            this.additive = additive; this.round = round; this.area = area;
        }

        /** Night surcharge by wall-clock hour. */
        public float night(int hour) {
            if (area != null) return area.night(hour) / 100f;
            if (region == JAPAN) return hour >= 22 || hour < 5 ? 0.2f : 0f;           // 22:00-05:00 +20 %
            if (hour == 23 || (hour >= 0 && hour < 2)) return 0.4f;                    // Seoul 23-02 +40 %
            if (hour == 22 || (hour >= 2 && hour < 4)) return 0.2f;                    // 22-23, 02-04 +20 %
            return 0f;
        }
    }

    /**
     * Seoul mid-size taxi, effective 2023-02-01: 4,800 won for 1.6 km, then 100 won per 131 m or per 30 s
     * below 15.72 km/h; night surcharge by the clock; out-of-city +20 % (manual). Rounded to 100 won.
     */
    public static final Tariff SEOUL = korea("서울");
    /** A Korean area's mid-size table: base fare and distance, 100 won per step (제주 120 past 20 km), time steps below
     *  the speed where a time step equals a distance step (Seoul: 131 m / 30 s = 15.72 km/h). */
    public static Tariff korea(String name) {
        TaxiTariff t = TaxiTariff.of(name);
        return new Tariff(KOREA, t.base, t.baseM, 100, t.stepM, t.stepS, t.stepM / (float) t.stepS * 3.6f, t.out / 100f, false, true, 100, t);
    }
    /**
     * Tokyo special wards (Musashino, Mitaka), effective 2022-11-14: 500 yen for 1.096 km, then 100 yen per
     * 255 m or per 95 s at 10 km/h or below; late-night 22:00-05:00 +20 % (manual "割増" applies the same),
     * applied by shortening the steps like Japanese meters. Rounded to 10 yen.
     */
    public static final Tariff TOKYO = new Tariff(JAPAN, 500, 1096f, 100, 255f, 95f, 10.01f, 0.2f, true, false, 10, null);
    // Kept for callers that use the Seoul figures directly.
    public static final int BASE_FARE = 4800, STEP_FARE = 100;
    public static final float BASE_M = 1600f, STEP_M = 131f, STEP_S = 30f, SLOW_KMH = 15.72f, OUT_OF_CITY = 0.2f;

    /** Per-tariff progress. A single speed sample can count as time in Korea and distance in Japan. */
    private static final class Fare {
        Tariff tariff;
        double meterM, stepProgress, fareRaw, baseCharged;
        long slowMs;
        int steps;
        boolean manual, autoOut;

        Fare(Tariff tariff) { this.tariff = tariff; }

        void write(DataOutputStream out) throws IOException {
            out.writeDouble(meterM); out.writeDouble(stepProgress);
            out.writeDouble(fareRaw); out.writeDouble(baseCharged);
            out.writeLong(slowMs); out.writeInt(steps);
            out.writeBoolean(manual); out.writeBoolean(autoOut);
        }

        boolean read(DataInputStream in, long elapsed) throws IOException {
            meterM=in.readDouble(); stepProgress=in.readDouble();
            fareRaw=in.readDouble(); baseCharged=in.readDouble();
            slowMs=in.readLong(); steps=in.readInt();
            manual=in.readBoolean(); autoOut=in.readBoolean();
            return meterM>=0 && meterM<Double.POSITIVE_INFINITY && stepProgress>=0 && stepProgress<1
                    && baseCharged>=0 && fareRaw>=baseCharged && fareRaw<=Integer.MAX_VALUE
                    && slowMs>=0 && slowMs<=elapsed && steps>=0;
        }

        void clear() {
            meterM = stepProgress = fareRaw = baseCharged = 0;
            slowMs = 0; steps = 0; autoOut = false;
        }

        void start(int hour) {
            clear();
            baseCharged = fareRaw = tariff.baseFare * (1 + rate(hour));
        }

        float rate(int hour) {
            if (tariff.area != null) return tariff.area.surcharge(hour, manual || autoOut);
            float night = tariff.night(hour), extra = manual ? tariff.manualRate : 0f;
            return tariff.additive ? night + extra : Math.max(night, extra);
        }

        double stepLength(float rate) {
            return tariff.shortenSteps ? tariff.stepM / (1 + rate) : tariff.stepM;
        }

        void advance(float kmh, long dtMs, double moved, int hour) {
            boolean slow = kmh < tariff.slowKmh;
            if (slow) slowMs += dtMs;
            double progress = slow ? dtMs / 1000.0 * tariff.stepM / tariff.stepS : moved;
            double before = meterM;
            meterM += progress;
            double beyond = meterM - Math.max(before, tariff.baseM);
            if (beyond <= 0) return;
            float r = rate(hour);
            stepProgress += beyond / stepLength(r);
            while (stepProgress >= 1) {
                stepProgress -= 1;
                int amount = tariff.area != null ? tariff.area.stepWon(tariff.baseM + tariff.stepM * steps) : tariff.stepFare;
                steps++;
                fareRaw += amount * (tariff.shortenSteps ? 1 : 1 + r);
            }
        }

        int rounded(double amount) { return (int) (Math.round(amount / tariff.round) * tariff.round); }

        float toNextStepM(int hour) {
            double step = stepLength(rate(hour));
            if (meterM < tariff.baseM) return (float) (tariff.baseM - meterM + step);
            return (float) Math.max(0, (1 - stepProgress) * step);
        }
    }

    private final Fare korean = new Fare(SEOUL), japanese = new Fare(TOKYO);
    private Fare selected = korean;
    private int state = VACANT;
    private double distanceM;
    private long elapsedMs, startWall, endWall;
    private int receiptNo;
    /** Korean area: the table name in use, the GPS area seen last (-1 none), the trip's starting area, out of it. */
    private String area = "서울";
    private int zone = -1, startZone = -1, flip;
    private boolean zoneFresh, waitStop;

    // Keep both unrounded fares, including the fraction of the next step. Replaying
    // the total distance at the current hour would change an earlier surcharge.
    synchronized byte[] snapshot() {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(160);
        DataOutputStream out=new DataOutputStream(bytes);
        try {
            out.writeByte(1);
            out.writeByte(state); out.writeByte(region()); out.writeUTF(area);
            out.writeDouble(distanceM); out.writeLong(elapsedMs);
            out.writeLong(startWall); out.writeLong(endWall); out.writeInt(receiptNo);
            out.writeBoolean(waitStop); out.writeInt(startZone);
            korean.write(out); japanese.write(out);
        } catch (IOException impossible) { throw new AssertionError(impossible); }
        return bytes.toByteArray();
    }

    static TaxiMeter restore(byte[] data) {
        if (data==null || data.length>256) return null;
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
        try {
            if (in.readUnsignedByte()!=1) return null;
            TaxiMeter m=new TaxiMeter();
            int state=in.readUnsignedByte(),region=in.readUnsignedByte();
            String area=in.readUTF();
            if (state>OFF_DUTY || region>JAPAN || !area.equals(TaxiTariff.of(area).region)) return null;
            m.setArea(area); m.setRegion(region); m.state=state;
            m.distanceM=in.readDouble(); m.elapsedMs=in.readLong();
            m.startWall=in.readLong(); m.endWall=in.readLong(); m.receiptNo=in.readInt();
            m.waitStop=in.readBoolean(); m.startZone=in.readInt();
            // A saved origin is still useful. A fresh fix and the three border
            // confirmations must come from the current drive.
            if (!(m.distanceM>=0 && m.distanceM<Double.POSITIVE_INFINITY) || m.elapsedMs<0
                    || m.startWall<0 || m.endWall<0 || m.receiptNo<0 || m.startZone< -1
                    || !m.korean.read(in,m.elapsedMs) || !m.japanese.read(in,m.elapsedMs)
                    || in.read()!=-1) return null;
            return m;
        } catch (IOException malformed) { return null; }
    }

    /** Pace the five Pro-1 frames in multiples of the meter tick, up to the original 10 fps. */
    public static int horseStepMs(float kmh) {
        if (Float.isNaN(kmh) || Float.isInfinite(kmh) || kmh < 1f) return 0;
        return kmh < 10 ? 400 : kmh < 30 ? 300 : kmh < 80 ? 200 : 100;
    }

    /** Seoul night surcharge for an hour of the day (0..23). */
    public static float nightRate(int hour) { return SEOUL.night(hour); }

    public synchronized Tariff tariff() { return selected.tariff; }
    public synchronized int region() { return selected.tariff.region; }
    /** Change only the displayed fare, including after payment. */
    public synchronized boolean setRegion(int region) {
        selected = region == JAPAN ? japanese : korean;
        return true;
    }
    /** The Korean table name in use (서울, 부산, …). */
    public synchronized String area() { return area; }
    /** Sets the Korean table outside a trip (a saved choice at start); a running trip keeps its table. */
    public synchronized boolean setArea(String name) {
        String n = TaxiTariff.of(name).region;
        if (state == HIRED || n.equals(area)) return false;
        area = n;
        korean.tariff = korea(n);
        return true;
    }
    /**
     * Once a second: the GPS business area (TaxiZones index, -1 without a fresh fix or outside every area) and its
     * table name. Outside a trip the meter takes that area's table; during one, being in another area than the start
     * for 3 agreeing calls adds the out-of-area surcharge (the borders are simplified to 200 m). Returns true when the
     * table changed (the caller saves it).
     */
    public synchronized boolean place(int z, String table) {
        zoneFresh = z >= 0;
        if (z < 0) return false;
        zone = z;
        if (state != HIRED) return table != null && setArea(table);
        if (startZone < 0) startZone = z;   // started before the first fix: this is the trip's area
        boolean o = z != startZone;
        if (o == korean.autoOut) flip = 0; else if (++flip >= 3) { korean.autoOut = o; flip = 0; }
        return false;
    }
    /** In another area than the trip's start (from the GPS). */
    public synchronized boolean autoOutside() { return selected.autoOut; }
    /** The car has a fresh GPS area. */
    public synchronized boolean located() { return zoneFresh; }
    synchronized void pauseLocation() { zoneFresh=false; flip=0; }

    /** Only the three pre-trip states can be changed by tapping the Korean sign. */
    public synchronized void cycleAvailability() {
        if (state == VACANT) state = RESERVED;
        else if (state == RESERVED) state = OFF_DUTY;
        else if (state == OFF_DUTY) state = VACANT;
    }

    static boolean manualStartOnly(int state) {
        return state == RESERVED || state == OFF_DUTY;
    }

    /**
     * Starts a trip when the car moves off (over 3 km/h). After a trip ends or the meter is cleared while moving, the
     * car must stop (3 km/h or less) first, so a receipt stays up until the next departure. Returns true when it started.
     */
    public synchronized boolean autoStart(float kmh, int hour) {
        if (Float.isNaN(kmh)) return false;
        if (kmh <= 3) { waitStop = false; return false; }
        // Returning to vacant while moving must wait for a stop before the next automatic fare.
        if (manualStartOnly(state)) { waitStop = true; return false; }
        if (state == HIRED || waitStop) return false;
        start(hour);
        return true;
    }

    public synchronized float nightNow(int hour) { return selected.tariff.night(hour); }
    public synchronized float rate(int hour) { return selected.rate(hour); }

    /** Base fare if departing now, including current surcharges and the meter's rounding. Does not start a trip. */
    public synchronized int startingFare(int hour) {
        return selected.rounded(selected.tariff.baseFare * (1 + selected.rate(hour)));
    }

    /** Start the first ride even at rest. The process-wide meter survives page changes,
     * Activity recreation and returning from a floating window. Never undo a user action. */
    public synchronized boolean startOnLaunch(int hour, long wallMs) {
        if (state != VACANT || waitStop) return false;
        start(hour, wallMs);
        return true;
    }

    /** Both meters take the same departure time and apply their own starting surcharges. */
    public synchronized void start(int hour) { start(hour, System.currentTimeMillis()); }
    public synchronized void start(int hour, long wallMs) {
        distanceM = 0; elapsedMs = 0;
        startWall = wallMs; endWall = 0;
        startZone = zoneFresh ? zone : -1; flip = 0;
        korean.start(hour);
        japanese.start(hour);
        state = HIRED;
    }

    /** Ends the ride and holds the fare for payment (the receipt). */
    public synchronized void stop() { stop(System.currentTimeMillis()); }
    public synchronized void stop(long wallMs) { if (state == HIRED) { state = PAID; endWall = wallMs; receiptNo++; waitStop = true; } }
    /** Receipt number, counting paid rides in the current meter session. */
    public synchronized int receiptNo() { return receiptNo; }

    /** Receipt figures: wall-clock start/end (ms, 0 unknown), surcharged base fare, distance/time steps charged. */
    public synchronized long startWall() { return startWall; }
    public synchronized long endWall() { return endWall; }
    public synchronized int baseCharged() { return selected.rounded(selected.baseCharged); }
    public synchronized int stepsCharged() { return fare() - baseCharged(); }

    /** Clear both fares to vacant, keeping the selected view and each manual surcharge. */
    public synchronized void reset() {
        korean.clear();
        japanese.clear();
        state = VACANT; distanceM = 0; elapsedMs = 0;
        startWall = endWall = 0; flip = 0; waitStop = true;
    }

    /** Manual surcharge is specific to the displayed meter. GPS surcharges belong to Korea only. */
    public synchronized void toggleOutOfCity() { selected.manual = !selected.manual; }
    public synchronized boolean outOfCity() { return selected.manual || selected.autoOut; }
    public synchronized float outRate() { return selected.tariff.manualRate; }

    /** Accept each sample once for the trip. Unknown speed or a gap over two seconds pauses both fares. */
    public synchronized void update(float kmh, long dtMs, int hour) {
        if (state != HIRED || dtMs <= 0 || dtMs > 2000 || Float.isNaN(kmh) || Float.isInfinite(kmh) || kmh < 0) return;
        double moved = kmh / 3.6 * (dtMs / 1000.0);
        distanceM += moved;
        elapsedMs += dtMs;
        korean.advance(kmh, dtMs, moved, hour);
        japanese.advance(kmh, dtMs, moved, hour);
    }

    public synchronized int state() { return state; }
    /** Fare rounded to the selected tariff's unit (zero before a trip). */
    public synchronized int fare() { return selected.rounded(selected.fareRaw); }
    public synchronized double distanceKm() { return distanceM / 1000.0; }
    public synchronized long elapsedMs() { return elapsedMs; }
    public synchronized long slowMs() { return selected.slowMs; }
    /** Distance-equivalent metres until the next step (base distance first), at the given hour's surcharge. */
    public synchronized float toNextStepM(int hour) { return selected.toNextStepM(hour); }
    /** Same, at no surcharge. */
    public synchronized float toNextStepM() { return toNextStepM(12); }
    public synchronized int steps() { return selected.steps; }
}
