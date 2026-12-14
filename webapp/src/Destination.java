package com.veloster.dashboard;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.LinkedHashSet;

/** One explicit selection per POST. All Android actions, keys and recipients are chosen locally. */
final class Destination {
    interface Sink { String status(); String send(Destination place); }
    final String id,name,address,lat,lon;
    final boolean route;
    private Destination(String[] f){
        id=f[0];route=f[1].equals("route");name=f[2];address=f[3];lat=f[4];lon=f[5];
    }
    static final int MAX=1200;
    static Destination parse(byte[] body){
        if(body.length>MAX)return null;
        String[] f;
        try{f=Charset.forName("UTF-8").newDecoder().decode(ByteBuffer.wrap(body)).toString().split("\n",-1);}
        catch(CharacterCodingException malformed){return null;}
        if(f.length!=6||!f[0].matches("[0-9a-f]{24}")||!text(f[2],100)||f[2].trim().isEmpty()||
           !text(f[3],160))return null;
        if(f[1].equals("search")){
            if(!f[3].isEmpty()||!f[4].isEmpty()||!f[5].isEmpty())return null;
        }else if(!f[1].equals("route")||!coordinate(f[4],33,39)||!coordinate(f[5],124,132))return null;
        return new Destination(f);
    }
    private static boolean text(String value,int max){
        if(value.length()>max||!value.equals(value.trim()))return false;
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||c==0x2028||c==0x2029)return false;
        }
        return true;
    }
    private static boolean coordinate(String value,int min,int max){
        if(!value.matches("[1-9][0-9]{1,2}(\\.[0-9]{1,8})?"))return false;
        double v=Double.parseDouble(value);return v>=min&&v<=max;
    }
    static final class Gate {
        private final LinkedHashSet<String> sent=new LinkedHashSet<String>();
        private long last;
        synchronized String submit(Sink sink,Destination place,long now){
            if(place==null)return "INVALID";
            if(sent.contains(place.id))return "DUPLICATE";
            if(!sent.isEmpty()&&now-last<2500)return "SLOW";
            String status=sink.status();
            if(!"READY".equals(status))return status;
            String result=sink.send(place);
            if("SENT".equals(result)){
                last=now;sent.add(place.id);
                if(sent.size()>64)sent.remove(sent.iterator().next());
            }
            return result;
        }
    }
}
