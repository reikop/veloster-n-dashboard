package com.veloster.dashboard;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.util.zip.GZIPOutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** One selected PAN gateway, one viewer. All session state dies with the link. */
final class Stream implements Runnable {
    interface Actions { String call(String cmd); }
    volatile Actions settings;
    interface WebAssets { InputStream open(String name)throws IOException; }
    WebAssets assets;
    interface Source { String sample(); String odometer(); String circuit(); }
    // Browsers can preconnect to both literal IP and hostname before closing the first page.
    // Limit pending requests separately from the single authenticated viewer.
    private static final int MAX_PENDING=6;
    private final Source source;
    private final Destination.Sink navigation;
    private final Destination.Gate gate=new Destination.Gate();
    private volatile long lastNav,lastCircuit;
    boolean following(){
        long t=lastCircuit;
        return t!=0&&System.nanoTime()-t<5000000000L;
    }
    private final byte[] html,withShortcut,compressedHtml,compressedShortcut;
    private final InetAddress peer;
    private final ServerSocket listener;
    private RtcServer rtc;
    private final java.util.concurrent.atomic.AtomicInteger rtcLive=new java.util.concurrent.atomic.AtomicInteger();
    private final Set<Socket> clients=new HashSet<Socket>();
    private volatile boolean closed;
    private volatile Socket viewer;
    private long blockedUntil;
    private volatile long lastPoll;
    private volatile boolean pageSeen;
    boolean pageSeen(){return pageSeen;}
    String mode(){return viewer!=null||rtcLive.get()>0?"WS":lastNav!=0&&System.nanoTime()-lastNav<12000000000L?"NAV":lastPoll!=0&&System.nanoTime()-lastPoll<1800000000L?"HTTP":"";}
    private int failures;
    final String url,alias,code;
    private volatile boolean named,usedName;
    void allowName(boolean ready){named=ready;}
    boolean byName(){return usedName;}

