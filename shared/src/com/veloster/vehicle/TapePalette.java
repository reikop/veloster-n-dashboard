package com.veloster.vehicle;

/** Colour separation for the cassette print. Pure Java, independent of the decoder and of dashboard themes. */
final class TapePalette {
    enum Motif { STRIPES, SUN, BARS, WAVE, ORBIT, CHROME }
    enum Stock {
        RED      (0xce2636, 0xffbb58, Motif.STRIPES),
        ORANGE   (0xfc6824, 0xffdc68, Motif.SUN),
        GOLD     (0xffc431, 0xf26329, Motif.SUN),
        LIME     (0xabda42, 0x35bd9d, Motif.BARS),
        GREEN    (0x16ad69, 0xc7eb62, Motif.BARS),
        TURQUOISE(0x13c7ae, 0xa0f5d2, Motif.WAVE),
        SKY      (0x37bcec, 0x87f4e9, Motif.WAVE),
        BLUE     (0x2f5ad0, 0x5ce0fe, Motif.STRIPES),
        VIOLET   (0x8545c7, 0xf48ac9, Motif.ORBIT),
        PINK     (0xf04e96, 0xffcf95, Motif.ORBIT),
        COPPER   (0xa5542e, 0xf6c483, Motif.SUN),
        BLACK    (0x252830, 0xc1c3c2, Motif.CHROME),
        SILVER   (0xb1b6bb, 0xe8e9e7, Motif.CHROME),
        WHITE    (0xf0ede6, 0x989fa8, Motif.CHROME);

        final int dye, accent;
        final Motif motif;
        Stock(int dye,int accent,Motif motif){
            this.dye=0xff000000|dye;
            this.accent=0xff000000|accent;
            this.motif=motif;
        }
    }

    private static final Stock[] STOCKS=Stock.values();
    final Stock stock;
    final int paper,ink,trim,stripe,accent,marker;

    private TapePalette(Stock stock,int tone,int accent){
        this.stock=stock;
        this.accent=accent;
        marker=mix(accent,0xffffede0,25);
        // Put the same dye on smoked or pale stock depending on the cover's value.
        paper=tone<0?mix(stock.dye,0xff090e1b,45):tone>0?mix(stock.dye,0xfffff8ed,48):stock.dye;
        ink=light(paper)?0xff111722:0xfffffaec;
        trim=mix(0xff080c16,stock.dye,19);
        stripe=stock==Stock.BLACK?0xff767f89:stock.dye;
    }

    static int mix(int a,int b,int percent){
        int f=100-percent;
        int r=((a>>16&255)*f+(b>>16&255)*percent)/100;
        int g=((a>>8&255)*f+(b>>8&255)*percent)/100;
        int bl=((a&255)*f+(b&255)*percent)/100;
        return 0xff000000|r<<16|g<<8|bl;
    }

    private static double linear(int channel){
        double v=channel/255.0;
        return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);
    }
    private static boolean light(int rgb){
        return .2126*linear(rgb>>16&255)+.7152*linear(rgb>>8&255)+.0722*linear(rgb&255)>.185;
    }

    private static Stock family(int hue,int value){
        if(hue<14||hue>=347)return Stock.RED;
        if(hue<44&&value<164)return Stock.COPPER;
        if(hue<40)return Stock.ORANGE;
        if(hue<70)return Stock.GOLD;
        if(hue<101)return Stock.LIME;
        if(hue<159)return Stock.GREEN;
        if(hue<185)return Stock.TURQUOISE;
        if(hue<207)return Stock.SKY;
        if(hue<254)return Stock.BLUE;
        if(hue<298)return Stock.VIOLET;
        return Stock.PINK;
    }

    /** A small vivid logo must not recolour a whole sleeve. Group similar hues before scoring their area. */
    static TapePalette choose(int[] pixels){
        int[] score=new int[STOCKS.length],count=new int[STOCKS.length],value=new int[STOCKS.length];
        int[] white=new int[STOCKS.length];
        int total=0,colour=0,dark=0,light=0;
        for(int pixel:pixels){
            if((pixel>>>24)<128)continue;
            int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
            int high=Math.max(r,Math.max(g,b)),low=Math.min(r,Math.min(g,b)),span=high-low;
            total++;
            int grey=(r*2+g*5+b)/8;
            if(grey<84)dark++;
            if(grey>=186)light++;
            if(high<26||span<14||span*6<high)continue;
            int hue=high==r?60*(g-b)/span:high==g?120+60*(b-r)/span:240+60*(r-g)/span;
            int i=family(hue<0?hue+360:hue,high).ordinal();
            // Favour the larger area. Chroma breaks close ties without letting a small logo take over.
            score[i]+=240+span/2;
            value[i]+=high;
            white[i]+=low;
            count[i]++;
            colour++;
        }
        if(total==0)return null;
        if(colour*7<total){
            // A median avoids pulling white stock to grey just because it has black lettering.
            Stock stock=dark*2>total?Stock.BLACK:light*2>total?Stock.WHITE:Stock.SILVER;
            return new TapePalette(stock,0,stock.accent);
        }
        int first=0;
        for(int i=1;i<score.length;i++)if(score[i]>score[first])first=i;
        Stock stock=STOCKS[first];
        // A second ink should be visibly distinct, not the same colour on the far side of a bin boundary.
        int accent=stock.accent,best=0;
        for(int i=0;i<score.length;i++)if(i!=first&&count[i]*12>=total&&score[i]>best){
            int a=stock.dye,b=STOCKS[i].dye;
            int dr=(a>>16&255)-(b>>16&255),dg=(a>>8&255)-(b>>8&255),db=(a&255)-(b&255);
            if(dr*dr+dg*dg+db*db<125*125)continue;
            accent=b;
            best=score[i];
        }
        // Choose the paper from the winning family alone. A dark accent should not darken a pastel label.
        int level=value[first]/count[first];
        boolean pastel=level>205&&white[first]/count[first]>=110;
        return new TapePalette(stock,level<125?-1:pastel?1:0,accent);
    }

    boolean samePrint(TapePalette other){
        return other!=null&&other.stock==stock&&other.paper==paper&&other.accent==accent;
    }
}
