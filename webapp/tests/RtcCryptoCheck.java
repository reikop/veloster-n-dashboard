package com.veloster.dashboard;

import java.math.BigInteger;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Cross-checks the plain-Java WebRTC crypto against the JDK providers. */
public final class RtcCryptoCheck {
    public static void main(String[] a)throws Exception{
        SecureRandom r=new SecureRandom();
        for(int round=0;round<50;round++){
            byte[] key=new byte[16],nonce=new byte[12],aad=new byte[13],plain=new byte[r.nextInt(3000)];
            r.nextBytes(key);r.nextBytes(nonce);r.nextBytes(aad);r.nextBytes(plain);
            byte[] mine=new Gcm(key).seal(nonce,aad,plain,0,plain.length);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));c.updateAAD(aad);
            if(!Arrays.equals(mine,c.doFinal(plain)))throw new AssertionError("gcm seal");
            if(!Arrays.equals(plain,new Gcm(key).open(nonce,aad,mine,0,mine.length)))throw new AssertionError("gcm open");
            mine[r.nextInt(mine.length)]^=1;
            if(new Gcm(key).open(nonce,aad,mine,0,mine.length)!=null)throw new AssertionError("gcm tamper");
        }
        KeyPairGenerator g=KeyPairGenerator.getInstance("EC");g.initialize(new ECGenParameterSpec("secp256r1"));
        for(int round=0;round<10;round++){
            KeyPair jdk=g.generateKeyPair();
            ECPoint w=((ECPublicKey)jdk.getPublic()).getW();
            byte[] jpub=new byte[65];jpub[0]=4;
            put(w.getAffineX(),jpub,1);put(w.getAffineY(),jpub,33);
            BigInteger d=P256.randomScalar(r);
            byte[] mine=P256.agree(d,jpub);
            byte[] pub=P256.publicKey(d);
            KeyFactory kf=KeyFactory.getInstance("EC");
            ECParameterSpec spec=((ECPublicKey)jdk.getPublic()).getParams();
            PublicKey myPub=kf.generatePublic(new ECPublicKeySpec(new ECPoint(new BigInteger(1,P256.slice(pub,1,32)),new BigInteger(1,P256.slice(pub,33,32))),spec));
            KeyAgreement ka=KeyAgreement.getInstance("ECDH");ka.init(jdk.getPrivate());ka.doPhase(myPub,true);
            if(!Arrays.equals(mine,ka.generateSecret()))throw new AssertionError("ecdh");
            byte[] msg=new byte[100];r.nextBytes(msg);
            Signature v=Signature.getInstance("SHA256withECDSA");v.initVerify(myPub);v.update(msg);
            if(!v.verify(P256.sign(d,msg,r)))throw new AssertionError("ecdsa");
            // Precomputed key and nonce: JDK verifies the signature and agrees on the secret.
            P256.Spare spare=new P256.Spare(r);
            v.initVerify(myPub);v.update(msg);
            if(!v.verify(spare.sign(d,msg,r)))throw new AssertionError("spare ecdsa");
            try{spare.sign(d,msg,r);throw new AssertionError("nonce reused");}catch(IllegalStateException expected){}
            PublicKey sparePub=kf.generatePublic(new ECPublicKeySpec(new ECPoint(new BigInteger(1,P256.slice(spare.point,1,32)),new BigInteger(1,P256.slice(spare.point,33,32))),spec));
            ka.init(jdk.getPrivate());ka.doPhase(sparePub,true);
            if(!Arrays.equals(P256.agree(spare.ephemeral,jpub),ka.generateSecret()))throw new AssertionError("spare ecdh");
        }
        byte[] bad=new byte[65];bad[0]=4;bad[1]=1;
        try{P256.agree(BigInteger.ONE,bad);throw new AssertionError("off-curve accepted");}catch(IllegalArgumentException expected){}
        // RFC 5246 PRF test vector (SHA-256) from the IETF TLS WG
        byte[] secret=hex("9bbe436ba940f017b17652849a71db35"),seed=hex("a0ba9f936cda311827a6f796ffd5198c");
        byte[] out=Dtls.prf(secret,"test label",seed,16);
        if(!Arrays.equals(out,hex("e3f229ba727be17b8d122620557cd453")))throw new AssertionError("prf "+new BigInteger(1,out).toString(16));
        // CRC32c check value
        if(Sctp.crc32c("123456789".getBytes("US-ASCII"),0,9)!=0xE3069283)throw new AssertionError("crc32c");
        System.out.println("PASS gcm 50, p256 ecdh+ecdsa 10, off-curve, prf, crc32c");
    }
    static void put(BigInteger v,byte[] o,int at){byte[] b=v.toByteArray();int n=Math.min(32,b.length);System.arraycopy(b,b.length-n,o,at+32-n,n);}
    static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
}
