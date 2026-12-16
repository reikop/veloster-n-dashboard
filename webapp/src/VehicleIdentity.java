package com.veloster.dashboard;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Opt-in, installation-scoped label for a ledger, never an access credential. */
final class VehicleIdentity {
    private static final char[] HEX="0123456789abcdef".toCharArray();
    static String hex(byte[] data,int count){
        StringBuilder value=new StringBuilder(count*2);
        for(int i=0;i<count;i++)value.append(HEX[(data[i]&255)>>>4]).append(HEX[data[i]&15]);
        return value.toString();
    }
    static String read(Object context,String secret){
        try{
            return query(Class.forName(Odometer.ADAPTER),Class.forName("android.content.Context"),context,secret);
        }catch(ClassNotFoundException|RuntimeException|LinkageError absent){return label(null,secret);}
    }
    static String query(Class<?> type,Class<?> contextType,Object context,String secret){
        String vin=null;
        try{
            Object instance=Odometer.adapter(type,contextType,context);
            if(instance!=null)vin=(String)type.getMethod("getVIN").invoke(instance);
        }catch(Exception ignored){}catch(LinkageError ignored){}
        return label(vin,secret);
    }
    private static String label(String vin,String secret){
        if(secret==null||!secret.matches("[0-9a-f]{64}"))return "UNAVAILABLE";
        if(vin!=null)vin=vin.trim();
        boolean valid=vin!=null&&vin.matches("[A-HJ-NPR-Z0-9]{17}")&&
            !vin.matches("(.)\\1{16}")&&vin.matches(".*[A-Z].*")&&vin.matches(".*[0-9].*");
        try{
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes("US-ASCII"),"HmacSHA256"));
            byte[] tag=mac.doFinal((valid?"nweb/vehicle/v1/"+vin:"nweb/unit/v1").getBytes("US-ASCII"));
            return (valid?"CAR ":"UNIT ")+hex(tag,16);
        }catch(Exception unavailable){return "UNAVAILABLE";}
    }
}
