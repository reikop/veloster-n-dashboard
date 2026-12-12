package com.veloster.vehicle;

import java.util.Arrays;
import com.veloster.vehicle.TapePalette.Stock;

public final class TapePaletteTest {
    private static TapePalette cover(int base,int accent,int size){
        int[] pixels=new int[1024];
        Arrays.fill(pixels,base);
        Arrays.fill(pixels,0,size,accent);
        return TapePalette.choose(pixels);
    }

    public static void main(String[] args){
        int[] colors={0xffff0020,0xffff7626,0xffffda00,0xff99dd00,0xff0dc448,0xff00efc3,0xff16c6ff,
                      0xff1830eb,0xff8838fe,0xffff19b0,0xff8c542c,0xff080708,0xff989799,0xfffbfafb};
        Stock[] expected={Stock.RED,Stock.ORANGE,Stock.GOLD,Stock.LIME,Stock.GREEN,Stock.TURQUOISE,Stock.SKY,
                          Stock.BLUE,Stock.VIOLET,Stock.PINK,Stock.COPPER,Stock.BLACK,Stock.SILVER,Stock.WHITE};
        for(int i=0;i<colors.length;i++){
            TapePalette p=cover(colors[i],0xfffc3219,24);
            assert p.stock==expected[i]:expected[i]+" vs "+p.stock;
            assert p.samePrint(cover(colors[i],0xff05da8f,35));
            assert p.paper!=p.ink;
        }
        assert TapePalette.choose(new int[1024])==null;
        assert cover(0x00000000,0xff1830eb,72).stock==Stock.BLUE;
        assert cover(0xfff7f6f4,0xff000000,300).stock==Stock.WHITE;
        assert cover(0xff060608,0xffffffff,200).stock==Stock.BLACK;
        assert cover(0xffe31020,0xffff0b03,510).stock==Stock.RED;
        assert cover(0xff344b73,0xffff0000,260).stock==Stock.BLUE;
        TapePalette navy=cover(0xff102858,0xfffc7621,240);
        assert navy.stock==Stock.BLUE&&navy.accent==Stock.ORANGE.dye;
        assert !navy.samePrint(cover(0xff102858,0xffd843b0,240));
        TapePalette pastel=cover(0xffa0beff,0xfffc7621,240);
        assert pastel.stock==Stock.BLUE&&pastel.paper!=navy.paper;
        assert pastel.ink!=navy.ink;
        assert pastel.paper==cover(0xffa0beff,0xff1a1a1a,240).paper;
        assert cover(0xffffff00,0xffffffff,60).paper==Stock.GOLD.dye;
        assert !navy.samePrint(null);
        System.out.println("PASS cassette: 14 stocks, chroma, area, opacity, second ink, paper tone, contrast and print identity");
    }
}
