package com.veloster.vehicle;

public final class DeckMotionTest {
    private static void close(float a,float b){
        assert Math.abs(a-b)<.0001f:a+" != "+b;
    }
    private static void autoReverse(){
        DeckMotion m=new DeckMotion();
        MediaState tracks=new MediaState();
        tracks.update(2,true,"One",false,null,true,99999,true,100000,false,1000);
        tracks.playback(2,1);
        m.update(1000,tracks.snapshot(1000),true);
        m.update(1050,tracks.snapshot(1050),true);
        assert m.leftAngle<0&&m.rightAngle<0&&m.rightPack>.99f;
        tracks.update(2,true,"Two",false,null,true,0,true,100000,false,1100);
        float first=m.rightPack;
        assert !m.selectTrack(1100,true,first);
        m.update(1100,tracks.snapshot(1100),true);
        float l=m.leftAngle,r=m.rightAngle;
        m.update(1170,tracks.snapshot(1170),true);
        assert m.leftAngle<l&&m.rightAngle<r;
        l=m.leftAngle;r=m.rightAngle;
        for(int time:new int[]{1240,1300,1330,1400,1420}){
            assert m.selectTrack(time,!m.sideB,first)==(time>=1330);
            assert m.atReverseBrake(time)==(time==1240);
            m.update(time,tracks.snapshot(time),true);
            assert !m.atReverseBrake(time);
            assert m.sideB==(time>=1330)&&m.reversing();
            assert m.playing&&m.wound==0&&m.rightPack>.99f;
            close(m.leftAngle,l);close(m.rightAngle,r);
        }
        m.update(1500,tracks.snapshot(1500),true);
        assert m.leftAngle>l&&m.rightAngle>r;
        assert m.selectTrack(1620,false,first)&&!m.reversing();
        tracks.update(2,false,null,false,null,true,20000,false,0,false,1620);
        m.update(1620,tracks.snapshot(1620),true);
        close(m.wound,.2f);close(m.rightPack,.8f);
        assert m.leftRadius()<m.rightRadius();
        // Missing every intermediate frame must not lose or duplicate the change.
        float second=m.rightPack;
        m.update(1700,null,false); // A brief gap between phone broadcasts.
        tracks.update(2,true,"Three",false,null,true,0,true,100000,false,1800);
        assert !m.selectTrack(1800,true,second);
        m.update(1800,tracks.snapshot(1800),true);
        close(m.rightPack,second);
        assert m.selectTrack(2450,true,second)&&!m.sideB&&!m.reversing();
        assert !m.atReverseBrake(2450);
        m.update(2450,tracks.snapshot(2450),true);
        close(m.rightPack,second);
        assert m.selectTrack(2500,false,second)&&!m.sideB;
        tracks.update(2,false,null,false,null,true,50000,false,0,false,2500);
        m.update(2500,tracks.snapshot(2500),true);
        close(m.wound,.5f);close(m.rightPack,.9f);
        assert !m.selectTrack(2600,true,m.rightPack);
        m.newTape();
        assert !m.sideB&&!m.reversing()&&!m.atReverseBrake(2740);
        m.update(2650,tracks.snapshot(2650),true);
        close(m.rightPack,.5f);
    }

