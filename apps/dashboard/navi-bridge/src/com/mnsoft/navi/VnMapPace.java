package com.mnsoft.navi;

import com.mnsoft.navi.util.NaviConfig;

/** One sample per GL thread. No polling, diagnostics, frame capture or changes to map quality. */
public final class VnMapPace {
    private static final ThreadLocal<VnMapPace> local = new ThreadLocal<VnMapPace>();
    private long elapsed;
    private int slow, recovery;

    // Preserve the original time read and its result for the navigation's own statistics.
    public static long finish(long start) {
        long now = System.currentTimeMillis();
        VnMapPace sample = local.get();
        if (sample == null) {
            sample = new VnMapPace();
            local.set(sample);
        }
        sample.elapsed = now - start;
        return now;
    }

    public static int interval(int requested, boolean paused, boolean surface, int state, int mode) {
        VnMapPace sample = local.get();
        if (sample == null) return requested;
        long draw = sample.elapsed;
        sample.elapsed = 0;
        if (mode != 1 || paused || !surface || state != mode) return requested;
        try {
            if (!NaviGLThread.getIsWindowSurfaceAlreadyCreated() || NaviGLManager.getIsHomeWidget() != 2
                    || NaviConfig.getRearViewState() || NaviConfig.isEmergencyCallStatus()
                    || NaviConfig.getFirstLoadingState() || NaviConfig.getVRRouteAllLoadingState()) return requested;
        } catch (RuntimeException unavailable) {
            return requested;
        } catch (LinkageError unavailable) {
            return requested;
        }
        return sample.choose(requested, draw);
    }

    int choose(int requested, long draw) {
        if (draw <= 0 || draw > 1000 || requested < 1 || requested > 80) {
            slow = 0;
            recovery = 3;
            return requested;
        }
        if (draw >= 100) {
            if (++slow >= 2) {
                slow = 0;
                recovery = 4;
            }
            return requested;
        }
        slow = 0;
        if (recovery > 0) {
            recovery--;
            return requested;
        }
        int ms = (int) draw;
        int rest = 18 + Math.max(0, ms - 65) * 2 / 3;
        return Math.min(requested, Math.max(rest, 67 - ms));
    }
}
