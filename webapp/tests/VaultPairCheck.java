package com.veloster.dashboard;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

final class VaultPairCheck {
    static final String TAG="CAR 0123456789abcdef0123456789abcdef";
    static final String SEED=String.format("%064x",1234);
    static void run()throws Exception{
        KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair keys=gen.generateKeyPair();
        String pub=((RSAPublicKey)keys.getPublic()).getModulus().toString(16);
        String owner="phone-a",other="phone-b";
        PanAddress ip=PanAddress.resolve("bt-pan",java.net.InetAddress.getByName("172.20.10.2"),28,"");
        PanAddress renewed=PanAddress.resolve("bt-pan",java.net.InetAddress.getByName("172.20.10.3"),28,"");
        PanPeer session=new PanPeer(owner,ip);
        assert session.allows(session,owner,ip,true,1,owner,true);
        assert !session.allows(null,owner,ip,true,1,owner,true);
        assert !session.allows(session,"",ip,true,1,owner,true);
        assert !session.allows(session,other,ip,true,1,owner,true);
        assert !session.allows(session,owner,ip,false,1,owner,true);
        assert !session.allows(session,owner,ip,true,0,null,false);
        assert !session.allows(session,owner,ip,true,2,owner,true);
        assert !session.allows(session,owner,ip,true,1,other,true);
        assert !session.allows(session,owner,ip,true,1,owner,false);
        assert !session.allows(session,owner,null,true,1,owner,true);
        assert !session.allows(session,owner,renewed,true,1,owner,true);
        // A hotspot can reassign the exact same IPs after a disconnect or phone change.
        assert !session.allows(new PanPeer(owner,ip),owner,ip,true,1,owner,true);
        assert !session.allows(new PanPeer(other,ip),other,ip,true,1,other,true);
        try{VaultPair.seal(SEED,"UNIT "+TAG.substring(4),"1",pub);throw new AssertionError();}
        catch(IllegalArgumentException expected){}
        VaultPair.Envelope first=VaultPair.seal(SEED,TAG,"35200",pub);
        assert first.verifier.matches("[a-f0-9]{64}")&&first.reply.matches("LINK [a-f0-9]{512}");
        assert first.verifier.equals(VaultPair.seal(SEED,TAG,"UNAVAILABLE",pub).verifier);
        assert !first.verifier.equals(VaultPair.seal(SEED,TAG.replace('0','1'),"35200",pub).verifier);
        assert !first.verifier.equals(VaultPair.seal(String.format("%064x",1235),TAG,"35200",pub).verifier);
        Cipher rsa=Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.DECRYPT_MODE,keys.getPrivate(),new OAEPParameterSpec("SHA-256","MGF1",
            new MGF1ParameterSpec("SHA-256"),PSource.PSpecified.DEFAULT));
        byte[] ciphertext=new byte[256];
        for(int i=0;i<256;i++)ciphertext[i]=(byte)Integer.parseInt(first.reply.substring(5+i*2,7+i*2),16);
        String payload=new String(rsa.doFinal(ciphertext),"US-ASCII");
        assert payload.matches("[a-f0-9]{64} "+TAG.substring(4)+" 35200");
        assert !payload.contains(SEED);
        System.out.println("OK: selected bonded PAN only, stale and ambiguous links denied, encrypted vehicle handoff");
    }
}
