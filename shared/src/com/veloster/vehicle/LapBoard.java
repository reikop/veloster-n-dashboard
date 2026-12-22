package com.veloster.vehicle;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Circuit rankings on reikop.io (webapp/search/laps.php). Keeps the nickname this car claimed, the token the server
 * gave for it, and the personal bests not yet sent; sync() runs on the phone-internet worker. The VIN is read only
 * for a claim and goes only to the server, which keeps a keyed hash of it. The winding and drag rankings (DriveSync)
 * share the nickname, the token and one consent (SHARE): 랭킹 참여 in any of the three publishes all three, and
 * 공유 중지 stops all three. Laps go out only while it holds. No Android: host-tested.
 */
public final class LapBoard {
    /** Preferences (one file, so the settings backup keeps the token across a reinstall). */
    public interface Store {String get(String key);void put(String key,String value);}
    /** The server: status and body. */
    public interface Net {
        String[] post(String json)throws Exception;
        String[] get(String query,String token)throws Exception;
    }
    public static final LapBoard LIVE=new LapBoard();
    public static final String PREFS="circuit_ranking";
    /** The one consent for the circuit, winding and drag rankings ("1" while given). Before 1.20.2 each ranking had its
     *  own key (OLD_SHARES); those covered one ranking each, so they are dropped rather than widened to all three. */
    public static final String SHARE="rank.share";
    public static final String[] OLD_SHARES={"drive.share","drag.share","lap.share"},WANTS={"want","drive.want","drag.want"};
    /** Status words for the screens and N Drive. */
    public static final String OK="OK",WAIT="WAIT",TAKEN="TAKEN",OWNED="OWNED",NO_VIN="NO_VIN",OFFLINE="OFFLINE",NONE="NONE";
    private static final long BOARD_MS=120000;

    private Store store=new Store(){
        private final Map<String,String> m=new HashMap<String,String>();
        public String get(String k){return m.get(k);}
        public void put(String k,String v){if(v==null)m.remove(k);else m.put(k,v);}
    };
    private String status="";
    private final Map<String,String> boards=new HashMap<String,String>();
    private final Map<String,Long> boardAt=new HashMap<String,Long>();
    private String viewing;
    private final RankingRefresh refresh=new RankingRefresh();
    private String parsed;
    private Table cached;

    public synchronized void attach(Store s){store=s;}

    /** 2-16 characters: Hangul, letters, digits, single spaces, _ and - (the server's rule). */
    public static String clean(String s){
        if(s==null)return null;
        for(int i=0;i<s.length();i++)if(s.charAt(i)<0x20||s.charAt(i)==0x7f)return null;
        s=s.trim().replaceAll(" +"," ");
        int n=s.codePointCount(0,s.length());
        return n>=2&&n<=16&&s.matches("[\uAC00-\uD7A3\u3131-\u318EA-Za-z0-9_\\- ]+")?s:null;
    }

    // ---- what the driver sees ---------------------------------------------------------------------------------
    public synchronized String nick(){String n=store.get("nick");return n==null?"":n;}
    /** The driver agreed to publish this car's circuit bests (and has not stopped). */
    public synchronized boolean shared(){return "1".equals(store.get(SHARE));}
    /** NONE until the driver joins, WAIT while a nickname (from any ranking) waits for the phone's internet, else the
     *  last answer. */
    public synchronized String status(){
        for(String w:WANTS)if(store.get(w)!=null)return WAIT;
        if(!status.isEmpty())return status;
        return shared()&&store.get("token")!=null?OK:NONE;
    }
    /** N Drive joins the circuit rankings with a nickname (or renames): kept until the next sync claims it. Joining
     *  under the nickname this car already holds needs no claim. Returns the status, or "BAD" for a bad name. */
    public synchronized String want(String name){
        String n=clean(name);
        if(n==null)return "BAD";
        if(n.equals(nick())&&store.get("token")!=null){store.put("want",null);store.put(SHARE,"1");status="";return OK;}
        store.put("want",n);status="";
        return WAIT;
    }
    /** 공유 중지 (from any ranking): nothing more is sent to any board. What the server already shows stays. */
    public synchronized void off(){
        for(String w:WANTS)store.put(w,null);
        store.put(SHARE,null);status="";
        boards.clear();boardAt.clear();parsed=null;cached=null;
        if(viewing!=null)refresh.request();
    }
    /** For N Drive's ranking dialog: the nickname, consent, status, the layout the board is asked with and this car's
     *  bests on the track (lap, then each sector; -1 where none), as JSON. */
    public synchronized String info(String track,String layout){
        StringBuilder b=new StringBuilder("{\"nick\":\"").append(esc(nick())).append("\",\"shared\":").append(shared())
            .append(",\"status\":\"").append(status()).append("\",\"layout\":\"").append(layout).append("\",\"best\":[");
        String lap=store.get("lap."+track);
        b.append(lap==null?"-1":lap);
        int n=layout.indexOf(':')<0?0:layout.substring(layout.indexOf(':')+1).split(",").length+1;
        String[] sec=split(store.get("sec."+track+"."+layout),n);
        for(String v:sec)b.append(',').append(v==null?"-1":v);
        return b.append("]}").toString();
    }
    /** The circuit screen shows this track: the next sync fetches its board. */
    public synchronized void viewing(String track){
        if(track==null||track.startsWith("my")){viewing=null;return;}
        if(!track.equals(viewing)){viewing=track;refresh.request();}
    }
    public synchronized boolean due(long now){
        if(viewing==null||!refresh.due(now))return false;
        Long at=boardAt.get(viewing);
        return at==null||now-at>=BOARD_MS;
    }
    public synchronized void failed(long now){if(viewing!=null)refresh.failed(now);}
    synchronized String message(){return refresh.message();}
    /** Only parse a new response once, outside the per-frame rendering loop. */
    synchronized Table standings(String track){
        String json=boards.get(track);
        if(parsed!=json){cached=table(json);parsed=json;}
        return cached;
    }
    /** The last board of a track as the server sent it (JSON), or null. */
    public synchronized String board(String track){return boards.get(track);}

