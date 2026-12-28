package com.veloster.vehicle;

import android.app.Activity;
import android.content.*;
import com.veloster.dashboard.PanPanel;
import com.veloster.dashboard.OtaScreen;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import com.veloster.i18n.UiText;

/** Both the QR listener and the selected phone's connection manager run in this app. */
final class PhoneLink implements PitRenderer.PhoneIcon, Runnable {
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
    private boolean initialCheckFinished;
    private long initialCheckAt=-1;
    private int connectionNotice;
    public void run(){
        if(!visible)return;
        update();ui.postDelayed(this,1000);
    }
    private void update(){
        data=com.veloster.dashboard.WebSession.status();
        network=PanPanel.summary(activity,sheet!=null);
        available=network.getBoolean("selected");
        status=data.getString("stage","START");
        if(available)status=network.getString("stage","WAIT");
        else if(!online())status="CHOOSE";
        updateIndicator(SystemClock.elapsedRealtime());
        refresh();
    }
    private boolean available;
    private long tapped;
    private String status="ABSENT";
    PhoneLink(Activity owner,View view){activity=owner;dashboard=view;}
    private void refresh(){dashboard.invalidate();if(sheet!=null)sheet.invalidate();}
    void resume(){if(!visible){visible=true;run();}}
    void pause(){visible=false;ui.removeCallbacks(this);closeSheet();}
    boolean showing(){return sheet!=null;}
    void show(){
        if(sheet!=null)return;
        sheet=new Sheet();update();
        activity.addContentView(sheet,new FrameLayout.LayoutParams(-1,-1));
        sheet.requestFocus();
    }
    boolean closeSheet(){
        if(sheet==null)return false;
        if(sheet.getParent() instanceof ViewGroup)((ViewGroup)sheet.getParent()).removeView(sheet);
        sheet=null;dashboard.invalidate();return true;
    }
    private static String t(String ko,String en){return "ko".equals(UiText.language())?ko:en;}
    private boolean online(){return available?network.getBoolean("online"):data.getBoolean("online");}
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
    private boolean pending(){return online()?available&&checking():waiting();}
    private void updateIndicator(long now){
        int issue=0;
        if("RETRY".equals(status)||"LOST".equals(status)||"RETRY".equals(data.getString("stage")))issue=RED;
        else if(available&&(online()?!ok()&&!checking():"BT_WAIT".equals(status)||"BUSY".equals(status)
            ||"BOND_WAIT".equals(status)||"PAN_DISABLED".equals(status)))issue=AMBER;
        // Keep a reported problem visible during recovery; a routine recheck stays quiet.
        if(issue!=0||!pending())connectionNotice=issue;
        if(!initialCheckFinished){
            if(initialCheckAt<0&&pending())initialCheckAt=now;
            if(!pending()||issue!=0||now-initialCheckAt>=30000)initialCheckFinished=true;
        }
    }
    private void box(Canvas c,float l,float top,float r,float bottom,float radius,int color){
        rect.set(l,top,r,bottom);pen.setColor(color);pen.setStyle(Paint.Style.FILL);
        c.drawRoundRect(rect,radius,radius,pen);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int color,float width){
        pen.setStrokeWidth(width);pen.setColor(color);c.drawLine(x,y,x2,y2,pen);
    }
    public void icon(Canvas c,float x,float y,long now){icon(c,x,y,now,true);}
    public void badge(Canvas c,float x,float y,long now){icon(c,x,y,now,false);}
    private void icon(Canvas c,float x,float y,long now,boolean phone){
        int notice=connectionNotice!=0?connectionNotice:network.getBoolean("updateReady")?ICE:0;
        int color=notice!=0?notice:Theme.current().map(0xff91a5ae);
        c.save();c.translate(x,y);
        if(phone){
            box(c,-11,-13,6,13,3.5f,color);box(c,-9,-11,4,11,2,0xff14222c);
            line(c,-5,8,0,8,color,1.6f);
        }
        boolean loading=!initialCheckFinished&&pending()&&notice==0;
        if(loading||notice!=0){
            pen.setColor(0xff14222c);c.drawCircle(7,6,9,pen);pen.setColor(color);
        }
        if(loading){
            rect.set(0,-1,14,13);pen.setStrokeWidth(2.5f);pen.setStyle(Paint.Style.STROKE);
            c.drawArc(rect,(now%1100)*360f/1100,254,false,pen);pen.setStyle(Paint.Style.FILL);
        }else if(notice!=0){
            c.drawCircle(7,6,7.6f,pen);
            if(connectionNotice!=0){line(c,7,1,7,7,INK,2.3f);c.drawCircle(7,10,1.2f,pen);}
            else{line(c,7,2,7,10,INK,2);line(c,4,5,7,2,INK,2);line(c,7,2,10,5,INK,2);}
        }
        c.restore();
    }
    private String title(){
        if("MANUAL".equals(status))return t("휴대폰 연결 대기","Ready to connect");
        if(!available&&!online())return t("휴대폰 미연결","Phone not connected");
        if(online()&&!available)return web()==3?t("기기 연결됨","Device connected"):t("N Drive 준비됨","N Drive ready");
        if(!online()&&"RETRY".equals(status))return t("다시 연결 중","Reconnecting");
        if(online())return ok()?t("인터넷 연결됨","Internet online"):checking()?t("인터넷 확인 중","Checking internet"):t("인터넷 연결 확인 필요","Check phone internet");

        if("PAN_DEVICE".equals(status))return t("휴대폰 응답 대기","Waiting for phone");
        if("PAN_DHCP".equals(status))return t("인터넷 연결 준비 중","Preparing internet");
        if("BT_WAIT".equals(status))return t("블루투스 꺼짐","Bluetooth off");
        if("BUSY".equals(status))return t("다른 휴대폰 연결됨","Another phone connected");
        if("BOND_WAIT".equals(status))return t("페어링 필요","Pairing required");
        if("NO_IGN".equals(status)||"OFF".equals(status))return t("시동 대기","Waiting for ignition");
        if("PAN_DISABLED".equals(status))return t("블루투스 인터넷 사용 불가","Internet sharing unavailable");
        return waiting()?t("휴대폰 연결 중","Connecting"):t("휴대폰 미연결","Phone offline");
    }
    private String internet(){
        if(!online())return linkDetail();
        if(!available)return t("외부 연결 미확인","Not checked");
        if(ok())return t("휴대폰 데이터 사용 중","Using mobile data");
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
        if(!available)return t("연결 설정에서 휴대폰을 선택하세요","Choose a phone in Settings");
        if("MANUAL".equals(status))return t("지금 연결을 눌러 주세요","Tap Connect now");
        String detail=network.getString("detail","");
        return detail.isEmpty()?t("휴대폰 연결 대기","Waiting for phone"):t(detail,title());
    }
    private String webState(){
        if("RETRY".equals(data.getString("stage")))return t("웹 서버 다시 연결 중","Retrying web server");
        switch(web()){
            case 1:return t("공유 준비 중","Starting");
            case 2:return t("앱 연결 대기","Waiting for app");
            case 3:return data.getBoolean("signal")?t("실시간 전송 중","Streaming live"):t("휴대폰 접속 · 차량 신호 대기","Waiting for car data");

            default:return t("휴대폰 연결 대기","Waiting for phone");
        }
    }
    private boolean share(){return web()>0&&web()<4;}
    private final class Sheet extends View {
        private int down;
        private final String phoneName=PanPanel.phoneName(activity);
        private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
        Sheet(){super(activity);setFocusableInTouchMode(true);setClickable(true);setFilterTouchesWhenObscured(true);}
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
            line(c,67,y-23,446,y-23,0xff273b4e,1);
            label(c,key,68,y+3,15,85,GREY,false,false);
            label(c,value,166,y+3,17,278,color,true,false);
        }
        private void button(Canvas c,int a,int b,String title,int bg,int fg){
            box(c,a,367,b,423,11,bg);label(c,title,(a+b)/2,401,18,b-a-16,fg,true,true);
        }
        private void automatic(Canvas c){
            boolean on=network.getBoolean("automatic");
            box(c,430,42,675,92,13,0xff1b3144);
            label(c,t("시동 시 자동 연결","Auto-connect at start"),447,73,16,148,WHITE,true,false);
            if(!available){
                label(c,t("설정","Set up"),635,73,16,57,ICE,true,true);
                return;
            }
            box(c,604,52,661,82,15,on?GREEN:0xff50677c);
            pen.setColor(on?INK:WHITE);c.drawCircle(on?646:619,67,11,pen);
            label(c,on?t("켬","On"):t("끔","Off"),on?621:645,72,13,23,on?INK:WHITE,true,true);
        }
        private void usage(Canvas c){
            String total=network.getString("total","");
            box(c,65,161,446,233,12,0xff182e40);
            label(c,t("인터넷 사용량","Internet data"),79,189,17,160,WHITE,true,false);
            label(c,t("이번 연결 · 계기판 앱 추정치","Dashboard estimate · This link"),79,216,14,184,GREY,false,false);
            label(c,total.isEmpty()?"—":total,350,193,25,165,total.isEmpty()?GREY:ICE,true,true);
            if(!total.isEmpty()){
                String parts="↓ "+network.getString("received")+"   ↑ "+network.getString("sent");
                label(c,parts,350,216,13,171,GREY,false,true);
            }
        }
        private void preview(Canvas c){
            label(c,t("N Drive QR","N Drive QR"),597,133,18,236,WHITE,true,true);
            byte[] qr=data.getByteArray("qr");
            int side=qr==null?0:qr.length==625?25:qr.length==1089?33:0;   // 25 x 25, or 33 x 33 with the navi's key
            if(share()&&side>0){
                box(c,514,155,679,320,5,Color.WHITE);
                pen.setColor(Color.BLACK);pen.setAntiAlias(false);
                int cell=side==25?5:4,x0=514+(165-side*cell)/2,y0=155+(165-side*cell)/2;
                for(int i=0;i<qr.length;i++)if(qr[i]!=0){
                    int x=x0+(i%side)*cell,y=y0+(i/side)*cell;c.drawRect(x,y,x+cell,y+cell,pen);
                }
                pen.setAntiAlias(true);
                label(c,"N Drive",597,344,16,252,ICE,true,true);
                return;
            }
            box(c,476,155,718,343,15,0xff142838);
            c.save();c.translate(597,202);c.scale(2.1f,2.1f);icon(c,0,0,SystemClock.elapsedRealtime());c.restore();
            label(c,online()?"N Drive":t("휴대폰 연결","Connect phone"),597,252,22,219,WHITE,true,true);
            label(c,online()?t("QR 코드 준비 중","Preparing QR code"):t("개인용 핫스팟 또는","Enable Personal Hotspot"),597,284,16,214,GREY,false,true);
            label(c,online()?t("잠시 기다려 주세요.","Please wait."):t("블루투스 테더링을 켜세요.","or Bluetooth tethering."),597,307,16,214,GREY,false,true);
        }
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xc600060b);c.save();c.scale(getWidth()/800f,getHeight()/480f);
            box(c,36,28,764,452,19,0xff101e2b);
            box(c,65,63,90,69,2,ICE);box(c,94,63,106,69,2,RED);
            label(c,t("휴대폰 연결 정보","Phone connection"),118,73,18,275,ICE,true,false);
            automatic(c);
            label(c,title(),65,118,29,384,accent(),true,false);
            String phone=phoneName;
            if(phone.isEmpty())phone=available?t("선택한 휴대폰","Selected phone"):t("블루투스로 인터넷 공유","Bluetooth internet sharing");
            label(c,phone,67,146,17,375,WHITE,false,false);
            usage(c);
            row(c,t("인터넷","Internet"),internet(),267,online()?accent():GREY);
            row(c,"N Drive",webState(),307,web()==3?GREEN:WHITE);
            label(c,share()?t("QR을 스캔해 Chrome으로 여세요.","Scan the QR and open it in Chrome."):
                t("연결 후 QR 코드를 스캔하세요.","Scan the QR code once connected."),67,344,17,380,ICE,true,false);
            preview(c);
            box(c,692,42,746,92,11,0xff1b3144);
            line(c,710,58,728,76,WHITE,2.5f);line(c,728,58,710,76,WHITE,2.5f);
            button(c,65,242,t("연결 설정","Settings"),0xff243a4b,WHITE);
            button(c,254,446,"MANUAL".equals(status)?t("지금 연결","Connect now"):t("다시 확인","Refresh"),0xff243a4b,WHITE);
            button(c,476,718,network.getBoolean("updateReady")?t("새 업데이트","Update ready"):t("앱 업데이트","App update"),
                network.getBoolean("updateReady")?GREEN:ICE,INK);
            c.restore();
        }
        private int hit(float x,float y){
            if(x<36||x>764||y<28||y>452||x>=680&&y<102)return 1;
            if(y>=40&&y<=96&&x>=425&&x<=678)return 5;
            if(y<363||y>428)return 0;
            if(x>=65&&x<=242)return 2;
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
            if(h==5&&available){
                PanPanel.setAutomatic(activity,!network.getBoolean("automatic"));update();
            }else if(h==2||h==5)activity.startActivity(new Intent(activity,PanPanel.class));
            else if(h==3)PanPanel.refresh(activity);
            else if(h==4)activity.startActivity(new Intent(activity,OtaScreen.class));
            return true;
        }
    }
}
