package com.veloster.vehicle;

import java.util.HashMap;
import java.util.Map;

/** Only aggregate counters persist. The phone is a viewer, never a source of passes. */
public final class DriveBoard {
    public static final DriveBoard LIVE=new DriveBoard();
    public interface Store {
        String read(String key);
        void write(String key,String value);
    }
    public static final class Board {
        public final String[][] names,runs;
        public final int[][] values,ranks;
        public final int[] mine;
        public Board(int n){
            names=new String[n][];runs=new String[n][];values=new int[n][];ranks=new int[n][];mine=new int[n];
        }
    }
    private Store store;
    private final Map<String,Board> boards=new HashMap<String,Board>();
    private final Map<String,int[]> totals=new HashMap<String,int[]>();
    private String requested;
    private int pendingIndex;
    private final DriveRoad.Position point=new DriveRoad.Position();
    private DriveRoad current;
    private long lastAt;
    private double previous;
    private final Run forward=new Run(false),backward=new Run(true);

    public synchronized void attach(Store s){store=s;totals.clear();}
    static String key(DriveRoad r,boolean reverse){return key(r.id,reverse);}
    private static String key(String id,boolean reverse){return id+(reverse?"_ba":"_ab");}
    public static int size(String id){
        for(DriveRoad.Info r:DriveRoad.LIST)if(key(r.id,false).equals(id)||key(r.id,true).equals(id))return r.gateCount;
        return 0;
    }
    private int[] values(String id){
        int[] counts=totals.get(id);
        if(counts!=null)return counts;
        counts=new int[size(id)];
        String saved=store==null?null:store.read("drive."+id);
        if(saved!=null){
            String[] parts=saved.split(",");
            for(int i=0;i<Math.min(parts.length,counts.length);i++)try{
                counts[i]=Math.max(0,Integer.parseInt(parts[i]));
            }catch(NumberFormatException ignored){}
        }
        totals.put(id,counts);
        return counts;
    }
    public synchronized int[] local(String id){return values(id).clone();}
    static String csv(int[] counts){
        StringBuilder s=new StringBuilder();
        for(int n:counts){if(s.length()>0)s.append(',');s.append(n);}
        return s.toString();
    }
    private void credit(DriveRoad r,boolean reverse,int sector,boolean finish){
        String id=key(r,reverse);
        int[] n=values(id);
        n[1+sector]++;
        if(finish)n[0]++;
        if(store!=null)store.write("drive."+id,csv(n));
    }
    /** Round robin. Acknowledge exactly the snapshot sent, even if the next gate was crossed during upload. */
    public synchronized String pending(){
        if(store==null)return null;
        int n=DriveRoad.LIST.length*2;
        for(int i=0;i<n;i++){
            int candidate=pendingIndex++%n;
            String id=key(DriveRoad.LIST[candidate/2].id,candidate%2!=0);
            String local=store.read("drive."+id);
            if(local!=null&&!local.equals(store.read("drive.sent."+id)))return id;
        }
        return null;
    }
    public synchronized void received(String id,Board board,int[] sent){
        boards.put(id,board);
        if(sent!=null&&store!=null)store.write("drive.sent."+id,csv(sent));
        if(id.equals(requested))requested=null;
    }
    public synchronized void clearBoards(){boards.clear();}
    public synchronized void request(String id){requested=id;}
    public synchronized String requested(){return requested;}
    public synchronized Board board(String id){return boards.get(id);}
    synchronized int count(String id,int tab){return values(id)[tab];}

    // One state per direction. A sector must be entered at its start, then traversed continuously.
    private final class Run {
        final boolean reverse;
        int next;
        boolean full;
        double high;
        Run(boolean reverse){this.reverse=reverse;}
        double gate(DriveRoad r,int index){
            int i=reverse?r.boundaries.length-1-index:index;
            double metres=r.along[r.boundaries[i]];
            return reverse?r.metres-metres:metres;
        }
        void update(DriveRoad r,double position,boolean reset){
            double d=reverse?r.metres-position:position;
            double old=reverse?r.metres-previous:previous;
            int n=r.boundaries.length-1;
            if(reset||high-d>35){
                high=d;next=-1;full=false;
                old=d;
            }
            high=Math.max(high,d);
            if(next<0){
                for(int k=0;k<n;k++){
                    double g=gate(r,k);
                    if((old<=g&&d>=g)||Math.abs(d-g)<=20){
                        next=k+1;full=k==0;high=d;
                        break;
                    }
                }
                return;
            }
            double end=gate(r,next);
            if(d<end-(next==n?15:0)||d<=old)return;
            credit(r,reverse,reverse?n-next:next-1,full&&next==n);
            if(next==n){next=-1;full=false;}else next++;
        }
    }
    synchronized void stopTracking(){
        current=null;lastAt=0;requested=null;
        DriveRoad.Info.releaseIfLoaded();
    }
    /** Called once per GPS observation, independently of UI redraws, selected direction and phone polling. */
    public synchronized void fix(double lat,double lon,float accuracy,long at){
        if(at<=lastAt)return;
        DriveRoad r=null;
        if(accuracy>=0&&accuracy<=35)for(DriveRoad.Info info:DriveRoad.LIST){
            if(!info.near(lat,lon))continue;
            DriveRoad road=info.path();
            if(road.locate(lat,lon,accuracy,point)){r=road;break;}
        }
        long elapsed=at-lastAt;
        boolean reset=r!=current||elapsed>=5000||Math.abs(point.metres-previous)>25+elapsed*.055;
        lastAt=at;current=r;
        if(r==null)return;
        forward.update(r,point.metres,reset);backward.update(r,point.metres,reset);
        previous=point.metres;
    }
}
