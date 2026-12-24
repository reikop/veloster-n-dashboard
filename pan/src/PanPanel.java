package com.veloster.dashboard;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import com.veloster.navipatch.BluetoothPatchService;
import com.veloster.navipatch.BluetoothPatchStatus;
import com.veloster.i18n.UiText;

/** Local opt-in only. Neither a broadcast nor a web request can nominate a phone. */
public final class PanPanel extends Activity implements Runnable {
    private final Handler ui=new Handler();
    private PhoneFace face;
    private LinearLayout actions;
    private String last="",buttons="";
    private final List<BluetoothDevice> devices=new ArrayList<BluetoothDevice>();
    /** What a tap on each face row does. */
    private final Runnable[] taps=new Runnable[4];
    /** Our own next screen takes over: the floating window stays down meanwhile. */
    private boolean handoff;
    public static String phoneName(Context c){return Wake.name(c);}
    public static Bundle summary(Context c,boolean details){
        Bundle b=AutoPan.summary(c,details);
        b.putBoolean("updateReady",Ota.enabled());
        long[] counts=b.getLongArray("traffic");
        if(counts!=null){
            b.putString("total",InternetUsage.format(counts[0]+counts[1]));
            b.putString("received",InternetUsage.format(counts[0]));
            b.putString("sent",InternetUsage.format(counts[1]));
        }
        return b;
    }
    public static void setAutomatic(Context c,boolean on){
        if(!Wake.setAutomatic(c,on))Toast.makeText(c,"자동 연결 설정을 저장하지 못했습니다.",Toast.LENGTH_SHORT).show();
    }
    public static void refresh(Context c){WebSession.ensure(c);AutoPan.refresh(c);}