    // ---- laps -------------------------------------------------------------------------------------------------
    /** A finished lap on a track with the given sector layout (e.g. "ac1:34120,68100"); a sector < 0 is missing. */
    public synchronized void lap(String track,String layout,long ms,long[] sectors){
        if(track==null)return;
        if(ms>=20000&&ms<=1200000&&better(ms,store.get("lap."+track)))store.put("lap."+track,Long.toString(ms));
        if(layout==null||sectors==null)return;
        String key="sec."+track+"."+layout;
        String[] old=split(store.get(key),sectors.length);
        StringBuilder b=new StringBuilder();
        boolean changed=false;
        for(int i=0;i<sectors.length;i++){
            String v=old[i];
            if(sectors[i]>=2000&&sectors[i]<=600000&&better(sectors[i],v)){v=Long.toString(sectors[i]);changed=true;}
            b.append(i>0?",":"").append(v==null?"-":v);
        }
        if(changed){store.put(key,b.toString());String list=store.get("layouts."+track);
            if(list==null||!(" "+list+" ").contains(" "+layout+" "))store.put("layouts."+track,list==null?layout:list+" "+layout);}
    }
    private static boolean better(long ms,String old){
        try{return old==null||ms<Long.parseLong(old);}catch(NumberFormatException e){return true;}
    }
    private static String[] split(String s,int n){
        String[] out=new String[n];
        if(s==null)return out;
        String[] p=s.split(",");
        for(int i=0;i<n&&i<p.length;i++)out[i]=p[i].equals("-")?null:p[i];
        return out;
    }

