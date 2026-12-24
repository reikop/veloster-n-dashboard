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
import android.view.Gravity;
import android.widget.ImageView;
import android.text.TextUtils;
import com.veloster.carplayhub.HubIcon.Kind;
import static com.veloster.carplayhub.Look.*;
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
    private TextView status,diagnostics;
    private volatile boolean busy;
    private volatile boolean usbBusy;
    private SharedPreferences prefs;
    private WifiManager wifi;
    private BluetoothPanel bluetoothPanel;
    private EqualizerPanel equalizerPanel;
    private BrightnessPanel brightnessPanel;
    private RebootRequest rebootRequest;
    private AlertDialog rebootDialog;
    private final String trialSsid = "VN-CarPlay";
    private String page = "apps";
    private final Runnable quickEntryStatus=new Runnable(){public void run(){
        runOnUiThread(new Runnable(){public void run(){if(!isFinishing()&&"apps".equals(page))refreshEntry();}});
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
        BrightnessService.restore(this);
        page=initialPage(getIntent());
    }
    protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); go(initialPage(intent)); }
    protected void onResume(){
        super.onResume();
        LanguageSettings.init(this);
        QuickEntryService.hubVisible(true);
        QuickEntryService.observe(quickEntryStatus);
        if(!busy)render();
    }
    protected void onPause(){
        QuickEntryService.unobserve(quickEntryStatus);
        QuickEntryService.hubVisible(false);
        if(equalizerPanel!=null)equalizerPanel.stop();
        if(brightnessPanel!=null)brightnessPanel.stop();
        if(bluetoothPanel!=null)bluetoothPanel.stop();
        if(rebootRequest!=null)rebootRequest.cancel();
        if(rebootDialog!=null){rebootDialog.dismiss();rebootDialog=null;}
        super.onPause();
    }
    protected void onDestroy(){QuickEntryService.unobserve(quickEntryStatus);if(bluetoothPanel!=null)bluetoothPanel.stop();super.onDestroy();}
    // Exported intents can only open/read. State changes still require a visible action.
    private String initialPage(Intent intent) {
        return "radio".equals(intent.getStringExtra("page")) ? "radio" : "apps";
    }
    private String shownPage;
    private int appPage;
    private TextView entryState;
    private static final int APPS_PER_ROW=4;

    @Override public void onBackPressed(){
        if("apps".equals(page))super.onBackPressed();
        else go("apps");
    }

    private void go(String next){
        page=next;
        render();
    }

    private void render(){
        boolean home="apps".equals(page), entering=!page.equals(shownPage);
        if(equalizerPanel!=null){equalizerPanel.stop();equalizerPanel=null;}
        if(brightnessPanel!=null){brightnessPanel.stop();brightnessPanel=null;}
        if(bluetoothPanel!=null&&!"bluetooth".equals(page))bluetoothPanel.stop();
        LinearLayout root=column();
        root.setBackgroundColor(BG);
        root.setPadding(16,0,16,14);
        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        if(!home)control(bar,Kind.BACK,"",UiText.t("내 앱"),new Runnable(){public void run(){go("apps");}});
        String name=home?UiText.t("내 앱"):"radio".equals(page)?UiText.t("연결 점검"):
            "navi".equals(page)?UiText.t("내비 키보드"):
            "eq".equals(page)?word("음장 설정","Equalizer"):
            "brightness".equals(page)?word("화면 밝기","Brightness"):
            "android".equals(page)?UiText.t("기본앱"):UiText.t("블루투스");
        TextView title=label(name,24,TXT,true);
        if(home)icon(title,Kind.BRAND,ICE,30);
        else title.setPadding(8,0,0,0);
        bar.addView(title,cell(-2,0,0));
        if(home)control(bar,Kind.EQ,"EQ",null,new Runnable(){public void run(){go("eq");}});
        if(home)control(bar,Kind.SUN,word("화면 밝기","Brightness"),null,new Runnable(){public void run(){go("brightness");}});
        if(home)control(bar,Kind.HELP,word("사용 안내","Help"),null,new Runnable(){public void run(){guide();}});
        control(bar,Kind.WORLD,"Language / 언어",null,new Runnable(){public void run(){
            language();
        }});
        control(bar,Kind.CLOSE,"",UiText.t("닫기"),new Runnable(){public void run(){finish();}});
        root.addView(bar,new LinearLayout.LayoutParams(-1,58));

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        content=column();
        scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        entryState=null;
        if(home)appsPage(entering);
        else if("eq".equals(page))equalizerPanel=new EqualizerPanel(this,content);
        else if("brightness".equals(page))brightnessPanel=new BrightnessPanel(this,content);
        else if("navi".equals(page))naviPage();
        else if("radio".equals(page))radioPage();
        else if("android".equals(page))androidAppsPage();
        else if("bluetooth".equals(page))bluetoothPanel.show(content);
        if(entering&&shownPage!=null){
            content.setAlpha(.5f);content.setTranslationY(9);
            content.animate().alpha(1).translationY(0).setDuration(160).start();
        }
        shownPage=page;
    }

    private LinearLayout column(){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView label(String text,float size,int color,boolean bold){return Look.label(this,text,size,color,bold);}

    private void control(LinearLayout bar,Kind kind,String title,String description,Runnable action){
        TextView v=label(title,15,TXT,true);
        v.setGravity(Gravity.CENTER);
        icon(v,kind,kind==Kind.CLOSE?TXT:ICE,title.length()==0?24:20);
        boolean small=title.length()==0;
        if(small)v.setCompoundDrawablePadding(0);
        int pad=small?12:10;
        v.setPadding(pad,0,pad,0);
        if(description!=null)v.setContentDescription(description);
        v.setBackgroundDrawable(look(0,0,10));
        tap(v,action);
        bar.addView(v,new LinearLayout.LayoutParams(-2,48));
    }

    private void appTile(LinearLayout row,ResolveInfo r,Runnable action){
        LinearLayout tile=column();
        tile.setGravity(Gravity.CENTER);tile.setBackgroundDrawable(look(CARD,LINE,12));tap(tile,action);
        ImageView i=new ImageView(this);i.setImageDrawable(r.loadIcon(getPackageManager()));
        tile.addView(i,new LinearLayout.LayoutParams(46,46));
        TextView name=label(r.loadLabel(getPackageManager()).toString(),15,TXT,false);
        name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);name.setPadding(6,5,6,0);
        tile.addView(name,new LinearLayout.LayoutParams(-1,-2));
        row.addView(tile,cell(-1,row.getChildCount()==0?0:8,0));
    }

    private TextView setting(LinearLayout parent,Kind kind,String title,Runnable action){
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(16,0,14,0);
        row.setBackgroundDrawable(look(CARD,LINE,12));
        tap(row,action);
        ImageView symbol=new ImageView(this);
        symbol.setImageDrawable(new HubIcon(kind,ICE,28));
        row.addView(symbol,new LinearLayout.LayoutParams(28,28));
        LinearLayout stack=column();
        stack.addView(label(title,18,TXT,true));
        TextView value=label("",15,MUT,false);
        value.setMaxLines(2);value.setEllipsize(TextUtils.TruncateAt.END);value.setPadding(0,4,0,0);
        stack.addView(value);
        row.addView(stack,cell(-2,12,0));
        ImageView arrow=new ImageView(this);
        arrow.setImageDrawable(new HubIcon(Kind.NEXT,MUT,19));
        row.addView(arrow,new LinearLayout.LayoutParams(19,19));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,0,1);
        p.topMargin=10;
        parent.addView(row,p);
        return value;
    }

    private void refreshEntry(){
        if(entryState==null)return;
        String status=QuickEntryService.status(this);
        boolean error=status.indexOf('\n')>=0,off=QuickEntryService.mode(this)==QuickEntryPolicy.OFF;
        entryState.setText(error?word("표시 상태 확인 필요","Check shortcut status"):status);
        entryState.setTextColor(error?RED:off?MUT:ON);
    }

    private void tool(LinearLayout row,Kind kind,String name,int color,Runnable action){
        LinearLayout tile=column();
        tile.setGravity(Gravity.CENTER);
        ImageView symbol=new ImageView(this);
        symbol.setImageDrawable(new HubIcon(kind,color,32));
        tile.addView(symbol,new LinearLayout.LayoutParams(32,32));
        boolean warning=kind==Kind.POWER;
        TextView title=label(name,16,warning?RED:TXT,true);
        title.setGravity(Gravity.CENTER);title.setPadding(2,5,2,0);
        tile.addView(title,new LinearLayout.LayoutParams(-1,-2));
        tile.setBackgroundDrawable(look(warning?0xff251c29:CARD,warning?0xff50313e:LINE,12));
        tap(tile,action);
        row.addView(tile,cell(-1,row.getChildCount()==0?0:8,0));
    }

    private void add(LinearLayout parent,String title,Runnable action){
        TextView v=Look.button(this,title);
        parent.addView(v,cell(56,parent.getChildCount()==0?0:10,10));
        tap(v,action);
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
    private void appsPage(boolean entering){
        LinearLayout body=new LinearLayout(this);
        body.setMinimumHeight(328);
        content.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=column(),right=column();
        body.addView(left,new LinearLayout.LayoutParams(300,-1));
        body.addView(right,cell(-1,14,0));

        View dash=new ClusterTile(this,entering);
        tap(dash,new Runnable(){public void run(){openDashboard();}});
        left.addView(dash,new LinearLayout.LayoutParams(-1,0,2.45f));
        entryState=setting(left,Kind.EDGE,UiText.t("바로가기 버튼"),new Runnable(){public void run(){quickEntry();}});
        refreshEntry();
        TextView star=setting(left,Kind.STAR,word("별 버튼으로 계기판 열기","Star key shortcut"),new Runnable(){public void run(){starKey();}});
        boolean lost=StarKey.lost(this);
        star.setText(lost?word("연결 풀림 · 눌러서 복구","Unlinked · tap to restore"):StarKey.status(this));
        star.setTextColor(lost?RED:StarKey.on(this)?ON:MUT);

        final List<ResolveInfo> all=new ArrayList<ResolveInfo>(), visible=new ArrayList<ResolveInfo>();
        Set<String> hidden=prefs.getStringSet("hidden",new HashSet<String>());
        Set<String> pinned=prefs.getStringSet("pinned",new HashSet<String>());
        for(ResolveInfo item:launchable()){
            String pkg=item.activityInfo.packageName;
            if("com.veloster.dashboard".equals(pkg)||"com.hkmc.app.nmode.ui".equals(pkg)||"com.hkmc.system.app.engineering".equals(pkg))continue;
            all.add(item);
            if(visibleApp(item,hidden,pinned))visible.add(item);
        }
        final LinearLayout header=new LinearLayout(this),apps=new LinearLayout(this);
        right.addView(header,new LinearLayout.LayoutParams(-1,48));
        right.addView(apps,new LinearLayout.LayoutParams(-1,0,1.08f));
        appList(header,apps,all,visible);
        LinearLayout tools=new LinearLayout(this);
        tools.addView(heading(this,UiText.t("도구")),cell(44,0,0));
        control(tools,Kind.EDIT,UiText.t("내비 키보드"),null,new Runnable(){public void run(){go("navi");}});
        right.addView(tools,new LinearLayout.LayoutParams(-1,48));
        LinearLayout first=new LinearLayout(this),second=new LinearLayout(this);
        right.addView(first,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout.LayoutParams lower=new LinearLayout.LayoutParams(-1,0,1);
        lower.topMargin=8;
        right.addView(second,lower);
        tool(first,Kind.BT,UiText.t("블루투스"),ICE,new Runnable(){public void run(){go("bluetooth");}});
        tool(first,Kind.RADIO,UiText.t("연결 점검"),ON,new Runnable(){public void run(){go("radio");}});
        tool(first,Kind.UPDATE,UiText.t("USB 업데이트"),ICE,new Runnable(){public void run(){startActivity(new Intent(HubActivity.this,UsbUpdateActivity.class));}});
        tool(second,Kind.USB,UiText.t("USB 디버깅"),ICE,new Runnable(){public void run(){usbDebug();}});
        tool(second,Kind.ENGINEER,UiText.t("엔지니어링"),ICE,new Runnable(){public void run(){openEngineering();}});
        tool(second,Kind.POWER,UiText.t("강제 재시작"),RED,new Runnable(){public void run(){confirmReboot();}});
    }

    private boolean visibleApp(ResolveInfo r,Set<String> hidden,Set<String> pinned){
        boolean system=(r.activityInfo.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
        String pkg=r.activityInfo.packageName;
        return (!system||pinned.contains(pkg))&&!hidden.contains(pkg);
    }

    private void appList(final LinearLayout bar,final LinearLayout row,final List<ResolveInfo> all,final List<ResolveInfo> visible){
        row.removeAllViews();bar.removeAllViews();
        int pages=Math.max(1,(visible.size()+APPS_PER_ROW-1)/APPS_PER_ROW);
        appPage=Math.min(appPage,pages-1);
        if(pages>1){
            final int last=pages-1;
            control(bar,Kind.BACK,"",word("이전 앱","Previous apps"),new Runnable(){public void run(){
                appPage=appPage==0?last:appPage-1;appList(bar,row,all,visible);
            }});
            TextView count=heading(this,(appPage+1)+" / "+pages);
            count.setGravity(Gravity.CENTER);bar.addView(count,new LinearLayout.LayoutParams(-2,-1));
            control(bar,Kind.NEXT,"",word("다음 앱","Next apps"),new Runnable(){public void run(){
                appPage=appPage==last?0:appPage+1;appList(bar,row,all,visible);
            }});
            bar.addView(new View(this),cell(1,0,0));
        }else bar.addView(heading(this,word("앱 목록","Apps")),cell(-1,0,0));
        final Runnable edit=new Runnable(){public void run(){editApps(all);}};
        control(bar,Kind.APPS,UiText.t("기본앱"),null,new Runnable(){public void run(){go("android");}});
        control(bar,Kind.EDIT,UiText.t("목록 편집"),null,edit);
        if(visible.isEmpty()){
            TextView empty=Look.button(this,word("자주 쓰는 앱 추가","Add your favorite apps"));
            empty.setTextColor(ICE);empty.setCompoundDrawables(null,new HubIcon(Kind.ADD,ICE,26),null,null);
            empty.setPadding(0,16,0,12);empty.setCompoundDrawablePadding(6);
            row.addView(empty,new LinearLayout.LayoutParams(-1,-1));tap(empty,edit);
            return;
        }
        int start=appPage*APPS_PER_ROW;
        for(int i=start;i<Math.min(start+APPS_PER_ROW,visible.size());i++){
            final ResolveInfo r=visible.get(i);
            appTile(row,r,new Runnable(){public void run(){launch(r.activityInfo.packageName);}});
        }
    }

    private void language(){
        final String[] modes={"auto","ko","en"};
        String[] labels={"System / 시스템","한국어","English"};
        final android.widget.RadioGroup group=new android.widget.RadioGroup(this);
        group.setBackgroundColor(BG);group.setPadding(8,10,8,12);
        String current=LanguageSettings.selection(this);
        for(int i=0;i<modes.length;i++){
            android.widget.RadioButton option=new android.widget.RadioButton(this);
            option.setId(i+1);option.setText(labels[i]);option.setTextColor(TXT);
            option.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,18);
            option.setBackgroundDrawable(look(CARD,LINE,10));
            android.widget.RadioGroup.LayoutParams p=new android.widget.RadioGroup.LayoutParams(-1,52);
            p.topMargin=5;group.addView(option,p);
            if(current.equals(modes[i]))group.check(i+1);
        }
        Look.dialog(this).setTitle("Language / 언어").setView(group)
            .setNegativeButton(UiText.t("취소"),null)
            .setPositiveButton(UiText.t("저장"),new android.content.DialogInterface.OnClickListener(){
                public void onClick(android.content.DialogInterface d,int which){
                    int index=group.getCheckedRadioButtonId()-1;
                    if(index<0||!LanguageSettings.save(HubActivity.this,modes[index])){
                        fail(UiText.t("언어 설정을 저장하지 못했습니다."));return;
                    }
                    render();QuickEntryService.restore(HubActivity.this);
                }
            }).show();
    }

    private void guide(){
        Look.dialog(this).setTitle(word("바로가기와 복구 방법","Shortcuts and recovery"))
            .setMessage(word("순정 홈에는 내 앱이 표시되지 않습니다. 바로가기 버튼을 켜 두세요. 다른 화면에서 가장자리 버튼을 짧게 누르면 계기판이, 길게 누르면 내 앱이 열립니다.\n\n☆를 길게 눌러 순정 설정을 열면 계기판 연결이 풀립니다. 내 앱에서 별 버튼을 다시 켜세요.\n\n내 앱을 열 수 없으면 USB 메모리 맨 위에 vn-myapps 폴더를 만들어 꽂거나 설치기를 다시 실행하세요.",
                "The factory home screen hides My Apps. Enable the shortcut button. On other screens, tap it for the dashboard or hold it to open My Apps.\n\nHolding ☆ to open factory settings breaks the link. Turn the star key shortcut back on here.\n\nTo reopen My Apps without a shortcut, create a vn-myapps folder at the root of a USB drive and insert it, or run the installer again."))
            .setPositiveButton(UiText.t("확인"),null).show();
    }
    private void quickEntry(){
        final int[] modes={QuickEntryPolicy.FLOATING,QuickEntryPolicy.NOTIFICATION,QuickEntryPolicy.OFF};
        final int[] selected={QuickEntryService.mode(this),QuickEntryService.style(this)};
        final String[] names={UiText.t("버튼 + 알림"),UiText.t("알림만"),UiText.t("끄기")};
        final LinearLayout box=new LinearLayout(this),options=new LinearLayout(this),styles=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);box.setPadding(14,8,14,8);box.setBackgroundColor(BG);
        box.addView(options);box.addView(heading(this,UiText.t("버튼 모양")));box.addView(styles);
        final Runnable update=new Runnable(){public void run(){
            for(int j=0;j<3;j++){
                boolean on=selected[0]==modes[j],active=selected[0]==QuickEntryPolicy.FLOATING&&selected[1]==j;
                options.getChildAt(j).setBackgroundDrawable(Look.look(on?ACC:CARD,on?ICE:LINE,10));
                styles.getChildAt(j).setBackgroundDrawable(Look.look(active?0xff1a3c59:CARD,active?ICE:LINE,10));
            }
        }};
        for(int j=0;j<3;j++){
            final int index=j;
            TextView option=Look.button(this,names[j]);
            options.addView(option,cell(48,j==0?0:8,0));
            tap(option,new Runnable(){public void run(){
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
        String state=QuickEntryService.status(this);
        int issue=state.indexOf('\n');
        if(issue>=0)box.addView(label(state.substring(issue+1),14,RED,false));
        ScrollView picker=new ScrollView(this);picker.addView(box);
        Look.dialog(this).setTitle(UiText.t("바로가기 버튼")).setView(picker)
            .setPositiveButton(UiText.t("저장"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface dialog,int which){
                boolean accepted=QuickEntryService.apply(HubActivity.this,selected[0],selected[1]);render();
                if(!accepted)Look.dialog(HubActivity.this).setMessage(UiText.t("바로가기 시작 실패. 설정 상태와 시스템 권한을 확인하세요.")).setPositiveButton(UiText.t("확인"),null).show();
            }}).setNegativeButton(UiText.t("취소"),null)
            .setNeutralButton(word("사용 안내","Help"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface dialog,int which){
                Look.dialog(HubActivity.this).setMessage(UiText.t("켜면 재부팅 뒤에도 작은 바로가기만 복원합니다. 앱 화면은 자동으로 열지 않습니다. 가장자리 버튼은 짧게 누르면 계기판, 길게 누르면 내 앱을 열고, 끌어서 옮길 수 있습니다.\n\n시스템이 다른 앱 위 표시를 허용하지 않으면 알림만 유지합니다. 순정 화면에서 알림을 열 수 없는 경우에는 별도 메뉴 진입점이 필요합니다. 강제 종료하면 직접 앱을 다시 열 때까지 자동 복원이 중지될 수 있습니다.\n\nWhen enabled, reboot restores only the shortcut. Tap the edge button for the dashboard, hold it for My Apps, drag it to move it. If overlays are denied, a notification remains. If the factory UI hides notifications too, use a separate menu entry. Force-stop may block restoration until My Apps is opened again."))
                    .setPositiveButton(word("설정으로","Back"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){quickEntry();}}).show();
            }}).show();
    }
    private void starKey(){
        Look.dialog(this).setTitle(UiText.t("☆ 버튼 → 계기판"))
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
        AlertDialog.Builder answer=Look.dialog(this).setPositiveButton(UiText.t("확인"),null);
        // ☆ alone is a dead end once the stock long-press settings take it back: offer the edge button as the way back.
        if(on&&StarKey.on(this)&&QuickEntryService.mode(this)==QuickEntryPolicy.OFF){
            result+=UiText.t("\n\n바로가기 버튼이 꺼져 있습니다. ☆를 길게 눌러 순정 설정을 열면 ☆ 연결이 풀리는데, 그때 내 앱을 다시 열 방법이 없습니다. 바로가기 버튼도 켜 두세요.");
            answer.setNegativeButton(UiText.t("바로가기 버튼 켜기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){
                boolean accepted=QuickEntryService.apply(HubActivity.this,QuickEntryPolicy.FLOATING);render();
                if(!accepted)Look.dialog(HubActivity.this).setMessage(UiText.t("바로가기 시작 실패. 설정 상태와 시스템 권한을 확인하세요.")).setPositiveButton(UiText.t("확인"),null).show();
            }});
        }
        answer.setMessage(result).show();
    }
    private void editApps(final List<ResolveInfo> all) {
        final boolean[] chosen=new boolean[all.size()];
        Set<String> hidden=prefs.getStringSet("hidden",new HashSet<String>()), pinned=prefs.getStringSet("pinned",new HashSet<String>());
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        LinearLayout list=column();
        list.setPadding(14,0,14,10);scroll.addView(list);
        if(all.isEmpty())list.addView(note(this,word("앱을 설치한 뒤 내 앱을 다시 열어 주세요.","Install an app, then reopen My Apps.")));
        for(int i=0;i<all.size();i++){
            ResolveInfo r=all.get(i);
            chosen[i]=visibleApp(r,hidden,pinned);
            final int index=i;
            final LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(14,0,18,0);
            ImageView icon=new ImageView(this);icon.setImageDrawable(r.loadIcon(getPackageManager()));
            row.addView(icon,new LinearLayout.LayoutParams(36,36));
            LinearLayout info=column();
            TextView title=label(r.loadLabel(getPackageManager()).toString(),17,TXT,true);
            title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);info.addView(title);
            info.addView(label(r.activityInfo.packageName,13,MUT,false));
            row.addView(info,cell(-2,14,0));
            final android.widget.CheckBox mark=new android.widget.CheckBox(this);
            mark.setChecked(chosen[i]);mark.setFocusable(false);mark.setClickable(false);
            row.addView(mark,new LinearLayout.LayoutParams(36,-2));
            row.setBackgroundDrawable(look(chosen[i]?0xff1a3c59:CARD,chosen[i]?ICE:LINE,10));
            tap(row,new Runnable(){public void run(){
                chosen[index]=!chosen[index];mark.setChecked(chosen[index]);
                row.setBackgroundDrawable(look(chosen[index]?0xff1a3c59:CARD,chosen[index]?ICE:LINE,10));
            }});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,60);p.topMargin=6;list.addView(row,p);
        }
        Look.dialog(this).setTitle(UiText.t("내 앱에 표시할 앱")).setView(scroll)
            .setPositiveButton(UiText.t("저장"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){
                Set<String> hide=new HashSet<String>(),pin=new HashSet<String>();
                for(int i=0;i<all.size();i++) if(chosen[i])pin.add(all.get(i).activityInfo.packageName);else hide.add(all.get(i).activityInfo.packageName);
                prefs.edit().putStringSet("hidden",hide).putStringSet("pinned",pin).commit();appPage=0;render();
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
    private void androidShortcut(LinearLayout row,Kind kind,String title,Intent... candidates){
        Intent chosen=null;for(Intent candidate:candidates){chosen=available(candidate);if(chosen!=null)break;}
        final Intent request=chosen;final String label=title;
        TextView v=Look.button(this,title);
        v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(18,0,8,0);icon(v,kind,ICE,27);
        row.addView(v,cell(62,row.getChildCount()==0?0:10,0));
        if(request==null){
            v.setText(title+word(" · 미지원"," · unavailable"));
            v.setTextColor(MUT);v.setEnabled(false);
        }else tap(v,new Runnable(){public void run(){open(request,label);}});
    }
    private Intent settingsScreen(String cls){return new Intent(Intent.ACTION_MAIN).setClassName("com.android.settings",cls);}
    private int naviValue(String key){
        try{
            Context navi=createPackageContext(NaviKeyboard.NAVI,0);
            // world-readable on the navi side; MULTI_PROCESS so a change made after the first read is seen
            SharedPreferences p=navi.getSharedPreferences(NaviKeyboard.NAVI_PREFS,Context.MODE_MULTI_PROCESS);
            return NaviKeyboard.parse(p.getString(key,null));
        }catch(Exception e){return NaviKeyboard.UNKNOWN;}
    }
    private void naviPage(){
        final TextView apply=Look.button(this,word("내비에 적용","Apply to navigation"));
        final int[] selected={naviValue(NaviKeyboard.KOREAN),naviValue(NaviKeyboard.ENGLISH)};
        boolean read=NaviKeyboard.ready(selected[0],selected[1]);
        selected[0]=NaviKeyboard.current(selected[0],prefs.getInt("navi_"+NaviKeyboard.KOREAN,-1));
        selected[1]=NaviKeyboard.current(selected[1],prefs.getInt("navi_"+NaviKeyboard.ENGLISH,-1));
        final Intent request=new Intent(NaviKeyboard.ACTION).setPackage(NaviKeyboard.NAVI);
        final boolean found=!getPackageManager().queryBroadcastReceivers(request,0).isEmpty();
        content.addView(note(this,!found?word("순정 내비의 키보드 설정 기능을 찾을 수 없습니다.","The navigation keypad service is unavailable."):
            read?word("내비 검색에 사용할 두 자판을 선택하세요.","Choose both keyboard layouts for navigation searches."):
            word("내비에서 읽지 못한 값은 마지막으로 보낸 설정을 표시합니다. 두 자판을 선택하세요.",
                 "When settings are unavailable, the last choices sent are shown. Choose both layouts.")));
        keypadChoices(selected,0,NaviKeyboard.KOREAN_NAMES,found,apply);
        keypadChoices(selected,1,NaviKeyboard.ENGLISH_NAMES,found,apply);
        LinearLayout row=new LinearLayout(this);
        content.addView(row,new LinearLayout.LayoutParams(-1,72));
        row.addView(apply,cell(62,0,0));
        androidShortcut(row,Kind.SETTINGS,UiText.t("순정 키보드 설정 열기"),settingsScreen("com.android.settings.KeyboardActivity"));
        tap(apply,new Runnable(){public void run(){
            if(!found||!NaviKeyboard.ready(selected[0],selected[1]))return;
            request.putExtra(NaviKeyboard.KOREAN,selected[0]).putExtra(NaviKeyboard.ENGLISH,selected[1]);
            try{sendBroadcast(request);}catch(RuntimeException e){
                fail(word("내비에 설정을 보내지 못했습니다.","Could not send keyboard settings."));return;
            }
            prefs.edit().putInt("navi_"+NaviKeyboard.KOREAN,selected[0]).putInt("navi_"+NaviKeyboard.ENGLISH,selected[1]).apply();
            android.widget.Toast.makeText(HubActivity.this,word("설정을 보냈습니다. 내비 검색 화면을 다시 여세요.",
                "Settings sent. Reopen navigation search."),android.widget.Toast.LENGTH_LONG).show();
        }});
        updateApply(apply,found,selected);
    }
    private static void updateApply(TextView apply,boolean found,int[] selected){
        boolean enabled=found&&NaviKeyboard.ready(selected[0],selected[1]);
        apply.setEnabled(enabled);
        apply.setTextColor(enabled?ON:MUT);
    }
    private void keypadChoices(final int[] selected,final int lang,String[] names,final boolean found,final TextView apply){
        content.addView(heading(this,UiText.t(lang==0?"한글 자판":"영문 자판")));
        final LinearLayout row=new LinearLayout(this);
        content.addView(row);
        for(int i=0;i<names.length;i++){
            final int value=i;
            TextView button=Look.button(this,UiText.t(names[i]));
            row.addView(button,cell(56,i==0?0:8,0));
            tap(button,new Runnable(){public void run(){
                selected[lang]=value;
                markKeyboard(row,value);
                updateApply(apply,found,selected);
            }});
            button.setEnabled(found);
            if(!found)button.setTextColor(MUT);
        }
        markKeyboard(row,selected[lang]);
    }
    private static void markKeyboard(LinearLayout row,int selected){
        for(int i=0;i<row.getChildCount();i++){
            View item=row.getChildAt(i);
            item.setSelected(i==selected);
            item.setBackgroundDrawable(i==selected?look(ACC,ICE,11):look(CARD,LINE,11));
        }
    }

    private void androidAppsPage(){
        LinearLayout upper=new LinearLayout(this),lower=new LinearLayout(this);
        content.addView(upper);
        LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(-1,-2);gap.topMargin=8;
        content.addView(lower,gap);
        androidShortcut(upper,Kind.SETTINGS,UiText.t("안드로이드 설정"),settingsScreen("com.android.settings.Settings"));
        androidShortcut(upper,Kind.APPS,UiText.t("앱 관리"),settingsScreen("com.android.settings.applications.ManageApplicationsList").setAction("android.settings.MANAGE_APPLICATIONS_SETTINGS"),new Intent("android.settings.MANAGE_APPLICATIONS_SETTINGS").setPackage("com.android.settings"));
        androidShortcut(lower,Kind.STORAGE,UiText.t("저장공간"),settingsScreen("com.android.settings.deviceinfo.Memory").setAction("android.settings.INTERNAL_STORAGE_SETTINGS"),new Intent("android.settings.INTERNAL_STORAGE_SETTINGS").setPackage("com.android.settings"));
        androidShortcut(lower,Kind.CODE,UiText.t("개발자 설정"),settingsScreen("com.android.settings.DevelopmentSettings").setAction("com.android.settings.APPLICATION_DEVELOPMENT_SETTINGS"),new Intent("com.android.settings.APPLICATION_DEVELOPMENT_SETTINGS").setPackage("com.android.settings"));
        content.addView(heading(this,word("시스템 앱","System apps")));
        int count=0;
        LinearLayout row=null;
        for(final ResolveInfo info:launchable()){
            if((info.activityInfo.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0)continue;
            if("com.android.settings".equals(info.activityInfo.packageName)||"com.hkmc.app.nmode.ui".equals(info.activityInfo.packageName)||"com.hkmc.system.app.engineering".equals(info.activityInfo.packageName))continue;
            if("com.android.providers.downloads.ui".equals(info.activityInfo.packageName)||"com.android.providers.downloads".equals(info.activityInfo.packageName))continue;
            if(count%5==0){
                row=new LinearLayout(this);
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,94);p.bottomMargin=8;
                content.addView(row,p);
            }
            count++;appTile(row,info,new Runnable(){public void run(){
                open(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name)),info.loadLabel(getPackageManager()).toString());
            }});
        }
        if(count==0)text(UiText.t("실행 가능한 기본 앱이 더 없습니다."));
        else while(row.getChildCount()<5)row.addView(new View(this),cell(1,8,0));
        text(UiText.t("설치된 기본 앱 중 외부 실행이 허용된 앱만 표시합니다."));
    }
    private void usbDebug(){
        Look.dialog(this).setTitle(UiText.t("USB 디버깅"))
            .setMessage(UsbDebugControl.status()+UiText.t("\nON: PC 연결용 USB 디버깅 모드\nOFF: 일반 USB 모드로 복귀하며 PC 연결이 끊길 수 있습니다.\n개발자 설정의 일반 USB 토글과는 별개입니다."))
            .setPositiveButton("ON",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestUsb(true);}})
            .setNegativeButton("OFF",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){requestUsb(false);}})
            .setNeutralButton(UiText.t("닫기"),null).show();
    }
    private void confirmReboot(){
        if(rebootDialog!=null)return;
        final long ticket=rebootRequest.arm();
        if(ticket<0){fail(UiText.t("이미 내비게이션 재시작을 요청했습니다."));return;}
        rebootDialog=Look.dialog(this,RED).setTitle(UiText.t("내비게이션 재시작"))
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
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing())Look.dialog(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-reboot-request").start();
    }
    private void requestUsb(final boolean on){
        if(usbBusy)return;usbBusy=true;
        new Thread(new Runnable(){public void run(){String result;
            try{result=UsbDebugControl.request(HubActivity.this,on)?UiText.t("USB 디버깅 ")+(on?"ON":"OFF")+UiText.t(" 전환 요청 완료. 실제 PC 연결은 별도로 확인하세요."):UiText.t("USB 모드 전환 요청이 거부되었습니다.");}
            catch(Exception e){result=UiText.t("USB 모드 전환 실패: ")+e.getClass().getSimpleName();}
            final String answer=result;usbBusy=false;
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing())Look.dialog(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-usb-mode").start();
    }
    private void radioPage() {
        text(UiText.t("정차 상태에서 확인하세요. 이 화면을 여는 것만으로 무선 설정은 바뀌지 않습니다."));
        status=Look.panel(this,Kind.RADIO,"");
        content.addView(status);
        LinearLayout first=new LinearLayout(this),second=new LinearLayout(this);
        content.addView(first);content.addView(second);
        add(first,UiText.t("상태 새로 확인"),new Runnable(){public void run(){inspect();}});
        add(first,UiText.t("시험 접속정보 보기"),new Runnable(){public void run(){credentials();}});
        add(second,UiText.t("시험 핫스팟 켜기"),new Runnable(){public void run(){confirm(true);}});
        add(second,UiText.t("기존 무선 설정으로 복구"),new Runnable(){public void run(){confirm(false);}});
        final TextView report=Look.note(this,"");
        report.setTypeface(android.graphics.Typeface.MONOSPACE);
        report.setVisibility(View.GONE);
        TextView detail=Look.button(this,word("상세 진단 보기","Show diagnostic report"));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,50);p.topMargin=10;
        content.addView(detail,p);content.addView(report);
        detail.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
            boolean show=report.getVisibility()!=View.VISIBLE;
            report.setVisibility(show?View.VISIBLE:View.GONE);
            ((TextView)view).setText(show?word("상세 진단 접기","Hide diagnostic report"):word("상세 진단 보기","Show diagnostic report"));
        }});
        diagnostics=report;
        inspect();
    }
    private void confirm(final boolean start) {
        Look.dialog(this).setTitle(start?UiText.t("시험 핫스팟 켜기"):UiText.t("기존 설정 복구"))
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
            runOnUiThread(new Runnable(){public void run(){if(!isFinishing()){render();Look.dialog(HubActivity.this).setMessage(UiText.t(answer)).setPositiveButton(UiText.t("확인"),null).show();}}});
        }},"vn-radio-trial").start();
    }
    private String password() {
        String p=prefs.getString("trial_password",null);
        if(p==null){p="vn"+UUID.randomUUID().toString().replace("-","").substring(0,12);if(!prefs.edit().putString("trial_password",p).commit())throw new IllegalStateException("Cannot save trial secret");}
        return p;
    }
    private void credentials() {
        String p=prefs.getString("trial_password",null);
        if(p==null || !prefs.contains("backup")){fail(UiText.t("활성 시험 백업이 없습니다. 기존 핫스팟 접속정보는 차량 설정에서 확인하세요."));return;}
        Look.dialog(this).setTitle(UiText.t("DiPlay와 iPhone에 입력"))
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
            String unknown=UiText.t("확인 불가");
            String bt=Boolean.FALSE.equals(r.get("bluetooth_adapter"))?word("미지원","Unavailable"):
                !r.containsKey("bluetooth_enabled")?unknown:Boolean.TRUE.equals(r.get("bluetooth_enabled"))?word("켜짐","On"):word("꺼짐","Off");
            Object state=r.get("wifi_state");
            String wi=Integer.valueOf(WifiManager.WIFI_STATE_ENABLED).equals(state)?word("켜짐","On"):
                Integer.valueOf(WifiManager.WIFI_STATE_DISABLED).equals(state)?word("꺼짐","Off"):unknown;
            status.setText("Wi-Fi  "+wi+"      ·      "+UiText.t("블루투스")+"  "+bt+"      ·      "+
                (prefs.contains("backup")?word("복구 대기","Restore pending"):word("백업 없음","No backup")));
            String result=json(r);diagnostics.setText(result.replace(",\"",",\n\""));Log.i(TAG,"inspection "+result);
            File folder=getExternalFilesDir(null);if(folder==null)folder=getFilesDir();folder.mkdirs();
            FileOutputStream file=new FileOutputStream(new File(folder,"report.json"));try{file.write(result.getBytes("UTF-8"));}finally{file.close();}
        }catch(Exception e){diagnostics.setText("");status.setText(UiText.t("상태 확인 실패: ")+e.getClass().getSimpleName());}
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
