package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Draws a navigation OSD in an OsdSkin into one bitmap (the view only blits it). Image OSDs are the navigation's own
 * PNG: kept as is on plain pages, reduced to the page's colours elsewhere (pixels and the Neon palette, phosphor
 * glow, HUD green, dimmed at night) so the numbers and words in it stay readable. Text OSDs keep the OEM lines and
 * warning / SOS styles in each look; on Neon Drive and the LED matrix in Galmuri, a Korean pixel font (OsdSkin.PIXEL_FONT),
 * at its own 12 px grid so every glyph pixel becomes one block.
 */
public final class OsdArt {
    private static final int PAD = 14, ICON = 30, TEXT = 22, LINE = 28;
    /** The LED matrix's dot (and largest text block); Neon Drive's sizes are set in draw(). */
    private static final int PX = 3, DOT = 3;
    /** Galmuri11 Bold: 1200 units per em, 100 per pixel, so 12 px is its pixel grid; a line is 12 up and 2 down. */
    private static final int FONT_PX = 12, FONT_LINE = 15;
    private static volatile Typeface pixelFace;

    private OsdArt() {}

    /** Loads the pixel font from the app's assets once; without it the block looks fall back to the system font. */
    public static void init(Context c) {
        if (pixelFace != null) return;
        try {
            pixelFace = Typeface.createFromAsset(c.getAssets(), OsdSkin.PIXEL_FONT);
        } catch (RuntimeException e) {
            pixelFace = null;
        }
    }

    /** Text in the block looks: the pixel font at its grid, or the system font drawn small. */
    private static void blockText(Paint p, int cell) {
        Typeface f = pixelFace;
        p.setTypeface(f != null ? f : Typeface.DEFAULT_BOLD);
        p.setTextSize(f != null ? FONT_PX : cell >= 3 ? 11 : 12);
        p.setAntiAlias(false);
    }

    private static int blockLine(int cell) { return pixelFace != null ? FONT_LINE : cell >= 3 ? 12 : 14; }

    /** Blocks of 3 when the text fits the screen that way, else of 2. */
    private static int textCell(String[] lines, int style, int max) {
        Paint p = new Paint();
        blockText(p, PX);
        float widest = 0;
        for (String l : lines) widest = Math.max(widest, p.measureText(l));
        int need = (int) Math.ceil(widest) + (style == OsdSkin.STYLE_PLAIN ? 0 : 14) + 2 * 4 + 3;
        return need * PX <= max ? PX : 2;
    }

    /** The skin for the page on screen now (VehicleDash), the 레트로 style shown and the theme. */
    public static OsdSkin skinNow() { return OsdSkin.of(VehicleDash.shownPage(), RetroCluster.style, Theme.current()); }

    /** The banner for an image (or null) or text lines, at most maxWidth wide. */
    public static Bitmap draw(OsdSkin s, Bitmap image, String[] lines, int style, int maxWidth) {
        int max = Math.max(120, maxWidth);
        switch (s.kind) {
            // Neon Drive (car test 11/29: half was too small): the navigation's image at 3/4 in 1 px pixels (blocks of 2 would
            // break the words in it), text in blocks of 2, 2/3 of the first 3 x
            case OsdSkin.PIXEL: return image != null ? blocks(s, image, lines, style, max, 1, false, 0.75f) : blocks(s, image, lines, style, max, 2, false, 1);
            case OsdSkin.DOTS: return blocks(s, image, lines, style, max, image != null ? DOT : textCell(lines, style, max), true, 1);
            default: return smooth(s, image, lines, style, max);
        }
    }

    // ---- smooth looks: plain, phosphor, HUD, night, panel ----

