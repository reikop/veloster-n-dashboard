package com.veloster.dashboard;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.veloster.i18n.UiText;

/** An in-activity preview. No overlay permission, capture callbacks, saved frames or background service. */
final class RearPip implements TextureView.SurfaceTextureListener {
    interface Host {
        boolean covered();    // UI thread
        boolean yieldCamera(); // camera thread
        void released();
    }
    private static final String UNAVAILABLE="후방 영상을 사용할 수 없습니다";
    private static final String PARK="정차 후 주차 브레이크를 걸어 주세요";
    private final Activity activity;
    private final Host host;
    private final FrameLayout parent,panel;
    private final TextureView video;
    private final TextView status,title;
    private final Handler ui=new Handler();
    private final HandlerThread thread=new HandlerThread("DashboardRear");
    private final Handler worker;
    private final int slop;
    private RearPipPolicy box;
    private boolean large,dragging;
    private float downX,downY;
    private int x,y,fromX,fromY;
    private long frame,started;
    private volatile boolean stopping;
    private SurfaceTexture texture;
    // Camera and subscriptions belong to the camera looper. UI removal waits for release.
    private Camera camera;
    private RearPipInput input;
    private boolean preview;
    private long requested;

    RearPip(Activity a,Host owner){
        activity=a;host=owner;
        parent=(FrameLayout)a.findViewById(android.R.id.content);
        if(!parent.isHardwareAccelerated()||parent.getWidth()==0||parent.getHeight()==0)
            throw new IllegalStateException("Texture unavailable");
        slop=ViewConfiguration.get(a).getScaledTouchSlop();
        box=new RearPipPolicy(parent.getWidth(),parent.getHeight(),false);
        panel=new FrameLayout(a);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(0xff101f2a);
        bg.setCornerRadius(box.bar*.2f);
        bg.setStroke(box.border,0xff55c6ec);
        panel.setBackgroundDrawable(bg);
        video=new TextureView(a);
        video.setSurfaceTextureListener(this);
        panel.addView(video,contents());
        status=label(UiText.t("후방 영상을 여는 중…"),.36f);
        status.setBackgroundColor(0xff091218);
        panel.addView(status,contents());
        title=label(UiText.t("후방 보기"),.42f);
        title.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
        title.setPadding(box.bar/3,0,0,0);
        panel.addView(title,new FrameLayout.LayoutParams(-1,box.bar));
        TextView grip=label("• • •",.36f);
        grip.setTextColor(0xff83a9bd);
        panel.addView(grip,new FrameLayout.LayoutParams(-1,box.bar));
        TextView close=label("×",.72f);
        close.setContentDescription(UiText.t("후방 보기 닫기"));
        close.setOnClickListener(new View.OnClickListener(){public void onClick(View v){close();}});
        panel.addView(close,new FrameLayout.LayoutParams(box.bar+8,box.bar,Gravity.RIGHT));
        panel.setOnTouchListener(gesture);
        thread.start();
        worker=new Handler(thread.getLooper());
        started=SystemClock.elapsedRealtime();
        x=box.right;y=box.bottom;
        parent.addView(panel,position());
        ui.post(watch);
    }
    private TextView label(String text,float factor){
        TextView v=new TextView(activity);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,box.bar*factor);
        v.setGravity(Gravity.CENTER);
        v.setTextColor(Color.WHITE);
        v.setText(text);
        return v;
    }
    private FrameLayout.LayoutParams contents(){
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);
        lp.setMargins(box.border,box.bar,box.border,box.border);
        return lp;
    }
    private FrameLayout.LayoutParams position(){
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(box.width,box.height,Gravity.TOP|Gravity.LEFT);
        lp.leftMargin=x;lp.topMargin=y;
        return lp;
    }
    private final View.OnTouchListener gesture=new View.OnTouchListener(){
        public boolean onTouch(View v,MotionEvent e){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                fromX=x;fromY=y;downX=e.getRawX();downY=e.getRawY();dragging=false;
            }else if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){
                dragging=true;
            }else if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
                int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
                if(Math.abs(dx)>slop||Math.abs(dy)>slop)dragging=true;
                if(dragging){
                    x=box.x(fromX+dx);y=box.y(fromY+dy);
                }else if(action==MotionEvent.ACTION_UP){
                    large=!large;
                    RearPipPolicy next=new RearPipPolicy(parent.getWidth(),parent.getHeight(),large);
                    x=next.x(x+(box.width-next.width)/2);y=next.y(y+(box.height-next.height)/2);
                    box=next;
                }
                panel.setLayoutParams(position());
            }
            return true;
        }
    };
    private final Runnable watch=new Runnable(){public void run(){
        if(stopping)return;
        if(!activity.hasWindowFocus()||activity.isFinishing()||host.covered()){close();return;}
        if(!RearPipPolicy.fresh(SystemClock.elapsedRealtime(),started,frame)){
            stop(frame==0?UNAVAILABLE:"후방 영상 신호가 끊겼습니다");
            return;
        }
        ui.postDelayed(this,80);
    }};
    public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height){
        if(stopping||texture!=null)return;
        texture=surface;
        worker.post(check);
    }
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface){
        if(texture!=surface)return true;
        close();
        return false;   // the camera might still be using it
    }
    public void onSurfaceTextureUpdated(SurfaceTexture surface){
        if(stopping||texture!=surface)return;
        if(frame==0){
            status.setVisibility(View.GONE);
            title.setTextColor(0xff80e8c3);
            Log.i("DashboardRear","First rear frame");
        }
        frame=SystemClock.elapsedRealtime();
    }
    private boolean safe() throws Exception {
        return !stopping&&input.allowed(host.yieldCamera())&&!stopping;
    }
    private final Runnable check=new Runnable(){public void run(){
        if(stopping)return;
        try{
            if(input==null){
                requested=SystemClock.elapsedRealtime();
                input=new RearPipInput(activity.getApplicationContext(),new Runnable(){
                    public void run(){stop(PARK);}
                });
                input.listen();
            }
            if(!input.ready()){
                if(SystemClock.elapsedRealtime()-requested>=1200)stop(UNAVAILABLE);
                else worker.postDelayed(this,40);
                return;
            }
            if(!safe()){stop(PARK);return;}
            if(camera==null){
                Camera.CameraInfo info=new Camera.CameraInfo();
                Camera.getCameraInfo(0,info);
                if(info.facing!=Camera.CameraInfo.CAMERA_FACING_BACK){stop(UNAVAILABLE);return;}
                camera=Camera.open(0);
                if(camera==null){stop(UNAVAILABLE);return;}
                if(!safe()){stop(PARK);return;}
                camera.setErrorCallback(new Camera.ErrorCallback(){
                    public void onError(int error,Camera source){stop(UNAVAILABLE);}
                });
                camera.setPreviewTexture(texture);
                if(!safe()){stop(PARK);return;}
                camera.startPreview();
                preview=true;
            }
            if(!stopping)worker.postDelayed(this,80);
        }catch(Exception e){failure(e);}catch(LinkageError e){failure(e);}
    }};
    private void failure(Throwable e){
        Log.w("DashboardRear","Rear preview unavailable",e);
        stop(UNAVAILABLE);
    }
    void close(){stop(null);}
    private synchronized void stop(final String reason){
        if(stopping)return;
        stopping=true;
        worker.removeCallbacks(check);
        ui.removeCallbacks(watch);
        ui.postAtFrontOfQueue(new Runnable(){public void run(){
            panel.setVisibility(View.INVISIBLE);
            if(reason!=null&&!activity.isFinishing()&&activity.hasWindowFocus())
                Toast.makeText(activity,UiText.t(reason),Toast.LENGTH_SHORT).show();
        }});
        worker.postAtFrontOfQueue(new Runnable(){public void run(){
            if(camera!=null){
                try{if(preview)camera.stopPreview();}catch(RuntimeException e){Log.w("DashboardRear","Stop",e);}
                try{camera.release();}catch(RuntimeException e){Log.w("DashboardRear","Release",e);}
                camera=null;
            }
            if(input!=null){
                try{input.release();}catch(RuntimeException e){Log.w("DashboardRear","Listener",e);}
                input=null;
            }
            thread.quit();
            ui.post(new Runnable(){public void run(){
                video.setSurfaceTextureListener(null);
                if(texture!=null&&!video.isAvailable())texture.release();
                parent.removeView(panel);
                texture=null;
                host.released();
            }});
        }});
    }
}
