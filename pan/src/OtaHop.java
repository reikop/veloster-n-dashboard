package com.veloster.dashboard;

import java.io.*;
import java.net.*;
import java.util.*;

/** JSN 250902 has no IPv4 policy tables. Use only a temporary exact host route
 * for one release request. Do not change the modem's default route or system DNS. */
final class OtaHop implements ReleaseHttp.Scoped {
    private final PanAddress pan;
    private Process owner;
    private String host,ip;
    private long last;
    OtaHop(PanAddress p){pan=p;}
    static String endpoint(String host)throws IOException{
        // Pinned destinations for the Korean JSN field trial. Normal TLS and signed metadata remain mandatory.
        if("github.com".equals(host))return "20.200.245.247";
        if("release-assets.githubusercontent.com".equals(host))return "185.199.108.133";
        if("reikop.io".equals(host))return NetPlan.SITE;
        throw new ReleaseFile.Failure("HOST");
    }
    private int path()throws IOException{
        byte[] octets=InetAddress.getByName(ip).getAddress();
        String hex=String.format(Locale.US,"%02X%02X%02X%02X",octets[3],octets[2],octets[1],octets[0]);
        BufferedReader in=new BufferedReader(new FileReader("/proc/net/route"));
        try{
            boolean seen=false;
            for(String line;(line=in.readLine())!=null;){
                String[] f=line.trim().split("\\s+");
                if(f.length<8||!hex.equalsIgnoreCase(f[1])||!"FFFFFFFF".equalsIgnoreCase(f[7]))continue;
                if(seen||!pan.name.equals(f[0])||!"606".equals(f[6]))return -1;
                String row=pan.name+" 00000000 "+f[2]+" "+f[3]+" 0 0 0 00000000";
                if(!pan.gateway.getHostAddress().equals(PanAddress.route(pan.name,new BufferedReader(new StringReader(row)))))return -1;
                seen=true;
            }
            return seen?1:0;
        }finally{in.close();}
    }
    public void begin(String name)throws Exception{
        host=name;ip=endpoint(name);
        ReleaseFile.need(NetGuard.supported()&&pan.routing()==2&&path()==0&&PanAddress.pan(pan.name)
            &&NetPlan.ipv4(pan.gateway.getHostAddress()),"ROUTE");
        String via=ip+"/32 via "+pan.gateway.getHostAddress()+" dev "+pan.name+" metric 606";
        String script="PATH=/system/bin:/system/xbin\nexport PATH\n"+
            "cleanup() { trap - EXIT HUP INT TERM; if [ \"$added\" = 1 ]; then ip route del "+via+"; fi; }\n"+
            "trap cleanup EXIT\ntrap 'exit 1' HUP INT TERM\n"+
            "ip route add "+via+" || exit 1\nadded=1\necho ON\n"+
            "while read -t 15 token; do [ \"$token\" = hold ] || break; done\n";
        owner=NetGuard.startShell(script);
        String result=new BufferedReader(new InputStreamReader(owner.getInputStream(),"UTF-8")).readLine();
        ReleaseFile.need("ON".equals(result)&&path()==1,"ROUTE");
    }
    public void end(){
        if(owner==null)return;
        try{owner.getOutputStream().close();}catch(IOException ignored){}
        try{owner.waitFor();}catch(InterruptedException e){Thread.currentThread().interrupt();}
        owner=null;
    }
    public synchronized boolean valid(){
        try{
            NetworkInterface nic=NetworkInterface.getByInetAddress(pan.local);
            if(nic==null||!nic.isUp()||!pan.name.equals(nic.getName())||pan.routing()!=2)return false;
            if(owner==null)return true;
            if(path()!=1)return false;
            if(System.nanoTime()-last>4000000000L){
                owner.getOutputStream().write("hold\n".getBytes("US-ASCII"));
                owner.getOutputStream().flush();last=System.nanoTime();
            }
            return true;
        }catch(Exception e){return false;}
    }
    public List<String> binding(){
        return Arrays.asList("--interface",pan.local.getHostAddress(),"--resolve",host+":443:"+ip);
    }
}