    private static Bitmap smooth(OsdSkin s, Bitmap image, String[] lines, int style, int max) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        boolean framed = s.kind != OsdSkin.PLAIN;   // the OEM image already is a whole banner
        int inset = framed ? 6 : 0;
        int w, h;
        if (image != null) {
            int iw = Math.min(image.getWidth(), max - 2 * inset);
            int ih = image.getHeight() * iw / Math.max(1, image.getWidth());
            w = iw + 2 * inset; h = ih + 2 * inset;
        } else {
            text(p, s);
            float widest = 0;
            for (String l : lines) widest = Math.max(widest, p.measureText(l));
            int icon = style == OsdSkin.STYLE_PLAIN ? 0 : ICON + PAD;
            w = Math.min(max, (int) Math.ceil(widest) + icon + 2 * PAD);
            h = Math.max(ICON, lines.length * LINE) + 2 * PAD;
        }
        Bitmap out = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if (image == null || framed) panel(c, p, s, w, h, style);
        if (image != null) {
            Rect dst = new Rect(inset, inset, w - inset, h - inset);
            if (s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL) {
                c.drawBitmap(image, null, dst, p);
            } else if (s.kind == OsdSkin.NIGHT) {
                p.setColorFilter(dim(0.55f));
                c.drawBitmap(image, null, dst, p);
                p.setColorFilter(null);
            } else {   // phosphor / HUD: one colour, brightness from the image, with a glow
                Bitmap mono = Bitmap.createBitmap(dst.width(), dst.height(), Bitmap.Config.ARGB_8888);
                Paint m = new Paint(Paint.FILTER_BITMAP_FLAG);
                m.setColorFilter(tint(s.ink, s.kind == OsdSkin.HUD));
                new Canvas(mono).drawBitmap(image, null, new Rect(0, 0, mono.getWidth(), mono.getHeight()), m);
                glow(c, mono, dst.left, dst.top, s.ink);
                c.drawBitmap(mono, dst.left, dst.top, null);
            }
            return out;
        }
        float x = PAD;
        if (style != OsdSkin.STYLE_PLAIN) {
            icon(c, p, s, x, h / 2f, style);
            x += ICON + PAD;
        }
        text(p, s);
        Paint.FontMetrics fm = p.getFontMetrics();
        float top = (h - lines.length * LINE) / 2f, base = (LINE - (fm.descent - fm.ascent)) / 2f - fm.ascent;
        float room = w - PAD - x;
        int ink = s.textColor(style);
        boolean glows = s.kind == OsdSkin.PHOSPHOR || s.kind == OsdSkin.HUD;
        for (int i = 0; i < lines.length; i++) {
            String line = fit(p, lines[i], room);
            float y = top + i * LINE + base;
            if (glows) {
                p.setColor(ink & 0x99ffffff);
                p.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL));
                c.drawText(line, x, y, p);
                p.setMaskFilter(null);
            }
            p.setColor(ink);
            c.drawText(line, x, y, p);
        }
        return out;
    }

    private static void text(Paint p, OsdSkin s) {
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s.kind == OsdSkin.NIGHT ? 20 : TEXT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setMaskFilter(null);
        p.setStyle(Paint.Style.FILL);
    }

    private static void panel(Canvas c, Paint p, OsdSkin s, int w, int h, int style) {
        RectF box = new RectF(0.75f, 0.75f, w - 0.75f, h - 0.75f);
        p.setStyle(Paint.Style.FILL);
        switch (s.kind) {
            case OsdSkin.HUD: {   // no box: a faint shade and corner brackets
                p.setColor(s.fill);
                c.drawRect(box, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(s.ink);
                float k = 12;
                Path b = new Path();
                b.moveTo(1, k); b.lineTo(1, 1); b.lineTo(k, 1);
                b.moveTo(w - k, 1); b.lineTo(w - 1, 1); b.lineTo(w - 1, k);
                b.moveTo(w - 1, h - k); b.lineTo(w - 1, h - 1); b.lineTo(w - k, h - 1);
                b.moveTo(k, h - 1); b.lineTo(1, h - 1); b.lineTo(1, h - k);
                c.drawPath(b, p);
                break;
            }
            case OsdSkin.PANEL: {   // cockpit panel: cut corners, accent bar on top
                float k = 10;
                Path b = new Path();
                b.moveTo(k, 0.75f); b.lineTo(w - k, 0.75f); b.lineTo(w - 0.75f, k); b.lineTo(w - 0.75f, h - k);
                b.lineTo(w - k, h - 0.75f); b.lineTo(k, h - 0.75f); b.lineTo(0.75f, h - k); b.lineTo(0.75f, k); b.close();
                p.setColor(style == OsdSkin.STYLE_SOS ? (s.sos & 0x00ffffff) | 0xf0000000 : s.fill);
                c.drawPath(b, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0xff24304a);
                c.drawPath(b, p);
                p.setStyle(Paint.Style.FILL); p.setColor(s.edge);
                c.drawRect(k + 4, 0, w - k - 4, 3, p);
                break;
            }
            case OsdSkin.PHOSPHOR:   // dark glass, the unlit ghost as its rim
                p.setColor(s.fill);
                c.drawRoundRect(box, 6, 6, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(lighten(s.ghost, 0.18f));
                c.drawRoundRect(box, 6, 6, p);
                break;
            default:   // plain and night
                p.setColor(style == OsdSkin.STYLE_SOS && s.kind == OsdSkin.PLAIN ? 0xf0000000 | (s.sos & 0xffffff) : s.fill);
                c.drawRoundRect(box, 10, 10, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(s.edge);
                c.drawRoundRect(box, 10, 10, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** The OEM warning icon's shape, a triangle with "!", in the skin's colours. */
    private static void icon(Canvas c, Paint p, OsdSkin s, float x, float cy, int style) {
        int fill, mark;
        if (s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL) {
            fill = style == OsdSkin.STYLE_WARNING ? s.warn : 0xffffffff;
            mark = style == OsdSkin.STYLE_WARNING ? 0xff111111 : s.sos;
        } else if (s.kind == OsdSkin.NIGHT) {
            fill = style == OsdSkin.STYLE_WARNING ? s.warn : s.sos; mark = 0xff000000;
        } else {
            fill = s.textColor(style); mark = 0xff000000;
        }
        Path tri = new Path();
        tri.moveTo(x + ICON / 2f, cy - ICON * 0.45f);
        tri.lineTo(x + ICON, cy + ICON * 0.42f);
        tri.lineTo(x, cy + ICON * 0.42f);
        tri.close();
        if (s.kind == OsdSkin.PHOSPHOR || s.kind == OsdSkin.HUD) {
            p.setColor(fill & 0x99ffffff);
            p.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(tri, p);
            p.setMaskFilter(null);
        }
        p.setColor(fill);
        c.drawPath(tri, p);
        p.setColor(mark);
        c.drawRect(x + ICON / 2f - 1.8f, cy - ICON * 0.16f, x + ICON / 2f + 1.8f, cy + ICON * 0.16f, p);
        c.drawCircle(x + ICON / 2f, cy + ICON * 0.28f, 2.2f, p);
    }

    private static void glow(Canvas c, Bitmap mono, int x, int y, int ink) {
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
        g.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL));
        int[] off = new int[2];
        Bitmap halo = mono.extractAlpha(g, off);
        Paint h = new Paint(Paint.FILTER_BITMAP_FLAG);
        h.setColor(ink & 0x88ffffff);
        c.drawBitmap(halo, x + off[0], y + off[1], h);
        halo.recycle();
    }

    /** One colour with the image's brightness; for HUD the dark parts turn transparent instead of black. */
    private static ColorMatrixColorFilter tint(int ink, boolean alphaFromBrightness) {
        float r = ((ink >> 16) & 255) / 255f, g = ((ink >> 8) & 255) / 255f, b = (ink & 255) / 255f;
        float lr = 0.299f, lg = 0.587f, lb = 0.114f;
        ColorMatrix m = alphaFromBrightness
                ? new ColorMatrix(new float[] {0, 0, 0, 0, r * 255, 0, 0, 0, 0, g * 255, 0, 0, 0, 0, b * 255,
                        lr * 1.4f, lg * 1.4f, lb * 1.4f, 0, -40})
                : new ColorMatrix(new float[] {lr * r, lg * r, lb * r, 0, 0, lr * g, lg * g, lb * g, 0, 0,
                        lr * b, lg * b, lb * b, 0, 0, 0, 0, 0, 1, 0});
        return new ColorMatrixColorFilter(m);
    }

    private static ColorMatrixColorFilter dim(float k) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(0.6f);
        ColorMatrix scale = new ColorMatrix();
        scale.setScale(k, k, k, 1);
        m.postConcat(scale);
        return new ColorMatrixColorFilter(m);
    }

    // ---- block looks: Neon Drive pixels, LED matrix dots ----

    /**
     * Drawn at 1/cell size without anti-aliasing, then each low-resolution pixel becomes a cell x cell block
     * (Neon Drive) or a round lit dot over an unlit one (LED matrix).
     */
    /** scale: the image drawn at that fraction of its size (in cells of 1 px when cell is 1). */
    private static Bitmap blocks(OsdSkin s, Bitmap image, String[] lines, int style, int max, int cell, boolean dots, float scale) {
        int lmax = max / cell;
        Paint p = new Paint();   // no anti-aliasing: hard pixel edges
        int lw, lh, pad = 4, line = blockLine(cell);
        Bitmap small = null;
        if (image != null) {
            int iw = Math.min((int) (image.getWidth() * scale / cell), lmax - 2 * pad);
            int ih = Math.max(1, image.getHeight() * iw / Math.max(1, image.getWidth()));
            small = Bitmap.createScaledBitmap(image, Math.max(1, iw), ih, true);
            small = dots ? lit(small, s) : quantize(small, OsdSkin.NEON_PALETTE);
            lw = small.getWidth() + 2 * pad; lh = small.getHeight() + 2 * pad;
        } else {
            blockText(p, cell);
            float widest = 0;
            for (String l : lines) widest = Math.max(widest, p.measureText(l));
            int icon = style == OsdSkin.STYLE_PLAIN ? 0 : 14;
            lw = Math.min(lmax, (int) Math.ceil(widest) + icon + 2 * pad + 2);
            lh = Math.max(11, lines.length * line) + 2 * pad;
        }
        Bitmap low = Bitmap.createBitmap(lw + 1, lh + 1, Bitmap.Config.ARGB_8888);   // +1: the drop shadow
        Canvas c = new Canvas(low);
        if (!dots) {
            stepped(c, p, 1, 1, lw, lh, OsdSkin.NEON_SHADE & 0x99ffffff);   // shadow
            stepped(c, p, 0, 0, lw - 1, lh - 1, style == OsdSkin.STYLE_SOS ? 0xf03a0a1e : s.fill);
            outline(c, p, 0, 0, lw - 1, lh - 1, s.ghost);
            outline(c, p, 1, 1, lw - 2, lh - 2, s.edge);
        } else {
            p.setColor(0xf0050302);
            c.drawRect(0, 0, lw, lh, p);
        }
        if (small != null) {
            c.drawBitmap(small, pad, pad, null);
        } else {
            float x = pad + 1;
            if (style != OsdSkin.STYLE_PLAIN) {
                pixelWarning(c, p, (int) x, lh / 2, dots ? s.textColor(style) : style == OsdSkin.STYLE_WARNING ? s.warn : OsdSkin.NEON_WHITE,
                        dots ? 0xff000000 : style == OsdSkin.STYLE_WARNING ? 0xff12061e : OsdSkin.NEON_RED);
                x += 14;
            }
            blockText(p, cell);
            Paint.FontMetrics fm = p.getFontMetrics();
            float top = (lh - lines.length * line) / 2f, base = (line - (fm.descent - fm.ascent)) / 2f - fm.ascent;
            float room = lw - pad - 1 - x;
            for (int i = 0; i < lines.length; i++) {
                String t = fit(p, lines[i], room);
                float y = Math.round(top + i * line + base);
                p.setColor(s.textColor(style));
                c.drawText(t, x, y, p);
            }
        }
        return dots ? dotted(low, s, cell) : enlarge(low, cell);
    }

    /** Rectangle with its corners stepped in by one pixel, the arcade box of Neon Drive's HUD. */
    private static void stepped(Canvas c, Paint p, int l, int t, int r, int b, int color) {
        p.setColor(color);
        c.drawRect(l + 1, t, r, b + 1, p);
        c.drawRect(l, t + 1, r + 1, b, p);
    }

    private static void outline(Canvas c, Paint p, int l, int t, int r, int b, int color) {
        p.setColor(color);
        c.drawRect(l + 1, t, r, t + 1, p); c.drawRect(l + 1, b, r, b + 1, p);
        c.drawRect(l, t + 1, l + 1, b, p); c.drawRect(r, t + 1, r + 1, b, p);
    }

    /** An 11 x 11 pixel warning triangle with "!", sized to the 12 px font. */
    private static void pixelWarning(Canvas c, Paint p, int x, int cy, int fill, int mark) {
        p.setColor(fill);
        for (int row = 0; row < 11; row++) {
            int half = row / 2;
            c.drawRect(x + 5 - half, cy - 6 + row, x + 6 + half, cy - 5 + row, p);
        }
        p.setColor(mark);
        c.drawRect(x + 5, cy - 2, x + 6, cy + 2, p);
        c.drawRect(x + 5, cy + 3, x + 6, cy + 4, p);
    }

    private static Bitmap enlarge(Bitmap low, int cell) {
        Bitmap out = Bitmap.createBitmap(low.getWidth() * cell, low.getHeight() * cell, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(low, null, new Rect(0, 0, out.getWidth(), out.getHeight()), new Paint());   // no filter
        low.recycle();
        return out;
    }

    /** Each low pixel as a lit dot in the skin's colour, or an unlit ghost dot. */
    private static Bitmap dotted(Bitmap low, OsdSkin s, int cell) {
        int w = low.getWidth(), h = low.getHeight();
        int[] px = new int[w * h];
        low.getPixels(px, 0, w, 0, 0, w, h);
        low.recycle();
        Bitmap out = Bitmap.createBitmap(w * cell, h * cell, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xf0050302);
        c.drawRect(0, 0, out.getWidth(), out.getHeight(), p);
        float r = cell * 0.42f;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int v = px[y * w + x];
                int lum = ((v >> 16 & 255) * 3 + (v >> 8 & 255) * 6 + (v & 255)) / 10;
                p.setColor((v >>> 24) > 128 && lum > 70 ? v | 0xff000000 : s.ghost);   // lit in its own colour (ink, warning)
                c.drawCircle(x * cell + cell / 2f, y * cell + cell / 2f, r, p);
            }
        return out;
    }

    /** An image OSD in the LED matrix: bright parts lit in the ink colour, the rest unlit. */
    private static Bitmap lit(Bitmap small, OsdSkin s) {
        int w = small.getWidth(), h = small.getHeight();
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int v = px[i];
            int lum = ((v >> 16 & 255) * 3 + (v >> 8 & 255) * 6 + (v & 255)) / 10;
            px[i] = (v >>> 24) > 128 && lum > 110 ? s.ink : 0x00000000;
        }
        Bitmap out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        return out;
    }

    /** Each pixel to the nearest palette colour (RGB distance), alpha cut to on / off. */
    private static Bitmap quantize(Bitmap small, int[] palette) {
        int w = small.getWidth(), h = small.getHeight();
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int v = px[i];
            if ((v >>> 24) < 128) { px[i] = 0; continue; }
            int best = 0, bestD = Integer.MAX_VALUE;
            for (int q : palette) {
                int dr = (v >> 16 & 255) - (q >> 16 & 255), dg = (v >> 8 & 255) - (q >> 8 & 255), db = (v & 255) - (q & 255);
                int d = dr * dr * 3 + dg * dg * 4 + db * db * 2;
                if (d < bestD) { bestD = d; best = q; }
            }
            px[i] = 0xff000000 | best;
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    // ---- the next turn (NaviTurn) as a card ----

    /** The turn card: icon, distance and the turn point's name (may be null), in the skin's look. */
    public static Bitmap turn(OsdSkin s, NaviTurn t, String name, int maxWidth) {
        String dist = t.distanceText(), label = name == null ? "" : name.trim();
        int max = Math.max(160, maxWidth);
        boolean blocks = s.kind == OsdSkin.PIXEL || s.kind == OsdSkin.DOTS;
        int arrow = s.kind == OsdSkin.PIXEL ? OsdSkin.NEON_CYAN : s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL ? s.edge | 0xff000000 : s.ink;
        int distInk = s.kind == OsdSkin.PIXEL ? OsdSkin.NEON_YELLOW : s.ink;
        int nameInk = s.kind == OsdSkin.PIXEL ? OsdSkin.NEON_WHITE : s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL || s.kind == OsdSkin.NIGHT
                ? s.ghost : (s.ink & 0x00ffffff) | 0xb0000000;
        if (blocks) {
            int cell = 2, pad = 4, icon = 28, gap = 5;
            Paint p = new Paint();
            blockText(p, cell);
            int textW = (int) Math.ceil(Math.max(p.measureText(dist), p.measureText(label)));
            int lmax = max / cell;
            int lw = Math.min(lmax, pad + icon + gap + textW + pad + 1), lh = pad + icon + pad;
            Bitmap low = Bitmap.createBitmap(lw + 1, lh + 1, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(low);
            if (s.kind == OsdSkin.PIXEL) {
                stepped(c, p, 1, 1, lw, lh, OsdSkin.NEON_SHADE & 0x99ffffff);
                stepped(c, p, 0, 0, lw - 1, lh - 1, s.fill);
                outline(c, p, 0, 0, lw - 1, lh - 1, s.ghost);
                outline(c, p, 1, 1, lw - 2, lh - 2, s.edge);
            } else {
                p.setColor(0xf0050302);
                c.drawRect(0, 0, lw, lh, p);
            }
            turnIcon(c, p, t, pad, pad, icon, arrow, false);
            blockText(p, cell);
            float x = pad + icon + gap, room = lw - pad - 1 - x;
            if (label.length() == 0) {
                p.setColor(distInk);
                c.drawText(fit(p, dist, room), x, Math.round(lh / 2f + 5), p);
            } else {
                p.setColor(distInk);
                c.drawText(fit(p, dist, room), x, pad + 13, p);
                p.setColor(nameInk);
                c.drawText(fit(p, label, room), x, pad + 28, p);
            }
            return s.kind == OsdSkin.DOTS ? dotted(low, s, cell) : enlarge(low, cell);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int icon = 56, h = 76, x0 = PAD + icon + 12;
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(28);
        float dw = p.measureText(dist);
        p.setTextSize(16);
        float nw = p.measureText(label);
        int w = Math.min(max, Math.max(150, x0 + (int) Math.ceil(Math.max(dw, nw)) + PAD));
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        panel(c, p, s, w, h, OsdSkin.STYLE_PLAIN);
        boolean glows = s.kind == OsdSkin.PHOSPHOR || s.kind == OsdSkin.HUD;
        if (glows) {
            p.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL));
            turnIcon(c, p, t, PAD, (h - icon) / 2f, icon, arrow & 0x99ffffff, true);
            p.setMaskFilter(null);
        }
        turnIcon(c, p, t, PAD, (h - icon) / 2f, icon, arrow, true);
        float room = w - PAD - x0;
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        String[] texts = label.length() == 0 ? new String[] {dist} : new String[] {dist, label};
        float[] sizes = {28, 16}, ys = label.length() == 0 ? new float[] {h / 2f + 10} : new float[] {h / 2f + 1, h / 2f + 24};
        int[] inks = {distInk, nameInk};
        for (int i = 0; i < texts.length; i++) {
            p.setTextSize(sizes[i]);
            String line = fit(p, texts[i], room);
            if (glows) {
                p.setColor(inks[i] & 0x99ffffff);
                p.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL));
                c.drawText(line, x0, ys[i], p);
                p.setMaskFilter(null);
            }
            p.setColor(inks[i]);
            c.drawText(line, x0, ys[i], p);
        }
        return out;
    }

    // ---- the guidance card (guide): road ahead, turn, lanes, limit / camera, from the cluster and ADAS data ----

    /** A lane arrow from (cx, bottom) up, bending to angle (degrees, positive right; +-180 U-turn). */
    static void laneArrow(Canvas c, Paint p, float cx, float bottom, float size, float angle, int color) {
        float sw = Math.max(2, size * 0.14f), stem = size * 0.55f, top = bottom - stem;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sw);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
        if (Math.abs(angle) >= 180) {   // U-turn: up, over and down on the side it turns to
            float side = angle < 0 ? -1 : 1, r = size * 0.22f;
            Path u = new Path();
            u.moveTo(cx, bottom);
            u.lineTo(cx, top);
            u.quadTo(cx, top - r * 1.4f, cx + side * r, top - r * 1.4f);
            u.quadTo(cx + side * 2 * r, top - r * 1.4f, cx + side * 2 * r, top);
            c.drawPath(u, p);
            head(c, p, cx + side * 2 * r, top + size * 0.1f, 180, size * 1.3f, color);
            return;
        }
        double a = Math.toRadians(angle);
        float len = size * 0.42f, ex = cx + (float) (Math.sin(a) * len), ey = top - (float) (Math.cos(a) * len);
        c.drawLine(cx, bottom, cx, top, p);
        c.drawLine(cx, top, ex, ey, p);
        head(c, p, ex, ey, angle, size * 1.3f, color);
    }

    /** The road ahead drawn into a box (l, t, w, h) of a card: the car at the bottom heading up. */
    static void roadInto(Canvas c, Paint p, OsdSkin s, RoadAhead ra, long now, float l, float t, float w, float h) {
        float view = Math.min(350f, ra.knownAhead());
        RoadAhead.Shape sh = ra.shape(view);
        c.save();
        c.clipRect(l, t, l + w, t + h);
        int lit = s.kind == OsdSkin.PIXEL ? OsdSkin.NEON_CYAN : s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL ? s.edge | 0xff000000 : s.ink;
        int road = (s.ink & 0x00ffffff) | 0x4a000000, side = (s.ink & 0x00ffffff) | 0x2a000000;
        // heading up: the car fixed at the bottom centre, the way it faces straight up; the road fitted around it
        float reach = 1, maxY = 1;
        for (int i = 0; i < sh.n; i++) { reach = Math.max(reach, Math.abs(sh.x[i])); maxY = Math.max(maxY, sh.y[i]); }
        float k = Math.min((h - 22) / maxY, (w / 2f - 8) / reach);
        float cx = l + w / 2f, cy = t + h - 10;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int[] b : ra.branches(view)) {
            int i = sh.at(b[0]);
            double dir = sh.h[i] + Math.toRadians(b[1]);
            float x0 = cx + sh.x[i] * k, y0 = cy - sh.y[i] * k, len = Math.max(14, 50 * k);
            p.setStrokeWidth(3 + Math.max(1, b[2]) * 1.5f);
            p.setColor(side);
            c.drawLine(x0, y0, x0 + (float) Math.sin(dir) * len, y0 - (float) Math.cos(dir) * len, p);
        }
        for (int i = 1; i < sh.n; i++) {
            int[] seg = ra.segmentAt(i * RoadAhead.STEP_M);
            int lanes = seg == null || seg[0] < 1 || seg[0] > 6 ? 2 : seg[0];
            p.setStrokeWidth(4 + lanes * 2.5f);
            p.setColor(seg != null && seg[3] == 1 ? (road & 0x00ffffff) | 0x26000000 : road);
            c.drawLine(cx + sh.x[i - 1] * k, cy - sh.y[i - 1] * k, cx + sh.x[i] * k, cy - sh.y[i] * k, p);
        }
        if (ra.turnDistM >= 0 && now - ra.turnAt < 120_000 && ra.turnDistM <= view) {
            int ti = sh.at(ra.turnDistM);
            p.setStrokeWidth(3);
            p.setColor(lit);
            for (int i = 1; i <= ti; i++) c.drawLine(cx + sh.x[i - 1] * k, cy - sh.y[i - 1] * k, cx + sh.x[i] * k, cy - sh.y[i] * k, p);
            float tx = cx + sh.x[ti] * k, ty = cy - sh.y[ti] * k;
            double dir = sh.h[ti] + Math.toRadians(ra.turnAngle);
            float ex = tx + (float) Math.sin(dir) * 16, ey = ty - (float) Math.cos(dir) * 16;
            c.drawLine(tx, ty, ex, ey, p);
            head(c, p, ex, ey, (float) Math.toDegrees(dir), 36, lit);
        }
        if (ra.cameraDistM >= 0 && now - ra.cameraAt < 15_000 && ra.cameraDistM <= view) {
            int ci = sh.at(ra.cameraDistM);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffff5a4a);
            c.drawCircle(cx + sh.x[ci] * k + 8, cy - sh.y[ci] * k, 4, p);
        }
        Path car = new Path();   // the car, pointing straight up (the way it faces), outlined so it stands out on the route
        car.moveTo(cx, cy - 9); car.lineTo(cx + 6, cy + 5); car.lineTo(cx, cy + 2); car.lineTo(cx - 6, cy + 5); car.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffffff);
        c.drawPath(car, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0xcc000000);
        c.drawPath(car, p);
        c.restore();
    }

    /**
     * Everything the navigation says, on one card: the road ahead (left, with ADAS data), the next turn's arrow, distance
     * and name with a curve / merge warning line (middle), the speed limit sign and camera distance (top right) and the
     * lane row (bottom). Parts without data are left out and the card shrinks; null when nothing is left.
     * turn / name / lanes / safety / ra may be null; warning is the translated warning line or null.
     */
    public static Bitmap guide(OsdSkin s, NaviTurn turn, String name, NaviLanes lanes, NaviSafety safety, String warning,
                               RoadAhead ra, long now, int maxWidth) {
        boolean hasTurn = turn != null && turn.active();
        boolean hasLanes = lanes != null && lanes.count > 0;
        boolean hasRoad = ra != null && ra.live(now) && (hasTurn || hasLanes);
        int limit = safety == null ? 0 : safety.shownLimit();
        String cam = safety != null && safety.cameraAhead() ? safety.cameraText() : "";
        if (!hasTurn && !hasLanes && limit <= 0 && cam.length() == 0 && warning == null) return null;
        int lit = s.kind == OsdSkin.PIXEL ? OsdSkin.NEON_CYAN : s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL ? s.edge | 0xff000000 : s.ink;
        int nameInk = s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL || s.kind == OsdSkin.NIGHT ? s.ghost : (s.ink & 0x00ffffff) | 0xb0000000;
        String dist = hasTurn ? turn.distanceText() : "", label = name == null ? "" : name.trim();
        // ---- grid: padding G; left the road box, then the middle column (icon + text over the lane row), then the sign
        final int G = 12, ROAD_W = 88, ICON = 46, ICON_GAP = 10, SIGN_W = 50, COL_GAP = 12, LANE_W = 28, LANE_H = 34, LANE_GAP = 8;
        final int DIST_LINE = 30, TEXT_LINE = 20;   // distance line height, name / warning line height
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(28); float dw = hasTurn ? p.measureText(dist) : 0;
        p.setTextSize(15); float nw = Math.max(label.length() > 0 ? p.measureText(label) : 0, warning == null ? 0 : p.measureText(warning));
        // text block: the distance, the name, the warning, one under another
        int lines = (label.length() > 0 && hasTurn ? 1 : 0) + (warning != null ? 1 : 0);
        int textH = (hasTurn ? DIST_LINE : 0) + lines * TEXT_LINE;
        int iconW = hasTurn ? ICON + ICON_GAP : 0;
        int textW = (int) Math.ceil(Math.max(dw, nw));
        int laneRowW = hasLanes ? lanes.count * LANE_W : 0;
        int midW = Math.max(iconW + textW, laneRowW);
        boolean hasSign = limit > 0 || cam.length() > 0;
        int signW = hasSign ? SIGN_W : 0;
        int topH = Math.max(Math.max(textH, hasTurn ? ICON : 0), hasSign ? (limit > 0 ? 48 : 0) + (cam.length() > 0 ? 18 : 0) : 0);
        int innerH = topH + (hasLanes ? LANE_GAP + LANE_H : 0);
        int h = G + Math.max(innerH, hasRoad ? 84 : 0) + G;
        int w = G + (hasRoad ? ROAD_W + COL_GAP : 0) + midW + (hasSign ? COL_GAP + signW : 0) + G;
        w = Math.max(120, Math.min(maxWidth, w));
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        p.setStyle(Paint.Style.FILL);
        if (s.kind != OsdSkin.HUD) { p.setColor(0x99000000); c.drawRoundRect(new RectF(1, 1, w - 1, h - 1), 10, 10, p); }   // keep the page behind from showing through
        panel(c, p, s, w, h, safety != null && safety.cameraAhead() && !hasTurn ? OsdSkin.STYLE_WARNING : OsdSkin.STYLE_PLAIN);
        int x = G;
        if (hasRoad) {   // the road ahead, full height of the card's inside
            p.setStyle(Paint.Style.FILL);
            p.setColor((s.ink & 0x00ffffff) | 0x14000000);
            c.drawRoundRect(new RectF(x, G, x + ROAD_W, h - G), 6, 6, p);
            roadInto(c, p, s, ra, now, x + 2, G + 2, ROAD_W - 4, h - 2 * G - 4);
            x += ROAD_W + COL_GAP;
        }
        int right = w - G - (hasSign ? signW + COL_GAP : 0);
        // the top block is centred in the space above the lane row
        int blockTop = G + (topH - Math.max(textH, hasTurn ? ICON : 0)) / 2;
        if (hasLanes) blockTop = G + Math.max(0, (topH - Math.max(textH, hasTurn ? ICON : 0)) / 2);
        else blockTop = (h - Math.max(textH, hasTurn ? ICON : 0)) / 2;
        int tx = x + iconW;
        float distBase = blockTop + 26, nameBase = distBase + TEXT_LINE + 1, warnBase = (label.length() > 0 && hasTurn ? nameBase + TEXT_LINE : (hasTurn ? nameBase : blockTop + 16));
        if (hasTurn) {
            float iconTop = blockTop + (Math.min(textH, DIST_LINE + TEXT_LINE) - ICON) / 2f;   // centred on the distance + name lines
            turnIcon(c, p, turn, x, Math.max(G, iconTop), ICON, lit, true);
            p.setStyle(Paint.Style.FILL); p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(28); p.setColor(s.ink); c.drawText(fit(p, dist, right - tx), tx, distBase, p);
            p.setTextSize(15);
            if (label.length() > 0) { p.setColor(nameInk); c.drawText(fit(p, label, right - tx), tx, nameBase, p); }
        }
        if (warning != null) {
            p.setStyle(Paint.Style.FILL); p.setTextSize(15); p.setColor(s.warn);
            c.drawText(fit(p, warning, right - (hasTurn ? tx : x)), hasTurn ? tx : x, warnBase, p);
        }
        if (hasLanes) {   // the lane row: centred in the middle column, its bottom on the road box's bottom line
            float rowBottom = h - G, rowTop = rowBottom - LANE_H;
            int dim = (s.ink & 0x00ffffff) | 0x50000000, line = (s.ink & 0x00ffffff) | 0x40000000;
            float lw = Math.min(LANE_W, (right - x) / (float) lanes.count);
            float row0 = x + ((right - x) - lw * lanes.count) / 2f;   // centred in the middle column
            for (int i = 0; i < lanes.count; i++) {
                float lx = row0 + i * lw;
                if (i > 0) { p.setStyle(Paint.Style.FILL); p.setColor(line); for (float yy = rowTop + 2; yy < rowBottom - 2; yy += 7) c.drawRect(lx - 1, yy, lx + 1, yy + 4, p); }
                boolean take = lanes.take(i);
                for (int k = 0; k < 3; k++) {
                    int ic = lanes.icons[i][k];
                    if (ic < 0) continue;
                    laneArrow(c, p, lx + lw / 2, rowBottom - 4, Math.min(lw - 4, 26), NaviLanes.angle(ic), take && lanes.poss[i][k] >= 2 ? lit : dim);
                }
                if (lanes.has(lanes.bus, i)) { p.setStyle(Paint.Style.FILL); p.setColor(0xff3d8bff); c.drawRect(lx + 4, rowBottom - 1, lx + lw - 4, rowBottom + 1, p); }
            }
        }
        if (hasSign) {   // the limit sign with the camera distance under it, centred top to bottom in the card
            float sx = w - G - signW / 2f, r = 21, camGap = 18;
            float pairH = (limit > 0 ? 2 * r : 0) + (cam.length() > 0 ? (limit > 0 ? camGap : 14) : 0);
            float top = (h - pairH) / 2f;
            if (limit > 0) {
                float sy = top + r;
                p.setStyle(Paint.Style.FILL); p.setColor(0xffffffff); c.drawCircle(sx, sy, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * 0.22f); p.setColor(0xffe0201a); c.drawCircle(sx, sy, r - r * 0.11f, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xff111111);
                String num = String.valueOf(limit);
                p.setTextSize(num.length() >= 3 ? 15 : 18); p.setTextAlign(Paint.Align.CENTER);
                c.drawText(num, sx, sy + p.getTextSize() * 0.36f, p);
            }
            if (cam.length() > 0) {
                p.setStyle(Paint.Style.FILL); p.setTextSize(13); p.setColor(s.warn); p.setTextAlign(Paint.Align.CENTER);
                c.drawText(cam, sx, top + pairH - 2, p);
            }
            p.setTextAlign(Paint.Align.LEFT);
        }
        return out;
    }

    /**
     * The speed camera banner drawn from the cluster data, in place of the navigation's camera image (its icon, limit,
     * distance and words are merged into one PNG by the engine and cannot be changed): a camera icon, what it enforces
     * and the distance, and the limit sign. A whole banner like the OEM image, for draw() to give the page's look.
     * Null without a camera ahead. kind is the translated cameraKind().
     */
    public static Bitmap cameraBanner(NaviSafety safety, String kind) {
        if (safety == null || !safety.cameraAhead()) return null;
        int limit = safety.shownLimit();
        String dist = safety.cameraText();
        final int H = 84, G = 14, ICON_W = 56, SIGN = 56;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(24); float kw = p.measureText(kind);
        p.setTextSize(30); float dw = dist.length() > 0 ? p.measureText(dist) : 0;
        int textW = (int) Math.ceil(Math.max(kw, dw));
        int w = G + ICON_W + G + textW + (limit > 0 ? G + SIGN : 0) + G;
        Bitmap out = Bitmap.createBitmap(Math.max(200, w), H, Bitmap.Config.ARGB_8888);
        w = out.getWidth();
        Canvas c = new Canvas(out);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xe6141414);
        c.drawRoundRect(new RectF(1, 1, w - 1, H - 1), 12, 12, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xffff5a3c);
        c.drawRoundRect(new RectF(2, 2, w - 2, H - 2), 11, 11, p);
        // the camera: a body, a lens and a mount, in the warning orange
        float ix = G, iy = (H - 40) / 2f;
        p.setStyle(Paint.Style.FILL); p.setColor(0xffff5a3c);
        c.drawRoundRect(new RectF(ix, iy + 6, ix + 44, iy + 30), 5, 5, p);
        c.drawRect(ix + 8, iy + 2, ix + 20, iy + 8, p);
        Path lens = new Path();
        lens.moveTo(ix + 44, iy + 12); lens.lineTo(ix + 56, iy + 6); lens.lineTo(ix + 56, iy + 30); lens.lineTo(ix + 44, iy + 24); lens.close();
        c.drawPath(lens, p);
        c.drawRect(ix + 18, iy + 30, ix + 24, iy + 40, p);
        p.setColor(0xff141414); c.drawCircle(ix + 22, iy + 18, 7, p);
        p.setColor(0xffff5a3c); c.drawCircle(ix + 22, iy + 18, 4, p);
        float tx = G + ICON_W + G;
        p.setColor(0xffffffff); p.setTextSize(24);
        c.drawText(kind, tx, dist.length() > 0 ? 36 : 52, p);
        if (dist.length() > 0) { p.setColor(0xffffc83c); p.setTextSize(30); c.drawText(dist, tx, 70, p); }
        if (limit > 0) {
            float r = SIGN / 2f, sx = w - G - r, sy = H / 2f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xffffffff); c.drawCircle(sx, sy, r, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * 0.2f); p.setColor(0xffe0201a); c.drawCircle(sx, sy, r - r * 0.1f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xff111111);
            String num = String.valueOf(limit);
            p.setTextSize(num.length() >= 3 ? 20 : 25); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(num, sx, sy + p.getTextSize() * 0.36f, p);
            p.setTextAlign(Paint.Align.LEFT);
        }
        return out;
    }

    /**
     * Neon Drive's turn display, a rally game pace note for the top centre: a big pixel arrow and the distance in a
     * neon box, with chevrons on the side the road turns (none for straight on, arrivals and facilities).
     */
    public static Bitmap turnRally(OsdSkin s, NaviTurn t, int maxWidth) {
        int cell = 2, pad = 3, icon = 14, gap = 3, chev = 13;   // half the first size (user request): blocks of 2
        Paint p = new Paint();
        blockText(p, cell);
        String dist = t.distanceText();
        int textW = (int) Math.ceil(p.measureText(dist));
        int boxW = pad + icon + gap + textW + pad + 1, boxH = pad + icon + pad;
        int lw = Math.min(maxWidth / cell, chev + boxW + chev), lh = boxH + 1;
        Bitmap low = Bitmap.createBitmap(lw + 1, lh + 1, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(low);
        int x0 = (lw - boxW) / 2;
        stepped(c, p, x0 + 1, 1, x0 + boxW, boxH, OsdSkin.NEON_SHADE & 0x99ffffff);
        stepped(c, p, x0, 0, x0 + boxW - 1, boxH - 1, s.fill);
        outline(c, p, x0, 0, x0 + boxW - 1, boxH - 1, s.ghost);
        outline(c, p, x0 + 1, 1, x0 + boxW - 2, boxH - 2, s.edge);
        turnIcon(c, p, t, x0 + pad, pad, icon, OsdSkin.NEON_CYAN, false);
        blockText(p, cell);
        p.setColor(OsdSkin.NEON_YELLOW);
        c.drawText(dist, x0 + pad + icon + gap, Math.round(boxH / 2f + 5), p);
        int side = t.kind == NaviTurn.UTURN ? -1 : t.kind == NaviTurn.ARRIVE || t.kind == NaviTurn.TOLL || t.kind == NaviTurn.REST
                || t.kind == NaviTurn.FERRY || Math.abs(t.angle) < 15 ? 0 : t.angle > 0 ? 1 : -1;
        if (side != 0) {
            int cy = boxH / 2;
            for (int i = 0; i < 3; i++) {   // >>> beside the box, brightest nearest it
                int cx = side > 0 ? x0 + boxW + 1 + i * 4 : x0 - 3 - i * 4;
                p.setColor(i == 0 ? OsdSkin.NEON_YELLOW : i == 1 ? OsdSkin.NEON_ORANGE : OsdSkin.NEON_PINK);
                for (int k = 0; k < 4; k++) {
                    int dx = side > 0 ? k : -k;
                    c.drawRect(cx + dx, cy - 3 + k, cx + dx + 2, cy - 2 + k, p);
                    c.drawRect(cx + dx, cy + 3 - k, cx + dx + 2, cy + 4 - k, p);
                }
            }
        }
        return enlarge(low, cell);
    }

    /** The turn icon in a size x size box at (x, y): arrows, U-turn, roundabout, arrival, ramps, grades, facilities. */
    static void turnIcon(Canvas c, Paint p, NaviTurn t, float x, float y, float size, int color, boolean aa) {
        p.setAntiAlias(aa);
        float sw = Math.max(2, Math.round(size * 0.13f));
        int dim = (color & 0x00ffffff) | 0x66000000;
        p.setStrokeWidth(sw);
        p.setStrokeCap(aa ? Paint.Cap.ROUND : Paint.Cap.SQUARE);
        p.setStrokeJoin(Paint.Join.ROUND);
        float jx = x + size * 0.5f, jy = y + size * 0.5f, bottom = y + size * 0.96f;
        int side = t.side();
        switch (t.kind) {
            case NaviTurn.UTURN: {
                float r = size * 0.17f, cx = x + size * 0.47f, top = y + size * 0.34f;
                stroke(c, p, color);
                Path u = new Path();
                u.moveTo(cx + r, bottom); u.lineTo(cx + r, top);
                u.arcTo(new RectF(cx - r, top - r, cx + r, top + r), 0, -180);
                u.lineTo(cx - r, y + size * 0.62f);
                c.drawPath(u, p);
                head(c, p, cx - r, y + size * 0.62f, 180, size, color);
                break;
            }
            case NaviTurn.ROUNDABOUT: {
                float r = size * 0.17f, cy = y + size * 0.44f;
                stroke(c, p, color);
                p.setStrokeWidth(Math.max(2, Math.round(sw * 0.7f)));
                c.drawCircle(jx, cy, r, p);
                p.setStrokeWidth(sw);
                // going all the way round: the exit leaves just left of the entry (right-hand traffic), not over it
                boolean back = Math.abs(t.angle) > 150;
                float entry = back ? jx + r * 0.55f : jx;
                c.drawLine(entry, bottom, entry, cy + (float) Math.sqrt(r * r - (entry - jx) * (entry - jx)), p);
                double a = Math.toRadians(back ? -155 : t.angle);
                float sx = jx + (float) Math.sin(a) * r, sy = cy - (float) Math.cos(a) * r;
                float ex = jx + (float) Math.sin(a) * size * 0.40f, ey = cy - (float) Math.cos(a) * size * 0.40f;
                c.drawLine(sx, sy, ex, ey, p);
                head(c, p, ex, ey, back ? -155 : t.angle, size, color);
                break;
            }
            case NaviTurn.ARRIVE: {
                float px = jx + side * size * 0.16f, py = y + size * 0.36f, r = size * 0.2f;
                if (side != 0) { stroke(c, p, dim); c.drawLine(jx - side * size * 0.12f, bottom, jx - side * size * 0.12f, y + size * 0.1f, p); }
                fill(c, p, color);
                Path pin = new Path();
                pin.moveTo(px - r * 0.92f, py + r * 0.4f); pin.lineTo(px, y + size * 0.86f); pin.lineTo(px + r * 0.92f, py + r * 0.4f); pin.close();
                c.drawPath(pin, p);
                c.drawCircle(px, py, r, p);
                p.setColor(0xff000000);
                c.drawCircle(px, py, r * 0.42f, p);
                break;
            }
            case NaviTurn.TOLL: {
                stroke(c, p, color);
                p.setStrokeWidth(Math.max(2, Math.round(sw * 0.7f)));
                c.drawRect(x + size * 0.2f, y + size * 0.42f, x + size * 0.46f, y + size * 0.9f, p);
                c.drawLine(x + size * 0.14f, y + size * 0.42f, x + size * 0.52f, y + size * 0.42f, p);
                p.setStrokeWidth(sw);
                c.drawLine(x + size * 0.5f, y + size * 0.6f, x + size * 0.92f, y + size * 0.6f, p);
                fill(c, p, color);
                c.drawRect(x + size * 0.62f, y + size * 0.6f - sw / 2, x + size * 0.72f, y + size * 0.6f + sw / 2, p);
                break;
            }
            case NaviTurn.REST: {
                stroke(c, p, color);
                p.setStrokeWidth(Math.max(2, Math.round(sw * 0.75f)));
                c.drawRect(x + size * 0.2f, y + size * 0.42f, x + size * 0.66f, y + size * 0.88f, p);
                c.drawArc(new RectF(x + size * 0.58f, y + size * 0.5f, x + size * 0.84f, y + size * 0.76f), -90, 180, false, p);
                for (int i = 0; i < 3; i++) c.drawLine(x + size * (0.3f + i * 0.13f), y + size * 0.14f, x + size * (0.3f + i * 0.13f), y + size * 0.32f, p);
                break;
            }
            case NaviTurn.FERRY: {
                fill(c, p, color);
                Path hull = new Path();
                hull.moveTo(x + size * 0.12f, y + size * 0.52f); hull.lineTo(x + size * 0.88f, y + size * 0.52f);
                hull.lineTo(x + size * 0.74f, y + size * 0.72f); hull.lineTo(x + size * 0.26f, y + size * 0.72f); hull.close();
                c.drawPath(hull, p);
                c.drawRect(x + size * 0.36f, y + size * 0.3f, x + size * 0.62f, y + size * 0.52f, p);
                stroke(c, p, dim);
                c.drawLine(x + size * 0.1f, y + size * 0.86f, x + size * 0.9f, y + size * 0.86f, p);
                break;
            }
            default: {
                if (t.kind == NaviTurn.RAMP_IN || t.kind == NaviTurn.RAMP_OUT || t.kind == NaviTurn.HIGHWAY) {
                    stroke(c, p, dim);   // the main road, straight on
                    float mx = side == 0 ? jx - size * 0.24f : jx - side * size * 0.2f;
                    c.drawLine(mx, bottom, mx, y + size * 0.06f, p);
                    if (side == 0) c.drawLine(jx + size * 0.24f, bottom, jx + size * 0.24f, y + size * 0.06f, p);
                }
                if (t.kind == NaviTurn.OVERPASS || t.kind == NaviTurn.UNDERPASS) {
                    stroke(c, p, dim);
                    float by = y + size * 0.56f;
                    if (t.kind == NaviTurn.OVERPASS) {   // bridge rails across the way
                        c.drawLine(x + size * 0.08f, by - size * 0.1f, x + size * 0.92f, by - size * 0.1f, p);
                        c.drawLine(x + size * 0.08f, by + size * 0.1f, x + size * 0.92f, by + size * 0.1f, p);
                    } else {   // the tunnel mouth
                        c.drawArc(new RectF(x + size * 0.2f, by - size * 0.24f, x + size * 0.8f, by + size * 0.36f), 180, 180, false, p);
                    }
                }
                stroke(c, p, color);
                float sx = t.kind == NaviTurn.RAMP_IN && side != 0 ? jx + side * size * 0.24f : jx;
                double a = Math.toRadians(t.kind == NaviTurn.RAMP_IN ? 0 : t.angle);
                float len = size * 0.34f;
                if (Math.abs(t.angle) > 100 && t.kind != NaviTurn.RAMP_IN) { jy = y + size * 0.36f; len = size * 0.32f; }   // sharp: turn higher, clear of the stem
                float ex = jx + (float) Math.sin(a) * len, ey = jy - (float) Math.cos(a) * len;
                Path w = new Path();
                w.moveTo(sx, bottom);
                w.lineTo(jx, jy + (t.kind == NaviTurn.RAMP_IN && side != 0 ? size * 0.08f : 0));
                w.lineTo(ex, ey);
                c.drawPath(w, p);
                head(c, p, ex, ey, t.kind == NaviTurn.RAMP_IN ? 0 : t.angle, size, color);
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(0);
    }

    private static void stroke(Canvas c, Paint p, int color) { p.setStyle(Paint.Style.STROKE); p.setColor(color); }

    private static void fill(Canvas c, Paint p, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); }

    /** A filled arrowhead with its tip beyond (x, y) along the angle. */
    private static void head(Canvas c, Paint p, float x, float y, float angle, float size, int color) {
        double a = Math.toRadians(angle);
        float dx = (float) Math.sin(a), dy = -(float) Math.cos(a), len = size * 0.24f, half = size * 0.17f;
        float tx = x + dx * len * 0.55f, ty = y + dy * len * 0.55f, bx = x - dx * len * 0.45f, by = y - dy * len * 0.45f;
        Path h = new Path();
        h.moveTo(tx, ty);
        h.lineTo(bx - dy * half, by + dx * half);
        h.lineTo(bx + dy * half, by - dx * half);
        h.close();
        Paint.Style st = p.getStyle();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(h, p);
        p.setStyle(st);
    }

    private static int blend(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xff000000 | (int) (ar + (br - ar) * t) << 16 | (int) (ag + (bg - ag) * t) << 8 | (int) (ab + (bb - ab) * t);
    }

    private static int lighten(int c, float t) { return blend(c, 0xffffffff, t); }

    private static String fit(Paint p, String s, float room) {
        if (p.measureText(s) <= room) return s;
        int n = s.length();
        while (n > 0 && p.measureText(s.substring(0, n) + "…") > room) n--;
        return s.substring(0, n) + "…";
    }
}
