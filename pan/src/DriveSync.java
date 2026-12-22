package com.veloster.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import com.veloster.vehicle.LapBoard;
import com.veloster.vehicle.DriveBoard;
import com.veloster.vehicle.DragBoard;
import org.json.JSONArray;
import org.json.JSONObject;

/** Reuses the circuit nickname and ownership token. Road and drag publication each require consent. */
final class DriveSync {
    private static final DriveBoard board=DriveBoard.LIVE;
    private static SharedPreferences prefs;
    private static final DragBoard drag=DragBoard.LIVE;
    private static volatile String error="",dragError="";
    private static void status(boolean racing,String value){
        if(racing)dragError=value;else error=value;
    }
    static synchronized void attach(Context context){
        if(prefs!=null)return;
        prefs=context.getApplicationContext().getSharedPreferences("circuit_ranking",Context.MODE_PRIVATE);
        DriveBoard.Store store=new DriveBoard.Store(){
            public String read(String k){return prefs.getString(k,null);}
            public void write(String k,String v){prefs.edit().putString(k,v).apply();}
        };
        board.attach(store);drag.attach(store);
        // One consent for every ranking from 1.20.2 on; a consent for one ranking alone is not widened.
        SharedPreferences.Editor old=prefs.edit();
        for(String k:LapBoard.OLD_SHARES)old.remove(k);
        old.apply();
    }
    private static boolean shared(){return "1".equals(prefs.getString(LapBoard.SHARE,null));}
    private static boolean claimPending(){for(String w:LapBoard.WANTS)if(prefs.contains(w))return true;return false;}
    /** 공유 중지 from any of the three rankings: every board stops, pending nicknames are dropped. */
    static synchronized void stopSharing(Context c){
        attach(c);
        SharedPreferences.Editor e=prefs.edit().remove(LapBoard.SHARE);
        for(String w:LapBoard.WANTS)e.remove(w);
        e.apply();
        drag.stoppedSharing();board.clearBoards();status(true,"");status(false,"");
        LapSync.attach(c);LapBoard.LIVE.off();
    }
    /** Keep every split paired with the precise run in which it was set. */
    private static int[] dragSnapshot(JSONObject into)throws Exception{
        synchronized(drag){
            JSONArray runs=new JSONArray();
            for(String row:drag.runs())runs.put(row==null?"":row);
            into.put("runs",runs);
            return drag.local();
        }
    }
    /** A nickname from any ranking waits for its claim. */
    static synchronized boolean claiming(Context c){attach(c);return claimPending();}
    /** Only WebSession's trusted phone can reach this call. No credential, VIN or GPS is returned. */
    static synchronized String command(Context c,String cmd){
        attach(c);
        boolean racing=cmd.startsWith("drag");
        String prefix=racing?"drag":"drive",want=prefix+".want";
        if(cmd.equals(prefix+"off")){stopSharing(c);return "OK";}
        if(cmd.startsWith(prefix+"join ")){
            String nick=cmd.substring(prefix.length()+5).trim().replaceAll(" +"," ");
            if(!nick.matches("[가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9_ -]{2,16}"))return "BAD";
            if(claimPending())return "BUSY";
            boolean owned=prefs.contains("token")&&nick.equals(prefs.getString("nick",""));
            SharedPreferences.Editor e=prefs.edit();
            if(owned)e.putString(LapBoard.SHARE,"1").remove(want);else e.putString(want,nick);
            e.apply();
            status(racing,"");
            return owned?"OK":"WAIT";
        }
        if(racing?!cmd.equals("draginfo"):!cmd.startsWith("driveinfo "))return "BAD";
        String id=racing?"drag":cmd.substring(10);
        if(!racing&&DriveBoard.size(id)==0)return "BAD";
        try{
            boolean shared=shared();
            DriveBoard.Board cached=racing?drag.board():board.board(id);
            // N Drive already fetches its own public board. Do not open a dashboard panel from the phone.
            if(!racing&&shared&&board.requested()==null)board.request(id);
            String problem=racing?dragError:error;
            JSONObject info=new JSONObject().put("nick",prefs.getString("nick","")).put("shared",shared)
                .put("status",!problem.isEmpty()?problem:claimPending()?"WAIT":shared?"OK":"NONE");
            JSONArray local=new JSONArray(),ranks=new JSONArray();
            for(int n:racing?dragSnapshot(info):board.local(id))local.put(n);
            if(shared&&cached!=null)for(int n:cached.mine)ranks.put(n);
            return info.put(racing?"best":"counts",local).put("ranks",ranks).toString();
        }catch(Exception ignored){return "OFFLINE";}
    }
    private static boolean claim(Context c,String name,boolean racing,ReleaseHttp http,ReleaseFile.Stop stop)throws Exception{
        String want=racing?"drag.want":"drive.want";
        String vin=VehicleIdentity.vin(c);
        if(vin==null){status(racing,"NO_VIN");return false;}
        JSONObject req=new JSONObject().put("op","claim").put("nick",name).put("vin",vin)
            .put("token",prefs.getString("token",null));
        String[] result=http.laps(req.toString(),stop);
        synchronized(DriveSync.class){
            if(!"200".equals(result[0])){
                if(name.equals(prefs.getString(want,null))){
                    String problem="409".equals(result[0])?"TAKEN":"403".equals(result[0])?"OWNED":"OFFLINE";
                    status(racing,problem);
                    if(!"OFFLINE".equals(problem))prefs.edit().remove(want).apply();
                }
                return false;
            }
            JSONObject reply=new JSONObject(result[1]);
            String token=reply.optString("token",prefs.getString("token",""));
            if(!token.matches("[0-9a-f]{64}")||!name.equals(reply.getString("nick")))return false;
            // Keep ownership even if the driver turned sharing off during the request.
            SharedPreferences.Editor edit=prefs.edit().putString("token",token).putString("nick",name);
            boolean current=name.equals(prefs.getString(want,null));
            if(current)edit.remove(want).putString(LapBoard.SHARE,"1");
            edit.apply();status(racing,"");
            return current;
        }
    }
    private static DriveBoard.Board decode(String id,String json)throws Exception{
        JSONObject reply=new JSONObject(json);
        JSONArray lists=reply.getJSONArray("lists"),mine=reply.optJSONArray("me");
        boolean racing="drag".equals(id);
        int n=racing?DragBoard.SIZE:DriveBoard.size(id);
        if(!id.equals(reply.getString(racing?"event":"road"))||lists.length()!=n)throw new IllegalArgumentException();
        DriveBoard.Board result=new DriveBoard.Board(n);
        for(int i=0;i<n;i++){
            JSONArray list=lists.getJSONArray(i);
            int size=Math.min(20,list.length());
            result.names[i]=new String[size];result.values[i]=new int[size];result.ranks[i]=new int[size];
            if(racing)result.runs[i]=new String[size];
            for(int j=0;j<size;j++){
                JSONObject row=list.getJSONObject(j);
                if(racing&&row.has("run")&&!row.isNull("run"))result.runs[i][j]=row.getString("run");
                result.names[i][j]=row.getString("nick");result.values[i][j]=row.getInt(racing?"value":"count");result.ranks[i][j]=row.getInt("rank");
            }
            if(mine!=null)result.mine[i]=mine.getInt(i);
        }
        return result;
    }
    /** Reading standings never publishes a run or starts a claim. Public reads carry no credentials. */
    static void readDrag(Context c,ReleaseHttp http,ReleaseFile.Stop stop,long now){
        if(!drag.due(now))return;
        try{
            attach(c);
            String token=shared()?prefs.getString("token",null):null;
            String[] reply=null;
            if(token!=null){
                // Ask only for the signed-in car's place, without bests or run details.
                reply=http.laps(new JSONObject().put("op","drag").put("token",token).toString(),stop);
                if("403".equals(reply[0]))token=null;
            }
            if(token==null)reply=http.laps("?drag=1",null,null,stop);
            if(!"200".equals(reply[0])){drag.failed(now);return;}
            DriveBoard.Board result=decode("drag",reply[1]);
            synchronized(DriveSync.class){
                if(token!=null&&(!shared()||!token.equals(prefs.getString("token",null))))return;
                drag.received(result,null);
            }
        }catch(Exception unavailable){drag.failed(now);}
    }
    /** One snapshot per internet probe. Never hold a UI lock during I/O. */
    static void run(Context c,ReleaseHttp http,ReleaseFile.Stop stop){
        if(c==null)return;
        boolean racing=false;
        try{
            attach(c);
            racing=prefs.contains("drag.want");
            String want=prefs.getString(racing?"drag.want":"drive.want",null);
            if(want!=null&&!claim(c,want,racing,http,stop))return;
            String road=board.requested();
            String token=shared()?prefs.getString("token",null):null;
            if(want==null)racing=token!=null&&drag.pending()&&road==null;
            if(racing&&token==null)return;
            String id=racing?"drag":road;
            if(id==null&&token!=null)id=board.pending();
            if(id==null)return;
            JSONObject req=new JSONObject().put("op",racing?"drag":"drive");
            if(!racing)req.put("road",id);
            int[] sent=null;
            if(token!=null){
                req.put("token",token);
                if(!racing||drag.pending()){
                    sent=racing?dragSnapshot(req):board.local(id);
                    JSONArray values=new JSONArray();
                    for(int n:sent)values.put(n);
                    req.put(racing?"best":"counts",values);
                }
            }
            if(token!=null&&(!shared()||!token.equals(prefs.getString("token",null))))return;
            String[] reply=http.laps(req.toString(),stop);
            if(!"200".equals(reply[0])){status(racing,"403".equals(reply[0])?"OWNED":"OFFLINE");return;}
            DriveBoard.Board result=decode(id,reply[1]);
            synchronized(DriveSync.class){
                if(token!=null&&!shared())return;
                if(racing)drag.received(result,sent);else board.received(id,result,sent);
                status(racing,"");
            }
        }catch(Exception unavailable){status(racing,"OFFLINE");}
    }
}