    // ---- the server -------------------------------------------------------------------------------------------
    /** Claims a wanted nickname, sends bests that improved, fetches the viewed track's board. vin may be null. */
    public void sync(Net net,String vin,long now){
        publish(net,vin,now);
        fetch(net,now);
    }
    private void publish(Net net,String vin,long now){
        String want,token;
        synchronized(this){want=store.get("want");token=store.get("token");}
        if(want!=null){
            if(vin==null){synchronized(this){if(want.equals(store.get("want"))){status=NO_VIN;store.put("want",null);}}return;}
            String[] r;
            try{r=net.post("{\"op\":\"claim\",\"vin\":\""+vin+"\",\"nick\":\""+esc(want)+"\""+(token==null?"":",\"token\":\""+token+"\"")+"}");}
            catch(Exception e){synchronized(this){if(want.equals(store.get("want")))status=OFFLINE;}return;}
            synchronized(this){
                // A late claim may preserve ownership but cannot restore withdrawn consent.
                boolean current=want.equals(store.get("want"));
                if(r[0].equals("200")){
                    String nick=text(r[1],"nick"),t=text(r[1],"token");
                    if(nick!=null)store.put("nick",nick);
                    if(t!=null&&t.matches("[0-9a-f]{64}"))store.put("token",t);
                    if(!current)return;
                    store.put("want",null);store.put(SHARE,"1");status=OK;
                }else if(!current)return;
                else if(r[0].equals("409")){store.put("want",null);status=TAKEN;}
                else if(r[0].equals("403")){store.put("want",null);status=OWNED;}
                else if(r[0].equals("400")){store.put("want",null);status=NO_VIN;}
                else{status=OFFLINE;return;}
                token=store.get("token");
            }
        }
        if(token==null||!shared())return;
        for(int i=0;i<Circuits.builtIn();i++){
            String track=Circuits.id(i);
            String body;
            synchronized(this){
                if(!shared()||!token.equals(store.get("token")))return;
                body=pending(track,token);
            }
            if(body==null)continue;
            String[] r;
            try{r=net.post(body);}catch(Exception e){synchronized(this){if(shared())status=OFFLINE;}return;}
            synchronized(this){
                if(!shared()||!token.equals(store.get("token")))return;
                if(r[0].equals("200")){sent(track);boards.put(track,r[1]);boardAt.put(track,now);status=OK;}
                else if(r[0].equals("403")){store.put("token",null);status=OWNED;return;}
                else{status=OFFLINE;return;}
            }
        }
    }
    /** A panel can read a public board even when registration or publication failed. */
    public void fetch(Net net,long now){
        String track,layout,token;
        synchronized(this){
            if(!due(now))return;
            track=viewing;
            token=shared()?store.get("token"):null;
            layout=token==null?null:lastLayout(track);
            if(layout==null)layout=CircuitSession.layout(track);
        }
        String query="?track="+track+"&layout="+layout;
        try{
            String[] r=net.get(query,token);
            if(token!=null&&"403".equals(r[0])){token=null;r=net.get(query,null);}
            synchronized(this){
                if(!track.equals(viewing)||token!=null&&(!shared()||!token.equals(store.get("token"))))return;
                if(!"200".equals(r[0])||!track.equals(text(r[1],"track"))){failed(now);return;}
                Table result=table(r[1]);
                if(result==null){failed(now);return;}
                boards.put(track,r[1]);boardAt.put(track,now);refresh.reset();
                parsed=r[1];cached=result;
            }
        }catch(Exception e){synchronized(this){if(track.equals(viewing))failed(now);}}
    }
    /** The newest layout this car timed on the track. */
    private String lastLayout(String track){
        String list=store.get("layouts."+track);
        if(list==null)return null;
        String[] p=list.split(" ");
        return p[p.length-1];
    }
    /** The bests of one track not sent yet, as one request; null when nothing is new. Only the newest layout. */
    private String pending(String track,String token){
        String lap=store.get("lap."+track),lapSent=store.get("sent.lap."+track);
        boolean newLap=lap!=null&&!lap.equals(lapSent);
        String layout=lastLayout(track),sec=layout==null?null:store.get("sec."+track+"."+layout);
        boolean newSec=sec!=null&&!sec.equals(store.get("sent.sec."+track+"."+layout));
        if(!newLap&&!newSec)return null;
        StringBuilder b=new StringBuilder("{\"op\":\"lap\",\"token\":\"").append(token).append("\",\"track\":\"").append(track).append('"');
        if(lap!=null)b.append(",\"lap\":").append(lap);
        if(sec!=null){
            b.append(",\"layout\":\"").append(layout).append("\",\"sectors\":[");
            String[] s=sec.split(",");
            for(int i=0;i<s.length;i++)b.append(i>0?",":"").append(s[i].equals("-")?"null":s[i]);
            b.append(']');
        }
        return b.append('}').toString();
    }
    private void sent(String track){
        String lap=store.get("lap."+track);
        if(lap!=null)store.put("sent.lap."+track,lap);
        String layout=lastLayout(track);
        if(layout!=null)store.put("sent.sec."+track+"."+layout,store.get("sec."+track+"."+layout));
    }

