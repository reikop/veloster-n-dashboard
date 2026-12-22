package com.veloster.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import com.veloster.vehicle.LapBoard;

/** The circuit rankings' link to reikop.io: the preferences behind LapBoard and its sync after each internet probe. */
final class LapSync {
    private LapSync(){}
    private static boolean attached;
    static synchronized void attach(Context c){
        if(attached)return;
        final SharedPreferences p=c.getApplicationContext().getSharedPreferences(LapBoard.PREFS,Context.MODE_PRIVATE);
        LapBoard.LIVE.attach(new LapBoard.Store(){
            public String get(String k){return p.getString(k,null);}
            public void put(String k,String v){if(v==null)p.edit().remove(k).commit();else p.edit().putString(k,v).commit();}
        });
        com.veloster.vehicle.LapLog.attach(new com.veloster.vehicle.LapLog.Sink(){
            public void add(final String line,final String name,final String trace){
                WRITER.execute(new Runnable(){public void run(){append(line);keep(name,trace);}});
            }
        });
        attached=true;
    }

    /** 서킷 순위 from WebSession's trusted phone: lapinfo, lapjoin (nickname), lapoff. No VIN or token is returned. */
    static String command(Context c,String cmd){
        attach(c);
        LapBoard b=LapBoard.LIVE;
        if(cmd.startsWith("lapinfo ")){
            String id=cmd.substring(8);
            for(String known:com.veloster.vehicle.Circuits.ids())
                if(known.equals(id))return b.info(id,com.veloster.vehicle.CircuitSession.layout(id));
            return "BAD";
        }
        if(cmd.equals("lapoff")){DriveSync.stopSharing(c);return "OK";}   // one consent: every ranking stops
        if(cmd.startsWith("lapjoin ")){
            if(DriveSync.claiming(c))return "BUSY";   // one nickname claim at a time
            return b.want(cmd.substring(8));
        }
        return "BAD";
    }

    // ---- 기록: every lap in vndashboard/laps.csv on the storage (kept after 삭제, readable over USB) ------------
    private static final java.util.concurrent.ExecutorService WRITER=java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final long ROTATE=2L<<20;
    static java.io.File file(){return new java.io.File(new java.io.File(android.os.Environment.getExternalStorageDirectory(),"vndashboard"),"laps.csv");}
    private static void append(String line){
        try{
            java.io.File f=file(),dir=f.getParentFile();
            if(!dir.isDirectory()&&!dir.mkdirs())return;
            if(f.length()>ROTATE){java.io.File old=new java.io.File(dir,"laps-old.csv");old.delete();f.renameTo(old);}
            boolean fresh=!f.isFile();
            java.io.FileOutputStream out=new java.io.FileOutputStream(f,true);
            try{out.write(((fresh?com.veloster.vehicle.LapLog.HEADER+"\n":"")+line+"\n").getBytes("UTF-8"));}finally{out.close();}
        }catch(java.io.IOException e){android.util.Log.w("N-PAN","laps.csv not written: "+e.getClass().getSimpleName());}
    }
    static final int TRACES_KEPT=300;
    static java.io.File traces(){return new java.io.File(file().getParentFile(),"laps");}
    /** One lap's trace as its own file; the oldest go beyond TRACES_KEPT. */
    private static void keep(String name,String trace){
        if(trace==null||!name.matches("[0-9]+-[a-z_]+-L[0-9]+"))return;
        try{
            java.io.File dir=traces();
            if(!dir.isDirectory()&&!dir.mkdirs())return;
            java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(dir,name+".txt"));
            try{out.write(trace.getBytes("UTF-8"));}finally{out.close();}
            String[] all=dir.list();
            if(all!=null&&all.length>TRACES_KEPT){
                java.util.Arrays.sort(all,new java.util.Comparator<String>(){public int compare(String a,String b){return Long.compare(stamp(a),stamp(b));}});
                for(int i=0;i<all.length-TRACES_KEPT;i++)new java.io.File(dir,all[i]).delete();
            }
        }catch(java.io.IOException e){android.util.Log.w("N-PAN","lap trace not written: "+e.getClass().getSimpleName());}
    }
    private static long stamp(String name){try{return Long.parseLong(name.substring(0,name.indexOf('-')));}catch(RuntimeException e){return 0;}}
    /** A kept trace by name, or "" when it is gone. */
    static String trace(String name){
        if(name==null||!name.matches("[0-9]+-[a-z_]+-L[0-9]+"))return "";
        java.io.File f=new java.io.File(traces(),name+".txt");
        if(!f.isFile()||f.length()>2000000)return "";
        try{
            java.io.FileInputStream in=new java.io.FileInputStream(f);
            try{
                byte[] b=new byte[(int)f.length()];
                int n=0;for(int r;n<b.length&&(r=in.read(b,n,b.length-n))>0;)n+=r;
                return new String(b,0,n,"UTF-8");
            }finally{in.close();}
        }catch(java.io.IOException e){return "";}
    }
    /** The newest laps (whole lines, at most about 60 KB) with the header, for N Drive's 기록 view. */
    static String recent(){
        java.io.File f=file();
        if(!f.isFile())return com.veloster.vehicle.LapLog.HEADER+"\n";
        try{
            java.io.RandomAccessFile r=new java.io.RandomAccessFile(f,"r");
            try{
                long size=r.length(),from=Math.max(0,size-60000);
                byte[] b=new byte[(int)(size-from)];
                r.seek(from);r.readFully(b);
                String text=new String(b,"UTF-8");
                int cut=text.indexOf('\n');
                text=cut<0?"":text.substring(cut+1);   // a partial first line, or the file's own header
                return com.veloster.vehicle.LapLog.HEADER+"\n"+text;
            }finally{r.close();}
        }catch(java.io.IOException e){return com.veloster.vehicle.LapLog.HEADER+"\n";}
    }
    private static LapBoard.Net network(final ReleaseHttp http,final ReleaseFile.Stop stop){
        return new LapBoard.Net(){
            public String[] post(String json)throws Exception{return http.laps(null,json,null,stop);}
            public String[] get(String query,String token)throws Exception{return http.laps(query,null,token,stop);}
        };
    }
    static void read(Context c,ReleaseHttp http,ReleaseFile.Stop stop,long now){
        if(!LapBoard.LIVE.due(now))return;
        attach(c);
        LapBoard.LIVE.fetch(network(http,stop),now);
    }
    /** On the internet worker: never throws, failures only wait for the next probe. */
    static void run(Context c,final ReleaseHttp http,final ReleaseFile.Stop stop){
        if(c==null)return;
        try{
            attach(c);
            String vin=LapBoard.WAIT.equals(LapBoard.LIVE.status())?VehicleIdentity.vin(c):null;
            LapBoard.LIVE.sync(network(http,stop),vin,android.os.SystemClock.elapsedRealtime());
            android.util.Log.i("N-PAN","laps="+LapBoard.LIVE.status());
        }catch(RuntimeException e){android.util.Log.w("N-PAN","laps=ERROR "+e.getClass().getSimpleName());}
    }
}
