package com.veloster.dashboard;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The phone app's data channel. Same commands as app-link.js, one text
 * message each:
 *   phone: "<id> <op>\n<value>"
 *   navi:  "<id> result\n<text>" | "<id> sample\n<json>" | "<id> ended"
 * Live samples go to the "n-live-v1" channel instead when the phone opened it
 * unordered without retransmissions: "<id> sample <seq>\n<json>" at 20 Hz. A
 * lost sample is skipped, so it never holds back the newer ones.
 */
final class RtcLink implements RtcServer.Peer {
    static final String LABEL="n-link-v1",LIVE="n-live-v1";
    private static final int PENDING=8;

    interface Calls {
        /** Returns null for a command this channel does not accept. */
        String call(String op,String value);
        String sample(boolean tyres);
        void live(boolean on);
    }

    private final Calls calls;
    private final Map<RtcServer.Link,State> states=new HashMap<RtcServer.Link,State>();

    private static final class State {
        int stream=-1,live=-1,pending;
        long liveId;
    }

    RtcLink(Calls calls){this.calls=calls;}

    private synchronized State state(RtcServer.Link link){
        State s=states.get(link);
        if(s==null){s=new State();states.put(link,s);}
        return s;
    }

    public void open(RtcServer.Link link,int stream,String label){
        if(LABEL.equals(label))synchronized(this){state(link).stream=stream;}
        else if(LIVE.equals(label)&&link.lossy(stream))synchronized(this){state(link).live=stream;}
    }

    public void closed(RtcServer.Link link){
        State s;
        synchronized(this){s=states.remove(link);}
        if(s!=null)synchronized(this){if(s.liveId!=0){s.liveId=0;calls.live(false);}}
    }

    public void message(final RtcServer.Link link,final int stream,byte[] data,boolean text){
        if(!text||data.length>2048)return;
        final State s;
        synchronized(this){s=states.get(link);if(s==null||s.stream!=stream)return;}
        String message;
        try{message=new String(data,"UTF-8");}catch(java.io.UnsupportedEncodingException e){return;}
        int newline=message.indexOf('\n');
        String head=newline<0?message:message.substring(0,newline);
        final String value=newline<0?null:message.substring(newline+1);
        int space=head.indexOf(' ');
        if(space<1||space>15)return;
        final long id;
        try{id=Long.parseLong(head.substring(0,space));}catch(NumberFormatException e){return;}
        final String op=head.substring(space+1);
        if(id<=0||!op.matches("[a-z]{1,12}"))return;
        if(op.equals("start")){live(link,stream,s,id,"tyres".equals(value));return;}
        if(op.equals("stop")){synchronized(this){if(s.liveId!=0){s.liveId=0;calls.live(false);}}return;}
        if(op.equals("cancel"))return;
        synchronized(this){if(s.pending>=PENDING)return;s.pending++;}
        new Thread(new Runnable(){public void run(){
            try{
                String result=calls.call(op,value);
                if(result!=null&&link.open())link.send(stream,id+" result\n"+result);
            }catch(IOException|RuntimeException ignored){
            }finally{synchronized(RtcLink.this){s.pending--;}}
        }},"N-RTC-call").start();
    }

    private void live(final RtcServer.Link link,final int stream,final State s,final long id,final boolean tyres){
        synchronized(this){
            if(s.liveId==0)calls.live(true);
            s.liveId=id;
        }
        new Thread(new Runnable(){public void run(){
            long end=System.nanoTime()+3600_000_000_000L; // one hour, then the page restarts it
            int seq=0;
            try{
                while(link.open()&&System.nanoTime()-end<0){
                    int live;
                    synchronized(RtcLink.this){if(s.liveId!=id)return;live=s.live;}
                    if(live>=0&&link.lossy(live)){
                        // Only the newest sample: none waits behind an unsent one.
                        if(link.unsent()==0)link.send(live,id+" sample "+(++seq)+"\n"+calls.sample(tyres));
                        Thread.sleep(50);
                    }else{
                        // Skip a sample rather than queue behind a stalled link.
                        if(link.buffered()<32*1024)link.send(stream,id+" sample\n"+calls.sample(tyres));
                        Thread.sleep(100);
                    }
                }
            }catch(IOException|InterruptedException|RuntimeException ignored){}
            boolean mine;
            synchronized(RtcLink.this){mine=s.liveId==id;if(mine){s.liveId=0;calls.live(false);}}
            if(mine&&link.open())try{link.send(stream,id+" ended");}catch(IOException ignored){}
        }},"N-RTC-live").start();
    }
}