    // ---- small JSON helpers (the boards stay as the server's text; the screen needs a few numbers) -------------
    static String esc(String s){
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()){if(c=='"'||c=='\\')b.append('\\');b.append(c);}
        return b.toString();
    }
    static String text(String json,String key){
        Matcher m=Pattern.compile("\""+key+"\":\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find()?m.group(1).replaceAll("\\\\(.)","$1"):null;
    }
    /** The ranking panel opened on this track: the next sync fetches its board again. */
    public synchronized void refresh(String track){boardAt.remove(track);viewing=null;viewing(track);}

    /** A board for the ranking panel. Tab 0 is the lap, tab n the sector Sn of the layout the board was asked with.
     *  Ranks share a place on equal times. myRank is 0 and myMs -1 where this car has no time (or no token was sent). */
    public static final class Table {
        public String[][] names;public long[][] ms;public int[][] ranks;public int[] myRank;public long[] myMs;
        public int tabs(){return names.length;}
    }
    /** The server's board JSON as a Table, or null when it is not one. */
    public static Table table(String board){
        if(board==null)return null;
        String laps=value(board,0,"laps",'['),sectors=value(board,0,"sectors",'[');
        if(laps==null||sectors==null)return null;
        java.util.List<String> lists=new java.util.ArrayList<String>();
        lists.add(laps);
        for(int i=1;i<sectors.length()-1;i++){   // each inner list; between them only commas
            if(sectors.charAt(i)!='[')continue;
            int close=match(sectors,i);
            if(close<0)return null;
            lists.add(sectors.substring(i,close+1));i=close;
        }
        Table t=new Table();int n=lists.size();
        t.names=new String[n][];t.ms=new long[n][];t.ranks=new int[n][];t.myRank=new int[n];t.myMs=new long[n];
        Pattern row=Pattern.compile("\\{\"nick\":\"((?:[^\"\\\\]|\\\\.)*)\",\"ms\":(\\d+)");
        for(int i=0;i<n;i++){
            java.util.List<String> who=new java.util.ArrayList<String>();java.util.List<Long> time=new java.util.ArrayList<Long>();
            Matcher m=row.matcher(lists.get(i));
            while(m.find()){who.add(unicode(m.group(1)));time.add(Long.parseLong(m.group(2)));}
            t.names[i]=who.toArray(new String[0]);t.ms[i]=new long[who.size()];t.ranks[i]=new int[who.size()];
            for(int j=0;j<who.size();j++){
                t.ms[i][j]=time.get(j);
                t.ranks[i][j]=j>0&&t.ms[i][j]==t.ms[i][j-1]?t.ranks[i][j-1]:j+1;
            }
            t.myMs[i]=-1;
        }
        String me=value(board,0,"me",'{');
        if(me!=null){
            Pattern mine=Pattern.compile("\\{\"ms\":(\\d+),\"rank\":(\\d+)\\}");
            String lap=value(me,0,"lap",'{');
            Matcher m=lap==null?null:mine.matcher(lap);
            if(m!=null&&m.find()){t.myMs[0]=Long.parseLong(m.group(1));t.myRank[0]=Integer.parseInt(m.group(2));}
            String mySectors=value(me,0,"sectors",'[');
            if(mySectors!=null){
                String[] items=mySectors.substring(1,mySectors.length()-1).split(",(?=\\{|null)");
                for(int i=0;i<items.length&&i+1<n;i++){
                    m=mine.matcher(items[i]);
                    if(m.find()){t.myMs[i+1]=Long.parseLong(m.group(1));t.myRank[i+1]=Integer.parseInt(m.group(2));}
                }
            }
        }
        return t;
    }
    /** The array or object after "key": at the top level of json from index at, brackets included; null if absent. */
    private static String value(String json,int at,String key,char open){
        int depth=0;boolean quoted=false;
        for(int i=at;i<json.length();i++){
            char c=json.charAt(i);
            if(quoted){if(c=='\\')i++;else if(c=='"')quoted=false;continue;}
            if(c=='"'){
                if(depth==1&&json.startsWith("\""+key+"\":"+open,i)){
                    int start=i+key.length()+3,end=match(json,start);
                    return end<0?null:json.substring(start,end+1);
                }
                quoted=true;
            }
            else if(c=='{'||c=='[')depth++;
            else if(c=='}'||c==']')depth--;
        }
        return null;
    }
    /** The index of the bracket closing the one at open, skipping strings; -1 if unbalanced. */
    private static int match(String json,int open){
        int depth=0;boolean quoted=false;
        for(int i=open;i<json.length();i++){
            char c=json.charAt(i);
            if(quoted){if(c=='\\')i++;else if(c=='"')quoted=false;continue;}
            if(c=='"')quoted=true;
            else if(c=='{'||c=='[')depth++;
            else if(c=='}'||c==']'){if(--depth==0)return i;}
        }
        return -1;
    }
    /** From a board: the first place {nick, ms} and this car's {rank, ms}; null where missing. */
    public static String[] summary(String board){
        if(board==null)return null;
        Matcher top=Pattern.compile("\"laps\":\\[\\{\"nick\":\"((?:[^\"\\\\]|\\\\.)*)\",\"ms\":(\\d+)").matcher(board);
        Matcher me=Pattern.compile("\"me\":\\{.*?\"lap\":\\{\"ms\":(\\d+),\"rank\":(\\d+)\\}").matcher(board);
        String[] out=new String[4];
        if(top.find()){out[0]=unicode(top.group(1));out[1]=top.group(2);}
        if(me.find()){out[2]=me.group(2);out[3]=me.group(1);}
        return out;
    }
    /** JSON \\uXXXX escapes back to text (the server writes Hangul as is, but other servers may not). */
    static String unicode(String s){
        Matcher m=Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(s);
        StringBuffer b=new StringBuffer();
        while(m.find())m.appendReplacement(b,Matcher.quoteReplacement(String.valueOf((char)Integer.parseInt(m.group(1),16))));
        m.appendTail(b);
        return b.toString().replaceAll("\\\\(.)","$1");
    }
}
