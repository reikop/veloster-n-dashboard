package com.veloster.vehicle;

import java.util.Arrays;

/** All-time bests for clean runs. Time slots are milliseconds, trap speed is km/h.
 * A missing split is -1 because a reaction of exactly zero is valid. */
public final class DragBoard {
    public static final DragBoard LIVE=new DragBoard();
    public static final int SIZE=5;
    private static final String KEY="drag.best",SENT="drag.sent";
    private final int[] best={-1,-1,-1,-1,-1};
    private final String[] runs=new String[SIZE];
    private DriveBoard.Store store;
    private DriveBoard.Board board;
    private final RankingRefresh refresh=new RankingRefresh();
    private boolean requested,viewing;

    public synchronized void attach(DriveBoard.Store storage){
        store=storage;
        Arrays.fill(best,-1);
        Arrays.fill(runs,null);
        String data=storage.read(KEY);
        if(data==null)return;
        String[] groups=data.split(";",-1);
        if(groups.length==SIZE+1)for(int i=0;i<SIZE;i++)if(groups[i+1].length()>0)runs[i]=groups[i+1];
        String[] fields=groups[0].split(",");
        if(fields.length!=SIZE)return;
        try{
            for(int i=0;i<SIZE;i++)best[i]=Integer.parseInt(fields[i]);
        }catch(NumberFormatException e){Arrays.fill(best,-1);}
    }
    /** Publish only reached milestones. Require 60 km/h before counting a reaction. */
    static int[] scores(float[] run){
        int[] values=new int[SIZE];
        for(int i=0;i<SIZE;i++)values[i]=Float.isNaN(run[i])?-1:Math.round(run[i]*(i==4?1:1000));
        return values;
    }
    synchronized void finish(float[] run,boolean foul,boolean continuous,DragTrace trace){
        if(foul||!continuous||Float.isNaN(run[0])||run[0]<0||run[0]>10)return;
        int[] values=scores(run);
        if(values[1]<=0||values[1]>20000)return;
        if(values[2]!=-1&&(values[2]<=values[1]||values[2]>20000))return;
        if(values[3]!=-1&&(values[3]<=0||values[3]>20000||values[4]<=0||values[4]>400))return;
        if(values[3]<0)values[4]=-1;
        String summary=trace.summary(values);
        boolean changed=false;
        for(int i=0;i<SIZE;i++){
            if(values[i]>=0&&(best[i]<0||(i==4?values[i]>best[i]:values[i]<best[i]))){
                best[i]=values[i];runs[i]=summary;changed=true;
            }
        }
        if(changed){
            if(store!=null){
                StringBuilder data=new StringBuilder(DriveBoard.csv(best));
                for(String runInfo:runs)data.append(';').append(runInfo==null?"":runInfo);
                store.write(KEY,data.toString());
            }
            if(viewing)request(true);else board=null;
        }
    }
    public synchronized String[] runs(){return runs.clone();}
    synchronized String run(int tab){return runs[tab];}
    public synchronized int[] local(){return best.clone();}
    synchronized int best(int tab){return best[tab];}
    public synchronized boolean pending(){
        return store!=null&&best[1]>=0&&!DriveBoard.csv(best).equals(store.read(SENT));
    }
    public synchronized void received(DriveBoard.Board result,int[] sent){
        if(sent!=null&&store!=null)store.write(SENT,DriveBoard.csv(sent));
        board=sent==null||Arrays.equals(best,sent)?result:null;
        requested=false;
        refresh.reset();
    }
    public synchronized void request(boolean open){
        viewing=requested=open;
        if(open)refresh.request();
    }
    public synchronized void stoppedSharing(){
        board=null;
        if(viewing)request(true);
    }
    public synchronized boolean due(long now){return requested&&refresh.due(now);}
    public synchronized void failed(long now){if(requested)refresh.failed(now);}
    synchronized String message(){return refresh.message();}
    public synchronized boolean requested(){return requested;}
    public synchronized DriveBoard.Board board(){return board;}
}
