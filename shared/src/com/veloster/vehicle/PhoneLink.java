package com.veloster.vehicle;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import com.veloster.i18n.UiText;

/** QR and status come from the embedded listener. A paired connection manager can supply
 * additional connectivity diagnostics, but never owns or starts the web session. */
final class PhoneLink implements ServiceConnection, PitRenderer.PhoneIcon, Runnable {
    private static final String PACKAGE="com.veloster.pan", CONTRACT="com.veloster.pan.dashboard.v1";
    private static final int GREY=0xffa2b6c6,ICE=0xff97d8ff,GREEN=0xff64ecc0,AMBER=0xffffb754,
        WHITE=0xfff2f8ff,RED=0xffff6773,INK=0xff09151f;
    private final Activity activity;
    private final View dashboard;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private Sheet sheet;
    private Bundle data=new Bundle(),network=new Bundle();
    private final Handler ui=new Handler();
    private boolean visible;
    public void run(){
        if(!visible)return;
        data=com.veloster.dashboard.WebSession.status();
        status=data.getString("stage","START");
        if("WAIT".equals(status)&&available)status=network.getString("stage","WAIT");
        refresh();ui.postDelayed(this,1000);
    }
    private boolean bound,trusted,available;
    private IBinder bridge;
    private long tapped;
    private String status="ABSENT";
    private final Messenger updates=new Messenger(new Handler(){
        public void handleMessage(Message msg){
            if(msg.what!=1||!bound||bridge==null)return;
            network=msg.getData();available=true;
            refresh();
        }
    });
    PhoneLink(Activity owner,View view){activity=owner;dashboard=view;}
    private void refresh(){dashboard.invalidate();if(sheet!=null)sheet.invalidate();}
    private void clear(String state){
        available=false;bridge=null;network=new Bundle();refresh();
    }
    void resume(){
        if(visible)return;visible=true;run();
        trusted=false;
        try{
            PackageManager pm=activity.getPackageManager();
            trusted=pm.checkSignatures(activity.getPackageName(),PACKAGE)==PackageManager.SIGNATURE_MATCH;
            if(trusted){
                Intent i=new Intent().setClassName(PACKAGE,PACKAGE+".DashBridge");
                if(pm.resolveService(i,0)!=null){
                    clear("START");bound=activity.bindService(i,this,Context.BIND_AUTO_CREATE);
                    if(visible)return;visible=true;run();
                }
            }
        }catch(RuntimeException ignored){}
        clear(trusted?"OLD":"ABSENT");
    }
    void pause(){
        visible=false;ui.removeCallbacks(this);closeSheet();
        if(bound)try{activity.unbindService(this);}catch(RuntimeException ignored){}
        bound=false;clear("START");
    }
    public void onServiceConnected(ComponentName name,IBinder service){
        if(!bound||!PACKAGE.equals(name.getPackageName()))return;
        bridge=service;command(0);
    }
    public void onServiceDisconnected(ComponentName name){clear("LOST");}
    private void command(int action){
        if(bridge==null)return;
        Parcel p=Parcel.obtain();
        try{
            p.writeInterfaceToken(CONTRACT);p.writeInt(action);p.writeStrongBinder(updates.getBinder());
            if(!bridge.transact(IBinder.FIRST_CALL_TRANSACTION,p,null,IBinder.FLAG_ONEWAY))clear("LOST");
        }catch(RemoteException e){clear("LOST");}catch(RuntimeException e){clear("LOST");}
        finally{p.recycle();}
    }
    boolean showing(){return sheet!=null;}
    void show(){
        if(sheet!=null)return;
        sheet=new Sheet();
        activity.addContentView(sheet,new FrameLayout.LayoutParams(-1,-1));
        sheet.requestFocus();
    }
    boolean closeSheet(){
        if(sheet==null)return false;
        if(sheet.getParent() instanceof ViewGroup)((ViewGroup)sheet.getParent()).removeView(sheet);
        sheet=null;dashboard.invalidate();return true;
    }
    private static String t(String ko,String en){return "ko".equals(UiText.language())?ko:en;}
    private boolean online(){return data.getBoolean("online");}
    private String net(){return network.getString("internet","");}
    private int web(){return data.getInt("web");}
    private boolean ok(){return "HTTPS_OK".equals(net())||"GITHUB_OK".equals(net());}
    private boolean checking(){return net().length()==0||"CHECKING".equals(net());}
    private boolean waiting(){
        return "PAN_CONNECT".equals(status)||"PAN_DHCP".equals(status)||"PAN_DEVICE".equals(status)
            ||"PAN_BIND".equals(status)||"START".equals(status)||"RESUME".equals(status);
    }
    private int accent(){
        if(online())return !available?(web()==3?GREEN:ICE):ok()?GREEN:checking()?ICE:AMBER;
        return waiting()?ICE:"RETRY".equals(status)||"LOST".equals(status)?RED:GREY;
    }
    private void box(Canvas c,float l,float top,float r,float bottom,float radius,int color){
        rect.set(l,top,r,bottom);pen.setColor(color);pen.setStyle(Paint.Style.FILL);
        c.drawRoundRect(rect,radius,radius,pen);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int color,float width){
        pen.setStrokeWidth(width);pen.setColor(color);c.drawLine(x,y,x2,y2,pen);
    }
    public void icon(Canvas c,float x,float y,long now){
        int color=accent();
        c.save();c.translate(x,y);
        box(c,-11,-13,6,13,3.5f,color);box(c,-9,-11,4,11,2,0xff14222c);
        line(c,-5,8,0,8,color,1.6f);
        if(web()==3)for(int i=0;i<3;i++)line(c,-6+i*3,4,-6+i*3,-i*3,ICE,1.8f);
        pen.setColor(0xff14222c);c.drawCircle(7,6,9,pen);pen.setColor(color);
        if(online()?available&&checking():waiting()){
            rect.set(0,-1,14,13);pen.setStrokeWidth(2.5f);pen.setStyle(Paint.Style.STROKE);
            c.drawArc(rect,(now%1100)*360f/1100,254,false,pen);pen.setStyle(Paint.Style.FILL);
        }else{
            c.drawCircle(7,6,7.6f,pen);
            if(!online())line(c,3,6,11,6,INK,2);
            else if(ok()||!available){line(c,3,6,6,9,INK,2);line(c,5.4f,9,11,3,INK,2);}
            else{line(c,7,1,7,7,INK,2.3f);c.drawCircle(7,10,1.2f,pen);}
        }
        c.restore();
    }
    private String title(){
        if(online()&&!available)return web()==3?t("기기 연결됨","Device connected"):t("웹 계기판 준비됨","Web dashboard ready");
        if("RETRY".equals(status))return t("웹 서버 다시 연결 중","Retrying web server");
        if(online())return ok()?t("인터넷 연결됨","Internet online"):checking()?t("인터넷 확인 중","Checking internet"):t("PAN 연결 · 인터넷 미확인","PAN only · Check internet");

        if("PAN_DEVICE".equals(status))return t("PAN 장치 확인 중","Waiting for PAN device");
        if("PAN_DHCP".equals(status))return t("주소 받는 중","Getting address");
        if("BT_WAIT".equals(status))return t("블루투스 꺼짐","Bluetooth off");
        if("BUSY".equals(status))return t("다른 휴대폰 연결됨","Another phone connected");
        if("BOND_WAIT".equals(status))return t("페어링 필요","Pairing required");
        if("NO_IGN".equals(status)||"OFF".equals(status))return t("시동 대기","Waiting for ignition");
        if("PAN_DISABLED".equals(status))return t("PAN 서비스 대기","Waiting for PAN service");
        return waiting()?t("휴대폰 연결 중","Connecting"):t("휴대폰 미연결","Phone offline");
    }
    private String internet(){
        if(!online())return t("연결 후 확인","Waiting for PAN");
        if(!available)return t("외부 연결 미확인","Not checked");
        if(ok())return network.getBoolean("modem")?t("OTA 접속 확인 · 차량 통신망 유지","OTA online · Vehicle network retained"):t("HTTPS 접속 확인","HTTPS verified");
        if(checking())return t("휴대폰으로 접속 확인 중","Checking via phone");
        String n=net();
        if(n.contains("DNS"))return t("서버 주소 조회 실패","DNS lookup failed");
        if(n.contains("TLS")||n.equals("HTTP_ONLY"))return t("보안 연결 실패 · 내비 시각 확인","TLS failed · Check clock");
        if(n.contains("ROUTE"))return t("인터넷 경로 없음","No internet route");
        if(n.equals("PORTAL"))return t("핫스팟 로그인 확인 필요","Check hotspot sign-in");
        if(n.equals("WEB_FAILED")||n.equals("OTA_NETWORK"))return t("접속 실패 · 모바일 데이터 확인","Offline · Check phone data");
        return t("업데이트 서버 확인 실패","Update check failed");
    }
    private String linkDetail(){
        if(online())return t("블루투스 PAN 연결됨","Bluetooth PAN connected");
        if("RETRY".equals(status))return t("기존 웹 공유를 종료하세요","Check for another server");
        return t(data.getString("detail","PAN 연결 대기"),"Waiting for Bluetooth PAN");
    }
    private String webState(){
        switch(web()){
            case 1:return t("공유 준비 중","Starting");
            case 2:return t("QR 스캔 대기","Scan to connect");
            case 3:return data.getBoolean("signal")?t("실시간 전송 중","Streaming live"):t("휴대폰 접속 · 차량 신호 대기","Waiting for car data");

            default:return t("자동 연결 대기","Standing by");
        }
    }
    private boolean share(){return web()>0&&web()<4;}
    private final class Sheet extends View {
        private int down;
        private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
        Sheet(){super(activity);setFocusableInTouchMode(true);setClickable(true);}
        private void label(Canvas c,String s,float x,float y,float size,float limit,int color,boolean bold,boolean center){
            if(s==null)return;
            text.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            text.setColor(color);text.setTextSize(size);text.setTextScaleX(1);
            text.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
            float w=text.measureText(s);
            if(w>limit)text.setTextScaleX(limit/w);
            c.drawText(s,x,y,text);
        }
        private void row(Canvas c,String key,String value,int y,int color){
            line(c,67,y-28,446,y-28,0xff273b4e,1);
            label(c,key,68,y+3,15,85,GREY,false,false);
            label(c,value,166,y+3,17,278,color,true,false);
        }
        private void button(Canvas c,int a,int b,String title,int bg,int fg){
            box(c,a,367,b,423,11,bg);label(c,title,(a+b)/2,401,18,b-a-16,fg,true,true);
        }
        private void preview(Canvas c){
            byte[] qr=data.getByteArray("qr");
            if(share()&&qr!=null&&qr.length==625){
                box(c,498,114,696,312,6,Color.WHITE);
                pen.setColor(Color.BLACK);pen.setAntiAlias(false);
                for(int i=0;i<625;i++)if(qr[i]!=0){
                    int x=522+(i%25)*6,y=138+(i/25)*6;c.drawRect(x,y,x+6,y+6,pen);
                }
                pen.setAntiAlias(true);
                label(c,data.getString("url",""),597,338,16,260,ICE,true,true);
                return;
            }
            box(c,476,111,718,343,15,0xff142838);
            c.save();c.translate(597,184);c.scale(2.5f,2.5f);icon(c,0,0,SystemClock.elapsedRealtime());c.restore();
            label(c,online()?t("웹 계기판","Web dashboard"):t("휴대폰 연결","Connect phone"),597,252,22,219,WHITE,true,true);
            label(c,online()?t("QR을 켜고 휴대폰 카메라로","Show QR and scan with"):t("개인용 핫스팟 또는","Enable Personal Hotspot"),597,284,16,214,GREY,false,true);
            label(c,online()?t("스캔하면 바로 열립니다.","your phone camera."):t("블루투스 테더링을 켜세요.","or Bluetooth tethering."),597,307,16,214,GREY,false,true);
        }
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xc600060b);c.save();c.scale(getWidth()/800f,getHeight()/480f);
            box(c,36,28,764,452,19,0xff101e2b);
            box(c,64,52,94,57,2,ICE);box(c,98,52,110,57,2,RED);
            label(c,"PHONE   /   BLUETOOTH PAN",121,61,14,254,ICE,true,false);
            label(c,title(),65,111,31,379,accent(),true,false);
            String phone=network.getString("phone","");
            if(phone.length()==0)phone=t("테더링 기기 전용 · 자동 공유","Auto-share with tethering device");
            label(c,phone,67,145,18,375,WHITE,false,false);
            row(c,t("휴대폰","Phone"),linkDetail(),197,online()?GREEN:GREY);
            row(c,t("인터넷","Internet"),internet(),247,online()?accent():GREY);
            row(c,t("웹 계기판","Web"),webState(),297,web()==3?GREEN:WHITE);
            String alias=data.getString("alias","");
            label(c,alias.length()>0?alias:t("PAN 연결 시 QR로 접속하세요.","Scan the QR code when PAN is ready."),67,337,18,380,ICE,true,false);
            preview(c);
            box(c,692,42,746,92,11,0xff1b3144);
            line(c,710,58,728,76,WHITE,2.5f);line(c,728,58,710,76,WHITE,2.5f);
            if(trusted)button(c,65,242,t("연결 설정","Settings"),0xff243a4b,WHITE);
            button(c,trusted?254:65,446,t("다시 확인","Refresh"),0xff243a4b,WHITE);
            button(c,476,718,t("닫기","Done"),ICE,INK);
            c.restore();
        }
        private int hit(float x,float y){
            if(x<36||x>764||y<28||y>452||x>=680&&y<102)return 1;
            if(y<363||y>428)return 0;
            if(x>=65&&x<=242)return trusted?2:3;
            if(x>=254&&x<=446)return 3;
            return x>=476&&x<=718?4:0;
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int h=hit(e.getX()*800/getWidth(),e.getY()*480/getHeight());
            if(e.getAction()==MotionEvent.ACTION_DOWN)down=h;
            if(e.getAction()==MotionEvent.ACTION_CANCEL)down=0;
            if(e.getAction()!=MotionEvent.ACTION_UP||h==0||h!=down)return true;
            down=0;
            if(h==1){closeSheet();return true;}
            long now=SystemClock.elapsedRealtime();if(now-tapped<550)return true;tapped=now;
            if(h==2&&trusted){
                try{activity.startActivity(new Intent().setClassName(PACKAGE,PACKAGE+".Panel"));}
                catch(RuntimeException ignored){clear("ABSENT");}
            }else if(h==3){
                if(available)command(1);
                com.veloster.dashboard.WebSession.ensure(activity);
            }else if(h==4)closeSheet();
            return true;
        }
    }
}
