package com.mnsoft.navi;

import com.mnsoft.navi.util.NaviConfig;

public final class MapPaceTest {
    private static int sample(int ms, boolean paused, boolean created, int state, int mode) {
        long start = System.currentTimeMillis() - ms;
        long end = VnMapPace.finish(start);
        assert end >= start && end <= System.currentTimeMillis();
        return VnMapPace.interval(50, paused, created, state, mode);
    }
    public static void main(String[] args) {
        VnMapPace p = new VnMapPace();
        assert p.choose(50, 40) == 27 && p.choose(80, 40) == 27 && p.choose(10, 65) == 10;
        assert p.choose(40, 60) == 18 && p.choose(40, 80) == 28 && p.choose(40, 92) == 36;
        assert p.choose(50, 100) == 50 && p.choose(50, 110) == 50;
        for (int i=0; i<4; i++) assert p.choose(50,40) == 50;
        assert p.choose(50,40) == 27;
        for (int requested=-1; requested<=103; requested++) for (int draw=-1; draw<=1002; draw++) {
            int value = p.choose(requested, draw);
            assert value <= requested && value >= requested - 62;
            if (draw<=0 || draw>=100 || requested<=18 || requested>80) assert value==requested;
            if (value < requested) assert value>=18 && draw+value>=67;
        }
        assert VnMapPace.interval(50,false,true,1,1) == 50;
        assert sample(40,true,true,1,1) == 50;
        assert sample(40,false,false,1,1) == 50;
        assert sample(40,false,true,0,1) == 50;
        assert sample(40,false,true,1,0) == 50;
        for (int skip=1; skip<=7; skip++) {
            NaviConfig.skip = skip;
            assert sample(40,false,true,1,1)==50;
        }
        NaviConfig.skip = 0;
        assert sample(40,false,true,1,1) < 50;
        assert VnMapPace.interval(50,false,true,1,1) == 50;
        System.out.println("PASS: adaptive map timing, recovery and foreground guards");
    }
}

final class NaviGLThread {
    static boolean getIsWindowSurfaceAlreadyCreated() { return NaviConfig.skip != 1; }
}
final class NaviGLManager {
    static int getIsHomeWidget() { return NaviConfig.skip == 2 ? 1 : 2; }
}
