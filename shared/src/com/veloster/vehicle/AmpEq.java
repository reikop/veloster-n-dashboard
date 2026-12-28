package com.veloster.vehicle;

import java.util.Arrays;

/** Shared ten-band editor for all retro skins. IPC and writes stay off the drawing thread. */
final class AmpEq implements Runnable {
    interface Port {
        State exchange(int[] edit,String output);
    }
    static final class State {
        final int[] curve,saved;
        final int code,bands,preset,session;
        final boolean current;
        State(int[] curve,int[] saved,int code,int bands,boolean current){
            this(curve,saved,code,bands,current,-1);
        }
        State(int[] curve,int[] saved,int code,int bands,boolean current,int session){
            this.curve=curve;this.saved=saved;this.code=code;this.bands=bands;this.current=current;this.session=session;
            int match=-1;
            for(int i=0;i<EqCurve.PRESETS.length;i++)if(Arrays.equals(curve,EqCurve.PRESETS[i]))match=i;
            if(match<0&&saved!=null&&Arrays.equals(saved,curve))match=EqCurve.NAMES.length;
            preset=match;
        }
        String name(){return preset<0?"CUSTOM":preset==EqCurve.NAMES.length?"USER":EqCurve.NAMES[preset];}
        boolean enabled(){return code==EqCurve.ACTIVE||code==EqCurve.APPLYING;}
        boolean confirmed(){return code==EqCurve.ACTIVE&&current;}
        String output(){
            if(code==EqCurve.APPLYING)return "WAIT";
            if(code==EqCurve.BUSY)return "BUSY";
            if(code==EqCurve.UNAVAILABLE)return "NO FX";
            if(code==EqCurve.ACTIVE){
                if(!current)return "EDIT";
                return session<0?bands+" BAND":PlaybackSession.label(session)+" "+bands;
            }
            return "OFF";
        }
    }
    private final Port port;
    private volatile State state;
    private boolean visible,running,dirty;
    private String command;
    AmpEq(Port port){this.port=port;}
    State state(){return state;}
    synchronized void show(boolean open){
        if(open==visible)return;
        visible=open;
        if(open&&!running){
            state=null;running=true;
            new Thread(this,"Retro EQ").start();
        }
        notifyAll();
    }
    synchronized void level(int index,int db){
        if(state==null||index<0||index>=10||db< -10||db>10||state.curve[index]==db)return;
        int[] next=state.curve.clone();
        next[index]=db;
        update(next,state.enabled()?"on":null);
    }
    synchronized void preset(int index){
        if(state==null||index<0||index>EqCurve.PRESETS.length)return;
        int[] curve=index==EqCurve.PRESETS.length?state.saved:EqCurve.PRESETS[index];
        if(curve!=null)update(curve,state.enabled()?"on":null);
    }
    synchronized void button(int key){
        if(state==null)return;
        if(key==0)update(state.curve,state.code==EqCurve.APPLYING||state.confirmed()?"off":"on");
        else preset(key==1?0:(state.preset+1)%(EqCurve.PRESETS.length+(state.saved==null?0:1)));
    }
    private void update(int[] curve,String action){
        if(!visible)return;
        if(action!=null)command=action;
        int code=command==null?state.code:"on".equals(command)?EqCurve.APPLYING:EqCurve.OFF;
        state=new State(curve,state.saved,code,state.bands,true);
        dirty=true;notifyAll();
    }
    public void run(){
        for(;;){
            int[] edit;
            String action;
            synchronized(this){
                if(!visible&&!dirty){running=false;return;}
                edit=dirty?state.curve:null;action=command;
                dirty=false;command=null;
            }
            State result;
            try{result=port.exchange(edit,action);}
            catch(RuntimeException|LinkageError unavailable){result=null;}
            synchronized(this){
                if(!dirty){
                    if(action==null||result==null)state=result;
                    boolean pending=action!=null||state!=null&&state.code==EqCurve.APPLYING;
                    if(visible)try{wait(pending?100:750);}
                    catch(InterruptedException ignored){}
                }
            }
            // Coalesce finger movement while still delivering the last edit after the panel closes.
            if(edit!=null)try{Thread.sleep(80);}catch(InterruptedException ignored){}
        }
    }
}
