package com.veloster.dashboard;

import java.net.*;
import java.io.*;
import java.util.Arrays;

/** A scripted phone. Capture all outgoing packets without joining any multicast group. */
final class PanNameCheck {
    private static final class Phone extends MulticastSocket {
        final PanAddress p;
        final Mdns dns;
        final PanName worker;
        int probes,announcements,queries,replies,goodbyes;
        boolean conflict;
        Phone(PanAddress address,PanName worker)throws IOException{
            super(null);this.worker=worker;p=address;dns=new Mdns(p.local);
        }
        public void send(DatagramPacket pkt)throws IOException{
            assert pkt.getPort()==5353;
            if(pkt.getAddress().equals(p.gateway)){
                assert queries==3&&Arrays.equals(pkt.getData(),dns.answer(Mdns.TTL));
                replies++;return;
            }
            assert pkt.getAddress().getHostAddress().equals("224.0.0.251");
            if(Arrays.equals(pkt.getData(),dns.probe()))probes++;
            else if(Arrays.equals(pkt.getData(),dns.answer(0)))goodbyes++;
            else{assert Arrays.equals(pkt.getData(),dns.answer(Mdns.TTL));announcements++;}
        }
        public void receive(DatagramPacket pkt)throws IOException{
            if(announcements==0&&!conflict){
                try{Thread.sleep(getSoTimeout());}catch(InterruptedException e){throw new IOException();}
                throw new SocketTimeoutException();
            }
            if(queries==3){worker.stop();throw new SocketTimeoutException();}
            byte[] data=conflict?new Mdns(p.gateway).answer(30):
                NameCheck.wire("0000000000010000000000000876656c6f73746572056c6f63616c0000018001");
            System.arraycopy(data,0,pkt.getData(),0,data.length);
            pkt.setLength(data.length);pkt.setPort(queries==1?1234:5353);
            pkt.setAddress(queries==0&&!conflict?InetAddress.getByName("172.20.10.3"):p.gateway);
            queries++;
        }
    }
    private static int request(Stream s,String host)throws Exception{
        Socket sock=new Socket("127.0.0.1",new URL(s.url).getPort());
        try{
            sock.setSoTimeout(3000);
            sock.getOutputStream().write(("GET / HTTP/1.1\r\nHost: "+host+"\r\n\r\n").getBytes("US-ASCII"));
            return Integer.parseInt(new BufferedReader(new InputStreamReader(sock.getInputStream(),"US-ASCII")).readLine().split(" ")[1]);
        }finally{sock.close();}
    }
    static void run()throws Exception{
        InetAddress ip=InetAddress.getByName("127.0.0.1");
        Stream s=new Stream(ip,ip,0,"__PAN_SESSION__".getBytes("US-ASCII"),null);
        Thread listener=new Thread(s);listener.start();
        try{
            String literal=s.url.substring(7),fixed=s.alias.substring(7);
            assert request(s,literal)==200&&request(s,fixed)==403;
            PanAddress pan=PanAddress.resolve("bt-pan",java.net.InetAddress.getByName("172.20.10.2"),28,"");
            PanName worker=new PanName(pan,s);
            Phone f=new Phone(pan,worker);
            try{worker.listen(f);}finally{f.close();}
            assert f.probes==3&&f.announcements==1&&f.replies==1&&f.goodbyes==1;
            assert request(s,literal)==200&&request(s,fixed)==403;
            worker=new PanName(pan,s);f=new Phone(pan,worker);f.conflict=true;
            try{worker.listen(f);}finally{f.close();}
            assert worker.status().equals("CONFLICT")&&f.announcements==0;
            // A missing interface must back off without blocking HTTP or delaying shutdown.
            PanAddress missing=PanAddress.resolve("bt-pan99999999999999999",pan.local,28,"");
            final PanName retry=new PanName(missing,s);
            Thread background=new Thread(retry);
            background.setDaemon(true);background.start();
            try{
                for(int i=0;i<100&&!"UNAVAILABLE".equals(retry.status());i++)Thread.sleep(10);
                assert "UNAVAILABLE".equals(retry.status())&&background.isAlive();
                assert request(s,literal)==200&&request(s,fixed)==403;
            }finally{retry.stop();background.join(1000);}
            assert !background.isAlive();
            assert request(s,literal)==200&&request(s,fixed)==403;
        }finally{s.stop();listener.join(3000);}
        assert !listener.isAlive();
        System.out.println("OK: mDNS probes, paired source and port, reply, withdrawal and IP fallback with mock transport");
    }
}
