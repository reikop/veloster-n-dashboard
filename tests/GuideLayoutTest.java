package com.veloster.vehicle;

import static com.veloster.vehicle.GuideLayout.*;

public final class GuideLayoutTest {
    public static void main(String[] args) {
        GuideLayout base = new GuideLayout(384, false, 80, 0, 0, 0);
        assert base.width <= 190 && base.height == TILE + 2 * PAD;
        GuideLayout mini = new GuideLayout(190, true, 80, 0, 0, 0);
        assert mini.map == 0 && mini.width <= 190;
        GuideLayout compact = new GuideLayout(384, true, 0, 5, 72, 0);
        assert compact.sideBySide && compact.map > 0 && compact.height == 80;
        GuideLayout warning = new GuideLayout(384, false, 0, 0, 0, 244);
        assert warning.height == WARNING + 2 * PAD && warning.width == 244 + 2 * PAD;
        for (int count = 0; count <= 8; count++) for (int badge : new int[]{0, 56, 72, 106})
            for (int text : new int[]{0, 86, 124, 1200}) for (int warn : new int[]{0, 154, 450}) {
                GuideLayout g = new GuideLayout(384, true, text, count, badge, warn);
                assert g.width <= 384 && g.height <= 160;
                assert g.map == 0 || (g.map >= 68 && g.map <= 90);
                if (text > 0) assert g.main >= TEXT + 95;
                if (count > 0) {
                    assert g.laneRight - (PAD + g.map) >= 29 * count;
                    assert g.laneTop + LANES <= g.warningTop || g.laneRight + GAP <= g.warningLeft;
                    assert g.laneTop + LANES + PAD <= g.height;
                    if (!g.sideBySide) assert g.laneTop >= PAD + g.body;
                }
                if (warn > 0) assert g.warningTop + WARNING + PAD <= g.height;
                for (int summary : new int[]{0, 148}) {
                    Ribbon strip = new Ribbon(784, true, text, count, badge, warn, summary);
                    assert strip.map == (text > 0 || count > 0 ? 68 : 0);
                    assert strip.turnWidth == 0 && text == 0 || strip.turnWidth >= TEXT + 104 && text > 0;
                    assert strip.turn + strip.turnWidth <= strip.road;
                    assert strip.roadWidth >= count * 32;
                    assert strip.road + strip.roadWidth <= strip.badge;
                    assert strip.badge + badge <= strip.trip;
                    if (summary > 0) assert strip.trip + summary + PAD == strip.width;
                    else if (badge > 0) assert strip.badge + badge + PAD == strip.width;
                    else if (strip.roadWidth > 0) assert strip.road + strip.roadWidth + PAD == strip.width;
                    else if (text > 0) assert strip.turn + strip.turnWidth + PAD == strip.width;
                    assert strip.width <= 860;
                }
            }
        assert new GuideLayout(384, false, 220, 0, 0, 0).main >= TEXT + 220;
        for (int w : new int[]{180, 260, 384}) {
            GuideLayout summary = new GuideLayout(w, false, 0, 0, 0, 0, 245);
            assert summary.width <= w && summary.height == TRIP + 2 * PAD;
            GuideLayout all = new GuideLayout(w, true, 144, 8, 80, 220, 265);
            assert all.tripTop >= all.warningTop + WARNING + GAP;
            assert all.height == all.tripTop + TRIP + PAD && all.width <= w;
        }
        GuideLayout paired = new GuideLayout(384, false, 210, 4, 76, 140, 264);
        assert paired.laneRight + GAP == paired.warningLeft && paired.height == 156;
        assert Ribbon.HEIGHT == 82 && dialInset(480, Ribbon.HEIGHT + 16) == 98;
        assert dialInset(720, 98) == 66;
        assert new GuideLayout(384, false, 96, 4, 76, 134, 144).height == 156;
        Dials dials = new Dials();
        for (int count = 1; count <= 3; count++) for (boolean full : new boolean[]{true, false}) {
            float cellWidth = 800f / count;
            dials.layout(full, cellWidth, 0, 0);
            assert dials.center == (full ? 240 : 233);
            assert dials.radius == Math.min(cellWidth * .472f, full ? 229 : 172);
            Bounds strip = new Bounds(800, 480, 690, 98, true, full);
            assert strip.top == (full ? 0 : 52) && strip.bottom == (full ? 382 : 321);
            for (boolean atTop : new boolean[]{true, false}) {
                int y = atTop ? strip.top : strip.bottom;
                assert strip.upper(strip.anchor(30, y)) == y;
                dials.layout(full, cellWidth, atTop ? 98 : 0, atTop ? 0 : 98);
                assert dials.center + dials.radius <= (atTop ? strip.bottom + 98 : strip.bottom) - 8;
                assert dials.center - dials.radius >= (atTop ? strip.top + 98 : strip.top) + 8;
                if (full && count == 3) assert dials.center == 240 && dials.radius == cellWidth * .472f;
            }
        }
        Bounds b = new Bounds(800, 480, 198, 88);
        assert b.top == 52 && b.right == 602 && b.bottom == 392;
        int corner = b.anchor(900, 700);
        Bounds expanded = new Bounds(800, 480, 400, 176);
        assert expanded.left(corner) == 400 && expanded.upper(corner) == 304;
        assert b.left(b.anchor(-80, 400)) == 0 && b.upper(b.anchor(0, -99)) == 52;
        for (int x = 0; x < b.right; x += 17) for (int y = b.top; y < b.bottom; y += 11) {
            int a = b.anchor(x, y);
            assert b.left(a) == x && b.upper(a) == y;
            assert expanded.left(a) <= expanded.right && expanded.upper(a) >= expanded.top;
        }
        Bounds tiny = new Bounds(180, 84, 180, 84);
        assert tiny.left(corner) == 0 && tiny.upper(corner) == 0;
        System.out.println("PASS navigation card: variable rows, map, compact lane strip, bounds and saved anchors");
    }
}
