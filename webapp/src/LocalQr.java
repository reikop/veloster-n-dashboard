package com.veloster.dashboard;

/** QR Model 2, version 2-L, byte mode, mask 0. The capacity is 32 ASCII bytes.
 *  The caller supplies the four-module quiet zone around this 25 x 25 matrix. */
final class LocalQr {
    static final int SIZE=25;
    static final String FIXED="http://veloster.local:8787";
    /** The installed N Drive; it finds the head unit over WebRTC. */
    static final String APP="https://reikop.io/n-web/";
    // version 2-L (25 x 25, 34 data + 10 parity codewords) or 4-L (33 x 33, 80 + 20), byte mode, mask 0
    private final int size,data,ecc,align;
    private final byte[] modules;
    private final boolean[] fixed;
    private int cursor;
    private final int[] words;
    private LocalQr(int version){
        size=version==2?25:33;data=version==2?34:80;ecc=version==2?10:20;align=version==2?18:26;
        modules=new byte[size*size];fixed=new boolean[size*size];words=new int[data+ecc];
    }
    static byte[] encode(String url){
        if(url.length()>78||(!FIXED.equals(url)&&!APP.equals(url)&&!url.matches("http://[0-9.]{7,15}:[0-9]{1,5}")
                &&!url.matches("https://reikop\\.io/n-web/#n[A-Za-z0-9_-]{6}([A-Za-z0-9_-]{22})?")))
            throw new IllegalArgumentException();
        return new LocalQr(url.length()<=32?2:4).make(url);
    }
    private static final String B64="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    /** N Drive with this navi's tethering IPv4 in the fragment (#n + 6 base64url characters, exactly 32 in all): the
     *  phone that scans it keeps the address and tries it first, whatever range its tethering uses. Not an IPv4
     *  address: the plain app link. */
    static String app(java.net.InetAddress local){return app(local,null);}
    /** The same, followed by the navi's where.php key (32 hex = 22 base64url characters): the phone can ask the site for
     *  the navi's address from the first scan on, even after the tethering range changes. */
    static String app(java.net.InetAddress local,String keyHex){
        if(!(local instanceof java.net.Inet4Address))return APP;
        byte[] b=local.getAddress();
        StringBuilder s=new StringBuilder(APP).append("#n");
        s.append(base64(b));
        if(keyHex!=null&&keyHex.matches("[0-9a-f]{32}")){
            byte[] k=new byte[16];
            for(int i=0;i<16;i++)k[i]=(byte)Integer.parseInt(keyHex.substring(i*2,i*2+2),16);
            s.append(base64(k));
        }
        return s.toString();
    }
    /** base64url without padding. */
    static String base64(byte[] b){
        StringBuilder s=new StringBuilder();
        int bits=0,acc=0;
        for(byte x:b){acc=(acc<<8)|(x&255);bits+=8;while(bits>=6){bits-=6;s.append(B64.charAt((acc>>>bits)&63));}}
        if(bits>0)s.append(B64.charAt((acc<<(6-bits))&63));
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
        int[] poly=new int[ecc+1];poly[0]=1;int root=1;
        for(int i=0;i<ecc;i++){
            for(int j=i+1;j>0;j--)poly[j]^=mul(poly[j-1],root);
            root=mul(root,2);
        }
        for(int i=0;i<data;i++){
            int factor=words[i]^words[data];
            for(int j=0;j<ecc;j++)words[data+j]=(j==ecc-1?0:words[data+1+j])^mul(poly[j+1],factor);
        }
    }
    private void set(int x,int y,boolean dark){
        if(x<0||x>=size||y<0||y>=size)return;
        int i=y*size+x;fixed[i]=true;modules[i]=(byte)(dark?1:0);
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
        append(0,Math.min(4,data*8-cursor));
        for(int i=(cursor+7)/8;i<data;i++)words[i]=((i-(cursor+7)/8)&1)==0?0xec:0x11;
        parity();
        for(int i=0;i<size;i++){set(i,6,i%2==0);set(6,i,i%2==0);}
        square(3,3,true);square(size-4,3,true);square(3,size-4,true);square(align,align,false);
        for(int i=0;i<15;i++){
            boolean b=((0x77c4>>i)&1)!=0;
            if(i<8)set(8,i<6?i:i+1,b);else set(i==8?7:14-i,8,b);
            if(i<8)set(size-1-i,8,b);else set(8,size-15+i,b);
        }
        set(8,size-8,true);
        int bit=0,total=(data+ecc)*8;
        boolean up=true;
        for(int right=size-1;right>0;right-=2){
            if(right==6)right--;
            for(int row=0;row<size;row++)for(int j=0;j<2;j++){
                int x=right-j,y=up?size-1-row:row,idx=y*size+x;
                if(fixed[idx])continue;
                int value=bit<total?((words[bit/8]>>>(7-bit%8))&1):0;
                modules[idx]=(byte)(value^(((x+y)&1)==0?1:0));bit++;
            }
            up=!up;
        }
        if(bit!=total+7)throw new IllegalStateException("QR size");
        return modules;
    }
}
