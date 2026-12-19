package com.veloster.dashboard;

import android.os.SystemClock;
import android.util.Log;
import java.io.*;
import java.util.concurrent.*;
import java.util.UUID;

/** Serialize withdrawals and activations. Any firmware build: the tools are checked, not the build number. */
final class NetGuard {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile Session session;
    private volatile long touched;
    private long retry;
    private boolean routed;
    void retry(){retry=0;}
    static boolean supported(){
        return new File("/system/bin/amossu").canExecute()&&new File("/system/bin/busybox").canExecute()
            &&(new File("/system/bin/iptables").canExecute()||new File("/system/xbin/iptables").canExecute());
    }
    static Process startShell(String script)throws IOException{
        // The system mksh R40 lacks read -t. This build's BusyBox ash supports it.
        String command="exec /system/bin/busybox sh -c '"+script.replace("'","'\\''")+"'";
        return new ProcessBuilder("/system/bin/amossu","-c",command).redirectErrorStream(true).start();
    }
    boolean active(){Session s=session;return s!=null&&s.active;}
    void configureMdns(PanAddress p,long now){
        touched=now;
        if(!supported()||p==null){release();return;}
        String key=p.name+"/"+p.local.getHostAddress()+"/"+p.gateway.getHostAddress();
        Session old=session;
        if(old!=null&&key.equals(old.key)&&(!old.done||now<retry))return;
        String tag="nweb"+UUID.randomUUID().toString().substring(0,8);
        session=new Session(key,NetPlan.mdns(p,tag),"mdns=");
        retry=now+60000;
        worker.execute(session);
    }
    void configure(String name,PanAddress p,int route,long now){
        touched=now;
        if(!supported()||name==null){release();return;}
        String key=name;
        String provider="";
        if(p!=null){
            provider=PanAddress.property("dhcp."+name+".dns1");
            key+="/"+p.local.getHostAddress()+"/"+p.gateway.getHostAddress()+"/"+provider+"/"+(route==2?"modem":route<0?"hold":"online");
        }
        Session old=session;
        if(old!=null&&key.equals(old.key)){
            if(route==1)routed=true;
            boolean lostRoute=p!=null&&route==0&&routed&&old.active;
            if(!lostRoute&&(!old.done||now<retry))return;
        }
        routed=route==1;
        String tag="nweb"+UUID.randomUUID().toString().substring(0,8);
        Session next=new Session(key,NetPlan.plan(name,p,route,provider,PanAddress.property("net.dns1"),tag),"net=");
        session=next;retry=now+60000;
        worker.execute(next);
    }
    boolean ready(){Session s=session;return s==null||s.active||s.done;}
    void release(){session=null;}
    void close(){release();worker.shutdown();}
    private final class Session implements Runnable{
        final String key,script,log;
        volatile boolean active,done;
        Session(String k,String s,String label){key=k;script=s;log=label;}
        private boolean owner(){return session==this&&SystemClock.elapsedRealtime()-touched<16000;}
        public void run(){
            if(!owner())return;
            Process proc=null;
            boolean cleaned=false;
            try{
                proc=startShell(script);
                OutputStream stdin=proc.getOutputStream();
                BufferedReader reader=new BufferedReader(new InputStreamReader(proc.getInputStream(),"UTF-8"));
                long start=SystemClock.elapsedRealtime(),last=0;
                boolean closing=false;
                while(true){
                    long now=SystemClock.elapsedRealtime();
                    while(reader.ready()){
                        String line=reader.readLine();
                        if(line==null)break;
                        if("NWEB_ACTIVE".equals(line)){active=true;Log.i("N-PAN",log+"RULES_ON");}
                        if("NWEB_CLEAN".equals(line))cleaned=true;
                    }
                    try{proc.exitValue();break;}catch(IllegalThreadStateException running){}
                    if(!closing&&(!owner()||(!active&&now-start>12000))){
                        stdin.close();closing=true;start=now;
                    }
                    if(closing&&now-start>10000)break;
                    if(!closing&&active&&now-last>6000){
                        stdin.write("hold\n".getBytes("US-ASCII"));stdin.flush();last=now;
                    }
                    Thread.sleep(200);
                }
            }catch(IOException|InterruptedException|SecurityException ignored){}
            finally{
                if(proc!=null)try{proc.getOutputStream().close();}catch(IOException ignored){}
                Log.i("N-PAN",log+(!active?"RULES_ERROR":cleaned?"RULES_CLEAN":"CLEAN_UNCONFIRMED"));
                active=false;done=true;
            }
        }
    }
}
