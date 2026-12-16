package com.veloster.dashboard;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.SecureRandom;

/** NIST P-256 ECDH and ECDSA in plain Java (Android 4.2 has no dependable EC provider). */
final class P256 {
    static final BigInteger P=new BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff",16);
    static final BigInteger N=new BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551",16);
    static final BigInteger B=new BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b",16);
    static final BigInteger GX=new BigInteger("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296",16);
    static final BigInteger GY=new BigInteger("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5",16);
    private static final BigInteger THREE=BigInteger.valueOf(3);

    private P256(){}

    /** Jacobian point; z==0 is infinity. */
    private static final class J {
        final BigInteger x,y,z;
        J(BigInteger x,BigInteger y,BigInteger z){this.x=x;this.y=y;this.z=z;}
        boolean infinity(){return z.signum()==0;}
    }
    private static final J INF=new J(BigInteger.ONE,BigInteger.ONE,BigInteger.ZERO);

    private static BigInteger m(BigInteger v){return v.mod(P);}

    private static J dbl(J p){
        if(p.infinity()||p.y.signum()==0)return INF;
        // a=-3: M=3(X-Z^2)(X+Z^2)
        BigInteger z2=m(p.z.multiply(p.z));
        BigInteger mm=m(THREE.multiply(p.x.subtract(z2)).multiply(p.x.add(z2)));
        BigInteger y2=m(p.y.multiply(p.y));
        BigInteger s=m(p.x.multiply(y2).shiftLeft(2));
        BigInteger x3=m(mm.multiply(mm).subtract(s.shiftLeft(1)));
        BigInteger y3=m(mm.multiply(s.subtract(x3)).subtract(y2.multiply(y2).shiftLeft(3)));
        BigInteger z3=m(p.y.multiply(p.z).shiftLeft(1));
        return new J(x3,y3,z3);
    }

    private static J add(J p,J q){
        if(p.infinity())return q;
        if(q.infinity())return p;
        BigInteger z1z1=m(p.z.multiply(p.z)),z2z2=m(q.z.multiply(q.z));
        BigInteger u1=m(p.x.multiply(z2z2)),u2=m(q.x.multiply(z1z1));
        BigInteger s1=m(p.y.multiply(q.z).multiply(z2z2)),s2=m(q.y.multiply(p.z).multiply(z1z1));
        BigInteger h=m(u2.subtract(u1)),r=m(s2.subtract(s1));
        if(h.signum()==0)return r.signum()==0?dbl(p):INF;
        BigInteger h2=m(h.multiply(h)),h3=m(h2.multiply(h)),u1h2=m(u1.multiply(h2));
        BigInteger x3=m(r.multiply(r).subtract(h3).subtract(u1h2.shiftLeft(1)));
        BigInteger y3=m(r.multiply(u1h2.subtract(x3)).subtract(s1.multiply(h3)));
        BigInteger z3=m(p.z.multiply(q.z).multiply(h));
        return new J(x3,y3,z3);
    }

    private static J mul(BigInteger k,BigInteger x,BigInteger y){
        J base=new J(x,y,BigInteger.ONE),r=INF;
        for(int i=k.bitLength()-1;i>=0;i--){
            r=dbl(r);
            if(k.testBit(i))r=add(r,base);
        }
        return r;
    }

    private static BigInteger[] affine(J p){
        if(p.infinity())throw new IllegalArgumentException("infinity");
        BigInteger zi=p.z.modInverse(P),zi2=m(zi.multiply(zi));
        return new BigInteger[]{m(p.x.multiply(zi2)),m(p.y.multiply(zi2).multiply(zi))};
    }

    static boolean onCurve(BigInteger x,BigInteger y){
        if(x.signum()<0||y.signum()<0||x.compareTo(P)>=0||y.compareTo(P)>=0)return false;
        BigInteger left=m(y.multiply(y));
        BigInteger right=m(x.multiply(x).multiply(x).subtract(THREE.multiply(x)).add(B));
        return left.equals(right);
    }

    static BigInteger randomScalar(SecureRandom random){
        while(true){
            byte[] b=new byte[32];random.nextBytes(b);
            BigInteger k=new BigInteger(1,b);
            if(k.signum()>0&&k.compareTo(N)<0)return k;
        }
    }