    public static void main(String[] args){
        autoReverse();
        close(DeckMotion.insertionLift(0),1);
        close(DeckMotion.insertionLift(280),.25f);
        close(DeckMotion.insertionLift(560),0);
        close(DeckMotion.insertionLift(900),0);
        float step=1;
        for(int ms=40;ms<=560;ms+=40){
            float delta=DeckMotion.insertionLift(ms-40)-DeckMotion.insertionLift(ms);
            assert delta>0&&delta<step;
            step=delta;
        }
        DeckMotion.Needle n=new DeckMotion.Needle();
        n.follow(.1f,-1);
        n.follow(.7f,.05f);
        float attack=n.value()-.1f;
        assert attack>0&&attack<.6f;
        for(int i=1;i<4;i++)n.follow(.7f,.05f);
        assert n.value()>.73f&&n.value()<.76f;
        DeckMotion.Needle slowFrame=new DeckMotion.Needle();
        slowFrame.follow(.1f,-1);
        slowFrame.follow(.7f,.2f);
        close(n.value(),slowFrame.value());
        for(int i=0;i<14;i++)n.follow(.7f,.05f);
        close(n.value(),.7f);
        n.follow(.1f,.05f);
        assert .7f-n.value()<attack;
        n.follow(.1f,.25f);
        assert n.value()<.1f&&n.value()>.04f;
        n.follow(.8f,1);
        close(n.value(),.8f);
        for(int i=0;i<100;i++){
            n.follow(i%3==0?-1:2,.07f);
            assert n.value()>=0&&n.value()<=1;
        }
        DeckMotion m=new DeckMotion();
        close(DeckMotion.Scale.RMS.level(-36),0);
        close(DeckMotion.Scale.RMS.level(-18),.5f);
        close(DeckMotion.Scale.RMS.level(-6),5f/6);
        close(DeckMotion.Scale.RMS.level(Float.NaN),0);
        close(DeckMotion.Scale.RMS.level(Float.NEGATIVE_INFINITY),0);
        close(DeckMotion.Scale.RMS.level(0),1);
        DeckMotion.Scale peak=DeckMotion.Scale.PEAK;
        close(peak.level(-36),0);
        close(peak.level(-6),.5f);
        close(peak.level(-2),.75f);
        close(peak.level(-1),5f/6);
        close(peak.level(0),1);
        close(peak.level(Float.NaN),0);
        assert !peak.hot(-1.01f)&&peak.hot(-1)&&!peak.hot(Float.NaN);
        assert DeckMotion.Scale.RMS.hot(-6)&&!DeckMotion.Scale.RMS.hot(-6.01f);
        MediaState audio=new MediaState();
        audio.update(1,true,"First",false,null,true,0,true,100000,false,1000);
        audio.playback(1,1);
        m.update(1000,audio.snapshot(1000),false);
        m.update(1050,audio.snapshot(1050),false);
        assert m.playing&&m.leftAngle==0&&m.rightAngle==0;
        m.update(1100,audio.snapshot(1100),true);
        m.levels(-18,-3);
        assert m.playing&&m.rms.value()>0&&m.peak.value()>m.rms.value();
        assert m.leftRadius()>m.rightRadius()&&Math.abs(m.leftAngle)<Math.abs(m.rightAngle);
        float full=m.leftRadius(),empty=m.rightRadius();
        audio.update(1,false,null,false,null,true,50000,false,-1,false,1200);
        m.update(1200,audio.snapshot(1200),true);
        close(m.leftRadius(),m.rightRadius());
        close((full*full+empty*empty)/(2*m.leftRadius()*m.leftRadius()),1);
        audio.playback(1,0);
        float l=m.leftAngle,r=m.rightAngle;
        m.update(1300,audio.snapshot(1300),true);
        assert !m.playing&&m.leftAngle==l&&m.rightAngle==r;
        audio.update(1,false,null,false,null,true,95000,false,-1,false,1400);
        m.update(1400,audio.snapshot(1400),true);
        assert m.leftRadius()<m.rightRadius()&&!m.playing&&m.rightAngle==r;
        audio.playback(1,1);
        m.update(1500,audio.snapshot(1500),true);
        assert m.playing&&Math.abs(m.leftAngle-l)>Math.abs(m.rightAngle-r);
        audio.update(1,false,null,false,null,true,101000,false,-1,false,1600);
        m.update(1600,audio.snapshot(1600),true);
        close(m.leftRadius(),empty);
        close(m.rightRadius(),full);
        assert !m.playing;
        audio.update(1,true,"New",false,null,false,-1,false,-1,false,1700);
        m.update(1700,audio.snapshot(1700),true);
        close(m.wound,.5f);
        audio.playback(1,-1);
        audio.update(1,false,null,false,null,true,1000,true,180000,false,2000);
        m.update(2000,audio.snapshot(2000),true);
        assert !m.playing;
        audio.update(1,false,null,false,null,true,2000,false,-1,false,3000);
        m.update(3000,audio.snapshot(3000),true);
        assert m.playing;
        m.update(6600,audio.snapshot(6600),true);
        assert !m.playing;
        audio.playback(1,0);
        m.update(6700,audio.snapshot(6700),true);
        assert !m.playing;
        audio.update(1,false,null,false,null,true,3000,false,-1,false,7000);
        m.update(7000,audio.snapshot(7000),true);
        assert m.playing; // Stale Bluetooth pause, but position is advancing.
        audio.update(1,false,null,false,null,true,60000,false,-1,false,7100);
        m.update(7100,audio.snapshot(7100),true);
        assert !m.playing; // Seeking while paused must not re-enable capture.
        m.reset();
        m.update(7200,null,true);
        assert !m.playing;
        m.levels(-3,0);
        close(m.rms.value(),0);
        close(m.peak.value(),0);
        System.out.println("PASS: VU attack, overshoot, release, elapsed-time stability and tape transport");
    }
}
