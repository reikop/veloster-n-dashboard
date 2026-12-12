package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import com.veloster.i18n.LanguageSettings;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Parcel;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;
import com.veloster.vehicle.UsbDebugControl;

/** Separate ordinary-UID app. Optional standard Android shortcut; no firmware writes, CAN or OEM package patches. */
public final class HubActivity extends Activity {
    private static final String TAG = "VNCarPlayHub";
    private LinearLayout content;
    private TextView status;
    private volatile boolean busy;
    private volatile boolean usbBusy;
    private SharedPreferences prefs;
    private WifiManager wifi;
    private BluetoothPanel bluetoothPanel;
    private RebootRequest rebootRequest;
    private AlertDialog rebootDialog;
    private final String trialSsid = "VN-CarPlay";
    private String page = "apps";
    private final Runnable quickEntryStatus=new Runnable(){public void run(){
        runOnUiThread(new Runnable(){public void run(){if(!isFinishing()&&prefs!=null&&"apps".equals(page))render();}});
    }};

    public void onCreate(Bundle state) {
        super.onCreate(state);
        LanguageSettings.init(this);
        prefs = getSharedPreferences("radio_trial", MODE_PRIVATE);
        wifi = (WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        bluetoothPanel=new BluetoothPanel(this);
        rebootRequest=new RebootRequest(new RebootRequest.Backend(){
            public boolean permitted(){return checkCallingOrSelfPermission("android.permission.REBOOT")==PackageManager.PERMISSION_GRANTED;}
            public void reboot(){
                android.os.PowerManager manager=(android.os.PowerManager)getSystemService(Context.POWER_SERVICE);
                if(manager==null)throw new IllegalStateException("Power service unavailable");
                manager.reboot(null);
            }
        });
        QuickEntryService.restore(this); // Restore only an already opted-in setting.
        showIntent(getIntent());
    }
    protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); showIntent(intent); }
    protected void onResume() { super.onResume(); LanguageSettings.init(this); QuickEntryService.observe(quickEntryStatus); if(shortcutPicker!=null)QuickEntryService.picking(true); if(prefs!=null && !busy)render(); }
    protected void onPause(){
        QuickEntryService.unobserve(quickEntryStatus);
        if(shortcutPicker!=null)QuickEntryService.picking(false);
        if(bluetoothPanel!=null)bluetoothPanel.stop();
        if(rebootRequest!=null)rebootRequest.cancel();
        if(rebootDialog!=null){rebootDialog.dismiss();rebootDialog=null;}
        super.onPause();
    }
    protected void onDestroy(){QuickEntryService.unobserve(quickEntryStatus);if(bluetoothPanel!=null)bluetoothPanel.stop();super.onDestroy();}
    private void showIntent(Intent intent) {
        page = "radio".equals(intent.getStringExtra("page")) ? "radio" : "apps";
        render();
        // Exported intents can only open/read. State-changing actions require a visible button and confirmation.
    }
    private void render() {
        if(bluetoothPanel!=null&&!"bluetooth".equals(page))bluetoothPanel.stop();
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(16, 8, 16, 10); root.setBackgroundColor(BG);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        boolean home="apps".equals(page);
        TextView title=label(home?UiText.t("내 앱"):"‹ "+UiText.t("내 앱"),24,TXT,true);
        if(!home)tap(title,new Runnable(){public void run(){page="apps";render();}});
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        pill(bar,"Language / 언어",150,new Runnable(){public void run(){LanguageSettings.show(HubActivity.this,new Runnable(){public void run(){render();QuickEntryService.restore(HubActivity.this);}});}});
        pill(bar,UiText.t("닫기"),90,new Runnable(){public void run(){finish();}});
        root.addView(bar,new LinearLayout.LayoutParams(-1,48));
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(1); scroll.addView(content);
        if(home){   // two columns: dashboard, apps and tools on the left; settings on the right (each scrolls)
            LinearLayout body=new LinearLayout(this);
            scroll.setVerticalScrollBarEnabled(false);body.addView(scroll,new LinearLayout.LayoutParams(300,-1));
            LinearLayout right=new LinearLayout(this);right.setOrientation(1);right.setPadding(0,0,12,0);
            ScrollView rs=new ScrollView(this);rs.setScrollbarFadingEnabled(false);rs.addView(right);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1);rp.leftMargin=24;body.addView(rs,rp);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,0,1);bp.topMargin=4;root.addView(body,bp);setContentView(root);
            appsPage(right);return;
        }
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1)); setContentView(root);
        if ("radio".equals(page)) radioPage(); else if("android".equals(page)) androidAppsPage(); else if("bluetooth".equals(page))bluetoothPanel.show(content);
    }
    // ---- look (from the i30 PD port, sung9155/i30-pd-dashboard, MIT): dark cards, one accent; px for the 800 x 480 head unit ----
    private static final int BG=Look.BG,CARD=Look.CARD,LINE=Look.LINE,TXT=Look.TXT,MUT=Look.MUT,ACC=Look.ACC,ON=Look.ON,RED=Look.RED;
    private TextView label(String text,float size,int color,boolean bold){return Look.label(this,text,size,color,bold);}
    private void tap(View v,final Runnable action){v.setClickable(true);v.setOnClickListener(new View.OnClickListener(){public void onClick(View view){action.run();}});}
    private void pill(LinearLayout parent,String text,int width,Runnable action){
        TextView v=label(text,15,TXT,false);v.setGravity(android.view.Gravity.CENTER);v.setBackgroundDrawable(Look.look(CARD,LINE,8));tap(v,action);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,38);p.leftMargin=10;parent.addView(v,p);}
    /** A card button: text centred; fill 0 = outline only. */
    private TextView card(LinearLayout parent,String text,int fill,int stroke,int color,int height,float weight,Runnable action){
        TextView v=label(text,weight>0?14:15,color,false);v.setGravity(android.view.Gravity.CENTER);v.setBackgroundDrawable(Look.look(fill,stroke,8));tap(v,action);
        v.setMaxLines(weight>0?2:1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setPadding(4,0,4,0);   // three to a row: a long English label wraps
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(weight>0?0:-1,height,weight);p.topMargin=8;if(weight>0&&parent.getChildCount()>0)p.leftMargin=8;parent.addView(v,p);return v;}
    private void heading(LinearLayout parent,String text){
        TextView v=label(text,15,MUT,true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.topMargin=10;parent.addView(v,p);}
    /** An app tile: its own launcher icon over its name. */
    private void appTile(LinearLayout row,android.graphics.drawable.Drawable icon,String name,Runnable action){
        LinearLayout t=new LinearLayout(this);t.setOrientation(1);t.setGravity(android.view.Gravity.CENTER);t.setBackgroundDrawable(Look.look(CARD,0,10));tap(t,action);
        android.widget.ImageView i=new android.widget.ImageView(this);i.setImageDrawable(icon);i.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        t.addView(i,new LinearLayout.LayoutParams(44,44));
        TextView l=label(name,12,MUT,false);l.setSingleLine(true);l.setEllipsize(android.text.TextUtils.TruncateAt.END);l.setGravity(android.view.Gravity.CENTER);l.setPadding(2,4,2,0);
        t.addView(l,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,76,1);if(row.getChildCount()>0)p.leftMargin=8;row.addView(t,p);}
    private LinearLayout tileRow(){LinearLayout row=new LinearLayout(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=8;content.addView(row,p);return row;}
    /** A setting on the right: name, its state under it, an ON / OFF mark (or a red 풀림 when ☆ was taken back); a tap opens its dialog. */
    private void settingRow(LinearLayout parent,String name,String value,boolean on,boolean warn,Runnable action){
        LinearLayout r=new LinearLayout(this);r.setGravity(android.view.Gravity.CENTER_VERTICAL);r.setPadding(18,10,16,10);r.setBackgroundDrawable(Look.look(CARD,warn?RED:0,12));tap(r,action);
        LinearLayout c=new LinearLayout(this);c.setOrientation(1);
        c.addView(label(name,18,TXT,true));TextView v=label(value,14,warn?RED:on?ON:MUT,false);v.setPadding(0,4,0,0);v.setLineSpacing(3,1);c.addView(v);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);cp.rightMargin=12;r.addView(c,cp);
        TextView m=label(warn?UiText.t("풀림"):on?"ON":"OFF",13,on||warn?BG:MUT,true);m.setGravity(android.view.Gravity.CENTER);m.setBackgroundDrawable(Look.shape(warn?RED:on?ON:0,on||warn?0:LINE,15));
        r.addView(m,new LinearLayout.LayoutParams(60,30));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=8;parent.addView(r,p);}
    private void add(LinearLayout parent, String title, final Runnable action) {
        TextView button = Look.button(this, title);boolean row=parent.getOrientation()==0;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(row ? 0 : -1, 48, row ? 1 : 0);p.topMargin=8;if(row&&parent.getChildCount()>0)p.leftMargin=8;
        parent.addView(button, p);
        button.setOnClickListener(new View.OnClickListener(){public void onClick(View view){action.run();}});
    }
    private void text(String value) {
        content.addView(Look.note(this, value));
    }
    /** A failed tap says so on screen: a note added to the left list can land below the fold, so the tap looked dead. */
    private void fail(String value){android.widget.Toast.makeText(this,value,android.widget.Toast.LENGTH_LONG).show();}
    private List<ResolveInfo> launchable() {
        Intent query = new Intent(Intent.ACTION_MAIN); query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> all = getPackageManager().queryIntentActivities(query, 0);
        Collections.sort(all,new Comparator<ResolveInfo>(){public int compare(ResolveInfo a,ResolveInfo b){
            return a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString());}});
        List<ResolveInfo> unique = new ArrayList<ResolveInfo>(); Set<String> seen = new HashSet<String>();
        for (ResolveInfo r : all) if (!getPackageName().equals(r.activityInfo.packageName) && accessible(r.activityInfo) && seen.add(r.activityInfo.packageName)) unique.add(r);
        return unique;
    }
    private void appsPage(LinearLayout right) {
        LinearLayout dash=new LinearLayout(this);dash.setOrientation(1);dash.setGravity(android.view.Gravity.CENTER_VERTICAL);dash.setPadding(20,0,12,0);
        dash.setBackgroundDrawable(Look.look(ACC,0,14));tap(dash,new Runnable(){public void run(){openDashboard();}});
        dash.addView(label(UiText.t("N 계기판"),30,TXT,true));TextView sub=label(UiText.t("대시보드 열기"),14,0xffc8ebf5,false);sub.setPadding(0,2,0,0);dash.addView(sub);
        content.addView(dash,new LinearLayout.LayoutParams(-1,80));
        final List<ResolveInfo> all = new ArrayList<ResolveInfo>();
        for(ResolveInfo item:launchable())
            if(!"com.veloster.dashboard".equals(item.activityInfo.packageName)&&!"com.hkmc.app.nmode.ui".equals(item.activityInfo.packageName)&&!"com.hkmc.system.app.engineering".equals(item.activityInfo.packageName))all.add(item);
        Set<String> hidden = prefs.getStringSet("hidden", new HashSet<String>());
        Set<String> pinned = prefs.getStringSet("pinned", new HashSet<String>());
        int count = 0;LinearLayout row=null;
        for (final ResolveInfo r : all) {
            int flags = r.activityInfo.applicationInfo.flags;
            boolean ordinary = (flags & (ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0;
            if ((!ordinary && !pinned.contains(r.activityInfo.packageName)) || hidden.contains(r.activityInfo.packageName)) continue;
            if(count%4==0)row=tileRow();
            count++;
            appTile(row,r.loadIcon(getPackageManager()),r.loadLabel(getPackageManager()).toString(),new Runnable(){public void run(){launch(r.activityInfo.packageName);}});
        }
        if(count%4==0)row=tileRow();
        android.graphics.drawable.Drawable sys;try{sys=getPackageManager().getApplicationIcon("com.android.settings");}catch(PackageManager.NameNotFoundException e){sys=getResources().getDrawable(android.R.drawable.sym_def_app_icon);}
        appTile(row,sys,UiText.t("기본앱"),new Runnable(){public void run(){page="android";render();}});
        while(row.getChildCount()<4){View gap=new View(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,76,1);p.leftMargin=8;row.addView(gap,p);}
        card(content,"+ "+UiText.t("목록 편집"),0,LINE,MUT,38,0,new Runnable(){public void run(){editApps(all);}});
        if(count==0)text(UiText.t("표시할 설치 앱이 없습니다. 앱 설치 뒤 다시 열거나 목록 편집에서 선택하세요."));
        heading(content,UiText.t("도구"));
        LinearLayout tools=new LinearLayout(this);content.addView(tools);
        card(tools,UiText.t("USB 디버깅"),CARD,LINE,TXT,46,1,new Runnable(){public void run(){usbDebug();}});
        card(tools,UiText.t("블루투스"),CARD,LINE,TXT,46,1,new Runnable(){public void run(){openBluetooth();}});
        card(tools,UiText.t("엔지니어링"),CARD,LINE,TXT,46,1,new Runnable(){public void run(){openEngineering();}});
        LinearLayout tools2=new LinearLayout(this);content.addView(tools2);
        card(tools2,UiText.t("USB 업데이트"),CARD,LINE,TXT,46,1,new Runnable(){public void run(){startActivity(new Intent(HubActivity.this,UsbUpdateActivity.class));}});
        card(tools2,UiText.t("연결 점검"),CARD,LINE,TXT,46,1,new Runnable(){public void run(){page="radio";render();}});
        card(tools2,UiText.t("강제 재시작"),0,RED,RED,46,1,new Runnable(){public void run(){confirmReboot();}});
        heading(right,UiText.t("설정"));
        int mode=QuickEntryService.mode(this);
        settingRow(right,UiText.t("바로가기 버튼"),QuickEntryService.status(this),mode!=QuickEntryPolicy.OFF,false,new Runnable(){public void run(){quickEntry();}});
        String star=StarKey.status(this);boolean lost=StarKey.lost(this);
        settingRow(right,UiText.t("☆ 버튼 → 계기판"),lost?UiText.t("☆를 길게 눌러 순정 설정을 열어서 풀렸습니다. 눌러서 다시 켜세요."):star,
            StarKey.on(this),lost,new Runnable(){public void run(){starKey();}});
        TextView help=label(UiText.t("바로가기 버튼은 화면 가장자리에 늘 떠 있는 작은 계기판 모양 버튼입니다. 짧게 누르면 계기판, 길게 누르면 내 앱이 열리고 부팅 뒤에도 다시 나타납니다. 순정 홈에는 이 앱들이 나오지 않으니 꼭 켜 두세요.\n\n☆ 버튼만 쓰면 ☆를 길게 눌러 순정 설정을 연 순간 연결이 풀리고, 내 앱을 다시 열 길이 없어집니다. 그때는 USB 메모리 맨 위에 vn-myapps 폴더를 만들어 꽂거나, 설치기를 다시 실행하면 내 앱이 열립니다."),14,MUT,false);
        help.setLineSpacing(6,1);help.setPadding(18,14,18,14);help.setBackgroundDrawable(Look.shape(0,LINE,12));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.topMargin=12;right.addView(help,hp);
    }
    private AlertDialog shortcutPicker;
    private void quickEntry(){
        final int[] modes={QuickEntryPolicy.FLOATING,QuickEntryPolicy.NOTIFICATION,QuickEntryPolicy.OFF};
        final int[] selected={QuickEntryService.mode(this),QuickEntryService.style(this)};
        final String[] names={UiText.t("버튼 + 알림"),UiText.t("알림만"),UiText.t("끄기")};
        final LinearLayout box=new LinearLayout(this),options=new LinearLayout(this),styles=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);box.setPadding(14,8,14,8);box.setBackgroundColor(BG);
        box.addView(options);heading(box,UiText.t("버튼 모양"));box.addView(styles);
        final Runnable update=new Runnable(){public void run(){
            for(int j=0;j<3;j++){
                boolean on=selected[0]==modes[j],active=selected[0]==QuickEntryPolicy.FLOATING&&selected[1]==j;
                options.getChildAt(j).setBackgroundDrawable(Look.look(on?ACC:CARD,on?ACC:LINE,8));
                styles.getChildAt(j).setBackgroundDrawable(Look.look(active?0xff16323f:CARD,active?0xffa4d9ef:LINE,8));
            }
        }};
        for(int j=0;j<3;j++){
            final int index=j;
            card(options,names[j],CARD,LINE,TXT,44,1,new Runnable(){public void run(){
                selected[0]=modes[index];update.run();
            }});
            LinearLayout choice=new LinearLayout(this);choice.setOrientation(LinearLayout.VERTICAL);
            View sample=new View(this){protected void onDraw(android.graphics.Canvas c){
                float w=QuickEntryPolicy.buttonWidth(index),h=QuickEntryPolicy.buttonHeight(index);
                float scale=Math.min(1,(getWidth()-6)/w);
                c.save();c.translate((getWidth()-w*scale)/2,(getHeight()-h*scale)/2);c.scale(scale,scale);
                DashBadge.draw(c,w,h,true);c.restore();
            }};
            choice.addView(sample,new LinearLayout.LayoutParams(-1,57));
            TextView title=label(DashBadge.name(index),15,TXT,true);title.setGravity(android.view.Gravity.CENTER);
            choice.addView(title,new LinearLayout.LayoutParams(-1,28));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,88,1);
            lp.topMargin=6;if(j>0)lp.leftMargin=8;styles.addView(choice,lp);
            tap(choice,new Runnable(){public void run(){selected[0]=QuickEntryPolicy.FLOATING;selected[1]=index;update.run();}});
        }
        update.run();
        TextView hint=label(UiText.t("탭하면 계기판 · 길게 누르면 내 앱")+"  ·  "+UiText.t("버튼을 끌어서 위치 변경"),14,MUT,false);
        hint.setGravity(android.view.Gravity.CENTER);hint.setPadding(0,10,0,4);box.addView(hint);
        shortcutPicker=new AlertDialog.Builder(this).setTitle(UiText.t("바로가기 버튼")).setView(box)
            .setPositiveButton(UiText.t("저장 / Save"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface dialog,int which){
                boolean accepted=QuickEntryService.apply(HubActivity.this,selected[0],selected[1]);render();
                if(!accepted)new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t("바로가기 시작 실패. 설정 상태와 시스템 권한을 확인하세요.")).setPositiveButton(UiText.t("확인"),null).show();
            }}).setNegativeButton(UiText.t("취소 / Cancel"),null)
            .setNeutralButton(UiText.t("설명 / Help"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface dialog,int which){
                new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t("켜면 재부팅 뒤에도 작은 바로가기만 복원합니다. 앱 화면은 자동으로 열지 않습니다. 가장자리 버튼은 짧게 누르면 계기판, 길게 누르면 내 앱을 열고, 끌어서 옮길 수 있습니다.\n\n시스템이 다른 앱 위 표시를 허용하지 않으면 알림만 유지합니다. 순정 화면에서 알림을 열 수 없는 경우에는 별도 메뉴 진입점이 필요합니다. 강제 종료하면 직접 앱을 다시 열 때까지 자동 복원이 중지될 수 있습니다.\n\nWhen enabled, reboot restores only the shortcut. Tap the edge button for the dashboard, hold it for My Apps, drag it to move it. If overlays are denied, a notification remains. If the factory UI hides notifications too, use a separate menu entry. Force-stop may block restoration until My Apps is opened again."))
                    .setPositiveButton(UiText.t("설정으로 / Back"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){quickEntry();}}).show();
            }}).create();
        shortcutPicker.setOnDismissListener(new android.content.DialogInterface.OnDismissListener(){
            public void onDismiss(android.content.DialogInterface dialog){
                if(shortcutPicker==dialog){shortcutPicker=null;QuickEntryService.picking(false);}
            }
        });
        shortcutPicker.show();QuickEntryService.picking(true);
    }
    private void starKey(){
        new AlertDialog.Builder(this).setTitle(UiText.t("☆ 버튼 → 계기판"))
            .setMessage(UiText.t("현재: ")+StarKey.status(this)+UiText.t("\n\n켜면 ☆(사용자 버튼)을 짧게 눌러 계기판을 엽니다. 끄면 원래 기능으로 되돌립니다.\n☆를 길게 눌러 순정 설정 화면을 열기만 해도 연결이 풀립니다. 그때는 바로가기 버튼(길게 누르기)으로 내 앱을 열어 여기서 다시 켜세요.\n'내 앱'을 지우기 전에는 여기서 끄세요."))
            .setPositiveButton(UiText.t("켜기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestStar(true);}})
            .setNegativeButton(UiText.t("끄기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestStar(false);}})
            .setNeutralButton(UiText.t("취소"),null).show();
    }
    private void requestStar(boolean on){
        String result;
        try{result=StarKey.set(this,on)?(on?UiText.t("이제 ☆ 버튼을 짧게 누르면 계기판이 열립니다."):UiText.t("☆ 버튼을 원래 기능으로 되돌렸습니다."))
            :UiText.t("☆ 버튼 설정이 적용되지 않았습니다. 이 내비는 지원하지 않을 수 있습니다.");}
        catch(Exception e){result=UiText.t("☆ 버튼 설정 실패: ")+e.getClass().getSimpleName();}
        render();
        AlertDialog.Builder answer=new AlertDialog.Builder(this).setPositiveButton(UiText.t("확인"),null);
        // ☆ alone is a dead end once the stock long-press settings take it back: offer the edge button as the way back.
        if(on&&StarKey.on(this)&&QuickEntryService.mode(this)==QuickEntryPolicy.OFF){
            result+=UiText.t("\n\n바로가기 버튼이 꺼져 있습니다. ☆를 길게 눌러 순정 설정을 열면 ☆ 연결이 풀리는데, 그때 내 앱을 다시 열 방법이 없습니다. 바로가기 버튼도 켜 두세요.");
            answer.setNegativeButton(UiText.t("바로가기 버튼 켜기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){
                boolean accepted=QuickEntryService.apply(HubActivity.this,QuickEntryPolicy.FLOATING);render();
                if(!accepted)new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t("바로가기 시작 실패. 설정 상태와 시스템 권한을 확인하세요.")).setPositiveButton(UiText.t("확인"),null).show();
            }});
        }
        answer.setMessage(result).show();
    }
    private void editApps(final List<ResolveInfo> all) {
        final boolean[] chosen = new boolean[all.size()]; String[] titles = new String[all.size()];
        Set<String> hidden=prefs.getStringSet("hidden",new HashSet<String>()), pinned=prefs.getStringSet("pinned",new HashSet<String>());
        for(int i=0;i<all.size();i++) {
            ResolveInfo r=all.get(i); boolean ordinary=(r.activityInfo.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0;
            chosen[i]=(ordinary || pinned.contains(r.activityInfo.packageName)) && !hidden.contains(r.activityInfo.packageName);
            titles[i]=r.loadLabel(getPackageManager())+"  ("+r.activityInfo.packageName+")";
        }
        new AlertDialog.Builder(this).setTitle(UiText.t("내 앱에 표시할 앱"))
            .setMultiChoiceItems(titles,chosen,new android.content.DialogInterface.OnMultiChoiceClickListener(){public void onClick(android.content.DialogInterface d,int i,boolean b){chosen[i]=b;}})
            .setPositiveButton(UiText.t("저장"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){
                Set<String> hide=new HashSet<String>(),pin=new HashSet<String>();
                for(int i=0;i<all.size();i++) if(chosen[i])pin.add(all.get(i).activityInfo.packageName);else hide.add(all.get(i).activityInfo.packageName);
                prefs.edit().putStringSet("hidden",hide).putStringSet("pinned",pin).commit();render();
            }}).setNegativeButton(UiText.t("취소"),null).show();
    }
    private void launch(String name) {
        Intent intent=getPackageManager().getLaunchIntentForPackage(name);
        if(intent==null){fail(UiText.t("실행 가능한 액티비티가 없습니다: ")+name);return;}
        try{startActivity(intent);}catch(Exception e){fail(UiText.t("실행 실패: ")+e.getClass().getSimpleName());}
    }
    private boolean accessible(ActivityInfo info){
        return info!=null&&info.enabled&&info.exported&&info.applicationInfo.enabled&&
            (info.permission==null||getPackageManager().checkPermission(info.permission,getPackageName())==PackageManager.PERMISSION_GRANTED);
    }
    private Intent available(Intent request){
        try{
            ActivityInfo info;
            if(request.getComponent()!=null)info=getPackageManager().getActivityInfo(request.getComponent(),0);
            else{ResolveInfo resolved=getPackageManager().resolveActivity(request,PackageManager.MATCH_DEFAULT_ONLY);info=resolved==null?null:resolved.activityInfo;}
            return accessible(info)?request:null;
        }catch(PackageManager.NameNotFoundException e){return null;}
    }
    private void open(Intent request,String name){
        if(available(request)==null){fail(name+UiText.t(" 화면이 없거나 현재 앱에서 실행할 수 없습니다."));return;}
        try{startActivity(request);}catch(RuntimeException e){fail(name+UiText.t(" 실행 실패: ")+e.getClass().getSimpleName());}
    }
    private void openDashboard(){
        Intent request=new Intent(Intent.ACTION_MAIN).setClassName("com.veloster.dashboard","com.veloster.dashboard.DashboardActivity");
        request.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open(request,UiText.t("N 계기판"));
    }
    private void openEngineering(){
        open(new Intent(Intent.ACTION_MAIN).setClassName("com.hkmc.system.app.engineering","com.hkmc.system.app.engineering.EngineeringModeMainActivity"),UiText.t("엔지니어링 모드"));
    }
    private void openBluetooth(){
        page="bluetooth";render();
    }
    private void androidShortcut(String title,Intent... candidates){
        Intent chosen=null;for(Intent candidate:candidates){chosen=available(candidate);if(chosen!=null)break;}
        final Intent request=chosen;final String label=title;
        if(request==null){text(title+UiText.t(" · 이 기기에서 실행할 수 없음"));return;}
        add(content,title,new Runnable(){public void run(){open(request,label);}});
    }
    private Intent settingsScreen(String cls){return new Intent(Intent.ACTION_MAIN).setClassName("com.android.settings",cls);}
    private void androidAppsPage(){
        androidShortcut(UiText.t("안드로이드 설정"),settingsScreen("com.android.settings.Settings"));
        androidShortcut(UiText.t("앱 관리"),settingsScreen("com.android.settings.applications.ManageApplicationsList").setAction("android.settings.MANAGE_APPLICATIONS_SETTINGS"),new Intent("android.settings.MANAGE_APPLICATIONS_SETTINGS").setPackage("com.android.settings"));
        androidShortcut(UiText.t("저장공간"),settingsScreen("com.android.settings.deviceinfo.Memory").setAction("android.settings.INTERNAL_STORAGE_SETTINGS"),new Intent("android.settings.INTERNAL_STORAGE_SETTINGS").setPackage("com.android.settings"));
        androidShortcut(UiText.t("개발자 설정"),settingsScreen("com.android.settings.DevelopmentSettings").setAction("com.android.settings.APPLICATION_DEVELOPMENT_SETTINGS"),new Intent("com.android.settings.APPLICATION_DEVELOPMENT_SETTINGS").setPackage("com.android.settings"));
        int count=0;
        for(final ResolveInfo info:launchable()){
            if((info.activityInfo.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0)continue;
            if("com.android.settings".equals(info.activityInfo.packageName)||"com.hkmc.app.nmode.ui".equals(info.activityInfo.packageName)||"com.hkmc.system.app.engineering".equals(info.activityInfo.packageName))continue;
            if("com.android.providers.downloads.ui".equals(info.activityInfo.packageName)||"com.android.providers.downloads".equals(info.activityInfo.packageName))continue;
            count++;add(content,info.loadLabel(getPackageManager()).toString(),new Runnable(){public void run(){
                open(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name)),info.loadLabel(getPackageManager()).toString());
            }});
        }
        if(count==0)text(UiText.t("실행 가능한 기본 앱이 더 없습니다."));
        text(UiText.t("설치된 기본 앱 중 외부 실행이 허용된 앱만 표시합니다."));
    }
    private void usbDebug(){
        new AlertDialog.Builder(this).setTitle(UiText.t("USB 디버깅"))
            .setMessage(UsbDebugControl.status()+UiText.t("\nON: PC 연결용 USB 디버깅 모드\nOFF: 일반 USB 모드로 복귀하며 PC 연결이 끊길 수 있습니다.\n개발자 설정의 일반 USB 토글과는 별개입니다."))
            .setPositiveButton("ON",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestUsb(true);}})
            .setNegativeButton("OFF",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestUsb(false);}})
            .setNeutralButton(UiText.t("닫기"),null).show();
    }
    private void confirmReboot(){
        if(rebootDialog!=null)return;
        final long ticket=rebootRequest.arm();
        if(ticket<0){fail(UiText.t("이미 내비게이션 재시작을 요청했습니다."));return;}
        rebootDialog=new AlertDialog.Builder(this).setTitle(UiText.t("내비게이션 재시작"))
            .setMessage(UiText.t("내비게이션 시스템을 재시작합니다. 화면·음악·PC 연결이 잠시 끊깁니다. 정차 중에 사용하세요."))
            .setPositiveButton(UiText.t("재시작"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestReboot(ticket);}})
            .setNegativeButton(UiText.t("취소"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){rebootRequest.cancel();}}).create();
        rebootDialog.setOnCancelListener(new android.content.DialogInterface.OnCancelListener(){public void onCancel(android.content.DialogInterface d){rebootRequest.cancel();}});
        rebootDialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener(){public void onDismiss(android.content.DialogInterface d){rebootDialog=null;}});
        rebootDialog.show();
    }
    private void requestReboot(final long ticket){
        new Thread(new Runnable(){public void run(){
            String result;
            try{result=rebootRequest.request(ticket)?UiText.t("내비게이션 재시작 요청을 전달했습니다."):UiText.t("재시작 요청이 취소되었습니다.");}
            catch(Exception e){Log.e(TAG,"Reboot request failed",e);result=UiText.t("재시작 요청 실패: ")+e.getClass().getSimpleName();}
            catch(LinkageError e){Log.e(TAG,"Reboot API unavailable",e);result=UiText.t("이 기기에서 재시작 기능을 사용할 수 없습니다.");}
            final String answer=result;
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing())new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-reboot-request").start();
    }
    private void requestUsb(final boolean on){
        if(usbBusy)return;usbBusy=true;
        new Thread(new Runnable(){public void run(){String result;
            try{result=UsbDebugControl.request(HubActivity.this,on)?UiText.t("USB 디버깅 ")+(on?"ON":"OFF")+UiText.t(" 전환 요청 완료. 실제 PC 연결은 별도로 확인하세요."):UiText.t("USB 모드 전환 요청이 거부되었습니다.");}
            catch(Exception e){result=UiText.t("USB 모드 전환 실패: ")+e.getClass().getSimpleName();}
            final String answer=result;usbBusy=false;
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing())new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-usb-mode").start();
    }
    private void radioPage() {
        text(UiText.t("정차 상태에서 확인하세요. 이 화면을 여는 것만으로 무선 설정은 바뀌지 않습니다."));
        status = Look.note(this, ""); content.addView(status);
        add(content,UiText.t("상태 새로 확인"),new Runnable(){public void run(){inspect();}});
        add(content,UiText.t("시험 핫스팟 켜기"),new Runnable(){public void run(){confirm(true);}});
        add(content,UiText.t("시험 접속정보 보기"),new Runnable(){public void run(){credentials();}});
        add(content,UiText.t("기존 무선 설정으로 복구"),new Runnable(){public void run(){confirm(false);}});
        inspect();
    }
    private void confirm(final boolean start) {
        new AlertDialog.Builder(this).setTitle(start?UiText.t("시험 핫스팟 켜기"):UiText.t("기존 설정 복구"))
            .setMessage(start?UiText.t("기존 AP 설정과 Wi-Fi 상태를 백업한 뒤 VN-CarPlay 핫스팟을 요청합니다. Wi-Fi 접속이 끊길 수 있습니다. 정차 중에만 진행하세요."):UiText.t("DiPlay 연결을 먼저 종료하세요. 시험 AP를 끄고 백업한 AP 설정과 Wi-Fi 켜짐 상태를 복원합니다."))
            .setPositiveButton(start?UiText.t("켜기"):UiText.t("복구"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){operate(start);}})
            .setNegativeButton(UiText.t("취소"),null).show();
    }
    private byte[] pack(WifiConfiguration c) {
        if(c==null)return null; Parcel p=Parcel.obtain();try{c.writeToParcel(p,0);return p.marshall();}finally{p.recycle();}
    }
    private WifiConfiguration unpack(byte[] data) {
        if(data==null)return null; Parcel p=Parcel.obtain();try{p.unmarshall(data,0,data.length);p.setDataPosition(0);
            android.os.Parcelable.Creator<?> c=(android.os.Parcelable.Creator<?>)WifiConfiguration.class.getField("CREATOR").get(null);
            return (WifiConfiguration)c.createFromParcel(p);
        }catch(Exception e){throw new IllegalStateException("Cannot read saved AP config",e);}finally{p.recycle();}
    }
    private Object invoke(String name,Class<?>[] types,Object... args)throws Exception{
        if(wifi==null)throw new IllegalStateException("WifiManager unavailable");
        return WifiManager.class.getMethod(name,types).invoke(wifi,args);
    }
    private final RadioTrial.Radio radio = new RadioTrial.Radio(){
        public int wifiState(){if(wifi==null)return -1;return wifi.getWifiState();}
        public int apState()throws Exception{return ((Integer)invoke("getWifiApState",new Class<?>[0])).intValue();}
        public byte[] config()throws Exception{return pack((WifiConfiguration)invoke("getWifiApConfiguration",new Class<?>[0]));}
        public boolean wifi(boolean on){return wifi.setWifiEnabled(on);}
        public boolean ap(byte[] c,boolean on)throws Exception{return Boolean.TRUE.equals(invoke("setWifiApEnabled",new Class<?>[]{WifiConfiguration.class,Boolean.TYPE},unpack(c),Boolean.valueOf(on)));}
        public boolean config(byte[] c)throws Exception{return Boolean.TRUE.equals(invoke("setWifiApConfiguration",new Class<?>[]{WifiConfiguration.class},unpack(c)));}
        public boolean noWifiInterfaces()throws Exception{
            Enumeration<NetworkInterface> all=NetworkInterface.getNetworkInterfaces();
            if(all==null)throw new IllegalStateException("Cannot enumerate interfaces");
            while(all.hasMoreElements()){
                String name=all.nextElement().getName();
                if(name.matches("(?i)(?:wlan|ap|softap|swlan|p2p).*"))return false;
            }
            return true;
        }
    };
    private final RadioTrial.Store store = new RadioTrial.Store(){
        public RadioTrial.Snapshot load(){String b=prefs.getString("backup",null);return b==null?null:new RadioTrial.Snapshot(prefs.getBoolean("wifi_before",false),Base64.decode(b,Base64.NO_WRAP));}
        public boolean save(RadioTrial.Snapshot s){return prefs.edit().putString("backup",Base64.encodeToString(s.config(),Base64.NO_WRAP)).putBoolean("wifi_before",s.wifiOn).commit();}
        public boolean clear(){return prefs.edit().remove("backup").remove("wifi_before").commit();}
    };
    private final RadioTrial.Clock clock = new RadioTrial.Clock(){public long now(){return SystemClock.elapsedRealtime();}public void sleep(long n)throws Exception{Thread.sleep(n);}};
    private void operate(final boolean start) {
        if(busy){status.setText(UiText.t("처리 중입니다. 완료될 때까지 기다려 주세요."));return;} busy=true;
        new Thread(new Runnable(){public void run(){
            String result;
            try {
                byte[] config=null;
                if(start && store.load()==null && radio.apState()==11) {
                    WifiConfiguration old=unpack(radio.config());
                    if(old!=null){
                        WifiConfiguration trial=unpack(pack(old));trial.SSID=trialSsid;trial.preSharedKey=password();
                        int key=WifiConfiguration.KeyMgmt.class.getField("WPA2_PSK").getInt(null);
                        trial.allowedKeyManagement.clear();trial.allowedKeyManagement.set(key);config=pack(trial);
                    }
                }
                RadioTrial control=new RadioTrial(radio,store,clock);result=start?control.start(config):control.restore();
            }catch(Exception e){result=UiText.t("처리 실패: ")+e.getClass().getSimpleName()+UiText.t(". 백업이 남아 있으면 원상복구하세요.");Log.e(TAG,"operation failed: "+e.getClass().getSimpleName());}
            final String answer=result;busy=false;
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing()){render();new AlertDialog.Builder(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}}});
        }},"vn-radio-trial").start();
    }
    private String password() {
        String p=prefs.getString("trial_password",null);
        if(p==null){p="vn"+UUID.randomUUID().toString().replace("-","").substring(0,12);if(!prefs.edit().putString("trial_password",p).commit())throw new IllegalStateException("Cannot save trial secret");}
        return p;
    }
    private void credentials() {
        String p=prefs.getString("trial_password",null);
        if(p==null || !prefs.contains("backup")){text(UiText.t("활성 시험 백업이 없습니다. 기존 핫스팟 접속정보는 차량 설정에서 확인하세요."));return;}
        new AlertDialog.Builder(this).setTitle(UiText.t("DiPlay와 iPhone에 입력"))
            .setMessage("SSID: "+trialSsid+UiText.t("\n비밀번호: ")+p+UiText.t("\n\nAP 켜짐·IP 할당은 상태와 실제 iPhone에서 따로 확인하세요."))
            .setPositiveButton(UiText.t("닫기"),null).show();
    }
    private void inspect() {
        if(busy)return;
        try {
            Map<String,Object> r=new LinkedHashMap<String,Object>();r.put("package",getPackageName());r.put("sdk",android.os.Build.VERSION.SDK_INT);
            r.put("hardware",android.os.Build.HARDWARE);r.put("timestamp_ms",System.currentTimeMillis());
            r.put("wifi_feature",getPackageManager().hasSystemFeature("android.hardware.wifi"));
            r.put("wifi_state",radio.wifiState());r.put("restore_pending",prefs.contains("backup"));
            try{r.put("ap_state",radio.apState());r.put("ap_config_readable",radio.config()!=null);}catch(Exception e){r.put("ap_error",e.getClass().getSimpleName());}
            try{
                BluetoothAdapter b=BluetoothAdapter.getDefaultAdapter();r.put("bluetooth_adapter",b!=null);
                if(b!=null){r.put("bluetooth_enabled",b.isEnabled());r.put("bonded_count",b.getBondedDevices().size());}
                r.put("rfcomm_connected_tested",false);
            }catch(Exception e){r.put("bluetooth_error",e.getClass().getSimpleName());}
            List<Object> nets=new ArrayList<Object>();try{Enumeration<NetworkInterface> interfaces=NetworkInterface.getNetworkInterfaces();
            while(interfaces!=null && interfaces.hasMoreElements()){
                NetworkInterface n=interfaces.nextElement();Map<String,Object> x=new LinkedHashMap<String,Object>();x.put("name",n.getName());List<String> addresses=new ArrayList<String>();
                for(Enumeration<InetAddress> a=n.getInetAddresses();a.hasMoreElements();)addresses.add(a.nextElement().getHostAddress());
                x.put("addresses",addresses);nets.add(x);
            }
            }catch(Exception e){r.put("interface_error",e.getClass().getSimpleName());}
            r.put("interfaces",nets);List<String> decoders=new ArrayList<String>();
            try{for(int i=0;i<MediaCodecList.getCodecCount();i++){MediaCodecInfo c=MediaCodecList.getCodecInfoAt(i);if(!c.isEncoder())for(String t:c.getSupportedTypes())if("video/avc".equals(t))decoders.add(c.getName());}}
            catch(Exception e){r.put("decoder_error",e.getClass().getSimpleName());}
            r.put("h264_decoders",decoders);r.put("video_decode_tested",false);
            String result=json(r);status.setText(result.replace(",\"",",\n\""));Log.i(TAG,"inspection "+result);
            File folder=getExternalFilesDir(null);if(folder==null)folder=getFilesDir();folder.mkdirs();
            FileOutputStream file=new FileOutputStream(new File(folder,"report.json"));try{file.write(result.getBytes("UTF-8"));}finally{file.close();}
        }catch(Exception e){status.setText(UiText.t("상태 확인 실패: ")+e.getClass().getSimpleName());}
    }
    private static String json(Object value) {
        if(value==null)return "null";
        if(value instanceof Number || value instanceof Boolean)return value.toString();
        StringBuilder b=new StringBuilder();
        if(value instanceof Map){
            b.append('{');for(Object item:((Map<?,?>)value).entrySet()){
                Map.Entry<?,?> e=(Map.Entry<?,?>)item;if(b.length()>1)b.append(',');b.append(json(e.getKey())).append(':').append(json(e.getValue()));
            }return b.append('}').toString();
        }
        if(value instanceof Iterable){b.append('[');for(Object item:(Iterable<?>)value){if(b.length()>1)b.append(',');b.append(json(item));}return b.append(']').toString();}
        b.append('"');for(char c:value.toString().toCharArray()){
            if(c=='"' || c=='\\')b.append('\\').append(c);
            else if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);
        }return b.append('"').toString();
    }
}
