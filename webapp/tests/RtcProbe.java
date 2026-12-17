package com.veloster.dashboard;

import java.math.BigInteger;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.io.FileOutputStream;

/** Desktop probe: Java WebRTC endpoint speaking the rtc-test.html protocol. */
public final class RtcProbe {
    public static void main(String[] a)throws Exception{
        byte[] key=read(a[0]),cert=read(a[1]);
        int port=Integer.parseInt(a[2]);
        final String report=a[3];
        int i=0;while(!(key[i]==2&&key[i+1]==1&&key[i+2]==1&&key[i+3]==4&&key[i+4]==32))i++;
        Dtls.Identity id=new Dtls.Identity(new BigInteger(1,P256.slice(key,i+5,32)),cert);
        System.out.println("fingerprint "+id.fingerprint());
        final double loss=a.length>4?Double.parseDouble(a[4]):0;
        final java.util.Random drop=new java.util.Random();
        DatagramSocket s=new DatagramSocket(new InetSocketAddress(port)){
            public void send(java.net.DatagramPacket p)throws java.io.IOException{if(drop.nextDouble()>=loss)super.send(p);}
            public synchronized void receive(java.net.DatagramPacket p)throws java.io.IOException{
                while(true){super.receive(p);if(drop.nextDouble()>=loss)return;p.setLength(2048);}
            }
        };
        if(loss>0)System.out.println("dropping "+loss);
        if(System.getenv("RTC_DEBUG")!=null)RtcServer.debug=System.out;
        RtcServer server=new RtcServer(s,id,"vnlink","vnlink-probe-password-2026",new RtcServer.Filter(){
            public boolean allow(InetAddress x){return true;}
        },new RtcServer.Peer(){
            public void open(RtcServer.Link l,int stream,String label){log(l,"channel "+stream+" "+label);}
            public void closed(RtcServer.Link l){log(l,"closed");}
            public void message(final RtcServer.Link l,final int stream,byte[] data,boolean text){
                try{
                    String t=new String(data,"UTF-8");
                    if(t.startsWith("{\"op\":\"report\"}")){
                        FileOutputStream f=new FileOutputStream(report,true);
                        f.write(("=== java "+new java.util.Date()+"\n"+t.substring(15)+"\n").getBytes("UTF-8"));f.close();
                        log(l,"report saved");return;
                    }
                    String op=t.replaceAll(".*\"op\":\"([a-z]+)\".*","$1");
                    log(l,op);
                    if(op.equals("hello"))l.send(stream,"{\"op\":\"hello\",\"server\":\"java\",\"time\":"+System.currentTimeMillis()+"}");
                    else if(op.equals("bulk")){
                        int n=Integer.parseInt(t.replaceAll(".*\"bytes\":([0-9]+).*","$1"));
                        byte[] chunk=new byte[16384];
                        for(int sent=0;sent<n;sent+=chunk.length){
                            if(n-sent<chunk.length)chunk=new byte[n-sent];
                            while(l.buffered()>1<<20)Thread.sleep(2);
                            l.send(stream,chunk);
                        }
                        l.send(stream,"{\"op\":\"bulk-done\"}");
                    }else if(op.equals("live")){
                        final int ms=Integer.parseInt(t.replaceAll(".*\"ms\":([0-9]+).*","$1"));
                        new Thread(new Runnable(){public void run(){
                            try{
                                for(int k=0;k<ms/50;k++){l.send(stream,"{\"op\":\"live\",\"i\":"+k+",\"t\":"+System.currentTimeMillis()+"}");Thread.sleep(50);}
                                l.send(stream,"{\"op\":\"live-done\"}");
                            }catch(Exception e){log(l,"live "+e);}
                        }}).start();
                    }else l.send(stream,t);
                }catch(Exception e){log(l,"error "+e);}
            }
        });
        System.out.println("listening udp "+port);
        server.run();
    }
    static byte[] read(String f)throws java.io.IOException{java.io.File x=new java.io.File(f);byte[] b=new byte[(int)x.length()];java.io.DataInputStream in=new java.io.DataInputStream(new java.io.FileInputStream(x));in.readFully(b);in.close();return b;}
    static void log(RtcServer.Link l,String s){System.out.println(new java.text.SimpleDateFormat("HH:mm:ss.SSS").format(new java.util.Date())+" ["+l.username+" "+l.address+"] "+s);}
}
