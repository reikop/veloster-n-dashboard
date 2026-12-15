package com.veloster.dashboard;

import java.net.*;
import java.io.*;
import java.util.Enumeration;

/** Fail closed. Do not fall back to a wildcard listener or any Wi-Fi, USB or cellular interface. */
final class PanAddress {
    static boolean ipv4(String s){
        if(s==null||!s.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;
        String[] parts=s.split("\\.");
        for(String p:parts)if(Integer.parseInt(p)>255||!p.equals(""+Integer.parseInt(p)))return false;
        int first=Integer.parseInt(parts[0]);
        return first>0&&first<224&&first!=127;
    }
    final InetAddress local,gateway;
    final String name;
    private PanAddress(String name,InetAddress local,InetAddress gateway){this.name=name;this.local=local;this.gateway=gateway;}
    boolean same(PanAddress other){return other!=null&&name.equals(other.name)&&local.equals(other.local)&&gateway.equals(other.gateway);}
    static boolean pan(String name){return name!=null&&name.matches("bt-pan[0-9]*|bnep[0-9]+");}
    static PanAddress resolve(String name,InetAddress ip,int prefix,String gateway) throws UnknownHostException {
        if(!pan(name)||!(ip instanceof Inet4Address)||!ip.isSiteLocalAddress()||prefix<8||prefix>30)return null;
        if((gateway.length()==0||"0.0.0.0".equals(gateway)) && ip.getHostAddress().startsWith("172.20.10.") && prefix>=24)
            gateway="172.20.10.1";
        if(!ipv4(gateway))return null;
        InetAddress peer=InetAddress.getByName(gateway);
        if(!peer.isSiteLocalAddress()||peer.equals(ip))return null;
        byte[] a=ip.getAddress(),b=peer.getAddress();
        for(int i=0;i<prefix;i++)if(((a[i/8]^b[i/8])&(128>>(i%8)))!=0)return null;
        int mask=(1<<(32-prefix))-1;
        int host=(((b[1]&255)<<16)|((b[2]&255)<<8)|(b[3]&255))&mask;
        int own=(((a[1]&255)<<16)|((a[2]&255)<<8)|(a[3]&255))&mask;
        if(own==0||own==mask||host==0||host==mask)return null;
        return new PanAddress(name,ip,peer);
    }
    static String route(String name,BufferedReader input)throws IOException {
        String row;
        while((row=input.readLine())!=null){
            String[] f=row.trim().split("\\s+");
            if(f.length<8||!name.equals(f[0])||!"00000000".equals(f[1])||
               !"00000000".equals(f[7])||!f[2].matches("[a-fA-F0-9]{8}")||!f[3].matches("[a-fA-F0-9]{1,4}"))continue;
            if((Integer.parseInt(f[3],16)&3)!=3)continue;
            int x=(int)Long.parseLong(f[2],16);
            return (x&255)+"."+((x>>>8)&255)+"."+((x>>>16)&255)+"."+(x>>>24);
        }
        return "";
    }
    private static String router(String name){
        try{
            BufferedReader r=new BufferedReader(new FileReader("/proc/net/route"));
            try{return route(name,r);}finally{r.close();}
        }catch(Exception ignored){return "";}
    }
    static String property(String key){
        try{return (String)Class.forName("android.os.SystemProperties").getMethod("get",String.class).invoke(null,key);}
        catch(Exception ignored){return "";}
    }
    /** 2 = PAN plus OEM rmnet0, 1 = only this PAN default, 0 = none, -1 = conflicting, -2 = unreadable. */
    int routing(BufferedReader in)throws IOException{
        boolean own=false,modem=false;
        for(String line;(line=in.readLine())!=null;){
            String[] f=line.trim().split("\\s+");
            if(f.length<8||!"00000000".equals(f[1])||!"00000000".equals(f[7]))continue;
            if(!f[3].matches("[0-9A-Fa-f]{1,4}"))return -2;
            if((Integer.parseInt(f[3],16)&1)==0)continue;
            if("rmnet0".equals(f[0])){modem=true;continue;}
            if(!name.equals(f[0])||!gateway.getHostAddress().equals(route(name,new BufferedReader(new StringReader(line)))))return -1;
            own=true;
        }
        return modem?(own?2:-1):(own?1:0);
    }
    int routing(){
        try{
            BufferedReader r=new BufferedReader(new FileReader("/proc/net/route"));
            try{return routing(r);}finally{r.close();}
        }catch(Exception e){return -2;}
    }
    static volatile String stage,iface;
    // Pre-DHCP, older Android builds may omit interfaces without assigned addresses.
    static String singleDevice(BufferedReader input)throws IOException{
        String device=null;
        for(String line;(line=input.readLine())!=null;){
            int colon=line.indexOf(':');
            if(colon<0)continue;
            String name=line.substring(0,colon).trim();
            if(!pan(name))continue;
            if(device!=null)return null;
            device=name;
        }
        return device;
    }
    static String dhcpInterface(){
        if(iface!=null)return iface;
        try{
            BufferedReader r=new BufferedReader(new FileReader("/proc/net/dev"));
            try{return singleDevice(r);}finally{r.close();}
        }catch(IOException|SecurityException e){return null;}
    }
    static synchronized PanAddress current() throws SocketException,UnknownHostException {
        stage="휴대폰 연결 대기";iface=null;
        Enumeration<NetworkInterface> all=NetworkInterface.getNetworkInterfaces();
        PanAddress found=null;
        while(all!=null&&all.hasMoreElements()){
            NetworkInterface n=all.nextElement();
            String name=n.getName();
            if(!pan(name)||!n.isUp())continue;
            if(iface!=null){stage="여러 기기가 연결되어 있습니다";iface=null;return null;}
            iface=name;
            stage="인터넷 연결 준비 중";
            String gw=router(name);
            if(gw.length()==0)gw=property("dhcp."+name+".gateway");
            for(InterfaceAddress a:n.getInterfaceAddresses()){
                if(!(a.getAddress() instanceof Inet4Address)||!a.getAddress().isSiteLocalAddress())continue;
                stage="휴대폰 주소 확인 중";
                PanAddress p=resolve(name,a.getAddress(),a.getNetworkPrefixLength(),gw);
                if(p==null)continue;
                if(found!=null){stage="연결할 기기를 확인하세요";return null;}
                found=p;
            }
        }
        return found;
    }
}
