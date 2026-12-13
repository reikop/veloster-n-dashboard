package com.veloster.vehicle;

/** Presentation only. Media timestamps and telemetry readings always come from their sources. */
final class DeckMotion {
    /** Damped spring with a faster attack and slower release. Integrate the exact response
     * for this elapsed time, so dropped frames do not amplify the bounce. */
    static final class Needle {
        private float position,velocity,target;
        private float rate=18;
        float value(){return position;}

        void follow(float next,float dt){
            next=Math.max(0,Math.min(1,next));
            if(next!=target)rate=next>target?18:13;
            target=next;
            if(dt<0||dt>.5f){position=target;velocity=0;return;}
            if(dt==0||position==target&&velocity==0)return;
            float offset=position-target;
            float decay=.62f*rate;
            float frequency=(float)Math.sqrt(rate*rate-decay*decay);
            float envelope=(float)Math.exp(-decay*dt);
            float cos=(float)Math.cos(frequency*dt);
            float sin=(float)Math.sin(frequency*dt)/frequency;
            position=target+envelope*(offset*cos+(velocity+decay*offset)*sin);
            velocity=envelope*(velocity*cos-(decay*velocity+rate*rate*offset)*sin);
            if(position<0||position>1){
                position=Math.max(0,Math.min(1,position));
                velocity=0;
            }else if(Math.abs(position-target)<.0005f&&Math.abs(velocity)<.01f){
                position=target;
                velocity=0;
            }
        }
    }

    final Needle throttle=new Needle(),boost=new Needle();
    static final float RED_FRACTION=.8f;
    private float boostRange=1;
    float boostRange(){return boostRange;}

    // Keep the scale steady after a pull. The stock face ends at 1.0 bar, with
    // half-bar extensions for cars that actually report higher pressure.
    void includePeak(float bar){
        if(bar>boostRange&&!Float.isInfinite(bar))boostRange=(float)Math.ceil(bar*2)/2;
    }
    private long last=-1,movingUntil;
    private MediaState.Snapshot previous;
    float wound=.5f,leftAngle,rightAngle;
    boolean playing;

    void reset(){
        previous=null;
        boostRange=1;
        last=-1;
        movingUntil=0;
    }

    // Each turn stores a different length. Cross-sectional area tracks the amount of tape.
    private static float radius(float fraction){
        return (float)Math.sqrt(36*36+(104*104-36*36)*fraction);
    }
    float leftRadius(){return radius(1-wound);}
    float rightRadius(){return radius(wound);}

    void update(long now,MediaState.Snapshot track,float pedal,float pressureBar,boolean seated){
        float dt=last<0?-1:(now-last)/1000f;
        last=now;
        throttle.follow(pedal,dt);
        includePeak(pressureBar);
        boost.follow(pressureBar/boostRange,dt);
        boolean known=track!=null&&track.hasProgress();
        boolean same=track!=null&&previous!=null&&track.source.equals(previous.source)
            &&track.title.equals(previous.title)&&track.durationMs==previous.durationMs;
        // A timestamp-only source needs two advancing samples before the hubs spin.
        if(!same||track.playState>=0||track.positionMs<previous.positionMs)movingUntil=0;
        else if(previous.positionMs>=0&&track.positionMs>previous.positionMs&&track.timeAgeMs<1600)
            movingUntil=now+1600-track.timeAgeMs;
        float progress=known?track.progress():.5f;
        playing=track!=null&&(track.playState==1||track.playState<0&&now<movingUntil)&&progress<1;
        // Ease small forward steps up to the latest received position. Snap on seeks and song changes.
        if(playing&&known&&same&&previous.hasProgress()&&dt>=0&&progress>wound&&progress-wound<.025f)
            wound+=(progress-wound)*Math.min(1,dt*8);
        else wound=progress;
        // Insertion gates only the visible hubs. The VU needles and track position still follow their sources.
        if(seated&&playing&&same&&dt>0&&dt<=.5f){
            // Same tape speed on both sides, slower rotation on the larger pack.
            leftAngle=(leftAngle-dt*6500/leftRadius())%360;
            rightAngle=(rightAngle-dt*6500/rightRadius())%360;
        }
        previous=track;
    }
}
