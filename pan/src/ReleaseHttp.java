package com.veloster.dashboard;

import java.io.*;
import java.net.URL;
import java.util.*;
import static com.veloster.dashboard.ReleaseFile.*;

/** HTTPS byte ranges only. Every redirect is checked before starting the next process. */
final class ReleaseHttp implements Source {
    static final String BASE="https://github.com/reikop/veloster-n-dashboard/releases/";
    // An opt-in mirror of the signed ZIP prefix. Neither URLs nor APKs come from this host.
    static final String BETA_INDEX="https://reikop.io/n-web/ota-beta.bin";
    private String selectedBeta;
    boolean betaUnavailable;
    static final String ASSET="/vn-usb-update.zip";
    /** The engine recording pack, its own license inside; fetched whole on request and pinned by its SHA-256. */
    static final String PACK="/vn-engine-nemesis-v1.zip";
    /** A release's notes, signed with the update key (ReleaseNotes); read before the download. */
    static final String NOTES="/vn-release-notes.bin";
    interface Route {
        boolean valid();
        List<String> binding();
    }
    interface Scoped extends Route {
        void begin(String host)throws Exception;
        void end();
    }
    private static final String AGENT="N-Dashboard";
    // The allowed URLs are ASCII, with no nonstandard port or fragment.
    // This is the complete HTTP/1.1 request generated for one ranged GET.
    static int requestBytes(URL url,String range){
        return "GET  HTTP/1.1\r\nHost: \r\nRange: bytes=\r\nUser-Agent: \r\nAccept: */*\r\n\r\n".length()
            +url.getFile().length()+url.getAuthority().length()+range.length()+AGENT.length();
    }
    private final File curl,ca;
    private final Route route;
    private String latestTag;
    private final InternetUsage usage;
    ReleaseHttp(File exe,File pem,Route route,InternetUsage usage){
        curl=exe;ca=pem;this.route=route;this.usage=usage;
    }
    static String version(String location)throws Exception{return version(location,ASSET);}
    static String version(String location,String file)throws Exception{
        String prefix=BASE+"download/v";
        need((ASSET.equals(file)||PACK.equals(file)||NOTES.equals(file))&&location!=null&&location.startsWith(prefix)&&location.endsWith(file),"HOST");
        String tag=location.substring(prefix.length(),location.length()-file.length());
        need(tag.matches("[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"),"HOST");
        return tag;
    }
    static void asset(String location)throws Exception{
        need(location!=null&&location.length()<8192&&location.matches("[!-~]+")&&location.indexOf('\\')<0,"HOST");
        URL url=new URL(location);
        need("https".equals(url.getProtocol())&&"release-assets.githubusercontent.com".equals(url.getAuthority())
            &&url.getRef()==null&&url.getPath().matches("/github-production-release-asset/1430667807/[a-fA-F0-9-]{36}"),"HOST");
    }
    void probe(Stop stop)throws Exception{
        // Only validate the HTTPS redirect, without a second release download.
        try{version(request(BASE+"latest/download"+ASSET,0,1,null,stop));}
        catch(Failure primary){
            if(!"NETWORK".equals(primary.code))throw primary;
            // A service-specific failure must not disrupt a working PAN. Use the other
            // existing HTTPS host without following any redirect or accepting content.
            active(stop);
            try{request("https://release-assets.githubusercontent.com/",0,1,null,stop);}
            catch(Failure second){
                if("NETWORK".equals(second.code))throw new Failure("BOTH_OFFLINE");
                if("STOP".equals(second.code))throw second;
            }
            throw new Failure("PRIMARY");
        }
    }
    ReleaseFile check(Stop stop)throws Exception{
        latestTag=null;
        ReleaseFile f=ReleaseFile.latest(this,stop);
        need(f.bundle.release.equals(latestTag),"SIGNATURE");
        return f;
    }
    static boolean newerPair(int dash,int hub,int oldDash,int oldHub){
        return dash>=oldDash&&hub>=oldHub&&(dash>oldDash||hub>oldHub);
    }
    static String named(String release,String file,boolean beta)throws Exception{
        String plain=BASE+"download/v"+release+file;
        need(version(plain,file).equals(release),"HOST");
        if(!beta)return plain;
        need(ASSET.equals(file)||NOTES.equals(file),"HOST");
        return BASE+"download/v"+release+"-beta"+file;
    }
    boolean isBeta(){return selectedBeta!=null;}
    void selectBeta(ReleaseFile release){selectedBeta=release.bundle.release;}
    ReleaseFile check(Stop stop,boolean optIn)throws Exception{
        selectedBeta=null;betaUnavailable=false;
        ReleaseFile stable=check(stop);
        if(!optIn)return stable;
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(PREFIX);
            request(BETA_INDEX,0,PREFIX,bytes,stop);
            ReleaseFile candidate=ReleaseFile.parse(bytes.toByteArray());
            active(stop);
            if(newerPair(candidate.bundle.apps.get(0).version,candidate.bundle.apps.get(1).version,
                    stable.bundle.apps.get(0).version,stable.bundle.apps.get(1).version)){
                // Check the immutable tag before offering. A removed beta must not hide stable updates.
                selectBeta(candidate);
                bytes.reset();
                get(selectedBeta,0,PREFIX,bytes,stop);
                ReleaseFile tagged=ReleaseFile.parse(bytes.toByteArray());
                need(Arrays.equals(tagged.data,candidate.data),"SIGNATURE");
                return tagged;
            }
        }catch(Exception e){
            active(stop);
            betaUnavailable=true;
        }
        selectedBeta=null;
        return stable;
    }
    public void get(String release,long start,int length,OutputStream out,Stop stop)throws Exception{
        need(length>0&&length<=64*1024*1024&&start>=0&&start<=134217728,"RANGE");
        String url=release==null?BASE+"latest/download"+ASSET:named(release,ASSET,release.equals(selectedBeta));
        if(release==null){
            url=request(url,start,length,null,stop);
            latestTag=version(url);
        }
        String cdn=request(url,start,length,null,stop);
        asset(cdn);
        request(cdn,start,length,out,stop);
    }
    /** One whole fixed asset of a named release (the engine pack); the caller checks its length and SHA-256. */
    void fetch(String release,String file,int length,OutputStream out,Stop stop)throws Exception{
        need(PACK.equals(file)&&length>0&&length<=8*1024*1024,"RANGE");
        range(release,file,0,length,out,stop);
    }
    /** The notes asset of a named release, unverified: its 264-byte head, then the text length it names. */
    byte[] notes(String release,Stop stop)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        range(release,NOTES,0,ReleaseNotes.HEAD,out,stop);
        range(release,NOTES,ReleaseNotes.HEAD,ReleaseNotes.length(out.toByteArray()),out,stop);
        return out.toByteArray();
    }
    private void range(String release,String file,long start,int length,OutputStream out,Stop stop)throws Exception{
        String url=named(release,file,release.equals(selectedBeta));
        String cdn=request(url,start,length,null,stop);
        asset(cdn);
        request(cdn,start,length,out,stop);
    }
    private static String line(InputStream in,int[] budget)throws IOException{
        StringBuilder s=new StringBuilder();
        while(--budget[0]>=0){
            int c=in.read();
            if(c<0)throw new EOFException();
            if(c=='\n')return s.toString().trim();
            need(c!=0&&s.length()<8192,"PROTOCOL");
            s.append((char)c);
        }
        throw new Failure("PROTOCOL");
    }
    static String response(InputStream in,long start,int length,OutputStream out,Stop stop)throws Exception{
        int[] budget={32768};
        String status=line(in,budget);
        need(status.matches("HTTP/1\\.[01] [0-9]{3}( .*)?"),"PROTOCOL");
        int code=Integer.parseInt(status.substring(9,12));
        if(code==404)throw new Failure("MISSING");
        if(code==403||code==429)throw new Failure("BUSY");
        need(out==null?(code==302||code==301||code==307||code==308):code==206,"RANGE");
        String redirect=null,range=null,size=null;
        for(;;){
            String header=line(in,budget);
            if(header.length()==0)break;
            int i=header.indexOf(':');need(i>0,"PROTOCOL");
            String key=header.substring(0,i),value=header.substring(i+1).trim();
            if("Location".equalsIgnoreCase(key)){need(redirect==null,"PROTOCOL");redirect=value;}
            if("Content-Range".equalsIgnoreCase(key)){need(range==null,"PROTOCOL");range=value;}
            if("Content-Length".equalsIgnoreCase(key)){need(size==null,"PROTOCOL");size=value;}
        }
        if(out==null){need(redirect!=null,"HOST");return redirect;}
        String prefix="bytes "+start+"-"+(start+length-1)+"/";
        need(range!=null&&range.startsWith(prefix)&&range.substring(prefix.length()).matches("[0-9]{1,9}")
            &&Long.parseLong(range.substring(prefix.length()))>=start+length
            &&(size==null||String.valueOf(length).equals(size)),"RANGE");
        byte[] buffer=new byte[32768];
        while(length>0){
            active(stop);
            int n=in.read(buffer,0,Math.min(buffer.length,length));
            if(n<0)throw new EOFException();
            out.write(buffer,0,n);length-=n;
        }
        need(in.read()==-1,"RANGE");
        return null;
    }
    static final String WHERE="https://reikop.io/n-web/where.php";
    /** Tells the site this navi's private address on the phone link, through the phone. */
    void beacon(String body,Stop stop)throws Exception{
        need(body.matches("v2 [0-9.]{7,15} ([0-9a-f]{16}|-) [0-9a-f]{32}"),"PROTOCOL");
        Scoped scope=route instanceof Scoped?(Scoped)route:null;
        try{
            if(scope!=null)scope.begin("reikop.io");
            active(stop);need(route.valid(),"ROUTE");
            List<String> command=new ArrayList<String>(Arrays.asList(curl.getPath(),"-q","--silent","--globoff",
                "--ipv4","--http1.1","--proto","=https","--tlsv1.2","--cacert",ca.getPath(),"--proxy","","--noproxy","*",
                "--connect-timeout","5","--max-time","10","--max-filesize","4096","--fail","--user-agent",AGENT,
                "--header","Content-Type: text/plain","--data-binary",body));
            command.addAll(route.binding());
            command.add("--url");command.add(WHERE);
            Process child=new ProcessBuilder(command).start();
            try{
                child.getOutputStream().close();
                InputStream in=usage.count(child.getInputStream(),body.length()+WHERE.length()+160);
                byte[] buffer=new byte[512];
                while(in.read(buffer)!=-1)active(stop);
                need(child.waitFor()==0,"NETWORK");
            }finally{child.destroy();}
        }finally{if(scope!=null)scope.end();}
    }
    static final String DIAG="https://reikop.io/n-web/diag.php";
    /** 블루투스 진단: the deflated report (DiagReport), on the owner's request only; the server's reply names it. */
    void diag(File body,String id,Stop stop)throws Exception{
        need(id.matches("[a-hj-km-np-z2-9]{8}")&&body.isFile()&&body.length()>0&&body.length()<=(2<<20),"PROTOCOL");
        Scoped scope=route instanceof Scoped?(Scoped)route:null;
        try{
            if(scope!=null)scope.begin("reikop.io");
            active(stop);need(route.valid(),"ROUTE");
            List<String> command=new ArrayList<String>(Arrays.asList(curl.getPath(),"-q","--silent","--globoff",
                "--ipv4","--http1.1","--proto","=https","--tlsv1.2","--cacert",ca.getPath(),"--proxy","","--noproxy","*",
                "--connect-timeout","5","--max-time","120","--max-filesize","4096","--fail","--user-agent",AGENT,
                "--header","Content-Type: application/octet-stream","--header","X-N-Diag: v1 "+id,
                "--data-binary","@"+body.getPath()));
            command.addAll(route.binding());
            command.add("--url");command.add(DIAG);
            Process child=new ProcessBuilder(command).start();
            try{
                child.getOutputStream().close();
                InputStream in=usage.count(child.getInputStream(),(int)body.length()+DIAG.length()+240);
                ByteArrayOutputStream reply=new ByteArrayOutputStream();
                byte[] buffer=new byte[512];
                for(int n;(n=in.read(buffer))!=-1;){active(stop);reply.write(buffer,0,n);}
                need(child.waitFor()==0,"NETWORK");
                need(reply.toString("UTF-8").contains("\"ok\":true"),"PROTOCOL");
            }finally{child.destroy();}
        }finally{if(scope!=null)scope.end();}
    }
    static final String LAPS="https://reikop.io/n-web/laps.php";
    /** Fixed ranking endpoint: a JSON POST. Credentials and the opt-in VIN travel over stdin, never in process arguments. */
    String[] laps(String body,Stop stop)throws Exception{return laps(null,body,null,stop);}
    /** A JSON POST (body) or a ranking GET (query, with this car's token for its rank). The token goes to curl as a
     *  header on stdin, so it never appears in process arguments either. Status and body. */
    String[] laps(String query,String body,String token,Stop stop)throws Exception{
        byte[] data=(query==null?body:token==null?"":"X-N-Token: "+token+"\n").getBytes("UTF-8");
        need(query==null?body!=null&&token==null&&data.length<=2048
            :body==null&&(query.matches("\\?track=[a-z_]{2,20}(&layout=[a-z0-9]{2,4}:[0-9,]{1,60})?")
                ||("?drag=1".equals(query)&&token==null)),"PROTOCOL");
        need(token==null||token.matches("[0-9a-f]{64}"),"PROTOCOL");
        Scoped scope=route instanceof Scoped?(Scoped)route:null;
        try{
            if(scope!=null)scope.begin("reikop.io");
            active(stop);need(route.valid(),"ROUTE");
            List<String> command=new ArrayList<String>(Arrays.asList(curl.getPath(),"-q","--silent","--globoff",
                "--ipv4","--http1.1","--proto","=https","--tlsv1.2","--cacert",ca.getPath(),"--proxy","","--noproxy","*",
                "--connect-timeout","5","--max-time","10","--max-filesize","65536","--user-agent",AGENT,
                "--write-out","\n%{http_code}"));
            if(query==null){command.add("--header");command.add("Content-Type: application/json");command.add("--data-binary");command.add("@-");}
            else if(token!=null){command.add("--header");command.add("@-");}
            command.addAll(route.binding());
            command.add("--url");command.add(query==null?LAPS:LAPS+query);
            Process child=new ProcessBuilder(command).start();
            try{
                child.getOutputStream().write(data);child.getOutputStream().close();
                InputStream in=usage.count(child.getInputStream(),data.length+LAPS.length()+200);
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))!=-1;){active(stop);out.write(buffer,0,n);need(out.size()<=70000,"SIZE");}
                need(child.waitFor()==0,"NETWORK");
                String text=new String(out.toByteArray(),"UTF-8");
                int cut=text.lastIndexOf('\n');
                need(cut>=0&&text.substring(cut+1).matches("[1-5][0-9][0-9]"),"NETWORK");
                return new String[]{text.substring(cut+1),text.substring(0,cut)};
            }finally{child.destroy();}
        }finally{if(scope!=null)scope.end();}
    }
    private static class Watch {volatile boolean done,lost;}
    private String request(String url,long at,int size,OutputStream out,final Stop stop)throws Exception{
        active(stop);
        Scoped scope=route instanceof Scoped?(Scoped)route:null;
        try{
            if(scope!=null)scope.begin(new URL(url).getHost());
            return transfer(url,at,size,out,stop);
        }finally{if(scope!=null)scope.end();}
    }
    private String transfer(String url,long at,int size,OutputStream out,final Stop stop)throws Exception{
        active(stop);need(route.valid(),"ROUTE");
        String range=at+"-"+(at+size-1);
        int sent=requestBytes(new URL(url),range);
        List<String> command=new ArrayList<String>(Arrays.asList(curl.getPath(),"-q","--silent","--globoff",
            "--ipv4","--http1.1","--proto","=https","--tlsv1.2","--cacert",ca.getPath(),"--proxy","","--noproxy","*",
            "--connect-timeout",size==1?"5":"10","--max-time",size==1?"10":size<=PREFIX||out==null?"45":"1800","--speed-time","30",
            "--speed-limit","1","--max-filesize",String.valueOf(out==null?8192:size),
            "--range",range,"--user-agent",AGENT,"--dump-header","-"));
        command.addAll(route.binding());
        command.add("--url");command.add(url);
        final Process child=new ProcessBuilder(command).start();
        final Watch watch=new Watch();
        Thread watcher=new Thread(new Runnable(){public void run(){
            try{
                while(!watch.done){
                    Thread.sleep(500);
                    if(!watch.done&&(stop.stopped()||!route.valid())){watch.lost=true;child.destroy();break;}
                }
            }catch(InterruptedException ignored){}
        }},"ota-route");
        watcher.setDaemon(true);watcher.start();
        InputStream in=new BufferedInputStream(usage.count(child.getInputStream(),sent),32768);
        try{
            child.getOutputStream().close();
            String result;
            try{result=response(in,at,size,out,stop);}
            catch(EOFException failure){result=null;if(child.waitFor()==0)throw new Failure("NETWORK");}
            if(out==null&&result!=null)while(in.read()!=-1){active(stop);}
            int exit=child.waitFor();
            active(stop);need(!watch.lost&&route.valid(),"ROUTE");
            if(exit!=0)throw new Failure(exit==60||exit==35?"TLS":exit==6?"DNS":exit==63?"RANGE":"NETWORK");
            return result;
        }finally{
            watch.done=true;watcher.interrupt();child.destroy();
            try{in.close();child.getErrorStream().close();}catch(IOException ignored){}
        }
    }
}
