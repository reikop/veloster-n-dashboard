package com.veloster.vehicle;

/**
 * The look the navigation's OSD (speed camera, guidance, warning) takes on each dashboard page, so a banner on a
 * themed page reads as part of it: Neon Drive in chunky pixels, VFD and 레트로 as glowing phosphor in that glass's
 * colour, the LED matrix style as lit dots, HUD as green lines without a box, 나이트 dimmed, 워프 a cockpit panel, and
 * every other page the theme's panel and accent. No Android imports: host-tested (tests/OsdSkinTest); OsdArt picks it for the page on screen and draws it.
 */
public final class OsdSkin {
    public static final int PLAIN = 0, PIXEL = 1, DOTS = 2, PHOSPHOR = 3, HUD = 4, NIGHT = 5, PANEL = 6;
    /** Text OSD styles, as NaviOsdRequest gives them: plain, the OEM yellow warning, the red SOS. */
    public static final int STYLE_PLAIN = 0, STYLE_WARNING = 1, STYLE_SOS = 2;

    /** Neon Drive's HUD palette (NeonRenderer): night purple, pink, cyan, yellow, orange, warm white. */
    static final int NEON_BG = 0xf012061e, NEON_PINK = 0xffff5fb8, NEON_CYAN = 0xff4ff2ff, NEON_YELLOW = 0xffffe24a,
        NEON_ORANGE = 0xffff8a1e, NEON_WHITE = 0xfffff8ec, NEON_RED = 0xffff3a5a, NEON_SHADE = 0xffc04ad8;
    /** The colours an image OSD is reduced to on Neon Drive (RGB). */
    static final int[] NEON_PALETTE = {0x05010d, 0x12061e, 0x2a1a44, 0x6a6290, 0xff5fb8, 0xc04ad8, 0x4ff2ff, 0x1aa6c8,
        0xffe24a, 0xff8a1e, 0xff3a5a, 0xfff8ec};

    /** 레트로 styles (RetroCluster.NAMES order): lit colour, unlit ghost, warning colour. The LED matrix is DOTS. */
    static final int[][] RETRO = {
        {0xff45ff8f, 0xff0b2615, 0xffffab2e},   // 트윈 포드
        {0xff3cf6c9, 0xff0a221c, 0xffffd84a},   // 그린 아크
        {0xff5effb4, 0xff0b221a, 0xffff9b2e},   // 곡선 타코
        {0xffff7b1c, 0xff241106, 0xffff3a2a},   // LED 매트릭스
        {0xff48ff98, 0xff0d2a1d, 0xffffe047},   // 레인보우
        {0xff52ffa3, 0xff0c2519, 0xffffb02e},   // 원근 도로
        {0xffffa31f, 0xff2b1a06, 0xffffe146},   // 앰버 트리플
        {0xffd9ff3e, 0xff1d230a, 0xffff4433},   // 트윈 서클
    };

    /** The pixel font of the block looks: Galmuri11 Bold 2.40.3 (© Lee Minseo, SIL OFL 1.1, npm galmuri), unmodified, all
     *  11,172 Hangul syllables; licence in the same folder (OFL-Galmuri.txt). Checked by OsdSkinTest. */
    public static final String PIXEL_FONT = "pixel/Galmuri11-Bold.ttf";
    static final String PIXEL_FONT_SHA256 = "5265b2f437fe81f0c8095b44c0173dd9a276b58a42552bf983f21c0e69e6e8af";

    public final int kind;
    /** Text / lit colour, unlit ghost, warning and SOS colours, panel fill and its edge. */
    public final int ink, ghost, warn, sos, fill, edge;

    private OsdSkin(int kind, int ink, int ghost, int warn, int sos, int fill, int edge) {
        this.kind = kind; this.ink = ink; this.ghost = ghost; this.warn = warn; this.sos = sos; this.fill = fill; this.edge = edge;
    }

    static OsdSkin of(int page, int retroStyle, Theme theme) {
        Theme t = theme == null ? Theme.current() : theme;
        if (page == DashboardPage.RETRO && retroStyle == DashboardPage.RETRO_VFD) page = DashboardPage.LEGACY_VFD;
        switch (page) {
            case DashboardPage.NEON:
                return new OsdSkin(PIXEL, NEON_WHITE, NEON_PINK, NEON_YELLOW, NEON_RED, NEON_BG, NEON_CYAN);
            case DashboardPage.LEGACY_VFD:   // VfdCluster: teal glass, amber, red
                return new OsdSkin(PHOSPHOR, 0xff4ff3d3, 0xff0b211d, 0xffffb23e, 0xffff4b3a, 0xf0030a09, 0xff163a33);
            case DashboardPage.CASSETTE:   // CassetteCluster's VFD speed window
                return new OsdSkin(PHOSPHOR, 0xff5effc0, 0xff0b2a20, 0xffffb23e, 0xffff4b3a, 0xf0030a07, 0xff1b4a38);
            case DashboardPage.HUD:   // HudCluster green
                return new OsdSkin(HUD, 0xff7dff8e, 0xff12301a, 0xff7dff8e, 0xffff5a4a, 0x50000000, 0xff3f8048);
            case DashboardPage.NIGHT:   // NightCluster: dim grey, nothing bright
                return new OsdSkin(NIGHT, 0xffa9b6be, 0xff3a4248, 0xffb08a30, 0xff9a3a3a, 0xe8000000, 0xff3a4248);
            case DashboardPage.WARP:   // WarpCluster cockpit panel, accent follows the theme
                return new OsdSkin(PANEL, 0xffdfe8ff, 0xff6f7f9e, 0xffffd21a, t.danger, 0xf20a0d14, t.map(0xffa4d9ef));
            case DashboardPage.RETRO: {
                int s = retroStyle >= 0 && retroStyle < RETRO.length ? retroStyle : 0;
                int[] r = RETRO[s];
                int kind = s == 3 ? DOTS : PHOSPHOR;
                return new OsdSkin(kind, r[0], r[1], r[2], 0xffff3d2e, 0xf0040504, r[1]);
            }
            default:
                return new OsdSkin(PLAIN, 0xffffffff, 0xff91a5ae, 0xffffc21a, 0xffb3202e, 0xf0121619,
                        (t.accent & 0x00ffffff) | 0x99000000);
        }
    }

    /** Text colour of a line in this skin for the request's style. */
    public int textColor(int style) {
        if (kind == PIXEL) return style == STYLE_SOS ? NEON_YELLOW : ink;
        if (kind == PHOSPHOR || kind == DOTS || kind == HUD)
            return style == STYLE_WARNING ? warn : style == STYLE_SOS ? sos : ink;
        return ink;
    }

    /** Changes when the drawing would: the cached banner is drawn again. */
    public int key() {
        int h = kind;
        for (int v : new int[] {ink, ghost, warn, sos, fill, edge}) h = h * 31 + v;
        return h;
    }
}
