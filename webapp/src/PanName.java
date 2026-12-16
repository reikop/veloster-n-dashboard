package com.veloster.dashboard;

import java.io.IOException;
import java.net.*;
import java.util.Collections;
import java.util.Random;

/** One worker per shared PAN lease. mDNS failure must never take down HTTP or the OTA route. */
final class PanName implements Runnable {
    private final PanAddress pan;
    private final Mdns dns;
    private final Stream server;
    private final InetAddress group;
    private volatile boolean stopped;
    private volatile String state="PROBE";
    private volatile boolean queried;

    PanName(PanAddress p,Stream server)throws IOException{
        this.server=server;
        pan=p;dns=new Mdns(p.local);group=InetAddress.getByName(Mdns.GROUP);
    }
    boolean ready(){return "READY".equals(state);}
    String status(){return ready()&&queried?"QUERY":state;}
    synchronized void stop(){stopped=true;notifyAll();server.allowName(false);}
    private void send(MulticastSocket socket,byte[] data,InetAddress to)throws IOException{
        socket.send(new DatagramPacket(data,data.length,to,Mdns.PORT));
    }
    private long now(){return System.nanoTime()/1000000L;}
    public void run(){
        // On the head unit the PAN lease can precede multicast availability.
        // Retry just this listener. A real name conflict ends the attempt for this lease.
        int delay=2000;
        while(!stopped){
            state="PROBE";queried=false;
            try{serve();return;}
            catch(IOException|RuntimeException transientFailure){state="UNAVAILABLE";}
            catch(LinkageError unsupported){state="UNAVAILABLE";return;}
            finally{server.allowName(false);}
            synchronized(this){
                if(stopped)return;
                try{wait(delay);}
                catch(InterruptedException end){Thread.currentThread().interrupt();return;}
            }
            delay=Math.min(30000,delay*2);
        }
    }
    private void serve()throws IOException{
        MulticastSocket socket=null;
        try{
            NetworkInterface link=NetworkInterface.getByName(pan.name);
            if(stopped||!PanAddress.pan(pan.name)||link==null||!link.isUp()||
                !Collections.list(link.getInetAddresses()).contains(pan.local))throw new IOException();
            socket=new MulticastSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(Mdns.PORT));
            socket.setNetworkInterface(link);
            socket.setTimeToLive(255);
            socket.joinGroup(new InetSocketAddress(group,Mdns.PORT),link);
            listen(socket);
        }finally{
            if(socket!=null)socket.close();
        }
    }
    void listen(MulticastSocket socket)throws IOException{
        byte[] probe=dns.probe(),answer=dns.answer(Mdns.TTL),buffer=new byte[Mdns.MAX+1];
        DatagramPacket in=new DatagramPacket(buffer,buffer.length);
        long due=now()+new Random().nextInt(251),lastMulticast=-10000,lastUnicast=-10000;
        int sent=0;
        while(!stopped){
            long t=now();
            if(t>=due){
                if(sent<3){send(socket,probe,group);due=t+250;}
                else{
                    send(socket,answer,group);
                    if(stopped)break;
                    server.allowName(true);lastMulticast=t;state="READY";
                    due=sent==3?t+1000:Long.MAX_VALUE;
                }
                sent++;
            }
            socket.setSoTimeout((int)Math.max(1,Math.min(250,due-t)));
            in.setLength(buffer.length);
            try{socket.receive(in);}catch(SocketTimeoutException tick){continue;}
            if(stopped||!pan.gateway.equals(in.getAddress())||in.getPort()!=Mdns.PORT)continue;
            int kind=dns.inspect(buffer,in.getLength());
            if(kind==Mdns.CONFLICT){state="CONFLICT";return;}
            if(kind==Mdns.IGNORE||!ready())continue;
            queried=true;t=now();
            if(kind==Mdns.UNICAST&&t-lastMulticast<Mdns.TTL*250L){
                if(t-lastUnicast>=100){send(socket,answer,pan.gateway);lastUnicast=t;}
            }else if(t-lastMulticast>=1000){
                send(socket,answer,group);lastMulticast=t;
            }
        }
        if(ready())send(socket,dns.answer(0),group);
    }
}
