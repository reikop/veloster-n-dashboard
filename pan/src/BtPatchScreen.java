package com.veloster.dashboard;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.veloster.navipatch.BluetoothPatchService;
import com.veloster.navipatch.BluetoothPatchStatus;
import static com.veloster.dashboard.BtPatchFace.Mode;

/** 휴대폰 연결 설정 → 블루투스 패치: what the patch does, its progress and its result, with the one action that fits. */
public final class BtPatchScreen extends Activity implements Runnable {
    private static final long RECENT=10*60*1000L;
    private final Handler ui=new Handler();
    private BtPatchFace face;
    private LinearLayout actions;
    private String key="",shownButtons="";
    private long armed;
    /** Results are shown only for work this screen saw finish (or start); an older one gives the plain state. */
    private long opened;
    private Mode mode;
    private BluetoothPatchStatus status;
    private boolean removing;

    public void onCreate(Bundle b){
        super.onCreate(b);opened=b!=null?b.getLong("opened"):System.currentTimeMillis();
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(OtaFace.BG);
        face=new BtPatchFace(this);root.addView(face,new LinearLayout.LayoutParams(-1,0,1));
        actions=new LinearLayout(this);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,70);
        size.setMargins(24,0,24,20);root.addView(actions,size);
        setContentView(root);
    }
    public void onResume(){super.onResume();Wake.ensure(this);FloatService.stop(this);key="";shownButtons="";run();}
    public void onPause(){
        ui.removeCallbacks(this);
        if(!isFinishing())FloatService.startIfOn(this);   // finishing goes back to 휴대폰 연결, which keeps it down
        super.onPause();
    }
    public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putLong("opened",opened);}
    public void onBackPressed(){if(!BluetoothPatchService.busy(this))super.onBackPressed();}

    private static boolean recent(long when){return Math.abs(System.currentTimeMillis()-when)<RECENT;}
    private static boolean bluetoothOn(){
        try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();return a!=null&&a.isEnabled();}catch(RuntimeException e){return false;}
    }

    public void run(){
        boolean busy=BluetoothPatchService.busy(this);
        BluetoothPatchStatus s;
        // The package manager can be gone for a moment (DeadObjectException, seen in a car's error record): ask again.
        try{s=BluetoothPatchStatus.read(this);}catch(RuntimeException e){ui.postDelayed(this,1000);return;}
        String step=BluetoothPatchService.step(this);
        long since=BluetoothPatchService.since(this);
        boolean fresh=recent(since),seen=fresh&&(BluetoothPatchService.started(this)>=opened-2000||since>=opened);
        Mode m;
        if(busy)m=Mode.BUSY;
        else if((BluetoothPatchService.failed(this)||BluetoothPatchService.stopped(this))&&fresh)m=Mode.ERROR;
        else if(BluetoothPatchService.DONE.equals(step)&&seen&&s.state==BluetoothPatchStatus.PATCHED)m=Mode.DONE;
        else if(BluetoothPatchService.REMOVED.equals(step)&&seen&&s.state==BluetoothPatchStatus.NOT_PATCHED)m=Mode.REMOVED;
        else if(s.state==BluetoothPatchStatus.NO_BT||s.state==BluetoothPatchStatus.OTHER_UPDATE)m=Mode.BLOCKED;
        else if(s.state!=BluetoothPatchStatus.NOT_PATCHED&&s.pan)m=Mode.ACTIVE;
        else if(s.state==BluetoothPatchStatus.PATCHED)m=Mode.STUCK;
        else m=Mode.OFFER;
        boolean removing=BluetoothPatchService.removing(this);
        int phase=BluetoothPatchService.phase(this),pct=BluetoothPatchService.percent(this);
        if(armed>0&&SystemClock.uptimeMillis()-armed>4000)armed=0;
        String now=m+"|"+removing+"|"+phase+"|"+pct+"|"+step+"|"+s.state+"|"+s.pan+"|"+s.version;
        if(!now.equals(key)){key=now;show(m,s,removing,phase,pct);}
        mode=m;status=s;this.removing=removing;
        String b=m+"|"+removing+"|"+s.state+"|"+(armed>0);
        if(!b.equals(shownButtons)){shownButtons=b;buttons();}
        ui.postDelayed(this,250);
    }

    private void show(Mode m,BluetoothPatchStatus s,boolean removing,int phase,int pct){
        BtPatchFace f=face;
        f.mode=m;f.removing=(m==Mode.BUSY||m==Mode.ERROR||m==Mode.REMOVED)&&removing;f.phase=phase;f.percent=pct;
        f.version=s.version>0?s.version:com.veloster.navipatch.BluetoothPatcher.VERSION;
        f.started=BluetoothPatchService.started(this);
        f.detail="";f.facts=null;
        String gone="블루투스가 다시 켜질 때까지 통화와 음악이 잠시 끊깁니다. 시동을 켜 두세요.";
        switch(m){
            case BUSY:
                f.headline=BluetoothPatchService.step(this);
                String said=BluetoothPatchService.detail(this);   // e.g. the backup's megabytes
                f.detail=said.length()>0?said:removing?"순정 블루투스로 되돌리는 중입니다.":"이 내비의 순정 블루투스로 차 안에서 만듭니다.";
                f.note=gone;break;
            case ERROR:
                if(BluetoothPatchService.stopped(this)){
                    f.headline="작업이 중단되었습니다";
                    f.detail="단계: "+BluetoothPatchService.step(this);
                }else{
                    f.headline=BluetoothPatchService.step(this);
                    f.detail=BluetoothPatchService.detail(this);
                }
                // Say what the Bluetooth is now, read back, not what the step was meant to do.
                f.note=s.state==BluetoothPatchStatus.NOT_PATCHED?"지금은 순정 블루투스입니다. 데이터 백업은 /sdcard/vndashboard에 있습니다.":
                    s.state==BluetoothPatchStatus.PATCHED&&s.pan?"지금은 패치된 블루투스입니다. 잠시 뒤 다시 시도하세요.":
                    "시동을 껐다 켠 뒤 다시 시도하세요. 데이터 백업은 /sdcard/vndashboard에 있습니다.";break;
            case DONE:
                f.headline="설치했습니다";
                f.detail="블루투스로 휴대폰 인터넷을 쓸 수 있습니다.";
                f.note="휴대폰의 개인용 핫스팟이나 블루투스 테더링을 켜면 자동으로 연결합니다.";break;
            case REMOVED:
                f.headline="원래대로 되돌렸습니다";
                f.detail="순정 블루투스를 사용합니다.";
                f.note="블루투스로 휴대폰 인터넷을 쓰려면 패치를 다시 설치하세요.";break;
            case OFFER:
                f.headline=s.state==BluetoothPatchStatus.NOT_PATCHED?"인터넷 공유가 꺼져 있습니다":"패치를 다시 설치해야 합니다";
                f.detail="순정 블루투스는 인터넷 공유(PAN)가 꺼져 있습니다. 패치로 켤 수 있습니다.";
                f.note=bluetoothOn()?"설치 2~3분 동안 블루투스가 다시 시작되어 통화와 음악이 끊깁니다.":"내비의 블루투스를 켠 뒤 설치하세요.";
                break;
            case ACTIVE:
                f.headline="블루투스 패치 v"+s.version+" 사용 중";
                f.facts=new String[][]{
                    {"인터넷 공유 (PAN)","켜짐"},
                    {"순정 블루투스",s.state==BluetoothPatchStatus.FACTORY_CHANGED?"바뀜 · 패치 업데이트 필요":"일치",s.state==BluetoothPatchStatus.FACTORY_CHANGED?"!":null},
                    {"패치 버전",s.state==BluetoothPatchStatus.OUTDATED?"v"+s.version+" · 새 버전 있음":"v"+s.version+" · 최신"},
                    {"시스템 파일","바꾸지 않음"}};
                f.note="원래대로 누르면 순정 블루투스로 돌아갑니다. 블루투스 데이터는 유지됩니다.";break;
            case STUCK:
                f.headline="인터넷 공유가 아직 켜지지 않았습니다";
                f.facts=new String[][]{{"블루투스 패치","설치됨 · v"+s.version},{"인터넷 공유 (PAN)","꺼짐","!"},{"내비 블루투스",bluetoothOn()?"켜짐":"꺼짐"}};
                f.note="블루투스를 껐다 켠 뒤 다시 확인하세요. 계속되면 원래대로 되돌리세요.";break;
            default:
                f.headline="블루투스 패치를 쓸 수 없습니다";
                f.facts=new String[][]{{"블루투스",s.state==BluetoothPatchStatus.NO_BT?"찾을 수 없음":"다른 수정본 설치됨","!"}};
                f.note=s.state==BluetoothPatchStatus.NO_BT?"이 내비에서는 블루투스로 인터넷을 공유할 수 없습니다.":"다른 블루투스 수정본을 먼저 원래대로 되돌리세요.";
        }
        f.refresh();
        if(m==Mode.BUSY)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void buttons(){
        final Mode m=mode;final BluetoothPatchStatus s=status;
        actions.removeAllViews();
        if(m==Mode.BUSY){
            TextView t=new TextView(this);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,20);t.setGravity(Gravity.CENTER);
            t.setText("끝날 때까지 이 화면을 닫지 마세요.");t.setTextColor(OtaFace.AMBER);
            t.setBackgroundDrawable(OtaScreen.shape(0xff242425));actions.addView(t,new LinearLayout.LayoutParams(-1,-1));
            return;
        }
        Runnable close=new Runnable(){public void run(){finish();}};
        // 진단 보내기 in every state but the work itself: a Bluetooth problem shows up after the patch as well as before
        button("진단 보내기",false,new Runnable(){public void run(){startActivity(new android.content.Intent(BtPatchScreen.this,DiagScreen.class));}});
        Runnable install=new Runnable(){public void run(){start(true);}};
        Runnable remove=new Runnable(){public void run(){
            // two taps: the first one asks, the second within four seconds removes
            if(armed==0){armed=SystemClock.uptimeMillis();return;}   // the next tick shows the ask
            armed=0;start(false);
        }};
        switch(m){
            case ERROR:button("닫기",false,close);button("다시 시도",true,removing?new Runnable(){public void run(){start(false);}}:install);break;
            case DONE:case REMOVED:button("확인",true,close);break;
            case OFFER:button("닫기",false,close);button(s.state==BluetoothPatchStatus.NOT_PATCHED?"설치 시작":"다시 설치",true,install);break;
            case ACTIVE:
                button("닫기",false,close);
                button(armed>0?"한 번 더 누르면 되돌립니다":"원래대로",false,remove);
                if(s.state!=BluetoothPatchStatus.PATCHED)button("패치 업데이트",true,install);
                break;
            case STUCK:
                button("닫기",false,close);
                button(armed>0?"한 번 더 누르면 되돌립니다":"원래대로",false,remove);
                button("다시 확인",true,new Runnable(){public void run(){PanPanel.refresh(BtPatchScreen.this);key="";shownButtons="";}});
                break;
            default:button("닫기",true,close);
        }
    }
    private void start(boolean install){
        if(BluetoothPatchService.busy(this))return;
        BluetoothPatchService.start(this,install);
        key="";shownButtons="";
    }
    private void button(String label,boolean primary,final Runnable tap){
        TextView t=new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,22);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(label);t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        boolean warn=label.startsWith("한 번 더");
        t.setTextColor(primary?OtaFace.BG:warn?OtaFace.AMBER:OtaFace.WHITE);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},OtaScreen.shape(primary?0xff659bba:0xff32485a));
        GradientDrawable idle=OtaScreen.shape(primary?OtaFace.ICE:0xff101d28);
        if(!primary)idle.setStroke(1,warn?OtaFace.AMBER:0xff365166);
        states.addState(new int[]{},idle);
        t.setBackgroundDrawable(states);t.setFilterTouchesWhenObscured(true);
        t.setFocusable(true);t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){tap.run();}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,primary?1.85f:warn?1.6f:1);
        if(actions.getChildCount()>0)p.leftMargin=14;
        actions.addView(t,p);
    }
}
