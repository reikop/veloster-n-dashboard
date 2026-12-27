package com.veloster.dashboard;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.util.Log;
import com.veloster.carplayhub.usb.*;
import com.veloster.vehicle.DragBoard;
import com.veloster.vehicle.LapBoard;
import com.veloster.vehicle.RankingRefresh;
import java.io.*;
import java.net.NetworkInterface;
import java.util.*;
import java.util.concurrent.*;
import static com.veloster.dashboard.ReleaseFile.*;

/** Owned by the dashboard process, never started from incoming web or Bluetooth payloads.
 * Only a signed index is fetched automatically. Download and installation each need a local tap. */
final class Ota {
    enum State { WAIT, CHECK, CURRENT, OFFER, FETCH, READY, INSTALL, SYSTEM, DONE, ERROR }
    static State state=State.WAIT;
    static String message="인터넷 연결 후 자동으로 버전을 확인합니다.";
    static int percent;
    static long bytes,received;
    static String[] installedNames={};
    static boolean resume;
    static UsbInstaller.Offer offer;
    static ReleaseFile file;
    /** The found release's notes: the signed notes asset, or else the verified dashboard APK's. */
    static String notes;
    static PanAddress address;
    private static InternetUsage usage;
    private static Context context;
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final int ID=904;
    private static long next,verifiedUntil;
    static boolean recentlyVerified(long now){return now<verifiedUntil;}
    static void recheck(){next=0;}
    static boolean verified(){return recentlyVerified(SystemClock.elapsedRealtime());}
    static String netError="";
    static final InternetRecovery recovery=new InternetRecovery();
    static boolean keepLink(){return busy()||state==State.FETCH||current!=null||probing||readingRanks||EnginePackService.running||DiagScreen.sending;}
    private static volatile int pathEpoch;
    private static boolean probing;
    private static long probeAfter;
    private static int probeFailures;
    static void probe(final PanAddress pan){
        if(current!=null||probing||address==null||verified()||busy()||SystemClock.elapsedRealtime()<probeAfter)return;
        final int id=pathEpoch;
        final InternetUsage meter=usage;
        probing=true;
        worker.execute(new Runnable(){public void run(){
            String outcome="";
            Stop stop=new Stop(){public boolean stopped(){return id!=pathEpoch;}};
            try{
                ReleaseHttp http=client(pan,meter);
                http.probe(stop);
                beacon(http,pan,stop);
                DriveSync.run(context,http,stop);
                LapSync.run(context,http,stop);
            }catch(Failure e){outcome=e.code;}
            catch(Exception e){outcome="NETWORK";}
            final String error=outcome;
            main.post(new Runnable(){public void run(){
                if(id!=pathEpoch)return;
                probing=false;
                boolean dual="BOTH_OFFLINE".equals(error);
                recovery.observed(dual);
                netError=dual?"NETWORK":error;
                Log.i("N-PAN","net="+(dual?"DUAL_TIMEOUT":error.isEmpty()?"PROBE_OK":"PROBE_ERROR"));
                if(error.isEmpty()){
                    probeAfter=0;probeFailures=0;
                    if(state==State.ERROR)next=0;
                }else probeAfter=SystemClock.elapsedRealtime()+Math.min(60000,5000<<Math.min(4,probeFailures++));
                verifiedUntil=error.isEmpty()?SystemClock.elapsedRealtime()+65000:0;
            }});
        }});
    }
    private static String beaconBody;
    private static long beaconAt;
    /** Lets the web app find this navi on the phone link; failures only skip a lookup. */
    private static void beacon(ReleaseHttp http,PanAddress pan,Stop stop){
        String body="v2 "+pan.local.getHostAddress()+" "+prefix64(pan.name)+" "+WhereToken.get(context);
        long now=SystemClock.elapsedRealtime();
        if(body.equals(beaconBody)&&now-beaconAt<600000)return;
        try{http.beacon(body,stop);beaconBody=body;beaconAt=now;Log.i("N-PAN","where=OK");}
        catch(Failure e){Log.i("N-PAN","where="+e.code);}
        catch(Exception e){Log.i("N-PAN","where=NETWORK");}
    }
    /** First 64 bits of the global IPv6 address the phone advertised on this link, or "-". */
    static String prefix64(String iface){
        try{
            BufferedReader in=new BufferedReader(new FileReader("/proc/net/if_inet6"));
            try{
                for(String line;(line=in.readLine())!=null;){
                    String[] f=line.trim().split("\\s+");
                    if(f.length==6&&f[5].equals(iface)&&"00".equals(f[3])&&f[0].matches("[23][0-9a-f]{31}"))
                        return f[0].substring(0,16);
                }
            }finally{in.close();}
        }catch(IOException ignored){}
        return "-";
    }
    private static Task current;
    private static final String BINARY="996934ecb39c512c40356766ad62eda53921556fd68ca31b51a72dba80ade46a";
    private static final String CA="796f1389bfea13c0ed78f663b765baaff54a508e5483786bd6ece73c5e3e3cbe";
    private static File root(){return new File(context.getFilesDir(),"ota");}
    private static NotificationManager notifications(){return (NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);}
    private static void report(State s,String text){
        state=s;message=text;Log.i("N-PAN","ota="+s);
        if(context==null)return;
        try{
            if(s==State.OFFER||s==State.READY){
                PendingIntent show=PendingIntent.getActivity(context,0,new Intent(context,OtaScreen.class),0);
                notifications().notify(ID,new Notification.Builder(context).setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle((betaOffer()?"N  ·  베타 업데이트   v":"N  ·  앱 업데이트   v")+file.bundle.release)
                    .setContentText(text).setContentIntent(show).setAutoCancel(true).build());
            }else notifications().cancel(ID);
        }catch(RuntimeException ignored){}
    }
    private static SharedPreferences pending(Context c){
        return c.getSharedPreferences("ota_pending",Context.MODE_PRIVATE);
    }
    // This record is never an instruction to install. Replacing our APK ends the
    // process, so verify both copies at boot, package replacement or app launch, even in manual mode.
    private static void remember(UsbInstaller.Offer plan)throws Failure{
        SharedPreferences.Editor record=pending(context).edit().clear();
        for(UsbBundle.App a:plan.apps)
            record.putString(a.packageName,a.sha256).putInt(a.packageName+".version",a.version);
        need(record.putString("release",plan.bundle.release).commit(),"SPACE");
    }
    static void verifyRestart(Context c){
        final Context app=c.getApplicationContext();
        final SharedPreferences record=pending(app);
        if(!record.contains("release")||busy())return;
        worker.execute(new Runnable(){public void run(){
            String release=record.getString("release",null);
            if(release==null)return;
            boolean ok=true;
            try{
                for(String name:new String[]{UsbBundle.HUB,UsbBundle.DASHBOARD}){
                    if(!record.contains(name))continue;
                    PackageInfo info=app.getPackageManager().getPackageInfo(name,0);
                    if(info.versionCode!=record.getInt(name+".version",0)||
                        !UsbBundle.sha256(new File(info.applicationInfo.sourceDir)).equals(record.getString(name,"")))ok=false;
                }
                if(ok){
                    clean(new File(app.getFilesDir(),"ota"),null);
                    // the next 앱 업데이트 screen opens on this version's notes
                    app.getSharedPreferences("ota_settings",Context.MODE_PRIVATE).edit().putString("notes",release).commit();
                }
                UsbInstaller.clean(app);
                UsbInstaller.takePendingSelf(app);
            }catch(Exception e){ok=false;}
            record.edit().clear().commit();
            try{
                PendingIntent show=PendingIntent.getActivity(app,0,new Intent(app,OtaScreen.class),0);
                ((NotificationManager)app.getSystemService(Context.NOTIFICATION_SERVICE)).notify(905,
                    new Notification.Builder(app).setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("N  ·  v"+release)
                    .setContentText(ok?"업데이트 완료 · 눌러서 바뀐 내용 보기":"업데이트가 완료되지 않았습니다. 다시 확인하세요.")
                    .setContentIntent(show).setAutoCancel(true).build());
            }catch(RuntimeException ignored){}
        }});
    }
    /** Installing needs power to the head unit only; driving does not matter. */
    static boolean powered(){return AutoPan.ignitionOn();}
    private static UsbInstaller.Offer ordered(UsbInstaller installer,File folder)throws Exception{
        UsbInstaller.Offer result=installer.check(folder);
        InstallOrder.selfLast(result.apps,result.installed);
        return result;
    }
    static boolean busy(){return state==State.INSTALL||state==State.SYSTEM;}
    /** Background download of a found release; on unless the driver turns it off. Installing always waits for a tap. */
    private static boolean betaOffer;
    static boolean betaOffer(){return betaOffer&&file!=null;}
    static boolean beta(){return context!=null&&context.getSharedPreferences("ota_settings",Context.MODE_PRIVATE).getBoolean("beta",false);}
    static void attach(Context c){context=c.getApplicationContext();}
    static void beta(boolean on){
        if(context==null||busy()||beta()==on)return;
        context.getSharedPreferences("ota_settings",Context.MODE_PRIVATE).edit().putBoolean("beta",on).apply();
        // A stale callback or a ready download from the other channel cannot become installable.
        if(current!=null)current.cancelled=true;
        current=null;offer=null;file=null;notes=null;betaOffer=false;
        received=bytes=next=0;percent=0;resume=false;
        report(State.WAIT,"인터넷 연결 후 자동으로 버전을 확인합니다.");
        if(address!=null)check();
    }
    static boolean auto(){return context==null||context.getSharedPreferences("ota_settings",Context.MODE_PRIVATE).getBoolean("auto",true);}
    static void auto(boolean on){
        if(context==null)return;
        context.getSharedPreferences("ota_settings",Context.MODE_PRIVATE).edit().putBoolean("auto",on).apply();
        if(on)download();
    }
    static boolean enabled(){return state==State.OFFER||state==State.READY;}
    // Read on panel open, even during a cached internet check or a GitHub outage. Reuse the
    // same serial worker and PAN route so a board never races the updater for a temporary route.
    private static boolean readingRanks;
    private static final Runnable rankWakeup=new Runnable(){public void run(){
        main.post(new Runnable(){public void run(){readRanks();}});
    }};
    private static void readRanks(){
        if(address==null||readingRanks||busy())return;
        long now=SystemClock.elapsedRealtime();
        if(!DragBoard.LIVE.due(now)&&!LapBoard.LIVE.due(now))return;
        final int id=pathEpoch;
        final PanAddress pan=address;
        final InternetUsage meter=usage;
        readingRanks=true;
        worker.execute(new Runnable(){public void run(){
            Stop stop=new Stop(){public boolean stopped(){return id!=pathEpoch;}};
            try{
                long at=SystemClock.elapsedRealtime();
                if(stop.stopped()||!DragBoard.LIVE.due(at)&&!LapBoard.LIVE.due(at))return;
                ReleaseHttp http=client(pan,meter);
                DriveSync.readDrag(context,http,stop,at);
                if(!stop.stopped())LapSync.read(context,http,stop,SystemClock.elapsedRealtime());
            }catch(Exception e){
                if(!stop.stopped()){
                    long at=SystemClock.elapsedRealtime();
                    if(DragBoard.LIVE.due(at))DragBoard.LIVE.failed(at);
                    if(LapBoard.LIVE.due(at))LapBoard.LIVE.failed(at);
                }
            }finally{
                main.post(new Runnable(){public void run(){readingRanks=false;}});
            }
        }});
    }
    static void connected(Context c,PanAddress p,InternetUsage meter){
        usage=meter;
        context=c.getApplicationContext();
        address=p;
        RankingRefresh.connected(rankWakeup);
        readRanks();
        if(!busy()&&state!=State.READY&&state!=State.FETCH&&state!=State.CHECK
            &&SystemClock.elapsedRealtime()>=next)check();
    }
    static void offline(){
        if(address==null)return;
        usage=null;
        RankingRefresh.connected(null);
        recovery.pathLost();address=null;next=verifiedUntil=0;netError="";probing=false;pathEpoch++;probeAfter=probeFailures=0;
        if(busy()||state==State.READY)return;
        if(current!=null)current.cancelled=true;
        current=null;offer=null;file=null;notes=null;
        report(State.WAIT,"인터넷 연결 후 자동으로 버전을 확인합니다.");
    }
    static void check(){
        if(address==null||busy()||state==State.FETCH||state==State.CHECK)return;
        offer=null;file=null;notes=null;bytes=0;percent=0;resume=false;
        netError="";verifiedUntil=0;
        report(State.CHECK,beta()?"정식 · 베타 버전 확인 중…":"GitHub에서 정식 버전 확인 중…");
        execute(new Task(State.CHECK));
    }
    static void download(){
        if(state!=State.OFFER||address==null||offer==null)return;
        percent=0;report(State.FETCH,"다운로드 중");
        execute(new Task(State.FETCH));
    }
    static void pause(){
        if(state!=State.FETCH||current==null)return;
        current.cancelled=true;current=null;
        resume=true;report(State.OFFER,"다운로드를 멈췄습니다. 이어받을 수 있습니다.");
    }
    static void install(){
        if(state!=State.READY||offer==null||!powered()||(betaOffer&&!beta()))return;
        percent=0;
        report(State.INSTALL,"설치 파일 재확인 중");
        execute(new Task(State.INSTALL));
    }
    static void returned(){
        if(state!=State.SYSTEM)return;
        report(State.INSTALL,"설치 결과 확인 중");
        execute(new Task(State.SYSTEM));
    }
    static Intent handoff;
    private static void execute(Task task){current=task;worker.execute(task);}
    /** The current phone link's release client (the engine pack download), or ROUTE without one. */
    static ReleaseHttp linkClient()throws Exception{
        PanAddress p=address;
        need(p!=null&&context!=null,"ROUTE");
        return client(p,usage);
    }
    private static ReleaseHttp client(final PanAddress p,InternetUsage meter)throws Exception{
        final File exe=new File(context.getApplicationInfo().nativeLibraryDir,"libvnnet.so");
        need(exe.isFile()&&exe.canExecute()&&BINARY.equals(UsbBundle.sha256(exe)),"HELPER");
        File ca=new File(context.getFilesDir(),"ota-ca.pem");
        if(!ca.isFile()||!CA.equals(UsbBundle.sha256(ca))){
            InputStream in=context.getAssets().open("updates/ca.pem");
            try{
                FileOutputStream out=new FileOutputStream(ca);
                try{byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);}
                finally{out.close();}
            }finally{in.close();}
            need(CA.equals(UsbBundle.sha256(ca)),"HELPER");
        }
        if(p.routing()==2)return new ReleaseHttp(exe,ca,new OtaHop(p),meter);
        String dns=PanAddress.property("dhcp."+p.name+".dns1");
        if(!NetPlan.ipv4(dns))dns=PanAddress.property("net.dns1");
        final String server=NetPlan.ipv4(dns)?dns:p.gateway.getHostAddress();
        return new ReleaseHttp(exe,ca,new ReleaseHttp.Route(){
            public boolean valid(){
                try{
                    NetworkInterface nic=NetworkInterface.getByInetAddress(p.local);
                    return nic!=null&&nic.isUp()&&p.name.equals(nic.getName())&&p.routing()==1;
                }catch(Exception e){return false;}
            }
            public List<String> binding(){
                String ip=p.local.getHostAddress();
                return Arrays.asList("--interface",ip,"--dns-ipv4-addr",ip,"--dns-servers",server);
            }
        },meter);
    }
    private static String error(String code){
        if("TLS".equals(code))return "보안 연결 실패 · 내비 날짜와 시간을 확인하세요.";
        if("DNS".equals(code))return "서버 주소 조회 실패 · 테더링을 확인하세요.";
        if("ROUTE".equals(code)||"NETWORK".equals(code))return "인터넷 연결을 확인하고 다시 시도하세요.";
        if("MISSING".equals(code))return "정식 업데이트 파일이 아직 없습니다.";
        if("BUSY".equals(code))return "서버가 혼잡합니다. 잠시 뒤 다시 확인하세요.";
        if("SPACE".equals(code))return "내비 저장 공간을 확인하세요.";
        if("HELPER".equals(code))return "보안 통신 모듈을 확인하지 못했습니다.";
        if("DEVICE".equals(code))return "이 내비에는 설치할 수 없습니다.";
        if("CHANGE".equals(code))return "설치된 버전이 바뀌었습니다. 다시 확인하세요.";
        if("POWER".equals(code))return "시동을 켠 상태에서 다시 시도하세요.";
        if("INSTALL".equals(code))return "설치 결과를 확인하지 못했습니다. 버전을 다시 확인하세요.";
        return "업데이트 파일을 확인할 수 없습니다. 다시 확인하세요.";
    }
    static void systemError(String code){
        handoff=null;pending(context).edit().clear().apply();
        report(State.ERROR,error(code));
    }

    private static class Task implements Runnable,Stop {
        final State action;
        final boolean includeBeta=beta();
        boolean preview=betaOffer(),betaUnavailable;
        final PanAddress pan=address;
        final InternetUsage meter=usage;
        volatile boolean cancelled;
        ReleaseFile release=file;
        UsbInstaller.Offer plan=offer;
        final long total=bytes;
        Intent fallback;
        int last=-1;
        boolean cached,installed;
        String[] names;
        String found;
        long cachedBytes;
        Task(State action){this.action=action;}
        public boolean stopped(){return cancelled;}
        void progress(final int p,final String label){
            if(p==last&&label==null)return;
            last=p;main.post(new Runnable(){public void run(){
                if(current==Task.this){percent=p;if(label!=null)message=label;}
            }});
        }
        void checkIndex(UsbInstaller installer)throws Exception{
            need(PRODUCT.equals(Build.PRODUCT)&&SDK==Build.VERSION.SDK_INT,"DEVICE");
            ReleaseHttp http=client(pan,meter);
            release=http.check(this,includeBeta);
            preview=http.isBeta();betaUnavailable=http.betaUnavailable;
            active(this);
            File folder=release.prepare(root());
            plan=ordered(installer,folder);
            names=new String[release.bundle.apps.size()];
            Map<String,File> apks=new HashMap<String,File>();
            int index=0;
            for(UsbBundle.App a:release.bundle.apps){
                try{
                    PackageInfo info=context.getPackageManager().getPackageInfo(a.packageName,0);
                    names[index]=info.versionName==null?String.valueOf(info.versionCode):info.versionName;installed=true;
                    apks.put(a.packageName,new File(info.applicationInfo.sourceDir));
                }catch(PackageManager.NameNotFoundException absent){names[index]="미설치";}
                index++;
            }
            // Unchanged entries come from the installed APK; usually about 1 MB is left to fetch instead of 32 MB.
            for(UsbBundle.App a:plan.apps){
                String result;
                try{
                    ApkDelta d=release.plan(http,a,apks.get(a.packageName),this);
                    result=d==null?"whole":d.remote+"/"+a.bytes+" in "+d.ranges;
                }catch(Failure e){if("STOP".equals(e.code))throw e;result=e.code;}
                catch(Exception e){result="ERROR";}
                Log.i("N-PAN","delta "+a.file+" "+result);
                active(this);
            }
            for(UsbBundle.App a:plan.apps){
                long size=Math.max(new File(folder,a.file+".part").length(),new File(folder,a.file).length());
                if(size>0&&size<=a.bytes){cached=true;cachedBytes+=release.progress(a,size);}
            }
            clean(root(),plan.apps.isEmpty()?null:folder);
            UsbInstaller.clean(context);
            // A few KB so the driver can read what changed before choosing to download. Missing notes never block.
            if(!plan.apps.isEmpty()){
                String result="OK";
                try{found=ReleaseNotes.verify(release.bundle.release,http.notes(release.bundle.release,this));}
                catch(Failure e){result=e.code;}
                catch(Exception e){result="NETWORK";}
                Log.i("N-PAN","notes="+result);
                active(this);
            }
        }
        void getFiles()throws Exception{
            ReleaseHttp source=client(pan,meter);
            if(preview)source.selectBeta(release);
            long base=0,needed=0;
            for(UsbBundle.App app:plan.apps){
                long got=Math.max(new File(plan.folder,app.file).length(),new File(plan.folder,app.file+".part").length());
                needed+=app.bytes-(got<=app.bytes?got:0);
            }
            need(plan.folder.getUsableSpace()>needed+total+32L*1024*1024,"SPACE");
            for(final UsbBundle.App app:plan.apps){
                final long before=base;
                progress((int)(100*base/total),label(app)+" 다운로드 중");
                release.download(source,plan.folder,app,this,new Meter(){public void received(long done){
                    final long count=Math.min(total,before+done);
                    int pct=(int)(count*100/total);
                    if(last!=pct||done==app.bytes||done==0)main.post(new Runnable(){public void run(){
                        if(current==Task.this)Ota.received=count;
                    }});
                    progress(pct,null);
                }});
                active(this);
                progress(last,label(app)+" 서명 확인 중");
                File apk=new File(plan.folder,app.file);
                release.bundle.checkApk(apk,app);
                if(UsbBundle.DASHBOARD.equals(app.packageName))found=ReleaseNotes.fromApk(apk);
                PackageInfo info=context.getPackageManager().getPackageArchiveInfo(apk.getPath(),0);
                need(info!=null&&app.packageName.equals(info.packageName)&&info.versionCode==app.version
                    &&release.bundle.release.equals(info.versionName),"INTEGRITY");
                base+=release.cost(app);
            }
        }
        void apply(UsbInstaller installer)throws Exception{
            UsbInstaller.Offer fresh=ordered(installer,plan.folder);
            need(fresh.apps.size()==plan.apps.size()&&fresh.installed.equals(plan.installed),"CHANGE");
            for(int i=0;i<fresh.apps.size();i++)
                need(fresh.apps.get(i).sha256.equals(plan.apps.get(i).sha256),"CHANGE");
            need(powered(),"POWER");
            remember(fresh);
            try{
                installer.install(fresh,new UsbInstaller.Progress(){
                    public void step(int index,int phase){
                        if(phase==UsbInstaller.INSTALL&&!powered())throw new IllegalStateException("POWER");
                        if(phase==UsbInstaller.INSTALL)progress(Math.max(0,last),label(plan.apps.get(index))+" 설치 중");
                    }
                    public void percent(int n){progress(n,null);}
                });
            }catch(Exception e){
                if("POWER".equals(e.getMessage()))throw new Failure("POWER");
                if(!UsbInstaller.refused(e))throw new Failure("INSTALL");
                // Hand only a fully verified, still-newer APK to the OEM installer.
                UsbInstaller.Offer left=ordered(installer,plan.folder);
                if(!left.apps.isEmpty()){
                    prompted=left.apps.get(0).packageName;
                    fallback=installer.installerIntent(left,left.apps.get(0));
                }
            }
        }
        void verifyResult(UsbInstaller installer)throws Exception{
            for(UsbBundle.App app:plan.apps){
                PackageInfo info=context.getPackageManager().getPackageInfo(app.packageName,0);
                if(app.version!=info.versionCode){
                    need(action==State.SYSTEM&&!app.packageName.equals(prompted)&&app.version>info.versionCode,"INSTALL");
                    UsbInstaller.Offer left=ordered(installer,plan.folder);
                    need(left.apps.size()==1&&left.apps.get(0).sha256.equals(app.sha256),"CHANGE");
                    // Only one system prompt per app, even if the second prompt is cancelled.
                    prompted=app.packageName;
                    fallback=installer.installerIntent(left,left.apps.get(0));return;
                }
                need(app.sha256.equals(UsbBundle.sha256(new File(info.applicationInfo.sourceDir))),"INSTALL");
            }
            clean(root(),null);UsbInstaller.clean(context);
        }
        public void run(){
            String failed=null;
            try{
                UsbInstaller installer=new UsbInstaller(context);
                if(action==State.CHECK)checkIndex(installer);
                else if(action==State.FETCH)getFiles();
                else{
                    if(action==State.INSTALL){prompted=null;apply(installer);}
                    if(fallback==null)verifyResult(installer);
                }
            }catch(Failure e){failed=e.code;}
            catch(Exception|LinkageError e){failed=action==State.INSTALL||action==State.SYSTEM?"INSTALL":"VERIFY";}
            final String code=failed;
            main.post(new Runnable(){public void run(){complete(code);}});
        }
        void complete(String code){
            if(current!=this||cancelled)return;
            current=null;
            if(action==State.INSTALL||action==State.SYSTEM){
                if(code!=null||fallback==null)pending(context).edit().clear().apply();
            }
            if(code!=null){
                Log.i("N-PAN","ota="+code);
                if(action==State.CHECK||action==State.FETCH){
                    netError=code;verifiedUntil=0;
                }
                next=SystemClock.elapsedRealtime()+300000;
                if(action==State.FETCH&&("NETWORK".equals(code)||"ROUTE".equals(code)||"DNS".equals(code))){
                    resume=true;report(State.OFFER,"다운로드 중단 · 다시 누르면 이어받습니다.");return;
                }
                report(State.ERROR,error(code));return;
            }
            if(action==State.CHECK){
                file=release;offer=plan;bytes=0;notes=found;betaOffer=preview;
                recovery.reset();netError="";probeAfter=probeFailures=0;verifiedUntil=SystemClock.elapsedRealtime()+65000;
                next=SystemClock.elapsedRealtime()+6L*3600000;
                for(UsbBundle.App app:plan.apps)bytes+=file.cost(app);
                resume=cached;received=cachedBytes;installedNames=names;
                if(!installed)report(State.CURRENT,"업데이트할 앱이 설치되어 있지 않습니다.");
                else if(plan.apps.isEmpty())report(State.CURRENT,betaUnavailable?"베타 확인 실패 · 정식 업데이트 없음":"설치할 새 버전이 없습니다");
                else{
                    report(State.OFFER,(preview?"베타  v":"새 버전  v")+file.bundle.release+"   ·   "+mb(bytes));
                    if(auto())download();
                }
            }else if(action==State.FETCH){
                received=bytes;if(found!=null)notes=found;report(State.READY,(preview?"베타 · ":"")+"다운로드 완료 · 설치할 수 있습니다.");
            }else if(fallback!=null){
                handoff=fallback;report(State.SYSTEM,"내비 설치 화면에서 설치를 확인하세요.");
            }else{
                percent=100;next=SystemClock.elapsedRealtime()+6L*3600000;
                report(State.DONE,"업데이트 완료  ·  v"+release.bundle.release);
            }
        }
    }
    private static String prompted;
    static String label(UsbBundle.App a){return UsbBundle.DASHBOARD.equals(a.packageName)?"N 계기판":"내 앱";}
    static String mb(long bytes){return String.format(Locale.US,"%.1f MB",bytes/1000000.0);}
}