    Stream(InetAddress local,InetAddress gateway,int port,byte[] html,Source source) throws IOException {
        this(local,gateway,port,html,source,null);
    }
    Stream(InetAddress local,InetAddress gateway,int port,byte[] html,Source source,Destination.Sink nav) throws IOException {
        navigation=nav;
        if(local==null||local.isAnyLocalAddress()||gateway==null)throw new IOException("Missing PAN address");
        this.source=source;this.peer=gateway;
        // Issue a fresh in-memory capability only to the selected phone's PAN gateway.
        // No identifier or secret in the QR URL, browser history or storage.
        byte[] nonce=new byte[16];new SecureRandom().nextBytes(nonce);
        StringBuilder token=new StringBuilder(32);
        for(byte b:nonce)token.append(Integer.toHexString(256+(b&255)).substring(1));
        code=token.toString();
        String template=new String(html,"UTF-8");
        if(!template.contains("__PAN_SESSION__"))throw new IOException("Missing viewer");
        listener=new ServerSocket(port,MAX_PENDING,local);
        url="http://"+local.getHostAddress()+":"+listener.getLocalPort();
        alias="http://"+Mdns.HOST+":"+listener.getLocalPort();
        template=template.replace("__PAN_SESSION__",code);
        this.html=template.replace("__LOCAL_URL__","").getBytes("UTF-8");
        withShortcut=template.replace("__LOCAL_URL__",alias).getBytes("UTF-8");
        compressedHtml=gzip(this.html);
        compressedShortcut=gzip(withShortcut);
        // The installed HTTPS app reaches the navi over a WebRTC data channel on
        // the same port number (UDP). Only the selected phone may connect.
        if(nav!=null)try{
            RtcServer.log=System.out;
            rtc=new RtcServer(new DatagramSocket(new InetSocketAddress(local,listener.getLocalPort())),
                RtcIdentity.IDENTITY,RtcIdentity.PREFIX,RtcIdentity.PASSWORD,new RtcServer.Filter(){
                    public boolean allow(InetAddress a){return !closed&&peer.equals(a);}
                },new RtcLink(new RtcLink.Calls(){
                    public String call(String op,String value){return rtcCall(op,value);}
                    public String sample(){return Stream.this.source.sample();}
                    public void live(boolean on){rtcLive.addAndGet(on?1:-1);}
                }));
        }catch(IOException unavailable){rtc=null;}
    }
    private static boolean driveCommand(String cmd){
        return cmd!=null&&cmd.matches("driveinfo [a-z]{4,12}_(ab|ba)|draginfo|(drive|drag)off|(drive|drag)join [가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9_ -]{2,16}");
    }
    private String rtcCall(String op,String value){
        if(closed)return "OFFLINE";
        Actions a=settings;
        String result;
        if(op.equals("status"))result=navigation.status();
        else if(op.equals("sample")){lastPoll=System.nanoTime();return source.sample();}
        else if(op.equals("circuit")){lastCircuit=System.nanoTime();result=source.circuit();}
        else if(op.equals("odometer"))result=readKm();
        else if(op.equals("mode"))result=a==null?"OFFLINE":a.call("vehicle");
        else if(op.equals("driverank")){
            if(!driveCommand(value))return null;
            result=a==null?"OFFLINE":a.call(value);
        }
        else if(op.equals("where"))result=a==null?"OFFLINE":a.call("where");
        else if(op.equals("rank"))result=a==null?"OFFLINE":a.call("rank");
        else if(op.equals("laps"))result=a==null?"OFFLINE":a.call("laps");
        else if(op.equals("trace")){
            // 기록 → 분석: one kept lap trace (LapSync names: time-circuit-Lnumber)
            if(value==null||!value.matches("trace [0-9]{10,16}-[a-z_]{2,20}-L[0-9]{1,4}"))return null;
            result=a==null?"OFFLINE":a.call(value);
        }
        else if(op.equals("nick")){
            // 서킷 순위: the nickname this car claims on reikop.io (LapBoard checks the characters)
            if(value==null||value.length()>40||!value.startsWith("nick ")||value.indexOf('\n')>=0)return null;
            result=a==null?"OFFLINE":a.call(value);
        }
        else if(op.equals("pair")){
            // Backup link: the dashboard seals the car's backup root to this RSA key.
            if(value==null||!value.matches("pair [89a-f][0-9a-f]{510}[13579bdf]"))return null;
            result=a==null?"OFFLINE":a.call(value);
        }
        else if(op.equals("nset")){
            // One N CUSTOM item from the selected phone: item, choice, ESC OFF confirmed.
            if(value==null||!value.matches("nset [0-8] [0-3] [01]"))return null;
            result=a==null?"OFFLINE":a.call(value);
        }
        else if(op.equals("mileage")){
            if(value==null||!value.matches("mileage [0-9a-f]{32} [0-9a-f]{64}"))return null;
            result=a==null?"OFFLINE":a.call(value);
        }else if(op.equals("navsearch")){
            // 내비 검색: the stock navigation's own search, its list back to the selected phone
            if(!(navigation instanceof NaviRows.Finder)||!NaviRows.keyword(value))return null;
            result=((NaviRows.Finder)navigation).find(value);
        }else if(op.equals("destination")){
            if(value==null||value.length()>Destination.MAX||!value.matches("(?s)[0-9a-f]{24}\n(route|search)\n.*"))return null;
            byte[] bytes;
            try{bytes=value.getBytes("UTF-8");}catch(UnsupportedEncodingException e){return null;}
            if(bytes.length>Destination.MAX)return null;
            result=send(Destination.parse(bytes));
        }else return null;
        lastNav=System.nanoTime();
        return result;
    }
    private static byte[] gzip(byte[] input)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        GZIPOutputStream zip=new GZIPOutputStream(bytes);
        try{zip.write(input);}finally{zip.close();}
        return bytes.toByteArray();
    }
    private static boolean acceptsGzip(String accepted){
        if(accepted!=null)for(String token:accepted.split(","))if("gzip".equalsIgnoreCase(token.trim()))return true;
        return false;
    }
    boolean watching(){return !mode().isEmpty();}
    boolean running(){return !closed;}

    public void run(){
        if(rtc!=null)new Thread(rtc,"N-RTC").start();
        try{
            while(!closed) {
                final Socket s=listener.accept();
                synchronized(this) {
                    if(closed||!peer.equals(s.getInetAddress())||clients.size()>=MAX_PENDING+(viewer==null?0:1)){close(s);continue;}
                    clients.add(s);
                }
                new Thread(new Runnable(){public void run(){
                    try{serve(s);}catch(IOException ignored){}
                    finally{
                        synchronized(Stream.this){clients.remove(s);if(viewer==s)viewer=null;}
                        close(s);
                    }
                }},"N-PAN-client").start();
            }
        } catch(IOException ignored){} finally{stop();}
    }

    private synchronized int authorize(String supplied) {
        long now=System.nanoTime()/1000000;
        if(blockedUntil!=0 && now<blockedUntil)return 429;
        if(!code.equals(supplied)){
            if(++failures>=5){failures=0;blockedUntil=now+30000;}
            return 403;
        }
        if(closed)return 503;
        failures=0;
        return 200;
    }
    private synchronized int claim(Socket s,String supplied){
        int auth=authorize(supplied);
        if(auth!=200)return auth;
        if(s==null&&viewer!=null)return 409;
        if(s==null)lastPoll=System.nanoTime();
        else lastPoll=0;
        if(viewer!=null)close(viewer);
        viewer=s;
        return 200;
    }
    private synchronized String send(Destination place){
        if(closed)return "CLOSED";
        return gate.submit(navigation,place,System.nanoTime()/1000000L);
    }
    private final java.util.concurrent.atomic.AtomicBoolean readingKm=new java.util.concurrent.atomic.AtomicBoolean();
    private String readKm(){
        if(!readingKm.compareAndSet(false,true))return "BUSY";
        try{return closed?"CLOSED":source.odometer();}
        finally{readingKm.set(false);}
    }
    private void handlePhone(String route,HashMap<String,String> fields,InputStream in,OutputStream out)throws IOException{
        boolean post=route.startsWith("POST");
        if(navigation==null){reply(out,404,"text/plain");return;}
        String pin=fields.get("x-n-code");
        if((post&&!fields.containsKey("origin"))||pin==null||!pin.matches("[0-9a-f]{32}")){
            reply(out,403,"text/plain");return;
        }
        int auth=authorize(pin);
        if(auth!=200){reply(out,auth,"text/plain");return;}
        String result;
        if(post){
            String length=fields.get("content-length"),type=fields.get("content-type");
            if(length==null||!length.matches("[1-9][0-9]{0,3}")||Integer.parseInt(length)>Destination.MAX||
               fields.containsKey("transfer-encoding")||!"text/plain;charset=UTF-8".equalsIgnoreCase(type)){
                reply(out,400,"text/plain");return;
            }
            byte[] bytes=new byte[Integer.parseInt(length)];
            long start=System.nanoTime();
            for(int offset=0;offset<bytes.length;){
                int n=in.read(bytes,offset,bytes.length-offset);
                if(n<0||System.nanoTime()-start>3000000000L)return;
                offset+=n;
            }
            if(route.equals("POST /settings HTTP/1.1")){
                String cmd=new String(bytes,"UTF-8");
                if(!driveCommand(cmd)&&!cmd.matches("list|rank|laps|trace [0-9]{10,16}-[a-z_]{2,20}-L[0-9]{1,4}|nick [^\\n]{1,34}|backup|restore [0-9]{13}|custom [012]{5}[01][012][0123][012][01]|draft|vehicle|pair [89a-f][0-9a-f]{510}[13579bdf]|mileage [0-9a-f]{32} [0-9a-f]{64}")){
                    reply(out,400,"text/plain");return;
                }
                Actions a=settings;
                result=closed||a==null?"OFFLINE":a.call(cmd);
            }else if(route.equals("POST /navsearch HTTP/1.1")){
                String q=new String(bytes,"UTF-8");
                result=closed?"CLOSED":!(navigation instanceof NaviRows.Finder)||!NaviRows.keyword(q)?"INVALID":((NaviRows.Finder)navigation).find(q);
            }else result=send(Destination.parse(bytes));
        }else if(route.equals("GET /odometer HTTP/1.1"))result=readKm();
        else if(route.equals("GET /circuit HTTP/1.1")){
            lastCircuit=System.nanoTime();
            result=source.circuit();
        }else result=navigation.status();
        lastNav=System.nanoTime();
        reply(out,200,"text/plain; charset=utf-8");
        out.write(result.getBytes("UTF-8"));   // ASCII words, or 내비 검색 names
    }
    private void serve(Socket s) throws IOException {
        s.setSoTimeout(1200);s.setTcpNoDelay(true);
        BufferedInputStream in=new BufferedInputStream(s.getInputStream());
        OutputStream out=s.getOutputStream();
        StringBuilder header=new StringBuilder();
        long start=System.nanoTime();
        while(header.length()<4096) {
            int ch=in.read();
            if(ch<0||ch>127||System.nanoTime()-start>3000000000L)return;
            if(header.length()==0)s.setSoTimeout(2500);
            header.append((char)ch);
            int n=header.length();
            if(ch=='\n'&&n>=4&&header.substring(n-4).equals("\r\n\r\n"))break;
        }
        if(header.length()>=4096)return;
        String[] lines=header.toString().split("\r\n");
        HashMap<String,String> fields=new HashMap<String,String>();
        for(int i=1;i<lines.length;i++){
            int p=lines[i].indexOf(':');if(p<1)return;
            String name=lines[i].substring(0,p).toLowerCase(Locale.US);
            if(fields.put(name,lines[i].substring(p+1).trim())!=null)return;
        }
        String origin=fields.get("origin");
        String endpoint="http://"+fields.get("host");
        boolean fixed=named&&alias.equalsIgnoreCase(endpoint);
        if((!fixed&&!url.equals(endpoint))||(origin!=null&&!endpoint.equalsIgnoreCase(origin))){
            reply(out,403,"text/plain");return;
        }
        // Only this small adapter can be embedded, and only by our HTTPS site.
        // All data requests still originate here and require the live PAN session.
        if(fixed&&assets!=null&&"GET /app-link HTTP/1.1".equals(lines[0])){
            InputStream file=assets.open("app-link.js");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try{
                byte[] buffer=new byte[4096];int n;
                while((n=file.read(buffer))!=-1)bytes.write(buffer,0,n);
            }finally{file.close();}
            String script=bytes.toString("UTF-8").replace("__PAN_SESSION__",code);
            byte[] page=("<!doctype html><meta charset=utf-8><title>N Drive</title><script>"+script+"</script>").getBytes("UTF-8");
            boolean zip=acceptsGzip(fields.get("accept-encoding"));
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"+
                "Connection: close\r\nCache-Control: private, no-store\r\nReferrer-Policy: no-referrer\r\n"+
                (zip?"Content-Encoding: gzip\r\nVary: Accept-Encoding\r\n":"")+
                "X-Content-Type-Options: nosniff\r\nContent-Security-Policy: default-src 'none'; "+
                "script-src 'unsafe-inline'; connect-src 'self' ws://veloster.local:8787/live; "+
                "frame-ancestors https://reikop.io; base-uri 'none'; form-action 'none'\r\n\r\n").getBytes("US-ASCII"));
            out.write(zip?gzip(page):page);
            if(!closed){pageSeen=true;usedName=true;}
            return;
        }
        // Public resources are selected from fixed paths only. The two UI
        // parts never contain a token. The launcher verifies and stores them
        // separately, including when it received them from the installed app.
        boolean view="GET /car-view.bin HTTP/1.1".equals(lines[0]);
        if(assets!=null&&(view||"GET /car-art.bin HTTP/1.1".equals(lines[0]))){
            InputStream file=assets.open(view?"car-view.bin.gz":"car-art.bin.gz");
            try{
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n"+
                    "Content-Encoding: gzip\r\nCache-Control: private, no-store\r\nConnection: close\r\n"+
                    "Cross-Origin-Resource-Policy: same-origin\r\nContent-Security-Policy: default-src 'none'\r\n"+
                    "X-Content-Type-Options: nosniff\r\n\r\n").getBytes("US-ASCII"));
                byte[] buffer=new byte[16384];int n;
                while(!closed&&(n=file.read(buffer))!=-1)out.write(buffer,0,n);
            }finally{file.close();}
            return;
        }
        String asset=null;
        if("GET /n-web.webmanifest HTTP/1.1".equals(lines[0]))asset="n-web.webmanifest";
        else if("GET /apple-touch-icon.png HTTP/1.1".equals(lines[0])||
                "GET /apple-touch-icon-precomposed.png HTTP/1.1".equals(lines[0]))asset="apple-touch-icon.png";
        else if("GET /n-web-48.png HTTP/1.1".equals(lines[0])||
                "GET /favicon.ico HTTP/1.1".equals(lines[0]))asset="n-web-48.png";
        else if("GET /n-web-192.png HTTP/1.1".equals(lines[0]))asset="n-web-192.png";
        else if("GET /n-web-512.png HTTP/1.1".equals(lines[0]))asset="n-web-512.png";
        if(asset!=null&&assets!=null){
            String mime=asset.endsWith(".png")?"image/png":"application/manifest+json; charset=utf-8";
            InputStream file=assets.open(asset);
            try{
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: "+mime+
                    "\r\nCache-Control: private, max-age=86400\r\nConnection: close\r\n"+
                    "Cross-Origin-Resource-Policy: same-origin\r\nX-Content-Type-Options: nosniff\r\n\r\n").getBytes("US-ASCII"));
                byte[] block=new byte[8192];int n;
                while(!closed&&(n=file.read(block))!=-1)out.write(block,0,n);
            }finally{file.close();}
            return;
        }
        if("GET / HTTP/1.1".equals(lines[0])){
            boolean zip=acceptsGzip(fields.get("accept-encoding")),shortcut=named&&!fixed;
            reply(out,200,"text/html; charset=utf-8",zip);
            out.write(zip?(shortcut?compressedShortcut:compressedHtml):(shortcut?withShortcut:html));
            if(fixed)usedName=true;
            pageSeen=true;return;
        }
        if("POST /settings HTTP/1.1".equals(lines[0])||"POST /destination HTTP/1.1".equals(lines[0])||"POST /navsearch HTTP/1.1".equals(lines[0])||"GET /status HTTP/1.1".equals(lines[0])||
           "GET /circuit HTTP/1.1".equals(lines[0])||"GET /odometer HTTP/1.1".equals(lines[0])){
            handlePhone(lines[0],fields,in,out);return;
        }
        if("GET /sample HTTP/1.1".equals(lines[0])){
            String pin=fields.get("x-n-code");
            if(pin==null||!pin.matches("[0-9a-f]{32}")){reply(out,403,"text/plain");return;}
            int check=claim(null,pin);
            reply(out,check,"application/json");
            if(check==200)out.write(source.sample().getBytes("US-ASCII"));
            return;
        }
        if(!"GET /live HTTP/1.1".equals(lines[0])){reply(out,404,"text/plain");return;}
        String key=fields.get("sec-websocket-key"),protocol=fields.get("sec-websocket-protocol");
        if(origin==null||!"websocket".equalsIgnoreCase(fields.get("upgrade"))||
           !(" "+fields.get("connection")).toLowerCase(Locale.US).matches(".*\\bupgrade\\b.*")||
           !"13".equals(fields.get("sec-websocket-version"))||key==null||
           !key.matches("[A-Za-z0-9+/]{22}==")||protocol==null||!protocol.matches("n-live-v1, *session-[0-9a-f]{32}")){
            reply(out,400,"text/plain");return;
        }
        int status=claim(s,protocol.substring(protocol.length()-32));
        if(status!=200){reply(out,status,"text/plain");return;}
        out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"+
            "Sec-WebSocket-Accept: "+acceptKey(key)+"\r\nSec-WebSocket-Protocol: n-live-v1\r\n\r\n").getBytes("US-ASCII"));
        s.setSoTimeout(20000);
        stream(s,in,out);
    }
    // RFC 6455. The server sends one unfragmented text message per sample.
    static String acceptKey(String key) throws IOException {
        final String abc="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        byte[] hash;
        try{hash=MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes("US-ASCII"));}
        catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
        StringBuilder result=new StringBuilder(28);
        int bits=0,value=0;
        for(byte b:hash){
            value=(value<<8)|(b&255);bits+=8;
            while(bits>=6){bits-=6;result.append(abc.charAt((value>>bits)&63));}
        }
        return result.append(abc.charAt((value<<(6-bits))&63)).append('=').toString();
    }
    static void frame(OutputStream out,int type,byte[] bytes)throws IOException{
        int n=bytes.length,header=n<=125?2:4;
        if(n>65535||(type>=8&&n>125))throw new IOException("Frame too long");
        byte[] packet=new byte[header+n];
        packet[0]=(byte)(128|type);
        if(header==2)packet[1]=(byte)n;
        else{packet[1]=126;packet[2]=(byte)(n>>>8);packet[3]=(byte)n;}
        System.arraycopy(bytes,0,packet,header,n);
        synchronized(out){out.write(packet);}
    }
    private void stream(final Socket s,InputStream input,final OutputStream out)throws IOException{
        new Thread(new Runnable(){public void run(){
            try{
                int count=0;
                while(!closed&&viewer==s){
                    frame(out,1,source.sample().getBytes("US-ASCII"));
                    if(++count%80==0)frame(out,9,new byte[0]);
                    Thread.sleep(100);
                }
            }catch(IOException|InterruptedException ignored){}finally{close(s);}
        }},"N-PAN-samples").start();
        DataInputStream in=new DataInputStream(input);
        while(!closed&&viewer==s){
            int type=in.readUnsignedByte(),n=in.readUnsignedByte();
            if(type<136||type>138||n<128||n>253)return; // only masked close, ping, pong
            byte[] mask=new byte[4],body=new byte[n-128];in.readFully(mask);in.readFully(body);
            for(int i=0;i<body.length;i++)body[i]^=mask[i%4];
            if(type==136){frame(out,8,new byte[0]);return;}
            if(type==137)frame(out,10,body);
        }
    }
    private static void reply(OutputStream out,int status,String type)throws IOException{
        reply(out,status,type,false);
    }
    private static void reply(OutputStream out,int status,String type,boolean zipped)throws IOException{
        out.write(("HTTP/1.1 "+status+(status==200?" OK":" Error")+"\r\nContent-Type: "+type+
            (zipped?"\r\nContent-Encoding: gzip\r\nVary: Accept-Encoding":"")+
            "\r\nConnection: close\r\nCache-Control: no-store\r\nReferrer-Policy: same-origin\r\nX-Frame-Options: DENY\r\nX-Content-Type-Options: nosniff"+
            "\r\nContent-Security-Policy: default-src 'none'; manifest-src 'self'; img-src 'self' data: blob:; font-src data:; connect-src 'self' https://reikop.io/n-web/search.php https://reikop.io/n-web/ocr.php https://reikop.io/n-web/laps.php; script-src 'unsafe-inline' 'wasm-unsafe-eval'; worker-src 'self' blob:; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'\r\n\r\n").getBytes("US-ASCII"));
    }
    private static void close(Socket s){try{s.close();}catch(IOException ignored){}}
    synchronized void stop(){
        closed=true;
        try{listener.close();}catch(IOException ignored){}
        if(rtc!=null)rtc.stop();
        for(Socket s:clients)close(s);
        viewer=null;
    }
}
