package com.veloster.vehicle;

/** One visible receiver. All service calls, including listener setup, stay off the UI thread. */
final class VehicleVolume implements Runnable {
    static final int MAX=45; // MICOM VolumeMaxLevel.AUDIO_NORMAL and BTSTREAM
    interface Port {
        boolean open(Runnable changed)throws Exception;
        Reading read()throws Exception;
        void step(int direction)throws Exception;
        void close()throws Exception;
    }
    static final class Reading {
        final int stream,group,value;
        final boolean muted;
        Reading(int stream,int group,int value,boolean muted){
            this.stream=stream;this.group=group;this.value=value;this.muted=muted;
        }
        boolean matches(Reading other){
            return other!=null&&other.stream==stream&&other.group==group;
        }
        boolean permits(int direction){
            return !muted&&(direction==1&&value<MAX||direction==-1&&value>0);
        }
    }
    private final Port port;
    private volatile Reading reading;
    private boolean visible,running,refresh;
    private int epoch,pending;
    private long expires;
    private final Runnable changed=new Runnable(){
        public void run(){wake();}
    };
    VehicleVolume(Port port){this.port=port;}
    Reading reading(){return reading;}
    int value(){Reading r=reading;return r==null?-1:r.value;}
    boolean muted(){Reading r=reading;return r!=null&&r.muted;}
    private synchronized void wake(){
        if(visible){refresh=true;notifyAll();}
    }
    synchronized void show(boolean open){
        if(visible==open)return;
        visible=open;epoch++;reading=null;pending=0;refresh=open;
        if(open&&!running){
            running=true;
            new Thread(this,"AV volume").start();
        }
        notifyAll();
    }
    void step(int direction){step(reading,direction);}
    synchronized void step(Reading start,int direction){
        if(!visible||start==null||!start.matches(reading)||start.muted||!reading.permits(direction))return;
        // Coalesce quick drags. Never accumulate a backlog after the finger stops.
        pending=direction;
        expires=System.nanoTime()+180000000L;
        notifyAll();
    }
    private synchronized boolean current(int job){return visible&&epoch==job;}
    private void disconnect(){
        try{port.close();}catch(Exception|LinkageError ignored){}
    }
    public void run(){
        for(;;){
            int job;
            synchronized(this){
                if(!visible){running=false;return;}
                job=epoch;
            }
            try{
                boolean listening=port.open(changed);
                long checkUntil=0;
                while(current(job)){
                    int direction;
                    Reading start;
                    long limit;
                    synchronized(this){
                        if(!current(job))break;
                        direction=pending;pending=0;limit=expires;
                        start=reading;refresh=false;
                    }
                    Reading actual=port.read();
                    boolean send=direction!=0&&start!=null&&start.matches(actual)&&actual.permits(direction)
                            &&System.nanoTime()<limit&&current(job);
                    if(send){
                        port.step(direction);
                        // Delivery is one-way. Confirm from the service, never infer success or resend.
                        checkUntil=System.nanoTime()+360000000L;
                    }
                    synchronized(this){
                        if(!current(job))break;
                        if(actual==null||!actual.matches(start)||actual.muted)pending=0;
                        reading=actual;
                        if(!send&&!refresh&&pending==0)
                            wait(System.nanoTime()<checkUntil?55:listening?550:140);
                    }
                    if(send)Thread.sleep(45);
                }
            }catch(Exception|LinkageError unavailable){
                synchronized(this){
                    if(current(job)){
                        reading=null;pending=0;
                        try{wait(1800);}catch(InterruptedException ignored){}
                    }
                }
            }finally{disconnect();}
        }
    }
}
