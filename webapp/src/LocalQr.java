package com.veloster.dashboard;

/** QR Model 2, version 2-L, byte mode, mask 0. The capacity is 32 ASCII bytes.
 *  The caller supplies the four-module quiet zone around this 25 x 25 matrix. */
final class LocalQr {
    static final int SIZE=25;
    static final String FIXED="http://veloster.local:8787";
    /** The installed N Drive; it finds the head unit over WebRTC. */
    static final String APP="https://reikop.io/n-web/";
    private final byte[] modules=new byte[SIZE*SIZE];
    private final boolean[] fixed=new boolean[SIZE*SIZE];
    private int cursor;
    private final int[] words=new int[44]; // one RS block: 34 data, 10 parity
    static byte[] encode(String url){
        if(url.length()>32||(!FIXED.equals(url)&&!APP.equals(url)&&!url.matches("http://[0-9.]{7,15}:[0-9]{1,5}")
                &&!url.matches("https://reikop\\.io/n-web/#n[A-Za-z0-9_-]{6}")))
            throw new IllegalArgumentException();
        return new LocalQr().make(url);
    }
    /** N Drive with this navi's tethering IPv4 in the fragment (#n + 6 base64url characters, exactly 32 in all): the
     *  phone that scans it keeps the address and tries it first, whatever range its tethering uses. Not an IPv4
     *  address: the plain app link. */
    static String app(java.net.InetAddress local){
        if(!(local instanceof java.net.Inet4Address))return APP;
        byte[] b=local.getAddress();
        String abc="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
        long v=((b[0]&255L)<<24|(b[1]&255L)<<16|(b[2]&255L)<<8|(b[3]&255L))<<4;   // 32 bits, padded to 36
        StringBuilder s=new StringBuilder(APP).append("#n");
        for(int shift=30;shift>=0;shift-=6)s.append(abc.charAt((int)(v>>>shift)&63));
        return s.toString();
    }
    private void append(int value,int bits){
        while(--bits>=0){
            words[cursor/8]|=((value>>>bits)&1)<<(7-cursor%8);
            cursor++;
        }
    }
    private static int mul(int a,int b){
        int r=0;
        for(;b!=0;b>>>=1){
            if((b&1)!=0)r^=a;
            a=(a<<1)^((a&128)==0?0:0x11d);
        }
        return r;
    }
    private void parity(){
        int[] poly={1,0,0,0,0,0,0,0,0,0,0};int root=1;
        for(int i=0;i<10;i++){
            for(int j=i+1;j>0;j--)poly[j]^=mul(poly[j-1],root);
            root=mul(root,2);
        }
        for(int i=0;i<34;i++){
            int factor=words[i]^words[34];
            for(int j=0;j<10;j++)words[34+j]=(j==9?0:words[35+j])^mul(poly[j+1],factor);
        }
    }
    private void set(int x,int y,boolean dark){
        if(x<0||x>=SIZE||y<0||y>=SIZE)return;
        int i=y*SIZE+x;fixed[i]=true;modules[i]=(byte)(dark?1:0);
    }
    private void square(int x,int y,boolean finder){
        int r=finder?4:2;
        for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){
            int d=Math.max(Math.abs(i),Math.abs(j));
            set(x+i,y+j,finder?d!=2&&d!=4:d!=1);
        }
    }
    private byte[] make(String url){
        append(4,4);append(url.length(),8);
        for(int i=0;i<url.length();i++)append(url.charAt(i),8);
        append(0,4);
        for(int i=cursor/8;i<34;i++)words[i]=((i-cursor/8)&1)==0?0xec:0x11;
        parity();
        for(int i=0;i<SIZE;i++){set(i,6,i%2==0);set(6,i,i%2==0);}
        square(3,3,true);square(21,3,true);square(3,21,true);square(18,18,false);
        for(int i=0;i<15;i++){
            boolean b=((0x77c4>>i)&1)!=0;
            if(i<8)set(8,i<6?i:i+1,b);else set(i==8?7:14-i,8,b);
            if(i<8)set(24-i,8,b);else set(8,10+i,b);
        }
        set(8,17,true);
        int bit=0;
        boolean up=true;
        for(int right=24;right>0;right-=2){
            if(right==6)right--;
            for(int row=0;row<SIZE;row++)for(int j=0;j<2;j++){
                int x=right-j,y=up?24-row:row,idx=y*SIZE+x;
                if(fixed[idx])continue;
                int value=bit<352?((words[bit/8]>>>(7-bit%8))&1):0;
                modules[idx]=(byte)(value^(((x+y)&1)==0?1:0));bit++;
            }
            up=!up;
        }
        if(bit!=359)throw new IllegalStateException("QR size");
        return modules;
    }
}
