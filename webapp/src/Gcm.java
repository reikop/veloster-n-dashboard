package com.veloster.dashboard;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;

/** AES-GCM with a 12-byte nonce and 16-byte tag, built on AES/ECB (always present on Android 4.2). */
final class Gcm {
    private final Cipher aes;
    private final long h0,h1;

    Gcm(byte[] key)throws GeneralSecurityException{
        aes=Cipher.getInstance("AES/ECB/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));
        byte[] h=aes.doFinal(new byte[16]);
        h0=be(h,0);h1=be(h,8);
    }

    /** Returns ciphertext||tag. */
    synchronized byte[] seal(byte[] nonce,byte[] aad,byte[] plain,int off,int len)throws GeneralSecurityException{
        byte[] out=new byte[len+16];
        ctr(nonce,plain,off,len,out);
        tag(nonce,aad,out,len,out,len);
        return out;
    }

    /** Returns plaintext, or null when the tag does not match. */
    synchronized byte[] open(byte[] nonce,byte[] aad,byte[] sealed,int off,int len)throws GeneralSecurityException{
        if(len<16)return null;
        int n=len-16;
        byte[] cipher=new byte[n];System.arraycopy(sealed,off,cipher,0,n);
        byte[] expect=new byte[16];
        tag(nonce,aad,cipher,n,expect,0);
        int diff=0;
        for(int i=0;i<16;i++)diff|=expect[i]^sealed[off+n+i];
        if(diff!=0)return null;
        byte[] plain=new byte[n];
        ctr(nonce,cipher,0,n,plain);
        return plain;
    }

    private void ctr(byte[] nonce,byte[] in,int off,int len,byte[] out)throws GeneralSecurityException{
        byte[] counter=new byte[16];System.arraycopy(nonce,0,counter,0,12);
        int c=2;
        for(int i=0;i<len;i+=16){
            counter[12]=(byte)(c>>>24);counter[13]=(byte)(c>>>16);counter[14]=(byte)(c>>>8);counter[15]=(byte)c;c++;
            byte[] ks=aes.doFinal(counter);
            int n=Math.min(16,len-i);
            for(int j=0;j<n;j++)out[i+j]=(byte)(in[off+i+j]^ks[j]);
        }
    }

    private void tag(byte[] nonce,byte[] aad,byte[] cipher,int n,byte[] out,int at)throws GeneralSecurityException{
        long[] y={0,0};
        absorb(y,aad,aad.length);
        absorb(y,cipher,n);
        long bitsA=(long)aad.length*8,bitsC=(long)n*8;
        mul(y,bitsA,bitsC);
        byte[] j0=new byte[16];System.arraycopy(nonce,0,j0,0,12);j0[15]=1;
        byte[] e=aes.doFinal(j0);
        for(int i=0;i<8;i++){
            out[at+i]=(byte)(e[i]^(y[0]>>>(56-8*i)));
            out[at+8+i]=(byte)(e[8+i]^(y[1]>>>(56-8*i)));
        }
    }

    private void absorb(long[] y,byte[] data,int n){
        for(int i=0;i<n;i+=16){
            byte[] block=new byte[16];
            System.arraycopy(data,i,block,0,Math.min(16,n-i));
            mul(y,be(block,0),be(block,8));
        }
    }

    /** y = (y ^ x) * H in GF(2^128), GCM bit order. */
    private void mul(long[] y,long x0,long x1){
        long a0=y[0]^x0,a1=y[1]^x1;
        long z0=0,z1=0,v0=h0,v1=h1;
        for(int i=0;i<128;i++){
            long bit=i<64?(a0>>>(63-i))&1:(a1>>>(127-i))&1;
            if(bit!=0){z0^=v0;z1^=v1;}
            boolean lsb=(v1&1)!=0;
            v1=(v1>>>1)|(v0<<63);v0>>>=1;
            if(lsb)v0^=0xe100000000000000L;
        }
        y[0]=z0;y[1]=z1;
    }

    private static long be(byte[] b,int at){
        long v=0;for(int i=0;i<8;i++)v=(v<<8)|(b[at+i]&255);return v;
    }
}
