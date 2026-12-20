package com.veloster.dashboard;

import java.net.*;
import java.util.Arrays;

final class NameCheck {
    static byte[] wire(String hex){
        byte[] b=new byte[hex.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
        return b;
    }
    static int inspect(Mdns dns,String hex){
        byte[] data=wire(hex);
        return dns.inspect(data,data.length);
    }
    static void run()throws Exception{
        String name="0876656c6f73746572056c6f63616c00";
        String head="000000000001000000000000",q=head+name+"00010001";
        Mdns dns=new Mdns(PanAddress.resolve("bt-pan",java.net.InetAddress.getByName("172.20.10.2"),28,"").local);
        assert inspect(dns,q)==Mdns.MULTICAST;
        assert inspect(dns,q.replace("0876","0856"))==Mdns.MULTICAST;
        assert inspect(dns,head+name+"001c8001")==Mdns.UNICAST;
        assert inspect(dns,head+name+"00ff0001")==Mdns.MULTICAST;
        assert inspect(dns,head+name+"00210001")==Mdns.IGNORE;
        assert inspect(dns,head+name+"00010003")==Mdns.IGNORE;
        assert inspect(dns,q.replace("0876","0877"))==Mdns.IGNORE;
        assert inspect(dns,head+"c00c00010001")==Mdns.IGNORE;
        assert inspect(dns,head+"c01100010001")==Mdns.IGNORE;
        assert inspect(dns,head+"0e76656c6f737465722e6c6f63616c0000010001")==Mdns.IGNORE;
        assert inspect(dns,"000000000002000000000000"+name+"001c8001c00c00010001")==Mdns.MULTICAST;
        assert inspect(dns,"000000000001000100000000"+name+"00010001c00c00010001000000100004ac140a02")==Mdns.IGNORE;
        assert inspect(dns,"000000000001000100000000"+name+"00010001c00c00010001000000010004ac140a02")==Mdns.MULTICAST;
        byte[] answer=dns.answer(30);
        assert Arrays.equals(answer,wire("000084000000000100000001"+name+
            "000180010000001e0004ac140a02c00c002f80010000001e0005c00c000140"));
        assert dns.inspect(answer,answer.length)==Mdns.IGNORE;
        assert Arrays.equals(dns.probe(),wire("000000000001000000010000"+name+"00ff8001c00c000100010000001e0004ac140a02"));
        Mdns other=new Mdns(InetAddress.getByName("172.20.10.3"));
        assert other.inspect(answer,answer.length)==Mdns.CONFLICT;
        assert other.inspect(dns.probe(),dns.probe().length)==Mdns.CONFLICT;
        assert other.inspect(dns.answer(0),answer.length)==Mdns.IGNORE;
        for(int n=0;n<wire(q).length;n++)assert dns.inspect(wire(q),n)==Mdns.IGNORE;
        for(int i=0;i<answer.length;i++)for(int k=0;k<256;k++){
            byte[] mutation=answer.clone();mutation[i]=(byte)k;
            dns.inspect(mutation,mutation.length);
        }
        assert LocalQr.encode("http://172.20.10.2:8787").length==625;
        assert LocalQr.encode("http://veloster.local:8787").length==625;
        assert LocalQr.encode(LocalQr.APP).length==625;
        // the navi's address rides in the fragment, as Python's urlsafe base64 without padding
        assert LocalQr.app(java.net.InetAddress.getByName("192.168.44.2")).equals("https://reikop.io/n-web/#nwKgsAg");
        assert LocalQr.app(java.net.InetAddress.getByName("10.255.55.254")).equals("https://reikop.io/n-web/#nCv83_g");
        assert LocalQr.app(java.net.InetAddress.getByName("::1")).equals(LocalQr.APP);
        assert LocalQr.app(java.net.InetAddress.getByName("192.168.44.2")).length()==32;
        assert LocalQr.encode(LocalQr.app(java.net.InetAddress.getByName("172.31.255.255"))).length==625;
        // with the navi's where.php key: 33 x 33
        String keyed=LocalQr.app(java.net.InetAddress.getByName("192.168.44.2"),"0123456789abcdef0123456789abcdef");
        assert keyed.equals("https://reikop.io/n-web/#nwKgsAgASNFZ4mrze8BI0VniavN7w"):keyed;
        assert LocalQr.encode(keyed).length==1089;
        assert LocalQr.app(java.net.InetAddress.getByName("192.168.44.2"),"not hex").length()==32;
        for(String bad:new String[]{"https://reikop.io/n-web","https://reikop.io/","https://reikop.io/n-web/#nwKgsA","https://reikop.io/n-web/#nwKgs+g","https://reikop.io/n-web/#xwKgsAg","http://veloster.local:8788","https://other.example/"}){
            try{LocalQr.encode(bad);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        System.out.println("OK: veloster.local, A/AAAA/ANY, compressed questions, QU, known answers, conflicts, lease change, goodbye, IP and N Drive QR");
    }
}
