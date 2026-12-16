package com.veloster.dashboard;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import java.util.List;

/** Owns the selected phone’s PAN profile. WebSession owns the always-on web listener. */
public final class AutoPan extends Service implements Runnable {
    private static final int PAN=5;
    private final Handler handler=new Handler();
    private final DriveLoop loop=new DriveLoop();
    private final NetGuard guard=new NetGuard();
    private BluetoothAdapter adapter;
    private BluetoothDevice target;
    private volatile BluetoothProfile profile;
    private BluetoothProfile.ServiceListener binding;
    private long bindAt,bindLimit,nextCheck;
    private volatile int ign=-2;
    private int prevRoute=-3;
    private Ignition power;
    private volatile boolean disposed;
    private PanAddress address;
    private InternetUsage usage;
    private final NetGuard dashboardName=new NetGuard();
    private String step="",targetId;
    private static volatile AutoPan active;
    static boolean running(){return active!=null;}
    static boolean ignitionOn(){AutoPan instance=active;return instance!=null&&instance.ign==1;}
    private static volatile PanPeer selectedPeer;
    static String message="시동 신호 확인 중",health="",result="";
    static boolean online;
    private boolean manual,repairRequested;
    private long settleUntil,quietUntil;
    private String lastInternet="";
    static void wake(BluetoothDevice d){
        AutoPan a=active;
        if(a!=null&&d!=null&&d.getAddress().equals(a.targetId)&&!online){
            a.loop.wake();a.schedule(0);
        }
    }
    static void retry(){
        AutoPan a=active;
        if(a!=null){
            a.loop.wake();
            if(!online)a.manual=true;
            a.repairRequested=DriveLoop.repair(true,online,WebSession.inUse(),Ota.keepLink(),Ota.netError);
            a.guard.retry();a.nextCheck=a.bindAt=0;a.schedule(0);
        }
    }
    static void refresh(Context c){
        Wake.connectNow(c);Ota.recheck();retry();
    }
    static boolean supported(Context c){
        Intent action=new Intent("android.bluetooth.IBluetoothPan").setPackage("com.android.bluetooth");
        return c.getPackageManager().resolveService(action,0)!=null;
    }
    static PanPeer peer(Context c,PanAddress p){
        PanPeer current=selectedPeer;
        return current!=null&&current.matches(Wake.phone(c),p)?current:null;
    }
    // The general viewer supports an unselected gateway. The backup key never does.
    // Read live Bluetooth state on the requesting worker, independent of the UI tick.
    static boolean trusted(Context c,PanPeer session){
        if(session==null||session!=selectedPeer)return false;
        AutoPan a=active;
        if(a==null||a.disposed||a.ign!=1)return false;
        try{
            BluetoothDevice phone=a.target;
            BluetoothProfile pan=a.profile;
            if(phone==null||pan==null||!a.adapter.isEnabled())return false;
            String saved=Wake.phone(c);
            if(!phone.getAddress().equals(saved))return false;
            List<BluetoothDevice> devices=pan.getConnectedDevices();
            String only=devices.size()==1?devices.get(0).getAddress():null;
            boolean bonded=phone.getBondState()==BluetoothDevice.BOND_BONDED;
            boolean connected=pan.getConnectionState(phone)==BluetoothProfile.STATE_CONNECTED;
            PanAddress current=PanAddress.current();
            return active==a&&!a.disposed&&a.ign==1&&pan==a.profile&&saved.equals(Wake.phone(c))&&
                session.allows(selectedPeer,saved,current,bonded,devices.size(),only,connected);
        }catch(Exception|LinkageError unavailable){return false;}
    }
    static Bundle summary(Context c,boolean details){
        Bundle b=new Bundle();
        AutoPan a=active;
        boolean saved=!Wake.phone(c).isEmpty();
        boolean automatic=Wake.automatic(c);
        String stage=!saved?"CHOOSE":a==null?(automatic?"START":"MANUAL"):a.step;
        b.putBoolean("automatic",automatic);
        b.putBoolean("running",a!=null);
        if(details&&a!=null&&a.usage!=null)b.putLongArray("traffic",a.usage.snapshot());
        b.putString("stage",stage);
        b.putBoolean("selected",saved);
        b.putBoolean("online",online&&a!=null);
        b.putString("internet",online?result:"");
        b.putString("detail",a==null?"":message);
        return b;
    }
    static String recoveryHint(){
        if(!online||!"NETWORK".equals(Ota.netError))return Ota.message;
        if(WebSession.inUse())return "실시간 전송 유지 · 인터넷 자동 확인 중";
        if(Ota.recovery.pending()){
            long delay=Ota.recovery.remaining(SystemClock.elapsedRealtime());
            if(delay>0)return "인터넷 재검사 중 · 다시 연결하기까지 "+((delay+999)/1000)+"초";
        }
        return "외부 응답 없음 · 인터넷 자동 복구 중";
    }
    private void stage(String id,String text){
        if(!step.equals(id))Log.i("N-PAN","auto="+id);
        step=id;message=text;
    }
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent intent,int flags,int startId){
        String saved=Wake.phone(this);
        boolean automatic=Wake.automatic(this);
        if(!BluetoothAdapter.checkBluetoothAddress(saved)||(!automatic&&(intent==null||!intent.getBooleanExtra("once",false)))){
            stopSelf();return START_NOT_STICKY;
        }
        if(targetId==null){
            active=this;
            targetId=saved;
            PendingIntent panel=PendingIntent.getActivity(this,0,new Intent(this,PanPanel.class),0);
            startForeground(902,new Notification.Builder(this).setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
              .setContentTitle("N · 휴대폰 인터넷").setContentText("휴대폰 연결 상태 및 설정").setContentIntent(panel).build());
            stage("START","시동 신호 확인 중");
        }
        schedule(0);
        return automatic?START_STICKY:START_NOT_STICKY;
    }
    private void schedule(long delay){
        handler.removeCallbacks(this);
        if(!disposed)handler.postDelayed(this,delay);
    }
    private int power(long now){
        try{
            if(power==null)power=new Ignition(new Runnable(){
                public void run(){handler.post(new Runnable(){public void run(){schedule(0);}});}
            });
            return power.current(this,now);
        }catch(RuntimeException|LinkageError e){
            if(power!=null)power.close();
            power=null;return -1;
        }
    }
    private void bind(long now){
        if(binding!=null&&now<bindLimit)return;
        if(now<bindAt)return;
        binding=new BluetoothProfile.ServiceListener(){
            public void onServiceConnected(int id,BluetoothProfile service){
                if(binding!=this||disposed){
                    try{adapter.closeProfileProxy(id,service);}catch(RuntimeException ignored){}
                    return;
                }
                profile=service;schedule(0);
            }
            public void onServiceDisconnected(int id){
                if(binding!=this||disposed)return;
                profile=null;binding=null;bindAt=0;
                lost();loop.reset();schedule(1500);
            }
        };
        bindLimit=now+8000;
        if(!supported(this)||!adapter.getProfileProxy(this,binding,PAN)){
            binding=null;bindAt=now+3000;
            stage("PAN_DISABLED","이 내비의 블루투스 인터넷 기능을 확인하세요");
        }else stage("PAN_BIND","블루투스 인터넷 연결 준비 중");
    }
    private boolean request(String method)throws Exception{
        return Boolean.TRUE.equals(profile.getClass().getMethod(method,BluetoothDevice.class).invoke(profile,target));
    }
    private void lost(){
        selectedPeer=null;
        Ota.offline();
        online=false;address=null;usage=null;prevRoute=-3;lastInternet="";repairRequested=false;dashboardName.release();guard.release();
        result=health="";nextCheck=0;
    }
    private void disconnect(){
        lost();
        if(loop.owned&&profile!=null&&target!=null){
            try{request("disconnect");}catch(Exception ignored){}
        }
        loop.owned=false;
    }
    private void recover(String why,long now,boolean stale){
        // Only the selected PAN profile, never HFP, A2DP, the adapter or the pairing.
        // Some OEM stacks keep reporting CONNECTED after bt-pan disappeared.
        if((stale||manual)&&profile!=null&&target!=null)loop.owned=true;
        if(loop.owned){settleUntil=now+1800;Log.i("N-PAN","auto=PAN_RECOVER");}
        manual=false;
        again(why,now);
    }
    private void unbind(){
        binding=null;bindAt=0;
        if(profile!=null)try{adapter.closeProfileProxy(PAN,profile);}catch(RuntimeException ignored){}
        profile=null;
    }
    private void hold(String id,String text){
        quietUntil=0;
        if(ign!=1)Ota.recovery.reset();
        if(!id.equals(step)||loop.owned||online||profile!=null||binding!=null){
            disconnect();loop.reset();unbind();
        }
        stage(id,text);
    }
    private void again(String why,long now){
        disconnect();loop.failed(now);stage("RETRY",why+" · 재시도 대기");
    }
    private void connected(PanAddress p,long now){
        if(!p.same(address)){
            lost();address=p;usage=new InternetUsage();nextCheck=now+2000;
            selectedPeer=new PanPeer(targetId,p);
        }
        online=true;
        int route=p.routing();
        if(route!=prevRoute){
            if(prevRoute!=-3){
                Ota.offline();result="";nextCheck=now+1000;
            }
            prevRoute=route;
            Log.i("N-PAN","net="+(route==2?"PAN_MODEM":route==1?"PAN_ROUTE":route==0?"NO_ROUTE":route==-1?"OTHER_ROUTE":"ROUTE_UNKNOWN"));
        }
        guard.configure(p.name,p,route,now);
        stage("PAN_IP","휴대폰에 연결됨");
        // With the modem present, the two temporary per-host routes require
        // the JSN guard. A single native PAN default also works without it.
        boolean ready=route==2?guard.active():route==1&&guard.ready();
        if(!ready)Ota.offline();
        else if(now>=nextCheck){
            Ota.connected(this,p,usage);Ota.probe(p);
            nextCheck=now+5000;
        }
        result=!ready?(guard.ready()?"ROUTE":"CHECKING"):
            Ota.verified()?"GITHUB_OK":Ota.netError.isEmpty()?"CHECKING":"OTA_"+Ota.netError;
        if(!lastInternet.equals(result)){
            lastInternet=result;
            Log.i("N-PAN","net="+result);
        }
        int quiet=Ota.recovery.quietSeconds(now,ready&&"OTA_NETWORK".equals(result),
            WebSession.inUse(),Ota.keepLink());
        if(quiet>0){
            recover("인터넷 복구 · 휴대폰에 다시 연결합니다",now,true);
            quietUntil=now+quiet*1000L;
            return;
        }
        health="GITHUB_OK".equals(result)?"인터넷 연결됨":
            !"CHECKING".equals(result)?"휴대폰 인터넷 확인 필요":"휴대폰 인터넷 확인 중";
    }
    private void tick(long now)throws Exception{
        if(!targetId.equals(Wake.phone(this))){stopSelf();return;}
        // Deep sleep may swallow both IGN edges. Retest the path even if IGN is still on.
        if(loop.resumed(now,SystemClock.uptimeMillis())){
            if(!Wake.automatic(this)){stopSelf();return;}
            lost();
            if(power!=null)power.close();
            power=null;ign=-2;
            stage("RESUME","절전 복귀 · 시동과 인터넷 다시 확인 중");
        }
        int ignition=power(now);
        if(ignition!=ign){ign=ignition;Log.i("N-PAN","ign="+(ign==1?"ON":ign==0?"OFF":"UNKNOWN"));}
        if(ign<0){hold("NO_IGN","차량 전원 신호 확인 중 · 자동 연결 대기");return;}
        if(ign==0){
            hold("OFF","시동 꺼짐 · 다음 시동 대기");
            if(!Wake.automatic(this))stopSelf();
            return;
        }
        if(adapter==null)adapter=BluetoothAdapter.getDefaultAdapter();
        if(adapter==null||!adapter.isEnabled()){hold("BT_WAIT","시동 켜짐 · 블루투스 켜짐 대기");return;}
        if(target==null)target=adapter.getRemoteDevice(targetId);
        if(target.getBondState()!=BluetoothDevice.BOND_BONDED){
            hold("BOND_WAIT","선택한 휴대폰 페어링 확인 필요");return;
        }
        if(profile==null){bind(now);return;}
        List<BluetoothDevice> peers=profile.getConnectedDevices();
        boolean other=peers.size()>1||(!peers.isEmpty()&&!peers.contains(target));
        boolean linked=!other&&peers.contains(target);
        if(!linked&&!other&&now<quietUntil){
            stage("RETRY","인터넷 자동 복구 · "+((quietUntil-now+999)/1000)+"초 후 다시 연결");
            return;
        }
        quietUntil=0;
        if(now<settleUntil&&!other)return;
        if(repairRequested){
            repairRequested=false;
            if(DriveLoop.repair(linked,online,WebSession.inUse(),Ota.keepLink(),Ota.netError)){
                recover("휴대폰 다시 연결 중",now,true);return;
            }
        }
        if(!linked&&online){lost();loop.reset();}
        PanAddress p=linked?PanAddress.current():null;
        String iface=linked&&p==null?PanAddress.dhcpInterface():null;
        DriveLoop.State state=loop.step(now,ign,true,true,other,linked,p!=null,iface!=null);
        switch(state){
        case OTHER_PHONE:
            disconnect();loop.reset();stage("BUSY","다른 휴대폰이 인터넷을 공유하고 있습니다");break;
        case BACKOFF:
            stage("RETRY","블루투스 테더링 확인 · "+((loop.delay(now)+999)/1000)+"초 후 재시도");break;
        case CONNECT:
            boolean own=profile.getConnectionState(target)==BluetoothProfile.STATE_DISCONNECTED;
            if(own&&!request("connect")){again("휴대폰에서 연결 요청을 확인하세요",now);break;}
            loop.attempt(now,own);stage("PAN_CONNECT","선택한 휴대폰으로 연결 요청");break;
        case WAIT:
            if(loop.rejected(now,profile.getConnectionState(target)==BluetoothProfile.STATE_DISCONNECTED)){
                loop.owned=false;again("핫스팟 응답 대기",now);break;
            }
            stage("PAN_CONNECT","휴대폰 연결 중 · 개인용 핫스팟을 확인하세요");break;
        case ADDRESS:
            if(online)lost();
            if(manual&&loop.remaining(now)<(iface==null?5000:14000)){
                recover("휴대폰 다시 연결 중",now,true);break;
            }
            guard.configure(iface,null,0,now);
            String what=iface==null?"휴대폰 응답 대기":PanAddress.iface==null?"인터넷 연결 준비 중":PanAddress.stage;
            stage(iface==null?"PAN_DEVICE":"PAN_DHCP",what+"  ·  "+((loop.remaining(now)+999)/1000)+"초 남음");
            break;
        case ONLINE:
            manual=false;connected(p,now);
            if(online&&guard.active())dashboardName.configureMdns(p,now);
            else dashboardName.release();
            break;
        case TIMEOUT:
            recover(linked?(iface==null?"휴대폰 응답 없음":"주소 할당 시간 초과"):"연결 시간 초과",now,linked&&iface==null);break;
        default:hold("WAIT","연결 조건 확인 중");
        }
    }
    public void run(){
        if(disposed)return;
        long now=SystemClock.elapsedRealtime();
        try{tick(now);}
        catch(Exception|LinkageError e){
            again("휴대폰 연결 확인 실패",now);unbind();bindAt=now+5000;
        }
        schedule(ign==1?(online?2000:1000):5000);
    }
    public void onDestroy(){
        disposed=true;handler.removeCallbacksAndMessages(null);
        disconnect();unbind();dashboardName.close();guard.close();
        if(power!=null)power.close();
        if(active==this)active=null;
        stopForeground(true);
        Log.i("N-PAN","auto=END");
        super.onDestroy();
    }
}
