package com.veloster.dashboard;

import java.net.*;
import com.veloster.vehicle.Telemetry;
import java.io.*;
import java.nio.file.*;

public final class Check {
    private static final String EMPTY="["+String.join(",",java.util.Collections.nCopies(29,"null"))+",0,0,6000]\n";
    public static void main(String[] args)throws Exception{
        if(args.length==1){RtcCryptoCheck.main(new String[0]);NameCheck.run();PanNameCheck.run();DestinationCheck.run();NaviRowsCheck.run();SctpCheck.run();OdometerCheck.run();VaultPairCheck.run();NCustomCheck.run();}
        assert ModeFeedback.read(0,4,new byte[9]).equals(ModeFeedback.UNKNOWN);
        assert ModeFeedback.read(1,4,new byte[8]).equals(ModeFeedback.UNKNOWN);
        assert ModeFeedback.read(1,4,new byte[]{3,2,0,0,0,0,0,1,0}).equals("MODE 21-0000-- N CUSTOM");
        assert ModeFeedback.read(1,6,new byte[]{3,1,0,0,2,1,2,1,0,3,1}).equals("MODE 211012320 N");
        assert Stream.acceptKey("dGhlIHNhbXBsZSBub25jZQ==").equals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=");
        for(int n:new int[]{125,126,159,256}){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            Stream.frame(out,1,new byte[n]);
            byte[] frame=out.toByteArray();
            assert frame[0]==(byte)0x81&&frame.length==n+(n<126?2:4);
            assert n<126?frame[1]==n:frame[1]==126&&((frame[2]&255)*256+(frame[3]&255))==n;
        }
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
        java.util.Set<Integer> ids=new java.util.HashSet<Integer>();
        for(int i:Readings.SIGNALS)assert ids.add(i)&&Telemetry.pickerRow(i)>=0;
        assert ids.size()==Telemetry.CORE_LABELS.length;
        r.data.enableTyreTemperature(true);
        byte[] heat=new byte[23];heat[0]=98;heat[1]=(byte)192;heat[2]=11;
        heat[8]=81;heat[12]=82;heat[16]=83;heat[20]=84;
        assert r.data.tyreReply(r.data.tyreSession(),heat,100);
        assert r.line(100,true).contains(",31,32,34,33,");
        assert !r.line(100).contains(",31,32,34,33,");
        assert !r.line(30100,true).contains(",31,32,34,33,");
        assert r.line(100).startsWith("[81,3072,4,null,95,90,50,"):r.line(100);
        assert r.fresh(100)&&!r.fresh(2100);
        assert r.line(2100).startsWith("[null,null,null,null,95,90,null,");
        assert r.line(15100).equals(EMPTY);
        additional[1]=125;additional[21]=63;additional[22]=1;
        for(int i=0;i<4;i++)additional[29+2*i]=(byte)(32+i);
        r.data.additional(additional,100);
        r.data.hscanJsn(0xc7,7,new byte[]{0,0,84,64,31,0,0,0},100);
        String sample=r.line(100);
        assert sample.contains(",12.5,-6.3,")&&sample.contains(",14.0,84,")&&sample.contains(",32,33,34,35,"):sample;
        assert !r.line(2100).contains("-6.3")&&r.line(2100).contains(",32,33,34,35,");
        r.data.rpm(new byte[]{0,0x64,0,0,0,0,0,0},100);
        r.shiftTarget=6300;
        assert r.line(100).endsWith(",15,1,6300]\n"):r.line(100);
        assert r.line(601).endsWith(",0,0,6300]\n");
        r.shiftTarget=6000;
        r.data.clear();assert r.line(100).equals(EMPTY);
        System.out.println("OK: RFC 6455, PAN only, gateway, units, gear, throttle, expiry");
        if(args.length>=2&&args[1].equals("--loopback")){
            InetAddress host=InetAddress.getByName("127.0.0.1");
            DestinationCheck.Mock navigation=new DestinationCheck.Mock();
            r.data.units(new byte[]{0,0,0},100);r.data.speed(87,100);
            navigation.state=r.requestState();
            assert navigation.state.equals("READY");
            Stream server=new Stream(host,host,args.length>2?Integer.parseInt(args[2]):0,Files.readAllBytes(Paths.get(args[0])),new Stream.Source(){
                public String circuit(){return "{\"state\":\"timing\",\"index\":1,\"position\":37500,\"age\":400,\"lap\":2,\"ms\":36300,\"last\":98400,\"best\":98400,\"delta\":-251,\"top\":151,\"lastTop\":176,\"crossings\":[-1,-1],\"sectorBest\":[51000,26500,20900],\"bestRow\":[1,98400,51000,26500,20900],\"recent\":[[1,98400,51000,26500,20900]]}";}
                public String odometer(){return "35200";}
                public String sample(boolean tyres){return "[87,4620,3,0.82,99,91,64,12.5,-34.7,0.23,-0.09,22,38,14.2,81,88,162,261,32,33,34,35,0,1,0,null,null,null,null,"+(tyres?"34,32,28,30,":"")+"2,0,6000]\n";}
            },navigation);
            final Path page=Paths.get(args[0]);
            server.assets=new Stream.WebAssets(){
                public InputStream open(String name)throws IOException{return Files.newInputStream(page.resolveSibling(name));}
            };
            server.settings=new Stream.Actions(){
                String saved="";
                public synchronized String call(String cmd){
                    if(cmd.startsWith("custom ")){saved=cmd.substring(7);return "DRAFT";}
                    if(cmd.equals("draft"))return "DRAFT "+saved;
                    if(cmd.equals("vehicle"))return "MODE 2111102-- N CUSTOM";
                    if(cmd.equals("where"))return "WHERE 0123456789abcdef0123456789abcdef";
                    if(cmd.startsWith("mileage ")){
                        String[] parts=cmd.split(" ");
                        try{return VaultPair.mileage(VaultPairCheck.SEED,VaultPairCheck.TAG,"35300",parts[1],parts[2]);}
                        catch(Exception e){return "UNAVAILABLE";}
                    }
                    if(cmd.startsWith("pair ")){
                        // Test listener is bound to loopback. Simulate a selected, bonded and connected phone.
                        try{return VaultPair.seal(VaultPairCheck.SEED,VaultPairCheck.TAG,"35200",cmd.substring(5)).reply;}
                        catch(Exception e){return "UNAVAILABLE";}
                    }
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
