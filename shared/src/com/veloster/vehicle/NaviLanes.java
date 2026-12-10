package com.veloster.vehicle;

/**
 * The navigation's lane guidance as the engine sends it to the instrument cluster: sendClusterData type 6127, the
 * engine's 81-byte stTPLaneInfo (libExSLNavi 260114: FrameRG::updateClusterLaneInfoUpdate writes it as JSON,
 * NaviDrivingAssistManager::ParserLaneInfoJson packs it). The factory Java code drops this type; the patched navigation
 * copies it to the dashboard.
 *
 * [1] lane count (max 8), [2] left pocket (high nibble) / right pocket, [3+i] lane i "possibility", 2 bits per icon k
 * at bit 2k, [19+3i+k] lane i icon k, little-endian u16 lane masks (lane n = bit n-1): [67] overpass, [69] underpass,
 * [71] bus priority, [73] skip, [75] hipass, [77] hipass lane number, [79] non-hipass.
 *
 * Icon: the engine's angle code (ConvertGuidance::convertLaneDirectionToAngleCode): 0 ahead, 1 / 2 slight right /
 * left, 3 / 4 right / left, 5 / 6 sharp right / left, 7 / 8 U-turn left / right. Right and left are read from the
 * U-turn joining the left-hand group in right-hand traffic; to confirm on a drive.
 * Possibility: the engine writes 0 none, 1, 2, 3 from its direction state and turns a non-hipass lane's 2 into 1 next
 * to hipass lanes, so 2 (and 3) read as the lane to take, 1 as a lane that may be used. Also to confirm on a drive.
 */
public final class NaviLanes {
    public static final int SIZE = 81;
    public final int count, leftPocket, rightPocket;
    /** [lane][0..2]: icon code, -1 for none. */
    public final int[][] icons = new int[8][3];
    /** [lane][0..2]: possibility 0..3. */
    public final int[][] poss = new int[8][3];
    public final int overpass, underpass, bus, skip, hipass, nonHipass;

    /** The road's lane count alone (the ADAS horizon, between the engine's lane guidance): every lane straight on, none to take. */
    public static NaviLanes plain(int count) {
        if (count < 1) return null;
        byte[] d = new byte[SIZE];
        d[1] = (byte) Math.min(8, count);
        return new NaviLanes(d);
    }

    private NaviLanes(byte[] d) {
        count = Math.min(8, d[1] & 0xff);
        leftPocket = (d[2] >> 4) & 15;
        rightPocket = d[2] & 15;
        for (int i = 0; i < 8; i++) for (int k = 0; k < 3; k++) {
            poss[i][k] = ((d[3 + i] & 0xff) >> (2 * k)) & 3;
            int icon = d[19 + 3 * i + k] & 0xff;
            icons[i][k] = icon == 0 && poss[i][k] == 0 && k > 0 ? -1 : icon;
        }
        overpass = u16(d, 67); underpass = u16(d, 69); bus = u16(d, 71); skip = u16(d, 73);
        hipass = u16(d, 75); nonHipass = u16(d, 79);
    }

    static int u16(byte[] d, int at) { return (d[at] & 0xff) | (d[at + 1] & 0xff) << 8; }

    /** Null when the payload is not a lane message or carries no lanes (the engine's "clear"). */
    public static NaviLanes from(byte[] d) {
        if (d == null || d.length < SIZE || (d[1] & 0xff) < 1) return null;
        return new NaviLanes(d);
    }

    /** The highest possibility of a lane's icons. */
    public int best(int lane) {
        int b = 0;
        for (int k = 0; k < 3; k++) if (icons[lane][k] >= 0) b = Math.max(b, poss[lane][k]);
        return b;
    }

    public boolean take(int lane) { return best(lane) >= 2; }

    public boolean has(int mask, int lane) { return (mask & (1 << lane)) != 0; }

    /** Arrow angle of an icon code, degrees, 0 ahead, positive right; 180 / -180 for the U-turns. */
    public static float angle(int icon) {
        switch (icon) {
            case 1: return 45; case 2: return -45; case 3: return 90; case 4: return -90;
            case 5: return 135; case 6: return -135; case 7: return -180; case 8: return 180;
            default: return 0;
        }
    }

    /** "2,3" (lanes to take, 1-based from the left); empty when none. */
    public String takeText() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < count; i++) if (take(i)) b.append(b.length() > 0 ? "," : "").append(i + 1);
        return b.toString();
    }
}
