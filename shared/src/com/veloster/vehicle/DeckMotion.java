package com.veloster.vehicle;

/** Presentation only. Media timestamps and audio readings always come from their sources. */
final class DeckMotion {
    // Quadratic ease-out. The remaining travel reaches zero with zero velocity.
    static float insertionLift(float elapsedMs){
        float left=1-Math.max(0,Math.min(1,elapsedMs/560f));
        return left*left;
    }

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

    final Needle rms=new Needle(),peak=new Needle();
    private final MediaState.Playback playback=new MediaState.Playback();
    // Give the last 6 dB half the peak dial. The number, needle and lamp use the same scale.
    enum Scale {
        RMS(-36,-30,-24,-18,-12,-6,0),
        PEAK(-36,-24,-12,-6,-3,-1,0);
        final int[] marks;
        Scale(int... marks){this.marks=marks;}
        boolean hot(float db){return db>=marks[marks.length-2];}
        float level(float db){
            if(Float.isNaN(db)||db<=marks[0])return 0;
            for(int i=1;i<marks.length;i++){
                if(db<=marks[i])return (i-1+(db-marks[i-1])/(marks[i]-marks[i-1]))/(marks.length-1);
            }
            return 1;
        }
    }
    private float dt;
    private long last=-1;
    void levels(float rmsDb,float peakDb){
        rms.follow(playing?Scale.RMS.level(rmsDb):0,dt);
        peak.follow(playing?Scale.PEAK.level(peakDb):0,dt);
    }
    private MediaState.Snapshot previous;
    // The counter always advances. The reel window shows the physical amount on
    // the right spindle, which decreases as side B plays.
    float wound=.5f,rightPack=.5f,leftAngle,rightAngle;
    private static final int BRAKE=140,SWITCH=230,RESTART=320,FULL_SPEED=520;
    private long reverseAt=-1;
    private float heldPack,startPack;
    private boolean switching;
    boolean sideB;

    boolean reversing(){return reverseAt>=0;}

    // Sample before update() advances last. The output lead and the two contacts
    // of the solenoid land near SWITCH and RESTART. Do not replay a missed stop.
    boolean atReverseBrake(long now){
        return switching&&last<reverseAt+BRAKE&&now>=reverseAt+BRAKE&&now<reverseAt+SWITCH;
    }

    void cancelReverse(){
        reverseAt=-1;
        switching=false;
    }
    void newTape(){
        cancelReverse();
        sideB=false;
        startPack=0;
    }

    // Only confirmed tracks on the mounted cassette reach this point. Multiple
    // skips before the motor restarts select the latest title in a single stop.
    boolean selectTrack(long now,boolean changed,float mountedPack){
        if(reversing()&&!switching&&now-reverseAt>=FULL_SPEED)cancelReverse();
        if(changed&&!reversing()){
            reverseAt=now;
            heldPack=mountedPack;
            switching=true;
        }
        if(switching){
            if(!changed){cancelReverse();return true;}
            if(now-reverseAt<SWITCH)return false;
            // A manual skip can reverse a partially wound cassette. The new
            // track uses the tape left in that direction, even after a metadata gap.
            sideB=!sideB;
            startPack=heldPack;
            switching=false;
            if(now-reverseAt>=FULL_SPEED)cancelReverse();
        }
        return true;
    }

    private static float smooth(float t){
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    boolean playing;

    void reset(){
        newTape();
        previous=null;
        playing=false;
        last=-1;
        playback.reset();
    }

    // Each turn stores a different length. Cross-sectional area tracks the amount of tape.
    static float radius(float fraction){
        return (float)Math.sqrt(36*36+(104*104-36*36)*fraction);
    }
    float leftRadius(){return radius(1-rightPack);}
    float rightRadius(){return radius(rightPack);}

    void update(long now,MediaState.Snapshot track,boolean seated){
        dt=last<0?-1:(now-last)/1000f;
        last=now;
        boolean known=track!=null&&track.hasProgress();
        boolean same=track!=null&&previous!=null&&track.source.equals(previous.source)
            &&track.title.equals(previous.title)&&track.durationMs==previous.durationMs;
        if(!same)playback.reset();
        playing=playback.playing(track,now);
        float progress=known?track.progress():.5f;
        // Ease small forward steps up to the latest received position. Snap on seeks and song changes.
        if(playing&&known&&same&&previous.hasProgress()&&dt>=0&&progress>wound&&progress-wound<.025f)
            wound+=(progress-wound)*Math.min(1,dt*8);
        else wound=progress;
        float target=known?startPack+((sideB?0:1)-startPack)*wound:.5f;
        float speed=1;
        if(reversing()){
            long elapsed=now-reverseAt;
            float ramp=switching?0:smooth((elapsed-RESTART)/(float)(FULL_SPEED-RESTART));
            rightPack=heldPack+(target-heldPack)*ramp;
            speed=switching?1-smooth(elapsed/(float)BRAKE):ramp;
        }else rightPack=target;
        // Only the transport pauses. The VU needles, audio session and clock stay live.
        if(seated&&playing&&same&&dt>0&&dt<=.5f){
            float travel=(sideB?1:-1)*dt*6500*speed;
            leftAngle=(leftAngle+travel/leftRadius())%360;
            rightAngle=(rightAngle+travel/rightRadius())%360;
        }
        previous=track;
    }
}