    /** Uncompressed 65-byte public point of d*G. */
    static byte[] publicKey(BigInteger d){
        BigInteger[] a=affine(mul(d,GX,GY));
        byte[] out=new byte[65];out[0]=4;
        put(a[0],out,1);put(a[1],out,33);
        return out;
    }

    /** ECDH x-coordinate (32 bytes) with a validated peer point. */
    static byte[] agree(BigInteger d,byte[] peer){
        if(peer==null||peer.length!=65||peer[0]!=4)throw new IllegalArgumentException("point");
        BigInteger x=new BigInteger(1,slice(peer,1,32)),y=new BigInteger(1,slice(peer,33,32));
        if(!onCurve(x,y))throw new IllegalArgumentException("point");
        byte[] out=new byte[32];
        put(affine(mul(d,x,y))[0],out,0);
        return out;
    }

    /** ECDSA-SHA256 signature in DER. */
    static byte[] sign(BigInteger d,byte[] message,SecureRandom random){
        BigInteger z;
        try{z=new BigInteger(1,MessageDigest.getInstance("SHA-256").digest(message));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        while(true){
            BigInteger k=randomScalar(random);
            BigInteger r=affine(mul(k,GX,GY))[0].mod(N);
            if(r.signum()==0)continue;
            BigInteger s=k.modInverse(N).multiply(z.add(r.multiply(d))).mod(N);
            if(s.signum()==0)continue;
            return der(r,s);
        }
    }

    /** One-use ephemeral ECDH key and ECDSA nonce, computed before a handshake needs them. */
    static final class Spare{
        final BigInteger ephemeral;final byte[] point;
        private final BigInteger r,kInverse;
        private boolean used;
        Spare(SecureRandom random){
            ephemeral=randomScalar(random);point=publicKey(ephemeral);
            BigInteger k,rr;
            do{k=randomScalar(random);rr=affine(mul(k,GX,GY))[0].mod(N);}while(rr.signum()==0);
            r=rr;kInverse=k.modInverse(N);
        }
        /** ECDSA-SHA256 with the stored nonce. A nonce is never used twice. */
        synchronized byte[] sign(BigInteger d,byte[] message,SecureRandom random){
            if(used)throw new IllegalStateException("nonce used");
            used=true;
            BigInteger z;
            try{z=new BigInteger(1,MessageDigest.getInstance("SHA-256").digest(message));}
            catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
            BigInteger s=kInverse.multiply(z.add(r.multiply(d))).mod(N);
            return s.signum()==0?P256.sign(d,message,random):der(r,s);
        }
    }

    /** For tests: verify an ECDSA-SHA256 DER signature. */
    static boolean verify(byte[] pub,byte[] message,BigInteger r,BigInteger s)throws Exception{
        BigInteger x=new BigInteger(1,slice(pub,1,32)),y=new BigInteger(1,slice(pub,33,32));
        BigInteger z=new BigInteger(1,MessageDigest.getInstance("SHA-256").digest(message));
        BigInteger w=s.modInverse(N);
        J p=add(mul(z.multiply(w).mod(N),GX,GY),mul(r.multiply(w).mod(N),x,y));
        return affine(p)[0].mod(N).equals(r);
    }

    private static byte[] der(BigInteger r,BigInteger s){
        byte[] rb=r.toByteArray(),sb=s.toByteArray();
        byte[] out=new byte[6+rb.length+sb.length];
        out[0]=0x30;out[1]=(byte)(4+rb.length+sb.length);
        out[2]=2;out[3]=(byte)rb.length;System.arraycopy(rb,0,out,4,rb.length);
        out[4+rb.length]=2;out[5+rb.length]=(byte)sb.length;System.arraycopy(sb,0,out,6+rb.length,sb.length);
        return out;
    }
    private static void put(BigInteger v,byte[] out,int at){
        byte[] b=v.toByteArray();
        int n=Math.min(b.length,32);
        System.arraycopy(b,b.length-n,out,at+32-n,n);
    }
    static byte[] slice(byte[] b,int at,int n){byte[] o=new byte[n];System.arraycopy(b,at,o,0,n);return o;}
}
