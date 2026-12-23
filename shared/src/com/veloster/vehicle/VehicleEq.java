package com.veloster.vehicle;

/** One common AV tone bank. Screen visibility only controls polling, never the sound. */
public final class VehicleEq implements Runnable {
    public interface Port {
        int[] read();
        boolean write(int[] tone);
    }
    public static final String[] NAMES={"FLAT","ROCK","POP","JAZZ","BASS"};
    private static final int[][] PRESETS={{0,0,0},{3,-1,3},{1,2,1},{2,1,2},{4,0,0}};
    public static final int READING=0,READY=1,APPLYING=2,UNAVAILABLE=3,FAILED=4;
    public static final class State {
        public final int status;
        private final int[] tone;
        State(int status,int[] tone){this.status=status;this.tone=tone;}
        public boolean available(){return tone!=null;}
        public int level(int band){return tone[band];}
        public boolean matches(int preset){return java.util.Arrays.equals(tone,PRESETS[preset]);}
    }
    private final Port port;
    private volatile State state=new State(READING,null);
    private boolean visible,started;
    private int epoch,mask;
    private int[] original;
    public VehicleEq(Port port){this.port=port;}
    public State state(){return state;}

    public synchronized void show(boolean open){
        if(visible==open)return;
        visible=open;epoch++;mask=0;original=null;
        state=new State(READING,null);
        if(open&&!started){
            started=true;
            new Thread(this,"AV tone").start();
        }
        notifyAll();
    }
    public synchronized void level(int band,int value){
        if(!visible||!state.available()||band<0||band>2||value< -10||value>10||value==state.level(band))return;
        int[] next=state.tone.clone();
        next[band]=value;
        queue(next,1<<band);
    }
    public synchronized void preset(int index){
        if(index<0||index>NAMES.length)return;
        apply(index==NAMES.length?original:PRESETS[index]);
    }
    public synchronized void apply(int[] values){
        if(visible&&state.available()&&valid(values))queue(values.clone(),7);
    }
    private void queue(int[] next,int bits){
        mask|=bits;
        state=new State(APPLYING,next);
        notifyAll();
    }
    private static boolean valid(int[] a){
        if(a==null||a.length!=3)return false;
        for(int n:a)if(n< -10||n>10)return false;
        return true;
    }
    private synchronized boolean current(int job){return visible&&epoch==job;}

    public void run(){
        for(;;){
            int job,bits;
            State wanted;
            synchronized(this){
                if(!visible){started=false;return;}
                job=epoch;bits=mask;mask=0;wanted=state;
            }
            int[] actual=null;
            int result=UNAVAILABLE;
            try{
                actual=port.read();
                if(!valid(actual))actual=null;
                if(actual!=null){
                    result=READY;
                    if(bits!=0){
                        // Read again at edit time. Preserve changes to other bands made in OEM Settings.
                        int[] next=actual.clone();
                        for(int i=0;i<3;i++)if((bits&(1<<i))!=0)next[i]=wanted.level(i);
                        if(!java.util.Arrays.equals(actual,next)){
                            if(!current(job))continue;
                            boolean sent=port.write(next);
                            actual=port.read();
                            if(!valid(actual))actual=null;
                            result=sent&&java.util.Arrays.equals(next,actual)?READY:FAILED;
                        }
                    }
                }
            }catch(RuntimeException|LinkageError unavailable){actual=null;result=bits==0?UNAVAILABLE:FAILED;}
            synchronized(this){
                if(!current(job))continue;
                if(actual!=null&&original==null)original=actual.clone();
                if(actual==null||result==FAILED)mask=0;
                if(mask==0)state=new State(result,actual);
                try{
                    if(mask==0)wait(result==FAILED?2400:1250);
                }catch(InterruptedException ignored){}
            }
            // Merge drag events and bound writes even if every frame changes the slider.
            if(bits!=0)try{Thread.sleep(80);}catch(InterruptedException ignored){}
        }
    }
}
