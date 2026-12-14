package com.veloster.dashboard;

import java.net.*;
import java.io.*;
import java.nio.file.*;

public final class Check {
    private static final String EMPTY="[null,null,null,null,null,null,null]\n";
    public static void main(String[] args)throws Exception{
        if(args.length==1){NameCheck.run();PanNameCheck.run();DestinationCheck.run();OdometerCheck.run();}
        assert ModeFeedback.read(0,4,new byte[9]).equals(ModeFeedback.UNKNOWN);
        assert ModeFeedback.read(1,4,new byte[8]).equals(ModeFeedback.UNKNOWN);
        assert ModeFeedback.read(1,4,new byte[]{3,2,0,0,0,0,0,1,0}).equals("MODE 21-0000-- N CUSTOM");
        assert ModeFeedback.read(1,6,new byte[]{3,1,0,0,2,1,2,1,0,3,1}).equals("MODE 211012320 N");
        assert Stream.acceptKey("dGhlIHNhbXBsZSBub25jZQ==").equals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=");
        InetAddress ip=InetAddress.getByName("172.20.10.2");
        for(String other:new String[]{"","wlan0","usb0","eth0","lo","bnep","bt-pan.fake"})
            assert PanAddress.resolve(other,ip,28,"172.20.10.1")==null;
        assert PanAddress.resolve("bt-pan",ip,28,"").gateway.getHostAddress().equals("172.20.10.1");
        assert PanAddress.resolve("bt-pan",ip,28,"172.20.10.34")==null;
        assert PanAddress.resolve("bt-pan",ip,28,"172.20.10.2")==null;
        assert PanAddress.resolve("bnep0",InetAddress.getByName("192.168.44.4"),24,"192.168.44.1")!=null;
        String routes="wlan0 00000000 0100A8C0 0003 0 0 0 00000000\n"+
            "bt-pan 00000000 012CA8C0 0003 0 0 0 00000000\n";
        assert PanAddress.route("bt-pan",new BufferedReader(new StringReader(routes))).equals("192.168.44.1");
        assert PanAddress.route("bnep0",new BufferedReader(new StringReader(routes))).equals("");
        Readings r=new Readings(new com.veloster.vehicle.Telemetry());
        assert r.line(0).equals(EMPTY);
        r.data.units(new byte[]{0,0,0},100);
        r.data.speed(81,100);
        r.data.rpm(new byte[]{0,0x30,0,0,0,0,0,0},100);
        r.data.temperatures(new byte[]{(byte)180,(byte)184},100);
        byte[] additional=new byte[40];additional[4]=4;additional[7]=(byte)128;
        r.data.additional(additional,100);
        assert r.line(100).equals("[81,3072,4,null,95,90,50]\n"):r.line(100);
        assert r.fresh(100)&&!r.fresh(2100);
        assert r.line(2100).equals("[null,null,null,null,95,90,null]\n");
        assert r.line(15100).equals(EMPTY);
        r.data.clear();assert r.line(100).equals(EMPTY);
        System.out.println("OK: RFC 6455, PAN only, gateway, units, gear, throttle, expiry");
        if(args.length==2&&args[1].equals("--loopback")){
            InetAddress host=InetAddress.getByName("127.0.0.1");
            Stream server=new Stream(host,host,0,Files.readAllBytes(Paths.get(args[0])),new Stream.Source(){
                public String odometer(){return "35200";}
                public String sample(){return "[87,4620,3,0.82,99,91,64]\n";}
            },new DestinationCheck.Mock());
            server.settings=new Stream.Actions(){
                String saved="";
                public synchronized String call(String cmd){
                    if(cmd.startsWith("custom ")){saved=cmd.substring(7);return "DRAFT";}
                    if(cmd.equals("draft"))return "DRAFT "+saved;
                    if(cmd.equals("vehicle"))return "MODE 2111102-- N CUSTOM";
                    if(cmd.equals("list"))return "LIST 1797200300000,1797000000000";
                    return cmd.equals("backup")?"SAVED":"CONFIRM";
                }
            };
            server.allowName(true);
            System.out.println(server.url+" "+server.code);
            server.run();
        }
    }
}
