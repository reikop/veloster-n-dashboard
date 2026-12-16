package com.veloster.dashboard;

import java.io.*;
import java.net.*;
import static com.veloster.dashboard.DriveLoop.State.*;

/** JVM tests. No Bluetooth, external lookup, traffic or process execution. */
public final class AutoCheck {
    static PanAddress iphone()throws IOException{
        return PanAddress.resolve("bt-pan",InetAddress.getByName("172.20.10.2"),28,"");
    }
    static BufferedReader read(String s){return new BufferedReader(new StringReader(s));}
    static void drive(){
        assert DriveLoop.repair(true,true,false,false,"NETWORK");
        assert !DriveLoop.repair(true,true,true,false,"NETWORK");
        assert !DriveLoop.repair(true,true,false,true,"NETWORK");
        assert !DriveLoop.repair(true,true,false,false,"TLS");
        assert !DriveLoop.repair(false,true,false,false,"NETWORK");
        InternetRecovery recovery=new InternetRecovery();
        recovery.observed(true);
        assert recovery.quietSeconds(12000,true,false,false)==0;
        recovery.observed(false);
        recovery.observed(true);recovery.observed(true);
        assert recovery.quietSeconds(22000,true,true,false)==0;
        assert recovery.quietSeconds(23000,true,false,true)==0;
        assert recovery.quietSeconds(24000,false,false,false)==0;
        assert recovery.quietSeconds(25000,true,false,false)==5;
        recovery.pathLost();recovery.observed(true);recovery.observed(true);
        assert recovery.quietSeconds(52000,true,false,false)==0;
        assert recovery.quietSeconds(115000,true,false,false)==15;
        recovery.observed(true);recovery.observed(true);
        assert recovery.quietSeconds(414999,true,false,false)==0;
        recovery.observed(false);
        assert !recovery.pending()&&recovery.remaining(415000)==0;
        DriveLoop d=new DriveLoop();
        assert !d.resumed(0,0);
        assert !d.resumed(8000,8000);
        assert d.step(10,-1,true,true,false,false,false)==NO_IGNITION;
        assert d.step(20,0,true,true,false,false,false)==OFF;
        assert d.step(30,1,false,true,false,false,false)==BLUETOOTH;
        assert d.step(40,1,true,false,false,false,false)==PAIRING;
        assert d.step(50,1,true,true,true,false,false)==OTHER_PHONE;
        assert d.step(60,1,true,true,false,false,false)==CONNECT;
        d.attempt(60,true);
        assert !d.rejected(2050,true)&&!d.rejected(3060,false)&&d.rejected(3060,true);
        assert d.step(1000,1,true,true,false,false,false)==WAIT;
        assert d.step(3000,1,true,true,false,true,false)==ADDRESS;
        assert d.step(4000,1,true,true,false,true,true)==ONLINE;
        // No viewer even after a long drive. Loss, retry, OFF and another warm start.
        assert d.step(900000,1,true,true,false,true,true)==ONLINE&&d.owned;
        assert d.resumed(900000,880000)&&d.owned;
        assert !d.resumed(901000,881000);
        d.failed(901000);
        assert d.step(902999,1,true,true,false,false,false)==BACKOFF;
        assert d.step(903000,1,true,true,false,false,false)==CONNECT;
        d.attempt(903000,true);
        assert d.step(918000,1,true,true,false,false,false)==TIMEOUT;
        long t=918000;
        for(int ms:new int[]{4000,8000,16000,30000,30000}){
            d.failed(t);
            assert d.delay(t)==ms&&!d.owned;
            t+=ms;
        }
        d.failed(t);
        assert d.step(t+10,1,true,true,false,true,false,false)==BACKOFF;
        assert d.step(t+20,1,true,true,false,true,true)==ONLINE;
        d.failed(t+30);d.wake();
        assert d.step(t+40,1,true,true,false,false,false)==CONNECT;
        d.reset();d.attempt(t,true);
        assert d.step(t+100,1,true,true,false,true,false,false)==ADDRESS;
        assert d.step(t+6100,1,true,true,false,true,false,false)==TIMEOUT;
        d.reset();d.attempt(t,true);
        assert d.step(t+100,1,true,true,false,true,false,false)==ADDRESS;
        assert d.step(t+4000,1,true,true,false,true,false,true)==ADDRESS;
        assert d.step(t+17000,1,true,true,false,true,true,true)==ONLINE;
        assert d.step(t+17001,1,true,true,false,true,false,false)==ADDRESS;
        assert d.step(t+17002,1,true,true,false,false,false)==CONNECT;
        d.reset();
        assert d.step(t+1,1,true,true,false,true,false)==ADDRESS;
        assert d.step(t+18001,1,true,true,false,true,false)==TIMEOUT;
        d.reset();
        assert d.step(t+50000,1,true,true,false,false,false)==CONNECT;
        d.attempt(t+50000,false);
        assert d.step(t+52000,1,true,true,false,true,true)==ONLINE&&!d.owned;
    }
    static void run()throws Exception{
        drive();
        PanAddress p=iphone();
        String via="bt-pan 00000000 010A14AC 0003 0 0 600 00000000\n";
        String other="usb0 00000000 0101A8C0 0003 0 0 0 00000000\n";
        assert p.routing(read(via))==1;
        assert p.routing(read(""))==0;
        assert p.routing(read(via+other))==-1;
        String cell=other.replace("usb0","rmnet0");
        assert p.routing(read(cell+cell+via))==2;
        assert p.routing(read(cell))==-1;
        assert p.routing(read(cell+via+other))==-1;
        assert p.routing(read(via.replace("010A","030A")))==-1;
        assert p.routing(read(via.replace("0003","bad!")))==-2;
        assert PanAddress.singleDevice(read("lo: 1\n  bnep4: 34")).equals("bnep4");
        assert PanAddress.singleDevice(read("bt-pan: 1\nbnep4: 34"))==null;
        assert PanAddress.resolve("bt-pan",InetAddress.getByName("172.20.10.15"),28,"")==null;
        String tag="nwebabcdef09";
        for(String name:new String[]{"bnep0","wlan0","bt-pan;","bt-pan\n","bt-pan1234567890123456"}){
            try{NetPlan.plan(name,p,0,"","",tag);throw new AssertionError(name);}
            catch(IllegalArgumentException expected){}
        }
        for(String ip:new String[]{"01.2.3.4","0.0.0.0","127.0.0.1","256.0.0.1","1.2.3.4;echo"}){
            assert !NetPlan.ipv4(ip);
            assert NetPlan.plan("bt-pan",p,1,ip,"",tag).equals(NetPlan.plan("bt-pan",p,1,"","",tag));
        }
        String net=NetPlan.plan("bt-pan",p,0,"172.20.10.1","",tag);
        assert net.contains("--dport 443")&&!net.contains("--dport 80")&&net.contains("--dport 53");
        assert net.contains("-s 172.20.10.1 -d 172.20.10.2 -p udp --dport 8787")&&net.contains("-p udp --sport 8787");
        assert !net.contains("-p udp --dport 8787 -s")&&!net.contains("0.0.0.0/0 -p udp --dport 8787");
        assert !net.contains("FORWARD")&&!net.contains("iptables -F")&&!net.contains("ip route replace");
        assert !NetPlan.plan("bt-pan",p,-1,"","",tag).contains("--dport 443");
        assert !NetPlan.plan("bt-pan",null,0,"","",tag).contains("8787");
        System.out.println("OK: ignition, warm restart, no browser, ownership, backoff, DHCP, routes, HTTPS and failure modes");
    }
    public static void main(String[] args)throws Exception{
        if(args.length==0){run();return;}
        if("mdns".equals(args[0])){System.out.print(NetPlan.mdns(iphone(),"nwebabcdef09"));return;}
        System.out.print(NetPlan.plan("bt-pan","dhcp".equals(args[0])?null:iphone(),
             "dhcp".equals(args[0])?0:Integer.parseInt(args[0]),"172.20.10.1","","nwebabcdef09"));
    }
}
