package com.veloster.dashboard;

import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.RSAPublicKeySpec;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;

/** Seal credentials only after WebSession validates the current Bluetooth peer. */
final class VaultPair {
    private VaultPair(){}
    private static byte[] derive(byte[] secret,String label)throws Exception{
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret,"HmacSHA256"));
        return mac.doFinal(label.getBytes("US-ASCII"));
    }
    static final class Envelope {
        final String verifier,reply;
        Envelope(String digest,String text){verifier=digest;reply=text;}
    }
    static String mileage(String seed,String car,String km,String nonce,String proof)throws Exception{
        if(car==null||!car.matches("CAR [0-9a-f]{32}")||seed==null||!seed.matches("[0-9a-f]{64}")||
           km==null||!km.matches("[1-9][0-9]{0,5}")||nonce==null||!nonce.matches("[0-9a-f]{32}")||proof==null)
            return "UNAVAILABLE";
        byte[] root=derive(seed.getBytes("US-ASCII"),"nweb/pair/v1/"+car);
        String expected=VehicleIdentity.hex(derive(root,"nweb/v1/refresh/"+nonce),32);
        if(!MessageDigest.isEqual(expected.getBytes("US-ASCII"),proof.getBytes("US-ASCII")))return "UNAVAILABLE";
        return "KM "+km+" "+VehicleIdentity.hex(derive(root,"nweb/v1/km/"+nonce+"/"+km),32);
    }
    // The printable CAR tag is not a credential. The root requires the private installation
    // seed as well. Only its access verifier may be provisioned on the owner's NAS.
    static Envelope seal(String seed,String car,String km,String key)throws Exception{
        if(seed==null||!seed.matches("[0-9a-f]{64}")||car==null||!car.matches("CAR [0-9a-f]{32}"))
            throw new IllegalArgumentException("No verified car");
        byte[] root=derive(seed.getBytes("US-ASCII"),"nweb/pair/v1/"+car);
        String access=VehicleIdentity.hex(derive(root,"nweb/v1/access"),32);
        String verifier=VehicleIdentity.hex(MessageDigest.getInstance("SHA-256").digest(access.getBytes("US-ASCII")),32);
        String payload=VehicleIdentity.hex(root,32)+" "+car.substring(4)+" "+
            (km!=null&&km.matches("[1-9][0-9]{0,5}")?km:"0");
        Cipher rsa=Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.ENCRYPT_MODE,KeyFactory.getInstance("RSA").generatePublic(
            new RSAPublicKeySpec(new BigInteger(key,16),BigInteger.valueOf(65537))),
            new OAEPParameterSpec("SHA-256","MGF1",new MGF1ParameterSpec("SHA-256"),PSource.PSpecified.DEFAULT));
        byte[] ciphertext=rsa.doFinal(payload.getBytes("US-ASCII"));
        return new Envelope(verifier,"LINK "+VehicleIdentity.hex(ciphertext,ciphertext.length));
    }
}
