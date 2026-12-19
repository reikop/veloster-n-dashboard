package com.veloster.dashboard;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.veloster.navipatch.BluetoothDiag;
import com.veloster.navipatch.DiagReport;
import com.veloster.navipatch.QrCode;
import java.io.File;
import java.util.List;

/**
 * 블루투스 패치 → 진단 보내기: the Bluetooth report gathered as root and kept whole on /sdcard. With the phone's
 * internet up, the whole report goes to reikop.io at once and its number is shown. Without it (or when that fails),
 * the most useful part as at most four QR pages: the phone's camera opens each, and once all are scanned the phone
 * posts them and shows the number.
 */
public final class DiagScreen extends Activity {
    private final Handler ui=new Handler();
    private Face face;
    private LinearLayout actions;
    /** An upload is under way: the phone link stays up (Ota.keepLink). */
    static volatile boolean sending;
    private volatile String[] pages;
    private volatile String step="준비 중",id,saved,failed,sendError;
    private volatile boolean sent;
    private volatile int sentKb;
    private volatile byte[] whole;
    private volatile String qrText;
    private int page;
    private QrCode qr;

    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        android.widget.FrameLayout root=new android.widget.FrameLayout(this);
        root.setBackgroundColor(OtaFace.BG);
        face=new Face(this);root.addView(face,new android.widget.FrameLayout.LayoutParams(-1,-1));
        actions=new LinearLayout(this);
        android.widget.FrameLayout.LayoutParams corner=new android.widget.FrameLayout.LayoutParams(320,64,Gravity.BOTTOM|Gravity.RIGHT);
        corner.setMargins(0,0,20,20);
        root.addView(actions,corner);
        setContentView(root);
        id=DiagReport.newId(new java.security.SecureRandom());
        buttons();
        new Thread(new Runnable(){public void run(){gather();}},"bt-diag").start();
    }
    /** The phone's internet coming or going changes the buttons (전송). */
    private boolean online;
    private final Runnable tick=new Runnable(){public void run(){
        boolean now=Ota.address!=null;
        if(now!=online){online=now;show();}
        ui.postDelayed(this,2000);
    }};
    public void onResume(){super.onResume();FloatService.stop(this);online=Ota.address!=null;ui.postDelayed(tick,2000);}
    public void onPause(){ui.removeCallbacks(tick);if(!isFinishing())FloatService.startIfOn(this);super.onPause();}

    private void gather(){
        try{
            String extra="auto-pan message="+AutoPan.message+" health="+AutoPan.health+" result="+AutoPan.result;
            String head=BluetoothDiag.head(this);
            List<DiagReport.Section> sections=BluetoothDiag.collect(this,extra,new BluetoothDiag.Progress(){
                public void step(String what){step=what;post();}
            });
            step="정리 중";post();
            String full=DiagReport.text(head+"id "+id+"\n",sections);
            File f=BluetoothDiag.save(full);
            saved=f==null?null:f.getPath();
            byte[] z=DiagReport.deflate(full);
            if(z.length>DiagReport.DIRECT)z=DiagReport.deflate(DiagReport.fit(head+"id "+id+"\n",sections,null,DiagReport.DIRECT));
            whole=z;full=null;
            qrText=DiagReport.fit(head+"id "+id+"\nsaved "+saved+"\n",sections,DiagReport.QR_ORDER,DiagReport.BUDGET);
            if(Ota.address!=null)upload();
            if(!sent)pages=DiagReport.pages(qrText,id);
        }catch(Throwable t){
            failed=String.valueOf(t);
            android.util.Log.e("BtDiag","report",t);
        }
        post();
    }
    /** The whole report through the phone's internet (the same route as the updates); else the QR pages remain. */
    private void upload(){
        File tmp=new File(getCacheDir(),"bt-diag.bin");
        sending=true;sendError=null;step="서버로 보내는 중 ("+(whole.length+1023)/1024+" KB)";post();
        try{
            java.io.FileOutputStream o=new java.io.FileOutputStream(tmp);
            try{o.write(whole);}finally{o.close();}
            Ota.linkClient().diag(tmp,id,new ReleaseFile.Stop(){public boolean stopped(){return Ota.address==null;}});
            sentKb=(whole.length+1023)/1024;sent=true;pages=null;
        }catch(ReleaseFile.Failure e){
            sendError=e.code;
        }catch(Exception e){
            sendError=e.getClass().getSimpleName();
            android.util.Log.w("BtDiag","upload",e);
        }finally{
            sending=false;tmp.delete();
        }
    }
    private void retry(){
        if(sending||whole==null)return;
        new Thread(new Runnable(){public void run(){
            upload();
            if(!sent&&pages==null)try{pages=DiagReport.pages(qrText,id);}catch(RuntimeException e){failed=String.valueOf(e);}
            post();
        }},"bt-diag-send").start();
        show();
    }
    private void post(){ui.post(new Runnable(){public void run(){show();}});}

    private void show(){
        String[] p=pages;
        if(p!=null){
            page=Math.max(0,Math.min(p.length-1,page));
            qr=QrCode.encode(p[page],-1);
        }
        buttons();face.invalidate();
    }

    private void buttons(){
        actions.removeAllViews();
        String[] p=pages;
        button("닫기",false,new Runnable(){public void run(){finish();}});
        boolean online=p!=null&&!sending&&Ota.address!=null;
        if(online)button("전송",false,new Runnable(){public void run(){retry();}});
        if(p!=null&&p.length>1){
            if(!online)button("이전",false,new Runnable(){public void run(){page=(page+pages.length-1)%pages.length;show();}});
            button("다음",true,new Runnable(){public void run(){page=(page+1)%pages.length;show();}});
        }
    }
    private void button(String label,boolean primary,final Runnable tap){
        TextView t=new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,22);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(label);t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setTextColor(primary?OtaFace.BG:OtaFace.WHITE);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},OtaScreen.shape(primary?0xff659bba:0xff32485a));
        GradientDrawable idle=OtaScreen.shape(primary?OtaFace.ICE:0xff101d28);
        if(!primary)idle.setStroke(1,0xff365166);
        states.addState(new int[]{},idle);
        t.setBackgroundDrawable(states);t.setFilterTouchesWhenObscured(true);
        t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){tap.run();}});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,primary?1.4f:1);
        if(actions.getChildCount()>0)lp.leftMargin=12;
        actions.addView(t,lp);
    }

    private final class Face extends View {
        private static final int SOFT=0xffb7c7d8;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Face(Context c){super(c);}
        protected void onDraw(Canvas c){
            int h=getHeight(),w=getWidth();
            float x0=20;   // QR on the left, full height; the text and the buttons to its right
            QrCode q=qr;String[] p=pages;
            if(q!=null){
                int cells=q.size+8,cell=Math.max(1,(h-24)/cells),side=cells*cell;
                float top=(h-side)/2f;
                paint.setAntiAlias(false);paint.setStyle(Paint.Style.FILL);paint.setColor(0xffffffff);
                c.drawRect(x0,top,x0+side,top+side,paint);
                paint.setColor(0xff000000);
                for(int y=0;y<q.size;y++)for(int x=0;x<q.size;x++)
                    if(q.dark(x,y))c.drawRect(x0+(x+4)*cell,top+(y+4)*cell,x0+(x+5)*cell,top+(y+5)*cell,paint);
                paint.setAntiAlias(true);
                x0+=side+24;
            }
            float tx=x0,y=44,width=w-tx-16;
            text(c,"블루투스 진단 보내기",tx,y,26,OtaFace.WHITE,true,width);y+=44;
            if(failed!=null){
                text(c,"진단을 만들지 못했습니다",tx,y,22,OtaFace.AMBER,true,width);y+=34;
                text(c,failed,tx,y,16,SOFT,false,width);return;
            }
            if(sent){
                text(c,"보냈습니다",tx,y,30,OtaFace.MINT,true,width);y+=50;
                text(c,"진단 번호",tx,y,20,SOFT,false,width);y+=46;
                text(c,id,tx,y,44,OtaFace.WHITE,true,width);y+=52;
                text(c,"이 번호를 개발자에게 알려 주세요.",tx,y,18,SOFT,false,width);y+=30;
                text(c,"휴대폰 인터넷으로 "+sentKb+" KB를 reikop.io에 보냈습니다.",tx,y,16,SOFT,false,width);y+=26;
                if(saved!=null)text(c,"같은 내용이 내비 vndashboard 폴더에 있습니다.",tx,y,16,SOFT,false,width);
                return;
            }
            if(p==null){
                text(c,step+" …",tx,y,24,OtaFace.ICE,true,width);y+=40;
                text(c,sending?"휴대폰 인터넷으로 보내고 있습니다.":"내비의 블루투스 상태와 기록을 모으고 있습니다. 1분 정도 걸릴 수 있습니다.",tx,y,18,SOFT,false,width);return;
            }
            text(c,"QR "+(page+1)+" / "+p.length,tx,y,32,OtaFace.ICE,true,width);y+=34;
            String[] lines={
                sendError!=null?"인터넷 전송 실패("+sendError+"):":"휴대폰 인터넷이 없어 QR로 보냅니다.",
                "휴대폰 카메라로 찍어 주세요.",
                p.length>1?"'다음'으로 "+p.length+"장을 모두 찍으면":"찍으면 바로",
                "개발자 서버(reikop.io)로 전송되고",
                "휴대폰에 진단 번호가 뜹니다.",
                "",
                "진단 번호 "+id,
                "QR에는 핵심 내용만 담았습니다.",
                Ota.address!=null?"전체는 '전송'을 눌러 보내 주세요.":"인터넷이 되면 '전송'이 나타납니다.",
                "주소·번호·이름·키는 가립니다.",
                saved!=null?"사본: 내비 vndashboard 폴더":""};
            for(String l:lines){
                boolean key=l.startsWith("진단 번호");
                if(l.length()>0)text(c,l,tx,y,key?20:16,key?OtaFace.MINT:SOFT,key,width);
                y+=23;
            }
        }
        private void text(Canvas c,String s,float x,float y,float size,int color,boolean bold,float width){
            paint.setTextSize(size);paint.setColor(color);paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            while(s.length()>1&&paint.measureText(s)>width)s=s.substring(0,s.length()-2)+"…";
            c.drawText(s,x,y,paint);
        }
    }
}