    public void onCreate(Bundle state){
        super.onCreate(state);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(OtaFace.BG);
        face=new PhoneFace(this);
        face.tap=new PhoneFace.Tap(){public void row(int i){if(taps[i]!=null)taps[i].run();}};
        root.addView(face,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(this);
        FrameLayout.LayoutParams at=new FrameLayout.LayoutParams(430,46,Gravity.TOP|Gravity.RIGHT);
        at.setMargins(0,13,24,0);root.addView(top,at);
        small(top,"앱 업데이트",1.4f,new Runnable(){public void run(){handoff=true;startActivity(new Intent(PanPanel.this,OtaScreen.class));}});
        small(top,UiText.t("사용 안내"),1.2f,new Runnable(){public void run(){handoff=true;SetupGuide.open(PanPanel.this);}});
        small(top,"닫기",1,new Runnable(){public void run(){finish();}});
        actions=new LinearLayout(this);
        FrameLayout.LayoutParams bar=new FrameLayout.LayoutParams(-1,70,Gravity.BOTTOM);
        bar.setMargins(24,0,24,20);root.addView(actions,bar);
        setContentView(root);
    }
    /** 블루투스 패치 progress, from its own process. */
    private final BroadcastReceiver patch=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
        try{if(!BluetoothPatchService.busy(PanPanel.this)&&BluetoothPatchStatus.pan(PanPanel.this))refresh(PanPanel.this);}
        catch(RuntimeException systemGone){/* the package manager restarting: the next broadcast or draw asks again */}
        draw();
    }};
    public void onResume(){
        super.onResume();Wake.ensure(this);
        handoff=false;FloatService.stop(this);   // the dashboard's own screen, as the dashboard itself
        registerReceiver(patch,new IntentFilter(BluetoothPatchService.ACTION_STATUS));
        last="";buttons="";run();
    }
    public void onPause(){
        ui.removeCallbacks(this);unregisterReceiver(patch);
        if(!handoff)FloatService.startIfOn(this);
        super.onPause();
    }
    public void run(){draw();ui.postDelayed(this,750);}

    private void openPatch(){handoff=true;startActivity(new Intent(this,BtPatchScreen.class));}
    private static boolean on(BluetoothAdapter a){try{return a!=null&&a.isEnabled();}catch(RuntimeException e){return false;}}
    /** The patch has this screen's attention while it runs and while internet sharing is off. */
    private boolean patchNeeded(BluetoothAdapter adapter){
        if(BluetoothPatchService.busy(this))return true;
        try{return on(adapter)&&!AutoPan.supported(this);}catch(RuntimeException e){return false;}
    }
    /** The 블루투스 패치 row: its value and colour, and whether it opens the patch screen. */
    private PhoneFace.Row patchRow(PhoneFace.Row r,BluetoothAdapter adapter){
        BluetoothPatchStatus s;
        try{s=BluetoothPatchStatus.read(this);}catch(RuntimeException systemGone){return r.set("블루투스 패치","확인 중",OtaFace.ICE,0);}
        if(BluetoothPatchService.busy(this)){
            int p=BluetoothPatchService.percent(this);
            return r.set("블루투스 패치","진행 중"+(p>=0?" · "+p+"%":""),OtaFace.ICE,1);
        }
        if(!on(adapter))return r.set("내비 블루투스","꺼짐",OtaFace.AMBER,0);
        if(patchNeeded(adapter)){
            if(s.state==BluetoothPatchStatus.NO_BT||s.state==BluetoothPatchStatus.OTHER_UPDATE)return r.set("블루투스 패치","사용할 수 없음",OtaFace.AMBER,1);
            return r.set("블루투스 패치",BluetoothPatchService.failed(this)?"설치 실패 · 다시 시도":"설치 필요",OtaFace.AMBER,1);
        }
        if(s.state==BluetoothPatchStatus.PATCHED)return r.set("블루투스 패치","v"+s.version+" 사용 중",OtaFace.WHITE,1);
        if(s.state==BluetoothPatchStatus.OUTDATED||s.state==BluetoothPatchStatus.FACTORY_CHANGED)return r.set("블루투스 패치","업데이트 있음",OtaFace.AMBER,1);
        return r.set("블루투스 인터넷 공유","사용 가능",OtaFace.WHITE,0);
    }

    private void draw(){
        last=Wake.phone(this);
        BluetoothAdapter adapter=null;
        try{adapter=BluetoothAdapter.getDefaultAdapter();}catch(RuntimeException ignored){}
        Arrays.fill(taps,null);
        PhoneFace f=face;
        boolean need=patchNeeded(adapter),busy=BluetoothPatchService.busy(this);
        Runnable patch=new Runnable(){public void run(){openPatch();}};
        String[] labels;
        if(!last.isEmpty()){
            Bundle b=summary(this,true);
            final boolean auto=b.getBoolean("automatic"),running=b.getBoolean("running");
            String stage=b.getString("stage","");
            boolean verified=running&&"인터넷 연결됨".equals(AutoPan.health);
            boolean trouble=need||"RETRY".equals(stage)||"BUSY".equals(stage)||"PAN_DISABLED".equals(stage)
                ||(running&&("NETWORK".equals(Ota.netError)||"휴대폰 인터넷 확인 필요".equals(AutoPan.health)));
            String name=Wake.name(this);
            f.headline=name.isEmpty()?"선택한 휴대폰":name;
            f.detail=need?"블루투스 인터넷 공유가 꺼져 있습니다":running?AutoPan.message:auto?"연결 준비 중":"수동 연결 대기";
            f.warn=trouble;f.accent=verified?OtaFace.MINT:trouble?OtaFace.AMBER:OtaFace.ICE;
            f.detailColor=need||trouble?OtaFace.AMBER:verified?OtaFace.MINT:OtaFace.ICE;
            f.level=need?0:level(stage,verified);
            f.busy=!need&&running&&!verified&&!trouble&&f.level<.86f;
            if(verified){f.value="✓";f.sub=b.getString("total","연결됨");}
            else{f.caption=need?"인터넷 공유":"휴대폰 인터넷";f.value=need?"OFF":word(stage,running);f.sub="PAN";}
            String info=!running||AutoPan.health.isEmpty()?"휴대폰 연결 후 확인":"NETWORK".equals(Ota.netError)?AutoPan.recoveryHint():AutoPan.health;
            f.rows[0].set("인터넷",info,verified?OtaFace.MINT:trouble&&running?OtaFace.AMBER:OtaFace.WHITE,0);
            f.rows[1].set("계기판 앱 사용량",b.containsKey("total")?b.getString("total")+"  ·  받음 "+b.getString("received")+" · 보냄 "+b.getString("sent"):"—",OtaFace.WHITE,0);
            f.rows[2].set("시동 시 자동 연결",auto?"켜짐":"꺼짐",auto?OtaFace.MINT:SOFT,2);f.rows[2].on=auto;
            taps[2]=new Runnable(){public void run(){setAutomatic(PanPanel.this,!auto);draw();}};
            if(patchRow(f.rows[3],adapter).kind==1)taps[3]=patch;
            f.count=4;
            f.note=need?"블루투스 패치를 설치하면 휴대폰 인터넷을 쓸 수 있습니다.":
                auto?"휴대폰의 개인용 핫스팟 또는 블루투스 테더링을 켜 주세요. 사용량은 추정치입니다.":
                running?"이번 연결은 유지됩니다. 다음 시동부터 직접 연결하세요.":"선택한 휴대폰을 기억합니다. 필요할 때 직접 연결하세요.";
            boolean pause=Ota.busy()||Ota.state==Ota.State.FETCH;
            String retry=auto?"연결 다시 확인":!running?"지금 연결":AutoPan.online?"연결 끊기":"연결 취소";
            labels=new String[]{DIAG,"기기 선택 해제"+(pause?"~":""),need?"*블루투스 패치":"*"+retry+(pause?"~":"")};
        }else{
            f.caption="휴대폰";f.value=need?"OFF":"선택";f.sub="PAN";f.level=0;f.busy=false;
            f.accent=OtaFace.ICE;f.detailColor=SOFT;f.warn=true;
            f.note=OtaFace.DATA_NOTICE+" 다운로드와 설치는 내비에서 직접 선택하세요.";
            devices.clear();f.count=0;
            if(need){
                f.headline="블루투스 인터넷 공유가 꺼져 있습니다";
                f.detail="순정 블루투스는 이 기능이 꺼져 있습니다. 패치로 켤 수 있습니다.";
                patchRow(f.rows[0],adapter);taps[0]=patch;f.count=1;
            }else if(!on(adapter)){
                f.headline="내비의 블루투스를 켜 주세요";f.detail="블루투스가 켜지면 페어링된 휴대폰이 여기에 나옵니다.";
            }else{
                Set<BluetoothDevice> paired=null;
                try{paired=adapter.getBondedDevices();}catch(RuntimeException ignored){}
                if(paired!=null)devices.addAll(paired);
                if(devices.isEmpty()){
                    f.headline="페어링된 휴대폰이 없습니다";f.detail="순정 블루투스 설정에서 휴대폰을 먼저 페어링하세요.";
                }else{
                    f.headline="자동 연결할 휴대폰";
                    f.detail="선택하면 시동 때 블루투스로 인터넷에 연결하고 새 버전을 확인합니다.";
                    for(int i=0;i<devices.size()&&i<4;i++){
                        final BluetoothDevice d=devices.get(i);
                        String n=d.getName(),id=d.getAddress();
                        f.rows[i].set(n==null?"Bluetooth":n,"··· "+id.substring(id.length()-5)+"   선택",OtaFace.ICE,1);
                        taps[i]=new Runnable(){public void run(){
                            if(!Wake.phone(PanPanel.this).isEmpty()){draw();return;}
                            try{if(Wake.enable(PanPanel.this,d)){draw();return;}}catch(RuntimeException ignored){}
                            Toast.makeText(PanPanel.this,"휴대폰 페어링 상태를 확인하세요.",Toast.LENGTH_SHORT).show();
                        }};
                    }
                    f.count=Math.min(4,devices.size());
                }
            }
            labels=need?new String[]{DIAG,"목록 다시 확인","*"+(busy?"진행 상황 보기":"블루투스 패치")}:new String[]{DIAG,"*목록 다시 확인"};
        }
        f.refresh();
        String key=Arrays.toString(labels);
        if(!key.equals(buttons)){buttons=key;actions(labels);}
    }
    private static final int SOFT=PhoneFace.SOFT;
    /** Always in the bar: a call, music or internet problem can be reported from here in every state. */
    private static final String DIAG="진단 보내기";
    private static float level(String stage,boolean verified){
        if(verified)return 1f;
        if("PAN_IP".equals(stage))return .86f;
        if("PAN_DHCP".equals(stage))return .72f;
        if("PAN_DEVICE".equals(stage))return .6f;
        if("PAN_CONNECT".equals(stage))return .45f;
        if("PAN_BIND".equals(stage))return .25f;
        if("RETRY".equals(stage)||"BUSY".equals(stage))return .3f;
        return .08f;
    }
    private static String word(String stage,boolean running){
        if(!running)return "대기";
        if("PAN_IP".equals(stage))return "확인";
        if("PAN_DHCP".equals(stage)||"PAN_DEVICE".equals(stage))return "주소";
        if("PAN_CONNECT".equals(stage))return "연결";
        if("PAN_BIND".equals(stage))return "준비";
        if("RETRY".equals(stage))return "재시도";
        if("BUSY".equals(stage))return "사용 중";
        if("OFF".equals(stage))return "꺼짐";
        if("PAN_DISABLED".equals(stage))return "OFF";
        return "대기";
    }

    /** The bottom bar: "*" marks the main action, a trailing "~" one held while an update downloads or installs. */
    private void actions(String[] labels){
        actions.removeAllViews();
        for(String raw:labels){
            final boolean primary=raw.startsWith("*"),held=raw.endsWith("~");
            final String label=raw.replace("*","").replace("~","");
            TextView t=button(label,primary,22);
            t.setEnabled(!held);t.setAlpha(held?.5f:1f);
            t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){act(label);}});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,primary?1.85f:1);
            if(actions.getChildCount()>0)p.leftMargin=14;
            actions.addView(t,p);
        }
    }
    private void act(String label){
        boolean pause=Ota.busy()||Ota.state==Ota.State.FETCH;
        if(label.equals(DIAG)){handoff=true;startActivity(new Intent(this,DiagScreen.class));}
        else if(label.equals("블루투스 패치")||label.equals("진행 상황 보기"))openPatch();
        else if(label.equals("목록 다시 확인"))draw();
        else if(label.equals("기기 선택 해제")){if(!pause&&Wake.disable(this))draw();}
        else if(!pause){
            if(!Wake.automatic(this)&&AutoPan.running())stopService(new Intent(this,AutoPan.class));
            else refresh(this);
            draw();
        }
    }
    private TextView button(String label,boolean primary,int size){
        TextView t=new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(label);t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setTextColor(primary?OtaFace.BG:OtaFace.WHITE);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},OtaScreen.shape(primary?0xff659bba:0xff32485a));
        GradientDrawable idle=OtaScreen.shape(primary?OtaFace.ICE:0xff101d28);
        if(!primary)idle.setStroke(1,0xff365166);
        states.addState(new int[]{},idle);
        t.setBackgroundDrawable(states);t.setFilterTouchesWhenObscured(true);t.setFocusable(true);
        return t;
    }
    private void small(LinearLayout row,String label,float weight,final Runnable tap){
        TextView t=button(label,false,18);
        t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){tap.run();}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,weight);
        if(row.getChildCount()>0)p.leftMargin=10;
        row.addView(t,p);
    }
}
