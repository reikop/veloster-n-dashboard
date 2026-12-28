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
    private final Runnable redraw;
    private volatile Reading reading;
    private boolean visible,running,refresh;
    private int epoch,pending;
    private long expires;
    private int target=-1,expected=-1;
    private long confirmBy;
    private final Runnable changed=new Runnable(){
        public void run(){wake();}
    };
    VehicleVolume(Port port,Runnable redraw){this.port=port;this.redraw=redraw;}
    static String label(int level,boolean muted){
        return muted?"MUTE":level<0?"VOL --":"VOL "+(level<10?"0":"")+level;
    }
    private void publish(Reading next){
        Reading old=reading;
        reading=next;
        if(old==null?next!=null:!old.matches(next)||old.value!=next.value||old.muted!=next.muted)
            redraw.run();
    }
    Reading reading(){return reading;}
    int value(){Reading r=reading;return r==null?-1:r.value;}
    boolean muted(){Reading r=reading;return r!=null&&r.muted;}
    private synchronized void wake(){
        if(visible){refresh=true;notifyAll();}
    }
    synchronized void show(boolean open){
        if(visible==open)return;
        visible=open;epoch++;reading=null;pending=0;refresh=open;endSlide();
        if(open&&!running){
            running=true;
            new Thread(this,"AV volume").start();
        }
        notifyAll();
    }
    void step(int direction){step(reading,direction);}
    synchronized void step(Reading start,int direction){
        if(!visible||start==null||!start.matches(reading)||start.muted||!reading.permits(direction))return;
        endSlide();
        // Coalesce quick drags. Never accumulate a backlog after the finger stops.
        pending=direction;
        expires=System.nanoTime()+180000000L;
        notifyAll();
    }
    // The short Retro sliders can span many detents in one touch. While held,
    // move one step per confirmed reading. Never replay the drag after release.
    synchronized void slide(Reading start,int goal){
        if(!visible||start==null||!start.matches(reading)||start.muted||reading.muted
                ||goal<0||goal>MAX){endSlide();return;}
        pending=0;target=goal;refresh=true;notifyAll();
    }
    synchronized void endSlide(){target=expected=-1;}
    private int slideStep(Reading previous,Reading actual){
        if(target<0)return 0;
        if(previous==null||!previous.matches(actual)||actual.muted){
            endSlide();return 0;
        }
        if(expected>=0&&System.nanoTime()>=confirmBy){endSlide();return 0;}
        if(expected>=0&&actual.value!=expected){
            // A missing acknowledgement or an external volume change stops this request.
            if(actual.value!=previous.value)endSlide();
            return 0;
        }
        if(actual.value==target||expected<0&&actual.value!=previous.value){endSlide();return 0;}
        int direction=target>actual.value?1:-1;
        expected=actual.value+direction;
        confirmBy=System.nanoTime()+360000000L;
        return direction;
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
                    synchronized(this){
                        if(!current(job))break;
                        if(direction==0)direction=slideStep(start,actual);
                        else if(start==null||!start.matches(actual)||!actual.permits(direction)
                                ||System.nanoTime()>=limit)direction=0;
                    }
                    boolean send=direction!=0;
                    if(send){
                        port.step(direction);
                        // Delivery is one-way. Confirm from the service, never infer success or resend.
                        checkUntil=System.nanoTime()+360000000L;
                    }
                    synchronized(this){
                        if(!current(job))break;
                        if(actual==null||!actual.matches(start)||actual.muted){pending=0;endSlide();}
                        publish(actual);
                        if(!send&&!refresh&&pending==0)
                            wait(System.nanoTime()<checkUntil?55:listening?550:140);
                    }
                    if(send)Thread.sleep(45);
                }
            }catch(Exception|LinkageError unavailable){
                synchronized(this){
                    if(current(job)){
                        publish(null);pending=0;endSlide();
                        try{wait(1800);}catch(InterruptedException ignored){}
                    }
                }
            }finally{disconnect();}
        }
    }
}
