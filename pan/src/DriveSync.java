package com.veloster.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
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
    /** A winding or drag nickname waits for its claim. */
    static synchronized boolean claiming(Context c){attach(c);return prefs.contains("drive.want")||prefs.contains("drag.want");}
    /** Only WebSession's trusted phone can reach this call. No credential, VIN or GPS is returned. */
    static synchronized String command(Context c,String cmd){
        attach(c);
        boolean racing=cmd.startsWith("drag");
        String prefix=racing?"drag":"drive",want=prefix+".want",share=prefix+".share";
        if(cmd.equals(prefix+"off")){
            prefs.edit().remove(want).putBoolean(share,false).apply();
            if(racing)drag.received(null,null);else board.clearBoards();
            status(racing,"");
            return "OK";
        }
        if(cmd.startsWith(prefix+"join ")){
            String nick=cmd.substring(prefix.length()+5).trim().replaceAll(" +"," ");
            if(!nick.matches("[가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9_ -]{2,16}"))return "BAD";
            if(prefs.contains(racing?"drive.want":"drag.want")||prefs.contains("want"))return "BUSY";   // "want": the circuit's claim (LapBoard)
            boolean owned=prefs.contains("token")&&nick.equals(prefs.getString("nick",""));
            prefs.edit().putBoolean(share,owned).putString(want,owned?null:nick).apply();
            status(racing,"");
            return owned?"OK":"WAIT";
        }
        if(racing?!cmd.equals("draginfo"):!cmd.startsWith("driveinfo "))return "BAD";
        String id=racing?"drag":cmd.substring(10);
        if(!racing&&DriveBoard.size(id)==0)return "BAD";
        try{
            boolean shared=prefs.getBoolean(share,false);
            DriveBoard.Board cached=racing?drag.board():board.board(id);
            if(racing)drag.request(true);
            else if(shared&&board.requested()==null)board.request(id);
            String problem=racing?dragError:error;
            JSONObject info=new JSONObject().put("nick",prefs.getString("nick","")).put("shared",shared)
                .put("status",!problem.isEmpty()?problem:prefs.contains(want)?"WAIT":shared?"OK":"NONE");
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
            if(current)edit.remove(want).putBoolean(racing?"drag.share":"drive.share",true);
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
    /** One snapshot per internet probe. Never hold a UI lock during I/O. */
    static void run(Context c,ReleaseHttp http,ReleaseFile.Stop stop){
        if(c==null)return;
        boolean racing=false;
        try{
            attach(c);
            racing=prefs.contains("drag.want");
            String want=prefs.getString(racing?"drag.want":"drive.want",null);
            if(want!=null&&!claim(c,want,racing,http,stop))return;
            boolean shareDrag=prefs.getBoolean("drag.share",false);
            String road=board.requested();
            if(want==null)racing=drag.requested()||(shareDrag&&drag.pending()&&road==null);
            String id=racing?"drag":road;
            boolean shared=racing?shareDrag:prefs.getBoolean("drive.share",false);
            String token=shared?prefs.getString("token",null):null;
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
            String[] reply=http.laps(req.toString(),stop);
            if(!"200".equals(reply[0])){status(racing,"403".equals(reply[0])?"OWNED":"OFFLINE");return;}
            DriveBoard.Board result=decode(id,reply[1]);
            synchronized(DriveSync.class){
                if(token!=null&&!prefs.getBoolean(racing?"drag.share":"drive.share",false))return;
                if(racing)drag.received(result,sent);else board.received(id,result,sent);
                status(racing,"");
            }
        }catch(Exception unavailable){status(racing,"OFFLINE");}
    }
}
